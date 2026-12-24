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
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.example.data.LauncherPreferencesRepository
import com.example.data.WallpaperConfigStore
import com.example.data.WeatherRepository
import com.example.model.DualWallpaperConfig
import com.example.model.SeasonalAtmospherePreset
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalWallpaperConfig
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperShuffleResolver
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import com.example.ui.theme.readAdaptiveContrastState
import com.example.wallpaper.AdaptiveNightDimming
import com.example.wallpaper.AdaptiveNightDimmingCanvasPass
import com.example.wallpaper.SeasonalWallpaperEngine
import com.example.wallpaper.WallpaperBrightnessScorer
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.max

/**
 * Android Live Wallpaper service powering Veil's video wallpapers, Seasonal Live Wallpaper Studio
 * loops, and independent Home Screen vs. Lock Screen wallpaper switching.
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
        private val seasonalEngine = SeasonalWallpaperEngine()
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        private val renderLock = Any()
        private val loopStateLock = Any()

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

        private var activeSpecKey: String? = null
        private var activeSpec: WallpaperSlotSpec = WallpaperSlotSpec()
        private var activeHubState: WallpaperHubState = WallpaperHubState()
        private var mediaPlayer: MediaPlayer? = null
        private var staticBitmap: Bitmap? = null
        private var seasonalBgBitmap: Bitmap? = null
        private var seasonalBgTopLuminance: Float? = null
        private val staticNightDimmingPass = AdaptiveNightDimmingCanvasPass()
        private var lastStaticNightDimmingStrength: Float = -1f
        private val staticDimmingRefreshRunnable = object : Runnable {
            override fun run() {
                if (!canRenderActively() || liveSeasonalRunning || mediaPlayer != null || activeSpec.kind != WallpaperKind.PHOTO) {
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
                val (sunrise, sunset) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
                    cachedSunriseMinutes = activeHubState.cachedSunriseMinutes,
                    cachedSunsetMinutes = activeHubState.cachedSunsetMinutes,
                )
                if (AdaptiveNightDimming.isInSolarTransitionRamp(sunrise, sunset) || currentStrength > 0.002f) {
                    renderHandler?.postDelayed(this, STATIC_NIGHT_DIMMING_REFRESH_MS)
                }
            }
        }

        @Volatile private var liveSeasonalRunning = false
        private var lastFrameNanos = 0L
        private var elapsedSec = 0f

        private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var solarShuffleJob: Job? = null
        private var dynamicWeatherJob: Job? = null
        @Volatile private var lastDynamicWeatherSyncElapsedMs = 0L
        @Volatile private var lastAdaptiveContrastPollElapsedMs = 0L
        @Volatile private var dynamicWeatherSyncInFlight = false
        @Volatile private var solarShuffleCheckInFlight = false

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!liveSeasonalRunning || !canRenderActively()) {
                    synchronized(loopStateLock) {
                        liveSeasonalRunning = false
                    }
                    runCatching { Choreographer.getInstance().removeFrameCallback(this) }
                    return
                }
                drawLiveSeasonalFrame(frameTimeNanos)
                if (liveSeasonalRunning && canRenderActively()) {
                    Choreographer.getInstance().postFrameCallback(this)
                } else {
                    synchronized(loopStateLock) {
                        liveSeasonalRunning = false
                    }
                    runCatching { Choreographer.getInstance().removeFrameCallback(this) }
                }
            }
        }

        private val startLoopRunnable = Runnable {
            if (!liveSeasonalRunning || !canRenderActively()) {
                synchronized(loopStateLock) {
                    liveSeasonalRunning = false
                }
                runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
                return@Runnable
            }
            synchronized(renderLock) {
                lastFrameNanos = 0L
            }
            val choreographer = Choreographer.getInstance()
            choreographer.removeFrameCallback(frameCallback)
            choreographer.postFrameCallback(frameCallback)
        }

        private val stopLoopRunnable = Runnable {
            synchronized(renderLock) {
                lastFrameNanos = 0L
            }
            runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
        }

        private val configUpdateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == WallpaperConfigStore.ACTION_WALLPAPER_CONFIG_UPDATED) {
                    isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
                    if (canRenderActively()) {
                        pendingSpecRefresh = false
                        refreshActiveSpec(forceReload = true)
                    } else {
                        pendingSpecRefresh = true
                        if (!isScreenCurrentlyInteractive()) {
                            hardStopRendering()
                        }
                    }
                }
            }
        }

        private val lockStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        screenInteractive = false
                        isLockScreenShowing = true
                        hardStopRendering()
                    }
                    Intent.ACTION_USER_PRESENT -> {
                        screenInteractive = powerManager?.isInteractive != false
                        isLockScreenShowing = false
                        if (canRenderActively()) {
                            resumeRenderingIfActive(
                                forceSpecReload = pendingSpecRefresh,
                                weatherSyncCooldownMs = UNLOCK_WEATHER_SYNC_COOLDOWN_MS,
                            )
                        } else {
                            pendingSpecRefresh = true
                            hardStopRendering()
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        screenInteractive = powerManager?.isInteractive != false
                        isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
                        if (canRenderActively()) {
                            resumeRenderingIfActive(
                                forceSpecReload = pendingSpecRefresh,
                                weatherSyncCooldownMs = null,
                            )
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
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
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
                activeSpec.seasonalConfig?.let {
                    configureEngineAdaptiveNightDimming(activeSpec)
                    seasonalEngine.configureTopLuminance(seasonalBgTopLuminance)
                    seasonalEngine.configure(
                        config = it,
                        width = surfaceWidth,
                        height = surfaceHeight,
                        isLockScreen = !isPreview && isLockScreenShowing,
                    )
                }
            }
            if (!isScreenCurrentlyInteractive()) {
                pendingSpecRefresh = true
                hardStopRendering()
                return
            }
            if (mediaPlayer == null && visible) {
                if (activeSpec.isRealTimeSeasonal()) {
                    if (liveSeasonalRunning) {
                        renderHandler?.post {
                            if (canRenderActively()) {
                                drawLiveSeasonalFrame(System.nanoTime())
                            }
                        }
                    } else {
                        startLiveSeasonalLoop()
                    }
                } else {
                    drawStaticCurrentSurface()
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                screenInteractive = powerManager?.isInteractive != false
                if (!isScreenCurrentlyInteractive()) {
                    hardStopRendering()
                    return
                }
                isLockScreenShowing = keyguardManager?.isKeyguardLocked == true
                resumeRenderingIfActive(
                    forceSpecReload = pendingSpecRefresh,
                    weatherSyncCooldownMs = PERIODIC_WEATHER_SYNC_COOLDOWN_MS,
                )
            } else {
                hardStopRendering()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            hardStopRendering()
            releaseMediaPlayer()
            synchronized(renderLock) {
                recycleBitmaps()
            }
        }

        override fun onDestroy() {
            super.onDestroy()
            overlaySuspendListeners.remove(overlaySuspendListener)
            activeEngines.remove(this)
            visible = false
            screenInteractive = false
            hardStopRendering()
            serviceScope.cancel()
            releaseMediaPlayer()
            synchronized(renderLock) {
                recycleBitmaps()
            }
            staticNightDimmingPass.release()
            seasonalEngine.release()
            unregisterReceivers()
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

            if (!visible || !isScreenCurrentlyInteractive()) {
                hardStopRendering()
                synchronized(renderLock) {
                    recycleBitmaps()
                    activeSpecKey = null
                }
                pendingSpecRefresh = true
            } else if (isRunningLow) {
                // Keep only the single actively-rendered bitmap resident under memory pressure.
                synchronized(renderLock) {
                    if (activeSpec.kind == WallpaperKind.PHOTO) {
                        seasonalBgBitmap?.let { if (!it.isRecycled) it.recycle() }
                        seasonalBgBitmap = null
                        seasonalBgTopLuminance = null
                    } else {
                        staticBitmap?.let { if (!it.isRecycled) it.recycle() }
                        staticBitmap = null
                    }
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

        private val overlaySuspendListener: (Boolean) -> Unit = { suspended ->
            if (suspended) {
                hardStopRendering()
            } else if (canRenderActively()) {
                resumeRenderingIfActive(
                    forceSpecReload = false,
                    weatherSyncCooldownMs = null,
                )
            }
        }

        private fun canRenderActively(): Boolean =
            visible && isScreenCurrentlyInteractive() && !isOverlaySuspended

        private fun hardStopRendering() {
            stopLiveSeasonalLoop()
            cancelStaticDimmingRefresh()
            cancelBackgroundSyncJobs()
            runCatching {
                val mp = mediaPlayer
                if (mp != null && mp.isPlaying) {
                    mp.pause()
                }
            }
        }

        private fun cancelBackgroundSyncJobs() {
            solarShuffleJob?.cancel()
            solarShuffleJob = null
            solarShuffleCheckInFlight = false
            dynamicWeatherJob?.cancel()
            dynamicWeatherJob = null
            dynamicWeatherSyncInFlight = false
        }

        private fun resumeRenderingIfActive(
            forceSpecReload: Boolean,
            weatherSyncCooldownMs: Long?,
        ) {
            if (!canRenderActively()) {
                hardStopRendering()
                return
            }
            pendingSpecRefresh = false
            syncEngineAdaptiveNightContrast(force = true)
            refreshActiveSpec(forceReload = forceSpecReload)
            maybeRotateSolarWindowShuffle()
            if (weatherSyncCooldownMs != null) {
                maybeSyncDynamicWeather(minIntervalMs = weatherSyncCooldownMs)
            }
            if (!canRenderActively()) {
                hardStopRendering()
                return
            }
            runCatching {
                val mp = mediaPlayer
                if (mp != null && !mp.isPlaying) {
                    mp.start()
                }
            }
            if (activeSpec.isRealTimeSeasonal() && mediaPlayer == null) {
                startLiveSeasonalLoop()
            } else if (activeSpec.kind == WallpaperKind.PHOTO && mediaPlayer == null) {
                scheduleStaticDimmingRefreshIfNeeded()
            }
        }

        override fun onComputeColors(): WallpaperColors? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
            val bmp = staticBitmap ?: seasonalBgBitmap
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

        private fun configureEngineAdaptiveNightDimming(spec: WallpaperSlotSpec) {
            val brightness = AdaptiveNightDimming.resolveActiveBrightnessScore(spec, activeHubState)
            val (sunrise, sunset) = SeasonalDynamicWeatherMapper.resolveSunMinutes(
                cachedSunriseMinutes = activeHubState.cachedSunriseMinutes,
                cachedSunsetMinutes = activeHubState.cachedSunsetMinutes,
            )
            seasonalEngine.configureAdaptiveNightDimming(
                enabled = brightness != null,
                brightnessScore = brightness,
                sunriseMinutes = sunrise,
                sunsetMinutes = sunset,
                twilightOffsetMinutes = activeHubState.twilightOffsetMinutes,
            )
            syncEngineAdaptiveNightContrast(force = true)
        }

        private fun syncEngineAdaptiveNightContrast(force: Boolean = false) {
            val nowElapsedMs = SystemClock.elapsedRealtime()
            if (!force && nowElapsedMs - lastAdaptiveContrastPollElapsedMs < 5_000L) return
            lastAdaptiveContrastPollElapsedMs = nowElapsedMs
            val adaptive = runCatching {
                readAdaptiveContrastState(
                    context = this@VeilWallpaperService,
                    config = resources.configuration,
                )
            }.getOrNull() ?: return
            seasonalEngine.configureAdaptiveNightContrast(
                isLowBrightness = adaptive.isLowBrightness,
                isDimOrBedtime = adaptive.isDimOrBedtime,
                brightnessFraction = adaptive.brightnessFraction,
                adaptiveNightContrastEnabled = adaptive.adaptiveNightContrastEnabled,
            )
        }

        private fun scheduleStaticDimmingRefreshIfNeeded() {
            cancelStaticDimmingRefresh()
            if (!canRenderActively() || activeSpec.kind != WallpaperKind.PHOTO || mediaPlayer != null) return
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
            val key = "$slotTag|${next.kind}|${next.mediaPath}|${next.fitMode}|${next.updatedAtMs}|${next.seasonalConfig}|$resolvedBrightness|${hub.cachedSunriseMinutes}|${hub.cachedSunsetMinutes}|${hub.twilightOffsetMinutes}"
            activeHubState = hub
            if (!forceReload && key == activeSpecKey) return

            val previous = activeSpec
            activeSpecKey = key
            activeSpec = next
            applyActiveSpecToSurface(next, previous)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { notifyColorsChanged() }
            }
        }

        private fun applyActiveSpecToSurface(spec: WallpaperSlotSpec, previous: WallpaperSlotSpec?) {
            val videoFile = spec.mediaPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            val useDirectSeasonalEngine = spec.kind == WallpaperKind.SEASONAL_VIDEO && spec.seasonalConfig != null

            if (!useDirectSeasonalEngine &&
                videoFile != null &&
                (spec.kind == WallpaperKind.VIDEO || spec.kind == WallpaperKind.SEASONAL_VIDEO)
            ) {
                stopLiveSeasonalLoop()
                releaseMediaPlayer()
                synchronized(renderLock) {
                    recycleBitmaps()
                }
                if (startVideoPlayback(videoFile.absolutePath, spec.fitMode)) {
                    return
                }
            }

            if (spec.kind == WallpaperKind.DARK_GRADIENT) {
                stopLiveSeasonalLoop()
                releaseMediaPlayer()
                synchronized(renderLock) {
                    recycleBitmaps()
                }
                drawStaticCurrentSurface()
                return
            }

            if (spec.kind == WallpaperKind.PHOTO && spec.mediaPath != null) {
                stopLiveSeasonalLoop()
                releaseMediaPlayer()
                val nextBitmap = decodeEngineWallpaperBitmap(spec.mediaPath, spec.fitMode)
                var outgoingStatic: Bitmap?
                var outgoingSeasonal: Bitmap?
                synchronized(renderLock) {
                    outgoingStatic = staticBitmap
                    outgoingSeasonal = seasonalBgBitmap
                    staticBitmap = nextBitmap
                    seasonalBgBitmap = null
                    seasonalBgTopLuminance = null
                }
                drawStaticCurrentSurface()
                outgoingStatic?.let { if (it !== nextBitmap && !it.isRecycled) it.recycle() }
                outgoingSeasonal?.let { if (it !== nextBitmap && !it.isRecycled) it.recycle() }
                scheduleStaticDimmingRefreshIfNeeded()
                return
            }

            cancelStaticDimmingRefresh()
            val seasonal = spec.seasonalConfig ?: SeasonalWallpaperConfig(fitMode = spec.fitMode)
            val prevSeasonal = previous?.seasonalConfig
            val sameSeasonalStream = previous?.kind == WallpaperKind.SEASONAL_VIDEO &&
                prevSeasonal != null &&
                prevSeasonal == seasonal &&
                mediaPlayer == null

            if (sameSeasonalStream) {
                synchronized(renderLock) {
                    configureEngineAdaptiveNightDimming(spec)
                    seasonalEngine.configureTopLuminance(seasonalBgTopLuminance)
                    seasonalEngine.configure(
                        config = seasonal,
                        width = surfaceWidth,
                        height = surfaceHeight,
                        isLockScreen = !isPreview && isLockScreenShowing,
                    )
                }
                if (canRenderActively()) {
                    startLiveSeasonalLoop()
                } else {
                    stopLiveSeasonalLoop()
                    if (isScreenCurrentlyInteractive()) {
                        drawLiveSeasonalFrame(0L)
                    }
                }
                return
            }

            stopLiveSeasonalLoop()
            releaseMediaPlayer()
            val nextSeasonalBitmap = seasonal.backgroundPhotoPath?.let { path ->
                decodeEngineWallpaperBitmap(path, seasonal.fitMode)
            }
            val nextTopLuminance = nextSeasonalBitmap?.let {
                WallpaperBrightnessScorer.computeTopRegionLuminance(it)
            }
            var outgoingStatic: Bitmap?
            var outgoingSeasonal: Bitmap?
            synchronized(renderLock) {
                outgoingStatic = staticBitmap
                outgoingSeasonal = seasonalBgBitmap
                staticBitmap = null
                seasonalBgBitmap = nextSeasonalBitmap
                seasonalBgTopLuminance = nextTopLuminance
                configureEngineAdaptiveNightDimming(spec)
                seasonalEngine.configureTopLuminance(seasonalBgTopLuminance)
                seasonalEngine.resetSimulation(
                    config = seasonal,
                    width = surfaceWidth,
                    height = surfaceHeight,
                    isLockScreen = !isPreview && isLockScreenShowing,
                )
                lastFrameNanos = 0L
                elapsedSec = 0f
            }
            if (canRenderActively()) {
                startLiveSeasonalLoop()
            } else {
                stopLiveSeasonalLoop()
                if (isScreenCurrentlyInteractive()) {
                    drawLiveSeasonalFrame(0L)
                }
            }
            outgoingStatic?.let { if (it !== nextSeasonalBitmap && !it.isRecycled) it.recycle() }
            outgoingSeasonal?.let { if (it !== nextSeasonalBitmap && !it.isRecycled) it.recycle() }
        }

        private fun startVideoPlayback(path: String, fitMode: String): Boolean {
            val surface = runCatching { surfaceHolder.surface }.getOrNull()
            if (surface == null || !surface.isValid) return false

            return runCatching {
                val player = MediaPlayer()
                player.setSurface(surface)
                player.setDataSource(path)
                player.isLooping = true
                player.setVolume(0f, 0f)
                player.setVideoScalingMode(
                    if (fitMode == WallpaperFitMode.CONTAIN) {
                        MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT
                    } else {
                        MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                    },
                )
                player.setOnErrorListener { _, _, _ ->
                    releaseMediaPlayer()
                    val fallbackSeasonal = activeSpec.seasonalConfig
                    if (fallbackSeasonal != null) {
                        val nextFallbackBitmap = fallbackSeasonal.backgroundPhotoPath?.let { p ->
                            decodeEngineWallpaperBitmap(p, fallbackSeasonal.fitMode)
                        }
                        val nextFallbackLuma = nextFallbackBitmap?.let {
                            WallpaperBrightnessScorer.computeTopRegionLuminance(it)
                        }
                        var outgoingStatic: Bitmap?
                        var outgoingSeasonal: Bitmap?
                        synchronized(renderLock) {
                            outgoingStatic = staticBitmap
                            outgoingSeasonal = seasonalBgBitmap
                            staticBitmap = null
                            seasonalBgBitmap = nextFallbackBitmap
                            seasonalBgTopLuminance = nextFallbackLuma
                            configureEngineAdaptiveNightDimming(activeSpec)
                            seasonalEngine.configureTopLuminance(seasonalBgTopLuminance)
                            seasonalEngine.resetSimulation(
                                config = fallbackSeasonal,
                                width = surfaceWidth,
                                height = surfaceHeight,
                                isLockScreen = !isPreview && isLockScreenShowing,
                            )
                            lastFrameNanos = 0L
                            elapsedSec = 0f
                        }
                        if (canRenderActively()) startLiveSeasonalLoop()
                        outgoingStatic?.let { if (it !== nextFallbackBitmap && !it.isRecycled) it.recycle() }
                        outgoingSeasonal?.let { if (it !== nextFallbackBitmap && !it.isRecycled) it.recycle() }
                    }
                    true
                }
                player.prepare()
                if (canRenderActively()) {
                    player.start()
                }
                mediaPlayer = player
                true
            }.getOrElse {
                releaseMediaPlayer()
                false
            }
        }

        private fun startLiveSeasonalLoop() {
            if (!canRenderActively()) return
            synchronized(loopStateLock) {
                if (liveSeasonalRunning) return
                liveSeasonalRunning = true
            }
            val handler = renderHandler ?: run {
                synchronized(loopStateLock) {
                    liveSeasonalRunning = false
                }
                return
            }
            handler.removeCallbacks(stopLoopRunnable)
            handler.removeCallbacks(startLoopRunnable)
            handler.post(startLoopRunnable)
        }

        private fun stopLiveSeasonalLoop() {
            synchronized(loopStateLock) {
                liveSeasonalRunning = false
            }
            val handler = renderHandler ?: return
            handler.removeCallbacks(startLoopRunnable)
            handler.removeCallbacks(stopLoopRunnable)
            if (Thread.currentThread() === renderThread) {
                stopLoopRunnable.run()
            } else {
                handler.post(stopLoopRunnable)
            }
        }

        private fun drawLiveSeasonalFrame(frameTimeNanos: Long = System.nanoTime()) {
            val holder = surfaceHolder
            if (!holder.surface.isValid) return

            val canvas: Canvas? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
            }.getOrNull()

            if (canvas != null) {
                try {
                    synchronized(renderLock) {
                        val dtSec = computeFrameDeltaSec(
                            previousFrameNanos = lastFrameNanos,
                            frameTimeNanos = frameTimeNanos,
                        )
                        if (frameTimeNanos > 0L) {
                            lastFrameNanos = frameTimeNanos
                        }
                        elapsedSec += dtSec
                        syncEngineAdaptiveNightContrast(force = false)

                        seasonalEngine.renderFrame(
                            canvas = canvas,
                            backgroundBitmap = seasonalBgBitmap,
                            dtSec = dtSec,
                            elapsedSec = elapsedSec,
                        )
                    }
                } finally {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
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

        private fun releaseMediaPlayer() {
            val player = mediaPlayer ?: return
            mediaPlayer = null
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.reset() }
            runCatching { player.release() }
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
            seasonalBgBitmap?.let { if (!it.isRecycled) it.recycle() }
            seasonalBgBitmap = null
            seasonalBgTopLuminance = null
        }

        private fun WallpaperSlotSpec.isRealTimeSeasonal(): Boolean =
            kind == WallpaperKind.SEASONAL_VIDEO &&
                (seasonalConfig != null || mediaPath.isNullOrBlank() || mediaPlayer == null)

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

        private fun maybeSyncDynamicWeather(minIntervalMs: Long) {
            if (!canRenderActively() || dynamicWeatherSyncInFlight) return
            val config = WallpaperConfigStore.read(this@VeilWallpaperService)
            val homeDynamic = config.home.seasonalConfig?.dynamicWeatherEnabled == true
            val lockDynamic = config.lock.seasonalConfig?.dynamicWeatherEnabled == true
            if (!homeDynamic && !lockDynamic) return

            val needsInitialResolve =
                (homeDynamic && config.home.seasonalConfig?.atmospherePreset == SeasonalAtmospherePreset.NONE) ||
                    (lockDynamic && config.lock.seasonalConfig?.atmospherePreset == SeasonalAtmospherePreset.NONE)

            val elapsed = SystemClock.elapsedRealtime() - lastDynamicWeatherSyncElapsedMs
            if (!needsInitialResolve && lastDynamicWeatherSyncElapsedMs > 0L && elapsed < minIntervalMs) {
                return
            }

            dynamicWeatherSyncInFlight = true
            dynamicWeatherJob?.cancel()
            dynamicWeatherJob = serviceScope.launch {
                try {
                    val weatherRepo = WeatherRepository(applicationContext)
                    if (!weatherRepo.hasLocationPermission()) return@launch
                    val fetched = weatherRepo.fetchCurrentWeather()
                    lastDynamicWeatherSyncElapsedMs = SystemClock.elapsedRealtime()
                    if (fetched !is WeatherState.Loaded) return@launch

                    val latest = WallpaperConfigStore.read(applicationContext)
                    val scoredHub = WallpaperBrightnessScorer.ensureCachedScores(latest.hubState)
                    val nextHub = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
                        state = scoredHub,
                        weatherState = fetched,
                    )
                    val activeMediaChanged =
                        nextHub.activePhotoIndex != latest.hubState.activePhotoIndex ||
                            nextHub.activeVideoIndex != latest.hubState.activeVideoIndex ||
                            nextHub.activeVideoPath != latest.hubState.activeVideoPath
                    val nextHome = applyDynamicWeatherToSlot(latest.home, fetched, nextHub)
                    val nextLock = applyDynamicWeatherToSlot(latest.lock, fetched, nextHub)
                    val prefsRepo = LauncherPreferencesRepository(applicationContext)
                    if (activeMediaChanged) {
                        WallpaperMediaManager.syncTrackingSlotsWithHub(
                            context = applicationContext,
                            hubState = nextHub,
                            weatherState = fetched,
                            currentHome = nextHome,
                            currentLock = nextLock,
                            prefsRepository = prefsRepo,
                        )
                        renderHandler?.post {
                            if (canRenderActively()) {
                                refreshActiveSpec(forceReload = true)
                            } else {
                                pendingSpecRefresh = true
                            }
                        }
                    } else if (nextHome != latest.home || nextLock != latest.lock || nextHub != latest.hubState) {
                        prefsRepo.setWallpaperSpecs(
                            homeSpec = nextHome,
                            lockSpec = nextLock,
                            hubState = nextHub,
                        )
                        renderHandler?.post {
                            if (canRenderActively()) {
                                refreshActiveSpec(forceReload = false)
                            } else {
                                pendingSpecRefresh = true
                            }
                        }
                    }
                    SolarShuffleScheduler.syncSchedule(
                        context = applicationContext,
                        hubState = nextHub,
                        weatherState = fetched,
                    )
                } finally {
                    dynamicWeatherSyncInFlight = false
                }
            }
        }

        private fun applyDynamicWeatherToSlot(
            spec: WallpaperSlotSpec,
            loaded: WeatherState.Loaded,
            hubState: WallpaperHubState,
        ): WallpaperSlotSpec {
            val seasonal = spec.seasonalConfig ?: return spec
            if (!seasonal.dynamicWeatherEnabled) return spec
            val nextSeasonal = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
                config = seasonal,
                weatherState = loaded,
                previewOverrideMode = hubState.previewWeatherMode,
            )
            return if (nextSeasonal != seasonal) {
                spec.copy(
                    seasonalConfig = nextSeasonal,
                    updatedAtMs = System.currentTimeMillis(),
                )
            } else {
                spec
            }
        }
    }

    internal companion object {
        internal const val MAX_FRAME_DT_SEC = 0.05f
        internal const val UNLOCK_WEATHER_SYNC_COOLDOWN_MS = 5L * 60L * 1000L
        internal const val PERIODIC_WEATHER_SYNC_COOLDOWN_MS = 15L * 60L * 1000L
        internal const val STATIC_NIGHT_DIMMING_REFRESH_MS = 30_000L

        @Volatile
        private var isOverlaySuspended: Boolean = false
        private val overlaySuspendListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()

        fun setOverlaySuspended(suspended: Boolean) {
            if (isOverlaySuspended == suspended) return
            isOverlaySuspended = suspended
            overlaySuspendListeners.forEach { listener -> listener(suspended) }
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
                else -> WallpaperSlotSpec(
                    kind = WallpaperKind.SEASONAL_VIDEO,
                    seasonalConfig = SeasonalWallpaperConfig(),
                )
            }
        }
    }
}
