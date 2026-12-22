package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.ui.theme.AdaptiveContrastState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Attenuation multipliers applied to Storm lightning flashes under Adaptive Night Contrast
 * (<15% screen brightness or Bedtime / Extra Dim / Night Display modes).
 */
data class StormNightAttenuation(
    val boltGain: Float = 1f,
    val skyFlashGain: Float = 1f,
    val dropletFlashGain: Float = 1f,
) {
    val isSuppressed: Boolean
        get() = boltGain <= 0.001f && skyFlashGain <= 0.001f && dropletFlashGain <= 0.001f

    companion object {
        val FULL = StormNightAttenuation(1f, 1f, 1f)
        val SUPPRESSED = StormNightAttenuation(0f, 0f, 0f)
    }
}

/**
 * Evaluates Adaptive Night Contrast attenuation for behind-glass Storm lightning so Bedtime Mode
 * suppresses bright flashes completely and <15% brightness heavily dims flashes for eye comfort.
 */
object StormLightningRules {
    private const val LOW_BRIGHTNESS_CUTOFF = 0.15f

    fun computeNightAttenuation(adaptive: AdaptiveContrastState): StormNightAttenuation =
        computeNightAttenuation(
            isLowBrightness = adaptive.isLowBrightness,
            isDimOrBedtime = adaptive.isDimOrBedtime,
            brightnessFraction = adaptive.brightnessFraction,
            adaptiveNightContrastEnabled = adaptive.adaptiveNightContrastEnabled,
        )

    fun computeNightAttenuation(
        isLowBrightness: Boolean,
        isDimOrBedtime: Boolean,
        brightnessFraction: Float,
        adaptiveNightContrastEnabled: Boolean = true,
    ): StormNightAttenuation {
        if (!adaptiveNightContrastEnabled) return StormNightAttenuation.FULL
        if (isDimOrBedtime) return StormNightAttenuation.SUPPRESSED

        val safeBrightness = if (brightnessFraction.isFinite()) {
            brightnessFraction.coerceIn(0f, 1f)
        } else {
            1f
        }
        val lowActive = isLowBrightness || safeBrightness < LOW_BRIGHTNESS_CUTOFF
        if (!lowActive) return StormNightAttenuation.FULL

        // Smoothly scale heavily dimmed lightning between 0%..15% brightness (zero harsh white glare).
        val t = (safeBrightness / LOW_BRIGHTNESS_CUTOFF).coerceIn(0f, 1f)
        return StormNightAttenuation(
            boltGain = 0.06f + 0.14f * t,
            skyFlashGain = 0.03f + 0.08f * t,
            dropletFlashGain = 0.08f + 0.14f * t,
        )
    }
}

/**
 * Instantaneous lightning state sampled after advancing [StormLightningEngine] for a frame.
 */
data class StormLightningSample(
    val boltIntensity: Float = 0f,
    val skyFlashIntensity: Float = 0f,
    val dropletFlashIntensity: Float = 0f,
    val originXNorm: Float = 0.5f,
    val originYNorm: Float = 0.12f,
    val isSecondPulse: Boolean = false,
) {
    val isVisible: Boolean
        get() = boltIntensity > 0.002f || skyFlashIntensity > 0.002f || dropletFlashIntensity > 0.002f
}

/**
 * Procedural behind-glass branching lightning generator, randomized double-flicker scheduler,
 * and zero-allocation Android Canvas renderer.
 *
 * Designed to draw **behind** the AGSL [GlassPaneRainShader] layer so rain droplets optically
 * refract the branching bolt while simultaneously receiving [dropletFlashIntensity] and
 * `(originXNorm, originYNorm)` for directional specular edge highlights.
 *
 * Timers only advance when [step] receives a positive `dtSec`, so pausing the host frame clock
 * (app backgrounded, drawer/sheet open, or screen off) freezes all storm/lightning timers cleanly.
 */
