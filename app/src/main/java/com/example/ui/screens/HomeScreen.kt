package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.FolderIconPalette
import com.example.model.FolderNotificationItem
import com.example.model.HomeFolderUi
import com.example.model.LauncherUiState
import com.example.model.ListAlignment
import com.example.model.NotificationPreviewPrivacy
import com.example.model.StackedWidgetPage
import com.example.model.WidgetSlotConfig
import com.example.ui.components.DualActionButton
import com.example.ui.components.EdgePanelOverlay
import com.example.ui.components.EdgePanelTriggerHandle
import com.example.ui.components.HomeMusicPlayerCard
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.TopHeaderWidget
import com.example.ui.components.WidgetSlotView
import com.example.ui.components.folderIconForKey
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    state: LauncherUiState,
    widgetHost: LauncherWidgetHost,
    onLaunchApp: (AppItem) -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAllFolders: () -> Unit,
    onOpenDrawer: () -> Unit,
    onSwipeDown: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenClockSettings: () -> Unit,
    onTapDualButton: () -> Unit,
    onSwipeUpButton: () -> Unit,
    onSwipeLeftButton: () -> Unit,
    onSwipeDownButton: () -> Unit,
    onSwipeRightButton: () -> Unit,
    onSetActionButtonHorizontalBias: (Float) -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenMusicApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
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
    onRemoveBuiltInStackPage: (StackedWidgetPage) -> Unit,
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
    onRemoveHeaderWidget: (WidgetSlotConfig) -> Unit,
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
    onRenameApp: (AppItem) -> Unit,
    onChangeAppIcon: (AppItem) -> Unit,
    onMoveFavorite: (AppItem, Int) -> Unit,
    onStartReorderFavorites: () -> Unit = {},
    onStopReorderFavorites: () -> Unit = {},
    onCommitFavoritesOrder: (orderedAppKeys: List<String>) -> Unit = {},
    onStartReorderFolderApps: (folderId: String) -> Unit,
    onStopReorderFolderApps: () -> Unit,
    onCommitFolderOrder: (folderId: String, orderedAppKeys: List<String>) -> Unit,
    onStartReorderFolders: () -> Unit,
    onStopReorderFolders: () -> Unit,
    onCommitFoldersOrder: (orderedFolderIds: List<String>) -> Unit,
    onOpenAppInfo: (AppItem) -> Unit,
    onUninstallApp: (AppItem) -> Unit,
    onRequestEditFolder: (AppFolder) -> Unit,
    onRequestEditFolderApps: (AppFolder) -> Unit,
    onRequestAddFolderWidget: (AppFolder) -> Unit,
    onRequestReplaceFolderWidget: (AppFolder) -> Unit,
    onRemoveAppFromFolder: (folderId: String, AppItem) -> Unit,
    homeResumeSignal: Int = 0,
    isSystemEdgeOverlayActive: Boolean = false,
    onOpenEdgePanel: () -> Unit = {},
    onCloseEdgePanel: () -> Unit = {},
    onRequestManageEdgePanelApps: () -> Unit = {},
    onRemoveEdgePanelApp: (String) -> Unit = {},
    onReorderEdgePanelApps: (List<String>) -> Unit = {},
    onClearEdgePanelApps: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val sysLeftPx = systemGestures.getLeft(density, layoutDirection).toFloat()
    val sysRightPx = systemGestures.getRight(density, layoutDirection).toFloat()
    val sysBottomPx = systemGestures.getBottom(density).toFloat()
    val sideExclusionPx = maxOf(sysLeftPx, sysRightPx, with(density) { 24.dp.toPx() })
    val bottomExclusionPx = maxOf(sysBottomPx, with(density) { 56.dp.toPx() })
    val bottomCornerGuardPx = maxOf(sysBottomPx, with(density) { 36.dp.toPx() })
    val swipeUpThresholdPx = with(density) { 34.dp.toPx() }
    val swipeDownThresholdPx = with(density) { 34.dp.toPx() }
    val quickFlickMinPx = with(density) { 18.dp.toPx() }
    var overscrollUpAccumulated by remember { mutableFloatStateOf(0f) }
    var overscrollDownAccumulated by remember { mutableFloatStateOf(0f) }
    var swipeTriggeredThisGesture by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    var homeRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var listBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var dualButtonBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var edgeHandleBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var edgeHandleActivityTick by remember { mutableIntStateOf(0) }

    val latestListBounds by rememberUpdatedState(listBoundsInRoot)
    val latestDualButtonBounds by rememberUpdatedState(dualButtonBoundsInRoot)
    val latestEdgeHandleBounds by rememberUpdatedState(edgeHandleBoundsInRoot)
    val latestHomeCoords by rememberUpdatedState(homeRootCoords)
    val canListScrollBackward by remember { derivedStateOf { listState.canScrollBackward } }
    val canListScrollForward by remember { derivedStateOf { listState.canScrollForward } }
    val latestCanScrollBackward by rememberUpdatedState(canListScrollBackward)
    val latestCanScrollForward by rememberUpdatedState(canListScrollForward)
    val latestOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)

    LaunchedEffect(state.isDrawerOpen, state.shadeStage) {
        overscrollUpAccumulated = 0f
        overscrollDownAccumulated = 0f
        swipeTriggeredThisGesture = false
    }

    val nestedScrollConnection = remember(swipeUpThresholdPx, swipeDownThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && abs(consumed.y) <= 0.5f) {
                    if (available.y < 0f) {
                        overscrollDownAccumulated = 0f
                        overscrollUpAccumulated += -available.y
                        if (!swipeTriggeredThisGesture && overscrollUpAccumulated >= swipeUpThresholdPx) {
                            swipeTriggeredThisGesture = true
                            overscrollUpAccumulated = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnOpenDrawer()
                        }
                    } else if (available.y > 0f) {
                        overscrollUpAccumulated = 0f
                        overscrollDownAccumulated += available.y
                        if (!swipeTriggeredThisGesture && overscrollDownAccumulated >= swipeDownThresholdPx) {
                            swipeTriggeredThisGesture = true
                            overscrollDownAccumulated = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSwipeDown()
                        }
                    }
                } else if (abs(consumed.y) > 0.5f) {
                    overscrollUpAccumulated = 0f
                    overscrollDownAccumulated = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!swipeTriggeredThisGesture && abs(consumed.y) <= 1f) {
                    if (available.y < -450f) {
                        latestOnOpenDrawer()
                    } else if (available.y > 450f) {
                        latestOnSwipeDown()
                    }
                }
                overscrollUpAccumulated = 0f
                overscrollDownAccumulated = 0f
                swipeTriggeredThisGesture = false
                return Velocity.Zero
            }
        }
    }

    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.62f),
            offset = Offset(0f, 1.5f),
            blurRadius = 9f,
        )
    }

    val accentColor = LocalVeilAccent.current
    val isRightAligned = state.preferences.listAlignment == ListAlignment.RIGHT
    val hasExpandedFolder = state.homeFolders.any { it.isExpanded }

    BackHandler(enabled = state.isReorderingFavorites) {
        onStopReorderFavorites()
    }

    BackHandler(enabled = state.isReorderingFolders) {
        onStopReorderFolders()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .onGloballyPositioned { coords -> homeRootCoords = coords }
            .pointerInput(
                state.editingWidgetKey,
                state.isReorderingFavorites,
                state.isReorderingFolders,
                state.reorderingFolderId,
                hasExpandedFolder,
                state.isEdgePanelOpen,
                sideExclusionPx,
                bottomExclusionPx,
            ) {
                if (state.isReorderingFavorites ||
                    state.isReorderingFolders ||
                    state.reorderingFolderId != null ||
                    hasExpandedFolder ||
                    state.isEdgePanelOpen
                ) {
                    return@pointerInput
                }
                detectTapGestures(
                    onTap = {
                        edgeHandleActivityTick++
                        if (state.editingWidgetKey != null) {
                            onExitWidgetEditMode()
                        }
                    },
                    onLongPress = { offset ->
                        edgeHandleActivityTick++
                        val inEdgeZone = offset.x < sideExclusionPx ||
                            offset.x > (size.width - sideExclusionPx) ||
                            offset.y > (size.height - bottomExclusionPx)
                        if (inEdgeZone) return@detectTapGestures
                        if (state.editingWidgetKey != null) {
                            onExitWidgetEditMode()
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenSettings()
                        }
                    },
                )
            }
            .pointerInput(
                swipeUpThresholdPx,
                swipeDownThresholdPx,
                quickFlickMinPx,
                bottomCornerGuardPx,
                state.editingWidgetKey,
                state.shadeStage,
                state.isDrawerOpen,
                state.isSettingsOpen,
                state.isReorderingFavorites,
                state.isReorderingFolders,
                state.reorderingFolderId,
                hasExpandedFolder,
                state.isEdgePanelOpen,
            ) {
                if (state.editingWidgetKey != null ||
                    state.shadeStage > 0 ||
                    state.isDrawerOpen ||
                    state.isSettingsOpen ||
                    state.isReorderingFavorites ||
                    state.isReorderingFolders ||
                    state.reorderingFolderId != null ||
                    hasExpandedFolder ||
                    state.isEdgePanelOpen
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
                    edgeHandleActivityTick++
                    if (latestDualButtonBounds != Rect.Zero && latestDualButtonBounds.contains(rootPos)) {
                        return@awaitEachGesture
                    }
                    val inBottomCornerLeft = down.position.y > (size.height - bottomCornerGuardPx) &&
                        down.position.x < (size.width * 0.22f)
                    val inBottomCornerRight = down.position.y > (size.height - bottomCornerGuardPx) &&
                        down.position.x > (size.width * 0.78f)
                    if (inBottomCornerLeft || inBottomCornerRight) {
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
                                // Long-press hold (widget drag/edit, app/folder menu, settings) — yield to children
                                break
                            }
                            val dist = hypot(totalDx, totalDy)
                            if (dist <= touchSlop) {
                                continue
                            }
                            if (abs(totalDx) >= abs(totalDy)) {
                                // Horizontal gesture (stacked widget pager, system back edge)
                                break
                            }
                            val isDown = totalDy > 0f
                            val inList = latestListBounds != Rect.Zero && latestListBounds.contains(rootPos)
                            if (inList) {
                                if (isDown && latestCanScrollBackward) break
                                if (!isDown && latestCanScrollForward) break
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp),
        ) {
            TopHeaderWidget(
                timeText = state.timeText,
                dateText = state.dateText,
                weekdayShortText = state.weekdayShortText,
                shortDateText = state.shortDateText,
                nextAlarmText = state.nextAlarmText,
                clockStyleId = state.preferences.clockStyleId,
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
                headerWidgets = state.preferences.headerWidgets,
                editingWidgetKey = state.editingWidgetKey,
                widgetHost = widgetHost,
                onEnterWidgetEditMode = onEnterWidgetEditMode,
                onExitWidgetEditMode = onExitWidgetEditMode,
                onCommitBuiltInHeaderTransform = onCommitBuiltInHeaderTransform,
                onSetBuiltInStackable = onSetBuiltInStackable,
                onRequestAddBuiltInStackPage = onRequestAddBuiltInStackPage,
                onRemoveBuiltInStackPage = onRemoveBuiltInStackPage,
                onOpenClockSettings = onOpenClockSettings,
                onUpdateHeaderWidgetLayout = onUpdateHeaderWidgetLayout,
                onSetHeaderWidgetStackable = onSetHeaderWidgetStackable,
                onRequestAddHeaderStackPage = onRequestAddHeaderStackPage,
                onRemoveHeaderStackPage = onRemoveHeaderStackPage,
                onMergeHeaderWidgets = onMergeHeaderWidgets,
                onRemoveHeaderWidget = onRemoveHeaderWidget,
                onRequestWeatherPermission = onRequestWeatherPermission,
                onRefreshWeather = onRefreshWeather,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .align(Alignment.Start),
            )

            // Music player shown on home screen when enabled and music app is actively playing
            AnimatedVisibility(
                visible = state.preferences.showMusicPlayerOnHome && state.musicPlayback.isPlaying,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.widthIn(max = 520.dp)) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HomeMusicPlayerCard(
                        playback = state.musicPlayback,
                        musicApp = state.musicApp,
                        onOpenMusicApp = onOpenMusicApp,
                        onPrevious = onMediaPrevious,
                        onPlayPause = onMediaPlayPause,
                        onNext = onMediaNext,
                    )
                }
            }

            val extraHeaderOffsetDp = state.preferences.headerWidgets
                .maxOfOrNull { it.offsetYdp.coerceAtLeast(0f) } ?: 0f
            Spacer(modifier = Modifier.height((28f + extraHeaderOffsetDp).dp))

            val hasFavoritesOrFolders = state.favoriteApps.isNotEmpty() || state.homeFolders.isNotEmpty()

            LaunchedEffect(hasFavoritesOrFolders) {
                if (!hasFavoritesOrFolders) {
                    listBoundsInRoot = Rect.Zero
                }
            }

            if (!hasFavoritesOrFolders) {
                Column(
                    horizontalAlignment = if (isRightAligned) Alignment.End else Alignment.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(top = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.empty_home_title),
                        style = MaterialTheme.typography.titleMedium.copy(shadow = textShadow),
                        color = VeilSilver,
                        textAlign = if (isRightAligned) TextAlign.End else TextAlign.Start,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.empty_home_hint),
                        style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                        color = VeilMutedSilver,
                        textAlign = if (isRightAligned) TextAlign.End else TextAlign.Start,
                    )
                }
            } else {
                // Measure exact vertical space between lowest header/media widget and the dual-action button
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val dualButtonReserveDp = 92f
                    val availableListHeightDp = (maxHeight.value - dualButtonReserveDp).coerceAtLeast(140f)

                    val favCount = state.favoriteApps.size
                    val folderCount = state.homeFolders.size
                    val notificationExtraDp = if (
                        state.preferences.showNotificationDots &&
                        state.preferences.notificationPreviewPrivacy != NotificationPreviewPrivacy.DOT_ONLY
                    ) {
                        val rowHeightPerAlert = if (state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL) 40f else 26f
                        state.homeFolders.sumOf { it.unreadNotifications.size.coerceAtMost(2) } * rowHeightPerAlert
                    } else {
                        0f
                    }

                    val preferredScale = state.preferences.menuIconScale
                    val preferredRowHeight = maxOf(48f, 30f * preferredScale + 14f)
                    val baseItemSpacing = 4f
                    val preferredFolderGap = if (favCount > 0 && folderCount > 0) {
                        state.preferences.folderSectionOffsetDp
                    } else {
                        0f
                    }

                    val totalCount = favCount + folderCount
                    val naturalRowsHeight = totalCount * preferredRowHeight + notificationExtraDp
                    val naturalGapsHeight = ((totalCount - 1).coerceAtLeast(0) * baseItemSpacing) + preferredFolderGap
                    val naturalTotalHeight = naturalRowsHeight + naturalGapsHeight

                    val (autoFitScale, autoItemSpacingDp, autoFolderGapDp, autoRowMinHeightDp) = remember(
                        availableListHeightDp,
                        favCount,
                        folderCount,
                        notificationExtraDp,
                        preferredScale,
                        preferredFolderGap,
                    ) {
                        if (naturalTotalHeight <= availableListHeightDp || totalCount == 0) {
                            listOf(preferredScale, baseItemSpacing, preferredFolderGap, preferredRowHeight)
                        } else {
                            // First compress spacing between favorites & folders
                            val minItemGap = 1f
                            val minFolderGap = if (favCount > 0 && folderCount > 0) 4f else 0f
                            val compressedGaps = ((totalCount - 1).coerceAtLeast(0) * minItemGap) + minFolderGap
                            val spaceForRows = (availableListHeightDp - compressedGaps - notificationExtraDp)
                                .coerceAtLeast(totalCount * 34f)
                            val targetRowH = (spaceForRows / totalCount).coerceIn(34f, preferredRowHeight)
                            val scaleRatio = (targetRowH / preferredRowHeight).coerceIn(0.62f, 1.0f)
                            val effectiveScale = (preferredScale * scaleRatio).coerceIn(0.62f, preferredScale)
                            listOf(effectiveScale, minItemGap, minFolderGap, targetRowH)
                        }
                    }

                    val unreadMessages = state.unreadMessagesByBadgeKey
                    val isReorderingFavorites = state.isReorderingFavorites
                    val draggableFavorites = remember { state.favoriteApps.toMutableStateList() }
                    var draggedFavoriteIndex by remember(isReorderingFavorites) { mutableIntStateOf(-1) }
                    var favoriteDragOffsetY by remember(isReorderingFavorites) { mutableFloatStateOf(0f) }
                    var favoriteRowHeightPx by remember { mutableFloatStateOf(140f) }

                    LaunchedEffect(state.favoriteApps, isReorderingFavorites) {
                        if (draggedFavoriteIndex == -1) {
                            draggableFavorites.clear()
                            draggableFavorites.addAll(state.favoriteApps)
                        }
                    }

                    val isReorderingFolders = state.isReorderingFolders
                    val draggableFolders = remember { state.homeFolders.toMutableStateList() }
                    var draggedFolderIndex by remember(isReorderingFolders) { mutableIntStateOf(-1) }
                    var folderDragOffsetY by remember(isReorderingFolders) { mutableFloatStateOf(0f) }
                    var folderRowHeightPx by remember { mutableFloatStateOf(140f) }

                    LaunchedEffect(state.homeFolders, isReorderingFolders) {
                        if (draggedFolderIndex == -1) {
                            draggableFolders.clear()
                            draggableFolders.addAll(state.homeFolders)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        horizontalAlignment = if (isRightAligned) Alignment.End else Alignment.Start,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdge(
                                fadeTop = canListScrollBackward,
                                fadeBottom = canListScrollForward,
                                topFadeHeight = 16.dp,
                                bottomFadeHeight = 28.dp,
                            )
                            .onGloballyPositioned { coords -> listBoundsInRoot = coords.boundsInRoot() }
                            .nestedScroll(nestedScrollConnection)
                            .testTag("home_favorites_list"),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(autoItemSpacingDp.dp),
                    ) {
                        if (isReorderingFavorites) {
                            item(key = "home_favorites_reorder_banner") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .widthIn(max = 480.dp)
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accentColor.copy(alpha = 0.12f))
                                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .testTag("home_favorites_reorder_banner"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_favorites_reorder_banner),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = onStopReorderFavorites,
                                        modifier = Modifier.testTag("home_favorites_reorder_done_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.folder_reorder_done),
                                            color = accentColor,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        itemsIndexed(
                            items = draggableFavorites,
                            key = { _, app -> "fav_${app.componentKey}" },
                        ) { index, app ->
                            val isDragged = isReorderingFavorites && draggedFavoriteIndex == index
                            val hasUnread = state.preferences.showNotificationDots &&
                                app.badgeKey() in state.unreadBadgeKeys
                            val showFullPreview = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL
                            val previewText = unreadMessages[app.badgeKey()]?.takeIf {
                                hasUnread && !isReorderingFavorites && showFullPreview
                            }
                            HomeAppRow(
                                app = app,
                                packBitmap = state.appPackIcons[app.componentKey],
                                useMonochromeIcons = state.preferences.useMonochromeIcons,
                                iconScale = autoFitScale,
                                minRowHeightDp = autoRowMinHeightDp.dp,
                                isRightAligned = isRightAligned,
                                hasUnread = hasUnread && !isReorderingFavorites,
                                previewText = previewText,
                                textShadow = textShadow,
                                canMoveUp = index > 0,
                                canMoveDown = index < draggableFavorites.lastIndex,
                                canReorderFavorites = state.favoriteApps.size > 1,
                                isReordering = isReorderingFavorites,
                                isDragged = isDragged,
                                dragOffsetY = if (isDragged) favoriteDragOffsetY else 0f,
                                onRowMeasured = { h ->
                                    if (h > 0f) favoriteRowHeightPx = h
                                },
                                onStartFavoriteDrag = {
                                    val idx = draggableFavorites.indexOfFirst {
                                        it.componentKey == app.componentKey
                                    }
                                    if (idx >= 0) {
                                        draggedFavoriteIndex = idx
                                        favoriteDragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onFavoriteDragDelta = { dy ->
                                    favoriteDragOffsetY += dy
                                    val stepPx = (favoriteRowHeightPx + with(density) { autoItemSpacingDp.dp.toPx() })
                                        .coerceAtLeast(48f)
                                    while (favoriteDragOffsetY > stepPx * 0.55f &&
                                        draggedFavoriteIndex in 0 until draggableFavorites.lastIndex
                                    ) {
                                        val from = draggedFavoriteIndex
                                        val to = from + 1
                                        val moved = draggableFavorites.removeAt(from)
                                        draggableFavorites.add(to, moved)
                                        draggedFavoriteIndex = to
                                        favoriteDragOffsetY -= stepPx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    while (favoriteDragOffsetY < -stepPx * 0.55f && draggedFavoriteIndex > 0) {
                                        val from = draggedFavoriteIndex
                                        val to = from - 1
                                        val moved = draggableFavorites.removeAt(from)
                                        draggableFavorites.add(to, moved)
                                        draggedFavoriteIndex = to
                                        favoriteDragOffsetY += stepPx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onFinishFavoriteDrag = {
                                    if (draggedFavoriteIndex != -1) {
                                        val committed = draggableFavorites.map { it.componentKey }
                                        draggedFavoriteIndex = -1
                                        favoriteDragOffsetY = 0f
                                        onCommitFavoritesOrder(committed)
                                    }
                                },
                                onClick = { onLaunchApp(app) },
                                onRenameApp = { onRenameApp(app) },
                                onChangeAppIcon = { onChangeAppIcon(app) },
                                onMoveUp = { onMoveFavorite(app, -1) },
                                onMoveDown = { onMoveFavorite(app, 1) },
                                onReorderFavorites = onStartReorderFavorites,
                                onDismissUnread = { onDismissAlert(app.badgeKey()) },
                                onOpenAppInfo = { onOpenAppInfo(app) },
                                onUninstallApp = { onUninstallApp(app) },
                            )
                        }

                        // Auto-adjusted or user-defined folder section gap
                        if (state.homeFolders.isNotEmpty() && autoFolderGapDp > 0.5f) {
                            item(key = "folder_section_offset_spacer") {
                                Spacer(modifier = Modifier.height(autoFolderGapDp.dp))
                            }
                        }

                        if (isReorderingFolders) {
                            item(key = "home_folders_reorder_banner") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .widthIn(max = 480.dp)
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accentColor.copy(alpha = 0.12f))
                                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .testTag("home_folders_reorder_banner"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_folders_reorder_banner),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = onStopReorderFolders,
                                        modifier = Modifier.testTag("home_folders_reorder_done_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.folder_reorder_done),
                                            color = accentColor,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        itemsIndexed(
                            items = draggableFolders,
                            key = { _, folderUi -> "folder_${folderUi.folder.id}" },
                        ) { folderIndex, folderUi ->
                            val isDragged = isReorderingFolders && draggedFolderIndex == folderIndex
                            HomeFolderItem(
                                folderUi = folderUi,
                                packBitmap = state.folderPackIcons[folderUi.folder.id],
                                showFolderLabels = state.preferences.showFolderLabels,
                                showNotificationDots = state.preferences.showNotificationDots,
                                notificationPreviewPrivacy = state.preferences.notificationPreviewPrivacy,
                                iconScale = autoFitScale,
                                minRowHeightDp = autoRowMinHeightDp.dp,
                                isRightAligned = isRightAligned,
                                textShadow = textShadow,
                                isReordering = isReorderingFolders,
                                isDragged = isDragged,
                                dragOffsetY = if (isDragged) folderDragOffsetY else 0f,
                                hasReorderableFolders = state.homeFolders.size > 1,
                                onRowMeasured = { h ->
                                    if (h > 0f) folderRowHeightPx = h
                                },
                                onStartFolderDrag = {
                                    val idx = draggableFolders.indexOfFirst {
                                        it.folder.id == folderUi.folder.id
                                    }
                                    if (idx >= 0) {
                                        draggedFolderIndex = idx
                                        folderDragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onFolderDragDelta = { dy ->
                                    folderDragOffsetY += dy
                                    val stepPx = (folderRowHeightPx + with(density) { autoItemSpacingDp.dp.toPx() })
                                        .coerceAtLeast(48f)
                                    while (folderDragOffsetY > stepPx * 0.55f &&
                                        draggedFolderIndex in 0 until draggableFolders.lastIndex
                                    ) {
                                        val from = draggedFolderIndex
                                        val to = from + 1
                                        val moved = draggableFolders.removeAt(from)
                                        draggableFolders.add(to, moved)
                                        draggedFolderIndex = to
                                        folderDragOffsetY -= stepPx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    while (folderDragOffsetY < -stepPx * 0.55f && draggedFolderIndex > 0) {
                                        val from = draggedFolderIndex
                                        val to = from - 1
                                        val moved = draggableFolders.removeAt(from)
                                        draggableFolders.add(to, moved)
                                        draggedFolderIndex = to
                                        folderDragOffsetY += stepPx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onFinishFolderDrag = {
                                    if (draggedFolderIndex != -1) {
                                        val committed = draggableFolders.map { it.folder.id }
                                        draggedFolderIndex = -1
                                        folderDragOffsetY = 0f
                                        onCommitFoldersOrder(committed)
                                    }
                                },
                                onToggle = { onToggleFolder(folderUi.folder.id) },
                                onLaunchNotificationApp = onLaunchApp,
                                onDismissNotification = { item -> onDismissAlert(item.app.badgeKey()) },
                                onClearFolderAlerts = { onClearFolderAlerts(folderUi.folder.id) },
                                onRequestEditFolder = { onRequestEditFolder(folderUi.folder) },
                                onRequestEditFolderApps = { onRequestEditFolderApps(folderUi.folder) },
                                onRequestReorderFolderApps = { onStartReorderFolderApps(folderUi.folder.id) },
                                onRequestReorderFolders = onStartReorderFolders,
                                onRequestAddFolderWidget = { onRequestAddFolderWidget(folderUi.folder) },
                                onRequestReplaceFolderWidget = { onRequestReplaceFolderWidget(folderUi.folder) },
                                onClearFolderWidget = { onClearFolderWidget(folderUi.folder.id) },
                            )
                        }
                    }
                }
            }
        }

        // 5-action circular floating button — long-hold and drag left-to-right to reposition
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            val buttonSizeDp = 60.dp
            val maxTravelPx = with(density) { (maxWidth - buttonSizeDp).coerceAtLeast(0.dp).toPx() }
            var liveHorizontalBias by remember {
                mutableFloatStateOf(state.preferences.actionButtonHorizontalBias.coerceIn(0f, 1f))
            }
            var isRepositioningButton by remember { mutableStateOf(false) }

            LaunchedEffect(state.preferences.actionButtonHorizontalBias, isRepositioningButton) {
                if (!isRepositioningButton) {
                    liveHorizontalBias = state.preferences.actionButtonHorizontalBias.coerceIn(0f, 1f)
                }
            }

            DualActionButton(
                primaryApp = state.primaryButtonApp,
                swipeUpApp = state.secondaryButtonApp,
                swipeLeftApp = state.swipeLeftButtonApp,
                swipeDownApp = state.swipeDownButtonApp,
                swipeRightApp = state.swipeRightButtonApp,
                iconKey = state.preferences.dualButtonIconKey,
                onTapLaunch = onTapDualButton,
                onSwipeUpLaunch = onSwipeUpButton,
                onSwipeLeftLaunch = onSwipeLeftButton,
                onSwipeDownLaunch = onSwipeDownButton,
                onSwipeRightLaunch = onSwipeRightButton,
                onRepositionStart = { isRepositioningButton = true },
                onRepositionDeltaPx = { dx ->
                    if (maxTravelPx > 0f) {
                        liveHorizontalBias = (liveHorizontalBias + dx / maxTravelPx).coerceIn(0f, 1f)
                    }
                },
                onRepositionEnd = {
                    isRepositioningButton = false
                    onSetActionButtonHorizontalBias(liveHorizontalBias)
                },
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (maxTravelPx * liveHorizontalBias).roundToInt(),
                            y = 0,
                        )
                    }
                    .onGloballyPositioned { coords ->
                        dualButtonBoundsInRoot = coords.boundsInRoot()
                    },
            )
        }

        val expandedFolder = state.homeFolders.firstOrNull { it.isExpanded }
        AnimatedVisibility(
            visible = expandedFolder != null,
            enter = fadeIn() + scaleIn(initialScale = 0.96f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f),
        ) {
            if (expandedFolder != null) {
                PinnedOpenFolderOverlay(
                    folderUi = expandedFolder,
                    packBitmap = state.folderPackIcons[expandedFolder.folder.id],
                    state = state,
                    widgetHost = widgetHost,
                    onCollapseToHome = onCollapseAllFolders,
                    onStopReorder = onStopReorderFolderApps,
                    onCommitFolderOrder = { orderedKeys ->
                        onCommitFolderOrder(expandedFolder.folder.id, orderedKeys)
                    },
                    onLaunchApp = onLaunchApp,
                    onRenameApp = onRenameApp,
                    onChangeAppIcon = onChangeAppIcon,
                    onDismissUnread = { app -> onDismissAlert(app.badgeKey()) },
                    onOpenAppInfo = onOpenAppInfo,
                    onUninstallApp = onUninstallApp,
                    onRemoveAppFromFolder = { app ->
                        onRemoveAppFromFolder(expandedFolder.folder.id, app)
                    },
                    onOpenClockSettings = onOpenClockSettings,
                    onEnterWidgetEditMode = onEnterWidgetEditMode,
                    onExitWidgetEditMode = onExitWidgetEditMode,
                    onUpdateFolderWidgetLayout = { wf, ch, ox, oy ->
                        onUpdateFolderWidgetLayout(expandedFolder.folder.id, wf, ch, ox, oy)
                    },
                    onSetFolderWidgetStackable = { stackable ->
                        onSetFolderWidgetStackable(expandedFolder.folder.id, stackable)
                    },
                    onRequestAddFolderStackPage = {
                        onRequestAddFolderStackPage(expandedFolder.folder.id)
                    },
                    onRemoveFolderStackPage = { page ->
                        onRemoveFolderStackPage(expandedFolder.folder.id, page)
                    },
                    onClearFolderWidget = {
                        onClearFolderWidget(expandedFolder.folder.id)
                    },
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onRefreshWeather = onRefreshWeather,
                )
            }
        }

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
            handleOpacity = state.preferences.edgePanelHandleOpacity,
            autoHideIdle = state.preferences.edgePanelAutoHideIdle,
            activitySignal = homeResumeSignal + edgeHandleActivityTick,
            onOpenEdgePanel = onOpenEdgePanel,
            onBoundsChanged = { bounds -> edgeHandleBoundsInRoot = bounds },
        )

        EdgePanelOverlay(
            isOpen = state.isEdgePanelOpen,
            apps = state.edgePanelApps,
            useMonochromeIcons = state.preferences.useMonochromeIcons,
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
private fun UnreadIndicatorDot(
    size: Dp,
    modifier: Modifier = Modifier,
    withDarkBorder: Boolean = false,
) {
    val accentColor = LocalVeilAccent.current
    val cdUnread = stringResource(R.string.cd_unread_indicator)
    Box(
        modifier = modifier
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAppRow(
    app: AppItem,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    iconScale: Float,
    minRowHeightDp: Dp,
    isRightAligned: Boolean,
    hasUnread: Boolean,
    previewText: String?,
    textShadow: Shadow,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canReorderFavorites: Boolean = false,
    isReordering: Boolean = false,
    isDragged: Boolean = false,
    dragOffsetY: Float = 0f,
    onRowMeasured: (Float) -> Unit = {},
    onStartFavoriteDrag: () -> Unit = {},
    onFavoriteDragDelta: (Float) -> Unit = {},
    onFinishFavoriteDrag: () -> Unit = {},
    onClick: () -> Unit,
    onRenameApp: () -> Unit,
    onChangeAppIcon: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onReorderFavorites: () -> Unit = {},
    onDismissUnread: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstallApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val shape = RoundedCornerShape(14.dp)
    var menuExpanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val iconSize = (30f * iconScale).dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isReordering) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "home_app_press_scale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragged) 10f else 0f)
            .graphicsLayer {
                translationY = if (isDragged) dragOffsetY else 0f
                scaleX = if (isDragged) 1.02f else 1f
                scaleY = if (isDragged) 1.02f else 1f
            }
            .onSizeChanged { rowSize ->
                if (rowSize.height > 0) {
                    onRowMeasured(rowSize.height.toFloat())
                }
            },
        contentAlignment = if (isRightAligned) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .heightIn(min = minRowHeightDp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(shape)
                .then(
                    if (isDragged) {
                        Modifier
                            .background(Color(0xFF1A2232))
                            .border(1.dp, accentColor, shape)
                    } else if (isReordering) {
                        Modifier.background(Color.White.copy(alpha = 0.04f))
                    } else {
                        Modifier.background(VeilHairline.copy(alpha = if (isPressed) 0.22f else 0f))
                    },
                )
                .then(
                    if (isReordering) {
                        Modifier.pointerInput(isReordering, app.componentKey) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { onStartFavoriteDrag() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onFavoriteDragDelta(dragAmount.y)
                                },
                                onDragEnd = { onFinishFavoriteDrag() },
                                onDragCancel = { onFinishFavoriteDrag() },
                            )
                        }
                    } else {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = onClick,
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuExpanded = true
                            },
                        )
                    },
                )
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("home_app_${app.packageName}"),
        ) {
            if (!isRightAligned) {
                AppIconWithUnreadDot(
                    app = app,
                    iconSize = iconSize,
                    packBitmap = packBitmap,
                    useMonochromeIcons = useMonochromeIcons,
                    hasUnread = hasUnread,
                    dotTestTag = "home_app_unread_dot_${app.packageName}",
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = textShadow,
                                fontWeight = if (hasUnread) FontWeight.Bold else MaterialTheme.typography.titleMedium.fontWeight,
                            ),
                            color = VeilSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (hasUnread) {
                            Spacer(modifier = Modifier.width(6.dp))
                            UnreadIndicatorDot(size = 6.dp)
                        }
                    }
                    if (!previewText.isNullOrBlank()) {
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                            color = VeilMutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isReordering) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.cd_reorder_favorites),
                        tint = if (isDragged) accentColor else VeilMutedSilver,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                if (isReordering) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.cd_reorder_favorites),
                        tint = if (isDragged) accentColor else VeilMutedSilver,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasUnread) {
                            UnreadIndicatorDot(size = 6.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = textShadow,
                                fontWeight = if (hasUnread) FontWeight.Bold else MaterialTheme.typography.titleMedium.fontWeight,
                            ),
                            color = VeilSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (!previewText.isNullOrBlank()) {
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                            color = VeilMutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                AppIconWithUnreadDot(
                    app = app,
                    iconSize = iconSize,
                    packBitmap = packBitmap,
                    useMonochromeIcons = useMonochromeIcons,
                    hasUnread = hasUnread,
                    dotTestTag = "home_app_unread_dot_${app.packageName}",
                )
            }
        }

        if (!isReordering) {
            AppUnreadActionMenu(
                expanded = menuExpanded,
                hasUnread = hasUnread,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                canReorderFavorites = canReorderFavorites,
                onDismiss = { menuExpanded = false },
                onRenameApp = onRenameApp,
                onChangeAppIcon = onChangeAppIcon,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onReorderFavorites = onReorderFavorites,
                onDismissUnread = onDismissUnread,
                onOpenAppInfo = onOpenAppInfo,
                onUninstallApp = onUninstallApp,
            )
        }
    }
}

@Composable
private fun AppIconWithUnreadDot(
    app: AppItem,
    iconSize: Dp,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    hasUnread: Boolean,
    dotTestTag: String,
) {
    Box(contentAlignment = Alignment.Center) {
        MonochromeAppIcon(
            app = app,
            size = iconSize,
            packBitmap = packBitmap,
            monochrome = useMonochromeIcons,
        )
        if (hasUnread) {
            UnreadIndicatorDot(
                size = 8.dp,
                withDarkBorder = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .testTag(dotTestTag),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeFolderItem(
    folderUi: HomeFolderUi,
    packBitmap: ImageBitmap?,
    showFolderLabels: Boolean,
    showNotificationDots: Boolean,
    notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    iconScale: Float,
    minRowHeightDp: Dp,
    isRightAligned: Boolean,
    textShadow: Shadow,
    isReordering: Boolean = false,
    isDragged: Boolean = false,
    dragOffsetY: Float = 0f,
    hasReorderableFolders: Boolean = false,
    onRowMeasured: (Float) -> Unit = {},
    onStartFolderDrag: () -> Unit = {},
    onFolderDragDelta: (Float) -> Unit = {},
    onFinishFolderDrag: () -> Unit = {},
    onToggle: () -> Unit,
    onLaunchNotificationApp: (AppItem) -> Unit,
    onDismissNotification: (FolderNotificationItem) -> Unit,
    onClearFolderAlerts: () -> Unit,
    onRequestEditFolder: () -> Unit,
    onRequestEditFolderApps: () -> Unit,
    onRequestReorderFolderApps: () -> Unit,
    onRequestReorderFolders: () -> Unit,
    onRequestAddFolderWidget: () -> Unit,
    onRequestReplaceFolderWidget: () -> Unit,
    onClearFolderWidget: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val haptics = LocalHapticFeedback.current
    val customIconColor = FolderIconPalette.colorFromArgb(
        folderUi.folder.iconColorArgb,
        Color(FolderIconPalette.presets.first().toInt()),
    )
    val showFolderUnread = showNotificationDots && folderUi.hasUnread
    var folderMenuExpanded by remember(folderUi.folder.id) { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isReordering) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "home_folder_press_scale",
    )

    val baseFolderIcon = if (showFolderLabels) 26f else 30f
    val folderIconSize = (baseFolderIcon * iconScale).dp
    val iconWrapperSize = folderIconSize + 6.dp
    val indentDp = iconWrapperSize + 14.dp + 8.dp

    Column(
        horizontalAlignment = if (isRightAligned) Alignment.End else Alignment.Start,
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragged) 10f else 0f)
            .graphicsLayer {
                translationY = if (isDragged) dragOffsetY else 0f
                scaleX = if (isDragged) 1.02f else 1f
                scaleY = if (isDragged) 1.02f else 1f
            }
            .onSizeChanged { size ->
                if (size.height > 0) {
                    onRowMeasured(size.height.toFloat())
                }
            }
            .testTag("home_folder_${folderUi.folder.id}"),
    ) {
        Box(
            contentAlignment = if (isRightAligned) Alignment.CenterEnd else Alignment.CenterStart,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .then(if (showFolderLabels || isReordering) Modifier.fillMaxWidth() else Modifier)
                    .heightIn(min = minRowHeightDp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (isDragged) {
                            Modifier
                                .background(Color(0xFF1A2232))
                                .border(1.dp, accentColor, RoundedCornerShape(14.dp))
                        } else if (isReordering) {
                            Modifier.background(Color.White.copy(alpha = 0.04f))
                        } else {
                            Modifier.background(VeilHairline.copy(alpha = if (isPressed) 0.22f else 0f))
                        },
                    )
                    .then(
                        if (isReordering) {
                            Modifier.pointerInput(isReordering, folderUi.folder.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { onStartFolderDrag() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onFolderDragDelta(dragAmount.y)
                                    },
                                    onDragEnd = { onFinishFolderDrag() },
                                    onDragCancel = { onFinishFolderDrag() },
                                )
                            }
                        } else {
                            Modifier.combinedClickable(
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                onClick = onToggle,
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    folderMenuExpanded = true
                                },
                            )
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                if (!isRightAligned) {
                    FolderGlyphBox(
                        folderUi = folderUi,
                        packBitmap = packBitmap,
                        customIconColor = customIconColor,
                        folderIconSize = folderIconSize,
                        showFolderUnread = showFolderUnread && !isReordering,
                    )

                    if (showFolderLabels) {
                        Spacer(modifier = Modifier.width(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = folderUi.folder.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    shadow = textShadow,
                                    fontWeight = if (showFolderUnread) {
                                        FontWeight.Bold
                                    } else {
                                        MaterialTheme.typography.titleMedium.fontWeight
                                    },
                                ),
                                color = if (folderUi.isExpanded) customIconColor else VeilSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (showFolderUnread && !isReordering) {
                                Spacer(modifier = Modifier.width(6.dp))
                                UnreadIndicatorDot(
                                    size = 6.dp,
                                    modifier = Modifier.testTag("folder_label_unread_dot_${folderUi.folder.id}"),
                                )
                            }
                        }
                        if (!showFolderUnread && !isReordering) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${folderUi.apps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                                color = VeilMutedSilver,
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        if (isReordering) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = stringResource(R.string.folder_action_reorder_folders),
                                tint = if (isDragged) accentColor else VeilMutedSilver,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_folder_expand),
                                tint = if (folderUi.isExpanded) customIconColor else VeilMutedSilver,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else if (isReordering) {
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = stringResource(R.string.folder_action_reorder_folders),
                            tint = if (isDragged) accentColor else VeilMutedSilver,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    if (showFolderLabels) {
                        if (isReordering) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = stringResource(R.string.folder_action_reorder_folders),
                                tint = if (isDragged) accentColor else VeilMutedSilver,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_folder_expand),
                                tint = if (folderUi.isExpanded) customIconColor else VeilMutedSilver,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (!showFolderUnread && !isReordering) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${folderUi.apps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                                color = VeilMutedSilver,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (showFolderUnread && !isReordering) {
                                UnreadIndicatorDot(
                                    size = 6.dp,
                                    modifier = Modifier.testTag("folder_label_unread_dot_${folderUi.folder.id}"),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = folderUi.folder.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    shadow = textShadow,
                                    fontWeight = if (showFolderUnread) {
                                        FontWeight.Bold
                                    } else {
                                        MaterialTheme.typography.titleMedium.fontWeight
                                    },
                                ),
                                color = if (folderUi.isExpanded) customIconColor else VeilSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                    } else if (isReordering) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = stringResource(R.string.folder_action_reorder_folders),
                            tint = if (isDragged) accentColor else VeilMutedSilver,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    FolderGlyphBox(
                        folderUi = folderUi,
                        packBitmap = packBitmap,
                        customIconColor = customIconColor,
                        folderIconSize = folderIconSize,
                        showFolderUnread = showFolderUnread && !isReordering,
                    )
                }
            }

            if (!isReordering) {
                FolderActionMenu(
                    expanded = folderMenuExpanded,
                    hasWidget = folderUi.folder.topWidget != null,
                    hasApps = folderUi.apps.isNotEmpty(),
                    hasReorderableApps = folderUi.apps.size > 1,
                    hasReorderableFolders = hasReorderableFolders,
                    hasUnread = folderUi.hasUnread,
                    onDismiss = { folderMenuExpanded = false },
                    onEditFolder = onRequestEditFolder,
                    onAddApps = onRequestEditFolderApps,
                    onReorderApps = onRequestReorderFolderApps,
                    onReorderFolders = onRequestReorderFolders,
                    onClearFolderAlerts = onClearFolderAlerts,
                    onAddWidget = onRequestAddFolderWidget,
                    onReplaceWidget = onRequestReplaceFolderWidget,
                    onRemoveWidget = onClearFolderWidget,
                )
            }
        }

        // Inline notification previews beneath folder title (capped cleanly at 2 rows on home)
        if (!isReordering &&
            showFolderUnread &&
            folderUi.unreadNotifications.isNotEmpty() &&
            notificationPreviewPrivacy != NotificationPreviewPrivacy.DOT_ONLY
        ) {
            folderUi.unreadNotifications.take(2).forEach { item ->
                FolderNotificationPreviewRow(
                    notification = item,
                    showMessageBody = notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL,
                    indentDp = indentDp,
                    isRightAligned = isRightAligned,
                    textShadow = textShadow,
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
    customIconColor: Color,
    folderIconSize: Dp,
    showFolderUnread: Boolean,
) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(folderIconSize + 6.dp)
                .clip(CircleShape)
                .background(
                    if (folderUi.isExpanded) {
                        customIconColor.copy(alpha = 0.18f)
                    } else {
                        Color.Transparent
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (packBitmap != null) {
                Image(
                    bitmap = packBitmap,
                    contentDescription = stringResource(R.string.cd_folder_icon),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(folderIconSize),
                )
            } else {
                Icon(
                    imageVector = folderIconForKey(folderUi.folder.iconKey),
                    contentDescription = stringResource(R.string.cd_folder_icon),
                    tint = customIconColor,
                    modifier = Modifier.size(folderIconSize),
                )
            }
        }
        if (showFolderUnread) {
            UnreadIndicatorDot(
                size = 8.dp,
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
    indentDp: Dp,
    isRightAligned: Boolean,
    textShadow: Shadow,
    onClick: () -> Unit,
    onDismissAlert: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isRightAligned) Arrangement.End else Arrangement.Start,
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(
                start = if (isRightAligned) 8.dp else indentDp,
                end = if (isRightAligned) indentDp else 8.dp,
                top = 2.dp,
                bottom = 4.dp,
            )
            .testTag("folder_notification_preview_${notification.app.packageName}"),
    ) {
        if (!isRightAligned) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showMessageBody && notification.message.isNotBlank()) {
                    Text(
                        text = notification.message,
                        style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                        color = VeilSilver.copy(alpha = 0.86f),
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
                    tint = VeilSilver.copy(alpha = 0.78f),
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
                    tint = VeilSilver.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = notification.app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
                if (showMessageBody && notification.message.isNotBlank()) {
                    Text(
                        text = notification.message,
                        style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                        color = VeilSilver.copy(alpha = 0.86f),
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
    onCollapseToHome: () -> Unit,
    onStopReorder: () -> Unit,
    onCommitFolderOrder: (List<String>) -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onRenameApp: (AppItem) -> Unit,
    onChangeAppIcon: (AppItem) -> Unit,
    onDismissUnread: (AppItem) -> Unit,
    onOpenAppInfo: (AppItem) -> Unit,
    onUninstallApp: (AppItem) -> Unit,
    onRemoveAppFromFolder: (AppItem) -> Unit,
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
    onRefreshWeather: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val isRightAligned = state.preferences.listAlignment == ListAlignment.RIGHT
    val isReordering = state.reorderingFolderId == folderUi.folder.id

    BackHandler(enabled = state.editingWidgetKey == null) {
        if (isReordering) {
            onStopReorder()
        } else {
            onCollapseToHome()
        }
    }

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val customIconColor = FolderIconPalette.colorFromArgb(
        folderUi.folder.iconColorArgb,
        Color(FolderIconPalette.presets.first().toInt()),
    )
    val folderWidgetKey = "folder_${folderUi.folder.id}"
    val showFolderUnread = state.preferences.showNotificationDots && folderUi.hasUnread
    val iconScale = state.preferences.menuIconScale
    val baseFolderAppIcon = 28f
    val folderAppIconSize = (baseFolderAppIcon * iconScale).dp
    val minFolderAppRowHeight = maxOf(48f, baseFolderAppIcon * iconScale + 14f).dp
    val unreadMessages = state.unreadMessagesByBadgeKey

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.24f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapseToHome,
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp),
    ) {
        val maxCardHeight = (maxHeight - 168.dp).coerceIn(240.dp, 540.dp)

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .heightIn(max = maxCardHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("open_folder_card_${folderUi.folder.id}"),
            shape = RoundedCornerShape(24.dp),
            color = VeilDarkGlassDeep,
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    if (packBitmap != null) {
                        Image(
                            bitmap = packBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = folderIconForKey(folderUi.folder.iconKey),
                            contentDescription = null,
                            tint = customIconColor,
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
                        ),
                        color = VeilSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (showFolderUnread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        UnreadIndicatorDot(size = 6.dp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = onCollapseToHome,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("open_folder_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_folder_collapse),
                            tint = VeilMutedSilver,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                val topWidget = folderUi.folder.topWidget
                if (topWidget != null) {
                    WidgetSlotView(
                        slot = topWidget,
                        widgetHost = widgetHost,
                        timeText = state.timeText,
                        dateText = state.dateText,
                        weekdayShortText = state.weekdayShortText,
                        shortDateText = state.shortDateText,
                        nextAlarmText = state.nextAlarmText,
                        clockStyleId = state.preferences.clockStyleId,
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
                        onRefreshWeather = onRefreshWeather,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .testTag("folder_top_widget_view_${folderUi.folder.id}"),
                    )
                }

                if (folderUi.apps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.empty_folder_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    val draggableApps = remember(folderUi.folder.id) {
                        folderUi.apps.toMutableStateList()
                    }
                    var draggedIndex by remember(folderUi.folder.id, isReordering) {
                        mutableIntStateOf(-1)
                    }
                    var dragOffsetY by remember(folderUi.folder.id, isReordering) {
                        mutableFloatStateOf(0f)
                    }
                    var rowHeightPx by remember { mutableFloatStateOf(140f) }

                    LaunchedEffect(folderUi.apps, isReordering) {
                        if (draggedIndex == -1) {
                            draggableApps.clear()
                            draggableApps.addAll(folderUi.apps)
                        }
                    }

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
                            val isDragged = isReordering && draggedIndex == index
                            val appHasUnread = state.preferences.showNotificationDots &&
                                app.badgeKey() in folderUi.unreadBadgeKeys
                            val showFullPreview = state.preferences.notificationPreviewPrivacy == NotificationPreviewPrivacy.FULL
                            val previewText = unreadMessages[app.badgeKey()]?.takeIf { appHasUnread && showFullPreview }
                            var appMenuExpanded by remember(app.componentKey) { mutableStateOf(false) }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragged) 10f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragged) dragOffsetY else 0f
                                        scaleX = if (isDragged) 1.02f else 1f
                                        scaleY = if (isDragged) 1.02f else 1f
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
                                                    .background(Color(0xFF1A2232))
                                                    .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                                            } else if (isReordering) {
                                                Modifier.background(Color.White.copy(alpha = 0.03f))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .then(
                                            if (isReordering) {
                                                Modifier.pointerInput(isReordering, folderUi.folder.id, app.componentKey) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            val idx = draggableApps.indexOfFirst {
                                                                it.componentKey == app.componentKey
                                                            }
                                                            if (idx >= 0) {
                                                                draggedIndex = idx
                                                                dragOffsetY = 0f
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            }
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetY += dragAmount.y
                                                            val stepPx = (rowHeightPx + with(density) { 2.dp.toPx() })
                                                                .coerceAtLeast(48f)
                                                            while (dragOffsetY > stepPx * 0.55f &&
                                                                draggedIndex in 0 until draggableApps.lastIndex
                                                            ) {
                                                                val from = draggedIndex
                                                                val to = from + 1
                                                                val moved = draggableApps.removeAt(from)
                                                                draggableApps.add(to, moved)
                                                                draggedIndex = to
                                                                dragOffsetY -= stepPx
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                            while (dragOffsetY < -stepPx * 0.55f && draggedIndex > 0) {
                                                                val from = draggedIndex
                                                                val to = from - 1
                                                                val moved = draggableApps.removeAt(from)
                                                                draggableApps.add(to, moved)
                                                                draggedIndex = to
                                                                dragOffsetY += stepPx
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            if (draggedIndex != -1) {
                                                                val committed = draggableApps.map { it.componentKey }
                                                                draggedIndex = -1
                                                                dragOffsetY = 0f
                                                                onCommitFolderOrder(committed)
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            if (draggedIndex != -1) {
                                                                val committed = draggableApps.map { it.componentKey }
                                                                draggedIndex = -1
                                                                dragOffsetY = 0f
                                                                onCommitFolderOrder(committed)
                                                            }
                                                        },
                                                    )
                                                }
                                            } else {
                                                Modifier.combinedClickable(
                                                    onClick = { onLaunchApp(app) },
                                                    onLongClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        appMenuExpanded = true
                                                    },
                                                )
                                            },
                                        )
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                        .testTag("folder_app_${app.packageName}"),
                                ) {
                                    if (!isRightAligned) {
                                        Box(contentAlignment = Alignment.Center) {
                                            // Color icons always rendered inside open folders
                                            MonochromeAppIcon(
                                                app = app,
                                                size = folderAppIconSize,
                                                packBitmap = state.appPackIcons[app.componentKey],
                                                monochrome = false,
                                            )
                                            if (appHasUnread && !isReordering) {
                                                UnreadIndicatorDot(
                                                    size = 8.dp,
                                                    withDarkBorder = true,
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
                                                    ),
                                                    color = VeilSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (appHasUnread && !isReordering) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    UnreadIndicatorDot(
                                                        size = 6.dp,
                                                        modifier = Modifier.testTag("folder_app_label_unread_dot_${app.packageName}"),
                                                    )
                                                }
                                            }
                                            if (!previewText.isNullOrBlank() && !isReordering) {
                                                Text(
                                                    text = previewText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = VeilMutedSilver,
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
                                                        modifier = Modifier.testTag("folder_app_label_unread_dot_${app.packageName}"),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                }
                                                Text(
                                                    text = app.label,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = if (appHasUnread) FontWeight.Bold else FontWeight.Normal,
                                                    ),
                                                    color = VeilSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                            }
                                            if (!previewText.isNullOrBlank() && !isReordering) {
                                                Text(
                                                    text = previewText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = VeilMutedSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.End,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Box(contentAlignment = Alignment.Center) {
                                            // Color icons always rendered inside open folders
                                            MonochromeAppIcon(
                                                app = app,
                                                size = folderAppIconSize,
                                                packBitmap = state.appPackIcons[app.componentKey],
                                                monochrome = false,
                                            )
                                            if (appHasUnread && !isReordering) {
                                                UnreadIndicatorDot(
                                                    size = 8.dp,
                                                    withDarkBorder = true,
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
            }
        }
    }
}

@Composable
private fun FolderActionMenu(
    expanded: Boolean,
    hasWidget: Boolean,
    hasApps: Boolean,
    hasReorderableApps: Boolean,
    hasReorderableFolders: Boolean,
    hasUnread: Boolean,
    onDismiss: () -> Unit,
    onEditFolder: () -> Unit,
    onAddApps: () -> Unit,
    onReorderApps: () -> Unit,
    onReorderFolders: () -> Unit,
    onClearFolderAlerts: () -> Unit,
    onAddWidget: () -> Unit,
    onReplaceWidget: () -> Unit,
    onRemoveWidget: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = VeilDarkGlassDeep,
        border = BorderStroke(1.dp, VeilHairlineStrong),
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.folder_action_edit),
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
                onEditFolder()
            },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.folder_action_add_apps),
                    color = VeilSilver,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.PlaylistAdd,
                    contentDescription = null,
                    tint = accentColor,
                )
            },
            onClick = {
                onDismiss()
                onAddApps()
            },
        )
        if (hasReorderableApps) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_reorder_apps),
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
                    onReorderApps()
                },
            )
        }
        if (hasReorderableFolders) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_reorder_folders),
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
                    onReorderFolders()
                },
            )
        }
        if (hasApps && hasUnread) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_clear_alerts),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DoneAll,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    onDismiss()
                    onClearFolderAlerts()
                },
            )
        }
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.folder_action_add_widget),
                    color = VeilSilver,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Widgets,
                    contentDescription = null,
                    tint = accentColor,
                )
            },
            onClick = {
                onDismiss()
                onAddWidget()
            },
        )
        if (hasWidget) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_replace_widget),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    onDismiss()
                    onReplaceWidget()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.folder_action_remove_widget),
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
                    onRemoveWidget()
                },
            )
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
    val accentColor = LocalVeilAccent.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = VeilDarkGlassDeep,
        border = BorderStroke(1.dp, VeilHairlineStrong),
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
