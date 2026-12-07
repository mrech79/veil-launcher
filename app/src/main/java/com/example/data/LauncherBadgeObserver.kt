package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class LauncherBadgeSnapshot(
    val isDefaultLauncher: Boolean = false,
    val hasShortcutHostPermission: Boolean = false,
    val activeBadgeTimestamps: Map<String, Long> = emptyMap(),
    val badgeHints: Map<String, String> = emptyMap(),
)

/**
 * Play Creator Program-compliant badge & shortcut observer using Android's
 * standard LauncherApps API when Veil is the active default Home launcher.
 * Tracks newly added/updated dynamic/cached/conversation shortcuts as active alerts,
 * clears when shortcuts are withdrawn or cleared, and stays clear until a newer update arrives.
 */
class LauncherBadgeObserver(
    private val context: Context,
) {
    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager
    private val packageManager = context.packageManager
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val refreshTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    private data class PackageShortcutBaseline(
        val shortcutIds: Set<String>,
        val maxTimestampMs: Long,
    )

    private val baselineByBadgeKey = ConcurrentHashMap<String, PackageShortcutBaseline>()
    private val activeBadges = ConcurrentHashMap<String, Long>()
    private val hintByBadgeKey = ConcurrentHashMap<String, String>()

    fun triggerRefresh() {
        refreshTriggers.tryEmit(Unit)
    }

    fun isDefaultLauncher(): Boolean {
        val hostPerm = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        if (hostPerm) return true
        val resolvedPkg = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
        }.getOrNull()
        return resolvedPkg == context.packageName
    }

    fun observeSystemShortcutBadges(): Flow<LauncherBadgeSnapshot> = callbackFlow {
        var baselineInitialized = false

        fun emitSnapshot(hostPerm: Boolean) {
            trySend(
                LauncherBadgeSnapshot(
                    isDefaultLauncher = hostPerm || isDefaultLauncher(),
                    hasShortcutHostPermission = hostPerm,
                    activeBadgeTimestamps = activeBadges.toMap(),
                    badgeHints = hintByBadgeKey.toMap(),
                ),
            )
        }

        fun scanAllShortcuts() {
            val hostPerm = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
            if (!hostPerm || Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
                baselineInitialized = false
                baselineByBadgeKey.clear()
                activeBadges.clear()
                hintByBadgeKey.clear()
                emitSnapshot(hostPerm)
                return
            }

            val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(Process.myUserHandle()))
            val seenBadgeKeys = HashSet<String>()

            for (profile in profiles) {
                val serial = runCatching { userManager.getSerialNumberForUser(profile) }.getOrDefault(0L)
                val query = LauncherApps.ShortcutQuery().setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
                val shortcuts = runCatching {
                    launcherApps.getShortcuts(query, profile)
                }.getOrNull().orEmpty()

                val grouped = shortcuts
                    .filter { isRelevantShortcut(it) }
                    .groupBy { it.`package` }

                for ((pkg, pkgShortcuts) in grouped) {
                    if (pkg == context.packageName) continue
                    val badgeKey = "$pkg|$serial"
                    seenBadgeKeys.add(badgeKey)
                    reconcilePackageShortcuts(
                        badgeKey = badgeKey,
                        shortcuts = pkgShortcuts,
                        recordBaselineOnly = !baselineInitialized,
                    )
                }
            }

            if (baselineInitialized) {
                // Any package that previously had an active shortcut badge but now has 0 active shortcuts is cleared
                val clearedKeys = activeBadges.keys.filter { it !in seenBadgeKeys }
                clearedKeys.forEach { key ->
                    activeBadges.remove(key)
                    hintByBadgeKey.remove(key)
                    baselineByBadgeKey.remove(key)
                }
            } else {
                baselineInitialized = true
            }

            emitSnapshot(hostPerm)
        }

        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                ioScope.launch {
                    val serial = runCatching { userManager.getSerialNumberForUser(user) }.getOrDefault(0L)
                    val badgeKey = "$packageName|$serial"
                    activeBadges.remove(badgeKey)
                    hintByBadgeKey.remove(badgeKey)
                    baselineByBadgeKey.remove(badgeKey)
                    emitSnapshot(runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false))
                }
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) = Unit

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                ioScope.launch { scanAllShortcuts() }
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = Unit

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = Unit

            override fun onShortcutsChanged(
                packageName: String,
                shortcuts: MutableList<ShortcutInfo>,
                user: UserHandle,
            ) {
                if (packageName == context.packageName) return
                ioScope.launch {
                    val hostPerm = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
                    if (!hostPerm) {
                        emitSnapshot(false)
                        return@launch
                    }
                    val serial = runCatching { userManager.getSerialNumberForUser(user) }.getOrDefault(0L)
                    val badgeKey = "$packageName|$serial"
                    val relevant = shortcuts.filter { isRelevantShortcut(it) }
                    reconcilePackageShortcuts(
                        badgeKey = badgeKey,
                        shortcuts = relevant,
                        recordBaselineOnly = !baselineInitialized,
                    )
                    emitSnapshot(true)
                }
            }
        }

        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        val refreshJob = ioScope.launch {
            scanAllShortcuts()
            refreshTriggers.collect {
                scanAllShortcuts()
            }
        }

        awaitClose {
            refreshJob.cancel()
            runCatching { launcherApps.unregisterCallback(callback) }
        }
    }

    private fun isRelevantShortcut(info: ShortcutInfo): Boolean {
        if (!info.isEnabled) return false
        if (info.isDeclaredInManifest && !info.isDynamic && !info.isCached) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (info.isExcludedFromSurfaces(ShortcutInfo.SURFACE_LAUNCHER)) return false
        }
        return info.isDynamic || info.isCached || info.isPinned
    }

    private fun reconcilePackageShortcuts(
        badgeKey: String,
        shortcuts: List<ShortcutInfo>,
        recordBaselineOnly: Boolean,
    ) {
        val currentIds = shortcuts.map { it.id }.toSet()
        val currentMaxTs = shortcuts.maxOfOrNull { it.lastChangedTimestamp } ?: 0L
        val prev = baselineByBadgeKey[badgeKey]

        if (recordBaselineOnly || prev == null) {
            baselineByBadgeKey[badgeKey] = PackageShortcutBaseline(
                shortcutIds = currentIds,
                maxTimestampMs = currentMaxTs,
            )
            return
        }

        val addedIds = currentIds - prev.shortcutIds
        val hasNewerChange = currentMaxTs > prev.maxTimestampMs || addedIds.isNotEmpty()

        if (hasNewerChange && shortcuts.isNotEmpty()) {
            val newestShortcut = shortcuts.maxByOrNull { it.lastChangedTimestamp }
            val newestLabel = newestShortcut?.let { s ->
                val short = s.shortLabel?.toString()?.trim().orEmpty()
                val long = s.longLabel?.toString()?.trim().orEmpty()
                short.ifEmpty { long }
            }.orEmpty()
            val signalTs = maxOf(currentMaxTs, System.currentTimeMillis())
            activeBadges[badgeKey] = signalTs
            if (newestLabel.isNotBlank()) {
                hintByBadgeKey[badgeKey] = newestLabel
            }
        } else if (activeBadges.containsKey(badgeKey)) {
            val wasRemoved = currentIds.isEmpty() || (prev.shortcutIds - currentIds).isNotEmpty()
            if (wasRemoved) {
                activeBadges.remove(badgeKey)
                hintByBadgeKey.remove(badgeKey)
            }
        }

        baselineByBadgeKey[badgeKey] = PackageShortcutBaseline(
            shortcutIds = currentIds,
            maxTimestampMs = maxOf(currentMaxTs, prev.maxTimestampMs),
        )
    }
}
