package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.SpotifyConnectionState
import com.example.data.SystemWidgetProviderUi
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.BackTapAction
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapTolerance
import com.example.model.BedtimeSpotifyDefaults
import com.example.model.ContactBubbleFilterMode
import com.example.model.EdgePanelDefaults
import com.example.model.FolderIconKey
import com.example.model.HealthEdgePillDefaults
import com.example.model.HealthMetricType
import com.example.model.HomeDoubleTapAction
import com.example.model.HomePageDefaults
import com.example.model.IconPackInfo
import com.example.model.LauncherUiState
import com.example.model.NotificationPreviewPrivacy
import com.example.model.UnifiedVeilColorScale
import com.example.model.VeilOrbSpecialActions
import java.text.NumberFormat
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.GameModeManager
import com.example.service.MediaZenModeManager
import com.example.ui.components.ActionButtonSettingsContent
import com.example.ui.components.BackTapCalibrationDialog
import com.example.ui.components.BackTapSettingsContent
import com.example.ui.components.BedtimeSpotifySlotEditorDialog
import com.example.ui.components.ExtraGamesPickerDialog
import com.example.ui.components.FolderVectorGlyph
import com.example.ui.components.GameModeSettingsContent
import com.example.ui.components.ManagePagesDialog
import com.example.ui.components.MediaZenSettingsContent
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.SelectedContactsPickerDialog
import com.example.ui.components.computeDragReorderTargetIndex as computeFanFolderDragTargetIndex
import com.example.ui.components.reorderListMovingIndex as reorderFanFolderListMovingIndex
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilStepperControl
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.resolveAdaptiveContrastColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.ui.theme.veilSurface
import com.example.ui.theme.veilFocusGuard
import com.example.ui.theme.veilImeContainerPadding
import kotlin.math.roundToInt

private sealed interface SettingsSubDialog {
    data object PickPrimaryButton : SettingsSubDialog
    data object PickDoubleTapButton : SettingsSubDialog
    data object PickSecondaryButton : SettingsSubDialog
    data object PickSwipeLeftButton : SettingsSubDialog
    data object PickSwipeDownButton : SettingsSubDialog
    data object PickSwipeRightButton : SettingsSubDialog
    data object PickIconStyle : SettingsSubDialog
    data object PickEdgePanelApps : SettingsSubDialog
    data object PickSelectedContacts : SettingsSubDialog
    data object PickBackTapDoubleApp : SettingsSubDialog
    data object PickBackTapTripleApp : SettingsSubDialog
    data object PickGameModeExtraApps : SettingsSubDialog
    data object RegisterBackTapDouble : SettingsSubDialog
    data object RegisterBackTapTriple : SettingsSubDialog
    data object ManagePages : SettingsSubDialog
    data class EditBedtimeSpotifySlot(val slotIndex: Int) : SettingsSubDialog
}

data class PendingFolderWidgetReplace(
    val folderId: String,
    val builtInId: String? = null,
    val builtInLabel: String? = null,
    val clockStyleId: String? = null,
    val provider: SystemWidgetProviderUi? = null,
)

object SettingsGroupId {
    const val HOME_FOLDERS = "home_folders"
    const val ICONS_THEME = "icons_theme"
    const val ACTION_BUTTON = "action_button"
    const val BACK_TAP = "back_tap"
    const val HEALTH_PILL = "health_pill"
    const val MAPS_PLACES = "maps_places"
    const val MEDIA_ZEN = "media_zen"
    const val GAME_MODE = "game_mode"
    const val NOTIFICATIONS_SYSTEM = "notifications_system"
}

