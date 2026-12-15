package com.example.service

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.content.BroadcastReceiver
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
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.example.data.WallpaperConfigStore
import com.example.model.SeasonalWallpaperConfig
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.wallpaper.SeasonalWallpaperEngine
import com.example.wallpaper.WallpaperMediaManager
import java.io.File
import kotlin.math.max

/**
 * Android Live Wallpaper service powering Veil's video wallpapers, Seasonal Live Wallpaper Studio
 * loops, and independent Home Screen vs. Lock Screen wallpaper switching.
 */
class VeilWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = VeilEngine()

    private inner class VeilEngine : Engine() {

        private val mainHandler = Handler(Looper.getMainLooper())
        private val keyguardManager by lazy {
            getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }
        private val seasonalEngine = SeasonalWallpaperEngine()
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        private var surfaceWidth = 1080
        private var surfaceHeight = 2340
        private var visible = false
        private var receiversRegistered = false

        private var activeSpecKey: String? = null
        private var activeSpec: WallpaperSlotSpec = WallpaperSlotSpec()
        private var mediaPlayer: MediaPlayer? = null
        private var staticBitmap: Bitmap? = null
        private var seasonalBgBitmap: Bitmap? = null

        private var liveSeasonalRunning = false
        private var lastFrameNanos = 0L
        private var startFrameNanos = 0L

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!liveSeasonalRunning || !visible) return
                drawLiveSeasonalFrame(frameTimeNanos)
                if (liveSeasonalRunning && visible) {
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
        }

        private val lockAndConfigReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshActiveSpec(forceReload = intent?.action == WallpaperConfigStore.ACTION_WALLPAPER_CONFIG_UPDATED)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            registerReceivers()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            refreshActiveSpec(forceReload = true)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            activeSpec.seasonalConfig?.let { seasonalEngine.configure(it, surfaceWidth, surfaceHeight) }
            if (mediaPlayer == null) {
                if (liveSeasonalRunning && visible) {
                    drawLiveSeasonalFrame()
                } else {
                    drawStaticCurrentSurface()
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                refreshActiveSpec(forceReload = false)
                runCatching {
                    val mp = mediaPlayer
                    if (mp != null && !mp.isPlaying) {
                        mp.start()
                    }
                }
                if (activeSpec.isRealTimeSeasonal() && mediaPlayer == null) {
                    startLiveSeasonalLoop()
                }
            } else {
                stopLiveSeasonalLoop()
                runCatching {
                    val mp = mediaPlayer
                    if (mp != null && mp.isPlaying) {
                        mp.pause()
                    }
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            stopLiveSeasonalLoop()
            releaseMediaPlayer()
        }

        override fun onDestroy() {
            super.onDestroy()
            stopLiveSeasonalLoop()
            releaseMediaPlayer()
            recycleBitmaps()
            unregisterReceivers()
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
            if (receiversRegistered) return
            val filter = IntentFilter().apply {
                addAction(WallpaperConfigStore.ACTION_WALLPAPER_CONFIG_UPDATED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this@VeilWallpaperService,
                    lockAndConfigReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                receiversRegistered = true
            }
        }

        private fun unregisterReceivers() {
            if (!receiversRegistered) return
            runCatching { unregisterReceiver(lockAndConfigReceiver) }
            receiversRegistered = false
        }

        private fun resolveSpecForCurrentState(): WallpaperSlotSpec {
            val config = WallpaperConfigStore.read(this@VeilWallpaperService)
            val isLocked = !isPreview && (keyguardManager?.isKeyguardLocked == true)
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

        private fun refreshActiveSpec(forceReload: Boolean) {
            val next = resolveSpecForCurrentState()
            val key = "${next.kind}|${next.mediaPath}|${next.fitMode}|${next.updatedAtMs}|${next.seasonalConfig}"
            if (!forceReload && key == activeSpecKey) return

            activeSpecKey = key
            activeSpec = next
            applyActiveSpecToSurface(next)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { notifyColorsChanged() }
            }
        }

        private fun applyActiveSpecToSurface(spec: WallpaperSlotSpec) {
            stopLiveSeasonalLoop()
            releaseMediaPlayer()
            recycleBitmaps()

            val videoFile = spec.mediaPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            val canPlayVideoFile = videoFile != null &&
                (spec.kind == WallpaperKind.VIDEO || spec.kind == WallpaperKind.SEASONAL_VIDEO)

            if (canPlayVideoFile && videoFile != null) {
                if (startVideoPlayback(videoFile.absolutePath, spec.fitMode)) {
                    return
                }
            }

            if (spec.kind == WallpaperKind.PHOTO && spec.mediaPath != null) {
                staticBitmap = WallpaperMediaManager.decodeScaledBitmapFromFile(
                    spec.mediaPath,
                    max(surfaceWidth, surfaceHeight),
                )
                drawStaticCurrentSurface()
                return
            }

            val seasonal = spec.seasonalConfig ?: SeasonalWallpaperConfig()
            seasonalBgBitmap = seasonal.backgroundPhotoPath?.let { path ->
                WallpaperMediaManager.decodeScaledBitmapFromFile(path, max(surfaceWidth, surfaceHeight))
            }
            seasonalEngine.resetSimulation(seasonal, surfaceWidth, surfaceHeight)
            if (visible) {
                startLiveSeasonalLoop()
            } else {
                drawLiveSeasonalFrame()
            }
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
                        seasonalBgBitmap = fallbackSeasonal.backgroundPhotoPath?.let { p ->
                            WallpaperMediaManager.decodeScaledBitmapFromFile(p, max(surfaceWidth, surfaceHeight))
                        }
                        seasonalEngine.resetSimulation(fallbackSeasonal, surfaceWidth, surfaceHeight)
                        if (visible) startLiveSeasonalLoop()
                    }
                    true
                }
                player.prepare()
                if (visible) {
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
            if (liveSeasonalRunning) return
            liveSeasonalRunning = true
            lastFrameNanos = 0L
            if (startFrameNanos == 0L) startFrameNanos = System.nanoTime()
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }

        private fun stopLiveSeasonalLoop() {
            liveSeasonalRunning = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }

        private fun drawLiveSeasonalFrame(frameTimeNanos: Long = System.nanoTime()) {
            val holder = surfaceHolder
            if (!holder.surface.isValid) return
            val dtSec = if (lastFrameNanos > 0L) {
                ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            } else {
                0f
            }
            lastFrameNanos = frameTimeNanos
            if (startFrameNanos == 0L) startFrameNanos = frameTimeNanos
            val elapsedSec = (frameTimeNanos - startFrameNanos) / 1_000_000_000f

            val canvas: Canvas? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
            }.getOrNull()

            if (canvas != null) {
                try {
                    seasonalEngine.renderFrame(
                        canvas = canvas,
                        backgroundBitmap = seasonalBgBitmap,
                        dtSec = dtSec,
                        elapsedSec = elapsedSec,
                    )
                } finally {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        private fun drawStaticCurrentSurface() {
            val holder = surfaceHolder
            if (!holder.surface.isValid) return
            val canvas = runCatching { holder.lockCanvas() }.getOrNull() ?: return
            try {
                canvas.drawColor(Color.rgb(0x05, 0x07, 0x0c))
                val bmp = staticBitmap
                if (bmp != null && !bmp.isRecycled) {
                    val dst = WallpaperMediaManager.computeScaledDrawRect(
                        srcW = bmp.width,
                        srcH = bmp.height,
                        targetW = canvas.width,
                        targetH = canvas.height,
                        fitMode = activeSpec.fitMode,
                    )
                    val src = Rect(0, 0, bmp.width, bmp.height)
                    canvas.drawBitmap(bmp, src, dst, bitmapPaint)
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

        private fun recycleBitmaps() {
            staticBitmap?.let { if (!it.isRecycled) it.recycle() }
            staticBitmap = null
            seasonalBgBitmap?.let { if (!it.isRecycled) it.recycle() }
            seasonalBgBitmap = null
        }

        private fun WallpaperSlotSpec.isRealTimeSeasonal(): Boolean =
            kind == WallpaperKind.SEASONAL_VIDEO && (mediaPath.isNullOrBlank() || mediaPlayer == null)
    }
}
