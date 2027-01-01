package com.example.ui.screens

import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.data.model.ObsidianModuleType
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.BedtimeSpotifyDefaults
import com.example.model.BedtimeSpotifySwipeSlot
import com.example.model.BuiltInWidgetId
import com.example.model.ClockStyleId
import com.example.model.ContactBubbleThread
import com.example.model.FolderNotificationItem
import com.example.model.HomeDoubleTapAction
import com.example.model.HomeFolderUi
import com.example.model.HomePageDefaults
import com.example.model.LauncherUiState
import com.example.model.NotificationPreviewPrivacy
import com.example.model.RadialFanNotificationItem
import com.example.model.SpotifySleepPlaylist
import com.example.model.StackedWidgetPage
import com.example.model.UnifiedVeilColorScale
import com.example.model.WallpaperKind
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetSettingsTarget
import com.example.model.WidgetSlotConfig
import com.example.ui.components.ActionButtonHapticController
import com.example.ui.components.BUILTIN_HEADER_WIDGET_KEY
import com.example.ui.components.BuiltInHeaderCard
import com.example.ui.components.DualActionButton
import com.example.ui.components.DraggedOrbKind
import com.example.ui.components.MAIN_VEIL_ORB_DOME_SIZE_DP
import com.example.ui.components.MAIN_VEIL_ORB_SIZE_DP
import com.example.ui.components.MiniOrbIcon
import com.example.ui.components.ORB_CENTER_SNAP_RADIUS_DP
import com.example.ui.components.ORB_SAFE_EDGE_MARGIN_DP
import com.example.ui.components.OrbAlignmentGuidesOverlay
import com.example.ui.components.OrbRadialFanOverlay
import com.example.ui.components.OrbRadialSlotItem
import com.example.ui.components.SECONDARY_ORB_SIZE_DP
import com.example.ui.components.SECONDARY_ORB_WINDOW_DP
import com.example.ui.components.SpotifySmokeOrb
import com.example.ui.components.computeCenteredVisualOrbRect
import com.example.ui.components.computeOrbCenterSnap
import com.example.ui.components.computeOrbRadialFanLayout
import com.example.ui.components.hitTestOrbRadialFanSlot
import com.example.model.DynamicPreviewWeatherMode
import com.example.ui.components.DynamicWeatherOverlay
import com.example.ui.components.WeatherVisualProfile
import com.example.ui.components.resolveWeatherVisualProfile
import com.example.ui.components.EdgePanelOverlay
import com.example.ui.components.EdgePanelTriggerHandle
import com.example.ui.components.FloatingGlassActionMenuPopup
import com.example.model.FolderQuickSlot
import com.example.ui.components.FloatingMenuAction
import com.example.ui.components.FolderVectorGlyph
import com.example.ui.components.HealthEdgePillOverlay
import com.example.ui.components.ManagePagesDialog
import com.example.ui.components.MiniGlassSmokeOrb
import com.example.ui.components.MonochromeAppIcon
import com.example.service.GameModeManager
import com.example.service.VeilNotificationListener
import com.example.service.VeilWallpaperService
import com.example.ui.components.NotificationBoxSelection
import com.example.ui.components.OrbNotificationBoxOverlay
import com.example.ui.components.QuickReplyContactBubblesOverlay
import com.example.ui.components.QuickReplySpeechInsertion
import com.example.ui.components.RADIAL_ADAPTIVE_NOTIF_SLOT_ID
import com.example.ui.components.RADIAL_BUTTON_SETTINGS_ID
import com.example.ui.components.RadialArcSafeInsets
import com.example.ui.components.RadialArcTarget
import com.example.ui.components.RadialFanGestureState
import com.example.ui.components.RadialFanTier
import com.example.ui.components.RadialFolderMenuOverlay
import com.example.ui.components.SingleWidgetPageContent
import com.example.ui.components.SubArcSlot
import com.example.ui.components.VeilAdaptivePageIndicatorRow
import com.example.ui.components.WidgetCrossPageDragStart
import com.example.ui.components.WidgetSlotView
import com.example.ui.components.canCommitClearNotifications
import com.example.ui.components.computeRadialArcLayout
import com.example.ui.components.computeRadialSubArcLayout
import com.example.ui.components.monochromeTintColorFilter
import com.example.ui.components.resolveFolderSubArcModel
import com.example.ui.components.resolveRadialTarget
import com.example.ui.components.resolveSubSlotNotificationBoxModel
import com.example.ui.components.stepRadialFanGesture
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalScreenBoundsSize
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperLuminanceSampler
import com.example.wallpaper.TopLuminanceWeatherRules
import com.example.wallpaper.rememberActiveTopLuminance
import com.example.ui.theme.UnreadFolderOrange
import com.example.model.TwilightScheduleResolver
import com.example.wallpaper.AdaptiveNightDimming
import com.example.wallpaper.AdaptiveNightDimmingOverlay
import com.example.wallpaper.rememberAdaptiveNightDimmingStrength
import com.example.wallpaper.GlassPaneRainShader
import com.example.wallpaper.RainStormBehindGlassCanvas
import com.example.wallpaper.StormLightningRules
import com.example.wallpaper.WallpaperSpecCanvas
import com.example.wallpaper.glassPaneRainEffect
import com.example.wallpaper.rememberEffectiveWallpaperBrightness
import com.example.wallpaper.rememberGlassPaneWeatherClock
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilGenieAnimationSpecs
import com.example.ui.theme.VeilGenieSmokeFunnelLayer
import com.example.ui.theme.VeilOvercastBackdropTint
import com.example.ui.theme.VeilQuickSearchBlueSmokePalette
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.rememberContinuousSmokeTimeSeconds
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import com.example.ui.theme.resolveSafeBlurRadiusDp
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private sealed interface ActiveDragTarget {
    data object None : ActiveDragTarget
    data class Widget(val widgetKey: String) : ActiveDragTarget
}

private enum class WidgetDragEdgeDirection {
    LEFT,
    RIGHT,
}

private data class ActiveCrossPageWidgetDrag(
    val slot: WidgetSlotConfig,
    val widgetKey: String,
    val sourcePageId: String,
    val pointerId: PointerId,
    val grabOffsetInWidgetPx: Offset,
    val pointerRootPx: Offset,
    val widgetWidthPx: Float,
    val widgetHeightPx: Float,
    val widthFraction: Float,
    val heightDp: Int,
    val customHeightDp: Int?,
    val currentOffsetXDp: Float,
    val currentOffsetYDp: Float,
    val canvasMinYDp: Float,
    val canvasMaxWidthDp: Float,
    val canvasMaxHeightDp: Float,
    val canvasLeftInRootPx: Float,
    val canvasTopInRootPx: Float,
    val visiblePageIndex: Int,
    val snapshot: ImageBitmap?,
)

private val WIDGET_EDGE_DWELL_ZONE_DP = 42.dp
private const val WIDGET_EDGE_DWELL_DELAY_MS = 500L

internal fun computeShortestCircularPageTarget(
    currentVirtualPage: Int,
    targetRealPageIndex: Int,
    pageCount: Int,
): Int {
    if (pageCount <= 1) return 0
    val safeTarget = ((targetRealPageIndex % pageCount) + pageCount) % pageCount
    val currentReal = ((currentVirtualPage % pageCount) + pageCount) % pageCount
    var delta = safeTarget - currentReal
    val half = pageCount / 2
    if (delta > half) {
        delta -= pageCount
    } else if (delta < -half) {
        delta += pageCount
    }
    val candidate = currentVirtualPage.toLong() + delta.toLong()
    return candidate.coerceIn(0L, Int.MAX_VALUE.toLong() - 1L).toInt()
}

