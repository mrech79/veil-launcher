package com.example.ui.theme

import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Glass container primitive powered by [LocalVeilTheme] and [Modifier.veilSurface].
 * Provides consistent default padding and `onSurface` content color.
 */
@Composable
fun VeilCard(
    modifier: Modifier = Modifier,
    tier: VeilSurfaceTier = VeilSurfaceTier.ELEVATED,
    componentKey: String? = null,
    shape: Shape? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalVeilTheme.current
    val haptic = LocalHapticFeedback.current
    val resolvedShape = shape ?: theme.shape.shapeForTier(tier)
    val visuals = remember(theme, tier, componentKey, wallpaperLuminance, isAdaptiveNightActive) {
        resolveVeilSurfaceVisuals(
            theme = theme,
            tier = tier,
            componentKey = componentKey,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) theme.motion.pressScale else 1f,
        animationSpec = theme.motion.snappy.toAnimationSpec(),
        label = "veil_card_press_scale",
    )

    val cardModifier = modifier
        .graphicsLayer {
            if (onClick != null) {
                scaleX = scale
                scaleY = scale
            }
        }
        .veilSurface(
            tier = tier,
            componentKey = componentKey,
            shape = resolvedShape,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
        .let { base ->
            if (onClick != null) {
                base
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        role = Role.Button,
                    ) {
                        if (theme.motion.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onClick()
                    }
            } else {
                base
            }
        }

    CompositionLocalProvider(LocalContentColor provides visuals.effectiveContentColor) {
        Column(
            modifier = cardModifier.padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Pill-shaped interactive button with tactile press-scale feedback (`theme.motion.pressScale` +
 * `snappy` spring) and optional haptic feedback when `theme.motion.hapticsEnabled` is true.
 */
@Composable
fun VeilPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    tier: VeilSurfaceTier = VeilSurfaceTier.SUBTLE,
    componentKey: String? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val theme = LocalVeilTheme.current
    val haptic = LocalHapticFeedback.current
    val pillShape = remember(theme.shape.pillCornerDp) {
        if (theme.shape.pillCornerDp >= 999f) {
            CircleShape
        } else {
            RoundedCornerShape(theme.shape.pillCornerDp.coerceAtLeast(0f).dp)
        }
    }
    val visuals = remember(theme, tier, componentKey, wallpaperLuminance, isAdaptiveNightActive) {
        resolveVeilSurfaceVisuals(
            theme = theme,
            tier = tier,
            componentKey = componentKey,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
    }
    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) theme.motion.pressScale else 1f,
        animationSpec = theme.motion.snappy.toAnimationSpec(),
        label = "veil_pill_button_scale",
    )

    val accentOverlayAlpha by animateFloatAsState(
        targetValue = if (selected) 0.26f else 0f,
        animationSpec = theme.motion.fluid.toAnimationSpec(),
        label = "veil_pill_button_selected_alpha",
    )

    val contentColor = if (selected) {
        lerp(visuals.effectiveContentColor, Color.White, 0.25f)
    } else {
        visuals.effectiveContentColor
    }.copy(alpha = if (enabled) 1f else 0.5f)

    val borderModifier = if (selected) {
        Modifier.border(
            width = 1.25.dp,
            color = primaryAccent.copy(alpha = 0.78f),
            shape = pillShape,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.56f
            }
            .veilSurface(
                tier = tier,
                componentKey = componentKey,
                shape = pillShape,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
            )
            .then(borderModifier)
            .background(primaryAccent.copy(alpha = accentOverlayAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                role = Role.Button,
            ) {
                if (theme.motion.hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                Row(
                    modifier = Modifier.padding(contentPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

/**
 * Custom-styled toggle switch with themed glass/accent track, crisp thumb contrast, and smooth
 * `fluid` spring transition.
 */
@Composable
fun VeilSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
) {
    val theme = LocalVeilTheme.current
    val haptic = LocalHapticFeedback.current
    val visuals = remember(theme, wallpaperLuminance, isAdaptiveNightActive) {
        resolveVeilSurfaceVisuals(
            theme = theme,
            tier = VeilSurfaceTier.SUBTLE,
            componentKey = null,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
    }

    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val secondaryAccent = Color(theme.secondaryAccentArgb.toInt()).copy(alpha = 1f)
    val onSurface = visuals.effectiveContentColor

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = theme.motion.fluid.toAnimationSpec(),
        label = "veil_switch_thumb_progress",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1.08f else 1f,
        animationSpec = theme.motion.snappy.toAnimationSpec(),
        label = "veil_switch_thumb_scale",
    )
    val trackAccentColor by animateColorAsState(
        targetValue = if (checked) {
            primaryAccent.copy(alpha = if (enabled) 0.78f else 0.40f)
        } else {
            Color.Transparent
        },
        animationSpec = theme.motion.fluid.toAnimationSpec(),
        label = "veil_switch_track_accent",
    )
    val trackBorderColor by animateColorAsState(
        targetValue = if (checked) {
            lerp(primaryAccent, Color.White, 0.30f).copy(alpha = if (enabled) 0.85f else 0.45f)
        } else {
            visuals.borderHighlightColor.copy(alpha = if (enabled) visuals.borderHighlightColor.alpha else 0.25f)
        },
        animationSpec = theme.motion.fluid.toAnimationSpec(),
        label = "veil_switch_track_border",
    )

    val thumbColor = remember(checked, primaryAccent, onSurface) {
        if (checked) {
            if (primaryAccent.luminance() > 0.58f) Color(0xFF09111B) else Color.White
        } else {
            if (onSurface.luminance() > 0.55f) Color(0xFFF5F8FD) else Color(0xFF1A2230)
        }
    }
    val thumbBorderColor = if (checked) {
        lerp(secondaryAccent, Color.White, 0.45f).copy(alpha = 0.70f)
    } else {
        visuals.borderHighlightColor
    }

    val trackWidthDp = 52.dp
    val trackHeightDp = 30.dp
    val thumbSizeDp = 22.dp
    val thumbTravelPx = with(LocalDensity.current) { (trackWidthDp - thumbSizeDp - 8.dp).toPx() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
            ) { next ->
                if (theme.motion.hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onCheckedChange(next)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(trackWidthDp)
                .height(trackHeightDp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.52f }
                .veilSurface(
                    tier = VeilSurfaceTier.SUBTLE,
                    shape = CircleShape,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                )
                .background(trackAccentColor, CircleShape)
                .border(1.dp, trackBorderColor, CircleShape)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = (thumbProgress * thumbTravelPx).roundToInt(), y = 0) }
                    .size(thumbSizeDp)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .clip(CircleShape)
                    .background(thumbColor, CircleShape)
                    .border(0.9.dp, thumbBorderColor, CircleShape),
            )
        }
    }
}

/**
 * Custom-styled slider with themed active/inactive glass track and tactile thumb.
 */
@Composable
fun VeilSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
) {
    val theme = LocalVeilTheme.current
    val haptic = LocalHapticFeedback.current

    val rangeStart = valueRange.start
    val rangeEnd = valueRange.endInclusive
    val span = (rangeEnd - rangeStart).takeIf { it > 0f } ?: 1f
    val clampedValue = value.coerceIn(rangeStart, rangeEnd)
    val rawFraction = ((clampedValue - rangeStart) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentHapticsEnabled by rememberUpdatedState(theme.motion.hapticsEnabled)

    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = theme.motion.fluid.toAnimationSpec(),
        label = "veil_slider_fraction",
    )
    val displayFraction = if (isDragging) rawFraction else animatedFraction

    val thumbScale by animateFloatAsState(
        targetValue = if (enabled && isDragging) 1.15f else 1f,
        animationSpec = theme.motion.snappy.toAnimationSpec(),
        label = "veil_slider_thumb_scale",
    )

    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val secondaryAccent = Color(theme.secondaryAccentArgb.toInt()).copy(alpha = 1f)
    val activeTrackBrush = remember(primaryAccent, secondaryAccent) {
        Brush.horizontalGradient(listOf(primaryAccent, secondaryAccent))
    }
    val thumbCoreColor = if (primaryAccent.luminance() > 0.65f) Color(0xFF0A121C) else Color.White

    val thumbDiameterDp = 22.dp
    val trackHeightDp = 8.dp

    fun snapFraction(fraction: Float): Float {
        val clamped = fraction.coerceIn(0f, 1f)
        if (steps <= 0) return clamped
        val stepCount = steps + 1
        return (clamped * stepCount).roundToInt().toFloat() / stepCount.toFloat()
    }

    fun emitFraction(fraction: Float): Float {
        val snapped = snapFraction(fraction)
        val newValue = (rangeStart + snapped * span).coerceIn(rangeStart, rangeEnd)
        currentOnValueChange(newValue)
        return snapped
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clampedValue,
                    range = valueRange,
                    steps = steps,
                )
                setProgress { target ->
                    if (!enabled) {
                        false
                    } else {
                        val targetFraction = ((target - rangeStart) / span).coerceIn(0f, 1f)
                        emitFraction(targetFraction)
                        currentOnFinished?.invoke()
                        true
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val thumbDiameterPx = with(density) { thumbDiameterDp.toPx() }
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val usableWidthPx = (totalWidthPx - thumbDiameterPx).coerceAtLeast(1f)

        val gestureModifier = if (enabled) {
            Modifier.pointerInput(rangeStart, rangeEnd, steps, usableWidthPx, thumbDiameterPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isDragging = true
                    var lastSnapped = emitFraction((down.position.x - thumbDiameterPx / 2f) / usableWidthPx)
                    if (currentHapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    drag(down.id) { change ->
                        change.consume()
                        val nextSnapped = emitFraction((change.position.x - thumbDiameterPx / 2f) / usableWidthPx)
                        if (steps > 0 && nextSnapped != lastSnapped && currentHapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastSnapped = nextSnapped
                    }
                    isDragging = false
                    currentOnFinished?.invoke()
                }
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
                .then(gestureModifier),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Inactive glass track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = thumbDiameterDp / 2f)
                    .height(trackHeightDp)
                    .veilSurface(
                        tier = VeilSurfaceTier.SUBTLE,
                        shape = CircleShape,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                    ),
            ) {
                // Active accent glass fill
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction.coerceIn(0f, 1f))
                        .height(trackHeightDp)
                        .clip(CircleShape)
                        .background(activeTrackBrush),
                )
            }

            // Tactile glass-accent thumb
            val thumbOffsetPx = (displayFraction.coerceIn(0f, 1f) * usableWidthPx).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = thumbOffsetPx, y = 0) }
                    .size(thumbDiameterDp)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .clip(CircleShape)
                    .background(primaryAccent, CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(thumbCoreColor, CircleShape),
                )
            }
        }
    }
}

