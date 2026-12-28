package com.example.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.text.TextOutput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.TwilightScheduleResolver
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import com.example.model.isRemovedBundledWallpaperUri
import com.example.service.VeilWallpaperService
import com.example.ui.ScreenInteractiveMonitor
import com.example.ui.rememberIsForegroundInteractive
import com.example.ui.theme.LocalVeilTheme
import java.io.File
import java.util.ArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VIDEO_LOG_TAG = "VeilVideoPreview"
private const val MAX_VIDEO_RETRY_ATTEMPTS = 5
private const val BASE_VIDEO_RETRY_DELAY_MS = 350L
private const val MAX_VIDEO_RETRY_DELAY_MS = 1_500L
private const val WALLPAPER_MIN_BUFFER_MS = 1_500
private const val WALLPAPER_MAX_BUFFER_MS = 3_000
private const val WALLPAPER_BUFFER_FOR_PLAYBACK_MS = 500
private const val WALLPAPER_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 1_000
internal const val IDLE_DECODER_RELEASE_DELAY_MS = 12_000L
private const val VIDEO_FADE_IN_DURATION_MS = 220
private const val VIDEO_FALLBACK_THUMB_MAX_DIM_PX = 480

/**
 * Renders an interactive or launcher-hosted wallpaper layer inside Compose surfaces
 * (used for Wallpaper & Style previews, and as the instant in-launcher backdrop when a Home
 * video wallpaper is configured before the Android Live Wallpaper service is enabled).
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
    useStaticVideoPreview: Boolean = false,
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
    val (sunriseMinutes, sunsetMinutes) = TwilightScheduleResolver.resolveSunMinutes(
        weatherState = weatherState,
        cachedSunriseMinutes = hubState?.cachedSunriseMinutes,
        cachedSunsetMinutes = hubState?.cachedSunsetMinutes,
    )
    val twilightOffsetMinutes = hubState?.twilightOffsetMinutes
        ?: TwilightScheduleResolver.DEFAULT_OFFSET_MINUTES

    when (spec.kind) {
        WallpaperKind.PHOTO -> {
            val isForegroundInteractive by rememberIsForegroundInteractive()
            val trimGeneration by WallpaperMediaManager.memoryTrimGeneration.collectAsStateWithLifecycle()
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
                val path = spec.mediaPath?.takeUnless { it.isBlank() || isRemovedBundledWallpaperUri(it) }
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
            Box(modifier = modifier.fillMaxSize()) {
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
                } else {
                    ThemeMatchedDarkBackdrop(modifier = Modifier.fillMaxSize())
                }
            }
        }

        WallpaperKind.VIDEO -> {
            val videoFile = remember(spec.mediaPath) {
                WallpaperMediaManager.resolveValidVideoFile(spec.mediaPath)
            }
            var videoPlaybackFailed by remember(spec.mediaPath) {
                mutableStateOf(false)
            }

            if (videoFile != null && !videoPlaybackFailed) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(Color(0xFF05070C)),
                ) {
                    if (useStaticVideoPreview) {
                        val isForegroundInteractive by rememberIsForegroundInteractive()
                        val trimGeneration by WallpaperMediaManager.memoryTrimGeneration.collectAsStateWithLifecycle()
                        var previewFrame by remember(videoFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
                        var previewImageBitmap by remember(videoFile.absolutePath) { mutableStateOf<ImageBitmap?>(null) }
                        LaunchedEffect(
                            videoFile.absolutePath,
                            maxDecodeDimensionPx,
                            isForegroundInteractive,
                            isPlaying,
                            trimGeneration,
                        ) {
                            if (!isForegroundInteractive) {
                                val prev = previewFrame
                                previewFrame = null
                                previewImageBitmap = null
                                if (prev != null && !prev.isRecycled) {
                                    withFrameNanos {}
                                    withFrameNanos {}
                                    prev.recycle()
                                }
                                return@LaunchedEffect
                            }
                            if (!isPlaying && previewFrame == null) {
                                return@LaunchedEffect
                            }
                            val decoded = withContext(Dispatchers.IO) {
                                WallpaperMediaManager.decodeVideoThumbnail(
                                    path = videoFile.absolutePath,
                                    maxDimPx = (maxDecodeDimensionPx ?: 512).coerceIn(128, 1080),
                                )
                            }
                            val prev = previewFrame
                            previewFrame = decoded
                            previewImageBitmap = decoded?.takeIf { !it.isRecycled }?.asImageBitmap()
                            if (prev != null && prev !== decoded && !prev.isRecycled) {
                                withFrameNanos {}
                                withFrameNanos {}
                                prev.recycle()
                            }
                        }
                        DisposableEffect(videoFile.absolutePath) {
                            onDispose {
                                previewFrame = null
                                previewImageBitmap = null
                            }
                        }
                        val img = previewImageBitmap
                        val bmp = previewFrame
                        if (img != null && bmp != null && !bmp.isRecycled) {
                            Image(
                                bitmap = img,
                                contentDescription = spec.displayName,
                                contentScale = contentScale,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        key(videoFile.absolutePath) {
                            LoopingVideoSurface(
                                videoPath = videoFile.absolutePath,
                                fitMode = spec.fitMode,
                                isPlaying = isPlaying,
                                onPlaybackError = { videoPlaybackFailed = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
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
                ThemeMatchedDarkBackdrop(modifier = modifier)
            }
        }

        WallpaperKind.DARK_GRADIENT -> {
            ThemeMatchedDarkBackdrop(modifier = modifier)
        }

        else -> {
            Box(modifier = modifier)
        }
    }
}

@Composable
private fun ThemeMatchedDarkBackdrop(modifier: Modifier = Modifier) {
    val themeBase = Color(LocalVeilTheme.current.surfaceBaseArgb.toInt()).copy(alpha = 1f)
    val topColor = lerp(Color(0xFF0A0F1C), themeBase, 0.18f)
    val midColor = lerp(Color(0xFF0E1628), themeBase, 0.12f)
    val bottomColor = lerp(Color(0xFF04060B), themeBase, 0.06f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(topColor, midColor, bottomColor),
                ),
            ),
    )
}

/**
 * Smooth, cool midnight-navy color-grading / dimming pass rendered over brighter photos and
 * videos (`brightnessScore >= 0.35f`) during the Evening/Night window (2 hours before Sunset to
 * Sunrise), fading out smoothly at Sunrise.
 */
