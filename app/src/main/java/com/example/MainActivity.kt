package com.example

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.HealthConnectRepository
import com.example.data.SpotifyAppRemoteController
import com.example.data.SpotifyConnectionState
import com.example.data.SystemWidgetProviderUi
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.BuiltInWidgetId
import com.example.model.ContactBubbleThread
import com.example.model.EdgePanelDefaults
import com.example.model.HealthConnectAvailability
import com.example.model.HomeDoubleTapAction
import com.example.model.HomePageDefaults
import com.example.model.LauncherPreferences
import com.example.model.LauncherUiState
import com.example.model.ObsidianWidgetDefaults
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetSettingsTarget
import com.example.model.WidgetSlotConfig
import com.example.service.BackTapDetector
import com.example.service.EdgePanelOverlayService
import com.example.service.VeilAccessibilityService
import com.example.service.VeilNotificationListener
import com.example.service.VeilWallpaperService
import com.example.service.WakeUpAlarmScheduler
import com.example.ui.LauncherViewModel
import com.example.ui.components.BedtimeSpotifySettingsDialog
import com.example.ui.components.QuickControlsDropdown
import com.example.ui.components.QuickReplySpeechInsertion
import com.example.ui.components.VeilWidgetPreviewData
import com.example.ui.components.VeilWidgetSettingsSheet
import com.example.ui.components.WallpaperStyleDialog
import com.example.ui.components.WidgetPickerDialog
import com.example.wallpaper.WallpaperMediaManager
import com.example.ui.screens.AllAppsDrawer
import com.example.ui.screens.FolderEditorDialog
import com.example.ui.screens.HomeAlertActions
import com.example.ui.screens.HomeContactBubbleActions
import com.example.ui.screens.HomeFolderWidgetActions
import com.example.ui.screens.HomeHeaderWidgetActions
import com.example.ui.screens.HomeHealthAndSpotifyActions
import com.example.ui.screens.HomeItemAndFolderActions
import com.example.ui.screens.HomeMediaWeatherActions
import com.example.ui.screens.HomeNavigationActions
import com.example.ui.screens.HomeOrbActions
import com.example.ui.screens.HomePageAndEdgeActions
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeScreenActions
import com.example.ui.screens.HomeScreenSignals
import com.example.ui.screens.IconPackDrawablePickerDialog
import com.example.ui.screens.MultiAppPickerDialog
import com.example.ui.screens.PendingFolderWidgetReplace
import com.example.ui.screens.ReplaceFolderWidgetDialog
import com.example.ui.screens.SettingsAppearanceActions
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.SettingsButtonFolderActions
import com.example.ui.screens.SettingsEdgeAndGestureActions
import com.example.ui.screens.SettingsModesAndHealthActions
import com.example.ui.screens.SettingsNotificationActions
import com.example.ui.screens.SettingsPagesAndBackupActions
import com.example.ui.screens.SettingsSheetActions
import com.example.ui.screens.SettingsSpotifyAlarmActions
import com.example.ui.screens.SettingsSystemSearchActions
import com.example.ui.screens.SingleAppPickerDialog
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMenuDismissController
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveActiveVeilTheme
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilFocusGuard
import java.util.UUID
import kotlinx.coroutines.delay

private data class PendingWidgetBind(
    val appWidgetId: Int,
    val provider: SystemWidgetProviderUi,
    val onBound: (WidgetSlotConfig) -> Unit,
    val onBindFailed: (() -> Unit)? = null,
)

private sealed interface HomeStackPickerTarget {
    data object BuiltInHeader : HomeStackPickerTarget
    data class HeaderWidget(val widgetId: String) : HomeStackPickerTarget
    data class FolderWidget(val folderId: String) : HomeStackPickerTarget
    data class FolderTopWidget(val folderId: String) : HomeStackPickerTarget
    data class FolderReplaceWidget(val folderId: String) : HomeStackPickerTarget
}

class MainActivity : ComponentActivity() {

    companion object {
        private const val REQUEST_CONFIGURE_WIDGET = 9001
        const val ACTION_OPEN_EDGE_PANEL_PICKER = "com.example.ACTION_OPEN_EDGE_PANEL_PICKER"
        const val ACTION_OPEN_QUICK_SEARCH = "com.example.ACTION_OPEN_QUICK_SEARCH"
        const val ACTION_BACK_TAP_TRIGGER = "com.example.ACTION_BACK_TAP_TRIGGER"
        const val EXTRA_BACK_TAP_ACTION = "extra_back_tap_action"
    }

