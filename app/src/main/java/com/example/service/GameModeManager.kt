package com.example.service

import android.app.Activity
import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.Condition
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.LauncherPreferencesRepository
import com.example.model.GameModeDefaults
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Singleton manager that detects foreground games (via system game flags or user-configured
 * extra packages), enforces a 75-second exit cooldown for normal app switches (ignoring SystemUI
 * and IME popups), resets immediately on [Intent.ACTION_SCREEN_OFF] via a dynamically registered
 * [BroadcastReceiver], and toggles a "Veil Game Mode" [AutomaticZenRule] without calling
 * `setInterruptionFilter()`.
 */
object GameModeManager {

    const val RULE_NAME: String = GameModeDefaults.RULE_NAME
    const val EXIT_COOLDOWN_MS: Long = GameModeDefaults.EXIT_COOLDOWN_MS
    private const val SYSTEM_UI_PACKAGE: String = "com.android.systemui"
    private const val CONDITION_PATH: String = "game_mode"
    private const val IME_CACHE_TTL_MS: Long = 30_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()
    private val receiverLock = Any()
    private val zenLock = Any()
    private val gameCategoryCache = ConcurrentHashMap<String, Boolean>()

    private val _isGameModeActive = MutableStateFlow(false)
    val isGameModeActive: StateFlow<Boolean> = _isGameModeActive.asStateFlow()

    private val _activeGamePackage = MutableStateFlow<String?>(null)
    val activeGamePackage: StateFlow<String?> = _activeGamePackage.asStateFlow()

    private val _isCoolingDown = MutableStateFlow(false)
    val isCoolingDown: StateFlow<Boolean> = _isCoolingDown.asStateFlow()

    @Volatile
    private var gameModeEnabled: Boolean = GameModeDefaults.DEFAULT_ENABLED

    @Volatile
    private var gameModeExtraPackages: Set<String> = GameModeDefaults.DEFAULT_EXTRA_PACKAGES

    @Volatile
    private var storedZenRuleId: String? = null

    @Volatile
    private var settingsSyncedFromPrefs: Boolean = false

    @Volatile
    private var lastAppliedZenState: Boolean? = null

    @Volatile
    private var cachedImePackages: Set<String> = emptySet()

    @Volatile
    private var imeCacheUpdatedAtMs: Long = 0L

    private var cooldownJob: Job? = null
    private var settingsLoadJob: Job? = null

