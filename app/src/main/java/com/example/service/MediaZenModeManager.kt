package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.Condition
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LauncherPreferencesRepository
import com.example.model.MediaZenDefaults
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class BluetoothDeviceEntry(
    val address: String,
    val name: String,
)

data class MediaZenSettings(
    val enabled: Boolean = MediaZenDefaults.DEFAULT_ENABLED,
    val triggerOnBluetooth: Boolean = MediaZenDefaults.DEFAULT_TRIGGER_ON_BLUETOOTH,
    val packages: Set<String> = MediaZenDefaults.DEFAULT_PACKAGES,
    val excludedBluetoothDevices: Map<String, String> = MediaZenDefaults.DEFAULT_EXCLUDED_BT_DEVICES,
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
    private var lastProfileConnectedMediaAddresses: Set<String>? = null

    @Volatile
    private var bluetoothForcedOff: Boolean = false

    @Volatile
    private var resolvedRuleId: String? = null

    @Volatile
    private var lastAppliedState: Boolean? = null

    private var offDebounceJob: Job? = null

    fun updateSettings(newSettings: MediaZenSettings) {
        val shouldTurnOffImmediately: Boolean
        val activePackages: Set<String>
        synchronized(stateLock) {
            val previous = settings
            settings = newSettings
            if (!newSettings.ruleId.isNullOrBlank()) {
                resolvedRuleId = newSettings.ruleId
            }
            val btTriggerDisabled = previous.triggerOnBluetooth && !newSettings.triggerOnBluetooth
            val exclusionsAdded = newSettings.excludedBluetoothDevices.keys.any {
                it !in previous.excludedBluetoothDevices.keys
            }
            shouldTurnOffImmediately = btTriggerDisabled || exclusionsAdded
            activePackages = lastActivePlayingPackages
        }
        evaluateMediaState(
            activePlayingPackages = activePackages,
            immediateOff = shouldTurnOffImmediately,
        )
    }

    fun onBluetoothPowerStateChanged(isEnabled: Boolean) {
        val activePackages: Set<String>
        synchronized(stateLock) {
            bluetoothForcedOff = !isEnabled
            if (!isEnabled) {
                lastProfileConnectedMediaAddresses = emptySet()
            }
            activePackages = lastActivePlayingPackages
        }
        evaluateMediaState(
            activePlayingPackages = activePackages,
            immediateOff = !isEnabled,
            profileConnectedMediaAddresses = if (!isEnabled) emptySet() else null,
        )
    }

    fun reevaluate(immediateOff: Boolean = false) {
        evaluateMediaState(lastActivePlayingPackages, immediateOff = immediateOff)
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

    fun evaluateMediaState(
        activePlayingPackages: Set<String>,
        immediateOff: Boolean = false,
        profileConnectedMediaAddresses: Set<String>? = null,
    ) {
        val currentSettings: MediaZenSettings
        val effectiveProfileAddresses: Set<String>?
        synchronized(stateLock) {
            lastActivePlayingPackages = activePlayingPackages
            if (profileConnectedMediaAddresses != null) {
                lastProfileConnectedMediaAddresses = profileConnectedMediaAddresses
            }
            currentSettings = settings
            effectiveProfileAddresses = lastProfileConnectedMediaAddresses
        }

        if (!currentSettings.enabled || !isNotificationPolicyAccessGranted(appContext)) {
            cancelOffDebounce()
            if (isNotificationPolicyAccessGranted(appContext)) {
                findExistingOwnedRuleId()?.let { ruleId ->
                    setRuleState(ruleId, active = false, force = true)
                }
            }
            synchronized(stateLock) {
                lastAppliedState = false
            }
            return
        }

        val isActive = isConditionActive(
            activePlayingPackages = activePlayingPackages,
            currentSettings = currentSettings,
            profileConnectedMediaAddresses = effectiveProfileAddresses,
        )
        if (isActive) {
            cancelOffDebounce()
            val ruleId = ensureRuleExists() ?: return
            setRuleState(ruleId, active = true)
        } else if (immediateOff) {
            cancelOffDebounce()
            findExistingOwnedRuleId()?.let { ruleId ->
                setRuleState(ruleId, active = false, force = true)
            }
            synchronized(stateLock) {
                lastAppliedState = false
            }
        } else {
            val shouldScheduleOff = synchronized(stateLock) {
                offDebounceJob?.isActive != true && lastAppliedState != false
            }
            if (shouldScheduleOff) {
                val job = scope.launch {
                    delay(OFF_DEBOUNCE_MS)
                    val latestSettings: MediaZenSettings
                    val latestPackages: Set<String>
                    val latestProfileAddresses: Set<String>?
                    synchronized(stateLock) {
                        latestSettings = settings
                        latestPackages = lastActivePlayingPackages
                        latestProfileAddresses = lastProfileConnectedMediaAddresses
                    }
                    if (!latestSettings.enabled || !isNotificationPolicyAccessGranted(appContext)) {
                        if (isNotificationPolicyAccessGranted(appContext)) {
                            findExistingOwnedRuleId()?.let { ruleId ->
                                setRuleState(ruleId, active = false, force = true)
                            }
                        }
                        synchronized(stateLock) {
                            lastAppliedState = false
                        }
                        return@launch
                    }
                    if (!isConditionActive(latestPackages, latestSettings, latestProfileAddresses)) {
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
        profileConnectedMediaAddresses: Set<String>?,
    ): Boolean {
        val matchingMediaPlaying = activePlayingPackages.any { it in currentSettings.packages }
        val bluetoothTriggered = currentSettings.triggerOnBluetooth &&
            !bluetoothForcedOff &&
            isBluetoothMediaAudioConnected(
                context = appContext,
                excludedDevices = currentSettings.excludedBluetoothDevices,
                profileConnectedMediaAddresses = profileConnectedMediaAddresses,
            )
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
                if (direct != null && isOwnedByApp(direct) && direct.name == ruleName) {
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

    private fun setRuleState(ruleId: String, active: Boolean, force: Boolean = false) {
        val nm = notificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        val alreadyApplied = synchronized(stateLock) {
            lastAppliedState == active && resolvedRuleId == ruleId
        }
        if (!force && alreadyApplied) return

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

        fun normalizeMacAddress(raw: String?): String? {
            val cleaned = raw?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() } ?: return null
            if (cleaned == "00:00:00:00:00:00" || cleaned == "02:00:00:00:00:00") return null
            return cleaned
        }

        fun hasBluetoothConnectPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun isBluetoothAdapterEnabled(context: Context): Boolean {
            val btManager = context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE)
                as? BluetoothManager ?: return false
            return runCatching { btManager.adapter?.isEnabled == true }.getOrDefault(false)
        }

        @SuppressLint("MissingPermission")
        fun getPairedBluetoothDevices(context: Context): List<BluetoothDeviceEntry> {
            if (!hasBluetoothConnectPermission(context)) return emptyList()
            val btManager = context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE)
                as? BluetoothManager ?: return emptyList()
            val adapter = btManager.adapter ?: return emptyList()
            if (!runCatching { adapter.isEnabled }.getOrDefault(false)) return emptyList()
            val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
            return bonded.mapNotNull { device ->
                val address = normalizeMacAddress(runCatching { device.address }.getOrNull())
                    ?: return@mapNotNull null
                val name = runCatching { device.name }.getOrNull()?.trim().takeUnless { it.isNullOrEmpty() }
                    ?: address
                BluetoothDeviceEntry(address = address, name = name)
            }
                .distinctBy { it.address }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }

        fun isBluetoothMediaAudioConnected(
            context: Context,
            excludedDevices: Map<String, String> = emptyMap(),
            profileConnectedMediaAddresses: Set<String>? = null,
        ): Boolean {
            if (!isBluetoothAdapterEnabled(context)) return false
            val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE)
                as? AudioManager ?: return false
            val outputs = runCatching {
                audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            }.getOrNull() ?: return false

            val mediaBtOutputs = outputs.filter { device ->
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
            }
            if (mediaBtOutputs.isEmpty()) return false

            val excludedMacs = excludedDevices.keys.mapNotNull(::normalizeMacAddress).toSet()
            if (excludedMacs.isEmpty()) return true

            var sawUnidentifiedOutput = false
            for (device in mediaBtOutputs) {
                val address = normalizeMacAddress(runCatching { device.address }.getOrNull())
                if (address != null) {
                    if (address !in excludedMacs) return true
                } else {
                    sawUnidentifiedOutput = true
                }
            }
            if (!sawUnidentifiedOutput) return false

            if (profileConnectedMediaAddresses != null) {
                return profileConnectedMediaAddresses.any { rawAddress ->
                    val normalized = normalizeMacAddress(rawAddress)
                    normalized != null && normalized !in excludedMacs
                }
            }

            val excludedNames = excludedDevices.values
                .map { it.trim().lowercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .toSet()
            return mediaBtOutputs.any { device ->
                val address = normalizeMacAddress(runCatching { device.address }.getOrNull())
                if (address != null) return@any false
                val productName = runCatching { device.productName?.toString() }
                    .getOrNull()
                    ?.trim()
                    ?.lowercase(Locale.US)
                    .orEmpty()
                productName.isNotEmpty() && productName !in excludedNames
            }
        }
    }
}
