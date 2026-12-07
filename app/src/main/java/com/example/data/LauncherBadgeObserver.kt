package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class LauncherBadgeSnapshot(
    val isDefaultLauncher: Boolean = false,
    val hasShortcutHostPermission: Boolean = false,
    val activeBadgeTimestamps: Map<String, Long> = emptyMap(),
    val badgeHints: Map<String, String> = emptyMap(),
)

/**
 * Provides default-home launcher status checks.
 * System shortcut badge polling is intentionally disabled so Veil uses only
 * external BadgeUpdateReceiver (MacroDroid / Tasker) broadcasts for unread dots and previews.
 */
class LauncherBadgeObserver(
    private val context: Context,
) {
    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val packageManager = context.packageManager

    fun triggerRefresh() = Unit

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
        val hostPerm = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        trySend(
            LauncherBadgeSnapshot(
                isDefaultLauncher = hostPerm || isDefaultLauncher(),
                hasShortcutHostPermission = hostPerm,
                activeBadgeTimestamps = emptyMap(),
                badgeHints = emptyMap(),
            ),
        )
        awaitClose { }
    }
}
