package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

data class BadgeBroadcastEvent(
    val packageName: String,
    val cleared: Boolean,
    val timestampMs: Long,
)

/**
 * Play Creator Program-compliant BroadcastReceiver for external automation apps
 * (such as Tasker or MacroDroid) to push badge / preview updates and clear events
 * without Veil declaring BIND_NOTIFICATION_LISTENER_SERVICE.
 */
class BadgeUpdateReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_UPDATE_BADGE = "com.example.ACTION_UPDATE_BADGE"
        const val ACTION_UPDATE_BADGE_SHORT = "ACTION_UPDATE_BADGE"
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_PREVIEW_TEXT = "preview_text"
        const val EXTRA_CLEARED = "cleared"

        private val _events = MutableSharedFlow<BadgeBroadcastEvent>(extraBufferCapacity = 16)
        val events: SharedFlow<BadgeBroadcastEvent> = _events.asSharedFlow()
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != ACTION_UPDATE_BADGE && action != ACTION_UPDATE_BADGE_SHORT) return

        val rawPackage = (intent.getStringExtra(EXTRA_PACKAGE_NAME)
            ?: intent.getStringExtra("packageName"))
            ?.trim()
            .orEmpty()
        if (!isValidPackageName(rawPackage)) return

        val previewText = (intent.getStringExtra(EXTRA_PREVIEW_TEXT)
            ?: intent.getStringExtra("previewText"))
            ?.trim()
            ?.take(240)
            .orEmpty()

        val cleared = parseClearedExtra(intent)

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val badgeKeys = resolveBadgeKeysForPackage(appContext, rawPackage)
                val appLabel = resolveAppLabel(appContext, rawPackage)
                LauncherPreferencesRepository(appContext).setPackageUnreadFromBroadcast(
                    packageName = rawPackage,
                    badgeKeys = badgeKeys,
                    appLabel = appLabel,
                    previewText = previewText,
                    cleared = cleared,
                )
                _events.tryEmit(
                    BadgeBroadcastEvent(
                        packageName = rawPackage,
                        cleared = cleared,
                        timestampMs = System.currentTimeMillis(),
                    ),
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isValidPackageName(pkg: String): Boolean {
        if (pkg.isEmpty() || pkg.length > 256) return false
        return pkg.all { ch ->
            ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-'
        }
    }

    private fun parseClearedExtra(intent: Intent): Boolean {
        val extras = intent.extras ?: return false
        if (!extras.containsKey(EXTRA_CLEARED)) return false
        return when (val raw = extras.get(EXTRA_CLEARED)) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true) || raw == "1"
            is Number -> raw.toInt() != 0
            else -> false
        }
    }

    private fun resolveBadgeKeysForPackage(context: Context, packageName: String): List<String> {
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val profiles = runCatching { userManager?.userProfiles }.getOrNull()
            ?: listOf(Process.myUserHandle())

        val matched = buildList {
            for (profile in profiles) {
                val serial = runCatching { userManager?.getSerialNumberForUser(profile) }.getOrNull() ?: 0L
                val activities = runCatching { launcherApps?.getActivityList(packageName, profile) }.getOrNull()
                if (!activities.isNullOrEmpty()) {
                    add("$packageName|$serial")
                }
            }
        }.distinct()

        return if (matched.isNotEmpty()) {
            matched
        } else {
            val defaultSerial = runCatching {
                userManager?.getSerialNumberForUser(Process.myUserHandle())
            }.getOrNull() ?: 0L
            listOf("$packageName|$defaultSerial")
        }
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        val pm = context.packageManager
        return runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString().trim()
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: packageName
    }
}
