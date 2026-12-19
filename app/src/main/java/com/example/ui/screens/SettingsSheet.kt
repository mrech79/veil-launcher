package com.example.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.zIndex
import com.example.BuildConfig
import com.example.R
import com.example.data.ContactsRepository
import com.example.data.SystemWidgetProviderUi
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.BackTapAction
import com.example.model.ContactBubbleFilterMode
import com.example.model.DeviceContact
import com.example.model.EdgePanelDefaults
import com.example.model.FolderIconKey
import com.example.model.FolderPopupDefaults
import com.example.model.FolderQuickSlot
import com.example.model.HealthConnectAvailability
import com.example.model.HealthEdgePillDefaults
import com.example.model.HealthMetricType
import com.example.model.HomeDoubleTapAction
import com.example.model.HomeFolderUi
import com.example.model.IconPackInfo
import com.example.model.LauncherUiState
import com.example.model.NotificationPreviewPrivacy
import com.example.model.SurfaceStyleId
import com.example.model.UnifiedVeilColorScale
import com.example.model.WidgetSlotConfig
import com.example.model.normalizeQuickSlots
import java.text.NumberFormat
import java.util.Locale
import com.example.ui.components.BackTapSettingsContent
import com.example.ui.components.ContactAvatarCircle
import com.example.ui.components.FolderVectorGlyph
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.SelectedContactsPickerDialog
import com.example.ui.components.SingleContactPickerDialog
import com.example.ui.components.WidgetPickerDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveAdaptiveContrastColor
import com.example.ui.theme.veilSurface
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private sealed interface SettingsSubDialog {
    data object PickPrimaryButton : SettingsSubDialog
    data object PickSecondaryButton : SettingsSubDialog
    data object PickSwipeLeftButton : SettingsSubDialog
    data object PickSwipeDownButton : SettingsSubDialog
    data object PickSwipeRightButton : SettingsSubDialog
    data object PickIconStyle : SettingsSubDialog
    data object PickEdgePanelApps : SettingsSubDialog
    data object PickSelectedContacts : SettingsSubDialog
    data object PickBackTapDoubleApp : SettingsSubDialog
    data object PickBackTapTripleApp : SettingsSubDialog
}

data class PendingFolderWidgetReplace(
    val folderId: String,
    val builtInId: String? = null,
    val builtInLabel: String? = null,
    val provider: SystemWidgetProviderUi? = null,
)

object SettingsGroupId {
    const val HOME_FOLDERS = "home_folders"
    const val ICONS_THEME = "icons_theme"
    const val ACTION_BUTTON = "action_button"
    const val BACK_TAP = "back_tap"
    const val HEALTH_PILL = "health_pill"
    const val MAPS_PLACES = "maps_places"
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
    onSetShowFolderLabels: (Boolean) -> Unit,
    onSetHideDesktopFolders: (Boolean) -> Unit = {},
    onSetFolderPopupShowLabels: (Boolean) -> Unit = {},
    onSetDrawerShowAppNames: (Boolean) -> Unit = {},
    onSetFolderPopupOpacity: (Float) -> Unit = {},
    onSetMenuIconScale: (Float) -> Unit,
    onSetIconStyle: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit,
    onSelectFilledColorIconStyle: () -> Unit = {},
    onSetUseMonochromeIcons: (Boolean) -> Unit,
    onSetGlobalFolderColorArgb: (Long?) -> Unit = {},
    onSetAppIconColorArgb: (Long?) -> Unit = {},
    onSetLabelFontColorArgb: (Long?) -> Unit = {},
    onSetDynamicWallpaperAccent: (Boolean) -> Unit,
    onSetDynamicWeatherWallpaperEnabled: (Boolean) -> Unit = {},
    onSetSurfaceStyle: (String) -> Unit = {},
    onSetMasterAccentColorArgb: (Long?) -> Unit = {},
    onSetAdaptiveNightContrastEnabled: (Boolean) -> Unit = {},
    onSetAdaptiveContrastBrightnessThresholdPercent: (Int) -> Unit = {},
    onOpenWallpaperStylesAndThemes: () -> Unit = {},
    onSetBedtimeSpotifyEnabled: (Boolean) -> Unit = {},
    onToggleWakeUpAlarm: (Boolean) -> Unit = {},
    onSetShowNotificationDots: (Boolean) -> Unit,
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
    onSetSecondaryButtonApp: (String?) -> Unit,
    onSetButtonSwipeLeftApp: (String?) -> Unit,
    onSetButtonSwipeDownApp: (String?) -> Unit,
    onSetButtonSwipeRightApp: (String?) -> Unit,
    onSetDualButtonIconKey: (String) -> Unit = {},
    onCreateFanFolder: () -> Unit = {},
    onEditFanFolder: (AppFolder) -> Unit = {},
    onMoveFolderToDesktop: (String) -> Unit = {},
    onReorderFanFolders: (List<String>) -> Unit = {},
    onMoveActionButtonOnHome: () -> Unit = {},
    onResetActionButtonPosition: () -> Unit = {},
    onSetEdgePanelEnabled: (Boolean) -> Unit = {},
    onSetEdgePanelHandleWidthDp: (Float) -> Unit = {},
    onSetEdgePanelHandleHeightFraction: (Float) -> Unit = {},
    onSetEdgePanelHandleOffsetYFraction: (Float) -> Unit = {},
    onSetEdgePanelApps: (List<String>) -> Unit = {},
    onSetHomeDoubleTapAction: (String) -> Unit = {},
    onSetBackTapEnabled: (Boolean) -> Unit = {},
    onSetBackTapThreshold: (Float) -> Unit = {},
    onSetBackTapDoubleAction: (String) -> Unit = {},
    onSetBackTapDoubleAppPackage: (String?) -> Unit = {},
    onSetBackTapTripleAction: (String) -> Unit = {},
    onSetBackTapTripleAppPackage: (String?) -> Unit = {},
    onSetBackTapHapticEnabled: (Boolean) -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    onSetHealthEdgePillEnabled: (Boolean) -> Unit = {},
    onToggleHealthMetric: (String) -> Unit = {},
    onSetHealthStepGoal: (Int) -> Unit = {},
    onSetHealthCalorieGoal: (Int) -> Unit = {},
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    BackHandler(enabled = state.isSettingsOpen) {
        onDismiss()
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val veilTheme = LocalVeilTheme.current
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    val wallpaperLuma = state.adaptiveContrastStatus.wallpaperLuminance
    val accentColor = LocalVeilAccent.current
    val swipeUpThresholdPx = with(density) { 48.dp.toPx() }
    val handleDismissThresholdPx = with(density) { 44.dp.toPx() }
    var subDialog by remember { mutableStateOf<SettingsSubDialog?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedGroups by remember { mutableStateOf(emptySet<String>()) }
    val actionButtonBringIntoView = remember { BringIntoViewRequester() }

    LaunchedEffect(state.isSettingsOpen, state.settingsTargetGroupId) {
        if (!state.isSettingsOpen) {
            subDialog = null
            searchQuery = ""
        } else if (state.settingsTargetGroupId != null) {
            val target = state.settingsTargetGroupId
            searchQuery = ""
            expandedGroups = expandedGroups + target
            if (target == SettingsGroupId.ACTION_BUTTON) {
                delay(240L)
                runCatching { actionButtonBringIntoView.bringIntoView() }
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
                        onDismiss()
                    }
                } else {
                    pushedUp = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y < -850f && consumed.y == 0f) {
                    pushedUp = 0f
                    onDismiss()
                } else {
                    pushedUp = 0f
                }
                return Velocity.Zero
            }
        }
    }

    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    // Group 1 labels: Home Layout & Folders
    val homeFoldersGroupTitle = stringResource(R.string.settings_group_home_folders)
    val folderLabelsTitle = stringResource(R.string.settings_show_folder_labels)
    val hideDesktopFoldersTitle = stringResource(R.string.settings_hide_desktop_folders)
    val folderPopupShowLabelsTitle = stringResource(R.string.settings_folder_popup_show_labels)
    val drawerShowAppNamesTitle = stringResource(R.string.settings_drawer_show_app_names)
    val folderPopupOpacityTitle = stringResource(R.string.settings_folder_popup_opacity)
    val homeDoubleTapTitle = stringResource(R.string.settings_home_double_tap_title)
    val edgePanelTitle = stringResource(R.string.settings_edge_panel_title)
    val edgePanelWidthTitle = stringResource(R.string.settings_edge_panel_width)
    val edgePanelLengthTitle = stringResource(R.string.settings_edge_panel_length)
    val edgePanelPositionTitle = stringResource(R.string.settings_edge_panel_position)
    val edgePanelAppsTitle = stringResource(R.string.settings_edge_panel_apps)

    val homeFoldersHeaderMatch = matchesFilter(trimmedQuery, homeFoldersGroupTitle, "home", "layout", "folders", "edge", "panel", "bar", "popup", "drawer", "gesture", "gestures", "double tap")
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
        "5-way",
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
    val folderPopupOpacityMatch = homeFoldersHeaderMatch || matchesFilter(
        trimmedQuery,
        folderPopupOpacityTitle,
        "opacity",
        "transparency",
        "transparent",
        "clear",
        "blur",
        "glass",
        "frost",
        "popup",
        "pop-up",
        "drawer",
        "all apps",
        "edge bar",
        "edge panel",
        "5-way",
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
        folderPopupOpacityMatch ||
        homeDoubleTapMatch ||
        edgePanelMatch

    // Group 2 labels: Icons & Theme
    val iconsThemeGroupTitle = stringResource(R.string.settings_group_icons_theme)
    val wallpaperStylesThemesTitle = stringResource(R.string.settings_wallpaper_style_title)
    val iconPackTitle = stringResource(R.string.settings_icon_style)
    val iconSizeTitle = stringResource(R.string.settings_menu_icon_size)
    val adaptiveNightContrastTitle = stringResource(R.string.settings_adaptive_night_contrast_title)
    val dynamicWeatherEffectsTitle = stringResource(R.string.settings_dynamic_weather_effects_title)
    val bedtimeSpotifyToggleTitle = stringResource(R.string.settings_bedtime_spotify_enabled_title)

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
        "night",
        "contrast",
        "bedtime",
        "brightness",
        "spotify",
        "playlist",
        "weather",
        "rain",
        "fog",
        "storm",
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
    )
    val iconPackMatch = iconsThemeHeaderMatch || matchesFilter(trimmedQuery, iconPackTitle, "icon", "pack", "nova", "adw", "filled", "color", "style")
    val iconSizeMatch = iconsThemeHeaderMatch || matchesFilter(trimmedQuery, iconSizeTitle, "icon", "size", "scale", "folder", "color", "palette")
    val adaptiveNightContrastMatch = iconsThemeHeaderMatch || matchesFilter(
        trimmedQuery,
        adaptiveNightContrastTitle,
        "adaptive night contrast",
        "bedtime",
        "extra dim",
        "brightness",
        "threshold",
        "contrast",
        "luminance",
        "night",
    )
    val dynamicWeatherEffectsMatch = iconsThemeHeaderMatch || matchesFilter(
        trimmedQuery,
        dynamicWeatherEffectsTitle,
        "dynamic weather",
        "weather",
        "effects",
        "wallpaper",
        "rain",
        "fog",
        "storm",
        "overcast",
        "sun",
    )
    val bedtimeSpotifyToggleMatch = iconsThemeHeaderMatch || matchesFilter(
        trimmedQuery,
        bedtimeSpotifyToggleTitle,
        "bedtime",
        "spotify",
        "playlist",
        "playlists",
        "moon",
        "sleep",
        "music",
        "icon",
    )
    val showGroupIconsTheme = !isSearching ||
        wallpaperStylesThemesMatch ||
        iconPackMatch ||
        iconSizeMatch ||
        adaptiveNightContrastMatch ||
        dynamicWeatherEffectsMatch ||
        bedtimeSpotifyToggleMatch