@Composable
fun rememberAdaptiveNightDimmingStrength(
    brightnessScore: Float?,
    sunriseMinutes: Int,
    sunsetMinutes: Int,
    isPlaying: Boolean = true,
): Float {
    val eligible = brightnessScore != null && brightnessScore >= AdaptiveNightDimming.BRIGHTNESS_THRESHOLD
    val isForegroundInteractive by rememberIsForegroundInteractive()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(eligible, isPlaying, isForegroundInteractive, sunriseMinutes, sunsetMinutes) {
        if (!eligible || !isForegroundInteractive) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        while (isPlaying && isForegroundInteractive) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val targetStrength = if (eligible) {
        AdaptiveNightDimming.computeDimmingStrength(
            brightnessScore = brightnessScore,
            sunriseMinutes = sunriseMinutes,
            sunsetMinutes = sunsetMinutes,
            nowMs = nowMs,
        )
    } else {
        0f
    }
    val animatedStrength by animateFloatAsState(
        targetValue = targetStrength,
        animationSpec = tween(durationMillis = 800),
        label = "adaptive_night_dimming_strength",
    )
    return animatedStrength
}

@Composable
fun AdaptiveNightDimmingOverlay(
    brightnessScore: Float?,
    sunriseMinutes: Int,
    sunsetMinutes: Int,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val animatedStrength = rememberAdaptiveNightDimmingStrength(
        brightnessScore = brightnessScore,
        sunriseMinutes = sunriseMinutes,
        sunsetMinutes = sunsetMinutes,
        isPlaying = isPlaying,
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
    val resolvedVideoPath = remember(
        spec.kind,
        spec.mediaPath,
        spec.tracksHubSource,
        hubState?.activeVideoPath,
        hubState?.videoPoolPaths,
    ) {
        if (spec.kind == WallpaperKind.VIDEO) {
            WallpaperMediaManager.resolveValidVideoPath(
                hubState = hubState ?: WallpaperHubState(),
                preferredPath = spec.mediaPath,
                allowPoolFallback = spec.tracksHubSource,
            )
        } else {
            null
        }
    }
    val safeFallback = if (fallbackTopLuminance.isFinite()) {
        fallbackTopLuminance.coerceIn(0f, 1f)
    } else {
        TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
    }
    val initialTopLuminance = remember(
        spec.kind,
        spec.mediaPath,
        spec.skyLuminance,
        resolvedVideoPath,
        safeFallback,
    ) {
        when (spec.kind) {
            WallpaperKind.DARK_GRADIENT -> TopLuminanceWeatherRules.DARK_GRADIENT_SKY_LUMINANCE
            WallpaperKind.SYSTEM -> safeFallback
            WallpaperKind.VIDEO -> {
                val normalizedSpecPath = TopLuminanceWeatherRules.normalizeLocalPath(spec.mediaPath)
                if (resolvedVideoPath == null || resolvedVideoPath == normalizedSpecPath) {
                    spec.skyLuminance?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: safeFallback
                } else {
                    safeFallback
                }
            }
            else -> spec.skyLuminance?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: safeFallback
        }
    }
    var rawTopLuminance by remember(
        spec.kind,
        spec.mediaPath,
        spec.updatedAtMs,
        spec.skyLuminance,
        resolvedVideoPath,
    ) {
        mutableFloatStateOf(initialTopLuminance)
    }

    LaunchedEffect(
        spec.kind,
        spec.mediaPath,
        spec.updatedAtMs,
        spec.skyLuminance,
        spec.tracksHubSource,
        resolvedVideoPath,
        safeFallback,
    ) {
        rawTopLuminance = TopLuminanceWeatherRules.sampleAndCacheSkyLuminance(
            spec = spec,
            hubState = hubState,
            fallbackTopLuminance = safeFallback,
        )
    }

    val activeBrightnessScore = if (hubState != null) {
        AdaptiveNightDimming.resolveActiveBrightnessScore(spec, hubState)
    } else {
        null
    }
    if (activeBrightnessScore == null || activeBrightnessScore < AdaptiveNightDimming.BRIGHTNESS_THRESHOLD) {
        return rawTopLuminance
    }
    val (sunriseMinutes, sunsetMinutes) = TwilightScheduleResolver.resolveSunMinutes(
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
    val (sunriseMinutes, sunsetMinutes) = TwilightScheduleResolver.resolveSunMinutes(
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

@OptIn(UnstableApi::class)
internal fun resolveWallpaperVideoScalingMode(fitMode: String): Int =
    if (fitMode == WallpaperFitMode.CONTAIN) {
        C.VIDEO_SCALING_MODE_SCALE_TO_FIT
    } else {
        C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
    }

/**
 * Builds a strictly silent Media3 [ExoPlayer] for live video wallpapers.
 *
 * Audio is eliminated at every layer so Android never instantiates an AudioTrack,
 * binds AudioFlinger, requests audio focus, or holds an `AudioMix` partial wakelock:
 * - No audio renderer or audio sink is constructed by the [DefaultRenderersFactory].
 * - `C.TRACK_TYPE_AUDIO` is disabled in [ExoPlayer.getTrackSelectionParameters].
 * - Audio focus handling is disabled (`handleAudioFocus = false`).
 * - ExoPlayer wake locks are disabled (`C.WAKE_MODE_NONE`).
 */
@OptIn(UnstableApi::class)
internal fun buildSilentWallpaperExoPlayer(
    context: Context,
    fitMode: String,
    looper: Looper = Looper.getMainLooper(),
): ExoPlayer {
    val appContext = context.applicationContext
    val videoOnlyRenderersFactory = object : DefaultRenderersFactory(appContext) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink? = null

        override fun buildAudioRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            audioSink: AudioSink,
            eventHandler: Handler,
            eventListener: AudioRendererEventListener,
            out: ArrayList<Renderer>,
        ) = Unit

        override fun buildTextRenderers(
            context: Context,
            output: TextOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>,
        ) = Unit

        override fun buildMetadataRenderers(
            context: Context,
            output: MetadataOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>,
        ) = Unit

        override fun buildCameraMotionRenderers(
            context: Context,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>,
        ) = Unit
    }

    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            WALLPAPER_MIN_BUFFER_MS,
            WALLPAPER_MAX_BUFFER_MS,
            WALLPAPER_BUFFER_FOR_PLAYBACK_MS,
            WALLPAPER_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
        )
        .setBackBuffer(/* backBufferDurationMs = */ 0, /* retainBackBufferFromKeyframe = */ false)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

    return ExoPlayer.Builder(appContext, videoOnlyRenderersFactory)
        .setLooper(looper)
        .setLoadControl(loadControl)
        .setWakeMode(C.WAKE_MODE_NONE)
        .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
        .build()
        .apply {
            trackSelectionParameters = trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            repeatMode = Player.REPEAT_MODE_ONE
            videoScalingMode = resolveWallpaperVideoScalingMode(fitMode)
            playWhenReady = false
        }
}

@OptIn(UnstableApi::class)
private class VideoPreviewController(
    context: Context,
    private val videoPath: String,
    private var fitMode: String,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var idleReleaseJob: Job? = null
    private var exoPlayer: ExoPlayer? = null
    private var videoSurface: Surface? = null
    var textureView: TextureView? = null
    private var isDisposed = false
    private var generation = 0
    private var retryCount = 0
    private var retryRunnable: Runnable? = null
    private var claimedServiceOcclusion = false

    var onVideoSizeChanged: ((Int, Int) -> Unit)? = null
    var onFatalError: (() -> Unit)? = null
    var onFirstFrameRendered: (() -> Unit)? = null
    var onPlayerReleased: (() -> Unit)? = null
    var shouldPlayProvider: () -> Boolean = { false }
    var canPrepareProvider: () -> Boolean = { false }

    fun updateFitMode(nextFitMode: String) {
        fitMode = nextFitMode
        runOnMain {
            exoPlayer?.videoScalingMode = resolveWallpaperVideoScalingMode(nextFitMode)
        }
    }

    fun onSurfaceAvailable(surfaceTexture: SurfaceTexture) {
        if (isDisposed) return
        cancelRetry()
        releasePlayerOnly()
        releaseSurfaceOnly()
        videoSurface = Surface(surfaceTexture)
        retryCount = 0
        if (canPrepareProvider()) {
            preparePlayer()
        }
    }

    fun onSurfaceDestroyed() {
        cancelIdleRelease()
        cancelRetry()
        setServiceOcclusion(false)
        releasePlayerOnly()
        releaseSurfaceOnly()
    }

    fun pauseAndScheduleIdleRelease() {
        if (isDisposed) return
        cancelRetry()
        setServiceOcclusion(false)
        runOnMain {
            val player = exoPlayer ?: return@runOnMain
            runCatching {
                player.playWhenReady = false
                player.pause()
            }
        }
        scheduleIdleRelease()
    }

    fun releaseNowForHiddenState() {
        cancelIdleRelease()
        cancelRetry()
        setServiceOcclusion(false)
        releasePlayerOnly()
    }

    fun releaseIfIdleForTrimMemory() {
        if (isDisposed) return
        if (!shouldPlayProvider()) {
            releaseNowForHiddenState()
        }
    }

    fun prepareIfReleased() {
        if (isDisposed) return
        cancelIdleRelease()
        if (exoPlayer == null && videoSurface?.isValid == true && canPrepareProvider()) {
            runOnMain {
                if (!isDisposed && exoPlayer == null && canPrepareProvider()) {
                    preparePlayer()
                }
            }
        }
    }

    fun syncPlayback(shouldPlay: Boolean) {
        if (isDisposed) return
        if (!shouldPlay) {
            pauseAndScheduleIdleRelease()
            return
        }
        cancelIdleRelease()
        val surface = videoSurface?.takeIf { it.isValid } ?: return
        runOnMain {
            if (isDisposed || !shouldPlayProvider()) {
                pauseAndScheduleIdleRelease()
                return@runOnMain
            }
            val player = exoPlayer
            if (player == null) {
                preparePlayer()
                return@runOnMain
            }
            setServiceOcclusion(true)
            runCatching {
                player.videoScalingMode = resolveWallpaperVideoScalingMode(fitMode)
                player.setVideoSurface(surface)
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                player.playWhenReady = true
                player.play()
            }.onFailure { throwable ->
                Log.e(VIDEO_LOG_TAG, "LoopingVideoSurface syncPlayback failed for path=$videoPath", throwable)
                setServiceOcclusion(false)
                releasePlayerOnly()
                scheduleRetry()
            }
        }
    }

    fun dispose() {
        isDisposed = true
        cancelIdleRelease()
        controllerScope.cancel()
        cancelRetry()
        setServiceOcclusion(false)
        mainHandler.removeCallbacksAndMessages(null)
        textureView?.surfaceTextureListener = null
        textureView = null
        releasePlayerOnly()
        releaseSurfaceOnly()
        onVideoSizeChanged = null
        onFatalError = null
        onFirstFrameRendered = null
        onPlayerReleased = null
    }

    private fun scheduleIdleRelease() {
        if (isDisposed || idleReleaseJob?.isActive == true || exoPlayer == null) return
        idleReleaseJob = controllerScope.launch {
            delay(IDLE_DECODER_RELEASE_DELAY_MS)
            idleReleaseJob = null
            if (!isDisposed && !shouldPlayProvider()) {
                setServiceOcclusion(false)
                releasePlayerOnly()
            }
        }
    }

    private fun cancelIdleRelease() {
        idleReleaseJob?.cancel()
        idleReleaseJob = null
    }

    private fun setServiceOcclusion(active: Boolean) {
        if (claimedServiceOcclusion == active) return
        claimedServiceOcclusion = active
        VeilWallpaperService.setComposeVideoActive(active)
    }

    private fun preparePlayer() {
        if (isDisposed || !canPrepareProvider()) return
        val surface = videoSurface?.takeIf { it.isValid } ?: return
        val file = File(videoPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            Log.e(VIDEO_LOG_TAG, "LoopingVideoSurface missing/empty video file: path=$videoPath")
            onFatalError?.invoke()
            return
        }

        cancelRetry()
        releasePlayerOnly()
        val token = ++generation
        val player = runCatching {
            buildSilentWallpaperExoPlayer(
                context = appContext,
                fitMode = fitMode,
                looper = Looper.getMainLooper(),
            )
        }.getOrElse { throwable ->
            Log.e(VIDEO_LOG_TAG, "LoopingVideoSurface failed to build ExoPlayer: path=$videoPath", throwable)
            scheduleRetry()
            return
        }
        exoPlayer = player

        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (token == generation && !isDisposed && videoSize.width > 0 && videoSize.height > 0) {
                    onVideoSizeChanged?.invoke(videoSize.width, videoSize.height)
                }
            }

            override fun onRenderedFirstFrame() {
                if (token == generation && !isDisposed) {
                    retryCount = 0
                    onFirstFrameRendered?.invoke()
                    Log.i(
                        WallpaperMediaManager.VIDEO_DIAG_TAG,
                        "LoopingVideoSurface firstFrame: file=${file.name} durMs=${player.duration}",
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (token != generation || isDisposed) return
                Log.e(
                    VIDEO_LOG_TAG,
                    "LoopingVideoSurface ExoPlayer error: code=${error.errorCodeName} path=$videoPath retry=${retryCount + 1}/$MAX_VIDEO_RETRY_ATTEMPTS",
                    error,
                )
                setServiceOcclusion(false)
                releasePlayerOnly()
                if (shouldPlayProvider()) {
                    scheduleRetry()
                }
            }
        })

        runCatching {
            player.setVideoSurface(surface)
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            val playNow = shouldPlayProvider()
            setServiceOcclusion(playNow)
            player.playWhenReady = playNow
            player.prepare()
            if (playNow) {
                player.play()
            } else {
                player.pause()
                scheduleIdleRelease()
            }
        }.onFailure { throwable ->
            Log.e(
                VIDEO_LOG_TAG,
                "LoopingVideoSurface prepare failed: path=$videoPath retry=${retryCount + 1}/$MAX_VIDEO_RETRY_ATTEMPTS",
                throwable,
            )
            setServiceOcclusion(false)
            releasePlayerOnly()
            scheduleRetry()
        }
    }

    private fun scheduleRetry() {
        if (isDisposed || videoSurface?.isValid != true || !shouldPlayProvider()) return
        cancelRetry()
        retryCount += 1
        if (retryCount > MAX_VIDEO_RETRY_ATTEMPTS) {
            Log.e(VIDEO_LOG_TAG, "LoopingVideoSurface exhausted retries for path=$videoPath")
            onFatalError?.invoke()
            return
        }
        val delayMs = (BASE_VIDEO_RETRY_DELAY_MS * retryCount).coerceAtMost(MAX_VIDEO_RETRY_DELAY_MS)
        val runnable = Runnable {
            retryRunnable = null
            if (!isDisposed && videoSurface?.isValid == true && exoPlayer == null && shouldPlayProvider()) {
                preparePlayer()
            }
        }
        retryRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelRetry() {
        retryRunnable?.let { mainHandler.removeCallbacks(it) }
        retryRunnable = null
    }

    private fun releasePlayerOnly() {
        generation += 1
        val player = exoPlayer
        exoPlayer = null
        if (player == null) return
        onPlayerReleased?.invoke()
        runOnMain {
            runCatching { player.playWhenReady = false }
            runCatching { player.pause() }
            runCatching { player.clearVideoSurface() }
            runCatching { player.stop() }
            runCatching { player.clearMediaItems() }
            runCatching { player.release() }
        }
    }

    private fun releaseSurfaceOnly() {
        val s = videoSurface ?: return
        videoSurface = null
        runCatching { s.release() }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(videoPath) { VideoPreviewController(context, videoPath, fitMode) }
    var videoWidth by remember(videoPath) { mutableIntStateOf(0) }
    var videoHeight by remember(videoPath) { mutableIntStateOf(0) }
    var hasRenderedFirstFrame by remember(videoPath) { mutableStateOf(false) }
    var fallbackThumbBitmap by remember(videoPath) { mutableStateOf<ImageBitmap?>(null) }
    val latestFitMode by rememberUpdatedState(fitMode)
    val latestOnPlaybackError by rememberUpdatedState(onPlaybackError)
    val idleVideoTrimGeneration by WallpaperMediaManager.idleVideoReleaseGeneration.collectAsStateWithLifecycle()

    remember(context) {
        ScreenInteractiveMonitor.ensureInitialized(context)
        true
    }
    var isLifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    val isScreenInteractive by ScreenInteractiveMonitor.isInteractive.collectAsStateWithLifecycle()
    val canPrepare = isPlaying && isLifecycleStarted && isScreenInteractive
    val effectiveIsPlaying = isPlaying && isLifecycleResumed && isScreenInteractive
    val latestCanPrepare by rememberUpdatedState(canPrepare)
    val latestEffectiveIsPlaying by rememberUpdatedState(effectiveIsPlaying)

    val videoAlpha by animateFloatAsState(
        targetValue = if (hasRenderedFirstFrame) 1f else 0f,
        animationSpec = tween(durationMillis = VIDEO_FADE_IN_DURATION_MS),
        label = "video_surface_fade_in",
    )

    LaunchedEffect(videoPath, hasRenderedFirstFrame, canPrepare) {
        if (!canPrepare || (hasRenderedFirstFrame && videoAlpha >= 0.999f)) {
            fallbackThumbBitmap = null
            return@LaunchedEffect
        }
        if (!hasRenderedFirstFrame && fallbackThumbBitmap == null) {
            val decoded = withContext(Dispatchers.IO) {
                WallpaperMediaManager.getOrDecodeThumbnail(
                    path = videoPath,
                    isVideo = true,
                    maxDimPx = VIDEO_FALLBACK_THUMB_MAX_DIM_PX,
                )
            }
            if (!hasRenderedFirstFrame && decoded != null && !decoded.isRecycled) {
                fallbackThumbBitmap = decoded.asImageBitmap()
            }
        }
    }
    LaunchedEffect(hasRenderedFirstFrame, videoAlpha) {
        if (hasRenderedFirstFrame && videoAlpha >= 0.999f) {
            fallbackThumbBitmap = null
        }
    }

    fun applyTransform(tv: TextureView, activeFitMode: String) {
        val vw = videoWidth
        val vh = videoHeight
        val viewW = tv.width
        val viewH = tv.height
        if (vw <= 0 || vh <= 0 || viewW <= 0 || viewH <= 0) return

        val viewRatio = viewW.toFloat() / viewH.toFloat()
        val videoRatio = vw.toFloat() / vh.toFloat()
        val scaleX: Float
        val scaleY: Float

        if (activeFitMode == WallpaperFitMode.COVER) {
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

    SideEffect {
        controller.shouldPlayProvider = { latestEffectiveIsPlaying }
        controller.canPrepareProvider = { latestCanPrepare }
        controller.onFatalError = { latestOnPlaybackError() }
        controller.onFirstFrameRendered = { hasRenderedFirstFrame = true }
        controller.onPlayerReleased = { hasRenderedFirstFrame = false }
        controller.onVideoSizeChanged = { w, h ->
            videoWidth = w
            videoHeight = h
            controller.textureView?.let { applyTransform(it, latestFitMode) }
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isLifecycleStarted = true
                    ScreenInteractiveMonitor.ensureInitialized(context)
                    controller.prepareIfReleased()
                }
                Lifecycle.Event.ON_RESUME -> {
                    isLifecycleStarted = true
                    isLifecycleResumed = true
                    ScreenInteractiveMonitor.ensureInitialized(context)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isLifecycleResumed = false
                    controller.pauseAndScheduleIdleRelease()
                }
                Lifecycle.Event.ON_STOP -> {
                    isLifecycleStarted = false
                    isLifecycleResumed = false
                    controller.releaseNowForHiddenState()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    isLifecycleStarted = false
                    isLifecycleResumed = false
                    controller.releaseNowForHiddenState()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        isLifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        isLifecycleResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (!isLifecycleResumed) {
            controller.pauseAndScheduleIdleRelease()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isScreenInteractive, controller) {
        if (!isScreenInteractive) {
            controller.releaseNowForHiddenState()
        }
    }

    LaunchedEffect(idleVideoTrimGeneration, controller) {
        if (idleVideoTrimGeneration > 0) {
            controller.releaseIfIdleForTrimMemory()
        }
    }

    LaunchedEffect(fitMode, videoWidth, videoHeight, controller) {
        controller.updateFitMode(fitMode)
        controller.textureView?.let { applyTransform(it, fitMode) }
    }

    LaunchedEffect(effectiveIsPlaying, controller) {
        controller.syncPlayback(effectiveIsPlaying)
    }

    DisposableEffect(controller) {
        onDispose {
            fallbackThumbBitmap = null
            controller.releaseNowForHiddenState()
            controller.dispose()
        }
    }

    Box(modifier = modifier.background(Color(0xFF05070C))) {
        val fallback = fallbackThumbBitmap
        if (fallback != null) {
            Image(
                bitmap = fallback,
                contentDescription = null,
                contentScale = if (fitMode == WallpaperFitMode.CONTAIN) {
                    ContentScale.Fit
                } else {
                    ContentScale.Crop
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        key(videoPath) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        controller.textureView = this
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int,
                            ) {
                                controller.onSurfaceAvailable(surfaceTexture)
                            }

                            override fun onSurfaceTextureSizeChanged(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int,
                            ) {
                                applyTransform(this@apply, latestFitMode)
                            }

                            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                controller.onSurfaceDestroyed()
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                        }
                    }
                },
                onRelease = { tv ->
                    tv.surfaceTextureListener = null
                    controller.onSurfaceDestroyed()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = videoAlpha },
            )
        }
    }
}
