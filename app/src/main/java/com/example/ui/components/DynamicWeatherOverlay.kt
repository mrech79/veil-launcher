package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural weather atmosphere profiles rendered continuously behind Veil Launcher widgets.
 */
enum class WeatherVisualProfile {
    CLEAR_SUN,
    OVERCAST,
    PRE_STORM_OVERCAST,
    FOG,
    LIGHT_RAIN,
    HEAVY_STORM,
    DUSK_DAWN,
    CLEAR_NIGHT,
}

internal const val SKY_CLOUD_MAX_Y_NORM = 0.48f
internal const val SKY_HORIZON_FADE_START = 0.34f
internal const val SKY_HORIZON_FADE_END = 0.54f
internal const val MAX_DUSK_DAWN_PROGRESSION_ALPHA = 0.58f
internal const val LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE = 0.78f
internal const val DAWN_BEFORE_SUNRISE_MINS = 30f
internal const val DAWN_AFTER_SUNRISE_MINS = 45f
internal const val DUSK_BEFORE_SUNSET_MINS = 45f
internal const val DUSK_AFTER_SUNSET_MINS = 30f
internal const val OVERCAST_TWILIGHT_AMBER_SCALE = 0.50f
internal const val PRE_STORM_TWILIGHT_AMBER_SCALE = 0.42f

internal fun clampDuskDawnProgression(rawIntensity: Float): Float =
    rawIntensity.coerceIn(0f, 1f).coerceAtMost(MAX_DUSK_DAWN_PROGRESSION_ALPHA)

internal fun computeEffectiveDuskDawnAlpha(
    rawAlpha: Float,
    isLockScreen: Boolean = false,
): Float {
    val capped = rawAlpha.coerceIn(0f, MAX_DUSK_DAWN_PROGRESSION_ALPHA)
    return if (isLockScreen) capped * LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE else capped
}

internal val DUSK_DAWN_SKY_GRADIENT_COLORS = intArrayOf(
    0x441B2340.toInt(),
    0x3C3E3958.toInt(),
    0x4CB87D52.toInt(),
    0x5CE09F58.toInt(),
    0x28D8964E,
    0x00C88648,
)

/**
 * Maps a WMO weather interpretation code, optional precipitation probability (%),
 * and time-of-day parameters to the corresponding [WeatherVisualProfile].
 */
fun mapWeatherToProfile(
    wmoCode: Int?,
    precipitationProbability: Int? = null,
    isDay: Boolean? = null,
    sunriseTimeIso: String? = null,
    sunsetTimeIso: String? = null,
    nowMs: Long = System.currentTimeMillis(),
): WeatherVisualProfile {
    val weights = computeTimeOfDayWeights(
        nowMs = nowMs,
        isDay = isDay,
        sunriseTimeIso = sunriseTimeIso,
        sunsetTimeIso = sunsetTimeIso,
    )
    val isTwilight = (weights.sunrise + weights.sunset) >= 0.35f
    val isNight = weights.night >= 0.55f

    return when (wmoCode) {
        63, 65, 81, 82, in 95..99 -> WeatherVisualProfile.HEAVY_STORM
        in 51..57, 61, 66, 67, 71, 73, 75, 77, 80, 85, 86 -> WeatherVisualProfile.LIGHT_RAIN
        45, 48 -> WeatherVisualProfile.FOG
        2, 3 -> when {
            precipitationProbability != null && precipitationProbability >= 60 ->
                WeatherVisualProfile.PRE_STORM_OVERCAST
            isTwilight && wmoCode == 2 -> WeatherVisualProfile.DUSK_DAWN
            else -> WeatherVisualProfile.OVERCAST
        }
        0, 1, null -> when {
            isTwilight -> WeatherVisualProfile.DUSK_DAWN
            isNight -> WeatherVisualProfile.CLEAR_NIGHT
            else -> WeatherVisualProfile.CLEAR_SUN
        }
        else -> when {
            isTwilight -> WeatherVisualProfile.DUSK_DAWN
            isNight -> WeatherVisualProfile.CLEAR_NIGHT
            else -> WeatherVisualProfile.CLEAR_SUN
        }
    }
}

/**
 * Resolves the active [WeatherVisualProfile] taking an optional user preview override
 * ([com.example.model.DynamicPreviewWeatherMode]) into account before falling back to live weather.
 */
fun resolveWeatherVisualProfile(
    previewOverrideMode: String,
    wmoCode: Int?,
    precipitationProbability: Int? = null,
    isDay: Boolean? = null,
    sunriseTimeIso: String? = null,
    sunsetTimeIso: String? = null,
    nowMs: Long = System.currentTimeMillis(),
): WeatherVisualProfile = when (previewOverrideMode) {
    com.example.model.DynamicPreviewWeatherMode.SUNNY -> WeatherVisualProfile.CLEAR_SUN
    com.example.model.DynamicPreviewWeatherMode.CLOUDY -> WeatherVisualProfile.OVERCAST
    com.example.model.DynamicPreviewWeatherMode.OVERCAST_PRE_STORM -> WeatherVisualProfile.PRE_STORM_OVERCAST
    com.example.model.DynamicPreviewWeatherMode.FOG -> WeatherVisualProfile.FOG
    com.example.model.DynamicPreviewWeatherMode.RAIN -> WeatherVisualProfile.LIGHT_RAIN
    com.example.model.DynamicPreviewWeatherMode.STORM -> WeatherVisualProfile.HEAVY_STORM
    com.example.model.DynamicPreviewWeatherMode.DUSK_DAWN -> WeatherVisualProfile.DUSK_DAWN
    com.example.model.DynamicPreviewWeatherMode.NIGHT -> WeatherVisualProfile.CLEAR_NIGHT
    else -> mapWeatherToProfile(
        wmoCode = wmoCode,
        precipitationProbability = precipitationProbability,
        isDay = isDay,
        sunriseTimeIso = sunriseTimeIso,
        sunsetTimeIso = sunsetTimeIso,
        nowMs = nowMs,
    )
}

/**
 * Lightweight, battery-friendly procedural weather overlay rendered with Android Canvas.
 *
 * - Suspends frame updates automatically when the host lifecycle leaves [Lifecycle.State.STARTED].
 * - Smoothly crossfades when [profile] changes without resetting the continuous animation clock.
 * - Reads animation time exclusively inside the Canvas draw phase to avoid Compose recompositions.
 * - Pre-allocates shaders, paints, matrices, and particle specs for zero per-frame GC churn.
 */
@Composable
fun DynamicWeatherOverlay(
    profile: WeatherVisualProfile,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    alpha: Float = 1f,
    isDay: Boolean? = null,
    sunriseTimeIso: String? = null,
    sunsetTimeIso: String? = null,
    isPreviewOverride: Boolean = false,
    isLockScreen: Boolean = false,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val elapsedSecState = remember { mutableDoubleStateOf(0.0) }
    val resources = remember { WeatherOverlayResources() }
    val timeOfDayController = remember { TimeOfDayController() }

    var activeProfile by remember { mutableStateOf(profile) }
    var previousProfile by remember { mutableStateOf<WeatherVisualProfile?>(null) }
    val transitionProgress = remember { Animatable(1f) }

    LaunchedEffect(profile) {
        if (profile != activeProfile) {
            previousProfile = activeProfile
            activeProfile = profile
            transitionProgress.snapTo(0f)
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            )
            previousProfile = null
        }
    }

    LaunchedEffect(lifecycleOwner, enabled) {
        if (!enabled) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        // Clamp frame delta so background->foreground transitions never cause visual jumps.
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                        elapsedSecState.doubleValue += dtSec
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("dynamic_weather_overlay"),
    ) {
        val masterAlpha = alpha.coerceIn(0f, 1f)
        if (masterAlpha <= 0.001f || size.width <= 1f || size.height <= 1f) return@Canvas

        val t = elapsedSecState.doubleValue
        val timeWeights = if (isPreviewOverride) {
            TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f)
        } else {
            timeOfDayController.update(
                tSec = t,
                nowMs = System.currentTimeMillis(),
                isDay = isDay,
                sunriseTimeIso = sunriseTimeIso,
                sunsetTimeIso = sunsetTimeIso,
            )
        }
        val progress = transitionProgress.value.coerceIn(0f, 1f)
        val outgoing = previousProfile
        if (outgoing != null && progress < 0.999f) {
            drawProfile(outgoing, t, masterAlpha * (1f - progress), timeWeights, isPreviewOverride, isLockScreen, resources)
            drawProfile(activeProfile, t, masterAlpha * progress, timeWeights, isPreviewOverride, isLockScreen, resources)
        } else {
            drawProfile(activeProfile, t, masterAlpha, timeWeights, isPreviewOverride, isLockScreen, resources)
        }
    }
}

