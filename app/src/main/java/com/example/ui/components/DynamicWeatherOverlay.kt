package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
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
            drawProfile(outgoing, t, masterAlpha * (1f - progress), timeWeights, isPreviewOverride, resources)
            drawProfile(activeProfile, t, masterAlpha * progress, timeWeights, isPreviewOverride, resources)
        } else {
            drawProfile(activeProfile, t, masterAlpha, timeWeights, isPreviewOverride, resources)
        }
    }
}

private fun DrawScope.drawProfile(
    profile: WeatherVisualProfile,
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    isPreviewOverride: Boolean,
    resources: WeatherOverlayResources,
) {
    if (masterAlpha <= 0.001f) return
    when (profile) {
        WeatherVisualProfile.CLEAR_SUN -> {
            if (isPreviewOverride) {
                drawClearSun(t, masterAlpha, TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f), resources)
            } else {
                val twilight = (timeWeights.sunrise + timeWeights.sunset).coerceIn(0f, 1f)
                if (timeWeights.day > 0.001f) {
                    drawClearSun(t, masterAlpha * timeWeights.day, TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f), resources)
                }
                if (twilight > 0.001f) {
                    drawDuskDawn(t, masterAlpha * twilight, resources)
                }
                if (timeWeights.night > 0.001f) {
                    drawClearNight(t, masterAlpha * timeWeights.night, resources)
                }
            }
        }
        WeatherVisualProfile.OVERCAST -> drawOvercast(t, masterAlpha, timeWeights, resources)
        WeatherVisualProfile.PRE_STORM_OVERCAST -> drawPreStormOvercast(t, masterAlpha, resources)
        WeatherVisualProfile.FOG -> drawFog(t, masterAlpha, resources)
        WeatherVisualProfile.LIGHT_RAIN -> drawLightRain(t, masterAlpha, resources)
        WeatherVisualProfile.HEAVY_STORM -> drawHeavyStorm(t, masterAlpha, resources)
        WeatherVisualProfile.DUSK_DAWN -> drawDuskDawn(t, masterAlpha, resources)
        WeatherVisualProfile.CLEAR_NIGHT -> drawClearNight(t, masterAlpha, resources)
    }
}

