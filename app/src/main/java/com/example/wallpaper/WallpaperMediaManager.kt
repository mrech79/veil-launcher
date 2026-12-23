package com.example.wallpaper

import android.app.WallpaperManager
import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.hardware.display.DisplayManager
import android.media.ExifInterface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.service.wallpaper.WallpaperService
import android.util.DisplayMetrics
import android.util.LruCache
import android.view.Display
import android.view.WindowManager
import com.example.data.LauncherPreferencesRepository
import com.example.data.WallpaperConfigStore
import com.example.model.PendingWallpaperDraft
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalWallpaperConfig
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.service.VeilWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class WallpaperApplyResult(
    val homeSpec: WallpaperSlotSpec,
    val lockSpec: WallpaperSlotSpec,
    val needsLiveWallpaperActivation: Boolean,
    val appliedToSystemStatic: Boolean,
)

data class ImportedPhotoResult(
    val file: File,
    val displayName: String,
    val dimensions: Pair<Int, Int>,
    val brightnessScore: Float,
)

data class ImportedPoolResult(
    val paths: List<String>,
    val names: List<String>,
    val brightnessScores: Map<String, Float>,
)

class ManagedWallpaperBitmap internal constructor(
    val key: String,
    val bitmap: Bitmap,
    internal val isManaged: Boolean,
) {
    private val released = AtomicBoolean(false)

    internal fun markReleased(): Boolean = released.compareAndSet(false, true)
}

internal data class WallpaperDecodePlan(
    val scaledWidth: Int,
    val scaledHeight: Int,
    val cropRect: Rect?,
) {
    val outputWidth: Int get() = cropRect?.width() ?: scaledWidth
    val outputHeight: Int get() = cropRect?.height() ?: scaledHeight
}

object WallpaperMediaManager {

    private const val WALLPAPERS_DIR = "wallpapers"
    private const val MAX_MULTI_SELECT_PHOTOS = 50
    private const val MAX_MULTI_SELECT_VIDEOS = 25
    private const val ENCODE_SHORT_SIDE_PX = 720
    private const val ENCODE_FPS = 30
    private const val ENCODE_BITRATE_BPS = 5_500_000

    private data class ActiveBitmapEntry(
        val key: String,
        val bitmap: Bitmap,
        var refCount: Int = 0,
    )

    private val activeCacheLock = Any()
    private var activeWallpaperEntry: ActiveBitmapEntry? = null
    private var inFlightWallpaperEntry: ActiveBitmapEntry? = null

    private val _memoryTrimGeneration = MutableStateFlow(0)
    val memoryTrimGeneration: StateFlow<Int> = _memoryTrimGeneration.asStateFlow()