@Composable
fun HomeScreen(
    state: LauncherUiState,
    widgetHost: LauncherWidgetHost,
    onLaunchApp: (AppItem) -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAllFolders: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenQuickSearch: () -> Unit = {},
    onSwipeDown: () -> Unit,
    onDoubleTapEmptySpace: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenButtonSettings: () -> Unit = onOpenSettings,
    onOpenClockSettings: (String?) -> Unit,
    onOpenWidgetSettings: (WidgetSettingsTarget) -> Unit = { onOpenClockSettings(null) },
    onOpenAddWidgetAtPosition: (Float, Float, String) -> Unit,
    onOpenAddAppAtPosition: (Float, Float) -> Unit,
    onOpenAddFolderAtPosition: (Float, Float) -> Unit,
    onOpenWallpaperAndStyle: () -> Unit,
    onTapDualButton: () -> Unit,
    onDoubleTapDualButton: () -> Unit = {},
    onSwipeUpButton: () -> Unit,
    onSwipeLeftButton: () -> Unit,
    onSwipeDownButton: () -> Unit,
    onSwipeRightButton: () -> Unit,
    onSetActionButtonPosition: (Float, Float) -> Unit = { _, _ -> },
    onSetMiniSearchOrbPosition: (Float, Float) -> Unit = { _, _ -> },
    onSetBedtimeSpotifyOrbPosition: (Float, Float) -> Unit = { _, _ -> },
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onMediaRewind15: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaFastForward15: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onDismissMusicPlayer: () -> Unit = {},
    onStopAndCloseMusicPlayer: () -> Unit = {},
    onSetMusicPlayerPosition: (Float, Float) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit = {},
    onDismissNotificationAccessPrompt: () -> Unit = {},
    onEnterWidgetEditMode: (String) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onCommitBuiltInHeaderTransform: (
        topOffsetDp: Float,
        offsetXDp: Float,
        fontScale: Float,
        widthFraction: Float,
    ) -> Unit,
    onSetBuiltInStackable: (Boolean) -> Unit,
    onRequestAddBuiltInStackPage: () -> Unit,
    onRemoveDisplayedBuiltInHeaderPage: (StackedWidgetPage?) -> Unit,
    onUpdateHeaderWidgetLayout: (
        widgetId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit,
    onMoveWidgetToPage: (
        widgetId: String,
        targetPageId: String,
        newX: Float,
        newY: Float,
        widthFraction: Float?,
        customHeightDp: Int?,
    ) -> Unit = { widgetId, _, newX, newY, widthFraction, customHeightDp ->
        val fallbackSlot = state.preferences.headerWidgets.firstOrNull { it.id == widgetId }
        onUpdateHeaderWidgetLayout(
            widgetId,
            widthFraction ?: fallbackSlot?.widthFraction ?: 1f,
            customHeightDp ?: fallbackSlot?.customHeightDp,
            newX,
            newY,
        )
    },
    onSetHeaderWidgetStackable: (widgetId: String, stackable: Boolean) -> Unit,
    onRequestAddHeaderStackPage: (widgetId: String) -> Unit,
    onRemoveHeaderStackPage: (widgetId: String, page: StackedWidgetPage) -> Unit,
    onMergeHeaderWidgets: (targetWidgetId: String, sourceWidgetId: String) -> Unit,
    onRemoveDisplayedHeaderWidget: (WidgetSlotConfig, StackedWidgetPage?) -> Unit,
    onUpdateFolderWidgetLayout: (
        folderId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit,
    onSetFolderWidgetStackable: (folderId: String, stackable: Boolean) -> Unit,
    onRequestAddFolderStackPage: (folderId: String) -> Unit,
    onRemoveFolderStackPage: (folderId: String, page: StackedWidgetPage) -> Unit,
    onClearFolderWidget: (folderId: String) -> Unit,
    onUpdateHeaderObsidianModules: ((widgetId: String, pageId: String?, List<ObsidianModuleType>) -> Unit)? = null,
    onUpdateBuiltInHeaderStackObsidianModules: ((pageId: String, List<ObsidianModuleType>) -> Unit)? = null,
    onUpdateFolderObsidianModules: ((folderId: String, pageId: String?, List<ObsidianModuleType>) -> Unit)? = null,
    onDismissAlert: (String) -> Unit,
    onClearFolderAlerts: (folderId: String) -> Unit,
    onClearRadialFanNotifications: () -> Unit = {},
    onClearRadialFanAlertItems: (List<RadialFanNotificationItem>) -> Unit = {},
    onOpenRadialFanNotification: (RadialFanNotificationItem) -> Unit = {},
    onCloseOrbNotificationBox: () -> Unit = {},
    onOpenOrbNotification: (RadialFanNotificationItem, List<RadialFanNotificationItem>) -> Unit = { item, _ ->
        onOpenRadialFanNotification(item)
    },
    onDismissOrbNotificationItems: (List<RadialFanNotificationItem>) -> Unit = onClearRadialFanAlertItems,
    onDismissAllOrbNotifications: () -> Unit = onClearRadialFanNotifications,
    onOpenPinnedContactQuickReply: (FolderQuickSlot) -> Unit = {},
    onSetFavoriteAppPosition: (String, Float, Float) -> Unit,
    onRemoveFavoriteApp: (AppItem) -> Unit,
    onRenameApp: (AppItem) -> Unit,
    onChangeAppIcon: (AppItem) -> Unit,
    onSetFolderPosition: (String, Float, Float) -> Unit,
    onStartReorderFolderApps: (folderId: String) -> Unit,
    onStopReorderFolderApps: () -> Unit,
    onCommitFolderOrder: (folderId: String, orderedAppKeys: List<String>) -> Unit,
    onOpenAppInfo: (AppItem) -> Unit,
    onUninstallApp: (AppItem) -> Unit,
    onRequestEditFolder: (AppFolder) -> Unit,
    onRequestEditFolderApps: (AppFolder) -> Unit,
    onRequestAddFolderWidget: (AppFolder) -> Unit,
    onRequestReplaceFolderWidget: (AppFolder) -> Unit,
    onRemoveAppFromFolder: (folderId: String, AppItem) -> Unit,
    onDeleteFolder: (folderId: String) -> Unit,
    onAbsorbFolderToRadialFan: (folderId: String) -> Unit = {},
    onMoveFolderToDesktop: (folderId: String) -> Unit = {},
    homeResumeSignal: Int = 0,
    homePageResetSignal: Int = 0,
    onActivePageChanged: (pageId: String, isDefault: Boolean) -> Unit = { _, _ -> },
    onAddPage: () -> Unit = {},
    onRemovePage: (String) -> Unit = {},
    onSetDefaultPage: (String) -> Unit = {},
    isSystemEdgeOverlayActive: Boolean = false,
    onOpenEdgePanel: () -> Unit = {},
    onCloseEdgePanel: () -> Unit = {},
    onRequestManageEdgePanelApps: () -> Unit = {},
    onRemoveEdgePanelApp: (String) -> Unit = {},
    onReorderEdgePanelApps: (List<String>) -> Unit = {},
    onClearEdgePanelApps: () -> Unit = {},
    onTapContactBubble: (ContactBubbleThread) -> Unit = {},
    onCollapseContactBubble: () -> Unit = {},
    onSwipeLeftContactBubble: (ContactBubbleThread) -> Unit = {},
    onSwipeRightContactBubble: (ContactBubbleThread) -> Unit = {},
    onPersistContactBubbleAnchor: (Float, Float) -> Unit = { _, _ -> },
    onLaunchContactBubbleAttachment: (ContactBubbleThread) -> Unit = {},
    onClearContactBubbleAttachment: (String) -> Unit = {},
    onLaunchContactBubbleVoice: (ContactBubbleThread) -> Unit = {},
    pendingContactBubbleSpeechInsertion: QuickReplySpeechInsertion? = null,
    onConsumeContactBubbleSpeechInsertion: (Long) -> Unit = {},
    onSendContactBubbleReply: (ContactBubbleThread, String) -> Unit = { _, _ -> },
    onOpenContactBubbleConversation: (ContactBubbleThread) -> Unit = {},
    onPersistHealthEdgePillPosition: (side: String, offsetYFraction: Float) -> Unit = { _, _ -> },
    onRefreshHealthMetrics: (Boolean) -> Unit = {},
    onRefreshHealthMetricsIfStale: () -> Unit = {},
    onConnectHealthConnect: () -> Unit = {},
    onQuickTapBedtimeSpotify: () -> Unit = {},
    onPlayBedtimeSpotifyPlaylist: (SpotifySleepPlaylist) -> Unit = {},
    onOpenBedtimeSpotifySettings: () -> Unit = {},
    onDismissBedtimeSpotifyForSession: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val navInsets = WindowInsets.navigationBars
    val sysLeftPx = systemGestures.getLeft(density, layoutDirection).toFloat()
    val sysRightPx = systemGestures.getRight(density, layoutDirection).toFloat()
    val sysBottomPx = systemGestures.getBottom(density).toFloat()
    val navBottomPx = navInsets.getBottom(density).toFloat()
    val safeDrawingInsets = WindowInsets.safeDrawing
    val radialSafeInsets = RadialArcSafeInsets(
        leftPx = safeDrawingInsets.getLeft(density, layoutDirection).toFloat(),
        topPx = safeDrawingInsets.getTop(density).toFloat(),
        rightPx = safeDrawingInsets.getRight(density, layoutDirection).toFloat(),
        bottomPx = maxOf(
            navBottomPx,
            safeDrawingInsets.getBottom(density).toFloat(),
        ),
    )
    val safeTopDp = with(density) { safeDrawingInsets.getTop(this).toDp().value }
    val canvasMinYDp = -(safeTopDp - 4f).coerceAtLeast(0f)
    val sideExclusionPx = maxOf(sysLeftPx, sysRightPx, with(density) { 24.dp.toPx() })
    val bottomExclusionPx = maxOf(navBottomPx, sysBottomPx, with(density) { 56.dp.toPx() })
    // Full 100%-width bottom navigation gesture guard so system Home / Recents / Circle-to-Search
    // behave identically to Pixel Launcher without competing with Veil's swipe-up for All Apps.
    val bottomNavGuardPx = maxOf(navBottomPx, sysBottomPx, with(density) { 40.dp.toPx() })
    val swipeUpThresholdPx = with(density) { 34.dp.toPx() }
    val swipeDownThresholdPx = with(density) { 34.dp.toPx() }
    val quickFlickMinPx = with(density) { 18.dp.toPx() }

    var homeRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var homeScreenSizePx by remember { mutableStateOf(IntSize.Zero) }
    var canvasBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val wallpaperSampler = LocalWallpaperLuminanceSampler.current
    val homeSpecForSampler = state.preferences.homeWallpaperSpec
    LaunchedEffect(
        homeResumeSignal,
        wallpaperSampler,
        homeSpecForSampler.kind,
        homeSpecForSampler.mediaPath,
        homeSpecForSampler.updatedAtMs,
    ) {
        wallpaperSampler?.refreshAsync()
    }
    var dualButtonBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var miniSearchOrbBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var lastMiniSearchOrbOriginPx by remember { mutableStateOf(Offset.Zero) }
    var bedtimeSpotifyBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var edgeHandleBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var quickReplyBoundsInRoot by remember { mutableStateOf<List<Rect>>(emptyList()) }
    var healthEdgePillBoundsInRoot by remember { mutableStateOf<List<Rect>>(emptyList()) }
    var isHealthPillExpanded by remember { mutableStateOf(false) }
    var edgeHandleActivityTick by remember { mutableIntStateOf(0) }
    val folderIconCentersInRoot = remember { mutableStateMapOf<String, Offset>() }
    val restingBoundsByItem = remember { mutableStateMapOf<String, Rect>() }
    val itemLayoutCandidates = remember { mutableStateMapOf<String, HomeNotificationLayoutCandidate>() }

    val homeContext = LocalContext.current
    val homePagerScope = rememberCoroutineScope()
    val homePages = remember(state.pages, state.preferences.pages) {
        HomePageDefaults.normalizePages(state.pages.ifEmpty { state.preferences.pages })
    }
    val homePageCount = homePages.size
    val defaultHomePageIndex = remember(homePages) {
        homePages.indexOfFirst { it.isDefault }
            .takeIf { it >= 0 }
            ?: homePages.indexOfFirst { it.id == HomePageDefaults.DEFAULT_PAGE_ID }.takeIf { it >= 0 }
            ?: 0
    }
    val isLoopingHomePager = homePageCount > 1
    val virtualHomePageCount = if (isLoopingHomePager) Int.MAX_VALUE else 1
    val initialVirtualHomePage = remember(homePageCount, defaultHomePageIndex) {
        if (isLoopingHomePager) {
            val midpoint = Int.MAX_VALUE / 2
            midpoint - (midpoint % homePageCount) + defaultHomePageIndex
        } else {
            0
        }
    }
    val homePagerState = rememberPagerState(
        initialPage = initialVirtualHomePage,
        pageCount = { virtualHomePageCount },
    )
    val currentRealHomePageIndex by remember(homePageCount) {
        derivedStateOf {
            if (homePageCount <= 1) 0
            else ((homePagerState.currentPage % homePageCount) + homePageCount) % homePageCount
        }
    }
    val currentHomePage = homePages.getOrElse(currentRealHomePageIndex) { HomePageDefaults.defaultPage() }
    val latestCurrentHomePageId by rememberUpdatedState(currentHomePage.id)
    val latestOnActivePageChanged by rememberUpdatedState(onActivePageChanged)
    val radialHapticController = remember(homeContext) { ActionButtonHapticController(homeContext) }
    DisposableEffect(radialHapticController) {
        onDispose { radialHapticController.release() }
    }
    var emptySpaceMenuExpanded by remember { mutableStateOf(false) }
    var emptySpaceMenuTouchRootPx by remember { mutableStateOf(Offset.Zero) }
    var isManagePagesOpen by remember { mutableStateOf(false) }
    var isRadialMenuOpen by remember { mutableStateOf(false) }
    var isRadialNotificationBoxInteractive by remember { mutableStateOf(false) }
    var radialOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var radialGestureState by remember { mutableStateOf(RadialFanGestureState()) }
    var radialClearAllPillBounds by remember { mutableStateOf<Rect?>(null) }
    var isBedtimeRadialMenuOpen by remember { mutableStateOf(false) }
    var isBedtimeRadialCancelled by remember { mutableStateOf(false) }
    var bedtimeRadialOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var activeBedtimeRadialSlotId by remember { mutableStateOf<String?>(null) }
    val dismissBedtimeRadialMenu: () -> Unit = remember {
        {
            isBedtimeRadialMenuOpen = false
            isBedtimeRadialCancelled = false
            activeBedtimeRadialSlotId = null
        }
    }
    var isButtonSettingsMenuExpanded by remember { mutableStateOf(false) }
    var isButtonMoveMode by remember { mutableStateOf(false) }
    var isMainOrbDragging by remember { mutableStateOf(false) }
    var rawMainOrbX by remember { mutableFloatStateOf(0f) }
    var rawMainOrbY by remember { mutableFloatStateOf(0f) }
    var mainOrbSnappedX by remember { mutableStateOf(false) }
    var mainOrbSnappedY by remember { mutableStateOf(false) }
    var liveHorizontalBias by remember {
        mutableFloatStateOf(state.preferences.actionButtonHorizontalBias.coerceIn(0f, 1f))
    }
    var liveVerticalBias by remember {
        mutableFloatStateOf(state.preferences.actionButtonVerticalBias.coerceIn(0f, 1f))
    }
    LaunchedEffect(
        state.preferences.actionButtonHorizontalBias,
        state.preferences.actionButtonVerticalBias,
        isButtonMoveMode,
    ) {
        if (!isButtonMoveMode) {
            isMainOrbDragging = false
            mainOrbSnappedX = false
            mainOrbSnappedY = false
            liveHorizontalBias = state.preferences.actionButtonHorizontalBias.coerceIn(0f, 1f)
            liveVerticalBias = state.preferences.actionButtonVerticalBias.coerceIn(0f, 1f)
        }
    }
    var isMiniSearchOrbDragging by remember { mutableStateOf(false) }
    var rawMiniOrbX by remember { mutableFloatStateOf(0f) }
    var rawMiniOrbY by remember { mutableFloatStateOf(0f) }
    var miniOrbSnappedX by remember { mutableStateOf(false) }
    var miniOrbSnappedY by remember { mutableStateOf(false) }
    var liveMiniOrbHorizontalBias by remember {
        mutableStateOf(state.preferences.miniSearchOrbHorizontalBias?.coerceIn(0f, 1f))
    }
    var liveMiniOrbVerticalBias by remember {
        mutableStateOf(state.preferences.miniSearchOrbVerticalBias?.coerceIn(0f, 1f))
    }
    LaunchedEffect(
        state.preferences.miniSearchOrbHorizontalBias,
        state.preferences.miniSearchOrbVerticalBias,
        isMiniSearchOrbDragging,
    ) {
        if (!isMiniSearchOrbDragging) {
            miniOrbSnappedX = false
            miniOrbSnappedY = false
            liveMiniOrbHorizontalBias = state.preferences.miniSearchOrbHorizontalBias?.coerceIn(0f, 1f)
            liveMiniOrbVerticalBias = state.preferences.miniSearchOrbVerticalBias?.coerceIn(0f, 1f)
        }
    }
    var isSpotifySettingsMenuExpanded by remember { mutableStateOf(false) }
    var isSpotifyOrbMoveMode by remember { mutableStateOf(false) }
    var isSpotifyOrbDragging by remember { mutableStateOf(false) }
    var rawSpotifyOrbX by remember { mutableFloatStateOf(0f) }
    var rawSpotifyOrbY by remember { mutableFloatStateOf(0f) }
    var spotifyOrbSnappedX by remember { mutableStateOf(false) }
    var spotifyOrbSnappedY by remember { mutableStateOf(false) }
    var liveSpotifyOrbHorizontalBias by remember {
        mutableStateOf(state.preferences.bedtimeSpotifyOrbHorizontalBias?.coerceIn(0f, 1f))
    }
    var liveSpotifyOrbVerticalBias by remember {
        mutableStateOf(state.preferences.bedtimeSpotifyOrbVerticalBias?.coerceIn(0f, 1f))
    }
    LaunchedEffect(
        state.preferences.bedtimeSpotifyOrbHorizontalBias,
        state.preferences.bedtimeSpotifyOrbVerticalBias,
        isSpotifyOrbMoveMode,
    ) {
        if (!isSpotifyOrbMoveMode) {
            isSpotifyOrbDragging = false
            spotifyOrbSnappedX = false
            spotifyOrbSnappedY = false
            liveSpotifyOrbHorizontalBias = state.preferences.bedtimeSpotifyOrbHorizontalBias?.coerceIn(0f, 1f)
            liveSpotifyOrbVerticalBias = state.preferences.bedtimeSpotifyOrbVerticalBias?.coerceIn(0f, 1f)
        }
    }
    LaunchedEffect(state.actionButtonMoveRequestTick) {
        if (state.actionButtonMoveRequestTick > 0) {
            isSpotifySettingsMenuExpanded = false
            isSpotifyOrbMoveMode = false
            isButtonMoveMode = true
        }
    }
    LaunchedEffect(state.spotifyOrbMoveRequestTick) {
        if (state.spotifyOrbMoveRequestTick > 0) {
            isButtonSettingsMenuExpanded = false
            isButtonMoveMode = false
            isSpotifySettingsMenuExpanded = false
            dismissBedtimeRadialMenu()
            isSpotifyOrbMoveMode = true
        }
    }
    var draggingFolderIdForFan by remember { mutableStateOf<String?>(null) }
    var isFolderDropHoveringButton by remember { mutableStateOf(false) }
    var activeDragTarget by remember { mutableStateOf<ActiveDragTarget>(ActiveDragTarget.None) }
    var activeCrossPageDrag by remember { mutableStateOf<ActiveCrossPageWidgetDrag?>(null) }
    var activeCrossPageDragEdge by remember { mutableStateOf<WidgetDragEdgeDirection?>(null) }
    var rootBoxCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestActiveCrossPageDrag by rememberUpdatedState(activeCrossPageDrag)
    val latestActiveCrossPageDragEdge by rememberUpdatedState(activeCrossPageDragEdge)
    val latestRootBoxCoords by rememberUpdatedState(rootBoxCoords)
    val latestHomePages by rememberUpdatedState(homePages)
    val latestHomePageCount by rememberUpdatedState(homePageCount)
    val latestOnMoveWidgetToPage by rememberUpdatedState(onMoveWidgetToPage)
    val latestOnUpdateHeaderWidgetLayout by rememberUpdatedState(onUpdateHeaderWidgetLayout)
    val latestOnMergeHeaderWidgets by rememberUpdatedState(onMergeHeaderWidgets)
    val latestHeaderWidgets by rememberUpdatedState(state.preferences.headerWidgets)
    val isDraggingWidget = activeDragTarget is ActiveDragTarget.Widget || activeCrossPageDrag != null
    val latestIsDraggingWidget by rememberUpdatedState(isDraggingWidget)
    val onWidgetDragStart: (String) -> Unit = remember {
        { widgetKey ->
            activeDragTarget = ActiveDragTarget.Widget(widgetKey)
        }
    }
    val onWidgetDragEnd: (String) -> Unit = remember {
        { widgetKey ->
            val current = activeDragTarget
            if (current is ActiveDragTarget.Widget && current.widgetKey == widgetKey) {
                activeDragTarget = ActiveDragTarget.None
            }
        }
    }

    val latestDualButtonBounds by rememberUpdatedState(dualButtonBoundsInRoot)
    val latestMiniSearchOrbBounds by rememberUpdatedState(miniSearchOrbBoundsInRoot)
    val latestBedtimeSpotifyBounds by rememberUpdatedState(bedtimeSpotifyBoundsInRoot)
    val isPointerOverDualButton: (Offset) -> Boolean = remember(density) {
        { rootPos ->
            val bounds = latestDualButtonBounds
            if (bounds == Rect.Zero || bounds.isEmpty) {
                false
            } else {
                val dropRadiusPx = maxOf(bounds.width, bounds.height) * 0.5f + with(density) { 28.dp.toPx() }
                (rootPos - bounds.center).getDistance() <= dropRadiusPx
            }
        }
    }
    val desktopFolders = remember(state.homeFolders) {
        state.homeFolders.filter { it.folder.showOnDesktop }
    }
    val radialFanFolders = remember(state.homeFolders) {
        state.homeFolders.filter { it.folder.showInRadialFan }
    }
    val itemPageByKey = remember(
        homePages,
        state.preferences.headerWidgets,
        state.favoriteApps,
        state.preferences.favoriteAppPositions,
        desktopFolders,
    ) {
        buildMap {
            put(BUILTIN_HEADER_WIDGET_KEY, HomePageDefaults.DEFAULT_PAGE_ID)
            put("music_player", HomePageDefaults.DEFAULT_PAGE_ID)
            state.preferences.headerWidgets.forEach { slot ->
                put("header_${slot.id}", HomePageDefaults.resolvedPageId(slot.pageId, homePages))
            }
            state.favoriteApps.forEach { app ->
                val rawPageId = state.preferences.favoriteAppPositions[app.componentKey]?.pageId
                put("fav_${app.componentKey}", HomePageDefaults.resolvedPageId(rawPageId, homePages))
            }
            desktopFolders.forEach { folderUi ->
                put("folder_${folderUi.folder.id}", HomePageDefaults.resolvedPageId(folderUi.folder.pageId, homePages))
            }
        }
    }
    val latestItemPageByKey by rememberUpdatedState(itemPageByKey)
    val latestEdgeHandleBounds by rememberUpdatedState(edgeHandleBoundsInRoot)
    val latestQuickReplyBounds by rememberUpdatedState(quickReplyBoundsInRoot)
    val latestHealthPillBounds by rememberUpdatedState(healthEdgePillBoundsInRoot)
    val latestHomeCoords by rememberUpdatedState(homeRootCoords)
    val latestCanvasBounds by rememberUpdatedState(canvasBoundsInRoot)
    val latestOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)

    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val homeFallbackLuma = if (isLightWallpaper) 0.78f else 0.18f
    val rawAppIconColor = remember(state.preferences.appIconColorArgb) {
        UnifiedVeilColorScale.colorFromArgb(state.preferences.appIconColorArgb)
    }
    val rawLabelFontColor = remember(state.preferences.labelFontColorArgb) {
        UnifiedVeilColorScale.colorFromArgb(state.preferences.labelFontColorArgb)
    }
    val effectiveLabelColor = remember(rawLabelFontColor, adaptiveContrast, homeFallbackLuma, isLightWallpaper) {
        resolveAdaptiveColor(
            baseColor = rawLabelFontColor ?: VeilSilver,
            backgroundLuminance = homeFallbackLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = isLightWallpaper,
        )
    }
    val mutedLabelColor = remember(effectiveLabelColor) {
        effectiveLabelColor.copy(alpha = 0.78f)
    }
    val isRightAligned = false
    val expandedFolder = state.homeFolders.firstOrNull { it.isExpanded }
    val hasExpandedFolder = expandedFolder != null

    val dismissController = LocalVeilMenuDismissController.current
    var visibleFolder by remember { mutableStateOf<HomeFolderUi?>(null) }
    var isClosingFolder by remember { mutableStateOf(false) }
    val folderSlideFraction = remember { Animatable(1f) }
    val folderOverlayAlpha = remember { Animatable(0f) }
    val folderBgBlurDp = remember { Animatable(0f) }

    val requestCollapseFolder: () -> Unit = {
        if (hasExpandedFolder && !isClosingFolder) {
            isClosingFolder = true
            dismissController.markDismissInFlight()
            onCollapseAllFolders()
        }
    }

    LaunchedEffect(expandedFolder) {
        if (expandedFolder != null) {
            visibleFolder = expandedFolder
        }
    }

    LaunchedEffect(
        state.isDrawerOpen,
        state.isSettingsOpen,
        state.isClockSettingsOpen,
        state.isWallpaperStyleOpen,
        hasExpandedFolder,
        state.shadeStage,
        state.isEdgePanelOpen,
        state.expandedContactBubbleId,
        state.preferences.healthEdgePillEnabled,
    ) {
        if (state.isDrawerOpen ||
            state.isSettingsOpen ||
            state.isClockSettingsOpen ||
            state.isWallpaperStyleOpen ||
            hasExpandedFolder ||
            state.shadeStage > 0 ||
            state.isEdgePanelOpen
        ) {
            emptySpaceMenuExpanded = false
            isHealthPillExpanded = false
            isRadialMenuOpen = false
            isRadialNotificationBoxInteractive = false
            radialGestureState = RadialFanGestureState()
            dismissBedtimeRadialMenu()
            isButtonSettingsMenuExpanded = false
            isButtonMoveMode = false
            isSpotifySettingsMenuExpanded = false
            isSpotifyOrbMoveMode = false
            draggingFolderIdForFan = null
            isFolderDropHoveringButton = false
        } else if (state.expandedContactBubbleId != null || !state.preferences.healthEdgePillEnabled) {
            isHealthPillExpanded = false
        }
    }

    // Unified visibility state shared by the main orb, mini blue Quick Search orb, and green Spotify orb.
    val areOrbsVisible = !state.isQuickSearchOpen

    val isBedtimeSpotifyVisible = shouldShowBedtimeSpotifyButton(
        isBedtimeOrNightActive = state.adaptiveContrastStatus.isBedtimeOrNightActive,
        bedtimeSpotifyEnabled = state.preferences.bedtimeSpotifyEnabled,
        isDismissedForSession = state.isBedtimeSpotifyDismissedForSession,
        isManualOverrideEnabled = state.preferences.isBedtimeSpotifyManualOverrideEnabled,
    )

    LaunchedEffect(areOrbsVisible) {
        if (!areOrbsVisible) {
            isMainOrbDragging = false
            mainOrbSnappedX = false
            mainOrbSnappedY = false
            isMiniSearchOrbDragging = false
            miniOrbSnappedX = false
            miniOrbSnappedY = false
            isSpotifyOrbDragging = false
            isSpotifyOrbMoveMode = false
            isSpotifySettingsMenuExpanded = false
            spotifyOrbSnappedX = false
            spotifyOrbSnappedY = false
            miniSearchOrbBoundsInRoot = Rect.Zero
            bedtimeSpotifyBoundsInRoot = Rect.Zero
            dismissBedtimeRadialMenu()
        }
    }

    LaunchedEffect(state.preferences.miniSearchOrbEnabled) {
        if (!state.preferences.miniSearchOrbEnabled) {
            isMiniSearchOrbDragging = false
            miniOrbSnappedX = false
            miniOrbSnappedY = false
            miniSearchOrbBoundsInRoot = Rect.Zero
        }
    }

    LaunchedEffect(isBedtimeSpotifyVisible) {
        if (!isBedtimeSpotifyVisible) {
            isSpotifyOrbDragging = false
            isSpotifyOrbMoveMode = false
            isSpotifySettingsMenuExpanded = false
            spotifyOrbSnappedX = false
            spotifyOrbSnappedY = false
            bedtimeSpotifyBoundsInRoot = Rect.Zero
            dismissBedtimeRadialMenu()
        }
    }

    LaunchedEffect(homePageCount, defaultHomePageIndex) {
        if (!isLoopingHomePager) {
            if (homePagerState.currentPage != 0) {
                homePagerState.scrollToPage(0)
            }
        } else {
            val edgeBuffer = 1_000
            if (homePagerState.currentPage < edgeBuffer ||
                homePagerState.currentPage > Int.MAX_VALUE - edgeBuffer
            ) {
                val midpoint = Int.MAX_VALUE / 2
                val target = midpoint - (midpoint % homePageCount) + currentRealHomePageIndex.coerceIn(0, homePageCount - 1)
                homePagerState.scrollToPage(target)
            }
        }
    }

    LaunchedEffect(currentHomePage.id, currentHomePage.isDefault) {
        latestOnActivePageChanged(currentHomePage.id, currentHomePage.isDefault)
        if (currentHomePage.id != HomePageDefaults.DEFAULT_PAGE_ID) {
            miniSearchOrbBoundsInRoot = Rect.Zero
            bedtimeSpotifyBoundsInRoot = Rect.Zero
            quickReplyBoundsInRoot = emptyList()
            isMiniSearchOrbDragging = false
            isSpotifyOrbDragging = false
            isSpotifyOrbMoveMode = false
            isSpotifySettingsMenuExpanded = false
            miniOrbSnappedX = false
            miniOrbSnappedY = false
            spotifyOrbSnappedX = false
            spotifyOrbSnappedY = false
            dismissBedtimeRadialMenu()
        }
    }

    LaunchedEffect(homePageResetSignal) {
        if (homePageResetSignal > 0 && isLoopingHomePager) {
            val targetVirtual = computeShortestCircularPageTarget(
                currentVirtualPage = homePagerState.currentPage,
                targetRealPageIndex = defaultHomePageIndex,
                pageCount = homePageCount,
            )
            if (targetVirtual != homePagerState.currentPage) {
                homePagerState.animateScrollToPage(
                    page = targetVirtual,
                    animationSpec = tween(
                        durationMillis = 360,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }
    }

    LaunchedEffect(
        state.isOrbNotificationBoxOpen,
        state.expandedContactBubbleId,
        state.isBedtimeSpotifySettingsOpen,
        isRadialMenuOpen,
        isButtonMoveMode,
        isSpotifyOrbMoveMode,
        isMiniSearchOrbDragging,
        isSpotifyOrbDragging,
    ) {
        if (state.isOrbNotificationBoxOpen ||
            state.expandedContactBubbleId != null ||
            state.isBedtimeSpotifySettingsOpen ||
            isRadialMenuOpen ||
            isButtonMoveMode ||
            isSpotifyOrbMoveMode ||
            isMiniSearchOrbDragging ||
            isSpotifyOrbDragging
        ) {
            dismissBedtimeRadialMenu()
        }
    }

    val isGameModeActive by GameModeManager.isGameModeActive.collectAsStateWithLifecycle()
    val isOrbNotificationBoxVisible = !isGameModeActive &&
        state.isOrbNotificationBoxOpen &&
        !state.isDrawerOpen &&
        !state.isSettingsOpen &&
        !state.isClockSettingsOpen &&
        !state.isWallpaperStyleOpen &&
        !hasExpandedFolder &&
        state.shadeStage == 0 &&
        !state.isEdgePanelOpen &&
        !isRadialMenuOpen
    val isMessageBubbleBoxVisible = !isGameModeActive &&
        state.expandedContactBubbleId != null &&
        state.contactBubbles.isNotEmpty() &&
        !state.isDrawerOpen &&
        !state.isSettingsOpen &&
        !state.isClockSettingsOpen &&
        !state.isWallpaperStyleOpen &&
        !hasExpandedFolder &&
        state.shadeStage == 0 &&
        !state.isEdgePanelOpen
    val isAnyNotificationBoxOpen = isOrbNotificationBoxVisible ||
        (isRadialMenuOpen && radialGestureState.isNotificationBoxOpen)
    val isQuickSearchBackdropVisible = state.isQuickSearchOpen &&
        !state.isDrawerOpen &&
        !state.isSettingsOpen &&
        !state.isClockSettingsOpen &&
        !state.isWallpaperStyleOpen &&
        !hasExpandedFolder &&
        state.shadeStage == 0 &&
        !state.isEdgePanelOpen
    val isSmokeBoxOpen = isAnyNotificationBoxOpen || isMessageBubbleBoxVisible
    val isSmokeBackdropOpen = isSmokeBoxOpen || isQuickSearchBackdropVisible

    val isVeilEngineActive by VeilWallpaperService.isLiveHomeEngineActive.collectAsStateWithLifecycle()
    val isSystemLiveWallpaperActive = state.isVeilLiveWallpaperActive || isVeilEngineActive

    DisposableEffect(isSmokeBackdropOpen, isSystemLiveWallpaperActive) {
        val shouldSuspendService = isSmokeBackdropOpen && isSystemLiveWallpaperActive
        VeilWallpaperService.setOverlaySuspended(shouldSuspendService)
        onDispose {
            if (shouldSuspendService) {
                VeilWallpaperService.setOverlaySuspended(false)
            }
        }
    }

    val radialBgBlurDp by animateFloatAsState(
        targetValue = if (isRadialMenuOpen || isBedtimeRadialMenuOpen || isSmokeBackdropOpen) {
            resolveSafeBlurRadiusDp(
                tier = VeilSurfaceTier.SUBTLE,
                requestedBlurDp = resolveEffectiveSurfaceSpec(
                    theme = veilTheme,
                    tier = VeilSurfaceTier.OVERLAY,
                    componentKey = VeilComponentKeys.RADIAL_FAN,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                ).blurRadiusDp,
            )
        } else {
            0f
        },
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_bg_blur_dp",
    )

    val smokeBoxOvercastScrimAlpha by animateFloatAsState(
        targetValue = if (isSmokeBackdropOpen) 0.56f else 0f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "smoke_box_overcast_scrim_alpha",
    )

    // Drive Quick Search's shared ribbon-swirl plume with the exact same genie timing as Notifications.
    val quickSearchPlumeProgressAnim = remember { Animatable(0f) }
    LaunchedEffect(isQuickSearchBackdropVisible) {
        if (isQuickSearchBackdropVisible) {
            quickSearchPlumeProgressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = VeilGenieAnimationSpecs.OPEN_DURATION_MS,
                    easing = VeilGenieAnimationSpecs.OpenEasing,
                ),
            )
        } else {
            quickSearchPlumeProgressAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = VeilGenieAnimationSpecs.CLOSE_DURATION_MS,
                    easing = VeilGenieAnimationSpecs.CloseEasing,
                ),
            )
        }
    }

    val resolvedFolderOverlaySpec = remember(veilTheme, adaptiveContrast) {
        resolveEffectiveSurfaceSpec(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.FOLDERS,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }

    LaunchedEffect(expandedFolder?.folder?.id) {
        val targetId = expandedFolder?.folder?.id
        if (targetId != null) {
            isClosingFolder = false
            if (folderOverlayAlpha.value < 0.05f) {
                folderSlideFraction.snapTo(1f)
            }
            val targetBlur = if (resolvedFolderOverlaySpec.opacity > 0.02f) {
                resolveSafeBlurRadiusDp(VeilSurfaceTier.ELEVATED, resolvedFolderOverlaySpec.blurRadiusDp)
            } else {
                0f
            }
            coroutineScope {
                launch {
                    folderSlideFraction.animateTo(
                        targetValue = 0f,
                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                    )
                }
                launch {
                    folderOverlayAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    )
                }
                launch {
                    folderBgBlurDp.animateTo(
                        targetValue = targetBlur,
                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                    )
                }
            }
        } else if (visibleFolder != null) {
            isClosingFolder = true
            coroutineScope {
                launch {
                    folderSlideFraction.animateTo(
                        targetValue = 1f,
                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    )
                }
                launch {
                    folderOverlayAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    )
                }
                launch {
                    folderBgBlurDp.animateTo(
                        targetValue = 0f,
                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    )
                }
            }
            visibleFolder = null
            isClosingFolder = false
        }
    }

    BackHandler(enabled = emptySpaceMenuExpanded) {
        emptySpaceMenuExpanded = false
    }
    BackHandler(enabled = isManagePagesOpen) {
        isManagePagesOpen = false
    }
    BackHandler(enabled = isButtonSettingsMenuExpanded) {
        isButtonSettingsMenuExpanded = false
    }
    BackHandler(enabled = isButtonMoveMode) {
        onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
        isButtonMoveMode = false
    }
    BackHandler(enabled = isSpotifySettingsMenuExpanded) {
        isSpotifySettingsMenuExpanded = false
    }
    BackHandler(enabled = isSpotifyOrbMoveMode) {
        val finalX = liveSpotifyOrbHorizontalBias
        val finalY = liveSpotifyOrbVerticalBias
        if (finalX != null && finalY != null) {
            onSetBedtimeSpotifyOrbPosition(finalX, finalY)
        }
        isSpotifyOrbMoveMode = false
    }

    val latestOnDoubleTapEmptySpace by rememberUpdatedState(onDoubleTapEmptySpace)
    val isDoubleTapEnabled = state.preferences.homeDoubleTapAction != HomeDoubleTapAction.NONE

    CompositionLocalProvider(LocalScreenBoundsSize provides homeScreenSizePx) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .onSizeChanged { homeScreenSizePx = it }
                .onGloballyPositioned { coords -> homeRootCoords = coords }
            .pointerInput(
                state.editingWidgetKey,
                isDraggingWidget,
                state.reorderingFolderId,
                hasExpandedFolder,
                state.isEdgePanelOpen,
                state.expandedContactBubbleId,
                state.isOrbNotificationBoxOpen,
                state.isDrawerOpen,
                state.isQuickSearchOpen,
                state.isSettingsOpen,
                state.isClockSettingsOpen,
                state.isWallpaperStyleOpen,
                state.shadeStage,
                emptySpaceMenuExpanded,
                isManagePagesOpen,
                isDoubleTapEnabled,
                sideExclusionPx,
                bottomExclusionPx,
            ) {
                if (isDraggingWidget ||
                    state.reorderingFolderId != null ||
                    hasExpandedFolder ||
                    state.isEdgePanelOpen ||
                    state.expandedContactBubbleId != null ||
                    state.isOrbNotificationBoxOpen ||
                    isManagePagesOpen
                ) {
                    return@pointerInput
                }
                fun isEmptyWorkspaceTouch(offset: Offset): Pair<Boolean, Offset> {
                    val inEdgeZone = offset.x < sideExclusionPx ||
                        offset.x > (size.width - sideExclusionPx) ||
                        offset.y > (size.height - bottomExclusionPx)
                    val rootPos = latestHomeCoords?.localToRoot(offset) ?: offset
                    if (inEdgeZone) return false to rootPos
                    if (latestDualButtonBounds != Rect.Zero && latestDualButtonBounds.contains(rootPos)) {
                        return false to rootPos
                    }
                    if (latestMiniSearchOrbBounds != Rect.Zero && latestMiniSearchOrbBounds.contains(rootPos)) {
                        return false to rootPos
                    }
                    if (latestBedtimeSpotifyBounds != Rect.Zero && latestBedtimeSpotifyBounds.contains(rootPos)) {
                        return false to rootPos
                    }
                    if (latestEdgeHandleBounds != Rect.Zero && latestEdgeHandleBounds.contains(rootPos)) {
                        return false to rootPos
                    }
                    if (latestQuickReplyBounds.any { it.contains(rootPos) }) {
                        return false to rootPos
                    }
                    val cBounds = latestCanvasBounds
                    val canvasXdp = (rootPos.x - cBounds.left) / density.density
                    val canvasYdp = (rootPos.y - cBounds.top) / density.density
                    val activePageId = latestCurrentHomePageId
                    val hitItem = restingBoundsByItem.any { (key, rect) ->
                        latestItemPageByKey[key] == activePageId &&
                            canvasXdp in rect.left..rect.right &&
                            canvasYdp in rect.top..rect.bottom
                    }
                    return !hitItem to rootPos
                }
                detectTapGestures(
                    onTap = {
                        edgeHandleActivityTick++
                        if (isBedtimeRadialMenuOpen) {
                            dismissBedtimeRadialMenu()
                        } else if (isSpotifySettingsMenuExpanded) {
                            isSpotifySettingsMenuExpanded = false
                        } else if (isSpotifyOrbMoveMode) {
                            val finalX = liveSpotifyOrbHorizontalBias
                            val finalY = liveSpotifyOrbVerticalBias
                            if (finalX != null && finalY != null) {
                                onSetBedtimeSpotifyOrbPosition(finalX, finalY)
                            }
                            isSpotifyOrbMoveMode = false
                        } else if (isButtonSettingsMenuExpanded) {
                            isButtonSettingsMenuExpanded = false
                        } else if (isButtonMoveMode) {
                            onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
                            isButtonMoveMode = false
                        } else if (emptySpaceMenuExpanded) {
                            emptySpaceMenuExpanded = false
                        } else if (state.editingWidgetKey != null) {
                            onExitWidgetEditMode()
                        }
                    },
                    onDoubleTap = if (isDoubleTapEnabled) {
                        { offset ->
                            edgeHandleActivityTick++
                            val blockedByOverlay = emptySpaceMenuExpanded ||
                                state.editingWidgetKey != null ||
                                state.isDrawerOpen ||
                                state.isQuickSearchOpen ||
                                state.isSettingsOpen ||
                                state.isClockSettingsOpen ||
                                state.isWallpaperStyleOpen ||
                                state.shadeStage > 0
                            if (!blockedByOverlay) {
                                val (isEmpty, _) = isEmptyWorkspaceTouch(offset)
                                if (isEmpty) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnDoubleTapEmptySpace()
                                }
                            }
                        }
                    } else {
                        null
                    },
                    onLongPress = { offset ->
                        edgeHandleActivityTick++
                        if (state.editingWidgetKey != null) {
                            val inEdgeZone = offset.x < sideExclusionPx ||
                                offset.x > (size.width - sideExclusionPx) ||
                                offset.y > (size.height - bottomExclusionPx)
                            if (!inEdgeZone) onExitWidgetEditMode()
                            return@detectTapGestures
                        }
                        val (isEmpty, rootPos) = isEmptyWorkspaceTouch(offset)
                        if (isEmpty) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            emptySpaceMenuTouchRootPx = rootPos
                            emptySpaceMenuExpanded = true
                        }
                    },
                )
            }
            .pointerInput(
                swipeUpThresholdPx,
                swipeDownThresholdPx,
                quickFlickMinPx,
                bottomNavGuardPx,
                state.editingWidgetKey,
                isDraggingWidget,
                state.shadeStage,
                state.isDrawerOpen,
                state.isQuickSearchOpen,
                state.isSettingsOpen,
                state.isClockSettingsOpen,
                state.isWallpaperStyleOpen,
                state.isBedtimeSpotifySettingsOpen,
                state.editingWidgetSettingsTarget,
                state.reorderingFolderId,
                hasExpandedFolder,
                state.isEdgePanelOpen,
                state.expandedContactBubbleId,
                state.isOrbNotificationBoxOpen,
                isRadialMenuOpen,
                isBedtimeRadialMenuOpen,
                emptySpaceMenuExpanded,
                isManagePagesOpen,
                isHealthPillExpanded,
                isButtonMoveMode,
                isSpotifyOrbMoveMode,
            ) {
                if (state.editingWidgetKey != null ||
                    isDraggingWidget ||
                    state.shadeStage > 0 ||
                    state.isDrawerOpen ||
                    state.isQuickSearchOpen ||
                    state.isSettingsOpen ||
                    state.isClockSettingsOpen ||
                    state.isWallpaperStyleOpen ||
                    state.isBedtimeSpotifySettingsOpen ||
                    state.editingWidgetSettingsTarget != null ||
                    state.reorderingFolderId != null ||
                    hasExpandedFolder ||
                    state.isEdgePanelOpen ||
                    state.expandedContactBubbleId != null ||
                    state.isOrbNotificationBoxOpen ||
                    isRadialMenuOpen ||
                    isBedtimeRadialMenuOpen ||
                    emptySpaceMenuExpanded ||
                    isManagePagesOpen ||
                    isHealthPillExpanded ||
                    isButtonMoveMode ||
                    isSpotifyOrbMoveMode
                ) {
                    return@pointerInput
                }
                val touchSlop = viewConfiguration.touchSlop
                val longPressGuardMs = minOf((viewConfiguration.longPressTimeoutMillis - 20L).coerceAtLeast(220L), 260L)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (dismissController.hasActiveOverlays() || dismissController.isDismissInFlight()) {
                        return@awaitEachGesture
                    }
                    val rootPos = latestHomeCoords?.localToRoot(down.position) ?: down.position
                    if (latestEdgeHandleBounds != Rect.Zero && latestEdgeHandleBounds.contains(rootPos)) {
                        return@awaitEachGesture
                    }
                    if (latestQuickReplyBounds.any { it.contains(rootPos) }) {
                        return@awaitEachGesture
                    }
                    if (latestHealthPillBounds.any { it.contains(rootPos) }) {
                        return@awaitEachGesture
                    }
                    edgeHandleActivityTick++
                    if (latestDualButtonBounds != Rect.Zero && latestDualButtonBounds.contains(rootPos)) {
                        return@awaitEachGesture
                    }
                    if (latestMiniSearchOrbBounds != Rect.Zero && latestMiniSearchOrbBounds.contains(rootPos)) {
                        return@awaitEachGesture
                    }
                    if (latestBedtimeSpotifyBounds != Rect.Zero && latestBedtimeSpotifyBounds.contains(rootPos)) {
                        return@awaitEachGesture
                    }
                    val musicRect = if (latestCurrentHomePageId == HomePageDefaults.DEFAULT_PAGE_ID) {
                        restingBoundsByItem["music_player"]
                    } else {
                        null
                    }
                    val cBounds = latestCanvasBounds
                    if (musicRect != null && cBounds != Rect.Zero) {
                        val canvasXdp = (rootPos.x - cBounds.left) / density.density
                        val canvasYdp = (rootPos.y - cBounds.top) / density.density
                        if (canvasXdp in musicRect.left..musicRect.right &&
                            canvasYdp in musicRect.top..musicRect.bottom
                        ) {
                            return@awaitEachGesture
                        }
                    }
                    // Yield the full 100%-width bottom navigation bar area so Android system
                    // Home / Recents / Circle-to-Search gestures always take priority.
                    if (down.position.y > (size.height - bottomNavGuardPx)) {
                        return@awaitEachGesture
                    }

                    var totalDx = 0f
                    var totalDy = 0f
                    var lastPos = down.position
                    var gestureDecidedVertical = false
                    var firstMoveTimeMs = 0L
                    var triggered = false

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (latestIsDraggingWidget ||
                            dismissController.hasActiveOverlays() ||
                            dismissController.isDismissInFlight()
                        ) {
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (gestureDecidedVertical && !triggered && !latestIsDraggingWidget) {
                                val elapsedMs = (change.uptimeMillis - firstMoveTimeMs).coerceAtLeast(1L)
                                val velocityY = (totalDy / elapsedMs) * 1000f
                                if (totalDy > quickFlickMinPx && velocityY > 450f) {
                                    triggered = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnSwipeDown()
                                } else if (totalDy < -quickFlickMinPx && velocityY < -450f) {
                                    triggered = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnOpenDrawer()
                                }
                            }
                            break
                        }

                        val delta = change.position - lastPos
                        lastPos = change.position
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!gestureDecidedVertical) {
                            val elapsedSinceDown = change.uptimeMillis - down.uptimeMillis
                            if (elapsedSinceDown >= longPressGuardMs) {
                                break
                            }
                            val dist = hypot(totalDx, totalDy)
                            if (dist <= touchSlop) {
                                continue
                            }
                            if (abs(totalDx) * 1.35f >= abs(totalDy)) {
                                // Diagonal or horizontal gesture (stacked widget pager, system back)
                                break
                            }
                            gestureDecidedVertical = true
                            firstMoveTimeMs = change.uptimeMillis
                        }

                        event.changes.forEach { if (it.pressed) it.consume() }

                        if (!triggered && !latestIsDraggingWidget) {
                            if (totalDy > swipeDownThresholdPx) {
                                triggered = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnSwipeDown()
                            } else if (totalDy < -swipeUpThresholdPx) {
                                triggered = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnOpenDrawer()
                            }
                        }
                    }
                }
            }
            .testTag("home_screen_root"),
    ) {
        val homeWallpaperIsPlaying = !state.isDrawerOpen &&
            !state.isWallpaperStyleOpen &&
            !isSmokeBackdropOpen
        val homeBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radialBgBlurDp > 0.5f) {
            Modifier.blur(
                radius = radialBgBlurDp.dp,
                edgeTreatment = BlurredEdgeTreatment.Unbounded,
            )
        } else {
            Modifier
        }
        val weatherOverlayAlpha by animateFloatAsState(
            targetValue = if (state.preferences.dynamicWeatherWallpaperEnabled) 1f else 0f,
            animationSpec = tween(durationMillis = 500),
            label = "dynamic_weather_overlay_alpha",
        )
        val loadedWeather = state.weatherState as? WeatherState.Loaded
        val previewMode = state.preferences.wallpaperHubState.previewWeatherMode
        val weatherProfile = resolveWeatherVisualProfile(
            previewOverrideMode = previewMode,
            wmoCode = loadedWeather?.weatherCode,
            precipitationProbability = loadedWeather?.dailyForecasts?.firstOrNull()?.precipitationProbabilityPercent,
            isDay = loadedWeather?.isDay,
            sunriseTimeIso = loadedWeather?.sunriseTimeIso,
            sunsetTimeIso = loadedWeather?.sunsetTimeIso,
        )
        val activeTopLuminance = rememberActiveTopLuminance(
            spec = state.preferences.homeWallpaperSpec,
            fallbackTopLuminance = wallpaperSampler?.topSkyLuminance
                ?: TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE,
            hubState = state.preferences.wallpaperHubState,
            weatherState = state.weatherState,
        )
        val effectiveOverallBrightness = rememberEffectiveWallpaperBrightness(
            spec = state.preferences.homeWallpaperSpec,
            fallbackBrightness = adaptiveContrast.wallpaperLuminance,
            hubState = state.preferences.wallpaperHubState,
            weatherState = state.weatherState,
        )
        val isStormWeatherSelected = state.preferences.dynamicWeatherWallpaperEnabled &&
            weatherProfile == WeatherVisualProfile.HEAVY_STORM
        val isRainOrStormSelected = state.preferences.dynamicWeatherWallpaperEnabled &&
            (weatherProfile == WeatherVisualProfile.LIGHT_RAIN || isStormWeatherSelected)
        val rainShaderProgress by animateFloatAsState(
            targetValue = if (isRainOrStormSelected) 1f else 0f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            label = "home_glass_pane_rain_intensity",
        )
        val storminessProgress by animateFloatAsState(
            targetValue = if (isStormWeatherSelected) 1f else 0f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            label = "home_glass_pane_storminess",
        )
        val rainShaderIntensity = (rainShaderProgress * weatherOverlayAlpha).coerceIn(0f, 1f)
        val stormShaderIntensity = (rainShaderIntensity * storminessProgress).coerceIn(0f, 1f)
        val stormNightAttenuation = StormLightningRules.computeNightAttenuation(adaptiveContrast)
        val homeSpecKind = state.preferences.homeWallpaperSpec.kind
        val canRefractComposeBackdrop = GlassPaneRainShader.isSupported() &&
            homeSpecKind != WallpaperKind.SYSTEM &&
            (
                !isSystemLiveWallpaperActive ||
                    homeSpecKind == WallpaperKind.PHOTO ||
                    homeSpecKind == WallpaperKind.DARK_GRADIENT
                )
        val renderComposeWallpaperBackdrop = (homeSpecKind != WallpaperKind.SYSTEM && !isSystemLiveWallpaperActive) ||
            (
                isSystemLiveWallpaperActive &&
                    (homeSpecKind == WallpaperKind.PHOTO || homeSpecKind == WallpaperKind.DARK_GRADIENT) &&
                    rainShaderIntensity > 0.001f &&
                    GlassPaneRainShader.isSupported()
                )
        val rainShaderAppliedOnBackdrop = GlassPaneRainShader.isSupported() &&
            canRefractComposeBackdrop
        val backdropWeatherClock = rememberGlassPaneWeatherClock(
            isPlaying = renderComposeWallpaperBackdrop &&
                GlassPaneRainShader.isSupported() &&
                rainShaderIntensity > 0.001f &&
                homeWallpaperIsPlaying &&
                state.preferences.dynamicWeatherWallpaperEnabled,
            stormIntensity = stormShaderIntensity,
            topLuminance = activeTopLuminance,
            nightAttenuation = stormNightAttenuation,
        )

        val (homeSunriseMinutes, homeSunsetMinutes) = TwilightScheduleResolver.resolveSunMinutes(
            weatherState = state.weatherState,
            cachedSunriseMinutes = state.preferences.wallpaperHubState.cachedSunriseMinutes,
            cachedSunsetMinutes = state.preferences.wallpaperHubState.cachedSunsetMinutes,
        )
        val homeTwilightOffsetMinutes = state.preferences.wallpaperHubState.twilightOffsetMinutes
        val homePreviewLightMode = state.preferences.wallpaperHubState.previewLightMode

        val homeAppliesComposeNightDimming = renderComposeWallpaperBackdrop ||
            (isSystemLiveWallpaperActive && homeSpecKind == WallpaperKind.VIDEO)
        val homeBrightnessScore = if (homeAppliesComposeNightDimming) {
            AdaptiveNightDimming.resolveActiveBrightnessScore(
                spec = state.preferences.homeWallpaperSpec,
                hubState = state.preferences.wallpaperHubState,
            )
        } else {
            null
        }
        val homeNightDimmingStrength = rememberAdaptiveNightDimmingStrength(
            brightnessScore = homeBrightnessScore,
            sunriseMinutes = homeSunriseMinutes,
            sunsetMinutes = homeSunsetMinutes,
            isPlaying = homeWallpaperIsPlaying,
        )

        if (renderComposeWallpaperBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(homeBlurModifier)
                    .glassPaneRainEffect(
                        clockState = backdropWeatherClock,
                        intensity = rainShaderIntensity,
                        topLuminance = activeTopLuminance,
                        overallBrightness = effectiveOverallBrightness,
                        storminess = storminessProgress,
                    ),
            ) {
                WallpaperSpecCanvas(
                    spec = state.preferences.homeWallpaperSpec,
                    isPlaying = homeWallpaperIsPlaying,
                    hubState = state.preferences.wallpaperHubState,
                    weatherState = state.weatherState,
                    enableAdaptiveNightDimming = false,
                    suppressInternalRainEffect = rainShaderIntensity > 0.001f && GlassPaneRainShader.isSupported(),
                    useStaticVideoPreview = state.isWallpaperStyleOpen,
                    modifier = Modifier.fillMaxSize(),
                )
                if (rainShaderIntensity > 0.001f && GlassPaneRainShader.isSupported()) {
                    RainStormBehindGlassCanvas(
                        clockState = backdropWeatherClock,
                        rainIntensity = rainShaderIntensity,
                        stormIntensity = stormShaderIntensity,
                        topLuminance = activeTopLuminance,
                        overallBrightness = effectiveOverallBrightness,
                        sunriseMinutes = homeSunriseMinutes,
                        sunsetMinutes = homeSunsetMinutes,
                        twilightOffsetMinutes = homeTwilightOffsetMinutes,
                        previewLightMode = homePreviewLightMode,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        if (weatherOverlayAlpha > 0.001f) {
            DynamicWeatherOverlay(
                profile = weatherProfile,
                enabled = state.preferences.dynamicWeatherWallpaperEnabled &&
                    homeWallpaperIsPlaying,
                alpha = weatherOverlayAlpha,
                isDay = loadedWeather?.isDay,
                sunriseTimeIso = loadedWeather?.sunriseTimeIso,
                sunsetTimeIso = loadedWeather?.sunsetTimeIso,
                cachedSunriseMinutes = state.preferences.wallpaperHubState.cachedSunriseMinutes,
                cachedSunsetMinutes = state.preferences.wallpaperHubState.cachedSunsetMinutes,
                twilightOffsetMinutes = homeTwilightOffsetMinutes,
                previewLightMode = homePreviewLightMode,
                isPreviewOverride = previewMode != DynamicPreviewWeatherMode.AUTO,
                topLuminance = activeTopLuminance,
                overallWallpaperBrightness = effectiveOverallBrightness,
                rainShaderAppliedOnBackdrop = rainShaderAppliedOnBackdrop,
                adaptiveNightDimmingStrength = if (homeAppliesComposeNightDimming) homeNightDimmingStrength else 0f,
                modifier = Modifier
                    .fillMaxSize()
                    .then(homeBlurModifier),
            )
        } else if (homeAppliesComposeNightDimming && homeBrightnessScore != null) {
            AdaptiveNightDimmingOverlay(
                brightnessScore = homeBrightnessScore,
                sunriseMinutes = homeSunriseMinutes,
                sunsetMinutes = homeSunsetMinutes,
                isPlaying = homeWallpaperIsPlaying,
                modifier = Modifier
                    .fillMaxSize()
                    .then(homeBlurModifier),
            )
        }
        val activeBlurDp = folderBgBlurDp.value
        val prefsForScrim = state.preferences
        val openClockStyles = remember {
            setOf(
                ClockStyleId.STACKED_SOFT,
                ClockStyleId.STACKED_OVERLAP,
                ClockStyleId.CURSIVE,
                ClockStyleId.BOLD_BLOCK,
                ClockStyleId.HANDWRITTEN,
                ClockStyleId.MINIMAL,
            )
        }
        val transparentTopWidgetIds = remember(prefsForScrim, openClockStyles, homePages, currentHomePage.id) {
            val activePageId = currentHomePage.id
            buildSet {
                val builtInHasContent = activePageId == HomePageDefaults.DEFAULT_PAGE_ID && (
                    prefsForScrim.showBuiltInClock ||
                        prefsForScrim.showBuiltInWeather ||
                        prefsForScrim.builtInHeaderStackedPages.isNotEmpty()
                    )
                if (builtInHasContent) {
                    val activeClockStyle = ClockStyleId.resolveActiveStyleId(prefsForScrim.clockStyleId)
                    val primaryBuiltInTransparent = activeClockStyle in openClockStyles ||
                        prefsForScrim.builtInHeaderBackgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
                    val stackPageTransparent = prefsForScrim.builtInHeaderStackedPages.any { page ->
                        val pageId = page.builtInId
                        val mode = page.backgroundMode
                        when {
                            mode == WeatherWidgetBackgroundMode.TRANSPARENT -> true
                            mode != null -> false
                            pageId == BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST ||
                                pageId == BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> true
                            pageId == BuiltInWidgetId.WEATHER || pageId == BuiltInWidgetId.BATTERY_DATE -> true
                            pageId == BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST ||
                                pageId == BuiltInWidgetId.COMPACT_WEATHER_HERO ||
                                pageId == BuiltInWidgetId.COMPACT_DAY_HERO ||
                                pageId == BuiltInWidgetId.COMPACT_TIME_HERO ->
                                prefsForScrim.weatherFourDayBackgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
                            pageId == BuiltInWidgetId.CLOCK_WEATHER || pageId == BuiltInWidgetId.CLOCK ->
                                ClockStyleId.resolveActiveStyleId(page.clockStyleId ?: prefsForScrim.clockStyleId) in openClockStyles
                            else -> false
                        }
                    }
                    if (primaryBuiltInTransparent || stackPageTransparent) {
                        add(BUILTIN_HEADER_WIDGET_KEY)
                    }
                }
                prefsForScrim.headerWidgets.forEach { slot ->
                    if (HomePageDefaults.resolvedPageId(slot.pageId, homePages) != activePageId) {
                        return@forEach
                    }
                    val slotTransparent = slot.resolvedPages().any { page ->
                        val pageId = page.builtInId ?: slot.builtInId
                        val mode = page.backgroundMode ?: slot.backgroundMode
                        when {
                            mode == WeatherWidgetBackgroundMode.TRANSPARENT -> true
                            mode != null -> false
                            pageId == BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST ||
                                pageId == BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> true
                            pageId == BuiltInWidgetId.WEATHER || pageId == BuiltInWidgetId.BATTERY_DATE -> true
                            pageId == BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST ||
                                pageId == BuiltInWidgetId.COMPACT_WEATHER_HERO ||
                                pageId == BuiltInWidgetId.COMPACT_DAY_HERO ||
                                pageId == BuiltInWidgetId.COMPACT_TIME_HERO ->
                                prefsForScrim.weatherFourDayBackgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
                            pageId == BuiltInWidgetId.CLOCK_WEATHER || pageId == BuiltInWidgetId.CLOCK ->
                                ClockStyleId.resolveActiveStyleId(
                                    page.clockStyleId ?: slot.clockStyleId ?: prefsForScrim.clockStyleId,
                                ) in openClockStyles
                            else -> false
                        }
                    }
                    if (slotTransparent && slot.offsetYdp <= 340f) {
                        add("header_${slot.id}")
                    }
                }
            }
        }
        val topScrimAlpha by animateFloatAsState(
            targetValue = if (prefsForScrim.showWeatherTopScrim && transparentTopWidgetIds.isNotEmpty()) 1f else 0f,
            animationSpec = tween(durationMillis = 250),
            label = "weather_top_scrim_alpha",
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activeBlurDp > 0.5f) {
                        Modifier.blur(
                            radius = activeBlurDp.dp,
                            edgeTreatment = BlurredEdgeTreatment.Unbounded,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (topScrimAlpha > 0.001f) {
                val topInsetDp = with(density) {
                    WindowInsets.safeDrawing.getTop(density).toDp().value
                }
                val widgetBottomDp = transparentTopWidgetIds
                    .mapNotNull { id -> restingBoundsByItem[id]?.bottom }
                    .maxOrNull()
                    ?.let { topInsetDp + it }
                    ?: (topInsetDp + prefsForScrim.headerTopOffsetDp.coerceAtLeast(0f) + 168f)
                val scrimHeightDp = (widgetBottomDp + 56f).coerceIn(180f, 360f).dp
                val peakAlpha = 0.18f * topScrimAlpha
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(scrimHeightDp)
                        .align(Alignment.TopCenter)
                        .background(
                            brush = Brush.verticalGradient(
                                0.00f to Color.Black.copy(alpha = peakAlpha),
                                0.28f to Color.Black.copy(alpha = peakAlpha * 0.78f),
                                0.58f to Color.Black.copy(alpha = peakAlpha * 0.34f),
                                0.82f to Color.Black.copy(alpha = peakAlpha * 0.10f),
                                1.00f to Color.Transparent,
                            ),
                        )
                        .testTag("weather_top_scrim_layer"),
                )
            }
            val showMusicCard = state.preferences.showMusicPlayerOnHome && state.musicPlayback.hasActiveSession
            val hasBuiltInHeader = state.preferences.showBuiltInClock ||
                state.preferences.showBuiltInWeather ||
                state.preferences.builtInHeaderStackedPages.isNotEmpty()
            val activeItemIds = remember(
                hasBuiltInHeader,
                state.preferences.headerWidgets,
                showMusicCard,
                state.favoriteApps,
                desktopFolders,
                state.preferences.hideDesktopFolders,
            ) {
                buildSet {
                    if (hasBuiltInHeader) add(BUILTIN_HEADER_WIDGET_KEY)
                    state.preferences.headerWidgets.forEach { add("header_${it.id}") }
                    if (showMusicCard) add("music_player")
                    state.favoriteApps.forEach { add("fav_${it.componentKey}") }
                    if (!state.preferences.hideDesktopFolders) {
                        desktopFolders.forEach { add("folder_${it.folder.id}") }
                    }
                }
            }
            LaunchedEffect(activeItemIds) {
                restingBoundsByItem.keys.retainAll(activeItemIds)
                itemLayoutCandidates.keys.retainAll(activeItemIds)
            }
            val widgetBoundsInRoot = remember { mutableStateMapOf<String, Rect>() }
            LaunchedEffect(state.preferences.headerWidgets) {
                val activeWidgetIds = state.preferences.headerWidgets.map { it.id }.toSet()
                widgetBoundsInRoot.keys.retainAll(activeWidgetIds)
            }
            var draggingWidgetId by remember { mutableStateOf<String?>(null) }
            var draggingWidgetCenterInRoot by remember { mutableStateOf<Offset?>(null) }

            val emptySpotifySlotLabel = stringResource(R.string.settings_bedtime_spotify_slot_empty)
            val spotifySettingsSlotLabel = stringResource(R.string.bedtime_spotify_radial_settings_title)
            val paddedBedtimeSpotifySlots = remember(
                state.bedtimeSpotifySlots,
                state.preferences.spotifySleepPlaylists,
            ) {
                if (state.bedtimeSpotifySlots.size >= BedtimeSpotifyDefaults.SLOT_COUNT) {
                    state.bedtimeSpotifySlots.take(BedtimeSpotifyDefaults.SLOT_COUNT)
                } else {
                    BedtimeSpotifyDefaults.toFixedSlots(state.preferences.spotifySleepPlaylists)
                }
            }
            val effectiveDefaultSpotifyId = remember(
                paddedBedtimeSpotifySlots,
                state.preferences.defaultSpotifySleepPlaylistId,
            ) {
                state.preferences.defaultSpotifySleepPlaylistId?.takeIf { targetId ->
                    paddedBedtimeSpotifySlots.any { it?.id == targetId }
                } ?: paddedBedtimeSpotifySlots.firstOrNull { it != null }?.id
            }
            val bedtimeSpotifySlotItems = remember(
                paddedBedtimeSpotifySlots,
                effectiveDefaultSpotifyId,
                emptySpotifySlotLabel,
                spotifySettingsSlotLabel,
            ) {
                buildList {
                    add(OrbRadialSlotItem.SettingsSlot(label = spotifySettingsSlotLabel))
                    for (idx in 0 until BedtimeSpotifyDefaults.SLOT_COUNT) {
                        val playlist = paddedBedtimeSpotifySlots.getOrNull(idx)
                        add(
                            OrbRadialSlotItem.PlaylistSlot(
                                slotId = "spotify_slot_$idx",
                                label = playlist?.name ?: emptySpotifySlotLabel,
                                slotIndex = idx,
                                playlist = playlist,
                                isDefault = playlist != null && playlist.id == effectiveDefaultSpotifyId,
                            ),
                        )
                    }
                }
            }
            val bedtimeSpotifyEntryIds = remember(bedtimeSpotifySlotItems) {
                bedtimeSpotifySlotItems.map { it.slotId }
            }

            var heldQuickReplyBubblesForExit by remember { mutableStateOf<List<ContactBubbleThread>>(emptyList()) }
            var isQuickReplyCardExiting by remember { mutableStateOf(false) }
            if (state.expandedContactBubbleId != null && state.contactBubbles.isNotEmpty()) {
                heldQuickReplyBubblesForExit = state.contactBubbles
                isQuickReplyCardExiting = true
            }
            val activeQuickReplyBubbles = if (state.contactBubbles.isNotEmpty()) {
                state.contactBubbles
            } else {
                heldQuickReplyBubblesForExit
            }
            val showQuickReplyBubbles = !isGameModeActive &&
                (
                    state.preferences.quickReplyBubblesEnabled ||
                        state.expandedContactBubbleId != null ||
                        isQuickReplyCardExiting
                    ) &&
                activeQuickReplyBubbles.isNotEmpty() &&
                !isAnyNotificationBoxOpen &&
                !state.isDrawerOpen &&
                !state.isSettingsOpen &&
                !state.isClockSettingsOpen &&
                !state.isWallpaperStyleOpen &&
                !hasExpandedFolder &&
                state.shadeStage == 0 &&
                !state.isEdgePanelOpen
            LaunchedEffect(showQuickReplyBubbles, currentHomePage.id) {
                if ((!showQuickReplyBubbles || currentHomePage.id != HomePageDefaults.DEFAULT_PAGE_ID) &&
                    quickReplyBoundsInRoot.isNotEmpty()
                ) {
                    quickReplyBoundsInRoot = emptyList()
                }
            }

            val edgeDwellZonePx = with(density) { WIDGET_EDGE_DWELL_ZONE_DP.toPx() }
            val latestEdgeDwellZonePx by rememberUpdatedState(edgeDwellZonePx)
            val safeTopPx = with(density) { WindowInsets.safeDrawing.getTop(density).toFloat() }
            val safeBottomPx = with(density) { WindowInsets.safeDrawing.getBottom(density).toFloat() }

            LaunchedEffect(activeCrossPageDragEdge, homePageCount, activeCrossPageDrag?.widgetKey) {
                val edge = activeCrossPageDragEdge ?: return@LaunchedEffect
                if (homePageCount <= 1 || latestActiveCrossPageDrag == null) return@LaunchedEffect
                val delta = if (edge == WidgetDragEdgeDirection.LEFT) -1 else 1
                while (isActive) {
                    delay(WIDGET_EDGE_DWELL_DELAY_MS)
                    if (latestActiveCrossPageDrag == null || latestActiveCrossPageDragEdge != edge) break
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val nextVirtualPage = (homePagerState.currentPage + delta)
                        .coerceIn(0, virtualHomePageCount - 1)
                    if (nextVirtualPage != homePagerState.currentPage) {
                        homePagerState.animateScrollToPage(
                            page = nextVirtualPage,
                            animationSpec = tween(
                                durationMillis = 320,
                                easing = FastOutSlowInEasing,
                            ),
                        )
                    }
                }
            }

            fun resolveCrossPageEdge(pointerRootX: Float, containerWidthPx: Float): WidgetDragEdgeDirection? {
                if (latestHomePageCount <= 1 || containerWidthPx <= 0f) return null
                val rootLeft = latestRootBoxCoords?.takeIf { it.isAttached }?.localToRoot(Offset.Zero)?.x ?: 0f
                val localX = pointerRootX - rootLeft
                return when {
                    localX <= latestEdgeDwellZonePx -> WidgetDragEdgeDirection.LEFT
                    localX >= containerWidthPx - latestEdgeDwellZonePx -> WidgetDragEdgeDirection.RIGHT
                    else -> null
                }
            }

            fun updateCrossPageDrag(drag: ActiveCrossPageWidgetDrag, pointerRootPos: Offset) {
                val safeDensity = density.density.coerceAtLeast(0.5f)
                val widgetWidthDp = (drag.widgetWidthPx / safeDensity).coerceAtLeast(1f)
                val widgetHeightDp = (drag.widgetHeightPx / safeDensity).coerceAtLeast(1f)
                val maxX = (drag.canvasMaxWidthDp - widgetWidthDp).coerceAtLeast(0f)
                val maxY = (drag.canvasMaxHeightDp - widgetHeightDp).coerceAtLeast(drag.canvasMinYDp)
                val rawXdp = ((pointerRootPos.x - drag.grabOffsetInWidgetPx.x - drag.canvasLeftInRootPx) / safeDensity)
                    .coerceIn(0f, maxX)
                val rawYdp = ((pointerRootPos.y - drag.grabOffsetInWidgetPx.y - drag.canvasTopInRootPx) / safeDensity)
                    .coerceIn(drag.canvasMinYDp, maxY)
                val snapped = snapToHomeGrid5x8(
                    candidateXdp = rawXdp,
                    candidateYdp = rawYdp,
                    itemWidthDp = widgetWidthDp,
                    itemHeightDp = widgetHeightDp,
                    canvasMaxWidthDp = drag.canvasMaxWidthDp,
                    canvasMinYDp = drag.canvasMinYDp,
                    canvasMaxHeightDp = drag.canvasMaxHeightDp,
                    isWidget = true,
                )
                activeCrossPageDrag = drag.copy(
                    pointerRootPx = pointerRootPos,
                    currentOffsetXDp = snapped.snappedXdp.coerceIn(0f, maxX),
                    currentOffsetYDp = snapped.snappedYdp.coerceIn(drag.canvasMinYDp, maxY),
                )
                val rootWidth = latestRootBoxCoords?.takeIf { it.isAttached }?.size?.width?.toFloat()
                    ?: homeScreenSizePx.width.toFloat()
                activeCrossPageDragEdge = resolveCrossPageEdge(pointerRootPos.x, rootWidth)
            }

            fun finishCrossPageDrag(drag: ActiveCrossPageWidgetDrag) {
                val pages = latestHomePages
                val pageCount = pages.size
                val targetRealIndex = if (pageCount <= 1) 0
                else ((homePagerState.currentPage % pageCount) + pageCount) % pageCount
                val targetPageId = pages.getOrElse(targetRealIndex) { HomePageDefaults.defaultPage() }.id
                val dropCenter = Offset(
                    x = drag.pointerRootPx.x - drag.grabOffsetInWidgetPx.x + drag.widgetWidthPx * 0.5f,
                    y = drag.pointerRootPx.y - drag.grabOffsetInWidgetPx.y + drag.widgetHeightPx * 0.5f,
                )
                val targetPageWidgets = latestHeaderWidgets.filter {
                    HomePageDefaults.resolvedPageId(it.pageId, pages) == targetPageId
                }
                val mergeTargetId = targetPageWidgets
                    .firstOrNull { candidate ->
                        candidate.id != drag.slot.id &&
                            candidate.resolvedPages().size < WidgetSlotConfig.MAX_HEADER_STACK_SIZE &&
                            (widgetBoundsInRoot[candidate.id]?.contains(dropCenter) == true)
                    }
                    ?.id
                activeCrossPageDragEdge = null
                activeCrossPageDrag = null
                val currentTarget = activeDragTarget
                if (currentTarget is ActiveDragTarget.Widget && currentTarget.widgetKey == drag.widgetKey) {
                    activeDragTarget = ActiveDragTarget.None
                }
                if (mergeTargetId != null) {
                    latestOnMergeHeaderWidgets(mergeTargetId, drag.slot.id)
                } else if (targetPageId != drag.sourcePageId) {
                    latestOnMoveWidgetToPage(
                        drag.slot.id,
                        targetPageId,
                        drag.currentOffsetXDp,
                        drag.currentOffsetYDp,
                        drag.widthFraction,
                        drag.customHeightDp,
                    )
                } else {
                    latestOnUpdateHeaderWidgetLayout(
                        drag.slot.id,
                        drag.widthFraction,
                        drag.customHeightDp,
                        drag.currentOffsetXDp,
                        drag.currentOffsetYDp,
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        rootBoxCoords = coords
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val drag = latestActiveCrossPageDrag ?: continue
                                val change = event.changes.firstOrNull { it.id == drag.pointerId }
                                if (change == null || !change.pressed) {
                                    event.changes.forEach { it.consume() }
                                    finishCrossPageDrag(drag)
                                    continue
                                }
                                event.changes.forEach { it.consume() }
                                val rootPos = latestRootBoxCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(change.position)
                                    ?: change.position
                                updateCrossPageDrag(drag, rootPos)
                            }
                        }
                    },
            ) {
                val containerWidthPx = constraints.maxWidth.toFloat()
                val containerHeightPx = constraints.maxHeight.toFloat()
                val snapRadiusPx = with(density) { ORB_CENTER_SNAP_RADIUS_DP.toPx() }
                val mainDomeSizePx = with(density) { MAIN_VEIL_ORB_DOME_SIZE_DP.toPx() }
                val secondaryOrbVisualSizePx = with(density) { SECONDARY_ORB_SIZE_DP.toPx() }

                val buttonSizePx = with(density) { MAIN_VEIL_ORB_SIZE_DP.toPx() }
                val padLeftPx = maxOf(radialSafeInsets.leftPx, with(density) { 24.dp.toPx() })
                val padRightPx = maxOf(radialSafeInsets.rightPx, with(density) { 24.dp.toPx() })
                val padTopPx = maxOf(
                    radialSafeInsets.topPx + with(density) { 8.dp.toPx() },
                    with(density) { 20.dp.toPx() },
                )
                val padBottomPx = radialSafeInsets.bottomPx + with(density) { 22.dp.toPx() }

                val minXPx = padLeftPx
                val maxXPx = (containerWidthPx - padRightPx - buttonSizePx).coerceAtLeast(minXPx)
                val minYPx = padTopPx
                val maxYPx = (containerHeightPx - padBottomPx - buttonSizePx).coerceAtLeast(minYPx)
                val travelXPx = (maxXPx - minXPx).coerceAtLeast(0f)
                val travelYPx = (maxYPx - minYPx).coerceAtLeast(0f)
                val buttonXPx = (minXPx + travelXPx * liveHorizontalBias).coerceIn(minXPx, maxXPx)
                val buttonYPx = (minYPx + travelYPx * liveVerticalBias).coerceIn(minYPx, maxYPx)

                val showMiniBlueOrb = state.preferences.miniSearchOrbEnabled
                val miniWindowDp = SECONDARY_ORB_WINDOW_DP
                val miniWindowPx = with(density) { miniWindowDp.toPx() }
                val miniGapPx = with(density) { 10.dp.toPx() }
                val minMiniXPx = radialSafeInsets.leftPx
                val maxMiniXPx = (containerWidthPx - radialSafeInsets.rightPx - miniWindowPx)
                    .coerceAtLeast(minMiniXPx)
                val minMiniYPx = radialSafeInsets.topPx
                val maxMiniYPx = (containerHeightPx - radialSafeInsets.bottomPx - miniWindowPx)
                    .coerceAtLeast(minMiniYPx)
                val travelMiniXPx = (maxMiniXPx - minMiniXPx).coerceAtLeast(0f)
                val travelMiniYPx = (maxMiniYPx - minMiniYPx).coerceAtLeast(0f)
                val defaultMiniXPx = (
                    if (liveHorizontalBias >= 0.5f) {
                        buttonXPx - miniWindowPx - miniGapPx
                    } else {
                        buttonXPx + buttonSizePx + miniGapPx
                    }
                    ).coerceIn(minMiniXPx, maxMiniXPx)
                val defaultMiniYPx = (buttonYPx + (buttonSizePx - miniWindowPx) * 0.5f)
                    .coerceIn(minMiniYPx, maxMiniYPx)
                val activeMiniBiasX = liveMiniOrbHorizontalBias
                val activeMiniBiasY = liveMiniOrbVerticalBias
                val miniXPx = if (activeMiniBiasX != null) {
                    (minMiniXPx + travelMiniXPx * activeMiniBiasX).coerceIn(minMiniXPx, maxMiniXPx)
                } else {
                    defaultMiniXPx
                }
                val miniYPx = if (activeMiniBiasY != null) {
                    (minMiniYPx + travelMiniYPx * activeMiniBiasY).coerceIn(minMiniYPx, maxMiniYPx)
                } else {
                    defaultMiniYPx
                }

                val spotifyWindowDp = SECONDARY_ORB_WINDOW_DP
                val spotifyWindowPx = with(density) { spotifyWindowDp.toPx() }
                val spotifyGapPx = with(density) { 10.dp.toPx() }
                val spotifySafeMarginPx = with(density) { ORB_SAFE_EDGE_MARGIN_DP.dp.toPx() }
                val minSpotifyXPx = radialSafeInsets.leftPx + spotifySafeMarginPx
                val maxSpotifyXPx = (
                    containerWidthPx - radialSafeInsets.rightPx - spotifySafeMarginPx - spotifyWindowPx
                    ).coerceAtLeast(minSpotifyXPx)
                val minSpotifyYPx = radialSafeInsets.topPx + spotifySafeMarginPx
                val maxSpotifyYPx = (
                    containerHeightPx - radialSafeInsets.bottomPx - spotifySafeMarginPx - spotifyWindowPx
                    ).coerceAtLeast(minSpotifyYPx)
                val travelSpotifyXPx = (maxSpotifyXPx - minSpotifyXPx).coerceAtLeast(0f)
                val travelSpotifyYPx = (maxSpotifyYPx - minSpotifyYPx).coerceAtLeast(0f)
                val preferredSpotifyXPx = if (liveHorizontalBias >= 0.5f) {
                    buttonXPx + buttonSizePx + spotifyGapPx
                } else {
                    buttonXPx - spotifyWindowPx - spotifyGapPx
                }
                val fitsPreferredSide = preferredSpotifyXPx in minSpotifyXPx..maxSpotifyXPx
                val defaultSpotifyXPx = if (fitsPreferredSide) {
                    preferredSpotifyXPx
                } else {
                    (buttonXPx + (buttonSizePx - spotifyWindowPx) * 0.5f)
                        .coerceIn(minSpotifyXPx, maxSpotifyXPx)
                }
                val defaultSpotifyYPx = if (fitsPreferredSide) {
                    (buttonYPx + (buttonSizePx - spotifyWindowPx) * 0.5f)
                        .coerceIn(minSpotifyYPx, maxSpotifyYPx)
                } else {
                    (buttonYPx - spotifyWindowPx - spotifyGapPx)
                        .coerceIn(minSpotifyYPx, maxSpotifyYPx)
                }
                val activeSpotifyBiasX = liveSpotifyOrbHorizontalBias
                val activeSpotifyBiasY = liveSpotifyOrbVerticalBias
                val spotifyXPx = if (activeSpotifyBiasX != null) {
                    (minSpotifyXPx + travelSpotifyXPx * activeSpotifyBiasX).coerceIn(minSpotifyXPx, maxSpotifyXPx)
                } else {
                    defaultSpotifyXPx
                }
                val spotifyYPx = if (activeSpotifyBiasY != null) {
                    (minSpotifyYPx + travelSpotifyYPx * activeSpotifyBiasY).coerceIn(minSpotifyYPx, maxSpotifyYPx)
                } else {
                    defaultSpotifyYPx
                }

                val isPagerUserScrollEnabled = isLoopingHomePager &&
                    !isDraggingWidget &&
                    state.editingWidgetKey == null &&
                    !isMainOrbDragging &&
                    !isMiniSearchOrbDragging &&
                    !isSpotifyOrbDragging &&
                    !isRadialMenuOpen &&
                    !isBedtimeRadialMenuOpen &&
                    !isButtonMoveMode &&
                    !isSpotifyOrbMoveMode &&
                    !hasExpandedFolder &&
                    !state.isDrawerOpen &&
                    !state.isSettingsOpen &&
                    !state.isClockSettingsOpen &&
                    !state.isWallpaperStyleOpen &&
                    !state.isEdgePanelOpen &&
                    !state.isQuickSearchOpen &&
                    state.shadeStage == 0 &&
                    !emptySpaceMenuExpanded &&
                    !isManagePagesOpen &&
                    state.reorderingFolderId == null &&
                    state.expandedContactBubbleId == null &&
                    !state.isOrbNotificationBoxOpen &&
                    !isHealthPillExpanded

                HorizontalPager(
                    state = homePagerState,
                    contentPadding = PaddingValues(0.dp),
                    pageSpacing = 0.dp,
                    beyondViewportPageCount = 1,
                    userScrollEnabled = isPagerUserScrollEnabled,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_screen_pager"),
                ) { virtualIndex ->
                    val realIndex = if (homePageCount <= 1) 0
                    else ((virtualIndex % homePageCount) + homePageCount) % homePageCount
                    val page = homePages[realIndex]
                    val isHomeZero = page.id == HomePageDefaults.DEFAULT_PAGE_ID
                    val isCurrentPage = page.id == currentHomePage.id

                    val pageHeaderWidgets = remember(state.preferences.headerWidgets, page.id, homePages) {
                        state.preferences.headerWidgets.filter {
                            HomePageDefaults.resolvedPageId(it.pageId, homePages) == page.id
                        }
                    }
                    val pageFavoriteApps = remember(
                        state.favoriteApps,
                        state.preferences.favoriteAppPositions,
                        page.id,
                        homePages,
                    ) {
                        state.favoriteApps.filter { app ->
                            val rawPageId = state.preferences.favoriteAppPositions[app.componentKey]?.pageId
                            HomePageDefaults.resolvedPageId(rawPageId, homePages) == page.id
                        }
                    }
                    val pageDesktopFolders = remember(desktopFolders, page.id, homePages) {
                        desktopFolders.filter { folderUi ->
                            HomePageDefaults.resolvedPageId(folderUi.folder.pageId, homePages) == page.id
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pageOffset = (homePagerState.currentPage - virtualIndex) +
                                    homePagerState.currentPageOffsetFraction
                                val distance = abs(pageOffset).coerceIn(0f, 1f)
                                alpha = (1f - distance).coerceIn(0f, 1f)
                            }
                            .testTag("home_page_${page.id}"),
                    ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radialBgBlurDp > 0.5f) {
                            Modifier.blur(
                                radius = radialBgBlurDp.dp,
                                edgeTreatment = BlurredEdgeTreatment.Unbounded,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
            ) {
                val safeMaxWidthDp = if (constraints.hasBoundedWidth && maxWidth.value.isFinite()) {
                    maxWidth.value.coerceAtLeast(1f)
                } else {
                    360f
                }
                val safeMaxHeightDp = if (constraints.hasBoundedHeight && maxHeight.value.isFinite()) {
                    maxHeight.value.coerceAtLeast(1f)
                } else {
                    720f
                }
                val canvasMaxWidthDp = safeMaxWidthDp
                val canvasMaxHeightDp = (safeMaxHeightDp - 8f).coerceAtLeast(1f)
                val defaultSafeBottomDp = (safeMaxHeightDp - 96f).coerceAtLeast(1f)

                val showMusicCardOnPage = isHomeZero && showMusicCard
                val hasBuiltInHeaderOnPage = isHomeZero && hasBuiltInHeader

                val onReportLayoutCandidate: (HomeNotificationLayoutCandidate) -> Unit = remember {
                    { candidate ->
                        if (itemLayoutCandidates[candidate.itemId] != candidate) {
                            itemLayoutCandidates[candidate.itemId] = candidate
                        }
                    }
                }
                val notificationPushOffsets by remember {
                    derivedStateOf {
                        computeNotificationPreviewPushOffsets(
                            candidates = itemLayoutCandidates.values.toList(),
                            minVerticalGapDp = 6f,
                        )
                    }
                }

                val hoveredMergeTargetId = remember(
                    draggingWidgetId,
                    draggingWidgetCenterInRoot,
                    activeCrossPageDrag,
                    page.id,
                    currentHomePage.id,
                    pageHeaderWidgets,
                ) {
                    val crossDrag = activeCrossPageDrag
                    val srcId = crossDrag?.slot?.id ?: draggingWidgetId
                    val center = if (crossDrag != null && page.id == currentHomePage.id) {
                        Offset(
                            x = crossDrag.pointerRootPx.x - crossDrag.grabOffsetInWidgetPx.x + crossDrag.widgetWidthPx * 0.5f,
                            y = crossDrag.pointerRootPx.y - crossDrag.grabOffsetInWidgetPx.y + crossDrag.widgetHeightPx * 0.5f,
                        )
                    } else {
                        draggingWidgetCenterInRoot
                    }
                    if (srcId == null || center == null) {
                        null
                    } else {
                        pageHeaderWidgets
                            .firstOrNull { candidate ->
                                candidate.id != srcId &&
                                    candidate.resolvedPages().size < WidgetSlotConfig.MAX_HEADER_STACK_SIZE &&
                                    (widgetBoundsInRoot[candidate.id]?.contains(center) == true)
                            }
                            ?.id
                    }
                }

                var activeDragGuideXdp by remember { mutableStateOf<Float?>(null) }
                var activeDragGuideYdp by remember { mutableStateOf<Float?>(null) }
                var activeGridDragState by remember { mutableStateOf<ActiveHomeGridDragState?>(null) }
                var previousGridAligned by remember { mutableStateOf(false) }

                val snapDragPosition: (String, Float, Float, Float, Float) -> Offset = remember(
                    canvasMaxWidthDp,
                    canvasMaxHeightDp,
                    canvasMinYDp,
                ) {
                    { itemId, candidateXdp, candidateYdp, itemWidthDp, itemHeightDp ->
                        val isWidget = isHomeGridWidgetItem(itemId)
                        val isFolder = isHomeGridFolderItem(itemId)
                        if (isFolder && isFolderDropHoveringButton) {
                            previousGridAligned = false
                            activeGridDragState = null
                            activeDragGuideXdp = null
                            activeDragGuideYdp = null
                            Offset(candidateXdp, candidateYdp)
                        } else if (isWidget || isFolder) {
                            val gridSnap = snapToHomeGrid5x8(
                                candidateXdp = candidateXdp,
                                candidateYdp = candidateYdp,
                                itemWidthDp = itemWidthDp,
                                itemHeightDp = itemHeightDp,
                                canvasMaxWidthDp = canvasMaxWidthDp,
                                canvasMinYDp = canvasMinYDp,
                                canvasMaxHeightDp = canvasMaxHeightDp,
                                isWidget = isWidget,
                            )
                            if (gridSnap.isAligned && !previousGridAligned) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            previousGridAligned = gridSnap.isAligned
                            activeGridDragState = ActiveHomeGridDragState(
                                itemId = itemId,
                                isWidget = isWidget,
                                targetCol = gridSnap.targetCol,
                                targetRow = gridSnap.targetRow,
                                isAligned = gridSnap.isAligned,
                                itemWidthDp = itemWidthDp,
                                itemHeightDp = itemHeightDp,
                            )
                            activeDragGuideXdp = if (gridSnap.isAligned) {
                                if (isWidget) gridSnap.targetCol * gridSnap.cellWidthDp
                                else (gridSnap.targetCol + 0.5f) * gridSnap.cellWidthDp
                            } else {
                                null
                            }
                            activeDragGuideYdp = if (gridSnap.isAligned) {
                                if (isWidget) canvasMinYDp + gridSnap.targetRow * gridSnap.cellHeightDp
                                else canvasMinYDp + (gridSnap.targetRow + 0.5f) * gridSnap.cellHeightDp
                            } else {
                                null
                            }
                            Offset(gridSnap.snappedXdp, gridSnap.snappedYdp)
                        } else {
                            previousGridAligned = false
                            activeGridDragState = null
                            val guideToleranceDp = 6f
                            val cCenterX = candidateXdp + itemWidthDp / 2f
                            val cRight = candidateXdp + itemWidthDp
                            val cCenterY = candidateYdp + itemHeightDp / 2f
                            val cBottom = candidateYdp + itemHeightDp

                            var bestDx = guideToleranceDp + 0.01f
                            var guideX: Float? = null

                            fun checkGuideX(candidateEdge: Float, targetLine: Float) {
                                val d = abs(candidateEdge - targetLine)
                                if (d < bestDx) {
                                    bestDx = d
                                    guideX = targetLine
                                }
                            }

                            var bestDy = guideToleranceDp + 0.01f
                            var guideY: Float? = null

                            fun checkGuideY(candidateEdge: Float, targetLine: Float) {
                                val d = abs(candidateEdge - targetLine)
                                if (d < bestDy) {
                                    bestDy = d
                                    guideY = targetLine
                                }
                            }

                            checkGuideX(candidateXdp, 0f)
                            checkGuideX(cCenterX, canvasMaxWidthDp / 2f)
                            checkGuideX(cRight, canvasMaxWidthDp)
                            checkGuideY(candidateYdp, canvasMinYDp)
                            checkGuideY(candidateYdp, 0f)
                            checkGuideY(cCenterY, canvasMaxHeightDp / 2f)

                            restingBoundsByItem.forEach { (otherId, rect) ->
                                if (otherId != itemId && itemPageByKey[otherId] == page.id) {
                                    val otherCenterX = (rect.left + rect.right) / 2f
                                    val otherCenterY = (rect.top + rect.bottom) / 2f
                                    checkGuideX(candidateXdp, rect.left)
                                    checkGuideX(candidateXdp, rect.right)
                                    checkGuideX(cCenterX, otherCenterX)
                                    checkGuideX(cRight, rect.left)
                                    checkGuideX(cRight, rect.right)

                                    checkGuideY(candidateYdp, rect.top)
                                    checkGuideY(candidateYdp, rect.bottom)
                                    checkGuideY(cCenterY, otherCenterY)
                                    checkGuideY(cBottom, rect.top)
                                    checkGuideY(cBottom, rect.bottom)
                                }
                            }

                            activeDragGuideXdp = guideX
                            activeDragGuideYdp = guideY
                            Offset(candidateXdp, candidateYdp)
                        }
                    }
                }

                val onItemDragFinished: () -> Unit = remember {
                    {
                        activeDragGuideXdp = null
                        activeDragGuideYdp = null
                        activeGridDragState = null
                        previousGridAligned = false
                        draggingFolderIdForFan = null
                        isFolderDropHoveringButton = false
                    }
                }

                val onReportRestingBounds: (String, Rect) -> Unit = remember {
                    { itemId, rect ->
                        restingBoundsByItem[itemId] = rect
                    }
                }

                // Compute smart non-overlapping default positions for items without saved coordinates
                val preferredScale = state.preferences.menuIconScale
                val rowHeightDp = maxOf(48f, 30f * preferredScale + 14f)
                val rowStepDp = rowHeightDp + 6f
                var defaultCursorY = if (hasBuiltInHeaderOnPage) {
                    state.preferences.headerTopOffsetDp.coerceAtLeast(16f) + 168f
                } else {
                    24f
                }
                val highestWidgetBottom = pageHeaderWidgets
                    .maxOfOrNull { it.offsetYdp + it.effectiveHeightDp().toFloat() + 16f } ?: 0f
                if (highestWidgetBottom > defaultCursorY && highestWidgetBottom < defaultSafeBottomDp - 120f) {
                    defaultCursorY = highestWidgetBottom
                }

                val defaultMusicXdp = 0f
                val resolvedMusicXdp = state.preferences.musicPlayerOffsetXdp ?: defaultMusicXdp
                val resolvedMusicYdp = state.preferences.musicPlayerOffsetYdp ?: defaultCursorY
                    .coerceAtMost((defaultSafeBottomDp - 112f).coerceAtLeast(0f))
                    .also {
                        if (showMusicCardOnPage) defaultCursorY += 108f
                    }

                val favPositions = state.preferences.favoriteAppPositions
                val defaultFavYMap = remember(pageFavoriteApps, favPositions, defaultCursorY, rowStepDp, defaultSafeBottomDp) {
                    var cursor = defaultCursorY
                    buildMap {
                        pageFavoriteApps.forEach { app ->
                            val saved = favPositions[app.componentKey]
                            if (saved != null) {
                                put(app.componentKey, saved.yDp)
                            } else {
                                val placedY = cursor.coerceIn(0f, (defaultSafeBottomDp - rowHeightDp).coerceAtLeast(0f))
                                put(app.componentKey, placedY)
                                cursor = placedY + rowStepDp
                            }
                        }
                    }
                }
                val afterFavCursorY = remember(pageFavoriteApps, favPositions, defaultFavYMap, defaultCursorY, rowStepDp) {
                    val unpositionedLast = pageFavoriteApps.lastOrNull { it.componentKey !in favPositions }
                    if (unpositionedLast != null) {
                        (defaultFavYMap[unpositionedLast.componentKey] ?: defaultCursorY) + rowStepDp
                    } else {
                        defaultCursorY
                    }
                }
                val folderNotificationExtraDp = if (
                    state.preferences.notificationsEnabled &&
                    state.preferences.notificationPreviewPrivacy != NotificationPreviewPrivacy.DOT_ONLY
                ) {
                    if (state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL) 34f else 22f
                } else {
                    0f
                }
                val defaultFolderYMap = remember(
                    pageDesktopFolders,
                    afterFavCursorY,
                    rowStepDp,
                    state.preferences.folderSectionOffsetDp,
                    folderNotificationExtraDp,
                    defaultSafeBottomDp,
                ) {
                    val hasUnpositionedFavs = pageFavoriteApps.any { it.componentKey !in favPositions }
                    var cursor = afterFavCursorY + if (hasUnpositionedFavs) {
                        state.preferences.folderSectionOffsetDp.coerceAtLeast(8f)
                    } else {
                        0f
                    }
                    buildMap {
                        pageDesktopFolders.forEach { folderUi ->
                            val savedY = folderUi.folder.offsetYdp
                            if (savedY != null) {
                                put(folderUi.folder.id, savedY)
                            } else {
                                val extra = folderUi.unreadNotifications.size.coerceAtMost(2) * folderNotificationExtraDp
                                val itemH = rowHeightDp + extra
                                val placedY = cursor.coerceIn(0f, (defaultSafeBottomDp - itemH).coerceAtLeast(0f))
                                put(folderUi.folder.id, placedY)
                                cursor = placedY + rowStepDp + extra
                            }
                        }
                    }
                }

                val (obsidianHeaderWidgets, standardHeaderWidgets) = remember(pageHeaderWidgets) {
                    pageHeaderWidgets.partition { it.isObsidianSlot() }
                }
                val hasActiveObsidian = obsidianHeaderWidgets.any { slot ->
                    state.editingWidgetKey == "header_${slot.id}" || draggingWidgetId == slot.id
                }

                @Composable
                fun RenderHeaderWidgetSlot(slot: WidgetSlotConfig, slotCanvasMaxWidthDp: Float) {
                    val slotKey = "header_${slot.id}"
                    WidgetSlotView(
                        slot = slot,
                        widgetHost = widgetHost,
                        timeText = state.timeText,
                        dateText = state.dateText,
                        weekdayShortText = state.weekdayShortText,
                        weekdayFullText = state.weekdayFullText,
                        shortDateText = state.shortDateText,
                        ordinalDateText = state.ordinalDateText,
                        nextAlarmText = state.nextAlarmText,
                        clockStyleId = state.preferences.clockStyleId,
                        clockTimeColorMode = state.preferences.clockTimeColorMode,
                        clockOverlapLayout = state.preferences.clockOverlapLayout,
                        clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                        clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                        clockTextAlignment = state.preferences.clockTextAlignment,
                        clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                        widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                        clockGlassOpacity = state.preferences.clockGlassOpacity,
                        weatherFourDayBackgroundMode = state.preferences.weatherFourDayBackgroundMode,
                        clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                        labelFontColorArgb = state.preferences.labelFontColorArgb,
                        showClockAlarm = state.preferences.showClockAlarm,
                        showClockBattery = state.preferences.showClockBattery,
                        batteryPercent = state.batteryPercent,
                        isCharging = state.isCharging,
                        weatherState = state.weatherState,
                        useFahrenheit = state.preferences.useFahrenheit,
                        showWeatherCityName = state.preferences.showWeatherCityName,
                        fontScale = state.preferences.headerFontScale,
                        clockPrimaryFontScale = state.preferences.clockPrimaryFontScale,
                        clockSecondaryFontScale = state.preferences.clockSecondaryFontScale,
                        obsidianGlobalStyle = state.preferences.toObsidianGlobalStyle(),
                        compact = false,
                        widgetKey = slotKey,
                        isEditing = state.editingWidgetKey == slotKey,
                        isDropTargetHighlighted = hoveredMergeTargetId == slot.id,
                        isLiftedForCrossPageDrag = activeCrossPageDrag?.slot?.id == slot.id,
                        maxStackSize = WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
                        canvasMaxWidthDp = slotCanvasMaxWidthDp,
                        canvasMaxHeightDp = canvasMaxHeightDp,
                        canvasMinYDp = canvasMinYDp,
                        onSnapDragPosition = snapDragPosition,
                        onItemDragFinished = onItemDragFinished,
                        onWidgetDragStart = onWidgetDragStart,
                        onWidgetDragEnd = onWidgetDragEnd,
                        onCrossPageDragStart = { payload ->
                            val rootOrigin = latestRootBoxCoords
                                ?.takeIf { it.isAttached }
                                ?.localToRoot(Offset.Zero)
                                ?: Offset.Zero
                            val safeDensity = density.density.coerceAtLeast(0.5f)
                            val cMaxWidthDp = (containerWidthPx / safeDensity).coerceAtLeast(1f)
                            val cMaxHeightDp = ((containerHeightPx - safeTopPx - safeBottomPx) / safeDensity - 8f)
                                .coerceAtLeast(1f)
                            val resolvedSourcePageId = HomePageDefaults.resolvedPageId(payload.slot.pageId, latestHomePages)
                            activeDragTarget = ActiveDragTarget.Widget(payload.widgetKey)
                            onItemDragFinished()
                            val startDrag = ActiveCrossPageWidgetDrag(
                                slot = payload.slot,
                                widgetKey = payload.widgetKey,
                                sourcePageId = resolvedSourcePageId,
                                pointerId = payload.pointerId,
                                grabOffsetInWidgetPx = payload.grabOffsetInWidgetPx,
                                pointerRootPx = payload.initialPointerRootPx,
                                widgetWidthPx = payload.widgetWidthPx,
                                widgetHeightPx = payload.widgetHeightPx,
                                widthFraction = payload.widthFraction,
                                heightDp = payload.heightDp,
                                customHeightDp = payload.customHeightDp,
                                currentOffsetXDp = payload.startOffsetXDp,
                                currentOffsetYDp = payload.startOffsetYDp,
                                canvasMinYDp = canvasMinYDp,
                                canvasMaxWidthDp = cMaxWidthDp,
                                canvasMaxHeightDp = cMaxHeightDp,
                                canvasLeftInRootPx = rootOrigin.x,
                                canvasTopInRootPx = rootOrigin.y + safeTopPx,
                                visiblePageIndex = payload.visiblePageIndex,
                                snapshot = payload.snapshot,
                            )
                            activeCrossPageDrag = startDrag
                            activeCrossPageDragEdge = resolveCrossPageEdge(
                                pointerRootX = payload.initialPointerRootPx.x,
                                containerWidthPx = containerWidthPx,
                            )
                            true
                        },
                        onReportRestingBounds = onReportRestingBounds,
                        onEnterEditMode = { onEnterWidgetEditMode(slotKey) },
                        onExitEditMode = onExitWidgetEditMode,
                        onCommitLayout = { wf, ch, ox, oy ->
                            onUpdateHeaderWidgetLayout(slot.id, wf, ch, ox, oy)
                        },
                        onToggleStackable = { stackable ->
                            onSetHeaderWidgetStackable(slot.id, stackable)
                        },
                        onRequestAddStackPage = {
                            onRequestAddHeaderStackPage(slot.id)
                        },
                        onRemoveStackPage = { page ->
                            onRemoveHeaderStackPage(slot.id, page)
                        },
                        onDeleteWidget = {
                            onRemoveDisplayedHeaderWidget(slot, null)
                        },
                        onRemoveDisplayedPage = { displayed ->
                            onRemoveDisplayedHeaderWidget(slot, displayed)
                        },
                        onBoundsChanged = { rect ->
                            widgetBoundsInRoot[slot.id] = rect
                        },
                        onDragCenterChanged = { center ->
                            if (center == null) {
                                if (draggingWidgetId == slot.id) {
                                    draggingWidgetId = null
                                    draggingWidgetCenterInRoot = null
                                }
                            } else {
                                draggingWidgetId = slot.id
                                draggingWidgetCenterInRoot = center
                            }
                        },
                        onDragDroppedAtCenter = { center ->
                            val targetId = pageHeaderWidgets
                                .firstOrNull { candidate ->
                                    candidate.id != slot.id &&
                                        candidate.resolvedPages().size < WidgetSlotConfig.MAX_HEADER_STACK_SIZE &&
                                        (widgetBoundsInRoot[candidate.id]?.contains(center) == true)
                                }
                                ?.id
                            if (targetId != null) {
                                onMergeHeaderWidgets(targetId, slot.id)
                                true
                            } else {
                                false
                            }
                        },
                        onOpenClockSettings = { onOpenClockSettings(slot.id) },
                        onOpenPageSettings = { pageId ->
                            onOpenWidgetSettings(WidgetSettingsTarget.HeaderWidget(slot.id, pageId))
                        },
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        onObsidianModulesChange = onUpdateHeaderObsidianModules?.let { cb ->
                            { pageId, modules -> cb(slot.id, pageId, modules) }
                        },
                    )
                }

                if (obsidianHeaderWidgets.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (hasActiveObsidian) 2f else 0f),
                    ) {
                        obsidianHeaderWidgets.forEach { slot ->
                            RenderHeaderWidgetSlot(
                                slot = slot,
                                slotCanvasMaxWidthDp = canvasMaxWidthDp,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (hasActiveObsidian) 0f else 1f)
                        .onGloballyPositioned { coords ->
                            if (isCurrentPage) {
                                canvasBoundsInRoot = coords.boundsInRoot()
                            }
                        },
                ) {
                // 1) Built-in Clock / Weather Header (home_0 only)
                if (isHomeZero) {
                BuiltInHeaderCard(
                    timeText = state.timeText,
                    dateText = state.dateText,
                    weekdayShortText = state.weekdayShortText,
                    weekdayFullText = state.weekdayFullText,
                    shortDateText = state.shortDateText,
                    ordinalDateText = state.ordinalDateText,
                    nextAlarmText = state.nextAlarmText,
                    clockStyleId = state.preferences.clockStyleId,
                    clockTimeColorMode = state.preferences.clockTimeColorMode,
                    clockOverlapLayout = state.preferences.clockOverlapLayout,
                    clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                    clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                    clockTextAlignment = state.preferences.clockTextAlignment,
                    clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                    widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                    clockGlassOpacity = state.preferences.clockGlassOpacity,
                    builtInHeaderBackgroundMode = state.preferences.builtInHeaderBackgroundMode,
                    weatherFourDayBackgroundMode = state.preferences.weatherFourDayBackgroundMode,
                    clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                    labelFontColorArgb = state.preferences.labelFontColorArgb,
                    showClockAlarm = state.preferences.showClockAlarm,
                    showClockBattery = state.preferences.showClockBattery,
                    batteryPercent = state.batteryPercent,
                    isCharging = state.isCharging,
                    weatherState = state.weatherState,
                    useFahrenheit = state.preferences.useFahrenheit,
                    showWeatherCityName = state.preferences.showWeatherCityName,
                    fontScale = state.preferences.headerFontScale,
                    clockPrimaryFontScale = state.preferences.clockPrimaryFontScale,
                    clockSecondaryFontScale = state.preferences.clockSecondaryFontScale,
                    topOffsetDp = state.preferences.headerTopOffsetDp,
                    builtInOffsetXDp = state.preferences.builtInHeaderOffsetXDp,
                    builtInWidthFraction = state.preferences.builtInHeaderWidthFraction,
                    builtInStackable = state.preferences.builtInHeaderStackable,
                    builtInStackedPages = state.preferences.builtInHeaderStackedPages,
                    showBuiltInClock = state.preferences.showBuiltInClock,
                    showBuiltInWeather = state.preferences.showBuiltInWeather,
                    canvasMaxWidthDp = canvasMaxWidthDp,
                    canvasMaxHeightDp = canvasMaxHeightDp,
                    canvasMinYDp = canvasMinYDp,
                    editingWidgetKey = state.editingWidgetKey,
                    widgetHost = widgetHost,
                    onSnapDragPosition = snapDragPosition,
                    onItemDragFinished = onItemDragFinished,
                    onWidgetDragStart = onWidgetDragStart,
                    onWidgetDragEnd = onWidgetDragEnd,
                    onReportRestingBounds = onReportRestingBounds,
                    onEnterWidgetEditMode = onEnterWidgetEditMode,
                    onExitWidgetEditMode = onExitWidgetEditMode,
                    onCommitBuiltInHeaderTransform = onCommitBuiltInHeaderTransform,
                    onSetBuiltInStackable = onSetBuiltInStackable,
                    onRequestAddBuiltInStackPage = onRequestAddBuiltInStackPage,
                    onRemoveDisplayedBuiltInHeaderPage = onRemoveDisplayedBuiltInHeaderPage,
                    onOpenClockSettings = { onOpenClockSettings(null) },
                    onOpenWidgetSettings = onOpenWidgetSettings,
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                    onObsidianModulesChange = onUpdateBuiltInHeaderStackObsidianModules,
                )
                }

                // 2) Independently placed widgets (non-Obsidian)
                standardHeaderWidgets.forEach { slot ->
                    RenderHeaderWidgetSlot(
                        slot = slot,
                        slotCanvasMaxWidthDp = canvasMaxWidthDp,
                    )
                }

                // 3) Freeform Active Music Player (home_0 only)
                if (showMusicCardOnPage) {
                    FreeformMusicPlayerItem(
                        playback = state.musicPlayback,
                        musicApp = state.musicApp,
                        savedXdp = resolvedMusicXdp,
                        savedYdp = resolvedMusicYdp,
                        pushOffsetYdp = notificationPushOffsets["music_player"] ?: 0f,
                        canvasMaxWidthDp = canvasMaxWidthDp,
                        canvasMaxHeightDp = canvasMaxHeightDp,
                        canvasMinYDp = canvasMinYDp,
                        onItemDragFinished = onItemDragFinished,
                        onReportRestingBounds = onReportRestingBounds,
                        onReportLayoutCandidate = onReportLayoutCandidate,
                        onCommitPosition = onSetMusicPlayerPosition,
                        onOpenMusicApp = onOpenMusicApp,
                        onRewind15 = onMediaRewind15,
                        onPlayPause = onMediaPlayPause,
                        onFastForward15 = onMediaFastForward15,
                        onSeekTo = onMediaSeekTo,
                        onDismissOnly = onDismissMusicPlayer,
                        onStopAndClose = onStopAndCloseMusicPlayer,
                    )
                }

                val unreadMessages = state.unreadMessagesByBadgeKey
                val showFullPreview = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL

                // 5) Freeform Home Favorite Apps
                pageFavoriteApps.forEach { app ->
                    val savedPos = favPositions[app.componentKey]
                    val resolvedY = savedPos?.yDp ?: (defaultFavYMap[app.componentKey] ?: 190f)
                    val hasUnread = state.preferences.notificationsEnabled &&
                        app.badgeKey() in state.unreadBadgeKeys
                    val unreadCount = state.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                    val previewText = unreadMessages[app.badgeKey()]?.takeIf {
                        hasUnread && showFullPreview
                    }
                    FreeformHomeAppItem(
                        app = app,
                        packBitmap = state.appPackIcons[app.componentKey],
                        useMonochromeIcons = state.preferences.useMonochromeIcons,
                        customAppIconTint = rawAppIconColor,
                        labelColor = rawLabelFontColor ?: effectiveLabelColor,
                        explicitLabelColor = rawLabelFontColor,
                        secondaryLabelColor = mutedLabelColor,
                        iconScale = preferredScale,
                        isRightAligned = isRightAligned,
                        hasUnread = hasUnread,
                        unreadCount = unreadCount,
                        previewText = previewText,
                        savedXdp = savedPos?.xDp,
                        savedYdp = resolvedY,
                        pushOffsetYdp = notificationPushOffsets["fav_${app.componentKey}"] ?: 0f,
                        canvasMaxWidthDp = canvasMaxWidthDp,
                        canvasMaxHeightDp = canvasMaxHeightDp,
                        canvasMinYDp = canvasMinYDp,
                        onSnapDragPosition = snapDragPosition,
                        onItemDragFinished = onItemDragFinished,
                        onReportRestingBounds = onReportRestingBounds,
                        onReportLayoutCandidate = onReportLayoutCandidate,
                        onCommitPosition = { xDp, yDp ->
                            onSetFavoriteAppPosition(app.componentKey, xDp, yDp)
                        },
                        onClick = { onLaunchApp(app) },
                        onRenameApp = { onRenameApp(app) },
                        onChangeAppIcon = { onChangeAppIcon(app) },
                        onDismissUnread = { onDismissAlert(app.badgeKey()) },
                        onOpenAppInfo = { onOpenAppInfo(app) },
                        onRemoveFromHome = { onRemoveFavoriteApp(app) },
                        onUninstallApp = { onUninstallApp(app) },
                    )
                }

                // 6) Freeform Home Folders (each folder moves independently unless hidden or fan-only)
                if (!state.preferences.hideDesktopFolders) {
                    pageDesktopFolders.forEach { folderUi ->
                        val resolvedY = folderUi.folder.offsetYdp
                            ?: (defaultFolderYMap[folderUi.folder.id] ?: 260f)
                        FreeformHomeFolderItem(
                            folderUi = folderUi,
                            packBitmap = state.folderPackIcons[folderUi.folder.id],
                            globalFolderColorArgb = state.preferences.globalFolderColorArgb,
                            labelColor = effectiveLabelColor,
                            explicitLabelColor = rawLabelFontColor,
                            secondaryLabelColor = mutedLabelColor,
                            showFolderLabels = state.preferences.showFolderLabels,
                            showNotificationDots = state.preferences.notificationsEnabled,
                            notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
                            iconScale = preferredScale,
                            useFilledColorIcons = state.preferences.useFilledColorIcons,
                            isRightAligned = isRightAligned,
                            savedXdp = folderUi.folder.offsetXdp,
                            savedYdp = resolvedY,
                            pushOffsetYdp = notificationPushOffsets["folder_${folderUi.folder.id}"] ?: 0f,
                            canvasMaxWidthDp = canvasMaxWidthDp,
                            canvasMaxHeightDp = canvasMaxHeightDp,
                            canvasMinYDp = canvasMinYDp,
                            isGridAligned = activeGridDragState?.itemId == "folder_${folderUi.folder.id}" &&
                                activeGridDragState?.isAligned == true,
                            onSnapDragPosition = snapDragPosition,
                            onItemDragFinished = onItemDragFinished,
                            onDragMoveRootPx = { rootPos ->
                                draggingFolderIdForFan = folderUi.folder.id
                                val hovering = isPointerOverDualButton(rootPos)
                                if (hovering && !isFolderDropHoveringButton) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                isFolderDropHoveringButton = hovering
                            },
                            onDragEndToRadialFan = { rootPos ->
                                val shouldAbsorb = isPointerOverDualButton(rootPos)
                                draggingFolderIdForFan = null
                                isFolderDropHoveringButton = false
                                if (shouldAbsorb) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAbsorbFolderToRadialFan(folderUi.folder.id)
                                    true
                                } else {
                                    false
                                }
                            },
                            onReportRestingBounds = onReportRestingBounds,
                            onReportLayoutCandidate = onReportLayoutCandidate,
                            onIconPositioned = { center ->
                                folderIconCentersInRoot[folderUi.folder.id] = center
                            },
                            onCommitPosition = { xDp, yDp ->
                                onSetFolderPosition(folderUi.folder.id, xDp, yDp)
                            },
                            onToggle = { onToggleFolder(folderUi.folder.id) },
                            onLaunchNotificationApp = onLaunchApp,
                            onDismissNotification = { item -> onDismissAlert(item.app.badgeKey()) },
                            onClearFolderAlerts = { onClearFolderAlerts(folderUi.folder.id) },
                            onRequestEditFolder = { onRequestEditFolder(folderUi.folder) },
                            onRequestEditFolderApps = { onRequestEditFolderApps(folderUi.folder) },
                            onRequestReorderFolderApps = { onStartReorderFolderApps(folderUi.folder.id) },
                            onRequestAddFolderWidget = { onRequestAddFolderWidget(folderUi.folder) },
                            onRequestReplaceFolderWidget = { onRequestReplaceFolderWidget(folderUi.folder) },
                            onClearFolderWidget = { onClearFolderWidget(folderUi.folder.id) },
                            onMoveToRadialFan = { onAbsorbFolderToRadialFan(folderUi.folder.id) },
                            onDeleteFolder = { onDeleteFolder(folderUi.folder.id) },
                        )
                    }
                }

                // 7) 5x8 Grid Matrix Overlay (shown while dragging Home folders or widgets)
                val gridDrag = activeGridDragState
                if (gridDrag != null) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(19f)
                            .testTag("home_alignment_grid_overlay"),
                    ) {
                        val maxMinYPx = (size.height * 0.6f).coerceAtLeast(0f)
                        val minYPx = (canvasMinYDp * density.density).coerceIn(0f, maxMinYPx)
                        val minMaxYPx = minOf(minYPx + 80f, size.height).coerceAtLeast(minYPx)
                        val maxYPx = (canvasMaxHeightDp * density.density)
                            .coerceIn(minMaxYPx, size.height.coerceAtLeast(minMaxYPx))
                        val minGridWidthPx = minOf(80f, size.width).coerceAtLeast(1f)
                        val gridWidthPx = (canvasMaxWidthDp * density.density)
                            .coerceIn(minGridWidthPx, size.width.coerceAtLeast(minGridWidthPx))
                        val cellW = (gridWidthPx / HOME_GRID_COLUMNS.toFloat()).coerceAtLeast(1f)
                        val cellH = ((maxYPx - minYPx) / HOME_GRID_ROWS.toFloat()).coerceAtLeast(1f)

                        val lineColor = Color.White.copy(alpha = if (gridDrag.isAligned) 0.24f else 0.16f)
                        val dotColor = Color.White.copy(alpha = if (gridDrag.isAligned) 0.34f else 0.22f)
                        val highlightColor = if (gridDrag.isAligned) accentColor else Color.White

                        // Highlight target cell or spanned widget footprint
                        val spanCols = if (gridDrag.isWidget) {
                            (gridDrag.itemWidthDp * density.density / cellW).roundToInt().coerceIn(1, HOME_GRID_COLUMNS)
                        } else {
                            1
                        }
                        val spanRows = if (gridDrag.isWidget) {
                            (gridDrag.itemHeightDp * density.density / cellH).roundToInt().coerceIn(1, HOME_GRID_ROWS)
                        } else {
                            1
                        }
                        val cellLeft = gridDrag.targetCol * cellW
                        val cellTop = minYPx + gridDrag.targetRow * cellH
                        val highlightW = (cellW * spanCols)
                            .coerceAtMost((gridWidthPx - cellLeft).coerceAtLeast(1f))
                            .coerceAtLeast(1f)
                        val highlightH = (cellH * spanRows)
                            .coerceAtMost((maxYPx - cellTop).coerceAtLeast(1f))
                            .coerceAtLeast(1f)

                        drawRoundRect(
                            color = highlightColor.copy(alpha = if (gridDrag.isAligned) 0.24f else 0.08f),
                            topLeft = Offset(cellLeft + 2.dp.toPx(), cellTop + 2.dp.toPx()),
                            size = Size(
                                (highlightW - 4.dp.toPx()).coerceAtLeast(8f),
                                (highlightH - 4.dp.toPx()).coerceAtLeast(8f),
                            ),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        )
                        drawRoundRect(
                            color = highlightColor.copy(alpha = if (gridDrag.isAligned) 0.92f else 0.42f),
                            topLeft = Offset(cellLeft + 2.dp.toPx(), cellTop + 2.dp.toPx()),
                            size = Size(
                                (highlightW - 4.dp.toPx()).coerceAtLeast(8f),
                                (highlightH - 4.dp.toPx()).coerceAtLeast(8f),
                            ),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                            style = Stroke(width = if (gridDrag.isAligned) 2.dp.toPx() else 1.dp.toPx()),
                        )

                        for (c in 0..HOME_GRID_COLUMNS) {
                            val x = c * cellW
                            drawLine(
                                color = lineColor,
                                start = Offset(x, minYPx),
                                end = Offset(x, maxYPx),
                                strokeWidth = 0.85.dp.toPx(),
                            )
                        }
                        for (r in 0..HOME_GRID_ROWS) {
                            val y = minYPx + r * cellH
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, y),
                                end = Offset(gridWidthPx, y),
                                strokeWidth = 0.85.dp.toPx(),
                            )
                        }
                        val dotRadius = 2.dp.toPx()
                        for (c in 0 until HOME_GRID_COLUMNS) {
                            val cx = (c + 0.5f) * cellW
                            for (r in 0 until HOME_GRID_ROWS) {
                                val cy = minYPx + (r + 0.5f) * cellH
                                drawCircle(
                                    color = dotColor,
                                    radius = dotRadius,
                                    center = Offset(cx, cy),
                                )
                            }
                        }
                    }
                }

                // 8) Live Snap Alignment Guides (shown while dragging any item)
                if (activeDragGuideXdp != null || activeDragGuideYdp != null) {
                    val guideColor = accentColor.copy(alpha = 0.85f)
                    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(20f)
                            .testTag("home_alignment_guides"),
                    ) {
                        activeDragGuideXdp?.let { xDp ->
                            val maxGuideX = size.width.coerceAtLeast(0f)
                            val xPx = (xDp * density.density).coerceIn(0f, maxGuideX)
                            drawLine(
                                color = guideColor,
                                start = Offset(xPx, -(safeTopDp * density.density)),
                                end = Offset(xPx, size.height),
                                strokeWidth = 1.25.dp.toPx(),
                                pathEffect = dashEffect,
                            )
                        }
                        activeDragGuideYdp?.let { yDp ->
                            val minGuideY = -(safeTopDp * density.density)
                            val maxGuideY = size.height.coerceAtLeast(minGuideY)
                            val yPx = (yDp * density.density).coerceIn(minGuideY, maxGuideY)
                            drawLine(
                                color = guideColor,
                                start = Offset(0f, yPx),
                                end = Offset(size.width, yPx),
                                strokeWidth = 1.25.dp.toPx(),
                                pathEffect = dashEffect,
                            )
                        }
                    }
                }
                }
            }

            if (isHomeZero && areOrbsVisible) {
                if (showMiniBlueOrb) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = miniXPx.roundToInt(),
                                    y = miniYPx.roundToInt(),
                                )
                            }
                            .size(miniWindowDp)
                            .onGloballyPositioned { coords ->
                                val bounds = coords.boundsInRoot()
                                if (isCurrentPage) {
                                    miniSearchOrbBoundsInRoot = bounds
                                }
                                if (!bounds.isEmpty) {
                                    lastMiniSearchOrbOriginPx = bounds.center
                                }
                            },
                    ) {
                        MiniGlassSmokeOrb(
                            size = SECONDARY_ORB_SIZE_DP,
                            icon = MiniOrbIcon.SEARCH,
                            iconTint = Color.White,
                            iconSize = 22.dp,
                            contentDescription = stringResource(R.string.cd_mini_search_orb),
                            isDragging = isMiniSearchOrbDragging,
                            onClick = {
                                if (isBedtimeRadialMenuOpen) {
                                    dismissBedtimeRadialMenu()
                                } else {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenQuickSearch()
                                }
                            },
                            onDragStart = {
                                dismissBedtimeRadialMenu()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                rawMiniOrbX = miniXPx
                                rawMiniOrbY = miniYPx
                                miniOrbSnappedX = false
                                miniOrbSnappedY = false
                                if (liveMiniOrbHorizontalBias == null) {
                                    liveMiniOrbHorizontalBias = if (travelMiniXPx > 0f) {
                                        ((defaultMiniXPx - minMiniXPx) / travelMiniXPx).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                }
                                if (liveMiniOrbVerticalBias == null) {
                                    liveMiniOrbVerticalBias = if (travelMiniYPx > 0f) {
                                        ((defaultMiniYPx - minMiniYPx) / travelMiniYPx).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                }
                                isMiniSearchOrbDragging = true
                            },
                            onDragDelta = { delta ->
                                val nextRawX = (rawMiniOrbX + delta.x).coerceIn(minMiniXPx, maxMiniXPx)
                                val nextRawY = (rawMiniOrbY + delta.y).coerceIn(minMiniYPx, maxMiniYPx)
                                rawMiniOrbX = nextRawX
                                rawMiniOrbY = nextRawY
                                val snap = computeOrbCenterSnap(
                                    rawLeftPx = nextRawX,
                                    rawTopPx = nextRawY,
                                    boxSizePx = miniWindowPx,
                                    minLeftPx = minMiniXPx,
                                    maxLeftPx = maxMiniXPx,
                                    minTopPx = minMiniYPx,
                                    maxTopPx = maxMiniYPx,
                                    containerWidthPx = containerWidthPx,
                                    containerHeightPx = containerHeightPx,
                                    snapRadiusPx = snapRadiusPx,
                                )
                                if ((snap.snappedCenterX && !miniOrbSnappedX) ||
                                    (snap.snappedCenterY && !miniOrbSnappedY)
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                miniOrbSnappedX = snap.snappedCenterX
                                miniOrbSnappedY = snap.snappedCenterY
                                if (travelMiniXPx > 0f) {
                                    liveMiniOrbHorizontalBias = ((snap.leftPx - minMiniXPx) / travelMiniXPx).coerceIn(0f, 1f)
                                }
                                if (travelMiniYPx > 0f) {
                                    liveMiniOrbVerticalBias = ((snap.topPx - minMiniYPx) / travelMiniYPx).coerceIn(0f, 1f)
                                }
                            },
                            onDragEnd = {
                                val finalX = liveMiniOrbHorizontalBias
                                val finalY = liveMiniOrbVerticalBias
                                if (finalX != null && finalY != null) {
                                    onSetMiniSearchOrbPosition(finalX, finalY)
                                }
                                miniOrbSnappedX = false
                                miniOrbSnappedY = false
                                isMiniSearchOrbDragging = false
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                        )
                    }
                }

                // Amber-green Spotify orb (46.dp) — scoped to home_0 so secondary pages remain unobstructed.
                if (isBedtimeSpotifyVisible) {
                    val tapSpotifyPlaylist = paddedBedtimeSpotifySlots.getOrNull(BedtimeSpotifySwipeSlot.TAP.index)
                        ?: state.preferences.spotifySleepPlaylists.firstOrNull { it.id == effectiveDefaultSpotifyId }
                        ?: state.preferences.spotifySleepPlaylists.firstOrNull()
                    val doubleTapSpotifyPlaylist = paddedBedtimeSpotifySlots.getOrNull(BedtimeSpotifySwipeSlot.DOUBLE_TAP.index)
                    val swipeUpSpotifyPlaylist = paddedBedtimeSpotifySlots.getOrNull(BedtimeSpotifySwipeSlot.SWIPE_UP.index)
                    val swipeLeftSpotifyPlaylist = paddedBedtimeSpotifySlots.getOrNull(BedtimeSpotifySwipeSlot.SWIPE_LEFT.index)
                    val swipeDownSpotifyPlaylist = paddedBedtimeSpotifySlots.getOrNull(BedtimeSpotifySwipeSlot.SWIPE_DOWN.index)
                    val swipeRightSpotifyPlaylist = paddedBedtimeSpotifySlots.getOrNull(BedtimeSpotifySwipeSlot.SWIPE_RIGHT.index)

                    AnimatedVisibility(
                        visible = areOrbsVisible && isBedtimeSpotifyVisible,
                        enter = fadeIn(animationSpec = tween(220)),
                        exit = fadeOut(animationSpec = tween(180)),
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = spotifyXPx.roundToInt(),
                                    y = spotifyYPx.roundToInt(),
                                )
                            }
                            .size(spotifyWindowDp)
                            .onGloballyPositioned { coords ->
                                if (isCurrentPage) {
                                    bedtimeSpotifyBoundsInRoot = coords.boundsInRoot()
                                }
                            },
                    ) {
                        SpotifySmokeOrb(
                            size = SECONDARY_ORB_SIZE_DP,
                            isRadialMenuOpen = isBedtimeRadialMenuOpen,
                            hasDoubleTapAction = doubleTapSpotifyPlaylist != null,
                            isMoveMode = isSpotifyOrbMoveMode,
                            hapticFeedbackEnabled = state.preferences.actionButtonHapticEnabled,
                            sharedHapticController = radialHapticController,
                            onTap = {
                                if (tapSpotifyPlaylist != null) {
                                    onPlayBedtimeSpotifyPlaylist(tapSpotifyPlaylist)
                                } else {
                                    onQuickTapBedtimeSpotify()
                                }
                            },
                            onDoubleTap = {
                                if (doubleTapSpotifyPlaylist != null) {
                                    onPlayBedtimeSpotifyPlaylist(doubleTapSpotifyPlaylist)
                                }
                            },
                            onSwipeUp = {
                                if (swipeUpSpotifyPlaylist != null) {
                                    onPlayBedtimeSpotifyPlaylist(swipeUpSpotifyPlaylist)
                                }
                            },
                            onSwipeLeft = {
                                if (swipeLeftSpotifyPlaylist != null) {
                                    onPlayBedtimeSpotifyPlaylist(swipeLeftSpotifyPlaylist)
                                }
                            },
                            onSwipeDown = {
                                if (swipeDownSpotifyPlaylist != null) {
                                    onPlayBedtimeSpotifyPlaylist(swipeDownSpotifyPlaylist)
                                }
                            },
                            onSwipeRight = {
                                if (swipeRightSpotifyPlaylist != null) {
                                    onPlayBedtimeSpotifyPlaylist(swipeRightSpotifyPlaylist)
                                }
                            },
                            onRadialStart = { originPx ->
                                isButtonSettingsMenuExpanded = false
                                isSpotifySettingsMenuExpanded = false
                                emptySpaceMenuExpanded = false
                                isRadialMenuOpen = false
                                isRadialNotificationBoxInteractive = false
                                radialGestureState = RadialFanGestureState()
                                radialClearAllPillBounds = null
                                bedtimeRadialOriginInRoot = if (originPx != Offset.Zero) {
                                    originPx
                                } else {
                                    bedtimeSpotifyBoundsInRoot.center
                                }
                                activeBedtimeRadialSlotId = null
                                isBedtimeRadialCancelled = false
                                isBedtimeRadialMenuOpen = true
                            },
                            onRadialMove = { pointerRootPx ->
                                val screenW = homeScreenSizePx.width.toFloat().coerceAtLeast(1f)
                                val screenH = homeScreenSizePx.height.toFloat().coerceAtLeast(1f)
                                val fanLayout = computeOrbRadialFanLayout(
                                    originPx = bedtimeRadialOriginInRoot,
                                    screenWidthPx = screenW,
                                    screenHeightPx = screenH,
                                    density = density.density,
                                    entryIds = bedtimeSpotifyEntryIds,
                                    safeInsets = radialSafeInsets,
                                    minSafeMarginDp = ORB_SAFE_EDGE_MARGIN_DP,
                                )
                                val distFromOrigin = (pointerRootPx - bedtimeRadialOriginInRoot).getDistance()
                                val prevSlot = activeBedtimeRadialSlotId
                                val nextSlot = hitTestOrbRadialFanSlot(fanLayout, pointerRootPx)?.entryId
                                if (nextSlot != prevSlot) {
                                    activeBedtimeRadialSlotId = nextSlot
                                    isBedtimeRadialCancelled = nextSlot == null
                                    if (nextSlot != null) {
                                        radialHapticController.triggerLevel1ScrollSnap(
                                            enabled = state.preferences.actionButtonHapticEnabled,
                                        )
                                    } else {
                                        radialHapticController.triggerLevel2ScrollTick(
                                            hapticEnabled = state.preferences.actionButtonHapticEnabled,
                                        )
                                    }
                                } else if (nextSlot == null &&
                                    !isBedtimeRadialCancelled &&
                                    distFromOrigin >= fanLayout.arcLayout.innerDeadzonePx
                                ) {
                                    isBedtimeRadialCancelled = true
                                }
                            },
                            onRadialEnd = { committed ->
                                val selectedItem = if (committed && !isBedtimeRadialCancelled) {
                                    bedtimeSpotifySlotItems.firstOrNull {
                                        it.slotId == activeBedtimeRadialSlotId
                                    }
                                } else {
                                    null
                                }
                                dismissBedtimeRadialMenu()
                                if (selectedItem != null) {
                                    when (selectedItem) {
                                        is OrbRadialSlotItem.SettingsSlot -> {
                                            isSpotifySettingsMenuExpanded = true
                                        }
                                        is OrbRadialSlotItem.PlaylistSlot -> {
                                            val playlist = selectedItem.playlist
                                            if (playlist != null) {
                                                onPlayBedtimeSpotifyPlaylist(playlist)
                                            } else {
                                                onOpenBedtimeSpotifySettings()
                                            }
                                        }
                                        is OrbRadialSlotItem.AppSlot -> Unit
                                    }
                                }
                            },
                            onRepositionDeltaOffsetPx = { dragAmount ->
                                val nextRawX = (rawSpotifyOrbX + dragAmount.x).coerceIn(minSpotifyXPx, maxSpotifyXPx)
                                val nextRawY = (rawSpotifyOrbY + dragAmount.y).coerceIn(minSpotifyYPx, maxSpotifyYPx)
                                rawSpotifyOrbX = nextRawX
                                rawSpotifyOrbY = nextRawY
                                val snap = computeOrbCenterSnap(
                                    rawLeftPx = nextRawX,
                                    rawTopPx = nextRawY,
                                    boxSizePx = spotifyWindowPx,
                                    minLeftPx = minSpotifyXPx,
                                    maxLeftPx = maxSpotifyXPx,
                                    minTopPx = minSpotifyYPx,
                                    maxTopPx = maxSpotifyYPx,
                                    containerWidthPx = containerWidthPx,
                                    containerHeightPx = containerHeightPx,
                                    snapRadiusPx = snapRadiusPx,
                                )
                                if ((snap.snappedCenterX && !spotifyOrbSnappedX) ||
                                    (snap.snappedCenterY && !spotifyOrbSnappedY)
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                spotifyOrbSnappedX = snap.snappedCenterX
                                spotifyOrbSnappedY = snap.snappedCenterY
                                if (travelSpotifyXPx > 0f) {
                                    liveSpotifyOrbHorizontalBias = ((snap.leftPx - minSpotifyXPx) / travelSpotifyXPx).coerceIn(0f, 1f)
                                }
                                if (travelSpotifyYPx > 0f) {
                                    liveSpotifyOrbVerticalBias = ((snap.topPx - minSpotifyYPx) / travelSpotifyYPx).coerceIn(0f, 1f)
                                }
                            },
                            onRepositionDraggingChanged = { dragging ->
                                if (dragging) {
                                    rawSpotifyOrbX = spotifyXPx
                                    rawSpotifyOrbY = spotifyYPx
                                    spotifyOrbSnappedX = false
                                    spotifyOrbSnappedY = false
                                    if (liveSpotifyOrbHorizontalBias == null) {
                                        liveSpotifyOrbHorizontalBias = if (travelSpotifyXPx > 0f) {
                                            ((defaultSpotifyXPx - minSpotifyXPx) / travelSpotifyXPx).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }
                                    }
                                    if (liveSpotifyOrbVerticalBias == null) {
                                        liveSpotifyOrbVerticalBias = if (travelSpotifyYPx > 0f) {
                                            ((defaultSpotifyYPx - minSpotifyYPx) / travelSpotifyYPx).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }
                                    }
                                    isSpotifyOrbDragging = true
                                } else {
                                    isSpotifyOrbDragging = false
                                    spotifyOrbSnappedX = false
                                    spotifyOrbSnappedY = false
                                }
                            },
                            onRepositionDragEnd = {
                                val finalX = liveSpotifyOrbHorizontalBias
                                val finalY = liveSpotifyOrbVerticalBias
                                if (finalX != null && finalY != null) {
                                    onSetBedtimeSpotifyOrbPosition(finalX, finalY)
                                }
                            },
                            onConfirmMoveMode = {
                                val finalX = liveSpotifyOrbHorizontalBias
                                val finalY = liveSpotifyOrbVerticalBias
                                if (finalX != null && finalY != null) {
                                    onSetBedtimeSpotifyOrbPosition(finalX, finalY)
                                }
                                isSpotifyOrbDragging = false
                                spotifyOrbSnappedX = false
                                spotifyOrbSnappedY = false
                                isSpotifyOrbMoveMode = false
                            },
                        )
                    }
                }
            }

            if (isHomeZero && isMessageBubbleBoxVisible && smokeBoxOvercastScrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VeilOvercastBackdropTint.copy(alpha = smokeBoxOvercastScrimAlpha))
                        .testTag("smoke_box_overcast_scrim"),
                )
            }

            if (isHomeZero && showQuickReplyBubbles) {
                QuickReplyContactBubblesOverlay(
                    bubbles = activeQuickReplyBubbles,
                    expandedBubbleId = state.expandedContactBubbleId,
                    attachmentsByThreadId = state.bubbleReplyAttachments,
                    anchorXFraction = state.preferences.quickReplyAnchorXFraction,
                    anchorYFraction = state.preferences.quickReplyAnchorYFraction,
                    onTapBubble = onTapContactBubble,
                    onCollapseBubble = onCollapseContactBubble,
                    onSwipeLeftBubble = onSwipeLeftContactBubble,
                    onSwipeRightBubble = onSwipeRightContactBubble,
                    onPersistAnchorPosition = onPersistContactBubbleAnchor,
                    onLaunchAttachmentPicker = onLaunchContactBubbleAttachment,
                    onClearAttachment = onClearContactBubbleAttachment,
                    onLaunchVoiceInput = onLaunchContactBubbleVoice,
                    pendingSpeechInsertion = pendingContactBubbleSpeechInsertion,
                    onConsumeSpeechInsertion = onConsumeContactBubbleSpeechInsertion,
                    onSendReply = onSendContactBubbleReply,
                    onOpenConversation = onOpenContactBubbleConversation,
                    onOverlayBoundsChanged = { bounds ->
                        if (isCurrentPage) {
                            quickReplyBoundsInRoot = bounds
                        }
                    },
                    orbOriginInRootPx = dualButtonBoundsInRoot.center,
                    onCardExited = {
                        if (state.expandedContactBubbleId == null) {
                            isQuickReplyCardExiting = false
                            heldQuickReplyBubblesForExit = emptyList()
                        }
                    },
                )
            }
                    }
                }

            val radialEntryIds = remember(radialFanFolders) {
                buildList {
                    add(RADIAL_BUTTON_SETTINGS_ID)
                    radialFanFolders.forEach { add("folder_${it.folder.id}") }
                }
            }
            val allAppsList = remember(state.appsLoadState) {
                when (val load = state.appsLoadState) {
                    is AppsLoadState.Ready -> load.apps
                    AppsLoadState.Loading -> emptyList()
                }
            }
            val allAppsByComponentKey = remember(allAppsList) {
                allAppsList.associateBy { it.componentKey }
            }
            val allAppsByPackageName = remember(allAppsList) {
                allAppsList.associateBy { it.packageName }
            }
            val deviceContactsByKey = remember(state.deviceContacts) {
                state.deviceContacts.associateBy { it.lookupKey }
            }
            val allRadialNotifications = remember(state.radialFanNotificationsByFolderId) {
                state.radialFanNotificationsByFolderId.values.flatten().distinctBy { it.sbnKey }
            }
            val subArcModelsByFolderId = remember(
                radialFanFolders,
                state.radialFanNotificationsByFolderId,
                allAppsByComponentKey,
                allAppsByPackageName,
                deviceContactsByKey,
                state.pinnedContactThreadsByKey,
                allRadialNotifications,
                state.preferences.notificationsEnabled,
            ) {
                radialFanFolders.associate { folderUi ->
                    folderUi.folder.id to resolveFolderSubArcModel(
                        folderUi = folderUi,
                        folderNotifications = state.radialFanNotificationsByFolderId[folderUi.folder.id].orEmpty(),
                        allAppsByComponentKey = allAppsByComponentKey,
                        allAppsByPackageName = allAppsByPackageName,
                        deviceContactsByKey = deviceContactsByKey,
                        pinnedContactThreadsByKey = state.pinnedContactThreadsByKey,
                        allRadialNotifications = allRadialNotifications,
                        showNotificationDots = state.preferences.notificationsEnabled,
                    )
                }
            }
            val radialFolderNotificationCounts = remember(
                state.radialFanNotificationsByFolderId,
                subArcModelsByFolderId,
                state.preferences.notificationsEnabled,
            ) {
                if (state.preferences.notificationsEnabled) {
                    radialFanFolders.associate { folderUi ->
                        val folderId = folderUi.folder.id
                        val baseCount = state.radialFanNotificationsByFolderId[folderId]?.size ?: 0
                        val pinnedContactCount = subArcModelsByFolderId[folderId]
                            ?.pinnedSlots
                            ?.filterIsInstance<SubArcSlot.PinnedContact>()
                            ?.sumOf { it.activeThread?.unreadCount ?: 0 }
                            ?: 0
                        folderId to (baseCount + pinnedContactCount)
                    }.filterValues { it > 0 }
                } else {
                    emptyMap()
                }
            }

            LaunchedEffect(
                isRadialMenuOpen,
                isRadialNotificationBoxInteractive,
                radialGestureState.activeSlotId,
                radialGestureState.activeSubSlotId,
                subArcModelsByFolderId,
            ) {
                if (isRadialMenuOpen && isRadialNotificationBoxInteractive) {
                    val activeFolderId = radialGestureState.activeSlotId
                        ?.takeIf { it.startsWith("folder_") }
                        ?.removePrefix("folder_")
                    val activeSubModel = activeFolderId?.let { subArcModelsByFolderId[it] }
                    val boxModel = resolveSubSlotNotificationBoxModel(
                        subArcModel = activeSubModel,
                        subSlotId = radialGestureState.activeSubSlotId,
                    )
                    if (boxModel == null || boxModel.displayedNotifications.isEmpty()) {
                        isRadialMenuOpen = false
                        isRadialNotificationBoxInteractive = false
                        radialGestureState = RadialFanGestureState()
                        radialClearAllPillBounds = null
                    }
                }
            }

            RadialFolderMenuOverlay(
                visible = isRadialMenuOpen,
                originInRootPx = radialOriginInRoot,
                screenSizePx = homeScreenSizePx.width.toFloat() to homeScreenSizePx.height.toFloat(),
                folders = radialFanFolders,
                folderPackIcons = state.folderPackIcons,
                activeSlotId = radialGestureState.activeSlotId,
                showNotificationDots = state.preferences.notificationsEnabled,
                globalFolderColorArgb = state.preferences.globalFolderColorArgb,
                menuIconScale = state.preferences.menuIconScale,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
                useVeilGlassIcons = state.preferences.useVeilGlassIcons,
                folderNotificationsByFolderId = state.radialFanNotificationsByFolderId,
                isStackScrollLocked = radialGestureState.isStackScrollLocked,
                highlightedNotificationIndex = radialGestureState.highlightedNotificationIndex,
                isClearAllArmed = radialGestureState.isClearAllArmed,
                notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
                appPackIcons = state.appPackIcons,
                subArcModelsByFolderId = subArcModelsByFolderId,
                activeSubSlotId = radialGestureState.activeSubSlotId,
                isNotificationBoxOpen = radialGestureState.isNotificationBoxOpen,
                isInteractiveNotificationBox = isRadialNotificationBoxInteractive,
                notificationBoxSelection = radialGestureState.notificationBoxSelection,
                isClearAutoPreSelected = radialGestureState.isClearAutoPreSelected,
                clearPreSelectEnteredAtMs = radialGestureState.clearPreSelectEnteredAtMs,
                gestureTier = radialGestureState.tier,
                radialTierSlideDistanceDp = state.preferences.radialTierSlideDistanceDp,
                onClearLockInReadyHaptic = {
                    radialHapticController.triggerLevel2ScrollTick(
                        hapticEnabled = state.preferences.actionButtonHapticEnabled,
                    )
                },
                onClearAllPillBoundsChanged = { radialClearAllPillBounds = it },
                onClearAllNotifications = {
                    isRadialMenuOpen = false
                    isRadialNotificationBoxInteractive = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    radialHapticController.triggerLevel1ScrollSnap(
                        enabled = state.preferences.actionButtonHapticEnabled,
                    )
                    onClearRadialFanNotifications()
                },
                onOpenNotification = { item ->
                    isRadialMenuOpen = false
                    isRadialNotificationBoxInteractive = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    radialHapticController.triggerLevel1ScrollSnap(
                        enabled = state.preferences.actionButtonHapticEnabled,
                    )
                    onOpenRadialFanNotification(item)
                },
                onLaunchPinnedApp = { app ->
                    isRadialMenuOpen = false
                    isRadialNotificationBoxInteractive = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    radialHapticController.triggerLevel1ScrollSnap(
                        enabled = state.preferences.actionButtonHapticEnabled,
                    )
                    onLaunchApp(app)
                },
                onOpenPinnedContactQuickReply = { quickSlot ->
                    isRadialMenuOpen = false
                    isRadialNotificationBoxInteractive = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    radialHapticController.triggerLevel1ScrollSnap(
                        enabled = state.preferences.actionButtonHapticEnabled,
                    )
                    onOpenPinnedContactQuickReply(quickSlot)
                },
                onClearRadialAlertItems = { items ->
                    isRadialMenuOpen = false
                    isRadialNotificationBoxInteractive = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    radialHapticController.triggerLevel1ScrollSnap(
                        enabled = state.preferences.actionButtonHapticEnabled,
                    )
                    onClearRadialFanAlertItems(items)
                },
                onDismissNotificationItems = { items ->
                    radialHapticController.triggerLevel2ScrollTick(
                        hapticEnabled = state.preferences.actionButtonHapticEnabled,
                    )
                    onClearRadialFanAlertItems(items)
                },
                onOpenAdaptiveNotificationBubble = { _ ->
                    val activeFolderId = radialGestureState.activeSlotId
                        ?.takeIf { it.startsWith("folder_") }
                        ?.removePrefix("folder_")
                    val activeSubModel = activeFolderId?.let { subArcModelsByFolderId[it] }
                    val boxModel = resolveSubSlotNotificationBoxModel(
                        subArcModel = activeSubModel,
                        subSlotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
                    )
                    if (boxModel != null && boxModel.displayedNotifications.isNotEmpty()) {
                        isRadialNotificationBoxInteractive = true
                        radialGestureState = radialGestureState.copy(
                            tier = RadialFanTier.LEVEL_3_NOTIFICATION_BOX,
                            activeSubSlotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
                            isNotificationBoxOpen = true,
                            notificationBoxSelection = boxModel.defaultSelection,
                            isClearAutoPreSelected = false,
                        )
                    }
                },
                onDismissInteractiveNotificationBox = {
                    isRadialMenuOpen = false
                    isRadialNotificationBoxInteractive = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                },
                safeInsets = radialSafeInsets,
            )



            OrbRadialFanOverlay(
                visible = isBedtimeRadialMenuOpen,
                originInRootPx = bedtimeRadialOriginInRoot,
                screenSizePx = homeScreenSizePx.width.toFloat() to homeScreenSizePx.height.toFloat(),
                items = bedtimeSpotifySlotItems,
                activeSlotId = activeBedtimeRadialSlotId,
                isCancelled = isBedtimeRadialCancelled,
                safeInsets = radialSafeInsets,
                surfaceOpacity = state.preferences.folderPopupOpacity,
                onSelectItem = { item ->
                    when (item) {
                        is OrbRadialSlotItem.SettingsSlot -> {
                            dismissBedtimeRadialMenu()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            isSpotifySettingsMenuExpanded = true
                        }
                        is OrbRadialSlotItem.PlaylistSlot -> {
                            dismissBedtimeRadialMenu()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val playlist = item.playlist
                            if (playlist != null) {
                                onPlayBedtimeSpotifyPlaylist(playlist)
                            } else {
                                onOpenBedtimeSpotifySettings()
                            }
                        }
                        is OrbRadialSlotItem.AppSlot -> dismissBedtimeRadialMenu()
                    }
                },
                onDismiss = dismissBedtimeRadialMenu,
            )

            if (!isMessageBubbleBoxVisible && smokeBoxOvercastScrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VeilOvercastBackdropTint.copy(alpha = smokeBoxOvercastScrimAlpha))
                        .testTag("smoke_box_overcast_scrim"),
                )
            }

            // Pinned 5-way radial action button remains visible across all homescreen pages.
            if (areOrbsVisible) {
                val activeDraggedOrb: DraggedOrbKind? = when {
                    isMainOrbDragging -> DraggedOrbKind.MAIN
                    isMiniSearchOrbDragging && showMiniBlueOrb && currentHomePage.id == HomePageDefaults.DEFAULT_PAGE_ID -> DraggedOrbKind.MINI_SEARCH
                    isSpotifyOrbDragging && isBedtimeSpotifyVisible && currentHomePage.id == HomePageDefaults.DEFAULT_PAGE_ID -> DraggedOrbKind.SPOTIFY
                    else -> null
                }

                if (activeDraggedOrb != null) {
                    val mainRect = computeCenteredVisualOrbRect(
                        boxLeftPx = buttonXPx,
                        boxTopPx = buttonYPx,
                        boxSizePx = buttonSizePx,
                        visualSizePx = mainDomeSizePx,
                    )
                    val miniRect = computeCenteredVisualOrbRect(
                        boxLeftPx = miniXPx,
                        boxTopPx = miniYPx,
                        boxSizePx = miniWindowPx,
                        visualSizePx = secondaryOrbVisualSizePx,
                    )
                    val spotifyRect = computeCenteredVisualOrbRect(
                        boxLeftPx = spotifyXPx,
                        boxTopPx = spotifyYPx,
                        boxSizePx = spotifyWindowPx,
                        visualSizePx = secondaryOrbVisualSizePx,
                    )
                    val draggedRect = when (activeDraggedOrb) {
                        DraggedOrbKind.MAIN -> mainRect
                        DraggedOrbKind.MINI_SEARCH -> miniRect
                        DraggedOrbKind.SPOTIFY -> spotifyRect
                    }
                    val isOnHomeZero = currentHomePage.id == HomePageDefaults.DEFAULT_PAGE_ID
                    val otherRects = buildList {
                        if (activeDraggedOrb != DraggedOrbKind.MAIN) add(mainRect)
                        if (isOnHomeZero && activeDraggedOrb != DraggedOrbKind.MINI_SEARCH && showMiniBlueOrb) add(miniRect)
                        if (isOnHomeZero && activeDraggedOrb != DraggedOrbKind.SPOTIFY && isBedtimeSpotifyVisible) add(spotifyRect)
                    }
                    val snappedX = when (activeDraggedOrb) {
                        DraggedOrbKind.MAIN -> mainOrbSnappedX
                        DraggedOrbKind.MINI_SEARCH -> miniOrbSnappedX
                        DraggedOrbKind.SPOTIFY -> spotifyOrbSnappedX
                    }
                    val snappedY = when (activeDraggedOrb) {
                        DraggedOrbKind.MAIN -> mainOrbSnappedY
                        DraggedOrbKind.MINI_SEARCH -> miniOrbSnappedY
                        DraggedOrbKind.SPOTIFY -> spotifyOrbSnappedY
                    }
                    OrbAlignmentGuidesOverlay(
                        draggedRect = draggedRect,
                        otherRects = otherRects,
                        snappedCenterX = snappedX,
                        snappedCenterY = snappedY,
                    )
                }

                DualActionButton(
                    primaryApp = state.primaryButtonApp,
                    doubleTapApp = state.doubleTapButtonApp,
                    swipeUpApp = state.secondaryButtonApp,
                    swipeLeftApp = state.swipeLeftButtonApp,
                    swipeDownApp = state.swipeDownButtonApp,
                    swipeRightApp = state.swipeRightButtonApp,
                    appPackIcons = state.appPackIcons,
                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                    isMoveMode = isButtonMoveMode,
                    isDropTargetHovering = isFolderDropHoveringButton,
                    hapticFeedbackEnabled = state.preferences.actionButtonHapticEnabled,
                    sharedHapticController = radialHapticController,
                    hasActiveNotifications = state.hasAnyActiveNotification,
                    onTapLaunch = {
                        if (isBedtimeRadialMenuOpen) {
                            dismissBedtimeRadialMenu()
                        } else {
                            onTapDualButton()
                        }
                    },
                    onDoubleTapLaunch = {
                        dismissBedtimeRadialMenu()
                        onDoubleTapDualButton()
                    },
                    onSwipeUpLaunch = {
                        dismissBedtimeRadialMenu()
                        onSwipeUpButton()
                    },
                    onSwipeLeftLaunch = {
                        dismissBedtimeRadialMenu()
                        onSwipeLeftButton()
                    },
                    onSwipeDownLaunch = {
                        dismissBedtimeRadialMenu()
                        onSwipeDownButton()
                    },
                    onSwipeRightLaunch = {
                        dismissBedtimeRadialMenu()
                        onSwipeRightButton()
                    },
                    onRadialStart = { originPx ->
                        VeilNotificationListener.ensureBoundAndSynced(homeContext)
                        onCloseOrbNotificationBox()
                        isButtonSettingsMenuExpanded = false
                        isSpotifySettingsMenuExpanded = false
                        emptySpaceMenuExpanded = false
                        dismissBedtimeRadialMenu()
                        isRadialNotificationBoxInteractive = false
                        radialOriginInRoot = if (originPx != Offset.Zero) originPx else dualButtonBoundsInRoot.center
                        radialGestureState = RadialFanGestureState()
                        radialClearAllPillBounds = null
                        isRadialMenuOpen = true
                    },
                    onRadialMove = { pointerRootPx ->
                        val screenW = homeScreenSizePx.width.toFloat().coerceAtLeast(1f)
                        val screenH = homeScreenSizePx.height.toFloat().coerceAtLeast(1f)
                        val layout = computeRadialArcLayout(
                            originPx = radialOriginInRoot,
                            screenWidthPx = screenW,
                            screenHeightPx = screenH,
                            density = density.density,
                            entryIds = radialEntryIds,
                            safeInsets = radialSafeInsets,
                            iconScale = state.preferences.menuIconScale,
                        )
                        val prevState = radialGestureState
                        val subArcLayouts = layout.slots.mapNotNull { slot ->
                            if (!slot.entryId.startsWith("folder_")) return@mapNotNull null
                            val fId = slot.entryId.removePrefix("folder_")
                            val model = subArcModelsByFolderId[fId] ?: return@mapNotNull null
                            if (model.allSlots.isEmpty()) return@mapNotNull null
                            fId to computeRadialSubArcLayout(
                                primaryLayout = layout,
                                folderSlot = slot,
                                subArcModel = model,
                                screenWidthPx = screenW,
                                screenHeightPx = screenH,
                                density = density.density,
                                safeInsets = radialSafeInsets,
                                iconScale = state.preferences.menuIconScale,
                            )
                        }.toMap()
                        val nextState = stepRadialFanGesture(
                            current = prevState,
                            layout = layout,
                            pointerPx = pointerRootPx,
                            density = density.density,
                            folderNotificationCounts = radialFolderNotificationCounts,
                            clearAllPillBoundsPx = radialClearAllPillBounds,
                            subArcLayouts = subArcLayouts,
                            subArcModels = subArcModelsByFolderId,
                            nowMs = SystemClock.uptimeMillis(),
                            radialTierSlideDistanceDp = state.preferences.radialTierSlideDistanceDp,
                        )
                        radialGestureState = nextState
                        val prevInSubArc = prevState.tier == RadialFanTier.LEVEL_2_SUB_ARC ||
                            prevState.tier == RadialFanTier.LEVEL_3_NOTIFICATION_BOX
                        val nextInSubArc = nextState.tier == RadialFanTier.LEVEL_2_SUB_ARC ||
                            nextState.tier == RadialFanTier.LEVEL_3_NOTIFICATION_BOX
                        val level2HorizontalIconChanged =
                            prevInSubArc &&
                                nextInSubArc &&
                                nextState.activeSubSlotId != prevState.activeSubSlotId &&
                                nextState.activeSubSlotId != null
                        val level3SelectionChanged =
                            prevState.tier == RadialFanTier.LEVEL_3_NOTIFICATION_BOX &&
                                nextState.tier == RadialFanTier.LEVEL_3_NOTIFICATION_BOX &&
                                nextState.activeSubSlotId == prevState.activeSubSlotId &&
                                nextState.notificationBoxSelection != prevState.notificationBoxSelection &&
                                nextState.notificationBoxSelection != null
                        val level1OrTierChanged =
                            (prevInSubArc != nextInSubArc && nextState.tier != RadialFanTier.CANCELLED) ||
                                (nextState.tier == RadialFanTier.LEVEL_1_FOLDERS &&
                                    nextState.activeSlotId != prevState.activeSlotId &&
                                    nextState.activeSlotId != null) ||
                                (nextState.isStackScrollLocked != prevState.isStackScrollLocked && nextState.isStackScrollLocked) ||
                                (nextState.highlightedNotificationIndex != prevState.highlightedNotificationIndex && nextState.highlightedNotificationIndex != null) ||
                                (nextState.isClearAllArmed != prevState.isClearAllArmed && nextState.isClearAllArmed)

                        when {
                            level2HorizontalIconChanged -> {
                                radialHapticController.triggerLevel2ScrollTick(
                                    hapticEnabled = state.preferences.actionButtonHapticEnabled,
                                )
                            }
                            level3SelectionChanged -> {
                                radialHapticController.triggerLevel2ScrollTick(
                                    hapticEnabled = state.preferences.actionButtonHapticEnabled,
                                )
                            }
                            level1OrTierChanged -> {
                                radialHapticController.triggerLevel1ScrollSnap(
                                    enabled = state.preferences.actionButtonHapticEnabled,
                                )
                            }
                        }
                    },
                    onRadialEnd = radialEnd@{ committed ->
                        val finalGesture = radialGestureState
                        val commitNowMs = SystemClock.uptimeMillis()
                        val activeFolderId = finalGesture.activeSlotId
                            ?.takeIf { it.startsWith("folder_") }
                            ?.removePrefix("folder_")
                        val activeSubModel = activeFolderId?.let { subArcModelsByFolderId[it] }

                        // Keep the notification box open in interactive thumb-scroll / tap / swipe mode
                        // when the user opens the 5th notification bubble or releases before clear-grace lock-in.
                        val releasedOnAdaptiveBubble = committed &&
                            finalGesture.tier != RadialFanTier.CANCELLED &&
                            !finalGesture.isNotificationBoxOpen &&
                            finalGesture.activeSubSlotId == RADIAL_ADAPTIVE_NOTIF_SLOT_ID &&
                            activeSubModel?.adaptiveNotificationSlot?.notifications?.isNotEmpty() == true
                        val releasedInBoxBeforeClearGrace = committed &&
                            finalGesture.tier != RadialFanTier.CANCELLED &&
                            finalGesture.isNotificationBoxOpen &&
                            activeSubModel != null &&
                            finalGesture.notificationBoxSelection == NotificationBoxSelection.ClearAllButton &&
                            !canCommitClearNotifications(finalGesture, commitNowMs)

                        if (releasedOnAdaptiveBubble) {
                            val folderName = radialFanFolders
                                .firstOrNull { it.folder.id == activeFolderId }
                                ?.folder?.name.orEmpty()
                            val boxModel = resolveSubSlotNotificationBoxModel(
                                subArcModel = activeSubModel,
                                subSlotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
                                folderName = folderName,
                            )
                            if (boxModel != null && boxModel.displayedNotifications.isNotEmpty()) {
                                isRadialMenuOpen = true
                                isRadialNotificationBoxInteractive = true
                                radialGestureState = finalGesture.copy(
                                    tier = RadialFanTier.LEVEL_3_NOTIFICATION_BOX,
                                    activeSubSlotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
                                    isNotificationBoxOpen = true,
                                    notificationBoxSelection = boxModel.defaultSelection,
                                    isClearAutoPreSelected = false,
                                )
                                radialClearAllPillBounds = null
                                return@radialEnd
                            }
                        } else if (releasedInBoxBeforeClearGrace) {
                            isRadialMenuOpen = true
                            isRadialNotificationBoxInteractive = true
                            radialGestureState = finalGesture.copy(
                                isClearAutoPreSelected = false,
                            )
                            radialClearAllPillBounds = null
                            return@radialEnd
                        }

                        isRadialMenuOpen = false
                        isRadialNotificationBoxInteractive = false
                        radialGestureState = RadialFanGestureState()
                        radialClearAllPillBounds = null
                        if (committed && finalGesture.tier != RadialFanTier.CANCELLED) {
                            when {
                                finalGesture.isNotificationBoxOpen && activeSubModel != null -> {
                                    val folderName = radialFanFolders
                                        .firstOrNull { it.folder.id == activeFolderId }
                                        ?.folder?.name.orEmpty()
                                    val boxModel = resolveSubSlotNotificationBoxModel(
                                        subArcModel = activeSubModel,
                                        subSlotId = finalGesture.activeSubSlotId,
                                        folderName = folderName,
                                    )
                                    val selection = finalGesture.notificationBoxSelection
                                        ?: boxModel?.defaultSelection
                                    if (boxModel != null && selection != null) {
                                        when (selection) {
                                            is NotificationBoxSelection.NotificationRow -> {
                                                val item = boxModel.displayedNotifications.getOrNull(selection.index)
                                                if (item != null) {
                                                    onOpenRadialFanNotification(item)
                                                }
                                            }
                                            NotificationBoxSelection.ClearAllButton -> {
                                                if (canCommitClearNotifications(finalGesture, commitNowMs)) {
                                                    onClearRadialFanAlertItems(boxModel.allAlertsToClear)
                                                }
                                            }
                                        }
                                    }
                                }
                                finalGesture.activeSubSlotId != null && activeSubModel != null -> {
                                    when (val subSlot = activeSubModel.findSlot(finalGesture.activeSubSlotId)) {
                                        is SubArcSlot.PinnedApp -> {
                                            subSlot.app?.let { pinnedApp ->
                                                onLaunchApp(pinnedApp)
                                            }
                                        }
                                        is SubArcSlot.PinnedContact -> {
                                            onOpenPinnedContactQuickReply(subSlot.quickSlot)
                                        }
                                        is SubArcSlot.AdaptiveNotificationBubble -> {
                                            subSlot.notifications.firstOrNull()?.let { latest ->
                                                onOpenRadialFanNotification(latest)
                                            }
                                        }
                                        null -> Unit
                                    }
                                }
                                finalGesture.isClearAllArmed && finalGesture.activeSlotId == RADIAL_BUTTON_SETTINGS_ID -> {
                                    onClearRadialFanNotifications()
                                }
                                finalGesture.isStackScrollLocked && finalGesture.highlightedNotificationIndex != null -> {
                                    val folderId = finalGesture.activeSlotId?.removePrefix("folder_")
                                    val notifications = folderId?.let { state.radialFanNotificationsByFolderId[it] }.orEmpty()
                                    val selectedItem = notifications.getOrNull(finalGesture.highlightedNotificationIndex)
                                    if (selectedItem != null) {
                                        onOpenRadialFanNotification(selectedItem)
                                    } else if (folderId != null) {
                                        onToggleFolder(folderId)
                                    }
                                }
                                else -> {
                                    val layout = computeRadialArcLayout(
                                        originPx = radialOriginInRoot,
                                        screenWidthPx = homeScreenSizePx.width.toFloat().coerceAtLeast(1f),
                                        screenHeightPx = homeScreenSizePx.height.toFloat().coerceAtLeast(1f),
                                        density = density.density,
                                        entryIds = radialEntryIds,
                                        safeInsets = radialSafeInsets,
                                        iconScale = state.preferences.menuIconScale,
                                    )
                                    val slot = layout.slots.firstOrNull { it.entryId == finalGesture.activeSlotId }
                                    when (val selectedTarget = resolveRadialTarget(slot, radialFanFolders)) {
                                        RadialArcTarget.ButtonSettings -> {
                                            isButtonSettingsMenuExpanded = true
                                        }
                                        is RadialArcTarget.Folder -> {
                                            onToggleFolder(selectedTarget.folderId)
                                        }
                                        null -> Unit
                                    }
                                }
                            }
                        }
                    },
                    onRepositionDeltaPx = { dx ->
                        if (travelXPx > 0f) {
                            liveHorizontalBias = (liveHorizontalBias + dx / travelXPx).coerceIn(0f, 1f)
                        }
                    },
                    onRepositionDeltaOffsetPx = { delta ->
                        val nextRawX = (rawMainOrbX + delta.x).coerceIn(minXPx, maxXPx)
                        val nextRawY = (rawMainOrbY + delta.y).coerceIn(minYPx, maxYPx)
                        rawMainOrbX = nextRawX
                        rawMainOrbY = nextRawY
                        val snap = computeOrbCenterSnap(
                            rawLeftPx = nextRawX,
                            rawTopPx = nextRawY,
                            boxSizePx = buttonSizePx,
                            minLeftPx = minXPx,
                            maxLeftPx = maxXPx,
                            minTopPx = minYPx,
                            maxTopPx = maxYPx,
                            containerWidthPx = containerWidthPx,
                            containerHeightPx = containerHeightPx,
                            snapRadiusPx = snapRadiusPx,
                        )
                        if ((snap.snappedCenterX && !mainOrbSnappedX) ||
                            (snap.snappedCenterY && !mainOrbSnappedY)
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        mainOrbSnappedX = snap.snappedCenterX
                        mainOrbSnappedY = snap.snappedCenterY
                        if (travelXPx > 0f) {
                            liveHorizontalBias = ((snap.leftPx - minXPx) / travelXPx).coerceIn(0f, 1f)
                        }
                        if (travelYPx > 0f) {
                            liveVerticalBias = ((snap.topPx - minYPx) / travelYPx).coerceIn(0f, 1f)
                        }
                    },
                    onRepositionDraggingChanged = { dragging ->
                        if (dragging) {
                            rawMainOrbX = buttonXPx
                            rawMainOrbY = buttonYPx
                            mainOrbSnappedX = false
                            mainOrbSnappedY = false
                            isMainOrbDragging = true
                        } else {
                            isMainOrbDragging = false
                            mainOrbSnappedX = false
                            mainOrbSnappedY = false
                        }
                    },
                    onRepositionDragEnd = {
                        onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
                    },
                    onConfirmMoveMode = {
                        isMainOrbDragging = false
                        mainOrbSnappedX = false
                        mainOrbSnappedY = false
                        onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
                        isButtonMoveMode = false
                    },
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = buttonXPx.roundToInt(),
                                y = buttonYPx.roundToInt(),
                            )
                        }
                        .onGloballyPositioned { coords ->
                            dualButtonBoundsInRoot = coords.boundsInRoot()
                        },
                )

            }

            val showPageIndicator = homePageCount > 1 &&
                areOrbsVisible &&
                !state.isDrawerOpen &&
                !state.isSettingsOpen &&
                !state.isClockSettingsOpen &&
                !state.isWallpaperStyleOpen &&
                !hasExpandedFolder &&
                state.shadeStage == 0 &&
                !state.isEdgePanelOpen &&
                !isRadialMenuOpen &&
                !isBedtimeRadialMenuOpen &&
                !isButtonMoveMode &&
                !isSpotifyOrbMoveMode &&
                !(isFolderDropHoveringButton && draggingFolderIdForFan != null)
            AnimatedVisibility(
                visible = showPageIndicator,
                enter = fadeIn(veilTheme.motion.snappy.toAnimationSpec()),
                exit = fadeOut(veilTheme.motion.snappy.toAnimationSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 14.dp)
                    .testTag("home_page_indicator"),
            ) {
                VeilAdaptivePageIndicatorRow(
                    pageCount = homePageCount,
                    currentPageIndex = currentRealHomePageIndex,
                    onSelectPage = { targetRealIndex ->
                        homePagerScope.launch {
                            val targetVirtual = computeShortestCircularPageTarget(
                                currentVirtualPage = homePagerState.currentPage,
                                targetRealPageIndex = targetRealIndex,
                                pageCount = homePageCount,
                            )
                            homePagerState.animateScrollToPage(
                                page = targetVirtual,
                                animationSpec = tween(
                                    durationMillis = 320,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        }
                    },
                    boundsInScreen = Rect.Zero,
                )
            }

            // Edge-dwell glow indicators for cross-page widget drag
            val isEdgeGlowActive = homePageCount > 1 && activeCrossPageDrag != null
            val edgePulseTransition = rememberInfiniteTransition(label = "widget_edge_dwell_pulse")
            val edgePulseAlpha by edgePulseTransition.animateFloat(
                initialValue = 0.65f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "widget_edge_dwell_alpha",
            )
            AnimatedVisibility(
                visible = isEdgeGlowActive && activeCrossPageDragEdge == WidgetDragEdgeDirection.LEFT,
                enter = fadeIn(animationSpec = tween(140)),
                exit = fadeOut(animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .zIndex(38f)
                    .width(WIDGET_EDGE_DWELL_ZONE_DP + 10.dp)
                    .fillMaxHeight()
                    .testTag("widget_drag_edge_glow_left"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                0f to accentColor.copy(alpha = 0.34f * edgePulseAlpha),
                                0.55f to accentColor.copy(alpha = 0.14f * edgePulseAlpha),
                                1f to Color.Transparent,
                            ),
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(72.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.9f * edgePulseAlpha)),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.95f * edgePulseAlpha),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = isEdgeGlowActive && activeCrossPageDragEdge == WidgetDragEdgeDirection.RIGHT,
                enter = fadeIn(animationSpec = tween(140)),
                exit = fadeOut(animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .zIndex(38f)
                    .width(WIDGET_EDGE_DWELL_ZONE_DP + 10.dp)
                    .fillMaxHeight()
                    .testTag("widget_drag_edge_glow_right"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.45f to accentColor.copy(alpha = 0.14f * edgePulseAlpha),
                                1f to accentColor.copy(alpha = 0.34f * edgePulseAlpha),
                            ),
                        ),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.95f * edgePulseAlpha),
                            modifier = Modifier.size(22.dp),
                        )
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(72.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.9f * edgePulseAlpha)),
                        )
                    }
                }
            }

            // Top-level lifted widget drag preview rendered outside HorizontalPager fade transitions
            val liftedDrag = activeCrossPageDrag
            if (liftedDrag != null) {
                val safeDensity = density.density.coerceAtLeast(0.5f)
                val rootOrigin = rootBoxCoords?.takeIf { it.isAttached }?.localToRoot(Offset.Zero) ?: Offset.Zero
                val previewWidthDp = (liftedDrag.widgetWidthPx / safeDensity).coerceAtLeast(1f)
                val previewHeightDp = (liftedDrag.widgetHeightPx / safeDensity).coerceAtLeast(1f)
                val rawLocalLeftPx = liftedDrag.pointerRootPx.x - liftedDrag.grabOffsetInWidgetPx.x - rootOrigin.x
                val rawLocalTopPx = liftedDrag.pointerRootPx.y - liftedDrag.grabOffsetInWidgetPx.y - rootOrigin.y
                val maxLocalTopPx = (containerHeightPx - liftedDrag.widgetHeightPx).coerceAtLeast(0f)
                val previewLocalLeftPx = rawLocalLeftPx.coerceIn(
                    -(liftedDrag.widgetWidthPx * 0.25f),
                    containerWidthPx - (liftedDrag.widgetWidthPx * 0.75f),
                )
                val previewLocalTopPx = rawLocalTopPx.coerceIn(0f, maxLocalTopPx)
                val previewPages = liftedDrag.slot.resolvedPages()
                val previewPage = previewPages.getOrNull(
                    liftedDrag.visiblePageIndex.coerceIn(0, previewPages.lastIndex.coerceAtLeast(0)),
                ) ?: previewPages.firstOrNull()
                val previewShape = RoundedCornerShape(18.dp)

                Surface(
                    shape = previewShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .zIndex(40f)
                        .offset {
                            IntOffset(
                                x = previewLocalLeftPx.roundToInt(),
                                y = previewLocalTopPx.roundToInt(),
                            )
                        }
                        .size(width = previewWidthDp.dp, height = previewHeightDp.dp)
                        .graphicsLayer {
                            scaleX = 1.03f
                            scaleY = 1.03f
                            alpha = 0.94f
                        }
                        .testTag("widget_cross_page_drag_preview"),
                ) {
                    when {
                        liftedDrag.snapshot != null -> {
                            Image(
                                bitmap = liftedDrag.snapshot,
                                contentDescription = liftedDrag.slot.label,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(previewShape),
                            )
                        }
                        previewPage != null && previewPage.type != WidgetSlotConfig.TYPE_APPWIDGET -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                SingleWidgetPageContent(
                                    page = previewPage,
                                    targetHeightDp = if (liftedDrag.slot.customHeightDp != null) {
                                        liftedDrag.heightDp
                                    } else {
                                        previewPage.minHeightDp.coerceAtLeast(
                                            if (liftedDrag.heightDp != liftedDrag.slot.effectiveHeightDp()) {
                                                liftedDrag.heightDp
                                            } else {
                                                previewPage.minHeightDp
                                            },
                                        )
                                    },
                                    useExplicitHeight = liftedDrag.slot.customHeightDp != null ||
                                        liftedDrag.heightDp != liftedDrag.slot.effectiveHeightDp(),
                                    explicitHeightDp = liftedDrag.heightDp,
                                    isEditing = false,
                                    suppressChildTouches = true,
                                    widgetHost = widgetHost,
                                    timeText = state.timeText,
                                    dateText = state.dateText,
                                    weekdayShortText = state.weekdayShortText,
                                    weekdayFullText = state.weekdayFullText,
                                    shortDateText = state.shortDateText,
                                    ordinalDateText = state.ordinalDateText,
                                    nextAlarmText = state.nextAlarmText,
                                    clockStyleId = state.preferences.clockStyleId,
                                    clockTimeColorMode = liftedDrag.slot.clockTimeColorMode ?: state.preferences.clockTimeColorMode,
                                    clockOverlapLayout = liftedDrag.slot.clockOverlapLayout ?: state.preferences.clockOverlapLayout,
                                    clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                                    clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                                    clockTextAlignment = state.preferences.clockTextAlignment,
                                    clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                                    widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                                    clockGlassOpacity = state.preferences.clockGlassOpacity,
                                    weatherFourDayBackgroundMode = state.preferences.weatherFourDayBackgroundMode,
                                    clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                                    labelFontColorArgb = state.preferences.labelFontColorArgb,
                                    showClockAlarm = state.preferences.showClockAlarm,
                                    showClockBattery = state.preferences.showClockBattery,
                                    batteryPercent = state.batteryPercent,
                                    isCharging = state.isCharging,
                                    weatherState = state.weatherState,
                                    useFahrenheit = state.preferences.useFahrenheit,
                                    showWeatherCityName = state.preferences.showWeatherCityName,
                                    fontScale = state.preferences.headerFontScale,
                                    clockPrimaryFontScale = state.preferences.clockPrimaryFontScale,
                                    clockSecondaryFontScale = state.preferences.clockSecondaryFontScale,
                                    obsidianGlobalStyle = state.preferences.toObsidianGlobalStyle(),
                                    compact = false,
                                    onRequestWeatherPermission = {},
                                    onOpenWeatherApp = {},
                                )
                            }
                        }
                        else -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .veilSurface(
                                        tier = VeilSurfaceTier.OVERLAY,
                                        componentKey = VeilComponentKeys.RADIAL_FAN,
                                        shape = previewShape,
                                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                                    )
                                    .padding(horizontal = 16.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Widgets,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = liftedDrag.slot.label.ifBlank {
                                            stringResource(R.string.widget_unavailable_placeholder)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VeilSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isFolderDropHoveringButton && draggingFolderIdForFan != null,
                enter = fadeIn(veilTheme.motion.snappy.toAnimationSpec()) +
                    expandVertically(veilTheme.motion.fluid.toAnimationSpec()),
                exit = fadeOut(veilTheme.motion.snappy.toAnimationSpec()) +
                    shrinkVertically(veilTheme.motion.snappy.toAnimationSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 96.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.25.dp, accentColor.copy(alpha = 0.75f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .veilSurface(
                            tier = VeilSurfaceTier.OVERLAY,
                            componentKey = VeilComponentKeys.RADIAL_FAN,
                            shape = CircleShape,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                        .testTag("radial_drop_absorb_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.radial_drop_to_absorb_hint),
                            style = MaterialTheme.typography.labelLarge,
                            color = VeilSilver,
                        )
                    }
                }
            }

            val activeMoveModeVisible = isButtonMoveMode || isSpotifyOrbMoveMode
            val activeMoveModeVerticalBias = if (isSpotifyOrbMoveMode) {
                liveSpotifyOrbVerticalBias ?: liveVerticalBias
            } else {
                liveVerticalBias
            }
            AnimatedVisibility(
                visible = activeMoveModeVisible,
                enter = fadeIn(veilTheme.motion.snappy.toAnimationSpec()) +
                    expandVertically(veilTheme.motion.fluid.toAnimationSpec()),
                exit = fadeOut(veilTheme.motion.snappy.toAnimationSpec()) +
                    shrinkVertically(veilTheme.motion.snappy.toAnimationSpec()),
                modifier = if (activeMoveModeVerticalBias > 0.45f) {
                    Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                },
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .veilSurface(
                            tier = VeilSurfaceTier.OVERLAY,
                            componentKey = VeilComponentKeys.RADIAL_FAN,
                            shape = CircleShape,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                        .testTag("radial_move_mode_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenWith,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.radial_move_mode_hint),
                            style = MaterialTheme.typography.labelLarge,
                            color = VeilSilver,
                        )
                        TextButton(
                            onClick = {
                                if (isSpotifyOrbMoveMode) {
                                    val finalX = liveSpotifyOrbHorizontalBias
                                    val finalY = liveSpotifyOrbVerticalBias
                                    if (finalX != null && finalY != null) {
                                        onSetBedtimeSpotifyOrbPosition(finalX, finalY)
                                    }
                                    isSpotifyOrbDragging = false
                                    spotifyOrbSnappedX = false
                                    spotifyOrbSnappedY = false
                                    isSpotifyOrbMoveMode = false
                                } else {
                                    isMainOrbDragging = false
                                    mainOrbSnappedX = false
                                    mainOrbSnappedY = false
                                    onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
                                    isButtonMoveMode = false
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("radial_move_mode_done_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.radial_move_mode_done),
                                style = MaterialTheme.typography.labelLarge,
                                color = accentColor,
                            )
                        }
                    }
                }
            }

            val showNotificationPrompt = !state.hasNotificationListenerAccess &&
                !state.isNotificationAccessPromptDismissed &&
                (state.preferences.notificationsEnabled || state.preferences.showMusicPlayerOnHome) &&
                !state.isDrawerOpen &&
                !state.isSettingsOpen &&
                !state.isClockSettingsOpen &&
                !state.isWallpaperStyleOpen &&
                !hasExpandedFolder &&
                state.shadeStage == 0 &&
                !state.isEdgePanelOpen
            AnimatedVisibility(
                visible = showNotificationPrompt,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 24.dp, end = 24.dp, bottom = 96.dp),
            ) {
                NotificationAccessPromptBanner(
                    onEnableClick = onOpenNotificationAccessSettings,
                    onDismissClick = onDismissNotificationAccessPrompt,
                )
            }
            }
        }

        if (emptySpaceMenuExpanded) {
            fun menuTouchCanvasDp(): Pair<Float, Float> {
                val cBounds = canvasBoundsInRoot
                val xDp = ((emptySpaceMenuTouchRootPx.x - cBounds.left) / density.density)
                    .coerceAtLeast(0f)
                val yDp = ((emptySpaceMenuTouchRootPx.y - cBounds.top) / density.density)
                    .coerceAtLeast(canvasMinYDp)
                return xDp to yDp
            }

            val emptyActions = listOf(
                FloatingMenuAction(
                    id = "add_widget",
                    label = stringResource(R.string.home_menu_add_widget),
                    icon = Icons.Outlined.Widgets,
                    testTag = "home_empty_menu_add_widget",
                    onClick = {
                        val (cx, cy) = menuTouchCanvasDp()
                        onOpenAddWidgetAtPosition(cx, cy, latestCurrentHomePageId)
                    },
                ),
                FloatingMenuAction(
                    id = "add_app",
                    label = stringResource(R.string.home_menu_add_app),
                    icon = Icons.Outlined.Apps,
                    testTag = "home_empty_menu_add_app",
                    onClick = {
                        val (cx, cy) = menuTouchCanvasDp()
                        onOpenAddAppAtPosition(cx, cy)
                    },
                ),
                FloatingMenuAction(
                    id = "add_folder",
                    label = stringResource(R.string.home_menu_add_folder),
                    icon = Icons.Outlined.CreateNewFolder,
                    testTag = "home_empty_menu_add_folder",
                    onClick = {
                        val (cx, cy) = menuTouchCanvasDp()
                        onOpenAddFolderAtPosition(cx, cy)
                    },
                ),
                FloatingMenuAction(
                    id = "wallpaper_style",
                    label = stringResource(R.string.home_menu_wallpaper_style),
                    icon = Icons.Outlined.Wallpaper,
                    testTag = "home_empty_menu_wallpaper_style",
                    onClick = onOpenWallpaperAndStyle,
                ),
                FloatingMenuAction(
                    id = "manage_pages",
                    label = stringResource(R.string.home_menu_manage_pages),
                    icon = Icons.Outlined.Dashboard,
                    testTag = "home_empty_menu_manage_pages",
                    onClick = { isManagePagesOpen = true },
                ),
                FloatingMenuAction(
                    id = "veil_settings",
                    label = stringResource(R.string.home_menu_veil_settings),
                    icon = Icons.Outlined.Tune,
                    testTag = "home_empty_menu_veil_settings",
                    onClick = onOpenSettings,
                ),
            )
            val rootWidthPx = (homeRootCoords?.size?.width ?: with(density) { 400.dp.roundToPx() }).coerceAtLeast(1)
            val rootHeightPx = (homeRootCoords?.size?.height ?: with(density) { 800.dp.roundToPx() }).coerceAtLeast(1)
            val menuWidthPx = with(density) { 290.dp.roundToPx() }.coerceAtLeast(1)
            val menuHeightEstPx = with(density) { 328.dp.roundToPx() }.coerceAtLeast(1)
            val safePadPx = with(density) { 16.dp.roundToPx() }.coerceAtLeast(0)
            val screenMaxX = (rootWidthPx - menuWidthPx).coerceAtLeast(0)
            val screenMaxY = (rootHeightPx - menuHeightEstPx).coerceAtLeast(0)
            val leftSafeMenuPx = maxOf(safePadPx, radialSafeInsets.leftPx.roundToInt() + safePadPx)
                .coerceIn(0, screenMaxX)
            val rightSafeMenuPx = (rootWidthPx - radialSafeInsets.rightPx.roundToInt() - menuWidthPx - safePadPx)
                .coerceIn(leftSafeMenuPx, screenMaxX.coerceAtLeast(leftSafeMenuPx))
            val topSafeMenuPx = maxOf(safePadPx, radialSafeInsets.topPx.roundToInt() + safePadPx)
                .coerceIn(0, screenMaxY)
            val bottomSafeMenuPx = (rootHeightPx - radialSafeInsets.bottomPx.roundToInt() - menuHeightEstPx - safePadPx)
                .coerceIn(topSafeMenuPx, screenMaxY.coerceAtLeast(topSafeMenuPx))
            val anchorX = (emptySpaceMenuTouchRootPx.x.roundToInt() - menuWidthPx / 2)
                .coerceIn(leftSafeMenuPx, rightSafeMenuPx)
            val anchorY = (emptySpaceMenuTouchRootPx.y.roundToInt() - menuHeightEstPx / 2)
                .coerceIn(topSafeMenuPx, bottomSafeMenuPx)

            FloatingGlassActionMenuPopup(
                expanded = true,
                focusable = true,
                actions = emptyActions,
                onDismiss = { emptySpaceMenuExpanded = false },
                alignment = Alignment.TopStart,
                offset = IntOffset(x = anchorX, y = anchorY),
                menuTestTag = "home_empty_space_menu",
            )
        }

        if (isManagePagesOpen) {
            ManagePagesDialog(
                preferences = state.preferences,
                onAddPage = onAddPage,
                onRemovePage = onRemovePage,
                onSetDefaultPage = onSetDefaultPage,
                onDismiss = { isManagePagesOpen = false },
            )
        }

        if (isButtonSettingsMenuExpanded) {
            val buttonMenuActions = listOf(
                FloatingMenuAction(
                    id = "move_button",
                    label = stringResource(R.string.radial_button_menu_move),
                    icon = Icons.Outlined.OpenWith,
                    testTag = "radial_button_menu_move",
                    onClick = { isButtonMoveMode = true },
                ),
                FloatingMenuAction(
                    id = "button_settings",
                    label = stringResource(R.string.radial_button_menu_settings),
                    icon = Icons.Outlined.Tune,
                    testTag = "radial_button_menu_settings",
                    onClick = onOpenButtonSettings,
                ),
            )
            val rootWidthPx = homeRootCoords?.size?.width ?: with(density) { 400.dp.roundToPx() }
            val rootHeightPx = homeRootCoords?.size?.height ?: with(density) { 800.dp.roundToPx() }
            val menuWidthPx = with(density) { 260.dp.roundToPx() }
            val menuHeightEstPx = with(density) { 124.dp.roundToPx() }
            val safePadPx = with(density) { 16.dp.roundToPx() }
            val leftSafeMenuPx = maxOf(safePadPx, radialSafeInsets.leftPx.roundToInt() + safePadPx)
            val rightSafeMenuPx = (rootWidthPx - radialSafeInsets.rightPx.roundToInt() - menuWidthPx - safePadPx)
                .coerceAtLeast(leftSafeMenuPx)
            val topSafeMenuPx = maxOf(safePadPx, radialSafeInsets.topPx.roundToInt() + safePadPx)
            val bottomSafeMenuPx = (rootHeightPx - radialSafeInsets.bottomPx.roundToInt() - menuHeightEstPx - safePadPx)
                .coerceAtLeast(topSafeMenuPx)
            val gapPx = with(density) { 12.dp.roundToPx() }
            val buttonCenter = dualButtonBoundsInRoot.center
            val anchorX = (buttonCenter.x.roundToInt() - menuWidthPx / 2).coerceIn(leftSafeMenuPx, rightSafeMenuPx)
            val aboveY = dualButtonBoundsInRoot.top.roundToInt() - menuHeightEstPx - gapPx
            val belowY = dualButtonBoundsInRoot.bottom.roundToInt() + gapPx
            val anchorY = if (aboveY >= topSafeMenuPx) {
                aboveY.coerceAtMost(bottomSafeMenuPx)
            } else {
                belowY.coerceIn(topSafeMenuPx, bottomSafeMenuPx)
            }

            FloatingGlassActionMenuPopup(
                expanded = true,
                focusable = true,
                actions = buttonMenuActions,
                onDismiss = { isButtonSettingsMenuExpanded = false },
                alignment = Alignment.TopStart,
                offset = IntOffset(x = anchorX, y = anchorY),
                menuTestTag = "radial_button_settings_menu",
            )
        }

        if (isSpotifySettingsMenuExpanded) {
            val spotifyMenuActions = listOf(
                FloatingMenuAction(
                    id = "move_spotify_orb",
                    label = stringResource(R.string.bedtime_spotify_menu_move),
                    icon = Icons.Outlined.OpenWith,
                    testTag = "radial_spotify_menu_move",
                    onClick = {
                        isButtonMoveMode = false
                        isSpotifyOrbMoveMode = true
                    },
                ),
                FloatingMenuAction(
                    id = "spotify_orb_options",
                    label = stringResource(R.string.bedtime_spotify_menu_options),
                    icon = Icons.Outlined.Tune,
                    testTag = "radial_spotify_menu_settings",
                    onClick = onOpenBedtimeSpotifySettings,
                ),
            )
            val rootWidthPx = homeRootCoords?.size?.width ?: with(density) { 400.dp.roundToPx() }
            val rootHeightPx = homeRootCoords?.size?.height ?: with(density) { 800.dp.roundToPx() }
            val menuWidthPx = with(density) { 260.dp.roundToPx() }
            val menuHeightEstPx = with(density) { 124.dp.roundToPx() }
            val safePadPx = with(density) { 16.dp.roundToPx() }
            val leftSafeMenuPx = maxOf(safePadPx, radialSafeInsets.leftPx.roundToInt() + safePadPx)
            val rightSafeMenuPx = (rootWidthPx - radialSafeInsets.rightPx.roundToInt() - menuWidthPx - safePadPx)
                .coerceAtLeast(leftSafeMenuPx)
            val topSafeMenuPx = maxOf(safePadPx, radialSafeInsets.topPx.roundToInt() + safePadPx)
            val bottomSafeMenuPx = (rootHeightPx - radialSafeInsets.bottomPx.roundToInt() - menuHeightEstPx - safePadPx)
                .coerceAtLeast(topSafeMenuPx)
            val gapPx = with(density) { 12.dp.roundToPx() }
            val orbCenter = bedtimeSpotifyBoundsInRoot.center
            val anchorX = (orbCenter.x.roundToInt() - menuWidthPx / 2).coerceIn(leftSafeMenuPx, rightSafeMenuPx)
            val aboveY = bedtimeSpotifyBoundsInRoot.top.roundToInt() - menuHeightEstPx - gapPx
            val belowY = bedtimeSpotifyBoundsInRoot.bottom.roundToInt() + gapPx
            val anchorY = if (aboveY >= topSafeMenuPx) {
                aboveY.coerceAtMost(bottomSafeMenuPx)
            } else {
                belowY.coerceIn(topSafeMenuPx, bottomSafeMenuPx)
            }

            FloatingGlassActionMenuPopup(
                expanded = true,
                focusable = true,
                actions = spotifyMenuActions,
                onDismiss = { isSpotifySettingsMenuExpanded = false },
                alignment = Alignment.TopStart,
                offset = IntOffset(x = anchorX, y = anchorY),
                menuTestTag = "radial_spotify_settings_menu",
            )
        }

        val activePopupFolder = visibleFolder
        if (activePopupFolder != null) {
            PinnedOpenFolderOverlay(
                folderUi = activePopupFolder,
                packBitmap = state.folderPackIcons[activePopupFolder.folder.id],
                state = state,
                widgetHost = widgetHost,
                overlaySlideFraction = folderSlideFraction.value,
                overlayAlpha = folderOverlayAlpha.value,
                scrimAlpha = folderOverlayAlpha.value,
                isClosing = isClosingFolder,
                onCollapseToHome = requestCollapseFolder,
                onStartReorder = { onStartReorderFolderApps(activePopupFolder.folder.id) },
                onStopReorder = onStopReorderFolderApps,
                onCommitFolderOrder = { orderedKeys ->
                    onCommitFolderOrder(activePopupFolder.folder.id, orderedKeys)
                },
                onLaunchApp = onLaunchApp,
                onRenameApp = onRenameApp,
                onChangeAppIcon = onChangeAppIcon,
                onDismissUnread = { app -> onDismissAlert(app.badgeKey()) },
                onOpenAppInfo = onOpenAppInfo,
                onUninstallApp = onUninstallApp,
                onRemoveAppFromFolder = { app ->
                    onRemoveAppFromFolder(activePopupFolder.folder.id, app)
                },
                onClearFolderAlerts = { onClearFolderAlerts(activePopupFolder.folder.id) },
                onRequestEditFolder = { onRequestEditFolder(activePopupFolder.folder) },
                onRequestEditFolderApps = { onRequestEditFolderApps(activePopupFolder.folder) },
                onRequestAddFolderWidget = { onRequestAddFolderWidget(activePopupFolder.folder) },
                onRequestReplaceFolderWidget = { onRequestReplaceFolderWidget(activePopupFolder.folder) },
                onMoveToDesktop = { onMoveFolderToDesktop(activePopupFolder.folder.id) },
                onMoveToRadialFan = { onAbsorbFolderToRadialFan(activePopupFolder.folder.id) },
                onDeleteFolder = { onDeleteFolder(activePopupFolder.folder.id) },
                onOpenClockSettings = { onOpenClockSettings(null) },
                onOpenFolderWidgetSettings = { pageId ->
                    onOpenWidgetSettings(
                        WidgetSettingsTarget.FolderWidget(activePopupFolder.folder.id, pageId),
                    )
                },
                onEnterWidgetEditMode = onEnterWidgetEditMode,
                onExitWidgetEditMode = onExitWidgetEditMode,
                onUpdateFolderWidgetLayout = { wf, ch, ox, oy ->
                    onUpdateFolderWidgetLayout(activePopupFolder.folder.id, wf, ch, ox, oy)
                },
                onSetFolderWidgetStackable = { stackable ->
                    onSetFolderWidgetStackable(activePopupFolder.folder.id, stackable)
                },
                onRequestAddFolderStackPage = {
                    onRequestAddFolderStackPage(activePopupFolder.folder.id)
                },
                onRemoveFolderStackPage = { page ->
                    onRemoveFolderStackPage(activePopupFolder.folder.id, page)
                },
                onClearFolderWidget = {
                    onClearFolderWidget(activePopupFolder.folder.id)
                },
                onRequestWeatherPermission = onRequestWeatherPermission,
                onOpenWeatherApp = onOpenWeatherApp,
                onUpdateFolderObsidianModules = onUpdateFolderObsidianModules?.let { cb ->
                    { pageId, modules -> cb(activePopupFolder.folder.id, pageId, modules) }
                },
            )
        }



        val allowOrbNotificationBox = isOrbNotificationBoxVisible
        OrbNotificationBoxOverlay(
            visible = allowOrbNotificationBox,
            notifications = state.orbNotifications,
            orbOriginInRootPx = dualButtonBoundsInRoot.center,
            screenSizePx = homeScreenSizePx.width.toFloat() to homeScreenSizePx.height.toFloat(),
            safeInsets = radialSafeInsets,
            notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
            appPackIcons = state.appPackIcons,
            useMonochromeIcons = state.preferences.useMonochromeIcons,
            onOpenNotification = { item, groupedItems ->
                radialHapticController.triggerLevel1ScrollSnap(
                    enabled = state.preferences.actionButtonHapticEnabled,
                )
                onOpenOrbNotification(item, groupedItems)
            },
            onDismissNotificationItems = { items ->
                radialHapticController.triggerLevel2ScrollTick(
                    hapticEnabled = state.preferences.actionButtonHapticEnabled,
                )
                onDismissOrbNotificationItems(items)
            },
            onDismissAll = {
                radialHapticController.triggerLevel1ScrollSnap(
                    enabled = state.preferences.actionButtonHapticEnabled,
                )
                onDismissAllOrbNotifications()
            },
            onDismissBox = onCloseOrbNotificationBox,
        )

        val quickSearchPlumeProgress = quickSearchPlumeProgressAnim.value
        if (isQuickSearchBackdropVisible || quickSearchPlumeProgress > 0.005f) {
            val quickSearchPlumeTimeSecState = rememberContinuousSmokeTimeSeconds(
                active = isQuickSearchBackdropVisible || quickSearchPlumeProgress > 0.005f,
            )
            val screenW = homeScreenSizePx.width.toFloat().coerceAtLeast(1f)
            val screenH = homeScreenSizePx.height.toFloat().coerceAtLeast(1f)
            val quickSearchOrbOriginPx = when {
                lastMiniSearchOrbOriginPx != Offset.Zero -> lastMiniSearchOrbOriginPx
                dualButtonBoundsInRoot != Rect.Zero && !dualButtonBoundsInRoot.isEmpty -> dualButtonBoundsInRoot.center
                else -> Offset(screenW * 0.5f, screenH * 0.84f)
            }
            val quickSearchBoxBoundsPx = Rect(
                left = screenW * 0.06f,
                top = screenH * 0.18f,
                right = screenW * 0.94f,
                bottom = screenH * 0.72f,
            )
            VeilGenieSmokeFunnelLayer(
                progress = quickSearchPlumeProgress,
                isClosing = !isQuickSearchBackdropVisible,
                orbOriginPx = quickSearchOrbOriginPx,
                boxBoundsPx = quickSearchBoxBoundsPx,
                palette = VeilQuickSearchBlueSmokePalette,
                elapsedTimeSec = quickSearchPlumeTimeSecState.value,
                isSettledOpen = isQuickSearchBackdropVisible && quickSearchPlumeProgress >= 0.99f,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(28f),
            )
        }

        val showHealthEdgePill = state.preferences.healthEdgePillEnabled &&
            !state.isDrawerOpen &&
            !state.isSettingsOpen &&
            !state.isClockSettingsOpen &&
            !state.isWallpaperStyleOpen &&
            !hasExpandedFolder &&
            state.shadeStage == 0 &&
            !state.isEdgePanelOpen
        HealthEdgePillOverlay(
            visible = showHealthEdgePill,
            isExpanded = isHealthPillExpanded,
            side = state.preferences.healthEdgePillSide,
            offsetYFraction = state.preferences.healthEdgePillOffsetYFraction,
            selectedMetricKeys = state.preferences.healthEdgePillMetrics,
            stepGoal = state.preferences.healthStepGoal,
            calorieGoal = state.preferences.healthCalorieGoal,
            useImperialDistance = state.preferences.useFahrenheit,
            healthMetrics = state.healthMetrics,
            onToggleExpanded = {
                val nextExpanded = !isHealthPillExpanded
                if (nextExpanded) {
                    emptySpaceMenuExpanded = false
                }
                isHealthPillExpanded = nextExpanded
            },
            onCollapse = { isHealthPillExpanded = false },
            onPersistPosition = onPersistHealthEdgePillPosition,
            onConnectHealthConnect = onConnectHealthConnect,
            onOverlayBoundsChanged = { bounds -> healthEdgePillBoundsInRoot = bounds },
            onRefreshHealthMetrics = onRefreshHealthMetrics,
            onRefreshHealthMetricsIfStale = onRefreshHealthMetricsIfStale,
        )

        val showEdgeHandle = state.preferences.edgePanelEnabled &&
            !isSystemEdgeOverlayActive &&
            !state.isDrawerOpen &&
            !state.isSettingsOpen &&
            !state.isClockSettingsOpen &&
            !hasExpandedFolder &&
            state.shadeStage == 0 &&
            !state.isEdgePanelOpen
        EdgePanelTriggerHandle(
            visible = showEdgeHandle,
            handleWidthDp = state.preferences.edgePanelHandleWidthDp,
            handleHeightFraction = state.preferences.edgePanelHandleHeightFraction,
            handleOffsetYFraction = state.preferences.edgePanelHandleOffsetYFraction,
            autoHideIdle = state.preferences.edgePanelAutoHideIdle,
            activitySignal = homeResumeSignal + edgeHandleActivityTick,
            onOpenEdgePanel = onOpenEdgePanel,
            onBoundsChanged = { bounds -> edgeHandleBoundsInRoot = bounds },
        )

        EdgePanelOverlay(
            isOpen = state.isEdgePanelOpen,
            apps = state.edgePanelApps,
            useMonochromeIcons = state.preferences.useMonochromeIcons,
            appIconColorArgb = state.preferences.appIconColorArgb,
            appPackIcons = state.appPackIcons,
            showNotificationDots = state.preferences.notificationsEnabled,
            unreadBadgeKeys = state.unreadBadgeKeys,
            onDismiss = onCloseEdgePanel,
            onLaunchApp = onLaunchApp,
            onRequestAddApps = onRequestManageEdgePanelApps,
            onRemoveApp = onRemoveEdgePanelApp,
            onReorderApps = onReorderEdgePanelApps,
            onClearAllApps = onClearEdgePanelApps,
        )
        }
    }
}


