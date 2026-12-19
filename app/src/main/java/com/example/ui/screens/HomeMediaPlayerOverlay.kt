package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.AppItem
import com.example.ui.components.HomeMusicPlayerCard
import com.example.ui.theme.LocalVeilTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

data class FreeformDragBounds(
    val minXdp: Float,
    val maxXdp: Float,
    val minYdp: Float,
    val maxYdp: Float,
)

fun computeFreeformMediaPlayerBounds(
    canvasMaxWidthDp: Float,
    canvasMinYDp: Float,
    canvasMaxHeightDp: Float,
    itemWidthDp: Float,
    itemHeightDp: Float,
    horizontalMarginBleedDp: Float = 20f,
): FreeformDragBounds {
    val bleed = horizontalMarginBleedDp.coerceAtLeast(0f)
    val minX = -bleed
    val maxX = (canvasMaxWidthDp - itemWidthDp + bleed).coerceAtLeast(minX)
    val maxY = (canvasMaxHeightDp - itemHeightDp).coerceAtLeast(canvasMinYDp)
    return FreeformDragBounds(
        minXdp = minX,
        maxXdp = maxX,
        minYdp = canvasMinYDp,
        maxYdp = maxY,
    )
}

@Composable
internal fun FreeformMusicPlayerItem(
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