    private val thumbnailCacheMaxKb: Int =
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 32).coerceIn(1024, 6 * 1024)

    private val thumbnailCache = object : LruCache<String, Bitmap>(thumbnailCacheMaxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun getOrDecodeThumbnail(
        path: String,
        isVideo: Boolean,
        maxDimPx: Int = 280,
    ): Bitmap? {
        val safeDim = maxDimPx.coerceIn(64, 512)
        val cacheKey = "${if (isVideo) "v" else "p"}:$safeDim:$path"
        val cached = thumbnailCache.get(cacheKey)
        if (cached != null && !cached.isRecycled) {
            return cached
        }
        val decoded = if (isVideo) {
            decodeVideoThumbnail(path, safeDim)
        } else {
            decodeScaledBitmapFromFile(path, safeDim)
        } ?: return null
        thumbnailCache.put(cacheKey, decoded)
        return decoded
    }

    fun clearThumbnailCache() {
        thumbnailCache.evictAll()
    }

    /**
     * Acquires a display wallpaper bitmap capped to native screen dimensions (or [maxDimOverridePx]
     * for compact previews) in 32-bit [Bitmap.Config.ARGB_8888].
     *
     * Full-screen wallpapers use an in-memory cache strictly capped to at most the active
     * wallpaper plus one in-flight transition target during a swap.
     */
    fun acquireDisplayWallpaperBitmap(
        context: Context,
        path: String,
        maxDimOverridePx: Int = 0,
        fitMode: String = WallpaperFitMode.COVER,
    ): ManagedWallpaperBitmap? {
        val (targetW, targetH) = resolveTargetDisplayBounds(context, maxDimOverridePx)
        val centerCrop = fitMode == WallpaperFitMode.COVER
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val key = "$path|${file.lastModified()}|$targetW|$targetH|$fitMode"

        if (maxDimOverridePx > 0) {
            val previewBmp = decodeScaledBitmapFromFile(
                path = path,
                maxDimPx = max(targetW, targetH),
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                centerCrop = centerCrop,
            ) ?: return null
            return ManagedWallpaperBitmap(key = key, bitmap = previewBmp, isManaged = false)
        }

        synchronized(activeCacheLock) {
            val active = activeWallpaperEntry
            if (active != null && active.key == key && !active.bitmap.isRecycled) {
                active.refCount += 1
                return ManagedWallpaperBitmap(key = key, bitmap = active.bitmap, isManaged = true)
            }
            val inFlight = inFlightWallpaperEntry
            if (inFlight != null && inFlight.key == key && !inFlight.bitmap.isRecycled) {
                inFlight.refCount += 1
                return ManagedWallpaperBitmap(key = key, bitmap = inFlight.bitmap, isManaged = true)
            }
        }

        val decoded = decodeScaledBitmapFromFile(
            path = path,
            maxDimPx = max(targetW, targetH),
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            centerCrop = centerCrop,
        ) ?: return null

        var displacedInFlightToRecycle: Bitmap? = null
        var duplicateDecodedToRecycle: Bitmap? = null
        val handle = synchronized(activeCacheLock) {
            val existingActive = activeWallpaperEntry
            if (existingActive != null && existingActive.key == key && !existingActive.bitmap.isRecycled) {
                existingActive.refCount += 1
                duplicateDecodedToRecycle = decoded
                ManagedWallpaperBitmap(key = key, bitmap = existingActive.bitmap, isManaged = true)
            } else {
                val existingInFlight = inFlightWallpaperEntry
                if (existingInFlight != null && existingInFlight.key == key && !existingInFlight.bitmap.isRecycled) {
                    existingInFlight.refCount += 1
                    duplicateDecodedToRecycle = decoded
                    ManagedWallpaperBitmap(key = key, bitmap = existingInFlight.bitmap, isManaged = true)
                } else {
                    if (existingInFlight != null &&
                        existingInFlight.refCount <= 0 &&
                        existingInFlight.bitmap !== existingActive?.bitmap &&
                        !existingInFlight.bitmap.isRecycled
                    ) {
                        displacedInFlightToRecycle = existingInFlight.bitmap
                    }
                    val nextEntry = ActiveBitmapEntry(key = key, bitmap = decoded, refCount = 1)
                    if (existingActive == null || existingActive.bitmap.isRecycled) {
                        activeWallpaperEntry = nextEntry
                        inFlightWallpaperEntry = null
                    } else {
                        inFlightWallpaperEntry = nextEntry
                    }
                    ManagedWallpaperBitmap(key = key, bitmap = decoded, isManaged = true)
                }
            }
        }

        displacedInFlightToRecycle?.let { if (!it.isRecycled) it.recycle() }
        duplicateDecodedToRecycle?.let { if (!it.isRecycled) it.recycle() }
        return handle
    }

    /**
     * Promotes an in-flight transition target to the active wallpaper slot and immediately
     * evicts the outgoing previous wallpaper entry from the cache.
     */
    fun commitActiveWallpaperBitmap(handle: ManagedWallpaperBitmap) {
        if (!handle.isManaged) return
        var outgoingToRecycle: Bitmap? = null
        synchronized(activeCacheLock) {
            val inFlight = inFlightWallpaperEntry
            if (inFlight != null && inFlight.bitmap === handle.bitmap) {
                val previousActive = activeWallpaperEntry
                activeWallpaperEntry = inFlight
                inFlightWallpaperEntry = null
                if (previousActive != null &&
                    previousActive.bitmap !== inFlight.bitmap &&
                    previousActive.refCount <= 0 &&
                    !previousActive.bitmap.isRecycled
                ) {
                    outgoingToRecycle = previousActive.bitmap
                }
            }
        }
        outgoingToRecycle?.let { if (!it.isRecycled) it.recycle() }
    }

    /**
     * Releases a caller's reference to [handle]. Recycles the underlying bitmap only when
     * [safeToRecycle] is true and no cache slot or active renderer still references it.
     */
    fun releaseWallpaperBitmap(
        handle: ManagedWallpaperBitmap,
        safeToRecycle: Boolean = true,
    ) {
        if (!handle.markReleased()) return
        if (!handle.isManaged) {
            if (safeToRecycle && !handle.bitmap.isRecycled) {
                handle.bitmap.recycle()
            }
            return
        }
        var shouldRecycle = false
        synchronized(activeCacheLock) {
            val active = activeWallpaperEntry
            val inFlight = inFlightWallpaperEntry
            when {
                active != null && active.bitmap === handle.bitmap -> {
                    active.refCount = (active.refCount - 1).coerceAtLeast(0)
                }
                inFlight != null && inFlight.bitmap === handle.bitmap -> {
                    inFlight.refCount = (inFlight.refCount - 1).coerceAtLeast(0)
                    if (inFlight.refCount <= 0) {
                        inFlightWallpaperEntry = null
                        shouldRecycle = safeToRecycle && (active == null || active.bitmap !== handle.bitmap)
                    }
                }
                else -> {
                    // Already evicted from both cache slots (outgoing bitmap after swap or trim).
                    shouldRecycle = safeToRecycle
                }
            }
        }
        if (shouldRecycle && !handle.bitmap.isRecycled) {
            handle.bitmap.recycle()
        }
    }

    /**
     * Evicts cached/inactive wallpaper bitmaps when UI is hidden, backgrounded, or under memory pressure.
     */
    fun onTrimMemory(level: Int) {
        @Suppress("DEPRECATION")
        val isUiHidden = level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        @Suppress("DEPRECATION")
        val isRunningLow = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        val isBackground = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND

        if (!isUiHidden && !isRunningLow && !isBackground) return

        clearThumbnailCache()
        evictInactiveWallpaperCache(evictActiveSlot = isUiHidden || isRunningLow || isBackground)
        if (isUiHidden || isBackground) {
            _memoryTrimGeneration.value = _memoryTrimGeneration.value + 1
        }
    }

    fun clearAllWallpaperCaches() {
        clearThumbnailCache()
        evictInactiveWallpaperCache(evictActiveSlot = true)
        _memoryTrimGeneration.value = _memoryTrimGeneration.value + 1
    }

    private fun evictInactiveWallpaperCache(evictActiveSlot: Boolean) {
        val toRecycle = ArrayList<Bitmap>(2)
        synchronized(activeCacheLock) {
            val inFlight = inFlightWallpaperEntry
            if (inFlight != null) {
                inFlightWallpaperEntry = null
                if (inFlight.refCount <= 0 &&
                    inFlight.bitmap !== activeWallpaperEntry?.bitmap &&
                    !inFlight.bitmap.isRecycled
                ) {
                    toRecycle.add(inFlight.bitmap)
                }
            }
            if (evictActiveSlot) {
                val active = activeWallpaperEntry
                if (active != null) {
                    activeWallpaperEntry = null
                    if (active.refCount <= 0 && !active.bitmap.isRecycled) {
                        toRecycle.add(active.bitmap)
                    }
                }
            }
        }
        toRecycle.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    fun wallpapersDir(context: Context): File =
        File(context.filesDir, WALLPAPERS_DIR).apply { mkdirs() }

    /**
     * Resolves the device's current native display dimensions in physical pixels using
     * [WindowManager.getMaximumWindowMetrics] on API 30+ and [Display.getRealMetrics] /
     * [DisplayMetrics] as fallback.
     */
    fun resolveNativeScreenSize(context: Context): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = runCatching { context.getSystemService(WindowManager::class.java) }.getOrNull()
            val bounds = runCatching { wm?.maximumWindowMetrics?.bounds }.getOrNull()
                ?: runCatching { wm?.currentWindowMetrics?.bounds }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width().coerceAtLeast(360) to bounds.height().coerceAtLeast(360)
            }
        }
        val displayManager = runCatching { context.getSystemService(DisplayManager::class.java) }.getOrNull()
        val defaultDisplay = runCatching { displayManager?.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
        if (defaultDisplay != null) {
            val realMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            val ok = runCatching {
                defaultDisplay.getRealMetrics(realMetrics)
                realMetrics.widthPixels > 0 && realMetrics.heightPixels > 0
            }.getOrDefault(false)
            if (ok) {
                return realMetrics.widthPixels.coerceAtLeast(360) to realMetrics.heightPixels.coerceAtLeast(360)
            }
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels.coerceAtLeast(360) to dm.heightPixels.coerceAtLeast(360)
    }

    fun computeTargetWallpaperSize(context: Context): Pair<Int, Int> =
        resolveNativeScreenSize(context)

    private fun resolveTargetDisplayBounds(
        context: Context,
        maxDimOverridePx: Int,
    ): Pair<Int, Int> {
        val (displayW, displayH) = resolveNativeScreenSize(context)
        if (maxDimOverridePx <= 0) return displayW to displayH
        val longSide = max(displayW, displayH)
        if (longSide <= maxDimOverridePx) return displayW to displayH
        val scale = maxDimOverridePx.toFloat() / longSide.toFloat()
        val targetW = (displayW * scale).roundToInt().coerceAtLeast(64)
        val targetH = (displayH * scale).roundToInt().coerceAtLeast(64)
        return targetW to targetH
    }

    fun decodeDisplayWallpaperBitmap(
        context: Context,
        path: String,
        maxDimOverridePx: Int = 0,
        fitMode: String = WallpaperFitMode.COVER,
    ): Bitmap? {
        val (targetW, targetH) = resolveTargetDisplayBounds(context, maxDimOverridePx)
        return decodeScaledBitmapFromFile(
            path = path,
            maxDimPx = max(targetW, targetH),
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            centerCrop = fitMode == WallpaperFitMode.COVER,
        )
    }

    /**
     * Pure scaling rectangle computation so any uploaded photo is formatted cleanly
     * to match wallpaper target dimensions using either [WallpaperFitMode.COVER] or [WallpaperFitMode.CONTAIN].
     */
    fun computeScaledDrawRect(
        srcW: Int,
        srcH: Int,
        targetW: Int,
        targetH: Int,
        fitMode: String,
    ): RectF {
        if (srcW <= 0 || srcH <= 0 || targetW <= 0 || targetH <= 0) {
            return RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
        }
        val imgRatio = srcW.toFloat() / srcH.toFloat()
        val targetRatio = targetW.toFloat() / targetH.toFloat()
        val drawW: Float
        val drawH: Float
        if (fitMode == WallpaperFitMode.COVER) {
            if (imgRatio > targetRatio) {
                drawH = targetH.toFloat()
                drawW = drawH * imgRatio
            } else {
                drawW = targetW.toFloat()
                drawH = drawW / imgRatio
            }
        } else {
            if (imgRatio > targetRatio) {
                drawW = targetW.toFloat()
                drawH = drawW / imgRatio
            } else {
                drawH = targetH.toFloat()
                drawW = drawH * imgRatio
            }
        }
        val left = (targetW - drawW) * 0.5f
        val top = (targetH - drawH) * 0.5f
        return RectF(left, top, left + drawW, top + drawH)
    }

    fun formatBitmapForWallpaper(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        fitMode: String,
    ): Bitmap {
        val safeW = targetW.coerceAtLeast(64)
        val safeH = targetH.coerceAtLeast(64)
        val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(0x05, 0x07, 0x0c))
        val dst = computeScaledDrawRect(source.width, source.height, safeW, safeH, fitMode)
        val src = Rect(0, 0, source.width, source.height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(source, src, dst, paint)
        return out
    }

    fun isVeilLiveWallpaperActive(context: Context): Boolean {
        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull() ?: return false
        val info = runCatching { wm.wallpaperInfo }.getOrNull() ?: return false
        return info.component == ComponentName(context, VeilWallpaperService::class.java)
    }

    fun isLockScreenLiveWallpaperActive(context: Context): Boolean {
        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull() ?: return false
        val veilComponent = ComponentName(context, VeilWallpaperService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val lockInfo = runCatching { wm.getWallpaperInfo(WallpaperManager.FLAG_LOCK) }.getOrNull()
            if (lockInfo != null) {
                return lockInfo.component == veilComponent
            }
        }
        val homeLive = isVeilLiveWallpaperActive(context)
        if (!homeLive) return false
        val lockId = runCatching { wm.getWallpaperId(WallpaperManager.FLAG_LOCK) }.getOrDefault(-1)
        return lockId < 0
    }

    fun shouldRequireLiveWallpaperActivation(
        homeIsVideo: Boolean,
        lockIsVideo: Boolean,
        isHomeLiveActive: Boolean,
        isLockLiveActive: Boolean,
    ): Boolean {
        if (!homeIsVideo && !lockIsVideo) return false
        if (!isHomeLiveActive) return true
        if (lockIsVideo && !isLockLiveActive) return true
        return false
    }

    fun buildLiveWallpaperActivationIntent(context: Context): Intent {
        val component = ComponentName(context, VeilWallpaperService::class.java)
        return Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
    }

    fun isInstalledWallpaperPackageValid(
        packageManager: PackageManager,
        packageName: String?,
        isComponentEnabled: Boolean,
    ): Boolean {
        if (packageName.isNullOrBlank() || !isComponentEnabled) return false
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            val archived = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
                appInfo.isArchived
            val apkExists = appInfo.sourceDir.isNullOrBlank() || File(appInfo.sourceDir).exists()
            appInfo.enabled && !archived && apkExists
        }.getOrDefault(false)
    }

    fun buildFilteredWallpaperChooserIntent(
        context: Context,
        chooserTitle: String,
    ): Intent {
        val pm = context.packageManager
        val baseIntent = Intent(Intent.ACTION_SET_WALLPAPER)
        val allActivities = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    baseIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(baseIntent, PackageManager.MATCH_DISABLED_COMPONENTS)
            }
        }.getOrDefault(emptyList())

        val excludedComponents = ArrayList<ComponentName>()
        allActivities.forEach { ri ->
            val ai = ri.activityInfo ?: return@forEach
            val isValid = isInstalledWallpaperPackageValid(
                packageManager = pm,
                packageName = ai.packageName,
                isComponentEnabled = ai.enabled,
            )
            if (!isValid) {
                excludedComponents.add(ComponentName(ai.packageName, ai.name))
            }
        }

        // Also detect any stale/uninstalled/disabled Live Wallpaper services so chooser hides broken pickers
        val liveServices = runCatching {
            val svcIntent = Intent(WallpaperService.SERVICE_INTERFACE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(
                    svcIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(svcIntent, PackageManager.MATCH_DISABLED_COMPONENTS)
            }
        }.getOrDefault(emptyList())
        liveServices.forEach { ri ->
            val si = ri.serviceInfo ?: return@forEach
            if (!isInstalledWallpaperPackageValid(pm, si.packageName, si.enabled)) {
                excludedComponents.add(ComponentName(si.packageName, si.name))
            }
        }

        return Intent.createChooser(baseIntent, chooserTitle).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && excludedComponents.isNotEmpty()) {
                putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, excludedComponents.distinct().toTypedArray())
            }
        }
    }

    suspend fun importPhotoToFile(
        context: Context,
        uri: Uri,
        prefix: String = "photo",
    ): ImportedPhotoResult? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = resolveDisplayName(context, uri) ?: "Wallpaper photo"
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        val maxTargetLongSide = max(targetW, targetH)

        var finalBmp: Bitmap? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            finalBmp = runCatching {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_DEFAULT
                    decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    val plan = computeDecodePlan(
                        srcW = srcW,
                        srcH = srcH,
                        maxW = maxTargetLongSide,
                        maxH = maxTargetLongSide,
                        centerCrop = false,
                    )
                    if (plan.scaledWidth < srcW || plan.scaledHeight < srcH) {
                        decoder.setTargetSize(plan.scaledWidth, plan.scaledHeight)
                    }
                }
            }.getOrNull()
        }

        if (finalBmp == null) {
            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val rawLongSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (rawLongSide / (sampleSize * 2) >= maxTargetLongSide) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented !== decoded && !decoded.isRecycled) {
                decoded.recycle()
            }

            val clamped = clampBitmapToBounds(
                source = oriented,
                maxW = maxTargetLongSide,
                maxH = maxTargetLongSide,
            )
            if (clamped !== oriented && !oriented.isRecycled) {
                oriented.recycle()
            }
            finalBmp = clamped
        }

        val resolvedBmp = finalBmp
        try {
            val brightnessScore = WallpaperBrightnessScorer.computeBitmapBrightness(resolvedBmp)
            val outFile = File(wallpapersDir(context), "${prefix}_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                resolvedBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            val dims = resolvedBmp.width to resolvedBmp.height
            ImportedPhotoResult(
                file = outFile,
                displayName = displayName,
                dimensions = dims,
                brightnessScore = brightnessScore,
            )
        } finally {
            if (!resolvedBmp.isRecycled) {
                resolvedBmp.recycle()
            }
        }
    }

    suspend fun importPhotoDraft(
        context: Context,
        uri: Uri,
        fitMode: String = WallpaperFitMode.COVER,
    ): PendingWallpaperDraft? = withContext(Dispatchers.IO) {
        val imported = importPhotoToFile(context, uri, prefix = "photo_src") ?: return@withContext null
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        PendingWallpaperDraft(
            kind = WallpaperKind.PHOTO,
            mediaPath = imported.file.absolutePath,
            displayName = imported.displayName,
            fitMode = fitMode,
            sourceDimensions = "${imported.dimensions.first}×${imported.dimensions.second}",
            formattedDimensions = "${targetW}×${targetH}",
            tracksHubSource = true,
            brightnessScore = imported.brightnessScore,
        )
    }

    suspend fun importMultiPhotoPool(
        context: Context,
        uris: List<Uri>,
    ): ImportedPoolResult = withContext(Dispatchers.IO) {
        val capacity = uris.size.coerceAtMost(MAX_MULTI_SELECT_PHOTOS)
        val paths = ArrayList<String>(capacity)
        val names = ArrayList<String>(capacity)
        val scores = LinkedHashMap<String, Float>(capacity)
        uris.take(MAX_MULTI_SELECT_PHOTOS).forEach { uri ->
            coroutineContext.ensureActive()
            val imported = importPhotoToFile(context, uri, prefix = "pool_photo")
            if (imported != null) {
                val path = imported.file.absolutePath
                paths.add(path)
                names.add(imported.displayName)
                scores[path] = imported.brightnessScore
            }
        }
        ImportedPoolResult(paths = paths, names = names, brightnessScores = scores)
    }

    fun buildStaticPhotoDraftFromPath(
        context: Context,
        mediaPath: String,
        displayName: String,
        fitMode: String = WallpaperFitMode.COVER,
        tracksHubSource: Boolean = true,
    ): PendingWallpaperDraft {
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        return PendingWallpaperDraft(
            kind = WallpaperKind.PHOTO,
            mediaPath = mediaPath,
            displayName = displayName,
            fitMode = fitMode,
            formattedDimensions = "${targetW}×${targetH}",
            tracksHubSource = tracksHubSource,
        )
    }

    suspend fun buildDynamicWallpaperDraft(
        context: Context,
        hubState: WallpaperHubState,
        weatherState: WeatherState,
        fitMode: String = WallpaperFitMode.COVER,
    ): PendingWallpaperDraft = withContext(Dispatchers.IO) {
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        val sanitizedHub = hubState.sanitized()
        val imagePath = sanitizedHub.activeImagePath()
        val imageLabel = sanitizedHub.activeSourceSummary()
        val baseSeasonal = SeasonalWallpaperConfig(
            backgroundPhotoPath = imagePath,
            backgroundPhotoName = imageLabel,
            fitMode = fitMode,
            loopDurationSec = 10,
            dynamicWeatherEnabled = true,
        )
        val configuredSeasonal = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
            config = baseSeasonal,
            weatherState = weatherState,
            previewOverrideMode = hubState.previewWeatherMode,
        )
        PendingWallpaperDraft(
            kind = WallpaperKind.SEASONAL_VIDEO,
            mediaPath = null,
            displayName = "Dynamic • $imageLabel",
            fitMode = fitMode,
            formattedDimensions = "${targetW}×${targetH}",
            seasonalConfig = configuredSeasonal,
            encodedVideoAvailable = true,
            tracksHubSource = true,
        )
    }

    suspend fun importVideoDraft(
        context: Context,
        uri: Uri,
        fitMode: String = WallpaperFitMode.COVER,
    ): PendingWallpaperDraft? = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri) ?: "Wallpaper video"
        val outFile = File(wallpapersDir(context), "video_${UUID.randomUUID()}.mp4")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            outFile.exists() && outFile.length() > 0L
        }.getOrDefault(false)

        if (!copied) {
            runCatching { outFile.delete() }
            return@withContext null
        }

        var dimsLabel: String? = null
        var durationLabel: String? = null
        var brightnessScore = WallpaperBrightnessScorer.DEFAULT_BRIGHTNESS_SCORE
        val retriever = MediaMetadataRetriever()
        var representativeFrame: Bitmap? = null
        runCatching {
            retriever.setDataSource(outFile.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            if (w != null && h != null) {
                dimsLabel = if (rot == 90 || rot == 270) "${h}×${w}" else "${w}×${h}"
            }
            if (durMs != null && durMs > 0L) {
                durationLabel = String.format(java.util.Locale.US, "%.1fs", durMs / 1000f)
            }
            val sampleTimeUs = if (durMs != null && durMs >= 1_500L) {
                minOf(durMs / 3L, 1_500L) * 1_000L
            } else {
                0L
            }
            representativeFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    sampleTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    128,
                    128,
                ) ?: retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    128,
                    128,
                )
            } else {
                retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            representativeFrame?.let { frame ->
                brightnessScore = WallpaperBrightnessScorer.computeBitmapBrightness(frame)
            }
        }.also {
            representativeFrame?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
        }

        PendingWallpaperDraft(
            kind = WallpaperKind.VIDEO,
            mediaPath = outFile.absolutePath,
            displayName = displayName,
            fitMode = fitMode,
            sourceDimensions = dimsLabel,
            durationLabel = durationLabel,
            tracksHubSource = true,
            brightnessScore = brightnessScore,
        )
    }

    suspend fun importVideoToFile(
        context: Context,
        uri: Uri,
        prefix: String = "pool_video",
    ): Pair<File, String>? = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri) ?: "Wallpaper video"
        val outFile = File(wallpapersDir(context), "${prefix}_${UUID.randomUUID()}.mp4")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            outFile.exists() && outFile.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            runCatching { outFile.delete() }
            null
        } else {
            outFile to displayName
        }
    }

    suspend fun importMultiVideoPool(
        context: Context,
        uris: List<Uri>,
    ): ImportedPoolResult = withContext(Dispatchers.IO) {
        val capacity = uris.size.coerceAtMost(MAX_MULTI_SELECT_VIDEOS)
        val paths = ArrayList<String>(capacity)
        val names = ArrayList<String>(capacity)
        val scores = LinkedHashMap<String, Float>(capacity)
        uris.take(MAX_MULTI_SELECT_VIDEOS).forEach { uri ->
            coroutineContext.ensureActive()
            val imported = importVideoToFile(context, uri, prefix = "pool_video")
            if (imported != null) {
                val path = imported.first.absolutePath
                paths.add(path)
                names.add(imported.second)
                scores[path] = WallpaperBrightnessScorer.scoreVideoFile(path)
            }
        }
        ImportedPoolResult(paths = paths, names = names, brightnessScores = scores)
    }

    suspend fun buildVideoDraftFromPath(
        context: Context,
        mediaPath: String,
        displayName: String,
        fitMode: String = WallpaperFitMode.COVER,
        tracksHubSource: Boolean = true,
    ): PendingWallpaperDraft = withContext(Dispatchers.IO) {
        var dimsLabel: String? = null
        var durationLabel: String? = null
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(mediaPath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            if (w != null && h != null) {
                dimsLabel = if (rot == 90 || rot == 270) "${h}×${w}" else "${w}×${h}"
            }
            if (durMs != null && durMs > 0L) {
                durationLabel = String.format(java.util.Locale.US, "%.1fs", durMs / 1000f)
            }
        }.also {
            runCatching { retriever.release() }
        }
        PendingWallpaperDraft(
            kind = WallpaperKind.VIDEO,
            mediaPath = mediaPath,
            displayName = displayName,
            fitMode = fitMode,
            sourceDimensions = dimsLabel,
            durationLabel = durationLabel,
            tracksHubSource = tracksHubSource,
        )
    }

    fun decodeVideoThumbnail(path: String, maxDimPx: Int = 280): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val safeMax = maxDimPx.coerceAtLeast(64)
        val retriever = MediaMetadataRetriever()
        val rawFrame = runCatching {
            retriever.setDataSource(path)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    safeMax,
                    safeMax,
                ) ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else {
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        }.getOrNull().also {
            runCatching { retriever.release() }
        } ?: return null

        val clamped = clampBitmapToBounds(
            source = rawFrame,
            maxW = safeMax,
            maxH = safeMax,
        )
        if (clamped !== rawFrame && !rawFrame.isRecycled) {
            rawFrame.recycle()
        }
        return clamped
    }

    fun buildDarkGradientFallbackSpec(
        nowMs: Long = System.currentTimeMillis(),
    ): WallpaperSlotSpec = WallpaperSlotSpec(
        kind = WallpaperKind.DARK_GRADIENT,
        mediaPath = null,
        displayName = "Dark Gradient",
        fitMode = WallpaperFitMode.COVER,
        seasonalConfig = null,
        updatedAtMs = nowMs,
        tracksHubSource = false,
    )

    suspend fun applyDarkGradientFallbackToSystem(
        context: Context,
        updateHome: Boolean,
        updateLock: Boolean,
    ) = withContext(Dispatchers.IO) {
        if (!updateHome && !updateLock) return@withContext
        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull() ?: return@withContext
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        val bmp = Bitmap.createBitmap(targetW.coerceAtLeast(360), targetH.coerceAtLeast(640), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f,
                0f,
                0f,
                bmp.height.toFloat(),
                intArrayOf(
                    Color.rgb(0x0A, 0x0F, 0x1C),
                    Color.rgb(0x0E, 0x16, 0x28),
                    Color.rgb(0x05, 0x07, 0x0C),
                ),
                floatArrayOf(0f, 0.52f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), paint)
        val flags = when {
            updateHome && updateLock -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            updateHome -> WallpaperManager.FLAG_SYSTEM
            else -> WallpaperManager.FLAG_LOCK
        }
        runCatching { wm.setBitmap(bmp, null, true, flags) }
        bmp.recycle()
    }

    suspend fun ensureDefaultStudioPhotoFile(
        context: Context,
        fitMode: String = WallpaperFitMode.COVER,
    ): File? = withContext(Dispatchers.Default) {
        val outFile = File(wallpapersDir(context), "studio_default_bg.jpg")
        if (outFile.exists() && outFile.length() > 1024L) {
            return@withContext outFile
        }
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val engine = SeasonalWallpaperEngine().apply {
            configure(
                SeasonalWallpaperConfig(
                    fitMode = fitMode,
                    slot1 = com.example.model.SeasonalWeatherCatalog.defaultSlot(com.example.model.SeasonalWeatherType.NONE),
                    slot2 = com.example.model.SeasonalWeatherCatalog.defaultSlot(com.example.model.SeasonalWeatherType.NONE),
                ),
                targetW,
                targetH,
            )
        }
        try {
            engine.renderFrame(
                canvas = canvas,
                backgroundBitmap = null,
                dtSec = 0f,
                elapsedSec = 0f,
            )
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 94, fos)
            }
            outFile.takeIf { it.exists() && it.length() > 1024L }
        } catch (_: Throwable) {
            runCatching { outFile.delete() }
            null
        } finally {
            engine.release()
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    suspend fun createSeasonalVideoDraft(
        context: Context,
        config: SeasonalWallpaperConfig,
        onProgress: (Float) -> Unit,
    ): PendingWallpaperDraft = withContext(Dispatchers.Default) {
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        val durationSec = config.loopDurationSec.coerceIn(5, 15)
        val encodedFile = encodeSeasonalWallpaperToMp4(
            context = context,
            config = config,
            targetW = targetW,
            targetH = targetH,
            onProgress = onProgress,
        )
        val slot1Label = com.example.model.SeasonalWeatherCatalog.metaFor(config.slot1.type)?.label
        val slot2Label = com.example.model.SeasonalWeatherCatalog.metaFor(config.slot2.type)?.label
        val title = when {
            config.dynamicWeatherEnabled -> "Dynamic Live Weather"
            slot1Label != null && slot2Label != null -> "$slot1Label + $slot2Label"
            slot1Label != null -> "$slot1Label Loop"
            slot2Label != null -> "$slot2Label Loop"
            else -> "Seasonal Loop"
        }

        PendingWallpaperDraft(
            kind = WallpaperKind.SEASONAL_VIDEO,
            mediaPath = encodedFile?.absolutePath,
            displayName = title,
            fitMode = config.fitMode,
            formattedDimensions = "${targetW}×${targetH}",
            durationLabel = "${durationSec}s",
            seasonalConfig = config,
            encodedVideoAvailable = encodedFile != null,
        )
    }

    /**
     * Encodes the Seasonal Wallpaper Studio animation + scaled/formatted photo into a real MP4
     * video sized and aligned for the device screen. Falls back cleanly (returns null) if the
     * device lacks a compatible H.264 surface encoder.
     */
    suspend fun encodeSeasonalWallpaperToMp4(
        context: Context,
        config: SeasonalWallpaperConfig,
        targetW: Int,
        targetH: Int,
        onProgress: (Float) -> Unit,
    ): File? = withContext(Dispatchers.Default) {
        val (encodeW, encodeH) = computeAlignedEncodeSize(targetW, targetH)
        val outFile = File(wallpapersDir(context), "seasonal_${UUID.randomUUID()}.mp4")

        val bgBitmap = config.backgroundPhotoPath?.let { path ->
            decodeScaledBitmapFromFile(
                path = path,
                maxDimPx = max(encodeW, encodeH),
                targetWidthPx = encodeW,
                targetHeightPx = encodeH,
                centerCrop = config.fitMode == WallpaperFitMode.COVER,
            )
        }
        val bgTopLuminance = bgBitmap?.let { WallpaperBrightnessScorer.computeTopRegionLuminance(it) }

        val engine = SeasonalWallpaperEngine().apply {
            configureTopLuminance(bgTopLuminance)
            configure(config, encodeW, encodeH)
        }

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var muxerStarted = false

        val success = runCatching {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encodeW, encodeH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, ENCODE_BITRATE_BPS)
                setInteger(MediaFormat.KEY_FRAME_RATE, ENCODE_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                }
            }
            val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec = encoder
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = encoder.createInputSurface()
            inputSurface = surface
            encoder.start()

            val mediaMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mediaMuxer

            val bufferInfo = MediaCodec.BufferInfo()
            var trackIndex = -1
            var encodedSampleIndex = 0L
            val frameDurationUs = 1_000_000L / ENCODE_FPS.toLong()
            val totalFrames = config.loopDurationSec.coerceIn(5, 15) * ENCODE_FPS
            val dtSec = 1f / ENCODE_FPS.toFloat()

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted) { "Format changed twice" }
                            trackIndex = mediaMuxer.addTrack(encoder.outputFormat)
                            mediaMuxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encodedBuf = encoder.getOutputBuffer(outIdx)
                            if (encodedBuf != null) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    bufferInfo.size = 0
                                }
                                if (bufferInfo.size > 0 && muxerStarted && trackIndex >= 0) {
                                    bufferInfo.presentationTimeUs = encodedSampleIndex * frameDurationUs
                                    encodedSampleIndex++
                                    encodedBuf.position(bufferInfo.offset)
                                    encodedBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    mediaMuxer.writeSampleData(trackIndex, encodedBuf, bufferInfo)
                                }
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            for (frame in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    surface.lockHardwareCanvas()
                } else {
                    surface.lockCanvas(null)
                }
                try {
                    engine.renderFrame(
                        canvas = canvas,
                        backgroundBitmap = bgBitmap,
                        dtSec = dtSec,
                        elapsedSec = frame * dtSec,
                    )
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(endOfStream = false)
                onProgress(((frame + 1).toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
            }
            drainEncoder(endOfStream = true)
            true
        }.getOrElse {
            false
        }

        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { inputSurface?.release() }
        if (muxerStarted) {
            runCatching { muxer?.stop() }
        }
        runCatching { muxer?.release() }
        engine.release()
        bgBitmap?.recycle()

        if (success && outFile.exists() && outFile.length() > 1024L) {
            onProgress(1f)
            outFile
        } else {
            runCatching { outFile.delete() }
            null
        }
    }

    suspend fun applyWallpaperDraft(
        context: Context,
        draft: PendingWallpaperDraft,
        target: WallpaperTarget,
        fitMode: String,
        currentHome: WallpaperSlotSpec,
        currentLock: WallpaperSlotSpec,
        prefsRepository: LauncherPreferencesRepository,
    ): WallpaperApplyResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        val liveServiceAlreadyActive = isVeilLiveWallpaperActive(context)

        val storedHub = prefsRepository.preferencesFlow.first().wallpaperHubState
        val resolvedDraftBrightness = draft.brightnessScore
            ?: draft.mediaPath?.let { path ->
                storedHub.photoBrightnessScores[path] ?: storedHub.videoBrightnessScores[path]
            }
            ?: draft.seasonalConfig?.backgroundPhotoPath?.let { path ->
                storedHub.photoBrightnessScores[path]
            }

        var formattedPhotoForSystem: Bitmap? = null
        val finalSpec: WallpaperSlotSpec = when (draft.kind) {
            WallpaperKind.PHOTO -> {
                val srcPath = draft.mediaPath
                val formattedFile = srcPath?.let { path ->
                    val rawBmp = decodeScaledBitmapFromFile(
                        path = path,
                        maxDimPx = max(targetW, targetH),
                        targetWidthPx = targetW,
                        targetHeightPx = targetH,
                        centerCrop = fitMode == WallpaperFitMode.COVER,
                    )
                    if (rawBmp != null) {
                        val formatted = if (rawBmp.width == targetW && rawBmp.height == targetH) {
                            rawBmp
                        } else {
                            val outBmp = formatBitmapForWallpaper(rawBmp, targetW, targetH, fitMode)
                            rawBmp.recycle()
                            outBmp
                        }
                        val out = File(wallpapersDir(context), "photo_fmt_${UUID.randomUUID()}.jpg")
                        FileOutputStream(out).use { fos ->
                            formatted.compress(Bitmap.CompressFormat.JPEG, 94, fos)
                        }
                        if (wm != null) {
                            formattedPhotoForSystem = formatted
                        } else {
                            formatted.recycle()
                        }
                        out
                    } else {
                        null
                    }
                }
                WallpaperSlotSpec(
                    kind = WallpaperKind.PHOTO,
                    mediaPath = formattedFile?.absolutePath ?: draft.mediaPath,
                    displayName = draft.displayName.ifBlank { "Photo" },
                    fitMode = fitMode,
                    updatedAtMs = now,
                    tracksHubSource = draft.tracksHubSource,
                    brightnessScore = resolvedDraftBrightness,
                )
            }
            WallpaperKind.VIDEO -> WallpaperSlotSpec(
                kind = WallpaperKind.VIDEO,
                mediaPath = draft.mediaPath,
                displayName = draft.displayName.ifBlank { "Video" },
                fitMode = fitMode,
                updatedAtMs = now,
                tracksHubSource = draft.tracksHubSource,
                brightnessScore = resolvedDraftBrightness,
            )
            WallpaperKind.SEASONAL_VIDEO -> WallpaperSlotSpec(
                kind = WallpaperKind.SEASONAL_VIDEO,
                mediaPath = draft.mediaPath,
                displayName = draft.displayName.ifBlank { "Seasonal Video" },
                fitMode = fitMode,
                seasonalConfig = draft.seasonalConfig?.copy(fitMode = fitMode),
                updatedAtMs = now,
                tracksHubSource = draft.tracksHubSource,
                brightnessScore = resolvedDraftBrightness,
            )
            else -> WallpaperSlotSpec(kind = WallpaperKind.SYSTEM, updatedAtMs = now)
        }

        // Preserve pre-existing system Home photo when user targets Lock Screen with a video
        var nextHome = when (target) {
            WallpaperTarget.HOME, WallpaperTarget.BOTH -> finalSpec
            WallpaperTarget.LOCK -> currentHome
        }
        val nextLock = when (target) {
            WallpaperTarget.LOCK, WallpaperTarget.BOTH -> finalSpec
            WallpaperTarget.HOME -> currentLock
        }

        if (target == WallpaperTarget.LOCK &&
            finalSpec.isVideoType() &&
            nextHome.kind == WallpaperKind.SYSTEM &&
            wm != null &&
            !liveServiceAlreadyActive
        ) {
            snapshotSystemHomeDrawable(context, wm, targetW, targetH)?.let { snapshot ->
                nextHome = snapshot
            }
        }

        var appliedStatic = false
        try {
            if (finalSpec.kind == WallpaperKind.PHOTO && wm != null) {
                val bmp = formattedPhotoForSystem ?: finalSpec.mediaPath?.let {
                    decodeScaledBitmapFromFile(
                        path = it,
                        maxDimPx = max(targetW, targetH),
                        targetWidthPx = targetW,
                        targetHeightPx = targetH,
                        centerCrop = fitMode == WallpaperFitMode.COVER,
                    )
                }
                if (bmp != null) {
                    val otherSlotIsLive = when (target) {
                        WallpaperTarget.HOME -> nextLock.isVideoType() && liveServiceAlreadyActive
                        WallpaperTarget.LOCK -> nextHome.isVideoType() && liveServiceAlreadyActive
                        WallpaperTarget.BOTH -> false
                    }
                    val flags = when (target) {
                        WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                        WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                        WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    }
                    if (!otherSlotIsLive || target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) {
                        appliedStatic = runCatching {
                            wm.setBitmap(bmp, null, true, flags)
                            true
                        }.getOrDefault(false)
                    }
                    if (!bmp.isRecycled) bmp.recycle()
                    formattedPhotoForSystem = null
                }
            } else if (wm != null && (target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) && nextLock.isVideoType()) {
                // If Home is already running VeilWallpaperService, clear any standalone static lock bitmap
                // so the Lock Screen is free to render the live wallpaper service instead of remaining frozen.
                if (liveServiceAlreadyActive && !isLockScreenLiveWallpaperActive(context)) {
                    runCatching { wm.clear(WallpaperManager.FLAG_LOCK) }
                }
            }
        } finally {
            formattedPhotoForSystem?.let { if (!it.isRecycled) it.recycle() }
            formattedPhotoForSystem = null
        }

        prefsRepository.setWallpaperSpecs(homeSpec = nextHome, lockSpec = nextLock, hubState = storedHub)
        cleanupOrphanedFiles(
            context = context,
            keepPaths = collectReferencedPaths(nextHome, nextLock, storedHub),
        )

        val homeLiveActive = isVeilLiveWallpaperActive(context)
        val lockLiveActive = isLockScreenLiveWallpaperActive(context)
        val requiresLiveActivation = shouldRequireLiveWallpaperActivation(
            homeIsVideo = nextHome.isVideoType(),
            lockIsVideo = nextLock.isVideoType(),
            isHomeLiveActive = homeLiveActive,
            isLockLiveActive = lockLiveActive,
        )

        WallpaperApplyResult(
            homeSpec = nextHome,
            lockSpec = nextLock,
            needsLiveWallpaperActivation = requiresLiveActivation,
            appliedToSystemStatic = appliedStatic,
        )
    }

    suspend fun syncTrackingSlotsWithHub(
        context: Context,
        hubState: WallpaperHubState,
        weatherState: WeatherState,
        currentHome: WallpaperSlotSpec,
        currentLock: WallpaperSlotSpec,
        prefsRepository: LauncherPreferencesRepository,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val sanitizedHub = hubState.sanitized()
        val isVideoSource = sanitizedHub.sourceKind == com.example.model.WallpaperSourceKind.VIDEO
        val resolvedVideoPath = if (isVideoSource) sanitizedHub.activeVideoPoolPath() else null
        val resolvedImagePath = if (!isVideoSource) sanitizedHub.activeImagePath() else null
        val resolvedName = sanitizedHub.activeSourceSummary()

        fun updateSlot(spec: WallpaperSlotSpec): WallpaperSlotSpec {
            if (!spec.tracksHubSource) return spec
            if (isVideoSource) {
                val videoPath = resolvedVideoPath ?: return spec
                return spec.copy(
                    kind = WallpaperKind.VIDEO,
                    mediaPath = videoPath,
                    displayName = resolvedName,
                    seasonalConfig = null,
                    updatedAtMs = now,
                    tracksHubSource = true,
                    brightnessScore = hubState.videoBrightnessScores[videoPath],
                )
            }
            if (resolvedImagePath == null) return spec
            val imageBrightness = hubState.photoBrightnessScores[resolvedImagePath]
            return when (spec.kind) {
                WallpaperKind.PHOTO,
                WallpaperKind.VIDEO,
                WallpaperKind.DARK_GRADIENT,
                WallpaperKind.SYSTEM -> spec.copy(
                    kind = WallpaperKind.PHOTO,
                    mediaPath = resolvedImagePath,
                    displayName = resolvedName,
                    seasonalConfig = null,
                    updatedAtMs = now,
                    tracksHubSource = true,
                    brightnessScore = imageBrightness,
                )
                WallpaperKind.SEASONAL_VIDEO -> {
                    val existingSeasonal = spec.seasonalConfig ?: return spec
                    val withBg = existingSeasonal.copy(
                        backgroundPhotoPath = resolvedImagePath,
                        backgroundPhotoName = resolvedName,
                    )
                    val updatedSeasonal = if (existingSeasonal.dynamicWeatherEnabled) {
                        SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
                            config = withBg,
                            weatherState = weatherState,
                            previewOverrideMode = hubState.previewWeatherMode,
                        )
                    } else {
                        withBg
                    }
                    spec.copy(
                        displayName = if (updatedSeasonal.dynamicWeatherEnabled) "Dynamic • $resolvedName" else spec.displayName,
                        seasonalConfig = updatedSeasonal,
                        updatedAtMs = now,
                        brightnessScore = imageBrightness,
                    )
                }
                else -> spec
            }
        }

        val nextHome = updateSlot(currentHome)
        val nextLock = updateSlot(currentLock)
        prefsRepository.setWallpaperSpecs(
            homeSpec = nextHome,
            lockSpec = nextLock,
            hubState = sanitizedHub,
            notifyService = true,
        )

        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        val (targetW, targetH) = computeTargetWallpaperSize(context)
        if (wm != null && resolvedImagePath != null) {
            val updateHomeStatic = nextHome != currentHome && nextHome.kind == WallpaperKind.PHOTO
            val updateLockStatic = nextLock != currentLock && nextLock.kind == WallpaperKind.PHOTO
            if (updateHomeStatic || updateLockStatic) {
                val targetFitMode = when {
                    updateHomeStatic -> nextHome.fitMode
                    else -> nextLock.fitMode
                }
                val bmp = decodeScaledBitmapFromFile(
                    path = resolvedImagePath,
                    maxDimPx = max(targetW, targetH),
                    targetWidthPx = targetW,
                    targetHeightPx = targetH,
                    centerCrop = targetFitMode == WallpaperFitMode.COVER,
                )
                if (bmp != null) {
                    val flags = when {
                        updateHomeStatic && updateLockStatic -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                        updateHomeStatic -> WallpaperManager.FLAG_SYSTEM
                        else -> WallpaperManager.FLAG_LOCK
                    }
                    runCatching { wm.setBitmap(bmp, null, true, flags) }
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
        }

        cleanupOrphanedFiles(
            context = context,
            keepPaths = collectReferencedPaths(nextHome, nextLock, sanitizedHub),
        )
    }

    suspend fun clearWallpaperSlot(
        context: Context,
        target: WallpaperTarget,
        currentHome: WallpaperSlotSpec,
        currentLock: WallpaperSlotSpec,
        prefsRepository: LauncherPreferencesRepository,
    ) = withContext(Dispatchers.IO) {
        val cleared = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM, updatedAtMs = System.currentTimeMillis())
        val nextHome = if (target == WallpaperTarget.HOME || target == WallpaperTarget.BOTH) cleared else currentHome
        val nextLock = if (target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) cleared else currentLock
        val storedHub = prefsRepository.preferencesFlow.first().wallpaperHubState
        prefsRepository.setWallpaperSpecs(homeSpec = nextHome, lockSpec = nextLock, hubState = storedHub)
        cleanupOrphanedFiles(
            context = context,
            keepPaths = collectReferencedPaths(nextHome, nextLock, storedHub),
        )
    }

    fun cleanupOrphanedFilesForState(
        context: Context,
        home: WallpaperSlotSpec,
        lock: WallpaperSlotSpec,
        hubState: WallpaperHubState,
    ) {
        cleanupOrphanedFiles(
            context = context,
            keepPaths = collectReferencedPaths(home, lock, hubState),
        )
    }

    /**
     * Decodes a wallpaper image capped to [targetWidthPx] x [targetHeightPx] (or [maxDimPx])
     * in full 32-bit [Bitmap.Config.ARGB_8888] color without downgrading to RGB_565.
     *
     * Uses single-pass [ImageDecoder.setTargetSize] (+ [ImageDecoder.setCrop] for center-crop)
     * on API 28+, and [BitmapFactory.Options] (`inJustDecodeBounds` + `inSampleSize` + scaled decode)
     * as fallback.
     */
    fun decodeScaledBitmapFromFile(
        path: String,
        maxDimPx: Int,
        targetWidthPx: Int = 0,
        targetHeightPx: Int = 0,
        centerCrop: Boolean = false,
        requireAlpha: Boolean = true,
    ): Bitmap? {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val safeMaxDim = maxDimPx.coerceAtLeast(64)
        val boundW = if (targetWidthPx > 0) targetWidthPx.coerceAtMost(safeMaxDim) else safeMaxDim
        val boundH = if (targetHeightPx > 0) targetHeightPx.coerceAtMost(safeMaxDim) else safeMaxDim

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedViaImageDecoder = runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // Keep 32-bit sRGB ARGB_8888 (never MEMORY_POLICY_LOW_RAM / RGB_565) so
                    // dark night skies and twilight gradients remain free of color banding.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_DEFAULT
                    decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    val plan = computeDecodePlan(
                        srcW = srcW,
                        srcH = srcH,
                        maxW = boundW,
                        maxH = boundH,
                        centerCrop = centerCrop,
                    )
                    if (plan.scaledWidth < srcW || plan.scaledHeight < srcH) {
                        decoder.setTargetSize(plan.scaledWidth, plan.scaledHeight)
                    }
                    plan.cropRect?.let { crop ->
                        decoder.crop = crop
                    }
                }
            }.getOrNull()
            if (decodedViaImageDecoder != null) {
                return decodedViaImageDecoder
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val plan = computeDecodePlan(
            srcW = bounds.outWidth,
            srcH = bounds.outHeight,
            maxW = boundW,
            maxH = boundH,
            centerCrop = centerCrop,
        )
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= plan.scaledWidth &&
            bounds.outHeight / (sample * 2) >= plan.scaledHeight
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull() ?: return null
        val bounded = applyDecodePlanFallback(
            source = decoded,
            maxW = boundW,
            maxH = boundH,
            centerCrop = centerCrop,
        )
        if (bounded !== decoded && !decoded.isRecycled) {
            decoded.recycle()
        }
        return bounded
    }

    internal fun computeDecodePlan(
        srcW: Int,
        srcH: Int,
        maxW: Int,
        maxH: Int,
        centerCrop: Boolean,
    ): WallpaperDecodePlan {
        val safeSrcW = srcW.coerceAtLeast(1)
        val safeSrcH = srcH.coerceAtLeast(1)
        val safeMaxW = maxW.coerceAtLeast(1)
        val safeMaxH = maxH.coerceAtLeast(1)

        if (!centerCrop) {
            if (safeSrcW <= safeMaxW && safeSrcH <= safeMaxH) {
                return WallpaperDecodePlan(safeSrcW, safeSrcH, cropRect = null)
            }
            val fitScale = min(safeMaxW.toFloat() / safeSrcW.toFloat(), safeMaxH.toFloat() / safeSrcH.toFloat())
            val outW = (safeSrcW * fitScale).roundToInt().coerceIn(1, safeMaxW)
            val outH = (safeSrcH * fitScale).roundToInt().coerceIn(1, safeMaxH)
            return WallpaperDecodePlan(outW, outH, cropRect = null)
        }

        val coverScale = max(safeMaxW.toFloat() / safeSrcW.toFloat(), safeMaxH.toFloat() / safeSrcH.toFloat())
        val clampedScale = min(1f, coverScale)
        val scaledW = (safeSrcW * clampedScale).roundToInt().coerceAtLeast(1)
        val scaledH = (safeSrcH * clampedScale).roundToInt().coerceAtLeast(1)

        if (scaledW <= safeMaxW && scaledH <= safeMaxH) {
            return WallpaperDecodePlan(scaledW, scaledH, cropRect = null)
        }

        val targetRatio = safeMaxW.toFloat() / safeMaxH.toFloat()
        val scaledRatio = scaledW.toFloat() / scaledH.toFloat()
        val cropW: Int
        val cropH: Int
        if (scaledRatio > targetRatio) {
            cropH = min(scaledH, safeMaxH)
            cropW = (cropH * targetRatio).roundToInt().coerceIn(1, min(scaledW, safeMaxW))
        } else {
            cropW = min(scaledW, safeMaxW)
            cropH = (cropW / targetRatio).roundToInt().coerceIn(1, min(scaledH, safeMaxH))
        }
        val left = ((scaledW - cropW) / 2).coerceIn(0, (scaledW - cropW).coerceAtLeast(0))
        val top = ((scaledH - cropH) / 2).coerceIn(0, (scaledH - cropH).coerceAtLeast(0))
        return WallpaperDecodePlan(
            scaledWidth = scaledW,
            scaledHeight = scaledH,
            cropRect = Rect(left, top, left + cropW, top + cropH),
        )
    }

    private fun applyDecodePlanFallback(
        source: Bitmap,
        maxW: Int,
        maxH: Int,
        centerCrop: Boolean,
    ): Bitmap {
        val plan = computeDecodePlan(
            srcW = source.width,
            srcH = source.height,
            maxW = maxW,
            maxH = maxH,
            centerCrop = centerCrop,
        )
        val outW = plan.outputWidth
        val outH = plan.outputHeight
        val needsResize = outW < source.width || outH < source.height || plan.cropRect != null
        val needsConfig = source.config != Bitmap.Config.ARGB_8888
        if (!needsResize && !needsConfig) return source

        val srcRect = if (plan.cropRect != null) {
            val sx = source.width.toFloat() / plan.scaledWidth.toFloat()
            val sy = source.height.toFloat() / plan.scaledHeight.toFloat()
            val left = (plan.cropRect.left * sx).roundToInt().coerceIn(0, source.width - 1)
            val top = (plan.cropRect.top * sy).roundToInt().coerceIn(0, source.height - 1)
            val right = (plan.cropRect.right * sx).roundToInt().coerceIn(left + 1, source.width)
            val bottom = (plan.cropRect.bottom * sy).roundToInt().coerceIn(top + 1, source.height)
            Rect(left, top, right, bottom)
        } else {
            Rect(0, 0, source.width, source.height)
        }

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(
            source,
            srcRect,
            Rect(0, 0, outW, outH),
            paint,
        )
        return out
    }

    private fun clampBitmapToBounds(
        source: Bitmap,
        maxW: Int,
        maxH: Int,
    ): Bitmap = applyDecodePlanFallback(
        source = source,
        maxW = maxW,
        maxH = maxH,
        centerCrop = false,
    )

    private fun computeAlignedEncodeSize(targetW: Int, targetH: Int): Pair<Int, Int> {
        fun align16(v: Int): Int = ((v + 8) / 16 * 16).coerceAtLeast(16)
        return if (targetW <= targetH) {
            val w = align16(min(targetW, ENCODE_SHORT_SIDE_PX))
            val h = align16((w.toFloat() * targetH / max(1, targetW)).roundToInt())
            w to h
        } else {
            val h = align16(min(targetH, ENCODE_SHORT_SIDE_PX))
            val w = align16((h.toFloat() * targetW / max(1, targetH)).roundToInt())
            w to h
        }
    }

    private fun snapshotSystemHomeDrawable(
        context: Context,
        wm: WallpaperManager,
        targetW: Int,
        targetH: Int,
    ): WallpaperSlotSpec? {
        val drawable = runCatching { wm.peekDrawable() ?: wm.drawable }.getOrNull() ?: return null
        val rawBmp = if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            drawable.bitmap
        } else {
            null
        } ?: return null
        val formatted = formatBitmapForWallpaper(rawBmp, targetW, targetH, WallpaperFitMode.COVER)
        val out = File(wallpapersDir(context), "home_snapshot_${UUID.randomUUID()}.jpg")
        FileOutputStream(out).use { fos ->
            formatted.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        formatted.recycle()
        return WallpaperSlotSpec(
            kind = WallpaperKind.PHOTO,
            mediaPath = out.absolutePath,
            displayName = "Previous Home Wallpaper",
            fitMode = WallpaperFitMode.COVER,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    private fun collectReferencedPaths(
        home: WallpaperSlotSpec,
        lock: WallpaperSlotSpec,
        hubState: WallpaperHubState = WallpaperHubState(),
    ): Set<String> = buildSet {
        listOf(home, lock).forEach { spec ->
            spec.mediaPath?.let { add(it) }
            spec.seasonalConfig?.backgroundPhotoPath?.let { add(it) }
        }
        hubState.photoPoolPaths.forEach { add(it) }
        hubState.videoPoolPaths.forEach { add(it) }
        hubState.activeVideoPath?.let { add(it) }
    }

    private fun cleanupOrphanedFiles(context: Context, keepPaths: Set<String>) {
        val dir = wallpapersDir(context)
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in keepPaths) {
                // Keep files created very recently (< 10 mins) just in case user is mid-edit in Studio
                val ageMs = System.currentTimeMillis() - file.lastModified()
                if (ageMs > 10L * 60L * 1000L || !file.name.startsWith("studio_")) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
        }.getOrNull()
    }

    private fun WallpaperSlotSpec.isVideoType(): Boolean =
        kind == WallpaperKind.VIDEO || kind == WallpaperKind.SEASONAL_VIDEO
}
