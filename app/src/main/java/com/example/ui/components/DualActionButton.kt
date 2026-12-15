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
import com.example.model.UnifiedVeilColorScale
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilDarkGlass
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSurfacePalette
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
    dynamicWallpaperColor: Boolean = false,
    customColorArgb: Long? = null,
    iconColorArgb: Long? = null,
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
    val accentColor = LocalVeilAccent.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val surfacePalette = remember(surfaceStyle, isLightWallpaper, adaptiveContrast) {
        resolveSurfacePalette(
            surfaceStyle = surfaceStyle,
            isLightWallpaper = isLightWallpaper,
            adaptive = adaptiveContrast,
            opacityOverride = 0.80f,
        )
    }
    val customTint = remember(customColorArgb) {
        UnifiedVeilColorScale.colorFromArgb(customColorArgb)
    }
    val idleFillTarget = when {
        dynamicWallpaperColor -> lerp(surfacePalette.cardColor, wallpaperTint.copy(alpha = 0.80f), 0.36f)
        customTint != null -> lerp(VeilDarkGlass, customTint.copy(alpha = 0.82f), 0.34f)
        else -> surfacePalette.cardColor
    }
    val buttonBgLuminance = when {
        customTint != null -> customTint.luminance() * 0.45f + 0.08f
        else -> surfacePalette.effectiveLuminance
    }
    val activeDirectionColor = when {
        dynamicWallpaperColor -> resolveAdaptiveColor(wallpaperTint, buttonBgLuminance, adaptiveContrast)
        customTint != null -> resolveAdaptiveColor(customTint, buttonBgLuminance, adaptiveContrast)
        else -> resolveAdaptiveColor(accentColor, buttonBgLuminance, adaptiveContrast)
    }
    val highlightedFillTarget = when {
        dynamicWallpaperColor -> lerp(surfacePalette.containerBase.copy(alpha = 0.88f), wallpaperTint.copy(alpha = 0.88f), 0.42f)
        customTint != null -> lerp(Color(0xE013212E), customTint.copy(alpha = 0.90f), 0.48f)
        else -> lerp(surfacePalette.cardColor, activeDirectionColor.copy(alpha = 0.88f), 0.24f)
    }
    val idleBorderTarget = when {
        dynamicWallpaperColor -> resolveAdaptiveColor(wallpaperTint, buttonBgLuminance, adaptiveContrast).copy(alpha = 0.56f)
        customTint != null -> resolveAdaptiveColor(customTint, buttonBgLuminance, adaptiveContrast).copy(alpha = 0.58f)
        else -> surfacePalette.borderColor
    }
    val idleIconTintTarget = resolveDualActionButtonIconColor(
        dynamicWallpaperColor = dynamicWallpaperColor,
        customColorArgb = customColorArgb,
        iconColorArgb = iconColorArgb,
        wallpaperTint = wallpaperTint,
        adaptiveContrast = adaptiveContrast,
        backgroundLuminance = buttonBgLuminance,
    )
    val idleIconTint by animateColorAsState(
        targetValue = idleIconTintTarget,
        animationSpec = tween(160),
        label = "dual_action_icon_tint",
    )
    val idleRimColor = when {
        dynamicWallpaperColor -> resolveAdaptiveColor(wallpaperTint, buttonBgLuminance, adaptiveContrast).copy(alpha = 0.52f)
        customTint != null -> resolveAdaptiveColor(customTint, buttonBgLuminance, adaptiveContrast).copy(alpha = 0.55f)
        else -> idleIconTintTarget.copy(alpha = 0.42f)
    }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val maxVisualPullPx = with(density) { 20.dp.toPx() }

    val visualOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var armedDirection by remember { mutableStateOf(ActionButtonDirection.NONE) }
    var isSwiping by remember { mutableStateOf(false) }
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

    val targetScale = when {
        isRepositioning -> 1.04f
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
        isRepositioning -> ActionButtonCenterState.Repositioning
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
                        val glowRadius = size.maxDimension * 0.85f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeDirectionColor.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = glowRadius,
                            ),
                            radius = glowRadius,
                            center = center,
                        )
                    }
                },
            shape = CircleShape,
            color = buttonSurfaceColor,
            border = BorderStroke(
                width = if (isHighlighted) 1.75.dp else 1.dp,
                color = buttonBorderColor,
            ),
            shadowElevation = 6.dp,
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
                                imageVector = Icons.Outlined.SwapHoriz,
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
                                    tint = if (adaptiveContrast.isOverrideActive && iconColorArgb == null && customColorArgb == null) {
                                        Color.White
                                    } else {
                                        activeDirectionColor
                                    },
                                    showGlassBackdrop = false,
                                    packBitmap = appPackIcons[slotApp.componentKey],
                                    monochrome = useMonochromeIcons,
                                    tintBitmap = useMonochromeIcons || UnifiedVeilColorScale.colorFromArgb(iconColorArgb) != null,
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
                                    tintBitmap = useMonochromeIcons || UnifiedVeilColorScale.colorFromArgb(iconColorArgb) != null,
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
    }
}
