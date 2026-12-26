package com.example.service

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.SurfaceHolder
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.LauncherPreferencesRepository
import com.example.data.WallpaperConfigStore
import com.example.data.WeatherRepository
import com.example.model.DualWallpaperConfig
import com.example.model.TwilightScheduleResolver
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperShuffleResolver
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import com.example.model.isRemovedBundledWallpaperUri
import com.example.wallpaper.AdaptiveNightDimming
import com.example.wallpaper.AdaptiveNightDimmingCanvasPass
import com.example.wallpaper.IDLE_DECODER_RELEASE_DELAY_MS
import com.example.wallpaper.WallpaperBrightnessScorer
import com.example.wallpaper.WallpaperMediaManager
import com.example.wallpaper.buildSilentWallpaperExoPlayer
import com.example.wallpaper.resolveWallpaperVideoScalingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

/**
 * Android Live Wallpaper service powering Veil's photo/video wallpapers and independent
 * Home Screen vs. Lock Screen wallpaper switching.
 */
class VeilWallpaperService : WallpaperService() {

    private val activeEngines = CopyOnWriteArrayList<VeilEngine>()

    override fun onCreateEngine(): Engine = VeilEngine()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        WallpaperMediaManager.onTrimMemory(level)
        @Suppress("DEPRECATION")
        val isUiHidden = level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        @Suppress("DEPRECATION")
        val isRunningLow = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        val isBackground = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (isUiHidden || isRunningLow || isBackground) {
            for (engine in activeEngines) {
                engine.onTrimMemory(level)
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        WallpaperMediaManager.clearAllWallpaperCaches()
        for (engine in activeEngines) {
            engine.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        }
    }

    private inner class VeilEngine : Engine() {

        private val keyguardManager by lazy {
            getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }
        private val powerManager by lazy {
            getSystemService(Context.POWER_SERVICE) as? PowerManager
        }
        private val renderLock = Any()

        private val mainHandler = Handler(Looper.getMainLooper())
        private var renderThread: HandlerThread? = null
        private var renderHandler: Handler? = null

        private var surfaceWidth = 1080
        private var surfaceHeight = 2340
        @Volatile private var visible = false
        @Volatile private var screenInteractive = true
        @Volatile private var isLockScreenShowing = false
        @Volatile private var pendingSpecRefresh = false
        private var lockReceiverRegistered = false
        private var configReceiverRegistered = false
        private var countedAsLiveHomeEngine = false

        private var activeSpecKey: String? = null
        private var activeSpec: WallpaperSlotSpec = WallpaperSlotSpec()
        private var activeHubState: WallpaperHubState = WallpaperHubState()
        private var exoPlayer: ExoPlayer? = null
        @Volatile private var hasExoPlayer = false
        @Volatile private var activeVideoPath: String? = null
        @Volatile private var activeVideoFitMode: String? = null
        @Volatile private var videoGeneration = 0
        private var videoRetryCount = 0
        private var videoRetryRunnable: Runnable? = null
        @Volatile private var surfaceLockedForCanvas = false
        private var staticBitmap: Bitmap? = null
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        private val staticNightDimmingPass = AdaptiveNightDimmingCanvasPass()
        private var lastStaticNightDimmingStrength: Float = -1f
        private val staticDimmingRefreshRunnable = object : Runnable {
            override fun run() {
                if (!canRenderActively() || hasExoPlayer || activeSpec.kind != WallpaperKind.PHOTO) {
                    return
                }
                val currentStrength = AdaptiveNightDimming.computeDimmingStrengthForState(
                    spec = activeSpec,
                    hubState = activeHubState,
                )
                if (kotlin.math.abs(currentStrength - lastStaticNightDimmingStrength) >= 0.004f) {
                    drawStaticCurrentSurface()
                }
                if (!canRenderActively()) return
                val (sunrise, sunset) = TwilightScheduleResolver.resolveSunMinutes(
                    cachedSunriseMinutes = activeHubState.cachedSunriseMinutes,
                    cachedSunsetMinutes = activeHubState.cachedSunsetMinutes,
                )
                if (AdaptiveNightDimming.isInSolarTransitionRamp(sunrise, sunset) || currentStrength > 0.002f) {
                    renderHandler?.postDelayed(this, STATIC_NIGHT_DIMMING_REFRESH_MS)
                }
            }
        }

        private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var solarShuffleJob: Job? = null
        private var idleReleaseJob: Job? = null
        @Volatile private var solarShuffleCheckInFlight = false

        private val configUpdateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != WallpaperConfigStore.ACTION_WALLPAPER_CONFIG_UPDATED) return
                val forceReload = intent.getBooleanExtra(WallpaperConfigStore.EXTRA_FORCE_RELOAD, true)
                val reloadTask = Runnable {
                    isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
                    if (canRenderActively()) {
                        pendingSpecRefresh = false
                        refreshActiveSpec(forceReload = forceReload)
                    } else {
                        pendingSpecRefresh = true
                        if (!isScreenCurrentlyInteractive()) {
                            hardStopRendering()
                        } else {
                            val (nextSpec, _) = resolveSpecForCurrentState()
                            if (nextSpec.kind == WallpaperKind.VIDEO) {
                                cancelStaticDimmingRefresh()
                                lastStaticNightDimmingStrength = -1f
                                synchronized(renderLock) {
                                    recycleBitmaps()
                                }
                            }
                        }
                    }
                }
                val handler = renderHandler
                if (handler != null) {
                    handler.post(reloadTask)
                } else {
                    reloadTask.run()
                }
            }
        }

        private val lockStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        screenInteractive = false
                        isLockScreenShowing = true
                        pendingSpecRefresh = true
                        cancelIdleDecoderRelease()
                        hardStopRendering()
                        releaseExoPlayer()
                    }
                    Intent.ACTION_USER_PRESENT -> {
                        screenInteractive = powerManager?.isInteractive != false
                        isLockScreenShowing = false
                        if (canRenderActively()) {
                            resumeRenderingIfActive(forceSpecReload = pendingSpecRefresh)
                        } else {
                            pendingSpecRefresh = true
                            hardStopRendering()
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        screenInteractive = powerManager?.isInteractive != false
                        isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
                        if (canRenderActively()) {
                            resumeRenderingIfActive(forceSpecReload = pendingSpecRefresh)
                        } else {
                            pendingSpecRefresh = true
                            hardStopRendering()
                        }
                    }
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            activeEngines.add(this)
            val (nativeW, nativeH) = WallpaperMediaManager.resolveNativeScreenSize(this@VeilWallpaperService)
            surfaceWidth = nativeW
            surfaceHeight = nativeH
            screenInteractive = powerManager?.isInteractive != false
            isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
            val thread = HandlerThread("VeilWallpaperRenderThread", Process.THREAD_PRIORITY_DISPLAY).apply {
                start()
            }
            renderThread = thread
            renderHandler = Handler(thread.looper)
            registerReceivers()
            overlaySuspendListeners.add(overlaySuspendListener)
            idleTrimListeners.add(idleTrimListener)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceLockedForCanvas = false
            setCountedAsLiveHomeEngine(!isPreview)
            screenInteractive = powerManager?.isInteractive != false
            isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
            if (isScreenCurrentlyInteractive()) {
                pendingSpecRefresh = false
                refreshActiveSpec(forceReload = true)
            } else {
                pendingSpecRefresh = true
                hardStopRendering()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            synchronized(renderLock) {
                surfaceWidth = width.coerceAtLeast(1)
                surfaceHeight = height.coerceAtLeast(1)
            }
            if (!isScreenCurrentlyInteractive()) {
                pendingSpecRefresh = true
                hardStopRendering()
                return
            }
            // Never call lockHardwareCanvas() while a VIDEO spec is active unless the surface
            // is already canvas-bound; locking a Surface permanently prevents ExoPlayer from
            // attaching to it until the system recreates the Surface.
            if (!hasExoPlayer && visible && (activeSpec.kind != WallpaperKind.VIDEO || surfaceLockedForCanvas)) {
                drawStaticCurrentSurface()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                screenInteractive = powerManager?.isInteractive != false
                if (!isScreenCurrentlyInteractive()) {
                    hardStopRendering()
                    scheduleIdleDecoderRelease()
                    return
                }
                cancelIdleDecoderRelease()
                isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
                resumeRenderingIfActive(forceSpecReload = pendingSpecRefresh)
            } else {
                hardStopRendering()
                scheduleIdleDecoderRelease()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            surfaceLockedForCanvas = false
            setCountedAsLiveHomeEngine(false)
            cancelIdleDecoderRelease()
            hardStopRendering()
            releaseExoPlayer()
            synchronized(renderLock) {
                recycleBitmaps()
                activeSpecKey = null
            }
            pendingSpecRefresh = true
        }

        override fun onDestroy() {
            super.onDestroy()
            setCountedAsLiveHomeEngine(false)
            idleTrimListeners.remove(idleTrimListener)
            overlaySuspendListeners.remove(overlaySuspendListener)
            activeEngines.remove(this)
            visible = false
            screenInteractive = false
            cancelIdleDecoderRelease()
            hardStopRendering()
            serviceScope.cancel()
            releaseExoPlayer()
            synchronized(renderLock) {
                recycleBitmaps()
                activeSpecKey = null
            }
            staticNightDimmingPass.release()
            unregisterReceivers()
            mainHandler.removeCallbacksAndMessages(null)
            renderHandler?.removeCallbacksAndMessages(null)
            val thread = renderThread
            renderHandler = null
            renderThread = null
            runCatching { thread?.quitSafely() }
        }

        fun onTrimMemory(level: Int) {
            @Suppress("DEPRECATION")
            val isHiddenOrBackground = level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
            @Suppress("DEPRECATION")
            val isRunningLow = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
            if (!isHiddenOrBackground && !isRunningLow) return

            if (!canRenderActively()) {
                cancelIdleDecoderRelease()
                hardStopRendering()
                releaseExoPlayer()
                synchronized(renderLock) {
                    recycleBitmaps()
                    activeSpecKey = null
                }
                pendingSpecRefresh = true
            } else if (isRunningLow && activeSpec.kind != WallpaperKind.PHOTO) {
                synchronized(renderLock) {
                    staticBitmap?.let { if (!it.isRecycled) it.recycle() }
                    staticBitmap = null
                }
            }
        }

        private fun isScreenCurrentlyInteractive(): Boolean {
            if (!screenInteractive) return false
            val pm = powerManager ?: return true
            val interactive = pm.isInteractive
            if (!interactive) {
                screenInteractive = false
            }
            return interactive
        }

        private fun setCountedAsLiveHomeEngine(active: Boolean) {
            if (countedAsLiveHomeEngine == active) return
            countedAsLiveHomeEngine = active
            VeilWallpaperService.setLiveHomeEngineActive(active)
        }

        private val idleTrimListener: (Int) -> Unit = { level ->
            onTrimMemory(level)
        }

        private val overlaySuspendListener: (Boolean) -> Unit = { suspended ->
            if (suspended) {
                hardStopRendering()
                scheduleIdleDecoderRelease()
            } else if (canRenderActively()) {
                cancelIdleDecoderRelease()
                resumeRenderingIfActive(forceSpecReload = false)
            }
        }

        private fun canRenderActively(): Boolean =
            visible && isScreenCurrentlyInteractive() && !isServiceSuspended()

        private fun scheduleIdleDecoderRelease() {
            if (idleReleaseJob?.isActive == true) return
            idleReleaseJob = serviceScope.launch {
                delay(IDLE_DECODER_RELEASE_DELAY_MS)
                idleReleaseJob = null
                if (!canRenderActively() && hasExoPlayer) {
                    pendingSpecRefresh = true
                    releaseExoPlayer()
                }
            }
        }

        private fun cancelIdleDecoderRelease() {
            idleReleaseJob?.cancel()
            idleReleaseJob = null
        }

        private fun hardStopRendering() {
            cancelStaticDimmingRefresh()
            cancelBackgroundSyncJobs()
            cancelVideoRetry()
            runOnMain {
                val player = exoPlayer ?: return@runOnMain
                runCatching {
                    player.playWhenReady = false
                    player.pause()
                }
            }
        }

        private fun cancelBackgroundSyncJobs() {
            solarShuffleJob?.cancel()
            solarShuffleJob = null
            solarShuffleCheckInFlight = false
        }

        private fun resumeRenderingIfActive(forceSpecReload: Boolean) {
            if (!canRenderActively()) {
                hardStopRendering()
                scheduleIdleDecoderRelease()
                return
            }
            cancelIdleDecoderRelease()
            val shouldForceReload = forceSpecReload ||
                (activeSpec.kind == WallpaperKind.VIDEO && !hasExoPlayer)
            pendingSpecRefresh = false
            refreshActiveSpec(forceReload = shouldForceReload)
            maybeRotateSolarWindowShuffle()
            if (!canRenderActively()) {
                hardStopRendering()
                return
            }
            runOnMain {
                val player = exoPlayer ?: return@runOnMain
                if (!canRenderActively()) {
                    player.playWhenReady = false
                    player.pause()
                    return@runOnMain
                }
                runCatching {
                    if (player.playbackState == Player.STATE_IDLE) {
                        player.prepare()
                    }
                    player.playWhenReady = true
                    player.play()
                }
            }
            if (activeSpec.kind == WallpaperKind.PHOTO && !hasExoPlayer) {
                scheduleStaticDimmingRefreshIfNeeded()
            }
        }

        override fun onComputeColors(): WallpaperColors? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
            val bmp = staticBitmap
            if (bmp != null && !bmp.isRecycled) {
                return runCatching { WallpaperColors.fromBitmap(bmp) }.getOrNull()
            }
            return WallpaperColors(
                Color.valueOf(Color.rgb(0x0f, 0x1b, 0x33)),
                Color.valueOf(Color.rgb(0x1c, 0x2d, 0x4a)),
                Color.valueOf(Color.rgb(0x06, 0x09, 0x13)),
            )
        }

        private fun registerReceivers() {
            if (!configReceiverRegistered) {
                val configFilter = IntentFilter(WallpaperConfigStore.ACTION_WALLPAPER_CONFIG_UPDATED)
                runCatching {
                    ContextCompat.registerReceiver(
                        this@VeilWallpaperService,
                        configUpdateReceiver,
                        configFilter,
                        ContextCompat.RECEIVER_NOT_EXPORTED,
                    )
                    configReceiverRegistered = true
                }
            }
            if (!lockReceiverRegistered) {
                val lockFilter = IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
                runCatching {
                    ContextCompat.registerReceiver(
                        this@VeilWallpaperService,
                        lockStateReceiver,
                        lockFilter,
                        ContextCompat.RECEIVER_EXPORTED,
                    )
                    lockReceiverRegistered = true
                }
            }
        }

        private fun unregisterReceivers() {
            if (configReceiverRegistered) {
                runCatching { unregisterReceiver(configUpdateReceiver) }
                configReceiverRegistered = false
            }
            if (lockReceiverRegistered) {
                runCatching { unregisterReceiver(lockStateReceiver) }
                lockReceiverRegistered = false
            }
        }

        private fun resolveSpecForCurrentState(): Pair<WallpaperSlotSpec, WallpaperHubState> {
            val config = WallpaperConfigStore.read(this@VeilWallpaperService)
            val resolved = resolveSlotSpecForLockState(
                config = config,
                isPreview = isPreview,
                isLockScreenShowing = isLockScreenShowing,
            )
            return resolved to config.hubState
        }

        private fun scheduleStaticDimmingRefreshIfNeeded() {
            cancelStaticDimmingRefresh()
            if (!canRenderActively() || activeSpec.kind != WallpaperKind.PHOTO || hasExoPlayer) return
            val currentStrength = AdaptiveNightDimming.computeDimmingStrengthForState(
                spec = activeSpec,
                hubState = activeHubState,
            )
            if (kotlin.math.abs(currentStrength - lastStaticNightDimmingStrength) >= 0.004f) {
                drawStaticCurrentSurface()
            }
            if (!canRenderActively()) return
            val brightness = AdaptiveNightDimming.resolveActiveBrightnessScore(activeSpec, activeHubState)
            if (brightness != null && brightness >= AdaptiveNightDimming.BRIGHTNESS_THRESHOLD) {
                renderHandler?.postDelayed(staticDimmingRefreshRunnable, STATIC_NIGHT_DIMMING_REFRESH_MS)
            }
        }

        private fun cancelStaticDimmingRefresh() {
            renderHandler?.removeCallbacks(staticDimmingRefreshRunnable)
        }

        private fun refreshActiveSpec(forceReload: Boolean) {
            val (next, hub) = resolveSpecForCurrentState()
            val slotTag = if (!isPreview && isLockScreenShowing) "lock" else "home"
            val resolvedBrightness = AdaptiveNightDimming.resolveActiveBrightnessScore(next, hub)
            val key = "$slotTag|${next.kind}|${next.mediaPath}|${next.fitMode}|${next.updatedAtMs}|$resolvedBrightness|${hub.cachedSunriseMinutes}|${hub.cachedSunsetMinutes}|${hub.twilightOffsetMinutes}"
            activeHubState = hub
            if (!forceReload && key == activeSpecKey) return

            activeSpecKey = key
            activeSpec = next
            applyActiveSpecToSurface(next)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { notifyColorsChanged() }
            }
        }

        private fun applyActiveSpecToSurface(spec: WallpaperSlotSpec) {
            if (spec.kind == WallpaperKind.VIDEO) {
                cancelStaticDimmingRefresh()
                lastStaticNightDimmingStrength = -1f
                synchronized(renderLock) {
                    recycleBitmaps()
                }
                val videoPath = WallpaperMediaManager.resolveValidVideoPath(
                    hubState = activeHubState,
                    preferredPath = spec.mediaPath,
                    allowPoolFallback = spec.tracksHubSource,
                )
                if (videoPath != null &&
                    !surfaceLockedForCanvas &&
                    hasExoPlayer &&
                    videoPath == activeVideoPath &&
                    spec.fitMode == activeVideoFitMode
                ) {
                    runOnMain {
                        val player = exoPlayer ?: return@runOnMain
                        runCatching {
                            if (canRenderActively()) {
                                if (player.playbackState == Player.STATE_IDLE) {
                                    player.prepare()
                                }
                                player.playWhenReady = true
                                player.play()
                            } else {
                                player.playWhenReady = false
                                player.pause()
                            }
                        }
                    }
                    return
                }
                releaseExoPlayer()
                if (videoPath != null && !surfaceLockedForCanvas) {
                    if (canRenderActively()) {
                        startVideoPlayback(videoPath, spec.fitMode)
                    } else {
                        pendingSpecRefresh = true
                    }
                    return
                }
                if (videoPath != null && surfaceLockedForCanvas) {
                    val frameBmp = WallpaperMediaManager.decodeVideoThumbnail(
                        path = videoPath,
                        maxDimPx = max(surfaceWidth, surfaceHeight).coerceIn(280, 1080),
                    )
                    if (frameBmp != null) {
                        synchronized(renderLock) {
                            recycleBitmaps()
                            staticBitmap = frameBmp
                        }
                    }
                    drawStaticCurrentSurface()
                    return
                }
                if (surfaceHolder.surface?.isValid == true) {
                    drawStaticCurrentSurface()
                }
                return
            }

            if (spec.kind == WallpaperKind.PHOTO &&
                !spec.mediaPath.isNullOrBlank() &&
                !isRemovedBundledWallpaperUri(spec.mediaPath)
            ) {
                releaseExoPlayer()
                val nextBitmap = decodeEngineWallpaperBitmap(spec.mediaPath, spec.fitMode)
                var outgoingStatic: Bitmap?
                synchronized(renderLock) {
                    outgoingStatic = staticBitmap
                    staticBitmap = nextBitmap
                }
                drawStaticCurrentSurface()
                outgoingStatic?.let { if (it !== nextBitmap && !it.isRecycled) it.recycle() }
                scheduleStaticDimmingRefreshIfNeeded()
                return
            }

            cancelStaticDimmingRefresh()
            lastStaticNightDimmingStrength = -1f
            releaseExoPlayer()
            synchronized(renderLock) {
                recycleBitmaps()
            }
            drawStaticCurrentSurface()
        }

        @OptIn(UnstableApi::class)
        private fun startVideoPlayback(path: String, fitMode: String): Boolean {
            if (!canRenderActively()) {
                pendingSpecRefresh = true
                return false
            }
            val validFile = WallpaperMediaManager.resolveValidVideoFile(path) ?: return false
            val surface = runCatching { surfaceHolder.surface }.getOrNull()
            if (surface == null || !surface.isValid) return false

            cancelVideoRetry()
            releaseExoPlayerOnly()
            val token = synchronized(renderLock) {
                activeVideoPath = path
                activeVideoFitMode = fitMode
                ++videoGeneration
            }

            runOnMain {
                if (token != videoGeneration) return@runOnMain
                if (!canRenderActively()) {
                    pendingSpecRefresh = true
                    return@runOnMain
                }
                val currentSurface = runCatching { surfaceHolder.surface }.getOrNull()
                if (currentSurface == null || !currentSurface.isValid) return@runOnMain

                runCatching {
                    val player = buildSilentWallpaperExoPlayer(
                        context = this@VeilWallpaperService,
                        fitMode = fitMode,
                        looper = Looper.getMainLooper(),
                    )
                    exoPlayer = player
                    hasExoPlayer = true
                    player.addListener(object : Player.Listener {
                        override fun onRenderedFirstFrame() {
                            if (token == videoGeneration) {
                                videoRetryCount = 0
                                Log.i(
                                    WallpaperMediaManager.VIDEO_DIAG_TAG,
                                    "VeilEngine firstFrame: file=${validFile.name} durMs=${player.duration}",
                                )
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            if (token != videoGeneration) return
                            Log.e(
                                TAG,
                                "VeilEngine ExoPlayer error: code=${error.errorCodeName} path=$path retry=${videoRetryCount + 1}/$MAX_VIDEO_RETRY_ATTEMPTS",
                                error,
                            )
                            // Never lock the Surface canvas here: locking permanently prevents ExoPlayer
                            // from re-attaching until the system recreates the Surface.
                            releaseExoPlayerOnly()
                            if (canRenderActively()) {
                                scheduleVideoRetry(path, fitMode)
                            } else {
                                pendingSpecRefresh = true
                            }
                        }
                    })
                    player.videoScalingMode = resolveWallpaperVideoScalingMode(fitMode)
                    player.setVideoSurface(currentSurface)
                    player.setMediaItem(MediaItem.fromUri(Uri.fromFile(validFile)))
                    player.playWhenReady = true
                    player.prepare()
                    player.play()
                }.onFailure { throwable ->
                    Log.e(
                        TAG,
                        "VeilEngine failed to prepare video: path=$path retry=${videoRetryCount + 1}/$MAX_VIDEO_RETRY_ATTEMPTS",
                        throwable,
                    )
                    releaseExoPlayerOnly()
                    if (canRenderActively()) {
                        scheduleVideoRetry(path, fitMode)
                    } else {
                        pendingSpecRefresh = true
                    }
                }
            }
            return true
        }

        private fun scheduleVideoRetry(path: String, fitMode: String) {
            cancelVideoRetry()
            if (activeSpec.kind != WallpaperKind.VIDEO || surfaceLockedForCanvas || !canRenderActively()) {
                return
            }
            videoRetryCount += 1
            if (videoRetryCount > MAX_VIDEO_RETRY_ATTEMPTS) {
                Log.e(TAG, "VeilEngine exhausted video retries for path=$path")
                if (surfaceHolder.surface?.isValid == true) {
                    synchronized(renderLock) {
                        recycleBitmaps()
                    }
                    drawStaticCurrentSurface()
                }
                return
            }
            val delayMs = (BASE_VIDEO_RETRY_DELAY_MS * videoRetryCount).coerceAtMost(MAX_VIDEO_RETRY_DELAY_MS)
            val runnable = Runnable {
                videoRetryRunnable = null
                if (activeSpec.kind == WallpaperKind.VIDEO &&
                    activeVideoPath == path &&
                    !surfaceLockedForCanvas &&
                    surfaceHolder.surface?.isValid == true &&
                    !hasExoPlayer &&
                    canRenderActively()
                ) {
                    startVideoPlayback(path, fitMode)
                }
            }
            videoRetryRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs)
        }

        private fun cancelVideoRetry() {
            videoRetryRunnable?.let { mainHandler.removeCallbacks(it) }
            videoRetryRunnable = null
        }

        private fun drawStaticCurrentSurface() {
            val holder = surfaceHolder
            if (!holder.surface.isValid) return
            val canvas: Canvas = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
            }.getOrNull() ?: return
            surfaceLockedForCanvas = true
            try {
                val bmp = staticBitmap
                if (bmp != null && !bmp.isRecycled) {
                    canvas.drawColor(Color.rgb(0x05, 0x07, 0x0c))
                    val dst = WallpaperMediaManager.computeScaledDrawRect(
                        srcW = bmp.width,
                        srcH = bmp.height,
                        targetW = canvas.width,
                        targetH = canvas.height,
                        fitMode = activeSpec.fitMode,
                    )
                    val src = Rect(0, 0, bmp.width, bmp.height)
                    canvas.drawBitmap(bmp, src, dst, bitmapPaint)
                    val dimmingStrength = AdaptiveNightDimming.computeDimmingStrengthForState(
                        spec = activeSpec,
                        hubState = activeHubState,
                    )
                    lastStaticNightDimmingStrength = dimmingStrength
                    staticNightDimmingPass.draw(
                        canvas = canvas,
                        width = canvas.width.toFloat(),
                        height = canvas.height.toFloat(),
                        strength = dimmingStrength,
                    )
                } else {
                    val gradientPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        shader = android.graphics.LinearGradient(
                            0f,
                            0f,
                            0f,
                            canvas.height.toFloat().coerceAtLeast(1f),
                            intArrayOf(
                                Color.rgb(0x0A, 0x0F, 0x1C),
                                Color.rgb(0x0E, 0x16, 0x28),
                                Color.rgb(0x05, 0x07, 0x0C),
                            ),
                            floatArrayOf(0f, 0.52f, 1f),
                            android.graphics.Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), gradientPaint)
                }
            } finally {
                runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }

        private fun releaseExoPlayerOnly() {
            synchronized(renderLock) {
                videoGeneration += 1
                hasExoPlayer = false
            }
            runOnMain {
                val player = exoPlayer ?: return@runOnMain
                exoPlayer = null
                hasExoPlayer = false
                runCatching { player.playWhenReady = false }
                runCatching { player.pause() }
                runCatching { player.clearVideoSurface() }
                runCatching { player.stop() }
                runCatching { player.clearMediaItems() }
                runCatching { player.release() }
            }
        }

        private fun releaseExoPlayer() {
            cancelVideoRetry()
            videoRetryCount = 0
            synchronized(renderLock) {
                activeVideoPath = null
                activeVideoFitMode = null
            }
            releaseExoPlayerOnly()
        }

        private fun runOnMain(block: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                block()
            } else {
                mainHandler.post(block)
            }
        }

        private fun decodeEngineWallpaperBitmap(path: String, fitMode: String): Bitmap? {
            val (nativeW, nativeH) = WallpaperMediaManager.resolveNativeScreenSize(this@VeilWallpaperService)
            val orientedNativeW: Int
            val orientedNativeH: Int
            if ((surfaceWidth >= surfaceHeight) == (nativeW >= nativeH)) {
                orientedNativeW = nativeW
                orientedNativeH = nativeH
            } else {
                orientedNativeW = nativeH
                orientedNativeH = nativeW
            }
            val targetW = surfaceWidth.coerceIn(1, orientedNativeW)
            val targetH = surfaceHeight.coerceIn(1, orientedNativeH)
            return WallpaperMediaManager.decodeScaledBitmapFromFile(
                path = path,
                maxDimPx = max(targetW, targetH),
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                centerCrop = fitMode == WallpaperFitMode.COVER,
            )
        }

        private fun recycleBitmaps() {
            staticBitmap?.let { if (!it.isRecycled) it.recycle() }
            staticBitmap = null
        }

        private fun maybeRotateSolarWindowShuffle() {
            if (!canRenderActively() || solarShuffleCheckInFlight) return
            solarShuffleCheckInFlight = true
            solarShuffleJob?.cancel()
            solarShuffleJob = serviceScope.launch {
                try {
                    val latest = WallpaperConfigStore.read(applicationContext)
                    val scoredHub = WallpaperBrightnessScorer.ensureCachedScores(latest.hubState)
                    val quickRotated = WallpaperShuffleResolver.rotateIfSolarWindowChanged(scoredHub)
                    if (quickRotated == latest.hubState) {
                        SolarShuffleScheduler.syncSchedule(applicationContext, quickRotated)
                        return@launch
                    }

                    val weatherRepo = WeatherRepository(applicationContext)
                    val weatherState = if (weatherRepo.hasLocationPermission()) {
                        weatherRepo.fetchCurrentWeather()
                    } else {
                        WeatherState.NeedsPermission
                    }
                    val finalHub = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
                        state = scoredHub,
                        weatherState = weatherState,
                    )
                    val activeMediaChanged =
                        finalHub.activePhotoIndex != latest.hubState.activePhotoIndex ||
                            finalHub.activeVideoIndex != latest.hubState.activeVideoIndex ||
                            finalHub.activeVideoPath != latest.hubState.activeVideoPath
                    val prefsRepo = LauncherPreferencesRepository(applicationContext)
                    if (activeMediaChanged) {
                        WallpaperMediaManager.syncTrackingSlotsWithHub(
                            context = applicationContext,
                            hubState = finalHub,
                            weatherState = weatherState,
                            currentHome = latest.home,
                            currentLock = latest.lock,
                            prefsRepository = prefsRepo,
                        )
                        renderHandler?.post {
                            if (canRenderActively()) {
                                refreshActiveSpec(forceReload = true)
                            } else {
                                pendingSpecRefresh = true
                            }
                        }
                    } else if (finalHub != latest.hubState) {
                        prefsRepo.setWallpaperHubState(finalHub)
                    }
                    SolarShuffleScheduler.syncSchedule(
                        context = applicationContext,
                        hubState = finalHub,
                        weatherState = weatherState,
                    )
                } finally {
                    solarShuffleCheckInFlight = false
                }
            }
        }
    }

    internal companion object {
        private const val TAG = "VeilWallpaperService"
        internal const val MAX_FRAME_DT_SEC = 0.05f
        internal const val STATIC_NIGHT_DIMMING_REFRESH_MS = 30_000L
        internal const val MAX_VIDEO_RETRY_ATTEMPTS = 5
        internal const val BASE_VIDEO_RETRY_DELAY_MS = 350L
        internal const val MAX_VIDEO_RETRY_DELAY_MS = 1_500L

        @Volatile
        private var isOverlaySuspended: Boolean = false
        private val activeComposeVideoCount = AtomicInteger(0)
        private val liveHomeEngineCount = AtomicInteger(0)
        private val _isLiveHomeEngineActive = MutableStateFlow(false)
        val isLiveHomeEngineActive: StateFlow<Boolean> = _isLiveHomeEngineActive.asStateFlow()
        private val overlaySuspendListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()
        private val idleTrimListeners = CopyOnWriteArrayList<(Int) -> Unit>()

        private fun setLiveHomeEngineActive(active: Boolean) {
            val count = if (active) {
                liveHomeEngineCount.incrementAndGet()
            } else {
                val updated = liveHomeEngineCount.decrementAndGet()
                if (updated < 0) {
                    liveHomeEngineCount.compareAndSet(updated, 0)
                    0
                } else {
                    updated
                }
            }
            _isLiveHomeEngineActive.value = count > 0
        }

        fun trimIdleEngines(level: Int) {
            idleTrimListeners.forEach { listener -> listener(level) }
        }

        private fun isServiceSuspended(): Boolean =
            isOverlaySuspended || activeComposeVideoCount.get() > 0

        fun setOverlaySuspended(suspended: Boolean) {
            val wasSuspended = isServiceSuspended()
            isOverlaySuspended = suspended
            val nowSuspended = isServiceSuspended()
            if (wasSuspended != nowSuspended) {
                overlaySuspendListeners.forEach { listener -> listener(nowSuspended) }
            }
        }

        fun setComposeVideoActive(active: Boolean) {
            val wasSuspended = isServiceSuspended()
            if (active) {
                activeComposeVideoCount.incrementAndGet()
            } else {
                val updated = activeComposeVideoCount.decrementAndGet()
                if (updated < 0) {
                    activeComposeVideoCount.compareAndSet(updated, 0)
                }
            }
            val nowSuspended = isServiceSuspended()
            if (wasSuspended != nowSuspended) {
                overlaySuspendListeners.forEach { listener -> listener(nowSuspended) }
            }
        }

        fun computeFrameDeltaSec(
            previousFrameNanos: Long,
            frameTimeNanos: Long,
        ): Float {
            if (previousFrameNanos <= 0L || frameTimeNanos <= 0L) return 0f
            return ((frameTimeNanos - previousFrameNanos) / 1_000_000_000f)
                .coerceIn(0f, MAX_FRAME_DT_SEC)
        }

        fun resolveSlotSpecForLockState(
            config: DualWallpaperConfig,
            isPreview: Boolean,
            isLockScreenShowing: Boolean,
        ): WallpaperSlotSpec {
            val isLocked = !isPreview && isLockScreenShowing
            return when {
                isLocked && config.lock.kind != WallpaperKind.SYSTEM -> config.lock
                !isLocked && config.home.kind != WallpaperKind.SYSTEM -> config.home
                config.home.kind != WallpaperKind.SYSTEM -> config.home
                config.lock.kind != WallpaperKind.SYSTEM -> config.lock
                else -> WallpaperSlotSpec(kind = WallpaperKind.DARK_GRADIENT)
            }
        }
    }
}