    private var screenOffReceiverRegistered: Boolean = false
    private var registeredAppContext: Context? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_OFF) return
            val targetContext = context?.applicationContext ?: registeredAppContext ?: return
            resetForScreenOff(targetContext)
        }
    }

    fun updateSettings(
        context: Context,
        enabled: Boolean,
        extraPackages: Set<String>,
        zenRuleId: String?,
    ) {
        val cleanedExtras = extraPackages
            .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
            .toSet()
        val cleanedRuleId = zenRuleId?.trim()?.takeIf(String::isNotEmpty)
        val shouldDeactivate: Boolean
        synchronized(stateLock) {
            settingsSyncedFromPrefs = true
            gameModeEnabled = enabled
            gameModeExtraPackages = cleanedExtras
            if (cleanedRuleId != null) {
                storedZenRuleId = cleanedRuleId
            }
            shouldDeactivate = !enabled && (_isGameModeActive.value || _isCoolingDown.value || cooldownJob?.isActive == true)
        }
        if (shouldDeactivate) {
            forceDeactivate(context)
        }
    }

    fun isSystemGamePackage(context: Context, packageName: String): Boolean {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return false
        gameCategoryCache[pkg]?.let { return it }

        val info = runCatching {
            context.applicationContext.packageManager.getApplicationInfo(pkg, 0)
        }.getOrNull() ?: return false

        val isCategoryGame = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            info.category == ApplicationInfo.CATEGORY_GAME
        @Suppress("DEPRECATION")
        val isFlagGame = (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        val isGame = isCategoryGame || isFlagGame
        gameCategoryCache[pkg] = isGame
        return isGame
    }

    fun isGamePackage(context: Context, packageName: String): Boolean {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return false
        if (pkg in gameModeExtraPackages) return true
        return isSystemGamePackage(context, pkg)
    }

    fun onForegroundPackageChanged(context: Context, packageName: String) {
        val appContext = context.applicationContext
        ensureSettingsHydratedAsync(appContext)

        if (!gameModeEnabled) {
            forceDeactivate(appContext)
            return
        }

        val pkg = packageName.trim()
        if (pkg.isEmpty()) return

        if (isIgnoredOverlayOrImePackage(appContext, pkg)) {
            return
        }

        if (isGamePackage(appContext, pkg)) {
            val shouldActivateRule: Boolean
            synchronized(stateLock) {
                cooldownJob?.cancel()
                cooldownJob = null
                val wasActiveSame = _isGameModeActive.value && !_isCoolingDown.value && _activeGamePackage.value == pkg
                _isGameModeActive.value = true
                _isCoolingDown.value = false
                _activeGamePackage.value = pkg
                shouldActivateRule = !wasActiveSame || lastAppliedZenState != true
            }
            if (shouldActivateRule) {
                applyZenRuleStateAsync(appContext, active = true)
            }
            syncScreenOffReceiver(appContext)
        } else {
            val shouldStartCooldown: Boolean
            synchronized(stateLock) {
                shouldStartCooldown = _isGameModeActive.value && cooldownJob?.isActive != true
                if (shouldStartCooldown) {
                    _isCoolingDown.value = true
                    cooldownJob = scope.launch {
                        delay(EXIT_COOLDOWN_MS)
                        val shouldDeactivateAfterDelay: Boolean
                        synchronized(stateLock) {
                            cooldownJob = null
                            shouldDeactivateAfterDelay = _isGameModeActive.value
                            if (shouldDeactivateAfterDelay) {
                                _isGameModeActive.value = false
                                _isCoolingDown.value = false
                                _activeGamePackage.value = null
                            }
                        }
                        syncScreenOffReceiver(appContext)
                        if (shouldDeactivateAfterDelay) {
                            setZenRuleStateBlocking(appContext, active = false, createIfMissing = false)
                        }
                    }
                }
            }
        }
    }

    /**
     * Immediately resets Game Mode when the screen turns off, cancelling any pending
     * exit cooldown timer, clearing active state, unregistering the screen-off receiver,
     * and deactivating the app-owned DND [AutomaticZenRule]. No-op if Game Mode is already
     * inactive and no cooldown timer is pending.
     */
    fun resetForScreenOff(context: Context) {
        val appContext = context.applicationContext
        val wasActiveOrPending: Boolean
        synchronized(stateLock) {
            wasActiveOrPending = _isGameModeActive.value || _isCoolingDown.value || cooldownJob?.isActive == true
            cooldownJob?.cancel()
            cooldownJob = null
            if (wasActiveOrPending) {
                _isGameModeActive.value = false
                _isCoolingDown.value = false
                _activeGamePackage.value = null
            }
        }
        syncScreenOffReceiver(appContext)
        if (!wasActiveOrPending) return
        applyZenRuleStateAsync(appContext, active = false, createIfMissing = false, force = true)
    }

    fun forceDeactivate(context: Context) {
        val appContext = context.applicationContext
        synchronized(stateLock) {
            cooldownJob?.cancel()
            cooldownJob = null
            _isGameModeActive.value = false
            _isCoolingDown.value = false
            _activeGamePackage.value = null
        }
        syncScreenOffReceiver(appContext)
        applyZenRuleStateAsync(appContext, active = false, createIfMissing = false, force = true)
    }

    private fun syncScreenOffReceiver(appContext: Context) {
        synchronized(receiverLock) {
            val shouldListen = synchronized(stateLock) {
                _isGameModeActive.value || _isCoolingDown.value || cooldownJob?.isActive == true
            }
            if (shouldListen && !screenOffReceiverRegistered) {
                val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
                runCatching {
                    ContextCompat.registerReceiver(
                        appContext,
                        screenOffReceiver,
                        filter,
                        ContextCompat.RECEIVER_NOT_EXPORTED,
                    )
                    registeredAppContext = appContext
                    screenOffReceiverRegistered = true
                }
            } else if (!shouldListen && screenOffReceiverRegistered) {
                val target = registeredAppContext ?: appContext
                screenOffReceiverRegistered = false
                registeredAppContext = null
                runCatching { target.unregisterReceiver(screenOffReceiver) }
            }
        }
    }

    fun ensureRuleExists(context: Context, preferredRuleId: String? = null): String? {
        val appContext = context.applicationContext
        val nm = notificationManager(appContext) ?: return null
        if (!nm.isNotificationPolicyAccessGranted) return null

        return synchronized(zenLock) {
            if (!preferredRuleId.isNullOrBlank() && storedZenRuleId.isNullOrBlank()) {
                storedZenRuleId = preferredRuleId.trim()
            }
            val existingId = findOrDeduplicateOwnedRuleIdLocked(appContext, nm, storedZenRuleId)
            if (existingId != null) {
                persistRuleIdIfChanged(appContext, existingId)
                return@synchronized existingId
            }

            val newRule = buildZenRule(appContext)
            val createdId = runCatching {
                nm.addAutomaticZenRule(newRule)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@synchronized null

            storedZenRuleId = createdId
            lastAppliedZenState = null
            persistRuleIdIfChanged(appContext, createdId)
            createdId
        }
    }

    fun isNotificationPolicyAccessGranted(context: Context): Boolean {
        val nm = notificationManager(context.applicationContext) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun openNotificationPolicyAccessSettings(context: Context) {
        val flags = if (context !is Activity) Intent.FLAG_ACTIVITY_NEW_TASK else 0
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            if (flags != 0) addFlags(flags)
        }
        runCatching { context.startActivity(intent) }
    }

    fun clearPackageCache(packageName: String? = null) {
        if (packageName.isNullOrBlank()) {
            gameCategoryCache.clear()
        } else {
            gameCategoryCache.remove(packageName.trim())
        }
    }

    private fun ensureSettingsHydratedAsync(appContext: Context) {
        if (settingsSyncedFromPrefs) return
        synchronized(stateLock) {
            if (settingsSyncedFromPrefs || settingsLoadJob?.isActive == true) return
            settingsLoadJob = scope.launch {
                val prefs = runCatching {
                    LauncherPreferencesRepository(appContext).preferencesFlow.first()
                }.getOrNull() ?: return@launch
                updateSettings(
                    context = appContext,
                    enabled = prefs.gameModeEnabled,
                    extraPackages = prefs.gameModeExtraPackages,
                    zenRuleId = prefs.gameModeZenRuleId,
                )
            }
        }
    }

    private fun isIgnoredOverlayOrImePackage(context: Context, packageName: String): Boolean {
        if (packageName == SYSTEM_UI_PACKAGE) return true
        val now = System.currentTimeMillis()
        if (now - imeCacheUpdatedAtMs > IME_CACHE_TTL_MS || cachedImePackages.isEmpty()) {
            val packages = mutableSetOf<String>()
            val imm = runCatching {
                context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            }.getOrNull()
            runCatching {
                imm?.enabledInputMethodList?.forEach { info ->
                    val imePkg = info.packageName?.trim()
                    if (!imePkg.isNullOrEmpty()) packages.add(imePkg)
                }
            }
            runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                    ?.let { ComponentName.unflattenFromString(it)?.packageName }
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
                    ?.let(packages::add)
            }
            cachedImePackages = packages
            imeCacheUpdatedAtMs = now
        }
        return packageName in cachedImePackages
    }

    private fun applyZenRuleStateAsync(
        appContext: Context,
        active: Boolean,
        createIfMissing: Boolean = active,
        force: Boolean = false,
    ) {
        scope.launch {
            setZenRuleStateBlocking(
                appContext = appContext,
                active = active,
                createIfMissing = createIfMissing,
                force = force,
            )
        }
    }

    private fun setZenRuleStateBlocking(
        appContext: Context,
        active: Boolean,
        createIfMissing: Boolean = active,
        force: Boolean = false,
    ) {
        val nm = notificationManager(appContext) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        val ruleId = synchronized(zenLock) {
            if (storedZenRuleId.isNullOrBlank()) {
                storedZenRuleId = runCatching {
                    // Best-effort lookup without overwriting live state.
                    findOrDeduplicateOwnedRuleIdLocked(appContext, nm, null)
                }.getOrNull()
            }
            val resolved = if (createIfMissing) {
                findOrDeduplicateOwnedRuleIdLocked(appContext, nm, storedZenRuleId)
                    ?: runCatching { nm.addAutomaticZenRule(buildZenRule(appContext)) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.also { createdId ->
                            storedZenRuleId = createdId
                            lastAppliedZenState = null
                        }
            } else {
                findOrDeduplicateOwnedRuleIdLocked(appContext, nm, storedZenRuleId)
            }
            if (resolved != null) {
                persistRuleIdIfChanged(appContext, resolved)
            }
            resolved
        } ?: return

        if (!force && lastAppliedZenState == active && storedZenRuleId == ruleId) {
            return
        }

        val condition = Condition(
            conditionUri(appContext),
            RULE_NAME,
            if (active) Condition.STATE_TRUE else Condition.STATE_FALSE,
        )
        val updated = runCatching {
            nm.setAutomaticZenRuleState(ruleId, condition)
            true
        }.getOrDefault(false)

        synchronized(zenLock) {
            if (updated) {
                storedZenRuleId = ruleId
                lastAppliedZenState = active
            } else {
                lastAppliedZenState = null
            }
        }
    }

    private fun findOrDeduplicateOwnedRuleIdLocked(
        appContext: Context,
        nm: NotificationManager,
        preferredId: String?,
    ): String? {
        val ownedRules = runCatching {
            nm.automaticZenRules.entries.filter { (_, rule) ->
                isOwnedByApp(appContext, rule) && rule.name == RULE_NAME
            }
        }.getOrNull().orEmpty()

        val keptEntry = when {
            !preferredId.isNullOrBlank() -> {
                val direct = runCatching { nm.getAutomaticZenRule(preferredId) }.getOrNull()
                if (direct != null && isOwnedByApp(appContext, direct) && direct.name == RULE_NAME) {
                    preferredId to direct
                } else {
                    ownedRules.firstOrNull()?.let { it.key to it.value }
                }
            }
            else -> ownedRules.firstOrNull()?.let { it.key to it.value }
        } ?: return null

        val keptId = keptEntry.first
        ownedRules.forEach { (id, _) ->
            if (id != keptId) {
                runCatching { nm.removeAutomaticZenRule(id) }
            }
        }
        storedZenRuleId = keptId
        return keptId
    }

    private fun isOwnedByApp(appContext: Context, rule: AutomaticZenRule): Boolean {
        val pkg = appContext.packageName
        if (rule.owner?.packageName == pkg) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && rule.configurationActivity?.packageName == pkg) {
            return true
        }
        return false
    }

    private fun buildZenRule(appContext: Context): AutomaticZenRule {
        val uri = conditionUri(appContext)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            AutomaticZenRule(
                RULE_NAME,
                null,
                ComponentName(appContext, MainActivity::class.java),
                uri,
                null,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                true,
            )
        } else {
            AutomaticZenRule(
                RULE_NAME,
                ComponentName(appContext, VeilNotificationListener::class.java),
                uri,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                true,
            )
        }
    }

    private fun conditionUri(appContext: Context): Uri =
        Uri.parse("condition://${appContext.packageName}/$CONDITION_PATH")

    private fun notificationManager(appContext: Context): NotificationManager? =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun persistRuleIdIfChanged(appContext: Context, ruleId: String) {
        val cleaned = ruleId.trim().takeIf(String::isNotEmpty) ?: return
        storedZenRuleId = cleaned
        scope.launch {
            runCatching {
                val repo = LauncherPreferencesRepository(appContext)
                val currentStored = repo.preferencesFlow.first().gameModeZenRuleId
                if (currentStored != cleaned) {
                    repo.setGameModeZenRuleId(cleaned)
                }
            }
        }
    }
}