@Composable
private fun NotificationAccessPromptBanner(
    onEnableClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VeilDarkGlassDeep.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, VeilHairlineStrong),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("home_notification_access_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.notification_access_banner_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.notification_access_banner_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = VeilMutedSilver,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = onEnableClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor.copy(alpha = 0.22f),
                    contentColor = accentColor,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("home_notification_access_enable"),
            ) {
                Text(
                    text = stringResource(R.string.notification_access_enable_btn),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            IconButton(
                onClick = onDismissClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_notification_access_dismiss"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_notification_prompt),
                    tint = VeilMutedSilver,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun UnreadIndicatorDot(
    size: Dp,
    modifier: Modifier = Modifier,
    count: Int = 1,
    withDarkBorder: Boolean = false,
    scale: Float = 1f,
    scaleProvider: (() -> Float)? = null,
) {
    val accentColor = LocalVeilAccent.current
    val cdUnread = stringResource(R.string.cd_unread_indicator)
    if (count > 1) {
        val countLabel = if (count > 99) "99+" else "$count"
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .graphicsLayer {
                    val resolvedScale = scaleProvider?.invoke() ?: scale
                    scaleX = resolvedScale
                    scaleY = resolvedScale
                }
                .heightIn(min = 16.dp)
                .widthIn(min = 16.dp)
                .clip(CircleShape)
                .background(accentColor)
                .then(
                    if (withDarkBorder) {
                        Modifier.border(1.5.dp, Color(0xFF0A0D12), CircleShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .semantics { contentDescription = "$cdUnread: $countLabel" },
        ) {
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                ),
                color = Color(0xFF0A0D12),
            )
        }
    } else {
        Box(
            modifier = modifier
                .graphicsLayer {
                    val resolvedScale = scaleProvider?.invoke() ?: scale
                    scaleX = resolvedScale
                    scaleY = resolvedScale
                }
                .size(size)
                .drawBehind {
                    val glowRadius = (this.size.maxDimension / 2f) * 2.2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = center,
                    )
                }
                .clip(CircleShape)
                .background(accentColor)
                .then(
                    if (withDarkBorder) {
                        Modifier.border(1.5.dp, Color(0xFF0A0D12), CircleShape)
                    } else {
                        Modifier
                    },
                )
                .semantics { contentDescription = cdUnread },
        )
    }
}


@Composable
private fun FreeformHomeAppItem(
    app: AppItem,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    customAppIconTint: Color?,
    labelColor: Color,
    explicitLabelColor: Color? = null,
    secondaryLabelColor: Color,
    iconScale: Float,
    isRightAligned: Boolean,
    hasUnread: Boolean,
    unreadCount: Int = 1,
    previewText: String?,
    savedXdp: Float?,
    savedYdp: Float,
    pushOffsetYdp: Float = 0f,
    canvasMaxWidthDp: Float,
    canvasMaxHeightDp: Float,
    canvasMinYDp: Float = 0f,
    onSnapDragPosition: (String, Float, Float, Float, Float) -> Offset,
    onItemDragFinished: () -> Unit,
    onReportRestingBounds: (String, Rect) -> Unit,
    onReportLayoutCandidate: (HomeNotificationLayoutCandidate) -> Unit,
    onCommitPosition: (Float, Float) -> Unit,
    onClick: () -> Unit,
    onRenameApp: () -> Unit,
    onChangeAppIcon: () -> Unit,
    onDismissUnread: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onUninstallApp: () -> Unit,
) {
    val itemId = "fav_${app.componentKey}"
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val iconSize = (30f * iconScale).dp
    val minRowHeightDp = maxOf(48f, 30f * iconScale + 14f).dp
    val shape = RoundedCornerShape(14.dp)

    var measuredWidthDp by remember(app.componentKey) { mutableFloatStateOf(160f) }
    var measuredHeightDp by remember(app.componentKey) { mutableFloatStateOf(minRowHeightDp.value) }
    var baseWidthWithoutPreviewDp by remember(app.componentKey, iconScale) {
        mutableFloatStateOf(160f)
    }
    var baseHeightWithoutPreviewDp by remember(app.componentKey, iconScale) {
        mutableFloatStateOf(minRowHeightDp.value)
    }
    val resolvedDefaultX = savedXdp ?: if (isRightAligned) {
        (canvasMaxWidthDp - baseWidthWithoutPreviewDp).coerceAtLeast(0f)
    } else {
        0f
    }

    var liveXdp by remember(app.componentKey) { mutableFloatStateOf(resolvedDefaultX) }
    var liveYdp by remember(app.componentKey) { mutableFloatStateOf(savedYdp) }
    var isDragging by remember(app.componentKey) { mutableStateOf(false) }
    val animatedPushOffsetYdp by animateFloatAsState(
        targetValue = if (isDragging) 0f else pushOffsetYdp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "freeform_app_push_y",
    )
    val latestPushOffset by rememberUpdatedState(animatedPushOffsetYdp)
    var showHoldMenu by remember(app.componentKey) { mutableStateOf(false) }
    var holdMenuFocusable by remember(app.componentKey) { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val dragScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.05f
            isPressed -> 0.97f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "freeform_app_scale",
    )

    val latestOnClick by rememberUpdatedState(onClick)
    val latestCommit by rememberUpdatedState(onCommitPosition)
    val latestSnap by rememberUpdatedState(onSnapDragPosition)
    val latestDragFinished by rememberUpdatedState(onItemDragFinished)
    var rowCoords by remember(app.componentKey) { mutableStateOf<LayoutCoordinates?>(null) }
    var itemBoundsInRoot by remember(app.componentKey) { mutableStateOf(Rect.Zero) }
    val latestRowCoords by rememberUpdatedState(rowCoords)
    val unifiedContrast = rememberAnimatedUnifiedAdaptiveContrast(itemBoundsInRoot)
    val adaptiveLabelColor = unifiedContrast.foregroundColor
    val adaptiveSecondaryLabelColor = unifiedContrast.secondaryForegroundColor
    val adaptiveTextShadow = resolveSmartDesktopTextShadow(adaptiveLabelColor)
    val adaptiveSecondaryTextShadow = resolveSmartDesktopTextShadow(adaptiveSecondaryLabelColor)
    val adaptiveIconTint = unifiedContrast.foregroundColor

    val isShowingPreview = !previewText.isNullOrBlank()
    LaunchedEffect(isShowingPreview, measuredWidthDp, measuredHeightDp, isDragging) {
        if (!isDragging && !isShowingPreview) {
            baseWidthWithoutPreviewDp = measuredWidthDp
            baseHeightWithoutPreviewDp = measuredHeightDp
        }
    }

    LaunchedEffect(savedXdp, savedYdp, isRightAligned, baseWidthWithoutPreviewDp, isDragging) {
        if (!isDragging) {
            liveXdp = savedXdp ?: if (isRightAligned) {
                (canvasMaxWidthDp - baseWidthWithoutPreviewDp).coerceAtLeast(0f)
            } else {
                0f
            }
            liveYdp = savedYdp
        }
    }

    val previewPlacement = remember(
        liveXdp,
        baseWidthWithoutPreviewDp,
        canvasMaxWidthDp,
        isRightAligned,
    ) {
        resolveNotificationPreviewSide(
            anchorLeftDp = liveXdp,
            anchorWidthDp = baseWidthWithoutPreviewDp,
            canvasMaxWidthDp = canvasMaxWidthDp,
            preferAlignEndOnTie = isRightAligned,
            preferredMaxWidthDp = minOf(canvasMaxWidthDp, 320f),
        )
    }
    val effectiveRowAlignEnd = if (isShowingPreview) previewPlacement.alignEnd else isRightAligned

    val restMaxX = (canvasMaxWidthDp - baseWidthWithoutPreviewDp).coerceAtLeast(0f)
    val clampedRestX = liveXdp.coerceIn(0f, restMaxX)
    val maxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
    val maxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
    val clampedX = if (isShowingPreview && !isDragging) {
        if (effectiveRowAlignEnd) {
            (clampedRestX + baseWidthWithoutPreviewDp - measuredWidthDp).coerceIn(0f, maxX)
        } else {
            clampedRestX.coerceIn(0f, maxX)
        }
    } else {
        liveXdp.coerceIn(0f, maxX)
    }
    val clampedY = liveYdp.coerceIn(canvasMinYDp, maxY)
    val displayedY = if (isDragging) {
        clampedY
    } else {
        (clampedY + animatedPushOffsetYdp).coerceIn(canvasMinYDp, maxY)
    }

    LaunchedEffect(
        clampedRestX,
        clampedX,
        liveYdp,
        measuredWidthDp,
        measuredHeightDp,
        baseWidthWithoutPreviewDp,
        baseHeightWithoutPreviewDp,
        isShowingPreview,
        isDragging,
        canvasMaxWidthDp,
        canvasMaxHeightDp,
    ) {
        if (!isDragging) {
            onReportRestingBounds(
                itemId,
                Rect(
                    clampedRestX,
                    liveYdp,
                    clampedRestX + baseWidthWithoutPreviewDp,
                    liveYdp + baseHeightWithoutPreviewDp,
                ),
            )
            val restMaxY = (canvasMaxHeightDp - baseHeightWithoutPreviewDp).coerceAtLeast(canvasMinYDp)
            val restY = liveYdp.coerceIn(canvasMinYDp, restMaxY)
            onReportLayoutCandidate(
                HomeNotificationLayoutCandidate(
                    itemId = itemId,
                    restingLeftDp = clampedRestX,
                    restingTopDp = restY,
                    baseWidthDp = baseWidthWithoutPreviewDp,
                    baseHeightDp = baseHeightWithoutPreviewDp,
                    expandedLeftDp = clampedX,
                    expandedRightDp = (clampedX + measuredWidthDp).coerceAtMost(canvasMaxWidthDp),
                    expandedHeightDp = maxOf(baseHeightWithoutPreviewDp, measuredHeightDp),
                    isShowingPreview = isShowingPreview,
                ),
            )
        }
    }
    val rowBackdropColor = if (isPressed || isDragging) {
        VeilHairline.copy(alpha = 0.22f)
    } else {
        Color.Transparent
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = with(density) { clampedX.dp.roundToPx() },
                    y = with(density) { displayedY.dp.roundToPx() },
                )
            }
            .zIndex(if (isDragging || showHoldMenu) 14f else 2f)
            .graphicsLayer {
                scaleX = dragScale
                scaleY = dragScale
            }
            .onSizeChanged { sz ->
                measuredWidthDp = sz.width / density.density
                measuredHeightDp = sz.height / density.density
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (effectiveRowAlignEnd) Arrangement.End else Arrangement.Start,
            modifier = Modifier
                .widthIn(
                    min = 52.dp,
                    max = if (isShowingPreview) {
                        previewPlacement.maxPreviewWidthDp.coerceAtLeast(52f).dp
                    } else {
                        minOf(canvasMaxWidthDp, 320f).coerceAtLeast(52f).dp
                    },
                )
                .heightIn(min = minRowHeightDp)
                .clip(shape)
                .background(rowBackdropColor)
                .onGloballyPositioned { coords ->
                    rowCoords = coords
                    itemBoundsInRoot = coords.boundsInRoot()
                }
                .pointerInput(app.componentKey, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                    fun toRoot(localPos: Offset): Offset =
                        latestRowCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pressInteraction = PressInteraction.Press(down.position)
                        interactionSource.tryEmit(pressInteraction)

                        val touchSlop = viewConfiguration.touchSlop
                        val dragBreakSlop = (touchSlop * 0.5f).coerceAtLeast(6f)
                        val longPressMs = viewConfiguration.longPressTimeoutMillis
                        val anchorRootPos = toRoot(down.position)
                        var movedBeforeLongPress = false
                        var pointerReleased = false

                        val earlyExit = withTimeoutOrNull(longPressMs) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    pointerReleased = true
                                    break
                                }
                                if ((toRoot(change.position) - anchorRootPos).getDistance() > touchSlop) {
                                    movedBeforeLongPress = true
                                    break
                                }
                            }
                            true
                        }

                        if (movedBeforeLongPress) {
                            interactionSource.tryEmit(PressInteraction.Cancel(pressInteraction))
                            return@awaitEachGesture
                        }

                        if (pointerReleased && earlyExit == true) {
                            interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
                            latestOnClick()
                            return@awaitEachGesture
                        }

                        if (earlyExit == null) {
                            interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showHoldMenu = true
                            holdMenuFocusable = false

                            var hasStartedDrag = false
                            val dragStartX = liveXdp.coerceIn(0f, (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f))
                            val dragStartY = (liveYdp + latestPushOffset).coerceIn(
                                canvasMinYDp,
                                (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp),
                            )
                            val dragStartRootPos = anchorRootPos

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (hasStartedDrag) {
                                        isDragging = false
                                        latestDragFinished()
                                        latestCommit(liveXdp, liveYdp)
                                    } else {
                                        holdMenuFocusable = true
                                    }
                                    break
                                }
                                val currentRootPos = toRoot(change.position)
                                if (!hasStartedDrag) {
                                    if ((currentRootPos - anchorRootPos).getDistance() > dragBreakSlop) {
                                        hasStartedDrag = true
                                        showHoldMenu = false
                                        holdMenuFocusable = false
                                        liveYdp = dragStartY
                                        isDragging = true
                                    }
                                }
                                if (hasStartedDrag) {
                                    val cMaxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
                                    val cMaxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
                                    val rawX = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                        .coerceIn(0f, cMaxX)
                                    val rawY = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                        .coerceIn(canvasMinYDp, cMaxY)
                                    val snapped = latestSnap(itemId, rawX, rawY, measuredWidthDp, measuredHeightDp)
                                    liveXdp = snapped.x.coerceIn(0f, cMaxX)
                                    liveYdp = snapped.y.coerceIn(canvasMinYDp, cMaxY)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("home_app_${app.packageName}"),
        ) {
            if (!effectiveRowAlignEnd) {
                AppIconWithUnreadDot(
                    app = app,
                    iconSize = iconSize,
                    packBitmap = packBitmap,
                    useMonochromeIcons = useMonochromeIcons,
                    customAppIconTint = adaptiveIconTint,
                    tintBitmap = useMonochromeIcons || customAppIconTint != null,
                    contrastHaloColor = null,
                    contrastHaloRadius = 0.dp,
                    hasUnread = hasUnread,
                    unreadCount = unreadCount,
                    dotTestTag = "home_app_unread_dot_${app.packageName}",
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = adaptiveTextShadow,
                            ),
                            color = adaptiveLabelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hasUnread) {
                            Spacer(modifier = Modifier.width(6.dp))
                            UnreadIndicatorDot(size = 6.dp)
                        }
                    }
                    if (!previewText.isNullOrBlank()) {
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                shadow = adaptiveSecondaryTextShadow,
                            ),
                            color = adaptiveSecondaryLabelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasUnread) {
                            UnreadIndicatorDot(size = 6.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = adaptiveTextShadow,
                            ),
                            color = adaptiveLabelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                    if (!previewText.isNullOrBlank()) {
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                shadow = adaptiveSecondaryTextShadow,
                            ),
                            color = adaptiveSecondaryLabelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                AppIconWithUnreadDot(
                    app = app,
                    iconSize = iconSize,
                    packBitmap = packBitmap,
                    useMonochromeIcons = useMonochromeIcons,
                    customAppIconTint = adaptiveIconTint,
                    tintBitmap = useMonochromeIcons || customAppIconTint != null,
                    contrastHaloColor = null,
                    contrastHaloRadius = 0.dp,
                    hasUnread = hasUnread,
                    unreadCount = unreadCount,
                    dotTestTag = "home_app_unread_dot_${app.packageName}",
                )
            }
        }

        val appMenuActions = buildList {
            add(
                FloatingMenuAction(
                    id = "rename",
                    label = stringResource(R.string.action_rename_app),
                    icon = Icons.Outlined.Edit,
                    testTag = "home_app_menu_rename_${app.packageName}",
                    onClick = onRenameApp,
                ),
            )
            add(
                FloatingMenuAction(
                    id = "icon",
                    label = stringResource(R.string.action_change_app_icon),
                    icon = Icons.Outlined.Palette,
                    testTag = "home_app_menu_icon_${app.packageName}",
                    onClick = onChangeAppIcon,
                ),
            )
            if (hasUnread) {
                add(
                    FloatingMenuAction(
                        id = "dismiss_unread",
                        label = stringResource(R.string.action_dismiss_notification),
                        icon = Icons.Outlined.NotificationsOff,
                        testTag = "home_app_menu_dismiss_unread_${app.packageName}",
                        onClick = onDismissUnread,
                    ),
                )
            }
            add(
                FloatingMenuAction(
                    id = "app_info",
                    label = stringResource(R.string.drawer_action_app_info),
                    icon = Icons.Outlined.Info,
                    testTag = "home_app_menu_info_${app.packageName}",
                    onClick = onOpenAppInfo,
                ),
            )
            add(
                FloatingMenuAction(
                    id = "remove_home",
                    label = stringResource(R.string.action_remove_from_home),
                    icon = Icons.Outlined.RemoveCircleOutline,
                    testTag = "home_app_menu_remove_home_${app.packageName}",
                    onClick = onRemoveFromHome,
                ),
            )
            add(
                FloatingMenuAction(
                    id = "uninstall",
                    label = stringResource(R.string.drawer_action_uninstall),
                    icon = Icons.Outlined.DeleteOutline,
                    isDestructive = true,
                    testTag = "home_app_menu_uninstall_${app.packageName}",
                    onClick = onUninstallApp,
                ),
            )
        }
        val showMenuBelow = clampedY < 160f
        FloatingGlassActionMenuPopup(
            expanded = showHoldMenu,
            focusable = holdMenuFocusable,
            actions = appMenuActions,
            onDismiss = {
                showHoldMenu = false
                holdMenuFocusable = false
            },
            alignment = if (showMenuBelow) Alignment.BottomCenter else Alignment.TopCenter,
            offset = IntOffset(
                x = 0,
                y = with(density) { if (showMenuBelow) 10.dp.roundToPx() else -10.dp.roundToPx() },
            ),
            menuTestTag = "home_app_action_menu_${app.packageName}",
        )
    }
}

