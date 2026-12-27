package com.example.service

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.app.RemoteInput
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothLeAudio
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Parcelable
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.LauncherPreferencesRepository
import com.example.model.BackTapAction
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapDefaults
import com.example.model.BackTapTolerance
import com.example.model.UnreadPreview
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ActiveNotificationEntry(
    val sbnKey: String,
    val packageName: String,
    val userSerial: Long,
    val badgeKey: String,
    val title: String,
    val text: String,
    val previewText: String,
    val timestampMs: Long,
    val conversationId: String? = null,
    val contentIntent: PendingIntent? = null,
    val groupKey: String? = null,
)

data class ReplyableMessagingNotification(
    val sbnKey: String,
    val packageName: String,
    val userSerial: Long,
    val senderName: String,
    val conversationTitle: String,
    val senderPhoneHints: Set<String>,
    val senderUriHints: Set<String>,
    val messageText: String,
    val messageCount: Int,
    val timestampMs: Long,
    val avatarBitmap: ImageBitmap?,
    val replyAction: Notification.Action,
    val markAsReadAction: Notification.Action?,
    val contentIntent: PendingIntent? = null,
    val conversationId: String? = null,
    val replyChannelName: String? = null,
)

data class NotificationListenerSnapshot(
    val isConnected: Boolean = false,
    val notifications: List<ActiveNotificationEntry> = emptyList(),
    val unreadCountsByPackage: Map<String, Int> = emptyMap(),
    val unreadCountsByBadgeKey: Map<String, Int> = emptyMap(),
    val unreadBadgeKeys: Set<String> = emptySet(),
    val latestPreviewByBadgeKey: Map<String, UnreadPreview> = emptyMap(),
    val activeNotificationPackages: Set<String> = emptySet(),
    val activeMediaNotificationPackages: Set<String> = emptySet(),
    val isBedtimeNotificationActive: Boolean = false,
)

class VeilNotificationListener : NotificationListenerService() {

    companion object {
        private val SYSTEM_LOW_PRIORITY_PACKAGES = setOf(
            "android",
            "com.android.systemui",
        )

        private val BEDTIME_NOTIFICATION_PACKAGES = setOf(
            "com.google.android.apps.wellbeing",
            "com.samsung.android.forest",
            "android",
            "com.android.systemui",
            "com.android.settings",
        )

        private val EXCLUDED_NON_MESSAGING_CATEGORIES = setOf(
            Notification.CATEGORY_ALARM,
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_ERROR,
            Notification.CATEGORY_EVENT,
            Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_SYSTEM,
            Notification.CATEGORY_TRANSPORT,
        )

        private val NON_MEDIA_SYSTEM_OR_NAV_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.google.android.apps.maps",
            "com.waze",
            "com.google.android.projection.gearhead",
            "com.android.phone",
            "com.android.server.telecom",
        )

        private const val SELF_REPLY_CANCEL_DELAY_MS = 400L

        private val lock = Any()
        @Volatile
        private var activeInstanceRef: WeakReference<VeilNotificationListener>? = null
        private var activeInstance: VeilNotificationListener?
            get() = activeInstanceRef?.get()
            set(value) {
                activeInstanceRef = if (value == null) null else WeakReference(value)
            }
        private val activeEntriesByKey = linkedMapOf<String, ActiveNotificationEntry>()
        private val activeReplyableByKey = linkedMapOf<String, ReplyableMessagingNotification>()
        private val activeRawPackagesByKey = linkedMapOf<String, String>()
        private val activeMediaPackagesByKey = linkedMapOf<String, String>()
        private val activeBedtimeNotificationKeys = linkedSetOf<String>()
        private val locallyDismissedKeys = mutableSetOf<String>()

        private val _snapshotFlow = MutableStateFlow(NotificationListenerSnapshot())
        val snapshotFlow: StateFlow<NotificationListenerSnapshot> = _snapshotFlow.asStateFlow()

        private val _replyableMessagesFlow = MutableStateFlow<List<ReplyableMessagingNotification>>(emptyList())
        val replyableMessagesFlow: StateFlow<List<ReplyableMessagingNotification>> = _replyableMessagesFlow.asStateFlow()

        private val _listenerConnectionTick = MutableStateFlow(0)
        val listenerConnectionTick: StateFlow<Int> = _listenerConnectionTick.asStateFlow()

        private val _backTapActionEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val backTapActionEvents: SharedFlow<String> = _backTapActionEvents.asSharedFlow()

        @Volatile
        private var isBackTapCalibrationActive: Boolean = false

        @Volatile
        private var isLauncherActivityForeground: Boolean = false

        fun setBackTapCalibrationActive(active: Boolean) {
            isBackTapCalibrationActive = active
            activeInstance?.postSyncBackTapDetectorState()
        }

