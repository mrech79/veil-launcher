package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppItem
import com.example.model.OrbCategoryIconMapper
import com.example.model.SpotifySleepPlaylist
import com.example.model.VeilOrbSpecialActions
import com.example.ui.rememberIsForegroundInteractive
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalScreenBoundsSize
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperLuminanceSampler
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilMiniOrbBlueGlassTint
import com.example.ui.theme.VeilMiniOrbBlueSmokeCore
import com.example.ui.theme.VeilNotificationAmberGlow
import com.example.ui.theme.VeilNotificationAmberHighlight
import com.example.ui.theme.VeilNotificationOrangeCore
import com.example.ui.theme.VeilOrbAmberGreenGlassTint
import com.example.ui.theme.VeilOrbAmberGreenSmokeCore
import com.example.ui.theme.VeilOrbAmberGreenSmokePalette
import com.example.ui.theme.VeilOrbAmberGreenSmokeShadow
import com.example.ui.theme.VeilOrbBlueSmokePalette
import com.example.ui.theme.VeilOrbNotificationOrangeSmokePalette
import com.example.ui.theme.VeilOrbWhiteSmokePalette
import com.example.ui.theme.VeilPopupBase
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.drawOrbRotatingSmoke
import com.example.ui.theme.lerpOrbSmokePalette
import com.example.ui.theme.rememberOrbSmokeRotationPhase
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveBedtimeSleepTintPalette
import com.example.ui.theme.resolveOrbSmokePalette
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Shared gesture timing and distance constants for both the main orange Veil Orb and the
 * green Spotify orb so tap, double-tap, 4-way swipe, and long-press-to-fan feel identical.
 */
const val ORB_RADIAL_HOLD_TIMEOUT_MS: Long = 260L
val ORB_SWIPE_THRESHOLD_DP: Dp = 26.dp
val ORB_MAX_VISUAL_PULL_DP: Dp = 20.dp
val ORB_SWIPE_FULL_CHARGE_DP: Dp = 72.dp
const val ORB_SPOTIFY_SETTINGS_SLOT_ID: String = "__spotify_orb_settings__"

private enum class ActionButtonDirection {
    NONE,
    UP,
    LEFT,
    DOWN,
    RIGHT,
}