    // Group 3 labels: 5-Way Action Button
    val actionGroupTitle = stringResource(R.string.settings_group_action_button)
    val fanFoldersTitle = stringResource(R.string.settings_fan_folders_title)
    val actionHeaderMatch = matchesFilter(
        trimmedQuery,
        actionGroupTitle,
        fanFoldersTitle,
        "action",
        "button",
        "5-way",
        "swipe",
        "tap",
        "shortcut",
        "gesture",
        "up",
        "down",
        "left",
        "right",
        "fan",
        "radial",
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
    val dotsTitle = stringResource(R.string.settings_show_notification_dots)
    val privacyTitle = stringResource(R.string.settings_notification_privacy_title)
    val quickReplyBubblesTitle = stringResource(R.string.settings_quick_reply_bubbles_title)
    val allowedContactsTitle = stringResource(R.string.settings_allowed_contacts_title)
    val statusBarTitle = stringResource(R.string.settings_show_system_bars)
    val autoKeyboardTitle = stringResource(R.string.settings_auto_open_drawer_keyboard)
    val defaultHomeTitle = stringResource(R.string.settings_default_home)
    val exportBackupTitle = stringResource(R.string.settings_backup_export)
    val importBackupTitle = stringResource(R.string.settings_backup_import)

    val systemHeaderMatch = matchesFilter(trimmedQuery, systemGroupTitle, "notification", "access", "listener", "system", "backup", "privacy", "keyboard", "drawer", "quick reply", "bubble", "contacts", "reply", "sms", "messages")
    val dotsMatch = systemHeaderMatch || matchesFilter(trimmedQuery, dotsTitle, "notification", "access", "listener", "dot", "badge", "alert", "clear")
    val privacyMatch = systemHeaderMatch || matchesFilter(trimmedQuery, privacyTitle, "privacy", "preview", "notification", "alert")
    val quickReplyMatch = systemHeaderMatch || matchesFilter(trimmedQuery, quickReplyBubblesTitle, allowedContactsTitle, "quick reply", "quick-reply", "bubble", "bubbles", "contact", "contacts", "favorite", "selected", "reply", "sms", "messages")
    val statusBarMatch = systemHeaderMatch || matchesFilter(trimmedQuery, statusBarTitle, "status bar", "system bar", "fullscreen", "hide", "swipe")
    val autoKeyboardMatch = systemHeaderMatch || matchesFilter(trimmedQuery, autoKeyboardTitle, "keyboard", "drawer", "all apps", "search")
    val defaultHomeMatch = systemHeaderMatch || matchesFilter(trimmedQuery, defaultHomeTitle, "default", "home", "launcher")
    val backupMatch = systemHeaderMatch || matchesFilter(trimmedQuery, exportBackupTitle, importBackupTitle, "backup", "export", "import", "restore", "json")
    val showGroupNotificationsSystem = !isSearching || dotsMatch || privacyMatch || quickReplyMatch || statusBarMatch || autoKeyboardMatch || defaultHomeMatch || backupMatch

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
    val backTapThresholdTitle = stringResource(R.string.settings_back_tap_threshold_title)
    val backTapMatch = matchesFilter(
        trimmedQuery,
        backTapGroupTitle,
        backTapEnabledTitle,
        backTapThresholdTitle,
        "back tap",
        "back-tap",
        "quick tap",
        "double tap",
        "triple tap",
        "triple-tap",
        "gesture",
        "gestures",
        "sensitivity",
        "threshold",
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

    val anyGroupMatched = showGroupHomeFolders || showGroupIconsTheme || showGroupActionButton || showGroupBackTap || showGroupHealthPill || showGroupMapsPlaces || showGroupNotificationsSystem

    val iconStyleSummary = when {
        state.preferences.iconPackPackage != null -> {
            val packLabel = state.installedIconPacks
                .firstOrNull { it.packageName == state.preferences.iconPackPackage }
                ?.label ?: state.preferences.iconPackPackage
            stringResource(R.string.settings_icon_style_pack_prefix, packLabel)
        }
        state.preferences.useFilledColorIcons -> stringResource(R.string.settings_icon_style_filled_color)
        state.preferences.useMonochromeIcons -> stringResource(R.string.settings_icon_style_monochrome)
        else -> stringResource(R.string.settings_icon_style_original)
    }

    val assignedActionsCount = listOf(
        state.preferences.primaryButtonAppKey,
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

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = state.isSettingsOpen,
            enter = fadeIn(animationSpec = veilTheme.motion.settle.toAnimationSpec()),
            exit = fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        val sheetCornerDp = veilTheme.shape.largeCornerDp.dp
        val sheetShape = RoundedCornerShape(topStart = sheetCornerDp, topEnd = sheetCornerDp)
        AnimatedVisibility(
            visible = state.isSettingsOpen,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
            ) + fadeIn(animationSpec = veilTheme.motion.settle.toAnimationSpec()),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
            ) + fadeOut(
                animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .padding(top = 24.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides VeilSilver) {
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
                                            onDismiss()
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
                                .background(VeilMutedSilver.copy(alpha = 0.45f)),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nestedScroll(swipeUpAtBottomConnection)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .imePadding()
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
                        color = VeilSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val isWakeAlarmOn = state.preferences.wakeUpAlarmEnabled
                val wakeAlarmStatusText = if (isWakeAlarmOn) {
                    stringResource(R.string.wake_up_alarm_status_on)
                } else {
                    stringResource(R.string.wake_up_alarm_status_off)
                }
                val wakeAlarmSwitchCd = if (isWakeAlarmOn) {
                    stringResource(R.string.cd_wake_up_alarm_toggle_off)
                } else {
                    stringResource(R.string.cd_wake_up_alarm_toggle_on)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleWakeUpAlarm(!isWakeAlarmOn) }
                        .testTag("settings_top_bar_wake_alarm_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Alarm,
                        contentDescription = null,
                        tint = if (isWakeAlarmOn) accentColor else VeilMutedSilver,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = wakeAlarmStatusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (isWakeAlarmOn) accentColor else VeilMutedSilver,
                        maxLines = 1,
                    )
                    VeilSwitch(
                        checked = isWakeAlarmOn,
                        onCheckedChange = onToggleWakeUpAlarm,
                        wallpaperLuminance = wallpaperLuma,
                        isAdaptiveNightActive = isNightActive,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = 0.78f
                                scaleY = 0.78f
                            }
                            .semantics { contentDescription = wakeAlarmSwitchCd }
                            .testTag("settings_top_bar_wake_alarm_switch"),
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.picker_done),
                        tint = VeilMutedSilver,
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
                        color = VeilMutedSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_search_clear),
                                tint = VeilMutedSilver,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor.copy(alpha = 0.7f),
                    unfocusedBorderColor = VeilHairline,
                    focusedTextColor = VeilSilver,
                    unfocusedTextColor = VeilSilver,
                    focusedContainerColor = VeilCardGlass,
                    unfocusedContainerColor = VeilCardGlass,
                    cursorColor = accentColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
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
                        color = VeilMutedSilver,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                        if (!isSearching || folderPopupOpacityMatch) {
                            EdgePanelSliderControl(
                                label = folderPopupOpacityTitle,
                                valueText = "${(state.preferences.folderPopupOpacity * 100f).roundToInt()}%",
                                value = state.preferences.folderPopupOpacity,
                                valueRange = FolderPopupDefaults.MIN_OPACITY..FolderPopupDefaults.MAX_OPACITY,
                                accentColor = accentColor,
                                onValueChange = onSetFolderPopupOpacity,
                                testTag = "setting_folder_popup_opacity_slider",
                            )
                        }

                        if (!isSearching || homeDoubleTapMatch) {
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 8.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = homeDoubleTapTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                )
                                Text(
                                    text = stringResource(R.string.settings_home_double_tap_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VeilMutedSilver,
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
                                                labelColor = VeilMutedSilver,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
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
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 8.dp))
                            SettingsSwitchRow(
                                title = edgePanelTitle,
                                subtitle = stringResource(R.string.settings_edge_panel_desc),
                                checked = state.preferences.edgePanelEnabled,
                                onCheckedChange = onSetEdgePanelEnabled,
                                testTag = "setting_edge_panel_enabled",
                            )

                            if (state.preferences.edgePanelEnabled || isSearching) {
                                Spacer(modifier = Modifier.height(6.dp))
                                EdgePanelSliderControl(
                                    label = edgePanelWidthTitle,
                                    valueText = "${state.preferences.edgePanelHandleWidthDp.roundToInt()} dp",
                                    value = state.preferences.edgePanelHandleWidthDp,
                                    valueRange = EdgePanelDefaults.MIN_HANDLE_WIDTH_DP..EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
                                    accentColor = accentColor,
                                    onValueChange = onSetEdgePanelHandleWidthDp,
                                    testTag = "setting_edge_panel_width_slider",
                                )
                                EdgePanelSliderControl(
                                    label = edgePanelLengthTitle,
                                    valueText = "${(state.preferences.edgePanelHandleHeightFraction * 100f).roundToInt()}%",
                                    value = state.preferences.edgePanelHandleHeightFraction,
                                    valueRange = EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION..EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION,
                                    accentColor = accentColor,
                                    onValueChange = onSetEdgePanelHandleHeightFraction,
                                    testTag = "setting_edge_panel_length_slider",
                                )
                                EdgePanelSliderControl(
                                    label = edgePanelPositionTitle,
                                    valueText = "${(state.preferences.edgePanelHandleOffsetYFraction * 100f).roundToInt()}%",
                                    value = state.preferences.edgePanelHandleOffsetYFraction,
                                    valueRange = EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION..EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION,
                                    accentColor = accentColor,
                                    onValueChange = onSetEdgePanelHandleOffsetYFraction,
                                    testTag = "setting_edge_panel_position_slider",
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
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 6.dp))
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
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = iconSizeTitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = VeilSilver,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_menu_icon_size_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeilMutedSilver,
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${(state.preferences.menuIconScale * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                )
                            }
                            VeilSlider(
                                value = state.preferences.menuIconScale,
                                onValueChange = onSetMenuIconScale,
                                valueRange = 0.80f..2.20f,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                modifier = Modifier.testTag("setting_menu_icon_size_slider"),
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            val adaptiveContrast = LocalAdaptiveContrast.current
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
                                            .background(VeilCardGlass)
                                            .border(
                                                width = 1.25.dp,
                                                color = if (previewColor != null) {
                                                    resolved.copy(alpha = 0.65f)
                                                } else {
                                                    VeilHairlineStrong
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

                        if (!isSearching || adaptiveNightContrastMatch) {
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 8.dp))

                            SettingsSwitchRow(
                                title = adaptiveNightContrastTitle,
                                subtitle = stringResource(R.string.settings_adaptive_night_contrast_desc),
                                checked = state.preferences.adaptiveNightContrastEnabled,
                                onCheckedChange = onSetAdaptiveNightContrastEnabled,
                                testTag = "setting_adaptive_night_contrast",
                            )

                            val adaptiveStatus = state.adaptiveContrastStatus
                            if (state.preferences.adaptiveNightContrastEnabled || isSearching) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.settings_adaptive_brightness_threshold_title),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = VeilSilver,
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.settings_adaptive_brightness_threshold_desc,
                                                adaptiveStatus.thresholdPercent,
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VeilMutedSilver,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "${adaptiveStatus.thresholdPercent}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                    )
                                }
                                VeilSlider(
                                    value = adaptiveStatus.thresholdPercent.toFloat(),
                                    onValueChange = { onSetAdaptiveContrastBrightnessThresholdPercent(it.roundToInt()) },
                                    valueRange = 5f..50f,
                                    wallpaperLuminance = wallpaperLuma,
                                    isAdaptiveNightActive = isNightActive,
                                    modifier = Modifier.testTag("setting_adaptive_brightness_threshold_slider"),
                                )
                            }
                            val wallpaperLumaPercent = (adaptiveStatus.wallpaperLuminance * 100f).roundToInt().coerceIn(0, 100)
                            val brightnessLabel = stringResource(
                                R.string.settings_adaptive_status_brightness,
                                adaptiveStatus.brightnessPercent,
                            )
                            val bedtimeLabel = stringResource(
                                if (adaptiveStatus.isBedtimeOrNightActive) {
                                    R.string.settings_adaptive_status_bedtime_active
                                } else {
                                    R.string.settings_adaptive_status_bedtime_off
                                },
                            )
                            val wallpaperLabel = stringResource(
                                if (adaptiveStatus.isLightWallpaperRegion) {
                                    R.string.settings_adaptive_status_wallpaper_light
                                } else {
                                    R.string.settings_adaptive_status_wallpaper_dark
                                },
                                wallpaperLumaPercent,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VeilCardGlass)
                                    .border(1.dp, VeilHairline, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("setting_adaptive_night_contrast_status"),
                            ) {
                                Text(
                                    text = "$brightnessLabel  ·  $bedtimeLabel  ·  $wallpaperLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (adaptiveStatus.isNightOverrideActive) accentColor else VeilMutedSilver,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (!isSearching || dynamicWeatherEffectsMatch) {
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 8.dp))

                            SettingsSwitchRow(
                                title = dynamicWeatherEffectsTitle,
                                subtitle = stringResource(R.string.settings_dynamic_weather_effects_desc),
                                checked = state.preferences.dynamicWeatherWallpaperEnabled,
                                onCheckedChange = onSetDynamicWeatherWallpaperEnabled,
                                testTag = "setting_dynamic_weather_effects",
                            )
                        }

