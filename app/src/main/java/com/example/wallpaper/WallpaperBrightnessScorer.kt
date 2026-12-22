package com.example.wallpaper

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import com.example.model.WallpaperHubState
import com.example.model.WallpaperShuffleResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.max

/**
 * Computes and caches average Rec. 709 relative luminance brightness scores (0.0f..1.0f)
 * for uploaded wallpaper photos and videos so solar window sorting and shuffling run with zero lag.
 */
object WallpaperBrightnessScorer {

    const val DEFAULT_BRIGHTNESS_SCORE = WallpaperShuffleResolver.DEFAULT_BRIGHTNESS_SCORE
    const val TOP_LUMINANCE_REGION_FRACTION = TopLuminanceWeatherRules.TOP_LUMINANCE_REGION_FRACTION
    private const val MAX_SAMPLE_DIM_PX = 128
    private const val MAX_SAMPLES_PER_AXIS = 24
    private const val MAX_TOP_LUMA_CACHE_ENTRIES = 64

    private val topLuminanceCacheLock = Any()
    private val topLuminanceCache = object : LinkedHashMap<String, Float>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
            size > MAX_TOP_LUMA_CACHE_ENTRIES
    }

    /**
     * Computes average relative luminance (0.0f..1.0f) across the entire [bitmap] using a uniform grid sample.
     */
    fun computeBitmapBrightness(bitmap: Bitmap): Float =
        computeRegionLuminance(bitmap = bitmap, topFraction = 1.0f)

    /**
     * Computes average Rec. 709 relative luminance (0.0f..1.0f) strictly across the top [topFraction]
     * (default 40%) of [bitmap], kept separate from full-photo brightness scoring.
     */
    fun computeTopRegionLuminance(
        bitmap: Bitmap,
        topFraction: Float = TOP_LUMINANCE_REGION_FRACTION,
    ): Float = computeRegionLuminance(
        bitmap = bitmap,
        topFraction = topFraction.coerceIn(0.05f, 1.0f),
    )

    private fun computeRegionLuminance(
        bitmap: Bitmap,
        topFraction: Float,
    ): Float {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return DEFAULT_BRIGHTNESS_SCORE
        }
        val softwareBitmap: Bitmap
        var createdCopy = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            softwareBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return DEFAULT_BRIGHTNESS_SCORE
            createdCopy = true
        } else {
            softwareBitmap = bitmap
        }

        return try {
            val width = softwareBitmap.width
            val height = softwareBitmap.height
            val sampleHeight = max(1, (height * topFraction).toInt()).coerceAtMost(height)
            val stepX = max(1, width / MAX_SAMPLES_PER_AXIS)
            val stepY = max(1, sampleHeight / MAX_SAMPLES_PER_AXIS)
            var sum = 0.0
            var count = 0
            var y = 0
            while (y < sampleHeight) {
                var x = 0
                while (x < width) {
                    val argb = softwareBitmap.getPixel(x, y)
                    val r = ((argb ushr 16) and 0xFF) / 255f
                    val g = ((argb ushr 8) and 0xFF) / 255f
                    val b = (argb and 0xFF) / 255f
                    sum += (0.2126f * r + 0.7152f * g + 0.0722f * b)
                    count++
                    x += stepX
                }
                y += stepY
            }
            if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else DEFAULT_BRIGHTNESS_SCORE
        } finally {
            if (createdCopy && !softwareBitmap.isRecycled) {
                softwareBitmap.recycle()
            }
        }
    }

    /**
     * Computes average Rec. 709 relative luminance (0.0f..1.0f) of the upper-sky portion of a
     * procedural sky gradient palette (top 2 stops, covering ~0%..42% height).
     */
    fun computePaletteTopLuminance(skyColors: IntArray): Float {
        if (skyColors.isEmpty()) return TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val count = minOf(2, skyColors.size)
        var sum = 0f
        for (i in 0 until count) {
            val argb = skyColors[i]
            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            sum += (0.2126f * r + 0.7152f * g + 0.0722f * b)
        }
        return (sum / count).coerceIn(0f, 1f)
    }

    /**
     * Decodes a compact downsampled bitmap from [path] and returns its full-photo average luminance (0.0f..1.0f).
     */
    fun scorePhotoFile(path: String): Float {
        val bmp = WallpaperMediaManager.decodeScaledBitmapFromFile(path, MAX_SAMPLE_DIM_PX)
            ?: return DEFAULT_BRIGHTNESS_SCORE
        return try {
            computeBitmapBrightness(bmp)
        } finally {
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    /**
     * Computes and caches the top-40% luminance (0.0f..1.0f) for a photo file at [path].
     * Recomputes automatically if the file changes (tracked via path, mtime, and file size).
     */
    fun scorePhotoTopLuminance(path: String): Float {
        val file = File(path)
        if (!file.exists() || !file.isFile) return TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val cacheKey = "photo|$path|${file.lastModified()}|${file.length()}"
        synchronized(topLuminanceCacheLock) {
            topLuminanceCache[cacheKey]?.let { return it }
        }
        val bmp = WallpaperMediaManager.decodeScaledBitmapFromFile(path, MAX_SAMPLE_DIM_PX)
            ?: return TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val computed = try {
            computeTopRegionLuminance(bmp)
        } finally {
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
        synchronized(topLuminanceCacheLock) {
            topLuminanceCache[cacheKey] = computed
        }
        return computed
    }

    /**
     * Extracts a single representative thumbnail frame from [path] via [MediaMetadataRetriever]
     * and computes its full-frame average luminance (0.0f..1.0f).
     */
    fun scoreVideoFile(path: String): Float =
        scoreVideoRegion(path = path, topFraction = 1.0f)

    /**
     * Computes and caches the top-40% luminance (0.0f..1.0f) for a representative frame of [path].
     */
    fun scoreVideoTopLuminance(path: String): Float {
        val file = File(path)
        if (!file.exists() || !file.isFile) return TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val cacheKey = "video|$path|${file.lastModified()}|${file.length()}"
        synchronized(topLuminanceCacheLock) {
            topLuminanceCache[cacheKey]?.let { return it }
        }
        val computed = scoreVideoRegion(path = path, topFraction = TOP_LUMINANCE_REGION_FRACTION)
        synchronized(topLuminanceCacheLock) {
            topLuminanceCache[cacheKey] = computed
        }
        return computed
    }

    private fun scoreVideoRegion(path: String, topFraction: Float): Float {
        val file = File(path)
        if (!file.exists() || !file.isFile) return DEFAULT_BRIGHTNESS_SCORE
        val retriever = MediaMetadataRetriever()
        var frame: Bitmap? = null
        return try {
            retriever.setDataSource(path)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            val sampleTimeUs = if (durationMs >= 1_500L) {
                minOf(durationMs / 3L, 1_500L) * 1_000L
            } else {
                0L
            }
            frame = extractCompactFrame(retriever, sampleTimeUs)
                ?: if (sampleTimeUs != 0L) extractCompactFrame(retriever, 0L) else null
            frame?.let { computeRegionLuminance(it, topFraction) } ?: DEFAULT_BRIGHTNESS_SCORE
        } catch (_: Throwable) {
            DEFAULT_BRIGHTNESS_SCORE
        } finally {
            frame?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
        }
    }

    private fun extractCompactFrame(retriever: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                MAX_SAMPLE_DIM_PX,
                MAX_SAMPLE_DIM_PX,
            ) ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
    }

    /**
     * Ensures every saved photo and video URI/path in [hubState] has a cached brightness score,
     * computing missing entries once on [Dispatchers.IO] and pruning removed entries.
     */
    suspend fun ensureCachedScores(hubState: WallpaperHubState): WallpaperHubState =
        withContext(Dispatchers.IO) {
            val photoPaths = hubState.photoPoolPaths
            val videoPaths = hubState.effectiveVideoPaths()
            val photoPathSet = photoPaths.toSet()
            val videoPathSet = videoPaths.toSet()

            val missingPhotos = photoPaths.any { it !in hubState.photoBrightnessScores }
            val missingVideos = videoPaths.any { it !in hubState.videoBrightnessScores }
            val stalePhotos = hubState.photoBrightnessScores.keys.any { it !in photoPathSet }
            val staleVideos = hubState.videoBrightnessScores.keys.any { it !in videoPathSet }

            if (!missingPhotos && !missingVideos && !stalePhotos && !staleVideos) {
                return@withContext hubState
            }

            val nextPhotoScores = LinkedHashMap<String, Float>(photoPaths.size)
            photoPaths.forEach { path ->
                coroutineContext.ensureActive()
                val existing = hubState.photoBrightnessScores[path]
                nextPhotoScores[path] = existing ?: scorePhotoFile(path)
            }

            val nextVideoScores = LinkedHashMap<String, Float>(videoPaths.size)
            videoPaths.forEach { path ->
                coroutineContext.ensureActive()
                val existing = hubState.videoBrightnessScores[path]
                nextVideoScores[path] = existing ?: scoreVideoFile(path)
            }

            hubState.copy(
                photoBrightnessScores = nextPhotoScores,
                videoBrightnessScores = nextVideoScores,
            )
        }
}
