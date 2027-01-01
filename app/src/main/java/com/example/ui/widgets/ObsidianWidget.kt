package com.example.ui.widgets
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.withTimeoutOrNull
import com.example.R
import com.example.data.CalendarEventsRepository
import com.example.data.model.ObsidianCalendarViewMode
import com.example.data.model.ObsidianFontMode
import com.example.data.model.ObsidianGlobalStyle
import com.example.data.model.ObsidianModuleType
import com.example.data.model.ObsidianSurfaceMode
import com.example.data.model.ObsidianWidgetInstanceConfig
import com.example.model.DailyWeatherForecast
import com.example.model.WeatherState
import com.example.ui.components.formatCompactDegree
import com.example.ui.components.resolveNextFourForecastDays
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalAmbientWidgetTextEnabled
import com.example.ui.theme.LocalAmbientWidgetTextOpacity
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.ObsidianTokens
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAmbientWidgetInkSet
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private const val OBSIDIAN_NATURAL_WIDTH_DP = 320f
private const val OBSIDIAN_CLOCK_HEIGHT_DP = 96f
private const val OBSIDIAN_WEATHER_HEIGHT_DP = 148f
private const val OBSIDIAN_CALENDAR_WEEK_HEIGHT_DP = 166f
private const val OBSIDIAN_CALENDAR_MONTH_HEIGHT_DP = 320f
private const val OBSIDIAN_MODULE_DIVIDER_GAP_DP = 28f
private const val OBSIDIAN_MIN_SCALE = 0.50f
private const val OBSIDIAN_MAX_SCALE = 2.00f

@Immutable
private data class ObsidianResolvedPalette(
    val cardColor: Color,
    val troughColor: Color,
    val raisedColor: Color,
    val accentColor: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val mutedInk: Color,
    val highlightShadow: Color,
    val ambientShadow: Color,
    val borderHighlight: Color,
    val raisedBorderHighlight: Color,
    val borderShadow: Color,
    val troughInnerShadow: Color,
    val troughInnerCatchlight: Color,
    val isLightSurface: Boolean,
)

@Immutable
private data class ObsidianTypographyContext(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight,
    val heroFontWeight: FontWeight,
    val fontScale: Float,
) {
    fun style(
        sizeSp: Float,
        color: Color,
        lineHeightSp: Float = sizeSp * 1.18f,
        letterSpacingSp: Float = 0f,
        tabular: Boolean = false,
    ): TextStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSynthesis = FontSynthesis.All,
        fontSize = (sizeSp * fontScale).coerceAtLeast(8f).sp,
        lineHeight = (lineHeightSp * fontScale).coerceAtLeast(10f).sp,
        letterSpacing = (letterSpacingSp * fontScale).sp,
        color = color,
        fontFeatureSettings = if (tabular) "tnum" else null,
    )

    fun heroStyle(
        sizeSp: Float,
        color: Color,
        lineHeightSp: Float = sizeSp * 1.08f,
        letterSpacingSp: Float = 0f,
        tabular: Boolean = true,
    ): TextStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = heroFontWeight,
        fontSynthesis = FontSynthesis.All,
        fontSize = (sizeSp * fontScale).coerceAtLeast(8f).sp,
        lineHeight = (lineHeightSp * fontScale).coerceAtLeast(10f).sp,
        letterSpacing = (letterSpacingSp * fontScale).sp,
        color = color,
        fontFeatureSettings = if (tabular) "tnum" else null,
    )
}

@Immutable
private data class CalendarDayCell(
    val millis: Long,
    val dateKey: String,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
    val isToday: Boolean,
    val eventCount: Int,
)

/**
 * Single modular Neumorphic Obsidian widget composable capable of rendering 1, 2, or all 3
 * modules ([ObsidianModuleType.CALENDAR], [ObsidianModuleType.WEATHER], [ObsidianModuleType.CLOCK])
 * driven by the shared [ObsidianGlobalStyle] and locked [ObsidianTokens].
 */