                        if (!isSearching || bedtimeSpotifyToggleMatch) {
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 8.dp))

                            SettingsSwitchRow(
                                title = bedtimeSpotifyToggleTitle,
                                subtitle = stringResource(R.string.settings_bedtime_spotify_enabled_desc),
                                checked = state.preferences.bedtimeSpotifyEnabled,
                                onCheckedChange = onSetBedtimeSpotifyEnabled,
                                testTag = "setting_bedtime_spotify_enabled",
                            )
                        }
                    }
                }

                // 4) 5-Way Action Button (Interactive 5-node cross-pad + Fan folders)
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
                        Text(
                            text = stringResource(R.string.settings_cross_pad_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )

                        // Interactive 5-node cross-pad layout
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            // Top: Swipe Up
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CrossPadActionNode(
                                    directionLabel = stringResource(R.string.settings_cross_pad_up),
                                    app = state.secondaryButtonApp,
                                    packBitmap = state.secondaryButtonApp?.let { state.appPackIcons[it.componentKey] },
                                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                                    accentColor = accentColor,
                                    isCenter = false,
                                    onClick = { subDialog = SettingsSubDialog.PickSecondaryButton },
                                    modifier = Modifier
                                        .fillMaxWidth(0.36f)
                                        .testTag("setting_secondary_button_app"),
                                )
                            }

                            // Middle Row: Swipe Left | Center Tap | Swipe Right
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                CrossPadActionNode(
                                    directionLabel = stringResource(R.string.settings_cross_pad_left),
                                    app = state.swipeLeftButtonApp,
                                    packBitmap = state.swipeLeftButtonApp?.let { state.appPackIcons[it.componentKey] },
                                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                                    accentColor = accentColor,
                                    isCenter = false,
                                    onClick = { subDialog = SettingsSubDialog.PickSwipeLeftButton },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setting_swipe_left_button_app"),
                                )

                                CrossPadActionNode(
                                    directionLabel = stringResource(R.string.settings_cross_pad_tap),
                                    app = state.primaryButtonApp,
                                    packBitmap = state.primaryButtonApp?.let { state.appPackIcons[it.componentKey] },
                                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                                    accentColor = accentColor,
                                    isCenter = true,
                                    onClick = { subDialog = SettingsSubDialog.PickPrimaryButton },
                                    modifier = Modifier
                                        .weight(1.06f)
                                        .testTag("setting_primary_button_app"),
                                )

                                CrossPadActionNode(
                                    directionLabel = stringResource(R.string.settings_cross_pad_right),
                                    app = state.swipeRightButtonApp,
                                    packBitmap = state.swipeRightButtonApp?.let { state.appPackIcons[it.componentKey] },
                                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                                    accentColor = accentColor,
                                    isCenter = false,
                                    onClick = { subDialog = SettingsSubDialog.PickSwipeRightButton },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("setting_swipe_right_button_app"),
                                )
                            }

                            // Bottom: Swipe Down
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CrossPadActionNode(
                                    directionLabel = stringResource(R.string.settings_cross_pad_down),
                                    app = state.swipeDownButtonApp,
                                    packBitmap = state.swipeDownButtonApp?.let { state.appPackIcons[it.componentKey] },
                                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                                    accentColor = accentColor,
                                    isCenter = false,
                                    onClick = { subDialog = SettingsSubDialog.PickSwipeDownButton },
                                    modifier = Modifier
                                        .fillMaxWidth(0.36f)
                                        .testTag("setting_swipe_down_button_app"),
                                )
                            }
                        }

                        HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

                        val isButtonAtDefaultCorner =
                            state.preferences.actionButtonHorizontalBias >= 0.995f &&
                                state.preferences.actionButtonVerticalBias >= 0.995f
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_action_button_position_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = VeilSilver,
                                )
                                Text(
                                    text = stringResource(R.string.settings_action_button_position_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (!isButtonAtDefaultCorner) {
                                TextButton(
                                    onClick = onResetActionButtonPosition,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("setting_action_button_reset_position"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_action_button_reset_pos_btn),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VeilMutedSilver,
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            VeilPillButton(
                                onClick = onMoveActionButtonOnHome,
                                selected = true,
                                tier = VeilSurfaceTier.SUBTLE,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("setting_action_button_move_position"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenWith,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_action_button_move_btn),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentColor,
                                    maxLines = 1,
                                )
                            }
                        }

                        HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

                        val fanFolders = remember(state.homeFolders) {
                            state.homeFolders.filter { it.folder.showInRadialFan }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fanFoldersTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = VeilSilver,
                                )
                                Text(
                                    text = if (fanFolders.size > 1) {
                                        stringResource(R.string.settings_fan_folder_reorder_hint)
                                    } else {
                                        stringResource(R.string.settings_fan_folders_desc)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            VeilPillButton(
                                onClick = onCreateFanFolder,
                                selected = true,
                                tier = VeilSurfaceTier.SUBTLE,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("setting_fan_folders_new_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CreateNewFolder,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_fan_folders_new),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentColor,
                                    maxLines = 1,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (fanFolders.isEmpty()) {
                            VeilCard(
                                tier = VeilSurfaceTier.SUBTLE,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setting_fan_folders_empty"),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_fan_folders_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                )
                            }
                        } else {
                            ReorderableFanFoldersList(
                                fanFolders = fanFolders,
                                folderPackIcons = state.folderPackIcons,
                                useFilledColorIcons = state.preferences.useFilledColorIcons,
                                accentColor = accentColor,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                onEditFanFolder = onEditFanFolder,
                                onMoveFolderToDesktop = onMoveFolderToDesktop,
                                onReorderFanFolders = onReorderFanFolders,
                            )
                        }
                    }
                    }
                }

                // 3.5) Back Tap Gesture
                if (showGroupBackTap) {
                    val isExpanded = isSearching || SettingsGroupId.BACK_TAP in expandedGroups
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
                            state.preferences.backTapThreshold,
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
                            threshold = state.preferences.backTapThreshold,
                            doubleAction = state.preferences.backTapDoubleAction,
                            doubleAppPackage = state.preferences.backTapDoubleAppPackage,
                            tripleAction = state.preferences.backTapTripleAction,
                            tripleAppPackage = state.preferences.backTapTripleAppPackage,
                            hapticEnabled = state.preferences.backTapHapticEnabled,
                            hasNotificationListenerAccess = state.hasNotificationListenerAccess,
                            isCalibrationVisible = state.isSettingsOpen && isExpanded,
                            allApps = allApps,
                            useMonochromeIcons = state.preferences.useMonochromeIcons,
                            appPackIcons = state.appPackIcons,
                            onSetEnabled = onSetBackTapEnabled,
                            onSetThreshold = onSetBackTapThreshold,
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
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 10.dp))
                            Text(
                                text = healthMetricsTitle,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = VeilSilver,
                            )
                            Text(
                                text = stringResource(R.string.settings_health_metrics_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = VeilMutedSilver,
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
                                            uncheckedColor = VeilMutedSilver,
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
                                            fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (isChecked) VeilSilver else VeilMutedSilver,
                                    )
                                }
                            }
                        }

                        if (!isSearching || healthGoalsMatch) {
                            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 10.dp))
                            val intFmt = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = healthStepGoalTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_health_goal_steps_value,
                                        intFmt.format(state.preferences.healthStepGoal),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF22C55E),
                                )
                            }
                            VeilSlider(
                                value = state.preferences.healthStepGoal.toFloat(),
                                onValueChange = { onSetHealthStepGoal(it.roundToInt()) },
                                valueRange = HealthEdgePillDefaults.MIN_STEP_GOAL.toFloat()..HealthEdgePillDefaults.MAX_STEP_GOAL.toFloat(),
                                steps = 57,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                modifier = Modifier.testTag("setting_health_step_goal_slider"),
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = healthCalorieGoalTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_health_goal_kcal_value,
                                        intFmt.format(state.preferences.healthCalorieGoal),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF59E0B),
                                )
                            }
                            VeilSlider(
                                value = state.preferences.healthCalorieGoal.toFloat(),
                                onValueChange = { onSetHealthCalorieGoal(it.roundToInt()) },
                                valueRange = HealthEdgePillDefaults.MIN_CALORIE_GOAL.toFloat()..HealthEdgePillDefaults.MAX_CALORIE_GOAL.toFloat(),
                                steps = 57,
                                wallpaperLuminance = wallpaperLuma,
                                isAdaptiveNightActive = isNightActive,
                                modifier = Modifier.testTag("setting_health_calorie_goal_slider"),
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
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
                            var showPlacesApiKey by remember { mutableStateOf(false) }
                            val focusManager = LocalFocusManager.current

                            LaunchedEffect(state.preferences.googlePlacesApiKey) {
                                val saved = state.preferences.googlePlacesApiKey
                                if (saved != placesKeyInput.trim()) {
                                    placesKeyInput = saved
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.04f),
                                border = BorderStroke(0.75.dp, VeilHairline),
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
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                color = VeilSilver,
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_places_api_key_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VeilMutedSilver,
                                            )
                                        }
                                        if (placesKeyInput.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    placesKeyInput = ""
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
                                            onSetGooglePlacesApiKey(updated)
                                        },
                                        singleLine = true,
                                        placeholder = {
                                            Text(
                                                text = stringResource(R.string.settings_places_api_key_placeholder),
                                                color = VeilMutedSilver,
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
                                            onDone = { focusManager.clearFocus() },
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
                                                    tint = VeilMutedSilver,
                                                )
                                            }
                                        },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = VeilSilver,
                                            unfocusedTextColor = VeilSilver,
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = VeilHairlineStrong,
                                            cursorColor = accentColor,
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("setting_places_api_key_input"),
                                    )
                                }
                            }
                        }
                    }
                }

                // 5) Notifications, System & Backup
                if (showGroupNotificationsSystem) {
                    val isExpanded = isSearching || SettingsGroupId.NOTIFICATIONS_SYSTEM in expandedGroups
                    val dotsStatus = if (state.preferences.showNotificationDots) privacySummary else "Dots off"
                    SettingsAccordionCard(
                        icon = Icons.Outlined.Notifications,
                        title = systemGroupTitle,
                        summary = "$dotsStatus · ${if (state.isDefaultHomeApp) "Default Home" else "Backup"}",
                        expanded = isExpanded,
                        accentColor = accentColor,
                        onToggle = { toggleGroup(SettingsGroupId.NOTIFICATIONS_SYSTEM) },
                        testTag = "settings_card_notifications_system",
                    ) {
                        if (!isSearching || dotsMatch) {
                            SettingsSwitchRow(
                                title = dotsTitle,
                                subtitle = stringResource(R.string.settings_show_notification_dots_desc),
                                checked = state.preferences.showNotificationDots,
                                onCheckedChange = onSetShowNotificationDots,
                                testTag = "setting_show_notification_dots",
                            )
                        }

                        if ((!isSearching || privacyMatch) && state.preferences.showNotificationDots) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            ) {
                                Text(
                                    text = privacyTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                )
                                Text(
                                    text = stringResource(R.string.settings_notification_privacy_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VeilMutedSilver,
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
                                                labelColor = VeilMutedSilver,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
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
                                                labelColor = VeilMutedSilver,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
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
                                                labelColor = VeilMutedSilver,
                                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                                selectedLabelColor = accentColor,
                                            ),
                                            modifier = Modifier.testTag("setting_privacy_dot_only"),
                                        )
                                    }
                                }
                            }
                        }

                        if (!isSearching || quickReplyMatch) {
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
                                                    color = VeilSilver,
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
                                        color = Color.White.copy(alpha = 0.04f),
                                        border = BorderStroke(0.75.dp, VeilHairline),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = allowedContactsTitle,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                color = VeilSilver,
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_allowed_contacts_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VeilMutedSilver,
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

                        if (!isSearching || dotsMatch || quickReplyMatch) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.04f),
                                border = BorderStroke(0.75.dp, VeilHairline),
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
                                        color = VeilMutedSilver,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.settings_alerts_native_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VeilMutedSilver,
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
                                        color = VeilSilver,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_default_home_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeilMutedSilver,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = VeilMutedSilver,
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
                                        color = VeilSilver,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_export_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeilMutedSilver,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = VeilMutedSilver,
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
                                        color = VeilSilver,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_import_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeilMutedSilver,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = VeilMutedSilver,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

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
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_version_store_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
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
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetPrimaryButtonApp(key)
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
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeRightApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickIconStyle -> {
            IconStylePickerDialog(
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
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
                unselectedColor = VeilMutedSilver,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (selected) VeilSilver else VeilSilver.copy(alpha = 0.9f),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = VeilMutedSilver,
            )
        }
        if (trailingActionLabel != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = trailingActionLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    val borderColor by animateColorAsState(
        targetValue = if (expanded) accentColor.copy(alpha = 0.42f) else Color.Transparent,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "settings_accordion_border",
    )

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = cardShape,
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
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = VeilSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!expanded) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (expanded) accentColor else VeilMutedSilver,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                    fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                exit = shrinkVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                    fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                ) {
                    HorizontalDivider(
                        color = VeilHairline,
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
): Int {
    if (itemHeightsPx.size <= 1 || fromIndex !in itemHeightsPx.indices) return fromIndex
    val centers = FloatArray(itemHeightsPx.size)
    var cursor = 0f
    for (i in itemHeightsPx.indices) {
        val h = itemHeightsPx[i].coerceAtLeast(48f)
        centers[i] = cursor + h * 0.5f
        cursor += h + spacingPx
    }
    val draggedCenter = centers[fromIndex] + dragOffsetY
    var target = fromIndex
    while (target < itemHeightsPx.lastIndex) {
        val nextMid = (centers[target] + centers[target + 1]) * 0.5f
        if (draggedCenter >= nextMid) {
            target++
        } else {
            break
        }
    }
    while (target > 0) {
        val prevMid = (centers[target] + centers[target - 1]) * 0.5f
        if (draggedCenter <= prevMid) {
            target--
        } else {
            break
        }
    }
    return target
}

internal fun reorderListMovingIndex(
    ids: List<String>,
    fromIndex: Int,
    toIndex: Int,
): List<String> {
    if (fromIndex !in ids.indices || toIndex !in ids.indices || fromIndex == toIndex) {
        return ids
    }
    val mutable = ids.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable
}

@Composable
private fun ReorderableFanFoldersList(
    fanFolders: List<HomeFolderUi>,
    folderPackIcons: Map<String, ImageBitmap>,
    useFilledColorIcons: Boolean,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onEditFanFolder: (AppFolder) -> Unit,
    onMoveFolderToDesktop: (String) -> Unit,
    onReorderFanFolders: (List<String>) -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val spacingPx = with(density) { 8.dp.toPx() }
    val liftedShadowPx = with(density) { 14.dp.toPx() }

    val latestFolders by rememberUpdatedState(fanFolders)
    val latestOnReorder by rememberUpdatedState(onReorderFanFolders)
    val latestHapticsEnabled by rememberUpdatedState(veilTheme.motion.hapticsEnabled)

    val rowHeightsPx = remember { mutableStateMapOf<String, Float>() }
    var activeDragId by remember { mutableStateOf<String?>(null) }
    var activeFromIndex by remember { mutableIntStateOf(-1) }
    var targetDropIndex by remember { mutableIntStateOf(-1) }
    val dragTranslationY = remember { mutableFloatStateOf(0f) }
    val settlingOffsetY = remember { Animatable(0f) }
    var settlingId by remember { mutableStateOf<String?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setting_fan_folders_list"),
    ) {
        fanFolders.forEachIndexed { index, folderUi ->
            val folder = folderUi.folder
            val packBitmap = folderPackIcons[folder.id]
            val appCountLabel = if (folderUi.apps.size == 1) {
                stringResource(R.string.settings_fan_folders_app_count_one, 1)
            } else {
                stringResource(R.string.settings_fan_folders_app_count_many, folderUi.apps.size)
            }
            val editCd = stringResource(R.string.settings_fan_folder_edit_cd, folder.name)
            val removeCd = stringResource(R.string.settings_fan_folder_remove_cd, folder.name)
            val dragHandleCd = stringResource(R.string.settings_fan_folder_drag_handle_cd, folder.name)

            val isDraggingAny = activeDragId != null
            val isDragged = activeDragId == folder.id
            val isSettling = settlingId == folder.id
            val showDropAbove = isDraggingAny &&
                targetDropIndex == index &&
                targetDropIndex < activeFromIndex
            val showDropBelow = isDraggingAny &&
                targetDropIndex == index &&
                targetDropIndex >= activeFromIndex

            if (showDropAbove) {
                FanFolderDropTargetDivider(accentColor = accentColor)
            }

            val cardScale by animateFloatAsState(
                targetValue = if (isDragged) 1.03f else 1f,
                animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                label = "fan_folder_drag_scale_${folder.id}",
            )
            val cardTilt by animateFloatAsState(
                targetValue = if (isDragged) 1.15f else 0f,
                animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                label = "fan_folder_drag_tilt_${folder.id}",
            )
            val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
            var handleCoords by remember(folder.id) { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }

            VeilCard(
                tier = VeilSurfaceTier.ELEVATED,
                shape = cardShape,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragged) 10f else if (isSettling) 5f else 0f)
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            rowHeightsPx[folder.id] = size.height.toFloat()
                        }
                    }
                    .graphicsLayer {
                        translationY = when {
                            isDragged -> dragTranslationY.floatValue
                            isSettling -> settlingOffsetY.value
                            else -> 0f
                        }
                        scaleX = cardScale
                        scaleY = cardScale
                        rotationZ = cardTilt
                        shadowElevation = if (isDragged) liftedShadowPx else 0f
                    }
                    .then(
                        if (isDragged) {
                            Modifier.border(
                                width = 1.5.dp,
                                color = accentColor.copy(alpha = 0.78f),
                                shape = cardShape,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .testTag("setting_fan_folder_row_${folder.id}"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditFanFolder(folder) }
                                .semantics { contentDescription = editCd }
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .border(1.dp, accentColor.copy(alpha = 0.32f), CircleShape),
                            ) {
                                if (packBitmap != null) {
                                    Image(
                                        bitmap = packBitmap,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    FolderVectorGlyph(
                                        iconKey = folder.iconKey,
                                        useFilledColor = useFilledColorIcons,
                                        tint = accentColor,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = VeilSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = appCountLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (fanFolders.size > 1) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .onGloballyPositioned { coords -> handleCoords = coords }
                                    .semantics { contentDescription = dragHandleCd }
                                    .pointerInput(folder.id) {
                                        val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                                        val grabSlopPx = 6f
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var currentLocalPos = down.position
                                            var dragStarted = false
                                            var pointerReleased = false

                                            while (!pointerReleased && !dragStarted) {
                                                val event = withTimeoutOrNull(longPressTimeoutMs) {
                                                    awaitPointerEvent(PointerEventPass.Main)
                                                }
                                                if (event == null) {
                                                    dragStarted = true
                                                    break
                                                }
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null || !change.pressed) {
                                                    pointerReleased = true
                                                    break
                                                }
                                                val deltaY = change.position.y - down.position.y
                                                currentLocalPos = change.position
                                                if (abs(deltaY) >= grabSlopPx) {
                                                    change.consume()
                                                    dragStarted = true
                                                    break
                                                }
                                            }

                                            if (pointerReleased && !dragStarted) return@awaitEachGesture

                                            val currentList = latestFolders
                                            val startIdx = currentList.indexOfFirst { it.folder.id == folder.id }
                                            if (startIdx !in currentList.indices) return@awaitEachGesture

                                            val capturedHeights = currentList.map { item ->
                                                rowHeightsPx[item.folder.id] ?: with(density) { 104.dp.toPx() }
                                            }
                                            if (latestHapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            activeDragId = folder.id
                                            activeFromIndex = startIdx
                                            targetDropIndex = startIdx
                                            dragTranslationY.floatValue = 0f

                                            var lastRootY = handleCoords?.localToRoot(currentLocalPos)?.y
                                                ?: currentLocalPos.y
                                            if (currentLocalPos.y != down.position.y) {
                                                val initialDy = currentLocalPos.y - down.position.y
                                                dragTranslationY.floatValue = initialDy
                                                targetDropIndex = computeDragReorderTargetIndex(
                                                    fromIndex = startIdx,
                                                    dragOffsetY = initialDy,
                                                    itemHeightsPx = capturedHeights,
                                                    spacingPx = spacingPx,
                                                )
                                            }

                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Main)
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null || !change.pressed) break
                                                val rootY = handleCoords?.localToRoot(change.position)?.y
                                                val dy = if (rootY != null) {
                                                    val d = rootY - lastRootY
                                                    lastRootY = rootY
                                                    d
                                                } else {
                                                    change.positionChange().y
                                                }
                                                change.consume()
                                                dragTranslationY.floatValue += dy
                                                val nextTarget = computeDragReorderTargetIndex(
                                                    fromIndex = startIdx,
                                                    dragOffsetY = dragTranslationY.floatValue,
                                                    itemHeightsPx = capturedHeights,
                                                    spacingPx = spacingPx,
                                                )
                                                if (nextTarget != targetDropIndex) {
                                                    targetDropIndex = nextTarget
                                                    if (latestHapticsEnabled) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            }

                                            val finalFrom = activeFromIndex
                                            val finalTo = targetDropIndex
                                            val releaseOffset = dragTranslationY.floatValue
                                            activeDragId = null
                                            activeFromIndex = -1
                                            targetDropIndex = -1
                                            dragTranslationY.floatValue = 0f

                                            if (finalFrom != finalTo && finalTo in currentList.indices) {
                                                val reorderedIds = reorderListMovingIndex(
                                                    ids = currentList.map { it.folder.id },
                                                    fromIndex = finalFrom,
                                                    toIndex = finalTo,
                                                )
                                                latestOnReorder(reorderedIds)
                                                if (latestHapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (abs(releaseOffset) > 1f) {
                                                settlingId = folder.id
                                                scope.launch {
                                                    settlingOffsetY.snapTo(releaseOffset)
                                                    settlingOffsetY.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                    )
                                                    if (settlingId == folder.id) {
                                                        settlingId = null
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .testTag("setting_fan_folder_drag_handle_${folder.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = null,
                                    tint = if (isDragged) accentColor else VeilMutedSilver,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = VeilHairline.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                    ) {
                        TextButton(
                            onClick = { onMoveFolderToDesktop(folder.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = removeCd }
                                .testTag("setting_fan_folder_move_desktop_${folder.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_fan_folder_move_to_desktop),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (showDropBelow) {
                FanFolderDropTargetDivider(accentColor = accentColor)
            }
        }
    }
}

@Composable
private fun FanFolderDropTargetDivider(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("setting_fan_folder_drop_indicator"),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.72f)),
        )
        Text(
            text = stringResource(R.string.settings_fan_folder_drop_here),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accentColor,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.72f)),
        )
    }
}

@Composable
private fun CrossPadActionNode(
    directionLabel: String,
    app: AppItem?,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    accentColor: Color,
    isCenter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    val isAssigned = app != null
    val nodeShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    val accentBorderColor = when {
        isAssigned -> accentColor.copy(alpha = 0.62f)
        isCenter -> VeilHairlineStrong
        else -> Color.Transparent
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 74.dp)
            .veilSurface(
                tier = if (isCenter || isAssigned) VeilSurfaceTier.ELEVATED else VeilSurfaceTier.SUBTLE,
                shape = nodeShape,
                isAdaptiveNightActive = isNightActive,
            )
            .then(
                if (isAssigned || isCenter) {
                    Modifier.border(
                        width = if (isCenter) 1.25.dp else 1.dp,
                        color = accentBorderColor,
                        shape = nodeShape,
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (isCenter && isAssigned) {
                    Modifier.background(accentColor.copy(alpha = 0.14f), nodeShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(
            text = directionLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isAssigned || isCenter) accentColor else VeilMutedSilver,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (app != null) {
            MonochromeAppIcon(
                app = app,
                size = 24.dp,
                packBitmap = packBitmap,
                monochrome = useMonochromeIcons,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall,
                color = VeilSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(
                imageVector = if (isCenter) Icons.Outlined.TouchApp else Icons.Outlined.Add,
                contentDescription = null,
                tint = VeilMutedSilver,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_button_not_assigned),
                style = MaterialTheme.typography.labelSmall,
                color = VeilMutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ReplaceFolderWidgetDialog(
    onConfirmReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    VeilDialog(
        onDismissRequest = onDismiss,
        isAdaptiveNightActive = isNightActive,
        modifier = Modifier.testTag("replace_folder_widget_dialog"),
    ) {
        Text(
            text = stringResource(R.string.widget_replace_dialog_title),
            style = MaterialTheme.typography.titleLarge,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.widget_replace_dialog_body),
            style = MaterialTheme.typography.bodyMedium,
            color = VeilMutedSilver,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.picker_cancel), color = VeilSilver)
            }
            Spacer(modifier = Modifier.width(8.dp))
            VeilPillButton(
                onClick = onConfirmReplace,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier.testTag("replace_folder_widget_confirm"),
            ) {
                Text(
                    text = stringResource(R.string.widget_replace_confirm),
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = LocalVeilAccent.current,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val accentColor = LocalVeilAccent.current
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
                color = VeilSilver,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VeilMutedSilver,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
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
                color = VeilSilver,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VeilMutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = VeilMutedSilver,
        )
    }
}

@Composable
private fun EdgePanelSliderControl(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = VeilSilver,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
            )
        }
        VeilSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { onValueChange(it.coerceIn(valueRange.start, valueRange.endInclusive)) },
            valueRange = valueRange,
            isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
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
    val thumbColor = remember(rawSelectedColor, adaptiveContrast) {
        rawSelectedColor?.let { resolveAdaptiveContrastColor(it, adaptiveContrast) } ?: VeilSilver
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
                    color = VeilSilver,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilMutedSilver,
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
                color = if (isDefaultSelected) accentColor.copy(alpha = 0.22f) else VeilCardGlass,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDefaultSelected) accentColor else VeilHairline,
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
                        color = if (isDefaultSelected) accentColor else VeilSilver,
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
                            isDragging = true
                            activeDragFraction = initialFraction
                            onSelectArgb(UnifiedVeilColorScale.sampleArgb(initialFraction))
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    val dragFrac = xToFraction(change.position.x)
                                    activeDragFraction = dragFrac
                                    onSelectArgb(UnifiedVeilColorScale.sampleArgb(dragFrac))
                                }
                            } finally {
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
                        .border(1.dp, VeilHairlineStrong, CircleShape),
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
                            .border(2.5.dp, VeilSilver, CircleShape)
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
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = VeilMutedSilver,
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
                                color = VeilMutedSilver,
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
                                    tint = VeilMutedSilver,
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
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    color = VeilSilver,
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
                    unfocusedBorderColor = VeilHairlineStrong,
                    errorBorderColor = VeilErrorSoft,
                    focusedContainerColor = VeilCardGlass,
                    unfocusedContainerColor = VeilCardGlass,
                    focusedTextColor = VeilSilver,
                    unfocusedTextColor = VeilSilver,
                    cursorColor = accentColor,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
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
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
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
        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp)
            .imePadding()
            .testTag("multi_app_picker_dialog"),
    ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = VeilSilver,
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
                            color = if (isAtCap) accentColor else VeilMutedSilver,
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
                        color = VeilCardGlass,
                        border = BorderStroke(1.dp, VeilHairline),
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
                                color = VeilMutedSilver,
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
                                    color = if (canToggle) VeilSilver else VeilMutedSilver.copy(alpha = 0.55f),
                                    maxLines = 1,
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
                                        uncheckedColor = VeilMutedSilver,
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
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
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
                        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
                    ) {
                        Text(
                            text = stringResource(R.string.picker_save),
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
    }
}

@Composable
private fun FolderAppsFilterSwitch(
    showUnassignedOnly: Boolean,
    onToggle: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    VeilCard(
        tier = VeilSurfaceTier.SUBTLE,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.picker_folder_filter_in_folder),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (!showUnassignedOnly) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (!showUnassignedOnly) accentColor else VeilMutedSilver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(false) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("${testTag}_left_label"),
                )
                VeilSwitch(
                    checked = showUnassignedOnly,
                    onCheckedChange = onToggle,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier.testTag("${testTag}_switch"),
                )
                Text(
                    text = stringResource(R.string.picker_folder_filter_unassigned),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (showUnassignedOnly) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (showUnassignedOnly) accentColor else VeilMutedSilver,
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
                color = VeilMutedSilver,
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
            color = VeilSilver,
            maxLines = 1,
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
                tint = if (index > 0) accentColor else VeilHairlineStrong,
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
                tint = if (index < total - 1) accentColor else VeilHairlineStrong,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onRemove,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.picker_clear),
                tint = VeilMutedSilver,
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
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(allApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) allApps else allApps.filter { it.label.lowercase().contains(q) }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("single_app_picker_dialog"),
    ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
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
                    items(filtered, key = { it.componentKey }) { app ->
                        val isSelected = app.componentKey == selectedKey
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) VeilIceCyan.copy(alpha = 0.14f) else Color.Transparent,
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
                                color = if (isSelected) VeilIceCyan else VeilSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = VeilIceCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onSelect(null) },
                        border = BorderStroke(1.dp, VeilHairlineStrong),
                    ) {
                        Text(stringResource(R.string.picker_clear), color = VeilMutedSilver)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilSilver)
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
        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("back_tap_package_picker_dialog"),
    ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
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
                                    color = if (isSelected) accentColor else VeilSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VeilMutedSilver,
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
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onSelect(null) },
                        border = BorderStroke(1.dp, VeilHairlineStrong),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.picker_clear), color = VeilMutedSilver)
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.picker_cancel), color = VeilSilver)
                    }
                }
    }
}

