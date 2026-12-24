package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.RadialFanNotificationItem
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilGenieTransitionContainer
import com.example.ui.theme.VeilNotificationAmberHighlight
import com.example.ui.theme.VeilNotificationOrangeCore
import com.example.ui.theme.drawRadialSmokeRingBurst
import com.example.ui.theme.resolveVeilGlassSmokePalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Frameless standalone Veil Orb notification stack overlay floating individual 3D frosted amber
 * glass pills directly inside the billowing orange mystic-smoke plume emerging from the orb.
 *
 * - No outer bounding container, header, handle, border, or instructional text.
 * - Swiping an individual notification away keeps the remaining cards open, auto-closing only
 *   when zero notifications remain.
 * - Includes a highly transparent frosted amber glass Dismiss All pill at the bottom.
 */
@Composable
fun OrbNotificationBoxOverlay(
    visible: Boolean,
    notifications: List<RadialFanNotificationItem>,
    orbOriginInRootPx: Offset,
    screenSizePx: Pair<Float, Float>,
    safeInsets: RadialArcSafeInsets,
    notificationPreviewPrivacy: String,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    onOpenNotification: (RadialFanNotificationItem, List<RadialFanNotificationItem>) -> Unit,
    onDismissNotificationItems: (List<RadialFanNotificationItem>) -> Unit,
    onDismissAll: () -> Unit,
    onDismissBox: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val accentColor = LocalVeilAccent.current
    val wallpaperTint = LocalWallpaperTint.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val smokePalette = remember(veilTheme, wallpaperTint, adaptiveContrast.isOverrideActive) {
        resolveVeilGlassSmokePalette(
            isNotificationOrange = true,
            theme = veilTheme,
            wallpaperTint = wallpaperTint,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }

    var isMountedForExit by remember { mutableStateOf(visible) }
    var wasBoxShown by remember { mutableStateOf(false) }
    var hadNotificationsOnOpen by remember { mutableStateOf(false) }
    var overlayRootOriginPx by remember { mutableStateOf(Offset.Zero) }
    val rowCenterInRootByKey = remember { mutableStateMapOf<String, Offset>() }
    var tapBurstCenterLocalPx by remember { mutableStateOf<Offset?>(null) }
    val tapBurstProgress = remember { Animatable(0f) }

    // Absorb all unconsumed vertical scroll/fling deltas inside the stack so scrolling never
    // bubbles out to the launcher's All Apps swipe-up or shade swipe-down gestures.
    val consumeVerticalScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity = Velocity(0f, available.y)
        }
    }

    val currentModel = remember(notifications) {
        buildExpandedNotificationBoxModel(
            sourceSlotId = "orb_notification_box",
            headerTitle = "",
            notifications = notifications,
        )
    }

    var heldModel by remember { mutableStateOf<ExpandedNotificationBoxModel?>(null) }
    var heldBounds by remember { mutableStateOf<Rect?>(null) }

    if (visible) {
        isMountedForExit = true
        heldModel = currentModel
    }

    LaunchedEffect(visible) {
        if (visible && !wasBoxShown) {
            wasBoxShown = true
            hadNotificationsOnOpen = notifications.isNotEmpty()
        } else if (!visible && wasBoxShown) {
            wasBoxShown = false
            hadNotificationsOnOpen = false
        }
    }

    // Auto-close cleanly when the user swipes away the last remaining notification
    LaunchedEffect(visible, hadNotificationsOnOpen, notifications.size) {
        if (visible && hadNotificationsOnOpen && notifications.isEmpty()) {
            onDismissBox()
        }
    }

    BackHandler(enabled = visible) {
        onDismissBox()
    }

    if (!visible && !isMountedForExit) return

    val activeModel = if (visible) currentModel else heldModel
    if (activeModel == null) return

    val rowCountForBounds = activeModel.displayedNotifications.size.coerceAtLeast(1)
    val anchorPx = if (orbOriginInRootPx != Offset.Zero) {
        orbOriginInRootPx
    } else {
        Offset(
            x = screenSizePx.first * 0.5f,
            y = screenSizePx.second - safeInsets.bottomPx - with(density) { 64.dp.toPx() },
        )
    }

    val computedBounds = remember(
        anchorPx,
        rowCountForBounds,
        screenSizePx,
        density.density,
        safeInsets,
    ) {
        computeExpandedNotificationBoxBounds(
            bubbleCenterPx = anchorPx,
            rowCount = rowCountForBounds,
            screenWidthPx = screenSizePx.first,
            screenHeightPx = screenSizePx.second,
            density = density.density,
            safeInsets = safeInsets,
            anchorRadiusDp = 30f,
            clearanceAboveTopDp = 62f,
        )
    }
    if (visible) {
        heldBounds = computedBounds
    }
    val boxBounds = (if (visible) computedBounds else heldBounds) ?: computedBounds
    val topSafeYPx = maxOf(with(density) { 16.dp.toPx() }, safeInsets.topPx + with(density) { 12.dp.toPx() })
    val maxStackHeightDp = with(density) {
        val minHeightPx = 140.dp.toPx()
        (boxBounds.bottom - topSafeYPx).coerceAtLeast(minHeightPx).toDp()
    }.coerceAtMost(420.dp)
    val maxListHeightDp = (maxStackHeightDp - 68.dp).coerceIn(96.dp, 340.dp)
    var measuredStackHeightPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(28f)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    overlayRootOriginPx = coords.boundsInRoot().topLeft
                }
            }
            .testTag("orb_notification_box_overlay"),
    ) {
        // Tapping outside the floating pills closes the stack with the genie exit animation
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissBox,
                    )
                    .testTag("orb_notification_box_outside_scrim"),
            )
        }

        VeilGenieTransitionContainer(
            visible = visible,
            orbOriginPx = anchorPx,
            boxBoundsPx = boxBounds,
            isNotificationOrange = true,
            onExited = {
                if (!visible) {
                    isMountedForExit = false
                    heldModel = null
                    heldBounds = null
                }
            },
        ) { genieModifier ->
            val widthDp = with(density) { boxBounds.width.toDp() }
            val primaryInk = Color(0xFFFFF8F0)
            val swipeUpCloseThresholdPx = with(density) { 54.dp.toPx() }
            var dragUpOffsetPx by remember(visible) { mutableFloatStateOf(0f) }

            val dismissAllShape = RoundedCornerShape(22.dp)
            val dismissAllFillBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to VeilNotificationAmberHighlight.copy(alpha = 0.28f),
                    0.50f to VeilNotificationOrangeCore.copy(alpha = 0.24f),
                    1.00f to Color(0xFF3A1B06).copy(alpha = 0.34f),
                ),
            )
            val dismissAllSheenBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFF0D2).copy(alpha = 0.22f),
                    0.45f to Color(0xFFFFD898).copy(alpha = 0.06f),
                    1.00f to Color.Transparent,
                ),
            )
            val dismissAllBorder = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFE4A8).copy(alpha = 0.72f),
                        VeilNotificationAmberHighlight.copy(alpha = 0.56f),
                        Color(0xFFFFB452).copy(alpha = 0.42f),
                    ),
                ),
            )
            val tightTextShadow = remember {
                Shadow(
                    color = Color.Black.copy(alpha = 0.62f),
                    offset = Offset(0f, 1f),
                    blurRadius = 4f,
                )
            }
            val totalCount = activeModel.allAlertsToClear.size
            val dismissAllLabel = if (totalCount > 1) {
                stringResource(R.string.orb_notif_dismiss_all_count, totalCount)
            } else {
                stringResource(R.string.orb_notif_dismiss_all)
            }

            // Invisible upward drag close support anchored to the bottom button region
            val swipeUpToCloseModifier = Modifier.pointerInput(visible) {
                if (!visible) return@pointerInput
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount < 0f || dragUpOffsetPx < 0f) {
                            change.consume()
                            dragUpOffsetPx = (dragUpOffsetPx + dragAmount).coerceIn(
                                -swipeUpCloseThresholdPx * 1.8f,
                                0f,
                            )
                        }
                    },
                    onDragEnd = {
                        val shouldClose = dragUpOffsetPx <= -swipeUpCloseThresholdPx
                        dragUpOffsetPx = 0f
                        if (shouldClose) {
                            onDismissBox()
                        }
                    },
                    onDragCancel = {
                        dragUpOffsetPx = 0f
                    },
                )
            }

            // Frameless floating stack directly over the billowing amber smoke column
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = genieModifier
                    .offset {
                        val effectiveHeightPx = if (measuredStackHeightPx > 0) {
                            measuredStackHeightPx.toFloat()
                        } else {
                            boxBounds.height
                        }
                        val anchoredTopPx = (boxBounds.bottom - effectiveHeightPx).coerceAtLeast(topSafeYPx)
                        IntOffset(
                            x = boxBounds.left.roundToInt(),
                            y = (anchoredTopPx + dragUpOffsetPx * 0.45f).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        val dragProgress = (-dragUpOffsetPx / swipeUpCloseThresholdPx).coerceIn(0f, 1f)
                        alpha = 1f - dragProgress * 0.22f
                    }
                    .width(widthDp)
                    .heightIn(max = maxStackHeightDp)
                    .onSizeChanged { size ->
                        if (size.height > 0 && size.height != measuredStackHeightPx) {
                            measuredStackHeightPx = size.height
                        }
                    }
                    .nestedScroll(consumeVerticalScrollConnection)
                    .testTag("orb_notification_box"),
            ) {
                if (activeModel.displayedNotifications.isNotEmpty()) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = maxListHeightDp)
                            .testTag("orb_notification_box_list"),
                    ) {
                        items(
                            items = activeModel.displayedNotifications,
                            key = { it.sbnKey },
                        ) { item ->
                            val groupedForRow = activeModel.groupedAlertsBySbnKey[item.sbnKey]
                                .orEmpty()
                                .ifEmpty { listOf(item) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        if (coords.isAttached) {
                                            rowCenterInRootByKey[item.sbnKey] = coords.boundsInRoot().center
                                        }
                                    },
                            ) {
                                SwipeableRadialNotificationRow(
                                    item = item,
                                    isSelected = false,
                                    isSwipeEnabled = visible,
                                    groupedCount = groupedForRow.size,
                                    primaryInkColor = primaryInk,
                                    accentColor = accentColor,
                                    notificationPreviewPrivacy = notificationPreviewPrivacy,
                                    appPackIcon = appPackIcons[item.app.componentKey],
                                    useMonochromeIcons = useMonochromeIcons,
                                    isFreestanding = true,
                                    onOpen = {
                                        val rowCenterRoot = rowCenterInRootByKey[item.sbnKey] ?: boxBounds.center
                                        tapBurstCenterLocalPx = rowCenterRoot - overlayRootOriginPx
                                        scope.launch {
                                            tapBurstProgress.snapTo(0f)
                                            tapBurstProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(durationMillis = 340),
                                            )
                                            tapBurstCenterLocalPx = null
                                        }
                                        onOpenNotification(item, groupedForRow)
                                    },
                                    onDismiss = { onDismissNotificationItems(groupedForRow) },
                                )
                            }
                        }
                    }

                    // Highly transparent frosted amber glass Dismiss All pill floating at stack base
                    Surface(
                        shape = dismissAllShape,
                        color = Color.Transparent,
                        border = dismissAllBorder,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .minimumInteractiveComponentSize()
                            .then(swipeUpToCloseModifier)
                            .clip(dismissAllShape)
                            .background(dismissAllFillBrush)
                            .background(dismissAllSheenBrush)
                            .clickable { onDismissAll() }
                            .testTag("orb_notification_box_dismiss_all_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ClearAll,
                                contentDescription = null,
                                tint = Color(0xFFFFF8EC),
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = dismissAllLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.5.sp,
                                    shadow = tightTextShadow,
                                ),
                                color = Color(0xFFFFF8EC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Outward radial smoke-ring burst centered on the tapped notification pill
        val activeBurstCenter = tapBurstCenterLocalPx
        if (activeBurstCenter != null && tapBurstProgress.value > 0.005f && tapBurstProgress.value < 0.995f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(30f),
            ) {
                drawRadialSmokeRingBurst(
                    centerPx = activeBurstCenter,
                    maxRadiusPx = 156.dp.toPx(),
                    progress = tapBurstProgress.value,
                    palette = smokePalette,
                )
            }
        }
    }
}