class StormLightningEngine(
    seed: Long = System.nanoTime() xor 0x5A17C3E9L,
) {
    private data class BoltSegment(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val tier: Int, // 0 = main trunk, 1 = primary branch, 2 = fine twig
        val depthFade: Float,
    )

    private val random = Random(seed)

    // Pre-allocated bolt segment buffer & reusable native drawing objects (zero per-frame GC).
    private val activeSegments = ArrayList<BoltSegment>(96)
    private val trunkPath = Path()
    private val primaryBranchPath = Path()
    private val twigPath = Path()
    private val shaderMatrix = Matrix()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }

    private val skyFlashGradient = RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(
            0xFFEAF4FF.toInt(),
            0xB2BED8FA.toInt(),
            0x448AB0E6,
            0x006A8EC8,
        ),
        floatArrayOf(0f, 0.28f, 0.64f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Randomized strike timing state (non-repetitive intervals + organic double-flicker envelope).
    private var cooldownSec: Float = nextInitialDelaySec()
    private var strikeActive: Boolean = false
    private var strikeAgeSec: Float = 0f
    private var strikeDurationSec: Float = 0.62f

    // Per-strike envelope shape parameters.
    private var pulse1PeakSec: Float = 0.026f
    private var pulse1PeakAmp: Float = 0.92f
    private var dipCenterSec: Float = 0.145f
    private var dipFloorAmp: Float = 0.14f
    private var pulse2PeakSec: Float = 0.235f
    private var pulse2PeakAmp: Float = 0.84f
    private var hasThirdMicroFlicker: Boolean = false
    private var pulse3PeakSec: Float = 0.36f
    private var pulse3PeakAmp: Float = 0.26f

    private var originXNorm: Float = 0.5f
    private var originYNorm: Float = 0.08f

    var currentSample: StormLightningSample = StormLightningSample()
        private set

    /**
     * Advances the randomized lightning timer by [dtSec] (clamped to <= 50ms) and computes the
     * current [StormLightningSample] modulated by [topLuminance] and [nightAttenuation].
     *
     * Calling with `dtSec <= 0f` preserves the current paused state without advancing any timers.
     */
    fun step(
        dtSec: Float,
        topLuminance: Float,
        nightAttenuation: StormNightAttenuation,
        masterAlpha: Float = 1f,
    ): StormLightningSample {
        val clampedDt = dtSec.coerceIn(0f, 0.05f)
        if (clampedDt > 0f) {
            if (strikeActive) {
                strikeAgeSec += clampedDt
                if (strikeAgeSec >= strikeDurationSec) {
                    strikeActive = false
                    strikeAgeSec = 0f
                    activeSegments.clear()
                    cooldownSec = nextIntervalDelaySec()
                }
            } else {
                cooldownSec -= clampedDt
                if (cooldownSec <= 0f) {
                    triggerNewStrike()
                }
            }
        }

        val safeMaster = masterAlpha.coerceIn(0f, 1f)
        if (!strikeActive || safeMaster <= 0.001f || nightAttenuation.isSuppressed) {
            currentSample = StormLightningSample(
                boltIntensity = 0f,
                skyFlashIntensity = 0f,
                dropletFlashIntensity = 0f,
                originXNorm = originXNorm,
                originYNorm = originYNorm,
                isSecondPulse = false,
            )
            return currentSample
        }

        val safeTopLuma = if (topLuminance.isFinite()) {
            topLuminance.coerceIn(0f, 1f)
        } else {
            TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        }
        val (rawBolt, rawAmbient, isSecondPulse) = evaluateDoubleFlickerEnvelope(strikeAgeSec)

        // Scale sky flash softly by topLuminance so dark night photos stay atmospheric & calm
        // while brighter skies remain crisp and legible.
        val skyLumaScale = lerp(0.46f, 1.0f, smoothstep(0.06f, 0.78f, safeTopLuma))
        val boltLumaScale = lerp(0.76f, 1.0f, smoothstep(0.05f, 0.72f, safeTopLuma))
        val dropletLumaScale = lerp(0.68f, 1.0f, smoothstep(0.05f, 0.75f, safeTopLuma))

        val effectiveBolt = (rawBolt * boltLumaScale * nightAttenuation.boltGain * safeMaster)
            .coerceIn(0f, 1f)
        val effectiveSky = (rawAmbient * skyLumaScale * nightAttenuation.skyFlashGain * safeMaster)
            .coerceIn(0f, 1f)
        val effectiveDroplet = (rawAmbient * dropletLumaScale * nightAttenuation.dropletFlashGain * safeMaster)
            .coerceIn(0f, 1f)

        currentSample = StormLightningSample(
            boltIntensity = effectiveBolt,
            skyFlashIntensity = effectiveSky,
            dropletFlashIntensity = effectiveDroplet,
            originXNorm = originXNorm,
            originYNorm = originYNorm,
            isSecondPulse = isSecondPulse,
        )
        return currentSample
    }

    /** Clears any active bolt immediately (used when leaving Storm mode). */
    fun clearActiveStrike() {
        strikeActive = false
        strikeAgeSec = 0f
        activeSegments.clear()
        cooldownSec = nextInitialDelaySec()
        currentSample = StormLightningSample()
    }

    /**
     * Draws the soft ambient sky flash and organic branching lightning bolt onto [canvas]
     * strictly **behind** the glass-pane rain layer.
     */
    fun drawBehindGlass(
        canvas: Canvas,
        width: Float,
        height: Float,
    ) {
        val sample = currentSample
        if (!sample.isVisible || width <= 1f || height <= 1f) return

        val minDim = min(width, height)
        val maxDim = max(width, height)
        val ox = width * sample.originXNorm
        val oy = height * sample.originYNorm

        // 1. Soft ambient sky flash centered near the upper-sky bolt origin, feathered smoothly.
        if (sample.skyFlashIntensity > 0.002f) {
            val skyAlpha = (sample.skyFlashIntensity * 0.44f).coerceIn(0f, 0.46f)
            val rx = maxDim * 0.76f
            val ry = max(height * 0.48f, minDim * 0.62f)
            shaderMatrix.reset()
            shaderMatrix.setScale(rx, ry)
            shaderMatrix.postTranslate(ox, oy + height * 0.06f)
            skyFlashGradient.setLocalMatrix(shaderMatrix)
            flashPaint.shader = skyFlashGradient
            flashPaint.alpha = (skyAlpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, width, height, flashPaint)
            flashPaint.shader = null
        }

        // 2. Organic branching lightning bolt rendered in 3 cohesive luminous stroke tiers.
        if (sample.boltIntensity <= 0.002f || activeSegments.isEmpty()) return

        trunkPath.reset()
        primaryBranchPath.reset()
        twigPath.reset()

        val twigScale = if (sample.isSecondPulse) 0.58f else 0.88f
        for (i in 0 until activeSegments.size) {
            val seg = activeSegments[i]
            val targetPath = when (seg.tier) {
                0 -> trunkPath
                1 -> primaryBranchPath
                else -> twigPath
            }
            targetPath.moveTo(seg.x1 * width, seg.y1 * height)
            targetPath.lineTo(seg.x2 * width, seg.y2 * height)
        }

        val scale = max(0.75f, minDim / 412f)
        val intensity = sample.boltIntensity

        // Pass A: Wide misty cloud-scatter bloom around trunk & primary forks.
        strokePaint.color = AndroidColor.argb(
            (intensity * 0.24f * 255f).roundToInt().coerceIn(0, 255),
            120,
            174,
            255,
        )
        strokePaint.strokeWidth = 14.5f * scale
        canvas.drawPath(trunkPath, strokePaint)

        strokePaint.color = AndroidColor.argb(
            (intensity * 0.16f * 255f).roundToInt().coerceIn(0, 255),
            120,
            174,
            255,
        )
        strokePaint.strokeWidth = 8.2f * scale
        canvas.drawPath(primaryBranchPath, strokePaint)

        // Pass B: Electric cyan-blue ionized corona.
        strokePaint.color = AndroidColor.argb(
            (intensity * 0.56f * 255f).roundToInt().coerceIn(0, 255),
            168,
            214,
            255,
        )
        strokePaint.strokeWidth = 5.4f * scale
        canvas.drawPath(trunkPath, strokePaint)

        strokePaint.color = AndroidColor.argb(
            (intensity * 0.44f * 255f).roundToInt().coerceIn(0, 255),
            160,
            208,
            255,
        )
        strokePaint.strokeWidth = 2.9f * scale
        canvas.drawPath(primaryBranchPath, strokePaint)

        strokePaint.color = AndroidColor.argb(
            (intensity * twigScale * 0.34f * 255f).roundToInt().coerceIn(0, 255),
            156,
            202,
            255,
        )
        strokePaint.strokeWidth = 1.6f * scale
        canvas.drawPath(twigPath, strokePaint)

        // Pass C: Razor-sharp incandescent white-blue plasma core (cools slightly faster on fade).
        val coreIntensity = intensity.pow(1.18f)
        strokePaint.color = AndroidColor.argb(
            (coreIntensity * 0.96f * 255f).roundToInt().coerceIn(0, 255),
            245,
            250,
            255,
        )
        strokePaint.strokeWidth = 2.1f * scale
        canvas.drawPath(trunkPath, strokePaint)

        strokePaint.color = AndroidColor.argb(
            (coreIntensity * 0.78f * 255f).roundToInt().coerceIn(0, 255),
            234,
            245,
            255,
        )
        strokePaint.strokeWidth = 1.15f * scale
        canvas.drawPath(primaryBranchPath, strokePaint)

        strokePaint.color = AndroidColor.argb(
            (coreIntensity * twigScale * 0.58f * 255f).roundToInt().coerceIn(0, 255),
            222,
            238,
            255,
        )
        strokePaint.strokeWidth = 0.65f * scale
        canvas.drawPath(twigPath, strokePaint)
    }

    private fun nextInitialDelaySec(): Float = 2.2f + random.nextFloat() * 2.6f

    /**
     * Non-uniform randomized inter-strike gaps so Storm never falls into a predictable loop:
     * - 20% closer cluster (2.8s..4.8s)
     * - 60% natural moderate gap (5.2s..12.8s)
     * - 20% quiet storm lull (13.2s..20.5s)
     */
    private fun nextIntervalDelaySec(): Float {
        val roll = random.nextFloat()
        return when {
            roll < 0.20f -> 2.8f + random.nextFloat() * 2.0f
            roll < 0.80f -> 5.2f + random.nextFloat() * 7.6f
            else -> 13.2f + random.nextFloat() * 7.3f
        }
    }

    private fun triggerNewStrike() {
        strikeActive = true
        strikeAgeSec = 0f

        // Randomized realistic double-flicker envelope timings.
        pulse1PeakSec = 0.018f + random.nextFloat() * 0.018f
        pulse1PeakAmp = 0.78f + random.nextFloat() * 0.22f
        dipCenterSec = pulse1PeakSec + 0.085f + random.nextFloat() * 0.055f
        dipFloorAmp = 0.09f + random.nextFloat() * 0.12f
        pulse2PeakSec = dipCenterSec + 0.055f + random.nextFloat() * 0.055f
        pulse2PeakAmp = 0.64f + random.nextFloat() * 0.34f
        hasThirdMicroFlicker = random.nextFloat() < 0.28f
        pulse3PeakSec = pulse2PeakSec + 0.105f + random.nextFloat() * 0.055f
        pulse3PeakAmp = 0.20f + random.nextFloat() * 0.16f
        strikeDurationSec = pulse2PeakSec + 0.34f + random.nextFloat() * 0.20f

        originXNorm = 0.14f + random.nextFloat() * 0.72f
        originYNorm = 0.015f + random.nextFloat() * 0.095f

        generateBranchingBoltTree()
    }

    private fun generateBranchingBoltTree() {
        activeSegments.clear()

        // Main trunk end point: organic downward drift with slight lateral wind/charge bias.
        val trunkEndX = (originXNorm + (random.nextFloat() - 0.5f) * 0.34f).coerceIn(0.08f, 0.92f)
        val trunkEndY = 0.42f + random.nextFloat() * 0.34f

        val trunkPoints = ArrayList<Pair<Float, Float>>(17)
        buildMidpointPath(
            x1 = originXNorm,
            y1 = originYNorm,
            x2 = trunkEndX,
            y2 = trunkEndY,
            displacement = 0.068f + random.nextFloat() * 0.028f,
            subdivisions = 4,
            outPoints = trunkPoints,
        )
        appendPathSegments(trunkPoints, tier = 0)

        // 2 to 4 organic primary branches forking off trunk vertices.
        val primaryCount = 2 + random.nextInt(3)
        val usedIndices = HashSet<Int>()
        for (b in 0 until primaryCount) {
            if (trunkPoints.size < 6) break
            val minIdx = 2
            val maxIdx = trunkPoints.size - 4
            var forkIdx = minIdx + random.nextInt(max(1, maxIdx - minIdx + 1))
            if (forkIdx in usedIndices && forkIdx + 1 <= maxIdx) forkIdx++
            usedIndices.add(forkIdx)

            val (fx, fy) = trunkPoints[forkIdx]
            val side = if (b % 2 == 0) {
                if (random.nextBoolean()) 1f else -1f
            } else {
                if (fx > 0.5f) -1f else 1f
            }
            val angleDeg = side * (22f + random.nextFloat() * 32f)
            val rad = angleDeg * (PI.toFloat() / 180f)
            val remainingY = max(0.14f, trunkEndY - fy)
            val branchLen = remainingY * (0.48f + random.nextFloat() * 0.42f)
            val bx = (fx + sin(rad) * branchLen * 1.18f).coerceIn(0.04f, 0.96f)
            val by = (fy + cos(rad) * branchLen).coerceIn(fy + 0.06f, 0.84f)

            val branchPoints = ArrayList<Pair<Float, Float>>(9)
            buildMidpointPath(
                x1 = fx,
                y1 = fy,
                x2 = bx,
                y2 = by,
                displacement = 0.036f + random.nextFloat() * 0.018f,
                subdivisions = 3,
                outPoints = branchPoints,
            )
            appendPathSegments(branchPoints, tier = 1)

            // 1 to 2 fine hairline twigs branching off each primary fork.
            if (branchPoints.size >= 5 && random.nextFloat() < 0.78f) {
                val twigIdx = 2 + random.nextInt(branchPoints.size - 3)
                val (tx, ty) = branchPoints[twigIdx]
                val twigSide = if (random.nextFloat() < 0.65f) side else -side
                val twigRad = (twigSide * (28f + random.nextFloat() * 34f)) * (PI.toFloat() / 180f)
                val twigLen = branchLen * (0.34f + random.nextFloat() * 0.28f)
                val endTx = (tx + sin(twigRad) * twigLen * 1.15f).coerceIn(0.02f, 0.98f)
                val endTy = (ty + cos(twigRad) * twigLen).coerceIn(ty + 0.03f, 0.88f)

                val twigPoints = ArrayList<Pair<Float, Float>>(5)
                buildMidpointPath(
                    x1 = tx,
                    y1 = ty,
                    x2 = endTx,
                    y2 = endTy,
                    displacement = 0.018f + random.nextFloat() * 0.010f,
                    subdivisions = 2,
                    outPoints = twigPoints,
                )
                appendPathSegments(twigPoints, tier = 2)
            }
        }

        // Occasional secondary upper cloud-crawler branch for authentic anvil storm depth.
        if (random.nextFloat() < 0.35f) {
            val crawlerDir = if (originXNorm > 0.5f) -1f else 1f
            val crawlerEndX = (originXNorm + crawlerDir * (0.16f + random.nextFloat() * 0.22f))
                .coerceIn(0.05f, 0.95f)
            val crawlerEndY = (originYNorm + 0.10f + random.nextFloat() * 0.16f).coerceIn(0.08f, 0.34f)
            val crawlerPoints = ArrayList<Pair<Float, Float>>(9)
            buildMidpointPath(
                x1 = originXNorm,
                y1 = originYNorm + 0.02f,
                x2 = crawlerEndX,
                y2 = crawlerEndY,
                displacement = 0.032f,
                subdivisions = 3,
                outPoints = crawlerPoints,
            )
            appendPathSegments(crawlerPoints, tier = 1)
        }
    }

    private fun buildMidpointPath(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        displacement: Float,
        subdivisions: Int,
        outPoints: MutableList<Pair<Float, Float>>,
    ) {
        outPoints.clear()
        outPoints.add(x1 to y1)
        outPoints.add(x2 to y2)

        var disp = displacement
        repeat(subdivisions) {
            val next = ArrayList<Pair<Float, Float>>(outPoints.size * 2 - 1)
            for (i in 0 until outPoints.lastIndex) {
                val (ax, ay) = outPoints[i]
                val (bx, by) = outPoints[i + 1]
                next.add(ax to ay)

                val mx = (ax + bx) * 0.5f
                val my = (ay + by) * 0.5f
                val dx = bx - ax
                val dy = by - ay
                val segLen = sqrt(dx * dx + dy * dy).coerceAtLeast(0.0001f)
                // Perpendicular jitter keeps branching jagged and organic without folding backward.
                val perpX = -dy / segLen
                val perpY = dx / segLen
                val jitter = (random.nextFloat() * 2f - 1f) * disp
                val jx = (mx + perpX * jitter).coerceIn(0.02f, 0.98f)
                val jy = (my + perpY * jitter * 0.45f).coerceIn(0.01f, 0.94f)
                next.add(jx to jy)
            }
            next.add(outPoints.last())
            outPoints.clear()
            outPoints.addAll(next)
            disp *= 0.54f
        }
    }

    private fun appendPathSegments(points: List<Pair<Float, Float>>, tier: Int) {
        if (points.size < 2) return
        val denom = (points.size - 1).coerceAtLeast(1).toFloat()
        for (i in 0 until points.lastIndex) {
            val (ax, ay) = points[i]
            val (bx, by) = points[i + 1]
            activeSegments.add(
                BoltSegment(
                    x1 = ax,
                    y1 = ay,
                    x2 = bx,
                    y2 = by,
                    tier = tier,
                    depthFade = 1f - (i / denom) * 0.25f,
                ),
            )
        }
    }

    /**
     * Evaluates a realistic double-flicker envelope returning `(boltAmp, ambientFlashAmp, isSecondPulse)`.
     */
    private fun evaluateDoubleFlickerEnvelope(age: Float): Triple<Float, Float, Boolean> {
        if (age < 0f || age >= strikeDurationSec) return Triple(0f, 0f, false)

        val boltAmp = when {
            age < pulse1PeakSec -> {
                val u = (age / max(0.001f, pulse1PeakSec)).coerceIn(0f, 1f)
                pulse1PeakAmp * (u * u)
            }
            age < dipCenterSec -> {
                val u = ((age - pulse1PeakSec) / max(0.001f, dipCenterSec - pulse1PeakSec)).coerceIn(0f, 1f)
                lerp(pulse1PeakAmp, dipFloorAmp, u.pow(0.75f))
            }
            age < pulse2PeakSec -> {
                val u = ((age - dipCenterSec) / max(0.001f, pulse2PeakSec - dipCenterSec)).coerceIn(0f, 1f)
                lerp(dipFloorAmp, pulse2PeakAmp, u * u)
            }
            else -> {
                val tailSpan = max(0.05f, strikeDurationSec - pulse2PeakSec)
                val u = ((age - pulse2PeakSec) / tailSpan).coerceIn(0f, 1f)
                var decay = pulse2PeakAmp * exp(-u * 5.2f) * (1f - u)
                if (hasThirdMicroFlicker) {
                    val dist3 = (age - pulse3PeakSec) / 0.032f
                    val micro = pulse3PeakAmp * exp(-dist3 * dist3)
                    decay = max(decay, micro)
                }
                decay
            }
        }.coerceIn(0f, 1f)

        // Ambient sky & glass-droplet flash decays slightly softer than the razor-sharp bolt core
        // so raindrops visibly catch and hold the luminous shimmer across both flickers.
        val ambientTailBoost = if (age > pulse2PeakSec) {
            val tailSpan = max(0.05f, strikeDurationSec - pulse2PeakSec)
            val u = ((age - pulse2PeakSec) / tailSpan).coerceIn(0f, 1f)
            pulse2PeakAmp * 0.58f * exp(-u * 3.1f) * (1f - u)
        } else {
            0f
        }
        val ambientAmp = max(boltAmp * 0.92f, ambientTailBoost).coerceIn(0f, 1f)
        val isSecondPulse = age >= dipCenterSec
        return Triple(boltAmp, ambientAmp, isSecondPulse)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / max(0.0001f, edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