private fun matchesFilter(query: String, vararg terms: String): Boolean {
    if (query.isBlank()) return true
    return terms.any { it.contains(query, ignoreCase = true) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SettingsBottomSheet(
    state: LauncherUiState,
    onDismiss: () -> Unit,
    onExitAnimationComplete: () -> Unit = {},
    onSetShowFolderLabels: (Boolean) -> Unit,
    onSetHideDesktopFolders: (Boolean) -> Unit = {},
    onSetFolderPopupShowLabels: (Boolean) -> Unit = {},
    onSetDrawerShowAppNames: (Boolean) -> Unit = {},
    onSetMenuIconScale: (Float) -> Unit,
    onSetIconStyle: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit,
    onSelectFilledColorIconStyle: () -> Unit = {},
    onSelectVeilGlassIconStyle: () -> Unit = {},
    onSetGlobalFolderColorArgb: (Long?) -> Unit = {},
    onOpenWallpaperStylesAndThemes: () -> Unit = {},
    onSetBedtimeSpotifyEnabled: (Boolean) -> Unit = {},
    onSetBedtimeSpotifyManualOverrideEnabled: (Boolean) -> Unit = {},
    spotifyConnectionState: SpotifyConnectionState = SpotifyConnectionState.NOT_AUTHORIZED,
    onSetBedtimeSpotifyPlaylistSlot: (slotIndex: Int, name: String, urlOrUri: String, setAsDefault: Boolean) -> Unit = { _, _, _, _ -> },
    onClearBedtimeSpotifyPlaylistSlot: (Int) -> Unit = {},
    onSwapBedtimeSpotifyPlaylistSlots: (Int, Int) -> Unit = { _, _ -> },
    onMoveBedtimeSpotifyOrbOnHome: () -> Unit = {},
    onResetBedtimeSpotifyOrbPosition: () -> Unit = {},
    onAuthorizeSpotify: () -> Unit = {},
    onToggleWakeUpAlarm: (Boolean) -> Unit = {},
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetAppBubbleNotificationBoxEnabled: (Boolean) -> Unit = {},
    onSetNotificationPreviewPrivacy: (String) -> Unit,
    onToggleQuickReplyBubbles: (Boolean) -> Unit = {},
    onRequestContactsPermission: () -> Unit = {},
    onSetQuickReplyAllowedFilter: (String) -> Unit = {},
    onSetQuickReplySelectedContactKeys: (List<String>) -> Unit = {},
    onRefreshContacts: () -> Unit = {},
    onSetShowSystemBars: (Boolean) -> Unit,
    onSetAutoOpenDrawerKeyboard: (Boolean) -> Unit,
    onSetGooglePlacesApiKey: (String) -> Unit = {},
    onSetPlacesUseLocationBias: (Boolean) -> Unit = {},
    onRequestPlacesLocationPermission: () -> Unit = {},
    onSetPrimaryButtonApp: (String?) -> Unit,
    onSetDoubleTapButtonApp: (String?) -> Unit = {},
    onSetSecondaryButtonApp: (String?) -> Unit,
    onSetButtonSwipeLeftApp: (String?) -> Unit,
    onSetButtonSwipeDownApp: (String?) -> Unit,
    onSetButtonSwipeRightApp: (String?) -> Unit,
    onCreateFanFolder: () -> Unit = {},
    onEditFanFolder: (AppFolder) -> Unit = {},
    onMoveFolderToDesktop: (String) -> Unit = {},
    onReorderFanFolders: (List<String>) -> Unit = {},
    onMoveActionButtonOnHome: () -> Unit = {},
    onResetActionButtonPosition: () -> Unit = {},
    onSetActionButtonHapticEnabled: (Boolean) -> Unit = {},
    onSetMiniSearchOrbEnabled: (Boolean) -> Unit = {},
    onSetRadialTierSlideDistanceDp: (Float) -> Unit = {},
    onSetEdgePanelEnabled: (Boolean) -> Unit = {},
    onSetEdgePanelHandleWidthDp: (Float) -> Unit = {},
    onSetEdgePanelHandleHeightFraction: (Float) -> Unit = {},
    onSetEdgePanelHandleOffsetYFraction: (Float) -> Unit = {},
    onSetEdgePanelApps: (List<String>) -> Unit = {},
    onSetHomeDoubleTapAction: (String) -> Unit = {},
    onSetBackTapEnabled: (Boolean) -> Unit = {},
    onSetBackTapTolerance: (String) -> Unit = {},
    onSetBackTapDoubleProfile: (BackTapCalibrationProfile?) -> Unit = {},
    onSetBackTapTripleProfile: (BackTapCalibrationProfile?) -> Unit = {},
    onSetBackTapDoubleAction: (String) -> Unit = {},
    onSetBackTapDoubleAppPackage: (String?) -> Unit = {},
    onSetBackTapTripleAction: (String) -> Unit = {},
    onSetBackTapTripleAppPackage: (String?) -> Unit = {},
    onSetBackTapHapticEnabled: (Boolean) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    onSetMediaZenEnabled: (Boolean) -> Unit = {},
    onSetMediaZenTriggerOnBluetooth: (Boolean) -> Unit = {},
    onToggleMediaZenPackage: (String) -> Unit = {},
    onToggleMediaZenExcludedBluetoothDevice: (String, String) -> Unit = { _, _ -> },
    onEnsureMediaZenRuleRegistered: () -> Unit = {},
    onSetGameModeEnabled: (Boolean) -> Unit = {},
    onSetGameModeExtraPackages: (Set<String>) -> Unit = {},
    onEnsureGameModeRuleRegistered: () -> Unit = {},
    onSetHealthEdgePillEnabled: (Boolean) -> Unit = {},
    onToggleHealthMetric: (String) -> Unit = {},
    onSetHealthStepGoal: (Int) -> Unit = {},
    onSetHealthCalorieGoal: (Int) -> Unit = {},
    onAddHomePage: () -> Unit = {},
    onRemoveHomePage: (String) -> Unit = {},
    onSetDefaultHomePage: (String) -> Unit = {},
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val veilTheme = LocalVeilTheme.current
    val dismissController = LocalVeilMenuDismissController.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightActive = adaptiveContrast.isOverrideActive
    val wallpaperLuma = adaptiveContrast.wallpaperLuminance
    val accentColor = LocalVeilAccent.current
    val sheetVisuals = remember(veilTheme, wallpaperLuma, isNightActive) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            wallpaperLuminance = wallpaperLuma,
            isAdaptiveNightActive = isNightActive,
        )
    }
    val swipeUpThresholdPx = with(density) { 48.dp.toPx() }
    val handleDismissThresholdPx = with(density) { 44.dp.toPx() }
    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = state.isSettingsOpen
    val isTransitionMounted = visibilityState.currentState || visibilityState.targetState
    var wasTransitionVisible by remember { mutableStateOf(false) }

    var isDismissing by remember { mutableStateOf(false) }
    var swipeDismissInFlight by remember { mutableStateOf(false) }
    var subDialog by remember { mutableStateOf<SettingsSubDialog?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedGroups by remember { mutableStateOf(emptySet<String>()) }
    var hasMediaZenDndAccess by remember {
        mutableStateOf(MediaZenModeManager.isNotificationPolicyAccessGranted(context))
    }
    LaunchedEffect(state.isSettingsOpen) {
        if (state.isSettingsOpen) {
            hasMediaZenDndAccess = MediaZenModeManager.isNotificationPolicyAccessGranted(context)
        }
    }
    val actionButtonBringIntoView = remember { BringIntoViewRequester() }
    val latestOnExitComplete by rememberUpdatedState(onExitAnimationComplete)

    val requestDismiss: () -> Unit = {
        if (state.isSettingsOpen && !isDismissing) {
            isDismissing = true
            swipeDismissInFlight = true
            dismissController.markDismissInFlight()
            subDialog = null
            onDismiss()
        }
    }
    val requestGestureDismiss: () -> Unit = {
        if (!swipeDismissInFlight && !isDismissing) {
            requestDismiss()
        }
    }
    val latestRequestGestureDismiss by rememberUpdatedState(requestGestureDismiss)

    BackHandler(enabled = state.isSettingsOpen && !isDismissing && !swipeDismissInFlight) {
        requestDismiss()
    }

    VeilDismissAllEffect(
        enabled = state.isSettingsOpen && !isDismissing,
        onDismiss = requestDismiss,
    )

    // Clear transient settings content state ONLY after the exit transition finishes completely,
    // preventing a 1-frame snap/flash of unfiltered content while the sheet is fading out.
    LaunchedEffect(visibilityState.currentState, visibilityState.targetState, visibilityState.isIdle) {
        if (visibilityState.currentState || visibilityState.targetState) {
            wasTransitionVisible = true
        } else if (visibilityState.isIdle && wasTransitionVisible) {
            wasTransitionVisible = false
            subDialog = null
            searchQuery = ""
            isDismissing = false
            swipeDismissInFlight = false
            latestOnExitComplete()
        }
    }

    LaunchedEffect(state.isSettingsOpen, state.settingsTargetGroupId) {
        if (state.isSettingsOpen) {
            isDismissing = false
            swipeDismissInFlight = false
            val target = state.settingsTargetGroupId
            if (target != null) {
                searchQuery = ""
                expandedGroups = expandedGroups + target
                if (target == SettingsGroupId.ACTION_BUTTON) {
                    delay(240L)
                    runCatching { actionButtonBringIntoView.bringIntoView() }
                }
            }
        }
    }

    val toggleGroup: (String) -> Unit = { groupId ->
        expandedGroups = if (groupId in expandedGroups) {
            expandedGroups - groupId
        } else {
            expandedGroups + groupId
        }
    }

    val allApps = remember(state.appsLoadState) {
        when (state.appsLoadState) {
            is AppsLoadState.Ready -> state.appsLoadState.apps
            AppsLoadState.Loading -> emptyList()
        }
    }

    val swipeUpAtBottomConnection = remember(swipeUpThresholdPx) {
        var pushedUp = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && consumed.y == 0f) {
                    pushedUp += -available.y
                    if (pushedUp >= swipeUpThresholdPx) {
                        pushedUp = 0f
                        latestRequestGestureDismiss()
                    }
                } else {
                    pushedUp = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y < -850f && consumed.y == 0f) {
                    pushedUp = 0f
                    latestRequestGestureDismiss()
                } else {
                    pushedUp = 0f
                }
                return Velocity.Zero
            }
        }
    }

    val userManager = remember(context) {
        context.getSystemService(Context.USER_SERVICE) as? UserManager
    }
    val myUserHandle = remember { Process.myUserHandle() }
    var workUserHandle by remember(userManager) {
        mutableStateOf(resolveWorkUserHandle(userManager, myUserHandle))
    }
    var isWorkProfileActive by remember(workUserHandle) {
        mutableStateOf(
            if (userManager != null && workUserHandle != null) {
                !runCatching { userManager.isQuietModeEnabled(workUserHandle) }.getOrDefault(false)
            } else {
                true
            },
        )
    }
    DisposableEffect(context, userManager, isTransitionMounted) {
        if (userManager == null || !isTransitionMounted) {
            onDispose { }
        } else {
            fun syncWorkState() {
                val resolvedHandle = resolveWorkUserHandle(userManager, myUserHandle)
                workUserHandle = resolvedHandle
                if (resolvedHandle != null) {
                    isWorkProfileActive = !runCatching {
                        userManager.isQuietModeEnabled(resolvedHandle)
                    }.getOrDefault(false)
                }
            }
            syncWorkState()
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_MANAGED_PROFILE_AVAILABLE,
                        Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE -> syncWorkState()
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    // Quick toggles: Work apps + Wake-Up Alarm (placed directly underneath Work apps)
    val workAppsTitle = stringResource(R.string.settings_work_apps_title)
    val wakeUpAlarmTitle = stringResource(R.string.settings_wake_up_alarm_title)
    val workProfileDefaultLauncherMsg = stringResource(R.string.work_profile_default_launcher_required)
    val workAppsMatch = workUserHandle != null && matchesFilter(
        trimmedQuery,
        workAppsTitle,
        "work",
        "work apps",
        "work profile",
        "quiet mode",
        "pause",
    )
    val wakeUpAlarmMatch = matchesFilter(
        trimmedQuery,
        wakeUpAlarmTitle,
        "wake",
        "wake off",
        "wake on",
        "alarm",
        "sleep",
        "morning",
    )
    val showQuickTogglesCard = !isSearching || workAppsMatch || wakeUpAlarmMatch

    // Group 1 labels: Home Layout & Folders
    val homeFoldersGroupTitle = stringResource(R.string.settings_group_home_folders)
    val managePagesTitle = stringResource(R.string.settings_manage_pages_title)
    val folderLabelsTitle = stringResource(R.string.settings_show_folder_labels)
    val hideDesktopFoldersTitle = stringResource(R.string.settings_hide_desktop_folders)
    val folderPopupShowLabelsTitle = stringResource(R.string.settings_folder_popup_show_labels)
    val drawerShowAppNamesTitle = stringResource(R.string.settings_drawer_show_app_names)
    val homeDoubleTapTitle = stringResource(R.string.settings_home_double_tap_title)
    val edgePanelTitle = stringResource(R.string.settings_edge_panel_title)
    val edgePanelWidthTitle = stringResource(R.string.settings_edge_panel_width)
    val edgePanelLengthTitle = stringResource(R.string.settings_edge_panel_length)
    val edgePanelPositionTitle = stringResource(R.string.settings_edge_panel_position)
    val edgePanelAppsTitle = stringResource(R.string.settings_edge_panel_apps)

    val homeFoldersHeaderMatch = matchesFilter(trimmedQuery, homeFoldersGroupTitle, "home", "layout", "folders", "pages", "screens", "edge", "panel", "bar", "popup", "drawer", "gesture", "gestures", "double tap")
    val managePagesMatch = homeFoldersHeaderMatch || matchesFilter(trimmedQuery, managePagesTitle, "pages", "homescreen", "home screen", "blank", "default", "add", "delete")
    val folderLabelsMatch = homeFoldersHeaderMatch || matchesFilter(trimmedQuery, folderLabelsTitle, "folder", "labels", "names")
    val hideDesktopFoldersMatch = homeFoldersHeaderMatch || matchesFilter(
        trimmedQuery,
        hideDesktopFoldersTitle,
        "hide",
        "desktop",
        "folder",
        "folders",
        "icons",
        "radial",
        "veil orb",
        "orb",
        "clean",
        "minimal",
    )
    val folderPopupShowLabelsMatch = homeFoldersHeaderMatch || matchesFilter(
        trimmedQuery,
        folderPopupShowLabelsTitle,
        "names",
        "labels",
        "popup",
        "pop-up",
        "tile",
        "icon",
    )
    val drawerShowAppNamesMatch = homeFoldersHeaderMatch || matchesFilter(
        trimmedQuery,
        drawerShowAppNamesTitle,
        "drawer",
        "all apps",
        "names",
        "labels",
        "app",
        "tile",
    )
    val homeDoubleTapMatch = homeFoldersHeaderMatch || matchesFilter(
        trimmedQuery,
        homeDoubleTapTitle,
        "double tap",
        "double-tap",
        "gesture",
        "gestures",
        "lock",
        "lock screen",
        "sleep",
        "screen off",
        "app drawer",
        "quick settings",
        "home",
    )
    val edgePanelMatch = homeFoldersHeaderMatch || matchesFilter(
        trimmedQuery,
        edgePanelTitle,
        edgePanelWidthTitle,
        edgePanelLengthTitle,
        edgePanelPositionTitle,
        edgePanelAppsTitle,
        "edge",
        "panel",
        "handle",
        "bar",
        "sidebar",
        "thickness",
        "width",
        "length",
        "overlay",
        "apps",
        "float",
    )
    val showGroupHomeFolders = !isSearching ||
        folderLabelsMatch ||
        hideDesktopFoldersMatch ||
        folderPopupShowLabelsMatch ||
        drawerShowAppNamesMatch ||
        homeDoubleTapMatch ||
        edgePanelMatch

    // Group 2 labels: Icons & Theme
    val iconsThemeGroupTitle = stringResource(R.string.settings_group_icons_theme)
    val wallpaperStylesThemesTitle = stringResource(R.string.settings_wallpaper_style_title)
    val iconPackTitle = stringResource(R.string.settings_icon_style)
    val iconSizeTitle = stringResource(R.string.settings_menu_icon_size)

    val iconsThemeHeaderMatch = matchesFilter(
        trimmedQuery,
        iconsThemeGroupTitle,
        wallpaperStylesThemesTitle,
        "icon",
        "theme",
        "themes",
        "style",
        "styles",
        "wallpaper",
        "glass",
    )
    val wallpaperStylesThemesMatch = iconsThemeHeaderMatch || matchesFilter(
        trimmedQuery,
        wallpaperStylesThemesTitle,
        "wallpaper",
        "style",
        "styles",
        "theme",
        "themes",
        "glass",
        "frosted",
        "obsidian",
        "liquid",
        "preset",
        "override",
        "dynamic weather",
        "weather",
        "effects",
        "rain",
        "fog",
        "storm",
        "overcast",
        "sun",
        "adaptive night contrast",
        "extra dim",
        "brightness",
        "threshold",
        "contrast",
        "luminance",
        "night",
    )
    val iconPackMatch = iconsThemeHeaderMatch || matchesFilter(trimmedQuery, iconPackTitle, "icon", "pack", "nova", "adw", "filled", "color", "style")
    val iconSizeMatch = iconsThemeHeaderMatch || matchesFilter(trimmedQuery, iconSizeTitle, "icon", "size", "scale", "folder", "color", "palette")
    val showGroupIconsTheme = !isSearching ||
        wallpaperStylesThemesMatch ||
        iconPackMatch ||
        iconSizeMatch

    // Group 3 labels: Veil Orb
    val actionGroupTitle = stringResource(R.string.settings_group_action_button)
    val fanFoldersTitle = stringResource(R.string.settings_fan_folders_title)
    val actionButtonHapticTitle = stringResource(R.string.settings_action_button_haptic_title)
    val miniSearchOrbTitle = stringResource(R.string.settings_mini_search_orb_title)
    val bedtimeSpotifyToggleTitle = stringResource(R.string.settings_bedtime_spotify_enabled_title)
    val bedtimeSpotifyManualOverrideTitle = stringResource(R.string.settings_bedtime_spotify_manual_override_title)
    val bedtimeSpotifySlotsTitle = stringResource(R.string.settings_bedtime_spotify_slots_title)
    val bedtimeSpotifyPositionTitle = stringResource(R.string.settings_bedtime_spotify_position_title)
    val radialTierSlideDistanceTitle = stringResource(R.string.settings_radial_tier_slide_distance_title)
    val actionHeaderMatch = matchesFilter(
        trimmedQuery,
        actionGroupTitle,
        fanFoldersTitle,
        actionButtonHapticTitle,
        miniSearchOrbTitle,
        bedtimeSpotifyToggleTitle,
        bedtimeSpotifyManualOverrideTitle,
        bedtimeSpotifySlotsTitle,
        bedtimeSpotifyPositionTitle,
        radialTierSlideDistanceTitle,
        "veil orb",
        "orb",
        "mini orb",
        "blue orb",
        "spotify orb",
        "music orb",
        "bedtime",
        "spotify",
        "playlist",
        "playlists",
        "slot",
        "slots",
        "reorder",
        "position",
        "reset",
        "sleep",
        "music",
        "music note",
        "always show",
        "show now",
        "override",
        "manual",
        "amber",
        "green",
        "action",
        "swipe",
        "tap",
        "1-tap",
        "2-tap",
        "double tap",
        "quick search",
        "shortcut",
        "gesture",
        "up",
        "down",
        "left",
        "right",
        "fan",
        "radial",
        "tier",
        "slide",
        "distance",
        "sensitivity",
        "threshold",
        "haptic",
        "haptics",
        "vibration",
        "vibrate",
        "tactile",
        "click",
        "tick",
        "feedback",
        "folder",
        "folders",
        "new folder",
        "desktop",
        "reorder",
        "order",
        "move",
        "position",
    )
    val showGroupActionButton = !isSearching || actionHeaderMatch

    // Group 4 labels: Notifications, System & Backup
    val systemGroupTitle = stringResource(R.string.settings_group_notifications_system)
    val notificationsMasterTitle = stringResource(R.string.settings_notifications_master_title)
    val appBubbleBoxTitle = stringResource(R.string.settings_app_bubble_box_title)
    val privacyTitle = stringResource(R.string.settings_notification_privacy_title)
    val quickReplyBubblesTitle = stringResource(R.string.settings_quick_reply_bubbles_title)
    val allowedContactsTitle = stringResource(R.string.settings_allowed_contacts_title)
    val statusBarTitle = stringResource(R.string.settings_show_system_bars)
    val autoKeyboardTitle = stringResource(R.string.settings_auto_open_drawer_keyboard)
    val defaultHomeTitle = stringResource(R.string.settings_default_home)
    val exportBackupTitle = stringResource(R.string.settings_backup_export)
    val importBackupTitle = stringResource(R.string.settings_backup_import)

    val systemHeaderMatch = matchesFilter(trimmedQuery, systemGroupTitle, "notification", "notifications", "access", "listener", "system", "backup", "privacy", "keyboard", "drawer", "quick reply", "bubble", "box", "glass", "contacts", "reply", "sms", "messages")
    val notificationsMasterMatch = systemHeaderMatch || matchesFilter(trimmedQuery, notificationsMasterTitle, "notification", "notifications", "all", "master", "orb", "bubble", "box", "badge", "alert", "clear")
    val appBubbleBoxMatch = systemHeaderMatch || matchesFilter(trimmedQuery, appBubbleBoxTitle, "app", "bubble", "notification", "box")
    val privacyMatch = systemHeaderMatch || matchesFilter(trimmedQuery, privacyTitle, "privacy", "preview", "notification", "alert")
    val quickReplyMatch = systemHeaderMatch || matchesFilter(trimmedQuery, quickReplyBubblesTitle, allowedContactsTitle, "quick reply", "quick-reply", "bubble", "bubbles", "contact", "contacts", "favorite", "selected", "reply", "sms", "messages")
    val statusBarMatch = systemHeaderMatch || matchesFilter(trimmedQuery, statusBarTitle, "status bar", "system bar", "fullscreen", "hide", "swipe")
    val autoKeyboardMatch = systemHeaderMatch || matchesFilter(trimmedQuery, autoKeyboardTitle, "keyboard", "drawer", "all apps", "search")
    val defaultHomeMatch = systemHeaderMatch || matchesFilter(trimmedQuery, defaultHomeTitle, "default", "home", "launcher")
    val backupMatch = systemHeaderMatch || matchesFilter(trimmedQuery, exportBackupTitle, importBackupTitle, "backup", "export", "import", "restore", "json")
    val showGroupNotificationsSystem = !isSearching || notificationsMasterMatch || appBubbleBoxMatch || privacyMatch || quickReplyMatch || statusBarMatch || autoKeyboardMatch || defaultHomeMatch || backupMatch

    // Group 4.6 labels: Maps & Places Search
    val mapsPlacesGroupTitle = stringResource(R.string.settings_group_maps_places)
    val placesApiKeyTitle = stringResource(R.string.settings_places_api_key_title)
    val placesLocationBiasTitle = stringResource(R.string.settings_places_location_bias_title)
    val mapsPlacesHeaderMatch = matchesFilter(
        trimmedQuery,
        mapsPlacesGroupTitle,
        "maps",
        "places",
        "navigation",
        "search",
        "near me",
        "location",
        "autocomplete",
    )
    val placesLocationBiasMatch = mapsPlacesHeaderMatch || matchesFilter(
        trimmedQuery,
        placesLocationBiasTitle,
        "location",
        "near me",
        "nearby",
        "gps",
        "permission",
        "bias",
    )
    val placesApiKeyMatch = mapsPlacesHeaderMatch || matchesFilter(
        trimmedQuery,
        placesApiKeyTitle,
        "places",
        "google places",
        "api key",
        "key",
        "autocomplete",
        "address",
    )
    val showGroupMapsPlaces = !isSearching || placesLocationBiasMatch || placesApiKeyMatch

    // Group 5 labels: Health Edge Pill
    val healthPillGroupTitle = stringResource(R.string.settings_group_health_pill)
    val healthPillEnabledTitle = stringResource(R.string.settings_health_pill_enabled_title)
    val healthMetricsTitle = stringResource(R.string.settings_health_metrics_title)
    val healthStepGoalTitle = stringResource(R.string.settings_health_step_goal_title)
    val healthCalorieGoalTitle = stringResource(R.string.settings_health_calorie_goal_title)

    val healthPillHeaderMatch = matchesFilter(
        trimmedQuery,
        healthPillGroupTitle,
        healthPillEnabledTitle,
        "health",
        "pill",
        "edge",
        "fitness",
    )
    val healthMetricsMatch = healthPillHeaderMatch || matchesFilter(
        trimmedQuery,
        healthMetricsTitle,
        "steps",
        "heart",
        "bpm",
        "sleep",
        "calories",
        "kcal",
        "distance",
        "metrics",
    )
    val healthGoalsMatch = healthPillHeaderMatch || matchesFilter(
        trimmedQuery,
        healthStepGoalTitle,
        healthCalorieGoalTitle,
        "goal",
        "target",
        "steps",
        "calories",
    )
    val showGroupHealthPill = !isSearching ||
        healthPillHeaderMatch ||
        healthMetricsMatch ||
        healthGoalsMatch

    // Group 3.5 labels: Back Tap Gesture
    val backTapGroupTitle = stringResource(R.string.settings_group_back_tap)
    val backTapEnabledTitle = stringResource(R.string.settings_back_tap_enabled_title)
    val backTapCalibrationTitle = stringResource(R.string.settings_back_tap_calibration_title)
    val backTapToleranceTitle = stringResource(R.string.settings_back_tap_tolerance_title)
    val backTapMatch = matchesFilter(
        trimmedQuery,
        backTapGroupTitle,
        backTapEnabledTitle,
        backTapCalibrationTitle,
        backTapToleranceTitle,
        "back tap",
        "back-tap",
        "quick tap",
        "double tap",
        "triple tap",
        "triple-tap",
        "gesture",
        "gestures",
        "register",
        "tolerance",
        "strict",
        "balanced",
        "relaxed",
        "calibrate",
        "calibration",
        "case",
        "haptic",
        "accelerometer",
        "sensor",
        "flashlight",
        "torch",
        "screenshot",
        "open app",
        "media",
        "play",
        "pause",
        "skip",
        "forward",
        "podcast",
    )
    val showGroupBackTap = !isSearching || backTapMatch

    // Group 4.8 labels: Media Auto-Silence (Modes)
    val mediaZenGroupTitle = stringResource(R.string.settings_group_media_zen)
    val mediaZenEnabledTitle = stringResource(R.string.settings_media_zen_enabled_title)
    val mediaZenBluetoothTitle = stringResource(R.string.settings_media_zen_bluetooth_title)
    val mediaZenMatch = matchesFilter(
        trimmedQuery,
        mediaZenGroupTitle,
        mediaZenEnabledTitle,
        mediaZenBluetoothTitle,
        "media",
        "auto-silence",
        "auto silence",
        "silence",
        "dnd",
        "do not disturb",
        "mode",
        "modes",
        "zen",
        "spotify",
        "audible",
        "bluetooth",
        "excluded",
        "device",
        "devices",
        "headphones",
        "audiobook",
        "exceptions",
    )
    val showGroupMediaZen = !isSearching || mediaZenMatch

    // Group 4.9 labels: Game Mode
    val gameModeGroupTitle = stringResource(R.string.settings_group_game_mode)
    val gameModeMatch = matchesFilter(
        trimmedQuery,
        gameModeGroupTitle,
        "game",
        "games",
        "gaming",
        "game mode",
        "dnd",
        "do not disturb",
        "extra games",
        "cooldown",
        "edge panel",
        "orbs",
        "floating",
    )
    val showGroupGameMode = !isSearching || gameModeMatch

    val anyGroupMatched = showQuickTogglesCard || showGroupHomeFolders || showGroupIconsTheme || showGroupActionButton || showGroupBackTap || showGroupHealthPill || showGroupMapsPlaces || showGroupMediaZen || showGroupGameMode || showGroupNotificationsSystem

    val iconStyleSummary = when {
        state.preferences.iconPackPackage != null -> {
            val packLabel = state.installedIconPacks
                .firstOrNull { it.packageName == state.preferences.iconPackPackage }
                ?.label ?: state.preferences.iconPackPackage
            stringResource(R.string.settings_icon_style_pack_prefix, packLabel)
        }
        state.preferences.useVeilGlassIcons -> stringResource(R.string.settings_icon_style_veil_glass)
        state.preferences.useFilledColorIcons -> stringResource(R.string.settings_icon_style_filled_color)
        state.preferences.useMonochromeIcons -> stringResource(R.string.settings_icon_style_monochrome)
        else -> stringResource(R.string.settings_icon_style_original)
    }

    val assignedActionsCount = listOf(
        state.preferences.primaryButtonAppKey,
        state.preferences.doubleTapButtonAppKey,
        state.preferences.secondaryButtonAppKey,
        state.preferences.buttonSwipeLeftAppKey,
        state.preferences.buttonSwipeDownAppKey,
        state.preferences.buttonSwipeRightAppKey,
    ).count { !it.isNullOrBlank() }

    val privacySummary = when (state.preferences.notificationPreviewPrivacy) {
        NotificationPreviewPrivacy.APP_NAME_ONLY -> stringResource(R.string.settings_privacy_app_only)
        NotificationPreviewPrivacy.DOT_ONLY -> stringResource(R.string.settings_privacy_dot_only)
        else -> stringResource(R.string.settings_privacy_full)
    }

    val sheetCornerDp = veilTheme.shape.largeCornerDp.dp
    val sheetShape = RoundedCornerShape(topStart = sheetCornerDp, topEnd = sheetCornerDp)
    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        ),
        exit = fadeOut(
            animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing),
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .veilBottomHomeSwipeToDismiss(
                    enabled = state.isSettingsOpen && !isDismissing && !swipeDismissInFlight,
                    onSwipeUpDismiss = {
                        if (state.isSettingsOpen && !isDismissing && !swipeDismissInFlight) {
                            isDismissing = true
                            swipeDismissInFlight = true
                            subDialog = null
                            dismissController.dismissAll()
                        }
                    },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        enabled = state.isSettingsOpen && !isDismissing && !swipeDismissInFlight,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = requestDismiss,
                    ),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .padding(top = 12.dp)
                    .animateEnterExit(
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { it / 4 },
                            animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing),
                        ),
                    ),
            ) {
                CompositionLocalProvider(LocalContentColor provides sheetVisuals.effectiveContentColor) {
                    val contentColor = LocalContentColor.current
                    val mutedColor = contentColor.copy(alpha = 0.72f)
                    val hairlineColor = contentColor.copy(alpha = 0.14f)
                    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
                    val containerTintColor = contentColor.copy(alpha = 0.08f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .veilSurface(
                                tier = VeilSurfaceTier.OVERLAY,
                                shape = sheetShape,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .testTag("settings_bottom_sheet"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(handleDismissThresholdPx) {
                                    var dragY = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { dragY = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            dragY += dragAmount
                                            if (dragY >= handleDismissThresholdPx) {
                                                dragY = 0f
                                                latestRequestGestureDismiss()
                                            }
                                        },
                                        onDragEnd = { dragY = 0f },
                                        onDragCancel = { dragY = 0f },
                                    )
                                }
                            .padding(top = 12.dp, bottom = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(mutedColor.copy(alpha = 0.45f)),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .veilImeContainerPadding()
                            .nestedScroll(swipeUpAtBottomConnection)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 16.dp),
                    ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.cd_settings_icon),
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = contentColor,
                        softWrap = true,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                        softWrap = true,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = requestGestureDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.picker_done),
                        tint = mutedColor,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.settings_search_placeholder),
                        color = mutedColor,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = mutedColor,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_search_clear),
                                tint = mutedColor,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor.copy(alpha = 0.7f),
                    unfocusedBorderColor = hairlineColor,
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
                    focusedContainerColor = containerTintColor,
                    unfocusedContainerColor = containerTintColor,
                    cursorColor = accentColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .veilFocusGuard(scrollKey = searchQuery)
                    .testTag("settings_search_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (!anyGroupMatched) {
                VeilCard(
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = wallpaperLuma,
                    isAdaptiveNightActive = isNightActive,
                    contentPadding = PaddingValues(vertical = 24.dp, horizontal = 16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.settings_search_empty, trimmedQuery),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showQuickTogglesCard) {
                    val showWorkAppsRow = workUserHandle != null && (!isSearching || workAppsMatch)
                    val showWakeAlarmRow = !isSearching || wakeUpAlarmMatch
                    if (showWorkAppsRow || showWakeAlarmRow) {
                        VeilCard(
                            tier = VeilSurfaceTier.ELEVATED,
                            wallpaperLuminance = wallpaperLuma,
                            isAdaptiveNightActive = isNightActive,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_card_quick_toggles"),
                        ) {
                            if (showWorkAppsRow) {
                                SettingsSwitchRow(
                                    title = workAppsTitle,
                                    subtitle = stringResource(
                                        if (isWorkProfileActive) {
                                            R.string.settings_work_apps_desc_active
                                        } else {
                                            R.string.settings_work_apps_desc_paused
                                        },
                                    ),
                                    checked = isWorkProfileActive,
                                    onCheckedChange = { newChecked ->
                                        val targetHandle = workUserHandle
                                        if (userManager != null && targetHandle != null) {
                                            val enableQuietMode = !newChecked
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                                try {
                                                    val accepted = userManager.requestQuietModeEnabled(
                                                        enableQuietMode,
                                                        targetHandle,
                                                    )
                                                    isWorkProfileActive = if (accepted) {
                                                        newChecked
                                                    } else {
                                                        !runCatching {
                                                            userManager.isQuietModeEnabled(targetHandle)
                                                        }.getOrDefault(false)
                                                    }
                                                } catch (_: SecurityException) {
                                                    Toast.makeText(
                                                        context,
                                                        workProfileDefaultLauncherMsg,
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                    isWorkProfileActive = !runCatching {
                                                        userManager.isQuietModeEnabled(targetHandle)
                                                    }.getOrDefault(false)
                                                }
                                            } else {
                                                isWorkProfileActive = !runCatching {
                                                    userManager.isQuietModeEnabled(targetHandle)
                                                }.getOrDefault(false)
                                            }
                                        }
                                    },
                                    testTag = "setting_work_apps",
                                )
                            }
                            if (showWorkAppsRow && showWakeAlarmRow) {
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                            if (showWakeAlarmRow) {
                                val isWakeAlarmOn = state.preferences.wakeUpAlarmEnabled
                                SettingsSwitchRow(
                                    title = wakeUpAlarmTitle,
                                    subtitle = stringResource(
                                        if (isWakeAlarmOn) {
                                            R.string.settings_wake_up_alarm_desc_on
                                        } else {
                                            R.string.settings_wake_up_alarm_desc_off
                                        },
                                    ),
                                    checked = isWakeAlarmOn,
                                    onCheckedChange = onToggleWakeUpAlarm,
                                    testTag = "setting_wake_up_alarm",
                                )
                            }
                        }
                    }
                }

                // 1) Home Layout & Folders
                if (showGroupHomeFolders) {
                    val isExpanded = isSearching || SettingsGroupId.HOME_FOLDERS in expandedGroups
                    SettingsAccordionCard(
                        icon = Icons.Outlined.Dashboard,
                        title = homeFoldersGroupTitle,
                        summary = stringResource(
                            R.string.settings_summary_home_folders,
                            state.preferences.folders.size,
                            state.preferences.headerWidgets.size,
                        ),
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.HOME_FOLDERS) },
                        testTag = "settings_card_home_folders",
                    ) {

                        if (!isSearching || managePagesMatch) {
                            val activePageCount = state.preferences.pages.size.coerceIn(
                                HomePageDefaults.MIN_PAGES,
                                HomePageDefaults.MAX_PAGES,
                            )
                            SettingsActionRow(
                                title = managePagesTitle,
                                subtitle = if (activePageCount >= HomePageDefaults.MAX_PAGES) {
                                    stringResource(
                                        R.string.settings_manage_pages_summary_max,
                                        activePageCount,
                                        HomePageDefaults.MAX_PAGES,
                                    )
                                } else {
                                    stringResource(
                                        R.string.settings_manage_pages_summary,
                                        activePageCount,
                                        HomePageDefaults.MAX_PAGES,
                                    )
                                },
                                onClick = { subDialog = SettingsSubDialog.ManagePages },
                                testTag = "setting_manage_pages",
                            )
                            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))
                        }

                        if (!isSearching || folderLabelsMatch) {
                            SettingsSwitchRow(
                                title = folderLabelsTitle,
                                subtitle = stringResource(R.string.settings_show_folder_labels_desc),
                                checked = state.preferences.showFolderLabels,
                                onCheckedChange = onSetShowFolderLabels,
                                testTag = "setting_show_folder_labels",
                            )
                        }

                        if (!isSearching || hideDesktopFoldersMatch) {
                            SettingsSwitchRow(
                                title = hideDesktopFoldersTitle,
                                subtitle = stringResource(R.string.settings_hide_desktop_folders_desc),
                                checked = state.preferences.hideDesktopFolders,
                                onCheckedChange = onSetHideDesktopFolders,
                                testTag = "setting_hide_desktop_folders",
                            )
                        }

                        if (!isSearching || folderPopupShowLabelsMatch) {
                            SettingsSwitchRow(
                                title = folderPopupShowLabelsTitle,
                                subtitle = stringResource(R.string.settings_folder_popup_show_labels_desc),
                                checked = state.preferences.folderPopupShowLabels,
                                onCheckedChange = onSetFolderPopupShowLabels,
                                testTag = "setting_folder_popup_show_labels",
                            )
                        }

                        if (!isSearching || drawerShowAppNamesMatch) {
                            SettingsSwitchRow(
                                title = drawerShowAppNamesTitle,
                                subtitle = stringResource(R.string.settings_drawer_show_app_names_desc),
                                checked = state.preferences.drawerShowAppNames,
                                onCheckedChange = onSetDrawerShowAppNames,
                                testTag = "setting_drawer_show_app_names",
                            )
                        }

                        if (!isSearching || homeDoubleTapMatch) {
                            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = homeDoubleTapTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor,
                                )
                                Text(
                                    text = stringResource(R.string.settings_home_double_tap_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mutedColor,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                val doubleTapOptions = listOf(
                                    HomeDoubleTapAction.LOCK_SCREEN to stringResource(R.string.settings_double_tap_lock_screen),
                                    HomeDoubleTapAction.APP_DRAWER to stringResource(R.string.settings_double_tap_app_drawer),
                                    HomeDoubleTapAction.QUICK_SETTINGS to stringResource(R.string.settings_double_tap_quick_settings),
                                    HomeDoubleTapAction.NONE to stringResource(R.string.settings_double_tap_none),
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(doubleTapOptions, key = { it.first }) { (actionId, label) ->
                                        val selected = state.preferences.homeDoubleTapAction == actionId
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSetHomeDoubleTapAction(actionId) },
                                            label = { Text(label, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = Color.Transparent,
                                                labelColor = mutedColor,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = hairlineColor,
                                                selectedBorderColor = accentColor.copy(alpha = 0.55f),
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("setting_home_double_tap_$actionId"),
                                        )
                                    }
                                }
                            }
                        }

                        if (!isSearching || edgePanelMatch) {
                            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))
                            SettingsSwitchRow(
                                title = edgePanelTitle,
                                subtitle = stringResource(R.string.settings_edge_panel_desc),
                                checked = state.preferences.edgePanelEnabled,
                                onCheckedChange = onSetEdgePanelEnabled,
                                testTag = "setting_edge_panel_enabled",
                            )

                            if (state.preferences.edgePanelEnabled || isSearching) {
                                Spacer(modifier = Modifier.height(6.dp))
                                SettingsStepperControl(
                                    label = edgePanelWidthTitle,
                                    valueText = { "${it.roundToInt()} dp" },
                                    value = state.preferences.edgePanelHandleWidthDp,
                                    valueRange = EdgePanelDefaults.MIN_HANDLE_WIDTH_DP..EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
                                    step = 1f,
                                    accentColor = accentColor,
                                    onValueChange = onSetEdgePanelHandleWidthDp,
                                    testTag = "setting_edge_panel_width_stepper",
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsStepperControl(
                                    label = edgePanelLengthTitle,
                                    valueText = { "${(it * 100f).roundToInt()}%" },
                                    value = state.preferences.edgePanelHandleHeightFraction,
                                    valueRange = EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION..EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION,
                                    step = 0.05f,
                                    accentColor = accentColor,
                                    onValueChange = onSetEdgePanelHandleHeightFraction,
                                    testTag = "setting_edge_panel_length_stepper",
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                SettingsStepperControl(
                                    label = edgePanelPositionTitle,
                                    valueText = { "${(it * 100f).roundToInt()}%" },
                                    value = state.preferences.edgePanelHandleOffsetYFraction,
                                    valueRange = EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION..EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION,
                                    step = 0.05f,
                                    accentColor = accentColor,
                                    onValueChange = onSetEdgePanelHandleOffsetYFraction,
                                    testTag = "setting_edge_panel_position_stepper",
                                )
                                SettingsActionRow(
                                    title = edgePanelAppsTitle,
                                    subtitle = stringResource(
                                        R.string.settings_edge_panel_apps_count,
                                        state.preferences.edgePanelAppKeys.size,
                                    ),
                                    onClick = { subDialog = SettingsSubDialog.PickEdgePanelApps },
                                    testTag = "setting_edge_panel_apps",
                                )
                            }
                        }
                    }
                }

                // 3) Icons & Theme
                if (showGroupIconsTheme) {
                    val isExpanded = isSearching || SettingsGroupId.ICONS_THEME in expandedGroups
                    SettingsAccordionCard(
                        icon = Icons.Outlined.Palette,
                        title = iconsThemeGroupTitle,
                        summary = "$iconStyleSummary · ${(state.preferences.menuIconScale * 100).roundToInt()}%",
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.ICONS_THEME) },
                        testTag = "settings_card_icons_theme",
                    ) {
                        if (!isSearching || wallpaperStylesThemesMatch) {
                            SettingsActionRow(
                                title = wallpaperStylesThemesTitle,
                                subtitle = stringResource(R.string.settings_wallpaper_style_desc),
                                onClick = onOpenWallpaperStylesAndThemes,
                                testTag = "setting_wallpaper_styles_themes",
                            )
                            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 6.dp))
                        }

                        if (!isSearching || iconPackMatch) {
                            SettingsActionRow(
                                title = iconPackTitle,
                                subtitle = iconStyleSummary,
                                onClick = { subDialog = SettingsSubDialog.PickIconStyle },
                                testTag = "setting_icon_style",
                            )
                        }

                        if (!isSearching || iconSizeMatch) {
                            val clampedIconScale = state.preferences.menuIconScale.coerceIn(0.80f, 2.20f)
                            val iconScalePercent = (clampedIconScale * 100f).roundToInt()
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = iconSizeTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                            )
                            Text(
                                text = stringResource(R.string.settings_menu_icon_size_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = mutedColor,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            VeilStepperControl(
                                valueLabel = "$iconScalePercent%",
                                onDecrement = {
                                    val next = (((iconScalePercent - 5).coerceAtLeast(80)) / 100f)
                                    onSetMenuIconScale(next)
                                },
                                onIncrement = {
                                    val next = (((iconScalePercent + 5).coerceAtMost(220)) / 100f)
                                    onSetMenuIconScale(next)
                                },
                                canDecrement = iconScalePercent > 80,
                                canIncrement = iconScalePercent < 220,
                                decrementContentDescription = stringResource(R.string.cd_stepper_decrease, iconSizeTitle),
                                incrementContentDescription = stringResource(R.string.cd_stepper_increase, iconSizeTitle),
                                accentColor = accentColor,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                decrementTestTag = "setting_menu_icon_size_decrease",
                                incrementTestTag = "setting_menu_icon_size_increase",
                                valueTestTag = "setting_menu_icon_size_value",
                                modifier = Modifier.testTag("setting_menu_icon_size_stepper"),
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            UnifiedColorScaleControl(
                                label = stringResource(R.string.settings_global_folder_color_title),
                                subtitle = stringResource(R.string.settings_global_folder_color_desc),
                                selectedArgb = state.preferences.globalFolderColorArgb,
                                defaultLabel = stringResource(R.string.settings_color_default),
                                onSelectArgb = onSetGlobalFolderColorArgb,
                                defaultTestTag = "setting_global_folder_color_default",
                                scaleTestTag = "setting_global_folder_color_scale",
                                hexInputTestTag = "setting_global_folder_color_hex_input",
                                previewContent = { previewColor ->
                                    val resolved = resolveAdaptiveContrastColor(
                                        previewColor ?: accentColor,
                                        adaptiveContrast,
                                    )
                                    val previewCd = stringResource(R.string.cd_global_folder_color_preview)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(containerTintColor)
                                            .border(
                                                width = 1.25.dp,
                                                color = if (previewColor != null) {
                                                    resolved.copy(alpha = 0.65f)
                                                } else {
                                                    hairlineStrongColor
                                                },
                                                shape = CircleShape,
                                            )
                                            .semantics { contentDescription = previewCd }
                                            .testTag("setting_global_folder_color_preview"),
                                    ) {
                                        FolderVectorGlyph(
                                            iconKey = FolderIconKey.DEFAULT,
                                            useFilledColor = state.preferences.useFilledColorIcons,
                                            tint = resolved,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }

                // 4) Veil Orb Settings (Interactive cross-pad with 1-Tap/2-Tap + Fan folders)
                if (showGroupActionButton) {
                    val isExpanded = isSearching || SettingsGroupId.ACTION_BUTTON in expandedGroups
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(actionButtonBringIntoView),
                    ) {
                        SettingsAccordionCard(
                            icon = Icons.Outlined.Gamepad,
                            title = actionGroupTitle,
                            summary = stringResource(R.string.settings_summary_action_button, assignedActionsCount),
                            expanded = isExpanded,
                            accentColor = accentColor,
                            onToggle = { toggleGroup(SettingsGroupId.ACTION_BUTTON) },
                            testTag = "settings_card_action_button",
                        ) {
                            ActionButtonSettingsContent(
                                primaryButtonApp = state.primaryButtonApp,
                                doubleTapButtonApp = state.doubleTapButtonApp,
                                secondaryButtonApp = state.secondaryButtonApp,
                                swipeLeftButtonApp = state.swipeLeftButtonApp,
                                swipeDownButtonApp = state.swipeDownButtonApp,
                                swipeRightButtonApp = state.swipeRightButtonApp,
                                appPackIcons = state.appPackIcons,
                                useMonochromeIcons = state.preferences.useMonochromeIcons,
                                useFilledColorIcons = state.preferences.useFilledColorIcons,
                                actionButtonHorizontalBias = state.preferences.actionButtonHorizontalBias,
                                actionButtonVerticalBias = state.preferences.actionButtonVerticalBias,
                                actionButtonHapticEnabled = state.preferences.actionButtonHapticEnabled,
                                miniSearchOrbEnabled = state.preferences.miniSearchOrbEnabled,
                                bedtimeSpotifyEnabled = state.preferences.bedtimeSpotifyEnabled,
                                bedtimeSpotifyManualOverrideEnabled = state.preferences.isBedtimeSpotifyManualOverrideEnabled,
                                bedtimeSpotifySlots = state.bedtimeSpotifySlots,
                                defaultSpotifySleepPlaylistId = state.preferences.defaultSpotifySleepPlaylistId,
                                bedtimeSpotifyOrbHorizontalBias = state.preferences.bedtimeSpotifyOrbHorizontalBias,
                                bedtimeSpotifyOrbVerticalBias = state.preferences.bedtimeSpotifyOrbVerticalBias,
                                spotifyConnectionState = spotifyConnectionState,
                                radialTierSlideDistanceDp = state.preferences.radialTierSlideDistanceDp,
                                homeFolders = state.homeFolders,
                                folderPackIcons = state.folderPackIcons,
                                fanFoldersTitle = fanFoldersTitle,
                                accentColor = accentColor,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                onPickPrimaryButton = { subDialog = SettingsSubDialog.PickPrimaryButton },
                                onPickDoubleTapButton = { subDialog = SettingsSubDialog.PickDoubleTapButton },
                                onPickSecondaryButton = { subDialog = SettingsSubDialog.PickSecondaryButton },
                                onPickSwipeLeftButton = { subDialog = SettingsSubDialog.PickSwipeLeftButton },
                                onPickSwipeDownButton = { subDialog = SettingsSubDialog.PickSwipeDownButton },
                                onPickSwipeRightButton = { subDialog = SettingsSubDialog.PickSwipeRightButton },
                                onResetActionButtonPosition = onResetActionButtonPosition,
                                onMoveActionButtonOnHome = onMoveActionButtonOnHome,
                                onSetActionButtonHapticEnabled = onSetActionButtonHapticEnabled,
                                onSetMiniSearchOrbEnabled = onSetMiniSearchOrbEnabled,
                                onSetBedtimeSpotifyEnabled = onSetBedtimeSpotifyEnabled,
                                onSetBedtimeSpotifyManualOverrideEnabled = onSetBedtimeSpotifyManualOverrideEnabled,
                                onEditBedtimeSpotifySlot = { slotIdx ->
                                    subDialog = SettingsSubDialog.EditBedtimeSpotifySlot(slotIdx)
                                },
                                onSwapBedtimeSpotifySlots = onSwapBedtimeSpotifyPlaylistSlots,
                                onMoveBedtimeSpotifyOrbOnHome = onMoveBedtimeSpotifyOrbOnHome,
                                onResetBedtimeSpotifyOrbPosition = onResetBedtimeSpotifyOrbPosition,
                                onAuthorizeSpotify = onAuthorizeSpotify,
                                onSetRadialTierSlideDistanceDp = onSetRadialTierSlideDistanceDp,
                                onCreateFanFolder = onCreateFanFolder,
                                onEditFanFolder = onEditFanFolder,
                                onMoveFolderToDesktop = onMoveFolderToDesktop,
                                onReorderFanFolders = onReorderFanFolders,
                            )
                        }
                    }
                }

                // 3.5) Back Tap Gesture
                if (showGroupBackTap) {
                    val isExpanded = isSearching || SettingsGroupId.BACK_TAP in expandedGroups
                    val resolvedTolerance = BackTapTolerance.fromKey(state.preferences.backTapTolerance)
                    val toleranceLabel = stringResource(
                        when (resolvedTolerance) {
                            BackTapTolerance.STRICT -> R.string.settings_back_tap_tolerance_strict
                            BackTapTolerance.BALANCED -> R.string.settings_back_tap_tolerance_balanced
                            BackTapTolerance.RELAXED -> R.string.settings_back_tap_tolerance_relaxed
                        },
                    )
                    val doubleLabel = backTapSummaryActionLabel(
                        action = state.preferences.backTapDoubleAction,
                        appPackage = state.preferences.backTapDoubleAppPackage,
                        allApps = allApps,
                    )
                    val tripleLabel = backTapSummaryActionLabel(
                        action = state.preferences.backTapTripleAction,
                        appPackage = state.preferences.backTapTripleAppPackage,
                        allApps = allApps,
                    )
                    val backTapSummary = if (state.preferences.backTapEnabled) {
                        stringResource(
                            R.string.settings_back_tap_summary_on,
                            toleranceLabel,
                            doubleLabel,
                            tripleLabel,
                        )
                    } else {
                        stringResource(R.string.settings_back_tap_summary_off)
                    }
                    SettingsAccordionCard(
                        icon = Icons.Outlined.TouchApp,
                        title = backTapGroupTitle,
                        summary = backTapSummary,
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.BACK_TAP) },
                        testTag = "settings_card_back_tap",
                    ) {
                        BackTapSettingsContent(
                            enabled = state.preferences.backTapEnabled,
                            tolerance = resolvedTolerance,
                            doubleProfile = state.preferences.backTapDoubleProfile,
                            tripleProfile = state.preferences.backTapTripleProfile,
                            doubleAction = state.preferences.backTapDoubleAction,
                            doubleAppPackage = state.preferences.backTapDoubleAppPackage,
                            tripleAction = state.preferences.backTapTripleAction,
                            tripleAppPackage = state.preferences.backTapTripleAppPackage,
                            hapticEnabled = state.preferences.backTapHapticEnabled,
                            hasNotificationListenerAccess = state.hasNotificationListenerAccess,
                            allApps = allApps,
                            useMonochromeIcons = state.preferences.useMonochromeIcons,
                            appPackIcons = state.appPackIcons,
                            onSetEnabled = onSetBackTapEnabled,
                            onSetTolerance = { selected -> onSetBackTapTolerance(selected.key) },
                            onRegisterDoubleTap = { subDialog = SettingsSubDialog.RegisterBackTapDouble },
                            onResetDoubleTapProfile = { onSetBackTapDoubleProfile(null) },
                            onRegisterTripleTap = { subDialog = SettingsSubDialog.RegisterBackTapTriple },
                            onResetTripleTapProfile = { onSetBackTapTripleProfile(null) },
                            onSetDoubleAction = onSetBackTapDoubleAction,
                            onPickDoubleApp = { subDialog = SettingsSubDialog.PickBackTapDoubleApp },
                            onSetTripleAction = onSetBackTapTripleAction,
                            onPickTripleApp = { subDialog = SettingsSubDialog.PickBackTapTripleApp },
                            onSetHapticEnabled = onSetBackTapHapticEnabled,
                            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                            onOpenAccessibilitySettings = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                }
                            },
                        )
                    }
                }

                // 4.5) Health Edge Pill
                if (showGroupHealthPill) {
                    val isExpanded = isSearching || SettingsGroupId.HEALTH_PILL in expandedGroups
                    val healthSummary = if (state.preferences.healthEdgePillEnabled) {
                        val connStatus = if (state.healthMetrics.hasAnyReadPermission) {
                            stringResource(R.string.settings_health_summary_connected)
                        } else {
                            stringResource(R.string.settings_health_summary_not_connected)
                        }
                        stringResource(
                            R.string.settings_health_summary_on,
                            state.preferences.healthEdgePillMetrics.size,
                            connStatus,
                        )
                    } else {
                        stringResource(R.string.settings_health_summary_off)
                    }

                    SettingsAccordionCard(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = healthPillGroupTitle,
                        summary = healthSummary,
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.HEALTH_PILL) },
                        testTag = "settings_card_health_pill",
                    ) {
                        if (!isSearching || healthPillHeaderMatch) {
                            SettingsSwitchRow(
                                title = healthPillEnabledTitle,
                                subtitle = stringResource(R.string.settings_health_pill_enabled_desc),
                                checked = state.preferences.healthEdgePillEnabled,
                                onCheckedChange = onSetHealthEdgePillEnabled,
                                testTag = "setting_health_pill_enabled",
                            )
                        }

                        if (!isSearching || healthMetricsMatch) {
                            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))
                            Text(
                                text = healthMetricsTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                            )
                            Text(
                                text = stringResource(R.string.settings_health_metrics_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedColor,
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            val metricRows = listOf(
                                Triple(HealthMetricType.STEPS, R.string.settings_health_metric_steps, Color(0xFF22C55E)),
                                Triple(HealthMetricType.HEART_RATE, R.string.settings_health_metric_heart_rate, Color(0xFFEF4444)),
                                Triple(HealthMetricType.SLEEP, R.string.settings_health_metric_sleep, Color(0xFF818CF8)),
                                Triple(HealthMetricType.ACTIVE_CALORIES, R.string.settings_health_metric_calories, Color(0xFFF59E0B)),
                                Triple(HealthMetricType.DISTANCE, R.string.settings_health_metric_distance, Color(0xFF38BDF8)),
                            )
                            val selectedSet = state.preferences.healthEdgePillMetrics
                            metricRows.forEach { (metricType, labelRes, dotColor) ->
                                val isChecked = metricType.key in selectedSet
                                val isOnlySelected = isChecked && selectedSet.size <= 1
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !isOnlySelected) {
                                            onToggleHealthMetric(metricType.key)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("setting_health_metric_${metricType.key}"),
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            if (!isOnlySelected) {
                                                onToggleHealthMetric(metricType.key)
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = dotColor,
                                            uncheckedColor = mutedColor,
                                            checkmarkColor = Color(0xFF06131A),
                                        ),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                        ),
                                        color = if (isChecked) contentColor else mutedColor,
                                    )
                                }
                            }
                        }

                        if (!isSearching || healthGoalsMatch) {
                            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))
                            val intFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
                            val currentStepGoal = state.preferences.healthStepGoal.coerceIn(
                                HealthEdgePillDefaults.MIN_STEP_GOAL,
                                HealthEdgePillDefaults.MAX_STEP_GOAL,
                            )
                            val currentCalorieGoal = state.preferences.healthCalorieGoal.coerceIn(
                                HealthEdgePillDefaults.MIN_CALORIE_GOAL,
                                HealthEdgePillDefaults.MAX_CALORIE_GOAL,
                            )

                            Text(
                                text = healthStepGoalTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            VeilStepperControl(
                                valueLabel = stringResource(
                                    R.string.settings_health_goal_steps_value,
                                    intFmt.format(currentStepGoal),
                                ),
                                onDecrement = {
                                    onSetHealthStepGoal(
                                        (currentStepGoal - 500).coerceAtLeast(HealthEdgePillDefaults.MIN_STEP_GOAL),
                                    )
                                },
                                onIncrement = {
                                    onSetHealthStepGoal(
                                        (currentStepGoal + 500).coerceAtMost(HealthEdgePillDefaults.MAX_STEP_GOAL),
                                    )
                                },
                                canDecrement = currentStepGoal > HealthEdgePillDefaults.MIN_STEP_GOAL,
                                canIncrement = currentStepGoal < HealthEdgePillDefaults.MAX_STEP_GOAL,
                                decrementContentDescription = stringResource(R.string.cd_stepper_decrease, healthStepGoalTitle),
                                incrementContentDescription = stringResource(R.string.cd_stepper_increase, healthStepGoalTitle),
                                accentColor = Color(0xFF22C55E),
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                decrementTestTag = "setting_health_step_goal_decrease",
                                incrementTestTag = "setting_health_step_goal_increase",
                                valueTestTag = "setting_health_step_goal_value",
                                modifier = Modifier.testTag("setting_health_step_goal_stepper"),
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = healthCalorieGoalTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            VeilStepperControl(
                                valueLabel = stringResource(
                                    R.string.settings_health_goal_kcal_value,
                                    intFmt.format(currentCalorieGoal),
                                ),
                                onDecrement = {
                                    onSetHealthCalorieGoal(
                                        (currentCalorieGoal - 50).coerceAtLeast(HealthEdgePillDefaults.MIN_CALORIE_GOAL),
                                    )
                                },
                                onIncrement = {
                                    onSetHealthCalorieGoal(
                                        (currentCalorieGoal + 50).coerceAtMost(HealthEdgePillDefaults.MAX_CALORIE_GOAL),
                                    )
                                },
                                canDecrement = currentCalorieGoal > HealthEdgePillDefaults.MIN_CALORIE_GOAL,
                                canIncrement = currentCalorieGoal < HealthEdgePillDefaults.MAX_CALORIE_GOAL,
                                decrementContentDescription = stringResource(R.string.cd_stepper_decrease, healthCalorieGoalTitle),
                                incrementContentDescription = stringResource(R.string.cd_stepper_increase, healthCalorieGoalTitle),
                                accentColor = Color(0xFFF59E0B),
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                decrementTestTag = "setting_health_calorie_goal_decrease",
                                incrementTestTag = "setting_health_calorie_goal_increase",
                                valueTestTag = "setting_health_calorie_goal_value",
                                modifier = Modifier.testTag("setting_health_calorie_goal_stepper"),
                            )
                        }
                    }
                }

                // 4.6) Maps & Places Search
                if (showGroupMapsPlaces) {
                    val isExpanded = isSearching || SettingsGroupId.MAPS_PLACES in expandedGroups
                    val keySummary = stringResource(
                        if (state.preferences.googlePlacesApiKey.isNotBlank()) {
                            R.string.settings_places_summary_key_set
                        } else {
                            R.string.settings_places_summary_key_missing
                        },
                    )
                    val locSummary = stringResource(
                        if (state.preferences.placesUseLocationBias && state.hasLocationPermission) {
                            R.string.settings_places_summary_location_on
                        } else {
                            R.string.settings_places_summary_location_off
                        },
                    )
                    SettingsAccordionCard(
                        icon = Icons.Outlined.Place,
                        title = mapsPlacesGroupTitle,
                        summary = "$keySummary · $locSummary",
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.MAPS_PLACES) },
                        testTag = "settings_card_maps_places",
                    ) {
                        if (!isSearching || placesLocationBiasMatch) {
                            SettingsSwitchRow(
                                title = placesLocationBiasTitle,
                                subtitle = if (state.hasLocationPermission) {
                                    stringResource(R.string.settings_places_location_bias_desc)
                                } else {
                                    stringResource(R.string.settings_places_location_bias_needs_permission)
                                },
                                checked = state.preferences.placesUseLocationBias,
                                onCheckedChange = { enabled ->
                                    onSetPlacesUseLocationBias(enabled)
                                    if (enabled && !state.hasLocationPermission) {
                                        onRequestPlacesLocationPermission()
                                    }
                                },
                                testTag = "setting_places_use_location",
                            )

                            if (!state.hasLocationPermission) {
                                Spacer(modifier = Modifier.height(6.dp))
                                VeilPillButton(
                                    onClick = onRequestPlacesLocationPermission,
                                    selected = true,
                                    tier = VeilSurfaceTier.SUBTLE,
                                    wallpaperLuminance = wallpaperLuma,
                                    isAdaptiveNightActive = isNightActive,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setting_places_grant_location_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_places_location_grant),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accentColor,
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.settings_places_location_granted),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                                )
                            }
                        }

                        if (!isSearching || placesApiKeyMatch) {
                            var placesKeyInput by remember {
                                mutableStateOf(state.preferences.googlePlacesApiKey)
                            }
                            var lastCommittedPlacesKey by remember {
                                mutableStateOf(state.preferences.googlePlacesApiKey)
                            }
                            var wasPlacesKeyFocused by remember { mutableStateOf(false) }
                            var showPlacesApiKey by remember { mutableStateOf(false) }
                            val focusManager = LocalFocusManager.current

                            LaunchedEffect(state.preferences.googlePlacesApiKey) {
                                val saved = state.preferences.googlePlacesApiKey
                                lastCommittedPlacesKey = saved
                                if (saved != placesKeyInput.trim()) {
                                    placesKeyInput = saved
                                }
                            }

                            fun commitPlacesKey() {
                                if (placesKeyInput.trim() != lastCommittedPlacesKey.trim()) {
                                    lastCommittedPlacesKey = placesKeyInput
                                    onSetGooglePlacesApiKey(placesKeyInput)
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = containerTintColor,
                                border = BorderStroke(0.75.dp, hairlineColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = placesApiKeyTitle,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = contentColor,
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_places_api_key_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = mutedColor,
                                            )
                                        }
                                        if (placesKeyInput.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    placesKeyInput = ""
                                                    lastCommittedPlacesKey = ""
                                                    onSetGooglePlacesApiKey("")
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("setting_places_api_key_clear"),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.settings_places_api_key_clear),
                                                    color = accentColor,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = placesKeyInput,
                                        onValueChange = { updated ->
                                            placesKeyInput = updated
                                        },
                                        singleLine = true,
                                        placeholder = {
                                            Text(
                                                text = stringResource(R.string.settings_places_api_key_placeholder),
                                                color = mutedColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        visualTransformation = if (showPlacesApiKey) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                commitPlacesKey()
                                                focusManager.clearFocus()
                                            },
                                        ),
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { showPlacesApiKey = !showPlacesApiKey },
                                                modifier = Modifier.testTag("setting_places_api_key_toggle_visibility"),
                                            ) {
                                                Icon(
                                                    imageVector = if (showPlacesApiKey) {
                                                        Icons.Outlined.VisibilityOff
                                                    } else {
                                                        Icons.Outlined.Visibility
                                                    },
                                                    contentDescription = stringResource(
                                                        if (showPlacesApiKey) {
                                                            R.string.cd_places_api_key_hide
                                                        } else {
                                                            R.string.cd_places_api_key_show
                                                        },
                                                    ),
                                                    tint = mutedColor,
                                                )
                                            }
                                        },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = contentColor,
                                            unfocusedTextColor = contentColor,
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = hairlineStrongColor,
                                            cursorColor = accentColor,
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .veilFocusGuard(scrollKey = placesKeyInput)
                                            .onFocusChanged { focusState ->
                                                if (wasPlacesKeyFocused && !focusState.isFocused) {
                                                    commitPlacesKey()
                                                }
                                                wasPlacesKeyFocused = focusState.isFocused
                                            }
                                            .testTag("setting_places_api_key_input"),
                                    )
                                }
                            }
                        }
                    }
                }

                // 4.8) Media Auto-Silence (Modes)
                if (showGroupMediaZen) {
                    val isExpanded = isSearching || SettingsGroupId.MEDIA_ZEN in expandedGroups
                    val activeMediaCount = state.preferences.mediaZenPackages.size
                    val mediaZenSummary = when {
                        !hasMediaZenDndAccess -> stringResource(R.string.settings_media_zen_summary_needs_access)
                        !state.preferences.mediaZenEnabled -> stringResource(R.string.settings_media_zen_summary_off)
                        state.preferences.mediaZenTriggerOnBluetooth && activeMediaCount > 0 ->
                            stringResource(R.string.settings_media_zen_summary_on_media_bt, activeMediaCount)
                        state.preferences.mediaZenTriggerOnBluetooth ->
                            stringResource(R.string.settings_media_zen_summary_on_bt_only)
                        else ->
                            stringResource(R.string.settings_media_zen_summary_on_media, activeMediaCount)
                    }
                    SettingsAccordionCard(
                        icon = Icons.Outlined.NotificationsOff,
                        title = mediaZenGroupTitle,
                        summary = mediaZenSummary,
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.MEDIA_ZEN) },
                        testTag = "settings_card_media_zen",
                    ) {
                        MediaZenSettingsContent(
                            enabled = state.preferences.mediaZenEnabled,
                            triggerOnBluetooth = state.preferences.mediaZenTriggerOnBluetooth,
                            selectedPackages = state.preferences.mediaZenPackages,
                            excludedBluetoothDevices = state.preferences.mediaZenExcludedBluetoothDevices,
                            onSetEnabled = onSetMediaZenEnabled,
                            onSetTriggerOnBluetooth = onSetMediaZenTriggerOnBluetooth,
                            onTogglePackage = onToggleMediaZenPackage,
                            onToggleExcludedBluetoothDevice = onToggleMediaZenExcludedBluetoothDevice,
                            onEnsureRuleRegistered = onEnsureMediaZenRuleRegistered,
                            hasDndAccess = hasMediaZenDndAccess,
                            onDndAccessChanged = { hasMediaZenDndAccess = it },
                        )
                    }
                }

                // 4.9) Game Mode
                if (showGroupGameMode) {
                    val isExpanded = isSearching || SettingsGroupId.GAME_MODE in expandedGroups
                    val isGameModeActive by GameModeManager.isGameModeActive.collectAsStateWithLifecycle()
                    val isGameModeCoolingDown by GameModeManager.isCoolingDown.collectAsStateWithLifecycle()
                    val activeGamePkg by GameModeManager.activeGamePackage.collectAsStateWithLifecycle()
                    val extraCount = state.preferences.gameModeExtraPackages.size
                    val gameModeSummary = when {
                        isGameModeActive && isGameModeCoolingDown ->
                            stringResource(R.string.settings_game_mode_status_cooling_down)
                        isGameModeActive -> {
                            val activeLabel = activeGamePkg?.let { pkg ->
                                allApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                            }.orEmpty()
                            stringResource(R.string.settings_game_mode_status_active, activeLabel)
                        }
                        !state.preferences.gameModeEnabled ->
                            stringResource(R.string.settings_game_mode_summary_off)
                        !hasMediaZenDndAccess ->
                            stringResource(R.string.settings_game_mode_summary_needs_access)
                        extraCount > 0 ->
                            stringResource(R.string.settings_game_mode_summary_auto_extra, extraCount)
                        else ->
                            stringResource(R.string.settings_game_mode_summary_auto)
                    }
                    SettingsAccordionCard(
                        icon = Icons.Outlined.Gamepad,
                        title = gameModeGroupTitle,
                        summary = gameModeSummary,
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.GAME_MODE) },
                        testTag = "settings_card_game_mode",
                    ) {
                        GameModeSettingsContent(
                            enabled = state.preferences.gameModeEnabled,
                            extraPackages = state.preferences.gameModeExtraPackages,
                            allApps = allApps,
                            hasDndAccess = hasMediaZenDndAccess,
                            onDndAccessChanged = { hasMediaZenDndAccess = it },
                            onSetEnabled = onSetGameModeEnabled,
                            onEnsureRuleRegistered = onEnsureGameModeRuleRegistered,
                            onOpenExtraGamesPicker = { subDialog = SettingsSubDialog.PickGameModeExtraApps },
                        )
                    }
                }

                // 5) Notifications, System & Backup
                if (showGroupNotificationsSystem) {
                    val isExpanded = isSearching || SettingsGroupId.NOTIFICATIONS_SYSTEM in expandedGroups
                    val notificationsStatus = if (state.preferences.notificationsEnabled) {
                        privacySummary
                    } else {
                        stringResource(R.string.settings_notifications_summary_off)
                    }
                    SettingsAccordionCard(
                        icon = Icons.Outlined.Notifications,
                        title = systemGroupTitle,
                        summary = "$notificationsStatus · ${if (state.isDefaultHomeApp) "Default Home" else "Backup"}",
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.NOTIFICATIONS_SYSTEM) },
                        testTag = "settings_card_notifications_system",
                    ) {
                        if (!isSearching || notificationsMasterMatch) {
                            SettingsSwitchRow(
                                title = notificationsMasterTitle,
                                subtitle = stringResource(R.string.settings_notifications_master_desc),
                                checked = state.preferences.notificationsEnabled,
                                onCheckedChange = onSetNotificationsEnabled,
                                testTag = "setting_notifications_enabled",
                            )
                        }

                        if ((!isSearching || appBubbleBoxMatch) && state.preferences.notificationsEnabled) {
                            SettingsSwitchRow(
                                title = appBubbleBoxTitle,
                                subtitle = stringResource(R.string.settings_app_bubble_box_desc),
                                checked = state.preferences.appBubbleNotificationBoxEnabled,
                                onCheckedChange = onSetAppBubbleNotificationBoxEnabled,
                                testTag = "setting_app_bubble_box_enabled",
                            )
                        }

                        if ((!isSearching || privacyMatch) && state.preferences.notificationsEnabled) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            ) {
                                Text(
                                    text = privacyTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor,
                                )
                                Text(
                                    text = stringResource(R.string.settings_notification_privacy_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mutedColor,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    item {
                                        val selected = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSetNotificationPreviewPrivacy(NotificationPreviewPrivacy.FULL) },
                                            label = { Text(stringResource(R.string.settings_privacy_full)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = Color.Transparent,
                                                labelColor = mutedColor,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = hairlineColor,
                                                selectedBorderColor = accentColor.copy(alpha = 0.55f),
                                            ),
                                            modifier = Modifier.testTag("setting_privacy_full"),
                                        )
                                    }
                                    item {
                                        val selected = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.APP_NAME_ONLY
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSetNotificationPreviewPrivacy(NotificationPreviewPrivacy.APP_NAME_ONLY) },
                                            label = { Text(stringResource(R.string.settings_privacy_app_only)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = Color.Transparent,
                                                labelColor = mutedColor,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = hairlineColor,
                                                selectedBorderColor = accentColor.copy(alpha = 0.55f),
                                            ),
                                            modifier = Modifier.testTag("setting_privacy_app_name_only"),
                                        )
                                    }
                                    item {
                                        val selected = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.DOT_ONLY
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSetNotificationPreviewPrivacy(NotificationPreviewPrivacy.DOT_ONLY) },
                                            label = { Text(stringResource(R.string.settings_privacy_dot_only)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = Color.Transparent,
                                                labelColor = mutedColor,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = hairlineColor,
                                                selectedBorderColor = accentColor.copy(alpha = 0.55f),
                                            ),
                                            modifier = Modifier.testTag("setting_privacy_dot_only"),
                                        )
                                    }
                                }
                            }
                        }

                        if ((!isSearching || quickReplyMatch) && state.preferences.notificationsEnabled) {
                            SettingsSwitchRow(
                                title = quickReplyBubblesTitle,
                                subtitle = stringResource(R.string.settings_quick_reply_bubbles_desc),
                                checked = state.preferences.quickReplyBubblesEnabled,
                                onCheckedChange = onToggleQuickReplyBubbles,
                                testTag = "setting_quick_reply_bubbles",
                            )

                            AnimatedVisibility(
                                visible = state.preferences.quickReplyBubblesEnabled,
                                enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                    fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                                exit = shrinkVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                    fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp, top = 4.dp, bottom = 8.dp),
                                ) {
                                    if (!state.hasContactsPermission) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = accentColor.copy(alpha = 0.08f),
                                            border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.settings_quick_reply_permission_needed),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = contentColor,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                TextButton(
                                                    onClick = onRequestContactsPermission,
                                                    modifier = Modifier.testTag("setting_grant_contacts_permission"),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.settings_quick_reply_grant_permission),
                                                        color = accentColor,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = containerTintColor,
                                        border = BorderStroke(0.75.dp, hairlineColor),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = allowedContactsTitle,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = contentColor,
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_allowed_contacts_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = mutedColor,
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))

                                            val currentFilter = state.preferences.quickReplyAllowedFilter
                                            AllowedContactsRadioRow(
                                                selected = currentFilter == ContactBubbleFilterMode.FAVORITES,
                                                title = stringResource(R.string.settings_allowed_contacts_favorites),
                                                subtitle = stringResource(R.string.settings_allowed_contacts_favorites_desc),
                                                accentColor = accentColor,
                                                onClick = {
                                                    onSetQuickReplyAllowedFilter(ContactBubbleFilterMode.FAVORITES)
                                                },
                                                testTag = "setting_allowed_contacts_favorites",
                                            )
                                            AllowedContactsRadioRow(
                                                selected = currentFilter == ContactBubbleFilterMode.ALL,
                                                title = stringResource(R.string.settings_allowed_contacts_all),
                                                subtitle = stringResource(R.string.settings_allowed_contacts_all_desc),
                                                accentColor = accentColor,
                                                onClick = {
                                                    onSetQuickReplyAllowedFilter(ContactBubbleFilterMode.ALL)
                                                },
                                                testTag = "setting_allowed_contacts_all",
                                            )
                                            AllowedContactsRadioRow(
                                                selected = currentFilter == ContactBubbleFilterMode.SELECTED,
                                                title = stringResource(R.string.settings_allowed_contacts_selected),
                                                subtitle = if (state.preferences.quickReplySelectedContactKeys.isEmpty()) {
                                                    stringResource(R.string.settings_allowed_contacts_selected_desc)
                                                } else {
                                                    stringResource(
                                                        R.string.settings_allowed_contacts_selected_count,
                                                        state.preferences.quickReplySelectedContactKeys.size,
                                                    )
                                                },
                                                accentColor = accentColor,
                                                trailingActionLabel = stringResource(R.string.settings_allowed_contacts_edit),
                                                onClick = {
                                                    onSetQuickReplyAllowedFilter(ContactBubbleFilterMode.SELECTED)
                                                    if (state.hasContactsPermission) {
                                                        onRefreshContacts()
                                                        subDialog = SettingsSubDialog.PickSelectedContacts
                                                    } else {
                                                        onRequestContactsPermission()
                                                    }
                                                },
                                                testTag = "setting_allowed_contacts_selected",
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!isSearching || notificationsMasterMatch || quickReplyMatch) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = containerTintColor,
                                border = BorderStroke(0.75.dp, hairlineColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = if (state.isDefaultHomeApp) {
                                            stringResource(R.string.settings_alerts_status_default_home)
                                        } else {
                                            stringResource(R.string.settings_alerts_status_need_default_home)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedColor,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.settings_alerts_native_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedColor,
                                    )
                                }
                            }
                        }

                        if (!isSearching || statusBarMatch) {
                            SettingsSwitchRow(
                                title = statusBarTitle,
                                subtitle = stringResource(R.string.settings_show_system_bars_desc),
                                checked = state.preferences.showSystemBars,
                                onCheckedChange = onSetShowSystemBars,
                                testTag = "setting_show_system_bars",
                            )
                        }

                        if (!isSearching || autoKeyboardMatch) {
                            SettingsSwitchRow(
                                title = autoKeyboardTitle,
                                subtitle = stringResource(R.string.settings_auto_open_drawer_keyboard_desc),
                                checked = state.preferences.autoOpenDrawerKeyboard,
                                onCheckedChange = onSetAutoOpenDrawerKeyboard,
                                testTag = "setting_auto_open_drawer_keyboard",
                            )
                        }

                        if (!isSearching || defaultHomeMatch) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        val homeIntent = Intent(Settings.ACTION_HOME_SETTINGS)
                                        runCatching { context.startActivity(homeIntent) }
                                            .onFailure {
                                                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                                            }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("setting_default_home"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Home,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = defaultHomeTitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = contentColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_default_home_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = mutedColor,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = mutedColor,
                                )
                            }
                        }

                        if (!isSearching || backupMatch) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onExportBackup)
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("setting_export_backup"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Backup,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exportBackupTitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = contentColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_export_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = mutedColor,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = mutedColor,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onImportBackup)
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("setting_import_backup"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Restore,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = importBackupTitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = contentColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_import_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = mutedColor,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = mutedColor,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val pkg = context.packageName
                        val marketIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=$pkg"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching {
                            context.startActivity(marketIntent)
                        }.onFailure {
                            val webIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=$pkg"),
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(webIntent) }
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("setting_app_version"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.settings_version_title,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.settings_version_store_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = mutedColor,
                )
            }
                        }
                    }
                }
            }
        }
    }

    if (state.isSettingsOpen) when (val current = subDialog) {
        SettingsSubDialog.PickEdgePanelApps -> {
            MultiAppPickerDialog(
                title = stringResource(R.string.picker_edge_panel_title),
                allApps = allApps,
                initialSelected = state.preferences.edgePanelAppKeys,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                maxSelectionCount = EdgePanelDefaults.MAX_APPS,
                onDismiss = { subDialog = null },
                onSave = { selected ->
                    onSetEdgePanelApps(selected)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickPrimaryButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_tap_app_title),
                allApps = allApps,
                selectedKey = state.preferences.primaryButtonAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                includeQuickSearchAction = true,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetPrimaryButtonApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickDoubleTapButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_double_tap_app_title),
                allApps = allApps,
                selectedKey = state.preferences.doubleTapButtonAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                includeQuickSearchAction = true,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetDoubleTapButtonApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSecondaryButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_app_title),
                allApps = allApps,
                selectedKey = state.preferences.secondaryButtonAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                includeQuickSearchAction = true,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetSecondaryButtonApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSwipeLeftButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_left_app_title),
                allApps = allApps,
                selectedKey = state.preferences.buttonSwipeLeftAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                includeQuickSearchAction = true,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeLeftApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSwipeDownButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_down_app_title),
                allApps = allApps,
                selectedKey = state.preferences.buttonSwipeDownAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                includeQuickSearchAction = true,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeDownApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSwipeRightButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_right_app_title),
                allApps = allApps,
                selectedKey = state.preferences.buttonSwipeRightAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                includeQuickSearchAction = true,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeRightApp(key)
                    subDialog = null
                },
            )
        }
        is SettingsSubDialog.EditBedtimeSpotifySlot -> {
            val slotIndex = current.slotIndex.coerceIn(0, BedtimeSpotifyDefaults.SLOT_COUNT - 1)
            val existingPlaylist = state.bedtimeSpotifySlots.getOrNull(slotIndex)
            val effectiveDefaultId = state.preferences.defaultSpotifySleepPlaylistId
                ?.takeIf { defId -> state.bedtimeSpotifySlots.any { it?.id == defId } }
                ?: state.bedtimeSpotifySlots.firstOrNull { it != null }?.id
            BedtimeSpotifySlotEditorDialog(
                slotIndex = slotIndex,
                existingPlaylist = existingPlaylist,
                allSlots = state.bedtimeSpotifySlots,
                isDefault = existingPlaylist != null && existingPlaylist.id == effectiveDefaultId,
                onSave = { name, urlOrUri, setAsDefault, targetSlotIndex ->
                    onSetBedtimeSpotifyPlaylistSlot(targetSlotIndex, name, urlOrUri, setAsDefault)
                },
                onClear = onClearBedtimeSpotifyPlaylistSlot,
                onSwapSlot = onSwapBedtimeSpotifyPlaylistSlots,
                onDismiss = { subDialog = null },
            )
        }
        SettingsSubDialog.PickIconStyle -> {
            IconStylePickerDialog(
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
                useVeilGlassIcons = state.preferences.useVeilGlassIcons,
                selectedPackPackage = state.preferences.iconPackPackage,
                installedPacks = state.installedIconPacks,
                onSelect = { monochrome, packPkg ->
                    onSetIconStyle(monochrome, packPkg)
                    subDialog = null
                },
                onSelectFilledColor = {
                    onSelectFilledColorIconStyle()
                    subDialog = null
                },
                onSelectVeilGlass = {
                    onSelectVeilGlassIconStyle()
                    subDialog = null
                },
                onDismiss = { subDialog = null },
            )
        }
        SettingsSubDialog.PickSelectedContacts -> {
            SelectedContactsPickerDialog(
                contacts = state.deviceContacts,
                initialSelectedKeys = state.preferences.quickReplySelectedContactKeys,
                onDismiss = { subDialog = null },
                onSave = { keys ->
                    onSetQuickReplyAllowedFilter(ContactBubbleFilterMode.SELECTED)
                    onSetQuickReplySelectedContactKeys(keys)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickBackTapDoubleApp -> {
            PackageAppPickerDialog(
                title = stringResource(R.string.picker_back_tap_double_app_title),
                allApps = allApps,
                selectedPackage = state.preferences.backTapDoubleAppPackage,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { pkg ->
                    onSetBackTapDoubleAppPackage(pkg)
                    if (!pkg.isNullOrBlank()) {
                        onSetBackTapDoubleAction(BackTapAction.OPEN_APP)
                    }
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickBackTapTripleApp -> {
            PackageAppPickerDialog(
                title = stringResource(R.string.picker_back_tap_triple_app_title),
                allApps = allApps,
                selectedPackage = state.preferences.backTapTripleAppPackage,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { pkg ->
                    onSetBackTapTripleAppPackage(pkg)
                    if (!pkg.isNullOrBlank()) {
                        onSetBackTapTripleAction(BackTapAction.OPEN_APP)
                    }
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickGameModeExtraApps -> {
            ExtraGamesPickerDialog(
                allApps = allApps,
                initialSelectedPackages = state.preferences.gameModeExtraPackages,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSave = { selectedPackages ->
                    onSetGameModeExtraPackages(selectedPackages)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.RegisterBackTapDouble -> {
            BackTapCalibrationDialog(
                targetTapCount = 2,
                tolerance = BackTapTolerance.fromKey(state.preferences.backTapTolerance),
                onSaveProfile = onSetBackTapDoubleProfile,
                onDismiss = { subDialog = null },
            )
        }
        SettingsSubDialog.RegisterBackTapTriple -> {
            BackTapCalibrationDialog(
                targetTapCount = 3,
                tolerance = BackTapTolerance.fromKey(state.preferences.backTapTolerance),
                onSaveProfile = onSetBackTapTripleProfile,
                onDismiss = { subDialog = null },
            )
        }
        SettingsSubDialog.ManagePages -> {
            ManagePagesDialog(
                preferences = state.preferences,
                onAddPage = onAddHomePage,
                onRemovePage = onRemoveHomePage,
                onSetDefaultPage = onSetDefaultHomePage,
                onDismiss = { subDialog = null },
            )
        }
        null -> Unit
    }
}

@Composable
private fun backTapSummaryActionLabel(
    action: String,
    appPackage: String?,
    allApps: List<AppItem>,
): String {
    return when (action) {
        BackTapAction.TOGGLE_FLASHLIGHT -> stringResource(R.string.settings_back_tap_action_flashlight)
        BackTapAction.TAKE_SCREENSHOT -> stringResource(R.string.settings_back_tap_action_screenshot)
        BackTapAction.OPEN_APP -> {
            val appLabel = appPackage?.takeIf { it.isNotBlank() }?.let { pkg ->
                (allApps.firstOrNull { it.packageName == pkg && !it.isWorkProfile }
                    ?: allApps.firstOrNull { it.packageName == pkg })?.label ?: pkg
            }
            appLabel ?: stringResource(R.string.settings_back_tap_action_open_app)
        }
        BackTapAction.PLAY_PAUSE_MEDIA -> stringResource(R.string.settings_back_tap_action_play_pause)
        BackTapAction.SKIP_MEDIA_FORWARD -> stringResource(R.string.settings_back_tap_action_skip_forward)
        else -> stringResource(R.string.settings_back_tap_action_none)
    }
}

@Composable
private fun AllowedContactsRadioRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    accentColor: Color,
    trailingActionLabel: String? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentColor.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = accentColor,
                unselectedColor = mutedColor,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                ),
                color = if (selected) contentColor else contentColor.copy(alpha = 0.9f),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        if (trailingActionLabel != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = trailingActionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingsAccordionCard(
    icon: ImageVector,
    title: String,
    summary: String,
    expanded: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    val borderColor by animateColorAsState(
        targetValue = if (expanded) accentColor.copy(alpha = 0.42f) else Color.Transparent,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "settings_accordion_border",
    )

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = cardShape,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (expanded) {
                    Modifier.border(width = 1.dp, color = borderColor, shape = cardShape)
                } else {
                    Modifier
                },
            )
            .testTag(testTag),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val hairlineColor = contentColor.copy(alpha = 0.14f)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                        softWrap = true,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!expanded) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedColor,
                            softWrap = true,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (expanded) accentColor else mutedColor,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                    fadeIn(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)) +
                    fadeOut(animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                ) {
                    HorizontalDivider(
                        color = hairlineColor,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    content()
                }
            }
        }
    }
}

internal fun computeDragReorderTargetIndex(
    fromIndex: Int,
    dragOffsetY: Float,
    itemHeightsPx: List<Float>,
    spacingPx: Float,
): Int = computeFanFolderDragTargetIndex(
    fromIndex = fromIndex,
    dragOffsetY = dragOffsetY,
    itemHeightsPx = itemHeightsPx,
    spacingPx = spacingPx,
)

internal fun reorderListMovingIndex(
    ids: List<String>,
    fromIndex: Int,
    toIndex: Int,
): List<String> = reorderFanFolderListMovingIndex(
    ids = ids,
    fromIndex = fromIndex,
    toIndex = toIndex,
)

@Composable
fun ReplaceFolderWidgetDialog(
    onConfirmReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        modifier = Modifier.testTag("replace_folder_widget_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        Text(
            text = stringResource(R.string.widget_replace_dialog_title),
            style = MaterialTheme.typography.titleLarge,
            color = contentColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.widget_replace_dialog_body),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = onConfirmReplace,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier.testTag("replace_folder_widget_confirm"),
            ) {
                Text(
                    text = stringResource(R.string.widget_replace_confirm),
                    color = accentColor,
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val adaptiveContrast = LocalAdaptiveContrast.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .testTag(testTag),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    leadingApp: AppItem? = null,
    packBitmap: ImageBitmap? = null,
    useMonochromeIcons: Boolean = true,
    onClick: () -> Unit,
    testTag: String,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
    ) {
        if (leadingApp != null) {
            MonochromeAppIcon(
                app = leadingApp,
                size = 30.dp,
                packBitmap = packBitmap,
                monochrome = useMonochromeIcons,
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = mutedColor,
                softWrap = true,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = mutedColor,
        )
    }
}

@Composable
private fun SettingsStepperControl(
    label: String,
    valueText: (Float) -> String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    val contentColor = LocalContentColor.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val eps = step * 0.01f
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Spacer(modifier = Modifier.height(6.dp))
        VeilStepperControl(
            valueLabel = valueText(clamped),
            onDecrement = {
                val stepped = (clamped - step).coerceIn(valueRange.start, valueRange.endInclusive)
                val snapped = ((stepped / step).roundToInt() * step)
                    .coerceIn(valueRange.start, valueRange.endInclusive)
                onValueChange(snapped)
            },
            onIncrement = {
                val stepped = (clamped + step).coerceIn(valueRange.start, valueRange.endInclusive)
                val snapped = ((stepped / step).roundToInt() * step)
                    .coerceIn(valueRange.start, valueRange.endInclusive)
                onValueChange(snapped)
            },
            canDecrement = clamped > valueRange.start + eps,
            canIncrement = clamped < valueRange.endInclusive - eps,
            decrementContentDescription = stringResource(R.string.cd_stepper_decrease, label),
            incrementContentDescription = stringResource(R.string.cd_stepper_increase, label),
            accentColor = accentColor,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            decrementTestTag = "${testTag}_decrease",
            incrementTestTag = "${testTag}_increase",
            valueTestTag = "${testTag}_value",
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
internal fun UnifiedColorScaleControl(
    label: String,
    selectedArgb: Long?,
    defaultLabel: String,
    onSelectArgb: (Long?) -> Unit,
    defaultTestTag: String,
    scaleTestTag: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isDefaultSelected: Boolean = selectedArgb == null,
    dimmed: Boolean = false,
    hexInputTestTag: String = "setting_color_hex_input",
    previewContent: (@Composable (Color?) -> Unit)? = null,
) {
    val accentColor = LocalVeilAccent.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineColor = contentColor.copy(alpha = 0.14f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val scaleDescription = stringResource(R.string.cd_unified_color_scale)

    var isDragging by remember { mutableStateOf(false) }
    var activeDragFraction by remember { mutableStateOf<Float?>(null) }

    val rawSelectedColor = remember(selectedArgb, isDragging, activeDragFraction) {
        val dragFrac = activeDragFraction
        if (isDragging && dragFrac != null) {
            UnifiedVeilColorScale.sampleColor(dragFrac)
        } else {
            UnifiedVeilColorScale.colorFromArgb(selectedArgb)
        }
    }
    val selectedFraction = remember(selectedArgb, isDefaultSelected, isDragging, activeDragFraction) {
        val dragFrac = activeDragFraction
        when {
            isDragging && dragFrac != null -> dragFrac
            isDefaultSelected -> null
            else -> UnifiedVeilColorScale.fractionForArgb(selectedArgb)
        }
    }
    val thumbColor = remember(rawSelectedColor, adaptiveContrast, contentColor) {
        rawSelectedColor?.let { resolveAdaptiveContrastColor(it, adaptiveContrast) } ?: contentColor
    }

    var isHexFocused by remember { mutableStateOf(false) }
    var hexInput by remember(selectedArgb) {
        mutableStateOf(
            if (isDefaultSelected || selectedArgb == null) {
                ""
            } else {
                UnifiedVeilColorScale.formatHexRgb(Color(selectedArgb.toInt()))
            },
        )
    }
    LaunchedEffect(isDragging, activeDragFraction) {
        val dragFrac = activeDragFraction
        if (isDragging && dragFrac != null) {
            hexInput = UnifiedVeilColorScale.formatHexRgb(UnifiedVeilColorScale.sampleColor(dragFrac))
        }
    }

    val isIncompleteHex = hexInput.isNotEmpty() && UnifiedVeilColorScale.parseHexColorArgb(hexInput) == null
    val liveColorName = remember(rawSelectedColor) {
        rawSelectedColor?.let { UnifiedVeilColorScale.describeColorName(it) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                onClick = {
                    focusManager.clearFocus()
                    activeDragFraction = null
                    isDragging = false
                    hexInput = ""
                    onSelectArgb(null)
                },
                shape = RoundedCornerShape(24.dp),
                color = if (isDefaultSelected) accentColor.copy(alpha = 0.22f) else containerTintColor,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDefaultSelected) accentColor else hairlineColor,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(defaultTestTag),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = defaultLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDefaultSelected) accentColor else contentColor,
                    )
                }
            }
        }

        BoxWithConstraints(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .alpha(if (dimmed) 0.48f else 1f)
                .semantics { contentDescription = scaleDescription }
                .testTag(scaleTestTag),
        ) {
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val thumbSize = 24.dp
            val thumbSizePx = with(density) { thumbSize.toPx() }
            val usableWidthPx = (widthPx - thumbSizePx).coerceAtLeast(1f)

            fun xToFraction(xPx: Float): Float =
                ((xPx - thumbSizePx / 2f) / usableWidthPx).coerceIn(0f, 1f)

            val currentOnSelectArgb by rememberUpdatedState(onSelectArgb)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pointerInput(widthPx, thumbSizePx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            focusManager.clearFocus()
                            val initialFraction = xToFraction(down.position.x)
                            var lastFraction = initialFraction
                            var released = false
                            isDragging = true
                            activeDragFraction = initialFraction
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        released = true
                                        break
                                    }
                                    change.consume()
                                    val dragFrac = xToFraction(change.position.x)
                                    lastFraction = dragFrac
                                    activeDragFraction = dragFrac
                                }
                            } finally {
                                if (released) {
                                    currentOnSelectArgb(UnifiedVeilColorScale.sampleArgb(lastFraction))
                                }
                                isDragging = false
                                activeDragFraction = null
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(UnifiedVeilColorScale.stops))
                        .border(1.dp, hairlineStrongColor, CircleShape),
                )

                if (selectedFraction != null) {
                    val thumbLeftPx = (usableWidthPx * selectedFraction).roundToInt()
                    val thumbCenterPx = thumbLeftPx + (thumbSizePx / 2f).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(x = thumbLeftPx, y = 0) }
                            .size(thumbSize)
                            .clip(CircleShape)
                            .background(thumbColor)
                            .border(2.5.dp, Color.White, CircleShape)
                            .border(1.dp, VeilDarkGlassDeep.copy(alpha = 0.7f), CircleShape),
                    )

                    val loupeFraction = activeDragFraction ?: selectedFraction
                    if (isDragging) {
                        val loupeColor = UnifiedVeilColorScale.sampleColor(loupeFraction)
                        val loupeWidthPx = with(density) { 176.dp.toPx() }
                        val loupeHeightPx = with(density) { 134.dp.toPx() }
                        val gapPx = with(density) { 10.dp.toPx() }
                        val clampedCenterX = thumbCenterPx.toFloat()
                            .coerceIn(loupeWidthPx * 0.34f, widthPx - loupeWidthPx * 0.34f)
                        Popup(
                            alignment = Alignment.TopStart,
                            offset = IntOffset(
                                x = (clampedCenterX - loupeWidthPx / 2f).roundToInt(),
                                y = -(loupeHeightPx + gapPx).roundToInt(),
                            ),
                            properties = PopupProperties(
                                focusable = false,
                                clippingEnabled = false,
                            ),
                        ) {
                            ColorSliderMagnifyingLoupe(
                                fraction = loupeFraction,
                                sampledColor = loupeColor,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (previewContent != null) {
                previewContent(rawSelectedColor)
            }

            val hexInputCd = stringResource(R.string.cd_color_hex_input)
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val cleaned = raw
                        .removePrefix("#")
                        .filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
                        .uppercase()
                        .take(6)
                    val formatted = if (cleaned.isEmpty()) "" else "#$cleaned"
                    hexInput = formatted
                    val parsed = UnifiedVeilColorScale.parseHexColorArgb(formatted)
                    if (parsed != null) {
                        onSelectArgb(parsed)
                    } else if (cleaned.isEmpty()) {
                        onSelectArgb(null)
                    }
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.settings_color_hex_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        if (liveColorName != null && !isIncompleteHex) {
                            Text(
                                text = liveColorName,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 92.dp)
                                    .padding(end = if (hexInput.isNotEmpty()) 2.dp else 8.dp),
                            )
                        }
                        if (hexInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    hexInput = ""
                                    onSelectArgb(null)
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_color_hex_clear),
                                    tint = mutedColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                },
                singleLine = true,
                isError = isIncompleteHex && !isHexFocused,
                supportingText = if (isIncompleteHex && !isHexFocused) {
                    {
                        Text(
                            text = stringResource(R.string.settings_color_hex_invalid),
                            style = MaterialTheme.typography.labelSmall,
                            color = VeilErrorSoft,
                        )
                    }
                } else {
                    null
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = contentColor,
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        val parsed = UnifiedVeilColorScale.parseHexColorArgb(hexInput)
                        if (parsed != null) {
                            onSelectArgb(parsed)
                        } else {
                            hexInput = if (isDefaultSelected || selectedArgb == null) {
                                ""
                            } else {
                                UnifiedVeilColorScale.formatHexRgb(Color(selectedArgb.toInt()))
                            }
                        }
                        focusManager.clearFocus()
                    },
                ),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = hairlineStrongColor,
                    errorBorderColor = VeilErrorSoft,
                    focusedContainerColor = containerTintColor,
                    unfocusedContainerColor = containerTintColor,
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
                    cursorColor = accentColor,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .veilFocusGuard(scrollKey = hexInput)
                    .onFocusChanged { focusState ->
                        isHexFocused = focusState.isFocused
                        if (!focusState.isFocused && isIncompleteHex) {
                            hexInput = if (isDefaultSelected || selectedArgb == null) {
                                ""
                            } else {
                                UnifiedVeilColorScale.formatHexRgb(Color(selectedArgb.toInt()))
                            }
                        }
                    }
                    .semantics { contentDescription = hexInputCd }
                    .testTag(hexInputTestTag),
            )
        }
    }
}

