package com.example.wallpaper

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.TextureView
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.TwilightScheduleResolver
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import com.example.ui.rememberIsForegroundInteractive
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val VIDEO_LOG_TAG = "VeilVideoPreview"
private const val MAX_VIDEO_RETRY_ATTEMPTS = 5
private const val BASE_VIDEO_RETRY_DELAY_MS = 350L
private const val MAX_VIDEO_RETRY_DELAY_MS = 1_500L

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
                        var previewFrame by remember(videoFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
                        var previewImageBitmap by remember(videoFile.absolutePath) { mutableStateOf<ImageBitmap?>(null) }
                        LaunchedEffect(videoFile.absolutePath, maxDecodeDimensionPx, isForegroundInteractive) {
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

private class VideoPreviewController(
    private val videoPath: String,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var videoSurface: Surface? = null
    var textureView: TextureView? = null
    private var isPrepared = false
    private var isDisposed = false
    private var generation = 0
    private var retryCount = 0
    private var retryRunnable: Runnable? = null

    var onVideoSizeChanged: ((Int, Int) -> Unit)? = null
    var onFatalError: (() -> Unit)? = null
    var shouldPlayProvider: () -> Boolean = { true }

    fun onSurfaceAvailable(surfaceTexture: SurfaceTexture) {
        if (isDisposed) return
        cancelRetry()
        releasePlayerOnly()
        releaseSurfaceOnly()
        videoSurface = Surface(surfaceTexture)
        retryCount = 0
        preparePlayer()
    }

    fun onSurfaceDestroyed() {
        cancelRetry()
        releasePlayerOnly()
        releaseSurfaceOnly()
    }

    fun syncPlayback(shouldPlay: Boolean) {
        if (isDisposed || !isPrepared) return
        val mp = mediaPlayer ?: return
        runCatching {
            if (!mp.isLooping) mp.isLooping = true
            mp.setVolume(0f, 0f)
            if (shouldPlay && !mp.isPlaying) {
                mp.start()
            } else if (!shouldPlay && mp.isPlaying) {
                mp.pause()
            }
        }.onFailure { throwable ->
            Log.e(VIDEO_LOG_TAG, "LoopingVideoSurface syncPlayback failed for path=$videoPath", throwable)
            releasePlayerOnly()
            scheduleRetry()
        }
    }

    fun dispose() {
        isDisposed = true
        cancelRetry()
        releasePlayerOnly()
        releaseSurfaceOnly()
        textureView = null
        onVideoSizeChanged = null
        onFatalError = null
    }

    private fun preparePlayer() {
        if (isDisposed) return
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
        val player = MediaPlayer()
        mediaPlayer = player
        isPrepared = false

        runCatching {
            player.setSurface(surface)
            FileInputStream(file).use { fis ->
                player.setDataSource(fis.fd)
            }
            player.isLooping = true
            player.setVolume(0f, 0f)
            player.setOnVideoSizeChangedListener { _, w, h ->
                if (token == generation && !isDisposed) {
                    onVideoSizeChanged?.invoke(w, h)
                }
            }
            player.setOnInfoListener { infoPlayer, what, extra ->
                if (token == generation && !isDisposed && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    retryCount = 0
                    Log.i(
                        WallpaperMediaManager.VIDEO_DIAG_TAG,
                        "LoopingVideoSurface renderingStart: file=${file.name} posMs=${runCatching { infoPlayer.currentPosition }.getOrDefault(-1)} durMs=${runCatching { infoPlayer.duration }.getOrDefault(-1)} isLooping=${runCatching { infoPlayer.isLooping }.getOrDefault(false)} extra=$extra",
                    )
                }
                false
            }
            player.setOnPreparedListener { prepared ->
                if (token != generation || isDisposed) return@setOnPreparedListener
                isPrepared = true
                runCatching {
                    if (!prepared.isLooping) prepared.isLooping = true
                    prepared.setVolume(0f, 0f)
                    Log.i(
                        WallpaperMediaManager.VIDEO_DIAG_TAG,
                        "LoopingVideoSurface prepared: file=${file.name} bytes=${file.length()} durationMs=${prepared.duration} size=${prepared.videoWidth}x${prepared.videoHeight} isLooping=${prepared.isLooping}",
                    )
                    onVideoSizeChanged?.invoke(prepared.videoWidth, prepared.videoHeight)
                    if (shouldPlayProvider()) {
                        prepared.start()
                    } else {
                        prepared.seekTo(1)
                    }
                }.onFailure { throwable ->
                    Log.e(VIDEO_LOG_TAG, "LoopingVideoSurface start after prepare failed: path=$videoPath", throwable)
                    releasePlayerOnly()
                    scheduleRetry()
                }
            }
            player.setOnCompletionListener { completed ->
                if (token != generation || isDisposed) return@setOnCompletionListener
                Log.w(
                    WallpaperMediaManager.VIDEO_DIAG_TAG,
                    "LoopingVideoSurface onCompletion fired unexpectedly (native looping active): file=${file.name} posMs=${runCatching { completed.currentPosition }.getOrDefault(-1)} durMs=${runCatching { completed.duration }.getOrDefault(-1)} isLooping=${runCatching { completed.isLooping }.getOrDefault(false)}",
                )
            }
            player.setOnErrorListener { _, what, extra ->
                if (token != generation || isDisposed) return@setOnErrorListener true
                Log.e(
                    VIDEO_LOG_TAG,
                    "LoopingVideoSurface MediaPlayer error: what=$what extra=$extra path=$videoPath retry=${retryCount + 1}/$MAX_VIDEO_RETRY_ATTEMPTS",
                )
                releasePlayerOnly()
                scheduleRetry()
                true
            }
            player.prepareAsync()
        }.onFailure { throwable ->
            Log.e(
                VIDEO_LOG_TAG,
                "LoopingVideoSurface prepareAsync failed: path=$videoPath retry=${retryCount + 1}/$MAX_VIDEO_RETRY_ATTEMPTS",
                throwable,
            )
            releasePlayerOnly()
            scheduleRetry()
        }
    }

    private fun scheduleRetry() {
        if (isDisposed || videoSurface?.isValid != true) return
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
            if (!isDisposed && videoSurface?.isValid == true && mediaPlayer == null) {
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
        isPrepared = false
        val mp = mediaPlayer ?: return
        mediaPlayer = null
        runCatching { mp.setOnPreparedListener(null) }
        runCatching { mp.setOnErrorListener(null) }
        runCatching { mp.setOnCompletionListener(null) }
        runCatching { mp.setOnVideoSizeChangedListener(null) }
        runCatching { mp.setOnInfoListener(null) }
        runCatching { if (mp.isPlaying) mp.stop() }
        runCatching { mp.reset() }
        runCatching { mp.release() }
    }

    private fun releaseSurfaceOnly() {
        val s = videoSurface ?: return
        videoSurface = null
        runCatching { s.release() }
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
    val controller = remember(videoPath) { VideoPreviewController(videoPath) }
    var videoWidth by remember(videoPath) { mutableIntStateOf(0) }
    var videoHeight by remember(videoPath) { mutableIntStateOf(0) }
    val latestFitMode by rememberUpdatedState(fitMode)
    val latestOnPlaybackError by rememberUpdatedState(onPlaybackError)

    val isForegroundInteractive by rememberIsForegroundInteractive()
    val effectiveIsPlaying = isPlaying && isForegroundInteractive
    val latestEffectiveIsPlaying by rememberUpdatedState(effectiveIsPlaying)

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
        controller.onFatalError = { latestOnPlaybackError() }
        controller.onVideoSizeChanged = { w, h ->
            videoWidth = w
            videoHeight = h
            controller.textureView?.let { applyTransform(it, latestFitMode) }
        }
    }

    LaunchedEffect(fitMode, videoWidth, videoHeight, controller) {
        controller.textureView?.let { applyTransform(it, fitMode) }
    }

    LaunchedEffect(effectiveIsPlaying, controller) {
        controller.syncPlayback(effectiveIsPlaying)
    }

    DisposableEffect(controller) {
        onDispose {
            controller.dispose()
        }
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
            modifier = modifier.background(Color(0xFF05070C)),
        )
    }
}