@Composable
fun ObsidianWidget(
    instanceConfig: ObsidianWidgetInstanceConfig,
    globalStyle: ObsidianGlobalStyle,
    timeText: String,
    fullDateText: String,
    weatherState: WeatherState,
    batteryPercent: Int,
    isCharging: Boolean = false,
    nextAlarmText: String? = null,
    useFahrenheit: Boolean = false,
    eventCountsByDateKey: Map<String, Int> = emptyMap(),
    enableCalendarProviderSync: Boolean = false,
    selectedDateMillis: Long = remember { System.currentTimeMillis() },
    onDateSelected: ((Long) -> Unit)? = null,
    onOpenCalendar: ((Long) -> Unit)? = null,
    onOpenWeather: (() -> Unit)? = null,
    onOpenClock: (() -> Unit)? = null,
    onOpenBattery: (() -> Unit)? = null,
    onOpenAlarm: (() -> Unit)? = null,
    onModulesReordered: ((List<ObsidianModuleType>) -> Unit)? = null,
    onModuleReorderActiveChange: ((Boolean) -> Unit)? = null,
    onCalendarViewModeChange: ((ObsidianCalendarViewMode) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val activeModules = remember(instanceConfig.enabledModules) {
        instanceConfig.enabledModules.distinct()
    }
    if (activeModules.isEmpty()) return

    val canReorder = activeModules.size > 1 && onModulesReordered != null
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    var orderedModules by remember(instanceConfig.id) { mutableStateOf(activeModules) }
    var draggingModule by remember(instanceConfig.id) { mutableStateOf<ObsidianModuleType?>(null) }
    var dragStartModuleTopPx by remember(instanceConfig.id) { mutableFloatStateOf(0f) }
    var dragDeltaYPx by remember(instanceConfig.id) { mutableFloatStateOf(0f) }
    var containerCoords by remember(instanceConfig.id) { mutableStateOf<LayoutCoordinates?>(null) }
    val moduleHeightsPx = remember(instanceConfig.id) { mutableStateMapOf<ObsidianModuleType, Int>() }
    val settleStartTopPx = remember(instanceConfig.id) { mutableStateMapOf<ObsidianModuleType, Float>() }

    LaunchedEffect(activeModules, draggingModule) {
        if (draggingModule == null && orderedModules != activeModules) {
            orderedModules = activeModules
        }
    }

    val latestOrderedModules by rememberUpdatedState(orderedModules)
    val latestOnModulesReordered by rememberUpdatedState(onModulesReordered)
    val latestOnReorderActiveChange by rememberUpdatedState(onModuleReorderActiveChange)
    val latestContainerCoords by rememberUpdatedState(containerCoords)

    DisposableEffect(instanceConfig.id) {
        onDispose {
            latestOnReorderActiveChange?.invoke(false)
        }
    }

    val calendarViewMode = instanceConfig.calendarViewMode

    val palette = rememberObsidianPalette(globalStyle = globalStyle)
    val globalFontFamily = LocalGlobalFontFamily.current
    val globalFontScale = LocalGlobalFontScale.current
    val themeWeight = MaterialTheme.typography.bodyMedium.fontWeight ?: FontWeight.Normal
    val resolvedFontWeight = when (globalStyle.fontMode) {
        ObsidianFontMode.THEME -> themeWeight
        ObsidianFontMode.EXTRA_LIGHT -> ObsidianTokens.DisplayWeight
    }
    val heroFontWeight = when (globalStyle.fontMode) {
        ObsidianFontMode.THEME ->
            if (resolvedFontWeight.weight >= FontWeight.Bold.weight) FontWeight.Medium else resolvedFontWeight
        ObsidianFontMode.EXTRA_LIGHT -> ObsidianTokens.DisplayWeight
    }

    val requestedScale = instanceConfig.scaleFactor
        .takeIf { it.isFinite() && it > 0f }
        ?.coerceIn(OBSIDIAN_MIN_SCALE, OBSIDIAN_MAX_SCALE)
        ?: 1.0f

    val estimatedBaseHeightDp = remember(orderedModules, calendarViewMode) {
        val modulesHeight = orderedModules.sumOf { module ->
            when (module) {
                ObsidianModuleType.CLOCK -> OBSIDIAN_CLOCK_HEIGHT_DP.toDouble()
                ObsidianModuleType.WEATHER -> OBSIDIAN_WEATHER_HEIGHT_DP.toDouble()
                ObsidianModuleType.CALENDAR -> if (calendarViewMode == ObsidianCalendarViewMode.MONTH) {
                    OBSIDIAN_CALENDAR_MONTH_HEIGHT_DP.toDouble()
                } else {
                    OBSIDIAN_CALENDAR_WEEK_HEIGHT_DP.toDouble()
                }
            }
        }.toFloat()
        val dividersHeight = (orderedModules.size - 1).coerceAtLeast(0) * OBSIDIAN_MODULE_DIVIDER_GAP_DP
        modulesHeight + dividersHeight + (ObsidianTokens.CardPadding.value * 2f)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val naturalWidthDp = OBSIDIAN_NATURAL_WIDTH_DP * requestedScale
        val naturalHeightDp = estimatedBaseHeightDp * requestedScale

        val widthFit = if (maxWidth.value.isFinite() && maxWidth.value > 0f) {
            (maxWidth.value / naturalWidthDp).coerceAtMost(1f)
        } else {
            1f
        }
        val heightFit = if (constraints.hasBoundedHeight && maxHeight.value.isFinite() && maxHeight.value > 0f) {
            (maxHeight.value / naturalHeightDp).coerceAtMost(1f)
        } else {
            1f
        }

        val effectiveScale = (requestedScale * minOf(widthFit, heightFit))
            .coerceIn(OBSIDIAN_MIN_SCALE, OBSIDIAN_MAX_SCALE)
        val cardRadius = ObsidianTokens.CardRadius * effectiveScale
        val troughRadius = ObsidianTokens.TroughRadius * effectiveScale
        val cardPadding = ObsidianTokens.CardPadding * effectiveScale
        val moduleGap = (13f * effectiveScale).dp
        val dividerThickness = 2.dp
        val moduleGapPx = with(density) { moduleGap.toPx() }
        val grooveBandPx = with(density) { 1.dp.toPx() }
        val totalGapPx = with(density) { (moduleGap * 2f + dividerThickness).toPx() }

        val typography = remember(globalFontFamily, resolvedFontWeight, heroFontWeight, globalFontScale, effectiveScale) {
            ObsidianTypographyContext(
                fontFamily = globalFontFamily,
                fontWeight = resolvedFontWeight,
                heroFontWeight = heroFontWeight,
                fontScale = globalFontScale * effectiveScale,
            )
        }

        val loadedWeather = weatherState as? WeatherState.Loaded
        val dividerAlpha by animateFloatAsState(
            targetValue = if (draggingModule == null) 1f else 0.25f,
            animationSpec = tween(durationMillis = 140),
            label = "obsidian_divider_alpha",
        )
        val currentSlotTops = computeObsidianSlotTops(
            order = orderedModules,
            heights = moduleHeightsPx,
            gapPx = totalGapPx,
        )
        val latestSlotTops by rememberUpdatedState(currentSlotTops)

        val trySwapAtPointer: (Float, Float) -> Unit = { pointerLocalY, stepDeltaY ->
            val order = latestOrderedModules
            val active = draggingModule
            val currentIdx = if (active != null) order.indexOf(active) else -1
            if (active != null && currentIdx >= 0) {
                val activeHeight = (moduleHeightsPx[active] ?: 0).toFloat()
                val totalHeight = order.sumOf { moduleHeightsPx[it] ?: 0 }.toFloat() +
                    totalGapPx * (order.size - 1).coerceAtLeast(0)
                val tops = computeObsidianSlotTops(order, moduleHeightsPx, totalGapPx)
                val visualTop = (dragStartModuleTopPx + dragDeltaYPx)
                    .coerceIn(0f, (totalHeight - activeHeight).coerceAtLeast(0f))
                val clampedPointerY = pointerLocalY.coerceIn(0f, totalHeight.coerceAtLeast(1f))

                if (stepDeltaY < -0.5f && currentIdx > 0) {
                    val prev = order[currentIdx - 1]
                    val prevTop = tops[prev] ?: 0f
                    val prevHeight = (moduleHeightsPx[prev] ?: 0).toFloat()
                    val prevMid = prevTop + prevHeight * 0.5f
                    if (clampedPointerY < prevMid ||
                        visualTop + minOf(activeHeight, prevHeight) * 0.5f < prevMid
                    ) {
                        orderedModules = order.toMutableList().apply {
                            removeAt(currentIdx)
                            add(currentIdx - 1, active)
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                } else if (stepDeltaY > 0.5f && currentIdx < order.lastIndex) {
                    val nextMod = order[currentIdx + 1]
                    val nextTop = tops[nextMod] ?: 0f
                    val nextHeight = (moduleHeightsPx[nextMod] ?: 0).toFloat()
                    val nextMid = nextTop + nextHeight * 0.5f
                    val activeBottom = visualTop + activeHeight
                    if (clampedPointerY > nextMid ||
                        activeBottom - minOf(activeHeight, nextHeight) * 0.5f > nextMid
                    ) {
                        orderedModules = order.toMutableList().apply {
                            removeAt(currentIdx)
                            add(currentIdx + 1, active)
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("obsidian_widget_card")
                .obsidianNeumorphicCard(
                    cornerRadius = cardRadius,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                )
                .padding(cardPadding),
        ) {
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords -> containerCoords = coords }
                    .drawBehind {
                        if (orderedModules.size > 1 && dividerAlpha > 0.01f) {
                            var cursorY = 0f
                            val topEdgeColor = ObsidianTokens.GrooveDarkEdge.copy(
                                alpha = (ObsidianTokens.GrooveDarkEdge.alpha * dividerAlpha).coerceIn(0f, 1f),
                            )
                            val bottomRimColor = ObsidianTokens.GrooveLightRim.copy(
                                alpha = (ObsidianTokens.GrooveLightRim.alpha * dividerAlpha).coerceIn(0f, 1f),
                            )
                            for (i in 0 until orderedModules.lastIndex) {
                                val h = (moduleHeightsPx[orderedModules[i]] ?: 0).toFloat()
                                if (h > 0f) {
                                    cursorY += h
                                    // Recessed 2dp groove: 1dp dark top edge + 1dp subtle light bottom rim.
                                    // Inset horizontally by cardPadding (16dp * effectiveScale).
                                    val grooveTopY = cursorY + moduleGapPx
                                    drawRect(
                                        color = topEdgeColor,
                                        topLeft = Offset(0f, grooveTopY),
                                        size = Size(size.width, grooveBandPx),
                                    )
                                    drawRect(
                                        color = bottomRimColor,
                                        topLeft = Offset(0f, grooveTopY + grooveBandPx),
                                        size = Size(size.width, grooveBandPx),
                                    )
                                    cursorY += totalGapPx
                                }
                            }
                        }
                    },
                content = {
                    orderedModules.forEach { module ->
                        androidx.compose.runtime.key(module) {
                            val isBeingDragged = draggingModule == module
                            val targetSlotTopPx = currentSlotTops[module] ?: 0f
                            val currentIndex = orderedModules.indexOf(module)
                            val previousSlotTop = remember(module) { mutableFloatStateOf(targetSlotTopPx) }
                            val swapOffsetY = remember(module) { Animatable(0f) }

                            LaunchedEffect(currentIndex, isBeingDragged) {
                                if (isBeingDragged) return@LaunchedEffect
                                val pendingSettleTop = settleStartTopPx.remove(module)
                                val newTop = latestSlotTops[module] ?: 0f
                                val fromTop = pendingSettleTop ?: previousSlotTop.floatValue
                                if (kotlin.math.abs(fromTop - newTop) > 1f) {
                                    swapOffsetY.snapTo(fromTop - newTop)
                                    swapOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                } else {
                                    swapOffsetY.snapTo(0f)
                                }
                                previousSlotTop.floatValue = newTop
                            }

                            SideEffect {
                                if (!isBeingDragged && !swapOffsetY.isRunning && !settleStartTopPx.containsKey(module)) {
                                    previousSlotTop.floatValue = targetSlotTopPx
                                }
                            }

                            val dragScale by animateFloatAsState(
                                targetValue = if (isBeingDragged) 1.028f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                                label = "obsidian_module_drag_scale_${module.name}",
                            )
                            val dragLiftAlpha by animateFloatAsState(
                                targetValue = if (isBeingDragged) 1f else 0f,
                                animationSpec = tween(durationMillis = 140),
                                label = "obsidian_module_drag_lift_${module.name}",
                            )
                            val moduleLabel = stringResource(
                                when (module) {
                                    ObsidianModuleType.CALENDAR -> R.string.obsidian_module_calendar
                                    ObsidianModuleType.WEATHER -> R.string.obsidian_module_weather
                                    ObsidianModuleType.CLOCK -> R.string.obsidian_module_clock
                                },
                            )
                            val reorderCd = stringResource(R.string.obsidian_cd_reorder_module, moduleLabel)

                            Box(
                                modifier = Modifier
                                    .layoutId(module)
                                    .fillMaxWidth()
                                    .onSizeChanged { sz ->
                                        if (sz.height > 0) {
                                            moduleHeightsPx[module] = sz.height
                                        }
                                    }
                                    .testTag("obsidian_module_${module.name}")
                                    .graphicsLayer {
                                        scaleX = dragScale
                                        scaleY = dragScale
                                        translationY = if (isBeingDragged) 0f else swapOffsetY.value
                                    }
                                    .drawBehind {
                                        if (dragLiftAlpha > 0.01f) {
                                            val rPx = troughRadius.toPx().coerceAtMost(size.minDimension * 0.45f)
                                            val padX = 6.dp.toPx()
                                            val padY = 4.dp.toPx()
                                            val left = -padX
                                            val top = -padY
                                            val w = size.width + padX * 2f
                                            val h = size.height + padY * 2f
                                            drawIntoCanvas { canvas ->
                                                val shadowPaint = Paint().apply {
                                                    color = Color.Transparent
                                                    asFrameworkPaint().apply {
                                                        isAntiAlias = true
                                                        this.color = android.graphics.Color.TRANSPARENT
                                                        setShadowLayer(
                                                            16.dp.toPx(),
                                                            0f,
                                                            8.dp.toPx(),
                                                            Color.Black.copy(alpha = 0.55f * dragLiftAlpha).toArgb(),
                                                        )
                                                    }
                                                }
                                                canvas.drawRoundRect(
                                                    left,
                                                    top,
                                                    left + w,
                                                    top + h,
                                                    rPx,
                                                    rPx,
                                                    shadowPaint,
                                                )
                                            }
                                            drawRoundRect(
                                                color = palette.cardColor.copy(alpha = 0.94f * dragLiftAlpha),
                                                topLeft = Offset(left, top),
                                                size = Size(w, h),
                                                cornerRadius = CornerRadius(rPx, rPx),
                                            )
                                            drawRoundRect(
                                                color = palette.accentColor.copy(alpha = 0.72f * dragLiftAlpha),
                                                topLeft = Offset(left, top),
                                                size = Size(w, h),
                                                cornerRadius = CornerRadius(rPx, rPx),
                                                style = Stroke(
                                                    width = 1.25.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(
                                                        floatArrayOf(14f, 10f),
                                                        0f,
                                                    ),
                                                ),
                                            )
                                        }
                                    },
                            ) {
                                when (module) {
                                    ObsidianModuleType.CLOCK -> ObsidianClockModule(
                                        timeText = timeText,
                                        fullDateText = fullDateText,
                                        sunriseTimeIso = loadedWeather?.sunriseTimeIso,
                                        sunsetTimeIso = loadedWeather?.sunsetTimeIso,
                                        batteryPercent = batteryPercent,
                                        isCharging = isCharging,
                                        nextAlarmText = nextAlarmText,
                                        troughRadius = troughRadius,
                                        palette = palette,
                                        type = typography,
                                        scale = effectiveScale,
                                        onOpenClock = if (draggingModule == null) onOpenClock else null,
                                        onOpenBattery = if (draggingModule == null) onOpenBattery else null,
                                        onOpenAlarm = if (draggingModule == null) onOpenAlarm else null,
                                    )

                                    ObsidianModuleType.WEATHER -> ObsidianWeatherModule(
                                        weatherState = weatherState,
                                        useFahrenheit = useFahrenheit,
                                        troughRadius = troughRadius,
                                        palette = palette,
                                        type = typography,
                                        scale = effectiveScale,
                                        onOpenWeather = if (draggingModule == null) onOpenWeather else null,
                                    )

                                    ObsidianModuleType.CALENDAR -> ObsidianCalendarModule(
                                        viewMode = calendarViewMode,
                                        onViewModeChange = { nextMode ->
                                            if (nextMode != calendarViewMode) {
                                                onCalendarViewModeChange?.invoke(nextMode)
                                            }
                                        },
                                        selectedDateMillis = selectedDateMillis,
                                        eventCountsByDateKey = eventCountsByDateKey,
                                        enableCalendarProviderSync = enableCalendarProviderSync,
                                        troughRadius = troughRadius,
                                        palette = palette,
                                        type = typography,
                                        scale = effectiveScale,
                                        onDateSelected = if (draggingModule == null) onDateSelected else null,
                                        onOpenCalendar = if (draggingModule == null) onOpenCalendar else null,
                                    )
                                }

                                if (canReorder) {
                                    var handleCoords by remember(module) { mutableStateOf<LayoutCoordinates?>(null) }
                                    val latestHandleCoords by rememberUpdatedState(handleCoords)

                                    Box(
                                        contentAlignment = Alignment.TopCenter,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset(y = (-24f * effectiveScale).dp)
                                            .minimumInteractiveComponentSize()
                                            .size(width = 48.dp, height = 48.dp)
                                            .semantics {
                                                contentDescription = reorderCd
                                            }
                                            .testTag("obsidian_module_handle_${module.name}")
                                            .onGloballyPositioned { coords -> handleCoords = coords }
                                            .pointerInput(module, instanceConfig.id, totalGapPx) {
                                                fun toRoot(localPos: Offset): Offset =
                                                    latestHandleCoords?.takeIf { it.isAttached }?.localToRoot(localPos)
                                                        ?: localPos

                                                awaitEachGesture {
                                                    val down = awaitFirstDown(
                                                        requireUnconsumed = false,
                                                        pass = PointerEventPass.Initial,
                                                    )
                                                    val touchSlop = viewConfiguration.touchSlop
                                                    val verticalEngageSlop = (touchSlop * 0.65f).coerceAtLeast(10f)
                                                    val holdEngageMs = 150L
                                                    val startRoot = toRoot(down.position)
                                                    var engageDrag = false
                                                    var aborted = false

                                                    // Suppress parent launcher hold menu while pointer is on the handle.
                                                    latestOnReorderActiveChange?.invoke(true)

                                                    try {
                                                        val earlyExit = withTimeoutOrNull(holdEngageMs) {
                                                            while (true) {
                                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                                    ?: break
                                                                if (!change.pressed) {
                                                                    aborted = true
                                                                    break
                                                                }
                                                                if (change.isConsumed) {
                                                                    aborted = true
                                                                    break
                                                                }
                                                                val delta = toRoot(change.position) - startRoot
                                                                val absX = kotlin.math.abs(delta.x)
                                                                val absY = kotlin.math.abs(delta.y)
                                                                if (absX > touchSlop && absX > absY * 1.2f) {
                                                                    aborted = true
                                                                    break
                                                                }
                                                                if (absY > verticalEngageSlop && absY > absX * 1.15f) {
                                                                    event.changes.forEach { it.consume() }
                                                                    engageDrag = true
                                                                    break
                                                                }
                                                            }
                                                            true
                                                        }

                                                        if (!aborted && (earlyExit == null || engageDrag)) {
                                                            val initialOrder = latestOrderedModules
                                                            val startTop = latestSlotTops[module] ?: 0f
                                                            dragStartModuleTopPx = startTop
                                                            dragDeltaYPx = 0f
                                                            draggingModule = module
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)

                                                            var lastRootY = startRoot.y
                                                            while (true) {
                                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                                    ?: break
                                                                event.changes.forEach { it.consume() }
                                                                if (!change.pressed) break

                                                                val currentRoot = toRoot(change.position)
                                                                val stepDeltaY = currentRoot.y - lastRootY
                                                                lastRootY = currentRoot.y

                                                                val orderNow = latestOrderedModules
                                                                val activeHeight = (moduleHeightsPx[module] ?: 0).toFloat()
                                                                val totalHeight = orderNow.sumOf {
                                                                    moduleHeightsPx[it] ?: 0
                                                                }.toFloat() + totalGapPx * (orderNow.size - 1).coerceAtLeast(0)
                                                                val maxTop = (totalHeight - activeHeight).coerceAtLeast(0f)
                                                                val rawDelta = currentRoot.y - startRoot.y
                                                                dragDeltaYPx = (startTop + rawDelta).coerceIn(0f, maxTop) - startTop

                                                                val containerRootTopY = latestContainerCoords
                                                                    ?.takeIf { it.isAttached }
                                                                    ?.localToRoot(Offset.Zero)?.y ?: 0f
                                                                trySwapAtPointer(
                                                                    currentRoot.y - containerRootTopY,
                                                                    stepDeltaY,
                                                                )
                                                            }

                                                            val finalOrder = latestOrderedModules
                                                            val activeHeight = (moduleHeightsPx[module] ?: 0).toFloat()
                                                            val totalHeight = finalOrder.sumOf {
                                                                moduleHeightsPx[it] ?: 0
                                                            }.toFloat() + totalGapPx * (finalOrder.size - 1).coerceAtLeast(0)
                                                            val maxTop = (totalHeight - activeHeight).coerceAtLeast(0f)
                                                            val releaseVisualTop = (dragStartModuleTopPx + dragDeltaYPx)
                                                                .coerceIn(0f, maxTop)
                                                            settleStartTopPx[module] = releaseVisualTop

                                                            draggingModule = null
                                                            dragDeltaYPx = 0f

                                                            if (finalOrder != initialOrder) {
                                                                latestOnModulesReordered?.invoke(finalOrder)
                                                            }
                                                        }
                                                    } finally {
                                                        if (draggingModule == module) {
                                                            draggingModule = null
                                                            dragDeltaYPx = 0f
                                                        }
                                                        latestOnReorderActiveChange?.invoke(false)
                                                    }
                                                }
                                            },
                                    ) {
                                        val dotColor by animateColorAsState(
                                            targetValue = if (isBeingDragged) {
                                                palette.accentColor.copy(alpha = 0.95f)
                                            } else {
                                                palette.mutedInk.copy(alpha = 0.36f)
                                            },
                                            animationSpec = tween(durationMillis = 140),
                                            label = "obsidian_handle_color_${module.name}",
                                        )
                                        Row(
                                            modifier = Modifier.padding(top = (17f * effectiveScale).dp),
                                            horizontalArrangement = Arrangement.spacedBy((3.5f * effectiveScale).dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            repeat(3) {
                                                Box(
                                                    modifier = Modifier
                                                        .size((3f * effectiveScale).coerceAtLeast(2.25f).dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            ) { measurables, childConstraints ->
                val unconstrained = childConstraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                val measured = measurables.map { measurable ->
                    val mod = measurable.layoutId as ObsidianModuleType
                    mod to measurable.measure(unconstrained)
                }
                val totalHeight = (
                    measured.sumOf { it.second.height } +
                        (totalGapPx * (measured.size - 1).coerceAtLeast(0)).roundToInt()
                    ).coerceAtLeast(0)
                val width = childConstraints.maxWidth.takeIf { it != Constraints.Infinity }
                    ?: measured.maxOfOrNull { it.second.width }
                    ?: 0

                layout(width = width, height = totalHeight) {
                    var cursorY = 0f
                    measured.forEach { (mod, placeable) ->
                        val isDragged = draggingModule == mod
                        val maxTop = (totalHeight - placeable.height).coerceAtLeast(0).toFloat()
                        val placeY = if (isDragged) {
                            (dragStartModuleTopPx + dragDeltaYPx)
                                .coerceIn(0f, maxTop)
                                .roundToInt()
                        } else {
                            cursorY.roundToInt()
                        }
                        placeable.placeRelative(
                            x = 0,
                            y = placeY,
                            zIndex = if (isDragged) 10f else 0f,
                        )
                        cursorY += placeable.height + totalGapPx
                    }
                }
            }
        }
    }
}

private fun computeObsidianSlotTops(
    order: List<ObsidianModuleType>,
    heights: Map<ObsidianModuleType, Int>,
    gapPx: Float,
): Map<ObsidianModuleType, Float> {
    val tops = mutableMapOf<ObsidianModuleType, Float>()
    var cursor = 0f
    order.forEach { module ->
        tops[module] = cursor
        cursor += (heights[module] ?: 0).toFloat() + gapPx
    }
    return tops
}

@Composable
private fun rememberObsidianPalette(globalStyle: ObsidianGlobalStyle): ObsidianResolvedPalette {
    val veilTheme = LocalVeilTheme.current
    val veilAccent = LocalVeilAccent.current
    val wallpaperPrimary = LocalWallpaperPrimaryColor.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptive = LocalAdaptiveContrast.current
    val ambientTextEnabled = LocalAmbientWidgetTextEnabled.current
    val ambientTextOpacity = LocalAmbientWidgetTextOpacity.current
    val isNightOverride = adaptive.isOverrideActive
    val accent = globalStyle.accentColor

    return remember(
        globalStyle,
        veilTheme,
        veilAccent,
        wallpaperPrimary,
        wallpaperTint,
        adaptive,
        ambientTextEnabled,
        ambientTextOpacity,
        isNightOverride,
        accent,
    ) {
        when (globalStyle.surfaceMode) {
            ObsidianSurfaceMode.CUSTOM_DARKNESS -> {
                val darknessAlpha = globalStyle.customDarknessAlpha.coerceIn(0f, 1f)
                val cardColor = ObsidianTokens.CardBase.copy(alpha = darknessAlpha)
                val troughColor = ObsidianTokens.RecessedTrough.copy(alpha = darknessAlpha)
                val raisedColor = ObsidianTokens.RaisedControl.copy(alpha = darknessAlpha)
                val ambientInk = if (ambientTextEnabled) {
                    val effectiveBgLuma = if (darknessAlpha < 0.45f) {
                        adaptive.wallpaperLuminance
                    } else {
                        0.12f
                    }
                    resolveAmbientWidgetInkSet(
                        backgroundLuminance = effectiveBgLuma,
                        wallpaperPrimaryColor = wallpaperPrimary,
                        wallpaperTintColor = wallpaperTint,
                        veilAccentColor = veilAccent,
                        adaptive = adaptive,
                        opacity = ambientTextOpacity,
                    )
                } else {
                    null
                }
                val primaryInk = ambientInk?.primaryColor
                    ?: if (isNightOverride) Color.White else Color(0xFFF3F6F9)
                ObsidianResolvedPalette(
                    cardColor = cardColor,
                    troughColor = troughColor,
                    raisedColor = raisedColor,
                    accentColor = accent,
                    primaryInk = primaryInk,
                    secondaryInk = ambientInk?.secondaryColor
                        ?: primaryInk.copy(alpha = if (isNightOverride) 0.90f else 0.72f),
                    mutedInk = ambientInk?.mutedColor
                        ?: primaryInk.copy(alpha = if (isNightOverride) 0.74f else 0.48f),
                    highlightShadow = Color.White.copy(alpha = 0.055f * darknessAlpha.coerceAtLeast(0.30f)),
                    ambientShadow = Color.Black.copy(alpha = 0.78f * darknessAlpha.coerceAtLeast(0.35f)),
                    borderHighlight = Color.White.copy(alpha = 0.075f),
                    raisedBorderHighlight = Color.White.copy(alpha = 0.095f),
                    borderShadow = Color.Black.copy(alpha = 0.34f),
                    troughInnerShadow = Color.Black.copy(alpha = 0.92f * darknessAlpha.coerceAtLeast(0.45f)),
                    troughInnerCatchlight = ObsidianTokens.RecessedRimHighlight,
                    isLightSurface = false,
                )
            }

            ObsidianSurfaceMode.FOLLOW_THEME_AMBIENT -> {
                val themeBase = Color(veilTheme.surfaceBaseArgb.toInt()).copy(alpha = 1f)
                val ambientHue = lerp(wallpaperPrimary, wallpaperTint, 0.35f)
                val ambientBase = lerp(themeBase, ambientHue, 0.24f)
                val isLightAmbient = !isNightOverride && ambientBase.luminance() > 0.55f
                val cardOpaque = if (isLightAmbient) {
                    lerp(ambientBase, Color(0xFFF2F5F8), 0.38f)
                } else {
                    lerp(ObsidianTokens.CardBase, ambientBase, 0.48f)
                }
                val tierAlpha = veilTheme.surfaceTiers[VeilSurfaceTier.ELEVATED]?.opacity ?: 0.90f
                val surfaceAlpha = if (isNightOverride) {
                    maxOf(tierAlpha, 0.90f)
                } else {
                    tierAlpha.coerceIn(0.68f, 0.98f)
                }
                val cardColor = cardOpaque.copy(alpha = surfaceAlpha)
                val troughOpaque = if (isLightAmbient) {
                    lerp(cardOpaque, Color.Black, 0.10f)
                } else {
                    lerp(cardOpaque, Color.Black, 0.42f)
                }
                val troughColor = troughOpaque.copy(alpha = surfaceAlpha)
                val raisedOpaque = if (isLightAmbient) {
                    lerp(cardOpaque, Color.White, 0.42f)
                } else {
                    lerp(cardOpaque, Color.White, 0.06f)
                }
                val raisedColor = raisedOpaque.copy(alpha = surfaceAlpha)
                val ambientInk = if (ambientTextEnabled) {
                    val effectiveBgLuma = if (isLightAmbient) {
                        maxOf(cardOpaque.luminance(), 0.78f)
                    } else {
                        minOf(cardOpaque.luminance(), 0.22f)
                    }
                    resolveAmbientWidgetInkSet(
                        backgroundLuminance = effectiveBgLuma,
                        wallpaperPrimaryColor = wallpaperPrimary,
                        wallpaperTintColor = wallpaperTint,
                        veilAccentColor = veilAccent,
                        adaptive = adaptive,
                        opacity = ambientTextOpacity,
                    )
                } else {
                    null
                }
                val primaryInk = ambientInk?.primaryColor ?: when {
                    isNightOverride -> Color.White
                    isLightAmbient -> Color(veilTheme.onSurfaceArgb.toInt()).takeIf { it.luminance() < 0.45f }
                        ?: Color(0xFF14181F)
                    else -> Color(veilTheme.onSurfaceArgb.toInt()).takeIf { it.luminance() > 0.45f }
                        ?: Color(0xFFF3F6F9)
                }
                ObsidianResolvedPalette(
                    cardColor = cardColor,
                    troughColor = troughColor,
                    raisedColor = raisedColor,
                    accentColor = accent,
                    primaryInk = primaryInk,
                    secondaryInk = ambientInk?.secondaryColor
                        ?: primaryInk.copy(alpha = if (isNightOverride) 0.90f else 0.72f),
                    mutedInk = ambientInk?.mutedColor
                        ?: primaryInk.copy(alpha = if (isNightOverride) 0.74f else 0.48f),
                    highlightShadow = if (isLightAmbient) {
                        Color.White.copy(alpha = 0.56f)
                    } else {
                        Color.White.copy(alpha = 0.06f)
                    },
                    ambientShadow = Color.Black.copy(alpha = if (isLightAmbient) 0.20f else 0.72f),
                    borderHighlight = Color.White.copy(alpha = if (isLightAmbient) 0.48f else 0.08f),
                    raisedBorderHighlight = Color.White.copy(alpha = if (isLightAmbient) 0.60f else 0.10f),
                    borderShadow = Color.Black.copy(alpha = if (isLightAmbient) 0.14f else 0.34f),
                    troughInnerShadow = Color.Black.copy(alpha = if (isLightAmbient) 0.24f else 0.90f),
                    troughInnerCatchlight = if (isLightAmbient) {
                        Color.White.copy(alpha = 0.55f)
                    } else {
                        ObsidianTokens.RecessedRimHighlight
                    },
                    isLightSurface = isLightAmbient,
                )
            }
        }
    }
}

private fun Modifier.obsidianNeumorphicCard(
    cornerRadius: Dp,
    shadowDepth: Float,
    palette: ObsidianResolvedPalette,
): Modifier = drawBehind {
    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) {
        return@drawBehind
    }
    val depth = shadowDepth.coerceIn(0f, 1.5f)
    val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
    val cr = CornerRadius(radiusPx, radiusPx)

    if (depth > 0f) {
        drawIntoCanvas { canvas ->
            val highlightPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().apply {
                    isAntiAlias = true
                    this.color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        12.dp.toPx() * depth,
                        -3.5.dp.toPx() * depth,
                        -3.5.dp.toPx() * depth,
                        palette.highlightShadow.toArgb(),
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, highlightPaint)

            val ambientPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().apply {
                    isAntiAlias = true
                    this.color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        18.dp.toPx() * depth,
                        6.dp.toPx() * depth,
                        9.dp.toPx() * depth,
                        palette.ambientShadow.toArgb(),
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, ambientPaint)
        }
    }

    val cardAlpha = palette.cardColor.alpha
    val cardTopLeft = if (palette.isLightSurface) {
        lerp(palette.cardColor.copy(alpha = 1f), Color.White, 0.22f).copy(alpha = cardAlpha)
    } else {
        lerp(palette.cardColor.copy(alpha = 1f), Color.White, 0.045f).copy(alpha = cardAlpha)
    }
    val cardBottomRight = if (palette.isLightSurface) {
        lerp(palette.cardColor.copy(alpha = 1f), Color.Black, 0.06f).copy(alpha = cardAlpha)
    } else {
        lerp(palette.cardColor.copy(alpha = 1f), Color.Black, 0.28f).copy(alpha = cardAlpha)
    }
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(cardTopLeft, palette.cardColor, cardBottomRight),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        cornerRadius = cr,
    )

    val rimStroke = 0.7.dp.toPx()
    val halfRim = rimStroke * 0.5f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.borderHighlight, Color.Transparent, palette.borderShadow),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        topLeft = Offset(halfRim, halfRim),
        size = Size(
            (size.width - rimStroke).coerceAtLeast(0f),
            (size.height - rimStroke).coerceAtLeast(0f),
        ),
        cornerRadius = CornerRadius(
            (radiusPx - halfRim).coerceAtLeast(0f),
            (radiusPx - halfRim).coerceAtLeast(0f),
        ),
        style = Stroke(width = rimStroke),
    )
}

private fun Modifier.obsidianRecessedTrough(
    cornerRadius: Dp,
    shadowDepth: Float,
    palette: ObsidianResolvedPalette,
    maxShadowDepthDp: Dp = 12.dp,
): Modifier = drawBehind {
    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) {
        return@drawBehind
    }
    val depth = shadowDepth.coerceIn(0f, 1.5f)
    val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
    val cr = CornerRadius(radiusPx, radiusPx)
    val clipRoundRect = Path().apply {
        addRoundRect(RoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx))
    }

    // Concave matte fill: subtly deeper at top-left, slightly lifted toward bottom-right.
    val troughAlpha = palette.troughColor.alpha
    val baseOpaque = palette.troughColor.copy(alpha = 1f)
    val troughTopLeft = if (palette.isLightSurface) {
        lerp(baseOpaque, Color.Black, 0.05f).copy(alpha = troughAlpha)
    } else {
        lerp(baseOpaque, Color.Black, 0.22f).copy(alpha = troughAlpha)
    }
    val troughBottomRight = if (palette.isLightSurface) {
        lerp(baseOpaque, Color.White, 0.14f).copy(alpha = troughAlpha)
    } else {
        lerp(baseOpaque, Color.White, 0.032f).copy(alpha = troughAlpha)
    }
    drawPath(
        path = clipRoundRect,
        brush = Brush.linearGradient(
            colors = listOf(troughTopLeft, palette.troughColor, troughBottomRight),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
    )

    if (depth > 0f) {
        clipPath(clipRoundRect) {
            val shadowBase = palette.troughInnerShadow
            val maxShadowPx = (maxShadowDepthDp.toPx() * depth).coerceAtMost(size.minDimension * 0.52f)
            val strokeW = (maxShadowPx * 2f).coerceAtLeast(2.dp.toPx())
            val inset = strokeW * 0.5f

            // Dense smooth cubic-falloff strokes shifted down-right cast a velvety,
            // band-free inner shadow strictly along the top & left curved wall.
            val stepCount = 14
            for (i in 0 until stepCount) {
                val t = 1f - (i.toFloat() / stepCount.toFloat())
                val shift = maxShadowPx * t
                val falloff = (1f - t)
                val layerAlpha = (shadowBase.alpha * (0.018f + 0.145f * falloff * falloff * falloff))
                    .coerceIn(0f, 1f)
                drawRoundRect(
                    color = shadowBase.copy(alpha = layerAlpha),
                    topLeft = Offset(-inset + shift, -inset + shift),
                    size = Size(size.width + strokeW, size.height + strokeW),
                    cornerRadius = CornerRadius(radiusPx + inset, radiusPx + inset),
                    style = Stroke(width = strokeW),
                )
            }

            // Very soft overhead gradient wash to deepen the top edge naturally.
            val topBand = (maxShadowPx * 1.1f).coerceAtMost(size.height * 0.45f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        shadowBase.copy(alpha = (shadowBase.alpha * 0.30f).coerceIn(0f, 1f)),
                        shadowBase.copy(alpha = (shadowBase.alpha * 0.08f).coerceIn(0f, 1f)),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = topBand,
                ),
                cornerRadius = cr,
            )

            // Soft bottom-right inner rim catchlight fading cleanly into the corners.
            val rimStroke = 0.9.dp.toPx()
            val halfRim = rimStroke * 0.5f
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        shadowBase.copy(alpha = (shadowBase.alpha * 0.58f).coerceIn(0f, 1f)),
                        Color.Transparent,
                        Color.Transparent,
                        palette.troughInnerCatchlight,
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                topLeft = Offset(halfRim, halfRim),
                size = Size(
                    (size.width - rimStroke).coerceAtLeast(0f),
                    (size.height - rimStroke).coerceAtLeast(0f),
                ),
                cornerRadius = CornerRadius(
                    (radiusPx - halfRim).coerceAtLeast(0f),
                    (radiusPx - halfRim).coerceAtLeast(0f),
                ),
                style = Stroke(width = rimStroke),
            )
        }
    }
}

private fun Modifier.obsidianRaisedControl(
    cornerRadius: Dp,
    shadowDepth: Float,
    palette: ObsidianResolvedPalette,
    dropOffsetX: Dp = 3.5.dp,
    dropOffsetY: Dp = 4.5.dp,
    dropBlur: Dp = 8.5.dp,
    dropAlphaMultiplier: Float = 1.0f,
    highlightOffset: Dp = 2.dp,
): Modifier = drawBehind {
    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) {
        return@drawBehind
    }
    val depth = shadowDepth.coerceIn(0f, 1.5f)
    val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
    val cr = CornerRadius(radiusPx, radiusPx)

    if (depth > 0f) {
        drawIntoCanvas { canvas ->
            if (highlightOffset > 0.dp) {
                val highlightPaint = Paint().apply {
                    color = Color.Transparent
                    asFrameworkPaint().apply {
                        isAntiAlias = true
                        this.color = android.graphics.Color.TRANSPARENT
                        setShadowLayer(
                            5.5.dp.toPx() * depth,
                            -highlightOffset.toPx() * depth,
                            -highlightOffset.toPx() * depth,
                            palette.highlightShadow.toArgb(),
                        )
                    }
                }
                canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, highlightPaint)
            }

            val dropColor = palette.ambientShadow.copy(
                alpha = (palette.ambientShadow.alpha * dropAlphaMultiplier).coerceIn(0f, 1f),
            )
            val ambientPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().apply {
                    isAntiAlias = true
                    this.color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        dropBlur.toPx() * depth,
                        dropOffsetX.toPx() * depth,
                        dropOffsetY.toPx() * depth,
                        dropColor.toArgb(),
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, ambientPaint)
        }
    }

    val raisedAlpha = palette.raisedColor.alpha
    val raisedOpaque = palette.raisedColor.copy(alpha = 1f)
    val raisedTopLeft = if (palette.isLightSurface) {
        lerp(raisedOpaque, Color.White, 0.28f).copy(alpha = raisedAlpha)
    } else {
        lerp(raisedOpaque, Color.White, 0.055f).copy(alpha = raisedAlpha)
    }
    val raisedBottomRight = if (palette.isLightSurface) {
        lerp(raisedOpaque, Color.Black, 0.08f).copy(alpha = raisedAlpha)
    } else {
        lerp(raisedOpaque, Color.Black, 0.22f).copy(alpha = raisedAlpha)
    }
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(raisedTopLeft, palette.raisedColor, raisedBottomRight),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        cornerRadius = cr,
    )

    val borderStroke = 0.65.dp.toPx()
    val halfStroke = borderStroke * 0.5f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                palette.raisedBorderHighlight,
                Color.Transparent,
                palette.borderShadow,
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        topLeft = Offset(halfStroke, halfStroke),
        size = Size(
            (size.width - borderStroke).coerceAtLeast(0f),
            (size.height - borderStroke).coerceAtLeast(0f),
        ),
        cornerRadius = CornerRadius(
            (radiusPx - halfStroke).coerceAtLeast(0f),
            (radiusPx - halfStroke).coerceAtLeast(0f),
        ),
        style = Stroke(width = borderStroke),
    )
}

@Composable
private fun ObsidianClockModule(
    timeText: String,
    fullDateText: String,
    sunriseTimeIso: String?,
    sunsetTimeIso: String?,
    batteryPercent: Int,
    isCharging: Boolean,
    nextAlarmText: String?,
    troughRadius: Dp,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onOpenClock: (() -> Unit)?,
    onOpenBattery: (() -> Unit)?,
    onOpenAlarm: (() -> Unit)?,
) {
    val sunriseLabel = remember(sunriseTimeIso) { formatIsoSunTime(sunriseTimeIso) }
    val sunsetLabel = remember(sunsetTimeIso) { formatIsoSunTime(sunsetTimeIso) }
    val hasAlarm = !nextAlarmText.isNullOrBlank()
    val clampedBattery = batteryPercent.coerceIn(0, 100)
    val batteryIcon = resolveBatteryIcon(clampedBattery, isCharging)
    val fullAccent = palette.accentColor.copy(alpha = 1f)
    val sunMoonIconSize = (15f * scale).dp
    val metaSpacing = if (hasAlarm) (5f * scale).dp else (7f * scale).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((10f * scale).dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("obsidian_clock_hero")
                .obsidianRecessedTrough(
                    cornerRadius = troughRadius,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                    maxShadowDepthDp = 9.dp,
                )
                .then(
                    if (onOpenClock != null) {
                        Modifier
                            .clip(RoundedCornerShape(troughRadius))
                            .clickable(onClick = onOpenClock)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = (14f * scale).dp, vertical = (10f * scale).dp),
            verticalArrangement = Arrangement.spacedBy((2f * scale).dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = timeText.ifBlank { "--:--" },
                style = type.heroStyle(
                    sizeSp = 44f,
                    lineHeightSp = 46f,
                    letterSpacingSp = -1.2f,
                    color = palette.primaryInk,
                    tabular = true,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )

            Text(
                text = fullDateText,
                style = type.style(
                    sizeSp = 13.5f,
                    lineHeightSp = 17f,
                    letterSpacingSp = 0.25f,
                    color = palette.secondaryInk,
                ),
                textAlign = TextAlign.Start,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .obsidianRecessedTrough(
                    cornerRadius = troughRadius,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                    maxShadowDepthDp = 9.dp,
                )
                .padding(horizontal = (12f * scale).dp, vertical = (10f * scale).dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(metaSpacing, Alignment.CenterVertically),
        ) {
            if (sunriseLabel != null) {
                CompactMetaToken(
                    icon = Icons.Rounded.WbTwilight,
                    contentDescription = stringResource(R.string.obsidian_cd_sunrise),
                    text = sunriseLabel,
                    iconTint = fullAccent,
                    textColor = palette.secondaryInk,
                    iconSize = sunMoonIconSize,
                    type = type,
                    textSizeSp = 13.5f,
                    lineHeightSp = 16.5f,
                )
            }

            if (sunsetLabel != null) {
                CompactMetaToken(
                    icon = Icons.Rounded.NightsStay,
                    contentDescription = stringResource(R.string.obsidian_cd_sunset),
                    text = sunsetLabel,
                    iconTint = fullAccent,
                    textColor = palette.secondaryInk,
                    iconSize = sunMoonIconSize,
                    type = type,
                    textSizeSp = 13.5f,
                    lineHeightSp = 16.5f,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape((8f * scale).dp))
                    .then(if (onOpenBattery != null) Modifier.clickable(onClick = onOpenBattery) else Modifier),
            ) {
                CompactMetaToken(
                    icon = batteryIcon,
                    contentDescription = stringResource(
                        if (isCharging) R.string.cd_battery_charging else R.string.cd_battery_level,
                    ),
                    text = "$clampedBattery%",
                    iconTint = if (isCharging) fullAccent else palette.secondaryInk,
                    textColor = palette.secondaryInk,
                    iconSize = (16f * scale).dp,
                    type = type,
                    textSizeSp = 14f,
                    lineHeightSp = 17f,
                )
            }

            if (hasAlarm) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape((8f * scale).dp))
                        .then(if (onOpenAlarm != null) Modifier.clickable(onClick = onOpenAlarm) else Modifier),
                ) {
                    CompactMetaToken(
                        icon = Icons.Outlined.Alarm,
                        contentDescription = stringResource(R.string.cd_active_alarm),
                        text = nextAlarmText.orEmpty(),
                        iconTint = fullAccent,
                        textColor = palette.primaryInk,
                        iconSize = (14.5f * scale).dp,
                        type = type,
                        textSizeSp = 13f,
                        lineHeightSp = 16f,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactMetaToken(
    icon: ImageVector,
    contentDescription: String,
    text: String,
    iconTint: Color,
    textColor: Color,
    iconSize: Dp,
    type: ObsidianTypographyContext,
    textSizeSp: Float = 13.5f,
    lineHeightSp: Float = 16.5f,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
        Text(
            text = text,
            style = type.style(
                sizeSp = textSizeSp,
                lineHeightSp = lineHeightSp,
                color = textColor,
                tabular = true,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ObsidianWeatherModule(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    troughRadius: Dp,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onOpenWeather: (() -> Unit)?,
) {
    val loaded = weatherState as? WeatherState.Loaded
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val heroIconSize = (38f * scale).dp
    val upcomingFour = remember(loaded?.dailyForecasts) {
        loaded?.dailyForecasts?.drop(1)?.take(4).orEmpty()
    }
    val nextDayLabels = remember { resolveNextFourForecastDays() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("obsidian_weather_section")
            .then(
                if (onOpenWeather != null) {
                    Modifier
                        .clip(RoundedCornerShape(troughRadius))
                        .clickable(onClick = onOpenWeather)
                } else {
                    Modifier
                },
            ),
        verticalArrangement = Arrangement.spacedBy((8f * scale).dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("obsidian_weather_hero"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .obsidianRecessedTrough(
                        cornerRadius = troughRadius,
                        shadowDepth = ObsidianTokens.ShadowDepth,
                        palette = palette,
                    )
                    .padding(horizontal = (12f * scale).dp, vertical = (6f * scale).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
            ) {
                if (loaded != null) {
                    Text(
                        text = formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = false),
                        style = type.heroStyle(
                            sizeSp = 32f,
                            lineHeightSp = 34f,
                            letterSpacingSp = -1.0f,
                            color = palette.primaryInk,
                            tabular = true,
                        ),
                        maxLines = 1,
                    )
                    ObsidianMinimalWeatherIcon(
                        weatherCode = loaded.weatherCode,
                        isDay = loaded.isDay,
                        accentColor = palette.accentColor,
                        contentDescription = stringResource(R.string.cd_weather_icon),
                        modifier = Modifier.size(heroIconSize),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.obsidian_weather_placeholder_temp),
                        style = type.heroStyle(
                            sizeSp = 28f,
                            lineHeightSp = 30f,
                            color = palette.mutedInk,
                            tabular = true,
                        ),
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier.size(heroIconSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = when (weatherState) {
                                WeatherState.Unavailable -> Icons.Outlined.CloudOff
                                else -> Icons.Rounded.WbSunny
                            },
                            contentDescription = stringResource(R.string.cd_weather_icon),
                            tint = when (weatherState) {
                                WeatherState.Unavailable -> palette.mutedInk
                                else -> palette.accentColor.copy(alpha = 1f)
                            },
                            modifier = Modifier.size((26f * scale).dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width((8f * scale).dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy((3f * scale).dp),
            ) {
                if (loaded != null) {
                    val highTemp = todayForecast?.temperatureMaxC?.let {
                        formatCompactDegree(it, useFahrenheit, includeUnit = false)
                    }
                    val lowTemp = todayForecast?.temperatureMinC?.let {
                        formatCompactDegree(it, useFahrenheit, includeUnit = false)
                    }
                    val uvValue = loaded.uvIndex ?: todayForecast?.uvIndexMax
                    val precipValue = loaded.precipitationProbabilityPercent
                        ?: todayForecast?.precipitationProbabilityPercent

                    if (highTemp != null || lowTemp != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (highTemp != null) {
                                Text(
                                    text = stringResource(R.string.weather_high_badge, highTemp),
                                    style = type.style(sizeSp = 13.5f, color = palette.secondaryInk, tabular = true),
                                    maxLines = 1,
                                )
                            }
                            if (lowTemp != null) {
                                Text(
                                    text = stringResource(R.string.weather_low_badge, lowTemp),
                                    style = type.style(sizeSp = 13.5f, color = palette.mutedInk, tabular = true),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (uvValue != null || precipValue != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uvValue != null) {
                                Text(
                                    text = stringResource(R.string.weather_focus_uv_label, uvValue.roundToInt().toString()),
                                    style = type.style(sizeSp = 12.5f, color = palette.mutedInk, tabular = true),
                                    maxLines = 1,
                                )
                            }
                            if (precipValue != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WaterDrop,
                                        contentDescription = stringResource(R.string.cd_precip_probability),
                                        tint = palette.accentColor,
                                        modifier = Modifier.size((12.5f * scale).dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.obsidian_precip_format, precipValue.coerceIn(0, 100)),
                                        style = type.style(sizeSp = 12.5f, color = palette.accentColor, tabular = true),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = when (weatherState) {
                            WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
                            WeatherState.Loading -> stringResource(R.string.weather_loading)
                            WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
                            is WeatherState.Loaded -> ""
                        },
                        style = type.style(sizeSp = 12.5f, color = palette.secondaryInk),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (upcomingFour.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .obsidianRecessedTrough(
                        cornerRadius = troughRadius,
                        shadowDepth = ObsidianTokens.ShadowDepth,
                        palette = palette,
                    )
                    .padding(horizontal = (10f * scale).dp, vertical = (8f * scale).dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                upcomingFour.forEachIndexed { index, forecast ->
                    ForecastTroughColumn(
                        dayLabel = nextDayLabels.getOrElse(index) { "" },
                        forecast = forecast,
                        useFahrenheit = useFahrenheit,
                        palette = palette,
                        type = type,
                        scale = scale,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastTroughColumn(
    dayLabel: String,
    forecast: DailyWeatherForecast,
    useFahrenheit: Boolean,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((2.5f * scale).dp),
    ) {
        Text(
            text = dayLabel,
            style = type.style(
                sizeSp = 10.5f,
                lineHeightSp = 12f,
                letterSpacingSp = 0.6f,
                color = palette.mutedInk,
            ),
            maxLines = 1,
        )
        ObsidianMinimalWeatherIcon(
            weatherCode = forecast.weatherCode,
            isDay = true,
            accentColor = palette.accentColor,
            contentDescription = null,
            modifier = Modifier.size((24f * scale).dp),
        )
        Text(
            text = formatCompactDegree(forecast.temperatureMaxC, useFahrenheit, includeUnit = false),
            style = type.style(sizeSp = 13.5f, color = palette.primaryInk, tabular = true),
            maxLines = 1,
        )
        forecast.temperatureMinC?.let { minTemp ->
            Text(
                text = formatCompactDegree(minTemp, useFahrenheit, includeUnit = false),
                style = type.style(sizeSp = 12.5f, color = palette.mutedInk, tabular = true),
                maxLines = 1,
            )
        }
    }
}

@Immutable
private data class MinimalWeatherIconSpec(
    @DrawableRes val baseRes: Int,
    @DrawableRes val accentOverlayRes: Int? = null,
    val tintBaseWithAccent: Boolean = false,
)

@Composable
private fun ObsidianMinimalWeatherIcon(
    weatherCode: Int,
    isDay: Boolean,
    accentColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val iconSpec = remember(weatherCode, isDay) {
        resolveMinimalWeatherIconSpec(weatherCode = weatherCode, isDay = isDay)
    }
    val fullAccent = accentColor.copy(alpha = 1f)
    val accentFilter = remember(fullAccent) { ColorFilter.tint(fullAccent) }

    if (iconSpec.accentOverlayRes != null) {
        Box(modifier = modifier) {
            Image(
                painter = painterResource(id = iconSpec.accentOverlayRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = accentFilter,
                modifier = Modifier.matchParentSize(),
            )
            Image(
                painter = painterResource(id = iconSpec.baseRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.matchParentSize(),
            )
        }
    } else {
        Image(
            painter = painterResource(id = iconSpec.baseRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            colorFilter = if (iconSpec.tintBaseWithAccent) accentFilter else null,
            modifier = modifier,
        )
    }
}

private fun resolveMinimalWeatherIconSpec(weatherCode: Int, isDay: Boolean): MinimalWeatherIconSpec =
    when (weatherCode) {
        0 -> MinimalWeatherIconSpec(
            baseRes = if (isDay) R.drawable.ic_weather_min_sun else R.drawable.ic_weather_min_moon,
            tintBaseWithAccent = true,
        )
        1, 2 -> MinimalWeatherIconSpec(
            baseRes = R.drawable.ic_weather_min_partly_cloudy_cloud,
            accentOverlayRes = if (isDay) {
                R.drawable.ic_weather_min_partly_cloudy_sun
            } else {
                R.drawable.ic_weather_min_partly_cloudy_moon
            },
        )
        3 -> MinimalWeatherIconSpec(baseRes = R.drawable.ic_weather_min_cloudy)
        45, 48 -> MinimalWeatherIconSpec(baseRes = R.drawable.ic_weather_min_fog)
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> MinimalWeatherIconSpec(
            baseRes = R.drawable.ic_weather_min_rain,
        )
        71, 73, 75, 77, 85, 86 -> MinimalWeatherIconSpec(baseRes = R.drawable.ic_weather_min_snow)
        95, 96, 99 -> MinimalWeatherIconSpec(baseRes = R.drawable.ic_weather_min_storm)
        else -> MinimalWeatherIconSpec(
            baseRes = R.drawable.ic_weather_min_partly_cloudy_cloud,
            accentOverlayRes = if (isDay) {
                R.drawable.ic_weather_min_partly_cloudy_sun
            } else {
                R.drawable.ic_weather_min_partly_cloudy_moon
            },
        )
    }

@Composable
private fun ObsidianCalendarModule(
    viewMode: ObsidianCalendarViewMode,
    onViewModeChange: (ObsidianCalendarViewMode) -> Unit,
    selectedDateMillis: Long,
    eventCountsByDateKey: Map<String, Int>,
    enableCalendarProviderSync: Boolean,
    troughRadius: Dp,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onDateSelected: ((Long) -> Unit)?,
    onOpenCalendar: ((Long) -> Unit)?,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val locale = remember { Locale.getDefault() }
    var anchorMillis by remember(selectedDateMillis) { mutableStateOf(selectedDateMillis) }

    val selectedKey = remember(selectedDateMillis) { CalendarEventsRepository.formatDateKey(selectedDateMillis) }
    val todayKey = remember { CalendarEventsRepository.formatDateKey(System.currentTimeMillis()) }

    var hasCalendarPermission by remember(enableCalendarProviderSync) {
        mutableStateOf(
            enableCalendarProviderSync && CalendarEventsRepository.hasReadCalendarPermission(context),
        )
    }
    var providerEventCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var calendarChangeTick by remember { mutableIntStateOf(0) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCalendarPermission = granted || CalendarEventsRepository.hasReadCalendarPermission(context)
        if (!hasCalendarPermission) {
            providerEventCounts = emptyMap()
        }
    }

    DisposableEffect(lifecycleOwner, enableCalendarProviderSync, context) {
        if (!enableCalendarProviderSync) {
            return@DisposableEffect onDispose {}
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = CalendarEventsRepository.hasReadCalendarPermission(context)
                hasCalendarPermission = granted
                if (!granted) {
                    providerEventCounts = emptyMap()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(enableCalendarProviderSync, context) {
        if (enableCalendarProviderSync &&
            !hasCalendarPermission &&
            !CalendarEventsRepository.hasAutoPromptedPermission(context)
        ) {
            CalendarEventsRepository.markAutoPromptedPermission(context)
            runCatching {
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
        }
    }

    LaunchedEffect(enableCalendarProviderSync, hasCalendarPermission, context) {
        if (enableCalendarProviderSync && hasCalendarPermission) {
            CalendarEventsRepository.observeCalendarChanges(context).collect {
                calendarChangeTick++
            }
        }
    }

    val visibleRange = remember(anchorMillis, viewMode, locale) {
        computeVisibleCalendarRange(
            anchorMillis = anchorMillis,
            viewMode = viewMode,
            locale = locale,
        )
    }

    LaunchedEffect(enableCalendarProviderSync, hasCalendarPermission, visibleRange, calendarChangeTick, context) {
        providerEventCounts = if (enableCalendarProviderSync && hasCalendarPermission) {
            CalendarEventsRepository.queryEventCountsForRange(
                context = context,
                startMillis = visibleRange.first,
                endMillis = visibleRange.second,
            )
        } else {
            emptyMap()
        }
    }

    val effectiveEventCounts = if (enableCalendarProviderSync) {
        if (hasCalendarPermission) providerEventCounts else emptyMap()
    } else {
        eventCountsByDateKey
    }

    val headerLabel = remember(anchorMillis, locale) {
        val cal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
        SimpleDateFormat("MMM yyyy", locale).format(cal.time)
    }

    val weekdayHeaders = remember(locale) {
        val cal = Calendar.getInstance(locale)
        val firstDay = cal.firstDayOfWeek
        val fmt = SimpleDateFormat("EEE", locale)
        (0..6).map { offset ->
            cal.set(Calendar.DAY_OF_WEEK, ((firstDay - 1 + offset) % 7) + 1)
            fmt.format(cal.time).trimEnd('.').take(1).uppercase(locale)
        }
    }

    val calendarRows = remember(anchorMillis, viewMode, todayKey, effectiveEventCounts, locale) {
        buildCalendarRows(
            anchorMillis = anchorMillis,
            viewMode = viewMode,
            todayKey = todayKey,
            eventCountsByDateKey = effectiveEventCounts,
            locale = locale,
        )
    }

    fun shiftPeriod(delta: Int) {
        val cal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
        if (viewMode == ObsidianCalendarViewMode.WEEK) {
            cal.add(Calendar.WEEK_OF_YEAR, delta)
        } else {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, delta)
        }
        anchorMillis = cal.timeInMillis
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy((12f * scale).dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            CalendarModeTogglePill(
                viewMode = viewMode,
                onViewModeChange = onViewModeChange,
                palette = palette,
                type = type,
                scale = scale,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((2f * scale).dp),
            ) {
                ObsidianNavArrowButton(
                    directionLeft = true,
                    contentDescription = stringResource(R.string.obsidian_cd_calendar_prev),
                    palette = palette,
                    scale = scale,
                    testTag = "obsidian_calendar_prev",
                    onClick = { shiftPeriod(-1) },
                )
                ObsidianNavArrowButton(
                    directionLeft = false,
                    contentDescription = stringResource(R.string.obsidian_cd_calendar_next),
                    palette = palette,
                    scale = scale,
                    testTag = "obsidian_calendar_next",
                    onClick = { shiftPeriod(1) },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("obsidian_calendar_section")
                .obsidianRecessedTrough(
                    cornerRadius = troughRadius,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                )
                .then(
                    if (onOpenCalendar != null) {
                        Modifier
                            .clip(RoundedCornerShape(troughRadius))
                            .clickable { onOpenCalendar(selectedDateMillis) }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = (12f * scale).dp, vertical = (12f * scale).dp),
            verticalArrangement = Arrangement.spacedBy((8f * scale).dp),
        ) {
            Text(
                text = headerLabel,
                style = type.style(sizeSp = 12f, letterSpacingSp = 0.2f, color = palette.secondaryInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = (6f * scale).dp)
                    .clip(RoundedCornerShape((6f * scale).dp))
                    .then(
                        if (onOpenCalendar != null) {
                            Modifier.clickable { onOpenCalendar(selectedDateMillis) }
                        } else {
                            Modifier
                        },
                    ),
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        style = type.style(sizeSp = 10f, letterSpacingSp = 0.5f, color = palette.mutedInk),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                }
            }

            AnimatedContent(
                targetState = calendarRows,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "obsidian_calendar_rows",
            ) { rows ->
                Column(verticalArrangement = Arrangement.spacedBy((4f * scale).dp)) {
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            week.forEach { cell ->
                                CalendarDayCellItem(
                                    cell = cell,
                                    isSelected = cell.dateKey == selectedKey,
                                    palette = palette,
                                    type = type,
                                    scale = scale,
                                    onClick = {
                                        onDateSelected?.invoke(cell.millis)
                                        onOpenCalendar?.invoke(cell.millis)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ObsidianNavArrowButton(
    directionLeft: Boolean,
    contentDescription: String,
    palette: ObsidianResolvedPalette,
    scale: Float,
    testTag: String,
    onClick: () -> Unit,
) {
    val buttonSize = (38f * scale).dp
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .testTag(testTag)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = (22f * scale).dp),
                onClick = onClick,
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .obsidianRaisedControl(
                    cornerRadius = buttonSize * 0.5f,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                    dropOffsetX = 4.dp,
                    dropOffsetY = 5.dp,
                    dropBlur = 9.dp,
                    highlightOffset = 2.5.dp,
                ),
        ) {
            val strokeColor = palette.secondaryInk.copy(alpha = 0.85f)
            Canvas(modifier = Modifier.size((13f * scale).dp)) {
                val w = size.width
                val h = size.height
                val path = if (directionLeft) {
                    Path().apply {
                        moveTo(w * 0.68f, h * 0.14f)
                        lineTo(w * 0.28f, h * 0.50f)
                        lineTo(w * 0.68f, h * 0.86f)
                    }
                } else {
                    Path().apply {
                        moveTo(w * 0.32f, h * 0.14f)
                        lineTo(w * 0.72f, h * 0.50f)
                        lineTo(w * 0.32f, h * 0.86f)
                    }
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(
                        width = (1.3f * scale).dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}

@Composable
private fun CalendarModeTogglePill(
    viewMode: ObsidianCalendarViewMode,
    onViewModeChange: (ObsidianCalendarViewMode) -> Unit,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
) {
    val trackHeight = (38f * scale).dp
    val trackPadding = (2f * scale).dp
    val thumbHeight = trackHeight - (trackPadding * 2f)
    val segmentWidth = (58f * scale).dp
    val trackWidth = (segmentWidth * 2f) + (trackPadding * 2f)
    val locale = remember { Locale.getDefault() }

    val thumbOffsetX by animateDpAsState(
        targetValue = if (viewMode == ObsidianCalendarViewMode.WEEK) 0.dp else segmentWidth,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "obsidian_cal_mode_thumb_offset",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(trackWidth)
            .heightIn(min = 48.dp),
    ) {
        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(trackHeight)
                .obsidianRecessedTrough(
                    cornerRadius = trackHeight * 0.5f,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                    maxShadowDepthDp = 8.dp,
                )
                .clip(CircleShape)
                .padding(trackPadding),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetX)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .obsidianRaisedControl(
                        cornerRadius = thumbHeight * 0.5f,
                        shadowDepth = ObsidianTokens.ShadowDepth,
                        palette = palette,
                        dropOffsetX = if (viewMode == ObsidianCalendarViewMode.WEEK) 3.5.dp else (-3.5).dp,
                        dropOffsetY = 2.5.dp,
                        dropBlur = 8.dp,
                        dropAlphaMultiplier = 1.15f,
                        highlightOffset = 0.dp,
                    ),
            )
        }

        Row(
            modifier = Modifier
                .width(trackWidth)
                .heightIn(min = 48.dp)
                .padding(horizontal = trackPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CalendarModeSegment(
                label = stringResource(R.string.obsidian_calendar_week).uppercase(locale),
                selected = viewMode == ObsidianCalendarViewMode.WEEK,
                palette = palette,
                type = type,
                testTag = "obsidian_calendar_mode_week",
                onClick = { onViewModeChange(ObsidianCalendarViewMode.WEEK) },
                modifier = Modifier.weight(1f),
            )
            CalendarModeSegment(
                label = stringResource(R.string.obsidian_calendar_month).uppercase(locale),
                selected = viewMode == ObsidianCalendarViewMode.MONTH,
                palette = palette,
                type = type,
                testTag = "obsidian_calendar_mode_month",
                onClick = { onViewModeChange(ObsidianCalendarViewMode.MONTH) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CalendarModeSegment(
    label: String,
    selected: Boolean,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor by animateColorAsState(
        targetValue = if (selected) palette.primaryInk.copy(alpha = 0.90f) else palette.mutedInk.copy(alpha = 0.34f),
        animationSpec = tween(160),
        label = "obsidian_cal_mode_ink",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Text(
            text = label,
            style = type.style(
                sizeSp = 9.5f,
                lineHeightSp = 11f,
                letterSpacingSp = 0.65f,
                color = textColor,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun CalendarDayCellItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val circleSize = (30f * scale).dp
    val ringStrokeSelected = (0.95f * scale).coerceAtLeast(0.75f).dp
    val ringStrokeToday = (0.75f * scale).coerceAtLeast(0.6f).dp
    val textColor = when {
        isSelected || cell.isToday -> palette.primaryInk.copy(alpha = 0.94f)
        cell.inCurrentMonth -> palette.primaryInk.copy(alpha = 0.80f)
        else -> palette.mutedInk.copy(alpha = 0.28f)
    }
    val hasEvents = cell.eventCount > 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .heightIn(min = (36f * scale).dp)
            .clip(RoundedCornerShape((10f * scale).dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .then(
                    when {
                        isSelected -> Modifier.border(
                            width = ringStrokeSelected,
                            color = palette.accentColor.copy(alpha = 0.78f),
                            shape = CircleShape,
                        )
                        cell.isToday -> Modifier.border(
                            width = ringStrokeToday,
                            color = palette.accentColor.copy(alpha = 0.36f),
                            shape = CircleShape,
                        )
                        else -> Modifier
                    },
                ),
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                style = type.style(sizeSp = 12f, lineHeightSp = 14f, color = textColor, tabular = true),
                maxLines = 1,
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.height((5f * scale).dp),
        ) {
            if (hasEvents) {
                Box(
                    modifier = Modifier
                        .size((3.5f * scale).dp)
                        .clip(CircleShape)
                        .background(
                            if (cell.inCurrentMonth) {
                                palette.accentColor.copy(alpha = 0.75f)
                            } else {
                                palette.mutedInk.copy(alpha = 0.35f)
                            },
                        ),
                )
            }
        }
    }
}

private fun resolveBatteryIcon(batteryPercent: Int, isCharging: Boolean): ImageVector = when {
    isCharging -> Icons.Outlined.BatteryChargingFull
    batteryPercent <= 15 -> Icons.Outlined.BatteryAlert
    batteryPercent >= 90 -> Icons.Outlined.BatteryFull
    else -> Icons.Outlined.BatteryStd
}

private fun formatIsoSunTime(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val timePart = iso.substringAfter('T', missingDelimiterValue = "").take(5)
    if (timePart.length != 5 || timePart[2] != ':') return null
    val hour = timePart.substring(0, 2).toIntOrNull() ?: return null
    val minute = timePart.substring(3, 5).toIntOrNull() ?: return null
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return SimpleDateFormat("h:mm", Locale.getDefault()).format(cal.time)
}

private fun computeVisibleCalendarRange(
    anchorMillis: Long,
    viewMode: ObsidianCalendarViewMode,
    locale: Locale,
): Pair<Long, Long> {
    val anchorCal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
    val firstDayOfWeek = anchorCal.firstDayOfWeek

    val startCal = (anchorCal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val totalDays = when (viewMode) {
        ObsidianCalendarViewMode.WEEK -> {
            val offsetFromWeekStart = (startCal.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            startCal.add(Calendar.DAY_OF_YEAR, -offsetFromWeekStart)
            7
        }

        ObsidianCalendarViewMode.MONTH -> {
            startCal.set(Calendar.DAY_OF_MONTH, 1)
            val leadingDays = (startCal.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            val daysInMonth = startCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val totalWeeks = ((leadingDays + daysInMonth + 6) / 7).coerceIn(4, 6)
            startCal.add(Calendar.DAY_OF_YEAR, -leadingDays)
            totalWeeks * 7
        }
    }

    val startMillis = startCal.timeInMillis
    val endCal = (startCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, totalDays - 1)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return startMillis to endCal.timeInMillis
}

private fun buildCalendarRows(
    anchorMillis: Long,
    viewMode: ObsidianCalendarViewMode,
    todayKey: String,
    eventCountsByDateKey: Map<String, Int>,
    locale: Locale,
): List<List<CalendarDayCell>> {
    val anchorCal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
    val targetMonth = anchorCal.get(Calendar.MONTH)
    val firstDayOfWeek = anchorCal.firstDayOfWeek

    val cursor = (anchorCal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    return when (viewMode) {
        ObsidianCalendarViewMode.WEEK -> {
            val offsetFromWeekStart = (cursor.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            cursor.add(Calendar.DAY_OF_YEAR, -offsetFromWeekStart)
            listOf(
                (0..6).map {
                    val key = CalendarEventsRepository.formatDateKey(cursor.timeInMillis)
                    val cell = CalendarDayCell(
                        millis = cursor.timeInMillis,
                        dateKey = key,
                        dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
                        inCurrentMonth = cursor.get(Calendar.MONTH) == targetMonth,
                        isToday = key == todayKey,
                        eventCount = eventCountsByDateKey[key] ?: 0,
                    )
                    cursor.add(Calendar.DAY_OF_YEAR, 1)
                    cell
                },
            )
        }

        ObsidianCalendarViewMode.MONTH -> {
            cursor.set(Calendar.DAY_OF_MONTH, 1)
            val leadingDays = (cursor.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            val daysInMonth = cursor.getActualMaximum(Calendar.DAY_OF_MONTH)
            val totalWeeks = ((leadingDays + daysInMonth + 6) / 7).coerceIn(4, 6)
            cursor.add(Calendar.DAY_OF_YEAR, -leadingDays)

            (0 until totalWeeks).map {
                (0..6).map {
                    val key = CalendarEventsRepository.formatDateKey(cursor.timeInMillis)
                    val cell = CalendarDayCell(
                        millis = cursor.timeInMillis,
                        dateKey = key,
                        dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
                        inCurrentMonth = cursor.get(Calendar.MONTH) == targetMonth,
                        isToday = key == todayKey,
                        eventCount = eventCountsByDateKey[key] ?: 0,
                    )
                    cursor.add(Calendar.DAY_OF_YEAR, 1)
                    cell
                }
            }
        }
    }
}
