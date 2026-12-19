package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import androidx.compose.ui.semantics.onLongClick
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
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.ContactBubbleThread
import com.example.model.FolderNotificationItem
import com.example.model.FolderPopupLayout
import com.example.model.HomeDoubleTapAction
import com.example.model.HomeFolderUi
import com.example.model.LauncherUiState
import com.example.model.NotificationPreviewPrivacy
import com.example.model.RadialFanNotificationItem
import com.example.model.SpotifySleepPlaylist
import com.example.model.StackedWidgetPage
import com.example.model.UnifiedVeilColorScale
import com.example.model.WallpaperKind
import com.example.model.WeatherState
import com.example.model.WidgetSlotConfig
import com.example.ui.components.BUILTIN_HEADER_WIDGET_KEY
import com.example.ui.components.BedtimeSpotifyButton
import com.example.ui.components.BedtimeSpotifyRadialOverlay
import com.example.ui.components.BedtimeSpotifyRadialTarget
import com.example.ui.components.BuiltInHeaderCard
import com.example.ui.components.DualActionButton
import com.example.ui.components.DynamicWeatherOverlay
import com.example.ui.components.mapWeatherToProfile
import com.example.ui.components.EdgePanelOverlay
import com.example.ui.components.EdgePanelTriggerHandle
import com.example.ui.components.FloatingGlassActionMenuPopup
import android.os.SystemClock
import com.example.model.FolderQuickSlot
import com.example.ui.components.FloatingMenuAction
import com.example.ui.components.FolderVectorGlyph
import com.example.ui.components.HealthEdgePillOverlay
import com.example.ui.components.HomeMusicPlayerCard
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.NotificationBoxSelection
import com.example.ui.components.QuickReplyContactBubblesOverlay
import com.example.ui.components.RADIAL_BUTTON_SETTINGS_ID
import com.example.ui.components.RadialArcSafeInsets
import com.example.ui.components.RadialArcTarget
import com.example.ui.components.RadialFanGestureState
import com.example.ui.components.RadialFolderMenuOverlay
import com.example.ui.components.SubArcSlot
import com.example.ui.components.WidgetSlotView
import com.example.ui.components.buildBedtimeSpotifyRadialEntryIds
import com.example.ui.components.canCommitClearNotifications
import com.example.ui.components.computeRadialArcLayout
import com.example.ui.components.computeRadialRimNotificationDots
import com.example.ui.components.computeRadialSubArcLayout
import com.example.ui.components.folderIconForKey
import com.example.ui.components.hitTestRadialSlot
import com.example.ui.components.monochromeTintColorFilter
import com.example.ui.components.resolveBedtimeSpotifyRadialTarget
import com.example.ui.components.resolveFolderSubArcModel
import com.example.ui.components.resolveRadialTarget
import com.example.ui.components.resolveSubSlotNotificationBoxModel
import com.example.ui.components.stepRadialFanGesture
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalScreenBoundsSize
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperLuminanceSampler
import com.example.ui.theme.UnreadFolderOrange
import com.example.wallpaper.WallpaperSpecCanvas
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPopupBase
import com.example.ui.theme.VeilPopupBorder
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.rememberWallpaperRegionContrast
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import com.example.ui.theme.resolveSafeBlurRadiusDp
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun HomeScreen(
    state: LauncherUiState,
    widgetHost: LauncherWidgetHost,
    onLaunchApp: (AppItem) -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAllFolders: () -> Unit,
    onOpenDrawer: () -> Unit,
    onSwipeDown: () -> Unit,
    onDoubleTapEmptySpace: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenButtonSettings: () -> Unit = onOpenSettings,
    onOpenClockSettings: (String?) -> Unit,
    onOpenAddWidgetAtPosition: (Float, Float) -> Unit,
    onOpenAddAppAtPosition: (Float, Float) -> Unit,
    onOpenAddFolderAtPosition: (Float, Float) -> Unit,
    onOpenWallpaperAndStyle: () -> Unit,
    onTapDualButton: () -> Unit,
    onSwipeUpButton: () -> Unit,
    onSwipeLeftButton: () -> Unit,
    onSwipeDownButton: () -> Unit,
    onSwipeRightButton: () -> Unit,
    onSetActionButtonHorizontalBias: (Float) -> Unit,
    onSetActionButtonPosition: (Float, Float) -> Unit = { horizontalBias, _ ->
        onSetActionButtonHorizontalBias(horizontalBias)
    },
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
    onDismissAlert: (String) -> Unit,
    onClearFolderAlerts: (folderId: String) -> Unit,
    onClearRadialFanNotifications: () -> Unit = {},
    onClearRadialFanAlertItems: (List<RadialFanNotificationItem>) -> Unit = {},
    onOpenRadialFanNotification: (RadialFanNotificationItem) -> Unit = {},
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
    onContactBubbleDraftChange: (String, String) -> Unit = { _, _ -> },
    onLaunchContactBubbleVoice: (ContactBubbleThread) -> Unit = {},
    onSendContactBubbleReply: (ContactBubbleThread, String) -> Unit = { _, _ -> },
    onOpenContactBubbleConversation: (ContactBubbleThread) -> Unit = {},
    onPersistHealthEdgePillPosition: (side: String, offsetYFraction: Float) -> Unit = { _, _ -> },
    onRefreshHealthMetrics: () -> Unit = {},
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
    LaunchedEffect(homeResumeSignal, wallpaperSampler) {
        wallpaperSampler?.refreshAsync()
    }
    var dualButtonBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var bedtimeSpotifyBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var edgeHandleBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var quickReplyBoundsInRoot by remember { mutableStateOf<List<Rect>>(emptyList()) }
    var healthEdgePillBoundsInRoot by remember { mutableStateOf<List<Rect>>(emptyList()) }
    var isHealthPillExpanded by remember { mutableStateOf(false) }
    var edgeHandleActivityTick by remember { mutableIntStateOf(0) }
    val folderIconCentersInRoot = remember { mutableStateMapOf<String, Offset>() }
    val restingBoundsByItem = remember { mutableStateMapOf<String, Rect>() }
    val itemLayoutCandidates = remember { mutableStateMapOf<String, HomeNotificationLayoutCandidate>() }

    var emptySpaceMenuExpanded by remember { mutableStateOf(false) }
    var emptySpaceMenuTouchRootPx by remember { mutableStateOf(Offset.Zero) }
    var isRadialMenuOpen by remember { mutableStateOf(false) }
    var radialOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var radialGestureState by remember { mutableStateOf(RadialFanGestureState()) }
    var radialClearAllPillBounds by remember { mutableStateOf<Rect?>(null) }
    var isBedtimeRadialMenuOpen by remember { mutableStateOf(false) }
    var isBedtimeRadialTapMode by remember { mutableStateOf(false) }
    var bedtimeRadialMovedOut by remember { mutableStateOf(false) }
    var bedtimeRadialOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var activeBedtimeRadialSlotId by remember { mutableStateOf<String?>(null) }
    var isButtonSettingsMenuExpanded by remember { mutableStateOf(false) }
    var isButtonMoveMode by remember { mutableStateOf(false) }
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
            liveHorizontalBias = state.preferences.actionButtonHorizontalBias.coerceIn(0f, 1f)
            liveVerticalBias = state.preferences.actionButtonVerticalBias.coerceIn(0f, 1f)
        }
    }
    LaunchedEffect(state.actionButtonMoveRequestTick) {
        if (state.actionButtonMoveRequestTick > 0) {
            isButtonMoveMode = true
        }
    }
    var draggingFolderIdForFan by remember { mutableStateOf<String?>(null) }
    var isFolderDropHoveringButton by remember { mutableStateOf(false) }

    val latestDualButtonBounds by rememberUpdatedState(dualButtonBoundsInRoot)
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
    val masterAccent = LocalMasterAccentColor.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val homeFallbackLuma = if (isLightWallpaper) 0.78f else 0.18f
    val rawAppIconColor = remember(state.preferences.appIconColorArgb, masterAccent) {
        UnifiedVeilColorScale.colorFromArgb(state.preferences.appIconColorArgb) ?: masterAccent
    }
    val rawLabelFontColor = remember(state.preferences.labelFontColorArgb, masterAccent) {
        UnifiedVeilColorScale.colorFromArgb(state.preferences.labelFontColorArgb) ?: masterAccent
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

    var visibleFolder by remember { mutableStateOf<HomeFolderUi?>(null) }
    var isClosingFolder by remember { mutableStateOf(false) }
    val folderSlideFraction = remember { Animatable(1f) }
    val folderOverlayAlpha = remember { Animatable(0f) }
    val folderScrimAlpha = remember { Animatable(0f) }
    val folderBgBlurDp = remember { Animatable(0f) }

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
        state.isSeasonalStudioOpen,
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
            state.isSeasonalStudioOpen ||
            hasExpandedFolder ||
            state.shadeStage > 0 ||
            state.isEdgePanelOpen
        ) {
            emptySpaceMenuExpanded = false
            isHealthPillExpanded = false
            isRadialMenuOpen = false
            radialGestureState = RadialFanGestureState()
            isBedtimeRadialMenuOpen = false
            isBedtimeRadialTapMode = false
            bedtimeRadialMovedOut = false
            activeBedtimeRadialSlotId = null
            isButtonSettingsMenuExpanded = false
            isButtonMoveMode = false
            draggingFolderIdForFan = null
            isFolderDropHoveringButton = false
        } else if (state.expandedContactBubbleId != null || !state.preferences.healthEdgePillEnabled) {
            isHealthPillExpanded = false
        }
    }

    val isBedtimeSpotifyVisible = shouldShowBedtimeSpotifyButton(
        isBedtimeOrNightActive = state.adaptiveContrastStatus.isBedtimeOrNightActive,
        bedtimeSpotifyEnabled = state.preferences.bedtimeSpotifyEnabled,
        isDismissedForSession = state.isBedtimeSpotifyDismissedForSession,
    )

    LaunchedEffect(isBedtimeSpotifyVisible) {
        if (!isBedtimeSpotifyVisible) {
            bedtimeSpotifyBoundsInRoot = Rect.Zero
            isBedtimeRadialMenuOpen = false
            isBedtimeRadialTapMode = false
            bedtimeRadialMovedOut = false
            activeBedtimeRadialSlotId = null
        }
    }

    val radialBgBlurDp by animateFloatAsState(
        targetValue = if (isRadialMenuOpen || isBedtimeRadialMenuOpen) {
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
                    folderScrimAlpha.animateTo(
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
                    folderScrimAlpha.animateTo(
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
    BackHandler(enabled = isButtonSettingsMenuExpanded) {
        isButtonSettingsMenuExpanded = false
    }
    BackHandler(enabled = isButtonMoveMode) {
        onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
        isButtonMoveMode = false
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
                state.reorderingFolderId,
                hasExpandedFolder,
                state.isEdgePanelOpen,
                state.expandedContactBubbleId,
                state.isDrawerOpen,
                state.isSettingsOpen,
                state.isClockSettingsOpen,
                state.isWallpaperStyleOpen,
                state.isSeasonalStudioOpen,
                state.shadeStage,
                emptySpaceMenuExpanded,
                isDoubleTapEnabled,
                sideExclusionPx,
                bottomExclusionPx,
            ) {
                if (state.reorderingFolderId != null ||
                    hasExpandedFolder ||
                    state.isEdgePanelOpen ||
                    state.expandedContactBubbleId != null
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
                    val hitItem = restingBoundsByItem.values.any { rect ->
                        canvasXdp in rect.left..rect.right && canvasYdp in rect.top..rect.bottom
                    }
                    return !hitItem to rootPos
                }
                detectTapGestures(
                    onTap = {
                        edgeHandleActivityTick++
                        if (isButtonSettingsMenuExpanded) {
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
                                state.isSettingsOpen ||
                                state.isClockSettingsOpen ||
                                state.isWallpaperStyleOpen ||
                                state.isSeasonalStudioOpen ||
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
                state.shadeStage,
                state.isDrawerOpen,
                state.isSettingsOpen,
                state.reorderingFolderId,
                hasExpandedFolder,
                state.isEdgePanelOpen,
                state.expandedContactBubbleId,
                emptySpaceMenuExpanded,
                isHealthPillExpanded,
                isButtonMoveMode,
            ) {
                if (state.editingWidgetKey != null ||
                    state.shadeStage > 0 ||
                    state.isDrawerOpen ||
                    state.isSettingsOpen ||
                    state.reorderingFolderId != null ||
                    hasExpandedFolder ||
                    state.isEdgePanelOpen ||
                    state.expandedContactBubbleId != null ||
                    emptySpaceMenuExpanded ||
                    isHealthPillExpanded ||
                    isButtonMoveMode
                ) {
                    return@pointerInput
                }
                val touchSlop = viewConfiguration.touchSlop
                val longPressGuardMs = (viewConfiguration.longPressTimeoutMillis - 20L).coerceAtLeast(220L)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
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
                    if (latestBedtimeSpotifyBounds != Rect.Zero && latestBedtimeSpotifyBounds.contains(rootPos)) {
                        return@awaitEachGesture
                    }
                    val musicRect = restingBoundsByItem["music_player"]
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
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (gestureDecidedVertical && !triggered) {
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

                        if (!triggered) {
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
        if (state.preferences.homeWallpaperSpec.kind != WallpaperKind.SYSTEM &&
            !state.isVeilLiveWallpaperActive
        ) {
            WallpaperSpecCanvas(
                spec = state.preferences.homeWallpaperSpec,
                isPlaying = !state.isDrawerOpen &&
                    !state.isWallpaperStyleOpen &&
                    !state.isSeasonalStudioOpen,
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
                    ),
            )
        }
        val weatherOverlayAlpha by animateFloatAsState(
            targetValue = if (state.preferences.dynamicWeatherWallpaperEnabled) 1f else 0f,
            animationSpec = tween(durationMillis = 500),
            label = "dynamic_weather_overlay_alpha",
        )
        if (weatherOverlayAlpha > 0.001f) {
            val loadedWeather = state.weatherState as? WeatherState.Loaded
            val weatherProfile = mapWeatherToProfile(
                wmoCode = loadedWeather?.weatherCode,
                precipitationProbability = loadedWeather?.dailyForecasts?.firstOrNull()?.precipitationProbabilityPercent,
            )
            DynamicWeatherOverlay(
                profile = weatherProfile,
                enabled = state.preferences.dynamicWeatherWallpaperEnabled &&
                    !state.isDrawerOpen &&
                    !state.isWallpaperStyleOpen &&
                    !state.isSeasonalStudioOpen,
                alpha = weatherOverlayAlpha,
                isDay = loadedWeather?.isDay,
                sunriseTimeIso = loadedWeather?.sunriseTimeIso,
                sunsetTimeIso = loadedWeather?.sunsetTimeIso,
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
                    ),
            )
        }
        val activeBlurDp = folderBgBlurDp.value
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
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp)
                    .onGloballyPositioned { coords -> canvasBoundsInRoot = coords.boundsInRoot() },
            ) {
                val canvasMaxWidthDp = maxWidth.value.coerceAtLeast(160f)
                val canvasMaxHeightDp = (maxHeight.value - 8f).coerceAtLeast(180f)
                val defaultSafeBottomDp = (maxHeight.value - 96f).coerceAtLeast(160f)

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

                val widgetBoundsInRoot = remember { mutableStateMapOf<String, Rect>() }
                LaunchedEffect(state.preferences.headerWidgets) {
                    val activeWidgetIds = state.preferences.headerWidgets.map { it.id }.toSet()
                    widgetBoundsInRoot.keys.retainAll(activeWidgetIds)
                }
                var draggingWidgetId by remember { mutableStateOf<String?>(null) }
                var draggingWidgetCenterInRoot by remember { mutableStateOf<Offset?>(null) }
                val hoveredMergeTargetId = remember(
                    draggingWidgetId,
                    draggingWidgetCenterInRoot,
                    state.preferences.headerWidgets,
                ) {
                    val srcId = draggingWidgetId
                    val center = draggingWidgetCenterInRoot
                    if (srcId == null || center == null) {
                        null
                    } else {
                        state.preferences.headerWidgets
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
                                if (otherId != itemId) {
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
                var defaultCursorY = if (hasBuiltInHeader) {
                    state.preferences.headerTopOffsetDp.coerceAtLeast(16f) + 168f
                } else {
                    24f
                }
                val highestWidgetBottom = state.preferences.headerWidgets
                    .maxOfOrNull { it.offsetYdp + it.effectiveHeightDp().toFloat() + 16f } ?: 0f
                if (highestWidgetBottom > defaultCursorY && highestWidgetBottom < defaultSafeBottomDp - 120f) {
                    defaultCursorY = highestWidgetBottom
                }

                val defaultMusicXdp = if (isRightAligned) {
                    (canvasMaxWidthDp - minOf(canvasMaxWidthDp, 320f)).coerceAtLeast(0f)
                } else {
                    0f
                }
                val resolvedMusicXdp = state.preferences.musicPlayerOffsetXdp ?: defaultMusicXdp
                val resolvedMusicYdp = state.preferences.musicPlayerOffsetYdp ?: defaultCursorY.also {
                    if (showMusicCard) defaultCursorY += 88f
                }

                val favPositions = state.preferences.favoriteAppPositions
                val defaultFavYMap = remember(state.favoriteApps, favPositions, defaultCursorY, rowStepDp, defaultSafeBottomDp) {
                    var cursor = defaultCursorY
                    buildMap {
                        state.favoriteApps.forEach { app ->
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
                val afterFavCursorY = remember(state.favoriteApps, favPositions, defaultFavYMap, defaultCursorY, rowStepDp) {
                    val unpositionedLast = state.favoriteApps.lastOrNull { it.componentKey !in favPositions }
                    if (unpositionedLast != null) {
                        (defaultFavYMap[unpositionedLast.componentKey] ?: defaultCursorY) + rowStepDp
                    } else {
                        defaultCursorY
                    }
                }
                val folderNotificationExtraDp = if (
                    state.preferences.showNotificationDots &&
                    state.preferences.notificationPreviewPrivacy != NotificationPreviewPrivacy.DOT_ONLY
                ) {
                    if (state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL) 34f else 22f
                } else {
                    0f
                }
                val defaultFolderYMap = remember(
                    desktopFolders,
                    afterFavCursorY,
                    rowStepDp,
                    state.preferences.folderSectionOffsetDp,
                    folderNotificationExtraDp,
                    defaultSafeBottomDp,
                ) {
                    val hasUnpositionedFavs = state.favoriteApps.any { it.componentKey !in favPositions }
                    var cursor = afterFavCursorY + if (hasUnpositionedFavs) {
                        state.preferences.folderSectionOffsetDp.coerceAtLeast(8f)
                    } else {
                        0f
                    }
                    buildMap {
                        desktopFolders.forEach { folderUi ->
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

                // 1) Built-in Clock / Weather Header (freely draggable across full canvas)
                BuiltInHeaderCard(
                    timeText = state.timeText,
                    dateText = state.dateText,
                    weekdayShortText = state.weekdayShortText,
                    weekdayFullText = state.weekdayFullText,
                    shortDateText = state.shortDateText,
                    ordinalDateText = state.ordinalDateText,
                    nextAlarmText = state.nextAlarmText,
                    clockStyleId = state.preferences.clockStyleId,
                    clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                    clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                    clockTextAlignment = state.preferences.clockTextAlignment,
                    clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                    widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                    clockGlassOpacity = state.preferences.clockGlassOpacity,
                    clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                    labelFontColorArgb = state.preferences.labelFontColorArgb,
                    showClockAlarm = state.preferences.showClockAlarm,
                    showClockBattery = state.preferences.showClockBattery,
                    batteryPercent = state.batteryPercent,
                    isCharging = state.isCharging,
                    weatherState = state.weatherState,
                    useFahrenheit = state.preferences.useFahrenheit,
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
                    onReportRestingBounds = onReportRestingBounds,
                    onEnterWidgetEditMode = onEnterWidgetEditMode,
                    onExitWidgetEditMode = onExitWidgetEditMode,
                    onCommitBuiltInHeaderTransform = onCommitBuiltInHeaderTransform,
                    onSetBuiltInStackable = onSetBuiltInStackable,
                    onRequestAddBuiltInStackPage = onRequestAddBuiltInStackPage,
                    onRemoveDisplayedBuiltInHeaderPage = onRemoveDisplayedBuiltInHeaderPage,
                    onOpenClockSettings = { onOpenClockSettings(null) },
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                )

                // 2) Independently placed widgets
                state.preferences.headerWidgets.forEach { slot ->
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
                        clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                        clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                        clockTextAlignment = state.preferences.clockTextAlignment,
                        clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                        widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                        clockGlassOpacity = state.preferences.clockGlassOpacity,
                        clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                        labelFontColorArgb = state.preferences.labelFontColorArgb,
                        showClockAlarm = state.preferences.showClockAlarm,
                        showClockBattery = state.preferences.showClockBattery,
                        batteryPercent = state.batteryPercent,
                        isCharging = state.isCharging,
                        weatherState = state.weatherState,
                        useFahrenheit = state.preferences.useFahrenheit,
                        fontScale = state.preferences.headerFontScale,
                        clockPrimaryFontScale = state.preferences.clockPrimaryFontScale,
                        clockSecondaryFontScale = state.preferences.clockSecondaryFontScale,
                        compact = false,
                        widgetKey = slotKey,
                        isEditing = state.editingWidgetKey == slotKey,
                        isDropTargetHighlighted = hoveredMergeTargetId == slot.id,
                        maxStackSize = WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
                        canvasMaxWidthDp = canvasMaxWidthDp,
                        canvasMaxHeightDp = canvasMaxHeightDp,
                        canvasMinYDp = canvasMinYDp,
                        onSnapDragPosition = snapDragPosition,
                        onItemDragFinished = onItemDragFinished,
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
                            val targetId = state.preferences.headerWidgets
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
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                    )
                }

                // 3) Freeform Active Music Player (floats freely horizontally/vertically/diagonally)
                if (showMusicCard) {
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

                // 4) Empty home hint when nothing is placed besides optional header
                val hasFavoritesOrFolders = state.favoriteApps.isNotEmpty() || desktopFolders.isNotEmpty()
                if (!hasFavoritesOrFolders && !hasBuiltInHeader && state.preferences.headerWidgets.isEmpty()) {
                    Column(
                        horizontalAlignment = if (isRightAligned) Alignment.End else Alignment.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp)
                            .align(Alignment.CenterStart),
                    ) {
                        Text(
                            text = stringResource(R.string.empty_home_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = resolveSmartDesktopFontWeight(
                                    VeilSilver,
                                    MaterialTheme.typography.titleMedium.fontWeight,
                                ),
                                shadow = resolveSmartDesktopTextShadow(VeilSilver),
                            ),
                            color = VeilSilver,
                            textAlign = if (isRightAligned) TextAlign.End else TextAlign.Start,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.empty_home_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = resolveSmartDesktopFontWeight(
                                    VeilMutedSilver,
                                    MaterialTheme.typography.bodyMedium.fontWeight,
                                ),
                                shadow = resolveSmartDesktopTextShadow(VeilMutedSilver),
                            ),
                            color = VeilMutedSilver,
                            textAlign = if (isRightAligned) TextAlign.End else TextAlign.Start,
                        )
                    }
                }

                val unreadMessages = state.unreadMessagesByBadgeKey
                val showFullPreview = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL

                // 5) Freeform Home Favorite Apps
                state.favoriteApps.forEach { app ->
                    val savedPos = favPositions[app.componentKey]
                    val resolvedY = savedPos?.yDp ?: (defaultFavYMap[app.componentKey] ?: 190f)
                    val hasUnread = state.preferences.showNotificationDots &&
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
                    desktopFolders.forEach { folderUi ->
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
                            showNotificationDots = state.preferences.showNotificationDots,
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
                        val minYPx = (canvasMinYDp * density.density).coerceIn(0f, size.height * 0.6f)
                        val maxYPx = (canvasMaxHeightDp * density.density).coerceIn(minYPx + 80f, size.height)
                        val gridWidthPx = (canvasMaxWidthDp * density.density).coerceIn(80f, size.width)
                        val cellW = gridWidthPx / HOME_GRID_COLUMNS.toFloat()
                        val cellH = (maxYPx - minYPx) / HOME_GRID_ROWS.toFloat()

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
                        val highlightW = (cellW * spanCols).coerceAtMost(gridWidthPx - cellLeft)
                        val highlightH = (cellH * spanRows).coerceAtMost(maxYPx - cellTop)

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
                            val xPx = (xDp * density.density).coerceIn(0f, size.width)
                            drawLine(
                                color = guideColor,
                                start = Offset(xPx, -(safeTopDp * density.density)),
                                end = Offset(xPx, size.height),
                                strokeWidth = 1.25.dp.toPx(),
                                pathEffect = dashEffect,
                            )
                        }
                        activeDragGuideYdp?.let { yDp ->
                            val yPx = (yDp * density.density).coerceIn(-(safeTopDp * density.density), size.height)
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
                state.preferences.showNotificationDots,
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
                        showNotificationDots = state.preferences.showNotificationDots,
                    )
                }
            }
            val radialFolderNotificationCounts = remember(
                state.radialFanNotificationsByFolderId,
                subArcModelsByFolderId,
                state.preferences.showNotificationDots,
            ) {
                if (state.preferences.showNotificationDots) {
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

            RadialFolderMenuOverlay(
                visible = isRadialMenuOpen,
                originInRootPx = radialOriginInRoot,
                screenSizePx = homeScreenSizePx.width.toFloat() to homeScreenSizePx.height.toFloat(),
                folders = radialFanFolders,
                folderPackIcons = state.folderPackIcons,
                activeSlotId = radialGestureState.activeSlotId,
                showNotificationDots = state.preferences.showNotificationDots,
                surfaceOpacity = state.preferences.folderPopupOpacity,
                globalFolderColorArgb = state.preferences.globalFolderColorArgb,
                menuIconScale = state.preferences.menuIconScale,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                useFilledColorIcons = state.preferences.useFilledColorIcons,
                folderNotificationsByFolderId = state.radialFanNotificationsByFolderId,
                isStackScrollLocked = radialGestureState.isStackScrollLocked,
                highlightedNotificationIndex = radialGestureState.highlightedNotificationIndex,
                isClearAllArmed = radialGestureState.isClearAllArmed,
                notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
                appPackIcons = state.appPackIcons,
                subArcModelsByFolderId = subArcModelsByFolderId,
                activeSubSlotId = radialGestureState.activeSubSlotId,
                isNotificationBoxOpen = radialGestureState.isNotificationBoxOpen,
                notificationBoxSelection = radialGestureState.notificationBoxSelection,
                isClearAutoPreSelected = radialGestureState.isClearAutoPreSelected,
                clearPreSelectEnteredAtMs = radialGestureState.clearPreSelectEnteredAtMs,
                onClearLockInReadyHaptic = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onClearAllPillBoundsChanged = { radialClearAllPillBounds = it },
                onClearAllNotifications = {
                    isRadialMenuOpen = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClearRadialFanNotifications()
                },
                onOpenNotification = { item ->
                    isRadialMenuOpen = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenRadialFanNotification(item)
                },
                onLaunchPinnedApp = { app ->
                    isRadialMenuOpen = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLaunchApp(app)
                },
                onOpenPinnedContactQuickReply = { quickSlot ->
                    isRadialMenuOpen = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenPinnedContactQuickReply(quickSlot)
                },
                onClearRadialAlertItems = { items ->
                    isRadialMenuOpen = false
                    radialGestureState = RadialFanGestureState()
                    radialClearAllPillBounds = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClearRadialFanAlertItems(items)
                },
                safeInsets = radialSafeInsets,
            )

            val bedtimeSpotifyEntryIds = remember(state.preferences.spotifySleepPlaylists) {
                buildBedtimeSpotifyRadialEntryIds(state.preferences.spotifySleepPlaylists)
            }

            BedtimeSpotifyRadialOverlay(
                visible = isBedtimeRadialMenuOpen,
                isTapSelectionMode = isBedtimeRadialTapMode,
                originInRootPx = bedtimeRadialOriginInRoot,
                screenSizePx = homeScreenSizePx.width.toFloat() to homeScreenSizePx.height.toFloat(),
                playlists = state.preferences.spotifySleepPlaylists,
                defaultPlaylistId = state.preferences.defaultSpotifySleepPlaylistId,
                activeSlotId = activeBedtimeRadialSlotId,
                surfaceOpacity = state.preferences.folderPopupOpacity,
                onSelectPlaylist = { playlist ->
                    isBedtimeRadialMenuOpen = false
                    isBedtimeRadialTapMode = false
                    bedtimeRadialMovedOut = false
                    activeBedtimeRadialSlotId = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPlayBedtimeSpotifyPlaylist(playlist)
                },
                onOpenSettings = {
                    isBedtimeRadialMenuOpen = false
                    isBedtimeRadialTapMode = false
                    bedtimeRadialMovedOut = false
                    activeBedtimeRadialSlotId = null
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenBedtimeSpotifySettings()
                },
                onDismiss = {
                    isBedtimeRadialMenuOpen = false
                    isBedtimeRadialTapMode = false
                    bedtimeRadialMovedOut = false
                    activeBedtimeRadialSlotId = null
                },
            )

            // Bedtime-only Spotify quick-play icon (anchored to bottom corner, yielding when 5-way sits bottom-left)
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            ) {
                val buttonSizeDp = 60.dp
                val maxTravelPx = with(density) { (maxWidth - buttonSizeDp).coerceAtLeast(0.dp).toPx() }
                val bedtimeSpotifyOffsetXPx = if (liveHorizontalBias < 0.35f && liveVerticalBias > 0.72f) {
                    maxTravelPx.roundToInt()
                } else {
                    0
                }
                AnimatedVisibility(
                    visible = isBedtimeSpotifyVisible,
                    enter = fadeIn(animationSpec = tween(220)),
                    exit = fadeOut(animationSpec = tween(180)),
                    modifier = Modifier.offset {
                        IntOffset(x = bedtimeSpotifyOffsetXPx, y = 0)
                    },
                ) {
                    BedtimeSpotifyButton(
                        isRadialMenuOpen = isBedtimeRadialMenuOpen,
                        onQuickTap = onQuickTapBedtimeSpotify,
                        onDismissForSession = {
                            bedtimeSpotifyBoundsInRoot = Rect.Zero
                            onDismissBedtimeSpotifyForSession()
                        },
                        onRadialStart = { originPx, openInTapMode ->
                            isButtonSettingsMenuExpanded = false
                            emptySpaceMenuExpanded = false
                            isRadialMenuOpen = false
                            radialGestureState = RadialFanGestureState()
                            radialClearAllPillBounds = null
                            bedtimeRadialOriginInRoot = if (originPx != Offset.Zero) {
                                originPx
                            } else {
                                bedtimeSpotifyBoundsInRoot.center
                            }
                            activeBedtimeRadialSlotId = null
                            bedtimeRadialMovedOut = false
                            isBedtimeRadialTapMode = openInTapMode
                            isBedtimeRadialMenuOpen = true
                        },
                        onRadialMove = { pointerRootPx ->
                            val screenW = homeScreenSizePx.width.toFloat().coerceAtLeast(1f)
                            val screenH = homeScreenSizePx.height.toFloat().coerceAtLeast(1f)
                            val layout = computeRadialArcLayout(
                                originPx = bedtimeRadialOriginInRoot,
                                screenWidthPx = screenW,
                                screenHeightPx = screenH,
                                density = density.density,
                                entryIds = bedtimeSpotifyEntryIds,
                            )
                            if ((pointerRootPx - bedtimeRadialOriginInRoot).getDistance() >= layout.innerDeadzonePx) {
                                bedtimeRadialMovedOut = true
                            }
                            val nextSlot = hitTestRadialSlot(layout, pointerRootPx)?.entryId
                            if (nextSlot != activeBedtimeRadialSlotId) {
                                activeBedtimeRadialSlotId = nextSlot
                                if (nextSlot != null) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onRadialEnd = { _ ->
                            val layout = computeRadialArcLayout(
                                originPx = bedtimeRadialOriginInRoot,
                                screenWidthPx = homeScreenSizePx.width.toFloat().coerceAtLeast(1f),
                                screenHeightPx = homeScreenSizePx.height.toFloat().coerceAtLeast(1f),
                                density = density.density,
                                entryIds = bedtimeSpotifyEntryIds,
                            )
                            val slot = layout.slots.firstOrNull { it.entryId == activeBedtimeRadialSlotId }
                            val selectedTarget = resolveBedtimeSpotifyRadialTarget(
                                slot = slot,
                                playlists = state.preferences.spotifySleepPlaylists,
                            )
                            if (selectedTarget != null) {
                                isBedtimeRadialMenuOpen = false
                                isBedtimeRadialTapMode = false
                                bedtimeRadialMovedOut = false
                                activeBedtimeRadialSlotId = null
                                when (selectedTarget) {
                                    BedtimeSpotifyRadialTarget.Settings -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenBedtimeSpotifySettings()
                                    }
                                    is BedtimeSpotifyRadialTarget.Playlist -> {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPlayBedtimeSpotifyPlaylist(selectedTarget.playlist)
                                    }
                                }
                            } else if (bedtimeRadialMovedOut) {
                                isBedtimeRadialMenuOpen = false
                                isBedtimeRadialTapMode = false
                                bedtimeRadialMovedOut = false
                                activeBedtimeRadialSlotId = null
                            } else {
                                // Long-press released inside center deadzone -> stay open for tapping slots
                                isBedtimeRadialTapMode = true
                            }
                        },
                        modifier = Modifier.onGloballyPositioned { coords ->
                            bedtimeSpotifyBoundsInRoot = coords.boundsInRoot()
                        },
                    )
                }
            }

            // 5-action circular floating button unlocked for full-screen 2D positioning within safe bounds
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val buttonSizePx = with(density) { 60.dp.toPx() }
                val padLeftPx = maxOf(radialSafeInsets.leftPx, with(density) { 24.dp.toPx() })
                val padRightPx = maxOf(radialSafeInsets.rightPx, with(density) { 24.dp.toPx() })
                val padTopPx = maxOf(
                    radialSafeInsets.topPx + with(density) { 8.dp.toPx() },
                    with(density) { 20.dp.toPx() },
                )
                val padBottomPx = radialSafeInsets.bottomPx + with(density) { 22.dp.toPx() }

                val minXPx = padLeftPx
                val maxXPx = (constraints.maxWidth.toFloat() - padRightPx - buttonSizePx).coerceAtLeast(minXPx)
                val minYPx = padTopPx
                val maxYPx = (constraints.maxHeight.toFloat() - padBottomPx - buttonSizePx).coerceAtLeast(minYPx)
                val travelXPx = (maxXPx - minXPx).coerceAtLeast(0f)
                val travelYPx = (maxYPx - minYPx).coerceAtLeast(0f)
                val buttonXPx = (minXPx + travelXPx * liveHorizontalBias).coerceIn(minXPx, maxXPx)
                val buttonYPx = (minYPx + travelYPx * liveVerticalBias).coerceIn(minYPx, maxYPx)
                val buttonCenterPx = if (dualButtonBoundsInRoot != Rect.Zero) {
                    dualButtonBoundsInRoot.center
                } else {
                    Offset(buttonXPx + buttonSizePx * 0.5f, buttonYPx + buttonSizePx * 0.5f)
                }
                val screenWForRim = homeScreenSizePx.width.toFloat().takeIf { it > 1f }
                    ?: constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val screenHForRim = homeScreenSizePx.height.toFloat().takeIf { it > 1f }
                    ?: constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val rimRadiusPx = with(density) { 29.dp.toPx() }
                val rimNotificationDots = remember(
                    buttonCenterPx,
                    screenWForRim,
                    screenHForRim,
                    density.density,
                    radialEntryIds,
                    radialSafeInsets,
                    state.preferences.menuIconScale,
                    radialFolderNotificationCounts,
                    rimRadiusPx,
                ) {
                    if (radialFolderNotificationCounts.isEmpty()) {
                        emptyList()
                    } else {
                        val rimLayout = computeRadialArcLayout(
                            originPx = buttonCenterPx,
                            screenWidthPx = screenWForRim,
                            screenHeightPx = screenHForRim,
                            density = density.density,
                            entryIds = radialEntryIds,
                            safeInsets = radialSafeInsets,
                            iconScale = state.preferences.menuIconScale,
                        )
                        computeRadialRimNotificationDots(
                            layout = rimLayout,
                            unreadCountByFolderId = radialFolderNotificationCounts,
                            rimRadiusPx = rimRadiusPx,
                        )
                    }
                }

                DualActionButton(
                    primaryApp = state.primaryButtonApp,
                    swipeUpApp = state.secondaryButtonApp,
                    swipeLeftApp = state.swipeLeftButtonApp,
                    swipeDownApp = state.swipeDownButtonApp,
                    swipeRightApp = state.swipeRightButtonApp,
                    iconKey = state.preferences.dualButtonIconKey,
                    appPackIcons = state.appPackIcons,
                    useMonochromeIcons = state.preferences.useMonochromeIcons,
                    surfaceOpacity = state.preferences.folderPopupOpacity,
                    isMoveMode = isButtonMoveMode,
                    isDropTargetHovering = isFolderDropHoveringButton,
                    rimNotificationDots = rimNotificationDots,
                    onTapLaunch = onTapDualButton,
                    onSwipeUpLaunch = onSwipeUpButton,
                    onSwipeLeftLaunch = onSwipeLeftButton,
                    onSwipeDownLaunch = onSwipeDownButton,
                    onSwipeRightLaunch = onSwipeRightButton,
                    onRadialStart = { originPx ->
                        isButtonSettingsMenuExpanded = false
                        emptySpaceMenuExpanded = false
                        isBedtimeRadialMenuOpen = false
                        isBedtimeRadialTapMode = false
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
                        )
                        radialGestureState = nextState
                        val hapticChanged = (nextState.activeSlotId != prevState.activeSlotId && nextState.activeSlotId != null) ||
                            (nextState.activeSubSlotId != prevState.activeSubSlotId && nextState.activeSubSlotId != null) ||
                            (nextState.notificationBoxSelection != prevState.notificationBoxSelection && nextState.notificationBoxSelection != null) ||
                            (nextState.isStackScrollLocked != prevState.isStackScrollLocked && nextState.isStackScrollLocked) ||
                            (nextState.highlightedNotificationIndex != prevState.highlightedNotificationIndex && nextState.highlightedNotificationIndex != null) ||
                            (nextState.isClearAllArmed != prevState.isClearAllArmed && nextState.isClearAllArmed)
                        if (hapticChanged) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onRadialEnd = { committed ->
                        val finalGesture = radialGestureState
                        val commitNowMs = SystemClock.uptimeMillis()
                        isRadialMenuOpen = false
                        radialGestureState = RadialFanGestureState()
                        radialClearAllPillBounds = null
                        if (committed) {
                            val activeFolderId = finalGesture.activeSlotId
                                ?.takeIf { it.startsWith("folder_") }
                                ?.removePrefix("folder_")
                            val activeSubModel = activeFolderId?.let { subArcModelsByFolderId[it] }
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
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onOpenRadialFanNotification(item)
                                                }
                                            }
                                            NotificationBoxSelection.ClearAllButton -> {
                                                if (canCommitClearNotifications(finalGesture, commitNowMs)) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onLaunchApp(pinnedApp)
                                            }
                                        }
                                        is SubArcSlot.PinnedContact -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onOpenPinnedContactQuickReply(subSlot.quickSlot)
                                        }
                                        is SubArcSlot.AdaptiveNotificationBubble -> {
                                            subSlot.notifications.firstOrNull()?.let { latest ->
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onOpenRadialFanNotification(latest)
                                            }
                                        }
                                        null -> Unit
                                    }
                                }
                                finalGesture.isClearAllArmed && finalGesture.activeSlotId == RADIAL_BUTTON_SETTINGS_ID -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClearRadialFanNotifications()
                                }
                                finalGesture.isStackScrollLocked && finalGesture.highlightedNotificationIndex != null -> {
                                    val folderId = finalGesture.activeSlotId?.removePrefix("folder_")
                                    val notifications = folderId?.let { state.radialFanNotificationsByFolderId[it] }.orEmpty()
                                    val selectedItem = notifications.getOrNull(finalGesture.highlightedNotificationIndex)
                                    if (selectedItem != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onOpenRadialFanNotification(selectedItem)
                                    } else if (folderId != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isButtonSettingsMenuExpanded = true
                                        }
                                        is RadialArcTarget.Folder -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                        if (travelXPx > 0f) {
                            liveHorizontalBias = (liveHorizontalBias + delta.x / travelXPx).coerceIn(0f, 1f)
                        }
                        if (travelYPx > 0f) {
                            liveVerticalBias = (liveVerticalBias + delta.y / travelYPx).coerceIn(0f, 1f)
                        }
                    },
                    onRepositionDragEnd = {
                        onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
                    },
                    onConfirmMoveMode = {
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
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = VeilSilver,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isButtonMoveMode,
                enter = fadeIn(veilTheme.motion.snappy.toAnimationSpec()) +
                    expandVertically(veilTheme.motion.fluid.toAnimationSpec()),
                exit = fadeOut(veilTheme.motion.snappy.toAnimationSpec()) +
                    shrinkVertically(veilTheme.motion.snappy.toAnimationSpec()),
                modifier = if (liveVerticalBias > 0.45f) {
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
                                onSetActionButtonPosition(liveHorizontalBias, liveVerticalBias)
                                isButtonMoveMode = false
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("radial_move_mode_done_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.radial_move_mode_done),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor,
                            )
                        }
                    }
                }
            }

            val showNotificationPrompt = !state.hasNotificationListenerAccess &&
                !state.isNotificationAccessPromptDismissed &&
                (state.preferences.showNotificationDots || state.preferences.showMusicPlayerOnHome) &&
                !state.isDrawerOpen &&
                !state.isSettingsOpen &&
                !state.isClockSettingsOpen &&
                !state.isWallpaperStyleOpen &&
                !state.isSeasonalStudioOpen &&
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
                        onOpenAddWidgetAtPosition(cx, cy)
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
                    id = "veil_settings",
                    label = stringResource(R.string.home_menu_veil_settings),
                    icon = Icons.Outlined.Tune,
                    testTag = "home_empty_menu_veil_settings",
                    onClick = onOpenSettings,
                ),
            )
            val rootWidthPx = homeRootCoords?.size?.width ?: with(density) { 400.dp.roundToPx() }
            val rootHeightPx = homeRootCoords?.size?.height ?: with(density) { 800.dp.roundToPx() }
            val menuWidthPx = with(density) { 236.dp.roundToPx() }
            val menuHeightEstPx = with(density) { 270.dp.roundToPx() }
            val safePadPx = with(density) { 16.dp.roundToPx() }
            val anchorX = (emptySpaceMenuTouchRootPx.x.roundToInt() - menuWidthPx / 2)
                .coerceIn(safePadPx, (rootWidthPx - menuWidthPx - safePadPx).coerceAtLeast(safePadPx))
            val anchorY = (emptySpaceMenuTouchRootPx.y.roundToInt() - menuHeightEstPx / 2)
                .coerceIn(safePadPx, (rootHeightPx - menuHeightEstPx - safePadPx).coerceAtLeast(safePadPx))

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
            val menuWidthPx = with(density) { 216.dp.roundToPx() }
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

        val activePopupFolder = visibleFolder
        if (activePopupFolder != null) {
            PinnedOpenFolderOverlay(
                folderUi = activePopupFolder,
                packBitmap = state.folderPackIcons[activePopupFolder.folder.id],
                state = state,
                widgetHost = widgetHost,
                overlaySlideFraction = folderSlideFraction.value,
                overlayAlpha = folderOverlayAlpha.value,
                scrimAlpha = folderScrimAlpha.value,
                isClosing = isClosingFolder,
                onCollapseToHome = onCollapseAllFolders,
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
            )
        }

        val showQuickReplyBubbles = (state.preferences.quickReplyBubblesEnabled || state.expandedContactBubbleId != null) &&
            state.contactBubbles.isNotEmpty() &&
            !state.isDrawerOpen &&
            !state.isSettingsOpen &&
            !state.isClockSettingsOpen &&
            !state.isWallpaperStyleOpen &&
            !state.isSeasonalStudioOpen &&
            !hasExpandedFolder &&
            state.shadeStage == 0 &&
            !state.isEdgePanelOpen
        if (showQuickReplyBubbles) {
            QuickReplyContactBubblesOverlay(
                bubbles = state.contactBubbles,
                expandedBubbleId = state.expandedContactBubbleId,
                draftsByThreadId = state.bubbleReplyDrafts,
                anchorXFraction = state.preferences.quickReplyAnchorXFraction,
                anchorYFraction = state.preferences.quickReplyAnchorYFraction,
                surfaceOpacity = state.preferences.folderPopupOpacity,
                onTapBubble = onTapContactBubble,
                onCollapseBubble = onCollapseContactBubble,
                onSwipeLeftBubble = onSwipeLeftContactBubble,
                onSwipeRightBubble = onSwipeRightContactBubble,
                onPersistAnchorPosition = onPersistContactBubbleAnchor,
                onDraftChange = onContactBubbleDraftChange,
                onLaunchVoiceInput = onLaunchContactBubbleVoice,
                onSendReply = onSendContactBubbleReply,
                onOpenConversation = onOpenContactBubbleConversation,
                onOverlayBoundsChanged = { bounds -> quickReplyBoundsInRoot = bounds },
            )
        } else if (quickReplyBoundsInRoot.isNotEmpty()) {
            quickReplyBoundsInRoot = emptyList()
        }

        val showHealthEdgePill = state.preferences.healthEdgePillEnabled &&
            !state.isDrawerOpen &&
            !state.isSettingsOpen &&
            !state.isClockSettingsOpen &&
            !state.isWallpaperStyleOpen &&
            !state.isSeasonalStudioOpen &&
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
            surfaceOpacity = state.preferences.folderPopupOpacity,
            healthMetrics = state.healthMetrics,
            onToggleExpanded = {
                val nextExpanded = !isHealthPillExpanded
                if (nextExpanded) {
                    emptySpaceMenuExpanded = false
                    onRefreshHealthMetrics()
                }
                isHealthPillExpanded = nextExpanded
            },
            onCollapse = { isHealthPillExpanded = false },
            onPersistPosition = onPersistHealthEdgePillPosition,
            onConnectHealthConnect = onConnectHealthConnect,
            onOverlayBoundsChanged = { bounds -> healthEdgePillBoundsInRoot = bounds },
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
            handleOpacity = state.preferences.folderPopupOpacity,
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
            panelOpacity = state.preferences.folderPopupOpacity,
            appPackIcons = state.appPackIcons,
            showNotificationDots = state.preferences.showNotificationDots,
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

private fun Modifier.verticalFadingEdge(
    fadeTop: Boolean,
    fadeBottom: Boolean,
    topFadeHeight: Dp = 16.dp,
    bottomFadeHeight: Dp = 28.dp,
): Modifier {
    if (!fadeTop && !fadeBottom) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val heightPx = size.height
            if (heightPx <= 0f) return@drawWithContent
            val topPx = if (fadeTop) minOf(topFadeHeight.toPx(), heightPx * 0.4f) else 0f
            val bottomPx = if (fadeBottom) minOf(bottomFadeHeight.toPx(), heightPx * 0.4f) else 0f
            val topFraction = (topPx / heightPx).coerceIn(0f, 0.45f)
            val bottomStartFraction = (1f - bottomPx / heightPx).coerceIn(0.55f, 1f)

            val stops = buildList {
                if (fadeTop && topFraction > 0f) {
                    add(0f to Color.Transparent)
                    add(topFraction to Color.Black)
                } else {
                    add(0f to Color.Black)
                }
                if (fadeBottom && bottomStartFraction < 1f) {
                    add(bottomStartFraction to Color.Black)
                    add(1f to Color.Transparent)
                } else {
                    add(1f to Color.Black)
                }
            }.toTypedArray()

            drawRect(
                brush = Brush.verticalGradient(*stops),
                blendMode = BlendMode.DstIn,
            )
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
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
private fun UnreadIndicatorDot(
    size: Dp,
    modifier: Modifier = Modifier,
    count: Int = 1,
    withDarkBorder: Boolean = false,
    scale: Float = 1f,
) {
    val accentColor = LocalVeilAccent.current
    val cdUnread = stringResource(R.string.cd_unread_indicator)
    if (count > 1) {
        val countLabel = if (count > 99) "99+" else "$count"
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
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
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0A0D12),
            )
        }
    } else {
        Box(
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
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
private fun FreeformMusicPlayerItem(
    playback: com.example.model.MusicPlaybackState,
    musicApp: AppItem?,
    savedXdp: Float,
    savedYdp: Float,
    pushOffsetYdp: Float = 0f,
    canvasMaxWidthDp: Float,
    canvasMaxHeightDp: Float,
    canvasMinYDp: Float = 0f,
    onItemDragFinished: () -> Unit,
    onReportRestingBounds: (String, Rect) -> Unit,
    onReportLayoutCandidate: (HomeNotificationLayoutCandidate) -> Unit,
    onCommitPosition: (Float, Float) -> Unit,
    onOpenMusicApp: () -> Unit,
    onRewind15: () -> Unit,
    onPlayPause: () -> Unit,
    onFastForward15: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDismissOnly: () -> Unit,
    onStopAndClose: () -> Unit,
) {
    val itemId = "music_player"
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var liveXdp by remember { mutableFloatStateOf(savedXdp) }
    var liveYdp by remember { mutableFloatStateOf(savedYdp) }
    var isDragging by remember { mutableStateOf(false) }
    var isHorizontalSwiping by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }
    var activeSwipePx by remember { mutableStateOf<Float?>(null) }
    val swipeOffsetAnimatable = remember { Animatable(0f) }
    var scrubberBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var isScrubbing by remember { mutableStateOf(false) }
    var measuredWidthDp by remember { mutableFloatStateOf(minOf(canvasMaxWidthDp, 320f)) }
    var measuredHeightDp by remember { mutableFloatStateOf(72f) }
    val animatedPushOffsetYdp by animateFloatAsState(
        targetValue = if (isDragging) 0f else pushOffsetYdp,
        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
        label = "music_player_push_y",
    )
    val latestPushOffset by rememberUpdatedState(animatedPushOffsetYdp)
    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.04f else 1f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "music_player_drag_scale",
    )

    val latestCommit by rememberUpdatedState(onCommitPosition)
    val latestDragFinished by rememberUpdatedState(onItemDragFinished)
    val latestOnDismissOnly by rememberUpdatedState(onDismissOnly)
    val latestOnStopAndClose by rememberUpdatedState(onStopAndClose)
    val latestScrubberBounds by rememberUpdatedState(scrubberBoundsInRoot)
    val latestIsScrubbing by rememberUpdatedState(isScrubbing)
    var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestCoords by rememberUpdatedState(itemCoords)

    LaunchedEffect(savedXdp, savedYdp) {
        if (!isDragging) {
            liveXdp = savedXdp
            liveYdp = savedYdp
        }
    }

    val freeformBounds = computeFreeformMediaPlayerBounds(
        canvasMaxWidthDp = canvasMaxWidthDp,
        canvasMinYDp = canvasMinYDp,
        canvasMaxHeightDp = canvasMaxHeightDp,
        itemWidthDp = measuredWidthDp,
        itemHeightDp = measuredHeightDp,
    )

    LaunchedEffect(
        liveXdp,
        liveYdp,
        animatedPushOffsetYdp,
        measuredWidthDp,
        measuredHeightDp,
        freeformBounds,
        isDragging,
    ) {
        if (!isDragging) {
            val restX = liveXdp.coerceIn(freeformBounds.minXdp, freeformBounds.maxXdp)
            val restY = (liveYdp + animatedPushOffsetYdp).coerceIn(
                freeformBounds.minYdp,
                freeformBounds.maxYdp,
            )
            onReportRestingBounds(
                itemId,
                Rect(restX, restY, restX + measuredWidthDp, restY + measuredHeightDp),
            )
            onReportLayoutCandidate(
                HomeNotificationLayoutCandidate(
                    itemId = itemId,
                    restingLeftDp = restX,
                    restingTopDp = restY,
                    baseWidthDp = measuredWidthDp,
                    baseHeightDp = measuredHeightDp,
                    expandedLeftDp = restX,
                    expandedRightDp = restX + measuredWidthDp,
                    expandedHeightDp = measuredHeightDp,
                    isShowingPreview = false,
                ),
            )
        }
    }

    val displayedXdp = liveXdp.coerceIn(freeformBounds.minXdp, freeformBounds.maxXdp)
    val displayedYdp = if (isDragging) {
        liveYdp.coerceIn(freeformBounds.minYdp, freeformBounds.maxYdp)
    } else {
        (liveYdp + animatedPushOffsetYdp).coerceIn(freeformBounds.minYdp, freeformBounds.maxYdp)
    }
    val currentSwipeOffsetPx = if (isDragging) 0f else (activeSwipePx ?: swipeOffsetAnimatable.value)
    val playerWidthPx = with(density) { measuredWidthDp.dp.toPx() }.coerceAtLeast(1f)
    val swipeAlpha = if (isDragging) {
        1f
    } else {
        (1f - (abs(currentSwipeOffsetPx) / (playerWidthPx * 1.2f))).coerceIn(0f, 1f)
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = with(density) { displayedXdp.dp.roundToPx() },
                    y = with(density) { displayedYdp.dp.roundToPx() },
                )
            }
            .graphicsLayer {
                translationX = currentSwipeOffsetPx
                alpha = swipeAlpha
                scaleX = dragScale
                scaleY = dragScale
                shadowElevation = if (isDragging) with(density) { 18.dp.toPx() } else 0f
                shape = RoundedCornerShape(20.dp)
            }
            .widthIn(max = minOf(canvasMaxWidthDp, 320f).dp)
            .zIndex(if (isDragging) 25f else 1f)
            .onSizeChanged { sz ->
                measuredWidthDp = sz.width / density.density
                measuredHeightDp = sz.height / density.density
            }
            .onGloballyPositioned { coords ->
                itemCoords = coords
            }
            .pointerInput(itemId, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                fun toRoot(localPos: Offset): Offset =
                    latestCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (isDismissing) {
                        return@awaitEachGesture
                    }
                    val anchorRootPos = toRoot(down.position)
                    val scrubberRect = latestScrubberBounds
                    if (scrubberRect != Rect.Zero && scrubberRect.contains(anchorRootPos)) {
                        // Touch originated in the progress bar hit area: protect scrubbing from card swipe/drag.
                        return@awaitEachGesture
                    }

                    val touchSlop = viewConfiguration.touchSlop
                    val holdJitterSlop = (touchSlop * 1.4f).coerceAtLeast(20f)
                    val dragBreakSlop = (touchSlop * 0.45f).coerceAtLeast(5f)
                    val holdTimeoutMs = minOf(viewConfiguration.longPressTimeoutMillis, 200L)
                    var movedBeforeTimeout = false
                    var startedHorizontalSwipe = false
                    var releasedBeforeTimeout = false
                    var lastMovedRootPos = anchorRootPos
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, anchorRootPos)

                    val earlyExit = withTimeoutOrNull(holdTimeoutMs) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                releasedBeforeTimeout = true
                                break
                            }
                            val currentRootPos = toRoot(change.position)
                            velocityTracker.addPosition(change.uptimeMillis, currentRootPos)
                            val delta = currentRootPos - anchorRootPos
                            val absDx = abs(delta.x)
                            val absDy = abs(delta.y)
                            if (absDx > touchSlop && absDx > absDy * 1.25f && !latestIsScrubbing) {
                                startedHorizontalSwipe = true
                                lastMovedRootPos = currentRootPos
                                event.changes.forEach { it.consume() }
                                break
                            }
                            if (delta.getDistance() > holdJitterSlop) {
                                movedBeforeTimeout = true
                                break
                            }
                        }
                        true
                    }

                    if (startedHorizontalSwipe && !isDragging) {
                        isHorizontalSwiping = true
                        val baseOffsetPx = swipeOffsetAnimatable.value
                        val widthPx = with(density) { measuredWidthDp.dp.toPx() }.coerceAtLeast(1f)
                        val distanceThresholdPx = widthPx * 0.30f
                        val flingVelocityThresholdPx = with(density) { 600.dp.toPx() }
                        val initialDragPx = baseOffsetPx + (lastMovedRootPos.x - anchorRootPos.x)
                        activeSwipePx = initialDragPx
                        var crossedThreshold = abs(initialDragPx) >= distanceThresholdPx
                        if (crossedThreshold) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                event.changes.forEach { it.consume() }
                                isHorizontalSwiping = false
                                val finalPx = activeSwipePx ?: swipeOffsetAnimatable.value
                                coroutineScope.launch {
                                    swipeOffsetAnimatable.snapTo(finalPx)
                                    activeSwipePx = null
                                    swipeOffsetAnimatable.animateTo(
                                        targetValue = 0f,
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                    )
                                }
                                break
                            }
                            event.changes.forEach { it.consume() }
                            val currentRootPos = toRoot(change.position)
                            velocityTracker.addPosition(change.uptimeMillis, currentRootPos)
                            val currentDragPx = baseOffsetPx + (currentRootPos.x - anchorRootPos.x)

                            if (!change.pressed) {
                                isHorizontalSwiping = false
                                val velocityX = velocityTracker.calculateVelocity().x
                                val shouldDismissLeft =
                                    (currentDragPx <= -distanceThresholdPx && velocityX < flingVelocityThresholdPx) ||
                                        (currentDragPx < -touchSlop && velocityX <= -flingVelocityThresholdPx)
                                val shouldDismissRight =
                                    (currentDragPx >= distanceThresholdPx && velocityX > -flingVelocityThresholdPx) ||
                                        (currentDragPx > touchSlop && velocityX >= flingVelocityThresholdPx)

                                if (shouldDismissLeft || shouldDismissRight) {
                                    isDismissing = true
                                    if (!crossedThreshold) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val minOffscreenPx = widthPx + with(density) { 48.dp.toPx() }
                                    val targetOffscreenPx = if (shouldDismissRight) {
                                        with(density) { ((canvasMaxWidthDp - displayedXdp) + 48f).dp.toPx() }
                                            .coerceAtLeast(minOffscreenPx)
                                    } else {
                                        -(with(density) { (displayedXdp + measuredWidthDp + 48f).dp.toPx() }
                                            .coerceAtLeast(minOffscreenPx))
                                    }
                                    coroutineScope.launch {
                                        swipeOffsetAnimatable.snapTo(currentDragPx)
                                        activeSwipePx = null
                                        swipeOffsetAnimatable.animateTo(
                                            targetValue = targetOffscreenPx,
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                easing = FastOutLinearInEasing,
                                            ),
                                        )
                                        if (shouldDismissRight) {
                                            latestOnStopAndClose()
                                        } else {
                                            latestOnDismissOnly()
                                        }
                                    }
                                } else {
                                    coroutineScope.launch {
                                        swipeOffsetAnimatable.snapTo(currentDragPx)
                                        activeSwipePx = null
                                        swipeOffsetAnimatable.animateTo(
                                            targetValue = 0f,
                                            animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        )
                                    }
                                }
                                break
                            }

                            activeSwipePx = currentDragPx
                            val nowCrossed = abs(currentDragPx) >= distanceThresholdPx
                            if (nowCrossed != crossedThreshold) {
                                crossedThreshold = nowCrossed
                                if (nowCrossed) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    } else if (earlyExit == null && !movedBeforeTimeout && !releasedBeforeTimeout) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startBounds = computeFreeformMediaPlayerBounds(
                            canvasMaxWidthDp = canvasMaxWidthDp,
                            canvasMinYDp = canvasMinYDp,
                            canvasMaxHeightDp = canvasMaxHeightDp,
                            itemWidthDp = measuredWidthDp,
                            itemHeightDp = measuredHeightDp,
                        )
                        val originalLiveYdp = liveYdp
                        val dragStartX = liveXdp.coerceIn(startBounds.minXdp, startBounds.maxXdp)
                        val dragStartY = (liveYdp + latestPushOffset)
                            .coerceIn(startBounds.minYdp, startBounds.maxYdp)
                        liveXdp = dragStartX
                        liveYdp = dragStartY
                        activeSwipePx = null
                        coroutineScope.launch { swipeOffsetAnimatable.snapTo(0f) }
                        isDragging = true
                        var hasMoved = false
                        val dragStartRootPos = anchorRootPos

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            event.changes.forEach { it.consume() }
                            if (!change.pressed) {
                                isDragging = false
                                latestDragFinished()
                                if (hasMoved) {
                                    latestCommit(liveXdp, liveYdp)
                                } else {
                                    liveYdp = originalLiveYdp
                                }
                                break
                            }
                            val currentRootPos = toRoot(change.position)
                            if (!hasMoved) {
                                if ((currentRootPos - anchorRootPos).getDistance() > dragBreakSlop) {
                                    hasMoved = true
                                }
                            }
                            if (hasMoved) {
                                val dragBounds = computeFreeformMediaPlayerBounds(
                                    canvasMaxWidthDp = canvasMaxWidthDp,
                                    canvasMinYDp = canvasMinYDp,
                                    canvasMaxHeightDp = canvasMaxHeightDp,
                                    itemWidthDp = measuredWidthDp,
                                    itemHeightDp = measuredHeightDp,
                                )
                                val rawX = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                    .coerceIn(dragBounds.minXdp, dragBounds.maxXdp)
                                val rawY = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                    .coerceIn(dragBounds.minYdp, dragBounds.maxYdp)
                                liveXdp = rawX
                                liveYdp = rawY
                            }
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            },
    ) {
        HomeMusicPlayerCard(
            playback = playback,
            musicApp = musicApp,
            onOpenMusicApp = onOpenMusicApp,
            onRewind15 = onRewind15,
            onPlayPause = onPlayPause,
            onFastForward15 = onFastForward15,
            onSeekTo = onSeekTo,
            onScrubberBoundsInRootChanged = { rect ->
                scrubberBoundsInRoot = rect
            },
            onScrubbingChanged = { scrubbing ->
                isScrubbing = scrubbing
            },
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
                                fontWeight = resolveSmartDesktopFontWeight(
                                    adaptiveLabelColor,
                                    if (hasUnread) FontWeight.Bold else MaterialTheme.typography.titleMedium.fontWeight,
                                ),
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
                                fontWeight = resolveSmartDesktopFontWeight(
                                    adaptiveSecondaryLabelColor,
                                    MaterialTheme.typography.bodyMedium.fontWeight,
                                ),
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
                                fontWeight = resolveSmartDesktopFontWeight(
                                    adaptiveLabelColor,
                                    if (hasUnread) FontWeight.Bold else MaterialTheme.typography.titleMedium.fontWeight,
                                ),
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
                                fontWeight = resolveSmartDesktopFontWeight(
                                    adaptiveSecondaryLabelColor,
                                    MaterialTheme.typography.bodyMedium.fontWeight,
                                ),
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
    val masterAccent = LocalMasterAccentColor.current
    val baseFolderColor = UnifiedVeilColorScale.colorFromArgb(globalFolderColorArgb) ?: masterAccent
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
                                fontWeight = resolveSmartDesktopFontWeight(
                                    adaptiveLabelColor,
                                    if (showFolderUnread) {
                                        FontWeight.Bold
                                    } else {
                                        MaterialTheme.typography.titleMedium.fontWeight
                                    },
                                ),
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
                                    fontWeight = resolveSmartDesktopFontWeight(
                                        adaptiveSecondaryLabelColor,
                                        MaterialTheme.typography.labelSmall.fontWeight,
                                    ),
                                    shadow = adaptiveSecondaryTextShadow,
                                ),
                                color = adaptiveSecondaryLabelColor,
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_folder_expand),
                            tint = if (folderUi.isExpanded) adaptiveFolderTint else adaptiveSecondaryLabelColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    if (showFolderLabels) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_folder_expand),
                            tint = if (folderUi.isExpanded) adaptiveFolderTint else adaptiveSecondaryLabelColor,
                            modifier = Modifier.size(18.dp),
                        )
                        if (!showFolderUnread) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${folderUi.apps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = resolveSmartDesktopFontWeight(
                                        adaptiveSecondaryLabelColor,
                                        MaterialTheme.typography.labelSmall.fontWeight,
                                    ),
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
                                fontWeight = resolveSmartDesktopFontWeight(
                                    adaptiveLabelColor,
                                    if (showFolderUnread) {
                                        FontWeight.Bold
                                    } else {
                                        MaterialTheme.typography.titleMedium.fontWeight
                                    },
                                ),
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
                        icon = Icons.Outlined.PlaylistAdd,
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
                        fontWeight = resolveSmartDesktopFontWeight(labelColor, FontWeight.SemiBold),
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
                            fontWeight = resolveSmartDesktopFontWeight(
                                secondaryLabelColor,
                                MaterialTheme.typography.bodyMedium.fontWeight,
                            ),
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
                        fontWeight = resolveSmartDesktopFontWeight(labelColor, FontWeight.SemiBold),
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
                            fontWeight = resolveSmartDesktopFontWeight(
                                secondaryLabelColor,
                                MaterialTheme.typography.bodyMedium.fontWeight,
                            ),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedOpenFolderOverlay(
    folderUi: HomeFolderUi,
    packBitmap: ImageBitmap?,
    state: LauncherUiState,
    widgetHost: LauncherWidgetHost,
    overlaySlideFraction: Float,
    overlayAlpha: Float,
    scrimAlpha: Float,
    isClosing: Boolean,
    onCollapseToHome: () -> Unit,
    onStartReorder: () -> Unit,
    onStopReorder: () -> Unit,
    onCommitFolderOrder: (List<String>) -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onRenameApp: (AppItem) -> Unit,
    onChangeAppIcon: (AppItem) -> Unit,
    onDismissUnread: (AppItem) -> Unit,
    onOpenAppInfo: (AppItem) -> Unit,
    onUninstallApp: (AppItem) -> Unit,
    onRemoveAppFromFolder: (AppItem) -> Unit,
    onClearFolderAlerts: () -> Unit,
    onRequestEditFolder: () -> Unit,
    onRequestEditFolderApps: () -> Unit,
    onRequestAddFolderWidget: () -> Unit,
    onRequestReplaceFolderWidget: () -> Unit,
    onMoveToDesktop: () -> Unit = {},
    onMoveToRadialFan: () -> Unit = {},
    onDeleteFolder: () -> Unit,
    onOpenClockSettings: () -> Unit,
    onEnterWidgetEditMode: (String) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onUpdateFolderWidgetLayout: (
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit,
    onSetFolderWidgetStackable: (Boolean) -> Unit,
    onRequestAddFolderStackPage: () -> Unit,
    onRemoveFolderStackPage: (StackedWidgetPage) -> Unit,
    onClearFolderWidget: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val popupVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.FOLDERS,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val cardOpacity = popupVisuals.spec.opacity
    val popupLuma = remember(popupVisuals, adaptiveContrast) {
        val bgLuma = adaptiveContrast.wallpaperLuminance.coerceIn(0f, 1f)
        val baseLuma = bgLuma + (popupVisuals.baseColor.luminance() - bgLuma) * popupVisuals.baseColor.alpha
        if (popupVisuals.scrimColor.alpha > 0.001f) {
            baseLuma + (popupVisuals.scrimColor.luminance() - baseLuma) * popupVisuals.scrimColor.alpha
        } else {
            baseLuma
        }.coerceIn(0f, 1f)
    }
    val popupIsLight = !adaptiveContrast.isOverrideActive &&
        popupVisuals.effectiveContentColor.luminance() < 0.45f
    val density = LocalDensity.current
    val popupTextShadow: Shadow? = null
    val defaultPopupInk = remember(popupLuma, popupIsLight, adaptiveContrast) {
        if (adaptiveContrast.isOverrideActive) {
            Color.White
        } else {
            resolveAdaptiveColor(
                baseColor = if (popupIsLight) Color(0xFF0F172A) else VeilSilver,
                backgroundLuminance = popupLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = popupIsLight,
            )
        }
    }
    val customAppIconTint = remember(state.preferences.appIconColorArgb, masterAccent, adaptiveContrast, popupLuma, popupIsLight) {
        if (adaptiveContrast.isOverrideActive && state.preferences.appIconColorArgb == null) {
            Color.White
        } else {
            (UnifiedVeilColorScale.colorFromArgb(state.preferences.appIconColorArgb) ?: masterAccent)?.let { base ->
                resolveAdaptiveColor(
                    baseColor = base,
                    backgroundLuminance = popupLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = popupIsLight,
                )
            }
        }
    }
    val effectiveLabelColor = remember(state.preferences.labelFontColorArgb, masterAccent, adaptiveContrast, popupLuma, popupIsLight) {
        if (adaptiveContrast.isOverrideActive && state.preferences.labelFontColorArgb == null) {
            Color.White
        } else {
            resolveAdaptiveColor(
                baseColor = UnifiedVeilColorScale.colorFromArgb(state.preferences.labelFontColorArgb)
                    ?: masterAccent
                    ?: if (popupIsLight) Color(0xFF0F172A) else VeilSilver,
                backgroundLuminance = popupLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = popupIsLight,
            )
        }
    }
    val mutedLabelColor = remember(popupLuma, popupIsLight, adaptiveContrast, effectiveLabelColor) {
        if (adaptiveContrast.isOverrideActive) {
            Color(0xFFF8FAFC).copy(alpha = 0.88f)
        } else {
            resolveAdaptiveColor(
                baseColor = if (popupIsLight) Color(0xFF475569) else effectiveLabelColor.copy(alpha = 0.78f),
                backgroundLuminance = popupLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = popupIsLight,
            )
        }
    }
    val isRightAligned = false
    val isReordering = state.reorderingFolderId == folderUi.folder.id
    val isTileLayout = state.preferences.folderPopupLayout == FolderPopupLayout.TILE
    val tileColumns = 4
    val showTileLabels = state.preferences.folderPopupShowLabels

    BackHandler(enabled = !isClosing && state.editingWidgetKey == null) {
        if (isReordering) {
            onStopReorder()
        } else {
            onCollapseToHome()
        }
    }

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val userManager = remember(context) {
        context.getSystemService(Context.USER_SERVICE) as? UserManager
    }
    val myUserHandle = remember { Process.myUserHandle() }
    var workUserHandle by remember(userManager) {
        mutableStateOf(resolveWorkUserHandle(userManager, myUserHandle))
    }
    var isWorkProfileActive by remember(folderUi.folder.id, workUserHandle) {
        mutableStateOf(
            if (userManager != null && workUserHandle != null) {
                !runCatching { userManager.isQuietModeEnabled(workUserHandle) }.getOrDefault(false)
            } else {
                true
            },
        )
    }
    DisposableEffect(context, userManager, folderUi.folder.id) {
        if (userManager == null) {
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
    val showWorkProfileSwitch = shouldShowWorkProfileToggle(
        folderName = folderUi.folder.name,
        apps = folderUi.apps,
        hasManagedWorkProfile = workUserHandle != null,
    )
    val isWorkProfilePaused = workUserHandle != null && !isWorkProfileActive
    val resolvedFolderBaseColor = UnifiedVeilColorScale.colorFromArgb(state.preferences.globalFolderColorArgb)
        ?: masterAccent
    val hasExplicitFolderColor = resolvedFolderBaseColor != null || adaptiveContrast.isOverrideActive
    val resolvedFolderTint = if (adaptiveContrast.isOverrideActive) {
        Color.White
    } else {
        resolveAdaptiveColor(
            baseColor = resolvedFolderBaseColor ?: accentColor,
            backgroundLuminance = popupLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = popupIsLight,
        )
    }
    val folderWidgetKey = "folder_${folderUi.folder.id}"
    val showFolderUnread = state.preferences.showNotificationDots && folderUi.hasUnread
    val iconScale = state.preferences.menuIconScale
    val baseFolderAppIcon = 28f
    val folderAppIconSize = (baseFolderAppIcon * iconScale).dp
    val minFolderAppRowHeight = maxOf(48f, baseFolderAppIcon * iconScale + 14f).dp
    val tileIconSize = if (tileColumns == 4) 45.dp else 50.dp
    val unreadMessages = state.unreadMessagesByBadgeKey

    var allowItemEntranceStagger by remember(folderUi.folder.id) { mutableStateOf(true) }
    LaunchedEffect(folderUi.folder.id) {
        allowItemEntranceStagger = true
        delay(280L)
        allowItemEntranceStagger = false
    }

    val clampedScrimFactor = (cardOpacity / 0.75f).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Color.Black.copy(
                    alpha = if (cardOpacity > 0.02f) 0.25f * scrimAlpha * clampedScrimFactor else 0f,
                ),
            )
            .clickable(
                enabled = !isClosing,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapseToHome,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        val maxCardHeight = (maxHeight - 168.dp).coerceIn(240.dp, 540.dp)

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .heightIn(max = maxCardHeight),
        ) {
            val folderPopupShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = size.height * overlaySlideFraction
                        alpha = overlayAlpha
                    }
                    .veilSurface(
                        tier = VeilSurfaceTier.ELEVATED,
                        componentKey = VeilComponentKeys.FOLDERS,
                        shape = folderPopupShape,
                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("open_folder_card_${folderUi.folder.id}"),
                shape = folderPopupShape,
                color = Color.Transparent,
                border = null,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    var showHeaderHoldMenu by remember(folderUi.folder.id) { mutableStateOf(false) }
                    var headerHoldMenuFocusable by remember(folderUi.folder.id) { mutableStateOf(false) }
                    val headerMenuActions = buildList {
                        add(
                            FloatingMenuAction(
                                id = "edit_folder",
                                label = stringResource(R.string.folder_action_edit),
                                icon = Icons.Outlined.Edit,
                                testTag = "open_folder_menu_edit_${folderUi.folder.id}",
                                onClick = onRequestEditFolder,
                            ),
                        )
                        add(
                            FloatingMenuAction(
                                id = "add_apps",
                                label = stringResource(R.string.folder_action_add_apps),
                                icon = Icons.Outlined.PlaylistAdd,
                                testTag = "open_folder_menu_add_apps_${folderUi.folder.id}",
                                onClick = onRequestEditFolderApps,
                            ),
                        )
                        if (folderUi.apps.isNotEmpty() && folderUi.hasUnread) {
                            add(
                                FloatingMenuAction(
                                    id = "clear_alerts",
                                    label = stringResource(R.string.folder_action_clear_alerts),
                                    icon = Icons.Outlined.DoneAll,
                                    testTag = "open_folder_menu_clear_alerts_${folderUi.folder.id}",
                                    onClick = onClearFolderAlerts,
                                ),
                            )
                        }
                        add(
                            FloatingMenuAction(
                                id = "add_widget",
                                label = stringResource(R.string.folder_action_add_widget),
                                icon = Icons.Outlined.Widgets,
                                testTag = "open_folder_menu_add_widget_${folderUi.folder.id}",
                                onClick = onRequestAddFolderWidget,
                            ),
                        )
                        if (folderUi.folder.topWidget != null) {
                            add(
                                FloatingMenuAction(
                                    id = "replace_widget",
                                    label = stringResource(R.string.folder_action_replace_widget),
                                    icon = Icons.Outlined.SwapHoriz,
                                    testTag = "open_folder_menu_replace_widget_${folderUi.folder.id}",
                                    onClick = onRequestReplaceFolderWidget,
                                ),
                            )
                            add(
                                FloatingMenuAction(
                                    id = "remove_widget",
                                    label = stringResource(R.string.folder_action_remove_widget),
                                    icon = Icons.Outlined.DeleteOutline,
                                    isDestructive = true,
                                    testTag = "open_folder_menu_remove_widget_${folderUi.folder.id}",
                                    onClick = onClearFolderWidget,
                                ),
                            )
                        }
                        if (folderUi.folder.showInRadialFan) {
                            add(
                                FloatingMenuAction(
                                    id = "move_to_desktop",
                                    label = stringResource(R.string.folder_action_move_to_desktop),
                                    icon = Icons.Outlined.Home,
                                    testTag = "open_folder_menu_move_to_desktop_${folderUi.folder.id}",
                                    onClick = {
                                        onMoveToDesktop()
                                        onCollapseToHome()
                                    },
                                ),
                            )
                        } else {
                            add(
                                FloatingMenuAction(
                                    id = "move_to_fan",
                                    label = stringResource(R.string.folder_action_move_to_fan),
                                    icon = Icons.Outlined.RadioButtonChecked,
                                    testTag = "open_folder_menu_move_to_fan_${folderUi.folder.id}",
                                    onClick = {
                                        onMoveToRadialFan()
                                        onCollapseToHome()
                                    },
                                ),
                            )
                        }
                        add(
                            FloatingMenuAction(
                                id = "delete_folder",
                                label = stringResource(R.string.folder_action_delete_folder),
                                icon = Icons.Outlined.DeleteOutline,
                                isDestructive = true,
                                testTag = "open_folder_menu_delete_${folderUi.folder.id}",
                                onClick = onDeleteFolder,
                            ),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        enabled = !isClosing && !isReordering,
                                        onClick = {},
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            headerHoldMenuFocusable = true
                                            showHeaderHoldMenu = true
                                        },
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .testTag("open_folder_header_${folderUi.folder.id}"),
                            ) {
                                val effectiveOpenFolderTint = if (showFolderUnread) UnreadFolderOrange else resolvedFolderTint
                                val openFolderPackFilter = remember(
                                    showFolderUnread,
                                    hasExplicitFolderColor,
                                    resolvedFolderTint,
                                ) {
                                    when {
                                        showFolderUnread -> monochromeTintColorFilter(UnreadFolderOrange)
                                        hasExplicitFolderColor -> monochromeTintColorFilter(resolvedFolderTint)
                                        else -> null
                                    }
                                }
                                if (packBitmap != null) {
                                    Image(
                                        bitmap = packBitmap,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        colorFilter = openFolderPackFilter,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    FolderVectorGlyph(
                                        iconKey = folderUi.folder.iconKey,
                                        useFilledColor = state.preferences.useFilledColorIcons,
                                        tint = effectiveOpenFolderTint,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = folderUi.folder.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (showFolderUnread) {
                                            FontWeight.Bold
                                        } else {
                                            MaterialTheme.typography.titleMedium.fontWeight
                                        },
                                        shadow = popupTextShadow,
                                    ),
                                    color = effectiveLabelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (showFolderUnread) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    UnreadIndicatorDot(size = 6.dp)
                                }
                            }
                            if (showWorkProfileSwitch) {
                                val workActiveBlue = Color(0xFF1A73E8)
                                val defaultLauncherToastMsg = stringResource(R.string.work_profile_default_launcher_required)
                                val workStatusText = if (isWorkProfileActive) {
                                    stringResource(R.string.work_profile_status_active)
                                } else {
                                    stringResource(R.string.work_profile_status_paused)
                                }
                                val workSwitchCd = if (isWorkProfileActive) {
                                    stringResource(R.string.cd_work_profile_toggle_pause)
                                } else {
                                    stringResource(R.string.cd_work_profile_toggle_resume)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WorkOutline,
                                        contentDescription = null,
                                        tint = if (isWorkProfileActive) workActiveBlue else mutedLabelColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = workStatusText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            shadow = popupTextShadow,
                                        ),
                                        color = if (isWorkProfileActive) workActiveBlue else mutedLabelColor,
                                        maxLines = 1,
                                    )
                                    Switch(
                                        checked = isWorkProfileActive,
                                        onCheckedChange = { newChecked ->
                                            val targetHandle = workUserHandle
                                            if (!isClosing && userManager != null && targetHandle != null) {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                                    try {
                                                        val enableQuietMode = !newChecked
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
                                                            defaultLauncherToastMsg,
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
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = workActiveBlue,
                                            checkedBorderColor = workActiveBlue,
                                            uncheckedThumbColor = mutedLabelColor,
                                            uncheckedTrackColor = Color.Transparent,
                                            uncheckedBorderColor = mutedLabelColor.copy(alpha = 0.72f),
                                        ),
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = 0.76f
                                                scaleY = 0.76f
                                            }
                                            .semantics { contentDescription = workSwitchCd }
                                            .testTag("open_folder_work_profile_switch"),
                                    )
                                }
                            }
                            if (folderUi.apps.size > 1) {
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        if (!isClosing) {
                                            if (isReordering) onStopReorder() else onStartReorder()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isReordering) {
                                                accentColor.copy(alpha = 0.20f)
                                            } else {
                                                Color.Transparent
                                            },
                                        )
                                        .testTag("open_folder_reorder_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (isReordering) Icons.Rounded.Check else Icons.Rounded.DragHandle,
                                        contentDescription = stringResource(R.string.cd_folder_reorder_toggle),
                                        tint = if (isReordering) accentColor else mutedLabelColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        FloatingGlassActionMenuPopup(
                            expanded = showHeaderHoldMenu,
                            focusable = headerHoldMenuFocusable,
                            actions = headerMenuActions,
                            onDismiss = {
                                showHeaderHoldMenu = false
                                headerHoldMenuFocusable = false
                            },
                            alignment = Alignment.TopStart,
                            offset = IntOffset(
                                x = with(density) { 4.dp.roundToPx() },
                                y = with(density) { 44.dp.roundToPx() },
                            ),
                            menuTestTag = "open_folder_header_action_menu_${folderUi.folder.id}",
                        )
                    }

                    val topWidget = folderUi.folder.topWidget
                    if (topWidget != null) {
                        WidgetSlotView(
                            slot = topWidget,
                            widgetHost = widgetHost,
                            timeText = state.timeText,
                            dateText = state.dateText,
                            weekdayShortText = state.weekdayShortText,
                            weekdayFullText = state.weekdayFullText,
                            shortDateText = state.shortDateText,
                            ordinalDateText = state.ordinalDateText,
                            nextAlarmText = state.nextAlarmText,
                            clockStyleId = state.preferences.clockStyleId,
                            clockPrimaryFontFamily = state.preferences.clockPrimaryFontFamily,
                            clockSecondaryFontFamily = state.preferences.clockSecondaryFontFamily,
                            clockTextAlignment = state.preferences.clockTextAlignment,
                            clockDarkTranslucent = state.preferences.clockDarkTranslucent,
                            widgetAppearanceMode = state.preferences.widgetAppearanceMode,
                            clockGlassOpacity = state.preferences.clockGlassOpacity,
                            clockWidgetColorArgb = state.preferences.clockWidgetColorArgb,
                            labelFontColorArgb = state.preferences.labelFontColorArgb,
                            showClockAlarm = state.preferences.showClockAlarm,
                            showClockBattery = state.preferences.showClockBattery,
                            batteryPercent = state.batteryPercent,
                            isCharging = state.isCharging,
                            weatherState = state.weatherState,
                            useFahrenheit = state.preferences.useFahrenheit,
                            fontScale = state.preferences.headerFontScale,
                            clockPrimaryFontScale = state.preferences.clockPrimaryFontScale,
                            clockSecondaryFontScale = state.preferences.clockSecondaryFontScale,
                            compact = true,
                            widgetKey = folderWidgetKey,
                            isEditing = state.editingWidgetKey == folderWidgetKey,
                            maxStackSize = WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                            onEnterEditMode = { onEnterWidgetEditMode(folderWidgetKey) },
                            onExitEditMode = onExitWidgetEditMode,
                            onCommitLayout = onUpdateFolderWidgetLayout,
                            onToggleStackable = onSetFolderWidgetStackable,
                            onRequestAddStackPage = onRequestAddFolderStackPage,
                            onRemoveStackPage = onRemoveFolderStackPage,
                            onDeleteWidget = onClearFolderWidget,
                            onOpenClockSettings = onOpenClockSettings,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onOpenWeatherApp = onOpenWeatherApp,
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .testTag("folder_top_widget_view_${folderUi.folder.id}"),
                        )
                    }

                    if (folderUi.apps.isEmpty()) {
                        Text(
                            text = stringResource(R.string.empty_folder_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = popupTextShadow),
                            color = mutedLabelColor,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        val draggableApps = remember(folderUi.folder.id) {
                            folderUi.apps.toMutableStateList()
                        }
                        val folderDragScope = rememberCoroutineScope()
                        var draggedKey by remember(folderUi.folder.id) { mutableStateOf<String?>(null) }
                        var settlingKey by remember(folderUi.folder.id) { mutableStateOf<String?>(null) }
                        val dragOffsetX = remember(folderUi.folder.id) { mutableFloatStateOf(0f) }
                        val dragOffsetY = remember(folderUi.folder.id) { mutableFloatStateOf(0f) }
                        val settleOffsetX = remember(folderUi.folder.id) { Animatable(0f) }
                        val settleOffsetY = remember(folderUi.folder.id) { Animatable(0f) }
                        var rowHeightPx by remember { mutableFloatStateOf(140f) }
                        var cellWidthPx by remember { mutableFloatStateOf(180f) }
                        var cellHeightPx by remember { mutableFloatStateOf(180f) }
                        var removeDropBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
                        var isHoveringRemoveZone by remember(folderUi.folder.id) { mutableStateOf(false) }

                        LaunchedEffect(folderUi.apps) {
                            if (draggedKey == null) {
                                draggableApps.clear()
                                draggableApps.addAll(folderUi.apps)
                            }
                        }

                        val hasUnreadAppInFolder = !isReordering &&
                            state.preferences.showNotificationDots &&
                            draggableApps.any { it.badgeKey() in folderUi.unreadBadgeKeys }
                        val notifPhase by if (hasUnreadAppInFolder) {
                            rememberInfiniteTransition(label = "folder_unread_sync").animateFloat(
                                initialValue = 0f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 1050, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart,
                                ),
                                label = "folder_unread_phase",
                            )
                        } else {
                            remember { mutableFloatStateOf(0f) }
                        }
                        val beatActive = hasUnreadAppInFolder && notifPhase <= 0.46f
                        val beatProgress = if (beatActive) notifPhase / 0.46f else 0f
                        val unreadBounceYPx = if (beatActive) {
                            with(density) { (-7f * sin(beatProgress * PI).toFloat()).dp.toPx() }
                        } else {
                            0f
                        }
                        val unreadVibrationXPx = if (beatActive) {
                            with(density) { (2.4f * sin(beatProgress * 6f * PI).toFloat()).dp.toPx() }
                        } else {
                            0f
                        }
                        val unreadVibrationRotDeg = if (beatActive) {
                            4.5f * sin(beatProgress * 6f * PI).toFloat()
                        } else {
                            0f
                        }
                        val syncedDotScale = if (beatActive) {
                            1f + 0.50f * sin(beatProgress * PI).toFloat()
                        } else {
                            1f
                        }

                        if (isReordering) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.12f))
                                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("folder_reorder_banner"),
                            ) {
                                Text(
                                    text = stringResource(R.string.folder_reorder_banner),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onStopReorder,
                                    modifier = Modifier.testTag("folder_reorder_done_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.folder_reorder_done),
                                        color = accentColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        if (isTileLayout) {
                            val gridState = rememberLazyGridState()
                            LaunchedEffect(folderUi.folder.id) {
                                gridState.scrollToItem(0)
                            }
                            val canGridScrollBackward by remember {
                                derivedStateOf { gridState.canScrollBackward }
                            }
                            val canGridScrollForward by remember {
                                derivedStateOf { gridState.canScrollForward }
                            }
                            val tileHorizontalSpacingDp = if (tileColumns == 4) 8.dp else 12.dp
                            val tileVerticalSpacingDp = if (showTileLabels) 12.dp else 8.dp
                            val tileHorizontalSpacingPx = with(density) { tileHorizontalSpacingDp.toPx() }
                            val tileVerticalSpacingPx = with(density) { tileVerticalSpacingDp.toPx() }
                            val dragShadowElevationPx = with(density) { 14.dp.toPx() }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(tileColumns),
                                state = gridState,
                                horizontalArrangement = Arrangement.spacedBy(tileHorizontalSpacingDp),
                                verticalArrangement = Arrangement.spacedBy(tileVerticalSpacingDp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalFadingEdge(
                                        fadeTop = canGridScrollBackward,
                                        fadeBottom = canGridScrollForward,
                                        topFadeHeight = 14.dp,
                                        bottomFadeHeight = 24.dp,
                                    )
                                    .testTag("open_folder_app_grid"),
                            ) {
                                gridItemsIndexed(
                                    items = draggableApps,
                                    key = { _, app -> "open_${folderUi.folder.id}_${app.componentKey}" },
                                ) { index, app ->
                                    val isDragged = draggedKey == app.componentKey
                                    val isSettling = settlingKey == app.componentKey
                                    val dragScale by animateFloatAsState(
                                        targetValue = if (isDragged) 1.08f else 1f,
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        label = "tile_drag_scale",
                                    )
                                    val appHasUnread = state.preferences.showNotificationDots &&
                                        app.badgeKey() in folderUi.unreadBadgeKeys
                                    var appMenuExpanded by remember(app.componentKey) { mutableStateOf(false) }
                                    val tileInteractionSource = remember { MutableInteractionSource() }
                                    val isPressed by tileInteractionSource.collectIsPressedAsState()
                                    val pressScale by animateFloatAsState(
                                        targetValue = if (isPressed && !isDragged && !isReordering) {
                                            veilTheme.motion.pressScale
                                        } else {
                                            1f
                                        },
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        label = "tile_press_scale",
                                    )
                                    var tileCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                                    StaggeredFolderItemContainer(
                                        folderId = folderUi.folder.id,
                                        index = index,
                                        animateOnOpen = allowItemEntranceStagger,
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isDragged) null else veilTheme.motion.fluid.toAnimationSpec(),
                                            )
                                            .zIndex(if (isDragged) 10f else if (isSettling) 5f else 0f)
                                            .graphicsLayer {
                                                translationX = when {
                                                    isDragged -> dragOffsetX.floatValue
                                                    isSettling -> settleOffsetX.value
                                                    else -> 0f
                                                }
                                                translationY = when {
                                                    isDragged -> dragOffsetY.floatValue
                                                    isSettling -> settleOffsetY.value
                                                    else -> 0f
                                                }
                                                scaleX = dragScale * pressScale
                                                scaleY = dragScale * pressScale
                                                shadowElevation = if (isDragged) dragShadowElevationPx else 0f
                                            }
                                            .onGloballyPositioned { coords ->
                                                tileCoords = coords
                                            }
                                            .onSizeChanged { size ->
                                                if (size.width > 0) cellWidthPx = size.width.toFloat()
                                                if (size.height > 0) cellHeightPx = size.height.toFloat()
                                            },
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .then(
                                                        if (isDragged) {
                                                            Modifier
                                                                .veilSurface(
                                                                    tier = VeilSurfaceTier.ELEVATED,
                                                                    shape = RoundedCornerShape(14.dp),
                                                                    wallpaperLuminance = state.adaptiveContrastStatus.wallpaperLuminance,
                                                                    isAdaptiveNightActive = adaptiveContrast.isDimOrBedtime,
                                                                )
                                                                .border(1.25.dp, accentColor, RoundedCornerShape(14.dp))
                                                        } else if (isReordering) {
                                                            Modifier.background(Color.White.copy(alpha = 0.04f))
                                                        } else {
                                                            Modifier.background(
                                                                VeilHairline.copy(alpha = if (isPressed) 0.22f else 0f),
                                                            )
                                                        },
                                                    )
                                                    .semantics(mergeDescendants = true) {
                                                        onClick(label = app.label) {
                                                            if (!isClosing && !isReordering) onLaunchApp(app)
                                                            true
                                                        }
                                                        onLongClick(label = app.label) {
                                                            if (!isClosing && !isReordering) {
                                                                appMenuExpanded = true
                                                            }
                                                            true
                                                        }
                                                    }
                                                    .folderItemGestures(
                                                        itemKey = "tile_${folderUi.folder.id}_${app.componentKey}_$tileColumns",
                                                        isReordering = isReordering,
                                                        enabled = !isClosing,
                                                        haptics = haptics,
                                                        interactionSource = tileInteractionSource,
                                                        rootCoordsProvider = { tileCoords },
                                                        onTap = { onLaunchApp(app) },
                                                        onLongPressMenu = { appMenuExpanded = true },
                                                        onStartDrag = {
                                                            if (draggableApps.any { it.componentKey == app.componentKey }) {
                                                                settlingKey = null
                                                                draggedKey = app.componentKey
                                                                dragOffsetX.floatValue = 0f
                                                                dragOffsetY.floatValue = 0f
                                                                isHoveringRemoveZone = false
                                                            }
                                                        },
                                                        onDragDelta = { dx, dy, pointerRootPos ->
                                                            val activeKey = draggedKey ?: return@folderItemGestures
                                                            dragOffsetX.floatValue += dx
                                                            dragOffsetY.floatValue += dy
                                                            isHoveringRemoveZone = !isReordering &&
                                                                removeDropBoundsInRoot != Rect.Zero &&
                                                                removeDropBoundsInRoot.contains(pointerRootPos)

                                                            val stepX = (cellWidthPx + tileHorizontalSpacingPx).coerceAtLeast(48f)
                                                            val stepY = (cellHeightPx + tileVerticalSpacingPx).coerceAtLeast(48f)
                                                            var safety = 0
                                                            while (safety++ < 8) {
                                                                val from = draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                                if (from !in draggableApps.indices) break
                                                                val col = from % tileColumns
                                                                val row = from / tileColumns
                                                                val lastRow = draggableApps.lastIndex / tileColumns
                                                                var swapped = false

                                                                if (dragOffsetX.floatValue > stepX * 0.50f &&
                                                                    col < tileColumns - 1 &&
                                                                    from + 1 < draggableApps.size
                                                                ) {
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(from + 1, moved)
                                                                    dragOffsetX.floatValue -= stepX
                                                                    swapped = true
                                                                } else if (dragOffsetX.floatValue < -stepX * 0.50f && col > 0) {
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(from - 1, moved)
                                                                    dragOffsetX.floatValue += stepX
                                                                    swapped = true
                                                                } else if (dragOffsetY.floatValue > stepY * 0.50f && row < lastRow) {
                                                                    val target = min(from + tileColumns, draggableApps.lastIndex)
                                                                    val targetCol = target % tileColumns
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(target, moved)
                                                                    dragOffsetY.floatValue -= stepY
                                                                    dragOffsetX.floatValue += (col - targetCol) * stepX
                                                                    swapped = true
                                                                } else if (dragOffsetY.floatValue < -stepY * 0.50f && from - tileColumns >= 0) {
                                                                    val target = from - tileColumns
                                                                    val moved = draggableApps.removeAt(from)
                                                                    draggableApps.add(target, moved)
                                                                    dragOffsetY.floatValue += stepY
                                                                    swapped = true
                                                                }

                                                                if (swapped) {
                                                                    if (veilTheme.motion.hapticsEnabled) {
                                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    }
                                                                } else {
                                                                    break
                                                                }
                                                            }
                                                        },
                                                        onFinishDrag = {
                                                            val activeKey = draggedKey
                                                            val finishedIdx = if (activeKey != null) {
                                                                draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                            } else {
                                                                -1
                                                            }
                                                            val residualX = dragOffsetX.floatValue
                                                            val residualY = dragOffsetY.floatValue
                                                            draggedKey = null
                                                            dragOffsetX.floatValue = 0f
                                                            dragOffsetY.floatValue = 0f
                                                            val dropOnRemove = !isReordering && isHoveringRemoveZone
                                                            isHoveringRemoveZone = false

                                                            if (finishedIdx in draggableApps.indices) {
                                                                val draggedApp = draggableApps[finishedIdx]
                                                                if (dropOnRemove) {
                                                                    if (veilTheme.motion.hapticsEnabled) {
                                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    }
                                                                    onRemoveAppFromFolder(draggedApp)
                                                                } else {
                                                                    onCommitFolderOrder(draggableApps.map { it.componentKey })
                                                                    if (abs(residualX) > 1f || abs(residualY) > 1f) {
                                                                        settlingKey = draggedApp.componentKey
                                                                        folderDragScope.launch {
                                                                            settleOffsetX.snapTo(residualX)
                                                                            settleOffsetY.snapTo(residualY)
                                                                            coroutineScope {
                                                                                launch {
                                                                                    settleOffsetX.animateTo(
                                                                                        targetValue = 0f,
                                                                                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                                                    )
                                                                                }
                                                                                launch {
                                                                                    settleOffsetY.animateTo(
                                                                                        targetValue = 0f,
                                                                                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                                                    )
                                                                                }
                                                                            }
                                                                            if (settlingKey == draggedApp.componentKey) {
                                                                                settlingKey = null
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        },
                                                    )
                                                    .padding(
                                                        horizontal = 4.dp,
                                                        vertical = if (showTileLabels) 6.dp else 4.dp,
                                                    )
                                                    .testTag("folder_app_${app.packageName}"),
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer {
                                                        if (appHasUnread && !isReordering) {
                                                            translationX = unreadVibrationXPx
                                                            translationY = unreadBounceYPx
                                                            rotationZ = unreadVibrationRotDeg
                                                        }
                                                    },
                                                ) {
                                                    MonochromeAppIcon(
                                                        app = app,
                                                        size = tileIconSize,
                                                        tint = customAppIconTint ?: defaultPopupInk,
                                                        showGlassBackdrop = false,
                                                        packBitmap = state.appPackIcons[app.componentKey],
                                                        monochrome = state.preferences.useMonochromeIcons,
                                                        tintBitmap = state.preferences.appIconColorArgb != null,
                                                        isPaused = app.isWorkProfile && isWorkProfilePaused,
                                                    )
                                                    if (appHasUnread && !isReordering) {
                                                        val appUnreadCount = folderUi.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                                                        UnreadIndicatorDot(
                                                            size = 9.dp,
                                                            count = appUnreadCount,
                                                            withDarkBorder = true,
                                                            scale = syncedDotScale,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 2.dp, y = (-2).dp)
                                                                .testTag("folder_app_unread_dot_${app.packageName}"),
                                                        )
                                                    }
                                                }
                                                if (showTileLabels) {
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = app.label,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontSize = 12.sp,
                                                            fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Medium,
                                                            shadow = popupTextShadow,
                                                        ),
                                                        color = effectiveLabelColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }

                                            if (!isReordering) {
                                                AppUnreadActionMenu(
                                                    expanded = appMenuExpanded,
                                                    hasUnread = appHasUnread,
                                                    onDismiss = { appMenuExpanded = false },
                                                    onRenameApp = { onRenameApp(app) },
                                                    onChangeAppIcon = { onChangeAppIcon(app) },
                                                    onDismissUnread = { onDismissUnread(app) },
                                                    onOpenAppInfo = { onOpenAppInfo(app) },
                                                    onUninstallApp = { onUninstallApp(app) },
                                                    onRemoveFromFolder = { onRemoveAppFromFolder(app) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val folderListState = rememberLazyListState()
                            LaunchedEffect(folderUi.folder.id) {
                                folderListState.scrollToItem(0)
                            }
                            val canFolderScrollBackward by remember {
                                derivedStateOf { folderListState.canScrollBackward }
                            }
                            val canFolderScrollForward by remember {
                                derivedStateOf { folderListState.canScrollForward }
                            }
                            val rowSpacingPx = with(density) { 2.dp.toPx() }
                            val dragShadowElevationPx = with(density) { 12.dp.toPx() }

                            LazyColumn(
                                state = folderListState,
                                horizontalAlignment = if (isRightAligned) Alignment.End else Alignment.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalFadingEdge(
                                        fadeTop = canFolderScrollBackward,
                                        fadeBottom = canFolderScrollForward,
                                        topFadeHeight = 16.dp,
                                        bottomFadeHeight = 28.dp,
                                    )
                                    .testTag("open_folder_app_list"),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                itemsIndexed(
                                    items = draggableApps,
                                    key = { _, app -> "open_${folderUi.folder.id}_${app.componentKey}" },
                                ) { index, app ->
                                    val isDragged = draggedKey == app.componentKey
                                    val isSettling = settlingKey == app.componentKey
                                    val dragScale by animateFloatAsState(
                                        targetValue = if (isDragged) 1.06f else 1f,
                                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                        label = "list_drag_scale",
                                    )
                                    val appHasUnread = state.preferences.showNotificationDots &&
                                        app.badgeKey() in folderUi.unreadBadgeKeys
                                    val showFullPreview = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL
                                    val previewText = unreadMessages[app.badgeKey()]?.takeIf { appHasUnread && showFullPreview }
                                    var appMenuExpanded by remember(app.componentKey) { mutableStateOf(false) }
                                    val rowInteractionSource = remember { MutableInteractionSource() }
                                    val isPressed by rowInteractionSource.collectIsPressedAsState()
                                    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                                    StaggeredFolderItemContainer(
                                        folderId = folderUi.folder.id,
                                        index = index,
                                        animateOnOpen = allowItemEntranceStagger,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isDragged) null else veilTheme.motion.fluid.toAnimationSpec(),
                                            )
                                            .zIndex(if (isDragged) 10f else if (isSettling) 5f else 0f)
                                            .graphicsLayer {
                                                translationY = when {
                                                    isDragged -> dragOffsetY.floatValue
                                                    isSettling -> settleOffsetY.value
                                                    else -> 0f
                                                }
                                                scaleX = dragScale
                                                scaleY = dragScale
                                                shadowElevation = if (isDragged) dragShadowElevationPx else 0f
                                            }
                                            .onGloballyPositioned { coords ->
                                                rowCoords = coords
                                            }
                                            .onSizeChanged { size ->
                                                if (size.height > 0) {
                                                    rowHeightPx = size.height.toFloat()
                                                }
                                            },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = minFolderAppRowHeight)
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(
                                                    if (isDragged) {
                                                        Modifier
                                                            .veilSurface(
                                                                tier = VeilSurfaceTier.ELEVATED,
                                                                shape = RoundedCornerShape(12.dp),
                                                                wallpaperLuminance = state.adaptiveContrastStatus.wallpaperLuminance,
                                                                isAdaptiveNightActive = adaptiveContrast.isDimOrBedtime,
                                                            )
                                                            .border(1.25.dp, accentColor, RoundedCornerShape(12.dp))
                                                    } else if (isReordering) {
                                                        Modifier.background(Color.White.copy(alpha = 0.03f))
                                                    } else {
                                                        Modifier.background(
                                                            VeilHairline.copy(alpha = if (isPressed) 0.22f else 0f),
                                                        )
                                                    },
                                                )
                                                .semantics(mergeDescendants = true) {
                                                    onClick(label = app.label) {
                                                        if (!isClosing && !isReordering) onLaunchApp(app)
                                                        true
                                                    }
                                                    onLongClick(label = app.label) {
                                                        if (!isClosing && !isReordering) {
                                                            appMenuExpanded = true
                                                        }
                                                        true
                                                    }
                                                }
                                                .folderItemGestures(
                                                    itemKey = "list_${folderUi.folder.id}_${app.componentKey}",
                                                    isReordering = isReordering,
                                                    enabled = !isClosing,
                                                    haptics = haptics,
                                                    interactionSource = rowInteractionSource,
                                                    rootCoordsProvider = { rowCoords },
                                                    onTap = { onLaunchApp(app) },
                                                    onLongPressMenu = { appMenuExpanded = true },
                                                    onStartDrag = {
                                                        if (draggableApps.any { it.componentKey == app.componentKey }) {
                                                            settlingKey = null
                                                            draggedKey = app.componentKey
                                                            dragOffsetY.floatValue = 0f
                                                            isHoveringRemoveZone = false
                                                        }
                                                    },
                                                    onDragDelta = { _, dy, pointerRootPos ->
                                                        val activeKey = draggedKey ?: return@folderItemGestures
                                                        dragOffsetY.floatValue += dy
                                                        isHoveringRemoveZone = !isReordering &&
                                                            removeDropBoundsInRoot != Rect.Zero &&
                                                            removeDropBoundsInRoot.contains(pointerRootPos)

                                                        val stepPx = (rowHeightPx + rowSpacingPx).coerceAtLeast(48f)
                                                        var safety = 0
                                                        while (safety++ < 8) {
                                                            val from = draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                            if (from !in draggableApps.indices) break
                                                            if (dragOffsetY.floatValue > stepPx * 0.50f &&
                                                                from < draggableApps.lastIndex
                                                            ) {
                                                                val moved = draggableApps.removeAt(from)
                                                                draggableApps.add(from + 1, moved)
                                                                dragOffsetY.floatValue -= stepPx
                                                                if (veilTheme.motion.hapticsEnabled) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            } else if (dragOffsetY.floatValue < -stepPx * 0.50f && from > 0) {
                                                                val moved = draggableApps.removeAt(from)
                                                                draggableApps.add(from - 1, moved)
                                                                dragOffsetY.floatValue += stepPx
                                                                if (veilTheme.motion.hapticsEnabled) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                    },
                                                    onFinishDrag = {
                                                        val activeKey = draggedKey
                                                        val finishedIdx = if (activeKey != null) {
                                                            draggableApps.indexOfFirst { it.componentKey == activeKey }
                                                        } else {
                                                            -1
                                                        }
                                                        val residualY = dragOffsetY.floatValue
                                                        draggedKey = null
                                                        dragOffsetY.floatValue = 0f
                                                        val dropOnRemove = !isReordering && isHoveringRemoveZone
                                                        isHoveringRemoveZone = false

                                                        if (finishedIdx in draggableApps.indices) {
                                                            val draggedApp = draggableApps[finishedIdx]
                                                            if (dropOnRemove) {
                                                                if (veilTheme.motion.hapticsEnabled) {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                }
                                                                onRemoveAppFromFolder(draggedApp)
                                                            } else {
                                                                onCommitFolderOrder(draggableApps.map { it.componentKey })
                                                                if (abs(residualY) > 1f) {
                                                                    settlingKey = draggedApp.componentKey
                                                                    folderDragScope.launch {
                                                                        settleOffsetY.snapTo(residualY)
                                                                        settleOffsetY.animateTo(
                                                                            targetValue = 0f,
                                                                            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                                        )
                                                                        if (settlingKey == draggedApp.componentKey) {
                                                                            settlingKey = null
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                )
                                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                                .testTag("folder_app_${app.packageName}"),
                                        ) {
                                            if (!isRightAligned) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer {
                                                        if (appHasUnread && !isReordering) {
                                                            translationX = unreadVibrationXPx
                                                            translationY = unreadBounceYPx
                                                            rotationZ = unreadVibrationRotDeg
                                                        }
                                                    },
                                                ) {
                                                    MonochromeAppIcon(
                                                        app = app,
                                                        size = folderAppIconSize,
                                                        tint = customAppIconTint ?: defaultPopupInk,
                                                        showGlassBackdrop = false,
                                                        packBitmap = state.appPackIcons[app.componentKey],
                                                        monochrome = state.preferences.useMonochromeIcons,
                                                        tintBitmap = state.preferences.appIconColorArgb != null,
                                                        isPaused = app.isWorkProfile && isWorkProfilePaused,
                                                    )
                                                    if (appHasUnread && !isReordering) {
                                                        val appUnreadCount = folderUi.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                                                        UnreadIndicatorDot(
                                                            size = 8.dp,
                                                            count = appUnreadCount,
                                                            withDarkBorder = true,
                                                            scale = syncedDotScale,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 2.dp, y = (-2).dp)
                                                                .testTag("folder_app_unread_dot_${app.packageName}"),
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = app.label,
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Normal,
                                                                shadow = popupTextShadow,
                                                            ),
                                                            color = effectiveLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        if (appHasUnread && !isReordering) {
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            UnreadIndicatorDot(
                                                                size = 6.dp,
                                                                scale = syncedDotScale,
                                                                modifier = Modifier.testTag("folder_app_label_unread_dot_${app.packageName}"),
                                                            )
                                                        }
                                                    }
                                                    if (!previewText.isNullOrBlank() && !isReordering) {
                                                        Text(
                                                            text = previewText,
                                                            style = MaterialTheme.typography.bodyMedium.copy(shadow = popupTextShadow),
                                                            color = mutedLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                if (isReordering) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = stringResource(R.string.folder_action_reorder_apps),
                                                        tint = if (isDragged) accentColor else VeilMutedSilver,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            } else {
                                                if (isReordering) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = stringResource(R.string.folder_action_reorder_apps),
                                                        tint = if (isDragged) accentColor else VeilMutedSilver,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.End,
                                                    ) {
                                                        if (appHasUnread && !isReordering) {
                                                            UnreadIndicatorDot(
                                                                size = 6.dp,
                                                                scale = syncedDotScale,
                                                                modifier = Modifier.testTag("folder_app_label_unread_dot_${app.packageName}"),
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                        }
                                                        Text(
                                                            text = app.label,
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Normal,
                                                                shadow = popupTextShadow,
                                                            ),
                                                            color = effectiveLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            textAlign = TextAlign.End,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                    }
                                                    if (!previewText.isNullOrBlank() && !isReordering) {
                                                        Text(
                                                            text = previewText,
                                                            style = MaterialTheme.typography.bodyMedium.copy(shadow = popupTextShadow),
                                                            color = mutedLabelColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            textAlign = TextAlign.End,
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer {
                                                        if (appHasUnread && !isReordering) {
                                                            translationX = unreadVibrationXPx
                                                            translationY = unreadBounceYPx
                                                            rotationZ = unreadVibrationRotDeg
                                                        }
                                                    },
                                                ) {
                                                    MonochromeAppIcon(
                                                        app = app,
                                                        size = folderAppIconSize,
                                                        tint = customAppIconTint ?: defaultPopupInk,
                                                        showGlassBackdrop = false,
                                                        packBitmap = state.appPackIcons[app.componentKey],
                                                        monochrome = state.preferences.useMonochromeIcons,
                                                        tintBitmap = state.preferences.appIconColorArgb != null,
                                                        isPaused = app.isWorkProfile && isWorkProfilePaused,
                                                    )
                                                    if (appHasUnread && !isReordering) {
                                                        val appUnreadCount = folderUi.unreadCountsByBadgeKey[app.badgeKey()] ?: 1
                                                        UnreadIndicatorDot(
                                                            size = 8.dp,
                                                            count = appUnreadCount,
                                                            withDarkBorder = true,
                                                            scale = syncedDotScale,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 2.dp, y = (-2).dp)
                                                                .testTag("folder_app_unread_dot_${app.packageName}"),
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (!isReordering) {
                                            AppUnreadActionMenu(
                                                expanded = appMenuExpanded,
                                                hasUnread = appHasUnread,
                                                onDismiss = { appMenuExpanded = false },
                                                onRenameApp = { onRenameApp(app) },
                                                onChangeAppIcon = { onChangeAppIcon(app) },
                                                onDismissUnread = { onDismissUnread(app) },
                                                onOpenAppInfo = { onOpenAppInfo(app) },
                                                onUninstallApp = { onUninstallApp(app) },
                                                onRemoveFromFolder = { onRemoveAppFromFolder(app) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = draggedKey != null && !isReordering,
                            enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                            exit = shrinkVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        VeilErrorSoft.copy(alpha = if (isHoveringRemoveZone) 0.34f else 0.14f),
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = VeilErrorSoft.copy(alpha = if (isHoveringRemoveZone) 0.85f else 0.38f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .onGloballyPositioned { coords ->
                                        removeDropBoundsInRoot = coords.boundsInRoot()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("folder_remove_drop_zone"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOff,
                                    contentDescription = null,
                                    tint = VeilErrorSoft,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.folder_reorder_remove_drop_zone),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isHoveringRemoveZone) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = VeilErrorSoft,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaggeredFolderItemContainer(
    folderId: String,
    index: Int,
    animateOnOpen: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val alphaAnim = remember(folderId) { Animatable(if (animateOnOpen) 0f else 1f) }
    val offsetYAnim = remember(folderId) { Animatable(if (animateOnOpen) 16f else 0f) }

    LaunchedEffect(folderId) {
        if (animateOnOpen) {
            delay((index.coerceAtMost(8) * 22L))
            coroutineScope {
                launch {
                    alphaAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    )
                }
                launch {
                    offsetYAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                    )
                }
            }
        } else {
            alphaAnim.snapTo(1f)
            offsetYAnim.snapTo(0f)
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = alphaAnim.value
            translationY = offsetYAnim.value
        },
    ) {
        content()
    }
}

private fun Modifier.folderItemGestures(
    itemKey: Any,
    isReordering: Boolean,
    enabled: Boolean,
    haptics: HapticFeedback,
    interactionSource: MutableInteractionSource,
    rootCoordsProvider: () -> LayoutCoordinates?,
    onTap: () -> Unit,
    onLongPressMenu: () -> Unit,
    onStartDrag: () -> Unit,
    onDragDelta: (dx: Float, dy: Float, pointerRootPos: Offset) -> Unit,
    onFinishDrag: () -> Unit,
): Modifier = pointerInput(itemKey, isReordering, enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    val dragStartSlop = (touchSlop * 0.75f).coerceAtLeast(10f)
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val downUptimeMs = down.uptimeMillis
        val pressInteraction = PressInteraction.Press(down.position)
        interactionSource.tryEmit(pressInteraction)

        var currentPos = down.position
        var movedBeforeLongPress = false
        var longPressTriggered = false
        var pointerReleased = false

        while (!pointerReleased && !longPressTriggered) {
            val elapsed = SystemClock.uptimeMillis() - downUptimeMs
            val remaining = (longPressTimeoutMs - elapsed).coerceAtLeast(0L)
            if (remaining == 0L) {
                longPressTriggered = true
                break
            }
            val event = withTimeoutOrNull(remaining) {
                awaitPointerEvent(PointerEventPass.Main)
            }
            if (event == null) {
                longPressTriggered = true
                break
            }
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
                pointerReleased = true
                break
            }
            if (change.isConsumed) {
                movedBeforeLongPress = true
                break
            }
            currentPos = change.position
            val movedDist = hypot(currentPos.x - down.position.x, currentPos.y - down.position.y)
            if (isReordering && movedDist > (touchSlop * 0.5f).coerceAtLeast(6f)) {
                change.consume()
                longPressTriggered = true
                break
            }
            if (movedDist > touchSlop) {
                movedBeforeLongPress = true
                break
            }
        }

        if (movedBeforeLongPress) {
            interactionSource.tryEmit(PressInteraction.Cancel(pressInteraction))
            return@awaitEachGesture
        }

        if (pointerReleased && !longPressTriggered) {
            interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
            if (!isReordering) {
                onTap()
            }
            return@awaitEachGesture
        }

        interactionSource.tryEmit(PressInteraction.Release(pressInteraction))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        val anchorPos = currentPos
        var lastLocalPos = anchorPos
        var lastRootPos: Offset? = rootCoordsProvider()?.localToRoot(anchorPos)
        var dragStarted = false
        if (isReordering) {
            dragStarted = true
            onStartDrag()
            val initialDx = currentPos.x - down.position.x
            val initialDy = currentPos.y - down.position.y
            if (abs(initialDx) > 0.5f || abs(initialDy) > 0.5f) {
                val rootPos = lastRootPos ?: currentPos
                onDragDelta(initialDx, initialDy, rootPos)
            }
        }

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
                break
            }
            val pos = change.position
            val rootPos = rootCoordsProvider()?.localToRoot(pos)
            change.consume()
            if (!dragStarted) {
                val movedFromAnchor = if (rootPos != null && lastRootPos != null) {
                    hypot(rootPos.x - lastRootPos.x, rootPos.y - lastRootPos.y)
                } else {
                    hypot(pos.x - anchorPos.x, pos.y - anchorPos.y)
                }
                if (movedFromAnchor > dragStartSlop) {
                    dragStarted = true
                    onStartDrag()
                    val dx = if (rootPos != null && lastRootPos != null) rootPos.x - lastRootPos.x else pos.x - lastLocalPos.x
                    val dy = if (rootPos != null && lastRootPos != null) rootPos.y - lastRootPos.y else pos.y - lastLocalPos.y
                    onDragDelta(dx, dy, rootPos ?: pos)
                    lastRootPos = rootPos
                    lastLocalPos = pos
                }
            } else {
                val dx = if (rootPos != null && lastRootPos != null) rootPos.x - lastRootPos.x else pos.x - lastLocalPos.x
                val dy = if (rootPos != null && lastRootPos != null) rootPos.y - lastRootPos.y else pos.y - lastLocalPos.y
                onDragDelta(dx, dy, rootPos ?: pos)
                lastRootPos = rootPos
                lastLocalPos = pos
            }
        }

        if (dragStarted) {
            onFinishDrag()
        } else if (!isReordering) {
            onLongPressMenu()
        }
    }
}


@Composable
private fun AppUnreadActionMenu(
    expanded: Boolean,
    hasUnread: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    canReorderFavorites: Boolean = false,
    onDismiss: () -> Unit,
    onRenameApp: () -> Unit,
    onChangeAppIcon: () -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onReorderFavorites: () -> Unit = {},
    onDismissUnread: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstallApp: () -> Unit,
    onRemoveFromFolder: (() -> Unit)? = null,
) {
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val isNightActive = LocalAdaptiveContrast.current.isDimOrBedtime
    val menuVisuals = remember(veilTheme, isNightActive) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            isAdaptiveNightActive = isNightActive,
        )
    }
    val menuShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = menuShape,
        containerColor = menuVisuals.baseColor,
        border = BorderStroke(1.dp, menuVisuals.borderHighlightColor),
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.action_rename_app),
                    color = VeilSilver,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = accentColor,
                )
            },
            onClick = {
                onDismiss()
                onRenameApp()
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.action_change_app_icon),
                    color = VeilSilver,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = accentColor,
                )
            },
            onClick = {
                onDismiss()
                onChangeAppIcon()
            },
        )
        if (canReorderFavorites) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_reorder_favorites),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    onDismiss()
                    onReorderFavorites()
                },
            )
        }
        if (canMoveUp) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_move_up),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    onDismiss()
                    onMoveUp()
                },
            )
        }
        if (canMoveDown) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_move_down),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.ArrowDownward,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    onDismiss()
                    onMoveDown()
                },
            )
        }
        if (hasUnread) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_dismiss_notification),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsOff,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    onDismiss()
                    onDismissUnread()
                },
            )
        }
        if (onRemoveFromFolder != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_remove_app),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.FolderOff,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    onDismiss()
                    onRemoveFromFolder()
                },
            )
        }
        HorizontalDivider(color = VeilHairline)
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.drawer_action_app_info),
                    color = VeilSilver,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
            },
            onClick = {
                onDismiss()
                onOpenAppInfo()
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.drawer_action_uninstall),
                    color = VeilErrorSoft,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = VeilErrorSoft,
                )
            },
            onClick = {
                onDismiss()
                onUninstallApp()
            },
        )
    }
}

