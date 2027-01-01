package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.AppItem
import com.example.model.EdgePanelDefaults
import com.example.model.FolderPopupDefaults
import com.example.model.UnifiedVeilColorScale
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EdgePanelTriggerHandle(
    visible: Boolean,
    handleWidthDp: Float,
    handleHeightFraction: Float,
    handleOffsetYFraction: Float,
    autoHideIdle: Boolean,
    activitySignal: Int,
    onOpenEdgePanel: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) {
        LaunchedEffect(visible) {
            onBoundsChanged(Rect.Zero)
        }
        return
    }

    val density = LocalDensity.current
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val accentColor = Color(veilTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val handleVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.SUBTLE,
            componentKey = VeilComponentKeys.EDGE_DRAWER,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val swipeLeftThresholdPx = with(density) { 16.dp.toPx() }
    val clampedWidthDp = handleWidthDp.coerceIn(
        EdgePanelDefaults.MIN_HANDLE_WIDTH_DP,
        EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
    )
    val clampedHeightFraction = handleHeightFraction.coerceIn(
        EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION,
        EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION,
    )
    val clampedOffsetYFraction = handleOffsetYFraction.coerceIn(
        EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION,
        EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION,
    )
    val baseHandleOpacity = handleVisuals.spec.opacity.coerceAtLeast(0.05f)

    var localTouchTick by remember { mutableIntStateOf(0) }
    var isIdleFaded by remember { mutableStateOf(false) }

    LaunchedEffect(visible, autoHideIdle, activitySignal, localTouchTick) {
        isIdleFaded = false
        if (visible && autoHideIdle) {
            delay(3_000L)
            isIdleFaded = true
        }
    }

    val idleFadeAlpha by animateFloatAsState(
        targetValue = if (autoHideIdle && isIdleFaded) {
            (0.05f / baseHandleOpacity).coerceIn(0.06f, 1f)
        } else {
            1f
        },
        animationSpec = veilTheme.motion.settle.toAnimationSpec(),
        label = "edge_panel_handle_alpha",
    )

    val latestOnOpen by rememberUpdatedState(onOpenEdgePanel)
    val handleCd = stringResource(R.string.edge_panel_handle_cd)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val handleHeightDp = maxHeight * clampedHeightFraction
        val handleHeightPx = containerHeightPx * clampedHeightFraction
        val topOffsetPx = ((containerHeightPx * clampedOffsetYFraction) - (handleHeightPx / 2f))
            .coerceIn(0f, (containerHeightPx - handleHeightPx).coerceAtLeast(0f))
        EdgePanelTriggerPillBox(
            handleWidthDp = clampedWidthDp,
            animatedAlpha = idleFadeAlpha,
            accentColor = accentColor,
            handleContentDescription = handleCd,
            swipeLeftThresholdPx = swipeLeftThresholdPx,
            onTouchDown = { localTouchTick++ },
            onOpenEdgePanel = latestOnOpen,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(x = 0, y = topOffsetPx.roundToInt()) }
                .width(clampedWidthDp.dp)
                .height(handleHeightDp)
                .systemGestureExclusion()
                .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) },
        )
    }
}

