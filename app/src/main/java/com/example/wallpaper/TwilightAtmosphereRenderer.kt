package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.SeasonalAtmospherePreset
import com.example.model.TwilightScheduleResolver
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Resolved per-frame dawn/dusk twilight parameters decoupled from weather conditions.
 *
 * Both [skyGlowAlpha] (base-sky backlit horizon gradient) and [cloudRimAlpha] (cloud edge and
 * lower-boundary rim tint) are scaled by [weatherAttenuation].
 */
data class TwilightRenderState(
    val dawnWeight: Float = 0f,
    val duskWeight: Float = 0f,
    /** Final attenuated alpha for the base-sky backlit horizon gradient (`0f..0.48f`). */
    val skyGlowAlpha: Float = 0f,
    /** Final attenuated strength for cloud edge / lower-boundary rim tint (`0f..1f`). */
    val cloudRimAlpha: Float = 0f,
    /** Weather-state attenuation multiplier (`1.0f / 0.65f / 0.35f / 0.25f`). */
    val weatherAttenuation: Float = TwilightAtmosphereRules.ATTENUATION_CLEAR,
) {
    val totalWeight: Float get() = (dawnWeight + duskWeight).coerceIn(0f, 1f)

    /** `0f` = pure dawn (sunrise left/east peach-gold), `1f` = pure dusk (sunset right/west amber-coral). */
    val duskBias: Float
        get() {
            val sum = dawnWeight + duskWeight
            return if (sum <= 0.0001f) 0.5f else (duskWeight / sum).coerceIn(0f, 1f)
        }

    val isActive: Boolean get() = totalWeight > 0.001f && (skyGlowAlpha > 0.001f || cloudRimAlpha > 0.001f)

    companion object {
        val INACTIVE = TwilightRenderState()
    }
}

/**
 * Centralized twilight attenuation and intensity rules shared across [SeasonalWallpaperEngine],
 * [com.example.ui.components.DynamicWeatherOverlay], and [RainStormBehindGlassCanvas].
 */
object TwilightAtmosphereRules {
    const val MAX_DUSK_DAWN_PROGRESSION_ALPHA = 0.48f
    const val LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE = 0.78f

    /** Weather-based twilight attenuation factors scaling both sky-layer glow and cloud rim tint. */
    const val ATTENUATION_CLEAR = 1.0f
    const val ATTENUATION_CLOUDY = 0.65f
    const val ATTENUATION_OVERCAST_FOG = 0.35f
    const val ATTENUATION_RAIN_STORM = 0.25f

    /** Upper-to-horizon sky band fade boundary (never washes out the lower foreground). */
    const val HORIZON_BACKLIGHT_FADE_END = 0.60f

    fun attenuationForPreset(preset: String): Float = when (preset) {
        SeasonalAtmospherePreset.CLOUDY_OVERCAST -> ATTENUATION_CLOUDY
        SeasonalAtmospherePreset.OVERCAST_PRE_STORM,
        SeasonalAtmospherePreset.FOG,
        -> ATTENUATION_OVERCAST_FOG
        SeasonalAtmospherePreset.RAIN,
        SeasonalAtmospherePreset.THUNDERSTORM,
        SeasonalAtmospherePreset.SNOW,
        -> ATTENUATION_RAIN_STORM
        else -> ATTENUATION_CLEAR
    }

    fun computeEffectiveSkyAlpha(
        rawAlpha: Float,
        isLockScreen: Boolean = false,
    ): Float {
        val capped = rawAlpha.coerceIn(0f, MAX_DUSK_DAWN_PROGRESSION_ALPHA)
        return if (isLockScreen) capped * LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE else capped
    }

    fun resolveState(
        dawnWeight: Float,
        duskWeight: Float,
        weatherAttenuation: Float,
        weatherProfile: TopLuminanceWeatherProfile,
        masterAlpha: Float = 1f,
        isLockScreen: Boolean = false,
        progressionScale: Float = 1f,
    ): TwilightRenderState {
        val safeDawn = dawnWeight.coerceIn(0f, 1f)
        val safeDusk = duskWeight.coerceIn(0f, 1f)
        val total = (safeDawn + safeDusk).coerceIn(0f, 1f)
        val clampedMaster = masterAlpha.coerceIn(0f, 1f)
        val clampedProgression = progressionScale.coerceIn(0f, 1f)
        val attenuation = weatherAttenuation.coerceIn(0f, 1f)
        if (total <= 0.001f || clampedMaster <= 0.001f || clampedProgression <= 0.001f || attenuation <= 0.001f) {
            return TwilightRenderState.INACTIVE
        }

        val lockScale = if (isLockScreen) LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE else 1f
        val lumaScale = weatherProfile.duskOpacityScale.coerceIn(0f, 1f)
        val skyGlowAlpha = computeEffectiveSkyAlpha(
            rawAlpha = total * MAX_DUSK_DAWN_PROGRESSION_ALPHA * clampedProgression * clampedMaster,
            isLockScreen = isLockScreen,
        ) * lumaScale * attenuation

        val cloudRimAlpha = (total * clampedProgression * clampedMaster * lockScale * lumaScale * attenuation)
            .coerceIn(0f, 1f)

        return TwilightRenderState(
            dawnWeight = safeDawn,
            duskWeight = safeDusk,
            skyGlowAlpha = skyGlowAlpha,
            cloudRimAlpha = cloudRimAlpha,
            weatherAttenuation = attenuation,
        )
    }
}

