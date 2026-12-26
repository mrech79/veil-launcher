package com.example.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import com.example.data.WallpaperConfigStore
import com.example.model.WallpaperKind
import com.example.wallpaper.TopLuminanceWeatherRules
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Samples the active wallpaper bitmap behind individual UI element bounding boxes on the home
 * screen and computes relative luminance L = 0.2126 * R + 0.7152 * G + 0.0722 * B (0f..1f).
 *
 * Handles live wallpapers, default wallpapers, and missing wallpaper/storage permissions
 * gracefully by falling back to [WallpaperColors] without requesting prohibited storage access.
 */
@Stable
class WallpaperLuminanceSampler {

    private val context: Context?
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bitmapLock = Any()

    @Volatile
    private var sampledBitmap: Bitmap? = null

    @Volatile
    private var fallbackLuminance: Float = DEFAULT_DARK_LUMINANCE

    @Volatile
    private var cachedSkyLuminance: Float? = null

    var revision by mutableIntStateOf(0)
        private set

    /**
     * Cached top-40% wallpaper luminance (`0.0f..1.0f`) computed separately from full-photo
     * and UI top-center luminance whenever the active wallpaper refreshes.
     */
    var topSkyLuminance by mutableFloatStateOf(DEFAULT_DARK_LUMINANCE)
        private set

    constructor(context: Context) {
        val appContext = context.applicationContext
        this.context = appContext
        val fallback = readWallpaperColorsLuminance(appContext)
        val config = runCatching { WallpaperConfigStore.read(appContext) }.getOrNull()
        val persistedSky = config?.let {
            TopLuminanceWeatherRules.resolveCachedSkyLuminance(it.home, it.hubState)
        }
        this.fallbackLuminance = fallback
        this.cachedSkyLuminance = persistedSky
        this.topSkyLuminance = persistedSky ?: fallback
    }

    /**
     * Direct constructor for unit tests with a synthetic bitmap and fallback luminance.
     */
    constructor(
        testBitmap: Bitmap?,
        fallbackLuminance: Float = DEFAULT_DARK_LUMINANCE,
    ) {
        this.context = null
        this.sampledBitmap = testBitmap
        this.fallbackLuminance = fallbackLuminance.coerceIn(0f, 1f)
        val initialSky = sampleTop40Luminance()
        this.cachedSkyLuminance = initialSky
        this.topSkyLuminance = initialSky
    }

    val hasSampledBitmap: Boolean
        get() = sampledBitmap?.let { !it.isRecycled && it.width > 0 && it.height > 0 } == true

    fun refreshAsync() {
        val ctx = context ?: return
        scope.launch {
            refreshAndSampleTopCenterLuminance()
        }
    }

    suspend fun refreshAndSampleTopCenterLuminance(): Float {
        val ctx = context ?: return sampleTopCenterLuminance()
        val result = withContext(Dispatchers.Default) {
            loadDownsampledWallpaper(ctx)
        }
        val previous: Bitmap?
        synchronized(bitmapLock) {
            previous = sampledBitmap
            sampledBitmap = result.bitmap
            fallbackLuminance = result.fallbackLuminance
            cachedSkyLuminance = result.skyLuminance
        }
        if (previous != null && previous !== result.bitmap && !previous.isRecycled) {
            previous.recycle()
        }
        topSkyLuminance = result.skyLuminance
        revision++
        return sampleTopCenterLuminance()
    }

    fun trimMemory() {
        val previous: Bitmap?
        synchronized(bitmapLock) {
            previous = sampledBitmap
            sampledBitmap = null
        }
        if (previous != null && !previous.isRecycled) {
            previous.recycle()
        }
    }

    fun release() {
        scope.cancel()
        trimMemory()
    }

