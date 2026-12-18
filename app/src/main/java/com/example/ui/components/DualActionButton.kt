package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.DualButtonIconKey
import com.example.model.FolderPopupDefaults
import com.example.model.UnifiedVeilColorScale
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.VeilDarkGlass
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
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

private sealed interface ActionButtonCenterState {
    data object Repositioning : ActionButtonCenterState
    data class SwipeArmed(
        val direction: ActionButtonDirection,
        val appKey: String?,
    ) : ActionButtonCenterState
    data class Idle(
        val iconKey: String,
        val primaryAppKey: String?,
    ) : ActionButtonCenterState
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

fun resolveDualActionButtonIconColor(
    dynamicWallpaperColor: Boolean,
    customColorArgb: Long?,
    iconColorArgb: Long?,
    wallpaperTint: Color,
    adaptiveContrast: AdaptiveContrastState,
    backgroundLuminance: Float = 0.14f,
): Color {
    val customTint = UnifiedVeilColorScale.colorFromArgb(customColorArgb)
    val customIconTint = UnifiedVeilColorScale.colorFromArgb(iconColorArgb)
    if (adaptiveContrast.isOverrideActive && customIconTint == null && customTint == null) {
        return Color.White
    }
    val rawIdleIconTint = customIconTint ?: when {
        dynamicWallpaperColor -> lerp(VeilSilver, wallpaperTint, 0.24f)
        customTint != null -> lerp(VeilSilver, customTint, 0.32f)
        else -> if (backgroundLuminance >= 0.48f && !adaptiveContrast.isOverrideActive) {
            Color(0xFF141820)
        } else {
            VeilSilver
        }
    }
    return resolveAdaptiveColor(
        baseColor = rawIdleIconTint,
        backgroundLuminance = backgroundLuminance,
        adaptive = adaptiveContrast,
        allowLightSurfaceDeepening = backgroundLuminance >= 0.48f,
        rescueDarkOnDarkSurface = true,
    )
}

@Composable
fun DualActionButton(
    primaryApp: AppItem?,
    swipeUpApp: AppItem?,
    swipeLeftApp: AppItem?,
    swipeDownApp: AppItem?,
    swipeRightApp: AppItem?,
    iconKey: String,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    useMonochromeIcons: Boolean = true,
    surfaceOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    isMoveMode: Boolean = false,
    isDropTargetHovering: Boolean = false,
    rimNotificationDots: List<RadialRimNotificationDot> = emptyList(),
    onTapLaunch: () -> Unit,
    onSwipeUpLaunch: () -> Unit,
    onSwipeLeftLaunch: () -> Unit,
    onSwipeDownLaunch: () -> Unit,
    onSwipeRightLaunch: () -> Unit,
    onRadialStart: (originInRootPx: Offset) -> Unit = {},
    onRadialMove: (pointerInRootPx: Offset) -> Unit = {},
    onRadialEnd: (committed: Boolean) -> Unit = {},
    onRepositionDeltaPx: (Float) -> Unit = {},
    onRepositionDeltaOffsetPx: (Offset) -> Unit = { delta -> onRepositionDeltaPx(delta.x) },
    onRepositionDragEnd: () -> Unit = {},
    onConfirmMoveMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val resolvedOpacity = resolveUnifiedSurfaceOpacity(surfaceOpacity, adaptiveContrast)
    val surfacePalette = remember(resolvedOpacity) {
        resolveUnifiedObsidianSurfacePalette(opacity = resolvedOpacity)
    }
    val idleFillTarget = surfacePalette.cardColor
    val buttonBgLuminance = if (resolvedOpacity <= 0.05f) {
        if (isLightWallpaper) 0.74f else 0.14f
    } else {
        surfacePalette.effectiveLuminance
    }
    val themeTint = masterAccent ?: accentColor
    val activeDirectionColor = resolveAdaptiveColor(
        baseColor = themeTint,
        backgroundLuminance = buttonBgLuminance,
        adaptive = adaptiveContrast,
        allowLightSurfaceDeepening = buttonBgLuminance >= 0.48f,
    )
    val highlightedFillTarget = lerp(
        surfacePalette.cardColor,
        activeDirectionColor.copy(alpha = resolvedOpacity.coerceAtLeast(0.45f)),
        0.32f,
    )
    val idleBorderTarget = if (resolvedOpacity > 0.02f) {
        surfacePalette.borderColor
    } else {
        Color.Transparent
    }
    val idleIconTintTarget = remember(
        themeTint,
        wallpaperTint,
        adaptiveContrast,
        buttonBgLuminance,
    ) {
        val baseInk = if (adaptiveContrast.isOverrideActive) {
            Color.White
        } else {
            val neutralInk = if (buttonBgLuminance >= 0.48f) Color(0xFF141820) else VeilSilver
            lerp(neutralInk, themeTint, 0.28f)
        }
        resolveAdaptiveColor(
            baseColor = baseInk,
            backgroundLuminance = buttonBgLuminance,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = buttonBgLuminance >= 0.48f,
            rescueDarkOnDarkSurface = true,
        )
    }
    val idleIconTint by animateColorAsState(
        targetValue = idleIconTintTarget,
        animationSpec = tween(160),
        label = "dual_action_icon_tint",
    )
    val idleRimColor = idleIconTintTarget.copy(alpha = 0.45f)
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val maxVisualPullPx = with(density) { 20.dp.toPx() }

    val visualOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var armedDirection by remember { mutableStateOf(ActionButtonDirection.NONE) }
    var isSwiping by remember { mutableStateOf(false) }
    var isRadialActive by remember { mutableStateOf(false) }
    var buttonCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val latestTap by rememberUpdatedState(onTapLaunch)
    val latestSwipeUp by rememberUpdatedState(onSwipeUpLaunch)
    val latestSwipeLeft by rememberUpdatedState(onSwipeLeftLaunch)
    val latestSwipeDown by rememberUpdatedState(onSwipeDownLaunch)
    val latestSwipeRight by rememberUpdatedState(onSwipeRightLaunch)
    val latestRadialStart by rememberUpdatedState(onRadialStart)
    val latestRadialMove by rememberUpdatedState(onRadialMove)
    val latestRadialEnd by rememberUpdatedState(onRadialEnd)
    val latestRepositionDeltaPx by rememberUpdatedState(onRepositionDeltaPx)
    val latestRepositionDeltaOffsetPx by rememberUpdatedState(onRepositionDeltaOffsetPx)
    val latestRepositionDragEnd by rememberUpdatedState(onRepositionDragEnd)
    val latestConfirmMoveMode by rememberUpdatedState(onConfirmMoveMode)

    val buttonDescription = stringResource(R.string.cd_dual_action_button)
    val isSwipeArmed = armedDirection != ActionButtonDirection.NONE
    val isHighlighted = isSwipeArmed || isMoveMode || isRadialActive || isDropTargetHovering

    val targetScale = when {
        isDropTargetHovering -> 1.15f
        isMoveMode -> 1.06f
        isRadialActive -> 0.96f
        isSwiping || isSwipeArmed -> 0.93f
        else -> 1.0f
    }
    val buttonScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dual_action_button_scale",
    )

