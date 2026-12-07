package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.DualButtonIconKey
import com.example.ui.theme.VeilDarkGlass
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilSilver
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class ActionButtonDirection {
    NONE,
    UP,
    LEFT,
    DOWN,
    RIGHT,
}

fun dualButtonVectorForKey(iconKey: String): ImageVector? = when (iconKey) {
    DualButtonIconKey.BOLT -> Icons.Outlined.Bolt
    DualButtonIconKey.DOT -> Icons.Outlined.RadioButtonChecked
    DualButtonIconKey.APPS -> Icons.Outlined.Apps
    DualButtonIconKey.COMPASS -> Icons.Outlined.Explore
    DualButtonIconKey.SPARK -> Icons.Outlined.AutoAwesome
    DualButtonIconKey.SEARCH -> Icons.Outlined.Search
    DualButtonIconKey.PHONE -> Icons.Outlined.Phone
    DualButtonIconKey.CAMERA -> Icons.Outlined.CameraAlt
    DualButtonIconKey.TERMINAL -> Icons.Outlined.Terminal
    else -> null
}

@Composable
fun DualActionButton(
    primaryApp: AppItem?,
    swipeUpApp: AppItem?,
    swipeLeftApp: AppItem?,
    swipeDownApp: AppItem?,
    swipeRightApp: AppItem?,
    iconKey: String,
    onTapLaunch: () -> Unit,
    onSwipeUpLaunch: () -> Unit,
    onSwipeLeftLaunch: () -> Unit,
    onSwipeDownLaunch: () -> Unit,
    onSwipeRightLaunch: () -> Unit,
    onRepositionStart: () -> Unit = {},
    onRepositionDeltaPx: (Float) -> Unit = {},
    onRepositionEnd: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val maxVisualPullPx = with(density) { 20.dp.toPx() }

    val visualOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var armedDirection by remember { mutableStateOf(ActionButtonDirection.NONE) }
    var isRepositioning by remember { mutableStateOf(false) }

    val latestTap by rememberUpdatedState(onTapLaunch)
    val latestSwipeUp by rememberUpdatedState(onSwipeUpLaunch)
    val latestSwipeLeft by rememberUpdatedState(onSwipeLeftLaunch)
    val latestSwipeDown by rememberUpdatedState(onSwipeDownLaunch)
    val latestSwipeRight by rememberUpdatedState(onSwipeRightLaunch)
    val latestRepositionStart by rememberUpdatedState(onRepositionStart)
    val latestRepositionDeltaPx by rememberUpdatedState(onRepositionDeltaPx)
    val latestRepositionEnd by rememberUpdatedState(onRepositionEnd)

    val buttonDescription = stringResource(R.string.cd_dual_action_button)
    val isSwipeArmed = armedDirection != ActionButtonDirection.NONE
    val isHighlighted = isSwipeArmed || isRepositioning

    val armedApp: AppItem? = when (armedDirection) {
        ActionButtonDirection.UP -> swipeUpApp
        ActionButtonDirection.LEFT -> swipeLeftApp
        ActionButtonDirection.DOWN -> swipeDownApp
        ActionButtonDirection.RIGHT -> swipeRightApp
        ActionButtonDirection.NONE -> primaryApp
    }

    val fallbackDirectionIcon: ImageVector = when (armedDirection) {
        ActionButtonDirection.UP -> Icons.Rounded.KeyboardArrowUp
        ActionButtonDirection.LEFT -> Icons.Rounded.KeyboardArrowLeft
        ActionButtonDirection.DOWN -> Icons.Rounded.KeyboardArrowDown
        ActionButtonDirection.RIGHT -> Icons.Rounded.KeyboardArrowRight
        ActionButtonDirection.NONE -> Icons.Outlined.TouchApp
    }

    Box(
        modifier = modifier
            .size(60.dp)
            .offset {
                IntOffset(
                    x = visualOffset.value.x.roundToInt(),
                    y = visualOffset.value.y.roundToInt(),
                )
            }
            .semantics {
                contentDescription = buttonDescription
                role = Role.Button
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDrag = Offset.Zero
                    var movedPastSlop = false
                    var releasedEarly = false
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis

                    val earlyOutcome = withTimeoutOrNull(longPressTimeoutMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                releasedEarly = true
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                totalDrag += delta
                            }
                            if (hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                movedPastSlop = true
                                change.consume()
                                break
                            }
                        }
                        true
                    }

                    if (releasedEarly) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestTap()
                        return@awaitEachGesture
                    }

                    if (earlyOutcome == null && !movedPastSlop) {
                        // Long-hold detected -> drag left-to-right to reposition the button
                        isRepositioning = true
                        armedDirection = ActionButtonDirection.NONE
                        scope.launch { visualOffset.snapTo(Offset.Zero) }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestRepositionStart()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val dx = change.positionChange().x
                            if (dx != 0f) {
                                latestRepositionDeltaPx(dx)
                                change.consume()
                            }
                        }

                        isRepositioning = false
                        latestRepositionEnd()
                        return@awaitEachGesture
                    }

                    // Finger moved beyond touchSlop before long-press -> 4-way swipe gesture
                    fun updateSwipeFeedback(currentDrag: Offset) {
                        val clampedX = currentDrag.x.coerceIn(-maxVisualPullPx, maxVisualPullPx)
                        val clampedY = currentDrag.y.coerceIn(-maxVisualPullPx, maxVisualPullPx)
                        scope.launch {
                            visualOffset.snapTo(Offset(clampedX, clampedY))
                        }

                        val dist = hypot(currentDrag.x, currentDrag.y)
                        val nextDirection = if (dist >= swipeThresholdPx) {
                            if (abs(currentDrag.y) >= abs(currentDrag.x)) {
                                if (currentDrag.y < 0f) ActionButtonDirection.UP else ActionButtonDirection.DOWN
                            } else {
                                if (currentDrag.x < 0f) ActionButtonDirection.LEFT else ActionButtonDirection.RIGHT
                            }
                        } else {
                            ActionButtonDirection.NONE
                        }

                        if (nextDirection != armedDirection) {
                            armedDirection = nextDirection
                            if (nextDirection != ActionButtonDirection.NONE) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }

                    updateSwipeFeedback(totalDrag)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            totalDrag += delta
                            change.consume()
                        }
                        updateSwipeFeedback(totalDrag)
                    }

                    val firedDirection = armedDirection
                    armedDirection = ActionButtonDirection.NONE
                    scope.launch {
                        visualOffset.animateTo(Offset.Zero, spring())
                    }

                    when (firedDirection) {
                        ActionButtonDirection.UP -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestSwipeUp()
                        }
                        ActionButtonDirection.LEFT -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestSwipeLeft()
                        }
                        ActionButtonDirection.DOWN -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestSwipeDown()
                        }
                        ActionButtonDirection.RIGHT -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestSwipeRight()
                        }
                        ActionButtonDirection.NONE -> {
                            if (hypot(totalDrag.x, totalDrag.y) < swipeThresholdPx) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestTap()
                            }
                        }
                    }
                }
            }
            .testTag("dual_action_button"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(58.dp),
            shape = CircleShape,
            color = if (isHighlighted) Color(0xE013212E) else VeilDarkGlass,
            border = BorderStroke(
                width = if (isHighlighted) 1.75.dp else 1.dp,
                color = if (isHighlighted) VeilIceCyan else VeilHairlineStrong,
            ),
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isRepositioning) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = stringResource(R.string.cd_move_action_button),
                        tint = VeilIceCyan,
                        modifier = Modifier.size(26.dp),
                    )
                } else if (isSwipeArmed) {
                    if (armedApp != null) {
                        MonochromeAppIcon(
                            app = armedApp,
                            size = 32.dp,
                            tint = VeilIceCyan,
                            showGlassBackdrop = false,
                        )
                    } else {
                        Icon(
                            imageVector = fallbackDirectionIcon,
                            contentDescription = buttonDescription,
                            tint = VeilIceCyan,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                } else {
                    val customVector = dualButtonVectorForKey(iconKey)
                    if (customVector != null) {
                        Icon(
                            imageVector = customVector,
                            contentDescription = buttonDescription,
                            tint = VeilSilver,
                            modifier = Modifier.size(24.dp),
                        )
                    } else if (primaryApp != null) {
                        MonochromeAppIcon(
                            app = primaryApp,
                            size = 32.dp,
                            tint = VeilSilver,
                            showGlassBackdrop = false,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.TouchApp,
                            contentDescription = buttonDescription,
                            tint = VeilSilver,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // 4-way micro-indicators around the rim
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 4.dp)
                        .size(width = 10.dp, height = 2.dp)
                        .clip(CircleShape)
                        .background(
                            if (armedDirection == ActionButtonDirection.UP) VeilIceCyan
                            else VeilSilver.copy(alpha = 0.40f),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4).dp)
                        .size(width = 10.dp, height = 2.dp)
                        .clip(CircleShape)
                        .background(
                            if (armedDirection == ActionButtonDirection.DOWN) VeilIceCyan
                            else VeilSilver.copy(alpha = 0.40f),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 4.dp)
                        .size(width = 2.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(
                            if (armedDirection == ActionButtonDirection.LEFT) VeilIceCyan
                            else VeilSilver.copy(alpha = 0.40f),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = (-4).dp)
                        .size(width = 2.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(
                            if (armedDirection == ActionButtonDirection.RIGHT) VeilIceCyan
                            else VeilSilver.copy(alpha = 0.40f),
                        ),
                )
            }
        }
    }
}
