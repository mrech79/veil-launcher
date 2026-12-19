package com.example.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.SeasonalAtmospherePreset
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
    private var atmospherePreset: String = SeasonalAtmospherePreset.NONE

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
    private var cachedSkyPreset: String = SeasonalAtmospherePreset.NONE
    private var cachedSkyBaseColor: Int = Color.rgb(0x0f, 0x1b, 0x33)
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

        internal fun skyPaletteForPreset(preset: String): IntArray = when (preset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> intArrayOf(
                Color.rgb(0x1E, 0x67, 0xC8),
                Color.rgb(0x52, 0xA8, 0xEB),
                Color.rgb(0xB8, 0xE1, 0xFC),
                Color.rgb(0x78, 0xAC, 0xCF),
            )
            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> intArrayOf(
                Color.rgb(0x59, 0x68, 0x7D),
                Color.rgb(0x88, 0x99, 0xAE),
                Color.rgb(0xBD, 0xC8, 0xD6),
                Color.rgb(0x6C, 0x7B, 0x8F),
            )
            SeasonalAtmospherePreset.OVERCAST_PRE_STORM -> intArrayOf(
                Color.rgb(0x16, 0x1B, 0x24),
                Color.rgb(0x27, 0x30, 0x3C),
                Color.rgb(0x64, 0x72, 0x80),
                Color.rgb(0x1E, 0x26, 0x30),
            )
            SeasonalAtmospherePreset.FOG -> intArrayOf(
                Color.rgb(0x6B, 0x78, 0x88),
                Color.rgb(0x9C, 0xA8, 0xB6),
                Color.rgb(0xCD, 0xD6, 0xDF),
                Color.rgb(0x8A, 0x97, 0xA6),
            )
            SeasonalAtmospherePreset.DUSK_DAWN -> intArrayOf(
                Color.rgb(0x12, 0x1A, 0x38),
                Color.rgb(0x45, 0x32, 0x54),
                Color.rgb(0xEC, 0x7C, 0x28),
                Color.rgb(0xFF, 0xB3, 0x47),
            )
            SeasonalAtmospherePreset.RAIN -> intArrayOf(
                Color.rgb(0x1A, 0x25, 0x35),
                Color.rgb(0x2D, 0x3C, 0x51),
                Color.rgb(0x41, 0x53, 0x6B),
                Color.rgb(0x19, 0x24, 0x33),
            )
            SeasonalAtmospherePreset.THUNDERSTORM -> intArrayOf(
                Color.rgb(0x0B, 0x11, 0x1D),
                Color.rgb(0x18, 0x24, 0x36),
                Color.rgb(0x26, 0x34, 0x4A),
                Color.rgb(0x0C, 0x13, 0x1E),
            )
            SeasonalAtmospherePreset.SNOW -> intArrayOf(
                Color.rgb(0x1F, 0x2F, 0x46),
                Color.rgb(0x47, 0x5D, 0x7A),
                Color.rgb(0x88, 0x9F, 0xBD),
                Color.rgb(0x27, 0x36, 0x4D),
            )
            SeasonalAtmospherePreset.CLEAR_NIGHT -> intArrayOf(
                Color.rgb(0x04, 0x07, 0x11),
                Color.rgb(0x0A, 0x15, 0x2A),
                Color.rgb(0x1A, 0x2C, 0x4B),
                Color.rgb(0x08, 0x0E, 0x1A),
            )
            else -> intArrayOf(
                Color.rgb(0x06, 0x09, 0x13),
                Color.rgb(0x0f, 0x1b, 0x33),
                Color.rgb(0x1c, 0x2d, 0x4a),
                Color.rgb(0x0b, 0x10, 0x1d),
            )
        }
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
        atmospherePreset = if (config.dynamicWeatherEnabled) {
            config.atmospherePreset
        } else {
            SeasonalAtmospherePreset.NONE
        }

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

    internal fun activeAtmospherePreset(): String = atmospherePreset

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
        val hasCustomPhoto = backgroundBitmap != null && !backgroundBitmap.isRecycled &&
            backgroundBitmap.width > 0 && backgroundBitmap.height > 0
        drawBackground(canvas, backgroundBitmap, w, h)
        drawAtmosphereGradingOverlay(canvas, w, h, hasCustomPhoto = hasCustomPhoto, elapsedSec = elapsedSec)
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
        if (cachedSkyShader == null || cachedSkyWidth != w || cachedSkyHeight != h || cachedSkyPreset != atmospherePreset) {
            cachedSkyWidth = w
            cachedSkyHeight = h
            cachedSkyPreset = atmospherePreset
            val skyColors = skyPaletteForPreset(atmospherePreset)
            cachedSkyBaseColor = skyColors[1]
            cachedSkyShader = LinearGradient(
                0f,
                0f,
                0f,
                h,
                skyColors,
                floatArrayOf(0f, 0.42f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
            val isDayScene = atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY ||
                atmospherePreset == SeasonalAtmospherePreset.CLOUDY_OVERCAST
            val moonX = if (isDayScene) w * 0.80f else w * 0.74f
            val moonY = if (isDayScene) h * 0.16f else h * 0.22f
            val glowRadius = (min(w, h) * if (isDayScene) 0.36f else 0.22f).coerceAtLeast(16f)
            val orbColors = if (atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY) {
                intArrayOf(
                    Color.argb(185, 255, 249, 214),
                    Color.argb(72, 255, 232, 168),
                    Color.argb(0, 82, 168, 235),
                )
            } else {
                intArrayOf(
                    Color.argb(115, 224, 242, 254),
                    Color.argb(31, 148, 197, 255),
                    Color.argb(0, 15, 27, 51),
                )
            }
            cachedMoonShader = RadialGradient(
                moonX,
                moonY,
                glowRadius,
                orbColors,
                floatArrayOf(0f, 0.4f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawColor(cachedSkyBaseColor)
        fillPaint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        fillPaint.shader = null

        val showNightElements = atmospherePreset == SeasonalAtmospherePreset.NONE ||
            atmospherePreset == SeasonalAtmospherePreset.CLEAR_NIGHT

        if (showNightElements) {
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
        } else if (atmospherePreset == SeasonalAtmospherePreset.CLEAR_DAY) {
            fillPaint.shader = cachedMoonShader
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            fillPaint.shader = null
        }

        // Distant mountain ridge
        fillPaint.color = when (atmospherePreset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> Color.rgb(0x28, 0x4E, 0x6E)
            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> Color.rgb(0x3D, 0x4B, 0x5C)
            SeasonalAtmospherePreset.RAIN -> Color.rgb(0x16, 0x22, 0x30)
            SeasonalAtmospherePreset.THUNDERSTORM -> Color.rgb(0x0D, 0x14, 0x20)
            SeasonalAtmospherePreset.SNOW -> Color.rgb(0x30, 0x42, 0x5A)
            else -> Color.rgb(0x0d, 0x16, 0x28)
        }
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
        fillPaint.color = when (atmospherePreset) {
            SeasonalAtmospherePreset.CLEAR_DAY -> Color.rgb(0x17, 0x33, 0x2E)
            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> Color.rgb(0x23, 0x30, 0x3D)
            SeasonalAtmospherePreset.RAIN -> Color.rgb(0x0D, 0x15, 0x20)
            SeasonalAtmospherePreset.THUNDERSTORM -> Color.rgb(0x06, 0x0A, 0x12)
            SeasonalAtmospherePreset.SNOW -> Color.rgb(0x1D, 0x2B, 0x3E)
            else -> Color.rgb(0x07, 0x0b, 0x14)
        }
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

    private fun drawAtmosphereGradingOverlay(
        canvas: Canvas,
        w: Float,
        h: Float,
        hasCustomPhoto: Boolean,
        elapsedSec: Float,
    ) {
        when (atmospherePreset) {
            SeasonalAtmospherePreset.NONE -> return

            SeasonalAtmospherePreset.CLEAR_DAY -> {
                // Bright daytime sun glow + animated sunbeams & subtle water sparkle
                val sunOriginX = w * 0.86f
                val sunOriginY = h * 0.10f
                val beamRadius = max(w, h) * 0.78f
                fillPaint.shader = RadialGradient(
                    sunOriginX,
                    sunOriginY,
                    beamRadius,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 108 else 118, 255, 248, 210),
                        Color.argb(if (hasCustomPhoto) 52 else 56, 255, 229, 162),
                        Color.argb(0, 255, 244, 210),
                    ),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null

                // Multi-shaft soft golden sunbeams
                val beamShift = sin(elapsedSec * 0.35f) * (w * 0.018f)
                fillPaint.color = Color.argb(if (hasCustomPhoto) 32 else 36, 255, 249, 222)
                path.reset()
                path.moveTo(sunOriginX, 0f)
                path.lineTo(w, 0f)
                path.lineTo(w * 0.36f + beamShift, h * 0.82f)
                path.lineTo(w * 0.14f + beamShift, h * 0.68f)
                path.close()
                canvas.drawPath(path, fillPaint)

                val beamShift2 = cos(elapsedSec * 0.28f) * (w * 0.014f)
                fillPaint.color = Color.argb(if (hasCustomPhoto) 22 else 26, 255, 244, 204)
                path.reset()
                path.moveTo(sunOriginX * 0.88f, 0f)
                path.lineTo(w * 0.94f, 0f)
                path.lineTo(w * 0.64f + beamShift2, h * 0.76f)
                path.lineTo(w * 0.48f + beamShift2, h * 0.70f)
                path.close()
                canvas.drawPath(path, fillPaint)

                // Subtle sunlit highlight band across lower water/reflection plane
                fillPaint.shader = LinearGradient(
                    0f,
                    h * 0.60f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(0, 255, 244, 200),
                        Color.argb(if (hasCustomPhoto) 34 else 28, 255, 236, 179),
                        Color.argb(if (hasCustomPhoto) 18 else 14, 186, 230, 253),
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, h * 0.60f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.CLOUDY_OVERCAST -> {
                // Cool diffused slate overcast sky wash & muted water reflections
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 104 else 48, 176, 190, 208),
                        Color.argb(if (hasCustomPhoto) 68 else 32, 132, 148, 168),
                        Color.argb(if (hasCustomPhoto) 82 else 38, 88, 104, 126),
                    ),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.OVERCAST_PRE_STORM -> {
                // Brooding dark grey cloud canopy across upper 60-70% with slightly lighter horizon break
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 212 else 172, 18, 23, 31),
                        Color.argb(if (hasCustomPhoto) 186 else 148, 30, 38, 48),
                        Color.argb(if (hasCustomPhoto) 142 else 110, 44, 54, 66),
                        Color.argb(if (hasCustomPhoto) 76 else 56, 118, 132, 146),
                        Color.argb(if (hasCustomPhoto) 104 else 72, 28, 36, 46),
                    ),
                    floatArrayOf(0f, 0.34f, 0.64f, 0.82f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.FOG -> {
                // Soft low-visibility grey-white mist veil
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 32 else 20, 205, 214, 224),
                        Color.argb(if (hasCustomPhoto) 88 else 56, 212, 220, 228),
                        Color.argb(if (hasCustomPhoto) 128 else 86, 200, 210, 220),
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.DUSK_DAWN -> {
                // Deep slate/indigo upper sky transitioning to vivid warm amber/golden-orange horizon glow
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 178 else 112, 14, 22, 48),
                        Color.argb(if (hasCustomPhoto) 148 else 88, 34, 39, 75),
                        Color.argb(if (hasCustomPhoto) 136 else 84, 126, 60, 74),
                        Color.argb(if (hasCustomPhoto) 192 else 148, 236, 119, 34),
                        Color.argb(if (hasCustomPhoto) 204 else 164, 255, 174, 66),
                    ),
                    floatArrayOf(0f, 0.28f, 0.56f, 0.80f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null

                // Warm amber-lit cloud undersides beneath deep dusk clouds
                val drift = sin(elapsedSec * 0.18f) * w * 0.05f
                for (i in 0 until 4) {
                    val cx = w * (0.15f + i * 0.25f) + drift * (if (i % 2 == 0) 1f else -0.7f)
                    val cy = h * (0.24f + (i % 2) * 0.14f)
                    val rx = w * 0.34f
                    val ry = h * 0.075f
                    fillPaint.color = Color.argb(if (hasCustomPhoto) 136 else 118, 252, 152, 62)
                    canvas.drawOval(cx - rx, cy - ry * 0.4f, cx + rx, cy + ry * 1.15f, fillPaint)
                    fillPaint.color = Color.argb(if (hasCustomPhoto) 142 else 118, 34, 40, 68)
                    canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry * 0.6f, fillPaint)
                }
            }

            SeasonalAtmospherePreset.RAIN -> {
                // Darkened storm-slate sky & wet reflective water grading
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 132 else 66, 14, 24, 44),
                        Color.argb(if (hasCustomPhoto) 88 else 42, 26, 40, 62),
                        Color.argb(if (hasCustomPhoto) 118 else 56, 12, 22, 38),
                    ),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.THUNDERSTORM -> {
                // Deep dark storm mood before lightning flashes illuminate the frame
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 168 else 98, 6, 10, 20),
                        Color.argb(if (hasCustomPhoto) 124 else 68, 13, 21, 36),
                        Color.argb(if (hasCustomPhoto) 152 else 88, 5, 9, 17),
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.SNOW -> {
                // Crisp alpine frost sky & cool wintry reflection tint
                fillPaint.shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h,
                    intArrayOf(
                        Color.argb(if (hasCustomPhoto) 88 else 42, 180, 208, 238),
                        Color.argb(if (hasCustomPhoto) 54 else 24, 146, 176, 214),
                        Color.argb(if (hasCustomPhoto) 76 else 36, 204, 220, 240),
                    ),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, fillPaint)
                fillPaint.shader = null
            }

            SeasonalAtmospherePreset.CLEAR_NIGHT -> {
                if (hasCustomPhoto) {
                    // Deep nocturnal indigo/navy color shift turning daylight photography into starry night silhouettes
                    fillPaint.shader = LinearGradient(
                        0f,
                        0f,
                        0f,
                        h,
                        intArrayOf(
                            Color.argb(176, 4, 9, 24),
                            Color.argb(128, 10, 20, 44),
                            Color.argb(156, 4, 8, 18),
                        ),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, 0f, w, h, fillPaint)
                    fillPaint.shader = null

                    // Twinkling upper-sky starfield
                    val densityScale = max(1f, min(w, h) / 420f)
                    for (i in defaultStars.indices) {
                        val s = defaultStars[i]
                        val twinkle = 0.65f + 0.35f * sin(elapsedSec * 1.4f + i * 0.9f)
                        val alpha = (s.alpha * 0.78f * twinkle).roundToInt().coerceIn(20, 235)
                        fillPaint.color = Color.argb(alpha, 226, 240, 255)
                        canvas.drawCircle(
                            s.xNorm * w,
                            s.yNorm * h * 0.56f,
                            s.radius * densityScale,
                            fillPaint,
                        )
                    }

                    // Soft moon halo + crisp lunar orb
                    val moonX = w * 0.78f
                    val moonY = h * 0.18f
                    fillPaint.shader = RadialGradient(
                        moonX,
                        moonY,
                        min(w, h) * 0.28f,
                        intArrayOf(
                            Color.argb(104, 224, 242, 254),
                            Color.argb(34, 148, 197, 255),
                            Color.argb(0, 10, 18, 36),
                        ),
                        floatArrayOf(0f, 0.38f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, 0f, w, h, fillPaint)
                    fillPaint.shader = null

                    fillPaint.color = Color.argb(205, 240, 249, 255)
                    canvas.drawCircle(moonX, moonY, min(w, h) * 0.024f, fillPaint)

                    // Subtle silver moonlight shimmer across lower water horizon
                    val shimmerAlpha = (26 + (sin(elapsedSec * 1.2f) * 8f)).roundToInt().coerceIn(14, 42)
                    fillPaint.shader = LinearGradient(
                        moonX,
                        h * 0.62f,
                        moonX,
                        h * 0.96f,
                        intArrayOf(
                            Color.argb(0, 186, 220, 255),
                            Color.argb(shimmerAlpha, 200, 228, 255),
                            Color.argb(0, 14, 28, 56),
                        ),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(moonX - w * 0.12f, h * 0.62f, moonX + w * 0.12f, h * 0.96f, fillPaint)
                    fillPaint.shader = null
                } else {
                    // Soft subtle horizon twilight glow on default starry night scene
                    fillPaint.shader = LinearGradient(
                        0f,
                        h * 0.55f,
                        0f,
                        h * 0.85f,
                        intArrayOf(
                            Color.argb(0, 180, 118, 74),
                            Color.argb(38, 186, 122, 76),
                            Color.argb(0, 10, 16, 30),
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, h * 0.55f, w, h * 0.85f, fillPaint)
                    fillPaint.shader = null
                }
            }
        }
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