    private val viewModel: LauncherViewModel by viewModels()
    private val menuDismissController = VeilMenuDismissController()
    private val spotifyAppRemoteControllerLazy = lazy {
        SpotifyAppRemoteController(applicationContext)
    }
    private val spotifyAppRemoteController: SpotifyAppRemoteController
        get() = spotifyAppRemoteControllerLazy.value
    private var hasCompletedInitialResume: Boolean = false
    private var isWidgetHostListening: Boolean = false
    private var pendingWidgetBind: PendingWidgetBind? = null
    private var externalLauncherConflictProvider by mutableStateOf<SystemWidgetProviderUi?>(null)
    private var wasPaused: Boolean = false
    private var lastResumedElapsedMs: Long = 0L
    private var homeResumeTick by mutableIntStateOf(0)
    private var homeReturnToDefaultPageTick by mutableIntStateOf(0)
    private var isOnDefaultHomePage: Boolean = true
    private var activeHomePageId: String = HomePageDefaults.DEFAULT_PAGE_ID
    private var adaptiveContrastRefreshTick by mutableIntStateOf(0)
    private var hasOverlayPermission by mutableStateOf(false)
    private var pendingOverlayPermissionReturn: Boolean = false
    private var openEdgePanelPickerRequested by mutableStateOf(false)
    private var showAccessibilityLockDialog by mutableStateOf(false)
    private var showAccessibilityScreenshotDialog by mutableStateOf(false)
    private var showWakeUpAlarmPermissionDialog by mutableStateOf(false)
    private var pendingEnableWakeUpAlarmAfterPermission: Boolean = false
    private var currentLightNavBar: Boolean = false
    private var currentLightStatusBar: Boolean = false
    private var lastAppliedShowStatusBar: Boolean? = null
    private var lastAppliedLightNavBar: Boolean? = null
    private var lastAppliedLightStatusBar: Boolean? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val pending = pendingWidgetBind
        if (pending == null) return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            configureOrCompleteWidget(pending)
        } else {
            viewModel.widgetHost.deleteAppWidgetId(pending.appWidgetId)
            pendingWidgetBind = null
            if (pending.onBindFailed != null) {
                pending.onBindFailed.invoke()
            } else {
                externalLauncherConflictProvider = pending.provider
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            BackTapDetector.recordScreenTouch(SystemClock.elapsedRealtime())
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onLauncherForegroundChanged(true)
        VeilNotificationListener.setLauncherActivityForeground(true)
        if (!isWidgetHostListening) {
            window.decorView.post {
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isWidgetHostListening) {
                    viewModel.widgetHost.startListening()
                    isWidgetHostListening = true
                }
            }
        }
        if (spotifyAppRemoteControllerLazy.isInitialized()) {
            spotifyAppRemoteController.onForegroundStart()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherForegroundChanged(true)
        VeilNotificationListener.setLauncherActivityForeground(true)
        wasPaused = false
        lastResumedElapsedMs = SystemClock.elapsedRealtime()
        val isInitialLaunchResume = !hasCompletedInitialResume
        hasCompletedInitialResume = true

        val performResumeSync = {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                homeResumeTick++
                adaptiveContrastRefreshTick++
                viewModel.refreshNextAlarm()
                viewModel.refreshWeatherIfStale()
                viewModel.refreshLiveWallpaperStatus()
                viewModel.refreshNotificationListenerStatus()
                viewModel.refreshContactsPermission()
                viewModel.refreshLocationPermission()
                viewModel.refreshAdaptiveContrast()
                viewModel.onLauncherResumed()
                viewModel.syncSystemWideStatusBarPolicy()
                val resumeSnapshot = viewModel.uiState.value
                syncSystemBars(
                    showStatusBar = resumeSnapshot.preferences.showSystemBars || resumeSnapshot.shadeStage > 0,
                    useLightNavBar = currentLightNavBar,
                    useLightStatusBar = currentLightStatusBar,
                )

                val canDraw = Settings.canDrawOverlays(this)
                hasOverlayPermission = canDraw
                if (pendingOverlayPermissionReturn) {
                    pendingOverlayPermissionReturn = false
                }
                if (pendingEnableWakeUpAlarmAfterPermission) {
                    pendingEnableWakeUpAlarmAfterPermission = false
                    if (WakeUpAlarmScheduler.canScheduleExactAlarms(this)) {
                        showWakeUpAlarmPermissionDialog = false
                        viewModel.setWakeUpAlarmEnabled(true)
                    }
                }
                syncEdgePanelOverlayService(resumeSnapshot.preferences, canDraw)
                val isBedtimeActive = (resumeSnapshot.adaptiveContrastStatus.isBedtimeOrNightActive &&
                    resumeSnapshot.preferences.bedtimeSpotifyEnabled) ||
                    resumeSnapshot.preferences.isBedtimeSpotifyManualOverrideEnabled
                if (isBedtimeActive || spotifyAppRemoteControllerLazy.isInitialized()) {
                    spotifyAppRemoteController.connectForegroundIfNeeded(
                        activityContext = this,
                        isBedtimeActive = isBedtimeActive,
                    )
                }
            }
        }

        if (isInitialLaunchResume) {
            // Defer non-frame-critical IPC/refresh work until after Frame #0 commits its
            // SurfaceSyncGroup transaction so cold start never hits the 1000ms WMS sync timeout.
            window.decorView.post { performResumeSync() }
        } else {
            performResumeSync()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        VeilNotificationListener.setLauncherActivityForeground(
            hasFocus && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
        )
        if (hasFocus) {
            adaptiveContrastRefreshTick++
            viewModel.refreshAdaptiveContrast()
            val snapshot = viewModel.uiState.value
            syncSystemBars(
                showStatusBar = snapshot.preferences.showSystemBars || snapshot.shadeStage > 0,
                useLightNavBar = currentLightNavBar,
                useLightStatusBar = currentLightStatusBar,
            )
        }
    }

    private fun syncSystemBars(
        showStatusBar: Boolean,
        useLightNavBar: Boolean = currentLightNavBar,
        useLightStatusBar: Boolean = currentLightStatusBar,
    ) {
        currentLightNavBar = useLightNavBar
        currentLightStatusBar = useLightStatusBar

        val statusBarChanged = lastAppliedShowStatusBar != showStatusBar
        val navContrastChanged = lastAppliedLightNavBar != useLightNavBar
        val statusContrastChanged = lastAppliedLightStatusBar != useLightStatusBar
        if (!statusBarChanged && !navContrastChanged && !statusContrastChanged) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (navContrastChanged && Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.navigationBarColor = if (useLightNavBar) {
                AndroidColor.argb(1, 255, 255, 255)
            } else {
                AndroidColor.argb(1, 0, 0, 0)
            }
        }

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (navContrastChanged) {
            controller.isAppearanceLightNavigationBars = useLightNavBar
            lastAppliedLightNavBar = useLightNavBar
        }
        if (statusContrastChanged) {
            controller.isAppearanceLightStatusBars = useLightStatusBar
            lastAppliedLightStatusBar = useLightStatusBar
        }
        if (statusBarChanged) {
            controller.systemBarsBehavior = if (showStatusBar) {
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            } else {
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
            controller.show(WindowInsetsCompat.Type.navigationBars())
            if (showStatusBar) {
                controller.show(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.statusBars())
            }
            lastAppliedShowStatusBar = showStatusBar
        }
    }

    override fun onPause() {
        super.onPause()
        VeilNotificationListener.setLauncherActivityForeground(false)
        wasPaused = true
    }

    override fun onStop() {
        super.onStop()
        viewModel.onLauncherForegroundChanged(false)
        VeilNotificationListener.setLauncherActivityForeground(false)
        if (isWidgetHostListening) {
            viewModel.widgetHost.stopListening()
            isWidgetHostListening = false
        }
        if (spotifyAppRemoteControllerLazy.isInitialized()) {
            spotifyAppRemoteController.disconnect()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
        @Suppress("DEPRECATION")
        val shouldTrimIdleEngines = level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (shouldTrimIdleEngines) {
            VeilWallpaperService.trimIdleEngines(level)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data != null && spotifyAppRemoteController.handleAuthRedirectIntent(this, intent)) {
            setIntent(Intent(intent).apply { data = null })
            return
        }
        if (intent.action == ACTION_OPEN_EDGE_PANEL_PICKER) {
            viewModel.goToHomeScreen()
            openEdgePanelPickerRequested = true
            return
        }
        if (intent.action == ACTION_OPEN_QUICK_SEARCH) {
            viewModel.openQuickSearchOverlay()
            return
        }
        if (intent.action == ACTION_BACK_TAP_TRIGGER) {
            val backTapAction = intent.getStringExtra(EXTRA_BACK_TAP_ACTION)
            if (backTapAction != null) {
                viewModel.handleBackTapUiAction(backTapAction) {
                    showAccessibilityScreenshotDialog = true
                }
            }
            return
        }
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (menuDismissController.isDismissInFlight()) {
                wasPaused = false
                return
            }
            val snapshot = viewModel.uiState.value
            val hasOpenOverlay = menuDismissController.hasActiveOverlays() ||
                snapshot.isDrawerOpen ||
                snapshot.isQuickSearchOpen ||
                snapshot.isSettingsOpen ||
                snapshot.isWallpaperStyleOpen ||
                snapshot.isClockSettingsOpen ||
                snapshot.editingWidgetSettingsTarget != null ||
                snapshot.isEdgePanelOpen ||
                snapshot.isBedtimeSpotifySettingsOpen ||
                snapshot.expandedContactBubbleId != null ||
                snapshot.isOrbNotificationBoxOpen ||
                snapshot.homeFolders.any { it.isExpanded } ||
                snapshot.editingWidgetKey != null ||
                snapshot.shadeStage > 0 ||
                externalLauncherConflictProvider != null ||
                showAccessibilityLockDialog ||
                showAccessibilityScreenshotDialog ||
                showWakeUpAlarmPermissionDialog
            val elapsedSinceResume = SystemClock.elapsedRealtime() - lastResumedElapsedMs
            if (!wasPaused && !hasOpenOverlay && elapsedSinceResume > 450L && isOnDefaultHomePage) {
                viewModel.openDrawer()
            } else if (hasOpenOverlay) {
                // Single idempotent dismissal: dismissAllEvents clears local modal targets
                // and dispatches viewModel.goToHomeScreen() once without re-triggering exit.
                menuDismissController.dismissAll()
                if (!isOnDefaultHomePage) {
                    homeReturnToDefaultPageTick++
                }
            } else if (!isOnDefaultHomePage || wasPaused) {
                homeReturnToDefaultPageTick++
            }
            wasPaused = false
        }
    }

    private fun syncEdgePanelOverlayService(prefs: LauncherPreferences, canDraw: Boolean) {
        val shouldRun = prefs.edgePanelEnabled && canDraw
        val serviceIntent = Intent(this, EdgePanelOverlayService::class.java)
        if (shouldRun) {
            runCatching { ContextCompat.startForegroundService(this, serviceIntent) }
        } else {
            runCatching { stopService(serviceIntent) }
        }
    }

    private fun launchSystemLiveWallpaperChooser() {
        val changeIntent = WallpaperMediaManager.buildLiveWallpaperActivationIntent(this)
        val started = runCatching {
            startActivity(changeIntent)
            true
        }.getOrDefault(false)
        if (!started) {
            val fallbackChooser = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
            runCatching { startActivity(fallbackChooser) }.onFailure {
                launchSystemWallpaperChooser()
            }
        }
    }

    private fun launchSystemWallpaperChooser() {
        val chooserIntent = WallpaperMediaManager.buildFilteredWallpaperChooserIntent(
            context = this,
            chooserTitle = getString(R.string.home_menu_wallpaper_style),
        )
        runCatching {
            startActivity(chooserIntent)
        }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
        }
    }

    private fun lockScreenOrRequestAdmin() {
        if (VeilAccessibilityService.isEnabled(this) && VeilAccessibilityService.lockScreenNow()) {
            return
        }
        showAccessibilityLockDialog = true
    }

    @Deprecated("Required by AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SpotifyAppRemoteController.REQUEST_CODE_AUTH) {
            spotifyAppRemoteController.handleAuthActivityResult(
                activityContext = this,
                resultCode = resultCode,
                data = data,
            )
            return
        }
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val pending = pendingWidgetBind
            pendingWidgetBind = null
            if (pending != null) {
                if (resultCode == Activity.RESULT_OK) {
                    pending.onBound(buildWidgetSlotConfig(pending))
                } else {
                    viewModel.widgetHost.deleteAppWidgetId(pending.appWidgetId)
                    if (pending.onBindFailed != null) {
                        pending.onBindFailed.invoke()
                    } else {
                        externalLauncherConflictProvider = pending.provider
                    }
                }
            }
        }
    }

    private fun startBindSystemWidget(
        provider: SystemWidgetProviderUi,
        onBindFailed: (() -> Unit)? = null,
        onBound: (WidgetSlotConfig) -> Unit,
    ) {
        val host = viewModel.widgetHost
        val appWidgetId = host.allocateAppWidgetId()
        val pending = PendingWidgetBind(
            appWidgetId = appWidgetId,
            provider = provider,
            onBound = onBound,
            onBindFailed = onBindFailed,
        )
        pendingWidgetBind = pending

        if (host.tryBindWidget(appWidgetId, provider.provider, provider.userHandle)) {
            configureOrCompleteWidget(pending)
        } else {
            val bindIntent = host.createBindIntent(appWidgetId, provider.provider, provider.userHandle)
            bindWidgetLauncher.launch(bindIntent)
        }
    }

    private fun configureOrCompleteWidget(pending: PendingWidgetBind) {
        val host = viewModel.widgetHost
        if (host.needsConfiguration(pending.appWidgetId)) {
            val started = runCatching {
                host.appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    pending.appWidgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null,
                )
            }.isSuccess
            if (!started) {
                pendingWidgetBind = null
                pending.onBound(buildWidgetSlotConfig(pending))
            }
        } else {
            pendingWidgetBind = null
            pending.onBound(buildWidgetSlotConfig(pending))
        }
    }

    private fun buildWidgetSlotConfig(pending: PendingWidgetBind): WidgetSlotConfig {
        return WidgetSlotConfig(
            id = "aw_${UUID.randomUUID()}",
            type = WidgetSlotConfig.TYPE_APPWIDGET,
            appWidgetId = pending.appWidgetId,
            label = pending.provider.label,
            minHeightDp = pending.provider.minHeightDp,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setBackgroundDrawableResource(android.R.color.transparent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.argb(1, 0, 0, 0)),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (savedInstanceState == null &&
            intent?.data != null &&
            spotifyAppRemoteController.handleAuthRedirectIntent(this, intent)
        ) {
            setIntent(Intent(intent).apply { data = null })
        }
        if (intent?.action == ACTION_OPEN_EDGE_PANEL_PICKER) {
            openEdgePanelPickerRequested = true
        }
        val initialOpenQuickSearch = intent?.action == ACTION_OPEN_QUICK_SEARCH
        val initialBackTapAction = if (intent?.action == ACTION_BACK_TAP_TRIGGER) {
            intent.getStringExtra(EXTRA_BACK_TAP_ACTION)
        } else {
            null
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            var homeStackPickerTarget by remember { mutableStateOf<HomeStackPickerTarget?>(null) }
            var homeFolderAppsTarget by remember { mutableStateOf<AppFolder?>(null) }
            var homeEditFolderTarget by remember { mutableStateOf<AppFolder?>(null) }
            var renameAppTarget by remember { mutableStateOf<AppItem?>(null) }
            var changeAppIconTarget by remember { mutableStateOf<AppItem?>(null) }
            var pendingHomeFolderReplace by remember { mutableStateOf<PendingFolderWidgetReplace?>(null) }
            var showEdgePanelAppPicker by remember { mutableStateOf(false) }
            var pendingHomeInsertPosDp by remember { mutableStateOf<Pair<Float, Float>?>(null) }
            var pendingHomeInsertPageId by remember { mutableStateOf<String?>(null) }
            var showAddWidgetToHomePicker by remember { mutableStateOf(false) }
            var showAddAppToHomePicker by remember { mutableStateOf(false) }
            var showAddFolderOnHomeDialog by remember { mutableStateOf(false) }
            var showAddFanFolderDialog by remember { mutableStateOf(false) }
            var pendingSpotifyAuthorize by remember { mutableStateOf(false) }
            val spotifyConnectionState = if (
                state.isSettingsOpen ||
                state.isBedtimeSpotifySettingsOpen ||
                spotifyAppRemoteControllerLazy.isInitialized()
            ) {
                spotifyAppRemoteController.connectionState.collectAsStateWithLifecycle().value
            } else {
                com.example.data.SpotifyConnectionState.NOT_AUTHORIZED
            }

            LaunchedEffect(pendingSpotifyAuthorize) {
                if (pendingSpotifyAuthorize) {
                    delay(180L)
                    pendingSpotifyAuthorize = false
                    spotifyAppRemoteController.launchInteractiveAuth(this@MainActivity)
                }
            }

            LaunchedEffect(menuDismissController) {
                menuDismissController.dismissAllEvents.collect {
                    homeStackPickerTarget = null
                    homeFolderAppsTarget = null
                    homeEditFolderTarget = null
                    renameAppTarget = null
                    changeAppIconTarget = null
                    pendingHomeFolderReplace = null
                    showEdgePanelAppPicker = false
                    pendingHomeInsertPageId = null
                    showAddWidgetToHomePicker = false
                    showAddAppToHomePicker = false
                    showAddFolderOnHomeDialog = false
                    showAddFanFolderDialog = false
                    externalLauncherConflictProvider = null
                    showAccessibilityLockDialog = false
                    showAccessibilityScreenshotDialog = false
                    showWakeUpAlarmPermissionDialog = false
                    pendingEnableWakeUpAlarmAfterPermission = false
                    viewModel.goToHomeScreen()
                }
            }

            LaunchedEffect(initialBackTapAction) {
                if (initialBackTapAction != null) {
                    viewModel.handleBackTapUiAction(initialBackTapAction) {
                        showAccessibilityScreenshotDialog = true
                    }
                }
            }

            LaunchedEffect(initialOpenQuickSearch) {
                if (initialOpenQuickSearch) {
                    viewModel.openQuickSearchOverlay()
                }
            }

            LaunchedEffect(Unit) {
                VeilNotificationListener.backTapActionEvents.collect { backTapAction ->
                    viewModel.handleBackTapUiAction(backTapAction) {
                        showAccessibilityScreenshotDialog = true
                    }
                }
            }

            LaunchedEffect(openEdgePanelPickerRequested) {
                if (openEdgePanelPickerRequested) {
                    showEdgePanelAppPicker = true
                    openEdgePanelPickerRequested = false
                }
            }

            LaunchedEffect(
                state.preferences.edgePanelEnabled,
                hasOverlayPermission,
            ) {
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    syncEdgePanelOverlayService(state.preferences, hasOverlayPermission)
                }
            }

            BackHandler(enabled = state.editingWidgetKey != null && !state.isDrawerOpen && !state.isSettingsOpen) {
                menuDismissController.markDismissInFlight()
                viewModel.exitWidgetEditMode()
            }
            BackHandler(
                enabled = state.expandedContactBubbleId != null &&
                    !state.isDrawerOpen &&
                    !state.isSettingsOpen &&
                    state.editingWidgetKey == null &&
                    state.homeFolders.none { it.isExpanded } &&
                    !state.isEdgePanelOpen,
            ) {
                menuDismissController.markDismissInFlight()
                viewModel.collapseContactBubble()
            }
            BackHandler(
                enabled = state.isOrbNotificationBoxOpen &&
                    !state.isDrawerOpen &&
                    !state.isSettingsOpen &&
                    state.editingWidgetKey == null &&
                    state.homeFolders.none { it.isExpanded } &&
                    !state.isEdgePanelOpen,
            ) {
                menuDismissController.markDismissInFlight()
                viewModel.closeOrbNotificationBox()
            }

            val locationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.onLocationPermissionResult(granted)
            }

            val placesLocationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions(),
            ) { results ->
                val granted = results.values.any { it }
                viewModel.onLocationPermissionResult(granted)
            }

            var pendingEnableBubblesAfterContactsGrant by remember { mutableStateOf(false) }
            val contactsPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                val enableBubbles = pendingEnableBubblesAfterContactsGrant
                pendingEnableBubblesAfterContactsGrant = false
                viewModel.onContactsPermissionResult(
                    granted = granted,
                    enableBubblesAfterGrant = enableBubbles,
                )
            }

            var pendingSpeechThreadId by remember { mutableStateOf<String?>(null) }
            var pendingSpeechInsertion by remember { mutableStateOf<QuickReplySpeechInsertion?>(null) }
            var nextSpeechInsertionToken by remember { mutableLongStateOf(0L) }
            val speechRecognizerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                val targetThreadId = pendingSpeechThreadId
                pendingSpeechThreadId = null
                if (targetThreadId != null && result.resultCode == Activity.RESULT_OK) {
                    val spoken = result.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (spoken.isNotEmpty()) {
                        nextSpeechInsertionToken += 1L
                        pendingSpeechInsertion = QuickReplySpeechInsertion(
                            threadId = targetThreadId,
                            text = spoken,
                            token = nextSpeechInsertionToken,
                        )
                    }
                }
            }

            var pendingAttachmentThreadId by rememberSaveable { mutableStateOf<String?>(null) }
            val attachmentPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                val targetThreadId = pendingAttachmentThreadId
                pendingAttachmentThreadId = null
                if (targetThreadId != null && uri != null) {
                    viewModel.selectContactBubbleAttachment(targetThreadId, uri)
                }
            }

            var pendingSmsReply by remember { mutableStateOf<Pair<ContactBubbleThread, String>?>(null) }
            val sendSmsPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                val pending = pendingSmsReply
                pendingSmsReply = null
                if (granted && pending != null) {
                    viewModel.sendContactBubbleReply(pending.first, pending.second)
                } else if (!granted) {
                    runCatching {
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.quick_reply_sms_permission_denied),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }

            val drawerSpeechRecognizerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    val spoken = result.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (spoken.isNotEmpty()) {
                        viewModel.updateDrawerSearchQuery(spoken)
                    }
                }
            }

            val exportBackupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                if (uri != null) {
                    viewModel.exportBackupToUri(uri)
                }
            }

            val importBackupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    viewModel.importBackupFromUri(uri)
                }
            }

            val healthPermissionsLauncher = rememberLauncherForActivityResult(
                contract = PermissionController.createRequestPermissionResultContract(),
            ) { granted ->
                viewModel.onHealthPermissionsResult(granted)
            }

            val launchHealthConnectFlow: () -> Unit = {
                if (state.healthMetrics.availability == HealthConnectAvailability.AVAILABLE) {
                    runCatching {
                        healthPermissionsLauncher.launch(HealthConnectRepository.REQUIRED_PERMISSIONS)
                    }.onFailure {
                        runCatching { startActivity(viewModel.createHealthConnectInstallOrOpenIntent()) }
                    }
                } else {
                    runCatching { startActivity(viewModel.createHealthConnectInstallOrOpenIntent()) }
                }
            }

            val hasExpandedFolder = state.homeFolders.any { it.isExpanded }
            val density = LocalDensity.current
            val folderWindowBlurPx = remember(density) { with(density) { 22.dp.toPx().roundToInt() } }
            val allowFolderWindowBlur = hasExpandedFolder && state.preferences.folderPopupOpacity > 0.02f

            LaunchedEffect(state.preferences.homeWallpaperSpec.updatedAtMs) {
                adaptiveContrastRefreshTick++
            }

            LaunchedEffect(state.statusMessage) {
                val msg = state.statusMessage
                if (msg != null) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearStatusMessage()
                }
            }

            LaunchedEffect(
                state.adaptiveContrastStatus.isBedtimeOrNightActive,
                state.preferences.bedtimeSpotifyEnabled,
                state.preferences.isBedtimeSpotifyManualOverrideEnabled,
            ) {
                if (((state.adaptiveContrastStatus.isBedtimeOrNightActive &&
                        state.preferences.bedtimeSpotifyEnabled) ||
                    state.preferences.isBedtimeSpotifyManualOverrideEnabled) &&
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                ) {
                    spotifyAppRemoteController.connectForegroundIfNeeded(
                        activityContext = this@MainActivity,
                        isBedtimeActive = true,
                    )
                }
            }

            val homeScreenAlpha by animateFloatAsState(
                targetValue = if (state.isDrawerOpen) 0f else 1f,
                animationSpec = tween(durationMillis = 180),
                label = "home_screen_drawer_alpha",
            )

            val vmAdaptive = state.adaptiveContrastStatus
            val adaptiveContrastOverride = remember(vmAdaptive) {
                AdaptiveContrastState(
                    brightnessFraction = vmAdaptive.brightnessFraction,
                    isLowBrightness = vmAdaptive.isLowBrightness,
                    isDimOrBedtime = vmAdaptive.isBedtimeOrNightActive,
                    dimLiftFactor = if (vmAdaptive.isNightOverrideActive) 1.0f else 0f,
                    adaptiveNightContrastEnabled = vmAdaptive.adaptiveNightContrastEnabled,
                    brightnessThresholdPercent = vmAdaptive.thresholdPercent,
                    wallpaperLuminance = vmAdaptive.wallpaperLuminance,
                )
            }

            MyApplicationTheme(
                surfaceStyle = state.preferences.surfaceStyle,
                adaptiveNightContrastEnabled = state.preferences.adaptiveNightContrastEnabled,
                adaptiveContrastBrightnessThresholdPercent = state.preferences.adaptiveContrastBrightnessThresholdPercent,
                globalFontFamily = state.preferences.globalFontFamily,
                globalFontScale = state.preferences.globalFontScale,
                useAmbientWidgetText = state.preferences.useAmbientWidgetText,
                ambientWidgetTextOpacity = state.preferences.ambientWidgetTextOpacity,
                useAmbientOrbSmoke = state.preferences.useAmbientOrbSmoke,
                externalRefreshSignal = adaptiveContrastRefreshTick,
                adaptiveContrastOverride = adaptiveContrastOverride,
                wallpaperSamplerOverride = viewModel.wallpaperLuminanceSampler,
            ) {
                val isLightWallpaper = LocalIsLightWallpaper.current
                val wallpaperTint = LocalWallpaperTint.current
                val adaptiveContrast = LocalAdaptiveContrast.current
                val resolvedVeilTheme = remember(
                    state.preferences.activeThemeId,
                    state.preferences.customThemes,
                    state.preferences.activeThemeMasterEdits,
                    state.preferences.folderPopupOpacity,
                    state.preferences.clockGlassOpacity,
                    adaptiveContrast.wallpaperLuminance,
                    wallpaperTint,
                ) {
                    resolveActiveVeilTheme(
                        preferences = state.preferences,
                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                        wallpaperAccentArgb = wallpaperTint.toArgb().toLong() and 0xFFFFFFFFL,
                    )
                }
                val edgePanelWindowBlurPx = remember(
                    state.isEdgePanelOpen,
                    resolvedVeilTheme,
                    adaptiveContrast,
                    density,
                ) {
                    if (!state.isEdgePanelOpen) {
                        0
                    } else {
                        val safeBlurDp = resolveVeilSurfaceVisuals(
                            theme = resolvedVeilTheme,
                            tier = VeilSurfaceTier.ELEVATED,
                            componentKey = VeilComponentKeys.EDGE_DRAWER,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        ).safeBlurRadiusDp
                        if (safeBlurDp > 0.5f) with(density) { safeBlurDp.dp.toPx().roundToInt() } else 0
                    }
                }
                val targetWindowBlurPx = when {
                    allowFolderWindowBlur -> folderWindowBlurPx
                    edgePanelWindowBlurPx > 0 -> edgePanelWindowBlurPx
                    else -> 0
                }
                val animatedWindowBlurPx by animateIntAsState(
                    targetValue = targetWindowBlurPx,
                    animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing),
                    label = "window_backdrop_blur_px",
                )
                var lastAppliedWindowBlurPx by remember { mutableIntStateOf(0) }
                LaunchedEffect(animatedWindowBlurPx) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        animatedWindowBlurPx != lastAppliedWindowBlurPx
                    ) {
                        lastAppliedWindowBlurPx = animatedWindowBlurPx
                        runCatching {
                            window.setBackgroundBlurRadius(animatedWindowBlurPx)
                        }
                    }
                }
                val hasDarkSurfaceAtBottom = state.isDrawerOpen ||
                    state.isSettingsOpen ||
                    state.isClockSettingsOpen ||
                    state.isWallpaperStyleOpen ||
                    state.isEdgePanelOpen ||
                    state.shadeStage > 0 ||
                    hasExpandedFolder
                val useLightNavBar = isLightWallpaper && !adaptiveContrast.isOverrideActive && !hasDarkSurfaceAtBottom
                val useLightStatusBar = isLightWallpaper && !hasDarkSurfaceAtBottom
                LaunchedEffect(
                    state.preferences.showSystemBars,
                    state.shadeStage,
                    useLightNavBar,
                    useLightStatusBar,
                ) {
                    syncSystemBars(
                        showStatusBar = state.preferences.showSystemBars || state.shadeStage > 0,
                        useLightNavBar = useLightNavBar,
                        useLightStatusBar = useLightStatusBar,
                    )
                }
                CompositionLocalProvider(
                    LocalVeilMenuDismissController provides menuDismissController,
                    LocalVeilTheme provides resolvedVeilTheme,
                ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding(),
                        )
                    },
                ) { _ ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LauncherHomeHost(
                            state = state,
                            homeScreenAlpha = homeScreenAlpha,
                            onRequestWeatherPermission = {
                                locationPermissionLauncher.launch(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            },
                            onOpenAddWidgetAtPosition = { x, y, pageId ->
                                pendingHomeInsertPosDp = x to y
                                pendingHomeInsertPageId = pageId
                                showAddWidgetToHomePicker = true
                            },
                            onOpenAddAppAtPosition = { x, y ->
                                pendingHomeInsertPosDp = x to y
                                showAddAppToHomePicker = true
                            },
                            onOpenAddFolderAtPosition = { x, y ->
                                pendingHomeInsertPosDp = x to y
                                showAddFolderOnHomeDialog = true
                            },
                            onHomeStackPickerTargetChange = { homeStackPickerTarget = it },
                            onRenameAppTargetChange = { renameAppTarget = it },
                            onChangeAppIconTargetChange = { changeAppIconTarget = it },
                            onHomeEditFolderTargetChange = { homeEditFolderTarget = it },
                            onHomeFolderAppsTargetChange = { homeFolderAppsTarget = it },
                            onShowEdgePanelAppPickerChange = { showEdgePanelAppPicker = it },
                            onLaunchContactBubbleAttachment = { bubble ->
                                pendingAttachmentThreadId = bubble.threadId
                                runCatching {
                                    attachmentPickerLauncher.launch(arrayOf("*/*"))
                                }.onFailure {
                                    pendingAttachmentThreadId = null
                                    viewModel.showStatusMessage(
                                        getString(R.string.quick_reply_attach_failed),
                                    )
                                }
                            },
                            onLaunchContactBubbleVoice = { bubble ->
                                pendingSpeechThreadId = bubble.threadId
                                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                    )
                                    putExtra(
                                        RecognizerIntent.EXTRA_PROMPT,
                                        getString(R.string.quick_reply_speech_prompt),
                                    )
                                }
                                runCatching {
                                    speechRecognizerLauncher.launch(speechIntent)
                                }.onFailure {
                                    pendingSpeechThreadId = null
                                    viewModel.showStatusMessage(
                                        getString(R.string.quick_reply_speech_unavailable),
                                    )
                                }
                            },
                            pendingContactBubbleSpeechInsertion = pendingSpeechInsertion,
                            onConsumeContactBubbleSpeechInsertion = { token ->
                                if (pendingSpeechInsertion?.token == token) {
                                    pendingSpeechInsertion = null
                                }
                            },
                            onSendContactBubbleReply = { bubble, rawMessage ->
                                if (viewModel.hasValidRemoteInput(bubble) ||
                                    viewModel.hasPendingAttachment(bubble.threadId)
                                ) {
                                    viewModel.sendContactBubbleReply(bubble, rawMessage)
                                } else if (ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.SEND_SMS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                ) {
                                    viewModel.sendContactBubbleReply(bubble, rawMessage)
                                } else {
                                    pendingSmsReply = bubble to rawMessage
                                    sendSmsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                                }
                            },
                            onConnectHealthConnect = launchHealthConnectFlow,
                        )

                        LauncherQuickControlsHost(state = state)

                        val launchDrawerVoiceSearch: () -> Unit = {
                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(
                                    RecognizerIntent.EXTRA_PROMPT,
                                    getString(R.string.drawer_voice_search_prompt),
                                )
                            }
                            runCatching {
                                drawerSpeechRecognizerLauncher.launch(speechIntent)
                            }.onFailure {
                                viewModel.showStatusMessage(
                                    getString(R.string.drawer_voice_search_unavailable),
                                )
                            }
                        }

                        LauncherDrawerAndSearchHost(
                            state = state,
                            onRequestContactsPermission = {
                                pendingEnableBubblesAfterContactsGrant = false
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            onVoiceSearchClick = launchDrawerVoiceSearch,
                            onRenameAppTargetChange = { renameAppTarget = it },
                            onChangeAppIconTargetChange = { changeAppIconTarget = it },
                        )

                        LauncherSettingsHost(
                            state = state,
                            spotifyConnectionState = spotifyConnectionState,
                            onAuthorizeSpotify = {
                                pendingSpotifyAuthorize = true
                            },
                            onToggleQuickReplyBubbles = { enabled ->
                                if (enabled && !state.hasContactsPermission) {
                                    pendingEnableBubblesAfterContactsGrant = true
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                } else {
                                    viewModel.setQuickReplyBubblesEnabled(enabled)
                                }
                            },
                            onRequestContactsPermission = {
                                pendingEnableBubblesAfterContactsGrant = true
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            onRequestPlacesLocationPermission = {
                                placesLocationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            },
                            onCreateFanFolder = { showAddFanFolderDialog = true },
                            onEditFanFolder = { folder -> homeEditFolderTarget = folder },
                            onExportBackup = {
                                exportBackupLauncher.launch("veil-launcher-backup.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                        )

                        LauncherWallpaperAndWidgetDialogs(
                            state = state,
                            homeStackPickerTarget = homeStackPickerTarget,
                            onHomeStackPickerTargetChange = { homeStackPickerTarget = it },
                            pendingHomeFolderReplace = pendingHomeFolderReplace,
                            onPendingHomeFolderReplaceChange = { pendingHomeFolderReplace = it },
                            pendingHomeInsertPosDp = pendingHomeInsertPosDp,
                            pendingHomeInsertPageId = pendingHomeInsertPageId,
                            showAddWidgetToHomePicker = showAddWidgetToHomePicker,
                            onShowAddWidgetToHomePickerChange = { showAddWidgetToHomePicker = it },
                            onRequestWeatherPermission = {
                                placesLocationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            },
                        )

                        LauncherFolderAndUtilityDialogs(
                            state = state,
                            homeFolderAppsTarget = homeFolderAppsTarget,
                            onHomeFolderAppsTargetChange = { homeFolderAppsTarget = it },
                            homeEditFolderTarget = homeEditFolderTarget,
                            onHomeEditFolderTargetChange = { homeEditFolderTarget = it },
                            renameAppTarget = renameAppTarget,
                            onRenameAppTargetChange = { renameAppTarget = it },
                            changeAppIconTarget = changeAppIconTarget,
                            onChangeAppIconTargetChange = { changeAppIconTarget = it },
                            pendingHomeFolderReplace = pendingHomeFolderReplace,
                            onPendingHomeFolderReplaceChange = { pendingHomeFolderReplace = it },
                            showEdgePanelAppPicker = showEdgePanelAppPicker,
                            onShowEdgePanelAppPickerChange = { showEdgePanelAppPicker = it },
                            pendingHomeInsertPosDp = pendingHomeInsertPosDp,
                            showAddAppToHomePicker = showAddAppToHomePicker,
                            onShowAddAppToHomePickerChange = { showAddAppToHomePicker = it },
                            showAddFolderOnHomeDialog = showAddFolderOnHomeDialog,
                            onShowAddFolderOnHomeDialogChange = { showAddFolderOnHomeDialog = it },
                            showAddFanFolderDialog = showAddFanFolderDialog,
                            onShowAddFanFolderDialogChange = { showAddFanFolderDialog = it },
                            onRequestContactsPermission = {
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            spotifyConnectionState = spotifyConnectionState,
                            onAuthorizeSpotify = {
                                pendingSpotifyAuthorize = true
                            },
                        )
                    }
                }
                }
            }
        }
    }

    private fun requestOverlayPermissionIfNeeded(enabled: Boolean) {
        if (enabled) {
            val canDraw = Settings.canDrawOverlays(this)
            hasOverlayPermission = canDraw
            if (!canDraw) {
                pendingOverlayPermissionReturn = true
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                )
                runCatching { startActivity(permIntent) }
            }
        } else {
            pendingOverlayPermissionReturn = false
        }
    }

    @Composable
    private fun LauncherHomeHost(
        state: LauncherUiState,
        homeScreenAlpha: Float,
        onRequestWeatherPermission: () -> Unit,
        onOpenAddWidgetAtPosition: (Float, Float, String) -> Unit,
        onOpenAddAppAtPosition: (Float, Float) -> Unit,
        onOpenAddFolderAtPosition: (Float, Float) -> Unit,
        onHomeStackPickerTargetChange: (HomeStackPickerTarget?) -> Unit,
        onRenameAppTargetChange: (AppItem?) -> Unit,
        onChangeAppIconTargetChange: (AppItem?) -> Unit,
        onHomeEditFolderTargetChange: (AppFolder?) -> Unit,
        onHomeFolderAppsTargetChange: (AppFolder?) -> Unit,
        onShowEdgePanelAppPickerChange: (Boolean) -> Unit,
        onLaunchContactBubbleAttachment: (ContactBubbleThread) -> Unit,
        onLaunchContactBubbleVoice: (ContactBubbleThread) -> Unit,
        pendingContactBubbleSpeechInsertion: QuickReplySpeechInsertion?,
        onConsumeContactBubbleSpeechInsertion: (Long) -> Unit,
        onSendContactBubbleReply: (ContactBubbleThread, String) -> Unit,
        onConnectHealthConnect: () -> Unit,
    ) {
        HomeScreen(
            state = state,
            widgetHost = viewModel.widgetHost,
            actions = HomeScreenActions(
                navigation = HomeNavigationActions(
                    onLaunchApp = viewModel::launchApp,
                    onToggleFolder = viewModel::toggleFolder,
                    onCollapseAllFolders = viewModel::collapseAllFolders,
                    onOpenDrawer = viewModel::openDrawer,
                    onOpenQuickSearch = viewModel::openQuickSearchOverlay,
                    onSwipeDown = viewModel::onHomeSwipeDown,
                    onDoubleTapEmptySpace = {
                        when (state.preferences.homeDoubleTapAction) {
                            HomeDoubleTapAction.LOCK_SCREEN -> lockScreenOrRequestAdmin()
                            HomeDoubleTapAction.APP_DRAWER -> viewModel.openDrawer()
                            HomeDoubleTapAction.QUICK_SETTINGS -> viewModel.openQuickSettingsPanel()
                            HomeDoubleTapAction.NONE -> Unit
                        }
                    },
                    onOpenSettings = { viewModel.openSettings() },
                    onOpenButtonSettings = {
                        viewModel.openSettings(com.example.ui.screens.SettingsGroupId.ACTION_BUTTON)
                    },
                    onOpenClockSettings = viewModel::openClockSettings,
                    onOpenWidgetSettings = viewModel::openWidgetSettings,
                    onOpenAddWidgetAtPosition = onOpenAddWidgetAtPosition,
                    onOpenAddAppAtPosition = onOpenAddAppAtPosition,
                    onOpenAddFolderAtPosition = onOpenAddFolderAtPosition,
                    onOpenWallpaperAndStyle = viewModel::openWallpaperStyle,
                ),
                orb = HomeOrbActions(
                    onTapDualButton = viewModel::launchPrimaryOrOpenSettings,
                    onDoubleTapDualButton = viewModel::launchDoubleTapOrOpenSettings,
                    onSwipeUpButton = viewModel::launchSecondaryOrOpenSettings,
                    onSwipeLeftButton = viewModel::launchButtonSwipeLeftOrOpenSettings,
                    onSwipeDownButton = viewModel::launchButtonSwipeDownOrOpenSettings,
                    onSwipeRightButton = viewModel::launchButtonSwipeRightOrOpenSettings,
                    onSetActionButtonPosition = viewModel::setActionButtonPosition,
                    onSetMiniSearchOrbPosition = viewModel::setMiniSearchOrbPosition,
                    onSetBedtimeSpotifyOrbPosition = viewModel::setBedtimeSpotifyOrbPosition,
                ),
                mediaWeather = HomeMediaWeatherActions(
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = viewModel::openWeatherApp,
                    onOpenMusicApp = viewModel::openMusicApp,
                    onMediaRewind15 = viewModel::mediaRewind15,
                    onMediaPlayPause = viewModel::mediaPlayPause,
                    onMediaFastForward15 = viewModel::mediaFastForward15,
                    onMediaSeekTo = viewModel::mediaSeekTo,
                    onDismissMusicPlayer = viewModel::dismissHomeMediaCard,
                    onStopAndCloseMusicPlayer = viewModel::stopAndCloseHomeMediaCard,
                    onSetMusicPlayerPosition = viewModel::setMusicPlayerPosition,
                    onOpenNotificationAccessSettings = viewModel::openNotificationListenerSettings,
                    onDismissNotificationAccessPrompt = viewModel::dismissNotificationAccessPrompt,
                ),
                headerWidgets = HomeHeaderWidgetActions(
                    onEnterWidgetEditMode = viewModel::enterWidgetEditMode,
                    onExitWidgetEditMode = viewModel::exitWidgetEditMode,
                    onCommitBuiltInHeaderTransform = viewModel::setBuiltInHeaderTransform,
                    onSetBuiltInStackable = viewModel::setBuiltInHeaderStackable,
                    onRequestAddBuiltInStackPage = {
                        onHomeStackPickerTargetChange(HomeStackPickerTarget.BuiltInHeader)
                    },
                    onRemoveDisplayedBuiltInHeaderPage = viewModel::removeDisplayedBuiltInHeaderPage,
                    onUpdateHeaderWidgetLayout = viewModel::updateHeaderWidgetLayout,
                    onMoveWidgetToPage = viewModel::moveWidgetToPage,
                    onSetHeaderWidgetStackable = viewModel::setHeaderWidgetStackable,
                    onRequestAddHeaderStackPage = { widgetId ->
                        onHomeStackPickerTargetChange(HomeStackPickerTarget.HeaderWidget(widgetId))
                    },
                    onRemoveHeaderStackPage = viewModel::removePageFromHeaderWidget,
                    onMergeHeaderWidgets = viewModel::mergeHeaderWidgets,
                    onRemoveDisplayedHeaderWidget = viewModel::removeDisplayedHeaderWidget,
                    onUpdateHeaderObsidianModules = viewModel::updateHeaderObsidianModules,
                    onUpdateBuiltInHeaderStackObsidianModules = viewModel::updateBuiltInHeaderStackObsidianModules,
                    onUpdateHeaderObsidianCalendarViewMode = viewModel::updateHeaderObsidianCalendarViewMode,
                    onUpdateBuiltInHeaderStackObsidianCalendarViewMode = viewModel::updateBuiltInHeaderStackObsidianCalendarViewMode,
                ),
                folderWidgets = HomeFolderWidgetActions(
                    onUpdateFolderWidgetLayout = viewModel::updateFolderWidgetLayout,
                    onSetFolderWidgetStackable = viewModel::setFolderWidgetStackable,
                    onRequestAddFolderStackPage = { folderId ->
                        onHomeStackPickerTargetChange(HomeStackPickerTarget.FolderWidget(folderId))
                    },
                    onRemoveFolderStackPage = viewModel::removePageFromFolderWidget,
                    onClearFolderWidget = { folderId ->
                        viewModel.setFolderTopWidget(folderId, null)
                    },
                    onUpdateFolderObsidianModules = viewModel::updateFolderObsidianModules,
                    onUpdateFolderObsidianCalendarViewMode = viewModel::updateFolderObsidianCalendarViewMode,
                ),
                alerts = HomeAlertActions(
                    onDismissAlert = viewModel::dismissAppAlert,
                    onClearFolderAlerts = viewModel::clearAlertsForFolder,
                    onClearRadialFanNotifications = viewModel::clearRadialFanNotifications,
                    onClearRadialFanAlertItems = viewModel::clearRadialFanAlertItems,
                    onOpenRadialFanNotification = viewModel::openRadialFanNotification,
                    onCloseOrbNotificationBox = viewModel::closeOrbNotificationBox,
                    onOpenOrbNotification = viewModel::openOrbNotification,
                    onDismissOrbNotificationItems = viewModel::dismissOrbNotificationItems,
                    onDismissAllOrbNotifications = viewModel::dismissAllOrbNotifications,
                    onOpenPinnedContactQuickReply = viewModel::openPinnedContactQuickReply,
                ),
                items = HomeItemAndFolderActions(
                    onSetFavoriteAppPosition = viewModel::setFavoriteAppPosition,
                    onRemoveFavoriteApp = { app ->
                        viewModel.removeFavoriteApp(app.componentKey)
                    },
                    onRenameApp = onRenameAppTargetChange,
                    onChangeAppIcon = onChangeAppIconTargetChange,
                    onSetFolderPosition = viewModel::setFolderPosition,
                    onStartReorderFolderApps = viewModel::startReorderFolderApps,
                    onStopReorderFolderApps = viewModel::stopReorderFolderApps,
                    onCommitFolderOrder = viewModel::reorderFolderApps,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onRequestEditFolder = onHomeEditFolderTargetChange,
                    onRequestEditFolderApps = onHomeFolderAppsTargetChange,
                    onRequestAddFolderWidget = { folder ->
                        val top = folder.topWidget
                        onHomeStackPickerTargetChange(
                            if (top != null && top.resolvedPages().size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                                HomeStackPickerTarget.FolderWidget(folder.id)
                            } else {
                                HomeStackPickerTarget.FolderTopWidget(folder.id)
                            },
                        )
                    },
                    onRequestReplaceFolderWidget = { folder ->
                        onHomeStackPickerTargetChange(HomeStackPickerTarget.FolderReplaceWidget(folder.id))
                    },
                    onRemoveAppFromFolder = { folderId, app ->
                        viewModel.removeAppFromFolder(folderId, app.componentKey)
                    },
                    onDeleteFolder = viewModel::deleteFolder,
                    onAbsorbFolderToRadialFan = viewModel::absorbFolderIntoRadialFan,
                    onMoveFolderToDesktop = viewModel::moveFolderToDesktop,
                ),
                pagesAndEdge = HomePageAndEdgeActions(
                    onActivePageChanged = { pageId, isDefault ->
                        activeHomePageId = pageId
                        isOnDefaultHomePage = isDefault
                        viewModel.setActiveHomePageId(pageId)
                    },
                    onAddPage = { viewModel.addPage() },
                    onRemovePage = viewModel::removePage,
                    onSetDefaultPage = viewModel::setDefaultPage,
                    onOpenEdgePanel = viewModel::openEdgePanel,
                    onCloseEdgePanel = viewModel::closeEdgePanel,
                    onRequestManageEdgePanelApps = {
                        onShowEdgePanelAppPickerChange(true)
                    },
                    onRemoveEdgePanelApp = viewModel::removeEdgePanelApp,
                    onReorderEdgePanelApps = viewModel::reorderEdgePanelApps,
                    onClearEdgePanelApps = viewModel::clearEdgePanelApps,
                ),
                bubbles = HomeContactBubbleActions(
                    onTapContactBubble = { bubble ->
                        viewModel.toggleExpandContactBubble(bubble.threadId)
                    },
                    onCollapseContactBubble = viewModel::collapseContactBubble,
                    onSwipeLeftContactBubble = viewModel::swipeLeftContactBubble,
                    onSwipeRightContactBubble = viewModel::swipeRightContactBubble,
                    onPersistContactBubbleAnchor = viewModel::setQuickReplyAnchorPosition,
                    onLaunchContactBubbleAttachment = onLaunchContactBubbleAttachment,
                    onClearContactBubbleAttachment = viewModel::clearContactBubbleAttachment,
                    onLaunchContactBubbleVoice = onLaunchContactBubbleVoice,
                    onConsumeContactBubbleSpeechInsertion = onConsumeContactBubbleSpeechInsertion,
                    onSendContactBubbleReply = onSendContactBubbleReply,
                    onOpenContactBubbleConversation = viewModel::openContactBubbleConversation,
                ),
                healthAndSpotify = HomeHealthAndSpotifyActions(
                    onPersistHealthEdgePillPosition = viewModel::setHealthEdgePillPosition,
                    onRefreshHealthMetrics = viewModel::refreshHealthMetrics,
                    onRefreshHealthMetricsIfStale = viewModel::refreshHealthMetricsIfStale,
                    onConnectHealthConnect = onConnectHealthConnect,
                    onQuickTapBedtimeSpotify = {
                        val defaultPlaylist = viewModel.resolveDefaultSpotifySleepPlaylist()
                        if (defaultPlaylist != null) {
                            spotifyAppRemoteController.playPlaylist(
                                activityContext = this@MainActivity,
                                spotifyUri = defaultPlaylist.spotifyUri,
                                playlistName = defaultPlaylist.name,
                            )
                        } else {
                            viewModel.showStatusMessage(getString(R.string.bedtime_spotify_no_playlists_hint))
                            viewModel.openBedtimeSpotifySettings()
                        }
                    },
                    onPlayBedtimeSpotifyPlaylist = { playlist ->
                        spotifyAppRemoteController.playPlaylist(
                            activityContext = this@MainActivity,
                            spotifyUri = playlist.spotifyUri,
                            playlistName = playlist.name,
                        )
                    },
                    onOpenBedtimeSpotifySettings = viewModel::openBedtimeSpotifySettings,
                    onDismissBedtimeSpotifyForSession = viewModel::dismissBedtimeSpotifyForSession,
                ),
            ),
            modifier = Modifier.graphicsLayer { alpha = homeScreenAlpha },
            signals = HomeScreenSignals(
                homeResumeSignal = homeResumeTick,
                homePageResetSignal = homeReturnToDefaultPageTick,
                isSystemEdgeOverlayActive = hasOverlayPermission,
                pendingContactBubbleSpeechInsertion = pendingContactBubbleSpeechInsertion,
            ),
        )
    }

    @Composable
    private fun LauncherQuickControlsHost(
        state: LauncherUiState,
    ) {
        QuickControlsDropdown(
            stage = state.shadeStage,
            timeText = state.timeText,
            dateText = state.dateText,
            batteryPercent = state.batteryPercent,
            isCharging = state.isCharging,
            musicPlayback = state.musicPlayback,
            musicApp = state.musicApp,
            activeAlerts = state.activeAlerts,
            notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
            hasNotificationListenerAccess = state.hasNotificationListenerAccess,
            onOpenNotificationAccessSettings = viewModel::openNotificationListenerSettings,
            onExtendSecondStage = viewModel::onHomeSwipeDown,
            onCollapseStep = viewModel::collapseShadeStep,
            onDismiss = viewModel::closeShade,
            onOpenAlertApp = viewModel::launchApp,
            onDismissAlert = viewModel::dismissAppAlert,
            onClearAllAlerts = viewModel::clearAllAlerts,
            onOpenMusicApp = viewModel::openMusicApp,
            onMediaRewind15 = viewModel::mediaRewind15,
            onMediaPlayPause = viewModel::mediaPlayPause,
            onMediaFastForward15 = viewModel::mediaFastForward15,
            onMediaSeekTo = viewModel::mediaSeekTo,
        )
    }

    @Composable
    private fun LauncherDrawerAndSearchHost(
        state: LauncherUiState,
        onRequestContactsPermission: () -> Unit,
        onVoiceSearchClick: () -> Unit,
        onRenameAppTargetChange: (AppItem?) -> Unit,
        onChangeAppIconTargetChange: (AppItem?) -> Unit,
    ) {
        AllAppsDrawer(
            isOpen = state.isDrawerOpen,
            appsLoadState = state.appsLoadState,
            searchQuery = state.drawerSearchQuery,
            profileFilter = state.drawerProfileFilter,
            hasWorkProfile = state.hasWorkProfile,
            favoriteKeys = state.preferences.favoriteAppKeys.toSet(),
            showNotificationDots = state.preferences.notificationsEnabled,
            unreadAppKeys = state.unreadBadgeKeys,
            menuIconScale = state.preferences.menuIconScale,
            useMonochromeIcons = state.preferences.useMonochromeIcons,
            appPackIcons = state.appPackIcons,
            folders = state.preferences.folders,
            autoOpenKeyboard = state.preferences.autoOpenDrawerKeyboard,
            popupLayout = state.preferences.folderPopupLayout,
            showAppNames = state.preferences.drawerShowAppNames,
            sectionTopOffsetDp = state.preferences.folderSectionOffsetDp,
            appIconColorArgb = state.preferences.appIconColorArgb,
            labelFontColorArgb = state.preferences.labelFontColorArgb,
            hasContactsPermission = state.hasContactsPermission,
            deviceContacts = state.deviceContacts,
            placePredictions = state.placePredictions,
            onRequestContactsPermission = onRequestContactsPermission,
            onSearchQueryChange = viewModel::updateDrawerSearchQuery,
            onProfileFilterChange = viewModel::updateDrawerProfileFilter,
            onVoiceSearchClick = onVoiceSearchClick,
            onLaunchApp = viewModel::launchApp,
            onToggleFavorite = viewModel::toggleFavorite,
            onDismissAlert = viewModel::dismissAppAlert,
            onRenameApp = onRenameAppTargetChange,
            onChangeAppIcon = onChangeAppIconTargetChange,
            onAddAppToFolder = viewModel::addAppToFolder,
            onRemoveAppFromFolder = viewModel::removeAppFromFolder,
            onOpenAppInfo = viewModel::openAppInfo,
            onUninstallApp = viewModel::uninstallApp,
            onClose = viewModel::goToHomeScreen,
            onExitAnimationComplete = viewModel::clearDrawerSearchAfterClose,
        )

        com.example.ui.screens.QuickSearchOverlay(
            isOpen = state.isQuickSearchOpen,
            appsLoadState = state.appsLoadState,
            searchQuery = state.drawerSearchQuery,
            showNotificationDots = state.preferences.notificationsEnabled,
            unreadAppKeys = state.unreadBadgeKeys,
            useMonochromeIcons = state.preferences.useMonochromeIcons,
            appPackIcons = state.appPackIcons,
            appIconColorArgb = state.preferences.appIconColorArgb,
            labelFontColorArgb = state.preferences.labelFontColorArgb,
            hasContactsPermission = state.hasContactsPermission,
            deviceContacts = state.deviceContacts,
            placePredictions = state.placePredictions,
            onSearchQueryChange = viewModel::updateDrawerSearchQuery,
            onVoiceSearchClick = onVoiceSearchClick,
            onLaunchApp = viewModel::launchApp,
            onClose = viewModel::closeQuickSearchOverlay,
            onExitAnimationComplete = viewModel::clearDrawerSearchAfterClose,
        )
    }

    @Composable
    private fun LauncherSettingsHost(
        state: LauncherUiState,
        spotifyConnectionState: SpotifyConnectionState,
        onAuthorizeSpotify: () -> Unit,
        onToggleQuickReplyBubbles: (Boolean) -> Unit,
        onRequestContactsPermission: () -> Unit,
        onRequestPlacesLocationPermission: () -> Unit,
        onCreateFanFolder: () -> Unit,
        onEditFanFolder: (AppFolder) -> Unit,
        onExportBackup: () -> Unit,
        onImportBackup: () -> Unit,
    ) {
        SettingsBottomSheet(
            state = state,
            spotifyConnectionState = spotifyConnectionState,
            actions = SettingsSheetActions(
                onDismiss = viewModel::goToHomeScreen,
                onExitAnimationComplete = viewModel::clearSettingsTransientStateAfterClose,
                appearance = SettingsAppearanceActions(
                    onSetShowFolderLabels = viewModel::setShowFolderLabels,
                    onSetHideDesktopFolders = viewModel::setHideDesktopFolders,
                    onSetFolderPopupShowLabels = viewModel::setFolderPopupShowLabels,
                    onSetDrawerShowAppNames = viewModel::setDrawerShowAppNames,
                    onSetMenuIconScale = viewModel::setMenuIconScale,
                    onSetIconStyle = viewModel::setIconStyle,
                    onSelectFilledColorIconStyle = viewModel::setFilledColorIconStyle,
                    onSelectVeilGlassIconStyle = viewModel::setVeilGlassIconStyle,
                    onSetGlobalFolderColorArgb = viewModel::setGlobalFolderColorArgb,
                    onOpenWallpaperStylesAndThemes = viewModel::openWallpaperStyle,
                ),
                spotifyAlarm = SettingsSpotifyAlarmActions(
                    onSetBedtimeSpotifyEnabled = viewModel::setBedtimeSpotifyEnabled,
                    onSetBedtimeSpotifyManualOverrideEnabled = viewModel::setBedtimeSpotifyManualOverrideEnabled,
                    onSetBedtimeSpotifyPlaylistSlot = { slotIndex, name, urlOrUri, setAsDefault ->
                        viewModel.setBedtimeSpotifyPlaylistSlot(
                            slotIndex = slotIndex,
                            name = name,
                            rawUrlOrUri = urlOrUri,
                            setAsDefault = setAsDefault,
                        )
                    },
                    onClearBedtimeSpotifyPlaylistSlot = viewModel::clearBedtimeSpotifyPlaylistSlot,
                    onSwapBedtimeSpotifyPlaylistSlots = viewModel::swapBedtimeSpotifyPlaylistSlots,
                    onMoveBedtimeSpotifyOrbOnHome = viewModel::requestMoveBedtimeSpotifyOrb,
                    onResetBedtimeSpotifyOrbPosition = viewModel::resetBedtimeSpotifyOrbPosition,
                    onAuthorizeSpotify = onAuthorizeSpotify,
                    onToggleWakeUpAlarm = { enabled ->
                        if (!enabled) {
                            pendingEnableWakeUpAlarmAfterPermission = false
                            viewModel.setWakeUpAlarmEnabled(false)
                        } else if (WakeUpAlarmScheduler.canScheduleExactAlarms(this@MainActivity)) {
                            viewModel.setWakeUpAlarmEnabled(true)
                        } else {
                            pendingEnableWakeUpAlarmAfterPermission = true
                            showWakeUpAlarmPermissionDialog = true
                        }
                    },
                ),
                notifications = SettingsNotificationActions(
                    onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                    onSetAppBubbleNotificationBoxEnabled = viewModel::setAppBubbleNotificationBoxEnabled,
                    onSetNotificationPreviewPrivacy = viewModel::setNotificationPreviewPrivacy,
                    onToggleQuickReplyBubbles = onToggleQuickReplyBubbles,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onSetQuickReplyAllowedFilter = viewModel::setQuickReplyAllowedFilter,
                    onSetQuickReplySelectedContactKeys = viewModel::setQuickReplySelectedContactKeys,
                    onRefreshContacts = viewModel::refreshContacts,
                    onOpenNotificationAccessSettings = viewModel::openNotificationListenerSettings,
                ),
                systemSearch = SettingsSystemSearchActions(
                    onSetShowSystemBars = viewModel::setShowSystemBars,
                    onSetAutoOpenDrawerKeyboard = viewModel::setAutoOpenDrawerKeyboard,
                    onSetGooglePlacesApiKey = viewModel::setGooglePlacesApiKey,
                    onSetPlacesUseLocationBias = viewModel::setPlacesUseLocationBias,
                    onRequestPlacesLocationPermission = onRequestPlacesLocationPermission,
                ),
                buttonFolder = SettingsButtonFolderActions(
                    onSetPrimaryButtonApp = viewModel::setPrimaryButtonApp,
                    onSetDoubleTapButtonApp = viewModel::setDoubleTapButtonApp,
                    onSetSecondaryButtonApp = viewModel::setSecondaryButtonApp,
                    onSetButtonSwipeLeftApp = viewModel::setButtonSwipeLeftApp,
                    onSetButtonSwipeDownApp = viewModel::setButtonSwipeDownApp,
                    onSetButtonSwipeRightApp = viewModel::setButtonSwipeRightApp,
                    onCreateFanFolder = onCreateFanFolder,
                    onEditFanFolder = onEditFanFolder,
                    onMoveFolderToDesktop = viewModel::moveFolderToDesktop,
                    onReorderFanFolders = viewModel::reorderFolders,
                    onMoveActionButtonOnHome = viewModel::requestMoveActionButton,
                    onResetActionButtonPosition = {
                        viewModel.setActionButtonPosition(1.0f, 1.0f)
                    },
                    onSetActionButtonHapticEnabled = viewModel::setActionButtonHapticEnabled,
                    onSetOrbNotificationsOnSingleTap = viewModel::setOrbNotificationsOnSingleTap,
                    onSetMiniSearchOrbEnabled = { enabled ->
                        viewModel.setMiniSearchOrbEnabled(enabled)
                        requestOverlayPermissionIfNeeded(enabled)
                    },
                    onSetRadialTierSlideDistanceDp = viewModel::setRadialTierSlideDistanceDp,
                ),
                edgeGesture = SettingsEdgeAndGestureActions(
                    onSetEdgePanelEnabled = { enabled ->
                        viewModel.setEdgePanelEnabled(enabled)
                        requestOverlayPermissionIfNeeded(enabled)
                    },
                    onSetEdgePanelHandleWidthDp = viewModel::setEdgePanelHandleWidthDp,
                    onSetEdgePanelHandleHeightFraction = viewModel::setEdgePanelHandleHeightFraction,
                    onSetEdgePanelHandleOffsetYFraction = viewModel::setEdgePanelHandleOffsetYFraction,
                    onSetEdgePanelApps = viewModel::setEdgePanelApps,
                    onSetHomeDoubleTapAction = viewModel::setHomeDoubleTapAction,
                    onSetBackTapEnabled = viewModel::setBackTapEnabled,
                    onSetBackTapTolerance = viewModel::setBackTapTolerance,
                    onSetBackTapDoubleProfile = viewModel::setBackTapDoubleProfile,
                    onSetBackTapTripleProfile = viewModel::setBackTapTripleProfile,
                    onSetBackTapDoubleAction = viewModel::setBackTapDoubleAction,
                    onSetBackTapDoubleAppPackage = viewModel::setBackTapDoubleAppPackage,
                    onSetBackTapTripleAction = viewModel::setBackTapTripleAction,
                    onSetBackTapTripleAppPackage = viewModel::setBackTapTripleAppPackage,
                    onSetBackTapHapticEnabled = viewModel::setBackTapHapticEnabled,
                ),
                modesHealth = SettingsModesAndHealthActions(
                    onSetMediaZenEnabled = viewModel::setMediaZenEnabled,
                    onSetMediaZenTriggerOnBluetooth = viewModel::setMediaZenTriggerOnBluetooth,
                    onToggleMediaZenPackage = viewModel::toggleMediaZenPackage,
                    onToggleMediaZenExcludedBluetoothDevice = viewModel::toggleMediaZenExcludedBluetoothDevice,
                    onEnsureMediaZenRuleRegistered = viewModel::ensureMediaZenRuleRegistered,
                    onSetGameModeEnabled = viewModel::setGameModeEnabled,
                    onSetGameModeExtraPackages = viewModel::setGameModeExtraPackages,
                    onEnsureGameModeRuleRegistered = viewModel::ensureGameModeRuleRegistered,
                    onSetHealthEdgePillEnabled = viewModel::setHealthEdgePillEnabled,
                    onToggleHealthMetric = viewModel::toggleHealthMetric,
                    onSetHealthStepGoal = viewModel::setHealthStepGoal,
                    onSetHealthCalorieGoal = viewModel::setHealthCalorieGoal,
                ),
                pagesBackup = SettingsPagesAndBackupActions(
                    onAddHomePage = { viewModel.addPage() },
                    onRemoveHomePage = viewModel::removePage,
                    onSetDefaultHomePage = viewModel::setDefaultPage,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                ),
            ),
        )
    }

    @Composable
    private fun LauncherWallpaperAndWidgetDialogs(
        state: LauncherUiState,
        homeStackPickerTarget: HomeStackPickerTarget?,
        onHomeStackPickerTargetChange: (HomeStackPickerTarget?) -> Unit,
        pendingHomeFolderReplace: PendingFolderWidgetReplace?,
        onPendingHomeFolderReplaceChange: (PendingFolderWidgetReplace?) -> Unit,
        pendingHomeInsertPosDp: Pair<Float, Float>?,
        pendingHomeInsertPageId: String?,
        showAddWidgetToHomePicker: Boolean,
        onShowAddWidgetToHomePickerChange: (Boolean) -> Unit,
        onRequestWeatherPermission: () -> Unit,
    ) {
        WallpaperStyleDialog(
            visible = state.isWallpaperStyleOpen,
            homeSpec = state.preferences.homeWallpaperSpec,
            lockSpec = state.preferences.lockWallpaperSpec,
            hubState = state.preferences.wallpaperHubState,
            weatherState = state.weatherState,
            useFahrenheit = state.preferences.useFahrenheit,
            pendingDraft = state.pendingWallpaperDraft,
            isVeilLiveWallpaperActive = state.isVeilLiveWallpaperActive,
            isBusy = state.isWallpaperBusy,
            onPickPhotoUris = viewModel::pickPhotosForWallpaper,
            onAppendPhotoUris = viewModel::appendPhotosToCollection,
            onSelectSavedPhotos = viewModel::selectSavedPhotos,
            onSelectPhotoFromCollection = viewModel::selectPhotoFromCollection,
            onRemovePhotoFromCollection = viewModel::removePhotoFromCollection,
            onShufflePhotos = viewModel::shufflePhotoCollection,
            onClearSavedPhotos = viewModel::clearSavedUploadedPhotos,
            onPickVideoUri = viewModel::pickVideoForWallpaper,
            onPickVideoUris = viewModel::pickVideosForWallpaper,
            onAppendVideoUris = viewModel::appendVideosToCollection,
            onSelectSavedVideos = viewModel::selectSavedVideos,
            onSelectVideoFromCollection = viewModel::selectVideoFromCollection,
            onRemoveVideoFromCollection = viewModel::removeVideoFromCollection,
            onShuffleVideos = viewModel::shuffleVideoCollection,
            onClearSavedVideos = viewModel::clearSavedUploadedVideos,
            onPickDirectSlotMedia = { target, uri ->
                viewModel.pickDirectMediaForSlot(target, uri) {
                    launchSystemLiveWallpaperChooser()
                }
            },
            onSetPhotoShuffleTarget = viewModel::setPhotoShuffleTarget,
            onSetVideoShuffleTarget = viewModel::setVideoShuffleTarget,
            onSetDayNightSplitPercent = viewModel::setDayNightSplitPercent,
            onSetTwilightOffsetMinutes = viewModel::setTwilightOffsetMinutes,
            dynamicWeatherEffectsEnabled = state.preferences.dynamicWeatherWallpaperEnabled,
            onToggleDynamicWeatherEffects = viewModel::setDynamicWeatherWallpaperEnabled,
            onCyclePreviewWeather = viewModel::cyclePreviewWeatherMode,
            onCyclePreviewLight = viewModel::cyclePreviewLightMode,
            onRequestWeatherPermission = onRequestWeatherPermission,
            onToggleDraftFitMode = viewModel::togglePendingWallpaperFitMode,
            onApplyDraft = { target ->
                viewModel.applyPendingWallpaper(target) {
                    launchSystemLiveWallpaperChooser()
                }
            },
            onDiscardDraft = viewModel::discardPendingWallpaperDraft,
            onClearSlot = viewModel::clearWallpaperSlot,
            onActivateSystemLiveWallpaper = {
                launchSystemLiveWallpaperChooser()
            },
            onOpenSystemWallpaperChooser = {
                launchSystemWallpaperChooser()
            },
            onDismiss = viewModel::closeWallpaperStyle,
            activeTheme = LocalVeilTheme.current,
            activeThemeId = state.preferences.activeThemeId,
            customThemes = state.preferences.customThemes,
            activeThemeMasterEdits = state.preferences.activeThemeMasterEdits,
            onSelectVeilTheme = viewModel::selectVeilTheme,
            onSaveCustomTheme = viewModel::saveCustomTheme,
            onDeleteCustomTheme = viewModel::deleteCustomTheme,
            onUpdateMasterThemeEdits = viewModel::updateActiveThemeMasterEdits,
            onRestoreDefaultTheme = viewModel::restoreDefaultTheme,
            globalFontFamily = state.preferences.globalFontFamily,
            globalFontScale = state.preferences.globalFontScale,
            globalSurfaceOpacity = state.preferences.folderPopupOpacity,
            useAmbientWidgetText = state.preferences.useAmbientWidgetText,
            ambientWidgetTextOpacity = state.preferences.ambientWidgetTextOpacity,
            useAmbientOrbSmoke = state.preferences.useAmbientOrbSmoke,
            onSetGlobalFontFamily = viewModel::setGlobalFontFamily,
            onSetGlobalFontScale = viewModel::setGlobalFontScale,
            onSetGlobalSurfaceOpacity = viewModel::setFolderPopupOpacity,
            onSetUseAmbientWidgetText = viewModel::setUseAmbientWidgetText,
            onSetAmbientWidgetTextOpacity = viewModel::setAmbientWidgetTextOpacity,
            onSetUseAmbientOrbSmoke = viewModel::setUseAmbientOrbSmoke,
        )

        val veilWidgetPreviewData = remember(
            state.timeText,
            state.dateText,
            state.weekdayShortText,
            state.weekdayFullText,
            state.shortDateText,
            state.ordinalDateText,
            state.nextAlarmText,
            state.batteryPercent,
            state.isCharging,
            state.weatherState,
            state.preferences.useFahrenheit,
            state.preferences.showWeatherCityName,
        ) {
            VeilWidgetPreviewData(
                timeText = state.timeText,
                dateText = state.dateText,
                weekdayShortText = state.weekdayShortText,
                weekdayFullText = state.weekdayFullText,
                shortDateText = state.shortDateText,
                ordinalDateText = state.ordinalDateText,
                nextAlarmText = state.nextAlarmText,
                batteryPercent = state.batteryPercent,
                isCharging = state.isCharging,
                weatherState = state.weatherState,
                useFahrenheit = state.preferences.useFahrenheit,
                showWeatherCityName = state.preferences.showWeatherCityName,
            )
        }

        when (val target = homeStackPickerTarget) {
            HomeStackPickerTarget.BuiltInHeader -> {
                val providers = remember { viewModel.loadSystemWidgetProviders() }
                WidgetPickerDialog(
                    systemProviders = providers,
                    allowClear = false,
                    previewData = veilWidgetPreviewData,
                    onSelectBuiltIn = { builtInId, label, clockStyleId ->
                        viewModel.addPageToBuiltInHeader(
                            createBuiltInSlot(
                                id = "bihs_${UUID.randomUUID()}",
                                builtInId = builtInId,
                                label = label,
                                clockStyleId = clockStyleId,
                            ),
                        )
                        onHomeStackPickerTargetChange(null)
                    },
                    onSelectSystemProvider = { provider ->
                        onHomeStackPickerTargetChange(null)
                        startBindSystemWidget(provider) { slot ->
                            viewModel.addPageToBuiltInHeader(slot)
                        }
                    },
                    onClear = { onHomeStackPickerTargetChange(null) },
                    onDismiss = { onHomeStackPickerTargetChange(null) },
                )
            }

            is HomeStackPickerTarget.HeaderWidget -> {
                val providers = remember { viewModel.loadSystemWidgetProviders() }
                WidgetPickerDialog(
                    systemProviders = providers,
                    allowClear = false,
                    previewData = veilWidgetPreviewData,
                    onSelectBuiltIn = { builtInId, label, clockStyleId ->
                        viewModel.addPageToHeaderWidget(
                            target.widgetId,
                            createBuiltInSlot(
                                id = "ws_${UUID.randomUUID()}",
                                builtInId = builtInId,
                                label = label,
                                clockStyleId = clockStyleId,
                            ),
                        )
                        onHomeStackPickerTargetChange(null)
                    },
                    onSelectSystemProvider = { provider ->
                        val widgetId = target.widgetId
                        onHomeStackPickerTargetChange(null)
                        startBindSystemWidget(provider) { slot ->
                            viewModel.addPageToHeaderWidget(widgetId, slot)
                        }
                    },
                    onClear = { onHomeStackPickerTargetChange(null) },
                    onDismiss = { onHomeStackPickerTargetChange(null) },
                )
            }

            is HomeStackPickerTarget.FolderWidget -> {
                val providers = remember { viewModel.loadSystemWidgetProviders() }
                val existingFolder = state.preferences.folders.firstOrNull { it.id == target.folderId }
                val isStackFull = (existingFolder?.topWidget?.resolvedPages()?.size ?: 0) >=
                    WidgetSlotConfig.MAX_FOLDER_STACK_SIZE
                WidgetPickerDialog(
                    systemProviders = providers,
                    allowClear = false,
                    previewData = veilWidgetPreviewData,
                    onSelectBuiltIn = { builtInId, label, clockStyleId ->
                        onHomeStackPickerTargetChange(null)
                        if (viewModel.hasWidgetConflictOnHome(builtInId, null) || isStackFull) {
                            onPendingHomeFolderReplaceChange(
                                PendingFolderWidgetReplace(
                                    folderId = target.folderId,
                                    builtInId = builtInId,
                                    builtInLabel = label,
                                    clockStyleId = clockStyleId,
                                ),
                            )
                        } else {
                            viewModel.addPageToFolderWidget(
                                target.folderId,
                                createBuiltInSlot(
                                    id = "fws_${UUID.randomUUID()}",
                                    builtInId = builtInId,
                                    label = label,
                                    clockStyleId = clockStyleId,
                                    pageId = existingFolder?.pageId ?: activeHomePageId,
                                ),
                            )
                        }
                    },
                    onSelectSystemProvider = { provider ->
                        val folderId = target.folderId
                        onHomeStackPickerTargetChange(null)
                        if (viewModel.hasWidgetConflictOnHome(null, provider.provider) || isStackFull) {
                            onPendingHomeFolderReplaceChange(
                                PendingFolderWidgetReplace(
                                    folderId = folderId,
                                    provider = provider,
                                ),
                            )
                        } else {
                            startBindSystemWidget(provider) { slot ->
                                viewModel.addPageToFolderWidget(folderId, slot)
                            }
                        }
                    },
                    onClear = { onHomeStackPickerTargetChange(null) },
                    onDismiss = { onHomeStackPickerTargetChange(null) },
                )
            }

            is HomeStackPickerTarget.FolderTopWidget -> {
                val providers = remember { viewModel.loadSystemWidgetProviders() }
                val existingFolder = state.preferences.folders.firstOrNull { it.id == target.folderId }
                WidgetPickerDialog(
                    systemProviders = providers,
                    allowClear = existingFolder?.topWidget != null,
                    previewData = veilWidgetPreviewData,
                    onSelectBuiltIn = { builtInId, label, clockStyleId ->
                        onHomeStackPickerTargetChange(null)
                        if (viewModel.hasWidgetConflictOnHome(builtInId, null)) {
                            onPendingHomeFolderReplaceChange(
                                PendingFolderWidgetReplace(
                                    folderId = target.folderId,
                                    builtInId = builtInId,
                                    builtInLabel = label,
                                    clockStyleId = clockStyleId,
                                ),
                            )
                        } else {
                            viewModel.setFolderTopWidget(
                                target.folderId,
                                createBuiltInSlot(
                                    id = "fw_${UUID.randomUUID()}",
                                    builtInId = builtInId,
                                    label = label,
                                    clockStyleId = clockStyleId,
                                    pageId = existingFolder?.pageId ?: activeHomePageId,
                                ),
                            )
                        }
                    },
                    onSelectSystemProvider = { provider ->
                        val folderId = target.folderId
                        onHomeStackPickerTargetChange(null)
                        if (viewModel.hasWidgetConflictOnHome(null, provider.provider)) {
                            onPendingHomeFolderReplaceChange(
                                PendingFolderWidgetReplace(
                                    folderId = folderId,
                                    provider = provider,
                                ),
                            )
                        } else {
                            startBindSystemWidget(provider) { slot ->
                                viewModel.setFolderTopWidget(folderId, slot)
                            }
                        }
                    },
                    onClear = {
                        viewModel.setFolderTopWidget(target.folderId, null)
                        onHomeStackPickerTargetChange(null)
                    },
                    onDismiss = { onHomeStackPickerTargetChange(null) },
                )
            }

            is HomeStackPickerTarget.FolderReplaceWidget -> {
                val providers = remember { viewModel.loadSystemWidgetProviders() }
                val existingFolder = state.preferences.folders.firstOrNull { it.id == target.folderId }
                WidgetPickerDialog(
                    systemProviders = providers,
                    allowClear = existingFolder?.topWidget != null,
                    previewData = veilWidgetPreviewData,
                    onSelectBuiltIn = { builtInId, label, clockStyleId ->
                        viewModel.replaceHomeConflictsAndSetFolderWidget(
                            folderId = target.folderId,
                            newWidget = createBuiltInSlot(
                                id = "fw_${UUID.randomUUID()}",
                                builtInId = builtInId,
                                label = label,
                                clockStyleId = clockStyleId,
                                pageId = existingFolder?.pageId ?: activeHomePageId,
                            ),
                            builtInId = builtInId,
                            providerComponent = null,
                        )
                        onHomeStackPickerTargetChange(null)
                    },
                    onSelectSystemProvider = { provider ->
                        val folderId = target.folderId
                        onHomeStackPickerTargetChange(null)
                        startBindSystemWidget(provider) { slot ->
                            viewModel.replaceHomeConflictsAndSetFolderWidget(
                                folderId = folderId,
                                newWidget = slot,
                                builtInId = null,
                                providerComponent = provider.provider,
                            )
                        }
                    },
                    onClear = {
                        viewModel.setFolderTopWidget(target.folderId, null)
                        onHomeStackPickerTargetChange(null)
                    },
                    onDismiss = { onHomeStackPickerTargetChange(null) },
                )
            }

            null -> Unit
        }

        VeilWidgetSettingsSheet(
            target = state.editingWidgetSettingsTarget,
            state = state,
            onUpdateStyle = viewModel::updateEditingWidgetStyle,
            onSetShowWeatherCityName = viewModel::setShowWeatherCityName,
            onSetShowWeatherTopScrim = viewModel::setShowWeatherTopScrim,
            onSetObsidianAccentColorArgb = viewModel::setObsidianAccentColorArgb,
            onSetObsidianSurfaceMode = viewModel::setObsidianSurfaceMode,
            onSetObsidianCustomDarknessAlpha = viewModel::setObsidianCustomDarknessAlpha,
            onSetObsidianFontMode = viewModel::setObsidianFontMode,
            onDismiss = viewModel::closeWidgetSettings,
        )

        if (showAddWidgetToHomePicker) {
            val providers = remember { viewModel.loadSystemWidgetProviders() }
            val (ox, oy) = pendingHomeInsertPosDp ?: (0f to 220f)
            val targetPageId = pendingHomeInsertPageId ?: activeHomePageId
            WidgetPickerDialog(
                systemProviders = providers,
                allowClear = false,
                previewData = veilWidgetPreviewData,
                obsidianGlobalStyle = state.preferences.toObsidianGlobalStyle(),
                onSelectBuiltIn = { builtInId, label, clockStyleId ->
                    onShowAddWidgetToHomePickerChange(false)
                    viewModel.addHeaderBuiltInWidget(
                        builtInId = builtInId,
                        label = label,
                        offsetXdp = ox,
                        offsetYdp = oy,
                        clockStyleId = clockStyleId,
                        targetPageId = targetPageId,
                    )
                },
                onSelectSystemProvider = { provider ->
                    onShowAddWidgetToHomePickerChange(false)
                    startBindSystemWidget(provider) { slot ->
                        viewModel.addHeaderAppWidget(
                            appWidgetId = slot.appWidgetId,
                            label = slot.label,
                            minHeightDp = slot.minHeightDp,
                            offsetXdp = ox,
                            offsetYdp = oy,
                            targetPageId = targetPageId,
                        )
                    }
                },
                onClear = { onShowAddWidgetToHomePickerChange(false) },
                onDismiss = { onShowAddWidgetToHomePickerChange(false) },
            )
        }

        val pendingReplace = pendingHomeFolderReplace
        if (pendingReplace != null) {
            val targetFolderPageId = state.preferences.folders
                .firstOrNull { it.id == pendingReplace.folderId }
                ?.pageId
                ?: activeHomePageId
            ReplaceFolderWidgetDialog(
                onConfirmReplace = {
                    onPendingHomeFolderReplaceChange(null)
                    if (pendingReplace.builtInId != null) {
                        viewModel.replaceHomeConflictsAndSetFolderWidget(
                            folderId = pendingReplace.folderId,
                            newWidget = createBuiltInSlot(
                                id = "fw_${UUID.randomUUID()}",
                                builtInId = pendingReplace.builtInId,
                                label = pendingReplace.builtInLabel.orEmpty(),
                                clockStyleId = pendingReplace.clockStyleId,
                                pageId = targetFolderPageId,
                            ),
                            builtInId = pendingReplace.builtInId,
                            providerComponent = null,
                        )
                    } else if (pendingReplace.provider != null) {
                        startBindSystemWidget(pendingReplace.provider) { slot ->
                            viewModel.replaceHomeConflictsAndSetFolderWidget(
                                folderId = pendingReplace.folderId,
                                newWidget = slot,
                                builtInId = null,
                                providerComponent = pendingReplace.provider.provider,
                            )
                        }
                    }
                },
                onDismiss = { onPendingHomeFolderReplaceChange(null) },
            )
        }
    }

    @Composable
    private fun LauncherFolderAndUtilityDialogs(
        state: LauncherUiState,
        homeFolderAppsTarget: AppFolder?,
        onHomeFolderAppsTargetChange: (AppFolder?) -> Unit,
        homeEditFolderTarget: AppFolder?,
        onHomeEditFolderTargetChange: (AppFolder?) -> Unit,
        renameAppTarget: AppItem?,
        onRenameAppTargetChange: (AppItem?) -> Unit,
        changeAppIconTarget: AppItem?,
        onChangeAppIconTargetChange: (AppItem?) -> Unit,
        pendingHomeFolderReplace: PendingFolderWidgetReplace?,
        onPendingHomeFolderReplaceChange: (PendingFolderWidgetReplace?) -> Unit,
        showEdgePanelAppPicker: Boolean,
        onShowEdgePanelAppPickerChange: (Boolean) -> Unit,
        pendingHomeInsertPosDp: Pair<Float, Float>?,
        showAddAppToHomePicker: Boolean,
        onShowAddAppToHomePickerChange: (Boolean) -> Unit,
        showAddFolderOnHomeDialog: Boolean,
        onShowAddFolderOnHomeDialogChange: (Boolean) -> Unit,
        showAddFanFolderDialog: Boolean,
        onShowAddFanFolderDialogChange: (Boolean) -> Unit,
        onRequestContactsPermission: () -> Unit,
        spotifyConnectionState: SpotifyConnectionState,
        onAuthorizeSpotify: () -> Unit,
    ) {
        val targetFolder = homeFolderAppsTarget
        if (targetFolder != null) {
            val allApps = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            val otherFolderAppKeys = remember(state.preferences.folders, targetFolder.id) {
                state.preferences.folders
                    .asSequence()
                    .filter { it.id != targetFolder.id }
                    .flatMap { it.appKeys.asSequence() }
                    .toSet()
            }
            MultiAppPickerDialog(
                title = stringResource(R.string.picker_folder_apps_title, targetFolder.name),
                allApps = allApps,
                initialSelected = targetFolder.appKeys,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                showReorder = false,
                enableFolderFilterToggle = true,
                otherFolderAppKeys = otherFolderAppKeys,
                onDismiss = { onHomeFolderAppsTargetChange(null) },
                onSave = { selected ->
                    viewModel.saveFolder(targetFolder.copy(appKeys = selected))
                    onHomeFolderAppsTargetChange(null)
                },
            )
        }

        val editFolder = homeEditFolderTarget
        if (editFolder != null) {
            val allApps = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            val otherFolderAppKeys = remember(state.preferences.folders, editFolder.id) {
                state.preferences.folders
                    .asSequence()
                    .filter { it.id != editFolder.id }
                    .flatMap { it.appKeys.asSequence() }
                    .toSet()
            }
            FolderEditorDialog(
                existing = editFolder,
                allApps = allApps,
                otherFolderAppKeys = otherFolderAppKeys,
                installedIconPacks = state.installedIconPacks,
                defaultIconPackPackage = state.preferences.iconPackPackage,
                globalFolderColorArgb = state.preferences.globalFolderColorArgb,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
                appPackIcons = state.appPackIcons,
                loadPackDrawableNames = viewModel::loadPackDrawableNames,
                loadPackDrawableBitmap = viewModel::loadPackDrawableBitmap,
                systemWidgetProviders = viewModel::loadSystemWidgetProviders,
                hasWidgetConflictOnHome = viewModel::hasWidgetConflictOnHome,
                onClearHomeWidgetConflicts = viewModel::clearHomeWidgetConflicts,
                onBindSystemWidget = { provider, onBound ->
                    startBindSystemWidget(provider, onBound = onBound)
                },
                deviceContacts = state.deviceContacts,
                hasContactsPermission = state.hasContactsPermission,
                onRequestContactsPermission = onRequestContactsPermission,
                onDismiss = { onHomeEditFolderTargetChange(null) },
                onSave = { updated ->
                    viewModel.saveFolder(updated)
                    onHomeEditFolderTargetChange(null)
                },
            )
        }

        if (showEdgePanelAppPicker) {
            val allApps = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            MultiAppPickerDialog(
                title = stringResource(R.string.picker_edge_panel_title),
                allApps = allApps,
                initialSelected = state.preferences.edgePanelAppKeys,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                maxSelectionCount = EdgePanelDefaults.MAX_APPS,
                onDismiss = { onShowEdgePanelAppPickerChange(false) },
                onSave = { selected ->
                    viewModel.setEdgePanelApps(selected)
                    onShowEdgePanelAppPickerChange(false)
                },
            )
        }

        if (showAddAppToHomePicker) {
            val allApps = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            val (ox, oy) = pendingHomeInsertPosDp ?: (0f to 240f)
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_add_app_home_title),
                allApps = allApps,
                selectedKey = null,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { onShowAddAppToHomePickerChange(false) },
                onSelect = { key ->
                    if (key != null) {
                        viewModel.addFavoriteApp(key, ox, oy)
                    }
                    onShowAddAppToHomePickerChange(false)
                },
            )
        }

        if (showAddFolderOnHomeDialog) {
            val allApps = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            val otherFolderAppKeys = remember(state.preferences.folders) {
                state.preferences.folders
                    .asSequence()
                    .flatMap { it.appKeys.asSequence() }
                    .toSet()
            }
            FolderEditorDialog(
                existing = null,
                allApps = allApps,
                otherFolderAppKeys = otherFolderAppKeys,
                installedIconPacks = state.installedIconPacks,
                defaultIconPackPackage = state.preferences.iconPackPackage,
                globalFolderColorArgb = state.preferences.globalFolderColorArgb,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
                appPackIcons = state.appPackIcons,
                loadPackDrawableNames = viewModel::loadPackDrawableNames,
                loadPackDrawableBitmap = viewModel::loadPackDrawableBitmap,
                systemWidgetProviders = viewModel::loadSystemWidgetProviders,
                hasWidgetConflictOnHome = viewModel::hasWidgetConflictOnHome,
                onClearHomeWidgetConflicts = viewModel::clearHomeWidgetConflicts,
                onBindSystemWidget = { provider, onBound ->
                    startBindSystemWidget(provider, onBound = onBound)
                },
                deviceContacts = state.deviceContacts,
                hasContactsPermission = state.hasContactsPermission,
                onRequestContactsPermission = onRequestContactsPermission,
                onDismiss = { onShowAddFolderOnHomeDialogChange(false) },
                onSave = { created ->
                    val (ox, oy) = pendingHomeInsertPosDp ?: (null to null)
                    viewModel.saveFolder(
                        created.copy(
                            offsetXdp = ox,
                            offsetYdp = oy,
                            showOnDesktop = true,
                            showInRadialFan = false,
                        ),
                    )
                    onShowAddFolderOnHomeDialogChange(false)
                },
            )
        }

        if (showAddFanFolderDialog) {
            val allApps = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            val otherFolderAppKeys = remember(state.preferences.folders) {
                state.preferences.folders
                    .asSequence()
                    .flatMap { it.appKeys.asSequence() }
                    .toSet()
            }
            FolderEditorDialog(
                existing = null,
                allApps = allApps,
                otherFolderAppKeys = otherFolderAppKeys,
                installedIconPacks = state.installedIconPacks,
                defaultIconPackPackage = state.preferences.iconPackPackage,
                globalFolderColorArgb = state.preferences.globalFolderColorArgb,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
                appPackIcons = state.appPackIcons,
                loadPackDrawableNames = viewModel::loadPackDrawableNames,
                loadPackDrawableBitmap = viewModel::loadPackDrawableBitmap,
                systemWidgetProviders = viewModel::loadSystemWidgetProviders,
                hasWidgetConflictOnHome = viewModel::hasWidgetConflictOnHome,
                onClearHomeWidgetConflicts = viewModel::clearHomeWidgetConflicts,
                onBindSystemWidget = { provider, onBound ->
                    startBindSystemWidget(provider, onBound = onBound)
                },
                deviceContacts = state.deviceContacts,
                hasContactsPermission = state.hasContactsPermission,
                onRequestContactsPermission = onRequestContactsPermission,
                onDismiss = { onShowAddFanFolderDialogChange(false) },
                onSave = { created ->
                    viewModel.saveFolder(
                        created.copy(
                            showOnDesktop = false,
                            showInRadialFan = true,
                        ),
                    )
                    onShowAddFanFolderDialogChange(false)
                },
            )
        }

        val renameTarget = renameAppTarget
        if (renameTarget != null) {
            RenameAppDialog(
                app = renameTarget,
                onSave = { newLabel ->
                    viewModel.renameApp(renameTarget.componentKey, newLabel)
                    onRenameAppTargetChange(null)
                },
                onReset = {
                    viewModel.renameApp(renameTarget.componentKey, null)
                    onRenameAppTargetChange(null)
                },
                onDismiss = { onRenameAppTargetChange(null) },
            )
        }

        val iconTarget = changeAppIconTarget
        if (iconTarget != null) {
            val existingOverride = state.preferences.customAppIcons[iconTarget.componentKey]
            IconPackDrawablePickerDialog(
                title = stringResource(R.string.picker_app_pack_icon_title, iconTarget.label),
                installedPacks = state.installedIconPacks,
                initialPackPackage = existingOverride?.packPackage
                    ?: state.preferences.iconPackPackage,
                hasOverride = existingOverride != null,
                loadPackDrawableNames = viewModel::loadPackDrawableNames,
                loadPackDrawableBitmap = viewModel::loadPackDrawableBitmap,
                onSelect = { packPkg, drawableName ->
                    viewModel.setCustomAppIcon(iconTarget.componentKey, packPkg, drawableName)
                    onChangeAppIconTargetChange(null)
                },
                onResetToDefault = {
                    viewModel.setCustomAppIcon(iconTarget.componentKey, null, null)
                    onChangeAppIconTargetChange(null)
                },
                onDismiss = { onChangeAppIconTargetChange(null) },
            )
        }

        val conflictProvider = externalLauncherConflictProvider
        if (conflictProvider != null) {
            AnotherLauncherWidgetDialog(
                widgetLabel = conflictProvider.label,
                onDismiss = { externalLauncherConflictProvider = null },
            )
        }

        if (showAccessibilityLockDialog || showAccessibilityScreenshotDialog) {
            val isScreenshotPrompt = showAccessibilityScreenshotDialog && !showAccessibilityLockDialog
            AccessibilityLockPermissionDialog(
                titleResId = if (isScreenshotPrompt) {
                    R.string.accessibility_screenshot_dialog_title
                } else {
                    R.string.accessibility_lock_dialog_title
                },
                bodyResId = if (isScreenshotPrompt) {
                    R.string.accessibility_screenshot_dialog_body
                } else {
                    R.string.accessibility_lock_dialog_body
                },
                onOpenAccessibilitySettings = {
                    showAccessibilityLockDialog = false
                    showAccessibilityScreenshotDialog = false
                    runCatching {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                },
                onDismiss = {
                    showAccessibilityLockDialog = false
                    showAccessibilityScreenshotDialog = false
                },
            )
        }

        if (showWakeUpAlarmPermissionDialog) {
            WakeUpAlarmPermissionDialog(
                onOpenAlarmSettings = {
                    showWakeUpAlarmPermissionDialog = false
                    val intent = WakeUpAlarmScheduler.createScheduleExactAlarmSettingsIntent(this@MainActivity)
                    runCatching { startActivity(intent) }.onFailure {
                        runCatching {
                            startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:$packageName"),
                                ),
                            )
                        }
                    }
                },
                onDismiss = {
                    pendingEnableWakeUpAlarmAfterPermission = false
                    showWakeUpAlarmPermissionDialog = false
                },
            )
        }

        if (state.isBedtimeSpotifySettingsOpen) {
            BedtimeSpotifySettingsDialog(
                playlists = state.preferences.spotifySleepPlaylists,
                defaultPlaylistId = state.preferences.defaultSpotifySleepPlaylistId,
                spotifyConnectionState = spotifyConnectionState,
                onAuthorizeSpotify = {
                    viewModel.closeBedtimeSpotifySettings()
                    onAuthorizeSpotify()
                },
                onAddPlaylist = { name, urlOrUri, setAsDefault ->
                    viewModel.addSpotifySleepPlaylist(
                        name = name,
                        rawUrlOrUri = urlOrUri,
                        setAsDefault = setAsDefault,
                    )
                },
                onSetDefaultPlaylist = viewModel::setDefaultSpotifySleepPlaylist,
                onRemovePlaylist = viewModel::removeSpotifySleepPlaylist,
                onDismiss = viewModel::closeBedtimeSpotifySettings,
            )
        }
    }
}