private fun DrawScope.drawClearSun(
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    val dayFactor = timeWeights.day
    val sunriseFactor = timeWeights.sunrise
    val sunsetFactor = timeWeights.sunset
    val goldenHourFactor = (sunriseFactor + sunsetFactor).coerceIn(0f, 1f)
    val warmSunFactor = (dayFactor + goldenHourFactor * 0.85f).coerceIn(0f, 1f)
    val nightFactor = timeWeights.night

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1. Directional Sunrise Amber Tint (bottom-left / SW-to-west fading eastward).
        if (sunriseFactor > 0.001f) {
            val sunriseAlpha = sunriseFactor * masterAlpha
            val sunriseBreath = 0.90f + 0.10f * sin((2.0 * PI * t / 13.5)).toFloat()
            drawFullScreenShader(
                nativeCanvas = native,
                width = w,
                height = h,
                shader = res.sunriseLinearShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = sunriseAlpha * sunriseBreath,
            )
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * 0.08f,
                cy = h * 0.88f,
                rx = max(w, h) * 0.82f,
                ry = max(w, h) * 0.56f,
                angleDeg = -12f,
                shader = res.sunriseRadialShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = (0.14f + 0.04f * sunriseBreath) * sunriseAlpha,
            )
        }

        // 2. Directional Sunset Amber Tint (warm amber from east shifting/deepening across to SW/west).
        if (sunsetFactor > 0.001f) {
            val sunsetAlpha = sunsetFactor * masterAlpha
            val sunsetBreath = 0.90f + 0.10f * sin((2.0 * PI * t / 14.2) + 1.1).toFloat()
            drawFullScreenShader(
                nativeCanvas = native,
                width = w,
                height = h,
                shader = res.sunsetLinearShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = sunsetAlpha * sunsetBreath,
            )
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * 0.94f,
                cy = h * 0.48f,
                rx = max(w, h) * 0.72f,
                ry = max(w, h) * 0.54f,
                angleDeg = 14f,
                shader = res.sunsetEastRadialShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = (0.13f + 0.03f * sunsetBreath) * sunsetAlpha,
            )
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * 0.14f,
                cy = h * 0.86f,
                rx = max(w, h) * 0.66f,
                ry = max(w, h) * 0.46f,
                angleDeg = -10f,
                shader = res.sunsetSwRadialShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = (0.11f + 0.03f * sunsetBreath) * sunsetAlpha,
            )
        }

        // 3. Daytime & Golden-Hour Sun Bloom + Volumetric Light Shafts (fades out cleanly at night).
        if (warmSunFactor > 0.001f) {
            val bloomDriftX = sin((2.0 * PI * t / 15.0)).toFloat() * w * 0.025f
            val bloomBreath = 0.072f + 0.028f * sin((2.0 * PI * t / 10.5)).toFloat()
            val bloomAlpha = bloomBreath * warmSunFactor * masterAlpha

            if (dayFactor > 0.001f) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = w * 0.16f + bloomDriftX,
                    cy = h * 0.06f,
                    rx = max(w, h) * 0.48f,
                    ry = max(w, h) * 0.38f,
                    angleDeg = 0f,
                    shader = res.sunShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bloomAlpha * (dayFactor / warmSunFactor),
                )
            }
            if (goldenHourFactor > 0.001f) {
                drawRadialEllipse(
                    nativeCanvas = native,
                    cx = w * (if (sunriseFactor >= sunsetFactor) 0.16f else 0.84f) + bloomDriftX,
                    cy = h * 0.16f,
                    rx = max(w, h) * 0.50f,
                    ry = max(w, h) * 0.40f,
                    angleDeg = 0f,
                    shader = res.amberSunShader,
                    paint = res.shaderPaint,
                    matrix = res.matrix,
                    alpha = bloomAlpha * (goldenHourFactor * 0.85f / warmSunFactor),
                )
            }

            // 5 soft diagonal volumetric light shafts (~12%-22% peak alpha, 6-12s out-of-phase cycles, sway & angle breathing).
            for (i in res.sunShafts.indices) {
                val shaft = res.sunShafts[i]
                val primary = 0.5f + 0.5f * sin((2.0 * PI * t / shaft.cycleSec) + shaft.phaseRad).toFloat()
                val shimmer = 0.5f + 0.5f * sin((2.0 * PI * t / (shaft.cycleSec * 0.63)) + shaft.phaseRad * 1.7).toFloat()
                val wave = primary * 0.78f + shimmer * 0.22f
                val baseShaftAlpha = shaft.minAlpha + wave * (shaft.maxAlpha - shaft.minAlpha)

                val swayX = sin((2.0 * PI * t / shaft.swayCycleSec) + shaft.phaseRad * 0.85).toFloat() * w * shaft.swayAmpNorm
                val angleOffset = sin((2.0 * PI * t / shaft.angleCycleSec) + shaft.anglePhaseRad).toFloat() * shaft.angleBreathDeg
                val widthScale = 0.90f + 0.20f * wave
                val cx = w * shaft.centerXNorm + swayX
                val cy = h * shaft.centerYNorm
                val rx = w * shaft.halfWidthNorm * widthScale
                val ry = h * shaft.halfLengthNorm
                val angle = shaft.angleDeg + angleOffset

                if (dayFactor > 0.001f) {
                    drawRadialEllipse(
                        nativeCanvas = native,
                        cx = cx,
                        cy = cy,
                        rx = rx,
                        ry = ry,
                        angleDeg = angle,
                        shader = res.sunShader,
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
                        shader = res.amberSunShader,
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
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Faint cool-slate atmospheric veil.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.overcastWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // Very faint muted low-sun glow behind the cloud bands (fades down at night).
        val sunVisibility = 1f - timeWeights.night * 0.75f
        val sunBreath = (0.085f + 0.020f * sin((2.0 * PI * t / 13.0)).toFloat()) * sunVisibility
        val sunRadius = min(w, h) * 0.48f
        drawRadialEllipse(
            nativeCanvas = native,
            cx = w * 0.64f,
            cy = h * 0.25f,
            rx = sunRadius * 1.15f,
            ry = sunRadius * 0.95f,
            angleDeg = 0f,
            shader = res.mutedSunShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = sunBreath * masterAlpha,
        )

        // 3 translucent layered soft cloud bands in cool gray / slate-blue drifting at parallax speeds.
        drawCloudLayers(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            layers = res.overcastClouds,
            shaders = res.overcastCloudShaders,
            paint = res.shaderPaint,
            matrix = res.matrix,
            masterAlpha = masterAlpha,
        )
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

        // Low-visibility atmospheric gradient concentrated mid-to-low screen.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.fogWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // Slow-rolling, thick soft gray-white mist banks (~30%–55% alpha) layered low and mid-screen.
        for (i in res.fogBanks.indices) {
            val bank = res.fogBanks[i]
            val rx = w * bank.rxNorm
            val ry = h * bank.ryNorm
            val spanX = w + rx * 2.2f
            val uX = wrap01(bank.phaseX + bank.speedX * t)
            val cx = -rx * 1.1f + uX * spanX
            val bobY = sin((2.0 * PI * t / bank.bobPeriodSec) + bank.breathPhase).toFloat() * h * 0.018f
            val cy = h * bank.yNorm + bobY

            val breath = 0.5f + 0.5f * sin((2.0 * PI * t / bank.breathPeriodSec) + bank.breathPhase).toFloat()
            val bankAlpha = (bank.minAlpha + (bank.maxAlpha - bank.minAlpha) * breath) * masterAlpha

            drawRadialEllipse(
                nativeCanvas = native,
                cx = cx,
                cy = cy,
                rx = rx,
                ry = ry,
                angleDeg = 0f,
                shader = res.fogBankShaders[bank.shaderIndex],
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = bankAlpha,
            )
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

    // Sparse, fine diagonal rain streaks falling at a gentle angle (~12°).
    drawRainStreaks(
        t = t,
        streaks = res.lightRainStreaks,
        slopeXPerY = 0.215f,
        baseColor = COLOR_LIGHT_RAIN,
        masterAlpha = masterAlpha,
    )

    // Occasional small soft-edged condensation droplets that bead and slide slightly.
    drawIntoCanvas { canvas ->
        drawScreenDroplets(
            nativeCanvas = canvas.nativeCanvas,
            width = w,
            height = h,
            t = t,
            droplets = res.lightDroplets,
            windSlant = 0.06f,
            drawTrails = false,
            res = res,
            masterAlpha = masterAlpha,
        )
    }
}

private fun DrawScope.drawPreStormOvercast(
    t: Double,
    masterAlpha: Float,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1. Heavy, brooding dark-grey atmospheric canopy wash across upper 60-70% with lighter horizon break.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.preStormWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // 2. Slightly lighter pale slate break near the horizon under the storm shelf.
        val breakBreath = 0.88f + 0.12f * sin((2.0 * PI * t / 14.0)).toFloat()
        drawRadialEllipse(
            nativeCanvas = native,
            cx = w * 0.50f,
            cy = h * 0.78f,
            rx = w * 1.10f,
            ry = h * 0.16f,
            angleDeg = 0f,
            shader = res.preStormHorizonBreakShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = 0.42f * breakBreath * masterAlpha,
        )

        // 3. Multi-layered brooding dark-grey cloud canopy spanning the upper 60-70% of the screen.
        drawCloudLayers(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            layers = res.preStormClouds,
            shaders = res.preStormCloudShaders,
            paint = res.shaderPaint,
            matrix = res.matrix,
            masterAlpha = masterAlpha,
        )
    }
}

private fun DrawScope.drawDuskDawn(
    t: Double,
    masterAlpha: Float,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // 1. Deep slate/indigo upper sky transitioning into a rich warm amber/golden-orange horizon glow.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.duskDawnSkyShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = masterAlpha,
        )

        // 2. Prominent warm amber / golden-orange horizon glow band with gentle breathing drift.
        val glowDriftX = sin((2.0 * PI * t / 18.0)).toFloat() * w * 0.04f
        val glowBreath = 0.90f + 0.10f * sin((2.0 * PI * t / 12.5)).toFloat()
        drawRadialEllipse(
            nativeCanvas = native,
            cx = w * 0.50f + glowDriftX,
            cy = h * 0.86f,
            rx = w * 1.02f,
            ry = h * 0.34f,
            angleDeg = 0f,
            shader = res.duskDawnHorizonGlowShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = 0.76f * glowBreath * masterAlpha,
        )
        drawRadialEllipse(
            nativeCanvas = native,
            cx = w * 0.32f - glowDriftX * 0.6f,
            cy = h * 0.78f,
            rx = w * 0.78f,
            ry = h * 0.20f,
            angleDeg = -4f,
            shader = res.duskDawnSunCoreShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = 0.54f * glowBreath * masterAlpha,
        )

        // 3. Subtle early twilight stars high in the deep indigo zenith.
        for (i in res.nightStars.indices) {
            val star = res.nightStars[i]
            if (star.yNorm > 0.34f) continue
            val altitudeFade = (1f - star.yNorm / 0.34f).coerceIn(0f, 1f)
            val twinkle = 0.55f + 0.45f * sin((2.0 * PI * t / star.twinklePeriodSec) + star.phase).toFloat()
            val starAlpha = star.baseAlpha * 0.48f * altitudeFade * twinkle * masterAlpha
            res.fillPaint.color = COLOR_MOON_MOTE_CORE
            res.fillPaint.alpha = (starAlpha * 255f).roundToInt().coerceIn(0, 255)
            native.drawCircle(star.xNorm * w, star.yNorm * h, star.radiusDp.dp.toPx(), res.fillPaint)
        }

        // 4. Twilight cloud deck with vivid warm-lit amber/golden undersides beneath dark dusk cloud tops.
        for (i in res.duskDawnClouds.indices) {
            val puff = res.duskDawnClouds[i]
            val rx = w * puff.rxNorm
            val ry = h * puff.ryNorm
            val spanX = w + rx * 2.2f
            val uX = wrap01(puff.phaseX + puff.speedX * t)
            val cx = -rx * 1.1f + uX * spanX
            val undulateY = sin((2.0 * PI * t / puff.bobPeriodSec) + puff.bobPhase).toFloat() * h * 0.009f
            val cy = h * puff.yNorm + undulateY

            // Warm-lit cloud underside (shifted lower so backlit golden-amber belly shines beneath cloud).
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
                alpha = (puff.alpha * 1.08f).coerceAtMost(0.72f) * masterAlpha,
            )

            // Deep slate-indigo cloud body slightly above the glowing underside.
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
                alpha = puff.alpha * masterAlpha,
            )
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

    // 1. Storm dimming backdrop + distant radial sheet-lightning glow + dark upper clouds.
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

        // Rare distant radial sheet-lightning glow (every 15–40s, 80–120ms ramp, ~600ms fade, max 30% alpha).
        val lightning = res.lightningScheduler.sampleAt(t)
        if (lightning.alpha > 0.001f) {
            val glowRadius = max(w, h) * 0.78f
            drawRadialEllipse(
                nativeCanvas = native,
                cx = w * lightning.centerXNorm,
                cy = h * lightning.centerYNorm,
                rx = glowRadius * 1.15f,
                ry = glowRadius * 0.75f,
                angleDeg = 0f,
                shader = res.lightningShader,
                paint = res.shaderPaint,
                matrix = res.matrix,
                alpha = lightning.alpha * masterAlpha,
            )
        }

        // Dark upper sky cloud banks.
        drawCloudLayers(
            nativeCanvas = native,
            width = w,
            height = h,
            t = t,
            layers = res.heavyStormClouds,
            shaders = res.stormCloudShaders,
            paint = res.shaderPaint,
            matrix = res.matrix,
            masterAlpha = masterAlpha,
        )
    }

    // 2. Background parallax rain layer (fainter, slower, steeper wind slant ~24°).
    drawRainStreaks(
        t = t,
        streaks = res.stormBgRainStreaks,
        slopeXPerY = 0.445f,
        baseColor = COLOR_STORM_RAIN_BG,
        masterAlpha = masterAlpha,
    )

    // 3. Foreground parallax rain layer (sharper, faster, steeper wind slant ~24°).
    drawRainStreaks(
        t = t,
        streaks = res.stormFgRainStreaks,
        slopeXPerY = 0.445f,
        baseColor = COLOR_STORM_RAIN_FG,
        masterAlpha = masterAlpha,
    )

    // 4. Frequent beading & running screen droplets with subtle wet micro-trails.
    drawIntoCanvas { canvas ->
        drawScreenDroplets(
            nativeCanvas = canvas.nativeCanvas,
            width = w,
            height = h,
            t = t,
            droplets = res.stormDroplets,
            windSlant = 0.14f,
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
            color = baseColor.copy(alpha = streakAlpha * 0.42f),
            start = Offset(tailX, tailY),
            end = Offset(midX, midY),
            strokeWidth = strokePx * 0.85f,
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

        val fadeAlpha = when {
            p < 0.22f -> smoothstep(0f, 0.22f, p)
            p > 0.78f -> 1f - smoothstep(0.78f, 1f, p)
            else -> 1f
        }
        if (fadeAlpha <= 0.01f) continue

        // Deterministic per-cycle scatter so each droplet appears cleanly at a fresh spot only while invisible.
        val seed = i * 7919 + cycleIdx * 104729
        val xNorm = 0.05f + 0.90f * hash01(seed)
        val yNorm = 0.06f + 0.80f * hash01(seed + 31)

        val slideProgress = if (p <= 0.20f) {
            0f
        } else {
            val s = ((p - 0.20f) / 0.80f).coerceIn(0f, 1f)
            // Ease-in acceleration as bead gains weight, with gentle micro-hesitations.
            s * s * 0.65f + s * 0.35f
        }

        val maxSlidePx = d.slideDistanceDp.dp.toPx()
        val slideY = slideProgress * maxSlidePx
        val wobbleX = sin((p * 4f * PI + d.wobblePhase).toDouble()).toFloat() * d.radiusDp.dp.toPx() * 0.35f * slideProgress
        val slideX = slideY * windSlant + wobbleX

        val startX = xNorm * width
        val startY = yNorm * height
        val cx = startX + slideX
        val cy = startY + slideY

        val scale = if (p < 0.22f) 0.65f + 0.35f * fadeAlpha else 1f
        val rPx = d.radiusDp.dp.toPx() * scale
        val dropAlpha = d.maxAlpha * fadeAlpha * masterAlpha

        if (drawTrails && slideY > rPx * 1.4f) {
            val trailLen = min(slideY, d.trailMaxDp.dp.toPx())
            val tailY = cy - trailLen
            val tailX = cx - trailLen * windSlant
            res.trailPaint.color = COLOR_DROPLET_TRAIL
            res.trailPaint.strokeWidth = max(1f, rPx * 0.55f)
            res.trailPaint.alpha = (dropAlpha * 0.34f * 255f).roundToInt().coerceIn(0, 255)
            nativeCanvas.drawLine(tailX, tailY, cx, cy, res.trailPaint)
        }

        // Soft-edged radial condensation bead.
        drawRadialEllipse(
            nativeCanvas = nativeCanvas,
            cx = cx,
            cy = cy,
            rx = rPx * 1.55f,
            ry = rPx * (1.55f + 0.25f * slideProgress),
            angleDeg = 0f,
            shader = res.dropletShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = dropAlpha,
        )

        // Subtle specular micro-glint inside upper-left of bead.
        res.fillPaint.color = COLOR_DROPLET_SPECULAR
        res.fillPaint.alpha = (dropAlpha * 0.55f * 255f).roundToInt().coerceIn(0, 255)
        nativeCanvas.drawCircle(cx - rPx * 0.28f, cy - rPx * 0.30f, rPx * 0.30f, res.fillPaint)
    }
}