private fun resolveOrbSwipeDirection(
    drag: Offset,
    thresholdPx: Float,
): ActionButtonDirection {
    val dist = hypot(drag.x, drag.y)
    if (dist < thresholdPx) return ActionButtonDirection.NONE
    return if (abs(drag.y) >= abs(drag.x)) {
        if (drag.y < 0f) ActionButtonDirection.UP else ActionButtonDirection.DOWN
    } else {
        if (drag.x < 0f) ActionButtonDirection.LEFT else ActionButtonDirection.RIGHT
    }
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
    onRepositionDraggingChanged: (Boolean) -> Unit = {},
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

    val swipeThresholdPx = with(density) { ORB_SWIPE_THRESHOLD_DP.toPx() }
    val maxVisualPullPx = with(density) { ORB_MAX_VISUAL_PULL_DP.toPx() }
    val swipeFullChargePx = with(density) { ORB_SWIPE_FULL_CHARGE_DP.toPx() }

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
    val latestRepositionDraggingChanged by rememberUpdatedState(onRepositionDraggingChanged)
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
            .size(MAIN_VEIL_ORB_SIZE_DP)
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
                                        latestRepositionDraggingChanged(true)
                                    }
                                    if (moved) {
                                        latestRepositionDeltaOffsetPx(delta)
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            if (moved) {
                                latestRepositionDraggingChanged(false)
                            }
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
                    val radialHoldTimeoutMs = ORB_RADIAL_HOLD_TIMEOUT_MS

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
                        val nextDirection = resolveOrbSwipeDirection(
                            drag = currentDrag,
                            thresholdPx = swipeThresholdPx,
                        )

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
                .size(MAIN_VEIL_ORB_DOME_SIZE_DP)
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
                                MiniOrbMatchedIcon(
                                    icon = MiniOrbIcon.SEARCH,
                                    tint = if (adaptiveContrast.isOverrideActive) {
                                        Color.White
                                    } else {
                                        activeDirectionColor
                                    },
                                    iconSize = 26.dp,
                                    contentDescription = slotApp.label,
                                    showBackdropShadow = false,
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
 * Shared sizing constants for the three home smoke orbs.
 */
val MAIN_VEIL_ORB_SIZE_DP: Dp = 70.dp
val MAIN_VEIL_ORB_DOME_SIZE_DP: Dp = 68.dp
val SECONDARY_ORB_SIZE_DP: Dp = 46.dp
val SECONDARY_ORB_WINDOW_DP: Dp = 48.dp
const val ORB_SAFE_EDGE_MARGIN_DP: Float = 16f

/**
 * Icon glyph rendered inside secondary smoke orbs using a unified stroke weight.
 */
enum class MiniOrbIcon {
    NONE,
    SEARCH,
    MUSIC_NOTE,
}

/**
 * Parameterized slot item for the shared 6-slot radial swipe/fan arc so the orange orb
 * can host apps while the amber-green Spotify orb hosts configured playlists.
 */
@Immutable
sealed interface OrbRadialSlotItem {
    val slotId: String
    val label: String
    val isDefault: Boolean
    val isConfigured: Boolean

    data class AppSlot(
        override val slotId: String,
        override val label: String,
        val app: AppItem?,
        override val isDefault: Boolean = false,
    ) : OrbRadialSlotItem {
        override val isConfigured: Boolean get() = app != null
    }

    data class PlaylistSlot(
        override val slotId: String,
        override val label: String,
        val slotIndex: Int,
        val playlist: SpotifySleepPlaylist?,
        override val isDefault: Boolean = false,
    ) : OrbRadialSlotItem {
        override val isConfigured: Boolean get() = playlist != null
    }

    data class SettingsSlot(
        override val slotId: String = ORB_SPOTIFY_SETTINGS_SLOT_ID,
        override val label: String,
    ) : OrbRadialSlotItem {
        override val isDefault: Boolean = false
        override val isConfigured: Boolean = true
    }
}

/**
 * Wraps [RadialArcLayout] with vertical mirroring when the orb sits near the top edge,
 * reusing [computeRadialArcLayout] and [hitTestRadialSlot] without duplicating geometry math.
 */
@Immutable
data class OrbRadialFanLayout(
    val arcLayout: RadialArcLayout,
    val unflippedLayout: RadialArcLayout,
    val isFlippedDownward: Boolean,
    val screenHeightPx: Float,
)

fun computeOrbRadialFanLayout(
    originPx: Offset,
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    entryIds: List<String>,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    iconScale: Float = 1.0f,
    minSafeMarginDp: Float = ORB_SAFE_EDGE_MARGIN_DP,
): OrbRadialFanLayout {
    val safeDensity = density.coerceAtLeast(0.5f)
    val safeW = screenWidthPx.coerceAtLeast(180f * safeDensity)
    val safeH = screenHeightPx.coerceAtLeast(320f * safeDensity)
    val minMarginPx = minSafeMarginDp * safeDensity
    val effectiveInsets = RadialArcSafeInsets(
        leftPx = maxOf(safeInsets.leftPx, minMarginPx),
        topPx = maxOf(safeInsets.topPx, minMarginPx),
        rightPx = maxOf(safeInsets.rightPx, minMarginPx),
        bottomPx = maxOf(safeInsets.bottomPx, minMarginPx),
    )

    val roomAbovePx = (originPx.y - effectiveInsets.topPx).coerceAtLeast(0f)
    val roomBelowPx = (safeH - effectiveInsets.bottomPx - originPx.y).coerceAtLeast(0f)
    val flipThresholdPx = 148f * safeDensity
    val isFlippedDownward = roomAbovePx < flipThresholdPx && roomBelowPx > roomAbovePx

    if (!isFlippedDownward) {
        val upwardLayout = computeRadialArcLayout(
            originPx = originPx,
            screenWidthPx = safeW,
            screenHeightPx = safeH,
            density = safeDensity,
            entryIds = entryIds,
            safeInsets = effectiveInsets,
            iconScale = iconScale,
        )
        return OrbRadialFanLayout(
            arcLayout = upwardLayout,
            unflippedLayout = upwardLayout,
            isFlippedDownward = false,
            screenHeightPx = safeH,
        )
    }

    // Mirror vertically so computeRadialArcLayout's exact upward & inward-edge rules
    // generate the downward fan near the top edge without duplicating border-avoidance math.
    val mirroredOrigin = Offset(x = originPx.x, y = safeH - originPx.y)
    val mirroredInsets = RadialArcSafeInsets(
        leftPx = effectiveInsets.leftPx,
        topPx = effectiveInsets.bottomPx,
        rightPx = effectiveInsets.rightPx,
        bottomPx = effectiveInsets.topPx,
    )
    val unflipped = computeRadialArcLayout(
        originPx = mirroredOrigin,
        screenWidthPx = safeW,
        screenHeightPx = safeH,
        density = safeDensity,
        entryIds = entryIds,
        safeInsets = mirroredInsets,
        iconScale = iconScale,
    )
    val flippedSlots = unflipped.slots.map { slot ->
        RadialArcSlot(
            entryId = slot.entryId,
            angleDeg = -slot.angleDeg,
            centerPx = Offset(x = slot.centerPx.x, y = safeH - slot.centerPx.y),
        )
    }
    val flippedMinAngle = flippedSlots.minOfOrNull { it.angleDeg } ?: (-unflipped.maxAngleDeg)
    val flippedMaxAngle = flippedSlots.maxOfOrNull { it.angleDeg } ?: (-unflipped.minAngleDeg)
    val flippedLayout = RadialArcLayout(
        originPx = originPx,
        radiusPx = unflipped.radiusPx,
        minAngleDeg = flippedMinAngle,
        maxAngleDeg = flippedMaxAngle,
        innerDeadzonePx = unflipped.innerDeadzonePx,
        outerCancelRadiusPx = unflipped.outerCancelRadiusPx,
        slots = flippedSlots,
    )
    return OrbRadialFanLayout(
        arcLayout = flippedLayout,
        unflippedLayout = unflipped,
        isFlippedDownward = true,
        screenHeightPx = safeH,
    )
}

fun hitTestOrbRadialFanSlot(
    fanLayout: OrbRadialFanLayout,
    fingerPx: Offset,
): RadialArcSlot? {
    if (!fanLayout.isFlippedDownward) {
        return hitTestRadialSlot(fanLayout.arcLayout, fingerPx)
    }
    val mirroredFinger = Offset(
        x = fingerPx.x,
        y = fanLayout.screenHeightPx - fingerPx.y,
    )
    val matched = hitTestRadialSlot(fanLayout.unflippedLayout, mirroredFinger) ?: return null
    return fanLayout.arcLayout.slots.firstOrNull { it.entryId == matched.entryId }
}

/**
 * Renders the magnifying glass (blue orb) and musical note (amber-green Spotify orb)
 * using the exact same stroke weight ratio so both home orbs match visually.
 */
@Composable
fun MiniOrbMatchedIcon(
    icon: MiniOrbIcon,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 22.dp,
    contentDescription: String? = null,
    showBackdropShadow: Boolean = true,
    backdropShadowColor: Color = Color.Black.copy(alpha = 0.34f),
) {
    if (icon == MiniOrbIcon.NONE) return
    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(
        modifier = semanticsModifier.size(iconSize),
    ) {
        val s = size.minDimension
        val strokePx = s * (2.3f / 22f)
        if (showBackdropShadow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        backdropShadowColor,
                        Color.Transparent,
                    ),
                    center = center,
                    radius = s * 0.72f,
                ),
                radius = s * 0.72f,
                center = center,
            )
        }
        when (icon) {
            MiniOrbIcon.SEARCH -> {
                val circleCenter = Offset(s * 0.44f, s * 0.44f)
                val circleRadius = s * 0.255f
                val diag = 0.70710677f
                val handleStart = Offset(
                    x = circleCenter.x + circleRadius * diag,
                    y = circleCenter.y + circleRadius * diag,
                )
                val handleEnd = Offset(s * 0.80f, s * 0.80f)
                drawCircle(
                    color = tint,
                    radius = circleRadius,
                    center = circleCenter,
                    style = Stroke(width = strokePx),
                )
                drawLine(
                    color = tint,
                    start = handleStart,
                    end = handleEnd,
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }

            MiniOrbIcon.MUSIC_NOTE -> {
                val noteHeadPivot = Offset(s * 0.37f, s * 0.70f)
                rotate(degrees = -18f, pivot = noteHeadPivot) {
                    drawOval(
                        color = tint,
                        topLeft = Offset(s * 0.21f, s * 0.58f),
                        size = Size(width = s * 0.32f, height = s * 0.24f),
                    )
                }
                val stemX = s * 0.50f
                val stemTopY = s * 0.20f
                val stemBottomY = s * 0.67f
                drawLine(
                    color = tint,
                    start = Offset(stemX, stemBottomY),
                    end = Offset(stemX, stemTopY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
                val flagPath = Path().apply {
                    moveTo(stemX, stemTopY)
                    cubicTo(
                        s * 0.64f,
                        s * 0.22f,
                        s * 0.77f,
                        s * 0.30f,
                        s * 0.74f,
                        s * 0.45f,
                    )
                }
                drawPath(
                    path = flagPath,
                    color = tint,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            MiniOrbIcon.NONE -> Unit
        }
    }
}

/**
 * Reusable standalone secondary glass orb (46.dp by default) with continuous swirling
 * volumetric smoke sharing [drawOrbRotatingSmoke] and an optional stroke-matched icon.
 */
@Composable
fun MiniGlassSmokeOrb(
    modifier: Modifier = Modifier,
    size: Dp = SECONDARY_ORB_SIZE_DP,
    smokeColor: Color = VeilMiniOrbBlueSmokeCore,
    glassTint: Color = VeilMiniOrbBlueGlassTint,
    smokeIntensity: Float = 0.88f,
    rotationDurationMs: Int = 8_200,
    icon: MiniOrbIcon = MiniOrbIcon.NONE,
    iconTint: Color = Color.White,
    iconSize: Dp = 22.dp,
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
        if (icon != MiniOrbIcon.NONE) {
            MiniOrbMatchedIcon(
                icon = icon,
                tint = iconTint,
                iconSize = iconSize,
                backdropShadowColor = if (smokeColor == VeilOrbAmberGreenSmokeCore) {
                    VeilOrbAmberGreenSmokeShadow.copy(alpha = 0.52f)
                } else {
                    smokePalette.shadowColor.copy(alpha = 0.44f)
                },
                modifier = Modifier.graphicsLayer {
                    scaleX = visualScale
                    scaleY = visualScale
                },
            )
        }
    }
}

/**
 * Amber-green Spotify smoke orb matching the blue Quick Search orb diameter (46.dp) and
 * icon stroke weight, mirroring [DualActionButton]'s exact interaction model:
 * - Single tap (`1-TAP`), optional double-tap (`2-TAP`), and 4-way swipe (`UP`/`LEFT`/`DOWN`/`RIGHT`).
 * - Long-press (`ORB_RADIAL_HOLD_TIMEOUT_MS` = 260ms) opens the radial fan (Settings + 6 playlists)
 *   with the same [ActionButtonHapticController] impulses as the main Veil Orb.
 * - Explicit Move mode (`isMoveMode`) toggled from Orb Settings / Options (no long-press-to-move).
 */
@Composable
fun SpotifySmokeOrb(
    isRadialMenuOpen: Boolean,
    hasDoubleTapAction: Boolean,
    isMoveMode: Boolean = false,
    hapticFeedbackEnabled: Boolean = true,
    sharedHapticController: ActionButtonHapticController? = null,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onSwipeUp: () -> Unit = {},
    onSwipeLeft: () -> Unit = {},
    onSwipeDown: () -> Unit = {},
    onSwipeRight: () -> Unit = {},
    onRadialStart: (originInRootPx: Offset) -> Unit,
    onRadialMove: (pointerInRootPx: Offset) -> Unit,
    onRadialEnd: (committed: Boolean) -> Unit,
    onRepositionDeltaOffsetPx: (Offset) -> Unit = {},
    onRepositionDraggingChanged: (Boolean) -> Unit = {},
    onRepositionDragEnd: () -> Unit = {},
    onConfirmMoveMode: () -> Unit = {},
    modifier: Modifier = Modifier,
    size: Dp = SECONDARY_ORB_SIZE_DP,
) {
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

    val swipeThresholdPx = with(density) { ORB_SWIPE_THRESHOLD_DP.toPx() }
    val maxVisualPullPx = with(density) { ORB_MAX_VISUAL_PULL_DP.toPx() }
    val swipeFullChargePx = with(density) { ORB_SWIPE_FULL_CHARGE_DP.toPx() }

    val visualOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var armedDirection by remember { mutableStateOf(ActionButtonDirection.NONE) }
    var isSwiping by remember { mutableStateOf(false) }
    var isRepositionDragging by remember { mutableStateOf(false) }
    var isRadialActive by remember { mutableStateOf(false) }
    var orbCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val latestTap by rememberUpdatedState(onTap)
    val latestDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestHasDoubleTap by rememberUpdatedState(hasDoubleTapAction)
    val latestSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val latestSwipeDown by rememberUpdatedState(onSwipeDown)
    val latestSwipeRight by rememberUpdatedState(onSwipeRight)
    val latestIsRadialMenuOpen by rememberUpdatedState(isRadialMenuOpen)
    val latestRadialStart by rememberUpdatedState(onRadialStart)
    val latestRadialMove by rememberUpdatedState(onRadialMove)
    val latestRadialEnd by rememberUpdatedState(onRadialEnd)
    val latestRepositionDeltaOffsetPx by rememberUpdatedState(onRepositionDeltaOffsetPx)
    val latestRepositionDraggingChanged by rememberUpdatedState(onRepositionDraggingChanged)
    val latestRepositionDragEnd by rememberUpdatedState(onRepositionDragEnd)
    val latestConfirmMoveMode by rememberUpdatedState(onConfirmMoveMode)
    val latestHapticEnabled by rememberUpdatedState(hapticFeedbackEnabled)

    val description = stringResource(R.string.cd_bedtime_spotify_button)
    val isSwipeArmed = armedDirection != ActionButtonDirection.NONE
    val isActive = isRadialMenuOpen || isRadialActive || isSwiping || isSwipeArmed || isMoveMode || isRepositionDragging

    val visualScale by animateFloatAsState(
        targetValue = when {
            isMoveMode -> 1.08f
            isRadialMenuOpen || isRadialActive -> 0.94f
            isSwiping || isSwipeArmed -> 0.93f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "spotify_smoke_orb_scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .onGloballyPositioned { coords ->
                orbCoords = coords
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                semanticsOnClick(label = description) {
                    latestTap()
                    true
                }
            }
            .pointerInput(isMoveMode) {
                if (isMoveMode) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchSlop = viewConfiguration.touchSlop
                        var totalDrag = Offset.Zero
                        var moved = false
                        var lastRootPos = orbCoords?.takeIf { it.isAttached }?.localToRoot(down.position)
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
                                    totalDrag += delta
                                    if (!moved && hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                        moved = true
                                        isRepositionDragging = true
                                        latestRepositionDraggingChanged(true)
                                    }
                                    if (moved) {
                                        latestRepositionDeltaOffsetPx(delta)
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            if (moved) {
                                latestRepositionDraggingChanged(false)
                            }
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
                    // Exclusively claim Spotify Orb touches so single/double taps and swipes never leak to Home.
                    down.consume()
                    var totalDrag = Offset.Zero
                    var movedPastSlop = false
                    var releasedEarly = false
                    var firstUpTimeMs = down.uptimeMillis
                    val touchSlop = viewConfiguration.touchSlop
                    val radialHoldTimeoutMs = ORB_RADIAL_HOLD_TIMEOUT_MS

                    val earlyOutcome = withTimeoutOrNull(radialHoldTimeoutMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val releaseDelta = change.positionChange()
                                if (releaseDelta != Offset.Zero) {
                                    totalDrag += releaseDelta
                                }
                                change.consume()
                                if (hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                    movedPastSlop = true
                                } else {
                                    releasedEarly = true
                                    firstUpTimeMs = change.uptimeMillis
                                }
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
                        if (latestIsRadialMenuOpen) {
                            hapticController.triggerReleaseSnap(
                                enabled = latestHapticEnabled,
                                forceCharged = false,
                            )
                            latestRadialEnd(false)
                            return@awaitEachGesture
                        }
                        if (!latestHasDoubleTap) {
                            hapticController.triggerReleaseSnap(
                                enabled = latestHapticEnabled,
                                forceCharged = false,
                            )
                            latestTap()
                            return@awaitEachGesture
                        }

                        // 2-Tap is assigned -> match DualActionButton double-tap timing, scoped to the Orb.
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
                        // Press & Hold (>260ms) -> open radial fan matching the main Veil Orb.
                        isRadialActive = true
                        armedDirection = ActionButtonDirection.NONE
                        scope.launch { visualOffset.snapTo(Offset.Zero) }
                        hapticController.triggerLongPressActivate(enabled = latestHapticEnabled)
                        val originRoot = orbCoords?.let { coords ->
                            if (coords.isAttached) coords.boundsInRoot().center else null
                        } ?: Offset.Zero
                        latestRadialStart(originRoot)

                        var committed = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val rootPos = orbCoords?.let { coords ->
                                        if (coords.isAttached) coords.localToRoot(change.position) else null
                                    } ?: change.position
                                    latestRadialMove(rootPos)
                                    change.consume()
                                    committed = true
                                    break
                                }
                                val rootPos = orbCoords?.let { coords ->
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

                    // Finger moved beyond touchSlop before long-press -> 4-way swipe gesture matching DualActionButton.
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
                        val nextDirection = resolveOrbSwipeDirection(
                            drag = currentDrag,
                            thresholdPx = swipeThresholdPx,
                        )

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
                                val releaseDelta = change.positionChange()
                                if (releaseDelta != Offset.Zero) {
                                    totalDrag += releaseDelta
                                    updateSwipeFeedback(
                                        currentDrag = totalDrag,
                                        stepDeltaPx = hypot(releaseDelta.x, releaseDelta.y),
                                    )
                                }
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
            .testTag("bedtime_spotify_button"),
    ) {
        MiniGlassSmokeOrb(
            size = size,
            smokeColor = VeilOrbAmberGreenSmokeCore,
            glassTint = VeilOrbAmberGreenGlassTint,
            smokeIntensity = if (isActive) 0.98f else 0.90f,
            rotationDurationMs = 9_000,
            icon = MiniOrbIcon.MUSIC_NOTE,
            iconTint = Color.White,
            iconSize = 22.dp,
            testTag = null,
            modifier = Modifier.graphicsLayer {
                translationX = visualOffset.value.x
                translationY = visualOffset.value.y
                scaleX = visualScale
                scaleY = visualScale
            },
        )
    }
}

/**
 * Shared parameterized 6-slot radial fan overlay reusing [computeOrbRadialFanLayout] so the
 * fan arcs upward near the bottom edge, flips downward near the top edge, and tilts away
 * from left/right screen edges with a 16.dp safe margin.
 */
@Composable
fun OrbRadialFanOverlay(
    visible: Boolean,
    originInRootPx: Offset,
    screenSizePx: Pair<Float, Float>,
    items: List<OrbRadialSlotItem>,
    activeSlotId: String?,
    isCancelled: Boolean = false,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    surfaceOpacity: Float = 0.85f,
    onSelectItem: (OrbRadialSlotItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val sleepPalette = remember(wallpaperPrimaryColor) {
        resolveBedtimeSleepTintPalette(wallpaperPrimaryColor)
    }
    val adaptiveContrast = LocalAdaptiveContrast.current
    val radialVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            componentKey = VeilComponentKeys.RADIAL_FAN,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val resolvedOpacity = resolveUnifiedSurfaceOpacity(surfaceOpacity, adaptiveContrast)
    val surfacePalette = remember(resolvedOpacity) {
        resolveUnifiedObsidianSurfacePalette(opacity = resolvedOpacity)
    }

    val entryIds = remember(items) { items.map { it.slotId } }
    val fanLayout = remember(originInRootPx, screenSizePx, density.density, entryIds, safeInsets) {
        computeOrbRadialFanLayout(
            originPx = originInRootPx,
            screenWidthPx = screenSizePx.first,
            screenHeightPx = screenSizePx.second,
            density = density.density,
            entryIds = entryIds,
            safeInsets = safeInsets,
            minSafeMarginDp = ORB_SAFE_EDGE_MARGIN_DP,
        )
    }
    val layout = fanLayout.arcLayout
    val activeSlot = remember(layout, activeSlotId, isCancelled) {
        if (isCancelled) null else layout.slots.firstOrNull { it.entryId == activeSlotId }
    }
    val activeItem = remember(items, activeSlotId, isCancelled) {
        if (isCancelled) null else items.firstOrNull { it.slotId == activeSlotId }
    }
    val playlistOrbStyles = remember(items) {
        buildMap {
            items.forEach { item ->
                if (item is OrbRadialSlotItem.PlaylistSlot) {
                    val playlist = item.playlist
                    put(
                        item.slotId,
                        if (playlist != null) {
                            OrbCategoryIconMapper.resolveSpotifyPlaylist(playlist)
                        } else {
                            OrbCategoryIconMapper.generalMusicStyle
                        },
                    )
                }
            }
        }
    }
    val activeIsOrbNode = activeItem is OrbRadialSlotItem.PlaylistSlot ||
        activeItem is OrbRadialSlotItem.SettingsSlot
    val activeAccentColor = remember(activeItem, playlistOrbStyles, sleepPalette.iconColor) {
        when (activeItem) {
            is OrbRadialSlotItem.SettingsSlot -> VeilMiniOrbBlueGlassTint
            is OrbRadialSlotItem.PlaylistSlot ->
                playlistOrbStyles[activeItem.slotId]?.primaryColor
                    ?: OrbCategoryIconMapper.generalMusicStyle.primaryColor
            else -> sleepPalette.iconColor
        }
    }

    BackHandler(enabled = visible) {
        onDismiss()
    }

    val spotlightAlpha by animateFloatAsState(
        targetValue = if (activeSlot != null) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "orb_radial_spotlight_alpha",
    )
    val animatedBeamX by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.x ?: originInRootPx.x,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "orb_radial_beam_x",
    )
    val animatedBeamY by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.y ?: originInRootPx.y,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "orb_radial_beam_y",
    )
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f) }

    AnimatedVisibility(
        visible = visible && originInRootPx != Offset.Zero,
        enter = fadeIn(animationSpec = tween(150)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = tween(170),
        ),
        exit = fadeOut(animationSpec = tween(130)) + scaleOut(
            targetScale = 0.90f,
            animationSpec = tween(130),
        ),
        modifier = modifier
            .fillMaxSize()
            .testTag("bedtime_spotify_radial_overlay"),
    ) {
        val isForegroundInteractive by rememberIsForegroundInteractive()
        val shimmerAngleState: State<Float>
        val shimmerPulseState: State<Float>
        if (isForegroundInteractive) {
            val shimmerTransition = rememberInfiniteTransition(label = "orb_radial_shimmer")
            shimmerAngleState = shimmerTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "orb_radial_shimmer_rotation",
            )
            shimmerPulseState = shimmerTransition.animateFloat(
                initialValue = 0.86f,
                targetValue = 1.14f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1050, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "orb_radial_shimmer_pulse",
            )
        } else {
            shimmerAngleState = remember { mutableFloatStateOf(0f) }
            shimmerPulseState = remember { mutableFloatStateOf(1f) }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // 1) Frosted radial scrim + spotlight beam matching the orange orb fan
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = layout.originPx
                val shimmerAngle = shimmerAngleState.value
                val shimmerPulse = shimmerPulseState.value

                val outerBackdropRadius = layout.radiusPx + 84.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            surfacePalette.cardColor.copy(alpha = 0.48f),
                            sleepPalette.glowColor.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = outerBackdropRadius,
                    ),
                    radius = outerBackdropRadius,
                    center = origin,
                )

                val innerOrbRadius = 96.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            sleepPalette.iconColor.copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.04f),
                        ),
                        center = origin,
                        radius = innerOrbRadius,
                    ),
                    radius = innerOrbRadius,
                    center = origin,
                )
                drawCircle(
                    color = sleepPalette.ringBorderColor,
                    radius = innerOrbRadius,
                    center = origin,
                    style = Stroke(width = 0.9.dp.toPx()),
                )

                if (spotlightAlpha > 0.02f) {
                    val beamTip = Offset(animatedBeamX, animatedBeamY)
                    val vec = beamTip - origin
                    val beamLen = hypot(vec.x, vec.y)
                    if (beamLen > 8f) {
                        val dirX = vec.x / beamLen
                        val dirY = vec.y / beamLen
                        val perpX = -dirY
                        val perpY = dirX

                        val baseHalfWidth = 10.dp.toPx()
                        val endHalfWidth = 31.dp.toPx()
                        val startLeft = Offset(origin.x + perpX * baseHalfWidth, origin.y + perpY * baseHalfWidth)
                        val startRight = Offset(origin.x - perpX * baseHalfWidth, origin.y - perpY * baseHalfWidth)
                        val endLeft = Offset(beamTip.x + perpX * endHalfWidth, beamTip.y + perpY * endHalfWidth)
                        val endRight = Offset(beamTip.x - perpX * endHalfWidth, beamTip.y - perpY * endHalfWidth)

                        val conePath = Path().apply {
                            moveTo(startLeft.x, startLeft.y)
                            lineTo(endLeft.x, endLeft.y)
                            lineTo(endRight.x, endRight.y)
                            lineTo(startRight.x, startRight.y)
                            close()
                        }
                        drawPath(
                            path = conePath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    activeAccentColor.copy(alpha = 0.05f * spotlightAlpha),
                                    activeAccentColor.copy(alpha = 0.18f * spotlightAlpha),
                                    activeAccentColor.copy(alpha = 0.30f * spotlightAlpha),
                                ),
                                start = origin,
                                end = beamTip,
                            ),
                        )

                        val dashStart = Offset(
                            origin.x + dirX * 30.dp.toPx(),
                            origin.y + dirY * 30.dp.toPx(),
                        )
                        val dashEnd = Offset(
                            beamTip.x - dirX * 33.dp.toPx(),
                            beamTip.y - dirY * 33.dp.toPx(),
                        )
                        if (hypot(dashEnd.x - dashStart.x, dashEnd.y - dashStart.y) > 8f) {
                            drawLine(
                                color = activeAccentColor.copy(alpha = 0.72f * spotlightAlpha),
                                start = dashStart,
                                end = dashEnd,
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = dashEffect,
                                cap = StrokeCap.Round,
                            )
                        }

                        val bloomRadius = 52.dp.toPx() * shimmerPulse
                        if (activeIsOrbNode) {
                            // Soft category-colored bloom behind selected GlassOrbIcon (no white ring)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        activeAccentColor.copy(alpha = 0.32f * spotlightAlpha),
                                        activeAccentColor.copy(alpha = 0.14f * spotlightAlpha),
                                        Color.Transparent,
                                    ),
                                    center = beamTip,
                                    radius = bloomRadius,
                                ),
                                radius = bloomRadius,
                                center = beamTip,
                            )
                        } else {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.48f * spotlightAlpha),
                                        sleepPalette.iconColor.copy(alpha = 0.24f * spotlightAlpha),
                                        Color.Transparent,
                                    ),
                                    center = beamTip,
                                    radius = bloomRadius,
                                ),
                                radius = bloomRadius,
                                center = beamTip,
                            )

                            val haloRadius = 31.dp.toPx()
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.90f * spotlightAlpha),
                                        sleepPalette.iconColor.copy(alpha = 0.72f * spotlightAlpha),
                                    ),
                                    center = beamTip,
                                    radius = haloRadius,
                                ),
                                radius = haloRadius,
                                center = beamTip,
                            )

                            rotate(degrees = shimmerAngle, pivot = beamTip) {
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.98f * spotlightAlpha),
                                            sleepPalette.iconColor.copy(alpha = 0.85f * spotlightAlpha),
                                            Color.White.copy(alpha = 0.45f * spotlightAlpha),
                                            Color.White.copy(alpha = 0.98f * spotlightAlpha),
                                        ),
                                        center = beamTip,
                                    ),
                                    radius = haloRadius,
                                    center = beamTip,
                                    style = Stroke(width = 2.4.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }

            // 2) Parameterized 6 arc pills (apps or Spotify playlists)
            val iconBoxPx = with(density) { 48.dp.roundToPx() }
            val pillExtraHalfPx = with(density) { 24.dp.roundToPx() }
            layout.slots.forEachIndexed { idx, slot ->
                val item = items.firstOrNull { it.slotId == slot.entryId } ?: return@forEachIndexed
                val isTargeted = slot.entryId == activeSlotId && !isCancelled
                val isOrbNode = item is OrbRadialSlotItem.PlaylistSlot ||
                    item is OrbRadialSlotItem.SettingsSlot
                val itemScale by animateFloatAsState(
                    targetValue = if (isTargeted && !isOrbNode) 1.28f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "orb_radial_item_scale_${item.slotId}",
                )
                val itemAlpha by animateFloatAsState(
                    targetValue = when {
                        isCancelled -> 0.50f
                        isOrbNode && !item.isConfigured -> 0.56f
                        else -> 1.0f
                    },
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "orb_radial_item_alpha_${item.slotId}",
                )
                val slotX = (slot.centerPx.x - iconBoxPx / 2f).roundToInt() - pillExtraHalfPx
                val slotY = (slot.centerPx.y - iconBoxPx / 2f).roundToInt()
                val slotOrbStyle = if (item is OrbRadialSlotItem.PlaylistSlot) {
                    playlistOrbStyles[item.slotId] ?: OrbCategoryIconMapper.generalMusicStyle
                } else {
                    null
                }
                val labelBorderColor = when {
                    slotOrbStyle != null && item.isConfigured -> slotOrbStyle.primaryColor.copy(alpha = 0.42f)
                    item.isConfigured -> sleepPalette.ringBorderColor
                    else -> sleepPalette.ringBorderColor.copy(alpha = 0.40f)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset { IntOffset(x = slotX, y = slotY) }
                        .width(96.dp)
                        .graphicsLayer {
                            scaleX = itemScale
                            scaleY = itemScale
                            alpha = itemAlpha
                        },
                ) {
                    val slotTestTag = when (item) {
                        is OrbRadialSlotItem.SettingsSlot -> "bedtime_spotify_fan_settings"
                        is OrbRadialSlotItem.PlaylistSlot -> "bedtime_spotify_fan_playlist_${item.slotIndex}"
                        is OrbRadialSlotItem.AppSlot -> "bedtime_spotify_fan_app_$idx"
                    }
                    val slotModifier = if (isOrbNode) {
                        Modifier
                            .size(48.dp)
                            .clickable { onSelectItem(item) }
                            .testTag(slotTestTag)
                    } else {
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isTargeted -> Color.Transparent
                                    item.isConfigured -> sleepPalette.containerFillColor
                                    else -> VeilPopupBase.copy(alpha = 0.56f)
                                },
                            )
                            .border(
                                width = if (item.isDefault) 1.5.dp else 1.dp,
                                color = when {
                                    isTargeted -> Color.Transparent
                                    item.isDefault -> sleepPalette.activeRingColor
                                    item.isConfigured -> sleepPalette.ringBorderColor
                                    else -> sleepPalette.ringBorderColor.copy(alpha = 0.45f)
                                },
                                shape = CircleShape,
                            )
                            .clickable { onSelectItem(item) }
                            .testTag(slotTestTag)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = slotModifier,
                    ) {
                        when (item) {
                            is OrbRadialSlotItem.SettingsSlot -> {
                                GlassOrbIcon(
                                    icon = Icons.Outlined.Settings,
                                    primaryColor = VeilMiniOrbBlueGlassTint,
                                    secondaryColor = VeilSilver,
                                    size = 48.dp,
                                    isSelected = isTargeted,
                                    contentDescription = item.label,
                                    tintIcon = true,
                                )
                            }

                            is OrbRadialSlotItem.PlaylistSlot -> {
                                GlassOrbIcon(
                                    style = slotOrbStyle ?: OrbCategoryIconMapper.generalMusicStyle,
                                    size = 48.dp,
                                    isSelected = isTargeted,
                                    contentDescription = item.label,
                                )
                            }

                            is OrbRadialSlotItem.AppSlot -> {
                                val app = item.app
                                if (app != null) {
                                    MonochromeAppIcon(
                                        app = app,
                                        size = 26.dp,
                                        tint = if (isTargeted) Color(0xFF10151E) else Color.White,
                                        showGlassBackdrop = false,
                                    )
                                }
                            }
                        }
                        if (item.isDefault && !isTargeted) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(slotOrbStyle?.primaryColor ?: sleepPalette.iconColor),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = Color(0xFF10151E),
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }
                    }
                    if (!isTargeted) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VeilPopupBase.copy(alpha = if (item.isConfigured) 0.78f else 0.56f),
                            border = BorderStroke(0.5.dp, labelBorderColor),
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isConfigured) VeilSilver else VeilSilver.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // 3) Cancel cue pill or spotlight title + caption placed cleanly inside safe bounds
            if (isCancelled) {
                val cancelPillWidthDp = 176.dp
                val cancelPillWidthPx = with(density) { cancelPillWidthDp.toPx() }
                val cancelPillHeightPx = with(density) { 40.dp.toPx() }
                val safePadPx = with(density) { 12.dp.toPx() }
                val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
                val rightSafeX = (screenSizePx.first - cancelPillWidthPx - maxOf(safePadPx, safeInsets.rightPx + safePadPx))
                    .coerceAtLeast(leftSafeX)
                val topSafeY = maxOf(with(density) { 20.dp.toPx() }, safeInsets.topPx + safePadPx)
                val bottomSafeY = (screenSizePx.second - safeInsets.bottomPx - cancelPillHeightPx - safePadPx)
                    .coerceAtLeast(topSafeY)
                val pillX = (layout.originPx.x - cancelPillWidthPx * 0.5f).coerceIn(leftSafeX, rightSafeX)
                val candidateAboveY = layout.originPx.y - with(density) { 88.dp.toPx() } - cancelPillHeightPx
                val pillY = if (fanLayout.isFlippedDownward && candidateAboveY < topSafeY) {
                    (layout.originPx.y + with(density) { 88.dp.toPx() }).coerceIn(topSafeY, bottomSafeY)
                } else {
                    candidateAboveY.coerceIn(topSafeY, bottomSafeY)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .offset { IntOffset(pillX.roundToInt(), pillY.roundToInt()) }
                        .width(cancelPillWidthDp)
                        .veilSurface(
                            tier = VeilSurfaceTier.OVERLAY,
                            componentKey = VeilComponentKeys.RADIAL_FAN,
                            shape = RoundedCornerShape(50),
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                        .testTag("bedtime_spotify_radial_cancel_banner"),
                ) {
                    Text(
                        text = stringResource(R.string.radial_menu_release_to_cancel),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        color = radialVisuals.effectiveContentColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            } else if (activeSlot != null && activeItem != null) {
                val targetTitle = activeItem.label.uppercase()
                val targetCaption = when {
                    activeItem is OrbRadialSlotItem.SettingsSlot -> {
                        stringResource(R.string.bedtime_spotify_radial_settings_menu_hint)
                    }
                    activeItem.isConfigured -> {
                        stringResource(R.string.bedtime_spotify_radial_play_hint)
                    }
                    else -> {
                        stringResource(R.string.bedtime_spotify_radial_settings_hint)
                    }
                }
                val labelBoxWidthDp = 196.dp
                val labelWidthPx = with(density) { labelBoxWidthDp.toPx() }
                val labelHeightPx = with(density) { 54.dp.toPx() }
                val safePadPx = with(density) { ORB_SAFE_EDGE_MARGIN_DP.dp.toPx() }
                val minY = maxOf(safeInsets.topPx + safePadPx, with(density) { 48.dp.toPx() })
                val maxY = (screenSizePx.second - safeInsets.bottomPx - safePadPx - labelHeightPx)
                    .coerceAtLeast(minY)
                val aboveOffsetPx = with(density) { 46.dp.toPx() }
                val belowOffsetPx = with(density) { 44.dp.toPx() }
                val labelX = (animatedBeamX - labelWidthPx / 2f)
                    .coerceIn(
                        safePadPx + safeInsets.leftPx,
                        (screenSizePx.first - safeInsets.rightPx - labelWidthPx - safePadPx)
                            .coerceAtLeast(safePadPx + safeInsets.leftPx),
                    )
                val candidateAboveY = animatedBeamY - aboveOffsetPx - labelHeightPx
                val labelY = if (fanLayout.isFlippedDownward && candidateAboveY < minY) {
                    (animatedBeamY + belowOffsetPx).coerceIn(minY, maxY)
                } else {
                    candidateAboveY.coerceIn(minY, maxY)
                }

                val titleShadow = resolveSmartDesktopTextShadow(Color.White)
                val captionColor = Color.White
                val captionShadow = resolveSmartDesktopTextShadow(captionColor)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset { IntOffset(labelX.roundToInt(), labelY.roundToInt()) }
                        .size(width = labelBoxWidthDp, height = 54.dp)
                        .testTag("bedtime_spotify_spotlight_caption"),
                ) {
                    Text(
                        text = targetTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            letterSpacing = 1.sp,
                            shadow = titleShadow,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = targetCaption,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.5.sp,
                            shadow = captionShadow,
                        ),
                        color = captionColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
