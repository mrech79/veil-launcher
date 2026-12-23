package com.example.wallpaper

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.SeasonalAtmospherePreset
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalWallpaperConfig
import com.example.model.SeasonalWeatherType
import com.example.model.TwilightScheduleResolver
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import com.example.ui.rememberIsForegroundInteractive
import com.example.ui.theme.LocalAdaptiveContrast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders an interactive or launcher-hosted wallpaper layer inside Compose surfaces
 * (used for Wallpaper & Style previews, and as the instant in-launcher backdrop when a Home
 * video/seasonal wallpaper is configured before the Android Live Wallpaper service is enabled).
 */
@Composable
fun WallpaperSpecCanvas(
    spec: WallpaperSlotSpec,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    maxDecodeDimensionPx: Int? = null,
    isLockScreen: Boolean = false,
    hubState: WallpaperHubState? = null,
    weatherState: WeatherState = WeatherState.Loading,
    enableAdaptiveNightDimming: Boolean = true,
    suppressInternalRainEffect: Boolean = false,
) {
    val context = LocalContext.current
    val contentScale = if (spec.fitMode == WallpaperFitMode.CONTAIN) {
        ContentScale.Fit
    } else {
        ContentScale.Crop
    }
    val activeBrightnessScore = if (enableAdaptiveNightDimming) {
        AdaptiveNightDimming.resolveActiveBrightnessScore(spec, hubState)
    } else {
        null
    }
    val (sunriseMinutes, sunsetMinutes) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
        weatherState = weatherState,
        cachedSunriseMinutes = hubState?.cachedSunriseMinutes,
        cachedSunsetMinutes = hubState?.cachedSunsetMinutes,
    )
    val twilightOffsetMinutes = hubState?.twilightOffsetMinutes
        ?: TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES

    when (spec.kind) {
        WallpaperKind.PHOTO -> {
            val isForegroundInteractive by rememberIsForegroundInteractive()
            val trimGeneration by WallpaperMediaManager.memoryTrimGeneration.collectAsState()
            var photoHandle by remember { mutableStateOf<ManagedWallpaperBitmap?>(null) }
            var photoImageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(
                spec.mediaPath,
                spec.fitMode,
                spec.updatedAtMs,
                maxDecodeDimensionPx,
                isForegroundInteractive,
                trimGeneration,
            ) {
                if (!isForegroundInteractive) {
                    val prev = photoHandle
                    photoHandle = null
                    photoImageBitmap = null
                    if (prev != null) {
                        // Drop reference immediately; wait two frames before recycling so any queued
                        // RenderThread frame finishes cleanly before native pixel memory is freed.
                        try {
                            withFrameNanos {}
                            withFrameNanos {}
                            WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = true)
                        } finally {
                            WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
                        }
                    }
                    return@LaunchedEffect
                }
                val path = spec.mediaPath
                var acquired: ManagedWallpaperBitmap? = null
                try {
                    acquired = if (path != null) {
                        withContext(Dispatchers.IO) {
                            WallpaperMediaManager.acquireDisplayWallpaperBitmap(
                                context = context,
                                path = path,
                                maxDimOverridePx = maxDecodeDimensionPx ?: 0,
                                fitMode = spec.fitMode,
                            )
                        }
                    } else {
                        null
                    }
                    val nextHandle = acquired
                    val prev = photoHandle
                    photoHandle = nextHandle
                    photoImageBitmap = nextHandle?.bitmap?.takeIf { !it.isRecycled }?.asImageBitmap()
                    acquired = null
                    if (nextHandle != null) {
                        WallpaperMediaManager.commitActiveWallpaperBitmap(nextHandle)
                    }
                    if (prev != null && prev.bitmap !== nextHandle?.bitmap) {
                        try {
                            withFrameNanos {}
                            withFrameNanos {}
                            WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = true)
                        } finally {
                            WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
                        }
                    } else if (prev != null && prev !== nextHandle) {
                        WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
                    }
                } finally {
                    acquired?.let { WallpaperMediaManager.releaseWallpaperBitmap(it, safeToRecycle = true) }
                }
            }
            DisposableEffect(Unit) {
                onDispose {
                    val prev = photoHandle
                    photoHandle = null
                    photoImageBitmap = null
                    if (prev != null) {
                        WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
                    }
                }
            }
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF05070C)),
            ) {
                val img = photoImageBitmap
                val bmp = photoHandle?.bitmap
                if (img != null && bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = img,
                        contentDescription = spec.displayName,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (enableAdaptiveNightDimming && activeBrightnessScore != null) {
                        AdaptiveNightDimmingOverlay(
                            brightnessScore = activeBrightnessScore,
                            sunriseMinutes = sunriseMinutes,
                            sunsetMinutes = sunsetMinutes,
                            isPlaying = isPlaying,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        WallpaperKind.VIDEO,
        WallpaperKind.SEASONAL_VIDEO -> {
            val seasonalCfg = spec.seasonalConfig
            if (spec.kind == WallpaperKind.SEASONAL_VIDEO && seasonalCfg != null) {
                SeasonalLiveCanvas(
                    config = seasonalCfg.copy(fitMode = spec.fitMode),
                    isPlaying = isPlaying,
                    maxDecodeDimensionPx = maxDecodeDimensionPx,
                    isLockScreen = isLockScreen,
                    brightnessScore = activeBrightnessScore,
                    sunriseMinutes = sunriseMinutes,
                    sunsetMinutes = sunsetMinutes,
                    twilightOffsetMinutes = twilightOffsetMinutes,
                    suppressInternalRainEffect = suppressInternalRainEffect,
                    modifier = modifier.fillMaxSize(),
                )
            } else {
                val videoFile = remember(spec.mediaPath, spec.updatedAtMs) {
                    spec.mediaPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                }
                var videoPlaybackFailed by remember(spec.mediaPath, spec.updatedAtMs) {
                    mutableStateOf(false)
                }

                if (videoFile != null && !videoPlaybackFailed) {
                    Box(modifier = modifier.fillMaxSize()) {
                        LoopingVideoSurface(
                            videoPath = videoFile.absolutePath,
                            fitMode = spec.fitMode,
                            isPlaying = isPlaying,
                            onPlaybackError = { videoPlaybackFailed = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (enableAdaptiveNightDimming && activeBrightnessScore != null) {
                            AdaptiveNightDimmingOverlay(
                                brightnessScore = activeBrightnessScore,
                                sunriseMinutes = sunriseMinutes,
                                sunsetMinutes = sunsetMinutes,
                                isPlaying = isPlaying,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                } else {
                    val seasonal = seasonalCfg ?: SeasonalWallpaperConfig(fitMode = spec.fitMode)
                    SeasonalLiveCanvas(
                        config = seasonal,
                        isPlaying = isPlaying,
                        maxDecodeDimensionPx = maxDecodeDimensionPx,
                        isLockScreen = isLockScreen,
                        brightnessScore = activeBrightnessScore,
                        sunriseMinutes = sunriseMinutes,
                        sunsetMinutes = sunsetMinutes,
                        twilightOffsetMinutes = twilightOffsetMinutes,
                        suppressInternalRainEffect = suppressInternalRainEffect,
                        modifier = modifier.fillMaxSize(),
                    )
                }
            }
        }

        WallpaperKind.DARK_GRADIENT -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A0F1C),
                                Color(0xFF0E1628),
                                Color(0xFF05070C),
                            ),
                        ),
                    ),
            )
        }

        else -> {
            Box(modifier = modifier)
        }
    }
}

/**
 * Smooth, cool midnight-navy color-grading / dimming pass rendered over brighter photos and
 * videos (`brightnessScore >= 0.35f`) during the Evening/Night window (2 hours before Sunset to
 * Sunrise), fading out smoothly at Sunrise.
 */
@Composable
fun AdaptiveNightDimmingOverlay(
    brightnessScore: Float?,
    sunriseMinutes: Int,
    sunsetMinutes: Int,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (brightnessScore == null || brightnessScore < AdaptiveNightDimming.BRIGHTNESS_THRESHOLD) {
        return
    }
    val isForegroundInteractive by rememberIsForegroundInteractive()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isPlaying, isForegroundInteractive, sunriseMinutes, sunsetMinutes) {
        if (!isForegroundInteractive) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        while (isPlaying && isForegroundInteractive) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val targetStrength = AdaptiveNightDimming.computeDimmingStrength(
        brightnessScore = brightnessScore,
        sunriseMinutes = sunriseMinutes,
        sunsetMinutes = sunsetMinutes,
        nowMs = nowMs,
    )
    val animatedStrength by animateFloatAsState(
        targetValue = targetStrength,
        animationSpec = tween(durationMillis = 800),
        label = "adaptive_night_dimming_strength",
    )
    if (animatedStrength <= 0.002f) return

    val colors = AdaptiveNightDimming.buildComposeGradientColors(animatedStrength)
    val stops = AdaptiveNightDimming.GRADIENT_STOPS
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    stops[0] to colors[0],
                    stops[1] to colors[1],
                    stops[2] to colors[2],
                    stops[3] to colors[3],
                ),
            ),
    )
}

