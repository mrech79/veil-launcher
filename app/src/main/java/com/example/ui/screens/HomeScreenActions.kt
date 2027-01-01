package com.example.ui.screens

import androidx.compose.runtime.Immutable
import com.example.data.model.ObsidianCalendarViewMode
import com.example.data.model.ObsidianModuleType
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.ContactBubbleThread
import com.example.model.FolderQuickSlot
import com.example.model.RadialFanNotificationItem
import com.example.model.SpotifySleepPlaylist
import com.example.model.StackedWidgetPage
import com.example.model.WidgetSettingsTarget
import com.example.model.WidgetSlotConfig
import com.example.ui.components.QuickReplySpeechInsertion

@Immutable
data class HomeScreenSignals(
    val homeResumeSignal: Int = 0,
    val homePageResetSignal: Int = 0,
    val isSystemEdgeOverlayActive: Boolean = false,
    val pendingContactBubbleSpeechInsertion: QuickReplySpeechInsertion? = null,
)

@Immutable
data class HomeNavigationActions(
    val onLaunchApp: (AppItem) -> Unit = {},
    val onToggleFolder: (String) -> Unit = {},
    val onCollapseAllFolders: () -> Unit = {},
    val onOpenDrawer: () -> Unit = {},
    val onOpenQuickSearch: () -> Unit = {},
    val onSwipeDown: () -> Unit = {},
    val onDoubleTapEmptySpace: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenButtonSettings: () -> Unit = {},
    val onOpenClockSettings: (String?) -> Unit = {},
    val onOpenWidgetSettings: (WidgetSettingsTarget) -> Unit = {},
    val onOpenAddWidgetAtPosition: (Float, Float, String) -> Unit = { _, _, _ -> },
    val onOpenAddAppAtPosition: (Float, Float) -> Unit = { _, _ -> },
    val onOpenAddFolderAtPosition: (Float, Float) -> Unit = { _, _ -> },
    val onOpenWallpaperAndStyle: () -> Unit = {},
)

@Immutable
data class HomeOrbActions(
    val onTapDualButton: () -> Unit = {},
    val onDoubleTapDualButton: () -> Unit = {},
    val onSwipeUpButton: () -> Unit = {},
    val onSwipeLeftButton: () -> Unit = {},
    val onSwipeDownButton: () -> Unit = {},
    val onSwipeRightButton: () -> Unit = {},
    val onSetActionButtonPosition: (Float, Float) -> Unit = { _, _ -> },
    val onSetMiniSearchOrbPosition: (Float, Float) -> Unit = { _, _ -> },
    val onSetBedtimeSpotifyOrbPosition: (Float, Float) -> Unit = { _, _ -> },
)

@Immutable
data class HomeMediaWeatherActions(
    val onRequestWeatherPermission: () -> Unit = {},
    val onOpenWeatherApp: () -> Unit = {},
    val onOpenMusicApp: () -> Unit = {},
    val onMediaRewind15: () -> Unit = {},
    val onMediaPlayPause: () -> Unit = {},
    val onMediaFastForward15: () -> Unit = {},
    val onMediaSeekTo: (Long) -> Unit = {},
    val onDismissMusicPlayer: () -> Unit = {},
    val onStopAndCloseMusicPlayer: () -> Unit = {},
    val onSetMusicPlayerPosition: (Float, Float) -> Unit = { _, _ -> },
    val onOpenNotificationAccessSettings: () -> Unit = {},
    val onDismissNotificationAccessPrompt: () -> Unit = {},
)

