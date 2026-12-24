package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.HealthConnectAvailability
import com.example.model.HealthEdgePillDefaults
import com.example.model.HealthEdgeSide
import com.example.model.HealthMetricType
import com.example.model.HealthMetricsSnapshot
import com.example.ui.rememberIsForegroundInteractive
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val HEALTH_OPEN_REFRESH_INTERVAL_MS = 60_000L
private const val GARMIN_CONNECT_PACKAGE = "com.garmin.android.apps.connectmobile"

private val StepsEmerald = Color(0xFF22C55E)
private val HeartRed = Color(0xFFEF4444)
private val SleepIndigo = Color(0xFF818CF8)
private val CaloriesAmber = Color(0xFFF59E0B)
private val DistanceCyan = Color(0xFF38BDF8)

internal data class HealthPillDisplayMetric(
    val type: HealthMetricType,
    val primaryText: String,
    val secondaryText: String,
    val progressFraction: Float,
)

internal fun buildHealthPillDisplayMetrics(
    selectedMetricKeys: List<String>,
    snapshot: HealthMetricsSnapshot,
    stepGoal: Int,
    calorieGoal: Int,
    useImperialDistance: Boolean,
    unitStepsLabel: String,
    unitBpmLabel: String,
    unitSleepLabel: String,
    unitKcalLabel: String,
    unitKmLabel: String,
    unitMiLabel: String,
): List<HealthPillDisplayMetric> {
    val activeKeys = selectedMetricKeys
        .mapNotNull { HealthMetricType.fromKey(it) }
        .ifEmpty {
            HealthEdgePillDefaults.DEFAULT_METRICS.mapNotNull { HealthMetricType.fromKey(it) }
        }
    val intFmt = NumberFormat.getIntegerInstance(Locale.getDefault())

    return activeKeys.map { metric ->
        when (metric) {
            HealthMetricType.STEPS -> {
                val steps = snapshot.stepsToday
                val safeGoal = stepGoal.coerceAtLeast(1)
                val progress = if (steps != null) {
                    (steps.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                HealthPillDisplayMetric(
                    type = metric,
                    primaryText = steps?.let { intFmt.format(it) } ?: "--",
                    secondaryText = unitStepsLabel,
                    progressFraction = progress,
                )
            }
            HealthMetricType.HEART_RATE -> {
                val bpm = snapshot.latestHeartRateBpm
                HealthPillDisplayMetric(
                    type = metric,
                    primaryText = bpm?.toString() ?: "--",
                    secondaryText = unitBpmLabel,
                    progressFraction = 1f,
                )
            }
            HealthMetricType.SLEEP -> {
                val mins = snapshot.sleepDurationMinutes
                val primary: String
                val secondary: String
                if (mins != null) {
                    val h = mins / 60L
                    val m = mins % 60L
                    primary = "${h}h"
                    secondary = "${m}m"
                } else {
                    primary = "--"
                    secondary = unitSleepLabel
                }
                HealthPillDisplayMetric(
                    type = metric,
                    primaryText = primary,
                    secondaryText = secondary,
                    progressFraction = 1f,
                )
            }
            HealthMetricType.ACTIVE_CALORIES -> {
                val kcal = snapshot.activeCaloriesKcal
                val safeGoal = calorieGoal.coerceAtLeast(1)
                val progress = if (kcal != null) {
                    (kcal.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                HealthPillDisplayMetric(
                    type = metric,
                    primaryText = kcal?.roundToInt()?.let { intFmt.format(it) } ?: "--",
                    secondaryText = unitKcalLabel,
                    progressFraction = progress,
                )
            }
            HealthMetricType.DISTANCE -> {
                val km = snapshot.distanceKm
                val unit = if (useImperialDistance) unitMiLabel else unitKmLabel
                val primary = if (km != null) {
                    val value = if (useImperialDistance) km * 0.621371 else km
                    String.format(Locale.getDefault(), "%.1f", value)
                } else {
                    "--"
                }
                HealthPillDisplayMetric(
                    type = metric,
                    primaryText = primary,
                    secondaryText = unit,
                    progressFraction = 1f,
                )
            }
        }
    }
}

@Composable
fun HealthEdgePillOverlay(
    visible: Boolean,
    isExpanded: Boolean,
    side: String,
    offsetYFraction: Float,
    selectedMetricKeys: List<String>,
    stepGoal: Int,
    calorieGoal: Int,
    useImperialDistance: Boolean,
    healthMetrics: HealthMetricsSnapshot,
    onToggleExpanded: () -> Unit,
    onCollapse: () -> Unit,
    onPersistPosition: (side: String, offsetYFraction: Float) -> Unit,
    onConnectHealthConnect: () -> Unit,
    onOverlayBoundsChanged: (List<Rect>) -> Unit,
    onRefreshHealthMetrics: (Boolean) -> Unit = {},
    onRefreshHealthMetricsIfStale: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!visible) {
        LaunchedEffect(visible) {
            onOverlayBoundsChanged(emptyList())
        }
        return
    }

    val isForegroundInteractive by rememberIsForegroundInteractive()
    val latestOnRefreshHealthMetrics by rememberUpdatedState(onRefreshHealthMetrics)
    val latestOnRefreshHealthMetricsIfStale by rememberUpdatedState(onRefreshHealthMetricsIfStale)

    LaunchedEffect(visible, isExpanded, isForegroundInteractive) {
        if (visible && isExpanded && isForegroundInteractive) {
            latestOnRefreshHealthMetricsIfStale()
            while (true) {
                delay(HEALTH_OPEN_REFRESH_INTERVAL_MS)
                latestOnRefreshHealthMetrics(true)
            }
        }
    }

    BackHandler(enabled = isExpanded) {
        onCollapse()
    }

    val veilTheme = LocalVeilTheme.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val adaptive = LocalAdaptiveContrast.current
    val accentColor = LocalVeilAccent.current

    val pillVisuals = remember(veilTheme, adaptive) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.SUBTLE,
            componentKey = VeilComponentKeys.HEALTH_BAR,
            wallpaperLuminance = adaptive.wallpaperLuminance,
            isAdaptiveNightActive = adaptive.isOverrideActive,
        )
    }
    val surfaceLuma = remember(pillVisuals, adaptive) {
        val bgLuma = adaptive.wallpaperLuminance.coerceIn(0f, 1f)
        val baseLuma = bgLuma + (pillVisuals.baseColor.luminance() - bgLuma) * pillVisuals.baseColor.alpha
        if (pillVisuals.scrimColor.alpha > 0.001f) {
            baseLuma + (pillVisuals.scrimColor.luminance() - baseLuma) * pillVisuals.scrimColor.alpha
        } else {
            baseLuma
        }.coerceIn(0f, 1f)
    }
    val isLightSurface = !adaptive.isOverrideActive &&
        pillVisuals.effectiveContentColor.luminance() < 0.45f
    val primaryInk = remember(surfaceLuma, isLightSurface, adaptive) {
        if (adaptive.isOverrideActive) {
            Color.White
        } else {
            resolveAdaptiveColor(
                baseColor = if (isLightSurface) Color(0xFF0F172A) else VeilSilver,
                backgroundLuminance = surfaceLuma,
                adaptive = adaptive,
                allowLightSurfaceDeepening = isLightSurface,
            )
        }
    }
    val mutedInk = remember(surfaceLuma, isLightSurface, adaptive) {
        if (adaptive.isOverrideActive) {
            Color(0xFFF8FAFC).copy(alpha = 0.85f)
        } else {
            resolveAdaptiveColor(
                baseColor = if (isLightSurface) Color(0xFF475569) else VeilMutedSilver,
                backgroundLuminance = surfaceLuma,
                adaptive = adaptive,
                allowLightSurfaceDeepening = isLightSurface,
            )
        }
    }

    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val tabWidthDp = 22.dp
    val tabHeightDp = 58.dp
    val tabWidthPx = with(density) { tabWidthDp.toPx() }
    val tabHeightPx = with(density) { tabHeightDp.toPx() }
    val pillGapPx = with(density) { 8.dp.toPx() }
    val topMarginPx = statusTopPx + with(density) { 16.dp.toPx() }
    val bottomDockClearancePx = navBottomPx + with(density) { 96.dp.toPx() }

    val savedSide = if (side == HealthEdgeSide.LEFT) HealthEdgeSide.LEFT else HealthEdgeSide.RIGHT
    val savedYFraction = offsetYFraction.coerceIn(
        HealthEdgePillDefaults.MIN_OFFSET_Y_FRACTION,
        HealthEdgePillDefaults.MAX_OFFSET_Y_FRACTION,
    )

    var isDragging by remember { mutableStateOf(false) }
    var dragXOffsetPx by remember { mutableFloatStateOf(0f) }
    var dragYOffsetPx by remember { mutableFloatStateOf(0f) }
    var previewSide by remember(savedSide) { mutableStateOf(savedSide) }

    var handleBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var pillBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(isExpanded, handleBoundsInRoot, pillBoundsInRoot, visible) {
        val list = buildList {
            if (handleBoundsInRoot != Rect.Zero) add(handleBoundsInRoot)
            if (isExpanded && pillBoundsInRoot != Rect.Zero) add(pillBoundsInRoot)
        }
        onOverlayBoundsChanged(list)
    }

    val latestSavedSide by rememberUpdatedState(savedSide)
    val latestSavedYFraction by rememberUpdatedState(savedYFraction)
    val latestIsExpanded by rememberUpdatedState(isExpanded)
    val latestOnCollapse by rememberUpdatedState(onCollapse)
    val latestOnPersistPosition by rememberUpdatedState(onPersistPosition)

    val unitSteps = stringResource(R.string.health_pill_unit_steps)
    val unitBpm = stringResource(R.string.health_pill_unit_bpm)
    val unitSleep = stringResource(R.string.health_pill_unit_sleep)
    val unitKcal = stringResource(R.string.health_pill_unit_kcal)
    val unitKm = stringResource(R.string.health_pill_unit_km)
    val unitMi = stringResource(R.string.health_pill_unit_mi)

    val displayMetrics = remember(
        selectedMetricKeys,
        healthMetrics,
        stepGoal,
        calorieGoal,
        useImperialDistance,
        unitSteps,
        unitBpm,
        unitSleep,
        unitKcal,
        unitKm,
        unitMi,
    ) {
        buildHealthPillDisplayMetrics(
            selectedMetricKeys = selectedMetricKeys,
            snapshot = healthMetrics,
            stepGoal = stepGoal,
            calorieGoal = calorieGoal,
            useImperialDistance = useImperialDistance,
            unitStepsLabel = unitSteps,
            unitBpmLabel = unitBpm,
            unitSleepLabel = unitSleep,
            unitKcalLabel = unitKcal,
            unitKmLabel = unitKm,
            unitMiLabel = unitMi,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(19f),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val minYPx = topMarginPx
        val maxYPx = (containerHeightPx - bottomDockClearancePx - tabHeightPx).coerceAtLeast(minYPx)
        val travelYPx = (maxYPx - minYPx).coerceAtLeast(1f)

        val restingXPx = if (savedSide == HealthEdgeSide.LEFT) 0f else (containerWidthPx - tabWidthPx)
        val restingYPx = minYPx + travelYPx * savedYFraction

        val activeHandleXPx = if (isDragging) {
            (restingXPx + dragXOffsetPx).coerceIn(0f, containerWidthPx - tabWidthPx)
        } else {
            restingXPx
        }
        val activeHandleYPx = if (isDragging) {
            (restingYPx + dragYOffsetPx).coerceIn(minYPx, maxYPx)
        } else {
            restingYPx
        }

        val activeSide = if (isDragging) previewSide else savedSide
        val isLeftDocked = activeSide == HealthEdgeSide.LEFT

        // Tap-outside scrim while expanded
        if (isExpanded && !isDragging) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCollapse,
                    )
                    .testTag("health_edge_pill_outside_scrim"),
            )
        }

        // Slide-out Horizontal Pill anchored next to the :: handle
        val pillMaxWidthDp = (maxWidth - tabWidthDp - 24.dp).coerceAtLeast(160.dp)
        val pillContainerWidthPx = with(density) { pillMaxWidthDp.toPx() }
        val pillAnchorXPx = if (isLeftDocked) {
            (tabWidthPx + pillGapPx).roundToInt()
        } else {
            (containerWidthPx - tabWidthPx - pillGapPx - pillContainerWidthPx).roundToInt()
        }
        val pillAnchorYPx = (activeHandleYPx + tabHeightPx * 0.5f - with(density) { 29.dp.toPx() })
            .roundToInt()
            .coerceIn(minYPx.roundToInt(), (containerHeightPx - bottomDockClearancePx - with(density) { 58.dp.toPx() }).roundToInt().coerceAtLeast(minYPx.roundToInt()))

        Box(
            contentAlignment = if (isLeftDocked) Alignment.CenterStart else Alignment.CenterEnd,
            modifier = Modifier
                .offset { IntOffset(x = pillAnchorXPx, y = pillAnchorYPx) }
                .width(pillMaxWidthDp)
                .heightIn(min = 58.dp),
        ) {
            AnimatedVisibility(
                visible = isExpanded && !isDragging,
                enter = slideInHorizontally(
                    initialOffsetX = { fullWidth -> if (isLeftDocked) -fullWidth else fullWidth },
                    animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                ) + fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                exit = slideOutHorizontally(
                    targetOffsetX = { fullWidth -> if (isLeftDocked) -fullWidth else fullWidth },
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                ) + fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                    border = null,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(max = pillMaxWidthDp)
                        .heightIn(min = 56.dp)
                        .veilSurface(
                            tier = VeilSurfaceTier.SUBTLE,
                            componentKey = VeilComponentKeys.HEALTH_BAR,
                            shape = RoundedCornerShape(50),
                            wallpaperLuminance = adaptive.wallpaperLuminance,
                            isAdaptiveNightActive = adaptive.isOverrideActive,
                        )
                        .onGloballyPositioned { coords ->
                            pillBoundsInRoot = coords.boundsInRoot()
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!healthMetrics.hasAnyReadPermission) {
                                onConnectHealthConnect()
                            }
                        }
                        .testTag("health_edge_pill_expanded"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        displayMetrics.forEachIndexed { index, metric ->
                            if (index > 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(primaryInk.copy(alpha = 0.16f)),
                                )
                            }
                            HealthPillMetricItem(
                                item = metric,
                                isExpanded = isExpanded,
                                primaryInkColor = primaryInk,
                                mutedInkColor = mutedInk,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    launchGarminConnect(context)
                                    onCollapse()
                                },
                            )
                        }

                        if (!healthMetrics.hasAnyReadPermission) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 10.dp)
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(primaryInk.copy(alpha = 0.16f)),
                            )
                            val connectLabel = stringResource(
                                if (healthMetrics.availability == HealthConnectAvailability.UPDATE_REQUIRED) {
                                    R.string.health_pill_update_short
                                } else {
                                    R.string.health_pill_connect_short
                                },
                            )
                            Surface(
                                shape = CircleShape,
                                color = accentColor.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onConnectHealthConnect)
                                    .testTag("health_edge_pill_connect_button"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = connectLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                        ),
                                        color = accentColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isExpanded || isDragging) {
            LaunchedEffect(isExpanded, isDragging) {
                pillBoundsInRoot = Rect.Zero
            }
        }

        // Resting / Dragged :: Edge Grip Tab
        val tabShape = remember(isLeftDocked) {
            createEdgeTabShape(isLeftDocked = isLeftDocked)
        }
        val handleCd = stringResource(R.string.health_pill_cd_handle)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = activeHandleXPx.roundToInt(),
                        y = activeHandleYPx.roundToInt(),
                    )
                }
                .size(width = tabWidthDp, height = tabHeightDp)
                .systemGestureExclusion()
                .onGloballyPositioned { coords ->
                    handleBoundsInRoot = coords.boundsInRoot()
                }
                .veilSurface(
                    tier = VeilSurfaceTier.SUBTLE,
                    componentKey = VeilComponentKeys.HEALTH_BAR,
                    shape = tabShape,
                    wallpaperLuminance = adaptive.wallpaperLuminance,
                    isAdaptiveNightActive = adaptive.isOverrideActive,
                )
                .then(
                    if (isDragging) {
                        Modifier.border(
                            width = 1.4.dp,
                            color = accentColor.copy(alpha = 0.85f),
                            shape = tabShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .semantics { contentDescription = handleCd }
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpanded()
                    },
                )
                .pointerInput(containerWidthPx, minYPx, maxYPx, travelYPx) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (latestIsExpanded) {
                                latestOnCollapse()
                            }
                            dragXOffsetPx = 0f
                            dragYOffsetPx = 0f
                            previewSide = latestSavedSide
                            isDragging = true
                        },
                        onDragCancel = {
                            isDragging = false
                            dragXOffsetPx = 0f
                            dragYOffsetPx = 0f
                            previewSide = latestSavedSide
                        },
                        onDragEnd = {
                            val currentBaseX = if (latestSavedSide == HealthEdgeSide.LEFT) {
                                0f
                            } else {
                                containerWidthPx - tabWidthPx
                            }
                            val currentBaseY = minYPx + travelYPx * latestSavedYFraction
                            val finalCenterX = (currentBaseX + dragXOffsetPx + tabWidthPx * 0.5f)
                            val finalSide = if (finalCenterX < containerWidthPx * 0.5f) {
                                HealthEdgeSide.LEFT
                            } else {
                                HealthEdgeSide.RIGHT
                            }
                            val finalYFraction = ((currentBaseY + dragYOffsetPx - minYPx) / travelYPx)
                                .coerceIn(
                                    HealthEdgePillDefaults.MIN_OFFSET_Y_FRACTION,
                                    HealthEdgePillDefaults.MAX_OFFSET_Y_FRACTION,
                                )
                            isDragging = false
                            dragXOffsetPx = 0f
                            dragYOffsetPx = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnPersistPosition(finalSide, finalYFraction)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragXOffsetPx += dragAmount.x
                            dragYOffsetPx += dragAmount.y
                            val currentBaseX = if (latestSavedSide == HealthEdgeSide.LEFT) {
                                0f
                            } else {
                                containerWidthPx - tabWidthPx
                            }
                            val centerX = currentBaseX + dragXOffsetPx + tabWidthPx * 0.5f
                            val nextSide = if (centerX < containerWidthPx * 0.5f) {
                                HealthEdgeSide.LEFT
                            } else {
                                HealthEdgeSide.RIGHT
                            }
                            if (nextSide != previewSide) {
                                previewSide = nextSide
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                    )
                }
                .testTag("health_edge_pill_handle"),
        ) {
            GripDotsMatrix(
                dotColor = primaryInk.copy(alpha = if (isDragging) 0.92f else 0.62f),
                modifier = Modifier.size(width = 10.dp, height = 28.dp),
            )
        }
    }
}