/**
 * Coordinates global dismissal of all open Veil menus, dialogs, pickers, and overlays
 * when the system home gesture fires (`MainActivity.onNewIntent`) or via the bottom-center
 * swipe-up fallback near the navigation bar.
 */
class VeilMenuDismissController(
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val dismissCooldownMs: Long = DEFAULT_DISMISS_COOLDOWN_MS,
) {
    private val _dismissAllEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val dismissAllEvents: SharedFlow<Unit> = _dismissAllEvents.asSharedFlow()

    private val activeOverlayCount = AtomicInteger(0)
    private val lastDismissAllElapsedMs = AtomicLong(Long.MIN_VALUE)

    fun hasActiveOverlays(): Boolean = activeOverlayCount.get() > 0

    /**
     * Returns true while a recently dispatched [dismissAll] close transition is still settling,
     * allowing callers such as `MainActivity.onNewIntent` to treat colliding system Home
     * gestures as idempotent no-ops instead of snapping animations or opening the drawer.
     */
    fun isDismissInFlight(): Boolean {
        val lastMs = lastDismissAllElapsedMs.get()
        if (lastMs == Long.MIN_VALUE) return false
        return (nowMs() - lastMs) in 0L until dismissCooldownMs
    }

    fun registerOverlay() {
        activeOverlayCount.incrementAndGet()
        lastDismissAllElapsedMs.set(Long.MIN_VALUE)
    }

    fun unregisterOverlay() {
        activeOverlayCount.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
    }

    /**
     * Emits a global dismiss-all event at most once per active close window so back-to-back
     * swipe-up + system Home gesture triggers remain idempotent.
     *
     * @return `true` if a new dismiss-all event was emitted, `false` if a dismiss is already in flight.
     */
    fun dismissAll(): Boolean {
        val now = nowMs()
        while (true) {
            val previous = lastDismissAllElapsedMs.get()
            if (previous != Long.MIN_VALUE && (now - previous) in 0L until dismissCooldownMs) {
                return false
            }
            if (lastDismissAllElapsedMs.compareAndSet(previous, now)) {
                _dismissAllEvents.tryEmit(Unit)
                return true
            }
        }
    }

    companion object {
        const val DEFAULT_DISMISS_COOLDOWN_MS: Long = 380L
    }
}