        fun setLauncherActivityForeground(foreground: Boolean) {
            if (isLauncherActivityForeground == foreground) return
            isLauncherActivityForeground = foreground
            activeInstance?.postSyncBackTapDetectorState()
        }

        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, VeilNotificationListener::class.java)

        fun hasNotificationAccess(context: Context): Boolean {
            val appContext = context.applicationContext
            val target = componentName(appContext)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val grantedByManager = runCatching {
                    nm?.isNotificationListenerAccessGranted(target)
                }.getOrNull()
                if (grantedByManager == true) return true
            }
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

        fun isListenerBound(): Boolean = activeInstance != null

        fun requestRebindIfNeeded(context: Context) {
            ensureBoundAndSynced(context)
        }

        fun ensureBoundAndSynced(context: Context): Boolean {
            val appContext = context.applicationContext
            if (!hasNotificationAccess(appContext)) return false
            val instance = activeInstance
            if (instance != null) {
                instance.syncFromActiveNotifications(preserveIfUnavailable = true)
                instance.postEnsureBackTapMonitoringStarted()
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    requestRebind(componentName(appContext))
                }
            }
            return false
        }

        fun refreshActiveNotifications() {
            activeInstance?.syncFromActiveNotifications(preserveIfUnavailable = true)
        }

        /**
         * Clears specific notification keys from the Veil hub immediately.
         * Defaults to two-way clearing so alerts are also cancelled from Android's system shade.
         */
        fun dismissKeysInVeilHub(
            sbnKeys: Collection<String>,
            clearSystemShade: Boolean = true,
        ): List<String> {
            val normalizedKeys = sbnKeys
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            if (normalizedKeys.isEmpty()) return emptyList()
            synchronized(lock) {
                locallyDismissedKeys.addAll(normalizedKeys)
                if (clearSystemShade) {
                    normalizedKeys.forEach { key ->
                        activeEntriesByKey.remove(key)
                        activeReplyableByKey.remove(key)
                        activeRawPackagesByKey.remove(key)
                        activeMediaPackagesByKey.remove(key)
                    }
                }
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
            if (clearSystemShade) {
                cancelOnService(normalizedKeys)
            }
            return normalizedKeys
        }

        /**
         * Clears alerts belonging ONLY to [packageName] (and matching [groupKey] within that
         * package, or [fallbackSbnKey]) from the Veil hub without touching unrelated apps.
         * Defaults to two-way clearing so alerts are also cancelled from Android's system shade.
         */
        fun clearPackageAlertsInVeilHub(
            packageName: String,
            userSerial: Long? = null,
            groupKey: String? = null,
            fallbackSbnKey: String? = null,
            clearSystemShade: Boolean = true,
        ): List<String> {
            if (clearSystemShade) {
                return cancelAllNotificationsForPackage(
                    packageName = packageName,
                    userSerial = userSerial,
                    groupKey = groupKey,
                    fallbackSbnKey = fallbackSbnKey,
                )
            }
            val pkg = packageName.trim()
            val normalizedGroupKey = groupKey?.trim()?.takeIf { it.isNotEmpty() }
            val normalizedFallbackKey = fallbackSbnKey?.trim()?.takeIf { it.isNotEmpty() }
            if (pkg.isEmpty() && normalizedGroupKey == null && normalizedFallbackKey == null) {
                return emptyList()
            }
            val keysToDismiss = linkedSetOf<String>()
            if (normalizedFallbackKey != null) {
                keysToDismiss.add(normalizedFallbackKey)
            }
            synchronized(lock) {
                activeEntriesByKey.values.forEach { entry ->
                    val pkgMatch = pkg.isNotEmpty() &&
                        entry.packageName == pkg &&
                        (userSerial == null || entry.userSerial == userSerial)
                    val groupMatch = normalizedGroupKey != null &&
                        entry.groupKey == normalizedGroupKey &&
                        (pkg.isEmpty() || entry.packageName == pkg)
                    if (pkgMatch || groupMatch || entry.sbnKey == normalizedFallbackKey) {
                        keysToDismiss.add(entry.sbnKey)
                    }
                }
                activeReplyableByKey.values.forEach { entry ->
                    val pkgMatch = pkg.isNotEmpty() &&
                        entry.packageName == pkg &&
                        (userSerial == null || entry.userSerial == userSerial)
                    if (pkgMatch || entry.sbnKey == normalizedFallbackKey) {
                        keysToDismiss.add(entry.sbnKey)
                    }
                }
                if (keysToDismiss.isNotEmpty()) {
                    locallyDismissedKeys.addAll(keysToDismiss)
                    publishSnapshotLocked(isConnected = activeInstance != null)
                }
            }
            return keysToDismiss.toList()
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
                keysToCancel = (activeEntriesByKey.keys + activeReplyableByKey.keys).distinct()
                locallyDismissedKeys.addAll(keysToCancel)
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
            if (keysToCancel.isNotEmpty()) {
                cancelOnService(keysToCancel)
            }
        }

        /**
         * Cancels all clearable notifications for [packageName] (and matching [groupKey] / group
         * summaries when present) on the Android notification shade and immediately removes them
         * from the listener snapshot so launcher indicators clear without delay.
         */
        fun cancelAllNotificationsForPackage(
            packageName: String,
            userSerial: Long? = null,
            groupKey: String? = null,
            fallbackSbnKey: String? = null,
        ): List<String> {
            val pkg = packageName.trim()
            val normalizedGroupKey = groupKey?.trim()?.takeIf { it.isNotEmpty() }
            val normalizedFallbackKey = fallbackSbnKey?.trim()?.takeIf { it.isNotEmpty() }
            if (pkg.isEmpty() && normalizedGroupKey == null && normalizedFallbackKey == null) {
                return emptyList()
            }

            val service = activeInstance
            val activeSbns = if (service != null) {
                runCatching { service.activeNotifications }.getOrNull()
            } else {
                null
            }

            val keysToCancel = linkedSetOf<String>()
            val matchedGroupKeys = linkedSetOf<String>()
            if (normalizedGroupKey != null) {
                matchedGroupKeys.add(normalizedGroupKey)
            }
            if (normalizedFallbackKey != null) {
                keysToCancel.add(normalizedFallbackKey)
            }

            synchronized(lock) {
                activeEntriesByKey.values.forEach { entry ->
                    val pkgMatch = pkg.isNotEmpty() &&
                        entry.packageName == pkg &&
                        (userSerial == null || entry.userSerial == userSerial)
                    val groupMatch = normalizedGroupKey != null &&
                        entry.groupKey == normalizedGroupKey &&
                        (pkg.isEmpty() || entry.packageName == pkg)
                    if (pkgMatch || groupMatch || entry.sbnKey == normalizedFallbackKey) {
                        keysToCancel.add(entry.sbnKey)
                        entry.groupKey?.takeIf { it.isNotBlank() }?.let { matchedGroupKeys.add(it) }
                    }
                }
                activeReplyableByKey.values.forEach { entry ->
                    val pkgMatch = pkg.isNotEmpty() &&
                        entry.packageName == pkg &&
                        (userSerial == null || entry.userSerial == userSerial)
                    if (pkgMatch || entry.sbnKey == normalizedFallbackKey) {
                        keysToCancel.add(entry.sbnKey)
                    }
                }
                if (activeSbns != null) {
                    activeSbns.forEach { sbn ->
                        val sbnKey = sbn.key?.takeIf { it.isNotBlank() } ?: return@forEach
                        val sbnPkg = sbn.packageName?.trim().orEmpty()
                        val sbnGroup = sbn.groupKey?.trim().orEmpty()
                        val matchesPackage = pkg.isNotEmpty() && sbnPkg == pkg
                        val matchesGroup = sbnGroup.isNotEmpty() &&
                            sbnGroup in matchedGroupKeys &&
                            (pkg.isEmpty() || sbnPkg == pkg)
                        if (!matchesPackage && !matchesGroup && sbnKey != normalizedFallbackKey) {
                            return@forEach
                        }
                        if (!isClearableForPackageDismiss(sbn)) {
                            return@forEach
                        }
                        keysToCancel.add(sbnKey)
                    }
                }
                if (keysToCancel.isNotEmpty()) {
                    locallyDismissedKeys.addAll(keysToCancel)
                    keysToCancel.forEach { key ->
                        activeEntriesByKey.remove(key)
                        activeReplyableByKey.remove(key)
                        activeRawPackagesByKey.remove(key)
                        activeMediaPackagesByKey.remove(key)
                    }
                    publishSnapshotLocked(isConnected = activeInstance != null)
                }
            }

            val canceledList = keysToCancel.toList()
            if (canceledList.isNotEmpty()) {
                cancelOnService(canceledList)
            }
            return canceledList
        }

        fun cancelGroup(
            packageName: String,
            groupKey: String?,
            fallbackSbnKey: String? = null,
        ): List<String> = cancelAllNotificationsForPackage(
            packageName = packageName,
            groupKey = groupKey,
            fallbackSbnKey = fallbackSbnKey,
        )

        fun isMediaStyleNotification(notification: Notification?): Boolean {
            if (notification == null) return false
            val extras = notification.extras
            val template = extras?.getString(Notification.EXTRA_TEMPLATE)
            return template == Notification.MediaStyle::class.java.name ||
                template?.endsWith(".MediaStyle") == true ||
                extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true ||
                notification.category == Notification.CATEGORY_TRANSPORT
        }

        private fun isTrackableMediaNotification(
            context: Context,
            sbn: StatusBarNotification,
        ): Boolean {
            val pkg = sbn.packageName?.takeIf { it.isNotBlank() } ?: return false
            if (pkg == context.packageName || pkg in NON_MEDIA_SYSTEM_OR_NAV_PACKAGES) return false
            val notification = sbn.notification ?: return false
            if (notification.category == "navigation") return false
            return isMediaStyleNotification(notification)
        }

        private fun isClearableForPackageDismiss(sbn: StatusBarNotification): Boolean {
            val notification = sbn.notification ?: return true
            val flags = notification.flags
            if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
            if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return false
            if (sbn.isOngoing) return false
            return !isMediaStyleNotification(notification)
        }

        fun hasValidDirectReply(
            primarySbnKey: String,
            fallbackSbnKeys: List<String> = emptyList(),
        ): Boolean {
            if (primarySbnKey.isBlank() && fallbackSbnKeys.isEmpty()) return false
            return synchronized(lock) {
                resolveReplyableEntryLocked(primarySbnKey, fallbackSbnKeys) != null
            }
        }

        private fun resolveReplyableEntryLocked(
            primarySbnKey: String,
            fallbackSbnKeys: List<String>,
        ): ReplyableMessagingNotification? {
            val candidateKeys = buildList {
                if (primarySbnKey.isNotBlank()) add(primarySbnKey)
                fallbackSbnKeys.forEach { key ->
                    if (key.isNotBlank() && key != primarySbnKey) add(key)
                }
            }
            return candidateKeys.firstNotNullOfOrNull { key ->
                activeReplyableByKey[key]?.takeIf { entry ->
                    val action = entry.replyAction
                    val remoteInputs = action.remoteInputs
                    action.actionIntent != null &&
                        !remoteInputs.isNullOrEmpty() &&
                        remoteInputs.any { input -> !input.resultKey.isNullOrBlank() }
                }
            }
        }

        fun sendDirectReply(
            context: Context,
            primarySbnKey: String,
            sbnKeysToClear: List<String>,
            replyText: String,
        ): Boolean {
            val trimmed = replyText.trim()
            if (trimmed.isEmpty()) return false

            val entry = synchronized(lock) {
                resolveReplyableEntryLocked(primarySbnKey, sbnKeysToClear)
            } ?: return false

            val replyAction = entry.replyAction
            val remoteInputs = replyAction.remoteInputs
                ?.filter { !it.resultKey.isNullOrBlank() }
                ?.toTypedArray()
                ?.takeIf { it.isNotEmpty() }
                ?: return false
            val actionIntent = replyAction.actionIntent ?: return false

            val resultIntent = Intent()
            val resultsBundle = Bundle()
            remoteInputs.forEach { remoteInput ->
                resultsBundle.putCharSequence(remoteInput.resultKey, trimmed)
            }
            RemoteInput.addResultsToIntent(remoteInputs, resultIntent, resultsBundle)

            val sent = runCatching {
                actionIntent.send(context.applicationContext, 0, resultIntent)
                true
            }.getOrDefault(false)

            if (sent) {
                val keys = (sbnKeysToClear + primarySbnKey + entry.sbnKey)
                    .filter { it.isNotBlank() }
                    .distinct()
                synchronized(lock) {
                    locallyDismissedKeys.addAll(keys)
                    publishSnapshotLocked(isConnected = activeInstance != null)
                }
                cancelOnService(keys)
            }
            return sent
        }

        fun sendDirectAttachmentReply(
            context: Context,
            primarySbnKey: String,
            sbnKeysToClear: List<String>,
            attachmentUri: Uri,
            mimeType: String,
            replyText: String = "",
        ): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val entry = synchronized(lock) {
                activeReplyableByKey[primarySbnKey]
            } ?: return false

            val replyAction = entry.replyAction
            val remoteInputs = replyAction.remoteInputs ?: return false
            val actionIntent = replyAction.actionIntent ?: return false

            val dataRemoteInput = remoteInputs.firstOrNull { input ->
                val allowed = input.allowedDataTypes
                !allowed.isNullOrEmpty() && allowed.any { pattern -> mimeTypeMatches(pattern, mimeType) }
            } ?: return false

            val resultIntent = Intent()
            val trimmed = replyText.trim()
            if (trimmed.isNotEmpty()) {
                val textInputs = remoteInputs.filter { it.allowFreeFormInput }
                if (textInputs.isNotEmpty()) {
                    val resultsBundle = Bundle()
                    textInputs.forEach { input ->
                        resultsBundle.putCharSequence(input.resultKey, trimmed)
                    }
                    RemoteInput.addResultsToIntent(textInputs.toTypedArray(), resultIntent, resultsBundle)
                }
            }

            RemoteInput.addDataResultToIntent(
                dataRemoteInput,
                resultIntent,
                mapOf(mimeType to attachmentUri),
            )
            runCatching {
                context.applicationContext.grantUriPermission(
                    entry.packageName,
                    attachmentUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }

            val sent = runCatching {
                actionIntent.send(context.applicationContext, 0, resultIntent)
                true
            }.getOrDefault(false)

            if (sent) {
                val keys = (sbnKeysToClear + primarySbnKey).distinct()
                synchronized(lock) {
                    locallyDismissedKeys.addAll(keys)
                    publishSnapshotLocked(isConnected = activeInstance != null)
                }
                cancelOnService(keys)
            }
            return sent
        }

        private fun mimeTypeMatches(pattern: String, mimeType: String): Boolean {
            val p = pattern.trim().lowercase()
            val m = mimeType.trim().lowercase()
            if (p.isEmpty() || m.isEmpty()) return false
            if (p == "*/*" || p == m) return true
            if (p.endsWith("/*")) {
                val prefix = p.removeSuffix("*")
                return m.startsWith(prefix)
            }
            return false
        }

        fun markAsReadAndDismiss(
            context: Context,
            sbnKeys: List<String>,
        ) {
            if (sbnKeys.isEmpty()) return
            val actions = synchronized(lock) {
                sbnKeys.mapNotNull { key ->
                    activeReplyableByKey[key]?.markAsReadAction?.actionIntent
                }.distinct()
            }
            actions.forEach { pendingIntent: PendingIntent ->
                runCatching {
                    pendingIntent.send(context.applicationContext, 0, null)
                }
            }
            synchronized(lock) {
                locallyDismissedKeys.addAll(sbnKeys)
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
            cancelOnService(sbnKeys)
        }

        fun dismissMessagingWithoutRead(sbnKeys: List<String>) {
            if (sbnKeys.isEmpty()) return
            synchronized(lock) {
                locallyDismissedKeys.addAll(sbnKeys)
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
            cancelOnService(sbnKeys)
        }

        fun dismissMediaNotificationsForPackage(packageName: String) {
            val pkg = packageName.trim()
            if (pkg.isEmpty()) return
            val service = activeInstance ?: return
            val active = runCatching { service.activeNotifications }.getOrNull() ?: return
            val mediaKeys = active.mapNotNull { sbn ->
                if (sbn.packageName != pkg) return@mapNotNull null
                if (isMediaStyleNotification(sbn.notification)) {
                    sbn.key?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
            if (mediaKeys.isNotEmpty()) {
                cancelOnService(mediaKeys)
            }
        }

        fun openConversationThread(
            context: Context,
            primarySbnKey: String,
            fallbackPackageName: String,
        ): Boolean {
            val pendingIntent = synchronized(lock) {
                activeReplyableByKey[primarySbnKey]?.contentIntent
            }
            val appContext = context.applicationContext
            if (pendingIntent != null) {
                val launched = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val options = ActivityOptions.makeBasic()
                            .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                            )
                        pendingIntent.send(appContext, 0, null, null, null, null, options.toBundle())
                    } else {
                        pendingIntent.send()
                    }
                    true
                }.getOrDefault(false)
                if (launched) return true
            }
            val launchIntent = fallbackPackageName.takeIf { it.isNotBlank() }?.let { pkg ->
                appContext.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } ?: return false
            return runCatching {
                appContext.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }

        fun openNotificationPendingIntent(
            context: Context,
            sbnKey: String,
            fallbackPackageName: String,
            fallbackContentIntent: PendingIntent? = null,
        ): Boolean {
            val pendingIntent = synchronized(lock) {
                activeEntriesByKey[sbnKey]?.contentIntent
                    ?: activeReplyableByKey[sbnKey]?.contentIntent
            } ?: fallbackContentIntent
            val appContext = context.applicationContext
            if (pendingIntent != null) {
                val launched = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val options = ActivityOptions.makeBasic()
                            .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                            )
                        pendingIntent.send(appContext, 0, null, null, null, null, options.toBundle())
                    } else {
                        pendingIntent.send()
                    }
                    true
                }.getOrDefault(false)
                if (launched) return true
            }
            val launchIntent = fallbackPackageName.takeIf { it.isNotBlank() }?.let { pkg ->
                appContext.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } ?: return false
            return runCatching {
                appContext.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }

        internal fun seedEntriesForTesting(entries: List<ActiveNotificationEntry>, isConnected: Boolean = true) {
            synchronized(lock) {
                activeEntriesByKey.clear()
                locallyDismissedKeys.clear()
                entries.forEach { entry ->
                    activeEntriesByKey[entry.sbnKey] = entry
                }
                publishSnapshotLocked(isConnected = isConnected)
            }
        }

        @Volatile
        internal var cancelOnServiceHookForTesting: ((List<String>) -> Unit)? = null

        private fun cancelOnService(sbnKeys: List<String>) {
            cancelOnServiceHookForTesting?.invoke(sbnKeys)
            val service = activeInstance ?: return
            sbnKeys.forEach { key ->
                if (key.isNotBlank()) {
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

            if (isMediaStyleNotification(notification)) return false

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

        fun isSelfReplyAsLatestMessage(notification: Notification?): Boolean {
            if (notification == null) return false
            val extras = notification.extras

            val remoteInputHistory = extras?.getCharSequenceArray(Notification.EXTRA_REMOTE_INPUT_HISTORY)
            if (!remoteInputHistory.isNullOrEmpty() && remoteInputHistory.any { !it.isNullOrBlank() }) {
                return true
            }

            val messagingStyle = runCatching {
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
            }.getOrNull() ?: return false

            val lastMessage = messagingStyle.messages.lastOrNull() ?: return false
            val lastPerson = lastMessage.person ?: return true

            val selfUser = messagingStyle.user
            val selfDisplayName = extras
                ?.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            return isSamePersonAsSelf(
                candidate = lastPerson,
                selfUser = selfUser,
                selfDisplayName = selfDisplayName,
            )
        }

        private fun isSamePersonAsSelf(
            candidate: androidx.core.app.Person,
            selfUser: androidx.core.app.Person?,
            selfDisplayName: String?,
        ): Boolean {
            if (selfUser != null) {
                if (candidate == selfUser) return true

                val candidateKey = candidate.key?.trim()?.takeIf { it.isNotEmpty() }
                val selfKey = selfUser.key?.trim()?.takeIf { it.isNotEmpty() }
                if (candidateKey != null && selfKey != null && candidateKey == selfKey) {
                    return true
                }

                val candidateUri = candidate.uri?.trim()?.takeIf { it.isNotEmpty() }
                val selfUri = selfUser.uri?.trim()?.takeIf { it.isNotEmpty() }
                if (candidateUri != null && selfUri != null && candidateUri.equals(selfUri, ignoreCase = true)) {
                    return true
                }

                val candidateName = candidate.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                val selfUserName = selfUser.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                if (candidateName != null && selfUserName != null && candidateName.equals(selfUserName, ignoreCase = true)) {
                    return true
                }
            }

            val candidateName = candidate.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            if (candidateName != null && selfDisplayName != null && candidateName.equals(selfDisplayName, ignoreCase = true)) {
                return true
            }

            return false
        }

        fun isActiveBedtimeModeNotification(
            context: Context,
            sbn: StatusBarNotification,
        ): Boolean {
            val notification = sbn.notification ?: return false
            val pkg = sbn.packageName?.takeIf { it.isNotBlank() } ?: return false
            if (pkg == context.packageName) return false

            val isKnownBedtimePackage = pkg in BEDTIME_NOTIFICATION_PACKAGES ||
                pkg.contains("wellbeing", ignoreCase = true) ||
                pkg.contains("bedtime", ignoreCase = true)
            if (!isKnownBedtimePackage) return false

            val extras = notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
            val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
            val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notification.channelId.orEmpty()
            } else {
                ""
            }
            val tag = sbn.tag.orEmpty()
            val actionTitles = notification.actions?.mapNotNull { it.title?.toString()?.trim() }.orEmpty()

            val hasBedtimeKeyword = listOf(title, text, bigText, subText, channelId, tag).any { value ->
                value.contains("bedtime", ignoreCase = true) ||
                    value.contains("wind down", ignoreCase = true) ||
                    value.contains("wind_down", ignoreCase = true)
            }
            if (!hasBedtimeKeyword) return false

            val combinedText = "$title $text $bigText $subText".lowercase()
            val combinedActions = actionTitles.joinToString(" ").lowercase()

            val isPausedOrScheduled = combinedText.contains("paused") ||
                combinedText.contains("starts at") ||
                combinedText.contains("starts in") ||
                combinedText.contains("upcoming") ||
                combinedText.contains("scheduled for") ||
                combinedText.contains("reminder")
            if (isPausedOrScheduled && !combinedText.contains("is on")) {
                return false
            }
            if ((combinedActions.contains("resume") || combinedActions.contains("turn on")) &&
                !combinedActions.contains("turn off") &&
                !combinedText.contains("is on")
            ) {
                return false
            }

            val isOngoing = sbn.isOngoing ||
                (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notification.flags and Notification.FLAG_NO_CLEAR) != 0
            val hasActiveSignal = combinedText.contains("is on") ||
                combinedText.contains("on until") ||
                combinedText.contains("active") ||
                combinedText.contains("until ") ||
                combinedActions.contains("turn off") ||
                combinedActions.contains("pause") ||
                combinedActions.contains("end")
            return isOngoing || hasActiveSignal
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
            val shortcutId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                sbn.notification.shortcutId?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val conversationTitle = extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            return ActiveNotificationEntry(
                sbnKey = key,
                packageName = pkg,
                userSerial = userSerial,
                badgeKey = badgeKey,
                title = title,
                text = body,
                previewText = previewText,
                timestampMs = timestamp,
                conversationId = shortcutId ?: conversationTitle,
                contentIntent = sbn.notification.contentIntent,
                groupKey = sbn.groupKey?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        fun toReplyableMessagingEntry(
            context: Context,
            sbn: StatusBarNotification,
        ): ReplyableMessagingNotification? {
            if (!isNotificationEligible(context, sbn)) return null
            val notification = sbn.notification ?: return null
            val key = sbn.key?.takeIf { it.isNotBlank() } ?: return null
            val pkg = sbn.packageName?.takeIf { it.isNotBlank() } ?: return null

            if (notification.category in EXCLUDED_NON_MESSAGING_CATEGORIES) {
                return null
            }

            val actions = notification.actions ?: return null
            val replyAction = actions.firstOrNull { action ->
                action.actionIntent != null && !action.remoteInputs.isNullOrEmpty()
            } ?: return null

            val markAsReadAction = actions.firstOrNull { action ->
                action.actionIntent != null && (
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        action.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ) ||
                        action.title?.toString()?.contains("read", ignoreCase = true) == true
                    )
            }

            val extras = notification.extras ?: Bundle.EMPTY
            val template = extras.getString(Notification.EXTRA_TEMPLATE)
            val hasMessagingSignals = notification.category == Notification.CATEGORY_MESSAGE ||
                template == Notification.MessagingStyle::class.java.name ||
                template?.endsWith(".MessagingStyle") == true ||
                extras.containsKey(Notification.EXTRA_MESSAGES) ||
                replyAction.title?.toString()?.contains("reply", ignoreCase = true) == true
            if (!hasMessagingSignals) return null

            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            val userSerial = runCatching {
                userManager?.getSerialNumberForUser(sbn.user)
            }.getOrNull()?.takeIf { it >= 0L } ?: 0L

            val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                ?.toString()
                ?.trim()
                .orEmpty()
            val extraTitle = extras.getCharSequence(Notification.EXTRA_TITLE)
                ?.toString()
                ?.trim()
                .orEmpty()
            val selfName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                extras.getParcelable<Person>(Notification.EXTRA_MESSAGING_PERSON)?.name?.toString()?.trim()
                    ?: extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()?.trim()
            } else {
                extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()?.trim()
            }

            val phoneHints = linkedSetOf<String>()
            val uriHints = linkedSetOf<String>()

            // Parse EXTRA_PEOPLE_LIST (API 28+) and EXTRA_PEOPLE (legacy)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val peopleList = extras.getParcelableArrayList<Person>(Notification.EXTRA_PEOPLE_LIST)
                peopleList?.forEach { person ->
                    val uri = person.uri?.trim().orEmpty()
                    if (uri.isNotEmpty()) {
                        uriHints.add(uri)
                        if (uri.startsWith("tel:", ignoreCase = true) || uri.count { it.isDigit() } >= 6) {
                            phoneHints.add(uri)
                        }
                    }
                    person.key?.trim()?.takeIf { it.isNotEmpty() }?.let { uriHints.add(it) }
                }
            }
            @Suppress("DEPRECATION")
            val legacyPeople = extras.getStringArrayList(Notification.EXTRA_PEOPLE)
            legacyPeople?.forEach { token ->
                val trimmed = token.trim()
                if (trimmed.isNotEmpty()) {
                    uriHints.add(trimmed)
                    if (trimmed.startsWith("tel:", ignoreCase = true) || trimmed.count { it.isDigit() } >= 6) {
                        phoneHints.add(trimmed)
                    }
                }
            }

            var messageText = ""
            var senderNameFromMsg = ""
            var messageCount = 1
            var latestTimestampMs = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
            var personIconBitmap: ImageBitmap? = null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                @Suppress("DEPRECATION")
                val rawMessages: Array<Parcelable>? = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                if (!rawMessages.isNullOrEmpty()) {
                    val parsedBundles = rawMessages.mapNotNull { it as? Bundle }
                    val incomingBundles = parsedBundles.filter { msgBundle ->
                        val sender = extractMessageSenderName(msgBundle)
                        selfName.isNullOrBlank() || !sender.equals(selfName, ignoreCase = true)
                    }.ifEmpty { parsedBundles }

                    messageCount = incomingBundles.size.coerceAtLeast(1)
                    val latest = incomingBundles.lastOrNull()
                    if (latest != null) {
                        messageText = latest.getCharSequence("text")?.toString()?.trim().orEmpty()
                        val msgTime = latest.getLong("time", 0L)
                        if (msgTime > 0L) {
                            latestTimestampMs = msgTime
                        }
                        senderNameFromMsg = extractMessageSenderName(latest)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            @Suppress("DEPRECATION")
                            val senderPerson = latest.getParcelable<Person>("sender_person")
                            if (senderPerson != null) {
                                senderPerson.uri?.trim()?.takeIf { it.isNotEmpty() }?.let { uri ->
                                    uriHints.add(uri)
                                    if (uri.startsWith("tel:", ignoreCase = true) || uri.count { it.isDigit() } >= 6) {
                                        phoneHints.add(uri)
                                    }
                                }
                                senderPerson.key?.trim()?.takeIf { it.isNotEmpty() }?.let { uriHints.add(it) }
                                personIconBitmap = decodeNotificationIcon(context, senderPerson.icon)
                            }
                        }
                    }
                }
            }

            if (messageText.isEmpty()) {
                messageText = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT))
                    ?.toString()
                    ?.trim()
                    .orEmpty()
            }
            if (messageText.isEmpty()) return null

            val resolvedSenderName = senderNameFromMsg.ifBlank {
                extraTitle.ifBlank { conversationTitle }
            }
            if (resolvedSenderName.isBlank() && phoneHints.isEmpty() && uriHints.isEmpty()) {
                return null
            }

            val avatarBitmap = personIconBitmap
                ?: decodeNotificationIcon(context, notification.getLargeIcon())

            val shortcutId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notification.shortcutId?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notification.channelId?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val replyChannelName = resolveNotificationReplyChannelName(
                context = context,
                packageName = pkg,
                replyAction = replyAction,
                extras = extras,
                channelId = channelId,
            )
            return ReplyableMessagingNotification(
                sbnKey = key,
                packageName = pkg,
                userSerial = userSerial,
                senderName = resolvedSenderName,
                conversationTitle = conversationTitle.ifBlank { extraTitle },
                senderPhoneHints = phoneHints,
                senderUriHints = uriHints,
                messageText = messageText,
                messageCount = messageCount,
                timestampMs = latestTimestampMs,
                avatarBitmap = avatarBitmap,
                replyAction = replyAction,
                markAsReadAction = markAsReadAction,
                contentIntent = notification.contentIntent,
                conversationId = shortcutId ?: conversationTitle.ifBlank { null },
                replyChannelName = replyChannelName,
            )
        }

        private val RCS_TOKEN_REGEX = Regex("""(^|[^A-Za-z0-9])rcs([^A-Za-z0-9]|$)""", RegexOption.IGNORE_CASE)
        private val SMS_TOKEN_REGEX = Regex("""(^|[^A-Za-z0-9])sms([^A-Za-z0-9]|$)""", RegexOption.IGNORE_CASE)
        private val MMS_TOKEN_REGEX = Regex("""(^|[^A-Za-z0-9])mms([^A-Za-z0-9]|$)""", RegexOption.IGNORE_CASE)

        internal fun resolveNotificationReplyChannelName(
            context: Context,
            packageName: String,
            replyAction: Notification.Action,
            extras: Bundle,
            channelId: String? = null,
        ): String? {
            val candidates = buildList {
                replyAction.remoteInputs?.forEach { input ->
                    input.label?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                }
                extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
                    ?.toString()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(::add)
                extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)
                    ?.toString()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(::add)
                replyAction.title?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                channelId?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
            for (candidate in candidates) {
                when {
                    RCS_TOKEN_REGEX.containsMatchIn(candidate) -> return "RCS"
                    SMS_TOKEN_REGEX.containsMatchIn(candidate) ||
                        candidate.contains("text message", ignoreCase = true) -> return "SMS"
                    MMS_TOKEN_REGEX.containsMatchIn(candidate) -> return "MMS"
                }
            }
            return resolveAppDisplayName(context, packageName)
        }

        internal fun resolveAppDisplayName(context: Context, packageName: String): String? {
            val cleanPackage = packageName.trim()
            if (cleanPackage.isEmpty()) return null
            return runCatching {
                val appInfo = context.packageManager.getApplicationInfo(cleanPackage, 0)
                context.packageManager.getApplicationLabel(appInfo)
                    .toString()
                    .trim()
                    .takeIf { it.isNotEmpty() }
            }.getOrNull()
        }

        internal fun resolveDefaultMessagingChannelName(context: Context): String? {
            val defaultSmsPackage = runCatching {
                Telephony.Sms.getDefaultSmsPackage(context)
            }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

            val smsIntentPackage = runCatching {
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
                context.packageManager
                    .resolveActivity(smsIntent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo
                    ?.packageName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it != "android" }
            }.getOrNull()

            if (defaultSmsPackage != null || smsIntentPackage != null) {
                return "SMS"
            }

            val hasTelephony = runCatching {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
            }.getOrDefault(false)
            return if (hasTelephony) "SMS" else null
        }

        private fun extractMessageSenderName(bundle: Bundle): String {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val person = bundle.getParcelable<Person>("sender_person")
                val personName = person?.name?.toString()?.trim()
                if (!personName.isNullOrBlank()) return personName
            }
            return bundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
        }

        private fun decodeNotificationIcon(context: Context, icon: Icon?): ImageBitmap? {
            if (icon == null) return null
            return runCatching {
                val drawable = icon.loadDrawable(context) ?: return@runCatching null
                val rawBmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap
                } else {
                    val w = drawable.intrinsicWidth.coerceIn(48, 96)
                    val h = drawable.intrinsicHeight.coerceIn(48, 96)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(canvas)
                    bmp
                }
                val scaled = if (rawBmp.width > 96 || rawBmp.height > 96) {
                    Bitmap.createScaledBitmap(rawBmp, 96, 96, true)
                } else {
                    rawBmp
                }
                scaled.asImageBitmap()
            }.getOrNull()
        }

        fun buildSnapshot(
            entries: List<ActiveNotificationEntry>,
            isConnected: Boolean,
            activeNotificationPackages: Set<String> = emptySet(),
            activeMediaNotificationPackages: Set<String> = emptySet(),
            isBedtimeNotificationActive: Boolean = false,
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
                activeMediaNotificationPackages = activeMediaNotificationPackages,
                isBedtimeNotificationActive = isBedtimeNotificationActive,
            )
        }

        private fun publishSnapshotLocked(isConnected: Boolean) {
            val visibleEntries = activeEntriesByKey.values.filter { it.sbnKey !in locallyDismissedKeys }
            _snapshotFlow.value = buildSnapshot(
                entries = visibleEntries,
                isConnected = isConnected,
                activeNotificationPackages = activeRawPackagesByKey.values.toSet(),
                activeMediaNotificationPackages = activeMediaPackagesByKey.values.toSet(),
                isBedtimeNotificationActive = activeBedtimeNotificationKeys.isNotEmpty(),
            )
            _replyableMessagesFlow.value = activeReplyableByKey.values
                .filter { it.sbnKey !in locallyDismissedKeys }
                .sortedByDescending { it.timestampMs }
        }
    }

    private data class BackTapSettingsSnapshot(
        val enabled: Boolean = BackTapDefaults.DEFAULT_ENABLED,
        val tolerance: BackTapTolerance = BackTapTolerance.BALANCED,
        val doubleProfile: BackTapCalibrationProfile? = null,
        val tripleProfile: BackTapCalibrationProfile? = null,
        val doubleAction: String = BackTapDefaults.DEFAULT_DOUBLE_ACTION,
        val doubleAppPackage: String? = null,
        val tripleAction: String = BackTapDefaults.DEFAULT_TRIPLE_ACTION,
        val tripleAppPackage: String? = null,
        val hapticEnabled: Boolean = BackTapDefaults.DEFAULT_HAPTIC_ENABLED,
    )

    private var backTapScope: CoroutineScope? = null
    private var backTapPrefsJob: Job? = null
    private var backTapDetector: BackTapDetector? = null
    private var touchObserverWindowManager: WindowManager? = null
    private var touchObserverView: View? = null
    private var isScreenReceiverRegistered: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingSelfReplyCancels = mutableMapOf<String, Runnable>()
    private var cameraManager: CameraManager? = null
    @Volatile
    private var torchCameraId: String? = null
    @Volatile
    private var isTorchEnabled: Boolean = false
    private var isTorchCallbackRegistered: Boolean = false
    @Volatile
    private var isScreenInteractive: Boolean = true
    @Volatile
    private var backTapSettings: BackTapSettingsSnapshot = BackTapSettingsSnapshot()
    private var lastDoubleTapTelemetry: BackTapEvalTelemetry? = null
    private var lastTripleTapTelemetry: BackTapEvalTelemetry? = null

    private var mediaZenScope: CoroutineScope? = null
    private var mediaZenPrefsJob: Job? = null
    private var mediaZenManager: MediaZenModeManager? = null
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeSessionsChangedListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val registeredMediaControllers = linkedMapOf<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var audioManager: AudioManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var isAudioDeviceCallbackRegistered: Boolean = false
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothA2dpProxy: BluetoothProfile? = null
    private var bluetoothLeAudioProxy: BluetoothProfile? = null
    private var isBluetoothReceiverRegistered: Boolean = false
    private var isBluetoothMonitoringActive: Boolean = false

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                        BluetoothAdapter.STATE_TURNING_OFF,
                        BluetoothAdapter.STATE_OFF -> {
                            closeBluetoothProfileProxies()
                            mediaZenManager?.onBluetoothPowerStateChanged(isEnabled = false)
                        }
                        BluetoothAdapter.STATE_TURNING_ON -> {
                            mediaZenManager?.onBluetoothPowerStateChanged(isEnabled = false)
                        }
                        BluetoothAdapter.STATE_ON -> {
                            ensureBluetoothProfileProxies()
                            mediaZenManager?.onBluetoothPowerStateChanged(isEnabled = true)
                            evaluateCurrentMediaZenState()
                        }
                    }
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)
                    evaluateCurrentMediaZenState(
                        immediateOff = state == BluetoothProfile.STATE_DISCONNECTED ||
                            state == BluetoothProfile.STATE_DISCONNECTING,
                    )
                }
                BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val state = intent.getIntExtra(
                            BluetoothProfile.EXTRA_STATE,
                            BluetoothProfile.STATE_DISCONNECTED,
                        )
                        evaluateCurrentMediaZenState(
                            immediateOff = state == BluetoothProfile.STATE_DISCONNECTED ||
                                state == BluetoothProfile.STATE_DISCONNECTING,
                        )
                    }
                }
            }
        }
    }

    private val bluetoothProfileServiceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (!isBluetoothMonitoringActive) {
                runCatching { bluetoothAdapter?.closeProfileProxy(profile, proxy) }
                return
            }
            when (profile) {
                BluetoothProfile.A2DP -> bluetoothA2dpProxy = proxy
                BluetoothProfile.LE_AUDIO -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        bluetoothLeAudioProxy = proxy
                    }
                }
            }
            evaluateCurrentMediaZenState()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> bluetoothA2dpProxy = null
                BluetoothProfile.LE_AUDIO -> bluetoothLeAudioProxy = null
            }
            evaluateCurrentMediaZenState(immediateOff = true)
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                isTorchEnabled = enabled
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                isTorchEnabled = false
            }
        }
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    syncBackTapDetectorState()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    syncBackTapDetectorState()
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        syncFromActiveNotifications()
        _listenerConnectionTick.value += 1
        startBackTapMonitoring()
        startMediaZenMonitoring()
    }

    override fun onListenerDisconnected() {
        clearAllPendingSelfReplyCancels()
        stopBackTapMonitoring()
        stopMediaZenMonitoring()
        super.onListenerDisconnected()
        synchronized(lock) {
            if (activeInstance === this) {
                activeInstance = null
            }
            activeEntriesByKey.clear()
            activeReplyableByKey.clear()
            activeRawPackagesByKey.clear()
            activeMediaPackagesByKey.clear()
            activeBedtimeNotificationKeys.clear()
            locallyDismissedKeys.clear()
            publishSnapshotLocked(isConnected = false)
        }
        _listenerConnectionTick.value += 1
    }

    override fun onDestroy() {
        clearAllPendingSelfReplyCancels()
        stopBackTapMonitoring()
        stopMediaZenMonitoring()
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(lock) {
            if (activeInstance === this) {
                activeInstance = null
            }
        }
        touchObserverWindowManager = null
        cameraManager = null
        super.onDestroy()
    }

    private fun postSyncBackTapDetectorState() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            syncBackTapDetectorState()
        } else {
            mainHandler.post { syncBackTapDetectorState() }
        }
    }

    private fun postEnsureBackTapMonitoringStarted() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            ensureBackTapMonitoringStarted()
        } else {
            mainHandler.post { ensureBackTapMonitoringStarted() }
        }
    }

    private fun ensureBackTapMonitoringStarted() {
        if (backTapDetector == null || backTapPrefsJob?.isActive != true) {
            startBackTapMonitoring()
        } else {
            syncBackTapDetectorState()
        }
    }

    private fun startBackTapMonitoring() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = powerManager?.isInteractive ?: true

        ensureTorchCallbackRegistered()

        // Reuse live detector if already actively wired with a live DataStore collector
        val existingDetector = backTapDetector
        if (existingDetector != null && backTapPrefsJob?.isActive == true) {
            existingDetector.updateConfiguration(
                doubleProfile = backTapSettings.doubleProfile,
                tripleProfile = backTapSettings.tripleProfile,
                tolerance = backTapSettings.tolerance,
                waitForTripleTap = backTapSettings.tripleAction != BackTapAction.NONE,
            )
            syncBackTapDetectorState()
            return
        }

        // Cleanly tear down any stale detector instance before creating a fresh one
        existingDetector?.stop()
        backTapDetector = BackTapDetector(
            context = applicationContext,
            initialDoubleProfile = backTapSettings.doubleProfile,
            initialTripleProfile = backTapSettings.tripleProfile,
            initialTolerance = backTapSettings.tolerance,
            initialWaitForTripleTap = backTapSettings.tripleAction != BackTapAction.NONE,
            enableDebugLogging = ENABLE_BACK_TAP_DEBUG,
            onDoubleTapTelemetry = { telemetry -> lastDoubleTapTelemetry = telemetry },
            onTripleTapTelemetry = { telemetry -> lastTripleTapTelemetry = telemetry },
            onDoubleTap = ::handleBackDoubleTapDetected,
            onTripleTap = ::handleBackTripleTapDetected,
        )

        if (!isScreenReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    screenStateReceiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED,
                )
                isScreenReceiverRegistered = true
            }
        }

        backTapPrefsJob?.cancel()
        backTapScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        backTapScope = scope

        val prefsRepository = LauncherPreferencesRepository(applicationContext)
        backTapPrefsJob = scope.launch {
            prefsRepository.preferencesFlow
                .map { prefs ->
                    BackTapSettingsSnapshot(
                        enabled = prefs.backTapEnabled,
                        tolerance = BackTapTolerance.fromKey(prefs.backTapTolerance),
                        doubleProfile = prefs.backTapDoubleProfile,
                        tripleProfile = prefs.backTapTripleProfile,
                        doubleAction = prefs.backTapDoubleAction,
                        doubleAppPackage = prefs.backTapDoubleAppPackage,
                        tripleAction = prefs.backTapTripleAction,
                        tripleAppPackage = prefs.backTapTripleAppPackage,
                        hapticEnabled = prefs.backTapHapticEnabled,
                    )
                }
                .distinctUntilChanged()
                .collect { snapshot ->
                    backTapSettings = snapshot
                    backTapDetector?.updateConfiguration(
                        doubleProfile = snapshot.doubleProfile,
                        tripleProfile = snapshot.tripleProfile,
                        tolerance = snapshot.tolerance,
                        waitForTripleTap = snapshot.tripleAction != BackTapAction.NONE,
                    )
                    syncBackTapDetectorState()
                }
        }

        syncBackTapDetectorState()
    }

    private fun stopBackTapMonitoring() {
        backTapPrefsJob?.cancel()
        backTapPrefsJob = null
        backTapScope?.cancel()
        backTapScope = null

        backTapDetector?.stop()
        backTapDetector = null
        detachScreenTouchObserverOverlay()
        lastDoubleTapTelemetry = null
        lastTripleTapTelemetry = null

        if (isTorchCallbackRegistered) {
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
            isTorchCallbackRegistered = false
        }

        if (isScreenReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            isScreenReceiverRegistered = false
        }
    }

    private fun postEnsureMediaZenMonitoringStarted() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            startMediaZenMonitoring()
        } else {
            mainHandler.post { startMediaZenMonitoring() }
        }
    }

    private fun startMediaZenMonitoring() {
        if (mediaZenManager != null &&
            mediaZenPrefsJob?.isActive == true &&
            isAudioDeviceCallbackRegistered &&
            isBluetoothReceiverRegistered
        ) {
            ensureBluetoothProfileProxies()
            syncActiveMediaSessionsForZen()
            return
        }

        stopMediaZenMonitoring()

        isBluetoothMonitoringActive = true
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        mediaZenScope = scope

        val prefsRepository = LauncherPreferencesRepository(applicationContext)
        val manager = MediaZenModeManager(applicationContext, prefsRepository, scope)
        mediaZenManager = manager

        mediaZenPrefsJob = scope.launch {
            prefsRepository.preferencesFlow
                .map { prefs ->
                    MediaZenSettings(
                        enabled = prefs.mediaZenEnabled,
                        triggerOnBluetooth = prefs.mediaZenTriggerOnBluetooth,
                        packages = prefs.mediaZenPackages,
                        excludedBluetoothDevices = prefs.mediaZenExcludedBluetoothDevices,
                        ruleId = prefs.mediaZenRuleId,
                    )
                }
                .distinctUntilChanged()
                .collect { snapshot ->
                    manager.updateSettings(snapshot)
                }
        }

        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager = am
        if (am != null) {
            val callback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    evaluateCurrentMediaZenState()
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    val btOff = !MediaZenModeManager.isBluetoothAdapterEnabled(applicationContext)
                    val removedMediaBt = removedDevices?.any { device ->
                        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                    device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
                    } == true
                    evaluateCurrentMediaZenState(immediateOff = btOff || removedMediaBt)
                }
            }
            val registered = runCatching {
                am.registerAudioDeviceCallback(callback, mainHandler)
                true
            }.getOrDefault(false)
            if (registered) {
                audioDeviceCallback = callback
                isAudioDeviceCallbackRegistered = true
            }
        }

        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bluetoothAdapter = btManager?.adapter
        if (!isBluetoothReceiverRegistered) {
            val btFilter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    addAction(BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
                }
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    bluetoothStateReceiver,
                    btFilter,
                    ContextCompat.RECEIVER_EXPORTED,
                )
                isBluetoothReceiverRegistered = true
            }
        }
        ensureBluetoothProfileProxies()
        if (!MediaZenModeManager.isBluetoothAdapterEnabled(applicationContext)) {
            manager.onBluetoothPowerStateChanged(isEnabled = false)
        }

        val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        mediaSessionManager = msm
        if (msm != null) {
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                syncActiveMediaSessionsForZen(controllers)
            }
            val added = runCatching {
                msm.addOnActiveSessionsChangedListener(
                    listener,
                    componentName(applicationContext),
                    mainHandler,
                )
                true
            }.getOrDefault(false)
            if (added) {
                activeSessionsChangedListener = listener
            }
        }

        syncActiveMediaSessionsForZen()
    }

    private fun ensureBluetoothProfileProxies() {
        val adapter = bluetoothAdapter ?: return
        if (!MediaZenModeManager.hasBluetoothConnectPermission(applicationContext)) return
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return
        if (bluetoothA2dpProxy == null) {
            runCatching {
                adapter.getProfileProxy(
                    applicationContext,
                    bluetoothProfileServiceListener,
                    BluetoothProfile.A2DP,
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bluetoothLeAudioProxy == null) {
            runCatching {
                adapter.getProfileProxy(
                    applicationContext,
                    bluetoothProfileServiceListener,
                    BluetoothProfile.LE_AUDIO,
                )
            }
        }
    }

    private fun closeBluetoothProfileProxies() {
        val adapter = bluetoothAdapter
        bluetoothA2dpProxy?.let { proxy ->
            runCatching { adapter?.closeProfileProxy(BluetoothProfile.A2DP, proxy) }
        }
        bluetoothA2dpProxy = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bluetoothLeAudioProxy?.let { proxy ->
                runCatching { adapter?.closeProfileProxy(BluetoothProfile.LE_AUDIO, proxy) }
            }
        }
        bluetoothLeAudioProxy = null
    }

    @SuppressLint("MissingPermission")
    private fun getConnectedProfileMediaAddresses(): Set<String>? {
        if (!MediaZenModeManager.hasBluetoothConnectPermission(applicationContext)) return null
        val a2dp = bluetoothA2dpProxy
        val leAudio = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bluetoothLeAudioProxy
        } else {
            null
        }
        if (a2dp == null && leAudio == null) return null

        val addresses = linkedSetOf<String>()
        if (a2dp != null) {
            runCatching { a2dp.connectedDevices }.getOrNull().orEmpty().forEach { device ->
                MediaZenModeManager.normalizeMacAddress(runCatching { device.address }.getOrNull())
                    ?.let(addresses::add)
            }
        }
        if (leAudio != null) {
            runCatching { leAudio.connectedDevices }.getOrNull().orEmpty().forEach { device ->
                MediaZenModeManager.normalizeMacAddress(runCatching { device.address }.getOrNull())
                    ?.let(addresses::add)
            }
        }
        return addresses
    }

    private fun stopMediaZenMonitoring() {
        isBluetoothMonitoringActive = false

        mediaZenPrefsJob?.cancel()
        mediaZenPrefsJob = null

        mediaZenManager?.shutdown()
        mediaZenManager = null

        mediaZenScope?.cancel()
        mediaZenScope = null

        activeSessionsChangedListener?.let { listener ->
            runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(listener) }
        }
        activeSessionsChangedListener = null
        mediaSessionManager = null

        registeredMediaControllers.values.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        registeredMediaControllers.clear()

        if (isBluetoothReceiverRegistered) {
            runCatching { unregisterReceiver(bluetoothStateReceiver) }
            isBluetoothReceiverRegistered = false
        }
        closeBluetoothProfileProxies()
        bluetoothAdapter = null

        if (isAudioDeviceCallbackRegistered) {
            audioDeviceCallback?.let { callback ->
                runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
            }
            isAudioDeviceCallbackRegistered = false
        }
        audioDeviceCallback = null
        audioManager = null
    }

    private fun syncActiveMediaSessionsForZen(controllersOverride: List<MediaController>? = null) {
        val msm = mediaSessionManager
        val controllers = (controllersOverride ?: if (msm != null) {
            runCatching { msm.getActiveSessions(componentName(applicationContext)) }.getOrNull()
        } else {
            null
        }).orEmpty()

        val activeTokens = controllers.map { it.sessionToken }.toSet()
        val staleTokens = registeredMediaControllers.keys.filter { it !in activeTokens }
        staleTokens.forEach { token ->
            registeredMediaControllers.remove(token)?.let { (controller, callback) ->
                runCatching { controller.unregisterCallback(callback) }
            }
        }

        controllers.forEach { controller ->
            val token = controller.sessionToken
            if (token !in registeredMediaControllers) {
                val callback = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        evaluateCurrentMediaZenState()
                    }

                    override fun onSessionDestroyed() {
                        registeredMediaControllers.remove(token)
                        evaluateCurrentMediaZenState()
                    }
                }
                val registered = runCatching {
                    controller.registerCallback(callback, mainHandler)
                    true
                }.getOrDefault(false)
                if (registered) {
                    registeredMediaControllers[token] = controller to callback
                }
            }
        }

        evaluateCurrentMediaZenState(controllers)
    }

    private fun evaluateCurrentMediaZenState(
        controllersOverride: List<MediaController>? = null,
        immediateOff: Boolean = false,
    ) {
        val manager = mediaZenManager ?: return
        val controllers = controllersOverride ?: runCatching {
            mediaSessionManager?.getActiveSessions(componentName(applicationContext))
        }.getOrNull() ?: registeredMediaControllers.values.map { it.first }

        val activePlayingPackages = controllers
            .asSequence()
            .filter { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            .mapNotNull { it.packageName?.takeIf(String::isNotBlank) }
            .toSet()

        manager.evaluateMediaState(
            activePlayingPackages = activePlayingPackages,
            immediateOff = immediateOff,
            profileConnectedMediaAddresses = getConnectedProfileMediaAddresses(),
        )
    }

    private fun syncBackTapDetectorState() {
        val detector = backTapDetector ?: return
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager != null) {
            isScreenInteractive = powerManager.isInteractive
        }
        val shouldRun = backTapSettings.enabled &&
            isScreenInteractive &&
            isLauncherActivityForeground &&
            !isBackTapCalibrationActive
        if (shouldRun) {
            attachScreenTouchObserverOverlayIfPermitted()
            if (!detector.isRunning) {
                detector.updateConfiguration(
                    doubleProfile = backTapSettings.doubleProfile,
                    tripleProfile = backTapSettings.tripleProfile,
                    tolerance = backTapSettings.tolerance,
                    waitForTripleTap = backTapSettings.tripleAction != BackTapAction.NONE,
                )
            }
            detector.start()
        } else {
            detachScreenTouchObserverOverlay()
            detector.stop()
        }
    }

    private fun attachScreenTouchObserverOverlayIfPermitted() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { attachScreenTouchObserverOverlayIfPermitted() }
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            detachScreenTouchObserverOverlay()
            return
        }
        if (touchObserverView != null) return
        val wm = touchObserverWindowManager
            ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.also {
                touchObserverWindowManager = it
            }
            ?: return
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            alpha = 0f
        }
        val observerView = TouchTimestampObserverView(applicationContext)
        val added = runCatching {
            wm.addView(observerView, params)
            true
        }.getOrDefault(false)
        if (added) {
            touchObserverView = observerView
        }
    }

    private fun detachScreenTouchObserverOverlay() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { detachScreenTouchObserverOverlay() }
            return
        }
        val view = touchObserverView ?: return
        touchObserverView = null
        val wm = touchObserverWindowManager
            ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        runCatching {
            if (view.isAttachedToWindow) {
                wm?.removeViewImmediate(view)
            }
        }
    }

    private class TouchTimestampObserverView(context: Context) : View(context) {
        init {
            isClickable = false
            isFocusable = false
            isFocusableInTouchMode = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val action = event.actionMasked
            if (action == MotionEvent.ACTION_OUTSIDE || action == MotionEvent.ACTION_DOWN) {
                BackTapDetector.recordScreenTouch(SystemClock.elapsedRealtime())
            }
            return false
        }
    }

    private fun handleBackDoubleTapDetected() {
        val telemetry = lastDoubleTapTelemetry
        lastDoubleTapTelemetry = null
        if (isBackTapCalibrationActive) return
        val snapshot = backTapSettings
        if (!snapshot.enabled) return
        executeBackTapAction(
            action = snapshot.doubleAction,
            appPackage = snapshot.doubleAppPackage,
            hapticEnabled = snapshot.hapticEnabled,
            gesture = BackTapDebugGesture.DOUBLE,
            telemetry = telemetry,
            snapshot = snapshot,
        )
    }

    private fun handleBackTripleTapDetected() {
        val telemetry = lastTripleTapTelemetry
        lastTripleTapTelemetry = null
        if (isBackTapCalibrationActive) return
        val snapshot = backTapSettings
        if (!snapshot.enabled) return
        executeBackTapAction(
            action = snapshot.tripleAction,
            appPackage = snapshot.tripleAppPackage,
            hapticEnabled = snapshot.hapticEnabled,
            gesture = BackTapDebugGesture.TRIPLE,
            telemetry = telemetry,
            snapshot = snapshot,
        )
    }

    private fun executeBackTapAction(
        action: String,
        appPackage: String?,
        hapticEnabled: Boolean,
        gesture: BackTapDebugGesture,
        telemetry: BackTapEvalTelemetry?,
        snapshot: BackTapSettingsSnapshot,
    ) {
        if (action == BackTapAction.NONE) {
            recordLiveActionVerdict(
                gesture = gesture,
                telemetry = telemetry,
                snapshot = snapshot,
                verdict = BackTapDebugVerdict.FAIL,
                reason = "Action is NONE",
            )
            return
        }

        recordLiveActionVerdict(
            gesture = gesture,
            telemetry = telemetry,
            snapshot = snapshot,
            verdict = BackTapDebugVerdict.PASS,
            reason = "FIRED",
        )

        if (hapticEnabled) {
            BackTapHaptics.triggerActionPulse(applicationContext)
        }

        when (action) {
            BackTapAction.TOGGLE_FLASHLIGHT -> toggleFlashlight()
            BackTapAction.TAKE_SCREENSHOT -> triggerTakeScreenshot()
            BackTapAction.OPEN_APP -> triggerOpenApp(appPackage)
            BackTapAction.PLAY_PAUSE_MEDIA -> {
                if (!BackTapMediaHelper.playPauseActiveMedia(applicationContext)) {
                    showBackTapToast(getString(R.string.back_tap_media_unavailable))
                }
            }
            BackTapAction.SKIP_MEDIA_FORWARD -> {
                if (!BackTapMediaHelper.skipForwardActiveMedia(applicationContext)) {
                    showBackTapToast(getString(R.string.back_tap_media_unavailable))
                }
            }
        }
    }

    private fun recordLiveActionVerdict(
        gesture: BackTapDebugGesture,
        telemetry: BackTapEvalTelemetry?,
        snapshot: BackTapSettingsSnapshot,
        verdict: BackTapDebugVerdict,
        reason: String,
    ) {
        if (!ENABLE_BACK_TAP_DEBUG) return
        val resolvedFloor = telemetry?.minPeakFloorMps2 ?: BackTapSignalProcessor.resolveSpec(
            profile = if (gesture == BackTapDebugGesture.TRIPLE) snapshot.tripleProfile else snapshot.doubleProfile,
            tolerance = snapshot.tolerance,
            expectedTapCount = if (gesture == BackTapDebugGesture.TRIPLE) 3 else 2,
        ).minPeakMps2
        BackTapDebugLog.record(
            peakMagMps2 = telemetry?.peakMagMps2 ?: 0f,
            minPeakFloorMps2 = resolvedFloor,
            intervalMs = telemetry?.intervalMs,
            peakGyroRadPerSec = telemetry?.peakGyroRadPerSec ?: 0f,
            tolerance = telemetry?.tolerance ?: snapshot.tolerance,
            gesture = gesture,
            verdict = verdict,
            reason = reason,
            zRatio = telemetry?.zRatio ?: 0f,
            pulseWidthMs = telemetry?.pulseWidthMs,
        )
    }

    private fun ensureTorchCallbackRegistered(): CameraManager? {
        val manager = cameraManager ?: (getSystemService(Context.CAMERA_SERVICE) as? CameraManager)?.also {
            cameraManager = it
        } ?: return null

        if (torchCameraId == null) {
            torchCameraId = resolveBackFlashCameraId(manager)
        }
        if (!isTorchCallbackRegistered) {
            runCatching {
                manager.registerTorchCallback(torchCallback, mainHandler)
                isTorchCallbackRegistered = true
            }
        }
        return manager
    }

    private fun resolveBackFlashCameraId(manager: CameraManager): String? {
        val ids = runCatching { manager.cameraIdList }.getOrNull() ?: return null
        var fallbackFlashId: String? = null
        for (id in ids) {
            val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: continue
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (!hasFlash) continue
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                return id
            }
            if (fallbackFlashId == null) {
                fallbackFlashId = id
            }
        }
        return fallbackFlashId
    }

    private fun toggleFlashlight() {
        val manager = ensureTorchCallbackRegistered() ?: run {
            showBackTapToast(getString(R.string.back_tap_flashlight_unavailable))
            return
        }
        val cameraId = torchCameraId ?: resolveBackFlashCameraId(manager)?.also {
            torchCameraId = it
        } ?: run {
            showBackTapToast(getString(R.string.back_tap_flashlight_unavailable))
            return
        }
        val nextEnabled = !isTorchEnabled
        val toggled = runCatching {
            manager.setTorchMode(cameraId, nextEnabled)
            isTorchEnabled = nextEnabled
            true
        }.getOrDefault(false)
        if (!toggled) {
            showBackTapToast(getString(R.string.back_tap_flashlight_error))
        }
    }

    private fun triggerTakeScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            showBackTapToast(getString(R.string.back_tap_screenshot_unsupported))
            return
        }
        if (VeilAccessibilityService.takeScreenshotNow()) {
            return
        }
        showBackTapToast(getString(R.string.back_tap_screenshot_accessibility_needed))
        if (isLauncherActivityForeground) {
            _backTapActionEvents.tryEmit(BackTapAction.TAKE_SCREENSHOT)
        }
    }

    private fun triggerOpenApp(packageName: String?) {
        val pkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        if (pkg == null) {
            showBackTapToast(getString(R.string.back_tap_open_app_not_configured))
            return
        }
        if (!tryLaunchPackage(applicationContext, pkg)) {
            showBackTapToast(getString(R.string.back_tap_open_app_failed))
        }
    }

    private fun tryLaunchPackage(context: Context, packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent != null && runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        ) {
            return true
        }

        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return false
        val activityInfo = runCatching {
            launcherApps.getActivityList(packageName, Process.myUserHandle()).firstOrNull()
        }.getOrNull() ?: return false

        return runCatching {
            launcherApps.startMainActivity(activityInfo.componentName, Process.myUserHandle(), null, null)
            true
        }.getOrDefault(false)
    }

    private fun showBackTapToast(message: String) {
        mainHandler.post {
            runCatching {
                Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun scheduleSelfReplySystemShadeCancel(sbnKey: String) {
        if (sbnKey.isBlank()) return
        val cancelRunnable = object : Runnable {
            override fun run() {
                val shouldCancel = synchronized(lock) {
                    if (pendingSelfReplyCancels[sbnKey] === this) {
                        pendingSelfReplyCancels.remove(sbnKey)
                        true
                    } else {
                        false
                    }
                }
                if (shouldCancel) {
                    runCatching { cancelNotification(sbnKey) }
                }
            }
        }
        synchronized(lock) {
            pendingSelfReplyCancels.remove(sbnKey)?.let { previous ->
                mainHandler.removeCallbacks(previous)
            }
            pendingSelfReplyCancels[sbnKey] = cancelRunnable
        }
        mainHandler.postDelayed(cancelRunnable, SELF_REPLY_CANCEL_DELAY_MS)
    }

    private fun cancelPendingSelfReplySystemShadeCancel(sbnKey: String) {
        if (sbnKey.isBlank()) return
        val previous = synchronized(lock) {
            pendingSelfReplyCancels.remove(sbnKey)
        }
        if (previous != null) {
            mainHandler.removeCallbacks(previous)
        }
    }

    private fun clearAllPendingSelfReplyCancels() {
        val runnables = synchronized(lock) {
            val snapshot = pendingSelfReplyCancels.values.toList()
            pendingSelfReplyCancels.clear()
            snapshot
        }
        runnables.forEach { mainHandler.removeCallbacks(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (activeInstance == null) {
            activeInstance = this
        }
        if (backTapDetector == null || backTapPrefsJob?.isActive != true) {
            postEnsureBackTapMonitoringStarted()
        }
        if (mediaZenManager == null || mediaZenPrefsJob?.isActive != true) {
            postEnsureMediaZenMonitoringStarted()
        }
        if (sbn != null) {
            val key = sbn.key
            val pkg = sbn.packageName
            val isExternalSelfReply = !key.isNullOrBlank() &&
                !pkg.isNullOrBlank() &&
                pkg != applicationContext.packageName &&
                isSelfReplyAsLatestMessage(sbn.notification)
            if (isExternalSelfReply) {
                synchronized(lock) {
                    locallyDismissedKeys.add(key)
                    activeEntriesByKey.remove(key)
                    activeReplyableByKey.remove(key)
                    activeRawPackagesByKey.remove(key)
                    activeMediaPackagesByKey.remove(key)
                    activeBedtimeNotificationKeys.remove(key)
                    publishSnapshotLocked(isConnected = activeInstance != null)
                }
                scheduleSelfReplySystemShadeCancel(key)
                return
            }

            if (!key.isNullOrBlank()) {
                cancelPendingSelfReplySystemShadeCancel(key)
            }
            synchronized(lock) {
                if (!key.isNullOrBlank()) {
                    locallyDismissedKeys.remove(key)
                    if (!pkg.isNullOrBlank() && pkg != applicationContext.packageName) {
                        activeRawPackagesByKey[key] = pkg
                    }
                    if (!pkg.isNullOrBlank() && isTrackableMediaNotification(applicationContext, sbn)) {
                        activeMediaPackagesByKey[key] = pkg
                    } else {
                        activeMediaPackagesByKey.remove(key)
                    }
                    if (isActiveBedtimeModeNotification(applicationContext, sbn)) {
                        activeBedtimeNotificationKeys.add(key)
                    } else {
                        activeBedtimeNotificationKeys.remove(key)
                    }
                }
                val entry = toEntry(applicationContext, sbn)
                if (entry != null) {
                    activeEntriesByKey[entry.sbnKey] = entry
                } else if (!key.isNullOrBlank()) {
                    activeEntriesByKey.remove(key)
                }
                val replyable = toReplyableMessagingEntry(applicationContext, sbn)
                if (replyable != null) {
                    activeReplyableByKey[replyable.sbnKey] = replyable
                } else if (!key.isNullOrBlank()) {
                    activeReplyableByKey.remove(key)
                }
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (activeInstance == null) {
            activeInstance = this
        }
        if (sbn != null) {
            val key = sbn.key
            if (!key.isNullOrBlank()) {
                cancelPendingSelfReplySystemShadeCancel(key)
            }
            synchronized(lock) {
                if (!key.isNullOrBlank()) {
                    locallyDismissedKeys.remove(key)
                    activeEntriesByKey.remove(key)
                    activeReplyableByKey.remove(key)
                    activeRawPackagesByKey.remove(key)
                    activeMediaPackagesByKey.remove(key)
                    activeBedtimeNotificationKeys.remove(key)
                }
                publishSnapshotLocked(isConnected = activeInstance != null)
            }
        }
    }

    private fun syncFromActiveNotifications(preserveIfUnavailable: Boolean = false) {
        val currentActive = runCatching { activeNotifications }.getOrNull()
        synchronized(lock) {
            if (currentActive != null) {
                activeEntriesByKey.clear()
                activeReplyableByKey.clear()
                activeRawPackagesByKey.clear()
                activeMediaPackagesByKey.clear()
                activeBedtimeNotificationKeys.clear()
                val activeKeys = HashSet<String>(currentActive.size)
                currentActive.forEach { sbn ->
                    val sbnKey = sbn.key
                    val sbnPkg = sbn.packageName
                    val isExternalSelfReply = !sbnKey.isNullOrBlank() &&
                        !sbnPkg.isNullOrBlank() &&
                        sbnPkg != applicationContext.packageName &&
                        isSelfReplyAsLatestMessage(sbn.notification)
                    if (isExternalSelfReply) {
                        activeKeys.add(sbnKey)
                        locallyDismissedKeys.add(sbnKey)
                        return@forEach
                    }
                    if (!sbnKey.isNullOrBlank()) {
                        activeKeys.add(sbnKey)
                        if (!sbnPkg.isNullOrBlank() && sbnPkg != applicationContext.packageName) {
                            activeRawPackagesByKey[sbnKey] = sbnPkg
                        }
                        if (!sbnPkg.isNullOrBlank() && isTrackableMediaNotification(applicationContext, sbn)) {
                            activeMediaPackagesByKey[sbnKey] = sbnPkg
                        }
                        if (isActiveBedtimeModeNotification(applicationContext, sbn)) {
                            activeBedtimeNotificationKeys.add(sbnKey)
                        }
                    }
                    val entry = toEntry(applicationContext, sbn)
                    if (entry != null) {
                        activeEntriesByKey[entry.sbnKey] = entry
                    }
                    val replyable = toReplyableMessagingEntry(applicationContext, sbn)
                    if (replyable != null) {
                        activeReplyableByKey[replyable.sbnKey] = replyable
                    }
                }
                locallyDismissedKeys.retainAll(activeKeys)
            } else if (!preserveIfUnavailable) {
                activeEntriesByKey.clear()
                activeReplyableByKey.clear()
                activeRawPackagesByKey.clear()
                activeMediaPackagesByKey.clear()
                activeBedtimeNotificationKeys.clear()
            }
            publishSnapshotLocked(isConnected = activeInstance != null)
        }
    }
}
