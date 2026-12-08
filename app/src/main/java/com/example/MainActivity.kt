package com.example

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SystemWidgetProviderUi
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.EdgePanelDefaults
import com.example.model.LauncherPreferences
import com.example.model.WidgetSlotConfig
import com.example.service.EdgePanelOverlayService
import com.example.ui.LauncherViewModel
import com.example.ui.components.ClockSettingsDialog
import com.example.ui.components.QuickControlsDropdown
import com.example.ui.components.WidgetPickerDialog
import com.example.ui.screens.AllAppsDrawer
import com.example.ui.screens.FolderEditorDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IconPackDrawablePickerDialog
import com.example.ui.screens.MultiAppPickerDialog
import com.example.ui.screens.PendingFolderWidgetReplace
import com.example.ui.screens.ReplaceFolderWidgetDialog
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import java.util.UUID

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
    }

    private val viewModel: LauncherViewModel by viewModels()
    private var pendingWidgetBind: PendingWidgetBind? = null
    private var externalLauncherConflictProvider by mutableStateOf<SystemWidgetProviderUi?>(null)
    private var wasPaused: Boolean = false
    private var lastResumedElapsedMs: Long = 0L
    private var homeResumeTick by mutableIntStateOf(0)
    private var hasOverlayPermission by mutableStateOf(false)
    private var pendingOverlayPermissionReturn: Boolean = false
    private var openEdgePanelPickerRequested by mutableStateOf(false)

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

    override fun onStart() {
        super.onStart()
        viewModel.widgetHost.startListening()
    }

    override fun onResume() {
        super.onResume()
        wasPaused = false
        lastResumedElapsedMs = SystemClock.elapsedRealtime()
        homeResumeTick++
        viewModel.refreshNextAlarm()
        viewModel.syncSystemWideStatusBarPolicy()
        val resumeSnapshot = viewModel.uiState.value
        syncSystemBars(resumeSnapshot.preferences.showSystemBars || resumeSnapshot.shadeStage > 0)

        val canDraw = Settings.canDrawOverlays(this)
        hasOverlayPermission = canDraw
        if (pendingOverlayPermissionReturn) {
            pendingOverlayPermissionReturn = false
            if (!canDraw) {
                viewModel.setEdgePanelShowOverApps(false)
            }
        }
        syncEdgePanelOverlayService(resumeSnapshot.preferences, canDraw)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val snapshot = viewModel.uiState.value
            syncSystemBars(snapshot.preferences.showSystemBars || snapshot.shadeStage > 0)
        }
    }

    private fun syncSystemBars(showStatusBar: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        // Keep the stock bottom navigation/gesture bar visible and active at all times
        controller.show(WindowInsetsCompat.Type.navigationBars())
        if (showStatusBar) {
            controller.show(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onPause() {
        super.onPause()
        wasPaused = true
    }

    override fun onStop() {
        super.onStop()
        viewModel.widgetHost.stopListening()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_OPEN_EDGE_PANEL_PICKER) {
            viewModel.goToHomeScreen()
            openEdgePanelPickerRequested = true
            return
        }
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            val snapshot = viewModel.uiState.value
            val hasOpenOverlay = snapshot.isDrawerOpen ||
                snapshot.isSettingsOpen ||
                snapshot.isEdgePanelOpen ||
                snapshot.homeFolders.any { it.isExpanded } ||
                snapshot.editingWidgetKey != null ||
                snapshot.isReorderingFolders ||
                snapshot.isReorderingFavorites ||
                snapshot.shadeStage > 0
            val elapsedSinceResume = SystemClock.elapsedRealtime() - lastResumedElapsedMs
            if (!wasPaused && !hasOpenOverlay && elapsedSinceResume > 450L) {
                viewModel.openDrawer()
            } else {
                viewModel.goToHomeScreen()
            }
            wasPaused = false
        }
    }

    private fun syncEdgePanelOverlayService(prefs: LauncherPreferences, canDraw: Boolean) {
        val shouldRun = prefs.edgePanelEnabled && prefs.edgePanelShowOverApps && canDraw
        val serviceIntent = Intent(this, EdgePanelOverlayService::class.java)
        if (shouldRun) {
            runCatching { ContextCompat.startForegroundService(this, serviceIntent) }
        } else {
            runCatching { stopService(serviceIntent) }
        }
    }

    @Deprecated("Required by AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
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
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        hasOverlayPermission = Settings.canDrawOverlays(this)
        if (intent?.action == ACTION_OPEN_EDGE_PANEL_PICKER) {
            openEdgePanelPickerRequested = true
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

            LaunchedEffect(openEdgePanelPickerRequested) {
                if (openEdgePanelPickerRequested) {
                    showEdgePanelAppPicker = true
                    openEdgePanelPickerRequested = false
                }
            }

            LaunchedEffect(
                state.preferences.edgePanelEnabled,
                state.preferences.edgePanelShowOverApps,
                hasOverlayPermission,
            ) {
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    syncEdgePanelOverlayService(state.preferences, hasOverlayPermission)
                }
            }

            BackHandler(enabled = state.isDrawerOpen) {
                viewModel.closeDrawer()
            }
            BackHandler(enabled = state.isSettingsOpen && !state.isDrawerOpen) {
                viewModel.closeSettings()
            }
            BackHandler(
                enabled = state.isEdgePanelOpen &&
                    !state.isDrawerOpen &&
                    !state.isSettingsOpen &&
                    state.editingWidgetKey == null,
            ) {
                viewModel.closeEdgePanel()
            }
            BackHandler(enabled = state.editingWidgetKey != null && !state.isDrawerOpen && !state.isSettingsOpen) {
                viewModel.exitWidgetEditMode()
            }
            BackHandler(
                enabled = state.homeFolders.any { it.isExpanded } &&
                    state.editingWidgetKey == null &&
                    !state.isDrawerOpen &&
                    !state.isSettingsOpen,
            ) {
                viewModel.collapseAllFolders()
            }

            val locationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.onLocationPermissionResult(granted)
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

            LaunchedEffect(state.preferences.showSystemBars, state.shadeStage) {
                syncSystemBars(state.preferences.showSystemBars || state.shadeStage > 0)
            }

            LaunchedEffect(state.statusMessage) {
                val msg = state.statusMessage
                if (msg != null) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearStatusMessage()
                }
            }

            MyApplicationTheme(
                dynamicWallpaperAccent = state.preferences.dynamicWallpaperAccent,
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
                        HomeScreen(
                            state = state,
                            widgetHost = viewModel.widgetHost,
                            onLaunchApp = viewModel::launchApp,
                            onToggleFolder = viewModel::toggleFolder,
                            onCollapseAllFolders = viewModel::collapseAllFolders,
                            onOpenDrawer = viewModel::openDrawer,
                            onSwipeDown = viewModel::onHomeSwipeDown,
                            onOpenSettings = viewModel::openSettings,
                            onOpenClockSettings = viewModel::openClockSettings,
                            onTapDualButton = viewModel::launchPrimaryOrOpenSettings,
                            onSwipeUpButton = viewModel::launchSecondaryOrOpenSettings,
                            onSwipeLeftButton = viewModel::launchButtonSwipeLeftOrOpenSettings,
                            onSwipeDownButton = viewModel::launchButtonSwipeDownOrOpenSettings,
                            onSwipeRightButton = viewModel::launchButtonSwipeRightOrOpenSettings,
                            onSetActionButtonHorizontalBias = viewModel::setActionButtonHorizontalBias,
                            onRequestWeatherPermission = {
                                locationPermissionLauncher.launch(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            },
                            onRefreshWeather = viewModel::refreshWeather,
                            onOpenMusicApp = viewModel::openMusicApp,
                            onMediaPrevious = viewModel::mediaPrevious,
                            onMediaPlayPause = viewModel::mediaPlayPause,
                            onMediaNext = viewModel::mediaNext,
                            onEnterWidgetEditMode = viewModel::enterWidgetEditMode,
                            onExitWidgetEditMode = viewModel::exitWidgetEditMode,
                            onCommitBuiltInHeaderTransform = viewModel::setBuiltInHeaderTransform,
                            onSetBuiltInStackable = viewModel::setBuiltInHeaderStackable,
                            onRequestAddBuiltInStackPage = {
                                homeStackPickerTarget = HomeStackPickerTarget.BuiltInHeader
                            },
                            onRemoveBuiltInStackPage = viewModel::removePageFromBuiltInHeader,
                            onUpdateHeaderWidgetLayout = viewModel::updateHeaderWidgetLayout,
                            onSetHeaderWidgetStackable = viewModel::setHeaderWidgetStackable,
                            onRequestAddHeaderStackPage = { widgetId ->
                                homeStackPickerTarget = HomeStackPickerTarget.HeaderWidget(widgetId)
                            },
                            onRemoveHeaderStackPage = viewModel::removePageFromHeaderWidget,
                            onMergeHeaderWidgets = viewModel::mergeHeaderWidgets,
                            onRemoveHeaderWidget = viewModel::removeHeaderWidget,
                            onUpdateFolderWidgetLayout = viewModel::updateFolderWidgetLayout,
                            onSetFolderWidgetStackable = viewModel::setFolderWidgetStackable,
                            onRequestAddFolderStackPage = { folderId ->
                                homeStackPickerTarget = HomeStackPickerTarget.FolderWidget(folderId)
                            },
                            onRemoveFolderStackPage = viewModel::removePageFromFolderWidget,
                            onClearFolderWidget = { folderId ->
                                viewModel.setFolderTopWidget(folderId, null)
                            },
                            onDismissAlert = viewModel::dismissAppAlert,
                            onClearFolderAlerts = viewModel::clearAlertsForFolder,
                            onRenameApp = { app ->
                                renameAppTarget = app
                            },
                            onChangeAppIcon = { app ->
                                changeAppIconTarget = app
                            },
                            onMoveFavorite = { app, delta ->
                                viewModel.moveFavorite(app.componentKey, delta)
                            },
                            onStartReorderFavorites = viewModel::startReorderFavorites,
                            onStopReorderFavorites = viewModel::stopReorderFavorites,
                            onCommitFavoritesOrder = viewModel::reorderFavorites,
                            onStartReorderFolderApps = viewModel::startReorderFolderApps,
                            onStopReorderFolderApps = viewModel::stopReorderFolderApps,
                            onCommitFolderOrder = viewModel::reorderFolderApps,
                            onStartReorderFolders = viewModel::startReorderFolders,
                            onStopReorderFolders = viewModel::stopReorderFolders,
                            onCommitFoldersOrder = viewModel::reorderFolders,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onUninstallApp = viewModel::uninstallApp,
                            onRequestEditFolder = { folder ->
                                homeEditFolderTarget = folder
                            },
                            onRequestEditFolderApps = { folder ->
                                homeFolderAppsTarget = folder
                            },
                            onRequestAddFolderWidget = { folder ->
                                val top = folder.topWidget
                                homeStackPickerTarget = if (
                                    top != null && top.resolvedPages().size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE
                                ) {
                                    HomeStackPickerTarget.FolderWidget(folder.id)
                                } else {
                                    HomeStackPickerTarget.FolderTopWidget(folder.id)
                                }
                            },
                            onRequestReplaceFolderWidget = { folder ->
                                homeStackPickerTarget = HomeStackPickerTarget.FolderReplaceWidget(folder.id)
                            },
                            onRemoveAppFromFolder = { folderId, app ->
                                viewModel.removeAppFromFolder(folderId, app.componentKey)
                            },
                            homeResumeSignal = homeResumeTick,
                            isSystemEdgeOverlayActive = state.preferences.edgePanelShowOverApps && hasOverlayPermission,
                            onOpenEdgePanel = viewModel::openEdgePanel,
                            onCloseEdgePanel = viewModel::closeEdgePanel,
                            onRequestManageEdgePanelApps = {
                                showEdgePanelAppPicker = true
                            },
                            onRemoveEdgePanelApp = viewModel::removeEdgePanelApp,
                            onReorderEdgePanelApps = viewModel::reorderEdgePanelApps,
                            onClearEdgePanelApps = viewModel::clearEdgePanelApps,
                        )

                        QuickControlsDropdown(
                            stage = state.shadeStage,
                            timeText = state.timeText,
                            dateText = state.dateText,
                            batteryPercent = state.batteryPercent,
                            musicPlayback = state.musicPlayback,
                            musicApp = state.musicApp,
                            activeAlerts = state.activeAlerts,
                            notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
                            onExtendSecondStage = viewModel::onHomeSwipeDown,
                            onCollapseStep = viewModel::collapseShadeStep,
                            onDismiss = viewModel::closeShade,
                            onOpenAlertApp = viewModel::launchApp,
                            onDismissAlert = viewModel::dismissAppAlert,
                            onClearAllAlerts = viewModel::clearAllAlerts,
                            onOpenMusicApp = viewModel::openMusicApp,
                            onMediaPrevious = viewModel::mediaPrevious,
                            onMediaPlayPause = viewModel::mediaPlayPause,
                            onMediaNext = viewModel::mediaNext,
                        )

                        AllAppsDrawer(
                            isOpen = state.isDrawerOpen,
                            appsLoadState = state.appsLoadState,
                            searchQuery = state.drawerSearchQuery,
                            profileFilter = state.drawerProfileFilter,
                            hasWorkProfile = state.hasWorkProfile,
                            favoriteKeys = state.preferences.favoriteAppKeys.toSet(),
                            showNotificationDots = state.preferences.showNotificationDots,
                            unreadAppKeys = state.unreadBadgeKeys,
                            menuIconScale = state.preferences.menuIconScale,
                            useMonochromeIcons = state.preferences.useMonochromeIcons,
                            appPackIcons = state.appPackIcons,
                            folders = state.preferences.folders,
                            autoOpenKeyboard = state.preferences.autoOpenDrawerKeyboard,
                            onSearchQueryChange = viewModel::updateDrawerSearchQuery,
                            onProfileFilterChange = viewModel::updateDrawerProfileFilter,
                            onLaunchApp = viewModel::launchApp,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDismissAlert = viewModel::dismissAppAlert,
                            onRenameApp = { app ->
                                renameAppTarget = app
                            },
                            onChangeAppIcon = { app ->
                                changeAppIconTarget = app
                            },
                            onAddAppToFolder = viewModel::addAppToFolder,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onUninstallApp = viewModel::uninstallApp,
                            onClose = viewModel::goToHomeScreen,
                        )

                        SettingsBottomSheet(
                            state = state,
                            systemWidgetProviders = viewModel::loadSystemWidgetProviders,
                            onDismiss = viewModel::goToHomeScreen,
                            onSetShowBuiltInClock = viewModel::setShowBuiltInClock,
                            onSetShowBuiltInWeather = viewModel::setShowBuiltInWeather,
                            onSetUseFahrenheit = viewModel::setUseFahrenheit,
                            onOpenClockSettings = viewModel::openClockSettings,
                            onEnterHomeLayoutEditMode = viewModel::enterHomeLayoutEditMode,
                            onSetFolderSectionOffsetDp = viewModel::setFolderSectionOffsetDp,
                            onSetShowMusicPlayerOnHome = viewModel::setShowMusicPlayerOnHome,
                            onSetMusicAppKey = viewModel::setMusicAppKey,
                            onAddHeaderBuiltInWidget = viewModel::addHeaderBuiltInWidget,
                            onBindSystemWidget = { provider, onBound ->
                                startBindSystemWidget(provider, onBound = onBound)
                            },
                            onAddHeaderAppWidget = { slot ->
                                viewModel.addHeaderAppWidget(
                                    appWidgetId = slot.appWidgetId,
                                    label = slot.label,
                                    minHeightDp = slot.minHeightDp,
                                )
                            },
                            onRemoveHeaderWidget = viewModel::removeHeaderWidget,
                            onSetHeaderWidgetStackable = viewModel::setHeaderWidgetStackable,
                            onAddPageToHeaderWidget = viewModel::addPageToHeaderWidget,
                            onRemovePageFromHeaderWidget = viewModel::removePageFromHeaderWidget,
                            hasWidgetConflictOnHome = viewModel::hasWidgetConflictOnHome,
                            onClearHomeWidgetConflicts = viewModel::clearHomeWidgetConflicts,
                            onReplaceFolderWidget = viewModel::replaceHomeConflictsAndSetFolderWidget,
                            onSetFolderTopWidget = viewModel::setFolderTopWidget,
                            onSetFolderWidgetStackable = viewModel::setFolderWidgetStackable,
                            onAddPageToFolderWidget = viewModel::addPageToFolderWidget,
                            onRemovePageFromFolderWidget = viewModel::removePageFromFolderWidget,
                            onSetShowFolderLabels = viewModel::setShowFolderLabels,
                            onSetListAlignment = viewModel::setListAlignment,
                            onSetMenuIconScale = viewModel::setMenuIconScale,
                            onSetIconStyle = viewModel::setIconStyle,
                            onSetUseMonochromeIcons = viewModel::setUseMonochromeIcons,
                            onSetDynamicWallpaperAccent = viewModel::setDynamicWallpaperAccent,
                            loadPackDrawableNames = viewModel::loadPackDrawableNames,
                            loadPackDrawableBitmap = viewModel::loadPackDrawableBitmap,
                            onSetShowNotificationDots = viewModel::setShowNotificationDots,
                            onSetNotificationPreviewPrivacy = viewModel::setNotificationPreviewPrivacy,
                            onClearAllAlerts = viewModel::clearAllAlerts,
                            onSetShowSystemBars = viewModel::setShowSystemBars,
                            onSetAutoOpenDrawerKeyboard = viewModel::setAutoOpenDrawerKeyboard,
                            onSetFavorites = viewModel::setFavoriteApps,
                            onSaveFolder = viewModel::saveFolder,
                            onDeleteFolder = viewModel::deleteFolder,
                            onSetPrimaryButtonApp = viewModel::setPrimaryButtonApp,
                            onSetSecondaryButtonApp = viewModel::setSecondaryButtonApp,
                            onSetButtonSwipeLeftApp = viewModel::setButtonSwipeLeftApp,
                            onSetButtonSwipeDownApp = viewModel::setButtonSwipeDownApp,
                            onSetButtonSwipeRightApp = viewModel::setButtonSwipeRightApp,
                            onSetDualButtonIconKey = viewModel::setDualButtonIconKey,
                            onSetEdgePanelEnabled = viewModel::setEdgePanelEnabled,
                            onSetEdgePanelAutoHideIdle = viewModel::setEdgePanelAutoHideIdle,
                            onSetEdgePanelShowOverApps = { enabled ->
                                if (!enabled) {
                                    pendingOverlayPermissionReturn = false
                                    viewModel.setEdgePanelShowOverApps(false)
                                } else if (Settings.canDrawOverlays(this@MainActivity)) {
                                    hasOverlayPermission = true
                                    viewModel.setEdgePanelShowOverApps(true)
                                } else {
                                    pendingOverlayPermissionReturn = true
                                    viewModel.setEdgePanelShowOverApps(true)
                                    val permIntent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:$packageName"),
                                    )
                                    runCatching { startActivity(permIntent) }
                                }
                            },
                            hasOverlayPermission = hasOverlayPermission,
                            onSetEdgePanelHandleWidthDp = viewModel::setEdgePanelHandleWidthDp,
                            onSetEdgePanelHandleHeightFraction = viewModel::setEdgePanelHandleHeightFraction,
                            onSetEdgePanelHandleOffsetYFraction = viewModel::setEdgePanelHandleOffsetYFraction,
                            onSetEdgePanelHandleOpacity = viewModel::setEdgePanelHandleOpacity,
                            onSetEdgePanelApps = viewModel::setEdgePanelApps,
                            onExportBackup = {
                                exportBackupLauncher.launch("veil-launcher-backup.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                        )

                        when (val target = homeStackPickerTarget) {
                            HomeStackPickerTarget.BuiltInHeader -> {
                                val providers = remember { viewModel.loadSystemWidgetProviders() }
                                WidgetPickerDialog(
                                    systemProviders = providers,
                                    allowClear = false,
                                    onSelectBuiltIn = { builtInId, label ->
                                        viewModel.addPageToBuiltInHeader(
                                            WidgetSlotConfig(
                                                id = "bihs_${UUID.randomUUID()}",
                                                type = WidgetSlotConfig.TYPE_BUILTIN,
                                                builtInId = builtInId,
                                                label = label,
                                            ),
                                        )
                                        homeStackPickerTarget = null
                                    },
                                    onSelectSystemProvider = { provider ->
                                        homeStackPickerTarget = null
                                        startBindSystemWidget(provider) { slot ->
                                            viewModel.addPageToBuiltInHeader(slot)
                                        }
                                    },
                                    onClear = { homeStackPickerTarget = null },
                                    onDismiss = { homeStackPickerTarget = null },
                                )
                            }

                            is HomeStackPickerTarget.HeaderWidget -> {
                                val providers = remember { viewModel.loadSystemWidgetProviders() }
                                WidgetPickerDialog(
                                    systemProviders = providers,
                                    allowClear = false,
                                    onSelectBuiltIn = { builtInId, label ->
                                        viewModel.addPageToHeaderWidget(
                                            target.widgetId,
                                            WidgetSlotConfig(
                                                id = "ws_${UUID.randomUUID()}",
                                                type = WidgetSlotConfig.TYPE_BUILTIN,
                                                builtInId = builtInId,
                                                label = label,
                                            ),
                                        )
                                        homeStackPickerTarget = null
                                    },
                                    onSelectSystemProvider = { provider ->
                                        val widgetId = target.widgetId
                                        homeStackPickerTarget = null
                                        startBindSystemWidget(provider) { slot ->
                                            viewModel.addPageToHeaderWidget(widgetId, slot)
                                        }
                                    },
                                    onClear = { homeStackPickerTarget = null },
                                    onDismiss = { homeStackPickerTarget = null },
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
                                    onSelectBuiltIn = { builtInId, label ->
                                        homeStackPickerTarget = null
                                        if (viewModel.hasWidgetConflictOnHome(builtInId, null) || isStackFull) {
                                            pendingHomeFolderReplace = PendingFolderWidgetReplace(
                                                folderId = target.folderId,
                                                builtInId = builtInId,
                                                builtInLabel = label,
                                            )
                                        } else {
                                            viewModel.addPageToFolderWidget(
                                                target.folderId,
                                                WidgetSlotConfig(
                                                    id = "fws_${UUID.randomUUID()}",
                                                    type = WidgetSlotConfig.TYPE_BUILTIN,
                                                    builtInId = builtInId,
                                                    label = label,
                                                ),
                                            )
                                        }
                                    },
                                    onSelectSystemProvider = { provider ->
                                        val folderId = target.folderId
                                        homeStackPickerTarget = null
                                        if (viewModel.hasWidgetConflictOnHome(null, provider.provider) || isStackFull) {
                                            pendingHomeFolderReplace = PendingFolderWidgetReplace(
                                                folderId = folderId,
                                                provider = provider,
                                            )
                                        } else {
                                            startBindSystemWidget(provider) { slot ->
                                                viewModel.addPageToFolderWidget(folderId, slot)
                                            }
                                        }
                                    },
                                    onClear = { homeStackPickerTarget = null },
                                    onDismiss = { homeStackPickerTarget = null },
                                )
                            }

                            is HomeStackPickerTarget.FolderTopWidget -> {
                                val providers = remember { viewModel.loadSystemWidgetProviders() }
                                val existingFolder = state.preferences.folders.firstOrNull { it.id == target.folderId }
                                WidgetPickerDialog(
                                    systemProviders = providers,
                                    allowClear = existingFolder?.topWidget != null,
                                    onSelectBuiltIn = { builtInId, label ->
                                        homeStackPickerTarget = null
                                        if (viewModel.hasWidgetConflictOnHome(builtInId, null)) {
                                            pendingHomeFolderReplace = PendingFolderWidgetReplace(
                                                folderId = target.folderId,
                                                builtInId = builtInId,
                                                builtInLabel = label,
                                            )
                                        } else {
                                            viewModel.setFolderTopWidget(
                                                target.folderId,
                                                WidgetSlotConfig(
                                                    id = "fw_${UUID.randomUUID()}",
                                                    type = WidgetSlotConfig.TYPE_BUILTIN,
                                                    builtInId = builtInId,
                                                    label = label,
                                                ),
                                            )
                                        }
                                    },
                                    onSelectSystemProvider = { provider ->
                                        val folderId = target.folderId
                                        homeStackPickerTarget = null
                                        if (viewModel.hasWidgetConflictOnHome(null, provider.provider)) {
                                            pendingHomeFolderReplace = PendingFolderWidgetReplace(
                                                folderId = folderId,
                                                provider = provider,
                                            )
                                        } else {
                                            startBindSystemWidget(provider) { slot ->
                                                viewModel.setFolderTopWidget(folderId, slot)
                                            }
                                        }
                                    },
                                    onClear = {
                                        viewModel.setFolderTopWidget(target.folderId, null)
                                        homeStackPickerTarget = null
                                    },
                                    onDismiss = { homeStackPickerTarget = null },
                                )
                            }

                            is HomeStackPickerTarget.FolderReplaceWidget -> {
                                val providers = remember { viewModel.loadSystemWidgetProviders() }
                                val existingFolder = state.preferences.folders.firstOrNull { it.id == target.folderId }
                                WidgetPickerDialog(
                                    systemProviders = providers,
                                    allowClear = existingFolder?.topWidget != null,
                                    onSelectBuiltIn = { builtInId, label ->
                                        viewModel.replaceHomeConflictsAndSetFolderWidget(
                                            folderId = target.folderId,
                                            newWidget = WidgetSlotConfig(
                                                id = "fw_${UUID.randomUUID()}",
                                                type = WidgetSlotConfig.TYPE_BUILTIN,
                                                builtInId = builtInId,
                                                label = label,
                                            ),
                                            builtInId = builtInId,
                                            providerComponent = null,
                                        )
                                        homeStackPickerTarget = null
                                    },
                                    onSelectSystemProvider = { provider ->
                                        val folderId = target.folderId
                                        homeStackPickerTarget = null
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
                                        homeStackPickerTarget = null
                                    },
                                    onDismiss = { homeStackPickerTarget = null },
                                )
                            }

                            null -> Unit
                        }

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
                                onDismiss = { homeFolderAppsTarget = null },
                                onSave = { selected ->
                                    viewModel.saveFolder(targetFolder.copy(appKeys = selected))
                                    homeFolderAppsTarget = null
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
                                useMonochromeIcons = state.preferences.useMonochromeIcons,
                                appPackIcons = state.appPackIcons,
                                loadPackDrawableNames = viewModel::loadPackDrawableNames,
                                loadPackDrawableBitmap = viewModel::loadPackDrawableBitmap,
                                systemWidgetProviders = viewModel::loadSystemWidgetProviders,
                                hasWidgetConflictOnHome = viewModel::hasWidgetConflictOnHome,
                                onClearHomeWidgetConflicts = viewModel::clearHomeWidgetConflicts,
                                onBindSystemWidget = { provider, onBound ->
                                    startBindSystemWidget(provider, onBound = onBound)
                                },
                                onDismiss = { homeEditFolderTarget = null },
                                onSave = { updated ->
                                    viewModel.saveFolder(updated)
                                    homeEditFolderTarget = null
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
                                onDismiss = { showEdgePanelAppPicker = false },
                                onSave = { selected ->
                                    viewModel.setEdgePanelApps(selected)
                                    showEdgePanelAppPicker = false
                                },
                            )
                        }

                        if (state.isClockSettingsOpen) {
                            ClockSettingsDialog(
                                selectedStyleId = state.preferences.clockStyleId,
                                showAlarm = state.preferences.showClockAlarm,
                                showBattery = state.preferences.showClockBattery,
                                primaryFontScale = state.preferences.clockPrimaryFontScale,
                                secondaryFontScale = state.preferences.clockSecondaryFontScale,
                                timeText = state.timeText,
                                dateText = state.dateText,
                                weekdayShortText = state.weekdayShortText,
                                shortDateText = state.shortDateText,
                                nextAlarmText = state.nextAlarmText,
                                batteryPercent = state.batteryPercent,
                                isCharging = state.isCharging,
                                onSelectStyle = { styleId ->
                                    viewModel.setClockSettings(
                                        clockStyleId = styleId,
                                        showAlarm = state.preferences.showClockAlarm,
                                        showBattery = state.preferences.showClockBattery,
                                    )
                                },
                                onSetShowAlarm = { show ->
                                    viewModel.setClockSettings(
                                        clockStyleId = state.preferences.clockStyleId,
                                        showAlarm = show,
                                        showBattery = state.preferences.showClockBattery,
                                    )
                                },
                                onSetShowBattery = { show ->
                                    viewModel.setClockSettings(
                                        clockStyleId = state.preferences.clockStyleId,
                                        showAlarm = state.preferences.showClockAlarm,
                                        showBattery = show,
                                    )
                                },
                                onSetFontScales = viewModel::setClockFontScales,
                                onDismiss = viewModel::closeClockSettings,
                            )
                        }

                        val renameTarget = renameAppTarget
                        if (renameTarget != null) {
                            RenameAppDialog(
                                app = renameTarget,
                                onSave = { newLabel ->
                                    viewModel.renameApp(renameTarget.componentKey, newLabel)
                                    renameAppTarget = null
                                },
                                onReset = {
                                    viewModel.renameApp(renameTarget.componentKey, null)
                                    renameAppTarget = null
                                },
                                onDismiss = { renameAppTarget = null },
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
                                    changeAppIconTarget = null
                                },
                                onResetToDefault = {
                                    viewModel.setCustomAppIcon(iconTarget.componentKey, null, null)
                                    changeAppIconTarget = null
                                },
                                onDismiss = { changeAppIconTarget = null },
                            )
                        }

                        val pendingReplace = pendingHomeFolderReplace
                        if (pendingReplace != null) {
                            ReplaceFolderWidgetDialog(
                                onConfirmReplace = {
                                    pendingHomeFolderReplace = null
                                    if (pendingReplace.builtInId != null) {
                                        viewModel.replaceHomeConflictsAndSetFolderWidget(
                                            folderId = pendingReplace.folderId,
                                            newWidget = WidgetSlotConfig(
                                                id = "fw_${UUID.randomUUID()}",
                                                type = WidgetSlotConfig.TYPE_BUILTIN,
                                                builtInId = pendingReplace.builtInId,
                                                label = pendingReplace.builtInLabel.orEmpty(),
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
                                onDismiss = { pendingHomeFolderReplace = null },
                            )
                        }

                        val conflictProvider = externalLauncherConflictProvider
                        if (conflictProvider != null) {
                            AnotherLauncherWidgetDialog(
                                widgetLabel = conflictProvider.label,
                                onDismiss = { externalLauncherConflictProvider = null },
                            )
                        }
                    }
                }
            }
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
    val dialogShape = RoundedCornerShape(28.dp)
    var text by remember(app.componentKey) { mutableStateOf(app.label) }
    val showReset = app.label != app.originalLabel

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        containerColor = VeilDarkGlassDeep,
        titleContentColor = VeilSilver,
        textContentColor = VeilMutedSilver,
        modifier = Modifier.border(1.dp, VeilHairlineStrong, dialogShape),
        title = {
            Text(
                text = stringResource(R.string.rename_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                        .testTag("rename_app_input"),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = { onSave(text.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color(0xFF06131A),
                ),
            ) {
                Text(stringResource(R.string.picker_save))
            }
        },
        dismissButton = {
            if (showReset) {
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.rename_dialog_reset), color = accentColor)
                }
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_cancel), color = VeilSilver)
            }
        },
    )
}

@Composable
private fun AnotherLauncherWidgetDialog(
    widgetLabel: String,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val dialogShape = RoundedCornerShape(28.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = dialogShape,
        containerColor = VeilDarkGlassDeep,
        titleContentColor = VeilSilver,
        textContentColor = VeilMutedSilver,
        modifier = Modifier.border(1.dp, VeilHairlineStrong, dialogShape),
        title = {
            Text(
                text = stringResource(R.string.widget_another_launcher_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.widget_another_launcher_body, widgetLabel),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color(0xFF06131A),
                ),
            ) {
                Text(stringResource(R.string.widget_another_launcher_ok))
            }
        },
    )
}

