package com.example.service

import android.app.Activity
import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.Condition
import com.example.MainActivity
import com.example.R
import com.example.data.LauncherPreferencesRepository
import com.example.model.MediaZenDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class MediaZenSettings(
    val enabled: Boolean = MediaZenDefaults.DEFAULT_ENABLED,
    val triggerOnBluetooth: Boolean = MediaZenDefaults.DEFAULT_TRIGGER_ON_BLUETOOTH,
    val packages: Set<String> = MediaZenDefaults.DEFAULT_PACKAGES,
    val ruleId: String? = null,
)

class MediaZenModeManager(
    context: Context,
    private val prefsRepository: LauncherPreferencesRepository,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val notificationManager: NotificationManager?
        get() = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val conditionUri: Uri = Uri.parse("condition://${appContext.packageName}/media_zen")
    private val stateLock = Any()

    @Volatile
    private var settings: MediaZenSettings = MediaZenSettings()

    @Volatile
    private var lastActivePlayingPackages: Set<String> = emptySet()

    @Volatile
    private var resolvedRuleId: String? = null

    @Volatile
    private var lastAppliedState: Boolean? = null

    private var offDebounceJob: Job? = null

    fun updateSettings(newSettings: MediaZenSettings) {
        synchronized(stateLock) {
            settings = newSettings
            if (!newSettings.ruleId.isNullOrBlank()) {
                resolvedRuleId = newSettings.ruleId
            }
        }
        evaluateMediaState(lastActivePlayingPackages)
    }

    fun reevaluate() {
        evaluateMediaState(lastActivePlayingPackages)
    }

    fun shutdown() {
        synchronized(stateLock) {
            offDebounceJob?.cancel()
            offDebounceJob = null
        }
    }

    fun ensureRuleExists(preferredRuleId: String? = null): String? {
        val nm = notificationManager ?: return null
        if (!nm.isNotificationPolicyAccessGranted) return null

        if (!preferredRuleId.isNullOrBlank()) {
            synchronized(stateLock) {
                if (resolvedRuleId.isNullOrBlank()) resolvedRuleId = preferredRuleId
                if (settings.ruleId.isNullOrBlank()) settings = settings.copy(ruleId = preferredRuleId)
            }
        }

        val ruleName = appContext.getString(R.string.media_zen_rule_name)
        val storedId = synchronized(stateLock) { resolvedRuleId ?: settings.ruleId ?: preferredRuleId }
        val existingId = findOrDeduplicateOwnedRuleId(nm, storedId, ruleName)
        if (existingId != null) {
            persistRuleIdIfChanged(existingId)
            return existingId
        }

        val newRule = buildZenRule(ruleName)
        val createdId = runCatching {
            nm.addAutomaticZenRule(newRule)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null

        synchronized(stateLock) {
            resolvedRuleId = createdId
            lastAppliedState = null
        }
        persistRuleIdIfChanged(createdId)
        return createdId
    }

    fun evaluateMediaState(activePlayingPackages: Set<String>) {
        val currentSettings: MediaZenSettings
        synchronized(stateLock) {
            lastActivePlayingPackages = activePlayingPackages
            currentSettings = settings
        }

        if (!currentSettings.enabled || !isNotificationPolicyAccessGranted(appContext)) {
            cancelOffDebounce()
            if (isNotificationPolicyAccessGranted(appContext)) {
                findExistingOwnedRuleId()?.let { ruleId ->
                    setRuleState(ruleId, active = false)
                }
            }
            synchronized(stateLock) {
                lastAppliedState = false
            }
            return
        }

        val isActive = isConditionActive(activePlayingPackages, currentSettings)
        if (isActive) {
            cancelOffDebounce()
            val ruleId = ensureRuleExists() ?: return
            setRuleState(ruleId, active = true)
        } else {
            val shouldScheduleOff = synchronized(stateLock) {
                offDebounceJob?.isActive != true && lastAppliedState != false
            }
            if (shouldScheduleOff) {
                val job = scope.launch {
                    delay(OFF_DEBOUNCE_MS)
                    val latestSettings: MediaZenSettings
                    val latestPackages: Set<String>
                    synchronized(stateLock) {
                        latestSettings = settings
                        latestPackages = lastActivePlayingPackages
                    }
                    if (!latestSettings.enabled || !isNotificationPolicyAccessGranted(appContext)) {
                        if (isNotificationPolicyAccessGranted(appContext)) {
                            findExistingOwnedRuleId()?.let { ruleId ->
                                setRuleState(ruleId, active = false)
                            }
                        }
                        synchronized(stateLock) {
                            lastAppliedState = false
                        }
                        return@launch
                    }
                    if (!isConditionActive(latestPackages, latestSettings)) {
                        findExistingOwnedRuleId()?.let { ruleId ->
                            setRuleState(ruleId, active = false)
                        }
                        synchronized(stateLock) {
                            lastAppliedState = false
                        }
                    }
                }
                synchronized(stateLock) {
                    offDebounceJob?.cancel()
                    offDebounceJob = job
                }
            }
        }
    }

    private fun isConditionActive(
        activePlayingPackages: Set<String>,
        currentSettings: MediaZenSettings,
    ): Boolean {
        val matchingMediaPlaying = activePlayingPackages.any { it in currentSettings.packages }
        val bluetoothTriggered = currentSettings.triggerOnBluetooth && isBluetoothAudioConnected(appContext)
        return matchingMediaPlaying || bluetoothTriggered
    }

    private fun cancelOffDebounce() {
        synchronized(stateLock) {
            offDebounceJob?.cancel()
            offDebounceJob = null
        }
    }

    private fun findExistingOwnedRuleId(): String? {
        val nm = notificationManager ?: return null
        if (!nm.isNotificationPolicyAccessGranted) return null
        val ruleName = appContext.getString(R.string.media_zen_rule_name)
        val storedId = synchronized(stateLock) { resolvedRuleId ?: settings.ruleId }
        val foundId = findOrDeduplicateOwnedRuleId(nm, storedId, ruleName)
        if (foundId != null) {
            persistRuleIdIfChanged(foundId)
        }
        return foundId
    }

    private fun findOrDeduplicateOwnedRuleId(
        nm: NotificationManager,
        preferredId: String?,
        ruleName: String,
    ): String? {
        val ownedRules = runCatching {
            nm.automaticZenRules.entries.filter { (_, rule) ->
                isOwnedByApp(rule) && rule.name == ruleName
            }
        }.getOrNull().orEmpty()

        val keptEntry = when {
            !preferredId.isNullOrBlank() -> {
                val direct = runCatching { nm.getAutomaticZenRule(preferredId) }.getOrNull()
                if (direct != null && isOwnedByApp(direct)) {
                    preferredId to direct
                } else {
                    ownedRules.firstOrNull()?.let { it.key to it.value }
                }
            }
            else -> ownedRules.firstOrNull()?.let { it.key to it.value }
        } ?: return null

        val keptId = keptEntry.first
        // Remove any duplicate "Veil Media Mode" rules owned by this app to avoid stacking conflicts.
        ownedRules.forEach { (id, _) ->
            if (id != keptId) {
                runCatching { nm.removeAutomaticZenRule(id) }
            }
        }
        synchronized(stateLock) {
            resolvedRuleId = keptId
        }
        return keptId
    }

    private fun isOwnedByApp(rule: AutomaticZenRule): Boolean {
        val pkg = appContext.packageName
        if (rule.owner?.packageName == pkg) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && rule.configurationActivity?.packageName == pkg) {
            return true
        }
        return false
    }

    private fun buildZenRule(ruleName: String): AutomaticZenRule {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AutomaticZenRule(
                ruleName,
                null,
                ComponentName(appContext, MainActivity::class.java),
                conditionUri,
                null,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                true,
            )
        } else {
            AutomaticZenRule(
                ruleName,
                ComponentName(appContext, VeilNotificationListener::class.java),
                conditionUri,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                true,
            )
        }
    }

    private fun setRuleState(ruleId: String, active: Boolean) {
        val nm = notificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        val alreadyApplied = synchronized(stateLock) {
            lastAppliedState == active && resolvedRuleId == ruleId
        }
        if (alreadyApplied) return

        val summary = appContext.getString(
            if (active) R.string.media_zen_condition_active else R.string.media_zen_condition_inactive,
        )
        val condition = Condition(
            conditionUri,
            summary,
            if (active) Condition.STATE_TRUE else Condition.STATE_FALSE,
        )
        val updated = runCatching {
            nm.setAutomaticZenRuleState(ruleId, condition)
            true
        }.getOrDefault(false)

        synchronized(stateLock) {
            if (updated) {
                resolvedRuleId = ruleId
                lastAppliedState = active
            } else {
                lastAppliedState = null
            }
        }
    }

    private fun persistRuleIdIfChanged(ruleId: String) {
        val needsPersist = synchronized(stateLock) {
            settings.ruleId != ruleId
        }
        if (needsPersist) {
            synchronized(stateLock) {
                settings = settings.copy(ruleId = ruleId)
                resolvedRuleId = ruleId
            }
            scope.launch(Dispatchers.IO) {
                runCatching { prefsRepository.setMediaZenRuleId(ruleId) }
            }
        }
    }

    companion object {
        const val OFF_DEBOUNCE_MS: Long = 20_000L
        const val SPOTIFY_PACKAGE: String = "com.spotify.music"
        const val AUDIBLE_PACKAGE: String = "com.audible.application"
        const val ACTION_ZEN_MODE_AUTOMATION_SETTINGS: String =
            "android.settings.ZEN_MODE_AUTOMATION_SETTINGS"

        fun isNotificationPolicyAccessGranted(context: Context): Boolean {
            val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
                as? NotificationManager ?: return false
            return nm.isNotificationPolicyAccessGranted
        }

        fun openNotificationPolicyAccessSettings(context: Context) {
            val flags = if (context !is Activity) Intent.FLAG_ACTIVITY_NEW_TASK else 0
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                if (flags != 0) addFlags(flags)
            }
            runCatching { context.startActivity(intent) }
        }

        fun openModeSettings(context: Context) {
            val hasAccess = isNotificationPolicyAccessGranted(context)
            val primaryAction = if (hasAccess) {
                ACTION_ZEN_MODE_AUTOMATION_SETTINGS
            } else {
                Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            }
            val flags = if (context !is Activity) Intent.FLAG_ACTIVITY_NEW_TASK else 0
            val primaryIntent = Intent(primaryAction).apply {
                if (flags != 0) addFlags(flags)
            }
            val launched = runCatching {
                context.startActivity(primaryIntent)
                true
            }.getOrDefault(false)
            if (!launched && primaryAction != Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) {
                val fallbackIntent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    if (flags != 0) addFlags(flags)
                }
                runCatching { context.startActivity(fallbackIntent) }
            }
        }

        fun isBluetoothAudioConnected(context: Context): Boolean {
            val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE)
                as? AudioManager ?: return false
            val outputs = runCatching {
                audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            }.getOrNull() ?: return false
            return outputs.any { device ->
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        device.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        }
    }
}