private fun DrawScope.drawProfile(
    profile: WeatherVisualProfile,
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    isPreviewOverride: Boolean,
    isLockScreen: Boolean,
    resources: WeatherOverlayResources,
) {
    if (masterAlpha <= 0.001f) return
    when (profile) {
        WeatherVisualProfile.CLEAR_SUN -> {
            if (isPreviewOverride) {
                drawClearSun(t, masterAlpha, TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f), isLockScreen, resources)
            } else {
                val rawTwilight = (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f)
                val smoothTwilight = rawTwilight * MAX_DUSK_DAWN_PROGRESSION_ALPHA
                if (timeWeights.day > 0.001f) {
                    drawClearSun(t, masterAlpha * timeWeights.day, TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f), isLockScreen, resources)
                }
                if (smoothTwilight > 0.001f) {
                    drawDuskDawn(
                        t = t,
                        masterAlpha = masterAlpha * smoothTwilight,
                        sunriseWeight = timeWeights.sunrise,
                        sunsetWeight = timeWeights.sunset,
                        isLockScreen = isLockScreen,
                        res = resources,
                    )
                }
                if (timeWeights.night > 0.001f) {
                    drawClearNight(t, masterAlpha * timeWeights.night, resources)
                }
            }
        }
        WeatherVisualProfile.OVERCAST -> drawOvercast(t, masterAlpha, timeWeights, isPreviewOverride, isLockScreen, resources)
        WeatherVisualProfile.PRE_STORM_OVERCAST -> drawPreStormOvercast(t, masterAlpha, timeWeights, isPreviewOverride, isLockScreen, resources)
        WeatherVisualProfile.FOG -> drawFog(t, masterAlpha, resources)
        WeatherVisualProfile.LIGHT_RAIN -> drawLightRain(t, masterAlpha, resources)
        WeatherVisualProfile.HEAVY_STORM -> drawHeavyStorm(t, masterAlpha, resources)
        WeatherVisualProfile.DUSK_DAWN -> {
            val rawTwilight = if (isPreviewOverride) {
                1f
            } else {
                (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f).coerceAtLeast(0.35f)
            }
            val smoothTwilight = rawTwilight * MAX_DUSK_DAWN_PROGRESSION_ALPHA
            val sunriseWeight = if (isPreviewOverride) 0f else timeWeights.sunrise
            val sunsetWeight = if (isPreviewOverride) 1f else timeWeights.sunset
            drawDuskDawn(
                t = t,
                masterAlpha = masterAlpha * smoothTwilight,
                sunriseWeight = sunriseWeight,
                sunsetWeight = sunsetWeight,
                isLockScreen = isLockScreen,
                res = resources,
            )
            if (!isPreviewOverride && timeWeights.night > 0.001f) {
                drawClearNight(t, masterAlpha * timeWeights.night * 0.65f, resources)
            }
        }
        WeatherVisualProfile.CLEAR_NIGHT -> {
            drawClearNight(t, masterAlpha, resources)
            if (!isPreviewOverride) {
                val rawTwilight = (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f)
                if (rawTwilight > 0.001f) {
                    val effectiveTwilight = computeEffectiveDuskDawnAlpha(
                        rawAlpha = masterAlpha * rawTwilight * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                        isLockScreen = isLockScreen,
                    )
                    drawIntoCanvas { canvas ->
                        drawDirectionalDawnDuskAmber(
                            nativeCanvas = canvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            t = t,
                            sunriseWeight = timeWeights.sunrise,
                            sunsetWeight = timeWeights.sunset,
                            effectiveAlpha = effectiveTwilight,
                            skyStrengthScale = 1f,
                            res = resources,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawClearSun(
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    isLockScreen: Boolean = false,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    val dayFactor = timeWeights.day
    val sunriseFactor = clampDuskDawnProgression(timeWeights.sunrise)
    val sunsetFactor = clampDuskDawnProgression(timeWeights.sunset)
    val goldenHourFactor = clampDuskDawnProgression(sunriseFactor + sunsetFactor)
    val warmSunFactor = (dayFactor + goldenHourFactor * 0.85f).coerceIn(0f, 1f)
    val nightFactor = timeWeights.night

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1 & 2. Sky-constrained directional Sunrise / Sunset Amber Gradient (upper ~54% sky only).
        val rawTwilight = (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f)
        if (rawTwilight > 0.001f) {
            val effectiveTwilight = computeEffectiveDuskDawnAlpha(
                rawAlpha = masterAlpha * rawTwilight * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
                isLockScreen = isLockScreen,
            )
            drawDirectionalDawnDuskAmber(
                nativeCanvas = native,
                width = w,
                height = h,
                t = t,
                sunriseWeight = timeWeights.sunrise,
                sunsetWeight = timeWeights.sunset,
                effectiveAlpha = effectiveTwilight,
                skyStrengthScale = 1f,
                res = res,
            )
        }

        // 3. Daytime & Golden-Hour Sun Bloom + Volumetric Light Shafts (fades out cleanly at night).
        if (warmSunFactor > 0.001f) {
            val bloomDriftX = sin((2.0 * PI * t / 9.5)).toFloat() * w * 0.036f
            val bloomDriftY = cos((2.0 * PI * t / 11.2)).toFloat() * h * 0.012f
            val bloomPulse = 0.5f + 0.5f * sin((2.0 * PI * t / 6.2)).toFloat()
            val bloomBreath = 0.095f + 0.045f * bloomPulse
            val bloomAlpha = bloomBreath * warmSunFactor * masterAlpha

            if (dayFactor > 0.001f) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = w * 0.16f + bloomDriftX,
                    cy = h * 0.05f + bloomDriftY,
                    rx = max(w, h) * (0.46f + 0.04f * bloomPulse),
                    ry = max(w, h) * (0.38f + 0.03f * bloomPulse),
                    angleDeg = 0f,
                    shader = res.sunRayShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bloomAlpha * (dayFactor / warmSunFactor),
                )
            }
            if (goldenHourFactor > 0.001f) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = w * (if (sunriseFactor >= sunsetFactor) 0.16f else 0.84f) + bloomDriftX,
                    cy = h * 0.14f + bloomDriftY,
                    rx = max(w, h) * (0.48f + 0.04f * bloomPulse),
                    ry = max(w, h) * (0.40f + 0.03f * bloomPulse),
                    angleDeg = 0f,
                    shader = res.amberSunRayShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bloomAlpha * (goldenHourFactor * 0.85f / warmSunFactor),
                )
            }

            // 7 volumetric sun rays with lively bidirectional swaying/shimmering drift, pulsing intensity,
            // and extended multi-stop alpha fade-out that feathers to 0% well before the ray boundary.
            for (i in res.sunShafts.indices) {
                val shaft = res.sunShafts[i]
                val primary = 0.5f + 0.5f * sin((2.0 * PI * t / shaft.cycleSec) + shaft.phaseRad).toFloat()
                val shimmer = 0.5f + 0.5f * sin((2.0 * PI * t / (shaft.cycleSec * 0.53)) + shaft.phaseRad * 1.9).toFloat()
                val microShimmer = 0.5f + 0.5f * cos((2.0 * PI * t / (shaft.cycleSec * 0.34)) - shaft.phaseRad * 1.3).toFloat()
                val wave = primary * 0.62f + shimmer * 0.26f + microShimmer * 0.12f
                val baseShaftAlpha = shaft.minAlpha + wave * (shaft.maxAlpha - shaft.minAlpha)

                // Bidirectional lateral drift + harmonic counter-sway + breathing angle & reach.
                val swayPrimary = sin((2.0 * PI * t / shaft.swayCycleSec) + shaft.phaseRad * 0.85).toFloat()
                val swaySecondary = cos((2.0 * PI * t / (shaft.swayCycleSec * 0.61)) - shaft.anglePhaseRad).toFloat()
                val swayX = (swayPrimary * 0.72f + swaySecondary * 0.28f) * w * shaft.swayAmpNorm
                val swayY = cos((2.0 * PI * t / (shaft.swayCycleSec * 0.82)) + shaft.phaseRad).toFloat() * h * 0.018f
                val angleOffset = (
                    sin((2.0 * PI * t / shaft.angleCycleSec) + shaft.anglePhaseRad).toFloat() * 0.74f +
                        cos((2.0 * PI * t / (shaft.angleCycleSec * 0.58)) + shaft.phaseRad).toFloat() * 0.26f
                    ) * shaft.angleBreathDeg
                val widthScale = 0.84f + 0.32f * wave
                val lengthScale = 0.94f + 0.12f * primary
                val cx = w * shaft.centerXNorm + swayX
                val cy = h * shaft.centerYNorm + swayY
                val rx = w * shaft.halfWidthNorm * widthScale
                val ry = h * shaft.halfLengthNorm * lengthScale
                val angle = shaft.angleDeg + angleOffset

                if (dayFactor > 0.001f) {
                    drawRadialEllipse(
                        nativeCanvas = native,
                        cx = cx,
                        cy = cy,
                        rx = rx,
                        ry = ry,
                        angleDeg = angle,
                        shader = res.sunRayShader,
                        paint = res.shaderPaint,
                        matrix = res.matrix,
                        alpha = baseShaftAlpha * dayFactor * masterAlpha,
                    )
                }
                if (goldenHourFactor > 0.001f) {
                    drawRadialEllipse(
                        nativeCanvas = native,
                        cx = cx,
                        cy = cy,
                        rx = rx,
                        ry = ry,
                        angleDeg = angle,
                        shader = res.amberSunRayShader,
                        paint = res.shaderPaint,
                        matrix = res.matrix,
                        alpha = baseShaftAlpha * goldenHourFactor * 0.85f * masterAlpha,
                    )
                }
            }
        }

        // 4. Nighttime Moon Glow (soft cool silver-blue #CFE0FF / #DCE8FF, calm ~8%-14% alpha, gentle drift).
        if (nightFactor > 0.001f) {
            val nightAlpha = nightFactor * masterAlpha
            drawFullScreenShader(
                nativeCanvas = native,
                width = w,
                height = h,
                shader = res.moonWashShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = nightAlpha,
            )

            val moonDriftX = sin((2.0 * PI * t / 18.0)).toFloat() * w * 0.022f
            val moonDriftY = cos((2.0 * PI * t / 21.0)).toFloat() * h * 0.012f
            val moonBreath = 0.5f + 0.5f * sin((2.0 * PI * t / 14.5)).toFloat()
            val haloAlpha = (0.095f + 0.035f * moonBreath) * nightAlpha

            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * 0.76f + moonDriftX,
                cy = h * 0.14f + moonDriftY,
                rx = max(w, h) * 0.44f,
                ry = max(w, h) * 0.36f,
                angleDeg = 0f,
                shader = res.moonGlowShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = haloAlpha,
            )

            for (i in res.moonGlowBands.indices) {
                val band = res.moonGlowBands[i]
                val bandWave = 0.5f + 0.5f * sin((2.0 * PI * t / band.cycleSec) + band.phaseRad).toFloat()
                val bandAlpha = (band.minAlpha + bandWave * (band.maxAlpha - band.minAlpha)) * nightAlpha
                val driftX = sin((2.0 * PI * t / band.swayCycleSec) + band.phaseRad).toFloat() * w * band.swayAmpNorm
                val driftAngle = sin((2.0 * PI * t / band.angleCycleSec) + band.anglePhaseRad).toFloat() * band.angleBreathDeg

                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = w * band.centerXNorm + driftX,
                    cy = h * band.centerYNorm,
                    rx = w * band.halfWidthNorm,
                    ry = h * band.halfLengthNorm,
                    angleDeg = band.angleDeg + driftAngle,
                    shader = res.moonBeamShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bandAlpha,
                )
            }
        }

        // 5. Floating dust motes (smoothly drifting & twinkling; cool silver-blue tint & calmer alpha at night).
        val moteAlphaScale = (warmSunFactor + nightFactor * 0.38f).coerceIn(0.35f, 1f)
        val moteDayWeight = if (warmSunFactor + nightFactor > 0.001f) {
            warmSunFactor / (warmSunFactor + nightFactor)
        } else {
            1f
        }
        val moteNightWeight = 1f - moteDayWeight

        for (i in res.dustMotes.indices) {
            val mote = res.dustMotes[i]
            val marginX = 0.08f
            val marginY = 0.08f
            val uY = wrap01(mote.phaseY - mote.speedY * t)
            val uX = wrap01(mote.phaseX + mote.speedX * t)
            val sway = sin((2.0 * PI * t / mote.swayPeriodSec) + mote.twinklePhase).toFloat() *
                mote.swayAmpDp.dp.toPx()

            val cx = (-marginX + uX * (1f + 2f * marginX)) * w + sway
            val cy = (-marginY + uY * (1f + 2f * marginY)) * h
            val radiusPx = mote.radiusDp.dp.toPx()

            val rawTwinkle = 0.5f + 0.5f * sin((2.0 * PI * t / mote.twinklePeriodSec) + mote.twinklePhase).toFloat()
            val smoothTwinkle = rawTwinkle * rawTwinkle * (3f - 2f * rawTwinkle)
            val twinkle = 0.42f + 0.58f * smoothTwinkle
            val moteAlpha = mote.baseAlpha * twinkle * moteAlphaScale * masterAlpha

            if (moteDayWeight > 0.001f) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx,
                    cy = cy,
                    rx = radiusPx * 2.8f,
                    ry = radiusPx * 2.8f,
                    angleDeg = 0f,
                    shader = res.moteGlowShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = moteAlpha * 0.45f * moteDayWeight,
                )
                res.fillPaint.color = COLOR_MOTE_CORE
                res.fillPaint.alpha = (moteAlpha * moteDayWeight * 255f).roundToInt().coerceIn(0, 255)
                native.drawCircle(cx, cy, radiusPx, res.fillPaint)
            }

            if (moteNightWeight > 0.001f) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx,
                    cy = cy,
                    rx = radiusPx * 2.6f,
                    ry = radiusPx * 2.6f,
                    angleDeg = 0f,
                    shader = res.moonMoteGlowShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = moteAlpha * 0.40f * moteNightWeight,
                )
                res.fillPaint.color = COLOR_MOON_MOTE_CORE
                res.fillPaint.alpha = (moteAlpha * moteNightWeight * 255f).roundToInt().coerceIn(0, 255)
                native.drawCircle(cx, cy, radiusPx * 0.9f, res.fillPaint)
            }
        }
    }
}

private fun DrawScope.drawOvercast(
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    isPreviewOverride: Boolean = false,
    isLockScreen: Boolean = false,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height
    val rawTwilight = if (isPreviewOverride) 0f else (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f)
    val effectiveTwilight = if (rawTwilight > 0.001f) {
        computeEffectiveDuskDawnAlpha(
            rawAlpha = masterAlpha * rawTwilight * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
            isLockScreen = isLockScreen,
        )
    } else {
        0f
    }

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Light upper-sky slate tint only (keeps the lower half clear instead of a flat full-screen haze).
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.overcastWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // Soft warm dawn/dusk amber sky glow behind the upper-sky cloud deck (~50% of clear-sky strength total).
        if (effectiveTwilight > 0.001f) {
            drawDirectionalDawnDuskAmber(
                nativeCanvas = native,
                width = w,
                height = h,
                t = t,
                sunriseWeight = timeWeights.sunrise,
                sunsetWeight = timeWeights.sunset,
                effectiveAlpha = effectiveTwilight,
                skyStrengthScale = OVERCAST_TWILIGHT_AMBER_SCALE * 0.65f,
                res = res,
            )
        }

        // Faint muted sun glow peeking behind the upper cloud deck (fades down at night).
        val sunVisibility = 1f - timeWeights.night * 0.78f
        val sunBreath = (0.095f + 0.025f * sin((2.0 * PI * t / 11.5)).toFloat()) * sunVisibility
        val sunRadius = min(w, h) * 0.42f
        drawRadialEllipse(
            nativeCanvas = native,
            cx = w * 0.68f,
            cy = h * 0.18f,
            rx = sunRadius * 1.15f,
            ry = min(sunRadius * 0.92f, h * 0.24f),
            angleDeg = 0f,
            shader = res.mutedSunShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = sunBreath * masterAlpha,
        )

        // 3 distinct parallax layers of sculpted cumulus/stratus cloud formations in the upper sky with horizon fade.
        drawCloudFormations(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            formations = res.overcastCloudFormations,
            bodyShaders = res.overcastCloudBodyShaders,
            highlightShaders = res.overcastCloudHighlightShaders,
            shadowShaders = res.overcastCloudShadowShaders,
            res = res,
            masterAlpha = masterAlpha,
        )

        // Warm dawn/dusk amber glaze softly blending across the upper-sky cloud layer so cloudy mornings still feel golden.
        if (effectiveTwilight > 0.001f) {
            drawDirectionalDawnDuskAmber(
                nativeCanvas = native,
                width = w,
                height = h,
                t = t,
                sunriseWeight = timeWeights.sunrise,
                sunsetWeight = timeWeights.sunset,
                effectiveAlpha = effectiveTwilight,
                skyStrengthScale = OVERCAST_TWILIGHT_AMBER_SCALE * 0.45f,
                res = res,
            )
        }
    }
}

private fun DrawScope.drawFog(
    t: Double,
    masterAlpha: Float,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Upper-sky atmospheric mist veil fading cleanly to 0% by the horizon so lower wallpaper stays sharp.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.fogWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // Slow-drifting upper-sky mist banks masked smoothly to 0% opacity by the horizon.
        drawWithHorizonFadeMask(native, w, h, res) {
            for (i in res.fogBanks.indices) {
                val bank = res.fogBanks[i]
                val rx = w * bank.rxNorm
                val ry = h * bank.ryNorm
                val spanX = w + rx * 2.4f
                val uX = wrap01(bank.phaseX + bank.speedX * t)
                val cx = -rx * 1.2f + uX * spanX
                val bobY = sin((2.0 * PI * t / bank.bobPeriodSec) + bank.breathPhase).toFloat() * h * 0.008f
                val cy = (h * bank.yNorm + bobY).coerceAtMost((h * SKY_CLOUD_MAX_Y_NORM - ry).coerceAtLeast(0f))

                // Soft dual-harmonic opacity wave so mist banks thicken and thin organically as they drift.
                val primaryWave = 0.5f + 0.5f * sin((2.0 * PI * t / bank.breathPeriodSec) + bank.breathPhase).toFloat()
                val rippleWave = 0.5f + 0.5f * cos((2.0 * PI * t / (bank.breathPeriodSec * 0.57)) + uX * 4.2).toFloat()
                val opacityWave = primaryWave * 0.72f + rippleWave * 0.28f
                val bankAlpha = (bank.minAlpha + (bank.maxAlpha - bank.minAlpha) * opacityWave) * masterAlpha
                val shader = res.fogBankShaders[bank.shaderIndex]

                // Main upper-sky rolling mist belly
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx,
                    cy = cy,
                    rx = rx,
                    ry = ry,
                    angleDeg = 0f,
                    shader = shader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bankAlpha,
                )

                // Trailing & leading wispy mist shoulders for layered rolling bank silhouette
                val wispShift = sin((2.0 * PI * t / (bank.bobPeriodSec * 1.15)) + bank.breathPhase * 1.4).toFloat() * rx * 0.08f
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx - rx * 0.44f + wispShift,
                    cy = cy - ry * 0.20f,
                    rx = rx * 0.72f,
                    ry = ry * 0.76f,
                    angleDeg = 0f,
                    shader = shader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bankAlpha * 0.68f,
                )
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx + rx * 0.42f - wispShift,
                    cy = cy + ry * 0.14f,
                    rx = rx * 0.68f,
                    ry = ry * 0.72f,
                    angleDeg = 0f,
                    shader = shader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bankAlpha * 0.62f,
                )
            }
        }
    }
}