/**
 * Computes and remembers a cached top-40% luminance (`0.0f..1.0f`) for the active [WallpaperSlotSpec]
 * off the main thread whenever the active wallpaper changes, keeping it separate from full-photo
 * brightness scoring. Automatically reflects active Adaptive Night Dimming when [hubState] is supplied.
 */
@Composable
fun rememberActiveTopLuminance(
    spec: WallpaperSlotSpec,
    fallbackTopLuminance: Float = TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE,
    hubState: WallpaperHubState? = null,
    weatherState: WeatherState = WeatherState.Loading,
): Float {
    val bgPhotoPath = spec.seasonalConfig?.backgroundPhotoPath
    val atmospherePreset = spec.seasonalConfig?.atmospherePreset
    var rawTopLuminance by remember(spec.kind, spec.mediaPath, bgPhotoPath, atmospherePreset, spec.updatedAtMs) {
        mutableFloatStateOf(
            when (spec.kind) {
                WallpaperKind.DARK_GRADIENT -> 0.06f
                WallpaperKind.SYSTEM -> fallbackTopLuminance.coerceIn(0f, 1f)
                else -> fallbackTopLuminance.coerceIn(0f, 1f)
            },
        )
    }

    LaunchedEffect(spec.kind, spec.mediaPath, bgPhotoPath, atmospherePreset, spec.updatedAtMs, fallbackTopLuminance) {
        val computed = when (spec.kind) {
            WallpaperKind.DARK_GRADIENT -> 0.06f
            WallpaperKind.SYSTEM -> fallbackTopLuminance.coerceIn(0f, 1f)
            WallpaperKind.PHOTO -> {
                val path = spec.mediaPath
                if (path != null) {
                    withContext(Dispatchers.IO) { WallpaperBrightnessScorer.scorePhotoTopLuminance(path) }
                } else {
                    fallbackTopLuminance.coerceIn(0f, 1f)
                }
            }
            WallpaperKind.VIDEO -> {
                val path = spec.mediaPath
                if (path != null) {
                    withContext(Dispatchers.IO) { WallpaperBrightnessScorer.scoreVideoTopLuminance(path) }
                } else {
                    fallbackTopLuminance.coerceIn(0f, 1f)
                }
            }
            WallpaperKind.SEASONAL_VIDEO -> {
                when {
                    bgPhotoPath != null ->
                        withContext(Dispatchers.IO) { WallpaperBrightnessScorer.scorePhotoTopLuminance(bgPhotoPath) }
                    spec.mediaPath != null ->
                        withContext(Dispatchers.IO) { WallpaperBrightnessScorer.scoreVideoTopLuminance(spec.mediaPath) }
                    else -> 0.10f
                }
            }
            else -> fallbackTopLuminance.coerceIn(0f, 1f)
        }
        rawTopLuminance = computed
    }

    val activeBrightnessScore = if (hubState != null) {
        AdaptiveNightDimming.resolveActiveBrightnessScore(spec, hubState)
    } else {
        null
    }
    if (activeBrightnessScore == null || activeBrightnessScore < AdaptiveNightDimming.BRIGHTNESS_THRESHOLD) {
        return rawTopLuminance
    }
    val (sunriseMinutes, sunsetMinutes) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
        weatherState = weatherState,
        cachedSunriseMinutes = hubState?.cachedSunriseMinutes,
        cachedSunsetMinutes = hubState?.cachedSunsetMinutes,
    )
    val nightStrength = AdaptiveNightDimming.computeDimmingStrength(
        brightnessScore = activeBrightnessScore,
        sunriseMinutes = sunriseMinutes,
        sunsetMinutes = sunsetMinutes,
    )
    return TopLuminanceWeatherRules.applyAdaptiveNightDimming(rawTopLuminance, nightStrength)
}

