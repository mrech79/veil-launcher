package com.example.ui.components

import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.model.ClockStyleId
import com.example.model.StackedWidgetPage
import com.example.model.WeatherState
import com.example.model.WidgetSlotConfig
import com.example.ui.theme.CaveatFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

const val BUILTIN_HEADER_WIDGET_KEY = "builtin_header"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopHeaderWidget(
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    shortDateText: String,
    nextAlarmText: String?,
    clockStyleId: String,
    showClockAlarm: Boolean,
    showClockBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    fontScale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    topOffsetDp: Float,
    builtInOffsetXDp: Float,
    builtInWidthFraction: Float,
    builtInStackable: Boolean,
    builtInStackedPages: List<StackedWidgetPage>,
    showBuiltInClock: Boolean,
    showBuiltInWeather: Boolean,
    headerWidgets: List<WidgetSlotConfig>,
    editingWidgetKey: String?,
    widgetHost: LauncherWidgetHost,
    onEnterWidgetEditMode: (String) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onCommitBuiltInHeaderTransform: (
        topOffsetDp: Float,
        offsetXDp: Float,
        fontScale: Float,
        widthFraction: Float,
    ) -> Unit,
    onSetBuiltInStackable: (Boolean) -> Unit,
    onRequestAddBuiltInStackPage: () -> Unit,
    onRemoveBuiltInStackPage: (StackedWidgetPage) -> Unit,
    onOpenClockSettings: () -> Unit,
    onUpdateHeaderWidgetLayout: (
        widgetId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit,
    onSetHeaderWidgetStackable: (widgetId: String, stackable: Boolean) -> Unit,
    onRequestAddHeaderStackPage: (widgetId: String) -> Unit,
    onRemoveHeaderStackPage: (widgetId: String, page: StackedWidgetPage) -> Unit,
    onMergeHeaderWidgets: (targetWidgetId: String, sourceWidgetId: String) -> Unit,
    onRemoveHeaderWidget: (WidgetSlotConfig) -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.62f),
            offset = Offset(0f, 2f),
            blurRadius = 10f,
        )
    }

    var liveTopOffsetDp by remember { mutableFloatStateOf(topOffsetDp) }
    var liveOffsetXDp by remember { mutableFloatStateOf(builtInOffsetXDp) }
    var liveFontScale by remember { mutableFloatStateOf(fontScale) }
    var liveWidthFraction by remember { mutableFloatStateOf(builtInWidthFraction) }
    var isBuiltInDragging by remember { mutableStateOf(false) }

    LaunchedEffect(topOffsetDp, builtInOffsetXDp, fontScale, builtInWidthFraction, isBuiltInDragging) {
        if (!isBuiltInDragging) {
            liveTopOffsetDp = topOffsetDp.coerceIn(0f, 260f)
            liveOffsetXDp = builtInOffsetXDp.coerceIn(-120f, 160f)
            liveFontScale = fontScale.coerceIn(0.75f, 1.45f)
            liveWidthFraction = builtInWidthFraction.coerceIn(0.45f, 1.0f)
        }
    }

    val isBuiltInEditing = editingWidgetKey == BUILTIN_HEADER_WIDGET_KEY
    val latestBuiltInEditing by rememberUpdatedState(isBuiltInEditing)
    val latestCommitBuiltIn by rememberUpdatedState(onCommitBuiltInHeaderTransform)
    val builtInScaleAnim by animateFloatAsState(
        targetValue = if (isBuiltInEditing) 1.015f else 1f,
        animationSpec = spring(),
        label = "builtin_header_edit_scale",
    )

    val widgetBoundsMap = remember { mutableStateMapOf<String, Rect>() }
    var activeDragWidgetId by remember { mutableStateOf<String?>(null) }
    var hoveredMergeTargetId by remember { mutableStateOf<String?>(null) }

    fun findDropTargetId(sourceId: String, center: Offset): String? {
        return headerWidgets.firstOrNull { candidate ->
            if (candidate.id == sourceId) return@firstOrNull false
            if (candidate.resolvedPages().size >= WidgetSlotConfig.MAX_HEADER_STACK_SIZE) return@firstOrNull false
            val rect = widgetBoundsMap[candidate.id] ?: return@firstOrNull false
            rect.contains(center)
        }?.id
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_header_widget"),
    ) {
        // Vertical top spacing controlled by dragging the built-in header;
        // pushing this spacer down pushes everything below cleanly.
        Spacer(modifier = Modifier.height((16f + liveTopOffsetDp).coerceAtLeast(8f).dp))

        if (showBuiltInClock || showBuiltInWeather || builtInStackedPages.isNotEmpty()) {
            val clampedScale = liveFontScale.coerceIn(0.75f, 1.45f)
            val totalBuiltInPages = 1 + builtInStackedPages.size
            val showAsStack = builtInStackable || builtInStackedPages.isNotEmpty()
            val pagerState = rememberPagerState(pageCount = { totalBuiltInPages })
            val currentPageIndex = pagerState.currentPage.coerceIn(0, (totalBuiltInPages - 1).coerceAtLeast(0))
            val currentExtraPage = if (currentPageIndex > 0) {
                builtInStackedPages.getOrNull(currentPageIndex - 1)
            } else {
                null
            }
            val hasCustomBuiltInLayout = topOffsetDp > 1f || abs(builtInOffsetXDp) > 1f ||
                builtInWidthFraction < 0.99f || abs(fontScale - 1.0f) > 0.02f

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isBuiltInEditing || isBuiltInDragging) 12f else 0f),
            ) {
                val containerMaxWidth = maxWidth
                val targetWidth = containerMaxWidth * liveWidthFraction.coerceIn(0.45f, 1.0f)

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = with(density) { liveOffsetXDp.dp.roundToPx() },
                                y = 0,
                            )
                        }
                        .width(targetWidth)
                        .graphicsLayer {
                            scaleX = builtInScaleAnim
                            scaleY = builtInScaleAnim
                        }
                        .pointerInput(BUILTIN_HEADER_WIDGET_KEY) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                if (latestBuiltInEditing) return@awaitEachGesture

                                val touchSlop = viewConfiguration.touchSlop
                                val longPressMs = viewConfiguration.longPressTimeoutMillis
                                val downPos = down.position
                                var movedTooFar = false

                                val earlyExit = withTimeoutOrNull(longPressMs) {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        if ((change.position - downPos).getDistance() > touchSlop) {
                                            movedTooFar = true
                                            break
                                        }
                                    }
                                    true
                                }

                                if (earlyExit == null && !movedTooFar) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isBuiltInDragging = true
                                    onEnterWidgetEditMode(BUILTIN_HEADER_WIDGET_KEY)

                                    var lastPos = downPos
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            isBuiltInDragging = false
                                            latestCommitBuiltIn(
                                                liveTopOffsetDp,
                                                liveOffsetXDp,
                                                liveFontScale,
                                                liveWidthFraction,
                                            )
                                            break
                                        }
                                        val delta = change.position - lastPos
                                        lastPos = change.position
                                        if (delta != Offset.Zero) {
                                            liveOffsetXDp = (liveOffsetXDp + delta.x / density.density).coerceIn(-120f, 160f)
                                            liveTopOffsetDp = (liveTopOffsetDp + delta.y / density.density).coerceIn(0f, 260f)
                                        }
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                        .then(
                            if (isBuiltInEditing) {
                                Modifier
                                    .border(2.dp, accentColor.copy(alpha = 0.92f), RoundedCornerShape(18.dp))
                                    .background(Color.Black.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        @Composable
                        fun BuiltInHeaderPrimaryPage() {
                            val isCenteredStacked = clockStyleId == ClockStyleId.STACKED_THIN ||
                                clockStyleId == ClockStyleId.STACKED_SOFT
                            Column(
                                horizontalAlignment = if (isCenteredStacked) Alignment.CenterHorizontally else Alignment.Start,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (showBuiltInClock) {
                                    StyledClockContent(
                                        clockStyleId = clockStyleId,
                                        timeText = timeText,
                                        dateText = dateText,
                                        weekdayShortText = weekdayShortText,
                                        shortDateText = shortDateText,
                                        nextAlarmText = nextAlarmText,
                                        showAlarm = showClockAlarm,
                                        showBattery = showClockBattery,
                                        batteryPercent = batteryPercent,
                                        isCharging = isCharging,
                                        scale = clampedScale,
                                        clockPrimaryFontScale = clockPrimaryFontScale,
                                        clockSecondaryFontScale = clockSecondaryFontScale,
                                        textShadow = textShadow,
                                        onClick = {
                                            if (!isBuiltInEditing) onOpenClockSettings()
                                        },
                                    )
                                }

                                if (showBuiltInWeather) {
                                    if (showBuiltInClock) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) {
                                                if (!isBuiltInEditing) {
                                                    when (weatherState) {
                                                        is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                                                        else -> onRefreshWeather()
                                                    }
                                                }
                                            }
                                            .padding(vertical = 2.dp)
                                            .testTag("header_weather_button"),
                                    ) {
                                        val metaStyle = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (12f * clampedScale).sp,
                                            lineHeight = (16f * clampedScale).sp,
                                            shadow = textShadow,
                                        )
                                        when (weatherState) {
                                            is WeatherState.Loaded -> {
                                                val displayTemp = if (useFahrenheit) {
                                                    "${(weatherState.temperatureC * 9.0 / 5.0 + 32.0).roundToInt()}°F"
                                                } else {
                                                    "${weatherState.temperatureC.roundToInt()}°C"
                                                }
                                                Icon(
                                                    imageVector = widgetWeatherIconForCode(weatherState.weatherCode),
                                                    contentDescription = stringResource(R.string.cd_weather_icon),
                                                    tint = VeilSilver.copy(alpha = 0.94f),
                                                    modifier = Modifier.size((15f * clampedScale).dp),
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = "$displayTemp ${weatherState.summary}",
                                                    style = metaStyle,
                                                    color = VeilSilver.copy(alpha = 0.94f),
                                                )
                                            }
                                            WeatherState.Loading -> {
                                                Text(
                                                    text = stringResource(R.string.weather_loading),
                                                    style = metaStyle,
                                                    color = VeilMutedSilver,
                                                )
                                            }
                                            WeatherState.NeedsPermission -> {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = stringResource(R.string.cd_weather_icon),
                                                    tint = accentColor,
                                                    modifier = Modifier.size((14f * clampedScale).dp),
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = stringResource(R.string.weather_tap_enable),
                                                    style = metaStyle,
                                                    color = accentColor,
                                                )
                                            }
                                            WeatherState.Unavailable -> {
                                                Text(
                                                    text = stringResource(R.string.weather_unavailable),
                                                    style = metaStyle,
                                                    color = VeilMutedSilver,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showAsStack && builtInStackedPages.isNotEmpty()) {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !isBuiltInEditing,
                                modifier = Modifier.fillMaxWidth(),
                            ) { pageIndex ->
                                if (pageIndex == 0) {
                                    BuiltInHeaderPrimaryPage()
                                } else {
                                    val extraPage = builtInStackedPages[pageIndex - 1]
                                    SingleWidgetPageContent(
                                        page = extraPage,
                                        targetHeightDp = extraPage.minHeightDp,
                                        useExplicitHeight = false,
                                        explicitHeightDp = extraPage.minHeightDp,
                                        isEditing = isBuiltInEditing,
                                        widgetHost = widgetHost,
                                        timeText = timeText,
                                        dateText = dateText,
                                        weekdayShortText = weekdayShortText,
                                        shortDateText = shortDateText,
                                        nextAlarmText = nextAlarmText,
                                        clockStyleId = clockStyleId,
                                        showClockAlarm = showClockAlarm,
                                        showClockBattery = showClockBattery,
                                        batteryPercent = batteryPercent,
                                        isCharging = isCharging,
                                        weatherState = weatherState,
                                        useFahrenheit = useFahrenheit,
                                        fontScale = clampedScale,
                                        clockPrimaryFontScale = clockPrimaryFontScale,
                                        clockSecondaryFontScale = clockSecondaryFontScale,
                                        compact = false,
                                        onOpenClockSettings = onOpenClockSettings,
                                        onRequestWeatherPermission = onRequestWeatherPermission,
                                        onRefreshWeather = onRefreshWeather,
                                    )
                                }
                            }
                        } else {
                            BuiltInHeaderPrimaryPage()
                        }

                        if (builtInStackedPages.isNotEmpty() || (builtInStackable && isBuiltInEditing)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                            ) {
                                repeat(totalBuiltInPages) { idx ->
                                    val active = idx == currentPageIndex
                                    Box(
                                        modifier = Modifier
                                            .height(5.dp)
                                            .width(if (active) 18.dp else 5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (active) accentColor else VeilSilver.copy(alpha = 0.42f),
                                            )
                                            .clickable {
                                                coroutineScope.launch {
                                                    pagerState.animateScrollToPage(idx)
                                                }
                                            },
                                    )
                                }
                            }
                        }
                    }

                    if (isBuiltInEditing) {
                        // Body drag overlay in edit mode
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .pointerInput(BUILTIN_HEADER_WIDGET_KEY) {
                                    detectDragGestures(
                                        onDragStart = { isBuiltInDragging = true },
                                        onDragCancel = { isBuiltInDragging = false },
                                        onDragEnd = {
                                            isBuiltInDragging = false
                                            latestCommitBuiltIn(
                                                liveTopOffsetDp,
                                                liveOffsetXDp,
                                                liveFontScale,
                                                liveWidthFraction,
                                            )
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            liveOffsetXDp = (liveOffsetXDp + dragAmount.x / density.density).coerceIn(-120f, 160f)
                                            liveTopOffsetDp = (liveTopOffsetDp + dragAmount.y / density.density).coerceIn(0f, 260f)
                                        },
                                    )
                                },
                        )

                        // Top resize handle adjusts top position / vertical nudge
                        ResizeHandleEdge(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = (-24).dp),
                            onDragDelta = { delta ->
                                val deltaDp = delta.y / density.density
                                liveTopOffsetDp = (liveTopOffsetDp + deltaDp).coerceIn(0f, 260f)
                            },
                            onDragFinished = {
                                latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                            },
                        )

                        // Bottom resize handle adjusts header font / widget scale
                        ResizeHandleEdge(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 24.dp),
                            onDragDelta = { delta ->
                                val deltaDp = delta.y / density.density
                                liveFontScale = (liveFontScale + deltaDp / 140f).coerceIn(0.75f, 1.45f)
                            },
                            onDragFinished = {
                                latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                            },
                        )

                        // Right resize handle adjusts header width fraction
                        ResizeHandleEdge(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = 24.dp),
                            onDragDelta = { delta ->
                                val deltaDp = delta.x / density.density
                                val maxWidthDp = containerMaxWidth.value.coerceAtLeast(120f)
                                liveWidthFraction = (liveWidthFraction + deltaDp / maxWidthDp).coerceIn(0.45f, 1.0f)
                            },
                            onDragFinished = {
                                latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                            },
                        )

                        // Left resize handle adjusts width fraction & X offset simultaneously
                        ResizeHandleEdge(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (-24).dp),
                            onDragDelta = { delta ->
                                val deltaDp = delta.x / density.density
                                val maxWidthDp = containerMaxWidth.value.coerceAtLeast(120f)
                                val oldFraction = liveWidthFraction
                                val nextFraction = (oldFraction - deltaDp / maxWidthDp).coerceIn(0.45f, 1.0f)
                                val actualDeltaDp = (oldFraction - nextFraction) * maxWidthDp
                                liveWidthFraction = nextFraction
                                liveOffsetXDp = (liveOffsetXDp + actualDeltaDp).coerceIn(-120f, 160f)
                            },
                            onDragFinished = {
                                latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                            },
                        )

                        Popup(
                            alignment = Alignment.BottomCenter,
                            offset = IntOffset(0, with(density) { 48.dp.roundToPx() }),
                            properties = PopupProperties(focusable = false),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = VeilDarkGlassDeep,
                                border = BorderStroke(1.dp, VeilHairlineStrong),
                                shadowElevation = 10.dp,
                                modifier = Modifier.testTag("builtin_header_edit_toolbar"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    // Stackable toggle + count
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (showAsStack) accentColor.copy(alpha = 0.18f) else Color.Transparent,
                                            )
                                            .clickable { onSetBuiltInStackable(!builtInStackable) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("builtin_header_stack_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Layers,
                                            contentDescription = stringResource(R.string.widget_stack_toggle),
                                            tint = if (showAsStack) accentColor else VeilSilver,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.widget_stack_count,
                                                totalBuiltInPages,
                                                WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (showAsStack) accentColor else VeilSilver,
                                        )
                                    }

                                    // Add widget to built-in stack (up to 4)
                                    if (totalBuiltInPages < WidgetSlotConfig.MAX_HEADER_STACK_SIZE) {
                                        IconButton(
                                            onClick = onRequestAddBuiltInStackPage,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("builtin_header_add_stack"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = stringResource(R.string.widget_stack_add),
                                                tint = accentColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    // Remove current extra page from stack (if viewing page > 0)
                                    if (currentExtraPage != null) {
                                        IconButton(
                                            onClick = { onRemoveBuiltInStackPage(currentExtraPage) },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("builtin_header_remove_stack_page"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Remove,
                                                contentDescription = stringResource(R.string.widget_stack_remove_page),
                                                tint = VeilMutedSilver,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    if (hasCustomBuiltInLayout) {
                                        IconButton(
                                            onClick = {
                                                liveTopOffsetDp = 0f
                                                liveOffsetXDp = 0f
                                                liveFontScale = 1.0f
                                                liveWidthFraction = 1.0f
                                                latestCommitBuiltIn(0f, 0f, 1.0f, 1.0f)
                                            },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = stringResource(R.string.widget_reset_layout),
                                                tint = VeilMutedSilver,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onExitWidgetEditMode,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.2f)),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = stringResource(R.string.widget_edit_done),
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (headerWidgets.isNotEmpty()) {
            if (showBuiltInClock || showBuiltInWeather) {
                Spacer(modifier = Modifier.height(14.dp))
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                headerWidgets.forEach { slot ->
                    val widgetKey = "header_${slot.id}"
                    WidgetSlotView(
                        slot = slot,
                        widgetHost = widgetHost,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayShortText = weekdayShortText,
                        shortDateText = shortDateText,
                        nextAlarmText = nextAlarmText,
                        clockStyleId = clockStyleId,
                        showClockAlarm = showClockAlarm,
                        showClockBattery = showClockBattery,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        fontScale = liveFontScale,
                        clockPrimaryFontScale = clockPrimaryFontScale,
                        clockSecondaryFontScale = clockSecondaryFontScale,
                        compact = false,
                        widgetKey = widgetKey,
                        isEditing = editingWidgetKey == widgetKey,
                        isDropTargetHighlighted = hoveredMergeTargetId == slot.id && activeDragWidgetId != slot.id,
                        maxStackSize = WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
                        onEnterEditMode = { onEnterWidgetEditMode(widgetKey) },
                        onExitEditMode = onExitWidgetEditMode,
                        onCommitLayout = { wf, ch, ox, oy ->
                            onUpdateHeaderWidgetLayout(slot.id, wf, ch, ox, oy)
                        },
                        onToggleStackable = { stackable ->
                            onSetHeaderWidgetStackable(slot.id, stackable)
                        },
                        onRequestAddStackPage = {
                            onRequestAddHeaderStackPage(slot.id)
                        },
                        onRemoveStackPage = { page ->
                            onRemoveHeaderStackPage(slot.id, page)
                        },
                        onDeleteWidget = {
                            onRemoveHeaderWidget(slot)
                        },
                        onBoundsChanged = { rect ->
                            widgetBoundsMap[slot.id] = rect
                        },
                        onDragCenterChanged = { center ->
                            if (center == null) {
                                activeDragWidgetId = null
                                hoveredMergeTargetId = null
                            } else {
                                activeDragWidgetId = slot.id
                                hoveredMergeTargetId = findDropTargetId(slot.id, center)
                            }
                        },
                        onDragDroppedAtCenter = { center ->
                            val targetId = findDropTargetId(slot.id, center)
                            activeDragWidgetId = null
                            hoveredMergeTargetId = null
                            if (targetId != null) {
                                onMergeHeaderWidgets(targetId, slot.id)
                                true
                            } else {
                                false
                            }
                        },
                        onOpenClockSettings = onOpenClockSettings,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onRefreshWeather = onRefreshWeather,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyledClockContent(
    clockStyleId: String,
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    shortDateText: String,
    nextAlarmText: String?,
    showAlarm: Boolean,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    textShadow: Shadow?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeWeekday = weekdayShortText.ifBlank { dateText.take(3) }
    val safeShortDate = shortDateText.ifBlank { dateText }
    val primaryScale = scale * clockPrimaryFontScale.coerceIn(0.65f, 1.65f)
    val secondaryScale = scale * clockSecondaryFontScale.coerceIn(0.65f, 1.65f)
    val isStackedStyle = clockStyleId == ClockStyleId.STACKED_THIN ||
        clockStyleId == ClockStyleId.STACKED_SOFT

    Column(
        horizontalAlignment = if (isStackedStyle) Alignment.CenterHorizontally else Alignment.Start,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .testTag("header_clock_text"),
    ) {
        when (clockStyleId) {
            ClockStyleId.STACKED_THIN, ClockStyleId.STACKED_SOFT -> {
                val isSoft = clockStyleId == ClockStyleId.STACKED_SOFT
                val density = LocalDensity.current
                var statusBarHeightPx by remember { mutableFloatStateOf(0f) }
                val cutPaddingPx = with(density) { (2f * secondaryScale).dp.toPx() }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    // Offscreen layer so BlendMode.Clear punches a 100% transparent horizontal bar through the letters
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val cutHeight = (statusBarHeightPx + cutPaddingPx * 2f)
                                    .coerceIn(size.height * 0.12f, size.height * 0.42f)
                                val cutTop = (size.height - cutHeight) / 2f
                                drawRect(
                                    color = Color.Transparent,
                                    topLeft = Offset(0f, cutTop),
                                    size = Size(size.width, cutHeight),
                                    blendMode = BlendMode.Clear,
                                )
                            },
                    ) {
                        Text(
                            text = safeWeekday.uppercase(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (isSoft) FontWeight.Light else FontWeight.ExtraLight,
                                fontSize = (98f * primaryScale).sp,
                                lineHeight = (100f * primaryScale).sp,
                                letterSpacing = (15f * primaryScale).sp,
                                shadow = textShadow,
                            ),
                            color = if (isSoft) VeilSilver.copy(alpha = 0.78f) else Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.graphicsLayer { scaleY = 1.14f },
                        )
                    }

                    // Full-transparent status row centered inside the cutout band
                    ClockStatusRow(
                        timeText = timeText,
                        shortDateText = safeShortDate.uppercase(),
                        nextAlarmText = if (showAlarm) nextAlarmText else null,
                        showBattery = showBattery,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        scale = secondaryScale,
                        textShadow = textShadow,
                        uppercase = true,
                        hideDots = true,
                        itemSpacingDp = (13f * secondaryScale).coerceAtLeast(5f),
                        fontSizeScale = 0.80f,
                        centerAligned = true,
                        modifier = Modifier
                            .onSizeChanged { statusBarHeightPx = it.height.toFloat() }
                            .padding(horizontal = (6f * secondaryScale).dp, vertical = (1f * secondaryScale).dp),
                    )
                }
            }

            ClockStyleId.CURSIVE -> {
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = PacificoFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = (50f * primaryScale).sp,
                        lineHeight = (58f * primaryScale).sp,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                ClockStatusRow(
                    timeText = timeText,
                    shortDateText = safeShortDate,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    textShadow = textShadow,
                    uppercase = false,
                )
            }

            ClockStyleId.BOLD_BLOCK -> {
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = RubikFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = (54f * primaryScale).sp,
                        lineHeight = (58f * primaryScale).sp,
                        letterSpacing = (-1f * primaryScale).sp,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                ClockStatusRow(
                    timeText = timeText,
                    shortDateText = safeShortDate,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    textShadow = textShadow,
                    uppercase = false,
                )
            }

            ClockStyleId.GHOST_BLOCK -> {
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = RubikFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = (54f * primaryScale).sp,
                        lineHeight = (58f * primaryScale).sp,
                        letterSpacing = (-1f * primaryScale).sp,
                    ),
                    color = Color(0x9607111C),
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                ClockStatusRow(
                    timeText = timeText,
                    shortDateText = safeShortDate,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    textShadow = textShadow,
                    uppercase = false,
                )
            }

            ClockStyleId.HANDWRITTEN -> {
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = CaveatFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (58f * primaryScale).sp,
                        lineHeight = (62f * primaryScale).sp,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer { rotationZ = -4f },
                )
                Spacer(modifier = Modifier.height(2.dp))
                ClockStatusRow(
                    timeText = timeText,
                    shortDateText = safeShortDate,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    textShadow = textShadow,
                    uppercase = false,
                )
            }

            else -> {
                // MINIMAL
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = (54f * primaryScale).sp,
                        lineHeight = (58f * primaryScale).sp,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(4.dp))
                ClockStatusRow(
                    timeText = null,
                    shortDateText = dateText,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    textShadow = textShadow,
                    uppercase = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClockStatusRow(
    timeText: String?,
    shortDateText: String,
    nextAlarmText: String?,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    textShadow: Shadow?,
    uppercase: Boolean,
    hideDots: Boolean = false,
    itemSpacingDp: Float = 8f,
    fontSizeScale: Float = 1f,
    centerAligned: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val effectiveScale = scale * fontSizeScale
    val metaStyle = MaterialTheme.typography.labelMedium.copy(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = (12.5f * effectiveScale).sp,
        lineHeight = (15.5f * effectiveScale).sp,
        letterSpacing = if (uppercase) (1.0f * effectiveScale).sp else 0.2.sp,
        shadow = textShadow,
    )

    FlowRow(
        horizontalArrangement = if (centerAligned) {
            Arrangement.spacedBy(itemSpacingDp.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.spacedBy(itemSpacingDp.dp)
        },
        verticalArrangement = Arrangement.Center,
        modifier = modifier,
    ) {
        if (!timeText.isNullOrBlank()) {
            Text(
                text = timeText,
                style = metaStyle,
                color = Color.White.copy(alpha = 0.96f),
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            if (!hideDots) {
                Text(
                    text = "·",
                    style = metaStyle,
                    color = VeilSilver.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }

        Text(
            text = shortDateText,
            style = metaStyle,
            color = Color.White.copy(alpha = 0.95f),
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .testTag("header_date_text"),
        )

        if (!nextAlarmText.isNullOrBlank()) {
            if (!hideDots) {
                Text(
                    text = "·",
                    style = metaStyle,
                    color = VeilSilver.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("header_alarm_row"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Alarm,
                    contentDescription = stringResource(R.string.cd_active_alarm),
                    tint = accentColor,
                    modifier = Modifier.size((13.5f * effectiveScale).dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = nextAlarmText,
                    style = metaStyle,
                    color = accentColor,
                )
            }
        }

        if (showBattery) {
            if (!hideDots) {
                Text(
                    text = "·",
                    style = metaStyle,
                    color = VeilSilver.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("header_battery_row"),
            ) {
                Icon(
                    imageVector = if (isCharging) {
                        Icons.Outlined.BatteryChargingFull
                    } else {
                        Icons.Outlined.BatteryStd
                    },
                    contentDescription = if (isCharging) {
                        stringResource(R.string.cd_battery_charging)
                    } else {
                        stringResource(R.string.cd_battery_level)
                    },
                    tint = if (isCharging) accentColor else VeilSilver.copy(alpha = 0.92f),
                    modifier = Modifier.size((13.5f * effectiveScale).dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "$batteryPercent%",
                    style = metaStyle,
                    color = if (isCharging) accentColor else VeilSilver.copy(alpha = 0.95f),
                )
            }
        }
    }
}

@Composable
fun ClockSettingsDialog(
    selectedStyleId: String,
    showAlarm: Boolean,
    showBattery: Boolean,
    primaryFontScale: Float,
    secondaryFontScale: Float,
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    shortDateText: String,
    nextAlarmText: String?,
    batteryPercent: Int,
    isCharging: Boolean,
    onSelectStyle: (String) -> Unit,
    onSetShowAlarm: (Boolean) -> Unit,
    onSetShowBattery: (Boolean) -> Unit,
    onSetFontScales: (primaryScale: Float, secondaryScale: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val context = LocalContext.current
    val styles = listOf(
        ClockStyleId.STACKED_THIN to stringResource(R.string.clock_style_stacked_thin),
        ClockStyleId.STACKED_SOFT to stringResource(R.string.clock_style_stacked_soft),
        ClockStyleId.CURSIVE to stringResource(R.string.clock_style_cursive),
        ClockStyleId.BOLD_BLOCK to stringResource(R.string.clock_style_bold_block),
        ClockStyleId.GHOST_BLOCK to stringResource(R.string.clock_style_ghost_block),
        ClockStyleId.HANDWRITTEN to stringResource(R.string.clock_style_handwritten),
        ClockStyleId.MINIMAL to stringResource(R.string.clock_style_minimal),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 760.dp)
                .testTag("clock_settings_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VeilDarkGlassDeep,
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccessTime,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.clock_settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = VeilSilver,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.picker_done),
                            tint = VeilMutedSilver,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.clock_settings_styles_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                ) {
                    gridItems(styles, key = { it.first }) { (styleId, label) ->
                        val isSelected = styleId == selectedStyleId
                        val tileBrush = Brush.linearGradient(
                            colors = listOf(VeilDarkGlassDeep, accentColor.copy(alpha = 0.22f)),
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) accentColor else VeilHairlineStrong,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(tileBrush)
                                .clickable { onSelectStyle(styleId) }
                                .testTag("clock_style_option_$styleId"),
                        ) {
                            val isStackedPreview = styleId == ClockStyleId.STACKED_THIN ||
                                styleId == ClockStyleId.STACKED_SOFT
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Box(
                                    modifier = Modifier.align(
                                        if (isStackedPreview) Alignment.Center else Alignment.CenterStart,
                                    ),
                                ) {
                                    StyledClockContent(
                                        clockStyleId = styleId,
                                        timeText = timeText,
                                        dateText = dateText,
                                        weekdayShortText = weekdayShortText,
                                        shortDateText = shortDateText,
                                        nextAlarmText = if (showAlarm) nextAlarmText else null,
                                        showAlarm = showAlarm,
                                        showBattery = showBattery,
                                        batteryPercent = batteryPercent,
                                        isCharging = isCharging,
                                        scale = if (isStackedPreview) 0.50f else 0.56f,
                                        clockPrimaryFontScale = primaryFontScale.coerceIn(0.70f, 1.30f),
                                        clockSecondaryFontScale = secondaryFontScale.coerceIn(0.70f, 1.30f),
                                        textShadow = null,
                                        onClick = { onSelectStyle(styleId) },
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.align(Alignment.TopEnd),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))

                // Clock primary & secondary font size sliders
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.clock_font_section_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                    )
                    if (abs(primaryFontScale - 1.0f) > 0.02f || abs(secondaryFontScale - 1.0f) > 0.02f) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSetFontScales(1.0f, 1.0f) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("clock_font_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.clock_font_reset),
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.clock_font_primary_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilSilver,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(primaryFontScale * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = accentColor,
                    )
                }
                Slider(
                    value = primaryFontScale.coerceIn(0.65f, 1.65f),
                    onValueChange = { next ->
                        onSetFontScales(next, secondaryFontScale)
                    },
                    valueRange = 0.65f..1.65f,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = VeilHairlineStrong,
                    ),
                    modifier = Modifier.testTag("clock_primary_font_slider"),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.clock_font_secondary_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilSilver,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(secondaryFontScale * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = accentColor,
                    )
                }
                Slider(
                    value = secondaryFontScale.coerceIn(0.65f, 1.65f),
                    onValueChange = { next ->
                        onSetFontScales(primaryFontScale, next)
                    },
                    valueRange = 0.65f..1.65f,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = VeilHairlineStrong,
                    ),
                    modifier = Modifier.testTag("clock_secondary_font_slider"),
                )

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 10.dp))

                // Active alarm toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetShowAlarm(!showAlarm) }
                        .padding(vertical = 6.dp)
                        .testTag("clock_setting_alarm_toggle"),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_setting_show_alarm),
                            style = MaterialTheme.typography.bodyLarge,
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.clock_setting_show_alarm_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = showAlarm,
                        onCheckedChange = onSetShowAlarm,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF06131A),
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = VeilMutedSilver,
                            uncheckedTrackColor = VeilCardGlass,
                            uncheckedBorderColor = VeilHairlineStrong,
                        ),
                    )
                }

                // Battery percentage toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetShowBattery(!showBattery) }
                        .padding(vertical = 6.dp)
                        .testTag("clock_setting_battery_toggle"),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_setting_show_battery),
                            style = MaterialTheme.typography.bodyLarge,
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.clock_setting_show_battery_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = showBattery,
                        onCheckedChange = onSetShowBattery,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF06131A),
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = VeilMutedSilver,
                            uncheckedTrackColor = VeilCardGlass,
                            uncheckedBorderColor = VeilHairlineStrong,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = {
                            val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(alarmIntent) }
                                .onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(AlarmClock.ACTION_SET_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                        },
                        border = BorderStroke(1.dp, VeilHairlineStrong),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Alarm,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.clock_open_system_alarms),
                            color = VeilSilver,
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF06131A),
                        ),
                    ) {
                        Text(stringResource(R.string.picker_done))
                    }
                }
            }
        }
    }
}
