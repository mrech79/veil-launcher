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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.FolderPopupDefaults
import com.example.model.VeilOrbSpecialActions
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilMiniOrbBlueGlassTint
import com.example.ui.theme.VeilMiniOrbBlueSmokeCore
import com.example.ui.theme.VeilNotificationAmberGlow
import com.example.ui.theme.VeilNotificationAmberHighlight
import com.example.ui.theme.VeilNotificationOrangeCore
import com.example.ui.theme.VeilOrbAmberGreenGlassTint
import com.example.ui.theme.VeilOrbAmberGreenSmokeCore
import com.example.ui.theme.VeilOrbAmberGreenSmokePalette
import com.example.ui.theme.VeilOrbBlueSmokePalette
import com.example.ui.theme.VeilOrbNotificationOrangeSmokePalette
import com.example.ui.theme.VeilOrbWhiteSmokePalette
import com.example.ui.theme.drawOrbRotatingSmoke
import com.example.ui.theme.lerpOrbSmokePalette
import com.example.ui.theme.rememberOrbSmokeRotationPhase
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveOrbSmokePalette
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
    isMoveMode: Boolean = false,
    isDropTargetHovering: Boolean = false,
    hapticFeedbackEnabled: Boolean = true,
    sharedHapticController: ActionButtonHapticController? = null,
    hasActiveNotifications: Boolean = false,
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
    val activeDirectionColor = resolveAdaptiveColor(
        baseColor = accentColor,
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
    val activeNotificationSmokeIntensity by animateFloatAsState(
        targetValue = if (hasActiveNotifications) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "dual_action_active_notif_smoke_intensity",
    )
    val orbSmokeRotationPhaseState = rememberOrbSmokeRotationPhase(rotationDurationMs = 9_500)

    val animatedRimHighlight by animateColorAsState(
        targetValue = when {
            hasActiveNotifications -> lerp(VeilNotificationAmberGlow, Color.White, 0.25f)
            isHighlighted -> lerp(domePalette.rimHighlightColor, activeDirectionColor, 0.45f)
            else -> domePalette.rimHighlightColor
        },
        animationSpec = tween(220),
        label = "dual_action_dome_rim_highlight",
    )
    val animatedRimSecondary by animateColorAsState(
        targetValue = if (hasActiveNotifications) {
            VeilNotificationAmberHighlight.copy(alpha = 0.56f)
        } else {
            domePalette.rimSecondaryHighlightColor
        },
        animationSpec = tween(220),
        label = "dual_action_dome_rim_secondary",
    )
    val animatedInnerRefraction by animateColorAsState(
        targetValue = if (hasActiveNotifications) {
            VeilNotificationOrangeCore.copy(alpha = 0.16f)
        } else {
            domePalette.innerRefractionTint
        },
        animationSpec = tween(220),
        label = "dual_action_dome_inner_refraction",
    )
    val animatedCausticGlow by animateColorAsState(
        targetValue = when {
            hasActiveNotifications -> VeilNotificationAmberGlow.copy(alpha = 0.58f)
            isHighlighted -> lerp(domePalette.causticGlowColor, activeDirectionColor.copy(alpha = 0.55f), 0.35f)
            else -> domePalette.causticGlowColor
        },
        animationSpec = tween(220),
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
                    val isShortReleaseTap = releasedByUser &&
                        firedDirection == ActionButtonDirection.NONE &&
                        hypot(totalDrag.x, totalDrag.y) < swipeThresholdPx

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
                            if (isShortReleaseTap) {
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

                // Active notification orange ambient glow radiating around the glass sphere
                if (activeNotificationSmokeIntensity > 0.005f) {
                    val orangeGlowRadius = radius * 1.62f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to VeilNotificationAmberHighlight.copy(alpha = 0.46f * activeNotificationSmokeIntensity),
                                0.55f to VeilNotificationOrangeCore.copy(alpha = 0.28f * activeNotificationSmokeIntensity),
                                1.00f to Color.Transparent,
                            ),
                            center = domeCenter,
                            radius = orangeGlowRadius,
                        ),
                        radius = orangeGlowRadius,
                        center = domeCenter,
                    )
                }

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
                            alpha = if (activeNotificationSmokeIntensity > 0.01f) {
                                0.94f * (1f - 0.16f * activeNotificationSmokeIntensity)
                            } else {
                                0.94f
                            },
                        )
                    }

                    // 2a-bis) Continuously rotating layered organic smoke (rich white in clear glass when idle; heavy billowing orange in transparent orange glass when notifications are active)
                    val orbSmokePalette = lerpOrbSmokePalette(
                        start = VeilOrbWhiteSmokePalette,
                        stop = VeilOrbNotificationOrangeSmokePalette,
                        fraction = activeNotificationSmokeIntensity,
                    )
                    drawOrbRotatingSmoke(
                        domeCenter = domeCenter,
                        radius = radius,
                        rotationPhase = orbSmokeRotationPhaseState.value,
                        palette = orbSmokePalette,
                        intensity = 0.78f + 0.22f * activeNotificationSmokeIntensity,
                        baseFillAlphaScale = activeNotificationSmokeIntensity * 0.14f,
                    )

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
                        width = when {
                            isDropTargetHovering -> 2.2.dp.toPx()
                            hasActiveNotifications -> 1.8.dp.toPx()
                            isHighlighted -> 1.65.dp.toPx()
                            else -> 1.25.dp.toPx()
                        },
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
                                    tintBitmap = useMonochromeIcons,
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
    }
}