@Composable
private fun AppIconWithUnreadDot(
    app: AppItem,
    iconSize: Dp,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    customAppIconTint: Color?,
    tintBitmap: Boolean = customAppIconTint != null,
    contrastHaloColor: Color? = null,
    contrastHaloRadius: Dp = 0.dp,
    hasUnread: Boolean,
    unreadCount: Int = 1,
    dotTestTag: String,
) {
    Box(contentAlignment = Alignment.Center) {
        MonochromeAppIcon(
            app = app,
            size = iconSize,
            tint = customAppIconTint ?: VeilSilver,
            showGlassBackdrop = false,
            packBitmap = packBitmap,
            monochrome = useMonochromeIcons,
            tintBitmap = tintBitmap,
            contrastHaloColor = null,
            contrastHaloRadius = 0.dp,
        )
        if (hasUnread) {
            UnreadIndicatorDot(
                size = 8.dp,
                count = unreadCount,
                withDarkBorder = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .testTag(dotTestTag),
            )
        }
    }
}

@Composable
private fun FreeformHomeFolderItem(
    folderUi: HomeFolderUi,
    packBitmap: ImageBitmap?,
    globalFolderColorArgb: Long?,
    labelColor: Color,
    explicitLabelColor: Color? = null,
    secondaryLabelColor: Color,
    showFolderLabels: Boolean,
    showNotificationDots: Boolean,
    notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    iconScale: Float,
    useFilledColorIcons: Boolean = false,
    isRightAligned: Boolean,
    savedXdp: Float?,
    savedYdp: Float,
    pushOffsetYdp: Float = 0f,
    canvasMaxWidthDp: Float,
    canvasMaxHeightDp: Float,
    canvasMinYDp: Float = 0f,
    isGridAligned: Boolean = false,
    onSnapDragPosition: (String, Float, Float, Float, Float) -> Offset,
    onItemDragFinished: () -> Unit,
    onDragMoveRootPx: (Offset) -> Unit = {},
    onDragEndToRadialFan: (Offset) -> Boolean = { false },
    onReportRestingBounds: (String, Rect) -> Unit,
    onReportLayoutCandidate: (HomeNotificationLayoutCandidate) -> Unit,
    onIconPositioned: (Offset) -> Unit = {},
    onCommitPosition: (Float, Float) -> Unit,
    onToggle: () -> Unit,
    onLaunchNotificationApp: (AppItem) -> Unit,
    onDismissNotification: (FolderNotificationItem) -> Unit,
    onClearFolderAlerts: () -> Unit,
    onRequestEditFolder: () -> Unit,
    onRequestEditFolderApps: () -> Unit,
    onRequestReorderFolderApps: () -> Unit,
    onRequestAddFolderWidget: () -> Unit,
    onRequestReplaceFolderWidget: () -> Unit,
    onClearFolderWidget: () -> Unit,
    onMoveToRadialFan: () -> Unit = {},
    onDeleteFolder: () -> Unit,
) {
    val itemId = "folder_${folderUi.folder.id}"
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val baseFolderColor = UnifiedVeilColorScale.colorFromArgb(globalFolderColorArgb)
    val showFolderUnread = showNotificationDots && folderUi.hasUnread
    val isShowingPreview = showFolderUnread &&
        folderUi.unreadNotifications.isNotEmpty() &&
        notificationPreviewPrivacy != NotificationPreviewPrivacy.DOT_ONLY

    val baseFolderIcon = if (showFolderLabels) 26f else 30f
    val folderIconSize = (baseFolderIcon * iconScale).dp
    val iconWrapperSize = folderIconSize + 6.dp
    val indentDp = iconWrapperSize + 14.dp + 8.dp
    val minRowHeightDp = maxOf(48f, 30f * iconScale + 14f).dp

    var measuredWidthDp by remember(folderUi.folder.id, showFolderLabels) {
        mutableFloatStateOf(if (showFolderLabels) 170f else (iconWrapperSize.value + 12f))
    }
    var measuredHeightDp by remember(folderUi.folder.id, showFolderLabels) {
        mutableFloatStateOf(minRowHeightDp.value)
    }
    var expandedWidthDp by remember(folderUi.folder.id) { mutableFloatStateOf(measuredWidthDp) }
    var expandedHeightDp by remember(folderUi.folder.id) { mutableFloatStateOf(measuredHeightDp) }
    val resolvedDefaultX = savedXdp ?: if (isRightAligned) {
        (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
    } else {
        0f
    }

    var liveXdp by remember(folderUi.folder.id) { mutableFloatStateOf(resolvedDefaultX) }
    var liveYdp by remember(folderUi.folder.id) { mutableFloatStateOf(savedYdp) }
    var isDragging by remember(folderUi.folder.id) { mutableStateOf(false) }
    val animatedPushOffsetYdp by animateFloatAsState(
        targetValue = if (isDragging) 0f else pushOffsetYdp,
        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
        label = "freeform_folder_push_y",
    )
    val latestPushOffset by rememberUpdatedState(animatedPushOffsetYdp)
    val visualLiftCompensationDp = remember(folderUi.folder.id) { Animatable(0f) }
    var showHoldMenu by remember(folderUi.folder.id) { mutableStateOf(false) }
    var holdMenuFocusable by remember(folderUi.folder.id) { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val dragScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.05f
            isPressed -> veilTheme.motion.pressScale
            else -> 1f
        },
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "freeform_folder_scale",
    )
    val alignedGlyphScale by animateFloatAsState(
        targetValue = when {
            isDragging && isGridAligned -> HOME_ALIGNED_SCALE
            isDragging -> 1.08f
            else -> 1f
        },
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "freeform_folder_glyph_scale",
    )

    val latestToggle by rememberUpdatedState(onToggle)
    val latestCommit by rememberUpdatedState(onCommitPosition)
    val latestSnap by rememberUpdatedState(onSnapDragPosition)
    val latestDragFinished by rememberUpdatedState(onItemDragFinished)
    val latestDragMoveRootPx by rememberUpdatedState(onDragMoveRootPx)
    val latestDragEndToRadialFan by rememberUpdatedState(onDragEndToRadialFan)
    var rowCoords by remember(folderUi.folder.id) { mutableStateOf<LayoutCoordinates?>(null) }
    var folderBoundsInRoot by remember(folderUi.folder.id) { mutableStateOf(Rect.Zero) }
    val latestRowCoords by rememberUpdatedState(rowCoords)
    val folderUnifiedContrast = rememberAnimatedUnifiedAdaptiveContrast(folderBoundsInRoot)
    val adaptiveFolderTint = when {
        folderUnifiedContrast.isNightOverrideActive -> Color.White
        baseFolderColor != null -> resolveAdaptiveColor(
            baseColor = baseFolderColor,
            backgroundLuminance = if (folderUnifiedContrast.isDarkForeground) 0.78f else 0.25f,
            adaptive = LocalAdaptiveContrast.current,
            allowLightSurfaceDeepening = false,
        )
        else -> folderUnifiedContrast.foregroundColor
    }
    val hasExplicitFolderColor = baseFolderColor != null || folderUnifiedContrast.isNightOverrideActive
    val adaptiveLabelColor = folderUnifiedContrast.foregroundColor
    val adaptiveSecondaryLabelColor = folderUnifiedContrast.secondaryForegroundColor
    val adaptiveTextShadow = resolveSmartDesktopTextShadow(adaptiveLabelColor)
    val adaptiveSecondaryTextShadow = resolveSmartDesktopTextShadow(adaptiveSecondaryLabelColor)

    LaunchedEffect(savedXdp, savedYdp, isRightAligned, measuredWidthDp, isDragging) {
        if (!isDragging) {
            liveXdp = savedXdp ?: if (isRightAligned) {
                (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
            } else {
                0f
            }
            liveYdp = savedYdp
        }
    }

    LaunchedEffect(isShowingPreview, measuredWidthDp, measuredHeightDp) {
        if (!isShowingPreview) {
            expandedWidthDp = measuredWidthDp
            expandedHeightDp = measuredHeightDp
        }
    }

    val maxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
    val maxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
    val effectiveTotalHeightDp = if (isShowingPreview) {
        maxOf(measuredHeightDp, expandedHeightDp)
    } else {
        measuredHeightDp
    }
    val pushMaxY = (canvasMaxHeightDp - effectiveTotalHeightDp).coerceAtLeast(canvasMinYDp)
    val clampedX = liveXdp.coerceIn(0f, maxX)
    val clampedY = liveYdp.coerceIn(canvasMinYDp, maxY)
    val previewPlacement = remember(
        clampedX,
        measuredWidthDp,
        canvasMaxWidthDp,
        isRightAligned,
    ) {
        resolveNotificationPreviewSide(
            anchorLeftDp = clampedX,
            anchorWidthDp = measuredWidthDp,
            canvasMaxWidthDp = canvasMaxWidthDp,
            preferAlignEndOnTie = isRightAligned,
            preferredMaxWidthDp = 260f,
        )
    }
    val previewAlignEnd = previewPlacement.alignEnd
    val effectiveTotalWidthDp = if (isShowingPreview) {
        maxOf(measuredWidthDp, expandedWidthDp)
    } else {
        measuredWidthDp
    }
    val columnXdp = if (previewAlignEnd && isShowingPreview && !isDragging) {
        (clampedX + measuredWidthDp - effectiveTotalWidthDp).coerceAtLeast(0f)
    } else {
        clampedX
    }

    LaunchedEffect(
        liveXdp,
        liveYdp,
        clampedX,
        measuredWidthDp,
        measuredHeightDp,
        expandedWidthDp,
        expandedHeightDp,
        isShowingPreview,
        previewAlignEnd,
        canvasMaxWidthDp,
        canvasMaxHeightDp,
        isDragging,
    ) {
        if (!isDragging) {
            onReportRestingBounds(
                itemId,
                Rect(clampedX, liveYdp, clampedX + measuredWidthDp, liveYdp + measuredHeightDp),
            )
            val restMaxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
            val restY = liveYdp.coerceIn(canvasMinYDp, restMaxY)
            val expW = if (isShowingPreview) maxOf(measuredWidthDp, expandedWidthDp) else measuredWidthDp
            val expLeft = if (previewAlignEnd && isShowingPreview) {
                (clampedX + measuredWidthDp - expW).coerceAtLeast(0f)
            } else {
                clampedX
            }
            val expRight = if (previewAlignEnd && isShowingPreview) {
                (clampedX + measuredWidthDp).coerceAtMost(canvasMaxWidthDp)
            } else {
                (clampedX + expW).coerceAtMost(canvasMaxWidthDp)
            }
            onReportLayoutCandidate(
                HomeNotificationLayoutCandidate(
                    itemId = itemId,
                    restingLeftDp = clampedX,
                    restingTopDp = restY,
                    baseWidthDp = measuredWidthDp,
                    baseHeightDp = measuredHeightDp,
                    expandedLeftDp = expLeft,
                    expandedRightDp = expRight,
                    expandedHeightDp = if (isShowingPreview) {
                        maxOf(measuredHeightDp, expandedHeightDp)
                    } else {
                        measuredHeightDp
                    },
                    isShowingPreview = isShowingPreview,
                ),
            )
        }
    }

    val folderBackdropColor = if (isPressed || isDragging) {
        VeilHairline.copy(alpha = 0.22f)
    } else {
        Color.Transparent
    }

    val displayedYdp = if (isDragging) {
        (clampedY + visualLiftCompensationDp.value).coerceIn(canvasMinYDp, maxY)
    } else {
        (clampedY + animatedPushOffsetYdp).coerceIn(canvasMinYDp, pushMaxY)
    }

    Column(
        horizontalAlignment = if (previewAlignEnd) Alignment.End else Alignment.Start,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = with(density) { columnXdp.dp.roundToPx() },
                    y = with(density) { displayedYdp.dp.roundToPx() },
                )
            }
            .onSizeChanged { sz ->
                expandedWidthDp = sz.width / density.density
                expandedHeightDp = sz.height / density.density
            }
            .zIndex(if (isDragging || showHoldMenu) 25f else 2f)
            .graphicsLayer {
                scaleX = dragScale
                scaleY = dragScale
            }
            .testTag("home_folder_${folderUi.folder.id}"),
    ) {
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
                modifier = Modifier
                    .widthIn(
                        min = 48.dp,
                        max = if (showFolderLabels) {
                            minOf(canvasMaxWidthDp, 340f).coerceAtLeast(48f).dp
                        } else {
                            (iconWrapperSize.value + 16f).coerceAtLeast(48f).dp
                        },
                    )
                    .heightIn(min = minRowHeightDp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(folderBackdropColor)
                    .onSizeChanged { sz ->
                        measuredWidthDp = sz.width / density.density
                        measuredHeightDp = sz.height / density.density
                    }
                    .onGloballyPositioned { coords ->
                        rowCoords = coords
                        folderBoundsInRoot = coords.boundsInRoot()
                    }
                    .pointerInput(folderUi.folder.id, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                        fun toRoot(localPos: Offset): Offset =
                            latestRowCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pressInteraction = PressInteraction.Press(down.position)
                            interactionSource.tryEmit(pressInteraction)

                            val touchSlop = viewConfiguration.touchSlop
                            val dragBreakSlop = (touchSlop * 0.5f).coerceAtLeast(6f)
                            val longPressMs = viewConfiguration.longPressTimeoutMillis
                            val anchorRootPos = toRoot(down.position)
                            var movedBeforeLongPress = false
                            var pointerReleased = false

                            val earlyExit = withTimeoutOrNull(longPressMs) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        pointerReleased = true
                                        break
                                    }
                                    if ((toRoot(change.position) - anchorRootPos).getDistance() > touchSlop) {
                                        movedBeforeLongPress = true
                                        break
                                    }
                                }
                                true
                            }

                            if (movedBeforeLongPress) {
                                interactionSource.tryEmit(PressInteraction.Cancel(pressInteraction))
                                return@awaitEachGesture
                            }

                            if (pointerReleased && earlyExit == true) {
                                interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
                                latestToggle()
                                return@awaitEachGesture
                            }

                            if (earlyExit == null) {
                                interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showHoldMenu = true
                                holdMenuFocusable = false

                                var hasStartedDrag = false
                                val dragStartX = liveXdp.coerceIn(0f, (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f))
                                val dragStartY = (liveYdp + latestPushOffset).coerceIn(
                                    canvasMinYDp,
                                    (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp),
                                )
                                val dragStartRootPos = anchorRootPos

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (hasStartedDrag) {
                                            val releaseRootPos = toRoot(change.position)
                                            isDragging = false
                                            coroutineScope.launch {
                                                visualLiftCompensationDp.snapTo(0f)
                                            }
                                            val absorbed = latestDragEndToRadialFan(releaseRootPos)
                                            latestDragFinished()
                                            if (!absorbed) {
                                                latestCommit(liveXdp, liveYdp)
                                            }
                                        } else {
                                            holdMenuFocusable = true
                                        }
                                        break
                                    }
                                    val currentRootPos = toRoot(change.position)
                                    if (!hasStartedDrag) {
                                        if ((currentRootPos - anchorRootPos).getDistance() > dragBreakSlop) {
                                            hasStartedDrag = true
                                            showHoldMenu = false
                                            holdMenuFocusable = false
                                            liveYdp = dragStartY
                                            isDragging = true
                                            val cMaxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
                                            val cMaxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
                                            val startLiftedY = (dragStartY - HOME_DRAG_FINGER_LIFT_DP)
                                                .coerceIn(canvasMinYDp, cMaxY)
                                            val actualLift = (dragStartY - startLiftedY).coerceAtLeast(0f)
                                            coroutineScope.launch {
                                                visualLiftCompensationDp.snapTo(actualLift)
                                                visualLiftCompensationDp.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = tween(durationMillis = 110),
                                                )
                                            }
                                            latestDragMoveRootPx(currentRootPos)
                                            val snappedInit = latestSnap(
                                                itemId,
                                                dragStartX.coerceIn(0f, cMaxX),
                                                startLiftedY,
                                                measuredWidthDp,
                                                measuredHeightDp,
                                            )
                                            liveXdp = snappedInit.x.coerceIn(0f, cMaxX)
                                            liveYdp = snappedInit.y.coerceIn(canvasMinYDp, cMaxY)
                                        }
                                    }
                                    if (hasStartedDrag) {
                                        latestDragMoveRootPx(currentRootPos)
                                        val cMaxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
                                        val cMaxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
                                        val rawX = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                            .coerceIn(0f, cMaxX)
                                        val rawY = (dragStartY - HOME_DRAG_FINGER_LIFT_DP + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                            .coerceIn(canvasMinYDp, cMaxY)
                                        val snapped = latestSnap(itemId, rawX, rawY, measuredWidthDp, measuredHeightDp)
                                        liveXdp = snapped.x.coerceIn(0f, cMaxX)
                                        liveYdp = snapped.y.coerceIn(canvasMinYDp, cMaxY)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                    .padding(horizontal = if (showFolderLabels) 8.dp else 6.dp, vertical = 5.dp),
            ) {
                if (!isRightAligned) {
                    FolderGlyphBox(
                        folderUi = folderUi,
                        packBitmap = packBitmap,
                        resolvedIconTint = adaptiveFolderTint,
                        hasExplicitColor = hasExplicitFolderColor,
                        folderIconSize = folderIconSize,
                        showFolderUnread = showFolderUnread,
                        useFilledColorIcons = useFilledColorIcons,
                        tightShadow = folderUnifiedContrast.isNightOverrideActive,
                        glyphScale = alignedGlyphScale,
                        onIconPositioned = onIconPositioned,
                    )

                    if (showFolderLabels) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = folderUi.folder.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = adaptiveTextShadow,
                            ),
                            color = adaptiveLabelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp),
                        )
                        if (showFolderUnread) {
                            Spacer(modifier = Modifier.width(6.dp))
                            UnreadIndicatorDot(
                                size = 6.dp,
                                modifier = Modifier.testTag("folder_label_unread_dot_${folderUi.folder.id}"),
                            )
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${folderUi.apps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = adaptiveSecondaryTextShadow,
                                ),
                                color = adaptiveSecondaryLabelColor,
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_folder_expand),
                            tint = if (folderUi.isExpanded) adaptiveFolderTint else adaptiveSecondaryLabelColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    if (showFolderLabels) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_folder_expand),
                            tint = if (folderUi.isExpanded) adaptiveFolderTint else adaptiveSecondaryLabelColor,
                            modifier = Modifier.size(18.dp),
                        )
                        if (!showFolderUnread) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${folderUi.apps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = adaptiveSecondaryTextShadow,
                                ),
                                color = adaptiveSecondaryLabelColor,
                            )
                        } else {
                            Spacer(modifier = Modifier.width(6.dp))
                            UnreadIndicatorDot(
                                size = 6.dp,
                                modifier = Modifier.testTag("folder_label_unread_dot_${folderUi.folder.id}"),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = folderUi.folder.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = adaptiveTextShadow,
                            ),
                            color = adaptiveLabelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 200.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    FolderGlyphBox(
                        folderUi = folderUi,
                        packBitmap = packBitmap,
                        resolvedIconTint = adaptiveFolderTint,
                        hasExplicitColor = hasExplicitFolderColor,
                        folderIconSize = folderIconSize,
                        showFolderUnread = showFolderUnread,
                        useFilledColorIcons = useFilledColorIcons,
                        tightShadow = folderUnifiedContrast.isNightOverrideActive,
                        glyphScale = alignedGlyphScale,
                        onIconPositioned = onIconPositioned,
                    )
                }
            }

            val folderMenuActions = buildList {
                add(
                    FloatingMenuAction(
                        id = "edit_folder",
                        label = stringResource(R.string.folder_action_edit),
                        icon = Icons.Outlined.Edit,
                        testTag = "folder_menu_edit_${folderUi.folder.id}",
                        onClick = onRequestEditFolder,
                    ),
                )
                add(
                    FloatingMenuAction(
                        id = "add_apps",
                        label = stringResource(R.string.folder_action_add_apps),
                        icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                        testTag = "folder_menu_add_apps_${folderUi.folder.id}",
                        onClick = onRequestEditFolderApps,
                    ),
                )
                if (folderUi.apps.isNotEmpty() && folderUi.hasUnread) {
                    add(
                        FloatingMenuAction(
                            id = "clear_alerts",
                            label = stringResource(R.string.folder_action_clear_alerts),
                            icon = Icons.Outlined.DoneAll,
                            testTag = "folder_menu_clear_alerts_${folderUi.folder.id}",
                            onClick = onClearFolderAlerts,
                        ),
                    )
                }
                add(
                    FloatingMenuAction(
                        id = "add_widget",
                        label = stringResource(R.string.folder_action_add_widget),
                        icon = Icons.Outlined.Widgets,
                        testTag = "folder_menu_add_widget_${folderUi.folder.id}",
                        onClick = onRequestAddFolderWidget,
                    ),
                )
                if (folderUi.folder.topWidget != null) {
                    add(
                        FloatingMenuAction(
                            id = "replace_widget",
                            label = stringResource(R.string.folder_action_replace_widget),
                            icon = Icons.Outlined.SwapHoriz,
                            testTag = "folder_menu_replace_widget_${folderUi.folder.id}",
                            onClick = onRequestReplaceFolderWidget,
                        ),
                    )
                    add(
                        FloatingMenuAction(
                            id = "remove_widget",
                            label = stringResource(R.string.folder_action_remove_widget),
                            icon = Icons.Outlined.DeleteOutline,
                            isDestructive = true,
                            testTag = "folder_menu_remove_widget_${folderUi.folder.id}",
                            onClick = onClearFolderWidget,
                        ),
                    )
                }
                if (!folderUi.folder.showInRadialFan) {
                    add(
                        FloatingMenuAction(
                            id = "move_to_fan",
                            label = stringResource(R.string.folder_action_move_to_fan),
                            icon = Icons.Outlined.RadioButtonChecked,
                            testTag = "folder_menu_move_to_fan_${folderUi.folder.id}",
                            onClick = onMoveToRadialFan,
                        ),
                    )
                }
                add(
                    FloatingMenuAction(
                        id = "delete_folder",
                        label = stringResource(R.string.folder_action_delete_folder),
                        icon = Icons.Outlined.DeleteOutline,
                        isDestructive = true,
                        testTag = "folder_menu_delete_${folderUi.folder.id}",
                        onClick = onDeleteFolder,
                    ),
                )
            }
            val showMenuBelow = clampedY < 180f
            FloatingGlassActionMenuPopup(
                expanded = showHoldMenu,
                focusable = holdMenuFocusable,
                actions = folderMenuActions,
                onDismiss = {
                    showHoldMenu = false
                    holdMenuFocusable = false
                },
                alignment = if (showMenuBelow) Alignment.BottomCenter else Alignment.TopCenter,
                offset = IntOffset(
                    x = 0,
                    y = with(density) { if (showMenuBelow) 10.dp.roundToPx() else -10.dp.roundToPx() },
                ),
                menuTestTag = "folder_action_menu_${folderUi.folder.id}",
            )
        }

        if (isShowingPreview) {
            val resolvedIndentDp = if (showFolderLabels) indentDp else 4.dp
            val startPadDp = if (!previewAlignEnd && !isRightAligned) resolvedIndentDp else 8.dp
            val endPadDp = if (previewAlignEnd && isRightAligned) resolvedIndentDp else 8.dp
            folderUi.unreadNotifications.take(2).forEach { item ->
                FolderNotificationPreviewRow(
                    notification = item,
                    showMessageBody = notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL,
                    startPaddingDp = startPadDp,
                    endPaddingDp = endPadDp,
                    maxWidthDp = previewPlacement.maxPreviewWidthDp.dp,
                    isRightAligned = previewAlignEnd,
                    labelColor = adaptiveLabelColor,
                    secondaryLabelColor = adaptiveSecondaryLabelColor,
                    textShadow = adaptiveTextShadow,
                    onClick = { onLaunchNotificationApp(item.app) },
                    onDismissAlert = { onDismissNotification(item) },
                )
            }
        }
    }
}