@Composable
private fun ColorSliderMagnifyingLoupe(
    fraction: Float,
    sampledColor: Color,
) {
    val colorName = remember(sampledColor) { UnifiedVeilColorScale.describeColorName(sampledColor) }
    val hexText = remember(sampledColor) { UnifiedVeilColorScale.formatHexRgb(sampledColor) }
    val zoomHalfSpan = 0.10f // 5x zoom: spans e.g. Mint Green (0.8) -> Deep Slate (0.9) -> Pure Black (1.0)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(176.dp)
            .testTag("color_slider_magnifying_loupe"),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xF50B0F17),
            border = BorderStroke(1.dp, VeilHairlineStrong),
            shadowElevation = 8.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(sampledColor)
                        .border(0.75.dp, VeilSilver.copy(alpha = 0.7f), CircleShape),
                )
                Text(
                    text = "$colorName • $hexText",
                    style = MaterialTheme.typography.labelMedium.copy(
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(88.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF0A0D14)),
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val sampleCols = 64
                val colWidth = w / sampleCols

                // 1) Magnified horizontal spectrum slice around current fraction
                for (i in 0 until sampleCols) {
                    val norm = (i + 0.5f) / sampleCols - 0.5f // -0.5 .. +0.5
                    val sampleFrac = fraction + norm * (zoomHalfSpan * 2f)
                    val xLeft = i * colWidth
                    val sliceColor = if (sampleFrac in 0f..1f) {
                        UnifiedVeilColorScale.sampleColor(sampleFrac)
                    } else {
                        Color(0xFF0A0D14)
                    }
                    drawRect(
                        color = sliceColor,
                        topLeft = Offset(xLeft, 0f),
                        size = Size(colWidth + 0.75f, h),
                    )
                }

                // End-cap markers if 0f or 1f is visible inside the loupe window
                val minVisible = fraction - zoomHalfSpan
                val maxVisible = fraction + zoomHalfSpan
                listOf(0f, 1f).forEach { edgeFrac ->
                    if (edgeFrac in minVisible..maxVisible) {
                        val edgeX = ((edgeFrac - minVisible) / (zoomHalfSpan * 2f)) * w
                        drawLine(
                            color = Color.White.copy(alpha = 0.7f),
                            start = Offset(edgeX, 0f),
                            end = Offset(edgeX, h),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                }

                // 2) Fine tick marks (every 0.01f) and major stop ticks (every 0.05f)
                val firstTickIndex = kotlin.math.ceil((minVisible.coerceAtLeast(0f) * 100f).toDouble()).toInt()
                val lastTickIndex = kotlin.math.floor((maxVisible.coerceAtMost(1f) * 100f).toDouble()).toInt()
                for (tickIdx in firstTickIndex..lastTickIndex) {
                    val tickFrac = tickIdx / 100f
                    val tickX = ((tickFrac - minVisible) / (zoomHalfSpan * 2f)) * w
                    val isMajor = tickIdx % 5 == 0
                    val tickLen = if (isMajor) 14.dp.toPx() else 8.dp.toPx()
                    val strokeW = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx()

                    // Bottom & top ticks with dark outline + crisp light inner line
                    listOf(0f to tickLen, (h - tickLen) to h).forEach { (y1, y2) ->
                        drawLine(
                            color = Color.Black.copy(alpha = 0.55f),
                            start = Offset(tickX, y1),
                            end = Offset(tickX, y2),
                            strokeWidth = strokeW + 1.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color.White.copy(alpha = if (isMajor) 0.92f else 0.65f),
                            start = Offset(tickX, y1),
                            end = Offset(tickX, y2),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // 3) Subtle magnifying glass rim glare
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.30f, h * 0.25f),
                        radius = w * 0.48f,
                    ),
                )

                // 4) Precision center crosshair with dual-contrast strokes
                val reticleRadius = 7.dp.toPx()
                val armOuter = w * 0.34f
                val armInner = reticleRadius + 3.dp.toPx()

                val crosshairArms = listOf(
                    Offset(cx - armOuter, cy) to Offset(cx - armInner, cy),
                    Offset(cx + armInner, cy) to Offset(cx + armOuter, cy),
                    Offset(cx, cy - armOuter) to Offset(cx, cy - armInner),
                    Offset(cx, cy + armInner) to Offset(cx, cy + armOuter),
                )
                crosshairArms.forEach { (p1, p2) ->
                    drawLine(
                        color = Color.Black.copy(alpha = 0.65f),
                        start = p1,
                        end = p2,
                        strokeWidth = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.96f),
                        start = p1,
                        end = p2,
                        strokeWidth = 1.3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Center reticle ring around sampled color
                drawCircle(
                    color = sampledColor,
                    radius = reticleRadius,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.65f),
                    radius = reticleRadius + 1.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.4.dp.toPx()),
                )
                drawCircle(
                    color = Color.White,
                    radius = reticleRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }

            // Outer glass/metal lens frame
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.5.dp, VeilSilver, CircleShape)
                    .border(1.dp, VeilDarkGlassDeep.copy(alpha = 0.85f), CircleShape),
            )
        }

        // Pointer stem pointing down toward the slider thumb
        Canvas(modifier = Modifier.size(width = 14.dp, height = 7.dp)) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path = path, color = VeilSilver)
        }
    }
}

