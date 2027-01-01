package com.example.ui.screens

import androidx.compose.runtime.Immutable
import com.example.model.AppFolder
import com.example.model.BackTapCalibrationProfile

@Immutable
data class SettingsAppearanceActions(
    val onSetShowFolderLabels: (Boolean) -> Unit = {},
    val onSetHideDesktopFolders: (Boolean) -> Unit = {},
    val onSetFolderPopupShowLabels: (Boolean) -> Unit = {},
    val onSetDrawerShowAppNames: (Boolean) -> Unit = {},
    val onSetMenuIconScale: (Float) -> Unit = {},
    val onSetIconStyle: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit = { _, _ -> },
    val onSelectFilledColorIconStyle: () -> Unit = {},
    val onSelectVeilGlassIconStyle: () -> Unit = {},
    val onSetGlobalFolderColorArgb: (Long?) -> Unit = {},
    val onOpenWallpaperStylesAndThemes: () -> Unit = {},
)

@Immutable
data class SettingsSpotifyAlarmActions(
    val onSetBedtimeSpotifyEnabled: (Boolean) -> Unit = {},
    val onSetBedtimeSpotifyManualOverrideEnabled: (Boolean) -> Unit = {},
    val onSetBedtimeSpotifyPlaylistSlot: (
        slotIndex: Int,
        name: String,
        urlOrUri: String,
        setAsDefault: Boolean,
    ) -> Unit = { _, _, _, _ -> },
    val onClearBedtimeSpotifyPlaylistSlot: (Int) -> Unit = {},
    val onSwapBedtimeSpotifyPlaylistSlots: (Int, Int) -> Unit = { _, _ -> },
    val onMoveBedtimeSpotifyOrbOnHome: () -> Unit = {},
    val onResetBedtimeSpotifyOrbPosition: () -> Unit = {},
    val onAuthorizeSpotify: () -> Unit = {},
    val onToggleWakeUpAlarm: (Boolean) -> Unit = {},
)

@Immutable
data class SettingsNotificationActions(
    val onSetNotificationsEnabled: (Boolean) -> Unit = {},
    val onSetAppBubbleNotificationBoxEnabled: (Boolean) -> Unit = {},
    val onSetNotificationPreviewPrivacy: (String) -> Unit = {},
    val onToggleQuickReplyBubbles: (Boolean) -> Unit = {},
    val onRequestContactsPermission: () -> Unit = {},
    val onSetQuickReplyAllowedFilter: (String) -> Unit = {},
    val onSetQuickReplySelectedContactKeys: (List<String>) -> Unit = {},
    val onRefreshContacts: () -> Unit = {},
    val onOpenNotificationAccessSettings: () -> Unit = {},
)

@Immutable
data class SettingsSystemSearchActions(
    val onSetShowSystemBars: (Boolean) -> Unit = {},
    val onSetAutoOpenDrawerKeyboard: (Boolean) -> Unit = {},
    val onSetGooglePlacesApiKey: (String) -> Unit = {},
    val onSetPlacesUseLocationBias: (Boolean) -> Unit = {},
    val onRequestPlacesLocationPermission: () -> Unit = {},
)

@Immutable
data class SettingsButtonFolderActions(
    val onSetPrimaryButtonApp: (String?) -> Unit = {},
    val onSetDoubleTapButtonApp: (String?) -> Unit = {},
    val onSetSecondaryButtonApp: (String?) -> Unit = {},
    val onSetButtonSwipeLeftApp: (String?) -> Unit = {},
    val onSetButtonSwipeDownApp: (String?) -> Unit = {},
    val onSetButtonSwipeRightApp: (String?) -> Unit = {},
    val onCreateFanFolder: () -> Unit = {},
    val onEditFanFolder: (AppFolder) -> Unit = {},
    val onMoveFolderToDesktop: (String) -> Unit = {},
    val onReorderFanFolders: (List<String>) -> Unit = {},
    val onMoveActionButtonOnHome: () -> Unit = {},
    val onResetActionButtonPosition: () -> Unit = {},
    val onSetActionButtonHapticEnabled: (Boolean) -> Unit = {},
    val onSetOrbNotificationsOnSingleTap: (Boolean) -> Unit = {},
    val onSetMiniSearchOrbEnabled: (Boolean) -> Unit = {},
    val onSetRadialTierSlideDistanceDp: (Float) -> Unit = {},
)

