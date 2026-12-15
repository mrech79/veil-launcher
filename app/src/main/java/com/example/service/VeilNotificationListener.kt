package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.model.UnreadPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveNotificationEntry(
    val sbnKey: String,
    val packageName: String,
    val userSerial: Long,
    val badgeKey: String,
    val title: String,
    val text: String,
    val previewText: String,
    val timestampMs: Long,
)

data class NotificationListenerSnapshot(
    val isConnected: Boolean = false,
    val notifications: List<ActiveNotificationEntry> = emptyList(),
    val unreadCountsByPackage: Map<String, Int> = emptyMap(),
    val unreadCountsByBadgeKey: Map<String, Int> = emptyMap(),
    val unreadBadgeKeys: Set<String> = emptySet(),
    val latestPreviewByBadgeKey: Map<String, UnreadPreview> = emptyMap(),
    val activeNotificationPackages: Set<String> = emptySet(),
)

class VeilNotificationListener : NotificationListenerService() {

    companion object {
        private val SYSTEM_LOW_PRIORITY_PACKAGES = setOf(
            "android",
            "com.android.systemui",
        )

        private val lock = Any()
        @Volatile
        private var activeInstance: VeilNotificationListener? = null
        private val activeEntriesByKey = linkedMapOf<String, ActiveNotificationEntry>()
        private val activeRawPackagesByKey = linkedMapOf<String, String>()
        private val locallyDismissedKeys = mutableSetOf<String>()

        private val _snapshotFlow = MutableStateFlow(NotificationListenerSnapshot())
        val snapshotFlow: StateFlow<NotificationListenerSnapshot> = _snapshotFlow.asStateFlow()

        private val _listenerConnectionTick = MutableStateFlow(0)
        val listenerConnectionTick: StateFlow<Int> = _listenerConnectionTick.asStateFlow()

        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, VeilNotificationListener::class.java)

        fun hasNotificationAccess(context: Context): Boolean {
            val appContext = context.applicationContext
            val target = componentName(appContext)
            val targetFull = target.flattenToString()
            val targetShort = target.flattenToShortString()
            val enabled = runCatching {
                Settings.Secure.getString(
                    appContext.contentResolver,
                    "enabled_notification_listeners",
                )
            }.getOrNull().orEmpty()
            if (enabled.isBlank()) return false
            return enabled.split(':').any { token ->
                val trimmed = token.trim()
                if (trimmed.isEmpty()) return@any false
                if (trimmed == targetFull || trimmed == targetShort) return@any true
                ComponentName.unflattenFromString(trimmed) == target
            }
        }