@Composable
private fun FolderGlyphBox(
    folderUi: HomeFolderUi,
    packBitmap: ImageBitmap?,
    resolvedIconTint: Color,
    hasExplicitColor: Boolean,
    folderIconSize: Dp,
    showFolderUnread: Boolean,
    useFilledColorIcons: Boolean = false,
    tightShadow: Boolean = false,
    glyphScale: Float = 1f,
    onIconPositioned: (Offset) -> Unit = {},
) {
    val effectiveGlyphColor = if (showFolderUnread) UnreadFolderOrange else resolvedIconTint
    val packColorFilter = remember(showFolderUnread, hasExplicitColor, resolvedIconTint) {
        when {
            showFolderUnread -> monochromeTintColorFilter(UnreadFolderOrange)
            hasExplicitColor -> monochromeTintColorFilter(resolvedIconTint)
            else -> null
        }
    }
    val tightShadowColor = Color.Black.copy(alpha = 0.72f)
    val tightShadowFilter = remember(tightShadow) {
        if (tightShadow) monochromeTintColorFilter(tightShadowColor) else null
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = glyphScale
                scaleY = glyphScale
            }
            .onGloballyPositioned { coords ->
                onIconPositioned(coords.boundsInRoot().center)
            },
    ) {
        Box(
            modifier = Modifier
                .size(folderIconSize + 6.dp)
                .clip(CircleShape)
                .background(
                    if (folderUi.isExpanded) {
                        effectiveGlyphColor.copy(alpha = 0.18f)
                    } else {
                        Color.Transparent
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (packBitmap != null) {
                if (tightShadowFilter != null) {
                    Image(
                        bitmap = packBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = tightShadowFilter,
                        modifier = Modifier
                            .offset(y = 0.8.dp)
                            .size(folderIconSize),
                    )
                }
                Image(
                    bitmap = packBitmap,
                    contentDescription = stringResource(R.string.cd_folder_icon),
                    contentScale = ContentScale.Fit,
                    colorFilter = packColorFilter,
                    modifier = Modifier.size(folderIconSize),
                )
            } else {
                FolderVectorGlyph(
                    iconKey = folderUi.folder.iconKey,
                    useFilledColor = useFilledColorIcons,
                    tint = effectiveGlyphColor,
                    contentDescription = stringResource(R.string.cd_folder_icon),
                    modifier = Modifier.size(folderIconSize),
                    shadowTint = if (tightShadow) tightShadowColor else null,
                )
            }
        }
        if (showFolderUnread) {
            val totalUnreadInFolder = folderUi.unreadCountsByBadgeKey.values.sum().coerceAtLeast(1)
            UnreadIndicatorDot(
                size = 8.dp,
                count = totalUnreadInFolder,
                withDarkBorder = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-1).dp)
                    .testTag("folder_unread_dot_${folderUi.folder.id}"),
            )
        }
    }
}