val LocalVeilMenuDismissController = staticCompositionLocalOf<VeilMenuDismissController> {
    VeilMenuDismissController()
}

/**
 * Registers an active Veil menu/dialog/overlay with [LocalVeilMenuDismissController] and invokes
 * [onDismiss] at most once per active open session whenever a global dismiss-all event is emitted.
 */
@Composable
fun VeilDismissAllEffect(
    enabled: Boolean = true,
    onDismiss: () -> Unit,
) {
    val controller = LocalVeilMenuDismissController.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var dismissedInSession by remember(controller, enabled) { mutableStateOf(false) }
    DisposableEffect(controller, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        controller.registerOverlay()
        onDispose {
            controller.unregisterOverlay()
        }
    }
    LaunchedEffect(controller, enabled) {
        if (!enabled) return@LaunchedEffect
        controller.dismissAllEvents.collect {
            if (!dismissedInSession) {
                dismissedInSession = true
                currentOnDismiss()
            }
        }
    }
}

/**
 * Fallback bottom-center upward swipe detector near the navigation bar for full-screen overlays
 * and dialogs where the system home gesture may not dispatch `onNewIntent`.
 * Observes events in [PointerEventPass.Initial] without consuming taps or blocking system
 * navigation bar insets.
 */
fun Modifier.veilBottomHomeSwipeToDismiss(
    enabled: Boolean = true,
    onSwipeUpDismiss: () -> Unit,
): Modifier = composed {
    if (!enabled) return@composed this
    val density = LocalDensity.current
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val gestureBottomPx = WindowInsets.systemGestures.getBottom(density).toFloat()
    val fallbackZonePx = with(density) { 36.dp.toPx() }
    val extraTopAllowancePx = with(density) { 16.dp.toPx() }
    val bottomZoneHeightPx = maxOf(navBottomPx, gestureBottomPx, fallbackZonePx) + extraTopAllowancePx
    val swipeThresholdPx = with(density) { 36.dp.toPx() }
    val latestOnDismiss by rememberUpdatedState(onSwipeUpDismiss)

    this.pointerInput(bottomZoneHeightPx, swipeThresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            val widthPx = size.width.toFloat()
            val heightPx = size.height.toFloat()
            val inCenterBand = down.position.x in (widthPx * 0.18f)..(widthPx * 0.82f)
            val inBottomZone = down.position.y >= (heightPx - bottomZoneHeightPx)
            if (!inCenterBand || !inBottomZone) return@awaitEachGesture

            var totalDx = 0f
            var totalDy = 0f
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val delta = change.position - change.previousPosition
                totalDx += delta.x
                totalDy += delta.y
                val upward = -totalDy
                if (upward >= swipeThresholdPx && upward > abs(totalDx) * 1.2f) {
                    change.consume()
                    latestOnDismiss()
                    break
                }
            }
        }
    }
}