/**
 * Resolves overall wallpaper brightness (`0.0f..1.0f`) for lighting-adaptive effects such as the
 * AGSL glass-pane rain shader, incorporating active Adaptive Night Dimming when available.
 */
@Composable
fun rememberEffectiveWallpaperBrightness(
    spec: WallpaperSlotSpec,
    fallbackBrightness: Float,
    hubState: WallpaperHubState? = null,
    weatherState: WeatherState = WeatherState.Loading,
): Float {
    val activeBrightnessScore = if (hubState != null) {
        AdaptiveNightDimming.resolveActiveBrightnessScore(spec, hubState)
    } else {
        null
    }
    val baseBrightness = when (spec.kind) {
        WallpaperKind.DARK_GRADIENT -> 0.08f
        else -> (activeBrightnessScore ?: fallbackBrightness)
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f)
            ?: TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
    }
    if (activeBrightnessScore == null || activeBrightnessScore < AdaptiveNightDimming.BRIGHTNESS_THRESHOLD) {
        return baseBrightness
    }
    val (sunriseMinutes, sunsetMinutes) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
        weatherState = weatherState,
        cachedSunriseMinutes = hubState?.cachedSunriseMinutes,
        cachedSunsetMinutes = hubState?.cachedSunsetMinutes,
    )
    val nightStrength = AdaptiveNightDimming.computeDimmingStrength(
        brightnessScore = activeBrightnessScore,
        sunriseMinutes = sunriseMinutes,
        sunsetMinutes = sunsetMinutes,
    )
    return TopLuminanceWeatherRules.applyAdaptiveNightDimming(baseBrightness, nightStrength)
}