private fun DrawScope.drawLightRain(
    t: Double,
    masterAlpha: Float,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        // Subtle cool damp upper tint.
        drawFullVerticalGradient(
            nativeCanvas = canvas.nativeCanvas,
            width = w,
            height = h,
            shader = res.lightRainWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )
    }

    // Natural, steady rainfall: shorter raindrop streaks falling at a calm, realistic pace.
    drawRainStreaks(
        t = t,
        streaks = res.lightRainBgStreaks,
        slopeXPerY = 0.135f,
        baseColor = COLOR_LIGHT_RAIN,
        masterAlpha = masterAlpha,
    )
    drawRainStreaks(
        t = t,
        streaks = res.lightRainStreaks,
        slopeXPerY = 0.155f,
        baseColor = COLOR_LIGHT_RAIN,
        masterAlpha = masterAlpha,
    )

    // Realistic glass water droplets: small static beads that grow/merge and occasionally drip downward.
    drawIntoCanvas { canvas ->
        drawScreenDroplets(
            nativeCanvas = canvas.nativeCanvas,
            width = w,
            height = h,
            t = t,
            droplets = res.lightDroplets,
            windSlant = 0.045f,
            drawTrails = true,
            res = res,
            masterAlpha = masterAlpha,
        )
    }
}

private fun DrawScope.drawPreStormOvercast(
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights = TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f),
    isPreviewOverride: Boolean = false,
    isLockScreen: Boolean = false,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height
    val rawTwilight = if (isPreviewOverride) 0f else (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f)
    val effectiveTwilight = if (rawTwilight > 0.001f) {
        computeEffectiveDuskDawnAlpha(
            rawAlpha = masterAlpha * rawTwilight * MAX_DUSK_DAWN_PROGRESSION_ALPHA,
            isLockScreen = isLockScreen,
        )
    } else {
        0f
    }

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1. Brooding dark-grey atmospheric canopy wash confined to upper sky, fading to 0% by horizon.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.preStormWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // 2. Subtle pale slate break along the upper-sky horizon rim beneath the storm shelf (masked to 0% at horizon).
        val breakBreath = 0.88f + 0.12f * sin((2.0 * PI * t / 14.0)).toFloat()
        drawWithHorizonFadeMask(native, w, h, res) {
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * 0.50f,
                cy = h * 0.43f,
                rx = w * 1.05f,
                ry = h * 0.085f,
                angleDeg = 0f,
                shader = res.preStormHorizonBreakShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = 0.24f * breakBreath * masterAlpha,
            )
        }

        // 3. Multi-layered brooding dark-grey cloud canopy strictly in the upper sky with soft horizon fade.
        drawCloudLayers(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            layers = res.preStormClouds,
            shaders = res.preStormCloudShaders,
            res = res,
            masterAlpha = masterAlpha,
        )

        // 4. Soft warm dawn/dusk amber glow (~42% clear-sky strength) blending into upper sky clouds during twilight.
        if (effectiveTwilight > 0.001f) {
            drawDirectionalDawnDuskAmber(
                nativeCanvas = native,
                width = w,
                height = h,
                t = t,
                sunriseWeight = timeWeights.sunrise,
                sunsetWeight = timeWeights.sunset,
                effectiveAlpha = effectiveTwilight,
                skyStrengthScale = PRE_STORM_TWILIGHT_AMBER_SCALE,
                res = res,
            )
        }
    }
}

private fun DrawScope.drawDuskDawn(
    t: Double,
    masterAlpha: Float,
    sunriseWeight: Float = 0f,
    sunsetWeight: Float = 1f,
    isLockScreen: Boolean = false,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height
    val effectiveAlpha = computeEffectiveDuskDawnAlpha(
        rawAlpha = masterAlpha,
        isLockScreen = isLockScreen,
    )
    if (effectiveAlpha <= 0.001f) return

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1. Soft translucent indigo-to-amber upper-sky gradient strictly fading to 0% by SKY_HORIZON_FADE_END (~54%).
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.duskDawnSkyShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = effectiveAlpha,
        )

        // 2. Directional warm amber/gold sunrise & sunset gradient constrained to the upper sky with smooth horizon fade.
        val resolvedSunrise = if (sunriseWeight + sunsetWeight > 0.001f) sunriseWeight else 0f
        val resolvedSunset = if (sunriseWeight + sunsetWeight > 0.001f) sunsetWeight else 1f
        drawDirectionalDawnDuskAmber(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            sunriseWeight = resolvedSunrise,
            sunsetWeight = resolvedSunset,
            effectiveAlpha = effectiveAlpha,
            skyStrengthScale = 1f,
            res = res,
        )

        // 3. Soft warm golden horizon crest glow strictly masked above SKY_HORIZON_FADE_END so lower foreground stays crisp.
        val glowDriftX = sin((2.0 * PI * t / 18.0)).toFloat() * w * 0.04f
        val glowBreath = 0.90f + 0.10f * sin((2.0 * PI * t / 12.5)).toFloat()
        val sunSideX = if (resolvedSunrise >= resolvedSunset) 0.24f else 0.76f
        drawWithHorizonFadeMask(native, w, h, res) {
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * 0.50f + glowDriftX,
                cy = h * 0.42f,
                rx = w * 0.98f,
                ry = h * 0.18f,
                angleDeg = 0f,
                shader = res.duskDawnHorizonGlowShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = 0.34f * glowBreath * effectiveAlpha,
            )
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * sunSideX - glowDriftX * 0.5f,
                cy = h * 0.38f,
                rx = w * 0.68f,
                ry = h * 0.15f,
                angleDeg = if (resolvedSunrise >= resolvedSunset) -5f else 5f,
                shader = res.duskDawnSunCoreShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = 0.28f * glowBreath * effectiveAlpha,
            )
        }

        // 4. Subtle early twilight stars high in the deep indigo zenith.
        val starIntensity = (effectiveAlpha / MAX_DUSK_DAWN_PROGRESSION_ALPHA).coerceIn(0f, 1f)
        for (i in res.nightStars.indices) {
            val star = res.nightStars[i]
            if (star.yNorm > 0.34f) continue
            val altitudeFade = (1f - star.yNorm / 0.34f).coerceIn(0f, 1f)
            val twinkle = 0.55f + 0.45f * sin((2.0 * PI * t / star.twinklePeriodSec) + star.phase).toFloat()
            val starAlpha = star.baseAlpha * 0.44f * altitudeFade * twinkle * starIntensity
            res.fillPaint.color = COLOR_MOON_MOTE_CORE
            res.fillPaint.alpha = (starAlpha * 255f).roundToInt().coerceIn(0, 255)
            native.drawCircle(star.xNorm * w, star.yNorm * h, star.radiusDp.dp.toPx(), res.fillPaint)
        }

        // 5. Soft twilight cloud deck confined to upper sky with soft horizon fade-out.
        drawWithHorizonFadeMask(native, w, h, res) {
            for (i in res.duskDawnClouds.indices) {
                val puff = res.duskDawnClouds[i]
                val rx = w * puff.rxNorm
                val ry = h * puff.ryNorm
                val spanX = w + rx * 2.2f
                val uX = wrap01(puff.phaseX + puff.speedX * t)
                val cx = -rx * 1.1f + uX * spanX
                val undulateY = sin((2.0 * PI * t / puff.bobPeriodSec) + puff.bobPhase).toFloat() * h * 0.007f
                val maxCenterY = (h * SKY_CLOUD_MAX_Y_NORM - ry * 1.05f).coerceAtLeast(0f)
                val cy = (h * puff.yNorm + undulateY).coerceAtMost(maxCenterY)

                // Soft backlit cloud underside.
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx,
                    cy = cy + ry * 0.30f,
                    rx = rx * 0.96f,
                    ry = ry * 0.72f,
                    angleDeg = 0f,
                    shader = res.duskCloudUndersideShaders[puff.shaderIndex],
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = (puff.alpha * 0.44f).coerceAtMost(0.26f) * effectiveAlpha,
                )

                // Soft slate-indigo cloud body slightly above the glowing underside.
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = cx,
                    cy = cy - ry * 0.12f,
                    rx = rx,
                    ry = ry * 0.86f,
                    angleDeg = 0f,
                    shader = res.duskCloudTopShaders[puff.shaderIndex],
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = (puff.alpha * 0.48f).coerceAtMost(0.28f) * effectiveAlpha,
                )
            }
        }
    }
}

private fun DrawScope.drawClearNight(
    t: Double,
    masterAlpha: Float,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1. Deep nocturnal indigo/navy upper sky wash.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.clearNightWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // 2. Twinkling upper-sky starfield.
        for (i in res.nightStars.indices) {
            val star = res.nightStars[i]
            val twinkle = 0.50f + 0.50f * sin((2.0 * PI * t / star.twinklePeriodSec) + star.phase).toFloat()
            val starAlpha = star.baseAlpha * twinkle * masterAlpha
            res.fillPaint.color = COLOR_MOON_MOTE_CORE
            res.fillPaint.alpha = (starAlpha * 255f).roundToInt().coerceIn(0, 255)
            native.drawCircle(star.xNorm * w, star.yNorm * h, star.radiusDp.dp.toPx(), res.fillPaint)
        }

        // 3. Soft silver-blue moonlight halo + gentle moonbeam bands.
        val moonDriftX = sin((2.0 * PI * t / 18.0)).toFloat() * w * 0.022f
        val moonDriftY = cos((2.0 * PI * t / 21.0)).toFloat() * h * 0.012f
        val moonBreath = 0.5f + 0.5f * sin((2.0 * PI * t / 14.5)).toFloat()
        val haloAlpha = (0.18f + 0.05f * moonBreath) * masterAlpha

        drawRadialEllipse(
            nativeCanvas = native,
            cx = w * 0.76f + moonDriftX,
            cy = h * 0.14f + moonDriftY,
            rx = max(w, h) * 0.42f,
            ry = max(w, h) * 0.34f,
            angleDeg = 0f,
            shader = res.moonGlowShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = haloAlpha,
        )

        for (i in res.moonGlowBands.indices) {
            val band = res.moonGlowBands[i]
            val bandWave = 0.5f + 0.5f * sin((2.0 * PI * t / band.cycleSec) + band.phaseRad).toFloat()
            val bandAlpha = (band.minAlpha + bandWave * (band.maxAlpha - band.minAlpha)) * masterAlpha
            val driftX = sin((2.0 * PI * t / band.swayCycleSec) + band.phaseRad).toFloat() * w * band.swayAmpNorm
            val driftAngle = sin((2.0 * PI * t / band.angleCycleSec) + band.anglePhaseRad).toFloat() * band.angleBreathDeg

            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * band.centerXNorm + driftX,
                cy = h * band.centerYNorm,
                rx = w * band.halfWidthNorm,
                ry = h * band.halfLengthNorm,
                angleDeg = band.angleDeg + driftAngle,
                shader = res.moonBeamShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = bandAlpha,
            )
        }

        // 4. Calm cool silver-blue floating motes.
        for (i in res.dustMotes.indices) {
            val mote = res.dustMotes[i]
            val marginX = 0.08f
            val marginY = 0.08f
            val uY = wrap01(mote.phaseY - mote.speedY * t * 0.7)
            val uX = wrap01(mote.phaseX + mote.speedX * t * 0.7)
            val sway = sin((2.0 * PI * t / mote.swayPeriodSec) + mote.twinklePhase).toFloat() *
                mote.swayAmpDp.dp.toPx()
            val cx = (-marginX + uX * (1f + 2f * marginX)) * w + sway
            val cy = (-marginY + uY * (1f + 2f * marginY)) * h
            val radiusPx = mote.radiusDp.dp.toPx()
            val rawTwinkle = 0.5f + 0.5f * sin((2.0 * PI * t / mote.twinklePeriodSec) + mote.twinklePhase).toFloat()
            val smoothTwinkle = rawTwinkle * rawTwinkle * (3f - 2f * rawTwinkle)
            val moteAlpha = mote.baseAlpha * (0.35f + 0.55f * smoothTwinkle) * 0.42f * masterAlpha

            drawRadialEllipse(
                nativeCanvas = native,
                cx = cx,
                cy = cy,
                rx = radiusPx * 2.5f,
                ry = radiusPx * 2.5f,
                angleDeg = 0f,
                shader = res.moonMoteGlowShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = moteAlpha * 0.42f,
            )
            res.fillPaint.color = COLOR_MOON_MOTE_CORE
            res.fillPaint.alpha = (moteAlpha * 255f).roundToInt().coerceIn(0, 255)
            native.drawCircle(cx, cy, radiusPx * 0.9f, res.fillPaint)
        }
    }
}