private fun createEdgeTabShape(isLeftDocked: Boolean) = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    if (isLeftDocked) {
        moveTo(0f, 0f)
        cubicTo(0f, h * 0.14f, w, h * 0.12f, w, h * 0.28f)
        lineTo(w, h * 0.72f)
        cubicTo(w, h * 0.88f, 0f, h * 0.86f, 0f, h)
        close()
    } else {
        moveTo(w, 0f)
        cubicTo(w, h * 0.14f, 0f, h * 0.12f, 0f, h * 0.28f)
        lineTo(0f, h * 0.72f)
        cubicTo(0f, h * 0.88f, w, h * 0.86f, w, h)
        close()
    }
}

@Composable
private fun GripDotsMatrix(
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val radius = 1.4.dp.toPx()
        val colOffsets = listOf(size.width * 0.30f, size.width * 0.70f)
        val rows = 5
        val topPad = radius
        val usableHeight = (size.height - radius * 2f).coerceAtLeast(1f)
        for (row in 0 until rows) {
            val y = topPad + (usableHeight * row) / (rows - 1)
            for (x in colOffsets) {
                drawCircle(
                    color = dotColor,
                    radius = radius,
                    center = Offset(x, y),
                )
            }
        }
    }
}

private fun launchGarminConnect(context: Context) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(GARMIN_CONNECT_PACKAGE)
    val launched = if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    } else {
        false
    }
    if (!launched) {
        Toast.makeText(
            context,
            context.getString(R.string.health_pill_garmin_not_installed),
            Toast.LENGTH_SHORT,
        ).show()
    }
}

