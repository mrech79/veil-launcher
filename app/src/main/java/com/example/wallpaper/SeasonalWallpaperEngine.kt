package com.example.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.SeasonalSlotConfig
import com.example.model.SeasonalWallpaperConfig
import com.example.model.SeasonalWeatherType
import com.example.model.WallpaperFitMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Android Canvas implementation of Seasonal Live Wallpaper Studio
 * supporting locked-camera default twilight mountain scene or formatted Cover/Contain photo,
 * plus 2 independent layered seasonal weather effects (Snow, Rain, Lightning, Fall Leaves, Fog).
 */
class SeasonalWallpaperEngine {

    private data class Star(
        val xNorm: Float,
        val yNorm: Float,
        val radius: Float,
        val alpha: Int,
    )

    private data class Particle(
        var x: Float,
        var y: Float,
        val depth: Float,
        val radius: Float = 2f,
        val vy: Float = 50f,
        val vxBase: Float = 0f,
        val swayAmp: Float = 20f,
        val swayFreq: Float = 1f,
        val phase: Float = 0f,
        val alpha: Float = 0.8f,
        val strokeWidth: Float = 1.5f,
        var rot: Float = 0f,
        val rotSpeed: Float = 0f,
        var flipPhase: Float = 0f,
        val flipSpeed: Float = 2f,
        val colorInt: Int = Color.WHITE,
    )

    private data class FogBank(
        var x: Float,
        val yRatio: Float,
        var radiusX: Float,
        var radiusY: Float,
        val speedFactor: Float,
        val phase: Float,
        val swirlFreq: Float,
        val swirlAmpX: Float,
        val swirlAmpY: Float,
        val alphaWeight: Float,
        val warmTint: Boolean,
    )

    private data class BoltSegment(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val depth: Int,
    )

    private data class LightningBolt(
        val segments: List<BoltSegment>,
        var life: Float,
        val maxLife: Float,
    )

    private class LayerRuntime(
        var type: String = SeasonalWeatherType.NONE,
        var params: Map<String, Float> = emptyMap(),
        val particles: MutableList<Particle> = mutableListOf(),
        val bolts: MutableList<LightningBolt> = mutableListOf(),
        val fogBanks: MutableList<FogBank> = mutableListOf(),
        var nextBoltTimer: Float = 1.1f,
        var flashAlpha: Float = 0f,
    )

    private val slots = arrayOf(LayerRuntime(), LayerRuntime())
    private var widthPx: Int = 0
    private var heightPx: Int = 0
    private var fitMode: String = WallpaperFitMode.COVER

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val matrix = Matrix()
    private val dstRect = RectF()
    private val srcRect = Rect()

    private val defaultStars: List<Star> = List(75) { i ->
        Star(
            xNorm = ((i * 197) % 1000) / 1000f,
            yNorm = ((i * 89) % 520) / 1000f,
            radius = if (i % 3 == 0) 1.5f else 0.9f,
            alpha = ((0.35f + ((i * 37) % 60) / 100f) * 255f).roundToInt().coerceIn(0, 255),
        )
    }

    private val leafColors = intArrayOf(
        Color.rgb(0xd9, 0x77, 0x06),
        Color.rgb(0xea, 0x58, 0x0c),
        Color.rgb(0xdc, 0x26, 0x26),
        Color.rgb(0xb4, 0x53, 0x09),
        Color.rgb(0xea, 0xb3, 0x08),
        Color.rgb(0x9a, 0x34, 0x12),
    )

    private val hazeGradientColors = IntArray(3)
    private val fogGradientStopsHaze = floatArrayOf(0f, 0.45f, 1f)
    private val fogGradientStopsPuff = floatArrayOf(0.05f, 0.5f, 1f)

    private val fogSpriteCache = HashMap<Boolean, Bitmap>(2)
    private val fogSrcRect = Rect(0, 0, FOG_SPRITE_SIZE_PX, FOG_SPRITE_SIZE_PX)
    private val fogBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private var cachedSkyWidth = -1f
    private var cachedSkyHeight = -1f
    private var cachedSkyShader: LinearGradient? = null
    private var cachedMoonShader: RadialGradient? = null

    private var cachedHazeWidth = -1f
    private var cachedHazeHeight = -1f
    private var cachedHazeDensity = -1f
    private var cachedHazeCoverage = -1f
    private var cachedHazeTop = 0f
    private var cachedHazeShader: LinearGradient? = null