@Composable
fun SeasonalLiveCanvas(
    config: SeasonalWallpaperConfig,
    isPlaying: Boolean = true,
    maxDecodeDimensionPx: Int? = null,
    isLockScreen: Boolean = false,
    brightnessScore: Float? = null,
    sunriseMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNRISE_MINUTES,
    sunsetMinutes: Int = SeasonalDynamicWeatherMapper.DEFAULT_SUNSET_MINUTES,
    twilightOffsetMinutes: Int = TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES,
    suppressInternalRainEffect: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isForegroundInteractive by rememberIsForegroundInteractive()
    val trimGeneration by WallpaperMediaManager.memoryTrimGeneration.collectAsState()
    var bgHandle by remember { mutableStateOf<ManagedWallpaperBitmap?>(null) }
    var bgTopLuminance by remember(config.backgroundPhotoPath, config.fitMode, maxDecodeDimensionPx) {
        mutableStateOf<Float?>(null)
    }
    LaunchedEffect(
        config.backgroundPhotoPath,
        config.fitMode,
        maxDecodeDimensionPx,
        isForegroundInteractive,
        trimGeneration,
    ) {
        if (!isForegroundInteractive) {
            val prev = bgHandle
            bgHandle = null
            if (prev != null) {
                try {
                    withFrameNanos {}
                    withFrameNanos {}
                    WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = true)
                } finally {
                    WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
                }
            }
            return@LaunchedEffect
        }
        var acquired: ManagedWallpaperBitmap? = null
        try {
            val (decodedHandle, topLuma) = withContext(Dispatchers.IO) {
                val path = config.backgroundPhotoPath ?: return@withContext null to null
                val handle = WallpaperMediaManager.acquireDisplayWallpaperBitmap(
                    context = context,
                    path = path,
                    maxDimOverridePx = maxDecodeDimensionPx ?: 0,
                    fitMode = config.fitMode,
                )
                val luma = handle?.bitmap?.takeIf { !it.isRecycled }?.let {
                    WallpaperBrightnessScorer.computeTopRegionLuminance(it)
                }
                handle to luma
            }
            acquired = decodedHandle
            val nextHandle = acquired
            val prev = bgHandle
            bgHandle = nextHandle
            bgTopLuminance = topLuma
            acquired = null
            if (nextHandle != null) {
                WallpaperMediaManager.commitActiveWallpaperBitmap(nextHandle)
            }
            if (prev != null && prev.bitmap !== nextHandle?.bitmap) {
                try {
                    withFrameNanos {}
                    withFrameNanos {}
                    WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = true)
                } finally {
                    WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
                }
            } else if (prev != null && prev !== nextHandle) {
                WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
            }
        } finally {
            acquired?.let { WallpaperMediaManager.releaseWallpaperBitmap(it, safeToRecycle = true) }
        }
    }

    val engine = remember { SeasonalWallpaperEngine() }
    DisposableEffect(engine) {
        onDispose {
            val prev = bgHandle
            bgHandle = null
            if (prev != null) {
                WallpaperMediaManager.releaseWallpaperBitmap(prev, safeToRecycle = false)
            }
            engine.release()
        }
    }
    var frameTickNanos by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableStateOf(0f) }
    var lastFrameNanos by remember { mutableLongStateOf(0L) }
    var lastFrameDtSec by remember { mutableFloatStateOf(0f) }
    var lastAppliedTickNanos by remember { mutableLongStateOf(0L) }

    val isStormEffect = config.atmospherePreset == SeasonalAtmospherePreset.THUNDERSTORM
    val isRainEffect = isStormEffect ||
        config.atmospherePreset == SeasonalAtmospherePreset.RAIN ||
        config.slot1.type == SeasonalWeatherType.RAIN ||
        config.slot2.type == SeasonalWeatherType.RAIN
    val useComposeAgslRain = isRainEffect && !suppressInternalRainEffect && GlassPaneRainShader.isSupported()
    val adaptiveContrast = LocalAdaptiveContrast.current
    val stormNightAttenuation = StormLightningRules.computeNightAttenuation(adaptiveContrast)
    val nightStrength = if (brightnessScore != null && brightnessScore >= AdaptiveNightDimming.BRIGHTNESS_THRESHOLD) {
        AdaptiveNightDimming.computeDimmingStrength(
            brightnessScore = brightnessScore,
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
        )
    } else {
        0f
    }
    val effectiveTopLuminance = TopLuminanceWeatherRules.applyAdaptiveNightDimming(
        rawTopLuminance = bgTopLuminance ?: 0.14f,
        adaptiveNightStrength = nightStrength,
    )
    val effectiveOverallBrightness = TopLuminanceWeatherRules.applyAdaptiveNightDimming(
        rawTopLuminance = brightnessScore ?: bgTopLuminance ?: 0.14f,
        adaptiveNightStrength = nightStrength,
    )

    val weatherClock = rememberGlassPaneWeatherClock(
        isPlaying = isPlaying && isForegroundInteractive && useComposeAgslRain,
        stormIntensity = if (useComposeAgslRain && isStormEffect) 1f else 0f,
        topLuminance = effectiveTopLuminance,
        nightAttenuation = stormNightAttenuation,
    )

    LaunchedEffect(lifecycleOwner, isPlaying, isForegroundInteractive) {
        lastFrameNanos = 0L
        lastFrameDtSec = 0f
        if (!isPlaying || !isForegroundInteractive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            lastFrameNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    val dt = if (lastFrameNanos == 0L) {
                        0f
                    } else {
                        ((nanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    }
                    lastFrameNanos = nanos
                    lastFrameDtSec = dt
                    elapsedSec += dt
                    frameTickNanos = nanos
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .glassPaneRainEffect(
                clockState = weatherClock,
                intensity = if (useComposeAgslRain) 1f else 0f,
                topLuminance = effectiveTopLuminance,
                overallBrightness = effectiveOverallBrightness,
                storminess = if (isStormEffect) 1f else 0f,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width.toInt().coerceAtLeast(1)
            val h = size.height.toInt().coerceAtLeast(1)
            engine.configureAdaptiveNightDimming(
                enabled = brightnessScore != null,
                brightnessScore = brightnessScore,
                sunriseMinutes = sunriseMinutes,
                sunsetMinutes = sunsetMinutes,
                twilightOffsetMinutes = twilightOffsetMinutes,
            )
            engine.configureAdaptiveNightContrast(
                isLowBrightness = adaptiveContrast.isLowBrightness,
                isDimOrBedtime = adaptiveContrast.isDimOrBedtime,
                brightnessFraction = adaptiveContrast.brightnessFraction,
                adaptiveNightContrastEnabled = adaptiveContrast.adaptiveNightContrastEnabled,
            )
            engine.configureTopLuminance(bgTopLuminance)
            engine.configureExternalRainShaderActive(suppressInternalRainEffect || useComposeAgslRain)
            engine.configure(config, w, h, isLockScreen = isLockScreen)
            val dt = if (frameTickNanos != 0L && frameTickNanos != lastAppliedTickNanos) {
                lastAppliedTickNanos = frameTickNanos
                lastFrameDtSec
            } else {
                0f
            }
            drawIntoCanvas { canvas ->
                val activeBg = bgHandle?.bitmap?.takeIf { !it.isRecycled }
                engine.renderFrame(
                    canvas = canvas.nativeCanvas,
                    backgroundBitmap = activeBg,
                    dtSec = dt,
                    elapsedSec = elapsedSec,
                )
            }
        }
        if (useComposeAgslRain) {
            RainStormBehindGlassCanvas(
                clockState = weatherClock,
                rainIntensity = 1f,
                stormIntensity = if (isStormEffect) 1f else 0f,
                topLuminance = effectiveTopLuminance,
                overallBrightness = effectiveOverallBrightness,
                sunriseMinutes = sunriseMinutes,
                sunsetMinutes = sunsetMinutes,
                twilightOffsetMinutes = twilightOffsetMinutes,
                isLockScreen = isLockScreen,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun LoopingVideoSurface(
    videoPath: String,
    fitMode: String,
    isPlaying: Boolean,
    onPlaybackError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mediaPlayer by remember(videoPath) { mutableStateOf<MediaPlayer?>(null) }
    var videoWidth by remember(videoPath) { mutableStateOf(0) }
    var videoHeight by remember(videoPath) { mutableStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)

    fun applyTransform(tv: TextureView) {
        val vw = videoWidth
        val vh = videoHeight
        val viewW = tv.width
        val viewH = tv.height
        if (vw <= 0 || vh <= 0 || viewW <= 0 || viewH <= 0) return

        val viewRatio = viewW.toFloat() / viewH.toFloat()
        val videoRatio = vw.toFloat() / vh.toFloat()
        val scaleX: Float
        val scaleY: Float

        if (fitMode == WallpaperFitMode.COVER) {
            if (videoRatio > viewRatio) {
                scaleX = videoRatio / viewRatio
                scaleY = 1f
            } else {
                scaleX = 1f
                scaleY = viewRatio / videoRatio
            }
        } else {
            if (videoRatio > viewRatio) {
                scaleX = 1f
                scaleY = viewRatio / videoRatio
            } else {
                scaleX = videoRatio / viewRatio
                scaleY = 1f
            }
        }

        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, viewW * 0.5f, viewH * 0.5f)
        tv.setTransform(matrix)
    }

    LaunchedEffect(fitMode, videoWidth, videoHeight, textureViewRef) {
        textureViewRef?.let(::applyTransform)
    }

    val isForegroundInteractive by rememberIsForegroundInteractive()
    val effectiveIsPlaying = isPlaying && isForegroundInteractive
    val latestEffectiveIsPlaying by rememberUpdatedState(effectiveIsPlaying)
    var videoSurface by remember(videoPath) { mutableStateOf<Surface?>(null) }

    LaunchedEffect(effectiveIsPlaying, mediaPlayer) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        runCatching {
            if (effectiveIsPlaying && !mp.isPlaying) {
                mp.start()
            } else if (!effectiveIsPlaying && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    DisposableEffect(videoPath) {
        onDispose {
            mediaPlayer?.let { mp ->
                runCatching { if (mp.isPlaying) mp.stop() }
                runCatching { mp.reset() }
                runCatching { mp.release() }
            }
            mediaPlayer = null
            videoSurface?.let { s -> runCatching { s.release() } }
            videoSurface = null
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                textureViewRef = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        videoSurface?.let { old -> runCatching { old.release() } }
                        val surface = Surface(surfaceTexture)
                        videoSurface = surface
                        runCatching {
                            val mp = MediaPlayer()
                            mp.setSurface(surface)
                            mp.setDataSource(videoPath)
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            mp.setOnVideoSizeChangedListener { _, w, h ->
                                videoWidth = w
                                videoHeight = h
                                applyTransform(this@apply)
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                onPlaybackError()
                                true
                            }
                            mp.prepareAsync()
                            mp.setOnPreparedListener { prepared ->
                                videoWidth = prepared.videoWidth
                                videoHeight = prepared.videoHeight
                                applyTransform(this@apply)
                                if (latestEffectiveIsPlaying) {
                                    runCatching { prepared.start() }
                                } else {
                                    runCatching { prepared.seekTo(1) }
                                }
                            }
                            mediaPlayer = mp
                        }.onFailure {
                            runCatching { surface.release() }
                            if (videoSurface === surface) videoSurface = null
                            onPlaybackError()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        applyTransform(this@apply)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        mediaPlayer?.let { mp ->
                            runCatching { if (mp.isPlaying) mp.stop() }
                            runCatching { mp.reset() }
                            runCatching { mp.release() }
                        }
                        mediaPlayer = null
                        videoSurface?.let { s -> runCatching { s.release() } }
                        videoSurface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier.background(Color(0xFF05070C)),
    )
}