@Composable
fun EdgePanelTriggerPillBox(
    handleWidthDp: Float,
    animatedAlpha: Float,
    accentColor: Color,
    handleContentDescription: String,
    swipeLeftThresholdPx: Float,
    onTouchDown: () -> Unit,
    onOpenEdgePanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val latestOnOpen by rememberUpdatedState(onOpenEdgePanel)
    val latestOnTouchDown by rememberUpdatedState(onTouchDown)
    val latestHapticsEnabled by rememberUpdatedState(veilTheme.motion.hapticsEnabled)
    val handleCornerDp = veilTheme.shape.smallCornerDp.coerceIn(4f, 22f).dp
    val pillShape = RoundedCornerShape(topStart = handleCornerDp, bottomStart = handleCornerDp)

    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = modifier
            .semantics { contentDescription = handleContentDescription }
            .pointerInput(swipeLeftThresholdPx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    latestOnTouchDown()
                    var totalDx = 0f
                    var totalDy = 0f
                    var lastPos = down.position
                    var triggered = false

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        val delta = change.position - lastPos
                        lastPos = change.position
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!triggered &&
                            totalDx < -swipeLeftThresholdPx &&
                            abs(totalDx) > abs(totalDy) * 1.2f
                        ) {
                            triggered = true
                            change.consume()
                            if (latestHapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnOpen()
                            break
                        } else if (totalDx < -touchSlop && abs(totalDx) > abs(totalDy) * 1.2f) {
                            change.consume()
                        } else if (totalDx > touchSlop && abs(totalDx) > abs(totalDy)) {
                            // Yield rightward drags cleanly so system/pager gestures aren't trapped.
                            break
                        }
                    }
                }
            }
            .testTag("edge_panel_trigger_handle"),
    ) {
        Box(
            modifier = Modifier
                .width(handleWidthDp.dp)
                .fillMaxHeight()
                .graphicsLayer { alpha = animatedAlpha }
                .veilSurface(
                    tier = VeilSurfaceTier.SUBTLE,
                    componentKey = VeilComponentKeys.EDGE_DRAWER,
                    shape = pillShape,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                ),
        )
    }
}

@Composable
fun EdgePanelOverlay(
    isOpen: Boolean,
    apps: List<AppItem>,
    useMonochromeIcons: Boolean,
    appIconColorArgb: Long? = null,
    appPackIcons: Map<String, ImageBitmap>,
    showNotificationDots: Boolean,
    unreadBadgeKeys: Set<String>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onRequestAddApps: () -> Unit,
    onRemoveApp: (String) -> Unit,
    onReorderApps: (List<String>) -> Unit,
    onClearAllApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (!isOpen) {
            showClearConfirm = false
        }
    }

    val dismissController = LocalVeilMenuDismissController.current
    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = isOpen
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            isDismissing = false
        }
    }
    LaunchedEffect(visibilityState.currentState, visibilityState.targetState, visibilityState.isIdle) {
        if (!visibilityState.currentState && !visibilityState.targetState && visibilityState.isIdle) {
            isDismissing = false
            showClearConfirm = false
        }
    }

    val requestDismiss: () -> Unit = {
        if (isOpen && !isDismissing) {
            isDismissing = true
            showClearConfirm = false
            dismissController.markDismissInFlight()
            onDismiss()
        }
    }

    VeilDismissAllEffect(enabled = isOpen && !isDismissing, onDismiss = requestDismiss)

    BackHandler(enabled = isOpen && !isDismissing) {
        if (showClearConfirm) {
            showClearConfirm = false
        } else {
            requestDismiss()
        }
    }

    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val overlayVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.EDGE_DRAWER,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val overlayScrimColor = remember(veilTheme, overlayVisuals, adaptiveContrast) {
        val scrimBase = Color(veilTheme.surfaceBaseArgb.toInt()).copy(alpha = 1f)
        val scrimAlpha = if (adaptiveContrast.isOverrideActive) {
            0.40f
        } else {
            (overlayVisuals.spec.shadowAlpha * 0.92f).coerceIn(0.14f, 0.36f)
        }
        if (adaptiveContrast.isOverrideActive || scrimBase.luminance() < 0.45f) {
            Color.Black.copy(alpha = scrimAlpha)
        } else {
            scrimBase.copy(alpha = (scrimAlpha * 0.65f).coerceIn(0.10f, 0.24f))
        }
    }

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .veilBottomHomeSwipeToDismiss(
                    enabled = isOpen && !isDismissing,
                    onSwipeUpDismiss = {
                        if (isOpen && !isDismissing) {
                            isDismissing = true
                            showClearConfirm = false
                            dismissController.dismissAll()
                        }
                    },
                ),
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayScrimColor)
                    .clickable(
                        enabled = isOpen && !isDismissing,
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = requestDismiss,
                    )
                    .testTag("edge_panel_scrim"),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 10.dp, top = 12.dp, bottom = 18.dp)
                    .animateEnterExit(
                        enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing),
                        ),
                    ),
            ) {
                EdgePanelCard(
                    isActive = isOpen,
                    apps = apps,
                    useMonochromeIcons = useMonochromeIcons,
                    appIconColorArgb = appIconColorArgb,
                    appPackIcons = appPackIcons,
                    showNotificationDots = showNotificationDots,
                    unreadBadgeKeys = unreadBadgeKeys,
                    useInlineClearConfirm = false,
                    onRequestClearConfirm = { showClearConfirm = true },
                    onDismiss = requestDismiss,
                    onLaunchApp = onLaunchApp,
                    onRequestAddApps = onRequestAddApps,
                    onRemoveApp = onRemoveApp,
                    onReorderApps = onReorderApps,
                    onClearAllApps = onClearAllApps,
                )
            }
        }
    }

    if (showClearConfirm) {
        VeilDialog(
            onDismissRequest = { showClearConfirm = false },
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            modifier = Modifier.testTag("edge_panel_clear_confirm_dialog"),
        ) {
            val dialogContentColor = LocalContentColor.current
            val dialogMutedColor = dialogContentColor.copy(alpha = 0.74f)
            val destructiveColor = MaterialTheme.colorScheme.error
            Text(
                text = stringResource(R.string.edge_panel_clear_confirm_title),
                style = MaterialTheme.typography.titleLarge,
                color = dialogContentColor,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.edge_panel_clear_confirm_message),
                style = MaterialTheme.typography.bodyMedium,
                color = dialogMutedColor,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                VeilPillButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllApps()
                    },
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    modifier = Modifier.testTag("edge_panel_clear_confirm_yes"),
                ) {
                    Text(
                        text = stringResource(R.string.edge_panel_clear_all),
                        color = destructiveColor,
                    )
                }
            }
        }
    }
}