internal data class PreviewSidePlacement(
    val alignEnd: Boolean,
    val maxPreviewWidthDp: Float,
)

internal fun resolveNotificationPreviewSide(
    anchorLeftDp: Float,
    anchorWidthDp: Float,
    canvasMaxWidthDp: Float,
    preferAlignEndOnTie: Boolean,
    preferredMaxWidthDp: Float = 260f,
): PreviewSidePlacement {
    val safeCanvas = canvasMaxWidthDp.coerceAtLeast(1f)
    val safeLeft = anchorLeftDp.coerceIn(0f, safeCanvas)
    val safeRight = (anchorLeftDp + anchorWidthDp).coerceIn(safeLeft, safeCanvas)
    val availableLeftDp = safeRight
    val availableRightDp = (safeCanvas - safeLeft).coerceAtLeast(0f)
    val alignEnd = if (kotlin.math.abs(availableLeftDp - availableRightDp) <= 2f) {
        preferAlignEndOnTie
    } else {
        availableLeftDp > availableRightDp
    }
    val availableForSide = if (alignEnd) availableLeftDp else availableRightDp
    val minUsefulWidth = minOf(anchorWidthDp.coerceAtLeast(120f), preferredMaxWidthDp, safeCanvas)
    val maxPreviewWidthDp = availableForSide.coerceIn(minUsefulWidth, preferredMaxWidthDp.coerceAtMost(safeCanvas))
    return PreviewSidePlacement(
        alignEnd = alignEnd,
        maxPreviewWidthDp = maxPreviewWidthDp,
    )
}