    /**
     * Computes average relative luminance (`0f..1f`) strictly from the top 40% of the active
     * wallpaper bitmap, returning the cached `skyLuminance` before falling back to
     * [fallbackLuminance] when no bitmap is currently resident in memory.
     */
    fun sampleTop40Luminance(): Float {
        val bitmap = sampledBitmap
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return cachedSkyLuminance ?: fallbackLuminance
        }
        val fallback = cachedSkyLuminance ?: fallbackLuminance
        return TopLuminanceWeatherRules.computeTopHalfLuminance(
            bitmap = bitmap,
            topFraction = TopLuminanceWeatherRules.TOP_LUMINANCE_REGION_FRACTION,
            fallback = fallback,
        )
    }

    /**
     * Samples the average relative luminance (0f..1f) of the top/center wallpaper region behind
     * the header widget and home screen icons.
     */
    fun sampleTopCenterLuminance(): Float {
        val bitmap = sampledBitmap
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return fallbackLuminance
        }
        val left = (bitmap.width * 0.10f).toInt().coerceIn(0, bitmap.width - 1)
        val top = (bitmap.height * 0.06f).toInt().coerceIn(0, bitmap.height - 1)
        val right = (bitmap.width * 0.90f).roundToInt().coerceIn(left + 1, bitmap.width)
        val bottom = (bitmap.height * 0.68f).roundToInt().coerceIn(top + 1, bitmap.height)
        return averageLuminanceInRect(bitmap, left, top, right, bottom)
    }

    /**
     * Computes average relative luminance (0f..1f) of the wallpaper region directly behind
     * [boundsInScreen] mapped into a screen container of [screenSize].
     */
    fun sampleRegionLuminance(
        boundsInScreen: Rect,
        screenSize: IntSize,
    ): Float {
        val bitmap = sampledBitmap
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return fallbackLuminance
        }
        if (screenSize.width <= 0 || screenSize.height <= 0 || boundsInScreen.isEmpty) {
            return sampleFullBitmapLuminance(bitmap)
        }

        val screenW = screenSize.width.toFloat()
        val screenH = screenSize.height.toFloat()
        val bmW = bitmap.width
        val bmH = bitmap.height

        // Center-crop scale mapping identical to Android's WallpaperManager surface crop
        val scale = max(screenW / bmW.toFloat(), screenH / bmH.toFloat())
        val scaledW = bmW * scale
        val scaledH = bmH * scale
        val offsetX = (screenW - scaledW) / 2f
        val offsetY = (screenH - scaledH) / 2f

        val clampedLeft = boundsInScreen.left.coerceIn(0f, screenW)
        val clampedTop = boundsInScreen.top.coerceIn(0f, screenH)
        val clampedRight = boundsInScreen.right.coerceIn(clampedLeft, screenW)
        val clampedBottom = boundsInScreen.bottom.coerceIn(clampedTop, screenH)

        val bmpLeft = ((clampedLeft - offsetX) / scale).toInt().coerceIn(0, bmW - 1)
        val bmpTop = ((clampedTop - offsetY) / scale).toInt().coerceIn(0, bmH - 1)
        val bmpRight = ((clampedRight - offsetX) / scale).roundToInt().coerceIn(bmpLeft + 1, bmW)
        val bmpBottom = ((clampedBottom - offsetY) / scale).roundToInt().coerceIn(bmpTop + 1, bmH)

        return averageLuminanceInRect(bitmap, bmpLeft, bmpTop, bmpRight, bmpBottom)
    }

    /**
     * Extracts and refracts a circular patch of the active wallpaper directly beneath
     * [boundsInScreen] using convex spherical lens optics (center magnification, outer barrel
     * refraction, and subtle chromatic dispersion near the curved glass rim).
     */
    fun extractRefractedDomePatch(
        boundsInScreen: Rect,
        screenSize: IntSize,
        outputSizePx: Int = 96,
    ): ImageBitmap? {
        val bitmap = sampledBitmap
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 1 || bitmap.height <= 1) {
            return null
        }
        if (screenSize.width <= 0 || screenSize.height <= 0 || boundsInScreen.isEmpty) {
            return null
        }
        val size = outputSizePx.coerceIn(48, 128)
        val screenW = screenSize.width.toFloat()
        val screenH = screenSize.height.toFloat()
        val bmW = bitmap.width
        val bmH = bitmap.height

        // Center-crop scale mapping matching Android's WallpaperManager surface crop
        val scale = max(screenW / bmW.toFloat(), screenH / bmH.toFloat())
        val scaledW = bmW * scale
        val scaledH = bmH * scale
        val offsetX = (screenW - scaledW) / 2f
        val offsetY = (screenH - scaledH) / 2f

        val centerBmpX = (boundsInScreen.center.x - offsetX) / scale
        val centerBmpY = (boundsInScreen.center.y - offsetY) / scale
        val radiusBmp = ((boundsInScreen.width + boundsInScreen.height) * 0.25f / scale).coerceAtLeast(4f)

        val srcPixels = IntArray(bmW * bmH)
        bitmap.getPixels(srcPixels, 0, bmW, 0, 0, bmW, bmH)
        val outPixels = IntArray(size * size)
        val half = (size - 1) * 0.5f
        val invHalf = 1f / half

        fun sampleChannel(fx: Float, fy: Float, shift: Int): Int {
            val cx = fx.coerceIn(0f, (bmW - 1).toFloat())
            val cy = fy.coerceIn(0f, (bmH - 1).toFloat())
            val x0 = cx.toInt()
            val y0 = cy.toInt()
            val x1 = (x0 + 1).coerceAtMost(bmW - 1)
            val y1 = (y0 + 1).coerceAtMost(bmH - 1)
            val tx = cx - x0
            val ty = cy - y0

            val c00 = (srcPixels[y0 * bmW + x0] ushr shift) and 0xFF
            val c10 = (srcPixels[y0 * bmW + x1] ushr shift) and 0xFF
            val c01 = (srcPixels[y1 * bmW + x0] ushr shift) and 0xFF
            val c11 = (srcPixels[y1 * bmW + x1] ushr shift) and 0xFF

            val top = c00 + (c10 - c00) * tx
            val bottom = c01 + (c11 - c01) * tx
            return (top + (bottom - top) * ty).roundToInt().coerceIn(0, 255)
        }

        for (py in 0 until size) {
            val ny = (py - half) * invHalf
            val ny2 = ny * ny
            val rowOffset = py * size
            for (px in 0 until size) {
                val nx = (px - half) * invHalf
                val r2 = nx * nx + ny2
                if (r2 > 1.0f) {
                    outPixels[rowOffset + px] = 0
                    continue
                }
                val r = kotlin.math.sqrt(r2)
                // Convex dome refraction: ~1.28x center magnification transitioning into steep
                // spherical bending near the glass rim (r -> 1.0 pulls surrounding rays inward).
                val domeBend = 0.78f + 0.34f * r2 * r2
                val refractedX = centerBmpX + nx * radiusBmp * domeBend
                val refractedY = centerBmpY + ny * radiusBmp * domeBend

                // Subtle chromatic dispersion near steep outer curvature (r > 0.68)
                val dispersion = ((r - 0.68f).coerceAtLeast(0f) / 0.32f) * 0.045f * radiusBmp
                val dirX = if (r > 0.001f) nx / r else 0f
                val dirY = if (r > 0.001f) ny / r else 0f

                val red = sampleChannel(refractedX + dirX * dispersion, refractedY + dirY * dispersion, 16)
                val green = sampleChannel(refractedX, refractedY, 8)
                val blue = sampleChannel(refractedX - dirX * dispersion, refractedY - dirY * dispersion, 0)

                val edgeAlpha = if (r > 0.96f) {
                    ((1f - r) / 0.04f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val alpha = (edgeAlpha * 255f).roundToInt().coerceIn(0, 255)
                outPixels[rowOffset + px] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }

        val outBmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        outBmp.setPixels(outPixels, 0, size, 0, 0, size, size)
        return outBmp.asImageBitmap()
    }

    private fun sampleFullBitmapLuminance(bitmap: Bitmap): Float =
        averageLuminanceInRect(bitmap, 0, 0, bitmap.width, bitmap.height)

    private fun averageLuminanceInRect(
        bitmap: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ): Float {
        val width = (right - left).coerceAtLeast(1)
        val height = (bottom - top).coerceAtLeast(1)
        val stepX = max(1, width / MAX_SAMPLES_PER_AXIS)
        val stepY = max(1, height / MAX_SAMPLES_PER_AXIS)

        var sum = 0.0
        var count = 0
        var y = top
        while (y < bottom) {
            var x = left
            while (x < right) {
                val pixel = bitmap.getPixel(x, y)
                sum += pixelRelativeLuminance(pixel)
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else fallbackLuminance
    }

    private data class LoadedWallpaper(
        val bitmap: Bitmap?,
        val fallbackLuminance: Float,
        val skyLuminance: Float,
    )

    private fun loadDownsampledWallpaper(ctx: Context): LoadedWallpaper {
        val config = WallpaperConfigStore.read(ctx)
        val homeSpec = config.home
        val cachedSpecSky = TopLuminanceWeatherRules.resolveCachedSkyLuminance(homeSpec, config.hubState)
        when (homeSpec.kind) {
            WallpaperKind.PHOTO -> {
                val path = TopLuminanceWeatherRules.normalizeLocalPath(homeSpec.mediaPath)
                if (path != null) {
                    val customBmp = runCatching {
                        WallpaperMediaManager.decodeScaledBitmapFromFile(path, MAX_SAMPLED_DIMENSION_PX)
                    }.getOrNull()
                    if (customBmp != null) {
                        val skyLuma = TopLuminanceWeatherRules.computeTopHalfLuminance(customBmp)
                        TopLuminanceWeatherRules.cacheSkyLuminance(WallpaperKind.PHOTO, path, skyLuma)
                        return LoadedWallpaper(
                            bitmap = customBmp,
                            fallbackLuminance = sampleFullBitmapLuminance(customBmp),
                            skyLuminance = skyLuma,
                        )
                    }
                }
            }

            WallpaperKind.VIDEO -> {
                val videoPath = WallpaperMediaManager.resolveValidVideoPath(
                    hubState = config.hubState,
                    preferredPath = homeSpec.mediaPath,
                    allowPoolFallback = homeSpec.tracksHubSource,
                )
                if (videoPath != null) {
                    val extracted = extractCompactVideoFrame(videoPath)
                    if (extracted != null) {
                        val (frameBmp, skyLuma) = extracted
                        TopLuminanceWeatherRules.cacheSkyLuminance(WallpaperKind.VIDEO, videoPath, skyLuma)
                        return LoadedWallpaper(
                            bitmap = frameBmp,
                            fallbackLuminance = sampleFullBitmapLuminance(frameBmp),
                            skyLuminance = skyLuma,
                        )
                    }
                }
                if (cachedSpecSky != null) {
                    return LoadedWallpaper(
                        bitmap = null,
                        fallbackLuminance = cachedSpecSky,
                        skyLuminance = cachedSpecSky,
                    )
                }
            }

            WallpaperKind.DARK_GRADIENT -> {
                val darkLuma = TopLuminanceWeatherRules.DARK_GRADIENT_SKY_LUMINANCE
                return LoadedWallpaper(
                    bitmap = null,
                    fallbackLuminance = darkLuma,
                    skyLuminance = darkLuma,
                )
            }

            else -> Unit
        }

        val wm = runCatching { WallpaperManager.getInstance(ctx) }.getOrNull()
            ?: return LoadedWallpaper(
                bitmap = null,
                fallbackLuminance = cachedSpecSky ?: DEFAULT_DARK_LUMINANCE,
                skyLuminance = cachedSpecSky ?: DEFAULT_DARK_LUMINANCE,
            )
        val colorsFallback = readWallpaperColorsLuminanceFromManager(wm)
        val fallbackSky = cachedSpecSky ?: colorsFallback

        // Live wallpapers do not expose a static backing bitmap cleanly; use cached skyLuminance or WallpaperColors.
        val isLiveWallpaper = runCatching { wm.wallpaperInfo != null }.getOrDefault(false)
        if (isLiveWallpaper) {
            return LoadedWallpaper(
                bitmap = null,
                fallbackLuminance = fallbackSky,
                skyLuminance = fallbackSky,
            )
        }

        val drawable = runCatching {
            wm.peekDrawable() ?: wm.drawable
        }.getOrNull() ?: return LoadedWallpaper(
            bitmap = null,
            fallbackLuminance = fallbackSky,
            skyLuminance = fallbackSky,
        )

        val compactBitmap = runCatching {
            drawableToCompactBitmap(drawable, MAX_SAMPLED_DIMENSION_PX)
        }.getOrNull() ?: return LoadedWallpaper(
            bitmap = null,
            fallbackLuminance = fallbackSky,
            skyLuminance = fallbackSky,
        )

        val effectiveFallback = sampleFullBitmapLuminance(compactBitmap)
        val skyLuma = cachedSpecSky ?: TopLuminanceWeatherRules.computeTopHalfLuminance(
            bitmap = compactBitmap,
            topFraction = TopLuminanceWeatherRules.TOP_LUMINANCE_REGION_FRACTION,
            fallback = effectiveFallback,
        )
        return LoadedWallpaper(
            bitmap = compactBitmap,
            fallbackLuminance = effectiveFallback,
            skyLuminance = skyLuma,
        )
    }

    private fun extractCompactVideoFrame(videoPath: String): Pair<Bitmap, Float>? {
        val retriever = MediaMetadataRetriever()
        var frame: Bitmap? = null
        return try {
            retriever.setDataSource(videoPath)
            frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    MAX_SAMPLED_DIMENSION_PX,
                    MAX_SAMPLED_DIMENSION_PX,
                ) ?: retriever.getFrameAtTime(0L)
            } else {
                retriever.getFrameAtTime(0L)
            } ?: return null
            // Compute top-40% skyLuminance prior to RGB_565 down-conversion to avoid dark-scene quantization drift.
            val skyLuma = TopLuminanceWeatherRules.computeTopHalfLuminance(frame)
            val scale = minOf(
                1f,
                MAX_SAMPLED_DIMENSION_PX.toFloat() / max(frame.width, frame.height).toFloat(),
            )
            val targetW = (frame.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (frame.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = if (targetW < frame.width || targetH < frame.height) {
                Bitmap.createScaledBitmap(frame, targetW, targetH, true)
            } else {
                frame
            }
            if (scaled !== frame && !frame.isRecycled) frame.recycle()
            frame = null
            if (scaled.config != Bitmap.Config.RGB_565) {
                val rgb565 = runCatching { scaled.copy(Bitmap.Config.RGB_565, false) }.getOrNull()
                if (rgb565 != null) {
                    if (!scaled.isRecycled) scaled.recycle()
                    return rgb565 to skyLuma
                }
            }
            scaled to skyLuma
        } catch (_: Throwable) {
            null
        } finally {
            frame?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
        }
    }

    private fun drawableToCompactBitmap(drawable: Drawable, maxDimPx: Int): Bitmap? {
        if (drawable is BitmapDrawable) {
            val src = drawable.bitmap
            if (src != null && !src.isRecycled && src.width > 0 && src.height > 0) {
                val scale = minOf(1f, maxDimPx.toFloat() / max(src.width, src.height).toFloat())
                val targetW = (src.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (src.height * scale).roundToInt().coerceAtLeast(1)
                val softwareSrc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    src.config == Bitmap.Config.HARDWARE
                ) {
                    src.copy(Bitmap.Config.ARGB_8888, false) ?: return null
                } else {
                    src
                }
                val scaled = Bitmap.createScaledBitmap(softwareSrc, targetW, targetH, true)
                if (softwareSrc !== src && softwareSrc !== scaled && !softwareSrc.isRecycled) {
                    softwareSrc.recycle()
                }
                if (scaled.config != Bitmap.Config.RGB_565) {
                    val rgb565 = runCatching { scaled.copy(Bitmap.Config.RGB_565, false) }.getOrNull()
                    if (rgb565 != null) {
                        if (scaled !== src && !scaled.isRecycled) scaled.recycle()
                        return rgb565
                    }
                }
                return scaled
            }
        }

        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: 128
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: 256
        val scale = minOf(1f, maxDimPx.toFloat() / max(intrinsicW, intrinsicH).toFloat())
        val targetW = (intrinsicW * scale).roundToInt().coerceAtLeast(1)
        val targetH = (intrinsicH * scale).roundToInt().coerceAtLeast(1)
        val out = createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
        val canvas = Canvas(out)
        drawable.setBounds(0, 0, targetW, targetH)
        drawable.draw(canvas)
        return out
    }

    private fun readWallpaperColorsLuminance(ctx: Context): Float {
        val wm = runCatching { WallpaperManager.getInstance(ctx) }.getOrNull()
            ?: return DEFAULT_DARK_LUMINANCE
        return readWallpaperColorsLuminanceFromManager(wm)
    }

    private fun readWallpaperColorsLuminanceFromManager(wm: WallpaperManager): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return DEFAULT_DARK_LUMINANCE
        val colors = runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
            ?: return DEFAULT_DARK_LUMINANCE
        return wallpaperColorsLuminance(colors)
    }

    private fun wallpaperColorsLuminance(colors: WallpaperColors): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return DEFAULT_DARK_LUMINANCE
        val primary = runCatching { pixelRelativeLuminance(colors.primaryColor.toArgb()) }.getOrNull()
        val secondary = runCatching { colors.secondaryColor?.toArgb()?.let(::pixelRelativeLuminance) }.getOrNull()
        val tertiary = runCatching { colors.tertiaryColor?.toArgb()?.let(::pixelRelativeLuminance) }.getOrNull()
        val weighted = when {
            primary == null -> null
            secondary != null && tertiary != null -> primary * 0.60f + secondary * 0.25f + tertiary * 0.15f
            secondary != null -> primary * 0.70f + secondary * 0.30f
            else -> primary
        }?.coerceIn(0f, 1f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hintsDarkText = (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
            if (hintsDarkText) {
                return if (weighted != null) {
                    if (weighted > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD) maxOf(weighted, 0.78f) else weighted
                } else {
                    0.78f
                }
            }
        }
        return weighted ?: DEFAULT_DARK_LUMINANCE
    }

    companion object {
        private const val MAX_SAMPLED_DIMENSION_PX = 256
        private const val MAX_SAMPLES_PER_AXIS = 20
        const val DEFAULT_DARK_LUMINANCE = 0.18f

        /**
         * Normalized relative luminance: L = 0.2126 * R + 0.7152 * G + 0.0722 * B (0.0..1.0).
         */
        fun pixelRelativeLuminance(argb: Int): Float {
            val r = android.graphics.Color.red(argb) / 255f
            val g = android.graphics.Color.green(argb) / 255f
            val b = android.graphics.Color.blue(argb) / 255f
            return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
        }
    }
}

val LocalWallpaperLuminanceSampler = compositionLocalOf<WallpaperLuminanceSampler?> { null }
val LocalScreenBoundsSize = compositionLocalOf { IntSize.Zero }
