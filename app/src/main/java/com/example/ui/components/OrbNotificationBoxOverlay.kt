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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.NotificationsNone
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilGenieTransitionContainer
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.drawRadialSmokeRingBurst
import com.example.ui.theme.resolveVeilGlassSmokePalette
import com.example.ui.theme.veilGlassSmokeSurface
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Standalone Veil Orb Notification Box overlay using Part 2's orange glassy mystic-smoke
 * surface and genie open/close animations + whoosh SFX.
 *
 * Mirrors the App Bubble Notification Box behavior:
 * - Groups notifications by app (or by conversation when a single app has alerts).
 * - Swiping an individual row clears only that notification/group.
 * - Includes a Dismiss All button at the bottom.
 * - Closes with the genie-back-in-the-bottle animation and whoosh SFX on:
 *   (1) opening a notification, (2) tapping Dismiss All, (3) swiping up from the bottom
 *   of the box, or (4) tapping outside the box (plus system back / clearing the last alert).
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
    onGenieOpenSound: () -> Unit,
    onGenieCloseSound: () -> Unit,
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

    // Absorb all unconsumed vertical scroll/fling deltas inside the box so scrolling never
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

    val boxTitle = stringResource(R.string.orb_notif_box_title)
    val currentModel = remember(notifications, boxTitle) {
        buildExpandedNotificationBoxModel(
            sourceSlotId = "orb_notification_box",
            headerTitle = boxTitle,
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
            onGenieOpenSound()
        } else if (!visible && wasBoxShown) {
            wasBoxShown = false
            hadNotificationsOnOpen = false
            onGenieCloseSound()
        }
    }

    // Auto-close cleanly when the user swipes away the last remaining notification
    LaunchedEffect(visible, hadNotificationsOnOpen, notifications.size) {
        if (visible && hadNotificationsOnOpen && notifications.isEmpty()) {
            onDismissBox()
        }
    }

    BackHandler(enabled = visible) {
        onGenieCloseSound()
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
            clearanceAboveTopDp = 64f,
        )
    }
    if (visible) {
        heldBounds = computedBounds
    }
    val boxBounds = (if (visible) computedBounds else heldBounds) ?: computedBounds
    val topSafeYPx = maxOf(with(density) { 16.dp.toPx() }, safeInsets.topPx + with(density) { 12.dp.toPx() })
    val maxBoxHeightDp = with(density) {
        val minBoxHeightPx = 160.dp.toPx()
        (boxBounds.bottom - topSafeYPx).coerceAtLeast(minBoxHeightPx).toDp()
    }.coerceAtMost(356.dp)
    val maxListHeightDp = (maxBoxHeightDp - 124.dp).coerceIn(96.dp, 224.dp)
    var measuredBoxHeightPx by remember { mutableIntStateOf(0) }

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
        // Close trigger (4): tapping outside the box closes it with genie exit animation + SFX
        if (visible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            onGenieCloseSound()
                            onDismissBox()
                        },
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
            val boxShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
            val primaryInk = Color(0xFFFFF8F0)
            val mutedInk = primaryInk.copy(alpha = 0.76f)
            val swipeUpCloseThresholdPx = with(density) { 54.dp.toPx() }
            var dragUpOffsetPx by remember(visible) { mutableFloatStateOf(0f) }

            val dismissAllBg = UnreadFolderOrange.copy(alpha = 0.88f)
            val dismissAllBorder = Color(0xFFFFC56B).copy(alpha = 0.65f)
            val totalCount = activeModel.allAlertsToClear.size
            val dismissAllLabel = if (totalCount > 1) {
                stringResource(R.string.orb_notif_dismiss_all_count, totalCount)
            } else {
                stringResource(R.string.orb_notif_dismiss_all)
            }

            // Close trigger (3): swipe up from the bottom handle / Dismiss All region closes box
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
                            onGenieCloseSound()
                            onDismissBox()
                        }
                    },
                    onDragCancel = {
                        dragUpOffsetPx = 0f
                    },
                )
            }

            Surface(
                shape = boxShape,
                color = Color.Transparent,
                border = null,
                shadowElevation = 0.dp,
                modifier = genieModifier
                    .offset {
                        val effectiveHeightPx = if (measuredBoxHeightPx > 0) {
                            measuredBoxHeightPx.toFloat()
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
                    .heightIn(max = maxBoxHeightDp)
                    .onSizeChanged { size ->
                        if (size.height > 0 && size.height != measuredBoxHeightPx) {
                            measuredBoxHeightPx = size.height
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .nestedScroll(consumeVerticalScrollConnection)
                    .pointerInput(visible) {
                        if (!visible) return@pointerInput
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, _ -> change.consume() },
                        )
                    }
                    .veilGlassSmokeSurface(
                        tier = VeilSurfaceTier.OVERLAY,
                        isNotificationOrange = true,
                        componentKey = VeilComponentKeys.NOTIFICATIONS,
                        shape = boxShape,
                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    )
                    .testTag("orb_notification_box"),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(UnreadFolderOrange),
                        )
                        Text(
                            text = activeModel.headerTitle.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                letterSpacing = 0.9.sp,
                            ),
                            color = primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.orb_notif_swipe_up_close_hint),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = mutedInk,
                            maxLines = 1,
                        )
                    }

                    if (activeModel.displayedNotifications.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp)
                                .then(swipeUpToCloseModifier)
                                .testTag("orb_notification_box_empty"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsNone,
                                contentDescription = null,
                                tint = mutedInk,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = stringResource(R.string.orb_notif_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = mutedInk,
                                maxLines = 1,
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                            onGenieCloseSound()
                                            onOpenNotification(item, groupedForRow)
                                        },
                                        onDismiss = { onDismissNotificationItems(groupedForRow) },
                                    )
                                }
                            }
                        }
                    }

                    // Bottom area: Dismiss All button + subtle drag handle pill for swipe-up-to-close
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(swipeUpToCloseModifier)
                            .testTag("orb_notification_box_bottom_handle"),
                    ) {
                        if (activeModel.displayedNotifications.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = dismissAllBg,
                                border = BorderStroke(1.dp, dismissAllBorder),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onGenieCloseSound()
                                        onDismissAll()
                                    }
                                    .testTag("orb_notification_box_dismiss_all_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ClearAll,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = dismissAllLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Subtle bottom drag bar visual cue for swipe-up close gesture
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp, bottom = 1.dp)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.42f)),
                        )
                    }
                }
            }
        }

        // Outward radial smoke-ring burst centered on the tapped notification row (frame 00:05)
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
