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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import com.example.model.TwilightScheduleResolver
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.wallpaper.AdaptiveNightDimmingCanvasPass
import com.example.wallpaper.FallingRainLayerRenderer
import com.example.wallpaper.GlassPaneRainFallback
import com.example.wallpaper.OrganicCloudSpec
import com.example.wallpaper.StormLightningEngine
import com.example.wallpaper.StormLightningRules
import com.example.wallpaper.StormNightAttenuation
import com.example.wallpaper.TopLuminanceWeatherProfile
import com.example.wallpaper.TopLuminanceWeatherRules
import com.example.wallpaper.TwilightAtmosphereRenderer
import com.example.wallpaper.TwilightAtmosphereRules
import com.example.wallpaper.TwilightRenderState
import com.example.wallpaper.VolumetricCloudRenderer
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
internal const val MAX_DUSK_DAWN_PROGRESSION_ALPHA = TwilightAtmosphereRules.MAX_DUSK_DAWN_PROGRESSION_ALPHA
internal const val LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE = TwilightAtmosphereRules.LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE
internal const val DAWN_BEFORE_SUNRISE_MINS = TwilightScheduleResolver.BASE_DAWN_BEFORE_SUNRISE_MINS
internal const val DAWN_AFTER_SUNRISE_MINS = TwilightScheduleResolver.BASE_DAWN_AFTER_SUNRISE_MINS
internal const val DUSK_BEFORE_SUNSET_MINS = TwilightScheduleResolver.BASE_DUSK_BEFORE_SUNSET_MINS
internal const val DUSK_AFTER_SUNSET_MINS = TwilightScheduleResolver.BASE_DUSK_AFTER_SUNSET_MINS

internal fun clampDuskDawnProgression(rawIntensity: Float): Float =
    rawIntensity.coerceIn(0f, 1f).coerceAtMost(MAX_DUSK_DAWN_PROGRESSION_ALPHA)

internal fun computeEffectiveDuskDawnAlpha(
    rawAlpha: Float,
    isLockScreen: Boolean = false,
): Float = TwilightAtmosphereRules.computeEffectiveSkyAlpha(
    rawAlpha = rawAlpha,
    isLockScreen = isLockScreen,
)

/**
 * Weather-based twilight attenuation scaling both the base sky-layer horizon glow and
 * cloud rim/underside tint alpha:
 * - Clear / Partly Cloudy: 1.0f
 * - Cloudy: 0.65f
 * - Overcast / Fog: 0.35f
 * - Rain / Storm: 0.25f
 */
fun twilightAttenuationForProfile(profile: WeatherVisualProfile): Float = when (profile) {
    WeatherVisualProfile.OVERCAST -> TwilightAtmosphereRules.ATTENUATION_CLOUDY
    WeatherVisualProfile.PRE_STORM_OVERCAST,
    WeatherVisualProfile.FOG,
    -> TwilightAtmosphereRules.ATTENUATION_OVERCAST_FOG
    WeatherVisualProfile.LIGHT_RAIN,
    WeatherVisualProfile.HEAVY_STORM,
    -> TwilightAtmosphereRules.ATTENUATION_RAIN_STORM
    WeatherVisualProfile.CLEAR_SUN,
    WeatherVisualProfile.CLEAR_NIGHT,
    WeatherVisualProfile.DUSK_DAWN,
    -> TwilightAtmosphereRules.ATTENUATION_CLEAR
}

