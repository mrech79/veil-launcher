package com.example.wallpaper

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.os.Build
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.isRemovedBundledWallpaperUri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Dynamic atmospheric weather scaling profile derived from the top-40% luminance
 * (`topLuminance` in `0.0f..1.0f`) of the active wallpaper.
 *
 * Bright sky wallpapers receive fuller atmospheric density, opacity, and lighter cloud tints;
 * dark wallpapers automatically scale down overlay density/opacity and shift tints darker so
 * scenes remain crisp and unwashed.
 */
data class TopLuminanceWeatherProfile(
    val topLuminance: Float,
    /** Smoothly normalized sky brightness factor (`0f` very dark .. `1f` bright sky). */
    val skyBrightnessFactor: Float,
    /** Scales active fraction of organic cloud wisps/puffs (`0.40f..1.00f`). */
    val cloudDensityScale: Float,
    /** Scales overall cloud wisp/puff opacity (`0.28f..1.00f`). */
    val cloudOpacityScale: Float,
    /** Scales upper-sky slate tint wash behind Clouds (`0.22f..1.00f`). */
    val cloudWashOpacityScale: Float,
    /** `0f` = deep muted night-slate cloud tint, `1f` = airy daylight cumulus tint. */
    val cloudTintBrightness: Float,
    /** Scales active fraction of Overcast cloud billows (`0.40f..1.00f`). */
    val overcastDensityScale: Float,
    /** Scales Overcast canopy wash and cloud opacity (`0.28f..1.00f`). */
    val overcastOpacityScale: Float,
    /** `0f` = deeper muted charcoal-slate, `1f` = fuller brooding slate tint. */
    val overcastTintBrightness: Float,
    /** Preserves Fog's misty look with only a very slight reduction on dark skies (`0.84f..1.00f`). */
    val fogOpacityScale: Float,
    /** Gently softens Fog mist brightness on very dark skies (`0.88f..1.00f`). */
    val fogTintBrightness: Float,
    /** Restrains Dusk wash/glow on dark wallpapers while staying rich on bright skies (`0.56f..1.00f`). */
    val duskOpacityScale: Float,
    /** Gentle top-luminance scaling for other upper-sky atmosphere tints (`0.52f..1.00f`). */
    val generalSkyTintScale: Float,
)

/**
 * Single soft feathered lobe inside an organic cloud wisp or cumulus puff.
 */
data class OrganicCloudLobe(
    val dxNorm: Float,
    val dyNorm: Float,
    val rxScale: Float,
    val ryScale: Float,
    val alphaScale: Float,
    val isHighlight: Boolean = false,
    val angleOffsetDeg: Float = 0f,
)

/**
 * Varied-scale organic drifting cloud wisp/puff definition replacing horizontal row stripes.
 */
data class OrganicCloudSpec(
    val phaseX: Double,
    val speedX: Double,
    val yNorm: Float,
    val widthNorm: Float,
    val heightNorm: Float,
    val alpha: Float,
    val angleDeg: Float,
    val layerIndex: Int,
    val isWisp: Boolean,
    /** Normalized rank (`0f..0.86f`) used for smooth top-luminance density culling. */
    val densityRank: Float,
    val bobPeriodSec: Double,
    val bobPhase: Double,
    val lobes: List<OrganicCloudLobe>,
)

/**
 * Centralized top-half wallpaper luminance rules engine and organic cloud/shader builders used
 * by [com.example.ui.components.DynamicWeatherOverlay].
 */
object TopLuminanceWeatherRules {

    const val TOP_LUMINANCE_REGION_FRACTION = 0.40f
    const val DEFAULT_TOP_LUMINANCE = 0.35f
    const val DARK_GRADIENT_SKY_LUMINANCE = 0.06f
    const val DARK_SKY_LUMINANCE_FLOOR = 0.08f
    const val BRIGHT_SKY_LUMINANCE_CEIL = 0.70f
    const val TINT_BUCKET_COUNT = 16
    private const val MAX_SAMPLE_DIM_PX = 128
    private const val MAX_SAMPLES_PER_AXIS = 24
    private const val MAX_SKY_LUMINANCE_CACHE_ENTRIES = 64
    private const val KEY_PREFIX_PHOTO = "photo"
    private const val KEY_PREFIX_VIDEO = "video"

