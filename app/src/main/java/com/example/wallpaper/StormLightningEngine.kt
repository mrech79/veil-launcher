package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.ui.theme.AdaptiveContrastState
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Attenuation multipliers applied to Storm in-cloud sheet flashes under Adaptive Night Contrast
 * (<15% screen brightness or Bedtime / Extra Dim / Night Display modes).
 */
data class StormNightAttenuation(
    val cloudFlashGain: Float = 1f,
    val skyFlashGain: Float = 1f,
    val dropletFlashGain: Float = 1f,
) {
    val isSuppressed: Boolean
        get() = cloudFlashGain <= 0.001f && skyFlashGain <= 0.001f && dropletFlashGain <= 0.001f

    companion object {
        val FULL = StormNightAttenuation(1f, 1f, 1f)
        val SUPPRESSED = StormNightAttenuation(0f, 0f, 0f)
    }
}

/**
 * Evaluates Adaptive Night Contrast attenuation for Storm in-cloud sheet lightning so Bedtime Mode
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

        // Smoothly scale heavily dimmed sheet flashes between 0%..15% brightness (zero harsh white glare).
        val t = (safeBrightness / LOW_BRIGHTNESS_CUTOFF).coerceIn(0f, 1f)
        return StormNightAttenuation(
            cloudFlashGain = 0.05f + 0.14f * t,
            skyFlashGain = 0.03f + 0.09f * t,
            dropletFlashGain = 0.07f + 0.14f * t,
        )
    }
}

/**
 * Instantaneous in-cloud sheet lightning state sampled after advancing [StormLightningEngine].
 */
data class StormLightningSample(
    val cloudFlashIntensity: Float = 0f,
    val skyFlashIntensity: Float = 0f,
    val dropletFlashIntensity: Float = 0f,
    val originXNorm: Float = 0.52f,
    val originYNorm: Float = 0.14f,
    val secondaryOriginXNorm: Float = 0.36f,
    val secondaryOriginYNorm: Float = 0.18f,
    val isSecondPulse: Boolean = false,
) {
    val isVisible: Boolean
        get() = cloudFlashIntensity > 0.002f || skyFlashIntensity > 0.002f || dropletFlashIntensity > 0.002f
}

/**
 * Randomized **in-cloud sheet lightning** scheduler and zero-allocation Canvas renderer.
 *
 * Strictly renders intermittent **internal in-cloud sheet flashes**—a cool white-blue glow
 * blooming from *within* the dark upper cloud bank (NO jagged lightning bolts or ground strikes):
 * - Drives [VolumetricCloudRenderer.drawOvercast] internal cloud illumination via
 *   [StormLightningSample.cloudFlashIntensity] and dual randomized upper-cloud bloom centers.
 * - Renders a soft, localized cool white-blue upper-sky ambient scatter behind the clouds via
 *   [drawBehindGlass].
 * - Drives brief rim-highlight brightening on the glass-pane droplets and falling rain streaks
 *   via [StormLightningSample.dropletFlashIntensity].
 *
 * Timers only advance when [step] receives a positive `dtSec`, so pausing the host frame clock
 * (home screen not actively visible or screen off) freezes all lightning timers cleanly.
 */