internal data class HomeNotificationLayoutCandidate(
    val itemId: String,
    val restingLeftDp: Float,
    val restingTopDp: Float,
    val baseWidthDp: Float,
    val baseHeightDp: Float,
    val expandedLeftDp: Float,
    val expandedRightDp: Float,
    val expandedHeightDp: Float,
    val isShowingPreview: Boolean,
)

internal fun computeNotificationPreviewPushOffsets(
    candidates: List<HomeNotificationLayoutCandidate>,
    minVerticalGapDp: Float = 6f,
): Map<String, Float> {
    if (candidates.size <= 1 || candidates.none { it.isShowingPreview }) {
        return emptyMap()
    }
    val sorted = candidates.sortedWith(
        compareBy<HomeNotificationLayoutCandidate>(
            { it.restingTopDp },
            { it.restingLeftDp },
            { it.itemId },
        ),
    )
    val effectiveTop = FloatArray(sorted.size) { sorted[it].restingTopDp }
    val wasPushed = BooleanArray(sorted.size)

    for (i in sorted.indices) {
        val pusher = sorted[i]
        if (!pusher.isShowingPreview && !wasPushed[i]) continue

        val pusherTop = effectiveTop[i]
        val pusherHeight = if (pusher.isShowingPreview) {
            maxOf(pusher.baseHeightDp, pusher.expandedHeightDp)
        } else {
            pusher.baseHeightDp
        }
        val pusherExpandedBottom = pusherTop + pusherHeight
        val pLeft = minOf(pusher.restingLeftDp, pusher.expandedLeftDp)
        val pRight = maxOf(pusher.restingLeftDp + pusher.baseWidthDp, pusher.expandedRightDp)

        for (j in (i + 1) until sorted.size) {
            val target = sorted[j]
            val minBelowThreshold = pusher.restingTopDp + minOf(pusher.baseHeightDp * 0.55f, 24f)
            if (target.restingTopDp < minBelowThreshold) continue

            val tLeft = minOf(target.restingLeftDp, target.expandedLeftDp)
            val tRight = maxOf(target.restingLeftDp + target.baseWidthDp, target.expandedRightDp)
            val horizontalOverlap = minOf(pRight, tRight) - maxOf(pLeft, tLeft)
            if (horizontalOverlap <= 4f) continue

            val requiredTop = pusherExpandedBottom + minVerticalGapDp
            if (requiredTop > effectiveTop[j]) {
                effectiveTop[j] = requiredTop
                wasPushed[j] = true
            }
        }
    }

    return buildMap {
        for (i in sorted.indices) {
            val pushDp = (effectiveTop[i] - sorted[i].restingTopDp).coerceAtLeast(0f)
            if (pushDp > 0.5f) {
                put(sorted[i].itemId, pushDp)
            }
        }
    }
}

internal fun resolveWorkUserHandle(
    userManager: UserManager?,
    myUserHandle: UserHandle = Process.myUserHandle(),
): UserHandle? {
    if (userManager == null) return null
    val profiles = runCatching { userManager.userProfiles }.getOrNull().orEmpty()
    return profiles.firstOrNull { it != myUserHandle }
}

internal fun shouldShowWorkProfileToggle(
    folderName: String,
    apps: List<AppItem>,
    hasManagedWorkProfile: Boolean,
): Boolean {
    if (!hasManagedWorkProfile) return false
    return folderName.trim().equals("Work", ignoreCase = true) ||
        apps.any { it.isWorkProfile }
}

internal fun shouldShowBedtimeSpotifyButton(
    isBedtimeOrNightActive: Boolean,
    bedtimeSpotifyEnabled: Boolean,
    isDismissedForSession: Boolean,
): Boolean = isBedtimeOrNightActive && bedtimeSpotifyEnabled && !isDismissedForSession