private fun DrawScope.drawHeavyStorm(
    t: Double,
    masterAlpha: Float,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height
    val lightning = res.lightningScheduler.sampleAt(t)

    // 1. Storm dimming backdrop + occasional subtle sheet-lightning glow + dark brooding cloud canopy at top.
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.heavyStormWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // Occasional subtle radial sheet-lightning glow illuminating the upper storm sky.
        if (lightning.alpha > 0.001f) {
            val glowRadius = max(w, h) * 0.74f
            drawWithHorizonFadeMask(native, w, h, res) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = w * lightning.centerXNorm,
                    cy = h * lightning.centerYNorm,
                    rx = glowRadius * 1.12f,
                    ry = min(glowRadius * 0.46f, h * 0.36f),
                    angleDeg = 0f,
                    shader = res.lightningShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = lightning.alpha * masterAlpha,
                )
            }
        }

        // Dark brooding multi-layered storm cloud canopy packed across the upper sky with soft horizon fade.
        drawCloudFormations(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            formations = res.heavyStormCloudFormations,
            bodyShaders = res.stormCloudBodyShaders,
            highlightShaders = res.stormCloudHighlightShaders,
            shadowShaders = res.stormCloudShadowShaders,
            res = res,
            masterAlpha = masterAlpha,
            lightningBoost = lightning.alpha * 1.4f,
        )
    }

    // Subtle wind-gust modulation for wind-angled storm rain.
    val gustOffset = sin(t * 0.72).toFloat() * 0.045f + cos(t * 1.35).toFloat() * 0.02f

    // 2. Background dense parallax storm rain layer (shorter, wind-angled).
    drawRainStreaks(
        t = t,
        streaks = res.stormBgRainStreaks,
        slopeXPerY = 0.40f + gustOffset,
        baseColor = COLOR_STORM_RAIN_BG,
        masterAlpha = masterAlpha,
    )

    // 3. Foreground dense wind-angled storm rain layer.
    drawRainStreaks(
        t = t,
        streaks = res.stormFgRainStreaks,
        slopeXPerY = 0.44f + gustOffset * 1.15f,
        baseColor = COLOR_STORM_RAIN_FG,
        masterAlpha = masterAlpha,
    )

    // 4. Realistic beading, growing/merging, and occasionally dripping glass droplets.
    drawIntoCanvas { canvas ->
        drawScreenDroplets(
            nativeCanvas = canvas.nativeCanvas,
            width = w,
            height = h,
            t = t,
            droplets = res.stormDroplets,
            windSlant = 0.13f,
            drawTrails = true,
            res = res,
            masterAlpha = masterAlpha,
        )
    }
}