/**
 * Reusable standalone mini glass orb (~50% diameter of the main Veil Orb by default) with
 * continuous swirling volumetric mystic smoke sharing [drawOrbRotatingSmoke].
 */
@Composable
fun MiniGlassSmokeOrb(
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    smokeColor: Color = VeilMiniOrbBlueSmokeCore,
    glassTint: Color = VeilMiniOrbBlueGlassTint,
    smokeIntensity: Float = 0.88f,
    rotationDurationMs: Int = 8_200,
    contentDescription: String? = null,
    isDragging: Boolean = false,
    testTag: String? = "mini_blue_smoke_orb",
    onClick: (() -> Unit)? = null,
    onDragStart: (() -> Unit)? = null,
    onDragDelta: ((Offset) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
) {
    val wallpaperTint = LocalWallpaperTint.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val backgroundLuminance = if (isLightWallpaper) 0.76f else 0.18f

    val domePalette = remember(backgroundLuminance, wallpaperTint, adaptiveContrast) {
        resolveGlassDomeOpticalPalette(
            backgroundLuminance = backgroundLuminance,
            wallpaperTint = wallpaperTint,
            adaptiveContrast = adaptiveContrast,
        )
    }
    val smokePalette = remember(smokeColor, glassTint) {
        when {
            smokeColor == VeilMiniOrbBlueSmokeCore && glassTint == VeilMiniOrbBlueGlassTint ->
                VeilOrbBlueSmokePalette
            smokeColor == VeilOrbAmberGreenSmokeCore && glassTint == VeilOrbAmberGreenGlassTint ->
                VeilOrbAmberGreenSmokePalette
            else -> resolveOrbSmokePalette(smokeColor = smokeColor, glassTint = glassTint)
        }
    }

    val smokeRotationPhaseState = rememberOrbSmokeRotationPhase(rotationDurationMs = rotationDurationMs)

    val hasTint = glassTint.alpha > 0.01f
    val normalizedTint = glassTint.copy(alpha = 1f)
    val rimHighlight = if (hasTint) {
        lerp(smokePalette.highlightColor, Color.White, 0.30f)
    } else {
        domePalette.rimHighlightColor
    }
    val rimSecondary = if (hasTint) {
        smokePalette.midColor.copy(alpha = 0.74f)
    } else {
        domePalette.rimSecondaryHighlightColor
    }
    val causticGlow = if (hasTint) {
        smokePalette.highlightColor.copy(alpha = 0.62f)
    } else {
        domePalette.causticGlowColor
    }

    val isInteractive = onClick != null || onDragDelta != null
    val enableDrag = onDragDelta != null
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    var orbCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var isPressed by remember { mutableStateOf(false) }
    val visualScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.18f
            isPressed -> 0.90f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "mini_orb_visual_scale",
    )

    val orbContainerModifier = if (isInteractive) {
        modifier
            .minimumInteractiveComponentSize()
            .onGloballyPositioned { coords ->
                orbCoords = coords
            }
            .semantics {
                role = Role.Button
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
                if (onClick != null) {
                    semanticsOnClick(label = contentDescription) {
                        latestOnClick?.invoke()
                        true
                    }
                }
            }
            .pointerInput(enableDrag) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var lastRootPos = orbCoords?.takeIf { it.isAttached }?.localToRoot(down.position)
                    var releasedEarly = false
                    var cancelled = false

                    val endedBeforeTimeout = if (enableDrag) {
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || change.isConsumed) {
                                    cancelled = true
                                    break
                                }
                                if (!change.pressed) {
                                    change.consume()
                                    releasedEarly = true
                                    break
                                }
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    cancelled = true
                                    break
                                }
                            }
                            true
                        } != null
                    } else {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || change.isConsumed) {
                                cancelled = true
                                break
                            }
                            if (!change.pressed) {
                                change.consume()
                                releasedEarly = true
                                break
                            }
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                cancelled = true
                                break
                            }
                        }
                        true
                    }

                    if (releasedEarly && !cancelled) {
                        isPressed = false
                        latestOnClick?.invoke()
                        return@awaitEachGesture
                    }

                    if (enableDrag && !endedBeforeTimeout && !cancelled) {
                        isPressed = false
                        latestOnDragStart?.invoke()
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val currentRoot = orbCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                                val delta = if (currentRoot != null && lastRootPos != null) {
                                    currentRoot - lastRootPos
                                } else {
                                    change.positionChange()
                                }
                                if (currentRoot != null) {
                                    lastRootPos = currentRoot
                                }
                                if (delta != Offset.Zero) {
                                    change.consume()
                                    latestOnDragDelta?.invoke(delta)
                                }
                            }
                        } finally {
                            latestOnDragEnd?.invoke()
                        }
                    } else {
                        isPressed = false
                    }
                }
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    } else {
        modifier
            .size(size)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = orbContainerModifier,
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = visualScale
                    scaleY = visualScale
                },
        ) {
            val radius = this.size.minDimension * 0.5f
            val domeCenter = center

            // 1) Ambient contact shadow & subtle tinted halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        domePalette.ambientShadowColor,
                        domePalette.ambientShadowColor.copy(alpha = domePalette.ambientShadowColor.alpha * 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(domeCenter.x + 1.dp.toPx(), domeCenter.y + 2.dp.toPx()),
                    radius = radius * 1.18f,
                ),
                radius = radius * 1.18f,
                center = Offset(domeCenter.x + 1.dp.toPx(), domeCenter.y + 2.dp.toPx()),
            )
            if (hasTint) {
                val glowRadius = radius * 1.52f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to smokePalette.midColor.copy(alpha = 0.36f),
                            0.55f to normalizedTint.copy(alpha = 0.22f),
                            1.00f to Color.Transparent,
                        ),
                        center = domeCenter,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = domeCenter,
                )
            }

            // 2) Optical dome interior clipped to spherical glass shell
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
                // 2a) Transparent sapphire-tinted crystal glass shell matching the orange orb's clarity
                if (hasTint) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.00f to normalizedTint.copy(alpha = 0.08f),
                                0.68f to smokePalette.deepColor.copy(alpha = 0.14f),
                                1.00f to smokePalette.shadowColor.copy(alpha = 0.26f),
                            ),
                            center = domeCenter,
                            radius = radius,
                        ),
                        radius = radius,
                        center = domeCenter,
                    )
                }

                // 2b) Shared continuously rotating layered organic billowing smoke clouds
                drawOrbRotatingSmoke(
                    domeCenter = domeCenter,
                    radius = radius,
                    rotationPhase = smokeRotationPhaseState.value,
                    palette = smokePalette,
                    intensity = smokeIntensity.coerceIn(0f, 1f),
                    baseFillAlphaScale = if (hasTint) 0.16f else 0f,
                )

                // 2c) Fresnel peripheral glass depth matching the main orb
                val refractionTint = if (hasTint) {
                    smokePalette.coreColor.copy(alpha = 0.18f)
                } else {
                    domePalette.innerRefractionTint
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.54f to Color.Transparent,
                            0.78f to refractionTint.copy(alpha = refractionTint.alpha * 0.45f),
                            0.93f to refractionTint.copy(alpha = (refractionTint.alpha * 1.15f).coerceAtMost(0.46f)),
                            1.00f to domePalette.rimShadowColor.copy(alpha = domePalette.rimShadowColor.alpha * 0.72f),
                        ),
                        center = domeCenter,
                        radius = radius,
                    ),
                    radius = radius,
                    center = domeCenter,
                )

                // 2d) Lower-right internal bounce caustic crescent
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            causticGlow.copy(alpha = (causticGlow.alpha * 0.85f).coerceAtMost(0.54f)),
                            rimSecondary.copy(alpha = rimSecondary.alpha * 0.40f),
                            Color.Transparent,
                        ),
                        center = Offset(domeCenter.x + radius * 0.34f, domeCenter.y + radius * 0.40f),
                        radius = radius * 0.60f,
                    ),
                    radius = radius,
                    center = domeCenter,
                )

                // 2e) Upper-left skylight specular sheen & convex pinpoint glint
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            domePalette.specularHighlightColor.copy(alpha = domePalette.specularHighlightColor.alpha * 0.64f),
                            domePalette.specularHighlightColor.copy(alpha = domePalette.specularHighlightColor.alpha * 0.16f),
                            Color.Transparent,
                        ),
                        start = Offset(domeCenter.x - radius * 0.62f, domeCenter.y - radius * 0.84f),
                        end = Offset(domeCenter.x + radius * 0.18f, domeCenter.y - radius * 0.08f),
                    ),
                    topLeft = Offset(domeCenter.x - radius * 0.72f, domeCenter.y - radius * 0.86f),
                    size = Size(width = radius * 1.18f, height = radius * 0.74f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (domePalette.isBrightBackdrop) 0.96f else 0.88f),
                            Color.White.copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                        center = Offset(domeCenter.x - radius * 0.38f, domeCenter.y - radius * 0.42f),
                        radius = radius * 0.26f,
                    ),
                    radius = radius * 0.26f,
                    center = Offset(domeCenter.x - radius * 0.38f, domeCenter.y - radius * 0.42f),
                )

                // 2f) Curved specular rim arcs scaled for mini dome diameter
                val rimInset = 1.1.dp.toPx()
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
                            rimHighlight.copy(alpha = (rimHighlight.alpha * 0.95f).coerceAtMost(0.95f)),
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
                    style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            causticGlow.copy(alpha = (causticGlow.alpha * 0.90f).coerceAtMost(0.62f)),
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
                    style = Stroke(width = 0.95.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // 3) Outer physical refractive rim bevel + hairline inner ring
            drawCircle(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.00f to rimSecondary.copy(alpha = rimSecondary.alpha * 0.72f),
                        0.14f to causticGlow.copy(alpha = (causticGlow.alpha * 0.88f).coerceAtMost(0.70f)),
                        0.32f to domePalette.rimShadowColor,
                        0.52f to rimSecondary.copy(alpha = rimSecondary.alpha * 0.78f),
                        0.64f to rimHighlight,
                        0.78f to rimHighlight.copy(alpha = rimHighlight.alpha * 0.64f),
                        0.92f to domePalette.rimShadowColor.copy(alpha = domePalette.rimShadowColor.alpha * 0.65f),
                        1.00f to rimSecondary.copy(alpha = rimSecondary.alpha * 0.72f),
                    ),
                    center = domeCenter,
                ),
                radius = radius - 0.5.dp.toPx(),
                center = domeCenter,
                style = Stroke(width = if (hasTint) 1.25.dp.toPx() else 0.95.dp.toPx()),
            )
            drawCircle(
                color = if (domePalette.isBrightBackdrop) {
                    domePalette.rimShadowColor.copy(alpha = 0.22f)
                } else {
                    Color.White.copy(alpha = 0.16f)
                },
                radius = radius - 1.5.dp.toPx(),
                center = domeCenter,
                style = Stroke(width = 0.5.dp.toPx()),
            )
        }
    }
}

