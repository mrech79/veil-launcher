package com.example.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.view.ViewGroup
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot

@Immutable
data class SystemWidgetProviderUi(
    val provider: ComponentName,
    val userHandle: UserHandle,
    val packageName: String,
    val label: String,
    val appName: String,
    val isWorkProfile: Boolean,
    val sizeLabel: String,
    val description: String?,
    val minHeightDp: Int,
    val appIconBitmap: ImageBitmap?,
    val previewBitmap: ImageBitmap?,
)

class LauncherWidgetHost(
    private val context: Context,
) {
    companion object {
        const val HOST_ID = 0x5645
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = VeilAppWidgetHost(context, HOST_ID)
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val packageManager: PackageManager = context.packageManager
    private val hostViewCache = mutableMapOf<Int, AppWidgetHostView>()
    private val activeTouchWidgetIds = mutableSetOf<Int>()

    private data class ActiveHostViewEntry(
        val appWidgetId: Int,
        val coordinates: LayoutCoordinates,
    )

    private val activeHostViewBounds = mutableMapOf<Any, ActiveHostViewEntry>()

    @Volatile
    var isWidgetTouchActive: Boolean = false
        private set

    fun registerActiveHostViewBounds(token: Any, appWidgetId: Int, coordinates: LayoutCoordinates) {
        activeHostViewBounds[token] = ActiveHostViewEntry(appWidgetId, coordinates)
    }

    fun unregisterActiveHostViewBounds(token: Any) {
        activeHostViewBounds.remove(token)
    }

    fun isPointInsideActiveHostView(rootPos: Offset): Boolean {
        if (activeHostViewBounds.isEmpty()) return false
        val iterator = activeHostViewBounds.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            val coords = entry.coordinates
            if (!coords.isAttached) {
                iterator.remove()
                continue
            }
            val rect = coords.boundsInRoot()
            if (!rect.isEmpty && rect.contains(rootPos)) {
                return true
            }
        }
        return false
    }

    private fun attachTouchTracking(appWidgetId: Int, hostView: AppWidgetHostView) {
        if (hostView is VeilAppWidgetHostView) {
            hostView.onDisallowParentInterceptChanged = { disallow ->
                if (disallow) {
                    activeTouchWidgetIds.add(appWidgetId)
                } else {
                    activeTouchWidgetIds.remove(appWidgetId)
                }
                isWidgetTouchActive = activeTouchWidgetIds.isNotEmpty()
            }
        }
    }

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateAppWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId > 0) {
            activeTouchWidgetIds.remove(appWidgetId)
            isWidgetTouchActive = activeTouchWidgetIds.isNotEmpty()
            activeHostViewBounds.entries.removeAll { it.value.appWidgetId == appWidgetId }
            hostViewCache.remove(appWidgetId)?.let { cached ->
                (cached as? VeilAppWidgetHostView)?.clearParentDisallowIntercept()
                (cached.parent as? ViewGroup)?.removeView(cached)
            }
            runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        }
    }

    fun tryBindWidget(
        appWidgetId: Int,
        provider: ComponentName,
        profile: UserHandle,
    ): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, profile, provider, null)
        }.getOrDefault(false)
    }

    fun createBindIntent(
        appWidgetId: Int,
        provider: ComponentName,
        profile: UserHandle,
    ): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, profile)
        }
    }

    fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? =
        runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()

    fun needsConfiguration(appWidgetId: Int): Boolean {
        val info = getAppWidgetInfo(appWidgetId) ?: return false
        if (info.configure == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val optional = (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
            if (optional) return false
        }
        return true
    }

    fun getOrCreateHostView(appWidgetId: Int, widthDp: Int, heightDp: Int): AppWidgetHostView? {
        val info = getAppWidgetInfo(appWidgetId) ?: run {
            hostViewCache.remove(appWidgetId)?.let { cached ->
                (cached.parent as? ViewGroup)?.removeView(cached)
            }
            return null
        }
        val cached = hostViewCache[appWidgetId]
        if (cached != null) {
            cached.setAppWidget(appWidgetId, info)
            cached.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            cached.setPadding(0, 0, 0, 0)
            attachTouchTracking(appWidgetId, cached)
            updateHostViewSize(cached, widthDp, heightDp)
            return cached
        }
        return createHostView(appWidgetId, widthDp, heightDp)?.also { created ->
            hostViewCache[appWidgetId] = created
        }
    }

    fun createHostView(appWidgetId: Int, widthDp: Int, heightDp: Int): AppWidgetHostView? {
        val info = getAppWidgetInfo(appWidgetId) ?: return null
        val hostView = runCatching {
            appWidgetHost.createView(context, appWidgetId, info)
        }.getOrNull() ?: return null

        hostView.setAppWidget(appWidgetId, info)
        hostView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        hostView.setPadding(0, 0, 0, 0)
        attachTouchTracking(appWidgetId, hostView)
        updateHostViewSize(hostView, widthDp, heightDp)
        return hostView
    }

    fun updateHostViewSize(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val w = widthDp.coerceAtLeast(100)
        val h = heightDp.coerceAtLeast(56)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
        }
        runCatching { hostView.updateAppWidgetOptions(options) }
    }

    fun captureHostViewSnapshot(appWidgetId: Int): ImageBitmap? {
        val hostView = hostViewCache[appWidgetId] ?: return null
        if (!hostView.isLaidOut || hostView.width <= 0 || hostView.height <= 0) {
            return null
        }
        return runCatching {
            val bitmap = Bitmap.createBitmap(
                hostView.width,
                hostView.height,
                Bitmap.Config.ARGB_8888,
            )
            hostView.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    fun loadInstalledProviders(): List<SystemWidgetProviderUi> {
        val myHandle = Process.myUserHandle()
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(myHandle))
        val results = mutableListOf<SystemWidgetProviderUi>()
        val iconCache = mutableMapOf<String, ImageBitmap?>()

        for (profile in profiles) {
            val isWork = profile != myHandle
            val providers = runCatching {
                appWidgetManager.getInstalledProvidersForProfile(profile)
            }.getOrElse {
                if (profile == myHandle) appWidgetManager.installedProviders else emptyList()
            }

            for (info in providers) {
                val pkgName = info.provider.packageName
                val label = runCatching { info.loadLabel(packageManager) }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: info.provider.shortClassName

                val appName = runCatching {
                    val appInfo = packageManager.getApplicationInfo(pkgName, 0)
                    packageManager.getApplicationLabel(appInfo).toString()
                }.getOrDefault(pkgName)

                val cacheKey = "$pkgName|${profile.hashCode()}"
                val appIcon = iconCache.getOrPut(cacheKey) {
                    runCatching {
                        val baseIcon = packageManager.getApplicationIcon(pkgName)
                        val badged = if (isWork) {
                            packageManager.getUserBadgedIcon(baseIcon, profile)
                        } else {
                            baseIcon
                        }
                        drawableToBitmap(badged, maxW = 72, maxH = 72, preserveAspect = false)
                    }.getOrNull()
                }

                val preview = runCatching {
                    val drawable = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0)
                    drawable?.let { drawableToBitmap(it, maxW = 220, maxH = 130, preserveAspect = true) }
                }.getOrNull()

                val minHeightDp = computeRecommendedHeightDp(info)
                val sizeLabel = computeSizeLabel(info)
                val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { info.loadDescription(context)?.toString()?.trim()?.takeIf { it.isNotBlank() } }.getOrNull()
                } else {
                    null
                }

                results.add(
                    SystemWidgetProviderUi(
                        provider = info.provider,
                        userHandle = profile,
                        packageName = pkgName,
                        label = label,
                        appName = appName,
                        isWorkProfile = isWork,
                        sizeLabel = sizeLabel,
                        description = description,
                        minHeightDp = minHeightDp,
                        appIconBitmap = appIcon,
                        previewBitmap = preview,
                    ),
                )
            }
        }

        return results.sortedWith(compareBy({ it.appName.lowercase() }, { it.isWorkProfile }, { it.label.lowercase() }))
    }

    private fun computeSizeLabel(info: AppWidgetProviderInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            info.targetCellWidth > 0 &&
            info.targetCellHeight > 0
        ) {
            return "${info.targetCellWidth} × ${info.targetCellHeight}"
        }
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val minWdp = (info.minWidth / density).toInt()
        val minHdp = (info.minHeight / density).toInt()
        val cols = ((minWdp + 30) / 70).coerceIn(1, 5)
        val rows = ((minHdp + 30) / 70).coerceIn(1, 5)
        return "$cols × $rows"
    }

    private fun computeRecommendedHeightDp(info: AppWidgetProviderInfo): Int {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val fromMinHeight = (info.minHeight / density).toInt()
        val fromCells = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight * 76
        } else {
            0
        }
        return maxOf(fromMinHeight, fromCells, 96).coerceIn(88, 260)
    }

    private fun drawableToBitmap(
        drawable: Drawable,
        maxW: Int,
        maxH: Int,
        preserveAspect: Boolean,
    ): ImageBitmap {
        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxW
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxH
        val (targetW, targetH) = if (preserveAspect) {
            val scale = minOf(maxW.toFloat() / intrinsicW, maxH.toFloat() / intrinsicH)
            ((intrinsicW * scale).toInt().coerceIn(32, maxW)) to
                ((intrinsicH * scale).toInt().coerceIn(32, maxH))
        } else {
            maxW to maxH
        }

        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width > 0 && bmp.height > 0) {
                return Bitmap.createScaledBitmap(bmp, targetW, targetH, true).asImageBitmap()
            }
        }
        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}
