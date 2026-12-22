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
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.model.FolderPopupDefaults
import com.example.model.VeilOrbSpecialActions
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.resolveAdaptiveColor
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntSize
import com.example.ui.theme.LocalScreenBoundsSize
import com.example.ui.theme.LocalWallpaperLuminanceSampler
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
    data object Idle : ActionButtonCenterState
}

@Immutable
data class GlassDomeOpticalPalette(
    val rimHighlightColor: Color,
    val rimSecondaryHighlightColor: Color,
    val rimShadowColor: Color,
    val innerRefractionTint: Color,
    val causticGlowColor: Color,
    val specularHighlightColor: Color,
    val ambientShadowColor: Color,
    val isBrightBackdrop: Boolean,
)

fun resolveGlassDomeOpticalPalette(
    backgroundLuminance: Float,
    wallpaperTint: Color,
    adaptiveContrast: AdaptiveContrastState,
): GlassDomeOpticalPalette {
    val luma = backgroundLuminance.coerceIn(0f, 1f)
    val isBrightBackdrop = luma >= 0.50f && !adaptiveContrast.isOverrideActive
    return if (isBrightBackdrop) {
        // Daylight / bright wallpaper: crisp frost-light specular rim + refined dark-glass refraction bevel
        GlassDomeOpticalPalette(
            rimHighlightColor = Color.White.copy(alpha = 0.90f),
            rimSecondaryHighlightColor = lerp(Color.White, wallpaperTint, 0.20f).copy(alpha = 0.56f),
            rimShadowColor = Color(0xFF141C28).copy(alpha = 0.34f),
            innerRefractionTint = lerp(Color.White, wallpaperTint, 0.16f).copy(alpha = 0.24f),
            causticGlowColor = Color.White.copy(alpha = 0.52f),
            specularHighlightColor = Color.White.copy(alpha = 0.92f),
            ambientShadowColor = Color(0xFF0E1520).copy(alpha = 0.26f),
            isBrightBackdrop = true,
        )
    } else {
        // Dark / dusk / night wallpaper: luminous optical glass refraction + soft inner glow
        val lift = if (adaptiveContrast.isOverrideActive) 0.12f else 0f
        GlassDomeOpticalPalette(
            rimHighlightColor = Color.White.copy(alpha = (0.72f + lift).coerceAtMost(0.92f)),
            rimSecondaryHighlightColor = lerp(Color(0xFFDCEBFF), wallpaperTint, 0.30f).copy(alpha = 0.44f),
            rimShadowColor = Color(0xFF05080F).copy(alpha = 0.48f),
            innerRefractionTint = lerp(Color(0xFFE6F0FF), wallpaperTint, 0.26f).copy(alpha = 0.28f),
            causticGlowColor = lerp(Color.White, wallpaperTint, 0.24f).copy(alpha = 0.40f),
            specularHighlightColor = Color.White.copy(alpha = (0.78f + lift).coerceAtMost(0.94f)),
            ambientShadowColor = Color.Black.copy(alpha = 0.44f),
            isBrightBackdrop = false,
        )
    }
}