class StormLightningEngine(
    seed: Long = System.nanoTime() xor 0x5A17C3E9L,
) {
    private val random = Random(seed)
    private val shaderMatrix = Matrix()

    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }

    private val inCloudSheetGradient = RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(
            0xE8E2F2FF.toInt(),
            0x9EB4D4FA.toInt(),
            0x3E7DA6E0,
            0x005C82BC,
        ),
        floatArrayOf(0f, 0.28f, 0.64f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Randomized non-repetitive flash timing state + organic double-flicker envelope.
    private var cooldownSec: Float = nextInitialDelaySec()
    private var flashActive: Boolean = false
    private var flashAgeSec: Float = 0f
    private var flashDurationSec: Float = 0.68f

    private var pulse1PeakSec: Float = 0.032f
    private var pulse1PeakAmp: Float = 0.90f
    private var dipCenterSec: Float = 0.155f
    private var dipFloorAmp: Float = 0.16f
    private var pulse2PeakSec: Float = 0.255f
    private var pulse2PeakAmp: Float = 0.86f
    private var hasThirdMicroFlicker: Boolean = false
    private var pulse3PeakSec: Float = 0.39f
    private var pulse3PeakAmp: Float = 0.28f

    private var originXNorm: Float = 0.54f
    private var originYNorm: Float = 0.14f
    private var secondaryOriginXNorm: Float = 0.36f
    private var secondaryOriginYNorm: Float = 0.18f

    var currentSample: StormLightningSample = StormLightningSample()
        private set

    /**
     * Advances the randomized sheet-flash timer by [dtSec] (clamped to <= 50ms) and computes the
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
            if (flashActive) {
                flashAgeSec += clampedDt
                if (flashAgeSec >= flashDurationSec) {
                    flashActive = false
                    flashAgeSec = 0f
                    cooldownSec = nextIntervalDelaySec()
                }
            } else {
                cooldownSec -= clampedDt
                if (cooldownSec <= 0f) {
                    triggerNewSheetFlash()
                }
            }
        }

        val safeMaster = masterAlpha.coerceIn(0f, 1f)
        if (!flashActive || safeMaster <= 0.001f || nightAttenuation.isSuppressed) {
            currentSample = StormLightningSample(
                cloudFlashIntensity = 0f,
                skyFlashIntensity = 0f,
                dropletFlashIntensity = 0f,
                originXNorm = originXNorm,
                originYNorm = originYNorm,
                secondaryOriginXNorm = secondaryOriginXNorm,
                secondaryOriginYNorm = secondaryOriginYNorm,
                isSecondPulse = false,
            )
            return currentSample
        }

        val safeTopLuma = if (topLuminance.isFinite()) {
            topLuminance.coerceIn(0f, 1f)
        } else {
            TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        }
        val (rawCloud, rawAmbient, isSecondPulse) = evaluateDoubleFlickerEnvelope(flashAgeSec)

        // Scale subtly by topLuminance so dark night wallpapers stay atmospheric without glare.
        val cloudLumaScale = lerp(0.74f, 1.0f, smoothstep(0.05, 0.72, safeTopLuma.toDouble()).toFloat())
        val skyLumaScale = lerp(0.48f, 1.0f, smoothstep(0.06, 0.78, safeTopLuma.toDouble()).toFloat())
        val dropletLumaScale = lerp(0.66f, 1.0f, smoothstep(0.05, 0.75, safeTopLuma.toDouble()).toFloat())

        val effectiveCloud = (rawCloud * cloudLumaScale * nightAttenuation.cloudFlashGain * safeMaster)
            .coerceIn(0f, 1f)
        val effectiveSky = (rawAmbient * skyLumaScale * nightAttenuation.skyFlashGain * safeMaster)
            .coerceIn(0f, 1f)
        val effectiveDroplet = (rawAmbient * dropletLumaScale * nightAttenuation.dropletFlashGain * safeMaster)
            .coerceIn(0f, 1f)

        currentSample = StormLightningSample(
            cloudFlashIntensity = effectiveCloud,
            skyFlashIntensity = effectiveSky,
            dropletFlashIntensity = effectiveDroplet,
            originXNorm = originXNorm,
            originYNorm = originYNorm,
            secondaryOriginXNorm = secondaryOriginXNorm,
            secondaryOriginYNorm = secondaryOriginYNorm,
            isSecondPulse = isSecondPulse,
        )
        return currentSample
    }

    /** Clears any active sheet flash immediately (used when leaving Storm mode). */
    fun clearActiveStrike() {
        flashActive = false
        flashAgeSec = 0f
        cooldownSec = nextInitialDelaySec()
        currentSample = StormLightningSample()
    }

    /**
     * Draws ONLY a soft, localized upper-sky cool white-blue ambient scatter blooming behind the
     * upper cloud canopy (NO jagged bolts or ground strikes). Paired directly with
     * [VolumetricCloudRenderer.drawOvercast]'s internal cloud illumination.
     */
    fun drawBehindGlass(
        canvas: Canvas,
        width: Float,
        height: Float,
    ) {
        val sample = currentSample
        if (sample.skyFlashIntensity <= 0.002f || width <= 1f || height <= 1f) return

        val minDim = min(width, height)
        val ox = width * sample.originXNorm
        val oy = height * sample.originYNorm
        val sx = width * sample.secondaryOriginXNorm
        val sy = height * sample.secondaryOriginYNorm

        // Primary upper-cloud atmospheric bloom (strictly localized to upper cloud region).
        val primaryAlpha = (sample.skyFlashIntensity * 0.34f).coerceIn(0f, 0.38f)
        val rx1 = max(width * 0.68f, minDim * 0.72f)
        val ry1 = max(height * 0.28f, minDim * 0.36f)
        shaderMatrix.reset()
        shaderMatrix.setScale(rx1, ry1)
        shaderMatrix.postTranslate(ox, oy + height * 0.03f)
        inCloudSheetGradient.setLocalMatrix(shaderMatrix)
        flashPaint.shader = inCloudSheetGradient
        flashPaint.alpha = (primaryAlpha * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawRect(0f, 0f, width, height * 0.52f, flashPaint)

        // Secondary diffused cloud-bank glow lobe for authentic organic sheet spread.
        val secondaryAlpha = (sample.skyFlashIntensity * 0.22f).coerceIn(0f, 0.26f)
        val rx2 = max(width * 0.48f, minDim * 0.52f)
        val ry2 = max(height * 0.20f, minDim * 0.26f)
        shaderMatrix.reset()
        shaderMatrix.setScale(rx2, ry2)
        shaderMatrix.postTranslate(sx, sy + height * 0.02f)
        inCloudSheetGradient.setLocalMatrix(shaderMatrix)
        flashPaint.alpha = (secondaryAlpha * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawRect(0f, 0f, width, height * 0.48f, flashPaint)

        flashPaint.shader = null
    }

    private fun nextInitialDelaySec(): Float = 1.8f + random.nextFloat() * 2.4f

    /**
     * Non-uniform randomized inter-flash gaps so Storm never falls into a predictable loop:
     * - 24% closer cluster (2.6s..4.8s)
     * - 56% natural moderate gap (5.0s..11.8s)
     * - 20% quiet storm lull (12.4s..19.5s)
     */
    private fun nextIntervalDelaySec(): Float {
        val roll = random.nextFloat()
        return when {
            roll < 0.24f -> 2.6f + random.nextFloat() * 2.2f
            roll < 0.80f -> 5.0f + random.nextFloat() * 6.8f
            else -> 12.4f + random.nextFloat() * 7.1f
        }
    }

    private fun triggerNewSheetFlash() {
        flashActive = true
        flashAgeSec = 0f

        // Randomized organic double-flicker envelope timings (slightly softer swell than a bolt strike).
        pulse1PeakSec = 0.026f + random.nextFloat() * 0.024f
        pulse1PeakAmp = 0.72f + random.nextFloat() * 0.26f
        dipCenterSec = pulse1PeakSec + 0.085f + random.nextFloat() * 0.060f
        dipFloorAmp = 0.14f + random.nextFloat() * 0.14f
        pulse2PeakSec = dipCenterSec + 0.060f + random.nextFloat() * 0.060f
        pulse2PeakAmp = 0.68f + random.nextFloat() * 0.32f
        hasThirdMicroFlicker = random.nextFloat() < 0.32f
        pulse3PeakSec = pulse2PeakSec + 0.115f + random.nextFloat() * 0.065f
        pulse3PeakAmp = 0.24f + random.nextFloat() * 0.18f
        flashDurationSec = pulse2PeakSec + 0.38f + random.nextFloat() * 0.22f

        // Focal point strictly within the upper dark cloud canopy (~6%..23% height).
        originXNorm = 0.16f + random.nextFloat() * 0.68f
        originYNorm = 0.06f + random.nextFloat() * 0.16f
        val offsetSign = if (originXNorm > 0.5f) -1f else 1f
        secondaryOriginXNorm = (originXNorm + offsetSign * (0.14f + random.nextFloat() * 0.20f))
            .coerceIn(0.10f, 0.90f)
        secondaryOriginYNorm = (originYNorm + (random.nextFloat() - 0.35f) * 0.09f)
            .coerceIn(0.05f, 0.25f)
    }

    /**
     * Evaluates an organic double-flicker sheet envelope returning `(cloudAmp, ambientAmp, isSecondPulse)`.
     */
    private fun evaluateDoubleFlickerEnvelope(age: Float): Triple<Float, Float, Boolean> {
        if (age < 0f || age >= flashDurationSec) return Triple(0f, 0f, false)

        val cloudAmp = when {
            age < pulse1PeakSec -> {
                val u = (age / max(0.001f, pulse1PeakSec)).coerceIn(0f, 1f)
                pulse1PeakAmp * (u * u * (3f - 2f * u))
            }
            age < dipCenterSec -> {
                val u = ((age - pulse1PeakSec) / max(0.001f, dipCenterSec - pulse1PeakSec)).coerceIn(0f, 1f)
                lerp(pulse1PeakAmp, dipFloorAmp, u.pow(0.80f))
            }
            age < pulse2PeakSec -> {
                val u = ((age - dipCenterSec) / max(0.001f, pulse2PeakSec - dipCenterSec)).coerceIn(0f, 1f)
                lerp(dipFloorAmp, pulse2PeakAmp, u * u * (3f - 2f * u))
            }
            else -> {
                val tailSpan = max(0.06f, flashDurationSec - pulse2PeakSec)
                val u = ((age - pulse2PeakSec) / tailSpan).coerceIn(0f, 1f)
                var decay = pulse2PeakAmp * exp(-u * 4.4f) * (1f - u)
                if (hasThirdMicroFlicker) {
                    val dist3 = (age - pulse3PeakSec) / 0.042f
                    val micro = pulse3PeakAmp * exp(-dist3 * dist3)
                    decay = max(decay, micro)
                }
                decay
            }
        }.coerceIn(0f, 1f)

        val ambientTailBoost = if (age > pulse2PeakSec) {
            val tailSpan = max(0.06f, flashDurationSec - pulse2PeakSec)
            val u = ((age - pulse2PeakSec) / tailSpan).coerceIn(0f, 1f)
            pulse2PeakAmp * 0.52f * exp(-u * 2.9f) * (1f - u)
        } else {
            0f
        }
        val ambientAmp = max(cloudAmp * 0.90f, ambientTailBoost).coerceIn(0f, 1f)
        val isSecondPulse = age >= dipCenterSec
        return Triple(cloudAmp, ambientAmp, isSecondPulse)
    }

    private fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / max(0.0001, edge1 - edge0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
