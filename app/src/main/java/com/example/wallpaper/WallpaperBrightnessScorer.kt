package com.example.wallpaper

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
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

    /**
     * Computes average relative luminance (0.0f..1.0f) across the entire [bitmap] using a uniform grid sample.
     */
    fun computeBitmapBrightness(bitmap: Bitmap): Float =
        TopLuminanceWeatherRules.computeRegionLuminance(
            bitmap = bitmap,
            fallback = DEFAULT_BRIGHTNESS_SCORE,
        )

    /**
     * Computes average Rec. 709 relative luminance (0.0f..1.0f) strictly across the top [topFraction]
     * (default 40%) of [bitmap], kept separate from full-photo brightness scoring.
     */
    fun computeTopRegionLuminance(
        bitmap: Bitmap,
        topFraction: Float = TOP_LUMINANCE_REGION_FRACTION,
    ): Float = TopLuminanceWeatherRules.computeTopHalfLuminance(
        bitmap = bitmap,
        topFraction = topFraction,
    )

    /**
     * Computes average Rec. 709 relative luminance (0.0f..1.0f) of the upper-sky portion of a
     * procedural sky gradient palette (top 2 stops, covering ~0%..42% height).
     */
    fun computePaletteTopLuminance(skyColors: IntArray): Float {
        if (skyColors.isEmpty()) return TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val count = minOf(2, skyColors.size)
        var sum = 0f
        for (i in 0 until count) {
            sum += TopLuminanceWeatherRules.pixelRelativeLuminance(skyColors[i])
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
            if (TopLuminanceWeatherRules.getCachedSkyLuminance(WallpaperKind.PHOTO, path) == null) {
                TopLuminanceWeatherRules.cacheSkyLuminance(
                    WallpaperKind.PHOTO,
                    path,
                    TopLuminanceWeatherRules.computeTopHalfLuminance(bmp),
                )
            }
            computeBitmapBrightness(bmp)
        } finally {
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    /**
     * Computes and caches the top-40% luminance (0.0f..1.0f) for a photo file at [path].
     * Delegates to the unified [TopLuminanceWeatherRules] cache.
     */
    fun scorePhotoTopLuminance(path: String): Float =
        TopLuminanceWeatherRules.samplePhotoSkyLuminance(path)

    /**
     * Extracts a single representative thumbnail frame from [path] via [MediaMetadataRetriever]
     * and computes its full-frame average luminance (0.0f..1.0f).
     */
    fun scoreVideoFile(path: String): Float =
        scoreVideoRegion(path = path, topFraction = 1.0f)

    /**
     * Computes and caches the top-40% luminance (0.0f..1.0f) for a representative frame of [path].
     * Delegates to the unified [TopLuminanceWeatherRules] cache.
     */
    fun scoreVideoTopLuminance(path: String): Float =
        TopLuminanceWeatherRules.sampleVideoSkyLuminance(path)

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
            frame = TopLuminanceWeatherRules.extractScaledVideoFrame(
                retriever = retriever,
                timeUs = sampleTimeUs,
                maxDimPx = MAX_SAMPLE_DIM_PX,
            ) ?: if (sampleTimeUs != 0L) {
                TopLuminanceWeatherRules.extractScaledVideoFrame(
                    retriever = retriever,
                    timeUs = 0L,
                    maxDimPx = MAX_SAMPLE_DIM_PX,
                )
            } else {
                null
            }
            frame?.let {
                val sampleHeight = max(1, (it.height * topFraction.coerceIn(0.05f, 1.0f)).toInt())
                    .coerceAtMost(max(1, it.height))
                TopLuminanceWeatherRules.computeRegionLuminance(
                    bitmap = it,
                    left = 0,
                    top = 0,
                    right = it.width,
                    bottom = sampleHeight,
                    fallback = DEFAULT_BRIGHTNESS_SCORE,
                )
            } ?: DEFAULT_BRIGHTNESS_SCORE
        } catch (_: Throwable) {
            DEFAULT_BRIGHTNESS_SCORE
        } finally {
            frame?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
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