@Immutable
data class HomeHeaderWidgetActions(
    val onEnterWidgetEditMode: (String) -> Unit = {},
    val onExitWidgetEditMode: () -> Unit = {},
    val onCommitBuiltInHeaderTransform: (
        topOffsetDp: Float,
        offsetXDp: Float,
        fontScale: Float,
        widthFraction: Float,
    ) -> Unit = { _, _, _, _ -> },
    val onSetBuiltInStackable: (Boolean) -> Unit = {},
    val onRequestAddBuiltInStackPage: () -> Unit = {},
    val onRemoveDisplayedBuiltInHeaderPage: (StackedWidgetPage?) -> Unit = {},
    val onUpdateHeaderWidgetLayout: (
        widgetId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit = { _, _, _, _, _ -> },
    val onMoveWidgetToPage: (
        widgetId: String,
        targetPageId: String,
        newX: Float,
        newY: Float,
        widthFraction: Float?,
        customHeightDp: Int?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    val onSetHeaderWidgetStackable: (widgetId: String, stackable: Boolean) -> Unit = { _, _ -> },
    val onRequestAddHeaderStackPage: (widgetId: String) -> Unit = {},
    val onRemoveHeaderStackPage: (widgetId: String, page: StackedWidgetPage) -> Unit = { _, _ -> },
    val onMergeHeaderWidgets: (targetWidgetId: String, sourceWidgetId: String) -> Unit = { _, _ -> },
    val onRemoveDisplayedHeaderWidget: (WidgetSlotConfig, StackedWidgetPage?) -> Unit = { _, _ -> },
    val onUpdateHeaderObsidianModules: ((widgetId: String, pageId: String?, List<ObsidianModuleType>) -> Unit)? = null,
    val onUpdateBuiltInHeaderStackObsidianModules: ((pageId: String, List<ObsidianModuleType>) -> Unit)? = null,
    val onUpdateHeaderObsidianCalendarViewMode: ((widgetId: String, pageId: String?, ObsidianCalendarViewMode) -> Unit)? = null,
    val onUpdateBuiltInHeaderStackObsidianCalendarViewMode: ((pageId: String, ObsidianCalendarViewMode) -> Unit)? = null,
)

@Immutable
data class HomeFolderWidgetActions(
    val onUpdateFolderWidgetLayout: (
        folderId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit = { _, _, _, _, _ -> },
    val onSetFolderWidgetStackable: (folderId: String, stackable: Boolean) -> Unit = { _, _ -> },
    val onRequestAddFolderStackPage: (folderId: String) -> Unit = {},
    val onRemoveFolderStackPage: (folderId: String, page: StackedWidgetPage) -> Unit = { _, _ -> },
    val onClearFolderWidget: (folderId: String) -> Unit = {},
    val onUpdateFolderObsidianModules: ((folderId: String, pageId: String?, List<ObsidianModuleType>) -> Unit)? = null,
    val onUpdateFolderObsidianCalendarViewMode: ((folderId: String, pageId: String?, ObsidianCalendarViewMode) -> Unit)? = null,
)

@Immutable
data class HomeAlertActions(
    val onDismissAlert: (String) -> Unit = {},
    val onClearFolderAlerts: (folderId: String) -> Unit = {},
    val onClearRadialFanNotifications: () -> Unit = {},
    val onClearRadialFanAlertItems: (List<RadialFanNotificationItem>) -> Unit = {},
    val onOpenRadialFanNotification: (RadialFanNotificationItem) -> Unit = {},
    val onCloseOrbNotificationBox: () -> Unit = {},
    val onOpenOrbNotification: (RadialFanNotificationItem, List<RadialFanNotificationItem>) -> Unit = { _, _ -> },
    val onDismissOrbNotificationItems: (List<RadialFanNotificationItem>) -> Unit = {},
    val onDismissAllOrbNotifications: () -> Unit = {},
    val onOpenPinnedContactQuickReply: (FolderQuickSlot) -> Unit = {},
)

@Immutable
data class HomeItemAndFolderActions(
    val onSetFavoriteAppPosition: (String, Float, Float) -> Unit = { _, _, _ -> },
    val onRemoveFavoriteApp: (AppItem) -> Unit = {},
    val onRenameApp: (AppItem) -> Unit = {},
    val onChangeAppIcon: (AppItem) -> Unit = {},
    val onSetFolderPosition: (String, Float, Float) -> Unit = { _, _, _ -> },
    val onStartReorderFolderApps: (folderId: String) -> Unit = {},
    val onStopReorderFolderApps: () -> Unit = {},
    val onCommitFolderOrder: (folderId: String, orderedAppKeys: List<String>) -> Unit = { _, _ -> },
    val onOpenAppInfo: (AppItem) -> Unit = {},
    val onUninstallApp: (AppItem) -> Unit = {},
    val onRequestEditFolder: (AppFolder) -> Unit = {},
    val onRequestEditFolderApps: (AppFolder) -> Unit = {},
    val onRequestAddFolderWidget: (AppFolder) -> Unit = {},
    val onRequestReplaceFolderWidget: (AppFolder) -> Unit = {},
    val onRemoveAppFromFolder: (folderId: String, AppItem) -> Unit = { _, _ -> },
    val onDeleteFolder: (folderId: String) -> Unit = {},
    val onAbsorbFolderToRadialFan: (folderId: String) -> Unit = {},
    val onMoveFolderToDesktop: (folderId: String) -> Unit = {},
)

@Immutable
data class HomePageAndEdgeActions(
    val onActivePageChanged: (pageId: String, isDefault: Boolean) -> Unit = { _, _ -> },
    val onAddPage: () -> Unit = {},
    val onRemovePage: (String) -> Unit = {},
    val onSetDefaultPage: (String) -> Unit = {},
    val onOpenEdgePanel: () -> Unit = {},
    val onCloseEdgePanel: () -> Unit = {},
    val onRequestManageEdgePanelApps: () -> Unit = {},
    val onRemoveEdgePanelApp: (String) -> Unit = {},
    val onReorderEdgePanelApps: (List<String>) -> Unit = {},
    val onClearEdgePanelApps: () -> Unit = {},
)

@Immutable
data class HomeContactBubbleActions(
    val onTapContactBubble: (ContactBubbleThread) -> Unit = {},
    val onCollapseContactBubble: () -> Unit = {},
    val onSwipeLeftContactBubble: (ContactBubbleThread) -> Unit = {},
    val onSwipeRightContactBubble: (ContactBubbleThread) -> Unit = {},
    val onPersistContactBubbleAnchor: (Float, Float) -> Unit = { _, _ -> },
    val onLaunchContactBubbleAttachment: (ContactBubbleThread) -> Unit = {},
    val onClearContactBubbleAttachment: (String) -> Unit = {},
    val onLaunchContactBubbleVoice: (ContactBubbleThread) -> Unit = {},
    val onConsumeContactBubbleSpeechInsertion: (Long) -> Unit = {},
    val onSendContactBubbleReply: (ContactBubbleThread, String) -> Unit = { _, _ -> },
    val onOpenContactBubbleConversation: (ContactBubbleThread) -> Unit = {},
)

@Immutable
data class HomeHealthAndSpotifyActions(
    val onPersistHealthEdgePillPosition: (side: String, offsetYFraction: Float) -> Unit = { _, _ -> },
    val onRefreshHealthMetrics: (Boolean) -> Unit = {},
    val onRefreshHealthMetricsIfStale: () -> Unit = {},
    val onConnectHealthConnect: () -> Unit = {},
    val onQuickTapBedtimeSpotify: () -> Unit = {},
    val onPlayBedtimeSpotifyPlaylist: (SpotifySleepPlaylist) -> Unit = {},
    val onOpenBedtimeSpotifySettings: () -> Unit = {},
    val onDismissBedtimeSpotifyForSession: () -> Unit = {},
)

@Immutable
data class HomeScreenActions(
    val navigation: HomeNavigationActions = HomeNavigationActions(),
    val orb: HomeOrbActions = HomeOrbActions(),
    val mediaWeather: HomeMediaWeatherActions = HomeMediaWeatherActions(),
    val headerWidgets: HomeHeaderWidgetActions = HomeHeaderWidgetActions(),
    val folderWidgets: HomeFolderWidgetActions = HomeFolderWidgetActions(),
    val alerts: HomeAlertActions = HomeAlertActions(),
    val items: HomeItemAndFolderActions = HomeItemAndFolderActions(),
    val pagesAndEdge: HomePageAndEdgeActions = HomePageAndEdgeActions(),
    val bubbles: HomeContactBubbleActions = HomeContactBubbleActions(),
    val healthAndSpotify: HomeHealthAndSpotifyActions = HomeHealthAndSpotifyActions(),
)