@Composable
fun EdgePanelCard(
    isActive: Boolean,
    apps: List<AppItem>,
    useMonochromeIcons: Boolean,
    appIconColorArgb: Long? = null,
    appPackIcons: Map<String, ImageBitmap>,
    showNotificationDots: Boolean,
    unreadBadgeKeys: Set<String>,
    useInlineClearConfirm: Boolean,
    onDismiss: () -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onRequestAddApps: () -> Unit,
    onRemoveApp: (String) -> Unit,
    onReorderApps: (List<String>) -> Unit,
    onClearAllApps: () -> Unit,
    onRequestClearConfirm: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val edgeVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.EDGE_DRAWER,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val surfaceLuma = remember(edgeVisuals, adaptiveContrast) {
        val bgLuma = adaptiveContrast.wallpaperLuminance.coerceIn(0f, 1f)
        val baseLuma = bgLuma + (edgeVisuals.baseColor.luminance() - bgLuma) * edgeVisuals.baseColor.alpha
        if (edgeVisuals.scrimColor.alpha > 0.001f) {
            baseLuma + (edgeVisuals.scrimColor.luminance() - baseLuma) * edgeVisuals.scrimColor.alpha
        } else {
            baseLuma
        }.coerceIn(0f, 1f)
    }
    val isLightSurface = !adaptiveContrast.isOverrideActive &&
        edgeVisuals.effectiveContentColor.luminance() < 0.45f
    val rawThemeAccent = Color(veilTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val accentColor = remember(rawThemeAccent, surfaceLuma, isLightSurface, adaptiveContrast) {
        resolveAdaptiveColor(
            baseColor = rawThemeAccent,
            backgroundLuminance = surfaceLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = isLightSurface,
        )
    }
    val notificationBeadColor = Color(veilTheme.notificationBeadArgb.toInt()).copy(alpha = 1f)
    val themeSurfaceBase = Color(veilTheme.surfaceBaseArgb.toInt()).copy(alpha = 1f)
    val badgeRingColor = if (adaptiveContrast.isOverrideActive) {
        Color(0xFF080B12)
    } else {
        themeSurfaceBase.copy(alpha = 0.92f)
    }
    val draggedTileBgColor = if (adaptiveContrast.isOverrideActive) {
        Color(0xFF080B12).copy(alpha = 0.90f)
    } else {
        themeSurfaceBase.copy(alpha = 0.90f)
    }
    val themeOnSurface = edgeVisuals.effectiveContentColor
    val themeOnSurfaceMuted = Color(veilTheme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)
    val primaryInk = remember(themeOnSurface, surfaceLuma, isLightSurface, adaptiveContrast) {
        if (adaptiveContrast.isOverrideActive) {
            themeOnSurface
        } else {
            resolveAdaptiveColor(
                baseColor = themeOnSurface,
                backgroundLuminance = surfaceLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = isLightSurface,
            )
        }
    }
    val mutedInk = remember(themeOnSurface, themeOnSurfaceMuted, surfaceLuma, isLightSurface, adaptiveContrast) {
        if (adaptiveContrast.isOverrideActive) {
            themeOnSurface.copy(alpha = 0.82f)
        } else {
            resolveAdaptiveColor(
                baseColor = themeOnSurfaceMuted,
                backgroundLuminance = surfaceLuma,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = isLightSurface,
            )
        }
    }
    val edgeDividerBorderColor = edgeVisuals.borderHighlightColor.copy(
        alpha = maxOf(edgeVisuals.borderHighlightColor.alpha, 0.18f),
    )
    val editTileBorderColor = edgeVisuals.borderHighlightColor.copy(
        alpha = maxOf(edgeVisuals.borderHighlightColor.alpha, 0.35f),
    )
    val destructiveColor = MaterialTheme.colorScheme.error
    val onDestructiveColor = MaterialTheme.colorScheme.onError
    val swipeRightDismissPx = with(density) { 28.dp.toPx() }

    var isEditMode by remember { mutableStateOf(false) }
    var inlineClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (!isActive) {
            isEditMode = false
            inlineClearConfirm = false
        }
    }

    val displayApps = remember(apps) { apps.take(EdgePanelDefaults.MAX_APPS) }
    val draggableApps = remember { displayApps.toMutableStateList() }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var cellWidthPx by remember { mutableFloatStateOf(with(density) { 52.dp.toPx() }) }
    var cellHeightPx by remember { mutableFloatStateOf(with(density) { 52.dp.toPx() }) }

    LaunchedEffect(displayApps, draggedIndex) {
        if (draggedIndex == -1) {
            draggableApps.clear()
            draggableApps.addAll(displayApps)
        }
    }

    val isTwoColumns = draggableApps.size > 8 || (useInlineClearConfirm && inlineClearConfirm)
    val panelWidth by animateDpAsState(
        targetValue = if (useInlineClearConfirm && inlineClearConfirm) {
            164.dp
        } else if (draggableApps.size > 8) {
            128.dp
        } else {
            72.dp
        },
        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
        label = "edge_panel_width",
    )
    val panelShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
    val cellSpacingDp = 6.dp
    val cellSpacingPx = with(density) { cellSpacingDp.toPx() }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    Surface(
        shape = panelShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = modifier
            .width(panelWidth)
            .heightIn(min = 124.dp, max = 580.dp)
            .veilSurface(
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.EDGE_DRAWER,
                shape = panelShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .pointerInput(swipeRightDismissPx, draggedIndex) {
                if (draggedIndex != -1) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var totalDx = 0f
                    var totalDy = 0f
                    var lastPos = down.position
                    var dismissed = false

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        val delta = change.position - lastPos
                        lastPos = change.position
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!dismissed &&
                            draggedIndex == -1 &&
                            totalDx > swipeRightDismissPx &&
                            abs(totalDx) > abs(totalDy) * 1.15f
                        ) {
                            dismissed = true
                            change.consume()
                            latestOnDismiss()
                            break
                        }
                    }
                }
            }
            .testTag("edge_panel_overlay"),
    ) {
        if (useInlineClearConfirm && inlineClearConfirm) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.edge_panel_clear_confirm_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.edge_panel_clear_confirm_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedInk,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        inlineClearConfirm = false
                        isEditMode = false
                        onClearAllApps()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = destructiveColor,
                        contentColor = onDestructiveColor,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edge_panel_clear_confirm_yes"),
                ) {
                    Text(stringResource(R.string.edge_panel_clear_all))
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                if (draggableApps.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.edge_panel_empty_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedInk,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    val rows = draggableApps.chunked(if (isTwoColumns) 2 else 1)
                    val scrollState = rememberScrollState()
                    Column(
                        verticalArrangement = Arrangement.spacedBy(cellSpacingDp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState),
                    ) {
                        rows.forEachIndexed { rowIdx, rowApps ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(
                                    space = cellSpacingDp,
                                    alignment = Alignment.CenterHorizontally,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rowApps.forEachIndexed { colIdx, app ->
                                    val colCount = if (isTwoColumns) 2 else 1
                                    val globalIndex = rowIdx * colCount + colIdx
                                    val isDragged = draggedIndex == globalIndex
                                    val hasUnread = showNotificationDots && app.badgeKey() in unreadBadgeKeys

                                    EdgePanelAppTile(
                                        app = app,
                                        packBitmap = appPackIcons[app.componentKey],
                                        useMonochromeIcons = useMonochromeIcons,
                                        appIconColorArgb = appIconColorArgb,
                                        defaultInkTint = primaryInk,
                                        surfaceLuminance = surfaceLuma,
                                        isLightSurface = isLightSurface,
                                        hasUnread = hasUnread,
                                        isEditMode = isEditMode,
                                        isDragged = isDragged,
                                        dragOffsetX = if (isDragged) dragOffsetX else 0f,
                                        dragOffsetY = if (isDragged) dragOffsetY else 0f,
                                        accentColor = accentColor,
                                        notificationBeadColor = notificationBeadColor,
                                        badgeRingColor = badgeRingColor,
                                        draggedBgColor = draggedTileBgColor,
                                        editBorderColor = editTileBorderColor,
                                        destructiveColor = destructiveColor,
                                        onDestructiveColor = onDestructiveColor,
                                        tileCornerDp = veilTheme.shape.smallCornerDp.coerceIn(6f, 20f),
                                        onMeasured = { wPx, hPx ->
                                            if (wPx > 0f) cellWidthPx = wPx
                                            if (hPx > 0f) cellHeightPx = hPx
                                        },
                                        onClick = {
                                            if (isEditMode) {
                                                if (veilTheme.motion.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                onRemoveApp(app.componentKey)
                                            } else {
                                                onDismiss()
                                                onLaunchApp(app)
                                            }
                                        },
                                        onRemoveClick = {
                                            if (veilTheme.motion.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onRemoveApp(app.componentKey)
                                        },
                                        onStartDrag = {
                                            if (veilTheme.motion.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            val idx = draggableApps.indexOfFirst { it.componentKey == app.componentKey }
                                            draggedIndex = idx
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                        },
                                        onDragDelta = { dx, dy ->
                                            val from = draggedIndex
                                            if (from < 0 || from >= draggableApps.size) return@EdgePanelAppTile
                                            dragOffsetX += dx
                                            dragOffsetY += dy

                                            val stepX = (cellWidthPx + cellSpacingPx).coerceAtLeast(36f)
                                            val stepY = (cellHeightPx + cellSpacingPx).coerceAtLeast(36f)
                                            val col = from % colCount

                                            if (isTwoColumns && dragOffsetX > stepX * 0.55f && col == 0 && from + 1 < draggableApps.size) {
                                                val moved = draggableApps.removeAt(from)
                                                draggableApps.add(from + 1, moved)
                                                draggedIndex = from + 1
                                                dragOffsetX -= stepX
                                                if (veilTheme.motion.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (isTwoColumns && dragOffsetX < -stepX * 0.55f && col == 1) {
                                                val moved = draggableApps.removeAt(from)
                                                draggableApps.add(from - 1, moved)
                                                draggedIndex = from - 1
                                                dragOffsetX += stepX
                                                if (veilTheme.motion.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (dragOffsetY > stepY * 0.55f && from + colCount < draggableApps.size) {
                                                val target = from + colCount
                                                val moved = draggableApps.removeAt(from)
                                                draggableApps.add(target, moved)
                                                draggedIndex = target
                                                dragOffsetY -= stepY
                                                if (veilTheme.motion.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (dragOffsetY < -stepY * 0.55f && from - colCount >= 0) {
                                                val target = from - colCount
                                                val moved = draggableApps.removeAt(from)
                                                draggableApps.add(target, moved)
                                                draggedIndex = target
                                                dragOffsetY += stepY
                                                if (veilTheme.motion.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        },
                                        onFinishDrag = {
                                            if (draggedIndex != -1) {
                                                val committed = draggableApps.map { it.componentKey }
                                                draggedIndex = -1
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                                onReorderApps(committed)
                                            }
                                        },
                                    )
                                }
                                if (isTwoColumns && rowApps.size == 1) {
                                    Spacer(modifier = Modifier.size(50.dp))
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = isEditMode && draggableApps.isNotEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(veilTheme.shape.smallCornerDp.coerceIn(6f, 20f).dp),
                            color = destructiveColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, destructiveColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(veilTheme.shape.smallCornerDp.coerceIn(6f, 20f).dp))
                                .clickable {
                                    if (useInlineClearConfirm) {
                                        inlineClearConfirm = true
                                    } else {
                                        onRequestClearConfirm?.invoke()
                                    }
                                }
                                .testTag("edge_panel_clear_all"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.edge_panel_clear_all),
                                    tint = destructiveColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                if (isTwoColumns) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.edge_panel_clear_all),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = destructiveColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = edgeDividerBorderColor,
                    modifier = Modifier.padding(vertical = 8.dp),
                )

                val canAddMore = draggableApps.size < EdgePanelDefaults.MAX_APPS
                if (isTwoColumns) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        EdgePanelFooterButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.edge_panel_add_cd),
                            enabled = canAddMore,
                            highlighted = false,
                            accentColor = accentColor,
                            defaultIconTint = primaryInk,
                            borderColor = edgeDividerBorderColor,
                            onClick = onRequestAddApps,
                            testTag = "edge_panel_add_button",
                        )
                        EdgePanelFooterButton(
                            icon = if (isEditMode) Icons.Rounded.Check else Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.edge_panel_edit_cd),
                            enabled = true,
                            highlighted = isEditMode,
                            accentColor = accentColor,
                            defaultIconTint = primaryInk,
                            borderColor = edgeDividerBorderColor,
                            onClick = { isEditMode = !isEditMode },
                            testTag = "edge_panel_edit_toggle",
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        EdgePanelFooterButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.edge_panel_add_cd),
                            enabled = canAddMore,
                            highlighted = false,
                            accentColor = accentColor,
                            defaultIconTint = primaryInk,
                            borderColor = edgeDividerBorderColor,
                            onClick = onRequestAddApps,
                            testTag = "edge_panel_add_button",
                        )
                        EdgePanelFooterButton(
                            icon = if (isEditMode) Icons.Rounded.Check else Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.edge_panel_edit_cd),
                            enabled = true,
                            highlighted = isEditMode,
                            accentColor = accentColor,
                            defaultIconTint = primaryInk,
                            borderColor = edgeDividerBorderColor,
                            onClick = { isEditMode = !isEditMode },
                            testTag = "edge_panel_edit_toggle",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EdgePanelAppTile(
    app: AppItem,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    appIconColorArgb: Long?,
    defaultInkTint: Color,
    surfaceLuminance: Float,
    isLightSurface: Boolean,
    hasUnread: Boolean,
    isEditMode: Boolean,
    isDragged: Boolean,
    dragOffsetX: Float,
    dragOffsetY: Float,
    accentColor: Color,
    notificationBeadColor: Color,
    badgeRingColor: Color,
    draggedBgColor: Color,
    editBorderColor: Color,
    destructiveColor: Color,
    onDestructiveColor: Color,
    tileCornerDp: Float,
    onMeasured: (widthPx: Float, heightPx: Float) -> Unit,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onStartDrag: () -> Unit,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onFinishDrag: () -> Unit,
) {
    val tileShape = RoundedCornerShape(tileCornerDp.dp)
    val adaptiveContrast = LocalAdaptiveContrast.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(50.dp)
            .zIndex(if (isDragged) 10f else 0f)
            .graphicsLayer {
                translationX = if (isDragged) dragOffsetX else 0f
                translationY = if (isDragged) dragOffsetY else 0f
                scaleX = if (isDragged) 1.08f else 1f
                scaleY = if (isDragged) 1.08f else 1f
            }
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.height > 0) {
                    onMeasured(sz.width.toFloat(), sz.height.toFloat())
                }
            }
            .clip(tileShape)
            .then(
                if (isDragged) {
                    Modifier
                        .background(draggedBgColor)
                        .border(1.5.dp, accentColor, tileShape)
                } else if (isEditMode) {
                    Modifier
                        .background(defaultInkTint.copy(alpha = 0.08f))
                        .border(0.75.dp, editBorderColor, tileShape)
                } else {
                    Modifier.background(defaultInkTint.copy(alpha = 0.04f))
                },
            )
            .clickable(onClick = onClick)
            .pointerInput(app.componentKey) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onStartDrag() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    },
                    onDragEnd = { onFinishDrag() },
                    onDragCancel = { onFinishDrag() },
                )
            }
            .testTag("edge_panel_app_${app.packageName}"),
    ) {
        val customAppTint = UnifiedVeilColorScale.colorFromArgb(appIconColorArgb)
        val resolvedTileTint = remember(customAppTint, defaultInkTint, surfaceLuminance, isLightSurface, adaptiveContrast) {
            resolveAdaptiveColor(
                baseColor = customAppTint ?: defaultInkTint,
                backgroundLuminance = surfaceLuminance,
                adaptive = adaptiveContrast,
                allowLightSurfaceDeepening = isLightSurface,
            )
        }
        MonochromeAppIcon(
            app = app,
            size = 36.dp,
            tint = resolvedTileTint,
            showGlassBackdrop = false,
            packBitmap = packBitmap,
            monochrome = useMonochromeIcons,
            tintBitmap = customAppTint != null,
        )

        if (hasUnread && !isEditMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(notificationBeadColor)
                    .border(1.5.dp, badgeRingColor, CircleShape)
                    .testTag("edge_panel_unread_dot_${app.packageName}"),
            )
        }

        if (isEditMode) {
            val removeCd = stringResource(R.string.edge_panel_remove_app_cd, app.label)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(destructiveColor)
                    .border(1.dp, badgeRingColor, CircleShape)
                    .clickable(onClick = onRemoveClick)
                    .semantics { contentDescription = removeCd }
                    .testTag("edge_panel_remove_${app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = onDestructiveColor,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun EdgePanelFooterButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    highlighted: Boolean,
    accentColor: Color,
    defaultIconTint: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(
                when {
                    highlighted -> accentColor.copy(alpha = 0.22f)
                    enabled -> defaultIconTint.copy(alpha = 0.08f)
                    else -> defaultIconTint.copy(alpha = 0.03f)
                },
            )
            .border(
                width = 1.dp,
                color = if (highlighted) accentColor else borderColor,
                shape = CircleShape,
            )
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                highlighted -> accentColor
                enabled -> defaultIconTint
                else -> defaultIconTint.copy(alpha = 0.35f)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}