@Composable
fun DualActionButton(
    primaryApp: AppItem?,
    doubleTapApp: AppItem? = null,
    swipeUpApp: AppItem?,
    swipeLeftApp: AppItem?,
    swipeDownApp: AppItem?,
    swipeRightApp: AppItem?,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    useMonochromeIcons: Boolean = true,
    surfaceOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    isMoveMode: Boolean = false,
    isDropTargetHovering: Boolean = false,
    hapticFeedbackEnabled: Boolean = true,
    sharedHapticController: ActionButtonHapticController? = null,
    rimNotificationDots: List<RadialRimNotificationDot> = emptyList(),
    onTapLaunch: () -> Unit,
    onDoubleTapLaunch: () -> Unit = {},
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
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val wallpaperSampler = LocalWallpaperLuminanceSampler.current
    val screenBoundsSize = LocalScreenBoundsSize.current
    val samplerRevision = wallpaperSampler?.revision ?: 0

    val context = LocalContext.current
    val ownedHapticController = remember(context, sharedHapticController) {
        if (sharedHapticController == null) ActionButtonHapticController(context) else null
    }
    DisposableEffect(ownedHapticController) {
        onDispose { ownedHapticController?.release() }
    }
    val hapticController = sharedHapticController ?: ownedHapticController!!
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val maxVisualPullPx = with(density) { 20.dp.toPx() }
    val swipeFullChargePx = with(density) { 72.dp.toPx() }

    val visualOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var armedDirection by remember { mutableStateOf(ActionButtonDirection.NONE) }
    var isSwiping by remember { mutableStateOf(false) }
    var isRepositionDragging by remember { mutableStateOf(false) }
    var isRadialActive by remember { mutableStateOf(false) }
    var buttonCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var buttonBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    val quantizedBounds = remember(buttonBoundsInRoot) {
        if (buttonBoundsInRoot == Rect.Zero) {
            Rect.Zero
        } else {
            Rect(
                left = (buttonBoundsInRoot.left / 4f).roundToInt() * 4f,
                top = (buttonBoundsInRoot.top / 4f).roundToInt() * 4f,
                right = (buttonBoundsInRoot.right / 4f).roundToInt() * 4f,
                bottom = (buttonBoundsInRoot.bottom / 4f).roundToInt() * 4f,
            )
        }
    }
    val underlyingLuminance = remember(
        wallpaperSampler,
        samplerRevision,
        quantizedBounds,
        screenBoundsSize,
        isLightWallpaper,
    ) {
        if (
            wallpaperSampler != null &&
            wallpaperSampler.hasSampledBitmap &&
            quantizedBounds != Rect.Zero &&
            screenBoundsSize.width > 0 &&
            screenBoundsSize.height > 0
        ) {
            wallpaperSampler.sampleRegionLuminance(quantizedBounds, screenBoundsSize)
        } else {
            if (isLightWallpaper) 0.76f else 0.18f
        }
    }
    val isRepositioningOrDragging = isMoveMode || isRepositionDragging || isSwiping
    var refractedWallpaperPatch by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(
        wallpaperSampler,
        samplerRevision,
        quantizedBounds,
        screenBoundsSize,
        isRepositioningOrDragging,
    ) {
        if (isRepositioningOrDragging) return@LaunchedEffect
        refractedWallpaperPatch = if (
            wallpaperSampler != null &&
            wallpaperSampler.hasSampledBitmap &&
            quantizedBounds != Rect.Zero &&
            screenBoundsSize.width > 0 &&
            screenBoundsSize.height > 0
        ) {
            wallpaperSampler.extractRefractedDomePatch(
                boundsInScreen = quantizedBounds,
                screenSize = screenBoundsSize,
                outputSizePx = 96,
            )
        } else {
            null
        }
    }
    val domePalette = remember(underlyingLuminance, wallpaperTint, adaptiveContrast) {
        resolveGlassDomeOpticalPalette(
            backgroundLuminance = underlyingLuminance,
            wallpaperTint = wallpaperTint,
            adaptiveContrast = adaptiveContrast,
        )
    }
    val themeTint = masterAccent ?: accentColor
    val activeDirectionColor = resolveAdaptiveColor(
        baseColor = themeTint,
        backgroundLuminance = underlyingLuminance,
        adaptive = adaptiveContrast,
        allowLightSurfaceDeepening = underlyingLuminance >= 0.48f,
    )
    val idleRimColor = domePalette.rimHighlightColor.copy(alpha = if (domePalette.isBrightBackdrop) 0.55f else 0.34f)

    val latestTap by rememberUpdatedState(onTapLaunch)
    val latestDoubleTap by rememberUpdatedState(onDoubleTapLaunch)
    val latestHasDoubleTapAction by rememberUpdatedState(doubleTapApp != null)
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
    val latestHapticEnabled by rememberUpdatedState(hapticFeedbackEnabled)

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
        else -> ActionButtonCenterState.Idle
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
    val animatedRimHighlight by animateColorAsState(
        targetValue = if (isHighlighted) {
            lerp(domePalette.rimHighlightColor, activeDirectionColor, 0.45f)
        } else {
            domePalette.rimHighlightColor
        },
        animationSpec = tween(180),
        label = "dual_action_dome_rim_highlight",
    )
    val animatedRimSecondary by animateColorAsState(
        targetValue = domePalette.rimSecondaryHighlightColor,
        animationSpec = tween(180),
        label = "dual_action_dome_rim_secondary",
    )
    val animatedInnerRefraction by animateColorAsState(
        targetValue = domePalette.innerRefractionTint,
        animationSpec = tween(180),
        label = "dual_action_dome_inner_refraction",
    )
    val animatedCausticGlow by animateColorAsState(
        targetValue = if (isHighlighted) {
            lerp(domePalette.causticGlowColor, activeDirectionColor.copy(alpha = 0.55f), 0.35f)
        } else {
            domePalette.causticGlowColor
        },
        animationSpec = tween(180),
        label = "dual_action_dome_caustic_glow",
    )

    Box(
        modifier = modifier
            .size(60.dp)
            .onGloballyPositioned { coords ->
                buttonCoords = coords
                if (coords.isAttached) {
                    buttonBoundsInRoot = coords.boundsInRoot()
                }
            }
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
                                    if (!moved && hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                        moved = true
                                        isRepositionDragging = true
                                    }
                                    if (moved) {
                                        latestRepositionDeltaOffsetPx(delta)
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            isRepositionDragging = false
                        }
                        if (moved) {
                            latestRepositionDragEnd()
                        } else {
                            hapticController.triggerReleaseSnap(
                                enabled = latestHapticEnabled,
                                forceCharged = false,
                            )
                            latestConfirmMoveMode()
                        }
                    }
                    return@pointerInput
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Exclusively claim Veil Orb touches so single/double taps never leak to Home.
                    down.consume()
                    var totalDrag = Offset.Zero
                    var movedPastSlop = false
                    var releasedEarly = false
                    var firstUpTimeMs = down.uptimeMillis
                    val touchSlop = viewConfiguration.touchSlop
                    val radialHoldTimeoutMs = 260L

                    val earlyOutcome = withTimeoutOrNull(radialHoldTimeoutMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                releasedEarly = true
                                firstUpTimeMs = change.uptimeMillis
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
                        if (!latestHasDoubleTapAction) {
                            // 2-Tap is unassigned -> fire 1-Tap immediately with zero wait delay.
                            hapticController.triggerReleaseSnap(
                                enabled = latestHapticEnabled,
                                forceCharged = false,
                            )
                            latestTap()
                            return@awaitEachGesture
                        }

                        // 2-Tap is assigned -> match standard Home double-tap timing, scoped to the Orb.
                        val doubleTapMinMs = viewConfiguration.doubleTapMinTimeMillis
                        val doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis
                        val secondDown: PointerInputChange? = withTimeoutOrNull(doubleTapTimeoutMs) {
                            var candidateDown: PointerInputChange? = null
                            while (candidateDown == null) {
                                val nextDown = awaitFirstDown(requireUnconsumed = false)
                                nextDown.consume()
                                if (nextDown.uptimeMillis - firstUpTimeMs >= doubleTapMinMs) {
                                    candidateDown = nextDown
                                } else {
                                    // Consume accidental bounce faster than doubleTapMinTimeMillis.
                                    while (true) {
                                        val bounceEvent = awaitPointerEvent()
                                        val bounceChange = bounceEvent.changes.firstOrNull { it.id == nextDown.id } ?: break
                                        bounceChange.consume()
                                        if (!bounceChange.pressed) break
                                    }
                                }
                            }
                            candidateDown
                        }

                        if (secondDown == null) {
                            hapticController.triggerReleaseSnap(
                                enabled = latestHapticEnabled,
                                forceCharged = false,
                            )
                            latestTap()
                            return@awaitEachGesture
                        }

                        var secondDrag = Offset.Zero
                        var secondMovedPastSlop = false
                        var secondReleasedCleanly = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == secondDown.id } ?: break
                            change.consume()
                            if (!change.pressed) {
                                secondReleasedCleanly = !secondMovedPastSlop &&
                                    (change.uptimeMillis - secondDown.uptimeMillis) <= doubleTapTimeoutMs
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                secondDrag += delta
                                if (hypot(secondDrag.x, secondDrag.y) > touchSlop) {
                                    secondMovedPastSlop = true
                                }
                            }
                        }
                        if (secondReleasedCleanly) {
                            hapticController.triggerReleaseSnap(
                                enabled = latestHapticEnabled,
                                forceCharged = false,
                            )
                            latestDoubleTap()
                        }
                        return@awaitEachGesture
                    }

                    if (earlyOutcome == null && !movedPastSlop) {
                        // Press & Hold (>250ms) -> open interactive radial folder fan & spotlight
                        isRadialActive = true
                        armedDirection = ActionButtonDirection.NONE
                        scope.launch { visualOffset.snapTo(Offset.Zero) }
                        hapticController.triggerLongPressActivate(enabled = latestHapticEnabled)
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
                            if (committed) {
                                hapticController.triggerReleaseSnap(
                                    enabled = latestHapticEnabled,
                                    forceCharged = false,
                                )
                            } else {
                                hapticController.resetDrag()
                            }
                            latestRadialEnd(committed)
                        }
                        return@awaitEachGesture
                    }

                    // Finger moved beyond touchSlop before long-press -> 4-way swipe gesture
                    isSwiping = true
                    hapticController.resetDrag()
                    fun updateSwipeFeedback(currentDrag: Offset, stepDeltaPx: Float) {
                        val clampedX = currentDrag.x.coerceIn(-maxVisualPullPx, maxVisualPullPx)
                        val clampedY = currentDrag.y.coerceIn(-maxVisualPullPx, maxVisualPullPx)
                        scope.launch {
                            visualOffset.snapTo(Offset(clampedX, clampedY))
                        }

                        val dist = hypot(currentDrag.x, currentDrag.y)
                        hapticController.onDragMove(
                            enabled = latestHapticEnabled,
                            displacementPx = dist,
                            stepDeltaPx = stepDeltaPx,
                            fullChargeDistancePx = swipeFullChargePx,
                            density = density.density,
                        )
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
                                hapticController.triggerArmDetent(enabled = latestHapticEnabled)
                            }
                        }
                    }

                    updateSwipeFeedback(totalDrag, stepDeltaPx = hypot(totalDrag.x, totalDrag.y))

                    var releasedByUser = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                releasedByUser = true
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                totalDrag += delta
                                change.consume()
                                updateSwipeFeedback(
                                    currentDrag = totalDrag,
                                    stepDeltaPx = hypot(delta.x, delta.y),
                                )
                            }
                        }
                    } finally {
                        isSwiping = false
                    }

                    val firedDirection = armedDirection
                    armedDirection = ActionButtonDirection.NONE
                    scope.launch {
                        visualOffset.animateTo(Offset.Zero, spring())
                    }

                    if (releasedByUser) {
                        hapticController.triggerReleaseSnap(
                            enabled = latestHapticEnabled,
                            forceCharged = firedDirection != ActionButtonDirection.NONE,
                        )
                    } else {
                        hapticController.resetDrag()
                    }

                    when (firedDirection) {
                        ActionButtonDirection.UP -> latestSwipeUp()
                        ActionButtonDirection.LEFT -> latestSwipeLeft()
                        ActionButtonDirection.DOWN -> latestSwipeDown()
                        ActionButtonDirection.RIGHT -> latestSwipeRight()
                        ActionButtonDirection.NONE -> {
                            if (releasedByUser && hypot(totalDrag.x, totalDrag.y) < swipeThresholdPx) {
                                latestTap()
                            }
                        }
                    }
                }
            }
            .testTag("dual_action_button"),
        contentAlignment = Alignment.Center,
    ) {
        // Physical 3D refractive convex glass dome lens (transparent, no central idle icon)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .graphicsLayer {
                    scaleX = buttonScale
                    scaleY = buttonScale
                }
                .testTag("dual_action_glass_dome"),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension * 0.5f
                val domeCenter = center

                // 1) Ambient contact shadow & transmitted focal caustic cast beneath the glass dome
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            domePalette.ambientShadowColor,
                            domePalette.ambientShadowColor.copy(alpha = domePalette.ambientShadowColor.alpha * 0.45f),
                            Color.Transparent,
                        ),
                        center = Offset(domeCenter.x + 1.5.dp.toPx(), domeCenter.y + 3.2.dp.toPx()),
                        radius = radius * 1.18f,
                    ),
                    radius = radius * 1.18f,
                    center = Offset(domeCenter.x + 1.5.dp.toPx(), domeCenter.y + 3.2.dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedCausticGlow.copy(alpha = animatedCausticGlow.alpha * 0.55f),
                            Color.Transparent,
                        ),
                        center = Offset(domeCenter.x + radius * 0.24f, domeCenter.y + radius * 0.46f),
                        radius = radius * 0.62f,
                    ),
                    radius = radius * 0.62f,
                    center = Offset(domeCenter.x + radius * 0.24f, domeCenter.y + radius * 0.46f),
                )

                // Active / drop-target halo behind the glass lens
                if (isHighlighted) {
                    val glowRadius = size.maxDimension * if (isDropTargetHovering) 1.08f else 0.86f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                activeDirectionColor.copy(alpha = if (isDropTargetHovering) 0.40f else 0.24f),
                                Color.Transparent,
                            ),
                            center = domeCenter,
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = domeCenter,
                    )
                }
                if (isDropTargetHovering) {
                    drawCircle(
                        color = activeDirectionColor.copy(alpha = 0.85f),
                        radius = size.maxDimension * 0.64f,
                        center = domeCenter,
                        style = Stroke(width = 2.25.dp.toPx()),
                    )
                }

                // 2) Optical dome interior clipped to exact glass hemisphere
                val domePath = Path().apply {
                    addOval(
                        Rect(
                            left = domeCenter.x - radius,
                            top = domeCenter.y - radius,
                            right = domeCenter.x + radius,
                            bottom = domeCenter.y + radius,
                        ),
                    )
                }
                clipPath(domePath) {
                    // 2a) Real optically magnified & refracted wallpaper patch when bitmap is available
                    val activeRefractedPatch = refractedWallpaperPatch
                    if (activeRefractedPatch != null) {
                        val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                        drawImage(
                            image = activeRefractedPatch,
                            dstSize = dstSize,
                            alpha = 0.94f,
                        )
                    }

                    // 2b) Transparent optical glass body depth + Fresnel peripheral refraction
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.54f to Color.Transparent,
                                0.78f to animatedInnerRefraction.copy(alpha = animatedInnerRefraction.alpha * 0.45f),
                                0.93f to animatedInnerRefraction.copy(alpha = (animatedInnerRefraction.alpha * 1.15f).coerceAtMost(0.46f)),
                                1.00f to domePalette.rimShadowColor.copy(alpha = domePalette.rimShadowColor.alpha * 0.72f),
                            ),
                            center = domeCenter,
                            radius = radius,
                        ),
                        radius = radius,
                        center = domeCenter,
                    )

                    // 2c) Subtle lower-right internal bounce caustic crescent (refracted light converging near rim)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedCausticGlow.copy(alpha = (animatedCausticGlow.alpha * 0.95f).coerceAtMost(0.58f)),
                                animatedRimSecondary.copy(alpha = animatedRimSecondary.alpha * 0.45f),
                                Color.Transparent,
                            ),
                            center = Offset(domeCenter.x + radius * 0.34f, domeCenter.y + radius * 0.40f),
                            radius = radius * 0.62f,
                        ),
                        radius = radius,
                        center = domeCenter,
                    )

                    // 2d) Curved upper-left primary skylight specular reflection on the dome crown
                    drawOval(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                domePalette.specularHighlightColor.copy(alpha = domePalette.specularHighlightColor.alpha * 0.62f),
                                domePalette.specularHighlightColor.copy(alpha = domePalette.specularHighlightColor.alpha * 0.16f),
                                Color.Transparent,
                            ),
                            start = Offset(domeCenter.x - radius * 0.62f, domeCenter.y - radius * 0.84f),
                            end = Offset(domeCenter.x + radius * 0.18f, domeCenter.y - radius * 0.08f),
                        ),
                        topLeft = Offset(domeCenter.x - radius * 0.72f, domeCenter.y - radius * 0.86f),
                        size = Size(width = radius * 1.18f, height = radius * 0.74f),
                    )

                    // 2e) Sharp convex specular pinpoint glint near top-left curvature
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (domePalette.isBrightBackdrop) 0.96f else 0.86f),
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent,
                            ),
                            center = Offset(domeCenter.x - radius * 0.38f, domeCenter.y - radius * 0.42f),
                            radius = radius * 0.24f,
                        ),
                        radius = radius * 0.24f,
                        center = Offset(domeCenter.x - radius * 0.38f, domeCenter.y - radius * 0.42f),
                    )

                    // 2f) Curved specular rim arcs (upper-left crisp lens highlight & lower-right refracted return arc)
                    val rimInset = 1.6.dp.toPx()
                    val arcBounds = Size(
                        width = (radius - rimInset) * 2f,
                        height = (radius - rimInset) * 2f,
                    )
                    val arcTopLeft = Offset(
                        x = domeCenter.x - (radius - rimInset),
                        y = domeCenter.y - (radius - rimInset),
                    )
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                animatedRimHighlight.copy(alpha = (animatedRimHighlight.alpha * 0.96f).coerceAtMost(0.95f)),
                                Color.Transparent,
                            ),
                            start = Offset(domeCenter.x - radius, domeCenter.y - radius * 0.1f),
                            end = Offset(domeCenter.x + radius * 0.2f, domeCenter.y - radius),
                        ),
                        startAngle = 196f,
                        sweepAngle = 82f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcBounds,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                animatedCausticGlow.copy(alpha = (animatedCausticGlow.alpha * 0.92f).coerceAtMost(0.66f)),
                                Color.Transparent,
                            ),
                            start = Offset(domeCenter.x + radius * 0.85f, domeCenter.y + radius * 0.10f),
                            end = Offset(domeCenter.x - radius * 0.10f, domeCenter.y + radius * 0.92f),
                        ),
                        startAngle = 18f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcBounds,
                        style = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // 3) Outer physical refractive rim bevel (adapts seamlessly to light and dark wallpapers)
                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.00f to animatedRimSecondary.copy(alpha = animatedRimSecondary.alpha * 0.72f),
                            0.14f to animatedCausticGlow.copy(alpha = (animatedCausticGlow.alpha * 0.88f).coerceAtMost(0.70f)),
                            0.32f to domePalette.rimShadowColor,
                            0.52f to animatedRimSecondary.copy(alpha = animatedRimSecondary.alpha * 0.78f),
                            0.64f to animatedRimHighlight,
                            0.78f to animatedRimHighlight.copy(alpha = animatedRimHighlight.alpha * 0.64f),
                            0.92f to domePalette.rimShadowColor.copy(alpha = domePalette.rimShadowColor.alpha * 0.65f),
                            1.00f to animatedRimSecondary.copy(alpha = animatedRimSecondary.alpha * 0.72f),
                        ),
                        center = domeCenter,
                    ),
                    radius = radius - 0.65.dp.toPx(),
                    center = domeCenter,
                    style = Stroke(
                        width = if (isDropTargetHovering) 2.2.dp.toPx() else if (isHighlighted) 1.65.dp.toPx() else 1.25.dp.toPx(),
                    ),
                )

                // Hairline inner refractive ring for tactile physical lens edge separation
                drawCircle(
                    color = if (domePalette.isBrightBackdrop) {
                        domePalette.rimShadowColor.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.16f)
                    },
                    radius = radius - 2.1.dp.toPx(),
                    center = domeCenter,
                    style = Stroke(width = 0.6.dp.toPx()),
                )
            }

            // Center feedback ONLY during active swipe-arm or move-mode repositioning (zero icon when idle)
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
                            modifier = Modifier.size(24.dp),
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
                            if (VeilOrbSpecialActions.isQuickSearchKey(slotApp.componentKey)) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = slotApp.label,
                                    tint = if (adaptiveContrast.isOverrideActive) {
                                        Color.White
                                    } else {
                                        activeDirectionColor
                                    },
                                    modifier = Modifier.size(26.dp),
                                )
                            } else {
                                MonochromeAppIcon(
                                    app = slotApp,
                                    size = 30.dp,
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
                            }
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
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    ActionButtonCenterState.Idle -> {
                        // Pure transparent convex glass dome — no central icon
                        Box(modifier = Modifier.size(1.dp))
                    }
                }
            }

            // Directional micro-indicators illuminate cleanly when swiping
            if (isSwiping || isSwipeArmed) {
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

        // Rim-aligned dimensional refractive orange glass bead/gem notification dots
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
                rimNotificationDots.forEach { dot ->
                    val dotCenter = Offset(
                        x = center.x + dot.rimOffsetPx.x,
                        y = center.y + dot.rimOffsetPx.y,
                    )
                    drawRefractiveOrangeGlassBead(
                        beadCenter = dotCenter,
                        domeCenter = center,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawRefractiveOrangeGlassBead(
    beadCenter: Offset,
    domeCenter: Offset,
) {
    val beadRadius = 4.4.dp.toPx()
    val causticRadius = 8.4.dp.toPx()

    // Inward vector toward dome rim so the bead's caustic glow integrates organically onto the glass rim
    val toDomeX = domeCenter.x - beadCenter.x
    val toDomeY = domeCenter.y - beadCenter.y
    val toDomeDist = hypot(toDomeX, toDomeY).coerceAtLeast(1f)
    val inwardX = toDomeX / toDomeDist
    val inwardY = toDomeY / toDomeDist

    // 1) Tiny warm orange caustic glow integrated onto the glass dome rim
    val causticCenter = Offset(
        x = beadCenter.x + inwardX * 1.4.dp.toPx(),
        y = beadCenter.y + inwardY * 1.4.dp.toPx(),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFF9826).copy(alpha = 0.56f),
                0.45f to Color(0xFFFF6D00).copy(alpha = 0.28f),
                1.00f to Color.Transparent,
            ),
            center = causticCenter,
            radius = causticRadius,
        ),
        radius = causticRadius,
        center = causticCenter,
    )

    // 2) Subtle physical contact shadow beneath the glass gem
    val shadowCenter = Offset(
        x = beadCenter.x + 0.55.dp.toPx(),
        y = beadCenter.y + 0.90.dp.toPx(),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF2E0D00).copy(alpha = 0.44f),
                Color.Transparent,
            ),
            center = shadowCenter,
            radius = beadRadius * 1.24f,
        ),
        radius = beadRadius * 1.24f,
        center = shadowCenter,
    )

    // 3) Translucent optical orange glass bead body (luminous amber core -> deep tangerine rim)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFC56B).copy(alpha = 0.94f),
                0.38f to UnreadFolderOrange.copy(alpha = 0.90f),
                0.76f to Color(0xFFEA5200).copy(alpha = 0.92f),
                1.00f to Color(0xFFB53200).copy(alpha = 0.96f),
            ),
            center = Offset(
                x = beadCenter.x - beadRadius * 0.24f,
                y = beadCenter.y - beadRadius * 0.24f,
            ),
            radius = beadRadius * 1.18f,
        ),
        radius = beadRadius,
        center = beadCenter,
    )

    // 4) Internal lower-right refracted caustic bounce inside the orange gem
    val innerCausticCenter = Offset(
        x = beadCenter.x + beadRadius * 0.28f,
        y = beadCenter.y + beadRadius * 0.30f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE59E).copy(alpha = 0.72f),
                Color(0xFFFF9800).copy(alpha = 0.22f),
                Color.Transparent,
            ),
            center = innerCausticCenter,
            radius = beadRadius * 0.58f,
        ),
        radius = beadRadius * 0.58f,
        center = innerCausticCenter,
    )

    // 5) Miniature spherical upper-left reflection + bright pinpoint specular glint
    val glintCenter = Offset(
        x = beadCenter.x - beadRadius * 0.33f,
        y = beadCenter.y - beadRadius * 0.34f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFFFFF0D4).copy(alpha = 0.45f),
                Color.Transparent,
            ),
            center = glintCenter,
            radius = beadRadius * 0.42f,
        ),
        radius = beadRadius * 0.42f,
        center = glintCenter,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.98f),
        radius = beadRadius * 0.16f,
        center = glintCenter,
    )

    // 6) Crisp refractive optical glass gem rim stroke
    drawCircle(
        brush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFB25E).copy(alpha = 0.58f),
                0.25f to Color(0xFF7D1E00).copy(alpha = 0.52f),
                0.55f to Color(0xFFFFD8A8).copy(alpha = 0.72f),
                0.70f to Color.White.copy(alpha = 0.82f),
                0.88f to Color(0xFFFF9A3D).copy(alpha = 0.48f),
                1.00f to Color(0xFFFFB25E).copy(alpha = 0.58f),
            ),
            center = beadCenter,
        ),
        radius = beadRadius - 0.35.dp.toPx(),
        center = beadCenter,
        style = Stroke(width = 0.75.dp.toPx()),
    )
}