@Composable
fun MultiAppPickerDialog(
    title: String,
    allApps: List<AppItem>,
    initialSelected: List<String>,
    useMonochromeIcons: Boolean = true,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    showReorder: Boolean = true,
    enableFolderFilterToggle: Boolean = false,
    otherFolderAppKeys: Set<String> = emptySet(),
    maxSelectionCount: Int? = null,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val initialCapped = remember(initialSelected, maxSelectionCount) {
        if (maxSelectionCount != null) initialSelected.take(maxSelectionCount) else initialSelected
    }
    val selectedKeys = remember { mutableStateListOf<String>().apply { addAll(initialCapped) } }
    val initialSelectedSet = remember(initialCapped) { initialCapped.toSet() }
    val initiallyAssignedAnyFolder = remember(otherFolderAppKeys, initialSelectedSet) {
        otherFolderAppKeys + initialSelectedSet
    }
    var showUnassignedOnly by remember { mutableStateOf(true) }
    val appByKey = remember(allApps) { allApps.associateBy { it.componentKey } }
    var search by remember { mutableStateOf("") }
    val selectedSnapshot = selectedKeys.toSet()
    val isAtCap = maxSelectionCount != null && selectedKeys.size >= maxSelectionCount
    val filtered = remember(
        allApps,
        search,
        enableFolderFilterToggle,
        showUnassignedOnly,
        initiallyAssignedAnyFolder,
        initialSelectedSet,
        selectedSnapshot,
    ) {
        val q = search.trim().lowercase()
        allApps.filter { app ->
            val filterMatches = if (!enableFolderFilterToggle) {
                true
            } else if (showUnassignedOnly) {
                app.componentKey !in initiallyAssignedAnyFolder
            } else {
                app.componentKey in initialSelectedSet || app.componentKey in selectedSnapshot
            }
            val queryMatches = q.isEmpty() || app.label.lowercase().contains(q)
            filterMatches && queryMatches
        }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp)
            .testTag("multi_app_picker_dialog"),
    ) {
                val contentColor = LocalContentColor.current
                val mutedColor = contentColor.copy(alpha = 0.72f)
                val hairlineColor = contentColor.copy(alpha = 0.14f)
                val containerTintColor = contentColor.copy(alpha = 0.08f)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = contentColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (maxSelectionCount != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                R.string.picker_selection_cap,
                                selectedKeys.size,
                                maxSelectionCount,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isAtCap) accentColor else mutedColor,
                            modifier = Modifier.testTag("picker_selection_cap_text"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (showReorder && selectedKeys.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_selected_order_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = containerTintColor,
                        border = BorderStroke(1.dp, hairlineColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 152.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            itemsIndexed(selectedKeys, key = { _, k -> "sel_$k" }) { idx, key ->
                                val app = appByKey[key]
                                if (app != null) {
                                    SelectedReorderRow(
                                        app = app,
                                        index = idx,
                                        total = selectedKeys.size,
                                        useMonochromeIcons = useMonochromeIcons,
                                        packBitmap = appPackIcons[key],
                                        onMoveUp = {
                                            if (idx > 0) {
                                                val item = selectedKeys.removeAt(idx)
                                                selectedKeys.add(idx - 1, item)
                                            }
                                        },
                                        onMoveDown = {
                                            if (idx < selectedKeys.lastIndex) {
                                                val item = selectedKeys.removeAt(idx)
                                                selectedKeys.add(idx + 1, item)
                                            }
                                        },
                                        onRemove = { selectedKeys.removeAt(idx) },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (enableFolderFilterToggle) {
                    FolderAppsFilterSwitch(
                        showUnassignedOnly = showUnassignedOnly,
                        onToggle = { showUnassignedOnly = it },
                        testTag = "add_apps_filter_switch",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                PickerSearchField(value = search, onValueChange = { search = it })
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item(key = "empty_filtered_apps") {
                            val emptyText = when {
                                search.isNotBlank() -> stringResource(R.string.drawer_empty_results)
                                enableFolderFilterToggle && showUnassignedOnly ->
                                    stringResource(R.string.picker_folder_apps_empty_unassigned)
                                enableFolderFilterToggle ->
                                    stringResource(R.string.picker_folder_apps_empty_in_folder)
                                else -> stringResource(R.string.drawer_empty_results)
                            }
                            Text(
                                text = emptyText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mutedColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 12.dp),
                            )
                        }
                    } else {
                        items(filtered, key = { it.componentKey }) { app ->
                            val checked = app.componentKey in selectedKeys
                            val canToggle = checked || !isAtCap
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = canToggle) {
                                        if (checked) {
                                            selectedKeys.remove(app.componentKey)
                                        } else if (maxSelectionCount == null || selectedKeys.size < maxSelectionCount) {
                                            selectedKeys.add(app.componentKey)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                MonochromeAppIcon(
                                    app = app,
                                    size = 28.dp,
                                    packBitmap = appPackIcons[app.componentKey],
                                    monochrome = useMonochromeIcons,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (canToggle) contentColor else mutedColor.copy(alpha = 0.55f),
                                    softWrap = true,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Checkbox(
                                    checked = checked,
                                    enabled = canToggle,
                                    onCheckedChange = { isNowChecked ->
                                        if (isNowChecked) {
                                            if (app.componentKey !in selectedKeys &&
                                                (maxSelectionCount == null || selectedKeys.size < maxSelectionCount)
                                            ) {
                                                selectedKeys.add(app.componentKey)
                                            }
                                        } else {
                                            selectedKeys.remove(app.componentKey)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = accentColor,
                                        checkmarkColor = Color(0xFF06131A),
                                        uncheckedColor = mutedColor,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    VeilPillButton(
                        onClick = {
                            val result = if (maxSelectionCount != null) {
                                selectedKeys.take(maxSelectionCount)
                            } else {
                                selectedKeys.toList()
                            }
                            onSave(result)
                        },
                        selected = true,
                        tier = VeilSurfaceTier.ELEVATED,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                    ) {
                        Text(
                            text = stringResource(R.string.picker_save),
                            color = accentColor,
                        )
                    }
                }
    }
}

@Composable
internal fun FolderAppsFilterSwitch(
    showUnassignedOnly: Boolean,
    onToggle: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    VeilCard(
        tier = VeilSurfaceTier.SUBTLE,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        val mutedColor = LocalContentColor.current.copy(alpha = 0.72f)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.picker_folder_filter_in_folder),
                    style = MaterialTheme.typography.labelMedium.copy(
                    ),
                    color = if (!showUnassignedOnly) accentColor else mutedColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(false) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("${testTag}_left_label"),
                )
                VeilSwitch(
                    checked = showUnassignedOnly,
                    onCheckedChange = onToggle,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier.testTag("${testTag}_switch"),
                )
                Text(
                    text = stringResource(R.string.picker_folder_filter_unassigned),
                    style = MaterialTheme.typography.labelMedium.copy(
                    ),
                    color = if (showUnassignedOnly) accentColor else mutedColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(true) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("${testTag}_right_label"),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (showUnassignedOnly) {
                    stringResource(R.string.picker_folder_filter_desc_unassigned)
                } else {
                    stringResource(R.string.picker_folder_filter_desc_in_folder)
                },
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SelectedReorderRow(
    app: AppItem,
    index: Int,
    total: Int,
    useMonochromeIcons: Boolean,
    packBitmap: ImageBitmap?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        MonochromeAppIcon(
            app = app,
            size = 20.dp,
            packBitmap = packBitmap,
            monochrome = useMonochromeIcons,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            softWrap = true,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onMoveUp,
            enabled = index > 0,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(R.string.cd_move_up),
                tint = if (index > 0) accentColor else hairlineStrongColor,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = index < total - 1,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cd_move_down),
                tint = if (index < total - 1) accentColor else hairlineStrongColor,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onRemove,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.picker_clear),
                tint = mutedColor,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun SingleAppPickerDialog(
    title: String,
    allApps: List<AppItem>,
    selectedKey: String?,
    useMonochromeIcons: Boolean = true,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    includeQuickSearchAction: Boolean = false,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    var search by remember { mutableStateOf("") }
    val quickSearchTitle = stringResource(R.string.orb_action_quick_search)
    val quickSearchSubtitle = stringResource(R.string.orb_action_quick_search_subtitle)
    val openNotificationBoxTitle = stringResource(R.string.orb_action_open_notification_box)
    val openNotificationBoxSubtitle = stringResource(R.string.orb_action_open_notification_box_subtitle)
    val showQuickSearchOption = remember(includeQuickSearchAction, search, quickSearchTitle, quickSearchSubtitle) {
        if (!includeQuickSearchAction) {
            false
        } else {
            val q = search.trim().lowercase()
            q.isEmpty() ||
                quickSearchTitle.lowercase().contains(q) ||
                quickSearchSubtitle.lowercase().contains(q) ||
                "all apps".contains(q) ||
                "search".contains(q)
        }
    }
    val showOpenNotificationBoxOption = remember(
        includeQuickSearchAction,
        search,
        openNotificationBoxTitle,
        openNotificationBoxSubtitle,
    ) {
        if (!includeQuickSearchAction) {
            false
        } else {
            val q = search.trim().lowercase()
            q.isEmpty() ||
                openNotificationBoxTitle.lowercase().contains(q) ||
                openNotificationBoxSubtitle.lowercase().contains(q) ||
                "notification".contains(q) ||
                "orb".contains(q) ||
                "box".contains(q)
        }
    }
    val filtered = remember(allApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) allApps else allApps.filter { it.label.lowercase().contains(q) }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("single_app_picker_dialog"),
    ) {
                val contentColor = LocalContentColor.current
                val mutedColor = contentColor.copy(alpha = 0.72f)
                val hairlineStrongColor = contentColor.copy(alpha = 0.26f)

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(12.dp))
                PickerSearchField(value = search, onValueChange = { search = it })
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (showQuickSearchOption) {
                        item(key = VeilOrbSpecialActions.QUICK_SEARCH_KEY) {
                            val isQuickSearchSelected =
                                VeilOrbSpecialActions.isQuickSearchKey(selectedKey)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isQuickSearchSelected) {
                                                accentColor.copy(alpha = 0.16f)
                                            } else {
                                                accentColor.copy(alpha = 0.07f)
                                            },
                                        )
                                        .clickable { onSelect(VeilOrbSpecialActions.QUICK_SEARCH_KEY) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("picker_action_quick_search"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.16f)),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = quickSearchTitle,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                            ),
                                            color = if (isQuickSearchSelected) accentColor else contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = quickSearchSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mutedColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isQuickSearchSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (!showOpenNotificationBoxOption && filtered.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = contentColor.copy(alpha = 0.12f),
                                        modifier = Modifier.padding(vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (showOpenNotificationBoxOption) {
                        item(key = VeilOrbSpecialActions.OPEN_ORB_NOTIFICATION_BOX_KEY) {
                            val isSelected =
                                VeilOrbSpecialActions.isOpenOrbNotificationBoxKey(selectedKey)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) {
                                                accentColor.copy(alpha = 0.16f)
                                            } else {
                                                accentColor.copy(alpha = 0.07f)
                                            },
                                        )
                                        .clickable {
                                            onSelect(VeilOrbSpecialActions.OPEN_ORB_NOTIFICATION_BOX_KEY)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("picker_action_open_orb_notification_box"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.16f)),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = openNotificationBoxTitle,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (isSelected) accentColor else contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = openNotificationBoxSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mutedColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (filtered.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = contentColor.copy(alpha = 0.12f),
                                        modifier = Modifier.padding(vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    items(filtered, key = { it.componentKey }) { app ->
                        val isSelected = app.componentKey == selectedKey
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.14f) else Color.Transparent,
                                )
                                .clickable { onSelect(app.componentKey) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            MonochromeAppIcon(
                                app = app,
                                size = 28.dp,
                                packBitmap = appPackIcons[app.componentKey],
                                monochrome = useMonochromeIcons,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) accentColor else contentColor,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onSelect(null) },
                        border = BorderStroke(1.dp, hairlineStrongColor),
                    ) {
                        Text(stringResource(R.string.picker_clear), color = mutedColor)
                    }
                }
    }
}

@Composable
fun PackageAppPickerDialog(
    title: String,
    allApps: List<AppItem>,
    selectedPackage: String?,
    useMonochromeIcons: Boolean = true,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    var search by remember { mutableStateOf("") }
    val uniquePackageApps = remember(allApps) {
        allApps
            .sortedBy { it.isWorkProfile }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
    val filtered = remember(uniquePackageApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) {
            uniquePackageApps
        } else {
            uniquePackageApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("back_tap_package_picker_dialog"),
    ) {
                val contentColor = LocalContentColor.current
                val mutedColor = contentColor.copy(alpha = 0.72f)
                val hairlineStrongColor = contentColor.copy(alpha = 0.26f)

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(12.dp))
                PickerSearchField(value = search, onValueChange = { search = it })
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val isSelected = app.packageName == selectedPackage
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent,
                                )
                                .clickable { onSelect(app.packageName) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("back_tap_picker_app_${app.packageName}"),
                        ) {
                            MonochromeAppIcon(
                                app = app,
                                size = 28.dp,
                                packBitmap = appPackIcons[app.componentKey],
                                monochrome = useMonochromeIcons,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isSelected) accentColor else contentColor,
                                    softWrap = true,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor,
                                    softWrap = true,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onSelect(null) },
                        border = BorderStroke(1.dp, hairlineStrongColor),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.picker_clear), color = mutedColor)
                    }
                }
    }
}

@Composable
private fun IconStylePickerDialog(
    useMonochromeIcons: Boolean,
    useFilledColorIcons: Boolean = false,
    useVeilGlassIcons: Boolean = false,
    selectedPackPackage: String?,
    installedPacks: List<IconPackInfo>,
    onSelect: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit,
    onSelectFilledColor: () -> Unit = {},
    onSelectVeilGlass: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 580.dp)
            .testTag("icon_style_picker_dialog"),
    ) {
                val contentColor = LocalContentColor.current
                val mutedColor = contentColor.copy(alpha = 0.72f)
                val hairlineColor = contentColor.copy(alpha = 0.14f)

                Text(
                    text = stringResource(R.string.picker_icon_style_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(14.dp))

                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_monochrome),
                    selected = selectedPackPackage == null && useMonochromeIcons && !useFilledColorIcons && !useVeilGlassIcons,
                    onClick = { onSelect(true, null) },
                    modifier = Modifier.testTag("setting_icon_style_monochrome"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_filled_color),
                    selected = selectedPackPackage == null && useFilledColorIcons && !useVeilGlassIcons,
                    onClick = onSelectFilledColor,
                    modifier = Modifier.testTag("setting_icon_style_filled_color"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_veil_glass),
                    selected = selectedPackPackage == null && useVeilGlassIcons,
                    onClick = onSelectVeilGlass,
                    modifier = Modifier.testTag("setting_icon_style_veil_glass"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_original),
                    selected = selectedPackPackage == null && !useMonochromeIcons && !useFilledColorIcons && !useVeilGlassIcons,
                    onClick = { onSelect(false, null) },
                    modifier = Modifier.testTag("setting_icon_style_original"),
                )

                HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))
                Text(
                    text = stringResource(R.string.picker_icon_pack_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (installedPacks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_icon_pack_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(installedPacks, key = { it.packageName }) { pack ->
                            IconStyleChoiceRow(
                                title = pack.label,
                                selected = selectedPackPackage == pack.packageName,
                                onClick = { onSelect(useMonochromeIcons, pack.packageName) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_done), color = accentColor)
                    }
                }
    }
}

@Composable
private fun IconStyleChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineColor = contentColor.copy(alpha = 0.14f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accentColor.copy(alpha = 0.14f) else containerTintColor)
            .border(
                width = 1.dp,
                color = if (selected) accentColor else hairlineColor,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Palette,
            contentDescription = null,
            tint = if (selected) accentColor else mutedColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) accentColor else contentColor,
            softWrap = true,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun IconPackDrawablePickerDialog(
    title: String,
    installedPacks: List<IconPackInfo>,
    initialPackPackage: String?,
    hasOverride: Boolean = false,
    loadPackDrawableNames: suspend (String) -> List<String>,
    loadPackDrawableBitmap: suspend (String, String) -> ImageBitmap?,
    onSelect: (packPackage: String, drawableName: String) -> Unit,
    onResetToDefault: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    var activePackPackage by remember(installedPacks, initialPackPackage) {
        mutableStateOf(
            installedPacks.firstOrNull { it.packageName == initialPackPackage }?.packageName
                ?: installedPacks.firstOrNull()?.packageName,
        )
    }
    var drawableNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(activePackPackage) {
        val pkg = activePackPackage
        drawableNames = if (!pkg.isNullOrBlank()) loadPackDrawableNames(pkg) else emptyList()
    }

    val filtered = remember(drawableNames, search) {
        val q = search.trim().lowercase()
        val list = if (q.isEmpty()) drawableNames else drawableNames.filter { it.lowercase().contains(q) }
        list.take(240)
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("icon_pack_drawable_picker_dialog"),
    ) {
                val contentColor = LocalContentColor.current
                val mutedColor = contentColor.copy(alpha = 0.72f)
                val hairlineColor = contentColor.copy(alpha = 0.14f)
                val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
                val containerTintColor = contentColor.copy(alpha = 0.08f)

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (installedPacks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_icon_pack_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    if (installedPacks.size > 1) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(installedPacks, key = { it.packageName }) { pack ->
                                val selected = pack.packageName == activePackPackage
                                FilterChip(
                                    selected = selected,
                                    onClick = { activePackPackage = pack.packageName },
                                    label = { Text(pack.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.Transparent,
                                        labelColor = mutedColor,
                                        selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                        selectedLabelColor = accentColor,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = hairlineColor,
                                        selectedBorderColor = accentColor.copy(alpha = 0.55f),
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(stringResource(R.string.picker_pack_icon_search)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = mutedColor,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = hairlineStrongColor,
                            focusedTextColor = contentColor,
                            unfocusedTextColor = contentColor,
                            focusedPlaceholderColor = mutedColor,
                            unfocusedPlaceholderColor = mutedColor,
                            cursorColor = accentColor,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .veilFocusGuard(scrollKey = search),
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (filtered.isEmpty()) {
                        Text(
                            text = stringResource(R.string.picker_pack_icon_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedColor,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        val pkg = activePackPackage ?: ""
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 360.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            gridItems(filtered, key = { "${pkg}_$it" }) { drawableName ->
                                var iconBmp by remember(pkg, drawableName) { mutableStateOf<ImageBitmap?>(null) }
                                LaunchedEffect(pkg, drawableName) {
                                    iconBmp = loadPackDrawableBitmap(pkg, drawableName)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(containerTintColor)
                                        .border(0.75.dp, hairlineColor, RoundedCornerShape(12.dp))
                                        .clickable { onSelect(pkg, drawableName) }
                                        .padding(8.dp)
                                        .testTag("pack_icon_choice_$drawableName"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val bmp = iconBmp
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = drawableName,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(34.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (hasOverride && onResetToDefault != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(
                            onClick = onResetToDefault,
                            modifier = Modifier.testTag("pack_icon_reset_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_app_pack_icon_reset),
                                color = accentColor,
                            )
                        }
                    }
                }
    }
}

@Composable
internal fun PickerSearchField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(stringResource(R.string.drawer_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = mutedColor,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = hairlineStrongColor,
            focusedTextColor = contentColor,
            unfocusedTextColor = contentColor,
            focusedPlaceholderColor = mutedColor,
            unfocusedPlaceholderColor = mutedColor,
            cursorColor = accentColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .veilFocusGuard(scrollKey = value),
    )
}
