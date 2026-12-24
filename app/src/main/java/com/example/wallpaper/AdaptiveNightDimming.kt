package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import java.util.TimeZone
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Computes and renders the Adaptive Night Tint & Dimming Pass during the Evening/Night window
 * (2 hours before Sunset to Sunrise) as a gentle moonlit backup when the active photo or video
 * has a higher luminance score (`>= 0.35f`).
 *
 * - Authentic night shots (`brightnessScore < 0.35f`) receive zero extra dimming so dark details
 *   stay crisp and untouched.
 * - Brighter items (`0.35f..1.0f`) receive a proportional cool midnight-navy color-grading pass,
 *   capped at a natural moonlit look so foreground details never turn muddy.
 * - Smoothly eases in at the Evening window start and fades out smoothly at Sunrise.
 */
object AdaptiveNightDimming {

    const val BRIGHTNESS_THRESHOLD = 0.35f
    const val EVENING_FADE_IN_MINUTES = 30f
    const val SUNRISE_FADE_OUT_MINUTES = 45f
    private const val MINUTES_PER_DAY = 1440f
    private const val MS_PER_DAY = 86_400_000L

    // Natural moonlit midnight-navy ceiling alphas (mid-lower foreground stays lightest so details stay crisp)
    private const val MAX_ALPHA_TOP = 0.42f
    private const val MAX_ALPHA_UPPER_MID = 0.32f
    private const val MAX_ALPHA_LOWER_MID = 0.24f
    private const val MAX_ALPHA_BOTTOM = 0.34f

    val GRADIENT_STOPS = floatArrayOf(0f, 0.38f, 0.72f, 1f)

    /**
     * Allocation-free fractional local minutes since midnight (`0f..<1440f`).
     */
    fun localMinutesOfDay(nowMs: Long = System.currentTimeMillis()): Float {
        val offsetMs = TimeZone.getDefault().getOffset(nowMs).toLong()
        val shifted = nowMs + offsetMs
        val localMs = ((shifted % MS_PER_DAY) + MS_PER_DAY) % MS_PER_DAY
        return localMs / 60_000f
    }

    /**
     * Resolves the cached brightness score (`0.0f..1.0f`) for [spec] using [hubState]'s cached
     * photo/video brightness maps and any score stored directly on [spec].
     */
    fun resolveActiveBrightnessScore(
        spec: WallpaperSlotSpec,
        hubState: WallpaperHubState?,
    ): Float? {
        return when (spec.kind) {
            WallpaperKind.SYSTEM,
            WallpaperKind.DARK_GRADIENT -> null

            WallpaperKind.VIDEO -> {
                val directPath = spec.mediaPath
                if (directPath != null) {
                    hubState?.videoBrightnessScores?.get(directPath)?.let { return it.coerceIn(0f, 1f) }
                }
                spec.brightnessScore?.let { return it.coerceIn(0f, 1f) }
                if (spec.tracksHubSource && hubState != null) {
                    val activePath = hubState.activeVideoPoolPath()
                    if (activePath != null) {
                        hubState.videoBrightnessScores[activePath]?.let { return it.coerceIn(0f, 1f) }
                    }
                }
                null
            }

            WallpaperKind.PHOTO,
            WallpaperKind.SEASONAL_VIDEO -> {
                val bgPath = spec.seasonalConfig?.backgroundPhotoPath ?: spec.mediaPath
                if (bgPath != null) {
                    hubState?.photoBrightnessScores?.get(bgPath)?.let { return it.coerceIn(0f, 1f) }
                }
                spec.brightnessScore?.let { return it.coerceIn(0f, 1f) }
                if (spec.tracksHubSource && hubState != null) {
                    val activePath = hubState.activePhotoPath()
                    if (activePath != null) {
                        hubState.photoBrightnessScores[activePath]?.let { return it.coerceIn(0f, 1f) }
                    }
                }
                null
            }

            else -> null
        }
    }

    /**
     * Proportional brightness factor (`0.0f..1.0f`):
     * - `< 0.35f` -> `0.0f` (untouched authentic night photo/video)
     * - `0.35f..1.0f` -> gently scaled curve up to `1.0f`.
     */
    fun computeBrightnessFactor(brightnessScore: Float?): Float {
        if (brightnessScore == null || !brightnessScore.isFinite()) return 0f
        val clamped = brightnessScore.coerceIn(0f, 1f)
        if (clamped < BRIGHTNESS_THRESHOLD) return 0f
        val normalized = ((clamped - BRIGHTNESS_THRESHOLD) / (1f - BRIGHTNESS_THRESHOLD)).coerceIn(0f, 1f)
        return normalized.pow(0.9f).coerceIn(0f, 1f)
    }