private fun DrawScope.drawRainStreaks(
    t: Double,
    streaks: List<RainStreakSpec>,
    slopeXPerY: Float,
    baseColor: Color,
    masterAlpha: Float,
) {
    val w = size.width
    val h = size.height

    for (i in streaks.indices) {
        val s = streaks[i]
        val lengthPx = s.lengthDp.dp.toPx()
        val strokePx = s.strokeDp.dp.toPx()

        // Compute normalized off-screen margin so streaks wrap invisibly outside bounds.
        val dyPx = lengthPx / kotlin.math.sqrt(1f + slopeXPerY * slopeXPerY)
        val dxPx = dyPx * slopeXPerY
        val marginX = max(w * 0.10f, dxPx * 1.35f)
        val marginY = max(h * 0.10f, dyPx * 1.35f)
        val spanX = w + 2f * marginX
        val spanY = h + 2f * marginY

        val travelPxY = s.speedScreensPerSec * h * t
        val travelPxX = travelPxY * slopeXPerY

        val headY = -marginY + wrap01(s.phaseY + travelPxY / spanY) * spanY
        val headX = -marginX + wrap01(s.phaseX + travelPxX / spanX) * spanX
        val tailX = headX - dxPx
        val tailY = headY - dyPx

        val streakAlpha = s.alpha * masterAlpha
        // Tapered 2-segment streak: soft trailing tail + crisper leading half.
        val midX = (headX + tailX) * 0.5f
        val midY = (headY + tailY) * 0.5f

        drawLine(
            color = baseColor.copy(alpha = streakAlpha * 0.38f),
            start = Offset(tailX, tailY),
            end = Offset(midX, midY),
            strokeWidth = strokePx * 0.80f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = baseColor.copy(alpha = streakAlpha),
            start = Offset(midX, midY),
            end = Offset(headX, headY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawScreenDroplets(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    t: Double,
    droplets: List<ScreenDropletSpec>,
    windSlant: Float,
    drawTrails: Boolean,
    res: WeatherOverlayResources,
    masterAlpha: Float,
) {
    for (i in droplets.indices) {
        val d = droplets[i]
        val rawCycle = d.phaseOffset + t / d.cycleSec
        val cycleIdx = floor(rawCycle).toInt()
        val p = (rawCycle - cycleIdx).toFloat()

        // Smooth nucleation fade-in and gentle end-of-cycle fade-out.
        val fadeAlpha = when {
            p < 0.14f -> smoothstep(0f, 0.14f, p)
            p > 0.86f -> 1f - smoothstep(0.86f, 1f, p)
            else -> 1f
        }
        if (fadeAlpha <= 0.01f) continue

        // Deterministic per-cycle scatter so each droplet appears cleanly at a fresh spot only while invisible.
        val seed = i * 7919 + cycleIdx * 104729
        val xNorm = 0.04f + 0.92f * hash01(seed)
        val yNorm = 0.05f + 0.84f * hash01(seed + 31)
        val startX = xNorm * width
        val startY = yNorm * height

        // Gradual condensation growth while sitting statically on the glass.
        val growT = smoothstep(0.02f, d.dripStartFrac, p)
        var radiusScale = 0.42f + 0.44f * growT

        // Optional micro-bead coalescence (a neighboring micro-bead swells and merges into this bead).
        val baseRadiusPx = d.radiusDp.dp.toPx()
        if (d.hasMerger) {
            val mergeWindowStart = d.mergeFrac - 0.10f
            val mergeWindowEnd = d.mergeFrac + 0.04f
            if (p < mergeWindowEnd) {
                val neighborAppear = smoothstep(0.06f, 0.20f, p)
                val pull = smoothstep(mergeWindowStart, mergeWindowEnd, p)
                val distPx = baseRadiusPx * (2.2f * (1f - pull))
                val nx = startX + cos(d.mergeAngleRad) * distPx
                val ny = startY + sin(d.mergeAngleRad) * distPx
                val nr = baseRadiusPx * (0.36f + 0.22f * smoothstep(0.08f, mergeWindowStart, p)) * (1f - 0.45f * pull)
                val nAlpha = d.maxAlpha * 0.82f * neighborAppear * (1f - pull * 0.75f) * masterAlpha
                if (nAlpha > 0.01f && nr > 0.6f) {
                    drawGlassBead(
                        nativeCanvas = nativeCanvas,
                        cx = nx,
                        cy = ny,
                        rx = nr,
                        ry = nr * 1.05f,
                        alpha = nAlpha,
                        res = res,
                    )
                }
            }
            // Volume jump as the neighboring bead merges in.
            val mergeBoost = smoothstep(d.mergeFrac - 0.03f, d.mergeFrac + 0.05f, p)
            radiusScale += 0.28f * mergeBoost
        }

        // Static cling first; only drip-enabled droplets break surface tension and run downward with stick-slip.
        val slideProgress = if (!d.canDrip || p <= d.dripStartFrac) {
            0f
        } else {
            val rawS = ((p - d.dripStartFrac) / (0.88f - d.dripStartFrac)).coerceIn(0f, 1f)
            // Stick-slip hesitation + gravity acceleration as the heavy bead runs down glass.
            val smoothAccel = rawS * rawS * 0.68f + rawS * 0.32f
            val hesitation = sin((rawS * 5.0 * PI + d.wobblePhase)).toFloat() * 0.022f * rawS * (1f - rawS)
            (smoothAccel + hesitation).coerceIn(0f, 1f)
        }

        val maxSlidePx = d.slideDistanceDp.dp.toPx()
        val slideY = slideProgress * maxSlidePx
        val wobbleX = sin((slideProgress * 5.0 * PI + d.wobblePhase)).toFloat() * baseRadiusPx * 0.42f * slideProgress
        val slideX = slideY * windSlant + wobbleX

        val cx = startX + slideX
        val cy = startY + slideY
        val rPx = baseRadiusPx * radiusScale
        val dropAlpha = d.maxAlpha * fadeAlpha * masterAlpha

        // Faint wet track + tiny residual micro-beads left along the drip path.
        if (drawTrails && d.canDrip && slideY > rPx * 1.3f) {
            val trailLen = min(slideY, d.trailMaxDp.dp.toPx())
            val tailY = cy - trailLen
            val tailX = cx - trailLen * windSlant
            res.trailPaint.color = COLOR_DROPLET_TRAIL
            res.trailPaint.strokeWidth = max(1f, rPx * 0.42f)
            res.trailPaint.alpha = (dropAlpha * 0.28f * 255f).roundToInt().coerceIn(0, 255)
            nativeCanvas.drawLine(tailX, tailY, cx, cy - rPx * 0.5f, res.trailPaint)

            // 3 tiny residual water beads left clinging along the wet track.
            for (k in 1..3) {
                val frac = k * 0.27f
                if (trailLen > rPx * (1.8f + k * 0.9f)) {
                    val mx = cx - (trailLen * frac) * windSlant + sin((k * 2.1 + d.wobblePhase)).toFloat() * rPx * 0.18f
                    val my = cy - trailLen * frac
                    val mr = max(0.9f, rPx * (0.28f - k * 0.04f))
                    drawGlassBead(
                        nativeCanvas = nativeCanvas,
                        cx = mx,
                        cy = my,
                        rx = mr,
                        ry = mr * 1.08f,
                        alpha = dropAlpha * (0.52f - k * 0.10f),
                        res = res,
                    )
                }
            }
        }

        // Elongate slightly vertically when dripping under gravity.
        val stretchY = 1.06f + 0.36f * slideProgress
        val stretchX = 1.00f - 0.08f * slideProgress
        drawGlassBead(
            nativeCanvas = nativeCanvas,
            cx = cx,
            cy = cy,
            rx = rPx * stretchX,
            ry = rPx * stretchY,
            alpha = dropAlpha,
            res = res,
        )
    }
}

private fun drawGlassBead(
    nativeCanvas: android.graphics.Canvas,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    alpha: Float,
    res: WeatherOverlayResources,
) {
    if (alpha <= 0.01f || rx <= 0.5f || ry <= 0.5f) return

    // 1. Soft underside contact shadow for glass-surface depth.
    drawRadialEllipse(
        nativeCanvas = nativeCanvas,
        cx = cx + rx * 0.08f,
        cy = cy + ry * 0.24f,
        rx = rx * 1.32f,
        ry = ry * 1.28f,
        angleDeg = 0f,
        shader = res.dropletShadowShader,
        paint = res.shaderPaint,
        matrix = res.matrix,
        alpha = alpha * 0.55f,
    )

    // 2. Translucent refractive water lens body.
    drawRadialEllipse(
        nativeCanvas = nativeCanvas,
        cx = cx,
        cy = cy,
        rx = rx * 1.22f,
        ry = ry * 1.22f,
        angleDeg = 0f,
        shader = res.dropletShader,
        paint = res.shaderPaint,
        matrix = res.matrix,
        alpha = alpha,
    )

    // 3. Lower-rim internal caustic light focus.
    drawRadialEllipse(
        nativeCanvas = nativeCanvas,
        cx = cx,
        cy = cy + ry * 0.34f,
        rx = rx * 0.68f,
        ry = ry * 0.44f,
        angleDeg = 0f,
        shader = res.dropletCausticShader,
        paint = res.shaderPaint,
        matrix = res.matrix,
        alpha = alpha * 0.72f,
    )

    // 4. Crisp upper-left specular pinpoint highlight.
    res.fillPaint.color = COLOR_DROPLET_SPECULAR
    res.fillPaint.alpha = (alpha * 0.78f * 255f).roundToInt().coerceIn(0, 255)
    nativeCanvas.drawCircle(cx - rx * 0.30f, cy - ry * 0.32f, max(0.8f, min(rx, ry) * 0.24f), res.fillPaint)
}

private inline fun drawWithHorizonFadeMask(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    res: WeatherOverlayResources,
    drawContent: () -> Unit,
) {
    val maskBottom = (height * SKY_HORIZON_FADE_END).coerceAtLeast(1f)
    val saveCount = nativeCanvas.saveLayer(0f, 0f, width, maskBottom, null)
    try {
        drawContent()
        res.matrix.reset()
        res.matrix.setScale(1f, height)
        res.horizonMaskShader.setLocalMatrix(res.matrix)
        res.horizonMaskPaint.shader = res.horizonMaskShader
        nativeCanvas.drawRect(0f, 0f, width, maskBottom, res.horizonMaskPaint)
    } finally {
        nativeCanvas.restoreToCount(saveCount)
    }
}

private fun drawCloudFormations(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    t: Double,
    formations: List<CloudFormationSpec>,
    bodyShaders: Array<RadialGradient>,
    highlightShaders: Array<RadialGradient>,
    shadowShaders: Array<RadialGradient>,
    res: WeatherOverlayResources,
    masterAlpha: Float,
    lightningBoost: Float = 0f,
) {
    val paint = res.shaderPaint
    val matrix = res.matrix
    drawWithHorizonFadeMask(nativeCanvas, width, height, res) {
        for (i in formations.indices) {
            val cloud = formations[i]
            val baseRx = width * cloud.widthNorm
            val baseRy = height * cloud.heightNorm
            val spanX = width + baseRx * 2.5f
            val uX = wrap01(cloud.phaseX + cloud.speedX * t)
            val cx = -baseRx * 1.25f + uX * spanX
            val bobY = sin((2.0 * PI * t / cloud.bobPeriodSec) + cloud.bobPhase).toFloat() * height * 0.006f
            val maxCenterY = (height * SKY_CLOUD_MAX_Y_NORM - baseRy * 0.84f).coerceAtLeast(0f)
            val cy = (height * cloud.yNorm + bobY).coerceAtMost(maxCenterY)
            val cloudAlpha = cloud.alpha * masterAlpha

            val bodyShader = bodyShaders[cloud.layerIndex.coerceIn(0, bodyShaders.lastIndex)]
            val highlightShader = highlightShaders[cloud.layerIndex.coerceIn(0, highlightShaders.lastIndex)]
            val shadowShader = shadowShaders[cloud.layerIndex.coerceIn(0, shadowShaders.lastIndex)]

            // Pass 1: Cool flat-ish cloud base / shadow underside for depth.
            drawRadialEllipse(
                nativeCanvas = nativeCanvas,
                cx = cx,
                cy = cy + baseRy * 0.28f,
                rx = baseRx * 0.92f,
                ry = baseRy * 0.56f,
                angleDeg = 0f,
                shader = shadowShader,
                paint = paint,
                matrix = matrix,
                alpha = cloudAlpha * 0.90f,
            )

            // Pass 2: Distinct overlapping cumulus/stratus domes forming the sculpted cloud body.
            for (j in cloud.lobes.indices) {
                val lobe = cloud.lobes[j]
                val lx = cx + baseRx * lobe.dxNorm
                val ly = cy + baseRy * lobe.dyNorm
                val lrx = baseRx * lobe.rxScale
                val lry = baseRy * lobe.ryScale
                drawRadialEllipse(
                    nativeCanvas = nativeCanvas,
                    cx = lx,
                    cy = ly,
                    rx = lrx,
                    ry = lry,
                    angleDeg = 0f,
                    shader = if (lobe.isHighlight) highlightShader else bodyShader,
                    paint = paint,
                    matrix = matrix,
                    alpha = (cloudAlpha * lobe.alphaScale).coerceAtMost(0.95f),
                )
                // Subtle rim illumination on storm clouds during a lightning flash.
                if (lightningBoost > 0.01f && lobe.isHighlight) {
                    drawRadialEllipse(
                        nativeCanvas = nativeCanvas,
                        cx = lx,
                        cy = ly - lry * 0.12f,
                        rx = lrx * 0.95f,
                        ry = lry * 0.85f,
                        angleDeg = 0f,
                        shader = highlightShader,
                        paint = paint,
                        matrix = matrix,
                        alpha = (lightningBoost * 0.55f * masterAlpha).coerceAtMost(0.45f),
                    )
                }
            }
        }
    }
}

private fun drawCloudLayers(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    t: Double,
    layers: List<CloudPuffSpec>,
    shaders: Array<RadialGradient>,
    res: WeatherOverlayResources,
    masterAlpha: Float,
) {
    val paint = res.shaderPaint
    val matrix = res.matrix
    drawWithHorizonFadeMask(nativeCanvas, width, height, res) {
        for (i in layers.indices) {
            val puff = layers[i]
            val rx = width * puff.rxNorm
            val ry = height * puff.ryNorm
            val spanX = width + rx * 2.2f
            val uX = wrap01(puff.phaseX + puff.speedX * t)
            val cx = -rx * 1.1f + uX * spanX
            val undulateY = sin((2.0 * PI * t / puff.bobPeriodSec) + puff.bobPhase).toFloat() * height * 0.007f
            val maxCenterY = (height * SKY_CLOUD_MAX_Y_NORM - ry).coerceAtLeast(0f)
            val cy = (height * puff.yNorm + undulateY).coerceAtMost(maxCenterY)

            drawRadialEllipse(
                nativeCanvas = nativeCanvas,
                cx = cx,
                cy = cy,
                rx = rx,
                ry = ry,
                angleDeg = 0f,
                shader = shaders[puff.shaderIndex],
                paint = paint,
                matrix = matrix,
                alpha = puff.alpha * masterAlpha,
            )
        }
    }
}

private fun drawRadialEllipse(
    nativeCanvas: android.graphics.Canvas,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    angleDeg: Float,
    shader: Shader,
    paint: Paint,
    matrix: Matrix,
    alpha: Float,
) {
    val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
    if (alphaByte <= 0 || rx <= 0.5f || ry <= 0.5f) return

    paint.shader = shader
    paint.color = AndroidColor.WHITE
    paint.alpha = alphaByte

    if (angleDeg == 0f) {
        matrix.reset()
        matrix.setScale(rx, ry)
        matrix.postTranslate(cx, cy)
        shader.setLocalMatrix(matrix)
        nativeCanvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint)
    } else {
        nativeCanvas.save()
        nativeCanvas.translate(cx, cy)
        nativeCanvas.rotate(angleDeg)
        matrix.reset()
        matrix.setScale(rx, ry)
        shader.setLocalMatrix(matrix)
        nativeCanvas.drawOval(-rx, -ry, rx, ry, paint)
        nativeCanvas.restore()
    }
}

private fun drawFullScreenShader(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    shader: Shader,
    paint: Paint,
    matrix: Matrix,
    alpha: Float,
) {
    val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
    if (alphaByte <= 0) return
    paint.shader = shader
    paint.color = AndroidColor.WHITE
    paint.alpha = alphaByte
    matrix.reset()
    matrix.setScale(width, height)
    shader.setLocalMatrix(matrix)
    nativeCanvas.drawRect(0f, 0f, width, height, paint)
}

private fun drawFullVerticalGradient(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    shader: Shader,
    paint: Paint,
    matrix: Matrix,
    alpha: Float,
) {
    val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
    if (alphaByte <= 0) return
    paint.shader = shader
    paint.color = AndroidColor.WHITE
    paint.alpha = alphaByte
    matrix.reset()
    matrix.setScale(1f, height)
    shader.setLocalMatrix(matrix)
    nativeCanvas.drawRect(0f, 0f, width, height, paint)
}

private fun drawSkyConstrainedShader(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    skyHeight: Float,
    shader: Shader,
    paint: Paint,
    matrix: Matrix,
    alpha: Float,
) {
    val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
    if (alphaByte <= 0 || width <= 1f || skyHeight <= 1f) return
    paint.shader = shader
    paint.color = AndroidColor.WHITE
    paint.alpha = alphaByte
    matrix.reset()
    matrix.setScale(width, skyHeight)
    shader.setLocalMatrix(matrix)
    nativeCanvas.drawRect(0f, 0f, width, skyHeight, paint)
}

/**
 * Draws the directional warm amber/gold sunrise and sunset sky gradient strictly within the
 * upper ~54% sky region with a smooth alpha fade-out at the horizon so lower foreground content
 * stays crisp and unwashed.
 */
private fun drawDirectionalDawnDuskAmber(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    t: Double,
    sunriseWeight: Float,
    sunsetWeight: Float,
    effectiveAlpha: Float,
    skyStrengthScale: Float,
    res: WeatherOverlayResources,
) {
    val totalDir = sunriseWeight + sunsetWeight
    val baseAlpha = (effectiveAlpha * skyStrengthScale).coerceIn(0f, 1f)
    if (totalDir <= 0.001f || baseAlpha <= 0.001f) return

    val dawnShare = (sunriseWeight / totalDir).coerceIn(0f, 1f)
    val duskShare = (sunsetWeight / totalDir).coerceIn(0f, 1f)
    val skyHeight = (height * SKY_HORIZON_FADE_END).coerceAtLeast(1f)

    drawWithHorizonFadeMask(nativeCanvas, width, height, res) {
        if (dawnShare > 0.001f) {
            val dawnAlpha = baseAlpha * dawnShare
            val sunriseBreath = 0.92f + 0.08f * sin((2.0 * PI * t / 13.5)).toFloat()
            drawSkyConstrainedShader(
                nativeCanvas = nativeCanvas,
                width = width,
                skyHeight = skyHeight,
                shader = res.sunriseLinearShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = dawnAlpha * sunriseBreath,
            )
            drawRadialEllipse(
                nativeCanvas = nativeCanvas,
                cx = width * 0.14f,
                cy = height * 0.36f,
                rx = width * 0.78f,
                ry = height * 0.24f,
                angleDeg = -8f,
                shader = res.sunriseRadialShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = (0.42f + 0.08f * sunriseBreath) * dawnAlpha,
            )
        }

        if (duskShare > 0.001f) {
            val duskAlpha = baseAlpha * duskShare
            val sunsetBreath = 0.92f + 0.08f * sin((2.0 * PI * t / 14.2) + 1.1).toFloat()
            drawSkyConstrainedShader(
                nativeCanvas = nativeCanvas,
                width = width,
                skyHeight = skyHeight,
                shader = res.sunsetLinearShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = duskAlpha * sunsetBreath,
            )
            drawRadialEllipse(
                nativeCanvas = nativeCanvas,
                cx = width * 0.86f,
                cy = height * 0.36f,
                rx = width * 0.78f,
                ry = height * 0.24f,
                angleDeg = 8f,
                shader = res.sunsetEastRadialShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = (0.42f + 0.08f * sunsetBreath) * duskAlpha,
            )
        }
    }
}

private fun wrap01(value: Double): Float {
    val mod = value % 1.0
    return (if (mod < 0.0) mod + 1.0 else mod).toFloat()
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun hash01(seed: Int): Float {
    var x = seed xor (seed shl 13)
    x = x xor (x ushr 17)
    x = x xor (x shl 5)
    return ((x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
}

private data class TimeOfDayWeights(
    val day: Float,
    val night: Float,
    val sunrise: Float,
    val sunset: Float,
)

private class TimeOfDayController {
    private var initialized = false
    private var lastTSec = -1.0
    private var current = TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f)

    fun update(
        tSec: Double,
        nowMs: Long,
        isDay: Boolean?,
        sunriseTimeIso: String?,
        sunsetTimeIso: String?,
    ): TimeOfDayWeights {
        val target = computeTimeOfDayWeights(
            nowMs = nowMs,
            isDay = isDay,
            sunriseTimeIso = sunriseTimeIso,
            sunsetTimeIso = sunsetTimeIso,
        )
        if (!initialized) {
            initialized = true
            lastTSec = tSec
            current = target
            return current
        }

        val dt = if (lastTSec < 0.0) 0.0 else (tSec - lastTSec).coerceIn(0.0, 0.05)
        lastTSec = tSec
        if (dt <= 0.0) return current

        val step = (1.0 - exp(-dt / 1.5)).toFloat().coerceIn(0f, 1f)
        val day = current.day + (target.day - current.day) * step
        val night = current.night + (target.night - current.night) * step
        val sunrise = current.sunrise + (target.sunrise - current.sunrise) * step
        val sunset = current.sunset + (target.sunset - current.sunset) * step
        val sum = (day + night + sunrise + sunset).coerceAtLeast(0.0001f)
        current = TimeOfDayWeights(
            day = day / sum,
            night = night / sum,
            sunrise = sunrise / sum,
            sunset = sunset / sum,
        )
        return current
    }
}

private fun computeTimeOfDayWeights(
    nowMs: Long,
    isDay: Boolean?,
    sunriseTimeIso: String?,
    sunsetTimeIso: String?,
): TimeOfDayWeights {
    val parsedSunrise = parseClockMinutesFromIso(sunriseTimeIso)
    val parsedSunset = parseClockMinutesFromIso(sunsetTimeIso)

    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val currentMins = cal.get(Calendar.HOUR_OF_DAY) * 60f +
        cal.get(Calendar.MINUTE) +
        cal.get(Calendar.SECOND) / 60f

    val sunriseMins = parsedSunrise ?: (6f * 60f)
    val sunsetMins = parsedSunset ?: (18f * 60f)

    if (parsedSunrise == null || parsedSunset == null || parsedSunset <= parsedSunrise) {
        val nearFallbackTwilight =
            (currentMins in (sunriseMins - DAWN_BEFORE_SUNRISE_MINS)..(sunriseMins + DAWN_AFTER_SUNRISE_MINS)) ||
                (currentMins in (sunsetMins - DUSK_BEFORE_SUNSET_MINS)..(sunsetMins + DUSK_AFTER_SUNSET_MINS))
        if (!nearFallbackTwilight) {
            if (isDay == false) {
                return TimeOfDayWeights(day = 0f, night = 1f, sunrise = 0f, sunset = 0f)
            }
            if (isDay == true) {
                return TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f)
            }
        }
    }

    val dayLength = (sunsetMins - sunriseMins).coerceAtLeast(120f)
    val dawnBefore = DAWN_BEFORE_SUNRISE_MINS
    val dawnAfter = min(DAWN_AFTER_SUNRISE_MINS, dayLength * 0.40f)
    val duskBefore = min(DUSK_BEFORE_SUNSET_MINS, dayLength * 0.40f)
    val duskAfter = DUSK_AFTER_SUNSET_MINS

    return when {
        currentMins < sunriseMins - dawnBefore -> {
            TimeOfDayWeights(day = 0f, night = 1f, sunrise = 0f, sunset = 0f)
        }
        currentMins < sunriseMins -> {
            val p = smoothstep(sunriseMins - dawnBefore, sunriseMins, currentMins)
            TimeOfDayWeights(day = 0f, night = 1f - p, sunrise = p, sunset = 0f)
        }
        currentMins < sunriseMins + dawnAfter -> {
            val p = smoothstep(sunriseMins, sunriseMins + dawnAfter, currentMins)
            TimeOfDayWeights(day = p, night = 0f, sunrise = 1f - p, sunset = 0f)
        }
        currentMins < sunsetMins - duskBefore -> {
            TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f)
        }
        currentMins < sunsetMins -> {
            val p = smoothstep(sunsetMins - duskBefore, sunsetMins, currentMins)
            TimeOfDayWeights(day = 1f - p, night = 0f, sunrise = 0f, sunset = p)
        }
        currentMins < sunsetMins + duskAfter -> {
            val p = smoothstep(sunsetMins, sunsetMins + duskAfter, currentMins)
            TimeOfDayWeights(day = 0f, night = p, sunrise = 0f, sunset = 1f - p)
        }
        else -> {
            TimeOfDayWeights(day = 0f, night = 1f, sunrise = 0f, sunset = 0f)
        }
    }
}

private fun parseClockMinutesFromIso(iso: String?): Float? {
    if (iso.isNullOrBlank()) return null
    val tIdx = iso.indexOf('T')
    val timePart = if (tIdx >= 0 && tIdx + 5 < iso.length) {
        iso.substring(tIdx + 1, tIdx + 6)
    } else if (iso.length >= 5 && iso[2] == ':') {
        iso.substring(0, 5)
    } else {
        return null
    }
    val parts = timePart.split(':')
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60f + m
}

@Immutable
private data class LightShaftSpec(
    val centerXNorm: Float,
    val centerYNorm: Float,
    val halfWidthNorm: Float,
    val halfLengthNorm: Float,
    val angleDeg: Float,
    val cycleSec: Double,
    val phaseRad: Double,
    val minAlpha: Float,
    val maxAlpha: Float,
    val swayAmpNorm: Float,
    val swayCycleSec: Double,
    val angleBreathDeg: Float,
    val angleCycleSec: Double,
    val anglePhaseRad: Double,
)

@Immutable
private data class DustMoteSpec(
    val phaseX: Double,
    val phaseY: Double,
    val speedX: Double,
    val speedY: Double,
    val swayAmpDp: Float,
    val swayPeriodSec: Double,
    val twinklePeriodSec: Double,
    val twinklePhase: Double,
    val radiusDp: Float,
    val baseAlpha: Float,
)

@Immutable
private data class CloudLobeSpec(
    val dxNorm: Float,
    val dyNorm: Float,
    val rxScale: Float,
    val ryScale: Float,
    val alphaScale: Float = 1f,
    val isHighlight: Boolean = false,
)

@Immutable
private data class CloudFormationSpec(
    val phaseX: Double,
    val speedX: Double,
    val yNorm: Float,
    val widthNorm: Float,
    val heightNorm: Float,
    val alpha: Float,
    val layerIndex: Int,
    val bobPeriodSec: Double,
    val bobPhase: Double,
    val lobes: List<CloudLobeSpec>,
)

@Immutable
private data class CloudPuffSpec(
    val phaseX: Double,
    val speedX: Double,
    val yNorm: Float,
    val rxNorm: Float,
    val ryNorm: Float,
    val alpha: Float,
    val shaderIndex: Int,
    val bobPeriodSec: Double,
    val bobPhase: Double,
)

@Immutable
private data class FogBankSpec(
    val phaseX: Double,
    val speedX: Double,
    val yNorm: Float,
    val rxNorm: Float,
    val ryNorm: Float,
    val minAlpha: Float,
    val maxAlpha: Float,
    val shaderIndex: Int,
    val breathPeriodSec: Double,
    val bobPeriodSec: Double,
    val breathPhase: Double,
)

@Immutable
private data class RainStreakSpec(
    val phaseX: Double,
    val phaseY: Double,
    val speedScreensPerSec: Float,
    val lengthDp: Float,
    val strokeDp: Float,
    val alpha: Float,
)

@Immutable
private data class ScreenDropletSpec(
    val phaseOffset: Double,
    val cycleSec: Double,
    val radiusDp: Float,
    val slideDistanceDp: Float,
    val trailMaxDp: Float,
    val maxAlpha: Float,
    val wobblePhase: Float,
    val canDrip: Boolean,
    val dripStartFrac: Float,
    val hasMerger: Boolean,
    val mergeFrac: Float,
    val mergeAngleRad: Float,
)

@Immutable
private data class NightStarSpec(
    val xNorm: Float,
    val yNorm: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinklePeriodSec: Double,
    val phase: Double,
)

private data class LightningSample(
    val alpha: Float,
    val centerXNorm: Float,
    val centerYNorm: Float,
)

/**
 * Deterministic, gap-free sheet-lightning timeline:
 * triggers occasionally (first subtle flash at ~3.5–6.5s, then every ~9–18s) with a realistic
 * double-flicker envelope and gentle peak alpha (<= 28%).
 */
private class LightningScheduler {
    private var currentStrikeIndex = 0
    private var strikeStartSec = 3.5 + hash01(101) * 3.0
    private var rampSec = 0.075 + hash01(202) * 0.035
    private val fadeSec = 0.68
    private var peakAlpha = 0.21f + hash01(303) * 0.06f
    private var centerXNorm = 0.22f + hash01(404) * 0.56f
    private var centerYNorm = 0.08f + hash01(505) * 0.16f

    fun sampleAt(t: Double): LightningSample {
        // Advance strike schedule seamlessly when t moves past the current strike window.
        while (t >= strikeStartSec + rampSec + fadeSec) {
            currentStrikeIndex++
            val seedBase = currentStrikeIndex * 997
            val intervalSec = 9.0 + hash01(seedBase + 11) * 9.5 // 9–18.5s
            strikeStartSec += rampSec + fadeSec + intervalSec
            rampSec = 0.070 + hash01(seedBase + 23) * 0.040 // 70–110ms
            peakAlpha = (0.19f + hash01(seedBase + 37) * 0.09f).coerceAtMost(0.28f)
            centerXNorm = 0.18f + hash01(seedBase + 53) * 0.64f
            centerYNorm = 0.06f + hash01(seedBase + 71) * 0.18f
        }

        val elapsed = t - strikeStartSec
        if (elapsed < 0.0) {
            return LightningSample(0f, centerXNorm, centerYNorm)
        }

        val alpha = when {
            elapsed < rampSec -> {
                val u = (elapsed / rampSec).toFloat().coerceIn(0f, 1f)
                peakAlpha * u
            }
            elapsed < rampSec + fadeSec -> {
                val u = ((elapsed - rampSec) / fadeSec).toFloat().coerceIn(0f, 1f)
                // Primary exponential decay + subtle secondary cloud-to-cloud restrike flicker.
                val decay = (1f - u).pow(2.4f)
                val flicker = if (u in 0.18f..0.42f) {
                    val f = sin(((u - 0.18f) / 0.24f) * PI).toFloat().coerceAtLeast(0f)
                    0.36f * f
                } else {
                    0f
                }
                peakAlpha * (decay + flicker).coerceAtMost(1f)
            }
            else -> 0f
        }

        return LightningSample(
            alpha = alpha.coerceIn(0f, 0.28f),
            centerXNorm = centerXNorm,
            centerYNorm = centerYNorm,
        )
    }
}

private class WeatherOverlayResources {
    val matrix = Matrix()

    val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    val horizonMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xC8FFFFFF.toInt(),
            0x58FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(0f, SKY_HORIZON_FADE_START, 0.42f, 0.48f, SKY_HORIZON_FADE_END),
        Shader.TileMode.CLAMP,
    )

    val horizonMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isDither = true
    }

    // Extended ultra-feathered sun ray shaders that reach 0% alpha well before the geometry boundary.
    val sunRayShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xE8FFF7DF.toInt(), 0xA8FFF2C9.toInt(), 0x52FFE9A8, 0x18FFE394, 0x00FFE394, 0x00FFE394),
        floatArrayOf(0f, 0.22f, 0.45f, 0.66f, 0.84f, 1f),
        Shader.TileMode.CLAMP,
    )

    val amberSunRayShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xE8FFDC94.toInt(), 0xA4FFBF60.toInt(), 0x4EFFA946, 0x16FF9B38, 0x00FF9B38, 0x00FF9B38),
        floatArrayOf(0f, 0.22f, 0.45f, 0.66f, 0.84f, 1f),
        Shader.TileMode.CLAMP,
    )

    val moteGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFF5D6.toInt(), 0x66FFE9AD, 0x00FFE9AD),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )

    val moonMoteGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFDCE8FF.toInt(), 0x66CFE0FF, 0x00CFE0FF),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )

    val moonWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x16CFE0FF, 0x0DDCE8FF, 0x00CFE0FF),
        floatArrayOf(0f, 0.42f, 1f),
        Shader.TileMode.CLAMP,
    )

    val moonGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFDCE8FF.toInt(), 0x99CFE0FF.toInt(), 0x26CFE0FF, 0x00CFE0FF),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    val moonBeamShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFDCE8FF.toInt(), 0x8CCFE0FF.toInt(), 0x22CFE0FF, 0x00CFE0FF),
        floatArrayOf(0f, 0.44f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Sunrise: directional warm golden-amber sweep across the upper sky (scaled to upper ~54% sky band).
    val sunriseLinearShader = LinearGradient(
        0f, 0.85f, 1f, 0.08f,
        intArrayOf(0x96FFB75A.toInt(), 0x72FFA348, 0x3CE89450, 0x08D88E54),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    val sunriseRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xC4FFD47E.toInt(), 0x80FFAC4D.toInt(), 0x30EC8E44, 0x00DC7E3A),
        floatArrayOf(0f, 0.42f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Sunset: directional warm amber-gold sweep from east/right across the upper sky (scaled to upper ~54% sky band).
    val sunsetLinearShader = LinearGradient(
        1f, 0.85f, 0f, 0.08f,
        intArrayOf(0x98FF983E.toInt(), 0x74F0843C, 0x3ED2764C, 0x08B86A54),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    val sunsetEastRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xC4FFC268.toInt(), 0x80F48E40.toInt(), 0x30D87246, 0x00BA6246),
        floatArrayOf(0f, 0.42f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
    )

    val sunsetSwRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xB0E69E58.toInt(), 0x66D68A52, 0x1CC0784C, 0x00B06A46),
        floatArrayOf(0f, 0.44f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    // OVERCAST shaders — light upper-sky atmospheric tint fading smoothly to 0% by horizon
    val overcastWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x2864778E, 0x16788BA2, 0x066A7C92, 0x006A7C92, 0x005F6F82),
        floatArrayOf(0f, 0.26f, 0.42f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )

    val mutedSunShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFECE6D8.toInt(), 0x80DCD8CE.toInt(), 0x00D0D3D8),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )

    val overcastCloudBodyShaders = arrayOf(
        makeCumulusShader(0xFFB5C3D2.toInt()),
        makeCumulusShader(0xFF9EB0C4.toInt()),
        makeCumulusShader(0xFF889BB1.toInt()),
    )

    val overcastCloudHighlightShaders = arrayOf(
        makeCumulusShader(0xFFE4ECF4.toInt()),
        makeCumulusShader(0xFFD5E1ED.toInt()),
        makeCumulusShader(0xFFC2D1E0.toInt()),
    )

    val overcastCloudShadowShaders = arrayOf(
        makeCloudShader(0xFF7B8CA1.toInt()),
        makeCloudShader(0xFF63768C.toInt()),
        makeCloudShader(0xFF516379.toInt()),
    )

    // FOG shaders — upper-sky atmospheric mist fading cleanly to 0% by the horizon so lower photo stays sharp
    val fogWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x4CCFD7DF, 0x36D4DCE4, 0x18D0D9E2, 0x00C9D3DC, 0x00C0CAD4),
        floatArrayOf(0f, 0.24f, 0.40f, 0.54f, 1f),
        Shader.TileMode.CLAMP,
    )

    val fogBankShaders = arrayOf(
        makeFogShader(0xFFE9EEF3.toInt()),
        makeFogShader(0xFFDCE3EB.toInt()),
        makeFogShader(0xFFCED7E0.toInt()),
    )

    // LIGHT_RAIN wash & realistic glass droplet shaders (fades to 0% by horizon)
    val lightRainWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x22475A6E, 0x10485A6C, 0x00404E5C, 0x00404E5C),
        floatArrayOf(0f, 0.30f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )

    val dropletShadowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x68101C28, 0x3412202E, 0x0012202E),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
    )

    val dropletShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x4AF2F8FE, 0xA8DCE9F6.toInt(), 0x98B8CEE3.toInt(), 0x00A6BED4),
        floatArrayOf(0f, 0.56f, 0.82f, 1f),
        Shader.TileMode.CLAMP,
    )

    val dropletCausticShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xCCFFFFFF.toInt(), 0x5CEAF4FF, 0x00DCEBFA),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP,
    )

    // PRE_STORM_OVERCAST shaders — brooding dark grey upper-sky canopy fading to 0% opacity by the horizon
    val preStormWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xBE12171F.toInt(),
            0x921B222C.toInt(),
            0x4829323E,
            0x14455260,
            0x001F2731,
            0x001F2731,
        ),
        floatArrayOf(0f, 0.22f, 0.36f, 0.47f, 0.54f, 1f),
        Shader.TileMode.CLAMP,
    )

    val preStormHorizonBreakShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xD8A7B5C2.toInt(), 0x8C7E8D9B.toInt(), 0x245C6A78, 0x004A5765),
        floatArrayOf(0f, 0.42f, 0.75f, 1f),
        Shader.TileMode.CLAMP,
    )

    val preStormCloudShaders = arrayOf(
        makeCloudShader(0xFF39434F.toInt()),
        makeCloudShader(0xFF28313C.toInt()),
        makeCloudShader(0xFF1A2029.toInt()),
    )

    // DUSK_DAWN shaders — upper-sky indigo-to-amber sky gradient fading to 0% by SKY_HORIZON_FADE_END (~54%)
    val duskDawnSkyShader = LinearGradient(
        0f, 0f, 0f, 1f,
        DUSK_DAWN_SKY_GRADIENT_COLORS,
        floatArrayOf(0f, 0.14f, 0.28f, 0.38f, 0.47f, SKY_HORIZON_FADE_END),
        Shader.TileMode.CLAMP,
    )

    val duskDawnHorizonGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xC0FFD282.toInt(), 0x8CF2A458.toInt(), 0x42D4824E, 0x00B87248),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    val duskDawnSunCoreShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xB8FFDF98.toInt(), 0x7AF8B25C, 0x2EDB8B4E, 0x00BC7446),
        floatArrayOf(0f, 0.38f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
    )

    val duskCloudTopShaders = arrayOf(
        makeCloudShader(0xFF333852.toInt()),
        makeCloudShader(0xFF282D45.toInt()),
        makeCloudShader(0xFF1F243A.toInt()),
    )

    val duskCloudUndersideShaders = arrayOf(
        makeCloudShader(0xFFD6AC82.toInt()),
        makeCloudShader(0xFFC7926E.toInt()),
        makeCloudShader(0xFFB57F5E.toInt()),
    )

    // CLEAR_NIGHT shaders
    val clearNightWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x8C050A1B.toInt(), 0x580A152E, 0x32060C1A),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )

    // HEAVY_STORM shaders — brooding dark upper-sky canopy fading to 0% by horizon + subtle sheet lightning
    val heavyStormWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0xA40D131C.toInt(), 0x64151E2A, 0x2216202C, 0x00141D28, 0x00141D28),
        floatArrayOf(0f, 0.24f, 0.42f, 0.54f, 1f),
        Shader.TileMode.CLAMP,
    )

    val stormCloudBodyShaders = arrayOf(
        makeCumulusShader(0xFF283342.toInt()),
        makeCumulusShader(0xFF1D2633.toInt()),
        makeCumulusShader(0xFF131A24.toInt()),
    )

    val stormCloudHighlightShaders = arrayOf(
        makeCumulusShader(0xFF47576C.toInt()),
        makeCumulusShader(0xFF39475A.toInt()),
        makeCumulusShader(0xFF2B3748.toInt()),
    )

    val stormCloudShadowShaders = arrayOf(
        makeCloudShader(0xFF121822.toInt()),
        makeCloudShader(0xFF0C1118.toInt()),
        makeCloudShader(0xFF080C12.toInt()),
    )

    val lightningShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFE8F2FF.toInt(), 0xA0ACC8F5.toInt(), 0x307FA5E0, 0x006A8EC8),
        floatArrayOf(0f, 0.34f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )

    val lightningScheduler = LightningScheduler()

    // 7 lively volumetric sun rays with out-of-phase bidirectional swaying & shimmering pulse.
    val sunShafts: List<LightShaftSpec> = listOf(
        LightShaftSpec(
            centerXNorm = 0.09f,
            centerYNorm = 0.22f,
            halfWidthNorm = 0.082f,
            halfLengthNorm = 0.68f,
            angleDeg = -25f,
            cycleSec = 4.2,
            phaseRad = 0.2,
            minAlpha = 0.09f,
            maxAlpha = 0.22f,
            swayAmpNorm = 0.052f,
            swayCycleSec = 4.9,
            angleBreathDeg = 4.6f,
            angleCycleSec = 4.7,
            anglePhaseRad = 0.9,
        ),
        LightShaftSpec(
            centerXNorm = 0.22f,
            centerYNorm = 0.26f,
            halfWidthNorm = 0.112f,
            halfLengthNorm = 0.78f,
            angleDeg = -28f,
            cycleSec = 5.1,
            phaseRad = 1.4,
            minAlpha = 0.11f,
            maxAlpha = 0.26f,
            swayAmpNorm = 0.064f,
            swayCycleSec = 5.8,
            angleBreathDeg = 5.4f,
            angleCycleSec = 5.4,
            anglePhaseRad = 2.1,
        ),
        LightShaftSpec(
            centerXNorm = 0.36f,
            centerYNorm = 0.29f,
            halfWidthNorm = 0.124f,
            halfLengthNorm = 0.82f,
            angleDeg = -30f,
            cycleSec = 5.9,
            phaseRad = 2.7,
            minAlpha = 0.10f,
            maxAlpha = 0.24f,
            swayAmpNorm = 0.068f,
            swayCycleSec = 6.5,
            angleBreathDeg = 5.8f,
            angleCycleSec = 6.1,
            anglePhaseRad = 3.5,
        ),
        LightShaftSpec(
            centerXNorm = 0.50f,
            centerYNorm = 0.27f,
            halfWidthNorm = 0.104f,
            halfLengthNorm = 0.76f,
            angleDeg = -31f,
            cycleSec = 4.7,
            phaseRad = 4.0,
            minAlpha = 0.09f,
            maxAlpha = 0.22f,
            swayAmpNorm = 0.058f,
            swayCycleSec = 5.4,
            angleBreathDeg = 4.8f,
            angleCycleSec = 5.2,
            anglePhaseRad = 4.9,
        ),
        LightShaftSpec(
            centerXNorm = 0.63f,
            centerYNorm = 0.24f,
            halfWidthNorm = 0.092f,
            halfLengthNorm = 0.70f,
            angleDeg = -33f,
            cycleSec = 6.4,
            phaseRad = 5.2,
            minAlpha = 0.08f,
            maxAlpha = 0.19f,
            swayAmpNorm = 0.054f,
            swayCycleSec = 7.1,
            angleBreathDeg = 4.4f,
            angleCycleSec = 6.7,
            anglePhaseRad = 1.5,
        ),
        LightShaftSpec(
            centerXNorm = 0.76f,
            centerYNorm = 0.21f,
            halfWidthNorm = 0.084f,
            halfLengthNorm = 0.64f,
            angleDeg = -35f,
            cycleSec = 5.4,
            phaseRad = 0.8,
            minAlpha = 0.07f,
            maxAlpha = 0.17f,
            swayAmpNorm = 0.048f,
            swayCycleSec = 6.2,
            angleBreathDeg = 4.0f,
            angleCycleSec = 5.9,
            anglePhaseRad = 2.8,
        ),
        LightShaftSpec(
            centerXNorm = 0.42f,
            centerYNorm = 0.20f,
            halfWidthNorm = 0.068f,
            halfLengthNorm = 0.62f,
            angleDeg = -27f,
            cycleSec = 3.8,
            phaseRad = 3.6,
            minAlpha = 0.06f,
            maxAlpha = 0.18f,
            swayAmpNorm = 0.060f,
            swayCycleSec = 4.5,
            angleBreathDeg = 5.2f,
            angleCycleSec = 4.3,
            anglePhaseRad = 5.6,
        ),
    )

    val moonGlowBands: List<LightShaftSpec> = listOf(
        LightShaftSpec(
            centerXNorm = 0.72f,
            centerYNorm = 0.25f,
            halfWidthNorm = 0.20f,
            halfLengthNorm = 0.44f,
            angleDeg = 26f,
            cycleSec = 14.5,
            phaseRad = 0.4,
            minAlpha = 0.075f,
            maxAlpha = 0.125f,
            swayAmpNorm = 0.022f,
            swayCycleSec = 17.5,
            angleBreathDeg = 1.5f,
            angleCycleSec = 16.0,
            anglePhaseRad = 1.1,
        ),
        LightShaftSpec(
            centerXNorm = 0.48f,
            centerYNorm = 0.29f,
            halfWidthNorm = 0.22f,
            halfLengthNorm = 0.46f,
            angleDeg = 24f,
            cycleSec = 17.2,
            phaseRad = 2.6,
            minAlpha = 0.070f,
            maxAlpha = 0.115f,
            swayAmpNorm = 0.020f,
            swayCycleSec = 19.5,
            angleBreathDeg = 1.4f,
            angleCycleSec = 18.2,
            anglePhaseRad = 3.5,
        ),
        LightShaftSpec(
            centerXNorm = 0.25f,
            centerYNorm = 0.24f,
            halfWidthNorm = 0.18f,
            halfLengthNorm = 0.40f,
            angleDeg = 22f,
            cycleSec = 19.6,
            phaseRad = 4.7,
            minAlpha = 0.065f,
            maxAlpha = 0.105f,
            swayAmpNorm = 0.018f,
            swayCycleSec = 21.0,
            angleBreathDeg = 1.2f,
            angleCycleSec = 19.8,
            anglePhaseRad = 5.2,
        ),
    )

    val dustMotes: List<DustMoteSpec> = buildList {
        val rng = Random(4207)
        repeat(26) {
            add(
                DustMoteSpec(
                    phaseX = rng.nextDouble(),
                    phaseY = rng.nextDouble(),
                    speedX = 0.004 + rng.nextDouble() * 0.009,
                    speedY = 0.010 + rng.nextDouble() * 0.016,
                    swayAmpDp = 8f + rng.nextFloat() * 14f,
                    swayPeriodSec = 7.0 + rng.nextDouble() * 6.0,
                    twinklePeriodSec = 4.5 + rng.nextDouble() * 5.5,
                    twinklePhase = rng.nextDouble() * 2.0 * PI,
                    radiusDp = 1.2f + rng.nextFloat() * 1.4f,
                    baseAlpha = 0.28f + rng.nextFloat() * 0.32f,
                ),
            )
        }
    }

    // 3 distinct parallax layers of cumulus/stratus cloud formations strictly in the upper sky.
    val overcastCloudFormations: List<CloudFormationSpec> = buildCloudFormations(
        seed = 1109,
        layerConfigs = listOf(
            // Back high stratus / distant cumulus layer (slowest)
            CloudLayerConfig(count = 4, yBase = 0.08f, yJitter = 0.024f, wMin = 0.32f, wMax = 0.44f, hMin = 0.048f, hMax = 0.066f, speed = 0.012, alpha = 0.46f, layerIdx = 0, isStratus = true),
            // Mid billowing cumulus layer (medium speed)
            CloudLayerConfig(count = 4, yBase = 0.19f, yJitter = 0.030f, wMin = 0.26f, wMax = 0.38f, hMin = 0.054f, hMax = 0.076f, speed = 0.024, alpha = 0.62f, layerIdx = 1, isStratus = false),
            // Foreground lower-sky stratocumulus puffs (fastest parallax, constrained above horizon)
            CloudLayerConfig(count = 4, yBase = 0.30f, yJitter = 0.030f, wMin = 0.22f, wMax = 0.33f, hMin = 0.046f, hMax = 0.064f, speed = 0.040, alpha = 0.56f, layerIdx = 2, isStratus = false),
        ),
    )

    // Upper-sky drifting mist banks fading cleanly to 0% by the horizon so lower foreground remains crisp.
    val fogBanks: List<FogBankSpec> = buildList {
        val rng = Random(2053)
        val ySlots = listOf(0.08f, 0.13f, 0.18f, 0.22f, 0.26f, 0.30f, 0.34f, 0.37f)
        for (i in ySlots.indices) {
            val depthFrac = i.toFloat() / (ySlots.size - 1).coerceAtLeast(1)
            val dir = if (i % 4 == 1) -1.0 else 1.0
            add(
                FogBankSpec(
                    phaseX = (i / ySlots.size.toDouble()) + rng.nextDouble() * 0.14,
                    speedX = dir * (0.011 + depthFrac * 0.014 + rng.nextDouble() * 0.005),
                    yNorm = ySlots[i] + (rng.nextFloat() - 0.5f) * 0.016f,
                    rxNorm = 0.38f + rng.nextFloat() * 0.22f,
                    ryNorm = 0.052f + depthFrac * 0.024f + rng.nextFloat() * 0.014f,
                    minAlpha = 0.18f + depthFrac * 0.10f,
                    maxAlpha = 0.32f + depthFrac * 0.16f,
                    shaderIndex = i % 3,
                    breathPeriodSec = 7.5 + rng.nextDouble() * 6.0,
                    bobPeriodSec = 8.0 + rng.nextDouble() * 5.5,
                    breathPhase = rng.nextDouble() * 2.0 * PI,
                ),
            )
        }
    }

    // Natural, steady regular rainfall: noticeably shorter streaks and slower, calmer fall speed.
    val lightRainBgStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 3299,
        count = 36,
        speedMin = 0.26f,
        speedMax = 0.38f,
        lenMin = 5.5f,
        lenMax = 10.0f,
        strokeMin = 0.80f,
        strokeMax = 1.10f,
        alphaMin = 0.14f,
        alphaMax = 0.24f,
    )

    val lightRainStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 3301,
        count = 44,
        speedMin = 0.36f,
        speedMax = 0.52f,
        lenMin = 7.5f,
        lenMax = 14.0f,
        strokeMin = 1.0f,
        strokeMax = 1.45f,
        alphaMin = 0.24f,
        alphaMax = 0.38f,
    )

    // Beading static/growing/merging droplets + occasional gentle drips for regular rain.
    val lightDroplets: List<ScreenDropletSpec> = buildDroplets(
        seed = 3309,
        count = 26,
        cycleMin = 9.0,
        cycleMax = 16.5,
        radiusMin = 2.2f,
        radiusMax = 4.6f,
        slideMin = 26f,
        slideMax = 68f,
        trailMax = 38f,
        alphaMin = 0.30f,
        alphaMax = 0.48f,
        dripRatio = 0.34f,
        mergeRatio = 0.48f,
    )

    val preStormClouds: List<CloudPuffSpec> = buildCloudPuffs(
        seed = 4407,
        bandConfigs = listOf(
            BandConfig(count = 7, yBase = 0.04f, yJitter = 0.020f, rxMin = 0.34f, rxMax = 0.50f, ryMin = 0.070f, ryMax = 0.100f, speed = 0.011, alpha = 0.76f, shaderIdx = 2),
            BandConfig(count = 7, yBase = 0.12f, yJitter = 0.022f, rxMin = 0.32f, rxMax = 0.48f, ryMin = 0.065f, ryMax = 0.095f, speed = 0.016, alpha = 0.72f, shaderIdx = 2),
            BandConfig(count = 7, yBase = 0.20f, yJitter = 0.024f, rxMin = 0.30f, rxMax = 0.46f, ryMin = 0.060f, ryMax = 0.088f, speed = 0.022, alpha = 0.64f, shaderIdx = 1),
            BandConfig(count = 6, yBase = 0.28f, yJitter = 0.024f, rxMin = 0.28f, rxMax = 0.44f, ryMin = 0.052f, ryMax = 0.076f, speed = 0.027, alpha = 0.52f, shaderIdx = 1),
            BandConfig(count = 6, yBase = 0.35f, yJitter = 0.020f, rxMin = 0.26f, rxMax = 0.40f, ryMin = 0.046f, ryMax = 0.066f, speed = 0.033, alpha = 0.38f, shaderIdx = 0),
        ),
    )

    val duskDawnClouds: List<CloudPuffSpec> = buildCloudPuffs(
        seed = 4813,
        bandConfigs = listOf(
            BandConfig(count = 5, yBase = 0.12f, yJitter = 0.024f, rxMin = 0.26f, rxMax = 0.40f, ryMin = 0.050f, ryMax = 0.075f, speed = 0.008, alpha = 0.52f, shaderIdx = 2),
            BandConfig(count = 6, yBase = 0.22f, yJitter = 0.026f, rxMin = 0.28f, rxMax = 0.42f, ryMin = 0.054f, ryMax = 0.080f, speed = 0.013, alpha = 0.58f, shaderIdx = 1),
            BandConfig(count = 5, yBase = 0.32f, yJitter = 0.026f, rxMin = 0.26f, rxMax = 0.40f, ryMin = 0.048f, ryMax = 0.070f, speed = 0.017, alpha = 0.50f, shaderIdx = 0),
        ),
    )

    val nightStars: List<NightStarSpec> = buildList {
        val rng = Random(7717)
        repeat(56) {
            add(
                NightStarSpec(
                    xNorm = 0.03f + rng.nextFloat() * 0.94f,
                    yNorm = 0.03f + rng.nextFloat() * 0.52f,
                    radiusDp = 0.8f + rng.nextFloat() * 1.1f,
                    baseAlpha = 0.42f + rng.nextFloat() * 0.48f,
                    twinklePeriodSec = 2.6 + rng.nextDouble() * 4.4,
                    phase = rng.nextDouble() * 2.0 * PI,
                ),
            )
        }
    }

    // Dark brooding storm cloud canopy packed densely across the upper sky.
    val heavyStormCloudFormations: List<CloudFormationSpec> = buildCloudFormations(
        seed = 5507,
        layerConfigs = listOf(
            CloudLayerConfig(count = 5, yBase = 0.04f, yJitter = 0.020f, wMin = 0.34f, wMax = 0.48f, hMin = 0.065f, hMax = 0.090f, speed = 0.024, alpha = 0.84f, layerIdx = 2, isStratus = true),
            CloudLayerConfig(count = 5, yBase = 0.13f, yJitter = 0.024f, wMin = 0.30f, wMax = 0.44f, hMin = 0.062f, hMax = 0.086f, speed = 0.036, alpha = 0.78f, layerIdx = 1, isStratus = false),
            CloudLayerConfig(count = 5, yBase = 0.23f, yJitter = 0.024f, wMin = 0.26f, wMax = 0.38f, hMin = 0.050f, hMax = 0.072f, speed = 0.050, alpha = 0.66f, layerIdx = 0, isStratus = false),
        ),
    )

    // Shorter, denser, wind-angled storm rain streaks across 2 parallax layers.
    val stormBgRainStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 6601,
        count = 76,
        speedMin = 0.62f,
        speedMax = 0.88f,
        lenMin = 8.0f,
        lenMax = 14.5f,
        strokeMin = 0.85f,
        strokeMax = 1.20f,
        alphaMin = 0.14f,
        alphaMax = 0.24f,
    )

    val stormFgRainStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 6607,
        count = 92,
        speedMin = 0.88f,
        speedMax = 1.24f,
        lenMin = 12.0f,
        lenMax = 20.5f,
        strokeMin = 1.25f,
        strokeMax = 1.85f,
        alphaMin = 0.28f,
        alphaMax = 0.46f,
    )

    // Denser beading, growing/merging, and frequently dripping droplets for heavy storm.
    val stormDroplets: List<ScreenDropletSpec> = buildDroplets(
        seed = 6619,
        count = 44,
        cycleMin = 5.4,
        cycleMax = 10.8,
        radiusMin = 2.3f,
        radiusMax = 5.2f,
        slideMin = 42f,
        slideMax = 115f,
        trailMax = 62f,
        alphaMin = 0.34f,
        alphaMax = 0.56f,
        dripRatio = 0.52f,
        mergeRatio = 0.58f,
    )

    private fun makeCumulusShader(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                (0xFF shl 24) or base,
                (0xEB shl 24) or base,
                (0x78 shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.50f, 0.80f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun makeCloudShader(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                (0xFF shl 24) or base,
                (0xBA shl 24) or base,
                (0x4D shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.38f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun makeFogShader(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                (0xFF shl 24) or base,
                (0xCC shl 24) or base,
                (0x52 shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.40f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private data class CloudLayerConfig(
        val count: Int,
        val yBase: Float,
        val yJitter: Float,
        val wMin: Float,
        val wMax: Float,
        val hMin: Float,
        val hMax: Float,
        val speed: Double,
        val alpha: Float,
        val layerIdx: Int,
        val isStratus: Boolean,
    )

    private fun buildCloudFormations(
        seed: Int,
        layerConfigs: List<CloudLayerConfig>,
    ): List<CloudFormationSpec> = buildList {
        val rng = Random(seed)
        for (layer in layerConfigs) {
            val spacing = 1.0 / layer.count.coerceAtLeast(1)
            repeat(layer.count) { idx ->
                val lobes = if (layer.isStratus) {
                    listOf(
                        CloudLobeSpec(dxNorm = -0.46f, dyNorm = 0.08f, rxScale = 0.54f, ryScale = 0.56f, alphaScale = 0.86f),
                        CloudLobeSpec(dxNorm = 0.44f, dyNorm = 0.10f, rxScale = 0.56f, ryScale = 0.54f, alphaScale = 0.84f),
                        CloudLobeSpec(dxNorm = 0.02f, dyNorm = 0.04f, rxScale = 0.76f, ryScale = 0.64f, alphaScale = 0.94f),
                        CloudLobeSpec(dxNorm = -0.18f, dyNorm = -0.22f, rxScale = 0.44f, ryScale = 0.56f, alphaScale = 0.78f, isHighlight = true),
                        CloudLobeSpec(dxNorm = 0.20f, dyNorm = -0.18f, rxScale = 0.38f, ryScale = 0.50f, alphaScale = 0.72f, isHighlight = true),
                    )
                } else {
                    val asymmetry = (rng.nextFloat() - 0.5f) * 0.16f
                    listOf(
                        // Wide lower base linking the cumulus lobes
                        CloudLobeSpec(dxNorm = 0.0f, dyNorm = 0.14f, rxScale = 0.82f, ryScale = 0.54f, alphaScale = 0.92f),
                        // Left & right flank puffs
                        CloudLobeSpec(dxNorm = -0.48f, dyNorm = 0.04f, rxScale = 0.46f, ryScale = 0.64f, alphaScale = 0.90f),
                        CloudLobeSpec(dxNorm = 0.48f, dyNorm = 0.06f, rxScale = 0.44f, ryScale = 0.60f, alphaScale = 0.88f),
                        // Sculpted upper cumulus turrets (brighter top crowns)
                        CloudLobeSpec(dxNorm = -0.20f + asymmetry, dyNorm = -0.26f, rxScale = 0.42f, ryScale = 0.68f, alphaScale = 0.92f, isHighlight = true),
                        CloudLobeSpec(dxNorm = 0.16f + asymmetry, dyNorm = -0.34f, rxScale = 0.48f, ryScale = 0.76f, alphaScale = 0.96f, isHighlight = true),
                        CloudLobeSpec(dxNorm = 0.36f, dyNorm = -0.14f, rxScale = 0.34f, ryScale = 0.56f, alphaScale = 0.82f, isHighlight = true),
                    )
                }

                add(
                    CloudFormationSpec(
                        phaseX = (idx * spacing + rng.nextDouble() * spacing * 0.42) % 1.0,
                        speedX = layer.speed * (0.90 + rng.nextDouble() * 0.20),
                        yNorm = layer.yBase + (rng.nextFloat() - 0.5f) * 2f * layer.yJitter,
                        widthNorm = layer.wMin + rng.nextFloat() * (layer.wMax - layer.wMin),
                        heightNorm = layer.hMin + rng.nextFloat() * (layer.hMax - layer.hMin),
                        alpha = layer.alpha * (0.88f + rng.nextFloat() * 0.20f),
                        layerIndex = layer.layerIdx,
                        bobPeriodSec = 9.0 + rng.nextDouble() * 7.0,
                        bobPhase = rng.nextDouble() * 2.0 * PI,
                        lobes = lobes,
                    ),
                )
            }
        }
    }

    private data class BandConfig(
        val count: Int,
        val yBase: Float,
        val yJitter: Float,
        val rxMin: Float,
        val rxMax: Float,
        val ryMin: Float,
        val ryMax: Float,
        val speed: Double,
        val alpha: Float,
        val shaderIdx: Int,
    )

    private fun buildCloudPuffs(
        seed: Int,
        bandConfigs: List<BandConfig>,
    ): List<CloudPuffSpec> = buildList {
        val rng = Random(seed)
        for (band in bandConfigs) {
            repeat(band.count) { idx ->
                val spacing = 1.0 / band.count
                add(
                    CloudPuffSpec(
                        phaseX = (idx * spacing + rng.nextDouble() * spacing * 0.45) % 1.0,
                        speedX = band.speed * (0.92 + rng.nextDouble() * 0.16),
                        yNorm = band.yBase + (rng.nextFloat() - 0.5f) * 2f * band.yJitter,
                        rxNorm = band.rxMin + rng.nextFloat() * (band.rxMax - band.rxMin),
                        ryNorm = band.ryMin + rng.nextFloat() * (band.ryMax - band.ryMin),
                        alpha = band.alpha * (0.86f + rng.nextFloat() * 0.24f),
                        shaderIndex = band.shaderIdx,
                        bobPeriodSec = 10.0 + rng.nextDouble() * 8.0,
                        bobPhase = rng.nextDouble() * 2.0 * PI,
                    ),
                )
            }
        }
    }

    private fun buildRainStreaks(
        seed: Int,
        count: Int,
        speedMin: Float,
        speedMax: Float,
        lenMin: Float,
        lenMax: Float,
        strokeMin: Float,
        strokeMax: Float,
        alphaMin: Float,
        alphaMax: Float,
    ): List<RainStreakSpec> = buildList {
        val rng = Random(seed)
        repeat(count) {
            add(
                RainStreakSpec(
                    phaseX = rng.nextDouble(),
                    phaseY = rng.nextDouble(),
                    speedScreensPerSec = speedMin + rng.nextFloat() * (speedMax - speedMin),
                    lengthDp = lenMin + rng.nextFloat() * (lenMax - lenMin),
                    strokeDp = strokeMin + rng.nextFloat() * (strokeMax - strokeMin),
                    alpha = alphaMin + rng.nextFloat() * (alphaMax - alphaMin),
                ),
            )
        }
    }

    private fun buildDroplets(
        seed: Int,
        count: Int,
        cycleMin: Double,
        cycleMax: Double,
        radiusMin: Float,
        radiusMax: Float,
        slideMin: Float,
        slideMax: Float,
        trailMax: Float,
        alphaMin: Float,
        alphaMax: Float,
        dripRatio: Float,
        mergeRatio: Float,
    ): List<ScreenDropletSpec> = buildList {
        val rng = Random(seed)
        repeat(count) { idx ->
            val canDrip = rng.nextFloat() < dripRatio
            val hasMerger = rng.nextFloat() < mergeRatio
            add(
                ScreenDropletSpec(
                    phaseOffset = (idx / count.toDouble()) + rng.nextDouble() * (0.6 / count),
                    cycleSec = cycleMin + rng.nextDouble() * (cycleMax - cycleMin),
                    radiusDp = radiusMin + rng.nextFloat() * (radiusMax - radiusMin),
                    slideDistanceDp = if (canDrip) slideMin + rng.nextFloat() * (slideMax - slideMin) else 0f,
                    trailMaxDp = if (canDrip) trailMax else 0f,
                    maxAlpha = alphaMin + rng.nextFloat() * (alphaMax - alphaMin),
                    wobblePhase = rng.nextFloat() * 6.283f,
                    canDrip = canDrip,
                    dripStartFrac = 0.44f + rng.nextFloat() * 0.22f,
                    hasMerger = hasMerger,
                    mergeFrac = 0.24f + rng.nextFloat() * 0.20f,
                    mergeAngleRad = rng.nextFloat() * 6.283f,
                ),
            )
        }
    }

}

private const val COLOR_MOTE_CORE = 0xFFFFF5D6.toInt()
private const val COLOR_MOON_MOTE_CORE = 0xFFDCE8FF.toInt()
private const val COLOR_DROPLET_TRAIL = 0xFFCFE0F0.toInt()
private const val COLOR_DROPLET_SPECULAR = 0xFFFFFFFF.toInt()

private val COLOR_LIGHT_RAIN = Color(0xFFDCE9F7)
private val COLOR_STORM_RAIN_BG = Color(0xFFC2D4E6)
private val COLOR_STORM_RAIN_FG = Color(0xFFDDEAF8)