private fun drawCloudLayers(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    t: Double,
    layers: List<CloudPuffSpec>,
    shaders: Array<RadialGradient>,
    paint: Paint,
    matrix: Matrix,
    masterAlpha: Float,
) {
    for (i in layers.indices) {
        val puff = layers[i]
        val rx = width * puff.rxNorm
        val ry = height * puff.ryNorm
        val spanX = width + rx * 2.2f
        val uX = wrap01(puff.phaseX + puff.speedX * t)
        val cx = -rx * 1.1f + uX * spanX
        val undulateY = sin((2.0 * PI * t / puff.bobPeriodSec) + puff.bobPhase).toFloat() * height * 0.010f
        val cy = height * puff.yNorm + undulateY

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
        val fallbackWindow = 50f
        val nearFallbackTwilight =
            kotlin.math.abs(currentMins - sunriseMins) <= fallbackWindow ||
                kotlin.math.abs(currentMins - sunsetMins) <= fallbackWindow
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
    val window = min(55f, dayLength * 0.25f)

    return when {
        currentMins < sunriseMins - window -> {
            TimeOfDayWeights(day = 0f, night = 1f, sunrise = 0f, sunset = 0f)
        }
        currentMins < sunriseMins -> {
            val p = smoothstep(sunriseMins - window, sunriseMins, currentMins)
            TimeOfDayWeights(day = 0f, night = 1f - p, sunrise = p, sunset = 0f)
        }
        currentMins < sunriseMins + window -> {
            val p = smoothstep(sunriseMins, sunriseMins + window, currentMins)
            TimeOfDayWeights(day = p, night = 0f, sunrise = 1f - p, sunset = 0f)
        }
        currentMins < sunsetMins - window -> {
            TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f)
        }
        currentMins < sunsetMins -> {
            val p = smoothstep(sunsetMins - window, sunsetMins, currentMins)
            TimeOfDayWeights(day = 1f - p, night = 0f, sunrise = 0f, sunset = p)
        }
        currentMins < sunsetMins + window -> {
            val p = smoothstep(sunsetMins, sunsetMins + window, currentMins)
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
 * triggers every 15–40s with an 80–120ms ramp, ~600ms exponential-like fade, and <= 30% peak alpha.
 */
private class LightningScheduler {
    private var currentStrikeIndex = 0
    private var strikeStartSec = 16.0 + hash01(101) * 18.0
    private var rampSec = 0.08 + hash01(202) * 0.04
    private val fadeSec = 0.60
    private var peakAlpha = 0.24f + hash01(303) * 0.06f
    private var centerXNorm = 0.22f + hash01(404) * 0.56f
    private var centerYNorm = 0.10f + hash01(505) * 0.18f

    fun sampleAt(t: Double): LightningSample {
        // Advance strike schedule seamlessly when t moves past the current strike window.
        while (t >= strikeStartSec + rampSec + fadeSec) {
            currentStrikeIndex++
            val seedBase = currentStrikeIndex * 997
            val intervalSec = 15.0 + hash01(seedBase + 11) * 25.0 // 15–40s
            strikeStartSec += rampSec + fadeSec + intervalSec
            rampSec = 0.080 + hash01(seedBase + 23) * 0.040 // 80–120ms
            peakAlpha = (0.21f + hash01(seedBase + 37) * 0.09f).coerceAtMost(0.30f)
            centerXNorm = 0.18f + hash01(seedBase + 53) * 0.64f
            centerYNorm = 0.08f + hash01(seedBase + 71) * 0.20f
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
                peakAlpha * (1f - u).pow(2.2f)
            }
            else -> 0f
        }

        return LightningSample(
            alpha = alpha.coerceIn(0f, 0.30f),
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

    // CLEAR_SUN shaders (daytime, golden hour, moonlight, and directional sunrise/sunset tints)
    val sunShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFF5D6.toInt(), 0xB3FFF5D6.toInt(), 0x33FFF5D6, 0x00FFF5D6),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    val amberSunShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFD88A.toInt(), 0xB3FFBC59.toInt(), 0x33FFA844, 0x00FFA844),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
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

    // Sunrise: warm amber/golden-orange originating bottom-left / SW-to-west, fading into warmer amber moving eastward.
    val sunriseLinearShader = LinearGradient(
        0f, 1f, 1f, 0.25f,
        intArrayOf(0x3EFF9A36, 0x30FFB34D, 0x1CFFCC70, 0x00FFE3A6),
        floatArrayOf(0f, 0.36f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
    )

    val sunriseRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFA33B.toInt(), 0x9EFFC15E.toInt(), 0x2EFFD685, 0x00FFE7B5),
        floatArrayOf(0f, 0.44f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Sunset: mirrored warm amber originating on the east side, shifting/deepening across to SW/west side.
    val sunsetLinearShader = LinearGradient(
        1f, 0.32f, 0f, 0.90f,
        intArrayOf(0x38FFB34A, 0x2EFF9538, 0x3AE66D28, 0x18D65824),
        floatArrayOf(0f, 0.38f, 0.76f, 1f),
        Shader.TileMode.CLAMP,
    )

    val sunsetEastRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFB24D.toInt(), 0x99FF943A.toInt(), 0x24FF7D2E, 0x00FF7D2E),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    val sunsetSwRadialShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFE66D28.toInt(), 0x90E8752E.toInt(), 0x26D95926, 0x00D95926),
        floatArrayOf(0f, 0.44f, 0.78f, 1f),
        Shader.TileMode.CLAMP,
    )

    // OVERCAST shaders
    val overcastWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x1E6B7B8E, 0x127B8B9E, 0x085F6F82),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP,
    )

    val mutedSunShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFECE6D8.toInt(), 0x80DCD8CE.toInt(), 0x00D0D3D8),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )

    val overcastCloudShaders = arrayOf(
        makeCloudShader(0xFF96A5B6.toInt()),
        makeCloudShader(0xFF7D8EA3.toInt()),
        makeCloudShader(0xFF687A90.toInt()),
    )

    // FOG shaders
    val fogWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x00CFD7DF, 0x1CD4DCE4, 0x42CED6DF, 0x52C5CED8),
        floatArrayOf(0f, 0.34f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )

    val fogBankShaders = arrayOf(
        makeFogShader(0xFFE7ECF1.toInt()),
        makeFogShader(0xFFD8E0E8.toInt()),
        makeFogShader(0xFFCBD4DD.toInt()),
    )

    // LIGHT_RAIN wash & droplet shader
    val lightRainWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x18516476, 0x0C4A5B6C, 0x05404E5C),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )

    val dropletShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x66EEF5FC, 0xCCE2ECF6.toInt(), 0x77BDD0E2, 0x00B0C4D8),
        floatArrayOf(0f, 0.55f, 0.82f, 1f),
        Shader.TileMode.CLAMP,
    )

    // PRE_STORM_OVERCAST shaders — brooding dark grey upper 60-70% canopy + lighter horizon break
    val preStormWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xD612171F.toInt(),
            0xC21B222C.toInt(),
            0x9E29323E.toInt(),
            0x4C6D7C8B,
            0x5E1F2731,
        ),
        floatArrayOf(0f, 0.34f, 0.64f, 0.83f, 1f),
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

    // DUSK_DAWN shaders — deep slate/indigo upper sky -> vivid warm amber/golden-orange horizon + backlit clouds
    val duskDawnSkyShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xBA0E1630.toInt(),
            0x9E21274B.toInt(),
            0x907A3B48.toInt(),
            0xC4EC7722.toInt(),
            0xD4FFAE42.toInt(),
            0xA2D45820.toInt(),
        ),
        floatArrayOf(0f, 0.28f, 0.56f, 0.78f, 0.92f, 1f),
        Shader.TileMode.CLAMP,
    )

    val duskDawnHorizonGlowShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFE599.toInt(), 0xDCFFA63D.toInt(), 0x82EC6B22.toInt(), 0x00D8521E),
        floatArrayOf(0f, 0.34f, 0.68f, 1f),
        Shader.TileMode.CLAMP,
    )

    val duskDawnSunCoreShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFF1BA.toInt(), 0xC8FFBC4C.toInt(), 0x44F27928, 0x00E05E22),
        floatArrayOf(0f, 0.38f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
    )

    val duskCloudTopShaders = arrayOf(
        makeCloudShader(0xFF2E3352.toInt()),
        makeCloudShader(0xFF232844.toInt()),
        makeCloudShader(0xFF1A1F38.toInt()),
    )

    val duskCloudUndersideShaders = arrayOf(
        makeCloudShader(0xFFFFB652.toInt()),
        makeCloudShader(0xFFF68236.toInt()),
        makeCloudShader(0xFFE7612A.toInt()),
    )

    // CLEAR_NIGHT shaders
    val clearNightWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x8C050A1B.toInt(), 0x580A152E, 0x32060C1A),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )

    // HEAVY_STORM shaders
    val heavyStormWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x60141B24, 0x4219222E, 0x30161F2A),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
    )

    val stormCloudShaders = arrayOf(
        makeCloudShader(0xFF273240.toInt()),
        makeCloudShader(0xFF1E2733.toInt()),
        makeCloudShader(0xFF161E28.toInt()),
    )

    val lightningShader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFE6F0FF.toInt(), 0x99A9C5F2.toInt(), 0x2E7FA5E0, 0x006A8EC8),
        floatArrayOf(0f, 0.35f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )

    val lightningScheduler = LightningScheduler()

    val sunShafts: List<LightShaftSpec> = listOf(
        LightShaftSpec(
            centerXNorm = 0.14f,
            centerYNorm = 0.24f,
            halfWidthNorm = 0.088f,
            halfLengthNorm = 0.58f,
            angleDeg = -27f,
            cycleSec = 6.6,
            phaseRad = 0.2,
            minAlpha = 0.08f,
            maxAlpha = 0.18f,
            swayAmpNorm = 0.032f,
            swayCycleSec = 7.9,
            angleBreathDeg = 2.6f,
            angleCycleSec = 7.1,
            anglePhaseRad = 0.9,
        ),
        LightShaftSpec(
            centerXNorm = 0.30f,
            centerYNorm = 0.28f,
            halfWidthNorm = 0.118f,
            halfLengthNorm = 0.66f,
            angleDeg = -30f,
            cycleSec = 8.1,
            phaseRad = 1.7,
            minAlpha = 0.10f,
            maxAlpha = 0.22f,
            swayAmpNorm = 0.038f,
            swayCycleSec = 9.4,
            angleBreathDeg = 3.2f,
            angleCycleSec = 8.6,
            anglePhaseRad = 2.4,
        ),
        LightShaftSpec(
            centerXNorm = 0.47f,
            centerYNorm = 0.31f,
            halfWidthNorm = 0.102f,
            halfLengthNorm = 0.62f,
            angleDeg = -29f,
            cycleSec = 9.7,
            phaseRad = 3.3,
            minAlpha = 0.09f,
            maxAlpha = 0.20f,
            swayAmpNorm = 0.042f,
            swayCycleSec = 10.8,
            angleBreathDeg = 3.0f,
            angleCycleSec = 9.9,
            anglePhaseRad = 4.1,
        ),
        LightShaftSpec(
            centerXNorm = 0.64f,
            centerYNorm = 0.27f,
            halfWidthNorm = 0.086f,
            halfLengthNorm = 0.56f,
            angleDeg = -32f,
            cycleSec = 10.9,
            phaseRad = 4.8,
            minAlpha = 0.08f,
            maxAlpha = 0.17f,
            swayAmpNorm = 0.036f,
            swayCycleSec = 11.7,
            angleBreathDeg = 2.8f,
            angleCycleSec = 10.4,
            anglePhaseRad = 1.3,
        ),
        LightShaftSpec(
            centerXNorm = 0.80f,
            centerYNorm = 0.23f,
            halfWidthNorm = 0.074f,
            halfLengthNorm = 0.50f,
            angleDeg = -34f,
            cycleSec = 11.8,
            phaseRad = 5.9,
            minAlpha = 0.07f,
            maxAlpha = 0.14f,
            swayAmpNorm = 0.030f,
            swayCycleSec = 12.4,
            angleBreathDeg = 2.4f,
            angleCycleSec = 11.3,
            anglePhaseRad = 3.7,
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

    val overcastClouds: List<CloudPuffSpec> = buildCloudPuffs(
        seed = 1103,
        bandConfigs = listOf(
            BandConfig(count = 6, yBase = 0.13f, yJitter = 0.03f, rxMin = 0.28f, rxMax = 0.42f, ryMin = 0.09f, ryMax = 0.13f, speed = 0.008, alpha = 0.18f, shaderIdx = 0),
            BandConfig(count = 6, yBase = 0.24f, yJitter = 0.035f, rxMin = 0.30f, rxMax = 0.46f, ryMin = 0.10f, ryMax = 0.15f, speed = 0.013, alpha = 0.22f, shaderIdx = 1),
            BandConfig(count = 5, yBase = 0.35f, yJitter = 0.03f, rxMin = 0.26f, rxMax = 0.40f, ryMin = 0.09f, ryMax = 0.14f, speed = 0.019, alpha = 0.16f, shaderIdx = 2),
        ),
    )

    val fogBanks: List<FogBankSpec> = buildList {
        val rng = Random(2049)
        val ySlots = listOf(0.42f, 0.50f, 0.58f, 0.65f, 0.72f, 0.80f, 0.88f, 0.96f)
        for (i in ySlots.indices) {
            val dir = if (i % 3 == 1) -1.0 else 1.0
            add(
                FogBankSpec(
                    phaseX = (i / ySlots.size.toDouble()) + rng.nextDouble() * 0.15,
                    speedX = dir * (0.008 + rng.nextDouble() * 0.012),
                    yNorm = ySlots[i] + (rng.nextFloat() - 0.5f) * 0.03f,
                    rxNorm = 0.48f + rng.nextFloat() * 0.24f,
                    ryNorm = 0.16f + rng.nextFloat() * 0.10f,
                    minAlpha = 0.30f + rng.nextFloat() * 0.06f,
                    maxAlpha = 0.44f + rng.nextFloat() * 0.11f, // 30%–55% alpha
                    shaderIndex = i % 3,
                    breathPeriodSec = 11.0 + rng.nextDouble() * 8.0,
                    bobPeriodSec = 9.0 + rng.nextDouble() * 7.0,
                    breathPhase = rng.nextDouble() * 2.0 * PI,
                ),
            )
        }
    }

    val lightRainStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 3301,
        count = 32,
        speedMin = 0.55f,
        speedMax = 0.82f,
        lenMin = 18f,
        lenMax = 34f,
        strokeMin = 1.0f,
        strokeMax = 1.4f,
        alphaMin = 0.18f,
        alphaMax = 0.32f,
    )

    val lightDroplets: List<ScreenDropletSpec> = buildDroplets(
        seed = 3309,
        count = 12,
        cycleMin = 11.0,
        cycleMax = 18.0,
        radiusMin = 2.6f,
        radiusMax = 4.4f,
        slideMin = 8f,
        slideMax = 18f,
        trailMax = 0f,
        alphaMin = 0.24f,
        alphaMax = 0.36f,
    )

    val preStormClouds: List<CloudPuffSpec> = buildCloudPuffs(
        seed = 4407,
        bandConfigs = listOf(
            BandConfig(count = 7, yBase = 0.05f, yJitter = 0.03f, rxMin = 0.36f, rxMax = 0.54f, ryMin = 0.14f, ryMax = 0.20f, speed = 0.011, alpha = 0.78f, shaderIdx = 2),
            BandConfig(count = 7, yBase = 0.18f, yJitter = 0.035f, rxMin = 0.34f, rxMax = 0.52f, ryMin = 0.14f, ryMax = 0.20f, speed = 0.016, alpha = 0.74f, shaderIdx = 2),
            BandConfig(count = 7, yBase = 0.32f, yJitter = 0.04f, rxMin = 0.34f, rxMax = 0.50f, ryMin = 0.13f, ryMax = 0.19f, speed = 0.022, alpha = 0.68f, shaderIdx = 1),
            BandConfig(count = 6, yBase = 0.46f, yJitter = 0.035f, rxMin = 0.32f, rxMax = 0.48f, ryMin = 0.12f, ryMax = 0.17f, speed = 0.027, alpha = 0.60f, shaderIdx = 1),
            BandConfig(count = 6, yBase = 0.58f, yJitter = 0.03f, rxMin = 0.30f, rxMax = 0.46f, ryMin = 0.10f, ryMax = 0.14f, speed = 0.033, alpha = 0.46f, shaderIdx = 0),
        ),
    )

    val duskDawnClouds: List<CloudPuffSpec> = buildCloudPuffs(
        seed = 4813,
        bandConfigs = listOf(
            BandConfig(count = 5, yBase = 0.20f, yJitter = 0.03f, rxMin = 0.28f, rxMax = 0.42f, ryMin = 0.08f, ryMax = 0.12f, speed = 0.008, alpha = 0.52f, shaderIdx = 2),
            BandConfig(count = 6, yBase = 0.35f, yJitter = 0.035f, rxMin = 0.30f, rxMax = 0.46f, ryMin = 0.09f, ryMax = 0.13f, speed = 0.013, alpha = 0.58f, shaderIdx = 1),
            BandConfig(count = 5, yBase = 0.50f, yJitter = 0.035f, rxMin = 0.28f, rxMax = 0.44f, ryMin = 0.08f, ryMax = 0.12f, speed = 0.017, alpha = 0.54f, shaderIdx = 0),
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

    val heavyStormClouds: List<CloudPuffSpec> = buildCloudPuffs(
        seed = 5503,
        bandConfigs = listOf(
            BandConfig(count = 7, yBase = 0.06f, yJitter = 0.03f, rxMin = 0.34f, rxMax = 0.50f, ryMin = 0.13f, ryMax = 0.18f, speed = 0.024, alpha = 0.56f, shaderIdx = 2),
            BandConfig(count = 7, yBase = 0.16f, yJitter = 0.03f, rxMin = 0.30f, rxMax = 0.46f, ryMin = 0.12f, ryMax = 0.17f, speed = 0.034, alpha = 0.52f, shaderIdx = 1),
            BandConfig(count = 6, yBase = 0.26f, yJitter = 0.035f, rxMin = 0.30f, rxMax = 0.44f, ryMin = 0.11f, ryMax = 0.15f, speed = 0.044, alpha = 0.42f, shaderIdx = 0),
        ),
    )

    val stormBgRainStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 6601,
        count = 46,
        speedMin = 0.78f,
        speedMax = 1.02f,
        lenMin = 16f,
        lenMax = 26f,
        strokeMin = 0.9f,
        strokeMax = 1.2f,
        alphaMin = 0.11f,
        alphaMax = 0.19f,
    )

    val stormFgRainStreaks: List<RainStreakSpec> = buildRainStreaks(
        seed = 6607,
        count = 54,
        speedMin = 1.28f,
        speedMax = 1.68f,
        lenMin = 28f,
        lenMax = 46f,
        strokeMin = 1.4f,
        strokeMax = 2.0f,
        alphaMin = 0.26f,
        alphaMax = 0.42f,
    )

    val stormDroplets: List<ScreenDropletSpec> = buildDroplets(
        seed = 6619,
        count = 26,
        cycleMin = 4.6,
        cycleMax = 9.2,
        radiusMin = 2.4f,
        radiusMax = 4.8f,
        slideMin = 26f,
        slideMax = 62f,
        trailMax = 34f,
        alphaMin = 0.30f,
        alphaMax = 0.46f,
    )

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
                (0x55 shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.42f, 0.76f, 1f),
            Shader.TileMode.CLAMP,
        )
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
    ): List<ScreenDropletSpec> = buildList {
        val rng = Random(seed)
        repeat(count) { idx ->
            add(
                ScreenDropletSpec(
                    phaseOffset = (idx / count.toDouble()) + rng.nextDouble() * (0.6 / count),
                    cycleSec = cycleMin + rng.nextDouble() * (cycleMax - cycleMin),
                    radiusDp = radiusMin + rng.nextFloat() * (radiusMax - radiusMin),
                    slideDistanceDp = slideMin + rng.nextFloat() * (slideMax - slideMin),
                    trailMaxDp = trailMax,
                    maxAlpha = alphaMin + rng.nextFloat() * (alphaMax - alphaMin),
                    wobblePhase = rng.nextFloat() * 6.283f,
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