@Composable
private fun RenameAppDialog(
    app: AppItem,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    var text by remember(app.componentKey) { mutableStateOf(app.label) }
    val showReset = app.label != app.originalLabel

    VeilDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("rename_app_dialog"),
    ) {
        Text(
            text = stringResource(R.string.rename_dialog_title),
            style = MaterialTheme.typography.titleLarge,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.rename_dialog_original_hint, app.originalLabel),
            style = MaterialTheme.typography.bodySmall,
            color = VeilMutedSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.rename_dialog_label)) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = VeilHairlineStrong,
                focusedLabelColor = accentColor,
                unfocusedLabelColor = VeilMutedSilver,
                focusedTextColor = VeilSilver,
                unfocusedTextColor = VeilSilver,
                cursorColor = accentColor,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .veilFocusGuard(scrollKey = text)
                .testTag("rename_app_input"),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (showReset) {
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.rename_dialog_reset), color = accentColor)
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            VeilPillButton(
                enabled = text.isNotBlank(),
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                onClick = { onSave(text.trim()) },
            ) {
                Text(stringResource(R.string.picker_save))
            }
        }
    }
}

@Composable
private fun AnotherLauncherWidgetDialog(
    widgetLabel: String,
    onDismiss: () -> Unit,
) {
    VeilDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("another_launcher_widget_dialog"),
    ) {
        Text(
            text = stringResource(R.string.widget_another_launcher_title),
            style = MaterialTheme.typography.titleLarge,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.widget_another_launcher_body, widgetLabel),
            style = MaterialTheme.typography.bodyMedium,
            color = VeilMutedSilver,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = onDismiss,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
            ) {
                Text(stringResource(R.string.widget_another_launcher_ok))
            }
        }
    }
}