    private val skyLuminanceCacheLock = Any()
    private val skyLuminanceCache = object : LinkedHashMap<String, Float>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean =
            size > MAX_SKY_LUMINANCE_CACHE_ENTRIES
    }

    /** Soft vertical fade bounds keeping Cloudy (~25–30%) and Overcast (~35–40%) above mid-screen. */
    const val CLOUD_FEATHER_FADE_START = 0.22f
    const val CLOUD_FEATHER_FADE_END = 0.42f
    const val OVERCAST_CANOPY_FADE_END = 0.48f
    const val DUSK_VERTICAL_BLEND_END = 0.78f

    /**
     * Computes Rec. 709 relative luminance (`0.0f..1.0f`) from a packed ARGB integer.
     */
    fun pixelRelativeLuminance(argb: Int): Float {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
    }

    /**
     * Computes average Rec. 709 relative luminance (`0.0f..1.0f`) across the clamped rectangular
     * region `[left, right)` x `[top, bottom)` of [bitmap] via uniform grid sampling. Safely
     * copies API 26+ [Bitmap.Config.HARDWARE] bitmaps to `ARGB_8888` and recycles the temporary
     * copy before returning.
     */
    fun computeRegionLuminance(
        bitmap: Bitmap,
        left: Int = 0,
        top: Int = 0,
        right: Int = bitmap.width,
        bottom: Int = bitmap.height,
        maxSamplesPerAxis: Int = MAX_SAMPLES_PER_AXIS,
        fallback: Float = DEFAULT_TOP_LUMINANCE,
    ): Float {
        val safeFallback = if (fallback.isFinite()) fallback.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return safeFallback
        }
        val safeMaxSamples = max(1, maxSamplesPerAxis)
        val width = bitmap.width
        val height = bitmap.height
        val clampedLeft = left.coerceIn(0, width - 1)
        val clampedTop = top.coerceIn(0, height - 1)
        val clampedRight = right.coerceIn(clampedLeft + 1, width)
        val clampedBottom = bottom.coerceIn(clampedTop + 1, height)

        val softwareBitmap: Bitmap
        var createdCopy = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            softwareBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return safeFallback
            createdCopy = true
        } else {
            softwareBitmap = bitmap
        }
        return try {
            val regionWidth = clampedRight - clampedLeft
            val regionHeight = clampedBottom - clampedTop
            val stepX = max(1, regionWidth / safeMaxSamples)
            val stepY = max(1, regionHeight / safeMaxSamples)
            var sum = 0.0
            var count = 0
            var y = clampedTop
            while (y < clampedBottom) {
                var x = clampedLeft
                while (x < clampedRight) {
                    sum += pixelRelativeLuminance(softwareBitmap.getPixel(x, y))
                    count++
                    x += stepX
                }
                y += stepY
            }
            if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else safeFallback
        } finally {
            if (createdCopy && !softwareBitmap.isRecycled) {
                softwareBitmap.recycle()
            }
        }
    }

    /**
     * Computes average Rec. 709 relative luminance (`0.0f..1.0f`) strictly across the top
     * [topFraction] (default 40%) of [bitmap], handling hardware bitmaps safely and recycling
     * any temporary software copy immediately before returning.
     */
    fun computeTopHalfLuminance(
        bitmap: Bitmap,
        topFraction: Float = TOP_LUMINANCE_REGION_FRACTION,
        fallback: Float = DEFAULT_TOP_LUMINANCE,
    ): Float {
        val safeFallback = if (fallback.isFinite()) fallback.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return safeFallback
        }
        val clampedFraction = topFraction.coerceIn(0.05f, 1.0f)
        val sampleHeight = max(1, (bitmap.height * clampedFraction).toInt()).coerceAtMost(bitmap.height)
        return computeRegionLuminance(
            bitmap = bitmap,
            left = 0,
            top = 0,
            right = bitmap.width,
            bottom = sampleHeight,
            maxSamplesPerAxis = MAX_SAMPLES_PER_AXIS,
            fallback = safeFallback,
        )
    }

    /**
     * Stores a pre-computed [skyLuminance] (`0.0f..1.0f`) in the shared in-memory cache so
     * callers that already decoded a bitmap or frame avoid decoding it a second time.
     */
    fun cacheSkyLuminance(kind: String, path: String?, skyLuminance: Float) {
        if (!skyLuminance.isFinite()) return
        val normalizedPath = normalizeLocalPath(path) ?: return
        val prefix = when (kind) {
            WallpaperKind.PHOTO -> KEY_PREFIX_PHOTO
            WallpaperKind.VIDEO -> KEY_PREFIX_VIDEO
            else -> return
        }
        val file = File(normalizedPath)
        if (!file.exists() || !file.isFile) return
        val key = buildSkyCacheKey(prefix, normalizedPath, file)
        val clamped = skyLuminance.coerceIn(0f, 1f)
        synchronized(skyLuminanceCacheLock) {
            skyLuminanceCache[key] = clamped
        }
    }

    /**
     * Reads a previously cached `skyLuminance` (`0.0f..1.0f`) for a static photo or live video
     * wallpaper without decoding any bitmap or video frame. Returns `null` on cache miss.
     */
    fun getCachedSkyLuminance(kind: String, path: String?): Float? {
        val normalizedPath = normalizeLocalPath(path) ?: return null
        val prefix = when (kind) {
            WallpaperKind.PHOTO -> KEY_PREFIX_PHOTO
            WallpaperKind.VIDEO -> KEY_PREFIX_VIDEO
            else -> return null
        }
        val file = File(normalizedPath)
        if (!file.exists() || !file.isFile) return null
        val key = buildSkyCacheKey(prefix, normalizedPath, file)
        synchronized(skyLuminanceCacheLock) {
            return skyLuminanceCache[key]
        }
    }

    /**
     * Resolves any cached `skyLuminance` (`0.0f..1.0f`) already known for [spec] (in-memory LRU
     * cache or persisted slot metadata) without decoding media or falling back to mid-tone.
     * Avoids reusing [WallpaperSlotSpec.skyLuminance] when a pool-tracked video resolves to a
     * different file than [WallpaperSlotSpec.mediaPath].
     */
    fun resolveCachedSkyLuminance(
        spec: WallpaperSlotSpec,
        hubState: WallpaperHubState? = null,
    ): Float? {
        val specCached = spec.skyLuminance?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        return when (spec.kind) {
            WallpaperKind.DARK_GRADIENT -> DARK_GRADIENT_SKY_LUMINANCE
            WallpaperKind.SYSTEM -> null
            WallpaperKind.PHOTO -> {
                getCachedSkyLuminance(WallpaperKind.PHOTO, spec.mediaPath) ?: specCached
            }
            WallpaperKind.VIDEO -> {
                val resolvedPath = WallpaperMediaManager.resolveValidVideoPath(
                    hubState = hubState ?: WallpaperHubState(),
                    preferredPath = spec.mediaPath,
                    allowPoolFallback = spec.tracksHubSource,
                )
                val normalizedSpecPath = normalizeLocalPath(spec.mediaPath)
                if (resolvedPath != null) {
                    getCachedSkyLuminance(WallpaperKind.VIDEO, resolvedPath)
                        ?: specCached.takeIf { normalizedSpecPath == resolvedPath }
                } else {
                    specCached
                }
            }
            else -> specCached
        }
    }

    /**
     * Computes and caches the top-40% `skyLuminance` (`0.0f..1.0f`) for a static photo file.
     * Never caches fallback values on decode failures.
     */
    fun samplePhotoSkyLuminance(
        path: String,
        fallback: Float = DEFAULT_TOP_LUMINANCE,
    ): Float {
        val safeFallback = if (fallback.isFinite()) fallback.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        val normalizedPath = normalizeLocalPath(path) ?: return safeFallback
        val file = File(normalizedPath)
        if (!file.exists() || !file.isFile) return safeFallback
        val cacheKey = buildSkyCacheKey(KEY_PREFIX_PHOTO, normalizedPath, file)
        synchronized(skyLuminanceCacheLock) {
            skyLuminanceCache[cacheKey]?.let { return it }
        }
        val bmp = WallpaperMediaManager.decodeScaledBitmapFromFile(normalizedPath, MAX_SAMPLE_DIM_PX)
            ?: return safeFallback
        val computed = try {
            computeTopHalfLuminance(bmp, fallback = safeFallback)
        } finally {
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
        synchronized(skyLuminanceCacheLock) {
            skyLuminanceCache[cacheKey] = computed
        }
        return computed
    }

    /**
     * Extracts a compact video frame at [timeUs] using API 27+ scaled decoding when available
     * and falling back to [MediaMetadataRetriever.getFrameAtTime] with
     * [MediaMetadataRetriever.OPTION_CLOSEST_SYNC].
     */
    internal fun extractScaledVideoFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long = 0L,
        maxDimPx: Int = MAX_SAMPLE_DIM_PX,
    ): Bitmap? {
        val safeMaxDim = max(1, maxDimPx)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                safeMaxDim,
                safeMaxDim,
            ) ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
    }

    /**
     * Extracts a single thumbnail frame at time `0` from an already-opened [retriever], computes
     * top-40% `skyLuminance` (`0.0f..1.0f`), recycles the temporary bitmap immediately, and caches
     * the result. Returns `null` if frame extraction fails (never caches fallback values).
     */
    internal fun computeAndCacheVideoSkyLuminance(
        path: String,
        retriever: MediaMetadataRetriever,
        fallback: Float = DEFAULT_TOP_LUMINANCE,
    ): Float? {
        val safeFallback = if (fallback.isFinite()) fallback.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        val normalizedPath = normalizeLocalPath(path) ?: return null
        val file = File(normalizedPath)
        if (!file.exists() || !file.isFile) return null
        val cacheKey = buildSkyCacheKey(KEY_PREFIX_VIDEO, normalizedPath, file)
        synchronized(skyLuminanceCacheLock) {
            skyLuminanceCache[cacheKey]?.let { return it }
        }
        var frame: Bitmap? = null
        val computed = try {
            frame = extractScaledVideoFrame(
                retriever = retriever,
                timeUs = 0L,
                maxDimPx = MAX_SAMPLE_DIM_PX,
            )
            frame?.let { computeTopHalfLuminance(it, fallback = safeFallback) }
        } catch (_: Throwable) {
            null
        } finally {
            frame?.let { if (!it.isRecycled) it.recycle() }
        }
        if (computed == null) return null
        synchronized(skyLuminanceCacheLock) {
            skyLuminanceCache[cacheKey] = computed
        }
        return computed
    }

    /**
     * Extracts a single thumbnail frame at time `0` from a live video wallpaper file via
     * [MediaMetadataRetriever], computes top-40% `skyLuminance` (`0.0f..1.0f`), recycles the
     * temporary bitmap immediately, and caches the result with zero per-frame playback overhead.
     * Never caches fallback values if extraction fails.
     */
    fun sampleVideoSkyLuminance(
        path: String,
        fallback: Float = DEFAULT_TOP_LUMINANCE,
    ): Float {
        val safeFallback = if (fallback.isFinite()) fallback.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        val normalizedPath = normalizeLocalPath(path) ?: return safeFallback
        val file = File(normalizedPath)
        if (!file.exists() || !file.isFile) return safeFallback
        val cacheKey = buildSkyCacheKey(KEY_PREFIX_VIDEO, normalizedPath, file)
        synchronized(skyLuminanceCacheLock) {
            skyLuminanceCache[cacheKey]?.let { return it }
        }
        val retriever = MediaMetadataRetriever()
        val computed = try {
            retriever.setDataSource(normalizedPath)
            computeAndCacheVideoSkyLuminance(normalizedPath, retriever, fallback = safeFallback)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        return computed ?: safeFallback
    }

    /**
     * Unified background sampler returning a single consistent `skyLuminance` (`0.0f..1.0f`)
     * for static photos, live video wallpapers (including pool-tracked videos), dark gradient,
     * and system wallpapers.
     */
    suspend fun sampleAndCacheSkyLuminance(
        spec: WallpaperSlotSpec,
        hubState: WallpaperHubState? = null,
        fallbackTopLuminance: Float = DEFAULT_TOP_LUMINANCE,
    ): Float = withContext(Dispatchers.IO) {
        val safeFallback = if (fallbackTopLuminance.isFinite()) {
            fallbackTopLuminance.coerceIn(0f, 1f)
        } else {
            DEFAULT_TOP_LUMINANCE
        }
        val specCached = spec.skyLuminance?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        when (spec.kind) {
            WallpaperKind.DARK_GRADIENT -> DARK_GRADIENT_SKY_LUMINANCE
            WallpaperKind.SYSTEM -> safeFallback
            WallpaperKind.PHOTO -> {
                val path = normalizeLocalPath(spec.mediaPath)
                if (path != null) {
                    samplePhotoSkyLuminance(path = path, fallback = specCached ?: safeFallback)
                } else {
                    specCached ?: safeFallback
                }
            }
            WallpaperKind.VIDEO -> {
                val videoPath = WallpaperMediaManager.resolveValidVideoPath(
                    hubState = hubState ?: WallpaperHubState(),
                    preferredPath = spec.mediaPath,
                    allowPoolFallback = spec.tracksHubSource,
                )
                val normalizedSpecPath = normalizeLocalPath(spec.mediaPath)
                val matchedFallback = if (videoPath == null || videoPath == normalizedSpecPath) {
                    specCached ?: safeFallback
                } else {
                    safeFallback
                }
                if (videoPath != null) {
                    sampleVideoSkyLuminance(path = videoPath, fallback = matchedFallback)
                } else {
                    matchedFallback
                }
            }
            else -> specCached ?: safeFallback
        }
    }

    internal fun normalizeLocalPath(rawPath: String?): String? {
        if (rawPath.isNullOrBlank()) return null
        if (rawPath.startsWith("content://", ignoreCase = true) ||
            isRemovedBundledWallpaperUri(rawPath)
        ) {
            return null
        }
        val normalized = if (rawPath.startsWith("file://", ignoreCase = true)) {
            runCatching { android.net.Uri.parse(rawPath).path }.getOrNull() ?: return null
        } else {
            rawPath
        }
        return normalized.takeIf { it.isNotBlank() }
    }

    private fun buildSkyCacheKey(prefix: String, path: String, file: File): String =
        "$prefix|$path|${file.lastModified()}|${file.length()}"

    fun evaluate(topLuminance: Float): TopLuminanceWeatherProfile {
        val luma = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        val skyBright = smoothstep(DARK_SKY_LUMINANCE_FLOOR, BRIGHT_SKY_LUMINANCE_CEIL, luma)
        return TopLuminanceWeatherProfile(
            topLuminance = luma,
            skyBrightnessFactor = skyBright,
            cloudDensityScale = lerp(0.68f, 1.00f, skyBright),
            cloudOpacityScale = lerp(0.64f, 1.00f, skyBright),
            cloudWashOpacityScale = lerp(0.18f, 0.55f, skyBright),
            cloudTintBrightness = skyBright,
            overcastDensityScale = lerp(0.84f, 1.00f, skyBright),
            overcastOpacityScale = lerp(0.80f, 1.00f, skyBright),
            overcastTintBrightness = skyBright,
            fogOpacityScale = lerp(0.84f, 1.00f, skyBright),
            fogTintBrightness = lerp(0.88f, 1.00f, skyBright),
            duskOpacityScale = lerp(0.56f, 1.00f, skyBright),
            generalSkyTintScale = lerp(0.52f, 1.00f, skyBright),
        )
    }

    /**
     * Adjusts raw top-40% wallpaper luminance when Adaptive Night Dimming is actively darkening
     * a bright photo at night, preventing bright daytime overlays over a night-dimmed sky.
     */
    fun applyAdaptiveNightDimming(rawTopLuminance: Float, adaptiveNightStrength: Float): Float {
        val luma = if (rawTopLuminance.isFinite()) rawTopLuminance.coerceIn(0f, 1f) else DEFAULT_TOP_LUMINANCE
        val dim = adaptiveNightStrength.coerceIn(0f, 1f)
        return (luma * (1f - 0.50f * dim)).coerceIn(0f, 1f)
    }

    /**
     * Smooth visibility weight (`0f..1f`) for an organic cloud formation at [densityRank]
     * given the current [densityScale] from [TopLuminanceWeatherProfile].
     */
    fun computeDensityWeight(densityRank: Float, densityScale: Float): Float =
        1f - smoothstep(densityScale - 0.14f, densityScale + 0.10f, densityRank)

    fun quantizeTintBucket(tintBrightness: Float): Int =
        (tintBrightness.coerceIn(0f, 1f) * (TINT_BUCKET_COUNT - 1)).roundToInt()
            .coerceIn(0, TINT_BUCKET_COUNT - 1)

    fun bucketToTintFraction(bucket: Int): Float =
        (bucket.coerceIn(0, TINT_BUCKET_COUNT - 1)).toFloat() / (TINT_BUCKET_COUNT - 1).toFloat()

    fun lerpRgb(darkRgb: Int, brightRgb: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(darkRgb) + (Color.red(brightRgb) - Color.red(darkRgb)) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(darkRgb) + (Color.green(brightRgb) - Color.green(darkRgb)) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(darkRgb) + (Color.blue(brightRgb) - Color.blue(darkRgb)) * f).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    fun scaleRgb(rgb: Int, factor: Float): Int {
        val f = factor.coerceIn(0f, 1.25f)
        val r = (Color.red(rgb) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(rgb) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(rgb) * f).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * Sculpted feathered radial shader for organic cloud puffs with clearer internal contour
     * definition while still melting cleanly into the upper sky without hard oval edges.
     */
    fun makeFeatheredPuffRadial(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                (0xF2 shl 24) or base,
                (0xB0 shl 24) or base,
                (0x52 shl 24) or base,
                (0x14 shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.28f, 0.58f, 0.80f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    /**
     * Feathered radial shader for airy sky wisps and contoured cloud tendrils.
     */
    fun makeFeatheredWispRadial(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                (0xDC shl 24) or base,
                (0x90 shl 24) or base,
                (0x38 shl 24) or base,
                (0x0C shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.34f, 0.66f, 0.86f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    /**
     * Sculpted shadowed underside radial shader for volumetric cloud belly depth.
     */
    fun makeFeatheredShadowRadial(rgb: Int): RadialGradient {
        val base = rgb and 0x00FFFFFF
        return RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                (0xC8 shl 24) or base,
                (0x76 shl 24) or base,
                (0x26 shl 24) or base,
                base,
            ),
            floatArrayOf(0f, 0.30f, 0.62f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    /**
     * Builds tint-adaptive Clouds shader sets (body, highlight, shadow, wisp) interpolated between
     * moody moonlit night-slate and bright daylight cumulus tones with clear contour definition.
     */
    fun buildAdaptiveCloudShaders(tintBrightness: Float): AdaptiveCloudShaderSet {
        val t = tintBrightness.coerceIn(0f, 1f)
        val body = arrayOf(
            makeFeatheredPuffRadial(lerpRgb(0xFF475568.toInt(), 0xFFC2D0DF.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF3A475A.toInt(), 0xFFACBDD0.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF2E3A4C.toInt(), 0xFF96A9BF.toInt(), t)),
        )
        val highlight = arrayOf(
            makeFeatheredPuffRadial(lerpRgb(0xFF8C9EB3.toInt(), 0xFFF2F7FC.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF77899F.toInt(), 0xFFE1ECF6.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF63758C.toInt(), 0xFFCEDCEB.toInt(), t)),
        )
        val shadow = arrayOf(
            makeFeatheredShadowRadial(lerpRgb(0xFF1C2532.toInt(), 0xFF7A8DA3.toInt(), t)),
            makeFeatheredShadowRadial(lerpRgb(0xFF161E2A.toInt(), 0xFF657890.toInt(), t)),
            makeFeatheredShadowRadial(lerpRgb(0xFF111822.toInt(), 0xFF52647A.toInt(), t)),
        )
        val wisp = arrayOf(
            makeFeatheredWispRadial(lerpRgb(0xFF728399.toInt(), 0xFFE8F0F8.toInt(), t)),
            makeFeatheredWispRadial(lerpRgb(0xFF5D6E84.toInt(), 0xFFD4E1EE.toInt(), t)),
            makeFeatheredWispRadial(lerpRgb(0xFF495A70.toInt(), 0xFFBECEE0.toInt(), t)),
        )
        return AdaptiveCloudShaderSet(
            bodyShaders = body,
            highlightShaders = highlight,
            shadowShaders = shadow,
            wispShaders = wisp,
        )
    }

    /**
     * Builds tint-adaptive Overcast brooding cloud shader sets featuring dense charcoal & dark
     * slate-gray billows accented by subtle silver-gray highlight edges on both dark and light skies.
     */
    fun buildAdaptiveOvercastShaders(tintBrightness: Float): AdaptiveCloudShaderSet {
        val t = tintBrightness.coerceIn(0f, 1f)
        val body = arrayOf(
            makeFeatheredPuffRadial(lerpRgb(0xFF3B4655.toInt(), 0xFF5A687A.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF313B49.toInt(), 0xFF4C5A6C.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF27303D.toInt(), 0xFF3E4B5C.toInt(), t)),
        )
        val highlight = arrayOf(
            makeFeatheredPuffRadial(lerpRgb(0xFF83909F.toInt(), 0xFFAAB7C5.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF6C7988.toInt(), 0xFF93A1B0.toInt(), t)),
            makeFeatheredPuffRadial(lerpRgb(0xFF566373.toInt(), 0xFF7B8998.toInt(), t)),
        )
        val shadow = arrayOf(
            makeFeatheredShadowRadial(lerpRgb(0xFF1F2732.toInt(), 0xFF364151.toInt(), t)),
            makeFeatheredShadowRadial(lerpRgb(0xFF1A212B.toInt(), 0xFF2D3746.toInt(), t)),
            makeFeatheredShadowRadial(lerpRgb(0xFF151B24.toInt(), 0xFF252E3B.toInt(), t)),
        )
        val wisp = arrayOf(
            makeFeatheredWispRadial(lerpRgb(0xFF526072.toInt(), 0xFF728194.toInt(), t)),
            makeFeatheredWispRadial(lerpRgb(0xFF424F60.toInt(), 0xFF606E80.toInt(), t)),
            makeFeatheredWispRadial(lerpRgb(0xFF354050.toInt(), 0xFF4F5D6F.toInt(), t)),
        )
        return AdaptiveCloudShaderSet(
            bodyShaders = body,
            highlightShaders = highlight,
            shadowShaders = shadow,
            wispShaders = wisp,
        )
    }

    /**
     * Generates organic, varied-scale drifting cloud wisps and cumulus puffs distributed
     * non-uniformly across the upper sky (golden-ratio vertical dispersion) to eliminate the
     * legacy 3-horizontal-stripe pattern.
     */
    fun buildOrganicClouds(
        seed: Int,
        isOvercastCanopy: Boolean,
        isStorm: Boolean = false,
    ): List<OrganicCloudSpec> = buildList {
        val rng = Random(seed)
        val count = if (isOvercastCanopy) 16 else 12
        val goldenRatio = 0.61803398875f

        for (idx in 0 until count) {
            // Quasi-random golden-ratio vertical scatter breaks up any horizontal row banding.
            val yFrac = ((idx * goldenRatio + 0.13f + rng.nextFloat() * 0.11f) % 1f)
            val yNorm = if (isOvercastCanopy) {
                0.015f + yFrac * 0.31f
            } else {
                0.025f + yFrac * 0.22f
            }

            // Mix 3 varied-scale archetypes: airy wisps, organic billowy puffs, and small drifting tufts.
            val archetype = idx % 3
            val isWisp = archetype == 0
            val isSmallTuft = archetype == 2

            val widthNorm = when {
                isWisp -> if (isOvercastCanopy) {
                    0.30f + rng.nextFloat() * 0.20f
                } else {
                    0.22f + rng.nextFloat() * 0.16f
                }
                isSmallTuft -> if (isOvercastCanopy) {
                    0.18f + rng.nextFloat() * 0.12f
                } else {
                    0.11f + rng.nextFloat() * 0.08f
                }
                else -> if (isOvercastCanopy) {
                    0.28f + rng.nextFloat() * 0.18f
                } else {
                    0.17f + rng.nextFloat() * 0.14f
                }
            }

            val heightNorm = when {
                isWisp -> if (isOvercastCanopy) {
                    0.052f + rng.nextFloat() * 0.030f
                } else {
                    0.030f + rng.nextFloat() * 0.020f
                }
                isSmallTuft -> if (isOvercastCanopy) {
                    0.058f + rng.nextFloat() * 0.028f
                } else {
                    0.036f + rng.nextFloat() * 0.022f
                }
                else -> if (isOvercastCanopy) {
                    0.076f + rng.nextFloat() * 0.042f
                } else {
                    0.052f + rng.nextFloat() * 0.034f
                }
            }

            val speedBase = when {
                isWisp -> 0.008 + rng.nextDouble() * 0.008
                isSmallTuft -> 0.018 + rng.nextDouble() * 0.013
                else -> 0.012 + rng.nextDouble() * 0.012
            }
            val speedX = when {
                isOvercastCanopy && isStorm -> speedBase * 1.80
                isOvercastCanopy -> speedBase * 1.20
                else -> speedBase
            }

            val alpha = when {
                isWisp -> if (isOvercastCanopy) {
                    0.28f + rng.nextFloat() * 0.09f
                } else {
                    0.19f + rng.nextFloat() * 0.08f
                }
                isSmallTuft -> if (isOvercastCanopy) {
                    0.31f + rng.nextFloat() * 0.09f
                } else {
                    0.22f + rng.nextFloat() * 0.08f
                }
                else -> if (isOvercastCanopy) {
                    0.37f + rng.nextFloat() * 0.09f
                } else {
                    0.27f + rng.nextFloat() * 0.09f
                }
            }

            val angleDeg = when {
                isWisp -> (rng.nextFloat() - 0.5f) * 14f
                isSmallTuft -> (rng.nextFloat() - 0.5f) * 10f
                else -> (rng.nextFloat() - 0.5f) * 7f
            }

            val asymmetry = (rng.nextFloat() - 0.5f) * 0.24f
            val lobes = when {
                isWisp -> listOf(
                    OrganicCloudLobe(-0.46f, 0.06f, 0.58f, 0.48f, 0.72f, angleOffsetDeg = -4f),
                    OrganicCloudLobe(0.04f + asymmetry * 0.5f, -0.04f, 0.76f, 0.62f, 0.92f),
                    OrganicCloudLobe(0.48f, 0.08f, 0.54f, 0.44f, 0.66f, angleOffsetDeg = 5f),
                    OrganicCloudLobe(-0.14f + asymmetry, -0.18f, 0.46f, 0.52f, 0.74f, isHighlight = true),
                )
                isSmallTuft -> listOf(
                    OrganicCloudLobe(-0.28f, 0.08f, 0.52f, 0.62f, 0.84f),
                    OrganicCloudLobe(0.26f, 0.06f, 0.48f, 0.58f, 0.78f),
                    OrganicCloudLobe(asymmetry * 0.7f, -0.18f, 0.56f, 0.72f, 0.92f, isHighlight = true),
                )
                else -> listOf(
                    OrganicCloudLobe(-0.04f, 0.14f, 0.78f, 0.56f, 0.84f),
                    OrganicCloudLobe(-0.44f, 0.06f, 0.48f, 0.64f, 0.80f),
                    OrganicCloudLobe(0.44f, 0.08f, 0.44f, 0.58f, 0.76f),
                    OrganicCloudLobe(-0.22f + asymmetry, -0.22f, 0.46f, 0.70f, 0.88f, isHighlight = true),
                    OrganicCloudLobe(0.18f + asymmetry, -0.28f, 0.50f, 0.76f, 0.94f, isHighlight = true),
                    OrganicCloudLobe(0.38f - asymmetry * 0.4f, -0.10f, 0.36f, 0.56f, 0.72f, isHighlight = true),
                )
            }

            // Interleave densityRank across archetypes so low topLuminance preserves a natural mix.
            val rankGroup = idx / 3
            val totalGroups = ((count + 2) / 3).coerceAtLeast(1)
            val densityRank = ((rankGroup.toFloat() / totalGroups.toFloat()) * 0.78f + archetype * 0.04f)
                .coerceIn(0f, 0.86f)

            add(
                OrganicCloudSpec(
                    phaseX = ((idx / count.toDouble()) + rng.nextDouble() * (0.72 / count)) % 1.0,
                    speedX = speedX,
                    yNorm = yNorm,
                    widthNorm = widthNorm,
                    heightNorm = heightNorm,
                    alpha = alpha,
                    angleDeg = angleDeg,
                    layerIndex = (yFrac * 3f).toInt().coerceIn(0, 2),
                    isWisp = isWisp,
                    densityRank = densityRank,
                    bobPeriodSec = 9.5 + rng.nextDouble() * 8.5,
                    bobPhase = rng.nextDouble() * 2.0 * PI,
                    lobes = lobes,
                ),
            )
        }
    }

    /**
     * Generates subtle, varied-scale twilight cloud wisps for Dusk (replacing rigid oval rows).
     */
    fun buildOrganicDuskWisps(seed: Int): List<OrganicCloudSpec> = buildList {
        val rng = Random(seed)
        val count = 9
        val goldenRatio = 0.61803398875f
        for (idx in 0 until count) {
            val yFrac = ((idx * goldenRatio + 0.19f + rng.nextFloat() * 0.10f) % 1f)
            val yNorm = 0.06f + yFrac * 0.30f
            val isWisp = idx % 2 == 0
            val widthNorm = if (isWisp) 0.24f + rng.nextFloat() * 0.16f else 0.16f + rng.nextFloat() * 0.12f
            val heightNorm = if (isWisp) 0.028f + rng.nextFloat() * 0.018f else 0.040f + rng.nextFloat() * 0.024f
            val asymmetry = (rng.nextFloat() - 0.5f) * 0.20f
            val lobes = listOf(
                OrganicCloudLobe(-0.38f, 0.06f, 0.56f, 0.54f, 0.78f),
                OrganicCloudLobe(0.05f + asymmetry * 0.5f, -0.04f, 0.72f, 0.66f, 0.92f),
                OrganicCloudLobe(0.40f, 0.08f, 0.50f, 0.50f, 0.72f),
            )
            add(
                OrganicCloudSpec(
                    phaseX = ((idx / count.toDouble()) + rng.nextDouble() * 0.12) % 1.0,
                    speedX = 0.007 + rng.nextDouble() * 0.009,
                    yNorm = yNorm,
                    widthNorm = widthNorm,
                    heightNorm = heightNorm,
                    alpha = 0.24f + rng.nextFloat() * 0.14f,
                    angleDeg = (rng.nextFloat() - 0.5f) * 9f,
                    layerIndex = idx % 3,
                    isWisp = isWisp,
                    densityRank = (idx.toFloat() / count.toFloat()) * 0.80f,
                    bobPeriodSec = 11.0 + rng.nextDouble() * 8.0,
                    bobPhase = rng.nextDouble() * 2.0 * PI,
                    lobes = lobes,
                ),
            )
        }
    }

    private fun lerp(start: Float, end: Float, t: Float): Float =
        start + (end - start) * t.coerceIn(0f, 1f)

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

class AdaptiveCloudShaderSet(
    val bodyShaders: Array<RadialGradient>,
    val highlightShaders: Array<RadialGradient>,
    val shadowShaders: Array<RadialGradient>,
    val wispShaders: Array<RadialGradient>,
)