    /**
     * Returns the Evening/Night solar envelope weight (`0.0f..1.0f`) for [nowMs]:
     * - `0.0f` during Daytime (`[sunrise, sunset - 2h)`).
     * - Smoothly eases in over the first 30 minutes of the Evening window.
     * - `1.0f` throughout the night.
     * - Smoothly fades out over the 45 minutes leading into Sunrise, reaching `0.0f` cleanly at Sunrise.
     */
    fun computeSolarNightWeight(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Float {
        val safeSunrise = sunriseMinutes.coerceIn(0, 23 * 60 + 58).toFloat()
        val safeSunset = sunsetMinutes.coerceIn(safeSunrise.toInt() + 1, 23 * 60 + 59).toFloat()
        val eveningStart = (safeSunset - SeasonalDynamicWeatherMapper.EVENING_LEAD_MINUTES)
            .coerceAtLeast(safeSunrise + 1f)
        val nowMin = localMinutesOfDay(nowMs)

        // Strictly Daytime window: no dimming
        if (nowMin >= safeSunrise && nowMin < eveningStart) {
            return 0f
        }

        val nightDuration = (MINUTES_PER_DAY - eveningStart) + safeSunrise
        if (nightDuration <= 0.5f) return 0f

        val elapsedInNight = if (nowMin >= eveningStart) {
            nowMin - eveningStart
        } else {
            (MINUTES_PER_DAY - eveningStart) + nowMin
        }.coerceIn(0f, nightDuration)

        val remainingUntilSunrise = (nightDuration - elapsedInNight).coerceAtLeast(0f)
        val fadeInDuration = min(EVENING_FADE_IN_MINUTES, nightDuration * 0.25f)
        val fadeOutDuration = min(SUNRISE_FADE_OUT_MINUTES, nightDuration * 0.25f)

        val fadeIn = if (fadeInDuration > 0.01f) smoothstep(0f, fadeInDuration, elapsedInNight) else 1f
        val fadeOut = if (fadeOutDuration > 0.01f) smoothstep(0f, fadeOutDuration, remainingUntilSunrise) else 1f
        return (fadeIn * fadeOut).coerceIn(0f, 1f)
    }

    /**
     * Computes the combined dimming/color-grading strength (`0.0f..1.0f`) from both the active
     * media's brightness score and the current solar Evening/Night window envelope.
     */
    fun computeDimmingStrength(
        brightnessScore: Float?,
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Float {
        val brightnessFactor = computeBrightnessFactor(brightnessScore)
        if (brightnessFactor <= 0.001f) return 0f
        val solarWeight = computeSolarNightWeight(
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            nowMs = nowMs,
        )
        return (brightnessFactor * solarWeight).coerceIn(0f, 1f)
    }

    fun computeDimmingStrengthForState(
        spec: WallpaperSlotSpec,
        hubState: WallpaperHubState?,
        weatherState: WeatherState = WeatherState.Loading,
        nowMs: Long = System.currentTimeMillis(),
    ): Float {
        val brightness = resolveActiveBrightnessScore(spec, hubState) ?: return 0f
        val (sunrise, sunset) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
            weatherState = weatherState,
            cachedSunriseMinutes = hubState?.cachedSunriseMinutes,
            cachedSunsetMinutes = hubState?.cachedSunsetMinutes,
        )
        return computeDimmingStrength(
            brightnessScore = brightness,
            sunriseMinutes = sunrise,
            sunsetMinutes = sunset,
            nowMs = nowMs,
        )
    }

    /**
     * Returns true when the clock is currently inside the Evening fade-in or Sunrise fade-out
     * transition window so static surfaces can schedule periodic refresh ticks.
     */
    fun isInSolarTransitionRamp(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val weight = computeSolarNightWeight(sunriseMinutes, sunsetMinutes, nowMs)
        return weight > 0.001f && weight < 0.999f
    }

    fun buildAndroidGradientColors(strength: Float): IntArray {
        val s = strength.coerceIn(0f, 1f)
        return intArrayOf(
            AndroidColor.argb((s * MAX_ALPHA_TOP * 255f).roundToInt().coerceIn(0, 255), 7, 15, 36),
            AndroidColor.argb((s * MAX_ALPHA_UPPER_MID * 255f).roundToInt().coerceIn(0, 255), 11, 22, 50),
            AndroidColor.argb((s * MAX_ALPHA_LOWER_MID * 255f).roundToInt().coerceIn(0, 255), 13, 25, 54),
            AndroidColor.argb((s * MAX_ALPHA_BOTTOM * 255f).roundToInt().coerceIn(0, 255), 7, 14, 32),
        )
    }

    fun buildComposeGradientColors(strength: Float): List<Color> {
        val s = strength.coerceIn(0f, 1f)
        return listOf(
            Color(red = 7f / 255f, green = 15f / 255f, blue = 36f / 255f, alpha = s * MAX_ALPHA_TOP),
            Color(red = 11f / 255f, green = 22f / 255f, blue = 50f / 255f, alpha = s * MAX_ALPHA_UPPER_MID),
            Color(red = 13f / 255f, green = 25f / 255f, blue = 54f / 255f, alpha = s * MAX_ALPHA_LOWER_MID),
            Color(red = 7f / 255f, green = 14f / 255f, blue = 32f / 255f, alpha = s * MAX_ALPHA_BOTTOM),
        )
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Reusable zero-allocation-per-frame Android Canvas renderer for [AdaptiveNightDimming].
 * Caches its vertical midnight-navy [LinearGradient] and rebuilds only when canvas height or
 * quantized strength changes.
 */
class AdaptiveNightDimmingCanvasPass {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
    }
    private var cachedHeight = -1f
    private var cachedStrengthStep = -1
    private var cachedShader: LinearGradient? = null

    fun draw(canvas: Canvas, width: Float, height: Float, strength: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        if (clamped <= 0.002f || width <= 1f || height <= 1f) return

        val strengthStep = (clamped * 255f).roundToInt().coerceIn(1, 255)
        if (cachedShader == null || cachedHeight != height || cachedStrengthStep != strengthStep) {
            cachedHeight = height
            cachedStrengthStep = strengthStep
            cachedShader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                AdaptiveNightDimming.buildAndroidGradientColors(strengthStep / 255f),
                AdaptiveNightDimming.GRADIENT_STOPS,
                Shader.TileMode.CLAMP,
            )
        }
        paint.shader = cachedShader
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null
    }

    fun release() {
        cachedShader = null
        cachedHeight = -1f
        cachedStrengthStep = -1
    }
}