@Composable
internal fun AccessibilityLockPermissionDialog(
    titleResId: Int = R.string.accessibility_lock_dialog_title,
    bodyResId: Int = R.string.accessibility_lock_dialog_body,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    VeilDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("accessibility_lock_dialog"),
    ) {
        Text(
            text = stringResource(titleResId),
            style = MaterialTheme.typography.titleLarge,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(bodyResId),
            style = MaterialTheme.typography.bodyMedium,
            color = VeilMutedSilver,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = onOpenAccessibilitySettings,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                modifier = Modifier.testTag("accessibility_lock_open_settings"),
            ) {
                Text(stringResource(R.string.accessibility_lock_dialog_open_settings))
            }
        }
    }
}

@Composable
internal fun WakeUpAlarmPermissionDialog(
    onOpenAlarmSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    VeilDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("wake_up_alarm_permission_dialog"),
    ) {
        Text(
            text = stringResource(R.string.wake_up_alarm_permission_title),
            style = MaterialTheme.typography.titleLarge,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.wake_up_alarm_permission_body),
            style = MaterialTheme.typography.bodyMedium,
            color = VeilMutedSilver,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = onOpenAlarmSettings,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                modifier = Modifier.testTag("wake_up_alarm_permission_open_settings"),
            ) {
                Text(stringResource(R.string.wake_up_alarm_permission_open_settings))
            }
        }
    }
}

