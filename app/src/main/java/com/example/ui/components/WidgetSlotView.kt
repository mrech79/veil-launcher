package com.example.ui.components

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.model.BuiltInWidgetId
import com.example.model.StackedWidgetPage
import com.example.model.WeatherState
import com.example.model.WidgetSlotConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private class InterceptableWidgetFrame(context: Context) : FrameLayout(context) {
    var interceptTouches: Boolean = false
    var attachedAppWidgetId: Int = -1
    var hostView: AppWidgetHostView? = null

    init {
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        return interceptTouches || super.onInterceptTouchEvent(ev)
    }
}

@Composable
fun WidgetSlotView(
    slot: WidgetSlotConfig,
    widgetHost: LauncherWidgetHost,
    timeText: String,
    dateText: String,
    weekdayShortText: String = "",
    shortDateText: String = "",
    nextAlarmText: String? = null,
    clockStyleId: String = com.example.model.ClockStyleId.MINIMAL,
    showClockAlarm: Boolean = true,
    showClockBattery: Boolean = true,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    fontScale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    compact: Boolean,
    widgetKey: String = slot.id,
    isEditing: Boolean = false,
    isDropTargetHighlighted: Boolean = false,
    maxStackSize: Int = WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
    onEnterEditMode: () -> Unit = {},
    onExitEditMode: () -> Unit = {},
    onCommitLayout: (
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) -> Unit = { _, _, _, _ -> },
    onToggleStackable: (Boolean) -> Unit = {},
    onRequestAddStackPage: () -> Unit = {},
    onRemoveStackPage: (StackedWidgetPage) -> Unit = {},
    onDeleteWidget: () -> Unit = {},
    onBoundsChanged: (Rect) -> Unit = {},
    onDragCenterChanged: (Offset?) -> Unit = {},
    onDragDroppedAtCenter: (Offset) -> Boolean = { false },
    onOpenClockSettings: () -> Unit = {},
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = remember(slot) { slot.resolvedPages() }
    val showAsStack = slot.isStackable || pages.size > 1
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    var liveWidthFraction by remember(slot.id) { mutableFloatStateOf(slot.widthFraction) }
    var liveHeightDp by remember(slot.id) { mutableIntStateOf(slot.effectiveHeightDp()) }
    var liveOffsetXDp by remember(slot.id) { mutableFloatStateOf(slot.offsetXdp) }
    var liveOffsetYDp by remember(slot.id) { mutableFloatStateOf(slot.offsetYdp) }
    var isActivelyDragging by remember(slot.id) { mutableStateOf(false) }
    var currentRootBounds by remember(slot.id) { mutableStateOf(Rect.Zero) }

    LaunchedEffect(slot.widthFraction, slot.customHeightDp, slot.minHeightDp, slot.offsetXdp, slot.offsetYdp, isActivelyDragging) {
        if (!isActivelyDragging) {
            liveWidthFraction = slot.widthFraction.coerceIn(0.45f, 1.0f)
            liveHeightDp = slot.effectiveHeightDp()
            liveOffsetXDp = slot.offsetXdp
            liveOffsetYDp = slot.offsetYdp
        }
    }

    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnEnterEdit by rememberUpdatedState(onEnterEditMode)
    val latestOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val latestOnDragCenterChanged by rememberUpdatedState(onDragCenterChanged)
    val latestOnDragDroppedAtCenter by rememberUpdatedState(onDragDroppedAtCenter)
    val latestOnCommit by rememberUpdatedState(onCommitLayout)

    val editScale by animateFloatAsState(
        targetValue = if (isEditing) 1.015f else 1f,
        animationSpec = spring(),
        label = "widget_edit_scale",
    )

    val currentPageIndex = pagerState.currentPage.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
    val currentVisiblePage = pages.getOrNull(currentPageIndex)
    val hasCustomLayout = slot.customHeightDp != null ||
        slot.widthFraction < 0.99f ||
        kotlin.math.abs(slot.offsetXdp) > 1f ||
        kotlin.math.abs(slot.offsetYdp) > 1f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isEditing || isActivelyDragging) 12f else 0f),
    ) {
        val containerMaxWidth = maxWidth
        val targetWidth = (containerMaxWidth * liveWidthFraction.coerceIn(0.45f, 1.0f))

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = with(density) { liveOffsetXDp.dp.roundToPx() },
                        y = with(density) { liveOffsetYDp.dp.roundToPx() },
                    )
                }
                .width(targetWidth)
                .graphicsLayer {
                    scaleX = editScale
                    scaleY = editScale
                }
                .onGloballyPositioned { coords ->
                    val rect = coords.boundsInRoot()
                    currentRootBounds = rect
                    latestOnBoundsChanged(rect)
                }
                .pointerInput(widgetKey) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (latestIsEditing) return@awaitEachGesture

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
                            isActivelyDragging = true
                            latestOnEnterEdit()

                            var lastPos = downPos
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val dropCenter = currentRootBounds.center
                                    latestOnDragCenterChanged(null)
                                    val merged = latestOnDragDroppedAtCenter(dropCenter)
                                    isActivelyDragging = false
                                    if (!merged) {
                                        val committedHeight = if (liveHeightDp != slot.effectiveHeightDp()) {
                                            liveHeightDp
                                        } else {
                                            slot.customHeightDp
                                        }
                                        latestOnCommit(
                                            liveWidthFraction,
                                            committedHeight,
                                            liveOffsetXDp,
                                            liveOffsetYDp,
                                        )
                                    }
                                    break
                                }
                                val delta = change.position - lastPos
                                lastPos = change.position
                                if (delta != Offset.Zero) {
                                    liveOffsetXDp = (liveOffsetXDp + delta.x / density.density).coerceIn(-160f, 200f)
                                    liveOffsetYDp = (liveOffsetYDp + delta.y / density.density).coerceIn(-120f, 240f)
                                    latestOnDragCenterChanged(currentRootBounds.center)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .testTag("widget_slot_$widgetKey"),
        ) {
            val frameBorderColor = when {
                isDropTargetHighlighted -> VeilIceCyan
                isEditing -> VeilIceCyan.copy(alpha = 0.92f)
                else -> Color.Transparent
            }
            val frameShape = RoundedCornerShape(18.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isEditing || isDropTargetHighlighted) {
                            Modifier
                                .border(2.dp, frameBorderColor, frameShape)
                                .background(
                                    if (isDropTargetHighlighted) VeilIceCyan.copy(alpha = 0.14f)
                                    else Color.Black.copy(alpha = 0.16f),
                                    frameShape,
                                )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showAsStack) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isEditing,
                            modifier = Modifier.fillMaxWidth(),
                        ) { pageIndex ->
                            val page = pages[pageIndex]
                            SingleWidgetPageContent(
                                page = page,
                                targetHeightDp = if (slot.customHeightDp != null) liveHeightDp else page.minHeightDp.coerceAtLeast(
                                    if (liveHeightDp != slot.effectiveHeightDp()) liveHeightDp else page.minHeightDp,
                                ),
                                useExplicitHeight = slot.customHeightDp != null || isActivelyDragging,
                                explicitHeightDp = liveHeightDp,
                                isEditing = isEditing,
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
                                fontScale = fontScale,
                                clockPrimaryFontScale = clockPrimaryFontScale,
                                clockSecondaryFontScale = clockSecondaryFontScale,
                                compact = compact,
                                onOpenClockSettings = onOpenClockSettings,
                                onRequestWeatherPermission = onRequestWeatherPermission,
                                onRefreshWeather = onRefreshWeather,
                            )
                        }
                    } else {
                        val singlePage = pages.first()
                        SingleWidgetPageContent(
                            page = singlePage,
                            targetHeightDp = liveHeightDp,
                            useExplicitHeight = slot.customHeightDp != null || isActivelyDragging,
                            explicitHeightDp = liveHeightDp,
                            isEditing = isEditing,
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
                            fontScale = fontScale,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            compact = compact,
                            onOpenClockSettings = onOpenClockSettings,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onRefreshWeather = onRefreshWeather,
                        )
                    }

                    if (pages.size > 1 || (slot.isStackable && isEditing)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 4.dp),
                        ) {
                            pages.forEachIndexed { idx, _ ->
                                val active = idx == currentPageIndex
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(if (active) 18.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) VeilIceCyan else VeilSilver.copy(alpha = 0.42f),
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

                if (isDropTargetHighlighted) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VeilDarkGlassDeep,
                        border = BorderStroke(1.dp, VeilIceCyan),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.widget_drop_to_stack),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilIceCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                // Edit mode body drag catcher + 4 resize handles + floating Pixel action toolbar
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerInput(widgetKey) {
                                detectDragGestures(
                                    onDragStart = { isActivelyDragging = true },
                                    onDragCancel = {
                                        isActivelyDragging = false
                                        latestOnDragCenterChanged(null)
                                    },
                                    onDragEnd = {
                                        val dropCenter = currentRootBounds.center
                                        latestOnDragCenterChanged(null)
                                        val merged = latestOnDragDroppedAtCenter(dropCenter)
                                        isActivelyDragging = false
                                        if (!merged) {
                                            val committedHeight = if (liveHeightDp != slot.effectiveHeightDp() || slot.customHeightDp != null) {
                                                liveHeightDp
                                            } else {
                                                null
                                            }
                                            latestOnCommit(
                                                liveWidthFraction,
                                                committedHeight,
                                                liveOffsetXDp,
                                                liveOffsetYDp,
                                            )
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        liveOffsetXDp = (liveOffsetXDp + dragAmount.x / density.density).coerceIn(-160f, 200f)
                                        liveOffsetYDp = (liveOffsetYDp + dragAmount.y / density.density).coerceIn(-120f, 240f)
                                        latestOnDragCenterChanged(currentRootBounds.center)
                                    },
                                )
                            },
                    )

                    // Top resize handle
                    ResizeHandleEdge(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-24).dp),
                        onDragDelta = { delta ->
                            val deltaDp = delta.y / density.density
                            val nextH = (liveHeightDp - deltaDp).roundToInt().coerceIn(64, 380)
                            val appliedDelta = liveHeightDp - nextH
                            liveHeightDp = nextH
                            liveOffsetYDp = (liveOffsetYDp + appliedDelta).coerceIn(-120f, 240f)
                        },
                        onDragFinished = {
                            latestOnCommit(liveWidthFraction, liveHeightDp, liveOffsetXDp, liveOffsetYDp)
                        },
                    )

                    // Bottom resize handle
                    ResizeHandleEdge(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 24.dp),
                        onDragDelta = { delta ->
                            val deltaDp = delta.y / density.density
                            liveHeightDp = (liveHeightDp + deltaDp).roundToInt().coerceIn(64, 380)
                        },
                        onDragFinished = {
                            latestOnCommit(liveWidthFraction, liveHeightDp, liveOffsetXDp, liveOffsetYDp)
                        },
                    )

                    // Right resize handle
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
                            latestOnCommit(liveWidthFraction, liveHeightDp, liveOffsetXDp, liveOffsetYDp)
                        },
                    )

                    // Left resize handle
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
                            liveOffsetXDp = (liveOffsetXDp + actualDeltaDp).coerceIn(-160f, 200f)
                        },
                        onDragFinished = {
                            latestOnCommit(liveWidthFraction, liveHeightDp, liveOffsetXDp, liveOffsetYDp)
                        },
                    )

                    // Floating Pixel-style Edit Toolbar above the widget
                    Popup(
                        alignment = Alignment.TopCenter,
                        offset = IntOffset(0, -with(density) { 54.dp.roundToPx() }),
                        properties = PopupProperties(focusable = false),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = VeilDarkGlassDeep,
                            border = BorderStroke(1.dp, VeilHairlineStrong),
                            shadowElevation = 10.dp,
                            modifier = Modifier.testTag("widget_edit_toolbar_$widgetKey"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                // Toggle Stackable
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (showAsStack) VeilIceCyan.copy(alpha = 0.18f) else Color.Transparent,
                                        )
                                        .clickable { onToggleStackable(!slot.isStackable) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("widget_edit_stack_toggle"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Layers,
                                        contentDescription = stringResource(R.string.widget_stack_toggle),
                                        tint = if (showAsStack) VeilIceCyan else VeilSilver,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.widget_stack_count, pages.size, maxStackSize),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (showAsStack) VeilIceCyan else VeilSilver,
                                    )
                                }

                                // Add another widget to stack (up to maxStackSize)
                                if (pages.size < maxStackSize) {
                                    IconButton(
                                        onClick = onRequestAddStackPage,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("widget_edit_add_stack"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = stringResource(R.string.widget_stack_add),
                                            tint = VeilIceCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Remove current page from stack if >1 pages
                                if (pages.size > 1 && currentVisiblePage != null) {
                                    IconButton(
                                        onClick = { onRemoveStackPage(currentVisiblePage) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("widget_edit_remove_page"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Remove,
                                            contentDescription = stringResource(R.string.widget_stack_remove_page),
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Reset size & offset
                                if (hasCustomLayout) {
                                    IconButton(
                                        onClick = {
                                            liveWidthFraction = 1.0f
                                            liveOffsetXDp = 0f
                                            liveOffsetYDp = 0f
                                            onCommitLayout(1.0f, null, 0f, 0f)
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("widget_edit_reset"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = stringResource(R.string.widget_reset_layout),
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Delete entire widget
                                IconButton(
                                    onClick = onDeleteWidget,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("widget_edit_delete"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_remove_widget),
                                        tint = VeilErrorSoft,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                // Done
                                IconButton(
                                    onClick = onExitEditMode,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(VeilIceCyan.copy(alpha = 0.2f))
                                        .testTag("widget_edit_done"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.widget_edit_done),
                                        tint = VeilIceCyan,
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
}

@Composable
fun ResizeHandleEdge(
    onDragDelta: (Offset) -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestDone by rememberUpdatedState(onDragFinished)
    Box(
        modifier = modifier
            .size(48.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { latestDone() },
                    onDragCancel = { latestDone() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestDelta(dragAmount)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(VeilIceCyan)
                .border(2.dp, Color(0xFF0A0E14), CircleShape),
        )
    }
}

@Composable
fun SingleWidgetPageContent(
    page: StackedWidgetPage,
    targetHeightDp: Int,
    useExplicitHeight: Boolean,
    explicitHeightDp: Int,
    isEditing: Boolean,
    widgetHost: LauncherWidgetHost,
    timeText: String,
    dateText: String,
    weekdayShortText: String = "",
    shortDateText: String = "",
    nextAlarmText: String? = null,
    clockStyleId: String = com.example.model.ClockStyleId.MINIMAL,
    showClockAlarm: Boolean = true,
    showClockBattery: Boolean = true,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    fontScale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    compact: Boolean,
    onOpenClockSettings: () -> Unit = {},
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
) {
    if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
        SystemAppWidgetContainer(
            appWidgetId = page.appWidgetId,
            minHeightDp = targetHeightDp,
            isEditing = isEditing,
            widgetHost = widgetHost,
            compact = compact,
        )
    } else {
        BuiltInMinimalWidgetCard(
            builtInId = page.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER,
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
            fontScale = fontScale,
            clockPrimaryFontScale = clockPrimaryFontScale,
            clockSecondaryFontScale = clockSecondaryFontScale,
            compact = compact,
            explicitHeightDp = if (useExplicitHeight) explicitHeightDp else null,
            onOpenClockSettings = onOpenClockSettings,
            onRequestWeatherPermission = onRequestWeatherPermission,
            onRefreshWeather = onRefreshWeather,
        )
    }
}

@Composable
private fun SystemAppWidgetContainer(
    appWidgetId: Int,
    minHeightDp: Int,
    isEditing: Boolean,
    widgetHost: LauncherWidgetHost,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetHeight = minHeightDp.coerceIn(64, 380).dp
    // Fully transparent container so system & header widgets float cleanly over live wallpaper
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("system_appwidget_$appWidgetId"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(targetHeight)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val widthDp = maxWidth.value.toInt().coerceAtLeast(100)
            val heightDp = targetHeight.value.toInt().coerceAtLeast(64)
            val info = widgetHost.getAppWidgetInfo(appWidgetId)
            if (info == null) {
                Text(
                    text = stringResource(R.string.widget_unavailable_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VeilMutedSilver,
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        InterceptableWidgetFrame(ctx).apply {
                            interceptTouches = isEditing
                            val created = widgetHost.createHostView(
                                appWidgetId = appWidgetId,
                                widthDp = widthDp,
                                heightDp = heightDp,
                            )
                            attachedAppWidgetId = appWidgetId
                            hostView = created
                            if (created != null) {
                                addView(
                                    created,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                            }
                        }
                    },
                    update = { frame ->
                        frame.interceptTouches = isEditing
                        if (frame.attachedAppWidgetId != appWidgetId) {
                            frame.removeAllViews()
                            val created = widgetHost.createHostView(
                                appWidgetId = appWidgetId,
                                widthDp = widthDp,
                                heightDp = heightDp,
                            )
                            frame.attachedAppWidgetId = appWidgetId
                            frame.hostView = created
                            if (created != null) {
                                frame.addView(
                                    created,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                            }
                        } else {
                            frame.hostView?.let { hv ->
                                hv.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                widgetHost.updateHostViewSize(hv, widthDp, heightDp)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun BuiltInMinimalWidgetCard(
    builtInId: String,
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
    compact: Boolean,
    explicitHeightDp: Int?,
    onOpenClockSettings: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = if (compact) 0.9f else fontScale.coerceIn(0.75f, 1.35f)
    val textShadow = remember(compact) {
        if (compact) null
        else Shadow(
            color = Color.Black.copy(alpha = 0.62f),
            offset = Offset(0f, 1.5f),
            blurRadius = 9f,
        )
    }

    // Header widgets (compact == false) are 100% transparent with zero opaque fill or border;
    // folder widgets inside dark folder card keep a barely-visible tint for contrast.
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (compact) Color.White.copy(alpha = 0.05f) else Color.Transparent,
        border = if (compact) BorderStroke(0.75.dp, VeilHairline) else null,
        modifier = modifier
            .fillMaxWidth()
            .then(if (explicitHeightDp != null) Modifier.height(explicitHeightDp.dp) else Modifier)
            .testTag("builtin_widget_$builtInId"),
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 4.dp,
                    vertical = if (compact) 10.dp else 6.dp,
                ),
        ) {
            when (builtInId) {
                BuiltInWidgetId.CLOCK -> {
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
                        scale = scale * 0.85f,
                        clockPrimaryFontScale = clockPrimaryFontScale,
                        clockSecondaryFontScale = clockSecondaryFontScale,
                        textShadow = textShadow,
                        onClick = onOpenClockSettings,
                    )
                }

                BuiltInWidgetId.WEATHER -> {
                    WeatherInlineSummaryRow(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        scale = scale,
                        textShadow = textShadow,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onRefreshWeather = onRefreshWeather,
                    )
                }

                BuiltInWidgetId.BATTERY_DATE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = (12f * scale).sp,
                                shadow = textShadow,
                            ),
                            color = VeilSilver,
                        )
                        BatteryInlineBadge(
                            batteryPercent = batteryPercent,
                            isCharging = isCharging,
                            scale = scale,
                            textShadow = textShadow,
                        )
                    }
                }

                else -> {
                    // CLOCK_WEATHER
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                            scale = scale * 0.85f,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            textShadow = textShadow,
                            onClick = onOpenClockSettings,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        WeatherInlineSummaryRow(
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            scale = scale,
                            textShadow = textShadow,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onRefreshWeather = onRefreshWeather,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryInlineBadge(
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    textShadow: Shadow?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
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
            tint = if (isCharging) VeilIceCyan else VeilMutedSilver,
            modifier = Modifier.size((14f * scale).dp),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "$batteryPercent%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = (11f * scale).sp,
                shadow = textShadow,
            ),
            color = if (isCharging) VeilIceCyan else VeilMutedSilver,
        )
    }
}

@Composable
private fun WeatherInlineSummaryRow(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    scale: Float,
    textShadow: Shadow?,
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                when (weatherState) {
                    is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                    else -> onRefreshWeather()
                }
            }
            .padding(vertical = 2.dp),
    ) {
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
                    tint = VeilSilver,
                    modifier = Modifier.size((15f * scale).dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "$displayTemp ${weatherState.summary}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (11.5f * scale).sp,
                        shadow = textShadow,
                    ),
                    color = VeilSilver,
                )
            }
            WeatherState.Loading -> {
                Text(
                    text = stringResource(R.string.weather_loading),
                    style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                    color = VeilMutedSilver,
                )
            }
            WeatherState.NeedsPermission -> {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = stringResource(R.string.cd_weather_icon),
                    tint = VeilIceCyan,
                    modifier = Modifier.size((14f * scale).dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.weather_tap_enable),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (11.5f * scale).sp,
                        shadow = textShadow,
                    ),
                    color = VeilIceCyan,
                )
            }
            WeatherState.Unavailable -> {
                Text(
                    text = stringResource(R.string.weather_unavailable),
                    style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                    color = VeilMutedSilver,
                )
            }
        }
    }
}

fun widgetWeatherIconForCode(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Outlined.WbSunny
    2, 3, 45, 48 -> Icons.Outlined.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Outlined.WaterDrop
    71, 73, 75, 77, 85, 86 -> Icons.Outlined.AcUnit
    95, 96, 99 -> Icons.Outlined.Thunderstorm
    else -> Icons.Outlined.WbSunny
}