/**
 * Maps a WMO weather interpretation code, optional precipitation probability (%),
 * and day/night parameters to the corresponding [WeatherVisualProfile].
 *
 * Dawn and dusk twilight are decoupled from weather selection and always evaluated independently
 * on the base sky layer & cloud rims during their clock-driven windows.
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
    val isNight = weights.night >= 0.55f

    return when (wmoCode) {
        63, 65, 81, 82, in 95..99 -> WeatherVisualProfile.HEAVY_STORM
        in 51..57, 61, 66, 67, 71, 73, 75, 77, 80, 85, 86 -> WeatherVisualProfile.LIGHT_RAIN
        45, 48 -> WeatherVisualProfile.FOG
        2, 3 -> if (precipitationProbability != null && precipitationProbability >= 60) {
            WeatherVisualProfile.PRE_STORM_OVERCAST
        } else {
            WeatherVisualProfile.OVERCAST
        }
        else -> if (isNight) {
            WeatherVisualProfile.CLEAR_NIGHT
        } else {
            WeatherVisualProfile.CLEAR_SUN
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
    cachedSunriseMinutes: Int? = null,
    cachedSunsetMinutes: Int? = null,
    twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    isPreviewOverride: Boolean = false,
    isLockScreen: Boolean = false,
    topLuminance: Float = TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE,
    overallWallpaperBrightness: Float = topLuminance,
    rainShaderAppliedOnBackdrop: Boolean = false,
    adaptiveNightDimmingStrength: Float = 0f,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val stormNightAttenuation = StormLightningRules.computeNightAttenuation(adaptiveContrast)
    val elapsedSecState = remember { mutableDoubleStateOf(0.0) }
    val resources = remember { WeatherOverlayResources() }
    val timeOfDayController = remember { TimeOfDayController() }
    val latestTopLuminance by rememberUpdatedState(topLuminance)
    val latestNightAttenuation by rememberUpdatedState(stormNightAttenuation)
    val latestAlpha by rememberUpdatedState(alpha)

    var activeProfile by remember { mutableStateOf(profile) }
    var previousProfile by remember { mutableStateOf<WeatherVisualProfile?>(null) }
    val transitionProgress = remember { Animatable(1f) }

    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()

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

    // When the AGSL RuntimeShader on the wallpaper background layer owns Rain or Storm
    // (and no crossfade is in progress), pause this overlay's frame ticker to save battery.
    val agslOwnsActiveEffect = rainShaderAppliedOnBackdrop &&
        (activeProfile == WeatherVisualProfile.LIGHT_RAIN || activeProfile == WeatherVisualProfile.HEAVY_STORM) &&
        previousProfile == null
    val overlayNeedsAnimation = enabled &&
        isForegroundInteractive &&
        !agslOwnsActiveEffect
    val stormFallbackActive = !rainShaderAppliedOnBackdrop &&
        (activeProfile == WeatherVisualProfile.HEAVY_STORM || previousProfile == WeatherVisualProfile.HEAVY_STORM)
    val latestStormFallbackActive by rememberUpdatedState(stormFallbackActive)

    LaunchedEffect(stormFallbackActive) {
        if (!stormFallbackActive) {
            resources.stormLightningEngine.clearActiveStrike()
        }
    }

    LaunchedEffect(lifecycleOwner, overlayNeedsAnimation) {
        if (!overlayNeedsAnimation) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        // Clamp frame delta so background->foreground transitions never cause visual jumps.
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                        elapsedSecState.doubleValue += dtSec
                        if (latestStormFallbackActive) {
                            resources.stormLightningEngine.step(
                                dtSec = dtSec.toFloat(),
                                topLuminance = latestTopLuminance,
                                nightAttenuation = latestNightAttenuation,
                                masterAlpha = latestAlpha.coerceIn(0f, 1f),
                            )
                        }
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
        val weatherProfile = TopLuminanceWeatherRules.evaluate(topLuminance)
        val liveWeights = timeOfDayController.update(
            tSec = t,
            nowMs = System.currentTimeMillis(),
            isDay = isDay,
            sunriseTimeIso = sunriseTimeIso,
            sunsetTimeIso = sunsetTimeIso,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
            twilightOffsetMinutes = twilightOffsetMinutes,
        )
        // Always keep clock-driven dawn/dusk weights active regardless of weather preview mode;
        // preview overrides only pin day/night sun/star phase (or full dusk for Dusk/Dawn preview).
        val timeWeights = if (isPreviewOverride) {
            TimeOfDayWeights(
                day = 1f,
                night = 0f,
                sunrise = liveWeights.sunrise,
                sunset = liveWeights.sunset,
            )
        } else {
            liveWeights
        }
        val progress = transitionProgress.value.coerceIn(0f, 1f)
        val outgoing = previousProfile
        val hasCrossfade = outgoing != null && progress < 0.999f
        val outgoingAlpha = if (hasCrossfade) masterAlpha * (1f - progress) else 0f
        val activeAlpha = if (hasCrossfade) masterAlpha * progress else masterAlpha

        val outgoingTwilight = if (outgoing != null && outgoingAlpha > 0.001f) {
            resolveProfileTwilightState(
                profile = outgoing,
                masterAlpha = outgoingAlpha,
                timeWeights = timeWeights,
                isPreviewOverride = isPreviewOverride,
                isLockScreen = isLockScreen,
                weatherProfile = weatherProfile,
            )
        } else {
            TwilightRenderState.INACTIVE
        }
        val activeTwilight = if (activeAlpha > 0.001f) {
            resolveProfileTwilightState(
                profile = activeProfile,
                masterAlpha = activeAlpha,
                timeWeights = timeWeights,
                isPreviewOverride = isPreviewOverride,
                isLockScreen = isLockScreen,
                weatherProfile = weatherProfile,
            )
        } else {
            TwilightRenderState.INACTIVE
        }

        // Pass 1 (Dusk/Dawn Backdrop): Strictly beneath all clouds, overcast layers, and particles
        // across crossfades; softened via weather attenuation rather than hard-skipped.
        if (outgoing != null && outgoingAlpha > 0.001f) {
            drawTwilightBackdropPass(
                profile = outgoing,
                t = t,
                twilightState = outgoingTwilight,
                rainShaderAppliedOnBackdrop = rainShaderAppliedOnBackdrop,
                resources = resources,
            )
        }
        if (activeAlpha > 0.001f) {
            drawTwilightBackdropPass(
                profile = activeProfile,
                t = t,
                twilightState = activeTwilight,
                rainShaderAppliedOnBackdrop = rainShaderAppliedOnBackdrop,
                resources = resources,
            )
        }

        // Pass 2 (Weather): Cloud/overcast layers and weather particles over the dusk/dawn tint.
        if (outgoing != null && outgoingAlpha > 0.001f) {
            drawWeatherContentPass(
                profile = outgoing,
                t = t,
                masterAlpha = outgoingAlpha,
                timeWeights = timeWeights,
                isPreviewOverride = isPreviewOverride,
                weatherProfile = weatherProfile,
                overallWallpaperBrightness = overallWallpaperBrightness,
                twilightState = outgoingTwilight,
                rainShaderAppliedOnBackdrop = rainShaderAppliedOnBackdrop,
                resources = resources,
            )
        }
        if (activeAlpha > 0.001f) {
            drawWeatherContentPass(
                profile = activeProfile,
                t = t,
                masterAlpha = activeAlpha,
                timeWeights = timeWeights,
                isPreviewOverride = isPreviewOverride,
                weatherProfile = weatherProfile,
                overallWallpaperBrightness = overallWallpaperBrightness,
                twilightState = activeTwilight,
                rainShaderAppliedOnBackdrop = rainShaderAppliedOnBackdrop,
                resources = resources,
            )
        }

        // Pass 3 (Adaptive Night Dimming): Applied last over dusk/dawn tint, clouds, and particles.
        val clampedDimming = adaptiveNightDimmingStrength.coerceIn(0f, 1f)
        if (clampedDimming > 0.002f) {
            drawIntoCanvas { canvas ->
                resources.adaptiveNightDimmingPass.draw(
                    canvas = canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    strength = clampedDimming,
                )
            }
        }
    }
}

private fun resolveProfileTwilightState(
    profile: WeatherVisualProfile,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    isPreviewOverride: Boolean,
    isLockScreen: Boolean,
    weatherProfile: TopLuminanceWeatherProfile,
): TwilightRenderState {
    if (masterAlpha <= 0.001f) return TwilightRenderState.INACTIVE
    val dawnWeight = if (profile == WeatherVisualProfile.DUSK_DAWN && isPreviewOverride) 0f else timeWeights.sunrise
    val duskWeight = if (profile == WeatherVisualProfile.DUSK_DAWN && isPreviewOverride) 1f else timeWeights.sunset
    return TwilightAtmosphereRules.resolveState(
        dawnWeight = dawnWeight,
        duskWeight = duskWeight,
        weatherAttenuation = twilightAttenuationForProfile(profile),
        weatherProfile = weatherProfile,
        masterAlpha = masterAlpha,
        isLockScreen = isLockScreen,
    )
}

private fun DrawScope.drawTwilightBackdropPass(
    profile: WeatherVisualProfile,
    t: Double,
    twilightState: TwilightRenderState,
    rainShaderAppliedOnBackdrop: Boolean,
    resources: WeatherOverlayResources,
) {
    val backdropOwnsRainOrStorm = rainShaderAppliedOnBackdrop &&
        (profile == WeatherVisualProfile.LIGHT_RAIN || profile == WeatherVisualProfile.HEAVY_STORM)
    if (backdropOwnsRainOrStorm || !twilightState.isActive) return

    drawIntoCanvas { canvas ->
        resources.twilightRenderer.drawSkyHorizonBackdrop(
            canvas = canvas.nativeCanvas,
            width = size.width,
            height = size.height,
            elapsedSec = t.toFloat(),
            state = twilightState,
        )
    }
}

private fun DrawScope.drawWeatherContentPass(
    profile: WeatherVisualProfile,
    t: Double,
    masterAlpha: Float,
    timeWeights: TimeOfDayWeights,
    isPreviewOverride: Boolean,
    weatherProfile: TopLuminanceWeatherProfile,
    overallWallpaperBrightness: Float,
    twilightState: TwilightRenderState,
    rainShaderAppliedOnBackdrop: Boolean,
    resources: WeatherOverlayResources,
) {
    if (masterAlpha <= 0.001f) return
    val backdropOwnsRainOrStorm = rainShaderAppliedOnBackdrop &&
        (profile == WeatherVisualProfile.LIGHT_RAIN || profile == WeatherVisualProfile.HEAVY_STORM)
    if (backdropOwnsRainOrStorm) return

    // Clouds (with SoftLight/Screen rim tint), Fog, Rain, Storm, Sun, Stars.
    when (profile) {
        WeatherVisualProfile.CLEAR_SUN -> {
            if (isPreviewOverride) {
                drawClearSun(t, masterAlpha, timeWeights, resources)
            } else {
                val sunAlpha = (timeWeights.day + (timeWeights.sunrise + timeWeights.sunset) * 0.85f).coerceIn(0f, 1f)
                if (sunAlpha > 0.001f) {
                    drawClearSun(t, masterAlpha, timeWeights, resources)
                }
                if (timeWeights.night > 0.001f) {
                    drawClearNight(t, masterAlpha * timeWeights.night, resources)
                }
            }
        }
        WeatherVisualProfile.OVERCAST -> drawOvercast(t, masterAlpha, weatherProfile, twilightState, resources)
        WeatherVisualProfile.PRE_STORM_OVERCAST -> drawPreStormOvercast(t, masterAlpha, weatherProfile, twilightState, resources)
        WeatherVisualProfile.FOG -> drawFog(t, masterAlpha, weatherProfile, resources)
        WeatherVisualProfile.LIGHT_RAIN -> drawLightRain(
            t = t,
            masterAlpha = masterAlpha,
            topLuminance = weatherProfile.topLuminance,
            overallWallpaperBrightness = overallWallpaperBrightness,
            res = resources,
        )
        WeatherVisualProfile.HEAVY_STORM -> drawHeavyStorm(
            t = t,
            masterAlpha = masterAlpha,
            weatherProfile = weatherProfile,
            overallWallpaperBrightness = overallWallpaperBrightness,
            twilightState = twilightState,
            res = resources,
        )
        WeatherVisualProfile.DUSK_DAWN -> {
            drawDuskDawnWispsAndStars(
                t = t,
                twilightState = twilightState,
                weatherProfile = weatherProfile,
                res = resources,
            )
            if (!isPreviewOverride && timeWeights.night > 0.001f) {
                drawClearNight(t, masterAlpha * timeWeights.night * 0.65f, resources)
            }
        }
        WeatherVisualProfile.CLEAR_NIGHT -> {
            drawClearNight(t, masterAlpha, resources)
        }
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
    val sunriseFactor = clampDuskDawnProgression(timeWeights.sunrise)
    val sunsetFactor = clampDuskDawnProgression(timeWeights.sunset)
    val goldenHourFactor = clampDuskDawnProgression(sunriseFactor + sunsetFactor)
    val warmSunFactor = (dayFactor + goldenHourFactor * 0.85f).coerceIn(0f, 1f)
    val nightFactor = timeWeights.night

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Daytime & Golden-Hour Sun Bloom + Volumetric Light Shafts (fades out cleanly at night).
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
    weatherProfile: TopLuminanceWeatherProfile,
    twilightState: TwilightRenderState,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Distinct, separated drifting cloud wisps across the top half (uSkyLuminance-adaptive).
        // Backlit twilight horizon sits strictly behind; only cloud edges & lower boundaries
        // receive the weather-attenuated (0.65f) SoftLight/Screen rim tint.
        res.volumetricCloudRenderer.drawCloudy(
            canvas = native,
            width = w,
            height = h,
            elapsedSec = t.toFloat(),
            weatherProfile = weatherProfile,
            masterAlpha = masterAlpha,
            skyLuminance = weatherProfile.topLuminance,
            twilightRimIntensity = twilightState.cloudRimAlpha,
            twilightDuskBias = twilightState.duskBias,
        )
    }
}

private fun DrawScope.drawFog(
    t: Double,
    masterAlpha: Float,
    weatherProfile: TopLuminanceWeatherProfile,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height
    val fogAlpha = masterAlpha * weatherProfile.fogOpacityScale

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Upper-sky atmospheric mist veil preserving Fog's misty look with slight dark-sky reduction.
        drawFullVerticalGradient(
            nativeCanvas = native,
            width = w,
            height = h,
            shader = res.fogWashShader,
            paint = res.shaderPaint,
            matrix = res.matrix,
            alpha = fogAlpha,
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
                val bankAlpha = (bank.minAlpha + (bank.maxAlpha - bank.minAlpha) * opacityWave) * fogAlpha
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
    topLuminance: Float,
    overallWallpaperBrightness: Float,
    res: WeatherOverlayResources,
) {
    // Fallback for API < 33 or pure system wallpaper: shared background falling rain streaks +
    // glass-pane droplets with realistic bottom meniscus & top inner shadow.
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val elapsedSec = t.toFloat()
        res.fallingRainRenderer.draw(
            canvas = native,
            width = size.width,
            height = size.height,
            elapsedSec = elapsedSec,
            masterAlpha = masterAlpha,
            storminess = 0f,
            topLuminance = topLuminance,
            overallBrightness = overallWallpaperBrightness,
        )
        res.glassPaneRainFallback.drawOnNativeCanvas(
            canvas = native,
            width = size.width,
            height = size.height,
            elapsedSec = elapsedSec,
            alpha = masterAlpha,
            topLuminance = topLuminance,
            overallBrightness = overallWallpaperBrightness,
        )
    }
}

private fun DrawScope.drawPreStormOvercast(
    t: Double,
    masterAlpha: Float,
    weatherProfile: TopLuminanceWeatherProfile,
    twilightState: TwilightRenderState,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Broader, softer luminous silver-gray mist veil across the top third (uSkyLuminance-adaptive).
        // Dense cores retain contrast while rims catch 0.35f-attenuated twilight.
        res.volumetricCloudRenderer.drawOvercast(
            canvas = native,
            width = w,
            height = h,
            elapsedSec = t.toFloat(),
            weatherProfile = weatherProfile,
            masterAlpha = masterAlpha,
            skyLuminance = weatherProfile.topLuminance,
            twilightRimIntensity = twilightState.cloudRimAlpha,
            twilightDuskBias = twilightState.duskBias,
        )
    }
}

private fun DrawScope.drawDuskDawnWispsAndStars(
    t: Double,
    twilightState: TwilightRenderState,
    weatherProfile: TopLuminanceWeatherProfile,
    res: WeatherOverlayResources,
) {
    val w = size.width
    val h = size.height
    val effectiveAlpha = twilightState.skyGlowAlpha
    if (effectiveAlpha <= 0.001f) return

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        // Subtle early twilight stars high in the deep indigo zenith.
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

        // 5. Organic twilight cloud wisps feathered smoothly into the upper sky.
        val wispOpacityScale = weatherProfile.cloudOpacityScale
        drawWithCloudFeatherMask(native, w, h, res) {
            for (i in res.duskWispFormations.indices) {
                val wisp = res.duskWispFormations[i]
                val densityWeight = TopLuminanceWeatherRules.computeDensityWeight(
                    densityRank = wisp.densityRank,
                    densityScale = weatherProfile.cloudDensityScale,
                )
                if (densityWeight <= 0.01f) continue

                val baseRx = w * wisp.widthNorm
                val baseRy = h * wisp.heightNorm
                val spanX = w + baseRx * 2.4f
                val uX = wrap01(wisp.phaseX + wisp.speedX * t)
                val cx = -baseRx * 1.2f + uX * spanX
                val undulateY = sin((2.0 * PI * t / wisp.bobPeriodSec) + wisp.bobPhase).toFloat() * h * 0.006f
                val maxCenterY = (h * SKY_CLOUD_MAX_Y_NORM - baseRy * 1.15f).coerceAtLeast(0f)
                val cy = (h * wisp.yNorm + undulateY).coerceAtMost(maxCenterY)
                val wispAlpha = wisp.alpha * densityWeight * wispOpacityScale * effectiveAlpha
                val shaderIdx = wisp.layerIndex.coerceIn(0, res.duskCloudTopShaders.lastIndex)

                for (j in wisp.lobes.indices) {
                    val lobe = wisp.lobes[j]
                    val lx = cx + baseRx * lobe.dxNorm
                    val ly = cy + baseRy * lobe.dyNorm
                    val lrx = baseRx * lobe.rxScale
                    val lry = baseRy * lobe.ryScale
                    drawRadialEllipse(
                        nativeCanvas = native,
                        cx = lx,
                        cy = ly + lry * 0.24f,
                        rx = lrx * 0.94f,
                        ry = lry * 0.68f,
                        angleDeg = wisp.angleDeg + lobe.angleOffsetDeg,
                        shader = res.duskCloudUndersideShaders[shaderIdx],
                        paint = res.shaderPaint,
                        matrix = res.matrix,
                        alpha = (wispAlpha * lobe.alphaScale * 0.56f).coerceAtMost(0.20f),
                    )
                    drawRadialEllipse(
                        nativeCanvas = native,
                        cx = lx,
                        cy = ly - lry * 0.08f,
                        rx = lrx,
                        ry = lry * 0.84f,
                        angleDeg = wisp.angleDeg + lobe.angleOffsetDeg,
                        shader = res.duskCloudTopShaders[shaderIdx],
                        paint = res.shaderPaint,
                        matrix = res.matrix,
                        alpha = (wispAlpha * lobe.alphaScale * 0.62f).coerceAtMost(0.24f),
                    )
                }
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
    weatherProfile: TopLuminanceWeatherProfile,
    overallWallpaperBrightness: Float,
    twilightState: TwilightRenderState,
    res: WeatherOverlayResources,
) {
    // Fallback for API < 33 or pure system wallpaper: brooding Overcast upper cloud canopy with
    // internal in-cloud sheet flashes (NO jagged bolts), heavier angled falling rain, and
    // glass-pane storm droplets with synchronized rim highlights.
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val elapsedSec = t.toFloat()
        val topLuminance = weatherProfile.topLuminance
        val lightning = res.stormLightningEngine.currentSample
        res.glassPaneRainFallback.drawStormAmbientWash(
            canvas = native,
            width = size.width,
            height = size.height,
            alpha = masterAlpha,
            topLuminance = topLuminance,
            lightningFlash = lightning.dropletFlashIntensity,
        )
        res.stormLightningEngine.drawBehindGlass(
            canvas = native,
            width = size.width,
            height = size.height,
        )
        res.volumetricCloudRenderer.drawOvercast(
            canvas = native,
            width = size.width,
            height = size.height,
            elapsedSec = elapsedSec,
            weatherProfile = weatherProfile,
            masterAlpha = masterAlpha,
            isStorm = true,
            skyLuminance = topLuminance,
            lightningFlash = lightning.cloudFlashIntensity,
            lightningOriginX = lightning.originXNorm,
            lightningOriginY = lightning.originYNorm,
            secondaryOriginX = lightning.secondaryOriginXNorm,
            secondaryOriginY = lightning.secondaryOriginYNorm,
            twilightRimIntensity = twilightState.cloudRimAlpha,
            twilightDuskBias = twilightState.duskBias,
        )
        res.fallingRainRenderer.draw(
            canvas = native,
            width = size.width,
            height = size.height,
            elapsedSec = elapsedSec,
            masterAlpha = masterAlpha,
            storminess = 1f,
            topLuminance = topLuminance,
            overallBrightness = overallWallpaperBrightness,
            lightningFlash = lightning.dropletFlashIntensity,
        )
        res.glassPaneRainFallback.drawOnNativeCanvas(
            canvas = native,
            width = size.width,
            height = size.height,
            elapsedSec = elapsedSec,
            alpha = masterAlpha,
            topLuminance = topLuminance,
            overallBrightness = overallWallpaperBrightness,
            storminess = 1f,
            lightningFlash = lightning.dropletFlashIntensity,
            lightningOriginX = lightning.originXNorm,
            lightningOriginY = lightning.originYNorm,
        )
    }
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

private inline fun drawWithCloudFeatherMask(
    nativeCanvas: android.graphics.Canvas,
    width: Float,
    height: Float,
    res: WeatherOverlayResources,
    drawContent: () -> Unit,
) {
    val maskBottom = (height * TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END).coerceAtLeast(1f)
    val saveCount = nativeCanvas.saveLayer(0f, 0f, width, maskBottom, null)
    try {
        drawContent()
        res.matrix.reset()
        res.matrix.setScale(1f, height)
        res.cloudFeatherMaskShader.setLocalMatrix(res.matrix)
        res.horizonMaskPaint.shader = res.cloudFeatherMaskShader
        nativeCanvas.drawRect(0f, 0f, width, maskBottom, res.horizonMaskPaint)
    } finally {
        nativeCanvas.restoreToCount(saveCount)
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
        cachedSunriseMinutes: Int? = null,
        cachedSunsetMinutes: Int? = null,
        twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    ): TimeOfDayWeights {
        val target = computeTimeOfDayWeights(
            nowMs = nowMs,
            isDay = isDay,
            sunriseTimeIso = sunriseTimeIso,
            sunsetTimeIso = sunsetTimeIso,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
            twilightOffsetMinutes = twilightOffsetMinutes,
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
    cachedSunriseMinutes: Int? = null,
    cachedSunsetMinutes: Int? = null,
    twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
): TimeOfDayWeights {
    val parsedSunrise = parseClockMinutesFromIso(sunriseTimeIso)?.roundToInt()
    val parsedSunset = parseClockMinutesFromIso(sunsetTimeIso)?.roundToInt()
    val hasExplicitSunTimes = parsedSunrise != null && parsedSunset != null && parsedSunset > parsedSunrise

    val (sunriseMins, sunsetMins) = when {
        hasExplicitSunTimes -> parsedSunrise to parsedSunset
        cachedSunriseMinutes != null && cachedSunsetMinutes != null && cachedSunsetMinutes > cachedSunriseMinutes ->
            cachedSunriseMinutes to cachedSunsetMinutes
        else -> TwilightScheduleResolver.DEFAULT_SUNRISE_MINUTES to TwilightScheduleResolver.DEFAULT_SUNSET_MINUTES
    }

    val currentMins = TwilightScheduleResolver.currentClockMinutes(nowMs)
    val twilight = TwilightScheduleResolver.computeWeights(
        currentMinutes = currentMins,
        sunriseMinutes = sunriseMins,
        sunsetMinutes = sunsetMins,
        offsetMinutes = twilightOffsetMinutes,
    )

    if (twilight.total <= 0.001f && !hasExplicitSunTimes && isDay != null) {
        return if (isDay) {
            TimeOfDayWeights(day = 1f, night = 0f, sunrise = 0f, sunset = 0f)
        } else {
            TimeOfDayWeights(day = 0f, night = 1f, sunrise = 0f, sunset = 0f)
        }
    }

    val sunriseF = sunriseMins.toFloat()
    val sunsetF = sunsetMins.toFloat()
    return when {
        currentMins < sunriseF -> TimeOfDayWeights(
            day = 0f,
            night = (1f - twilight.dawn).coerceIn(0f, 1f),
            sunrise = twilight.dawn,
            sunset = 0f,
        )
        currentMins < sunsetF -> TimeOfDayWeights(
            day = (1f - twilight.total).coerceIn(0f, 1f),
            night = 0f,
            sunrise = twilight.dawn,
            sunset = twilight.dusk,
        )
        else -> TimeOfDayWeights(
            day = 0f,
            night = (1f - twilight.dusk).coerceIn(0f, 1f),
            sunrise = 0f,
            sunset = twilight.dusk,
        )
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
private data class NightStarSpec(
    val xNorm: Float,
    val yNorm: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val twinklePeriodSec: Double,
    val phase: Double,
)

private class WeatherOverlayResources {
    val matrix = Matrix()

    val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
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

    val cloudFeatherMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xCCFFFFFF.toInt(),
            0x78FFFFFF,
            0x28FFFFFF,
            0x00FFFFFF,
        ),
        floatArrayOf(
            0f,
            TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_START,
            0.28f,
            0.34f,
            0.385f,
            TopLuminanceWeatherRules.CLOUD_FEATHER_FADE_END,
        ),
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

    // Shared backlit dawn/dusk base-sky horizon renderer.
    val twilightRenderer = TwilightAtmosphereRenderer()

    // Shared volumetric AGSL + fallback renderer for Cloudy and Overcast upper-sky overlays.
    val volumetricCloudRenderer = VolumetricCloudRenderer(cloudySeed = 1109, overcastSeed = 4407)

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

    // Fallback glass-pane rain / storm renderer, shared falling rain streaks, and in-cloud sheet lightning.
    val fallingRainRenderer = FallingRainLayerRenderer(seed = 7319)
    val glassPaneRainFallback = GlassPaneRainFallback()
    val stormLightningEngine = StormLightningEngine()
    val adaptiveNightDimmingPass = AdaptiveNightDimmingCanvasPass()

    val duskCloudTopShaders = arrayOf(
        TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFF333852.toInt()),
        TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFF282D45.toInt()),
        TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFF1F243A.toInt()),
    )

    val duskCloudUndersideShaders = arrayOf(
        TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFFCFA57E.toInt()),
        TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFFBF8D6C.toInt()),
        TopLuminanceWeatherRules.makeFeatheredWispRadial(0xFFAD7A5C.toInt()),
    )

    // CLEAR_NIGHT shaders
    val clearNightWashShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(0x8C050A1B.toInt(), 0x580A152E, 0x32060C1A),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )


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
            minAlpha = 0.11f,
            maxAlpha = 0.25f,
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
            minAlpha = 0.13f,
            maxAlpha = 0.29f,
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
            minAlpha = 0.12f,
            maxAlpha = 0.27f,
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
            minAlpha = 0.11f,
            maxAlpha = 0.25f,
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
            minAlpha = 0.10f,
            maxAlpha = 0.22f,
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
            minAlpha = 0.09f,
            maxAlpha = 0.20f,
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
            minAlpha = 0.08f,
            maxAlpha = 0.21f,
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
            centerYNorm = 0.20f,
            halfWidthNorm = 0.20f,
            halfLengthNorm = 0.54f,
            angleDeg = 26f,
            cycleSec = 14.5,
            phaseRad = 0.4,
            minAlpha = 0.12f,
            maxAlpha = 0.17f,
            swayAmpNorm = 0.022f,
            swayCycleSec = 17.5,
            angleBreathDeg = 1.5f,
            angleCycleSec = 16.0,
            anglePhaseRad = 1.1,
        ),
        LightShaftSpec(
            centerXNorm = 0.48f,
            centerYNorm = 0.24f,
            halfWidthNorm = 0.22f,
            halfLengthNorm = 0.56f,
            angleDeg = 24f,
            cycleSec = 17.2,
            phaseRad = 2.6,
            minAlpha = 0.095f,
            maxAlpha = 0.16f,
            swayAmpNorm = 0.020f,
            swayCycleSec = 19.5,
            angleBreathDeg = 1.4f,
            angleCycleSec = 18.2,
            anglePhaseRad = 3.5,
        ),
        LightShaftSpec(
            centerXNorm = 0.25f,
            centerYNorm = 0.19f,
            halfWidthNorm = 0.18f,
            halfLengthNorm = 0.50f,
            angleDeg = 22f,
            cycleSec = 19.6,
            phaseRad = 4.7,
            minAlpha = 0.09f,
            maxAlpha = 0.15f,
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

    // Organic twilight wisps for Dusk.
    val duskWispFormations: List<OrganicCloudSpec> =
        TopLuminanceWeatherRules.buildOrganicDuskWisps(seed = 4813)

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
                    speedX = dir * (0.01375 + depthFrac * 0.0175 + rng.nextDouble() * 0.00625),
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

}

private const val COLOR_MOTE_CORE = 0xFFFFF5D6.toInt()
private const val COLOR_MOON_MOTE_CORE = 0xFFDCE8FF.toInt()