private fun createBuiltInSlot(
    id: String,
    builtInId: String,
    label: String,
    clockStyleId: String?,
    pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
): WidgetSlotConfig {
    val isAnalogClock = builtInId == BuiltInWidgetId.ANALOG_CLOCK
    val isObsidian = builtInId == BuiltInWidgetId.OBSIDIAN
    val baseSlot = WidgetSlotConfig(
        id = id,
        type = WidgetSlotConfig.TYPE_BUILTIN,
        pageId = pageId,
        builtInId = builtInId,
        label = label,
        minHeightDp = when {
            isAnalogClock -> 168
            isObsidian -> 136
            else -> 96
        },
        clockStyleId = clockStyleId,
        backgroundMode = if (isAnalogClock) WeatherWidgetBackgroundMode.TRANSPARENT else null,
        analogClockStyle = if (isAnalogClock) AnalogClockStyleId.MINIMAL_DOTS else null,
        analogClockColorMode = if (isAnalogClock) AnalogClockColorMode.AUTO else null,
        analogClockShowSecondHand = if (isAnalogClock) false else null,
        obsidianEnabledModules = if (isObsidian) ObsidianWidgetDefaults.defaultModuleNames else null,
    )
    return baseSlot.copy(widthFraction = baseSlot.defaultWidthFraction())
}