/**
 * Reusable zero-allocation renderer for the decoupled base-sky backlit dawn/dusk horizon gradient.
 *
 * Strictly renders on the base sky layer BEHIND clouds, fog, and precipitation so twilight light
 * naturally peeks through cloud gaps without laying a flat orange/amber wash across the screen.
 */
class TwilightAtmosphereRenderer {
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isDither = true
    }
    private val matrix = Matrix()

    private var cachedCheckMs: Long = -1L
    private var cachedSunrise: Int = -1
    private var cachedSunset: Int = -1
    private var cachedOffset: Int = -1
    private var cachedDawnWeight: Float = 0f
    private var cachedDuskWeight: Float = 0f

    // Smooth vertical feathering mask keeping backlit twilight anchored to the sky & horizon band
    // and cleanly transparent over the lower foreground.
    private val horizonSkyMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xD8FFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0x9AFFFFFF.toInt(),
            0x2EFFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, 0.14f, 0.36f, 0.48f, 0.55f, TwilightAtmosphereRules.HORIZON_BACKLIGHT_FADE_END),
        Shader.TileMode.CLAMP,
    )

    // Subtle cool twilight indigo zenith depth (0%..30% height) contrasting with the warm horizon glow.
    private val zenithTwilightIndigoShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0x4416203C,
            0x2C242C4A,
            0x0E30324E,
            0x0030324E,
        ),
        floatArrayOf(0f, 0.12f, 0.24f, 0.34f),
        Shader.TileMode.CLAMP,
    )

    // Horizon-anchored Dawn atmospheric band: transparent at zenith and below horizon, peaking softly
    // along the horizon arc so light peeks through cloud gaps without a full-screen wash.
    private val dawnHorizonBandShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0x00E8A47C,
            0x14E8A67C,
            0x4EF4B47E,
            0x56F6C28A,
            0x1CC88A6C,
            0x00B87C64,
        ),
        floatArrayOf(0f, 0.16f, 0.32f, 0.41f, 0.51f, TwilightAtmosphereRules.HORIZON_BACKLIGHT_FADE_END),
        Shader.TileMode.CLAMP,
    )

    // Horizon-anchored Dusk atmospheric band: warm amber-coral concentrated along the horizon arc.
    private val duskHorizonBandShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0x00D87C58,
            0x14D88058,
            0x50E89054,
            0x58ECA260,
            0x1CB86C56,
            0x009E5E52,
        ),
        floatArrayOf(0f, 0.16f, 0.32f, 0.41f, 0.51f, TwilightAtmosphereRules.HORIZON_BACKLIGHT_FADE_END),
        Shader.TileMode.CLAMP,
    )

    // Directional backlit Dawn solar horizon bloom (east/left horizon).
    private val dawnHorizonBloomShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            0x96FFE2AA.toInt(),
            0x60F2B478,
            0x22D68E64,
            0x00B87A5A,
        ),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Directional backlit Dusk solar horizon bloom (west/right horizon).
    private val duskHorizonBloomShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            0x96FFD088.toInt(),
            0x60E89656,
            0x22C47052,
            0x00A45E4C,
        ),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    /**
     * Samples live clock-driven dawn/dusk weights (cached at 1-second cadence) using
     * [TwilightScheduleResolver].
     */
    fun sampleLiveWeights(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        offsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
        nowMs: Long = System.currentTimeMillis(),
    ): Pair<Float, Float> {
        val safeOffset = TwilightScheduleResolver.sanitizeOffsetMinutes(offsetMinutes)
        val paramsChanged = cachedSunrise != sunriseMinutes ||
            cachedSunset != sunsetMinutes ||
            cachedOffset != safeOffset
        if (paramsChanged || cachedCheckMs < 0L || abs(nowMs - cachedCheckMs) >= 1000L) {
            cachedCheckMs = nowMs
            cachedSunrise = sunriseMinutes
            cachedSunset = sunsetMinutes
            cachedOffset = safeOffset
            val currentMinutes = TwilightScheduleResolver.currentClockMinutes(nowMs)
            val weights = TwilightScheduleResolver.computeWeights(
                currentMinutes = currentMinutes,
                sunriseMinutes = sunriseMinutes,
                sunsetMinutes = sunsetMinutes,
                offsetMinutes = safeOffset,
            )
            cachedDawnWeight = weights.dawn
            cachedDuskWeight = weights.dusk
        }
        return cachedDawnWeight to cachedDuskWeight
    }

    /**
     * Renders the backlit dawn/dusk horizon gradient on the base sky layer strictly behind clouds
     * and precipitation.
     */
    fun drawSkyHorizonBackdrop(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        state: TwilightRenderState,
        hasCustomPhoto: Boolean = true,
    ) {
        if (!state.isActive || state.skyGlowAlpha <= 0.001f || width <= 1f || height <= 1f) return
        val totalDir = state.dawnWeight + state.duskWeight
        if (totalDir <= 0.001f) return

        val dawnShare = (state.dawnWeight / totalDir).coerceIn(0f, 1f)
        val duskShare = (state.duskWeight / totalDir).coerceIn(0f, 1f)
        val photoFactor = if (hasCustomPhoto) 1f else 0.92f
        val baseAlpha = (state.skyGlowAlpha * photoFactor).coerceIn(0f, 1f)
        val maskBottom = (height * TwilightAtmosphereRules.HORIZON_BACKLIGHT_FADE_END).coerceAtLeast(1f)

        val saveCount = canvas.saveLayer(0f, 0f, width, maskBottom, null)
        try {
            // 1. Subtle cool twilight zenith depth so the horizon glow reads as natural backlit sky,
            // never a flat monochrome orange tint across the screen.
            val zenithAlpha = (baseAlpha * 0.62f).coerceIn(0f, 0.36f)
            drawVerticalShader(
                canvas = canvas,
                width = width,
                height = height,
                drawBottom = maskBottom,
                shader = zenithTwilightIndigoShader,
                alpha = zenithAlpha,
            )

            // 2. Horizon-anchored Dawn backlit glow (east/left horizon arc).
            if (dawnShare > 0.001f) {
                val dawnAlpha = baseAlpha * dawnShare
                val breath = 0.93f + 0.07f * sin((2f * PI.toFloat() * elapsedSec / 13.5f))
                val driftX = sin(elapsedSec * 0.14f) * width * 0.025f
                drawVerticalShader(
                    canvas = canvas,
                    width = width,
                    height = height,
                    drawBottom = maskBottom,
                    shader = dawnHorizonBandShader,
                    alpha = (dawnAlpha * 0.84f * breath).coerceIn(0f, 1f),
                )
                drawRadialEllipse(
                    canvas = canvas,
                    cx = width * 0.18f + driftX,
                    cy = height * 0.36f,
                    rx = width * 0.84f,
                    ry = height * 0.24f,
                    angleDeg = -5f,
                    shader = dawnHorizonBloomShader,
                    alpha = (dawnAlpha * 0.92f * breath).coerceIn(0f, 1f),
                )
            }

            // 3. Horizon-anchored Dusk backlit glow (west/right horizon arc).
            if (duskShare > 0.001f) {
                val duskAlpha = baseAlpha * duskShare
                val breath = 0.93f + 0.07f * sin((2f * PI.toFloat() * elapsedSec / 14.2f) + 1.1f)
                val driftX = sin(elapsedSec * 0.14f + 1.3f) * width * 0.025f
                drawVerticalShader(
                    canvas = canvas,
                    width = width,
                    height = height,
                    drawBottom = maskBottom,
                    shader = duskHorizonBandShader,
                    alpha = (duskAlpha * 0.84f * breath).coerceIn(0f, 1f),
                )
                drawRadialEllipse(
                    canvas = canvas,
                    cx = width * 0.82f + driftX,
                    cy = height * 0.36f,
                    rx = width * 0.84f,
                    ry = height * 0.24f,
                    angleDeg = 5f,
                    shader = duskHorizonBloomShader,
                    alpha = (duskAlpha * 0.92f * breath).coerceIn(0f, 1f),
                )
            }

            // Softly feather the backlit horizon layer to 0% well before the lower foreground.
            matrix.reset()
            matrix.setScale(1f, height)
            horizonSkyMaskShader.setLocalMatrix(matrix)
            maskPaint.shader = horizonSkyMaskShader
            canvas.drawRect(0f, 0f, width, maskBottom, maskPaint)
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun drawVerticalShader(
        canvas: Canvas,
        width: Float,
        height: Float,
        drawBottom: Float,
        shader: Shader,
        alpha: Float,
    ) {
        val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaByte <= 0) return
        shaderPaint.shader = shader
        shaderPaint.color = Color.WHITE
        shaderPaint.alpha = alphaByte
        matrix.reset()
        matrix.setScale(1f, height)
        shader.setLocalMatrix(matrix)
        canvas.drawRect(0f, 0f, width, drawBottom, shaderPaint)
        shaderPaint.shader = null
    }

    private fun drawRadialEllipse(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        angleDeg: Float,
        shader: Shader,
        alpha: Float,
    ) {
        val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaByte <= 0 || rx <= 0.5f || ry <= 0.5f) return
        shaderPaint.shader = shader
        shaderPaint.color = Color.WHITE
        shaderPaint.alpha = alphaByte
        if (angleDeg == 0f) {
            matrix.reset()
            matrix.setScale(rx, ry)
            matrix.postTranslate(cx, cy)
            shader.setLocalMatrix(matrix)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, shaderPaint)
        } else {
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angleDeg)
            matrix.reset()
            matrix.setScale(rx, ry)
            shader.setLocalMatrix(matrix)
            canvas.drawOval(-rx, -ry, rx, ry, shaderPaint)
            canvas.restore()
        }
        shaderPaint.shader = null
    }
}