@Composable
private fun FolderNotificationPreviewRow(
    notification: FolderNotificationItem,
    showMessageBody: Boolean = true,
    startPaddingDp: Dp,
    endPaddingDp: Dp,
    maxWidthDp: Dp = 260.dp,
    isRightAligned: Boolean,
    labelColor: Color,
    secondaryLabelColor: Color,
    textShadow: Shadow?,
    onClick: () -> Unit,
    onDismissAlert: () -> Unit,
) {
    val primaryShadow = textShadow ?: resolveSmartDesktopTextShadow(labelColor)
    val secondaryShadow = resolveSmartDesktopTextShadow(secondaryLabelColor)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
        modifier = Modifier
            .widthIn(max = maxWidthDp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(
                start = startPaddingDp,
                end = endPaddingDp,
                top = 2.dp,
                bottom = 4.dp,
            )
            .testTag("folder_notification_preview_${notification.app.packageName}"),
    ) {
        if (!isRightAligned) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = notification.app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        shadow = primaryShadow,
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showMessageBody && notification.message.isNotBlank()) {
                    Text(
                        text = notification.message,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            shadow = secondaryShadow,
                        ),
                        color = secondaryLabelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onDismissAlert,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("dismiss_notification_${notification.app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_alert),
                    tint = secondaryLabelColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            IconButton(
                onClick = onDismissAlert,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("dismiss_notification_${notification.app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_alert),
                    tint = secondaryLabelColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Text(
                    text = notification.app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        shadow = primaryShadow,
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
                if (showMessageBody && notification.message.isNotBlank()) {
                    Text(
                        text = notification.message,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            shadow = secondaryShadow,
                        ),
                        color = secondaryLabelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}