/**
 * Reusable modal dialog container using [VeilSurfaceTier.OVERLAY], shared rounded corners from
 * `theme.shape`, and `settle` entrance/exit motion from `theme.motion`.
 */
@Composable
fun VeilDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    componentKey: String? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
    properties: DialogProperties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
    ),
    contentPadding: PaddingValues = PaddingValues(24.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalVeilTheme.current
    val dismissController = LocalVeilMenuDismissController.current
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    VeilDismissAllEffect(onDismiss = onDismissRequest)

    val dialogShape = remember(theme.shape.largeCornerDp) {
        theme.shape.shapeForTier(VeilSurfaceTier.OVERLAY)
    }
    val visuals = remember(theme, componentKey, wallpaperLuminance, isAdaptiveNightActive) {
        resolveVeilSurfaceVisuals(
            theme = theme,
            tier = VeilSurfaceTier.OVERLAY,
            componentKey = componentKey,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
    }

    val visibleState = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) {
        visibleState.targetState = true
    }

    val effectiveProperties = remember(properties) {
        DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        )
    }

    val density = LocalDensity.current
    val parentTopSafeInsetDp = with(density) {
        WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .getTop(density)
            .toDp()
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = effectiveProperties,
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val win = (dialogView.parent as? DialogWindowProvider)?.window
            if (win != null) {
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                win.setGravity(Gravity.FILL)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = win.attributes
                    lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                    win.attributes = lp
                }
                @Suppress("DEPRECATION")
                win.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                win.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    win.isNavigationBarContrastEnforced = false
                }
                ViewCompat.requestApplyInsets(win.decorView)
            }
        }

        val dialogDensity = LocalDensity.current
        val dialogTopSafeInsetDp = with(dialogDensity) {
            WindowInsets.statusBars
                .union(WindowInsets.displayCutout)
                .getTop(dialogDensity)
                .toDp()
        }
        val fallbackExtraTopDp = (parentTopSafeInsetDp - dialogTopSafeInsetDp).coerceAtLeast(0.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .veilBottomHomeSwipeToDismiss(
                    onSwipeUpDismiss = {
                        dismissController.dismissAll()
                    },
                ),
        ) {
            if (effectiveProperties.dismissOnClickOutside) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { latestOnDismiss() })
                        },
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(top = fallbackExtraTopDp + 12.dp, bottom = 12.dp),
            ) {
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = fadeIn(animationSpec = theme.motion.settle.toAnimationSpec()) +
                        scaleIn(
                            initialScale = 0.92f,
                            animationSpec = theme.motion.settle.toAnimationSpec(),
                        ),
                    exit = fadeOut(animationSpec = theme.motion.settle.toAnimationSpec()) +
                        scaleOut(
                            targetScale = 0.94f,
                            animationSpec = theme.motion.settle.toAnimationSpec(),
                        ),
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides visuals.effectiveContentColor,
                        LocalTextStyle provides MaterialTheme.typography.bodyLarge,
                    ) {
                        Column(
                            modifier = modifier
                                .padding(horizontal = 24.dp)
                                .widthIn(min = 280.dp, max = 560.dp)
                                .veilSurface(
                                    tier = VeilSurfaceTier.OVERLAY,
                                    componentKey = componentKey,
                                    shape = dialogShape,
                                    wallpaperLuminance = wallpaperLuminance,
                                    isAdaptiveNightActive = isAdaptiveNightActive,
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                )
                                .padding(contentPadding),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}