@Composable
fun FolderEditorDialog(
    existing: AppFolder?,
    allApps: List<AppItem>,
    otherFolderAppKeys: Set<String> = emptySet(),
    installedIconPacks: List<IconPackInfo>,
    defaultIconPackPackage: String?,
    globalFolderColorArgb: Long? = null,
    useMonochromeIcons: Boolean,
    useFilledColorIcons: Boolean = false,
    appPackIcons: Map<String, ImageBitmap>,
    deviceContacts: List<DeviceContact> = emptyList(),
    hasContactsPermission: Boolean = false,
    onRequestContactsPermission: () -> Unit = {},
    loadPackDrawableNames: suspend (String) -> List<String>,
    loadPackDrawableBitmap: suspend (String, String) -> ImageBitmap?,
    systemWidgetProviders: () -> List<SystemWidgetProviderUi>,
    hasWidgetConflictOnHome: (builtInId: String?, providerComponent: ComponentName?) -> Boolean = { _, _ -> false },
    onClearHomeWidgetConflicts: (builtInId: String?, providerComponent: ComponentName?) -> Unit = { _, _ -> },
    onBindSystemWidget: (SystemWidgetProviderUi, (WidgetSlotConfig) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (AppFolder) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: FolderIconKey.DEFAULT) }
    var iconPackPackage by remember { mutableStateOf(existing?.iconPackPackage) }
    var iconPackDrawable by remember { mutableStateOf(existing?.iconPackDrawable) }
    var topWidget by remember { mutableStateOf(existing?.topWidget) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var pendingDraftReplace by remember { mutableStateOf<PendingFolderWidgetReplace?>(null) }
    var showPackIconPicker by remember { mutableStateOf(false) }
    var selectedPackBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val quickSlots = remember(existing?.id) {
        mutableStateListOf<FolderQuickSlot>().apply {
            existing?.quickSlots?.normalizeQuickSlots()?.let { addAll(it) }
        }
    }
    var selectedQuickSlotIndex by remember { mutableStateOf<Int?>(null) }
    var slotActionTargetIndex by remember { mutableStateOf<Int?>(null) }
    var showQuickSlotTypeChooser by remember { mutableStateOf(false) }
    var showQuickSlotAppPicker by remember { mutableStateOf(false) }
    var showQuickSlotContactPicker by remember { mutableStateOf(false) }

    LaunchedEffect(iconPackPackage, iconPackDrawable) {
        val pkg = iconPackPackage
        val drawable = iconPackDrawable
        selectedPackBitmap = if (!pkg.isNullOrBlank() && !drawable.isNullOrBlank()) {
            loadPackDrawableBitmap(pkg, drawable)
        } else {
            null
        }
    }

    val selectedKeys = remember {
        mutableStateListOf<String>().apply {
            existing?.appKeys?.let { addAll(it) }
        }
    }
    val initialSelectedSet = remember(existing?.id) {
        existing?.appKeys?.toSet().orEmpty()
    }
    val initiallyAssignedAnyFolder = remember(otherFolderAppKeys, initialSelectedSet) {
        otherFolderAppKeys + initialSelectedSet
    }
    var showUnassignedOnly by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    val selectedSnapshot = selectedKeys.toSet()
    val filtered = remember(
        allApps,
        search,
        showUnassignedOnly,
        initiallyAssignedAnyFolder,
        initialSelectedSet,
        selectedSnapshot,
    ) {
        val q = search.trim().lowercase()
        allApps.filter { app ->
            val filterMatches = if (showUnassignedOnly) {
                app.componentKey !in initiallyAssignedAnyFolder
            } else {
                app.componentKey in initialSelectedSet || app.componentKey in selectedSnapshot
            }
            val queryMatches = q.isEmpty() || app.label.lowercase().contains(q)
            filterMatches && queryMatches
        }
    }

    val adaptiveContrast = LocalAdaptiveContrast.current
    val previewTint = resolveAdaptiveContrastColor(
        UnifiedVeilColorScale.colorFromArgb(globalFolderColorArgb) ?: VeilIceCyan,
        adaptiveContrast,
    )

    VeilDialog(
        onDismissRequest = onDismiss,
        isAdaptiveNightActive = adaptiveContrast.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 760.dp)
            .imePadding()
            .testTag("folder_editor_dialog"),
    ) {
                Text(
                    text = if (existing == null) {
                        stringResource(R.string.picker_folder_title_create)
                    } else {
                        stringResource(R.string.picker_folder_title_edit)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Single scrollable body so Folder name through Top widget scroll up out of the way,
                // giving full space to the apps list.
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .testTag("folder_editor_scroll_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    item(key = "editor_name") {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.picker_folder_name_label)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VeilIceCyan,
                                unfocusedBorderColor = VeilHairlineStrong,
                                focusedLabelColor = VeilIceCyan,
                                unfocusedLabelColor = VeilMutedSilver,
                                focusedTextColor = VeilSilver,
                                unfocusedTextColor = VeilSilver,
                                cursorColor = VeilIceCyan,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("folder_name_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_icon") {
                        Text(
                            text = stringResource(R.string.picker_folder_category_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilMutedSilver,
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            items(FolderIconKey.allKeys) { key ->
                                val selected = key == iconKey && iconPackDrawable == null
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) previewTint.copy(alpha = 0.22f) else VeilCardGlass,
                                        )
                                        .border(
                                            width = if (selected) 1.dp else 0.dp,
                                            color = if (selected) previewTint else Color.Transparent,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            iconKey = key
                                            iconPackPackage = null
                                            iconPackDrawable = null
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FolderVectorGlyph(
                                        iconKey = key,
                                        useFilledColor = useFilledColorIcons,
                                        tint = if (selected) previewTint else VeilSilver,
                                        contentDescription = key,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VeilCardGlass,
                                border = BorderStroke(
                                    1.dp,
                                    if (iconPackDrawable != null) VeilIceCyan else VeilHairline,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showPackIconPicker = true }
                                    .testTag("folder_choose_pack_icon"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    if (selectedPackBitmap != null) {
                                        Image(
                                            bitmap = selectedPackBitmap!!,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Apps,
                                            contentDescription = null,
                                            tint = VeilIceCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (!iconPackDrawable.isNullOrBlank()) {
                                            stringResource(R.string.picker_folder_pack_icon_selected, iconPackDrawable!!)
                                        } else {
                                            stringResource(R.string.picker_folder_pack_icon)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (iconPackDrawable != null) VeilIceCyan else VeilSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = VeilMutedSilver,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            if (iconPackDrawable != null) {
                                IconButton(
                                    onClick = {
                                        iconPackPackage = null
                                        iconPackDrawable = null
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.picker_folder_pack_icon_clear),
                                        tint = VeilMutedSilver,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_widget") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_folder_top_widget_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = VeilMutedSilver,
                            )
                            val editorPages = topWidget?.resolvedPages().orEmpty()
                            if (topWidget != null) {
                                Text(
                                    text = stringResource(
                                        R.string.widget_stack_count,
                                        editorPages.size,
                                        WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VeilIceCyan,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        val editorPages = topWidget?.resolvedPages().orEmpty()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VeilCardGlass,
                            border = BorderStroke(1.dp, VeilHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (topWidget == null || editorPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                                        showWidgetPicker = true
                                    }
                                }
                                .testTag("folder_editor_top_widget"),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Widgets,
                                        contentDescription = null,
                                        tint = if (topWidget != null) VeilIceCyan else VeilMutedSilver,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = when {
                                            topWidget == null -> stringResource(R.string.settings_folder_widget_none)
                                            editorPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE -> stringResource(
                                                R.string.settings_folder_add_stack_widget,
                                                editorPages.size,
                                            )
                                            else -> stringResource(
                                                R.string.settings_folder_widget_stack_count,
                                                editorPages.size,
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (topWidget != null) VeilSilver else VeilMutedSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (topWidget != null) {
                                        IconButton(
                                            onClick = {
                                                val w = topWidget!!
                                                topWidget = w.copy(isStackable = !w.isStackable)
                                            },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Layers,
                                                contentDescription = stringResource(R.string.widget_stack_toggle),
                                                tint = if (topWidget?.isStackable == true || editorPages.size > 1) VeilIceCyan else VeilMutedSilver,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        if (editorPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                                            IconButton(
                                                onClick = { showWidgetPicker = true },
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = stringResource(R.string.widget_stack_add),
                                                    tint = VeilIceCyan,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { topWidget = null },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_remove_widget),
                                                tint = VeilMutedSilver,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (editorPages.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        items(editorPages, key = { it.id }) { page ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.White.copy(alpha = 0.06f),
                                                border = BorderStroke(0.75.dp, VeilHairlineStrong),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                ) {
                                                    Text(
                                                        text = page.label.ifBlank { page.builtInId ?: "Widget" },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VeilSilver,
                                                        maxLines = 1,
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            topWidget = topWidget?.withRemovedPage(page.id)
                                                        },
                                                        modifier = Modifier.size(20.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = stringResource(R.string.widget_stack_remove_page),
                                                            tint = VeilMutedSilver,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_apps_controls") {
                        Text(
                            text = stringResource(R.string.picker_folder_apps_label, selectedKeys.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilIceCyan,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FolderAppsFilterSwitch(
                            showUnassignedOnly = showUnassignedOnly,
                            onToggle = { showUnassignedOnly = it },
                            testTag = "edit_folder_filter_switch",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PickerSearchField(value = search, onValueChange = { search = it })
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (filtered.isEmpty()) {
                        item(key = "editor_empty_apps") {
                            val emptyText = when {
                                search.isNotBlank() -> stringResource(R.string.drawer_empty_results)
                                showUnassignedOnly -> stringResource(R.string.picker_folder_apps_empty_unassigned)
                                else -> stringResource(R.string.picker_folder_apps_empty_in_folder)
                            }
                            Text(
                                text = emptyText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeilMutedSilver,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp, horizontal = 12.dp),
                            )
                        }
                    } else {
                        items(filtered, key = { it.componentKey }) { app ->
                            val checked = app.componentKey in selectedKeys
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (checked) selectedKeys.remove(app.componentKey)
                                        else selectedKeys.add(app.componentKey)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                MonochromeAppIcon(
                                    app = app,
                                    size = 26.dp,
                                    packBitmap = appPackIcons[app.componentKey],
                                    monochrome = useMonochromeIcons,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        if (isNowChecked) {
                                            if (app.componentKey !in selectedKeys) selectedKeys.add(app.componentKey)
                                        } else {
                                            selectedKeys.remove(app.componentKey)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = VeilIceCyan,
                                        checkmarkColor = Color(0xFF06131A),
                                        uncheckedColor = VeilMutedSilver,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact "Quick-Drag Slots (Max 4)" section at the bottom of the Folder Editor
                val appsByComponentKey = remember(allApps) { allApps.associateBy { it.componentKey } }
                val contactsByLookupKey = remember(deviceContacts) { deviceContacts.associateBy { it.lookupKey } }
                val activeAccent = LocalVeilAccent.current
                val veilTheme = LocalVeilTheme.current

                VeilCard(
                    tier = VeilSurfaceTier.SUBTLE,
                    cornerRadiusDp = veilTheme.shape.mediumCornerDp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_quick_slots_section"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.folder_quick_slots_title),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = activeAccent,
                        )
                        Text(
                            text = "${quickSlots.size}/${FolderQuickSlot.MAX_SLOTS}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VeilMutedSilver,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (slotIdx in 0 until FolderQuickSlot.MAX_SLOTS) {
                            val slot = quickSlots.getOrNull(slotIdx)
                            val isSelectedSlot = slot != null && selectedQuickSlotIndex == slotIdx
                            val emptyCd = stringResource(R.string.folder_quick_slot_add_cd, slotIdx + 1)

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelectedSlot) {
                                    activeAccent.copy(alpha = 0.16f)
                                } else {
                                    VeilCardGlass
                                },
                                border = BorderStroke(
                                    width = if (isSelectedSlot) 1.25.dp else 0.75.dp,
                                    color = if (isSelectedSlot) activeAccent else VeilHairline,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (slot == null) {
                                            slotActionTargetIndex = null
                                            selectedQuickSlotIndex = null
                                            showQuickSlotTypeChooser = true
                                        } else {
                                            selectedQuickSlotIndex = if (isSelectedSlot) null else slotIdx
                                        }
                                    }
                                    .semantics {
                                        if (slot == null) contentDescription = emptyCd
                                    }
                                    .testTag("folder_quick_slot_$slotIdx"),
                            ) {
                                if (slot == null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = stringResource(R.string.folder_quick_slot_empty_label, slotIdx + 1),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeilMutedSilver,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    val resolvedApp = slot.appComponentKey?.let { appsByComponentKey[it] }
                                    val resolvedContact = slot.contactLookupKey?.let { contactsByLookupKey[it] }
                                    val slotLabel = when {
                                        slot.isApp -> resolvedApp?.label ?: slot.appLabel.orEmpty()
                                        slot.isContact -> resolvedContact?.displayName ?: slot.contactDisplayName.orEmpty()
                                        else -> ""
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                    ) {
                                        if (slot.isApp && resolvedApp != null) {
                                            MonochromeAppIcon(
                                                app = resolvedApp,
                                                size = 24.dp,
                                                packBitmap = appPackIcons[resolvedApp.componentKey],
                                                monochrome = useMonochromeIcons,
                                            )
                                        } else if (slot.isContact) {
                                            val displayName = resolvedContact?.displayName
                                                ?: slot.contactDisplayName.orEmpty()
                                            val initials = slot.contactInitials?.takeIf { it.isNotBlank() }
                                                ?: ContactsRepository.computeInitials(displayName)
                                            ContactAvatarCircle(
                                                name = displayName,
                                                initials = initials,
                                                photoBitmap = resolvedContact?.photoBitmap,
                                                size = 24.dp,
                                                ringColor = activeAccent.copy(alpha = 0.72f),
                                                fallbackContainerColor = activeAccent.copy(alpha = 0.22f),
                                                fallbackTextColor = VeilSilver,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.Apps,
                                                contentDescription = null,
                                                tint = VeilSilver,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = slotLabel.ifBlank { stringResource(R.string.folder_quick_slot_empty_label, slotIdx + 1) },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeilSilver,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val activeIndex = selectedQuickSlotIndex?.takeIf { it in quickSlots.indices }
                    AnimatedVisibility(
                        visible = activeIndex != null,
                        enter = fadeIn(veilTheme.motion.snappy.toAnimationSpec()) +
                            expandVertically(veilTheme.motion.snappy.toAnimationSpec()),
                        exit = fadeOut(veilTheme.motion.snappy.toAnimationSpec()) +
                            shrinkVertically(veilTheme.motion.snappy.toAnimationSpec()),
                    ) {
                        val idx = activeIndex ?: return@AnimatedVisibility
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("folder_quick_slot_actions"),
                        ) {
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    if (idx > 0) {
                                        val moved = quickSlots.removeAt(idx)
                                        quickSlots.add(idx - 1, moved)
                                        selectedQuickSlotIndex = idx - 1
                                    }
                                },
                                modifier = Modifier.testTag("folder_quick_slot_move_left"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = stringResource(R.string.folder_quick_slot_move_left_cd),
                                    tint = if (idx > 0) VeilSilver else VeilMutedSilver.copy(alpha = 0.4f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                enabled = idx < quickSlots.lastIndex,
                                onClick = {
                                    if (idx < quickSlots.lastIndex) {
                                        val moved = quickSlots.removeAt(idx)
                                        quickSlots.add(idx + 1, moved)
                                        selectedQuickSlotIndex = idx + 1
                                    }
                                },
                                modifier = Modifier.testTag("folder_quick_slot_move_right"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = stringResource(R.string.folder_quick_slot_move_right_cd),
                                    tint = if (idx < quickSlots.lastIndex) VeilSilver else VeilMutedSilver.copy(alpha = 0.4f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    slotActionTargetIndex = idx
                                    showQuickSlotTypeChooser = true
                                },
                                modifier = Modifier.testTag("folder_quick_slot_replace"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = stringResource(R.string.folder_quick_slot_replace_cd),
                                    tint = activeAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (idx in quickSlots.indices) {
                                        quickSlots.removeAt(idx)
                                        selectedQuickSlotIndex = null
                                    }
                                },
                                modifier = Modifier.testTag("folder_quick_slot_remove"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.folder_quick_slot_remove_cd),
                                    tint = VeilMutedSilver,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    VeilPillButton(
                        enabled = name.isNotBlank(),
                        onClick = {
                            onSave(
                                AppFolder(
                                    id = existing?.id ?: "",
                                    name = name.trim(),
                                    iconKey = iconKey,
                                    iconColorArgb = null,
                                    followGlobalColor = true,
                                    iconPackPackage = iconPackPackage,
                                    iconPackDrawable = iconPackDrawable,
                                    topWidget = topWidget,
                                    appKeys = selectedKeys.toList(),
                                    quickSlots = quickSlots.toList().normalizeQuickSlots(),
                                    offsetXdp = existing?.offsetXdp,
                                    offsetYdp = existing?.offsetYdp,
                                    showOnDesktop = existing?.showOnDesktop ?: true,
                                    showInRadialFan = existing?.showInRadialFan ?: true,
                                ),
                            )
                        },
                        selected = true,
                        tier = VeilSurfaceTier.ELEVATED,
                        isAdaptiveNightActive = adaptiveContrast.isDimOrBedtime,
                        modifier = Modifier.testTag("folder_editor_save_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.picker_save),
                            color = LocalVeilAccent.current,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
    }

    fun assignQuickSlot(newSlot: FolderQuickSlot) {
        val duplicateIdx = quickSlots.indexOfFirst { it.id == newSlot.id }
        val replaceIdx = slotActionTargetIndex?.takeIf { it in quickSlots.indices }
        if (replaceIdx != null) {
            if (duplicateIdx >= 0 && duplicateIdx != replaceIdx) {
                quickSlots.removeAt(duplicateIdx)
                val adjustedIdx = if (duplicateIdx < replaceIdx) replaceIdx - 1 else replaceIdx
                quickSlots[adjustedIdx.coerceIn(0, quickSlots.lastIndex)] = newSlot
            } else {
                quickSlots[replaceIdx] = newSlot
            }
            selectedQuickSlotIndex = null
        } else if (duplicateIdx >= 0) {
            quickSlots[duplicateIdx] = newSlot
        } else if (quickSlots.size < FolderQuickSlot.MAX_SLOTS) {
            quickSlots.add(newSlot)
        }
        slotActionTargetIndex = null
    }

    if (showQuickSlotTypeChooser) {
        val activeAccent = LocalVeilAccent.current
        VeilDialog(
            onDismissRequest = {
                showQuickSlotTypeChooser = false
                slotActionTargetIndex = null
            },
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .testTag("folder_quick_slot_type_chooser"),
        ) {
            Text(
                text = stringResource(R.string.folder_quick_slot_choose_title),
                style = MaterialTheme.typography.headlineSmall,
                color = VeilSilver,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeilCardGlass,
                border = BorderStroke(1.dp, VeilHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        showQuickSlotTypeChooser = false
                        showQuickSlotAppPicker = true
                    }
                    .testTag("quick_slot_pick_app"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_app),
                            style = MaterialTheme.typography.titleSmall,
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_app_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeilCardGlass,
                border = BorderStroke(1.dp, VeilHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        showQuickSlotTypeChooser = false
                        showQuickSlotContactPicker = true
                    }
                    .testTag("quick_slot_pick_contact"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_contact),
                            style = MaterialTheme.typography.titleSmall,
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_contact_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = {
                        showQuickSlotTypeChooser = false
                        slotActionTargetIndex = null
                    },
                ) {
                    Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
                }
            }
        }
    }

    if (showQuickSlotAppPicker) {
        val folderKeySet = selectedKeys.toSet()
        QuickSlotAppPickerDialog(
            allApps = allApps,
            folderAppKeys = folderKeySet,
            appPackIcons = appPackIcons,
            useMonochromeIcons = useMonochromeIcons,
            onDismiss = {
                showQuickSlotAppPicker = false
                slotActionTargetIndex = null
            },
            onSelectApp = { app ->
                assignQuickSlot(FolderQuickSlot.forApp(app))
                showQuickSlotAppPicker = false
            },
        )
    }

    if (showQuickSlotContactPicker) {
        SingleContactPickerDialog(
            title = stringResource(R.string.folder_quick_slot_contact_picker_title),
            contacts = deviceContacts,
            hasContactsPermission = hasContactsPermission,
            onRequestContactsPermission = onRequestContactsPermission,
            onDismiss = {
                showQuickSlotContactPicker = false
                slotActionTargetIndex = null
            },
            onSelect = { contact ->
                val initials = ContactsRepository.computeInitials(contact.displayName)
                assignQuickSlot(FolderQuickSlot.forContact(contact, initials))
                showQuickSlotContactPicker = false
            },
        )
    }

    if (showWidgetPicker) {
        val providers = remember { systemWidgetProviders() }
        val isStackFull = (topWidget?.resolvedPages()?.size ?: 0) >= WidgetSlotConfig.MAX_FOLDER_STACK_SIZE
        WidgetPickerDialog(
            systemProviders = providers,
            allowClear = topWidget != null,
            onSelectBuiltIn = { builtInId, label ->
                showWidgetPicker = false
                if (hasWidgetConflictOnHome(builtInId, null) || isStackFull) {
                    pendingDraftReplace = PendingFolderWidgetReplace(
                        folderId = existing?.id.orEmpty(),
                        builtInId = builtInId,
                        builtInLabel = label,
                    )
                } else {
                    val newSlot = WidgetSlotConfig(
                        id = "fw_${UUID.randomUUID()}",
                        type = WidgetSlotConfig.TYPE_BUILTIN,
                        builtInId = builtInId,
                        label = label,
                    )
                    topWidget = topWidget?.withAddedPage(
                        newSlot.toRootPage(),
                        WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                    ) ?: newSlot
                }
            },
            onSelectSystemProvider = { provider ->
                showWidgetPicker = false
                if (hasWidgetConflictOnHome(null, provider.provider) || isStackFull) {
                    pendingDraftReplace = PendingFolderWidgetReplace(
                        folderId = existing?.id.orEmpty(),
                        provider = provider,
                    )
                } else {
                    onBindSystemWidget(provider) { slot ->
                        topWidget = topWidget?.withAddedPage(
                            slot.toRootPage(),
                            WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                        ) ?: slot
                    }
                }
            },
            onClear = {
                topWidget = null
                showWidgetPicker = false
            },
            onDismiss = { showWidgetPicker = false },
        )
    }

    val draftReplace = pendingDraftReplace
    if (draftReplace != null) {
        ReplaceFolderWidgetDialog(
            onConfirmReplace = {
                pendingDraftReplace = null
                if (draftReplace.builtInId != null) {
                    onClearHomeWidgetConflicts(draftReplace.builtInId, null)
                    topWidget = WidgetSlotConfig(
                        id = "fw_${UUID.randomUUID()}",
                        type = WidgetSlotConfig.TYPE_BUILTIN,
                        builtInId = draftReplace.builtInId,
                        label = draftReplace.builtInLabel.orEmpty(),
                    )
                } else if (draftReplace.provider != null) {
                    onClearHomeWidgetConflicts(null, draftReplace.provider.provider)
                    onBindSystemWidget(draftReplace.provider) { slot ->
                        topWidget = slot
                    }
                }
            },
            onDismiss = { pendingDraftReplace = null },
        )
    }

    if (showPackIconPicker) {
        IconPackDrawablePickerDialog(
            title = stringResource(R.string.picker_folder_pack_icon),
            installedPacks = installedIconPacks,
            initialPackPackage = iconPackPackage ?: defaultIconPackPackage,
            hasOverride = false,
            loadPackDrawableNames = loadPackDrawableNames,
            loadPackDrawableBitmap = loadPackDrawableBitmap,
            onSelect = { packPkg, drawableName ->
                iconPackPackage = packPkg
                iconPackDrawable = drawableName
                showPackIconPicker = false
            },
            onResetToDefault = null,
            onDismiss = { showPackIconPicker = false },
        )
    }
}

@Composable
private fun QuickSlotAppPickerDialog(
    allApps: List<AppItem>,
    folderAppKeys: Set<String>,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    onDismiss: () -> Unit,
    onSelectApp: (AppItem) -> Unit,
) {
    val activeAccent = LocalVeilAccent.current
    var query by remember { mutableStateOf("") }
    val sortedGroups = remember(allApps, folderAppKeys, query) {
        val trimmed = query.trim()
        val matches = if (trimmed.isBlank()) {
            allApps
        } else {
            allApps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
        val inFolder = matches
            .filter { it.componentKey in folderAppKeys }
            .sortedBy { it.label.lowercase() }
        val others = matches
            .filter { it.componentKey !in folderAppKeys }
            .sortedBy { it.label.lowercase() }
        inFolder to others
    }
    val (inFolderApps, otherApps) = sortedGroups

    VeilDialog(
        onDismissRequest = onDismiss,
        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .heightIn(max = 600.dp)
            .testTag("folder_quick_slot_app_picker_dialog"),
    ) {
        Text(
            text = stringResource(R.string.folder_quick_slot_app_picker_title),
            style = MaterialTheme.typography.headlineSmall,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.drawer_search_placeholder),
                    color = VeilMutedSilver,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = activeAccent,
                unfocusedBorderColor = VeilHairline,
                focusedTextColor = VeilSilver,
                unfocusedTextColor = VeilSilver,
                cursorColor = activeAccent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("folder_quick_slot_app_search"),
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(max = 400.dp),
        ) {
            if (inFolderApps.isNotEmpty()) {
                item(key = "header_in_folder") {
                    Text(
                        text = stringResource(R.string.folder_quick_slot_in_folder_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    )
                }
                items(items = inFolderApps, key = { "folder_${it.componentKey}" }) { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectApp(app) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("quick_slot_app_row_${app.packageName}"),
                    ) {
                        MonochromeAppIcon(
                            app = app,
                            size = 34.dp,
                            tint = activeAccent,
                            showGlassBackdrop = true,
                            packBitmap = appPackIcons[app.componentKey],
                            monochrome = useMonochromeIcons,
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (otherApps.isNotEmpty()) {
                item(key = "header_all_apps") {
                    Text(
                        text = stringResource(R.string.folder_quick_slot_all_apps_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = VeilMutedSilver,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }
                items(items = otherApps, key = { "all_${it.componentKey}" }) { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectApp(app) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("quick_slot_app_row_${app.packageName}"),
                    ) {
                        MonochromeAppIcon(
                            app = app,
                            size = 34.dp,
                            tint = activeAccent,
                            showGlassBackdrop = true,
                            packBitmap = appPackIcons[app.componentKey],
                            monochrome = useMonochromeIcons,
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (inFolderApps.isEmpty() && otherApps.isEmpty()) {
                item(key = "empty_apps") {
                    Text(
                        text = stringResource(R.string.drawer_no_matches),
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilMutedSilver,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
            }
        }
    }
}

@Composable
private fun IconStylePickerDialog(
    useMonochromeIcons: Boolean,
    useFilledColorIcons: Boolean = false,
    selectedPackPackage: String?,
    installedPacks: List<IconPackInfo>,
    onSelect: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit,
    onSelectFilledColor: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    VeilDialog(
        onDismissRequest = onDismiss,
        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 580.dp)
            .testTag("icon_style_picker_dialog"),
    ) {
                Text(
                    text = stringResource(R.string.picker_icon_style_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(14.dp))

                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_monochrome),
                    selected = selectedPackPackage == null && useMonochromeIcons && !useFilledColorIcons,
                    onClick = { onSelect(true, null) },
                    modifier = Modifier.testTag("setting_icon_style_monochrome"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_filled_color),
                    selected = selectedPackPackage == null && useFilledColorIcons,
                    onClick = onSelectFilledColor,
                    modifier = Modifier.testTag("setting_icon_style_filled_color"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_original),
                    selected = selectedPackPackage == null && !useMonochromeIcons && !useFilledColorIcons,
                    onClick = { onSelect(false, null) },
                    modifier = Modifier.testTag("setting_icon_style_original"),
                )

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))
                Text(
                    text = stringResource(R.string.picker_icon_pack_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = VeilIceCyan,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (installedPacks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_icon_pack_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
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
                        Text(stringResource(R.string.picker_done), color = VeilIceCyan)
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) VeilIceCyan.copy(alpha = 0.14f) else VeilCardGlass)
            .border(
                width = 1.dp,
                color = if (selected) VeilIceCyan else VeilHairline,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Palette,
            contentDescription = null,
            tint = if (selected) VeilIceCyan else VeilMutedSilver,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) VeilIceCyan else VeilSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = VeilIceCyan,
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
        isAdaptiveNightActive = LocalAdaptiveContrast.current.isDimOrBedtime,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("icon_pack_drawable_picker_dialog"),
    ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (installedPacks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_icon_pack_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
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
                                        labelColor = VeilMutedSilver,
                                        selectedContainerColor = VeilIceCyan.copy(alpha = 0.20f),
                                        selectedLabelColor = VeilIceCyan,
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
                                tint = VeilMutedSilver,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VeilIceCyan,
                            unfocusedBorderColor = VeilHairlineStrong,
                            focusedTextColor = VeilSilver,
                            unfocusedTextColor = VeilSilver,
                            focusedPlaceholderColor = VeilMutedSilver,
                            unfocusedPlaceholderColor = VeilMutedSilver,
                            cursorColor = VeilIceCyan,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (filtered.isEmpty()) {
                        Text(
                            text = stringResource(R.string.picker_pack_icon_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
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
                                        .background(VeilCardGlass)
                                        .border(0.75.dp, VeilHairline, RoundedCornerShape(12.dp))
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

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (hasOverride && onResetToDefault != null) {
                        TextButton(
                            onClick = onResetToDefault,
                            modifier = Modifier.testTag("pack_icon_reset_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_app_pack_icon_reset),
                                color = VeilIceCyan,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilSilver)
                    }
                }
    }
}

@Composable
private fun PickerSearchField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(stringResource(R.string.drawer_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = VeilMutedSilver,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VeilIceCyan,
            unfocusedBorderColor = VeilHairlineStrong,
            focusedTextColor = VeilSilver,
            unfocusedTextColor = VeilSilver,
            focusedPlaceholderColor = VeilMutedSilver,
            unfocusedPlaceholderColor = VeilMutedSilver,
            cursorColor = VeilIceCyan,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