    val armedApp: AppItem? = when (armedDirection) {
        ActionButtonDirection.UP -> swipeUpApp
        ActionButtonDirection.LEFT -> swipeLeftApp
        ActionButtonDirection.DOWN -> swipeDownApp
        ActionButtonDirection.RIGHT -> swipeRightApp
        ActionButtonDirection.NONE -> primaryApp
    }

    val centerState: ActionButtonCenterState = when {
        isMoveMode -> ActionButtonCenterState.Repositioning
        isSwipeArmed -> ActionButtonCenterState.SwipeArmed(
            direction = armedDirection,
            appKey = armedApp?.componentKey,
        )
        else -> ActionButtonCenterState.Idle(
            iconKey = iconKey,
            primaryAppKey = primaryApp?.componentKey,
        )
    }

    val rimUpLength by animateDpAsState(
        targetValue = if (armedDirection == ActionButtonDirection.UP) 14.dp else 10.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "rim_up_length",
    )
    val rimDownLength by animateDpAsState(
        targetValue = if (armedDirection == ActionButtonDirection.DOWN) 14.dp else 10.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "rim_down_length",
    )
    val rimLeftLength by animateDpAsState(
        targetValue = if (armedDirection == ActionButtonDirection.LEFT) 14.dp else 10.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "rim_left_length",
    )
    val rimRightLength by animateDpAsState(
        targetValue = if (armedDirection == ActionButtonDirection.RIGHT) 14.dp else 10.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "rim_right_length",
    )

