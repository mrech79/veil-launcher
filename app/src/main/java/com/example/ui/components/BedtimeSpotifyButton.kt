package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AdaptiveNightSoftWhite
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilOrbAmberGreenGlassTint
import com.example.ui.theme.VeilOrbAmberGreenSmokeCore
import com.example.ui.theme.VeilOrbAmberGreenSmokeShadow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Crescent moon + musical note sleep icon tinted cleanly with the adaptive Bedtime color.
 */
@Composable
fun BedtimeSleepMoonMusicIcon(
    tint: Color,
    size: Dp = 26.dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(size * 0.88f)
                .align(Alignment.CenterStart),
        )
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(size * 0.50f)
                .align(Alignment.TopEnd)
                .offset(x = 1.dp, y = (-1).dp),
        )
    }
}

/**
 * Bedtime-only circular Spotify quick-play trigger matching Veil's frosted glass aesthetic.
 *
 * - Quick tap immediately starts the default Spotify playlist in the background.
 * - Long-press opens the radial fan menu (up to 4 saved playlists + Settings).
 * - Swiping the icon away dismisses it for the current Bedtime session only.
 */
@Composable
fun BedtimeSpotifyButton(
    isRadialMenuOpen: Boolean,
    onQuickTap: () -> Unit,
    onDismissForSession: () -> Unit,
    onRadialStart: (originInRootPx: Offset, openInTapMode: Boolean) -> Unit,
    onRadialMove: (pointerInRootPx: Offset) -> Unit,
    onRadialEnd: (dragReleasedOnSlot: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color? = null,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val musicNoteTint = (iconTint ?: if (adaptiveContrast.isOverrideActive) {
        AdaptiveNightSoftWhite
    } else {
        Color(veilTheme.onSurfaceArgb.toInt())
    }).copy(alpha = 1f)
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val dismissThresholdPx = with(density) { 54.dp.toPx() }
    val swipeDragOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var isPressedOrHeld by remember { mutableStateOf(false) }
    var isSwipingAway by remember { mutableStateOf(false) }
    var buttonCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val latestOnQuickTap by rememberUpdatedState(onQuickTap)
    val latestOnDismiss by rememberUpdatedState(onDismissForSession)
    val latestOnRadialStart by rememberUpdatedState(onRadialStart)
    val latestOnRadialMove by rememberUpdatedState(onRadialMove)
    val latestOnRadialEnd by rememberUpdatedState(onRadialEnd)

    val buttonDescription = stringResource(R.string.cd_bedtime_spotify_button)
    val isActive = isRadialMenuOpen || isPressedOrHeld
    val scale by animateFloatAsState(
        targetValue = when {
            isRadialMenuOpen -> 0.94f
            isPressedOrHeld -> 0.95f
            isSwipingAway -> 0.90f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bedtime_spotify_scale",
    )
    val dismissDragAlpha = (1f - (hypot(swipeDragOffset.value.x, swipeDragOffset.value.y) / (dismissThresholdPx * 1.45f)))
        .coerceIn(0.28f, 1f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(60.dp)
            .offset {
                IntOffset(
                    x = swipeDragOffset.value.x.roundToInt(),
                    y = swipeDragOffset.value.y.roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = dismissDragAlpha
            }
            .onGloballyPositioned { coords ->
                buttonCoords = coords
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = buttonDescription
                onClick {
                    latestOnQuickTap()
                    true
                }
                onLongClick {
                    val center = buttonCoords?.let {
                        if (it.isAttached) it.boundsInRoot().center else Offset.Zero
                    } ?: Offset.Zero
                    latestOnRadialStart(center, true)
                    true
                }
            }
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                val longPressTimeoutMs = 260L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressedOrHeld = true
                    isSwipingAway = false

                    val downLocal = down.position
                    var currentLocal = downLocal
                    var totalDx = 0f
                    var totalDy = 0f
                    var swipeActive = false
                    var radialActive = false
                    var gestureFinished = false
                    var swipeVelocityTrackStartMs = down.uptimeMillis

                    // Hold threshold waits for either long-press, drag, or release
                    val dragStartEvent = withTimeoutOrNull(longPressTimeoutMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                gestureFinished = true
                                return@withTimeoutOrNull null
                            }
                            val delta = change.positionChange()
                            currentLocal = change.position
                            totalDx += delta.x
                            totalDy += delta.y
                            change.consume()
                            if (hypot(totalDx, totalDy) > touchSlop) {
                                return@withTimeoutOrNull change
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        null
                    }

                    if (gestureFinished) {
                        isPressedOrHeld = false
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnQuickTap()
                        return@awaitEachGesture
                    }

                    if (dragStartEvent == null) {
                        // Long-press held past timeout without dragging -> launch radial fan
                        radialActive = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val originInRoot = buttonCoords?.let {
                            if (it.isAttached) it.boundsInRoot().center else null
                        } ?: currentLocal
                        latestOnRadialStart(originInRoot, false)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            currentLocal = change.position
                            change.consume()
                            val rootPos = buttonCoords?.let {
                                if (it.isAttached) it.localToRoot(currentLocal) else null
                            } ?: currentLocal
                            latestOnRadialMove(rootPos)
                        }

                        isPressedOrHeld = false
                        latestOnRadialEnd(true)
                    } else {
                        // Dragged before long-press -> swipe-to-dismiss for current Bedtime session
                        swipeActive = true
                        isSwipingAway = true
                        swipeVelocityTrackStartMs = dragStartEvent.uptimeMillis

                        while (true) {
                            val clampedY = totalDy.coerceAtLeast(-with(density) { 18.dp.toPx() })
                            scope.launch {
                                swipeDragOffset.snapTo(Offset(totalDx, clampedY))
                            }
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                val elapsedMs = (change.uptimeMillis - swipeVelocityTrackStartMs).coerceAtLeast(1L)
                                val distPx = hypot(totalDx, clampedY)
                                val speedPxPerSec = (distPx / elapsedMs) * 1000f
                                val shouldDismiss = distPx >= dismissThresholdPx ||
                                    (distPx >= with(density) { 26.dp.toPx() } && speedPxPerSec >= 550f)

                                isPressedOrHeld = false
                                isSwipingAway = false
                                if (shouldDismiss) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val dirX = if (abs(totalDx) >= 1f) totalDx else 0f
                                    val dirY = if (abs(clampedY) >= 1f) clampedY else 0f
                                    val norm = hypot(dirX, dirY).coerceAtLeast(1f)
                                    val flyDist = with(density) { 140.dp.toPx() }
                                    scope.launch {
                                        swipeDragOffset.animateTo(
                                            targetValue = Offset(
                                                x = (dirX / norm) * flyDist,
                                                y = (dirY / norm) * flyDist,
                                            ),
                                            animationSpec = tween(durationMillis = 160),
                                        )
                                        latestOnDismiss()
                                        swipeDragOffset.snapTo(Offset.Zero)
                                    }
                                } else {
                                    scope.launch {
                                        swipeDragOffset.animateTo(
                                            targetValue = Offset.Zero,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                }
                                break
                            }
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y
                            change.consume()
                        }
                    }

                    if (!radialActive && !swipeActive) {
                        isPressedOrHeld = false
                        isSwipingAway = false
                    }
                }
            }
            .testTag("bedtime_spotify_button"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(60.dp),
        ) {
            MiniGlassSmokeOrb(
                size = 60.dp,
                smokeColor = VeilOrbAmberGreenSmokeCore,
                glassTint = VeilOrbAmberGreenGlassTint,
                smokeIntensity = if (isActive) 0.98f else 0.90f,
                rotationDurationMs = 9_000,
                testTag = null,
            )
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = musicNoteTint,
                modifier = Modifier
                    .size(27.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    VeilOrbAmberGreenSmokeShadow.copy(alpha = 0.52f),
                                    Color.Transparent,
                                ),
                            ),
                            radius = size.minDimension * 0.72f,
                        )
                    },
            )
        }
    }
}
