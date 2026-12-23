package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

class InstalledAppsRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val launcherApps =
        appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager =
        appContext.getSystemService(Context.USER_SERVICE) as UserManager
    private val myUserHandle: UserHandle = Process.myUserHandle()

    private val iconCacheMaxKb: Int =
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 24).coerceIn(2 * 1024, 12 * 1024)

    private val iconCache = object : LruCache<String, ImageBitmap>(iconCacheMaxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    fun trimMemory() {
        iconCache.evictAll()
    }

    fun observeInstalledApps(): Flow<List<AppItem>> = callbackFlow {
        val activeRefreshJob = AtomicReference<Job?>(null)
        fun emitLatest() {
            val job = launch(Dispatchers.IO) {
                trySend(loadAllLaunchableApps())
            }
            activeRefreshJob.getAndSet(job)?.cancel()
        }

        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = emitLatest()
            override fun onPackageAdded(packageName: String, user: UserHandle) = emitLatest()
            override fun onPackageChanged(packageName: String, user: UserHandle) = emitLatest()
            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = emitLatest()

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = emitLatest()
        }

        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        emitLatest()

        awaitClose {
            activeRefreshJob.getAndSet(null)?.cancel()
            launcherApps.unregisterCallback(callback)
        }
    }

    fun hasMultipleProfiles(): Boolean =
        runCatching { userManager.userProfiles.size > 1 }.getOrDefault(false)

    private fun loadAllLaunchableApps(): List<AppItem> {
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(myUserHandle))
        val results = mutableListOf<AppItem>()

        for (profile in profiles) {
            val serial = runCatching { userManager.getSerialNumberForUser(profile) }.getOrDefault(0L)
            val isWork = profile != myUserHandle
            val activities: List<LauncherActivityInfo> =
                runCatching { launcherApps.getActivityList(null, profile) }.getOrDefault(emptyList())

            for (info in activities) {
                val componentName = info.componentName
                if (componentName.packageName == appContext.packageName) continue

                val key = "${componentName.packageName}/${componentName.className}#$serial"
                val label = info.label?.toString()?.trim().orEmpty()
                    .ifEmpty { componentName.packageName }

                val iconBitmap = iconCache.get(key) ?: runCatching {
                    val drawable = info.getBadgedIcon(0)
                    drawableToImageBitmap(drawable)
                }.getOrNull()?.also { iconCache.put(key, it) }

                results.add(
                    AppItem(
                        componentKey = key,
                        packageName = componentName.packageName,
                        className = componentName.className,
                        label = label,
                        userHandle = profile,
                        userSerialNumber = serial,
                        isWorkProfile = isWork,
                        iconBitmap = iconBitmap,
                    ),
                )
            }
        }

        return results.sortedWith(
            compareBy<AppItem> { it.label.lowercase() }.thenBy { it.isWorkProfile },
        )
    }

    fun launchApp(app: AppItem): Boolean {
        return try {
            launcherApps.startMainActivity(
                ComponentName(app.packageName, app.className),
                app.userHandle,
                null,
                null,
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(app: AppItem) {
        val opened = runCatching {
            launcherApps.startAppDetailsActivity(
                ComponentName(app.packageName, app.className),
                app.userHandle,
                null,
                null,
            )
            true
        }.getOrDefault(false)

        if (!opened) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", app.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            }
        }
    }

    fun uninstallApp(app: AppItem): Boolean {
        val deleteIntent = Intent(
            Intent.ACTION_DELETE,
            Uri.fromParts("package", app.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(Intent.EXTRA_USER, app.userHandle)
        }
        return runCatching {
            appContext.startActivity(deleteIntent)
            true
        }.getOrDefault(false)
    }

    private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap {
        val sizePx = ICON_SIZE_PX
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width > 0 && bmp.height > 0) {
                val scaled = if (bmp.width != sizePx || bmp.height != sizePx) {
                    Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
                } else {
                    bmp
                }
                return scaled.asImageBitmap()
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    companion object {
        private const val ICON_SIZE_PX = 84
    }
}