    companion object {
        private const val FOG_SPRITE_SIZE_PX = 256

        fun computeFogWrapMarginPx(
            radiusX: Float,
            swirlAmpX: Float,
            turbulence: Float,
            scaleFactor: Float,
        ): Float = radiusX + abs(swirlAmpX * turbulence * scaleFactor) + 16f
    }

    fun configure(
        config: SeasonalWallpaperConfig,
        width: Int,
        height: Int,
    ) {
        val sizeChanged = widthPx != width || heightPx != height
        widthPx = width.coerceAtLeast(1)
        heightPx = height.coerceAtLeast(1)
        fitMode = config.fitMode

        syncSlot(0, config.slot1, sizeChanged)
        syncSlot(1, config.slot2, sizeChanged)
    }

    fun resetSimulation(config: SeasonalWallpaperConfig, width: Int, height: Int) {
        slots[0] = LayerRuntime()
        slots[1] = LayerRuntime()
        configure(config, width, height)
    }

    fun release() {
        fogSpriteCache.values.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        fogSpriteCache.clear()
        cachedSkyShader = null
        cachedMoonShader = null
        cachedHazeShader = null
    }

    internal fun fogSpriteCacheSize(): Int = fogSpriteCache.size

    private fun getOrCreateFogSprite(warmTint: Boolean): Bitmap {
        val existing = fogSpriteCache[warmTint]
        if (existing != null && !existing.isRecycled) return existing

        val size = FOG_SPRITE_SIZE_PX
        val center = size * 0.5f
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val spriteCanvas = Canvas(bmp)
        val colors = if (warmTint) {
            intArrayOf(
                Color.argb(255, 224, 234, 246),
                Color.argb(107, 204, 218, 236),
                Color.argb(0, 204, 218, 236),
            )
        } else {
            intArrayOf(
                Color.argb(255, 210, 224, 242),
                Color.argb(107, 188, 206, 228),
                Color.argb(0, 188, 206, 228),
            )
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center,
                center,
                center,
                colors,
                fogGradientStopsPuff,
                Shader.TileMode.CLAMP,
            )
        }
        spriteCanvas.drawCircle(center, center, center, paint)
        fogSpriteCache[warmTint] = bmp
        return bmp
    }

    private fun syncSlot(index: Int, spec: SeasonalSlotConfig, sizeChanged: Boolean) {
        val runtime = slots[index]
        val typeChanged = runtime.type != spec.type
        runtime.type = spec.type
        runtime.params = spec.params

        if (typeChanged) {
            runtime.particles.clear()
            runtime.bolts.clear()
            runtime.fogBanks.clear()
            runtime.flashAlpha = 0f
            runtime.nextBoltTimer = 0.7f + Random.nextFloat() * 1.2f
        }

        if (spec.type == SeasonalWeatherType.NONE || spec.type == SeasonalWeatherType.LIGHTNING) {
            runtime.particles.clear()
            runtime.fogBanks.clear()
            return
        }

        if (spec.type == SeasonalWeatherType.FOG) {
            runtime.particles.clear()
            if (runtime.fogBanks.isEmpty()) {
                createFogBanks(runtime.fogBanks)
            } else if (sizeChanged) {
                val w = widthPx.toFloat()
                val h = heightPx.toFloat()
                runtime.fogBanks.forEachIndexed { idx, bank ->
                    val scale = 0.28f + ((idx * 37) % 34) / 100f
                    bank.radiusX = w * scale
                    bank.radiusY = h * (0.14f + ((idx * 23) % 18) / 100f)
                }
            }
            return
        }

        runtime.fogBanks.clear()
        val targetCount = when (spec.type) {
            SeasonalWeatherType.SNOW -> spec.paramValue("density").roundToInt().coerceIn(10, 500)
            SeasonalWeatherType.RAIN -> spec.paramValue("density").roundToInt().coerceIn(20, 750)
            SeasonalWeatherType.LEAVES -> spec.paramValue("count").roundToInt().coerceIn(10, 220)
            else -> 0
        }

        while (runtime.particles.size < targetCount) {
            runtime.particles.add(createParticle(spec.type, spawnAtTop = false))
        }
        while (runtime.particles.size > targetCount) {
            runtime.particles.removeAt(runtime.particles.lastIndex)
        }
    }

    fun renderFrame(
        canvas: Canvas,
        backgroundBitmap: Bitmap?,
        dtSec: Float,
        elapsedSec: Float,
    ) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        if (w <= 1f || h <= 1f) return

        val clampedDt = dtSec.coerceIn(0f, 0.05f)
        drawBackground(canvas, backgroundBitmap, w, h)
        updateAndDrawLayer(canvas, slots[0], w, h, clampedDt, elapsedSec)
        updateAndDrawLayer(canvas, slots[1], w, h, clampedDt, elapsedSec)
    }

    private fun drawBackground(canvas: Canvas, bgBitmap: Bitmap?, w: Float, h: Float) {
        if (bgBitmap == null || bgBitmap.isRecycled || bgBitmap.width <= 0 || bgBitmap.height <= 0) {
            drawDefaultLockedBackdrop(canvas, w, h)
            return
        }

        fillPaint.shader = null
        fillPaint.color = Color.rgb(0x05, 0x07, 0x0c)
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        val imgW = bgBitmap.width.toFloat()
        val imgH = bgBitmap.height.toFloat()
        val imgRatio = imgW / imgH
        val canvasRatio = w / h

        val drawW: Float
        val drawH: Float
        val offsetX: Float
        val offsetY: Float

        if (fitMode == WallpaperFitMode.COVER) {
            if (imgRatio > canvasRatio) {
                drawH = h
                drawW = h * imgRatio
                offsetX = (w - drawW) * 0.5f
                offsetY = 0f
            } else {
                drawW = w
                drawH = w / imgRatio
                offsetX = 0f
                offsetY = (h - drawH) * 0.5f
            }
        } else {
            if (imgRatio > canvasRatio) {
                drawW = w
                drawH = w / imgRatio
                offsetX = 0f
                offsetY = (h - drawH) * 0.5f
            } else {
                drawH = h
                drawW = h * imgRatio
                offsetX = (w - drawW) * 0.5f
                offsetY = 0f
            }
        }

        srcRect.set(0, 0, bgBitmap.width, bgBitmap.height)
        dstRect.set(offsetX, offsetY, offsetX + drawW, offsetY + drawH)
        canvas.drawBitmap(bgBitmap, srcRect, dstRect, bitmapPaint)
    }

    private fun drawDefaultLockedBackdrop(canvas: Canvas, w: Float, h: Float) {
        if (cachedSkyShader == null || cachedSkyWidth != w || cachedSkyHeight != h) {
            cachedSkyWidth = w
            cachedSkyHeight = h
            cachedSkyShader = LinearGradient(
                0f,
                0f,
                0f,
                h,
                intArrayOf(
                    Color.rgb(0x06, 0x09, 0x13),
                    Color.rgb(0x0f, 0x1b, 0x33),
                    Color.rgb(0x1c, 0x2d, 0x4a),
                    Color.rgb(0x0b, 0x10, 0x1d),
                ),
                floatArrayOf(0f, 0.42f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
            val moonX = w * 0.74f
            val moonY = h * 0.22f
            val glowRadius = (min(w, h) * 0.22f).coerceAtLeast(16f)
            cachedMoonShader = RadialGradient(
                moonX,
                moonY,
                glowRadius,
                intArrayOf(
                    Color.argb(115, 224, 242, 254),
                    Color.argb(31, 148, 197, 255),
                    Color.argb(0, 15, 27, 51),
                ),
                floatArrayOf(0f, 0.4f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        fillPaint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        val densityScale = max(1f, min(w, h) / 420f)
        for (s in defaultStars) {
            fillPaint.color = Color.argb(s.alpha, 226, 238, 255)
            canvas.drawCircle(s.xNorm * w, s.yNorm * h, s.radius * densityScale, fillPaint)
        }

        val moonX = w * 0.74f
        val moonY = h * 0.22f
        fillPaint.shader = cachedMoonShader
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        fillPaint.color = Color.argb(217, 240, 249, 255)
        canvas.drawCircle(moonX, moonY, min(w, h) * 0.032f, fillPaint)

        // Distant mountain ridge
        fillPaint.color = Color.rgb(0x0d, 0x16, 0x28)
        path.reset()
        path.moveTo(0f, h)
        path.lineTo(0f, h * 0.66f)
        path.lineTo(w * 0.22f, h * 0.54f)
        path.lineTo(w * 0.46f, h * 0.65f)
        path.lineTo(w * 0.72f, h * 0.50f)
        path.lineTo(w, h * 0.62f)
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, fillPaint)

        // Foreground alpine ridge
        fillPaint.color = Color.rgb(0x07, 0x0b, 0x14)
        path.reset()
        path.moveTo(0f, h)
        path.lineTo(0f, h * 0.76f)
        path.lineTo(w * 0.34f, h * 0.66f)
        path.lineTo(w * 0.65f, h * 0.77f)
        path.lineTo(w * 0.88f, h * 0.69f)
        path.lineTo(w, h * 0.74f)
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, fillPaint)
    }

    private fun updateAndDrawLayer(
        canvas: Canvas,
        slot: LayerRuntime,
        w: Float,
        h: Float,
        dt: Float,
        elapsedSec: Float,
    ) {
        val type = slot.type
        if (type == SeasonalWeatherType.NONE) return
        val scaleFactor = max(0.85f, min(w, h) / 412f)

        when (type) {
            SeasonalWeatherType.SNOW -> {
                val speedMult = slot.params["speed"] ?: 1.1f
                val sizeMult = (slot.params["size"] ?: 1.1f) * scaleFactor
                val wind = (slot.params["wind"] ?: 0.4f) * 35f * scaleFactor

                fillPaint.shader = null
                for (i in 0 until slot.particles.size) {
                    val f = slot.particles[i]
                    f.y += f.vy * speedMult * scaleFactor * dt
                    f.x += (wind * f.depth + sin(elapsedSec * f.swayFreq + f.phase) * f.swayAmp * scaleFactor) * dt

                    if (f.y > h + 18f * scaleFactor) {
                        f.y = -15f * scaleFactor
                        f.x = Random.nextFloat() * (w + 100f) - 50f
                    }
                    if (f.x > w + 40f * scaleFactor) f.x = -40f * scaleFactor
                    if (f.x < -40f * scaleFactor) f.x = w + 40f * scaleFactor

                    fillPaint.color = Color.argb((f.alpha * 255f).roundToInt().coerceIn(0, 255), 255, 255, 255)
                    canvas.drawCircle(f.x, f.y, f.radius * sizeMult, fillPaint)
                }
            }

            SeasonalWeatherType.RAIN -> {
                val speedMult = slot.params["speed"] ?: 1.3f
                val streakLen = (slot.params["length"] ?: 26f) * scaleFactor
                val angleRad = ((slot.params["windAngle"] ?: -8f) * PI / 180.0).toFloat()
                val sinA = sin(angleRad)
                val cosA = cos(angleRad)

                for (i in 0 until slot.particles.size) {
                    val r = slot.particles[i]
                    val velocity = r.vy * speedMult * scaleFactor
                    r.x += sinA * velocity * dt
                    r.y += cosA * velocity * dt

                    if (r.y > h + streakLen) {
                        r.y = -streakLen - Random.nextFloat() * 40f
                        r.x = Random.nextFloat() * (w + 200f) - 100f
                    }
                    if (r.x > w + 100f) r.x = -100f
                    if (r.x < -100f) r.x = w + 100f

                    val len = streakLen * r.depth
                    strokePaint.color = Color.argb((r.alpha * 255f).roundToInt().coerceIn(0, 255), 196, 224, 255)
                    strokePaint.strokeWidth = r.strokeWidth * scaleFactor
                    canvas.drawLine(r.x, r.y, r.x - sinA * len, r.y - cosA * len, strokePaint)
                }
            }

            SeasonalWeatherType.LIGHTNING -> {
                val freq = slot.params["frequency"] ?: 4f
                val brightness = slot.params["brightness"] ?: 1.0f
                val complexity = (slot.params["complexity"] ?: 3f).roundToInt()
                val skyGlow = slot.params["skyGlow"] ?: 0.45f

                slot.nextBoltTimer -= dt
                if (slot.nextBoltTimer <= 0f) {
                    spawnLightningBolt(slot, w, h, complexity)
                    val baseInterval = max(0.45f, (11f - freq) * 0.55f)
                    slot.nextBoltTimer = baseInterval * (0.45f + Random.nextFloat() * 1.1f)
                }

                if (slot.flashAlpha > 0.01f && skyGlow > 0f) {
                    val flashAlphaByte = (slot.flashAlpha * skyGlow * 0.65f * 255f)
                        .roundToInt()
                        .coerceIn(0, 255)
                    fillPaint.shader = RadialGradient(
                        w * 0.5f,
                        h * 0.15f,
                        max(w, h) * 0.85f,
                        Color.argb(flashAlphaByte, 216, 232, 255),
                        Color.argb(0, 147, 197, 253),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, 0f, w, h, fillPaint)
                    fillPaint.shader = null
                    slot.flashAlpha *= 0.04f.pow(dt)
                }

                for (b in slot.bolts.lastIndex downTo 0) {
                    val bolt = slot.bolts[b]
                    bolt.life -= dt
                    if (bolt.life <= 0f) {
                        slot.bolts.removeAt(b)
                        continue
                    }

                    val alpha = min(1f, (bolt.life / bolt.maxLife) * 1.4f) * brightness
                    val outerAlpha = (alpha * 0.45f * 255f).roundToInt().coerceIn(0, 255)
                    val coreAlpha = (min(1f, alpha) * 255f).roundToInt().coerceIn(0, 255)

                    for (seg in bolt.segments) {
                        val isMain = seg.depth == 0
                        strokePaint.color = Color.argb(outerAlpha, 125, 211, 252)
                        strokePaint.strokeWidth = (if (isMain) 7f else 3.5f) * scaleFactor
                        canvas.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, strokePaint)

                        strokePaint.color = Color.argb(coreAlpha, 255, 255, 255)
                        strokePaint.strokeWidth = (if (isMain) 2.4f else 1.1f) * scaleFactor
                        canvas.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, strokePaint)
                    }
                }
            }

            SeasonalWeatherType.LEAVES -> {
                val speedMult = slot.params["speed"] ?: 1.0f
                val swayMult = slot.params["sway"] ?: 1.2f
                val sizeMult = (slot.params["size"] ?: 1.1f) * scaleFactor

                fillPaint.shader = null
                for (i in 0 until slot.particles.size) {
                    val lf = slot.particles[i]
                    lf.y += lf.vy * speedMult * scaleFactor * dt
                    lf.x += (lf.vxBase * scaleFactor + sin(elapsedSec * lf.swayFreq * swayMult + lf.phase) * lf.swayAmp * swayMult * scaleFactor) * dt
                    lf.rot += lf.rotSpeed * swayMult * dt
                    lf.flipPhase += lf.flipSpeed * dt

                    if (lf.y > h + 32f * scaleFactor) {
                        lf.y = -25f * scaleFactor
                        lf.x = Random.nextFloat() * (w + 120f) - 60f
                    }
                    if (lf.x > w + 50f * scaleFactor) lf.x = -50f * scaleFactor
                    if (lf.x < -50f * scaleFactor) lf.x = w + 50f * scaleFactor

                    val sz = lf.radius * sizeMult
                    val flipScaleY = 0.35f + 0.65f * abs(cos(lf.flipPhase))

                    canvas.save()
                    canvas.translate(lf.x, lf.y)
                    canvas.rotate((lf.rot * 180f / PI.toFloat()))
                    canvas.scale(1f, flipScaleY)

                    fillPaint.color = lf.colorInt
                    path.reset()
                    path.moveTo(0f, -sz)
                    path.quadTo(sz * 0.95f, -sz * 0.25f, 0f, sz)
                    path.quadTo(-sz * 0.95f, -sz * 0.25f, 0f, -sz)
                    path.close()
                    canvas.drawPath(path, fillPaint)

                    strokePaint.color = Color.argb(90, 60, 20, 5)
                    strokePaint.strokeWidth = 0.8f * scaleFactor
                    canvas.drawLine(0f, -sz * 0.7f, 0f, sz * 0.95f, strokePaint)

                    canvas.restore()
                }
            }

            SeasonalWeatherType.FOG -> {
                val density = slot.params["density"] ?: 0.55f
                val driftSpeed = slot.params["speed"] ?: 0.8f
                val coverage = slot.params["height"] ?: 0.65f
                val turbulence = slot.params["turbulence"] ?: 1.0f

                if (slot.fogBanks.isEmpty()) {
                    createFogBanks(slot.fogBanks)
                }

                val hazeTop = max(0f, h * (1f - min(1.0f, coverage * 1.15f)))
                if (cachedHazeShader == null ||
                    cachedHazeWidth != w ||
                    cachedHazeHeight != h ||
                    cachedHazeDensity != density ||
                    cachedHazeCoverage != coverage
                ) {
                    cachedHazeWidth = w
                    cachedHazeHeight = h
                    cachedHazeDensity = density
                    cachedHazeCoverage = coverage
                    cachedHazeTop = hazeTop
                    hazeGradientColors[0] = Color.argb(0, 203, 218, 236)
                    hazeGradientColors[1] = Color.argb(
                        (density * 0.22f * 255f).roundToInt().coerceIn(0, 255),
                        198,
                        214,
                        234,
                    )
                    hazeGradientColors[2] = Color.argb(
                        (density * 0.48f * 255f).roundToInt().coerceIn(0, 255),
                        212,
                        224,
                        240,
                    )
                    cachedHazeShader = LinearGradient(
                        0f,
                        hazeTop,
                        0f,
                        h,
                        hazeGradientColors,
                        fogGradientStopsHaze,
                        Shader.TileMode.CLAMP,
                    )
                }
                fillPaint.shader = cachedHazeShader
                canvas.drawRect(0f, cachedHazeTop, w, h, fillPaint)
                fillPaint.shader = null

                val warmSprite = getOrCreateFogSprite(warmTint = true)
                val coolSprite = getOrCreateFogSprite(warmTint = false)

                val baseDriftPx = 38f * driftSpeed * scaleFactor
                for (bank in slot.fogBanks) {
                    bank.x += baseDriftPx * bank.speedFactor * dt
                    val wrapMargin = computeFogWrapMarginPx(
                        radiusX = bank.radiusX,
                        swirlAmpX = bank.swirlAmpX,
                        turbulence = turbulence,
                        scaleFactor = scaleFactor,
                    )
                    if (bank.x > w + wrapMargin) {
                        bank.x -= (w + wrapMargin * 2f)
                    } else if (bank.x < -wrapMargin) {
                        bank.x += (w + wrapMargin * 2f)
                    }

                    val swirlX = sin(elapsedSec * bank.swirlFreq * turbulence + bank.phase) *
                        bank.swirlAmpX * turbulence * scaleFactor
                    val swirlY = cos(elapsedSec * bank.swirlFreq * 0.85f * turbulence + bank.phase) *
                        bank.swirlAmpY * turbulence * scaleFactor

                    val anchorY = h - (1f - bank.yRatio) * (h * coverage * 1.08f)
                    val cx = bank.x + swirlX
                    val cy = anchorY + swirlY

                    val alphaCenter = min(0.75f, density * bank.alphaWeight)
                    fogBitmapPaint.alpha = (alphaCenter * 255f).roundToInt().coerceIn(0, 255)
                    dstRect.set(
                        cx - bank.radiusX,
                        cy - bank.radiusY,
                        cx + bank.radiusX,
                        cy + bank.radiusY,
                    )
                    canvas.drawBitmap(
                        if (bank.warmTint) warmSprite else coolSprite,
                        fogSrcRect,
                        dstRect,
                        fogBitmapPaint,
                    )
                }
            }
        }
    }

    private fun createParticle(type: String, spawnAtTop: Boolean): Particle {
        val w = widthPx.toFloat().coerceAtLeast(320f)
        val h = heightPx.toFloat().coerceAtLeast(640f)
        val x = Random.nextFloat() * (w + 160f) - 80f
        val y = if (spawnAtTop) (-20f - Random.nextFloat() * 80f) else (Random.nextFloat() * h)

        return when (type) {
            SeasonalWeatherType.SNOW -> {
                val depth = 0.4f + Random.nextFloat() * 0.8f
                Particle(
                    x = x,
                    y = y,
                    depth = depth,
                    radius = (1.5f + Random.nextFloat() * 2.8f) * depth,
                    vy = (28f + Random.nextFloat() * 48f) * depth,
                    swayAmp = 12f + Random.nextFloat() * 24f,
                    swayFreq = 0.8f + Random.nextFloat() * 1.6f,
                    phase = Random.nextFloat() * (PI * 2f).toFloat(),
                    alpha = 0.45f + depth * 0.45f,
                )
            }
            SeasonalWeatherType.RAIN -> {
                val depth = 0.5f + Random.nextFloat() * 0.7f
                Particle(
                    x = x,
                    y = y,
                    depth = depth,
                    vy = (560f + Random.nextFloat() * 380f) * depth,
                    alpha = 0.25f + depth * 0.42f,
                    strokeWidth = 0.9f + depth * 0.9f,
                )
            }
            SeasonalWeatherType.LEAVES -> {
                val depth = 0.55f + Random.nextFloat() * 0.65f
                Particle(
                    x = x,
                    y = y,
                    depth = depth,
                    radius = (7f + Random.nextFloat() * 8f) * depth,
                    vy = (38f + Random.nextFloat() * 52f) * depth,
                    vxBase = (Random.nextFloat() - 0.5f) * 28f,
                    swayAmp = 28f + Random.nextFloat() * 48f,
                    swayFreq = 1.0f + Random.nextFloat() * 1.4f,
                    phase = Random.nextFloat() * (PI * 2f).toFloat(),
                    rot = Random.nextFloat() * (PI * 2f).toFloat(),
                    rotSpeed = (Random.nextFloat() - 0.5f) * 3.5f,
                    flipPhase = Random.nextFloat() * (PI * 2f).toFloat(),
                    flipSpeed = 2.0f + Random.nextFloat() * 3.0f,
                    colorInt = leafColors[Random.nextInt(leafColors.size)],
                )
            }
            else -> Particle(x = x, y = y, depth = 1f)
        }
    }

    private fun createFogBanks(out: MutableList<FogBank>) {
        val w = widthPx.toFloat().coerceAtLeast(320f)
        val h = heightPx.toFloat().coerceAtLeast(640f)
        val count = 16
        for (i in 0 until count) {
            val layerRatio = i.toFloat() / (count - 1).toFloat()
            val radiusX = w * (0.28f + Random.nextFloat() * 0.34f)
            val radiusY = h * (0.14f + Random.nextFloat() * 0.18f)
            out.add(
                FogBank(
                    x = Random.nextFloat() * (w + radiusX * 2f) - radiusX,
                    yRatio = 0.18f + layerRatio * 0.80f,
                    radiusX = radiusX,
                    radiusY = radiusY,
                    speedFactor = (0.45f + layerRatio * 0.85f) * (if (i % 5 == 0) -0.55f else 1f),
                    phase = Random.nextFloat() * (PI * 2f).toFloat(),
                    swirlFreq = 0.25f + Random.nextFloat() * 0.45f,
                    swirlAmpX = 18f + Random.nextFloat() * 34f,
                    swirlAmpY = 8f + Random.nextFloat() * 18f,
                    alphaWeight = 0.28f + layerRatio * 0.32f,
                    warmTint = i % 3 == 0,
                ),
            )
        }
    }

    private fun spawnLightningBolt(slot: LayerRuntime, w: Float, h: Float, complexity: Int) {
        val startX = w * (0.15f + Random.nextFloat() * 0.7f)
        val startY = 0f
        val endY = h * (0.48f + Random.nextFloat() * 0.34f)
        val endX = startX + (Random.nextFloat() - 0.5f) * (w * 0.25f)
        val segments = mutableListOf<BoltSegment>()

        fun buildBranch(x1: Float, y1: Float, x2: Float, y2: Float, displace: Float, depth: Int) {
            if (displace < 4f || depth > 6) {
                segments.add(BoltSegment(x1, y1, x2, y2, depth))
                return
            }
            val midX = (x1 + x2) * 0.5f + (Random.nextFloat() - 0.5f) * displace
            val midY = (y1 + y2) * 0.5f
            buildBranch(x1, y1, midX, midY, displace * 0.52f, depth)
            buildBranch(midX, midY, x2, y2, displace * 0.52f, depth)

            if (depth < complexity && Random.nextFloat() < 0.36f) {
                val forkAngle = (Random.nextFloat() - 0.5f) * 1.25f
                val branchLen = (y2 - y1) * (0.55f + Random.nextFloat() * 0.45f)
                val bx = midX + sin(forkAngle) * branchLen * 0.85f
                val by = midY + cos(forkAngle) * branchLen
                buildBranch(midX, midY, bx, by, displace * 0.45f, depth + 1)
            }
        }

        buildBranch(startX, startY, endX, endY, 110f * max(0.8f, min(w, h) / 412f), 0)
        slot.bolts.add(
            LightningBolt(
                segments = segments,
                life = 0.28f + Random.nextFloat() * 0.16f,
                maxLife = 0.38f,
            ),
        )
        slot.flashAlpha = 0.85f
    }
}