@Composable
private fun HealthPillMetricItem(
    item: HealthPillDisplayMetric,
    isExpanded: Boolean,
    primaryInkColor: Color,
    mutedInkColor: Color,
    onClick: () -> Unit,
) {
    val cdText = when (item.type) {
        HealthMetricType.STEPS -> stringResource(R.string.health_pill_cd_steps)
        HealthMetricType.HEART_RATE -> stringResource(R.string.health_pill_cd_heart_rate)
        HealthMetricType.SLEEP -> stringResource(R.string.health_pill_cd_sleep)
        HealthMetricType.ACTIVE_CALORIES -> stringResource(R.string.health_pill_cd_calories)
        HealthMetricType.DISTANCE -> stringResource(R.string.health_pill_cd_distance)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$cdText: ${item.primaryText} ${item.secondaryText}"
            }
            .testTag("health_pill_metric_${item.type.key}"),
    ) {
        when (item.type) {
            HealthMetricType.STEPS -> {
                StepsProgressShoeIcon(
                    progress = item.progressFraction,
                    modifier = Modifier.size(26.dp),
                )
            }
            HealthMetricType.HEART_RATE -> {
                BeatingHeartRateIcon(
                    isBeating = isExpanded,
                    modifier = Modifier.size(26.dp),
                )
            }
            HealthMetricType.SLEEP -> {
                SleepCrescentMoonIcon(
                    modifier = Modifier.size(24.dp),
                )
            }
            HealthMetricType.ACTIVE_CALORIES -> {
                ActiveCaloriesFlameIcon(
                    progress = item.progressFraction,
                    modifier = Modifier.size(25.dp),
                )
            }
            HealthMetricType.DISTANCE -> {
                DistanceRoutePinIcon(
                    modifier = Modifier.size(25.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = item.primaryText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    lineHeight = 17.sp,
                ),
                color = primaryInkColor,
                maxLines = 1,
            )
            Text(
                text = item.secondaryText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                ),
                color = mutedInkColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StepsProgressShoeIcon(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "steps_fill_progress",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.8.dp.toPx()

        // Motion speed lines behind heel (matching minimalist reference icon)
        drawLine(
            color = StepsEmerald.copy(alpha = 0.8f),
            start = Offset(w * 0.04f, h * 0.62f),
            end = Offset(w * 0.19f, h * 0.62f),
            strokeWidth = strokePx * 0.85f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = StepsEmerald.copy(alpha = 0.65f),
            start = Offset(w * 0.08f, h * 0.76f),
            end = Offset(w * 0.24f, h * 0.76f),
            strokeWidth = strokePx * 0.85f,
            cap = StrokeCap.Round,
        )

        // Sneaker silhouette tilted slightly forward
        val shoePath = Path().apply {
            moveTo(w * 0.27f, h * 0.30f)
            lineTo(w * 0.37f, h * 0.22f)
            quadraticTo(w * 0.45f, h * 0.40f, w * 0.56f, h * 0.42f)
            lineTo(w * 0.78f, h * 0.52f)
            quadraticTo(w * 0.94f, h * 0.58f, w * 0.91f, h * 0.72f)
            quadraticTo(w * 0.89f, h * 0.80f, w * 0.76f, h * 0.80f)
            lineTo(w * 0.25f, h * 0.80f)
            quadraticTo(w * 0.18f, h * 0.79f, w * 0.19f, h * 0.69f)
            lineTo(w * 0.24f, h * 0.38f)
            close()
        }

        // Dynamic bottom-to-top emerald progress fill clipped inside shoe bounds
        if (animatedProgress > 0.01f) {
            val fillTop = h * 0.80f - (h * 0.58f * animatedProgress)
            clipRect(left = 0f, top = fillTop, right = w, bottom = h) {
                drawPath(
                    path = shoePath,
                    color = StepsEmerald.copy(alpha = 0.42f),
                )
            }
        }

        // Crisp emerald outline + sole stripe
        drawPath(
            path = shoePath,
            color = StepsEmerald,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
            color = StepsEmerald,
            start = Offset(w * 0.22f, h * 0.70f),
            end = Offset(w * 0.86f, h * 0.70f),
            strokeWidth = strokePx * 0.75f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun BeatingHeartRateIcon(
    isBeating: Boolean,
    modifier: Modifier = Modifier,
) {
    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
    val shouldAnimate = isBeating && isForegroundInteractive
    val pulseScale: Float = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "heart_pulse")
        transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.13f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 1100
                    1.0f at 0
                    1.14f at 160
                    1.0f at 320
                    1.09f at 460
                    1.0f at 660
                    1.0f at 1100
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "heart_beat_scale",
        ).value
    } else {
        1.0f
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
        },
    ) {
        val w = size.width
        val h = size.height
        val strokePx = 1.85.dp.toPx()

        val heartPath = Path().apply {
            moveTo(w * 0.50f, h * 0.84f)
            cubicTo(w * 0.14f, h * 0.62f, w * 0.06f, h * 0.34f, w * 0.22f, h * 0.21f)
            cubicTo(w * 0.34f, h * 0.12f, w * 0.47f, h * 0.20f, w * 0.50f, h * 0.30f)
            cubicTo(w * 0.53f, h * 0.20f, w * 0.66f, h * 0.12f, w * 0.78f, h * 0.21f)
            cubicTo(w * 0.94f, h * 0.34f, w * 0.86f, h * 0.62f, w * 0.50f, h * 0.84f)
            close()
        }

        drawPath(
            path = heartPath,
            color = HeartRed.copy(alpha = 0.14f),
        )
        drawPath(
            path = heartPath,
            color = HeartRed,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // ECG pulse trace inside heart
        val pulsePath = Path().apply {
            moveTo(w * 0.24f, h * 0.49f)
            lineTo(w * 0.37f, h * 0.49f)
            lineTo(w * 0.44f, h * 0.34f)
            lineTo(w * 0.53f, h * 0.62f)
            lineTo(w * 0.61f, h * 0.44f)
            lineTo(w * 0.66f, h * 0.49f)
            lineTo(w * 0.76f, h * 0.49f)
        }
        drawPath(
            path = pulsePath,
            color = HeartRed,
            style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun SleepCrescentMoonIcon(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.8.dp.toPx()

        val moonPath = Path().apply {
            moveTo(w * 0.62f, h * 0.16f)
            cubicTo(w * 0.30f, h * 0.18f, w * 0.14f, h * 0.46f, w * 0.26f, h * 0.71f)
            cubicTo(w * 0.37f, h * 0.92f, w * 0.68f, h * 0.94f, w * 0.84f, h * 0.73f)
            cubicTo(w * 0.64f, h * 0.76f, w * 0.48f, h * 0.62f, w * 0.48f, h * 0.44f)
            cubicTo(w * 0.48f, h * 0.31f, w * 0.54f, h * 0.22f, w * 0.62f, h * 0.16f)
            close()
        }

        drawPath(
            path = moonPath,
            color = SleepIndigo.copy(alpha = 0.22f),
        )
        drawPath(
            path = moonPath,
            color = SleepIndigo,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun ActiveCaloriesFlameIcon(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "calories_fill_progress",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.8.dp.toPx()

        val flamePath = Path().apply {
            moveTo(w * 0.52f, h * 0.12f)
            cubicTo(w * 0.70f, h * 0.32f, w * 0.84f, h * 0.46f, w * 0.80f, h * 0.68f)
            cubicTo(w * 0.77f, h * 0.82f, w * 0.65f, h * 0.90f, w * 0.50f, h * 0.90f)
            cubicTo(w * 0.34f, h * 0.90f, w * 0.22f, h * 0.80f, w * 0.21f, h * 0.64f)
            cubicTo(w * 0.20f, h * 0.48f, w * 0.31f, h * 0.37f, w * 0.35f, h * 0.30f)
            cubicTo(w * 0.36f, h * 0.40f, w * 0.42f, h * 0.45f, w * 0.45f, h * 0.40f)
            cubicTo(w * 0.48f, h * 0.32f, w * 0.47f, h * 0.21f, w * 0.52f, h * 0.12f)
            close()
        }

        if (animatedProgress > 0.01f) {
            val fillTop = h * 0.90f - (h * 0.78f * animatedProgress)
            clipRect(left = 0f, top = fillTop, right = w, bottom = h) {
                drawPath(
                    path = flamePath,
                    color = CaloriesAmber.copy(alpha = 0.42f),
                )
            }
        }

        drawPath(
            path = flamePath,
            color = CaloriesAmber,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun DistanceRoutePinIcon(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.8.dp.toPx()

        // Route curve at bottom
        val routePath = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            cubicTo(w * 0.36f, h * 0.82f, w * 0.34f, h * 0.64f, w * 0.52f, h * 0.68f)
            lineTo(w * 0.72f, h * 0.78f)
        }
        drawPath(
            path = routePath,
            color = DistanceCyan.copy(alpha = 0.75f),
            style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Pin teardrop outline
        val pinPath = Path().apply {
            moveTo(w * 0.54f, h * 0.66f)
            cubicTo(w * 0.34f, h * 0.49f, w * 0.28f, h * 0.34f, w * 0.36f, h * 0.22f)
            cubicTo(w * 0.44f, h * 0.11f, w * 0.64f, h * 0.11f, w * 0.72f, h * 0.22f)
            cubicTo(w * 0.80f, h * 0.34f, w * 0.74f, h * 0.49f, w * 0.54f, h * 0.66f)
            close()
        }
        drawPath(
            path = pinPath,
            color = DistanceCyan.copy(alpha = 0.18f),
        )
        drawPath(
            path = pinPath,
            color = DistanceCyan,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = DistanceCyan,
            radius = 2.2.dp.toPx(),
            center = Offset(w * 0.54f, h * 0.34f),
        )
    }
}