        fun requestRebindIfNeeded(context: Context) {
            val appContext = context.applicationContext
            if (!hasNotificationAccess(appContext)) return
            if (activeInstance == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    requestRebind(componentName(appContext))
                }
            }
        }

        fun dismissForBadgeKey(badgeKey: String) {
            dismissBatch(setOf(badgeKey))
        }

        fun dismissBatch(badgeKeys: Set<String>) {
            if (badgeKeys.isEmpty()) return
            val keysToCancel: List<String>
            synchronized(lock) {
                keysToCancel = activeEntriesByKey.values
                    .filter { it.badgeKey in badgeKeys }
                    .map { it.sbnKey }
                locallyDismissedKeys.addAll(keysToCancel)
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
            if (keysToCancel.isNotEmpty()) {
                cancelOnService(keysToCancel)
            }
        }

        fun dismissAll() {
            val keysToCancel: List<String>
            synchronized(lock) {
                keysToCancel = activeEntriesByKey.keys.toList()
                locallyDismissedKeys.addAll(keysToCancel)
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
            if (keysToCancel.isNotEmpty()) {
                cancelOnService(keysToCancel)
            }
        }

        private fun cancelOnService(sbnKeys: List<String>) {
            val service = activeInstance ?: return
            runCatching {
                service.cancelNotifications(sbnKeys.toTypedArray())
            }.onFailure {
                sbnKeys.forEach { key ->
                    runCatching { service.cancelNotification(key) }
                }
            }
        }

        fun isNotificationEligible(
            context: Context,
            sbn: StatusBarNotification,
        ): Boolean {
            val notification = sbn.notification ?: return false
            val pkg = sbn.packageName?.takeIf { it.isNotBlank() } ?: return false
            if (pkg == context.packageName) return false

            val flags = notification.flags
            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
            if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return false
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
            if (sbn.isOngoing) return false

            val extras = notification.extras
            val template = extras?.getString(Notification.EXTRA_TEMPLATE)
            val isMediaStyle = template == Notification.MediaStyle::class.java.name ||
                template?.endsWith(".MediaStyle") == true ||
                extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true ||
                notification.category == Notification.CATEGORY_TRANSPORT
            if (isMediaStyle) return false

            @Suppress("DEPRECATION")
            val priority = notification.priority
            if (priority <= Notification.PRIORITY_MIN) return false
            if (pkg in SYSTEM_LOW_PRIORITY_PACKAGES && priority <= Notification.PRIORITY_LOW) {
                return false
            }
            if (pkg in SYSTEM_LOW_PRIORITY_PACKAGES && (
                    notification.category == Notification.CATEGORY_SYSTEM ||
                        notification.category == Notification.CATEGORY_SERVICE ||
                        notification.category == "status"
                    )
            ) {
                return false
            }

            return true
        }

        fun toEntry(
            context: Context,
            sbn: StatusBarNotification,
        ): ActiveNotificationEntry? {
            if (!isNotificationEligible(context, sbn)) return null
            val key = sbn.key?.takeIf { it.isNotBlank() } ?: return null
            val pkg = sbn.packageName?.takeIf { it.isNotBlank() } ?: return null
            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            val userSerial = runCatching {
                userManager?.getSerialNumberForUser(sbn.user)
            }.getOrNull()?.takeIf { it >= 0L } ?: 0L
            val badgeKey = "$pkg|$userSerial"

            val extras = sbn.notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)
                ?.toString()
                ?.trim()
                ?.take(80)
                .orEmpty()
            val body = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras?.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()
                ?.trim()
                ?.take(140)
                .orEmpty()
            val previewText = when {
                title.isNotEmpty() && body.isNotEmpty() && !body.equals(title, ignoreCase = true) ->
                    "$title: $body".take(140)
                body.isNotEmpty() -> body
                title.isNotEmpty() -> title
                else -> ""
            }
            val timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
            return ActiveNotificationEntry(
                sbnKey = key,
                packageName = pkg,
                userSerial = userSerial,
                badgeKey = badgeKey,
                title = title,
                text = body,
                previewText = previewText,
                timestampMs = timestamp,
            )
        }

        fun buildSnapshot(
            entries: List<ActiveNotificationEntry>,
            isConnected: Boolean,
            activeNotificationPackages: Set<String> = emptySet(),
        ): NotificationListenerSnapshot {
            val sorted = entries.sortedByDescending { it.timestampMs }
            val countsByPackage = linkedMapOf<String, Int>()
            val countsByBadgeKey = linkedMapOf<String, Int>()
            val previewsByBadgeKey = linkedMapOf<String, UnreadPreview>()

            sorted.forEach { entry ->
                countsByPackage[entry.packageName] = (countsByPackage[entry.packageName] ?: 0) + 1
                countsByBadgeKey[entry.badgeKey] = (countsByBadgeKey[entry.badgeKey] ?: 0) + 1
                if (entry.badgeKey !in previewsByBadgeKey) {
                    previewsByBadgeKey[entry.badgeKey] = UnreadPreview(
                        badgeKey = entry.badgeKey,
                        appLabel = "",
                        message = entry.previewText,
                        timestampMs = entry.timestampMs,
                    )
                }
            }

            return NotificationListenerSnapshot(
                isConnected = isConnected,
                notifications = sorted,
                unreadCountsByPackage = countsByPackage,
                unreadCountsByBadgeKey = countsByBadgeKey,
                unreadBadgeKeys = countsByBadgeKey.keys.toSet(),
                latestPreviewByBadgeKey = previewsByBadgeKey,
                activeNotificationPackages = activeNotificationPackages,
            )
        }

        private fun publishSnapshotLocked(isConnected: Boolean) {
            val visibleEntries = activeEntriesByKey.values.filter { it.sbnKey !in locallyDismissedKeys }
            _snapshotFlow.value = buildSnapshot(
                entries = visibleEntries,
                isConnected = isConnected,
                activeNotificationPackages = activeRawPackagesByKey.values.toSet(),
            )
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        syncFromActiveNotifications()
        _listenerConnectionTick.value += 1
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        synchronized(lock) {
            if (activeInstance === this) {
                activeInstance = null
            }
            activeEntriesByKey.clear()
            activeRawPackagesByKey.clear()
            locallyDismissedKeys.clear()
            publishSnapshotLocked(isConnected = false)
        }
        _listenerConnectionTick.value += 1
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            val key = sbn.key
            val pkg = sbn.packageName
            synchronized(lock) {
                if (!key.isNullOrBlank()) {
                    locallyDismissedKeys.remove(key)
                    if (!pkg.isNullOrBlank() && pkg != applicationContext.packageName) {
                        activeRawPackagesByKey[key] = pkg
                    }
                }
                val entry = toEntry(applicationContext, sbn)
                if (entry != null) {
                    activeEntriesByKey[entry.sbnKey] = entry
                } else if (!key.isNullOrBlank()) {
                    activeEntriesByKey.remove(key)
                }
            }
        }
        syncFromActiveNotifications(preserveIfUnavailable = true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn != null) {
            val key = sbn.key
            synchronized(lock) {
                if (!key.isNullOrBlank()) {
                    locallyDismissedKeys.remove(key)
                    activeEntriesByKey.remove(key)
                    activeRawPackagesByKey.remove(key)
                }
            }
        }
        syncFromActiveNotifications(preserveIfUnavailable = true)
    }

    private fun syncFromActiveNotifications(preserveIfUnavailable: Boolean = false) {
        val currentActive = runCatching { activeNotifications }.getOrNull()
        synchronized(lock) {
            if (currentActive != null) {
                activeEntriesByKey.clear()
                activeRawPackagesByKey.clear()
                val activeKeys = HashSet<String>(currentActive.size)
                currentActive.forEach { sbn ->
                    val sbnKey = sbn.key
                    val sbnPkg = sbn.packageName
                    if (!sbnKey.isNullOrBlank()) {
                        activeKeys.add(sbnKey)
                        if (!sbnPkg.isNullOrBlank() && sbnPkg != applicationContext.packageName) {
                            activeRawPackagesByKey[sbnKey] = sbnPkg
                        }
                    }
                    val entry = toEntry(applicationContext, sbn)
                    if (entry != null) {
                        activeEntriesByKey[entry.sbnKey] = entry
                    }
                }
                locallyDismissedKeys.retainAll(activeKeys)
            } else if (!preserveIfUnavailable) {
                activeEntriesByKey.clear()
                activeRawPackagesByKey.clear()
            }
            publishSnapshotLocked(isConnected = activeInstance != null)
        }
    }
}