    val rimUpColor by animateColorAsState(
        targetValue = if (armedDirection == ActionButtonDirection.UP) activeDirectionColor else idleRimColor,
        animationSpec = tween(120),
        label = "rim_up_color",
    )
    val rimDownColor by animateColorAsState(
        targetValue = if (armedDirection == ActionButtonDirection.DOWN) activeDirectionColor else idleRimColor,
        animationSpec = tween(120),
        label = "rim_down_color",
    )
    val rimLeftColor by animateColorAsState(
        targetValue = if (armedDirection == ActionButtonDirection.LEFT) activeDirectionColor else idleRimColor,
        animationSpec = tween(120),
        label = "rim_left_color",
    )
    val rimRightColor by animateColorAsState(
        targetValue = if (armedDirection == ActionButtonDirection.RIGHT) activeDirectionColor else idleRimColor,
        animationSpec = tween(120),
        label = "rim_right_color",
    )
    val buttonSurfaceColor by animateColorAsState(
        targetValue = if (isHighlighted) highlightedFillTarget else idleFillTarget,
        animationSpec = tween(160),
        label = "dual_action_surface_color",
    )
    val buttonBorderColor by animateColorAsState(
        targetValue = if (isHighlighted) activeDirectionColor else idleBorderTarget,
        animationSpec = tween(160),
        label = "dual_action_border_color",
    )