@Immutable
data class SettingsEdgeAndGestureActions(
    val onSetEdgePanelEnabled: (Boolean) -> Unit = {},
    val onSetEdgePanelHandleWidthDp: (Float) -> Unit = {},
    val onSetEdgePanelHandleHeightFraction: (Float) -> Unit = {},
    val onSetEdgePanelHandleOffsetYFraction: (Float) -> Unit = {},
    val onSetEdgePanelApps: (List<String>) -> Unit = {},
    val onSetHomeDoubleTapAction: (String) -> Unit = {},
    val onSetBackTapEnabled: (Boolean) -> Unit = {},
    val onSetBackTapTolerance: (String) -> Unit = {},
    val onSetBackTapDoubleProfile: (BackTapCalibrationProfile?) -> Unit = {},
    val onSetBackTapTripleProfile: (BackTapCalibrationProfile?) -> Unit = {},
    val onSetBackTapDoubleAction: (String) -> Unit = {},
    val onSetBackTapDoubleAppPackage: (String?) -> Unit = {},
    val onSetBackTapTripleAction: (String) -> Unit = {},
    val onSetBackTapTripleAppPackage: (String?) -> Unit = {},
    val onSetBackTapHapticEnabled: (Boolean) -> Unit = {},
)

@Immutable
data class SettingsModesAndHealthActions(
    val onSetMediaZenEnabled: (Boolean) -> Unit = {},
    val onSetMediaZenTriggerOnBluetooth: (Boolean) -> Unit = {},
    val onToggleMediaZenPackage: (String) -> Unit = {},
    val onToggleMediaZenExcludedBluetoothDevice: (String, String) -> Unit = { _, _ -> },
    val onEnsureMediaZenRuleRegistered: () -> Unit = {},
    val onSetGameModeEnabled: (Boolean) -> Unit = {},
    val onSetGameModeExtraPackages: (Set<String>) -> Unit = {},
    val onEnsureGameModeRuleRegistered: () -> Unit = {},
    val onSetHealthEdgePillEnabled: (Boolean) -> Unit = {},
    val onToggleHealthMetric: (String) -> Unit = {},
    val onSetHealthStepGoal: (Int) -> Unit = {},
    val onSetHealthCalorieGoal: (Int) -> Unit = {},
)

@Immutable
data class SettingsPagesAndBackupActions(
    val onAddHomePage: () -> Unit = {},
    val onRemoveHomePage: (String) -> Unit = {},
    val onSetDefaultHomePage: (String) -> Unit = {},
    val onExportBackup: () -> Unit = {},
    val onImportBackup: () -> Unit = {},
)

@Immutable
data class SettingsSheetActions(
    val onDismiss: () -> Unit = {},
    val onExitAnimationComplete: () -> Unit = {},
    val appearance: SettingsAppearanceActions = SettingsAppearanceActions(),
    val spotifyAlarm: SettingsSpotifyAlarmActions = SettingsSpotifyAlarmActions(),
    val notifications: SettingsNotificationActions = SettingsNotificationActions(),
    val systemSearch: SettingsSystemSearchActions = SettingsSystemSearchActions(),
    val buttonFolder: SettingsButtonFolderActions = SettingsButtonFolderActions(),
    val edgeGesture: SettingsEdgeAndGestureActions = SettingsEdgeAndGestureActions(),
    val modesHealth: SettingsModesAndHealthActions = SettingsModesAndHealthActions(),
    val pagesBackup: SettingsPagesAndBackupActions = SettingsPagesAndBackupActions(),
)