    Box(
        modifier = modifier
            .size(60.dp)
            .onGloballyPositioned { coords -> buttonCoords = coords }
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
            .pointerInput(isMoveMode) {
                if (isMoveMode) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchSlop = viewConfiguration.touchSlop
                        var totalDrag = Offset.Zero
                        var moved = false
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
                                if (!moved && hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                    moved = true
                                }
                                if (moved) {
                                    latestRepositionDeltaOffsetPx(delta)
                                    change.consume()
                                }
                            }
                        }
                        if (moved) {
                            latestRepositionDragEnd()
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestConfirmMoveMode()
                        }
                    }
                    return@pointerInput
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDrag = Offset.Zero
                    var movedPastSlop = false
                    var releasedEarly = false
                    val touchSlop = viewConfiguration.touchSlop
                    val radialHoldTimeoutMs = 260L

                    val earlyOutcome = withTimeoutOrNull(radialHoldTimeoutMs) {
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
                        // Press & Hold (>250ms) -> open interactive radial folder fan & spotlight
                        isRadialActive = true
                        armedDirection = ActionButtonDirection.NONE
                        scope.launch { visualOffset.snapTo(Offset.Zero) }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val originRoot = buttonCoords?.let { coords ->
                            if (coords.isAttached) coords.boundsInRoot().center else null
                        } ?: Offset.Zero
                        latestRadialStart(originRoot)

                        var committed = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    committed = true
                                    break
                                }
                                val rootPos = buttonCoords?.let { coords ->
                                    if (coords.isAttached) coords.localToRoot(change.position) else null
                                } ?: change.position
                                latestRadialMove(rootPos)
                                change.consume()
                            }
                        } finally {
                            isRadialActive = false
                            latestRadialEnd(committed)
                        }
                        return@awaitEachGesture
                    }

                    // Finger moved beyond touchSlop before long-press -> 4-way swipe gesture
                    isSwiping = true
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

                    try {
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
                    } finally {
                        isSwiping = false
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
            modifier = Modifier
                .size(58.dp)
                .graphicsLayer {
                    scaleX = buttonScale
                    scaleY = buttonScale
                }
                .drawBehind {
                    if (isHighlighted) {
                        val glowRadius = size.maxDimension * if (isDropTargetHovering) 1.08f else 0.85f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeDirectionColor.copy(alpha = if (isDropTargetHovering) 0.42f else 0.28f),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = glowRadius,
                            ),
                            radius = glowRadius,
                            center = center,
                        )
                    }
                    if (isDropTargetHovering) {
                        drawCircle(
                            color = activeDirectionColor.copy(alpha = 0.85f),
                            radius = size.maxDimension * 0.64f,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                },
            shape = CircleShape,
            color = buttonSurfaceColor,
            border = if (resolvedOpacity > 0.02f || isHighlighted) {
                BorderStroke(
                    width = if (isDropTargetHovering) 2.25.dp else if (isHighlighted) 1.75.dp else 1.dp,
                    color = buttonBorderColor,
                )
            } else {
                null
            },
            shadowElevation = if (resolvedOpacity >= 0.35f) 6.dp else 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = centerState,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(120)) + scaleIn(
                            initialScale = 0.85f,
                            animationSpec = tween(120),
                        )) togetherWith (fadeOut(animationSpec = tween(120)) + scaleOut(
                            targetScale = 0.85f,
                            animationSpec = tween(120),
                        ))
                    },
                    label = "dual_action_icon_transition",
                ) { state ->
                    when (state) {
                        ActionButtonCenterState.Repositioning -> {
                            Icon(
                                imageVector = Icons.Outlined.OpenWith,
                                contentDescription = stringResource(R.string.cd_move_action_button),
                                tint = activeDirectionColor,
                                modifier = Modifier.size(26.dp),
                            )
                        }

                        is ActionButtonCenterState.SwipeArmed -> {
                            val slotApp = when (state.direction) {
                                ActionButtonDirection.UP -> swipeUpApp
                                ActionButtonDirection.LEFT -> swipeLeftApp
                                ActionButtonDirection.DOWN -> swipeDownApp
                                ActionButtonDirection.RIGHT -> swipeRightApp
                                ActionButtonDirection.NONE -> primaryApp
                            }
                            if (slotApp != null) {
                                MonochromeAppIcon(
                                    app = slotApp,
                                    size = 32.dp,
                                    tint = if (adaptiveContrast.isOverrideActive) {
                                        Color.White
                                    } else {
                                        activeDirectionColor
                                    },
                                    showGlassBackdrop = false,
                                    packBitmap = appPackIcons[slotApp.componentKey],
                                    monochrome = useMonochromeIcons,
                                    tintBitmap = useMonochromeIcons || masterAccent != null,
                                )
                            } else {
                                val directionIcon = when (state.direction) {
                                    ActionButtonDirection.UP -> Icons.Rounded.KeyboardArrowUp
                                    ActionButtonDirection.LEFT -> Icons.Rounded.KeyboardArrowLeft
                                    ActionButtonDirection.DOWN -> Icons.Rounded.KeyboardArrowDown
                                    ActionButtonDirection.RIGHT -> Icons.Rounded.KeyboardArrowRight
                                    ActionButtonDirection.NONE -> Icons.Outlined.TouchApp
                                }
                                Icon(
                                    imageVector = directionIcon,
                                    contentDescription = buttonDescription,
                                    tint = activeDirectionColor,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        is ActionButtonCenterState.Idle -> {
                            val customVector = dualButtonVectorForKey(state.iconKey)
                            if (customVector != null) {
                                Icon(
                                    imageVector = customVector,
                                    contentDescription = buttonDescription,
                                    tint = idleIconTint,
                                    modifier = Modifier.size(24.dp),
                                )
                            } else if (primaryApp != null) {
                                MonochromeAppIcon(
                                    app = primaryApp,
                                    size = 32.dp,
                                    tint = idleIconTint,
                                    showGlassBackdrop = false,
                                    packBitmap = appPackIcons[primaryApp.componentKey],
                                    monochrome = useMonochromeIcons,
                                    tintBitmap = useMonochromeIcons || masterAccent != null,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.TouchApp,
                                    contentDescription = buttonDescription,
                                    tint = idleIconTint,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }

                // 4-way micro-indicators around the rim
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 4.dp)
                        .size(width = rimUpLength, height = 2.dp)
                        .clip(CircleShape)
                        .background(rimUpColor),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4).dp)
                        .size(width = rimDownLength, height = 2.dp)
                        .clip(CircleShape)
                        .background(rimDownColor),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 4.dp)
                        .size(width = 2.dp, height = rimLeftLength)
                        .clip(CircleShape)
                        .background(rimLeftColor),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = (-4).dp)
                        .size(width = 2.dp, height = rimRightLength)
                        .clip(CircleShape)
                        .background(rimRightColor),
                )
            }
        }

        // Rim-aligned orange notification dots mirrored from expanded fan arc folder angles
        if (rimNotificationDots.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    }
                    .testTag("dual_action_button_rim_dots"),
            ) {
                val dotRadiusPx = 3.6.dp.toPx()
                val haloRadiusPx = 6.2.dp.toPx()
                val borderWidthPx = 1.15.dp.toPx()
                rimNotificationDots.forEach { dot ->
                    val dotCenter = Offset(
                        x = center.x + dot.rimOffsetPx.x,
                        y = center.y + dot.rimOffsetPx.y,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                UnreadFolderOrange.copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                            center = dotCenter,
                            radius = haloRadiusPx,
                        ),
                        radius = haloRadiusPx,
                        center = dotCenter,
                    )
                    drawCircle(
                        color = UnreadFolderOrange,
                        radius = dotRadiusPx,
                        center = dotCenter,
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.72f),
                        radius = dotRadiusPx,
                        center = dotCenter,
                        style = Stroke(width = borderWidthPx),
                    )
                }
            }
        }
    }
}
