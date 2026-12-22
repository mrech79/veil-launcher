package com.example.ui.components

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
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
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.model.BuiltInWidgetId
import com.example.model.ClockFontFamilyId
import com.example.model.ClockOverlapLayout
import com.example.model.ClockStyleId
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.model.ClockWidgetDefaults
import com.example.model.StackedWidgetPage
import com.example.model.UnifiedVeilColorScale
import com.example.model.WeatherFocusForecastMode
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetAppearanceMode
import com.example.model.WidgetSlotConfig
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.rememberWallpaperRegionContrast
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveGlobalFontWeight
import com.example.ui.theme.resolveMenuAdaptiveTint
import com.example.ui.theme.resolveAdaptiveAccentFontWeight
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveSurfacePalette
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private class InterceptableWidgetFrame(context: Context) : FrameLayout(context) {
    var interceptTouches: Boolean = false
    var attachedAppWidgetId: Int = -1
    var hostView: AppWidgetHostView? = null

    init {
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        clipChildren = false
        clipToPadding = false
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        return interceptTouches || super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        return if (interceptTouches) true else super.onTouchEvent(event)
    }
}

@Composable
fun WidgetSlotView(
    slot: WidgetSlotConfig,
    widgetHost: LauncherWidgetHost,
    timeText: String,
    dateText: String,
    weekdayShortText: String = "",
    weekdayFullText: String = weekdayShortText,
    shortDateText: String = "",
    ordinalDateText: String = shortDateText,
    nextAlarmText: String? = null,
    clockStyleId: String = ClockStyleId.MINIMAL,
    clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    clockPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockTextAlignment: String = ClockTextAlignment.LEFT,
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    weatherFourDayBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    showClockAlarm: Boolean = true,
    showClockBattery: Boolean = true,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    showWeatherCityName: Boolean = false,
    fontScale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    compact: Boolean,
    widgetKey: String = slot.id,
    isEditing: Boolean = false,
    isDropTargetHighlighted: Boolean = false,
    maxStackSize: Int = WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
    canvasMaxWidthDp: Float? = null,
    canvasMaxHeightDp: Float? = null,
    canvasMinYDp: Float = 0f,
    onSnapDragPosition: ((String, Float, Float, Float, Float) -> Offset)? = null,
    onItemDragFinished: (() -> Unit)? = null,
    onWidgetDragStart: (String) -> Unit = {},
    onWidgetDragEnd: (String) -> Unit = {},
    onReportRestingBounds: ((String, Rect) -> Unit)? = null,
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
    onRemoveDisplayedPage: (StackedWidgetPage?) -> Unit = { displayed ->
        if (slot.resolvedPages().size > 1 && displayed != null) {
            onRemoveStackPage(displayed)
        } else {
            onDeleteWidget()
        }
    },
    onBoundsChanged: (Rect) -> Unit = {},
    onDragCenterChanged: (Offset?) -> Unit = {},
    onDragDroppedAtCenter: (Offset) -> Boolean = { false },
    onOpenClockSettings: () -> Unit = {},
    onOpenPageSettings: (pageId: String?) -> Unit = { onOpenClockSettings() },
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = remember(slot) { slot.resolvedPages() }
    val showAsStack = slot.isStackable || pages.size > 1
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val accentColor = LocalVeilAccent.current
    val isFreeform = canvasMaxWidthDp != null && canvasMaxHeightDp != null

    val minWidthFraction = slot.minWidthFraction(
        fallbackClockStyleId = clockStyleId,
        fallbackOverlapLayout = clockOverlapLayout,
    )
    val defaultWidthFraction = slot.defaultWidthFraction(
        fallbackClockStyleId = clockStyleId,
        fallbackOverlapLayout = clockOverlapLayout,
    )

    var liveWidthFraction by remember(slot.id) {
        mutableFloatStateOf(slot.widthFraction.coerceIn(minWidthFraction, 1.0f))
    }
    var liveHeightDp by remember(slot.id) { mutableIntStateOf(slot.effectiveHeightDp()) }
    var liveOffsetXDp by remember(slot.id) { mutableFloatStateOf(slot.offsetXdp) }
    var liveOffsetYDp by remember(slot.id) { mutableFloatStateOf(slot.offsetYdp) }
    var isActivelyDragging by remember(slot.id) { mutableStateOf(false) }
    var currentRootBounds by remember(slot.id) { mutableStateOf(Rect.Zero) }
    var measuredWidthDp by remember(slot.id) { mutableFloatStateOf(canvasMaxWidthDp ?: 240f) }
    var measuredHeightDp by remember(slot.id) { mutableFloatStateOf(slot.effectiveHeightDp().toFloat()) }
    var showHoldMenu by remember(slot.id) { mutableStateOf(false) }
    var holdMenuFocusable by remember(slot.id) { mutableStateOf(false) }
    var suppressChildClicks by remember(slot.id) { mutableStateOf(false) }

    LaunchedEffect(slot.widthFraction, minWidthFraction, slot.customHeightDp, slot.minHeightDp, slot.offsetXdp, slot.offsetYdp, isActivelyDragging) {
        if (!isActivelyDragging) {
            liveWidthFraction = slot.widthFraction.coerceIn(minWidthFraction, 1.0f)
            liveHeightDp = slot.effectiveHeightDp()
            liveOffsetXDp = slot.offsetXdp
            liveOffsetYDp = slot.offsetYdp
        }
    }

    var itemCoords by remember(slot.id) { mutableStateOf<LayoutCoordinates?>(null) }
    val latestCoords by rememberUpdatedState(itemCoords)

    LaunchedEffect(liveOffsetXDp, liveOffsetYDp, measuredWidthDp, measuredHeightDp, isFreeform, isActivelyDragging) {
        if (isFreeform && !isActivelyDragging && onReportRestingBounds != null) {
            onReportRestingBounds(
                widgetKey,
                Rect(
                    left = liveOffsetXDp,
                    top = liveOffsetYDp,
                    right = liveOffsetXDp + measuredWidthDp,
                    bottom = liveOffsetYDp + measuredHeightDp,
                ),
            )
        }
    }

    val latestIsEditing by rememberUpdatedState(isEditing)
    val latestOnBoundsChanged by rememberUpdatedState(onBoundsChanged)
    val latestOnDragCenterChanged by rememberUpdatedState(onDragCenterChanged)
    val latestOnDragDroppedAtCenter by rememberUpdatedState(onDragDroppedAtCenter)
    val latestOnCommit by rememberUpdatedState(onCommitLayout)
    val latestOnSnapDrag by rememberUpdatedState(onSnapDragPosition)
    val latestOnDragFinished by rememberUpdatedState(onItemDragFinished)
    val latestOnWidgetDragStart by rememberUpdatedState(onWidgetDragStart)
    val latestOnWidgetDragEnd by rememberUpdatedState(onWidgetDragEnd)
    val latestHasMultiPageStack by rememberUpdatedState(showAsStack && pages.size > 1)

    DisposableEffect(widgetKey) {
        onDispose {
            latestOnWidgetDragEnd(widgetKey)
        }
    }

    val editScale by animateFloatAsState(
        targetValue = if (isEditing || isActivelyDragging) 1.015f else 1f,
        animationSpec = spring(),
        label = "widget_edit_scale",
    )

    val currentPageIndex = pagerState.currentPage.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
    val currentVisiblePage = pages.getOrNull(currentPageIndex)
    val hasCustomLayout = slot.customHeightDp != null ||
        kotlin.math.abs(slot.widthFraction - defaultWidthFraction) > 0.01f ||
        kotlin.math.abs(slot.offsetXdp) > 1f ||
        kotlin.math.abs(slot.offsetYdp) > 1f

    val effectiveMaxX = if (canvasMaxWidthDp != null) (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f) else 200f
    val effectiveMinX = if (canvasMaxWidthDp != null) 0f else -160f
    val effectiveMinY = if (canvasMaxHeightDp != null) canvasMinYDp else -120f
    val effectiveMaxY = if (canvasMaxHeightDp != null) (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(effectiveMinY) else 240f

    @Composable
    fun RenderSlotInner(containerMaxWidthDp: Float) {
        val targetWidth = (containerMaxWidthDp * liveWidthFraction.coerceIn(minWidthFraction, 1.0f)).coerceAtLeast(88f).dp
        val clampedX = liveOffsetXDp.coerceIn(effectiveMinX, effectiveMaxX)
        val clampedY = liveOffsetYDp.coerceIn(effectiveMinY, effectiveMaxY)

        Box(
            modifier = (if (isFreeform) modifier else Modifier)
                .offset {
                    IntOffset(
                        x = with(density) { clampedX.dp.roundToPx() },
                        y = with(density) { clampedY.dp.roundToPx() },
                    )
                }
                .width(targetWidth)
                .zIndex(if (isEditing || isActivelyDragging || showHoldMenu) 25f else 1f)
                .graphicsLayer {
                    scaleX = editScale
                    scaleY = editScale
                }
                .onSizeChanged { sz ->
                    measuredWidthDp = sz.width / density.density
                    measuredHeightDp = sz.height / density.density
                }
                .onGloballyPositioned { coords ->
                    itemCoords = coords
                    val rect = coords.boundsInRoot()
                    currentRootBounds = rect
                    latestOnBoundsChanged(rect)
                }
                .pointerInput(widgetKey, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                    fun toRoot(localPos: Offset): Offset =
                        latestCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (latestIsEditing) return@awaitEachGesture
                        suppressChildClicks = false

                        val touchSlop = viewConfiguration.touchSlop
                        val holdJitterSlop = (touchSlop * 1.5f).coerceAtLeast(22f)
                        val dragBreakSlop = (touchSlop * 0.5f).coerceAtLeast(6f)
                        val longPressMs = minOf(viewConfiguration.longPressTimeoutMillis, 260L)
                        val downUptimeMs = down.uptimeMillis
                        val anchorRootPos = toRoot(down.position)
                        var movedTooFar = false
                        var consumedByOther = false
                        var releasedBeforeTimeout = false
                        var heldDurationMs = 0L

                        val earlyExit = withTimeoutOrNull(longPressMs) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    releasedBeforeTimeout = true
                                    heldDurationMs = change.uptimeMillis - downUptimeMs
                                    if (heldDurationMs >= longPressMs) {
                                        event.changes.forEach { it.consume() }
                                    }
                                    break
                                }
                                if (change.isConsumed) {
                                    consumedByOther = true
                                    movedTooFar = true
                                    break
                                }
                                val delta = toRoot(change.position) - anchorRootPos
                                val isPagerSwipe = latestHasMultiPageStack &&
                                    kotlin.math.abs(delta.x) > touchSlop &&
                                    kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)
                                if (isPagerSwipe || delta.getDistance() > holdJitterSlop) {
                                    movedTooFar = true
                                    break
                                }
                            }
                            true
                        }

                        if (movedTooFar && !consumedByOther && !latestHasMultiPageStack) {
                            suppressChildClicks = true
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) break
                                if (!change.pressed) {
                                    event.changes.forEach { it.consume() }
                                    break
                                }
                            }
                            return@awaitEachGesture
                        }

                        val timedOutOnHold = earlyExit == null && !movedTooFar
                        val releasedRightAtLongPress = releasedBeforeTimeout && heldDurationMs >= longPressMs

                        if (timedOutOnHold || releasedRightAtLongPress) {
                            suppressChildClicks = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showHoldMenu = true
                            holdMenuFocusable = releasedRightAtLongPress

                            if (releasedRightAtLongPress) {
                                return@awaitEachGesture
                            }

                            var hasStartedDrag = false
                            val dragStartX = liveOffsetXDp
                            val dragStartY = liveOffsetYDp
                            val dragStartRootPos = anchorRootPos

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        event.changes.forEach { it.consume() }
                                        if (hasStartedDrag) {
                                            hasStartedDrag = false
                                            isActivelyDragging = false
                                            latestOnDragCenterChanged(null)
                                            latestOnDragFinished?.invoke()
                                            latestOnWidgetDragEnd(widgetKey)
                                        }
                                        break
                                    }
                                    event.changes.forEach { it.consume() }
                                    if (!change.pressed) {
                                        if (hasStartedDrag) {
                                            hasStartedDrag = false
                                            val dropCenter = currentRootBounds.center
                                            latestOnDragCenterChanged(null)
                                            latestOnDragFinished?.invoke()
                                            latestOnWidgetDragEnd(widgetKey)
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
                                        } else {
                                            holdMenuFocusable = true
                                        }
                                        break
                                    }

                                    val currentRootPos = toRoot(change.position)
                                    if (!hasStartedDrag) {
                                        if ((currentRootPos - anchorRootPos).getDistance() > dragBreakSlop) {
                                            hasStartedDrag = true
                                            showHoldMenu = false
                                            holdMenuFocusable = false
                                            isActivelyDragging = true
                                            latestOnWidgetDragStart(widgetKey)
                                        }
                                    }
                                    if (hasStartedDrag) {
                                        val maxX = if (canvasMaxWidthDp != null) (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f) else 200f
                                        val minX = if (canvasMaxWidthDp != null) 0f else -160f
                                        val minY = if (canvasMaxHeightDp != null) canvasMinYDp else -120f
                                        val maxY = if (canvasMaxHeightDp != null) (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(minY) else 240f
                                        val rawXdp = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                            .coerceIn(minX, maxX)
                                        val rawYdp = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                            .coerceIn(minY, maxY)
                                        val snapped = latestOnSnapDrag?.invoke(
                                            widgetKey,
                                            rawXdp,
                                            rawYdp,
                                            measuredWidthDp,
                                            measuredHeightDp,
                                        )
                                        if (snapped != null) {
                                            liveOffsetXDp = snapped.x.coerceIn(minX, maxX)
                                            liveOffsetYDp = snapped.y.coerceIn(minY, maxY)
                                        } else {
                                            liveOffsetXDp = rawXdp
                                            liveOffsetYDp = rawYdp
                                        }
                                        latestOnDragCenterChanged(currentRootBounds.center)
                                    }
                                }
                            } finally {
                                if (hasStartedDrag) {
                                    isActivelyDragging = false
                                    latestOnDragCenterChanged(null)
                                    latestOnDragFinished?.invoke()
                                    latestOnWidgetDragEnd(widgetKey)
                                }
                            }
                        }
                    }
                }
                .testTag("widget_slot_$widgetKey"),
        ) {
            val frameBorderColor = when {
                isDropTargetHighlighted -> accentColor
                isEditing -> accentColor.copy(alpha = 0.92f)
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
                                    if (isDropTargetHighlighted) accentColor.copy(alpha = 0.14f)
                                    else Color.Black.copy(alpha = 0.16f),
                                    frameShape,
                                )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                val suppressContentClicks = isEditing || isActivelyDragging || showHoldMenu || suppressChildClicks
                val guardedRequestWeatherPermission = {
                    if (!suppressContentClicks) onRequestWeatherPermission()
                }
                val guardedOpenWeatherApp = {
                    if (!suppressContentClicks) onOpenWeatherApp()
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showAsStack) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isEditing && !isActivelyDragging,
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
                                suppressChildTouches = suppressContentClicks,
                                widgetHost = widgetHost,
                                timeText = timeText,
                                dateText = dateText,
                                weekdayShortText = weekdayShortText,
                                weekdayFullText = weekdayFullText,
                                shortDateText = shortDateText,
                                ordinalDateText = ordinalDateText,
                                nextAlarmText = nextAlarmText,
                                clockStyleId = clockStyleId,
                                clockTimeColorMode = slot.clockTimeColorMode ?: clockTimeColorMode,
                                clockOverlapLayout = slot.clockOverlapLayout ?: clockOverlapLayout,
                                clockPrimaryFontFamily = clockPrimaryFontFamily,
                                clockSecondaryFontFamily = clockSecondaryFontFamily,
                                clockTextAlignment = clockTextAlignment,
                                clockDarkTranslucent = clockDarkTranslucent,
                                widgetAppearanceMode = widgetAppearanceMode,
                                clockGlassOpacity = clockGlassOpacity,
                                weatherFourDayBackgroundMode = weatherFourDayBackgroundMode,
                                clockWidgetColorArgb = clockWidgetColorArgb,
                                labelFontColorArgb = labelFontColorArgb,
                                showClockAlarm = true,
                                showClockBattery = true,
                                batteryPercent = batteryPercent,
                                isCharging = isCharging,
                                weatherState = weatherState,
                                useFahrenheit = useFahrenheit,
                                showWeatherCityName = showWeatherCityName,
                                fontScale = fontScale,
                                clockPrimaryFontScale = clockPrimaryFontScale,
                                clockSecondaryFontScale = clockSecondaryFontScale,
                                compact = compact,
                                onOpenClockSettings = {
                                    if (!suppressContentClicks) onOpenPageSettings(page.id)
                                },
                                onRequestWeatherPermission = guardedRequestWeatherPermission,
                                onOpenWeatherApp = guardedOpenWeatherApp,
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
                            suppressChildTouches = suppressContentClicks,
                            widgetHost = widgetHost,
                            timeText = timeText,
                            dateText = dateText,
                            weekdayShortText = weekdayShortText,
                            weekdayFullText = weekdayFullText,
                            shortDateText = shortDateText,
                            ordinalDateText = ordinalDateText,
                            nextAlarmText = nextAlarmText,
                            clockStyleId = clockStyleId,
                            clockTimeColorMode = slot.clockTimeColorMode ?: clockTimeColorMode,
                            clockOverlapLayout = slot.clockOverlapLayout ?: clockOverlapLayout,
                            clockPrimaryFontFamily = clockPrimaryFontFamily,
                            clockSecondaryFontFamily = clockSecondaryFontFamily,
                            clockTextAlignment = clockTextAlignment,
                            clockDarkTranslucent = clockDarkTranslucent,
                            widgetAppearanceMode = widgetAppearanceMode,
                            clockGlassOpacity = clockGlassOpacity,
                            weatherFourDayBackgroundMode = weatherFourDayBackgroundMode,
                            clockWidgetColorArgb = clockWidgetColorArgb,
                            labelFontColorArgb = labelFontColorArgb,
                            showClockAlarm = true,
                            showClockBattery = true,
                            batteryPercent = batteryPercent,
                            isCharging = isCharging,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            showWeatherCityName = showWeatherCityName,
                            fontScale = fontScale,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            compact = compact,
                            onOpenClockSettings = {
                                if (!suppressContentClicks) onOpenPageSettings(singlePage.id)
                            },
                            onRequestWeatherPermission = guardedRequestWeatherPermission,
                            onOpenWeatherApp = guardedOpenWeatherApp,
                        )
                    }

                    if (pages.size > 1 || (slot.isStackable && isEditing)) {
                        VeilAdaptivePageIndicatorRow(
                            pageCount = pages.size,
                            currentPageIndex = currentPageIndex,
                            onSelectPage = { idx ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(idx)
                                }
                            },
                            boundsInScreen = currentRootBounds,
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                        )
                    }
                }

                if (isDropTargetHighlighted) {
                    val dropVisuals = remember(veilTheme, adaptiveContrast) {
                        resolveVeilSurfaceVisuals(
                            theme = veilTheme,
                            tier = VeilSurfaceTier.OVERLAY,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                    }
                    val dropAccent = remember(accentColor, dropVisuals, adaptiveContrast) {
                        resolveMenuAdaptiveTint(
                            baseColor = accentColor,
                            visuals = dropVisuals,
                            adaptive = adaptiveContrast,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(8.dp)
                            .veilSurface(
                                tier = VeilSurfaceTier.OVERLAY,
                                shape = RoundedCornerShape(veilTheme.shape.smallCornerDp.dp),
                                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                            ),
                    ) {
                        Text(
                            text = stringResource(R.string.widget_drop_to_stack),
                            style = MaterialTheme.typography.labelMedium,
                            color = dropAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                // Long-press contextual menu (dismisses automatically if user starts dragging)
                val visibleIsBuiltIn = currentVisiblePage?.type == WidgetSlotConfig.TYPE_BUILTIN
                val widgetMenuActions = buildList {
                    if (visibleIsBuiltIn) {
                        add(
                            FloatingMenuAction(
                                id = "customize",
                                label = stringResource(R.string.widget_action_customize),
                                icon = Icons.Outlined.Tune,
                                testTag = "widget_menu_customize_$widgetKey",
                                onClick = { onOpenPageSettings(currentVisiblePage?.id) },
                            ),
                        )
                    }
                    add(
                        FloatingMenuAction(
                            id = "resize",
                            label = stringResource(R.string.widget_action_resize_stack),
                            icon = Icons.Outlined.AspectRatio,
                            testTag = "widget_menu_resize_$widgetKey",
                            onClick = onEnterEditMode,
                        ),
                    )
                    if (pages.size < maxStackSize) {
                        add(
                            FloatingMenuAction(
                                id = "add_stack",
                                label = stringResource(R.string.widget_action_add_to_stack),
                                icon = Icons.Outlined.Add,
                                testTag = "widget_menu_add_stack_$widgetKey",
                                onClick = onRequestAddStackPage,
                            ),
                        )
                    }
                    add(
                        FloatingMenuAction(
                            id = "remove",
                            label = stringResource(
                                if (pages.size > 1) R.string.widget_action_remove_page else R.string.widget_action_remove,
                            ),
                            icon = Icons.Outlined.DeleteOutline,
                            isDestructive = true,
                            testTag = "widget_menu_remove_$widgetKey",
                            onClick = { onRemoveDisplayedPage(currentVisiblePage) },
                        ),
                    )
                }
                val showMenuBelow = clampedY < 140f
                FloatingGlassActionMenuPopup(
                    expanded = showHoldMenu && !isEditing,
                    focusable = holdMenuFocusable,
                    actions = widgetMenuActions,
                    onDismiss = {
                        showHoldMenu = false
                        holdMenuFocusable = false
                        suppressChildClicks = false
                    },
                    alignment = if (showMenuBelow) Alignment.BottomCenter else Alignment.TopCenter,
                    offset = IntOffset(
                        x = 0,
                        y = with(density) { if (showMenuBelow) 12.dp.roundToPx() else -12.dp.roundToPx() },
                    ),
                    menuTestTag = "widget_action_menu_$widgetKey",
                )

                // Edit mode body drag catcher + 4 resize handles + floating Pixel action toolbar
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerInput(widgetKey, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                                var dragStartX = liveOffsetXDp
                                var dragStartY = liveOffsetYDp
                                var dragStartRootPos = Offset.Zero
                                fun toRoot(localPos: Offset): Offset =
                                    latestCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        isActivelyDragging = true
                                        latestOnWidgetDragStart(widgetKey)
                                        dragStartX = liveOffsetXDp
                                        dragStartY = liveOffsetYDp
                                        dragStartRootPos = toRoot(startOffset)
                                    },
                                    onDragCancel = {
                                        isActivelyDragging = false
                                        latestOnDragCenterChanged(null)
                                        latestOnDragFinished?.invoke()
                                        latestOnWidgetDragEnd(widgetKey)
                                    },
                                    onDragEnd = {
                                        val dropCenter = currentRootBounds.center
                                        latestOnDragCenterChanged(null)
                                        latestOnDragFinished?.invoke()
                                        latestOnWidgetDragEnd(widgetKey)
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
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val currentRootPos = toRoot(change.position)
                                        val maxX = if (canvasMaxWidthDp != null) (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f) else 200f
                                        val minX = if (canvasMaxWidthDp != null) 0f else -160f
                                        val minY = if (canvasMaxHeightDp != null) canvasMinYDp else -120f
                                        val maxY = if (canvasMaxHeightDp != null) (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(minY) else 240f
                                        val rawXdp = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                            .coerceIn(minX, maxX)
                                        val rawYdp = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                            .coerceIn(minY, maxY)
                                        val snapped = latestOnSnapDrag?.invoke(
                                            widgetKey,
                                            rawXdp,
                                            rawYdp,
                                            measuredWidthDp,
                                            measuredHeightDp,
                                        )
                                        if (snapped != null) {
                                            liveOffsetXDp = snapped.x.coerceIn(minX, maxX)
                                            liveOffsetYDp = snapped.y.coerceIn(minY, maxY)
                                        } else {
                                            liveOffsetXDp = rawXdp
                                            liveOffsetYDp = rawYdp
                                        }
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
                            liveOffsetYDp = (liveOffsetYDp + appliedDelta).coerceIn(effectiveMinY, effectiveMaxY)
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
                            val maxWidthDp = containerMaxWidthDp.coerceAtLeast(120f)
                            liveWidthFraction = (liveWidthFraction + deltaDp / maxWidthDp).coerceIn(minWidthFraction, 1.0f)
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
                            val maxWidthDp = containerMaxWidthDp.coerceAtLeast(120f)
                            val oldFraction = liveWidthFraction
                            val nextFraction = (oldFraction - deltaDp / maxWidthDp).coerceIn(minWidthFraction, 1.0f)
                            val actualDeltaDp = (oldFraction - nextFraction) * maxWidthDp
                            liveWidthFraction = nextFraction
                            liveOffsetXDp = (liveOffsetXDp + actualDeltaDp).coerceIn(effectiveMinX, effectiveMaxX)
                        },
                        onDragFinished = {
                            latestOnCommit(liveWidthFraction, liveHeightDp, liveOffsetXDp, liveOffsetYDp)
                        },
                    )

                    // Floating Pixel-style Edit Toolbar above the widget
                    val toolbarVisuals = remember(veilTheme, adaptiveContrast) {
                        resolveVeilSurfaceVisuals(
                            theme = veilTheme,
                            tier = VeilSurfaceTier.OVERLAY,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                    }
                    val toolbarAccent = remember(accentColor, toolbarVisuals, adaptiveContrast) {
                        resolveMenuAdaptiveTint(
                            baseColor = accentColor,
                            visuals = toolbarVisuals,
                            adaptive = adaptiveContrast,
                        )
                    }
                    val toolbarDestructive = remember(toolbarVisuals, adaptiveContrast) {
                        resolveMenuAdaptiveTint(
                            baseColor = VeilErrorSoft,
                            visuals = toolbarVisuals,
                            adaptive = adaptiveContrast,
                        )
                    }
                    Popup(
                        alignment = Alignment.TopCenter,
                        offset = IntOffset(0, -with(density) { 58.dp.roundToPx() }),
                        properties = PopupProperties(focusable = false),
                    ) {
                        Box(
                            modifier = Modifier
                                .veilSurface(
                                    tier = VeilSurfaceTier.OVERLAY,
                                    shape = CircleShape,
                                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                                )
                                .testTag("widget_edit_toolbar_$widgetKey"),
                        ) {
                            CompositionLocalProvider(LocalContentColor provides toolbarVisuals.effectiveContentColor) {
                                val toolbarContentColor = LocalContentColor.current
                                val toolbarMutedColor = toolbarContentColor.copy(alpha = 0.72f)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (showAsStack) toolbarAccent.copy(alpha = 0.18f) else Color.Transparent,
                                            )
                                            .clickable { onToggleStackable(!slot.isStackable) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("widget_edit_stack_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Layers,
                                            contentDescription = stringResource(R.string.widget_stack_toggle),
                                            tint = if (showAsStack) toolbarAccent else toolbarContentColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.widget_stack_count, pages.size, maxStackSize),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (showAsStack) toolbarAccent else toolbarContentColor,
                                        )
                                    }

                                    if (pages.size < maxStackSize) {
                                        IconButton(
                                            onClick = onRequestAddStackPage,
                                            modifier = Modifier.testTag("widget_edit_add_stack"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = stringResource(R.string.widget_stack_add),
                                                tint = toolbarAccent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    if (pages.size > 1 && currentVisiblePage != null) {
                                        IconButton(
                                            onClick = { onRemoveStackPage(currentVisiblePage) },
                                            modifier = Modifier.testTag("widget_edit_remove_page"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Remove,
                                                contentDescription = stringResource(R.string.widget_stack_remove_page),
                                                tint = toolbarMutedColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    if (hasCustomLayout) {
                                        IconButton(
                                            onClick = {
                                                liveWidthFraction = defaultWidthFraction
                                                liveOffsetXDp = 0f
                                                liveOffsetYDp = if (isFreeform) 200f else 0f
                                                onCommitLayout(defaultWidthFraction, null, 0f, liveOffsetYDp)
                                            },
                                            modifier = Modifier.testTag("widget_edit_reset"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = stringResource(R.string.widget_reset_layout),
                                                tint = toolbarMutedColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { onRemoveDisplayedPage(currentVisiblePage) },
                                        modifier = Modifier.testTag("widget_edit_delete"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_remove_widget),
                                            tint = toolbarDestructive,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = onExitEditMode,
                                        modifier = Modifier.testTag("widget_edit_done"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(toolbarAccent.copy(alpha = 0.2f)),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = stringResource(R.string.widget_edit_done),
                                                tint = toolbarAccent,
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
    }

    if (canvasMaxWidthDp != null) {
        RenderSlotInner(canvasMaxWidthDp)
    } else {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .zIndex(if (isEditing || isActivelyDragging) 12f else 0f),
        ) {
            RenderSlotInner(maxWidth.value)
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
        val handleAccent = LocalVeilAccent.current
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(handleAccent)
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
    weekdayFullText: String = weekdayShortText,
    shortDateText: String = "",
    ordinalDateText: String = shortDateText,
    nextAlarmText: String? = null,
    clockStyleId: String = ClockStyleId.MINIMAL,
    clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    clockPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockTextAlignment: String = ClockTextAlignment.LEFT,
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    weatherFourDayBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    showClockAlarm: Boolean = true,
    showClockBattery: Boolean = true,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    showWeatherCityName: Boolean = false,
    fontScale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    compact: Boolean,
    onOpenClockSettings: () -> Unit = {},
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    suppressChildTouches: Boolean = false,
) {
    if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
        SystemAppWidgetContainer(
            appWidgetId = page.appWidgetId,
            minHeightDp = targetHeightDp,
            isEditing = isEditing,
            suppressChildTouches = suppressChildTouches,
            widgetHost = widgetHost,
            compact = compact,
            clockDarkTranslucent = clockDarkTranslucent,
            widgetAppearanceMode = widgetAppearanceMode,
            clockWidgetColorArgb = clockWidgetColorArgb,
        )
    } else {
        val pageBuiltInId = page.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER
        val resolvedBackgroundMode = page.backgroundMode ?: when (pageBuiltInId) {
            BuiltInWidgetId.ANALOG_CLOCK,
            BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST,
            BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER,
            -> WeatherWidgetBackgroundMode.TRANSPARENT
            BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST,
            BuiltInWidgetId.COMPACT_WEATHER_HERO,
            BuiltInWidgetId.COMPACT_DAY_HERO,
            BuiltInWidgetId.COMPACT_TIME_HERO,
            -> weatherFourDayBackgroundMode
            else -> WeatherWidgetBackgroundMode.GLASS
        }
        val resolvedFontScale = LocalGlobalFontScale.current
        BuiltInMinimalWidgetCard(
            builtInId = pageBuiltInId,
            timeText = timeText,
            dateText = dateText,
            weekdayShortText = weekdayShortText,
            weekdayFullText = weekdayFullText,
            shortDateText = shortDateText,
            ordinalDateText = ordinalDateText,
            nextAlarmText = nextAlarmText,
            clockStyleId = page.clockStyleId ?: clockStyleId,
            clockTimeColorMode = page.clockTimeColorMode ?: clockTimeColorMode,
            clockOverlapLayout = page.clockOverlapLayout ?: clockOverlapLayout,
            clockPrimaryFontFamily = page.primaryFontFamily ?: clockPrimaryFontFamily,
            clockSecondaryFontFamily = page.secondaryFontFamily ?: clockSecondaryFontFamily,
            clockTextAlignment = page.textAlignment ?: clockTextAlignment,
            clockDarkTranslucent = clockDarkTranslucent,
            widgetAppearanceMode = widgetAppearanceMode,
            clockGlassOpacity = page.glassOpacity ?: clockGlassOpacity,
            backgroundMode = resolvedBackgroundMode,
            clockWidgetColorArgb = clockWidgetColorArgb,
            labelFontColorArgb = labelFontColorArgb,
            showClockAlarm = true,
            showClockBattery = true,
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            weatherState = weatherState,
            useFahrenheit = useFahrenheit,
            showWeatherCityName = showWeatherCityName,
            weatherFocusForecastMode = when (pageBuiltInId) {
                BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> WeatherFocusForecastMode.THREE_DAY
                BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> WeatherFocusForecastMode.FOUR_DAY
                else -> WeatherFocusForecastMode.normalize(page.weatherFocusForecastMode)
            },
            weatherFocusShowUvPrecip = page.weatherFocusShowUvPrecip ?: false,
            weatherFocusShowFooter = when (pageBuiltInId) {
                BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER,
                BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST,
                -> page.weatherFocusShowFooter ?: false
                else -> page.weatherFocusShowFooter ?: true
            },
            analogClockStyle = AnalogClockStyleId.normalize(page.analogClockStyle),
            analogClockColorMode = AnalogClockColorMode.normalize(page.analogClockColorMode),
            analogClockShowSecondHand = page.analogClockShowSecondHand ?: false,
            suppressChildTouches = suppressChildTouches,
            fontScale = resolvedFontScale,
            clockPrimaryFontScale = clockPrimaryFontScale,
            clockSecondaryFontScale = clockSecondaryFontScale,
            compact = compact,
            explicitHeightDp = if (useExplicitHeight) explicitHeightDp else null,
            onOpenClockSettings = onOpenClockSettings,
            onRequestWeatherPermission = onRequestWeatherPermission,
            onOpenWeatherApp = onOpenWeatherApp,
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
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockWidgetColorArgb: Long? = null,
    suppressChildTouches: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val surfacePalette = remember(surfaceStyle, isLightWallpaper, adaptiveContrast) {
        resolveSurfacePalette(
            surfaceStyle = surfaceStyle,
            isLightWallpaper = isLightWallpaper,
            adaptive = adaptiveContrast,
            opacityOverride = 0.68f,
        )
    }
    val (containerColor, containerBorder) = when {
        compact -> Color.Transparent to null
        widgetAppearanceMode == WidgetAppearanceMode.TRANSLUCENT_GLASS || clockDarkTranslucent -> {
            Color(0x9207111C) to BorderStroke(1.dp, VeilHairlineStrong)
        }
        widgetAppearanceMode == WidgetAppearanceMode.FOLLOW_THEME -> {
            val base = if (masterAccent != null) {
                androidx.compose.ui.graphics.lerp(surfacePalette.cardColor, masterAccent.copy(alpha = surfacePalette.cardColor.alpha), 0.14f)
            } else {
                surfacePalette.cardColor
            }
            base to BorderStroke(1.dp, surfacePalette.borderColor)
        }
        widgetAppearanceMode == WidgetAppearanceMode.CUSTOM_TINT && clockWidgetColorArgb != null -> {
            Color(clockWidgetColorArgb.toInt()).copy(alpha = 0.72f) to BorderStroke(1.dp, VeilHairlineStrong)
        }
        else -> Color.Transparent to null
    }
    val targetHeight = minHeightDp.coerceIn(64, 380).dp
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = containerBorder,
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
                    color = resolveAdaptiveColor(
                        baseColor = VeilMutedSilver,
                        backgroundLuminance = surfacePalette.effectiveLuminance,
                        adaptive = adaptiveContrast,
                        allowLightSurfaceDeepening = false,
                    ),
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        InterceptableWidgetFrame(ctx).apply {
                            interceptTouches = isEditing || suppressChildTouches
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
                        val shouldIntercept = isEditing || suppressChildTouches
                        if (shouldIntercept && !frame.interceptTouches) {
                            frame.hostView?.cancelLongPress()
                            frame.cancelPendingInputEvents()
                        }
                        frame.interceptTouches = shouldIntercept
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
    weekdayFullText: String = weekdayShortText,
    shortDateText: String,
    ordinalDateText: String = shortDateText,
    nextAlarmText: String?,
    clockStyleId: String,
    clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    clockPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockTextAlignment: String = ClockTextAlignment.LEFT,
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    showClockAlarm: Boolean,
    showClockBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    showWeatherCityName: Boolean = false,
    weatherFocusForecastMode: String = WeatherFocusForecastMode.OFF,
    weatherFocusShowUvPrecip: Boolean = false,
    weatherFocusShowFooter: Boolean = true,
    analogClockStyle: String = AnalogClockStyleId.MINIMAL_DOTS,
    analogClockColorMode: String = AnalogClockColorMode.AUTO,
    analogClockShowSecondHand: Boolean = false,
    suppressChildTouches: Boolean = false,
    fontScale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    compact: Boolean,
    explicitHeightDp: Int?,
    onOpenClockSettings: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val normalizedFontScale = LocalGlobalFontScale.current
    val scale = if (compact) 0.9f * normalizedFontScale else normalizedFontScale
    val primaryFont = LocalGlobalFontFamily.current
    val secondaryFont = LocalGlobalFontFamily.current
    val secondaryScale = scale * 1.0f
    val horizontalAlign = resolveClockHorizontalAlignment(clockTextAlignment)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val globalWeight = LocalGlobalFontWeight.current
    val surfaceStyle = LocalSurfaceStyle.current
    val masterAccent = LocalMasterAccentColor.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccentArgb = masterAccent?.toArgb()?.toLong()?.and(0xFFFFFFFFL)
    val clockPalette = remember(
        clockDarkTranslucent,
        widgetAppearanceMode,
        clockWidgetColorArgb,
        labelFontColorArgb,
        adaptiveContrast,
        surfaceStyle,
        masterAccentArgb,
        isLightWallpaper,
    ) {
        resolveClockPalette(
            clockDarkTranslucent = clockDarkTranslucent,
            clockWidgetColorArgb = clockWidgetColorArgb,
            labelFontColorArgb = labelFontColorArgb,
            adaptiveContrast = adaptiveContrast,
            widgetAppearanceMode = widgetAppearanceMode,
            surfaceStyle = surfaceStyle,
            masterAccentColorArgb = masterAccentArgb,
            isLightWallpaper = isLightWallpaper,
        )
    }
    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val widgetTokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = widgetBoundsInRoot,
        isTransparent = !compact,
        cardContentColor = VeilSilver,
        adaptive = adaptiveContrast,
    )
    val effectiveOpenColor = widgetTokens.primaryColor
    val textShadow = if (compact) null else widgetTokens.primaryTextShadow
    val isForecastCardStyle = clockStyleId == ClockStyleId.ANALOG_FORECAST_CARD ||
        clockStyleId == ClockStyleId.FLIP_FORECAST_CARD ||
        clockStyleId == ClockStyleId.CONVEX_FLIP_GLASS_CARD
    val isStackedOverlapClock = (builtInId == BuiltInWidgetId.CLOCK || builtInId == BuiltInWidgetId.CLOCK_WEATHER) &&
        ClockStyleId.resolveActiveStyleId(clockStyleId) == ClockStyleId.STACKED_OVERLAP
    val isStackedOverlapVertical = isStackedOverlapClock &&
        ClockOverlapLayout.normalize(clockOverlapLayout) == ClockOverlapLayout.VERTICAL
    val isSelfContainedClockStyle = isForecastCardStyle ||
        clockStyleId == ClockStyleId.STACKED_OVERLAP
    val isCompactHeroWidget = builtInId == BuiltInWidgetId.COMPACT_WEATHER_HERO ||
        builtInId == BuiltInWidgetId.COMPACT_DAY_HERO ||
        builtInId == BuiltInWidgetId.COMPACT_TIME_HERO
    val isWeatherFocusOff = builtInId == BuiltInWidgetId.COMPACT_WEATHER_HERO &&
        WeatherFocusForecastMode.normalize(weatherFocusForecastMode) == WeatherFocusForecastMode.OFF
    val isWeatherFocusThreeDay = (
        builtInId == BuiltInWidgetId.COMPACT_WEATHER_HERO &&
            WeatherFocusForecastMode.normalize(weatherFocusForecastMode) == WeatherFocusForecastMode.THREE_DAY
        ) || builtInId == BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER
    val isVerticalForecastWidget = builtInId == BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST ||
        isWeatherFocusThreeDay
    val effectiveColumnHorizontalAlign = when {
        isStackedOverlapVertical || isWeatherFocusOff -> Alignment.Start
        builtInId == BuiltInWidgetId.ANALOG_CLOCK ||
            builtInId == BuiltInWidgetId.COMPACT_DAY_HERO ||
            builtInId == BuiltInWidgetId.COMPACT_TIME_HERO -> Alignment.CenterHorizontally
        else -> horizontalAlign
    }

    // Header widgets (compact == false) are 100% transparent and unclipped so protruding weather artwork isn't sliced;
    // folder widgets inside dark folder card keep a barely-visible tint for contrast.
    val slotModifier = modifier
        .fillMaxWidth()
        .then(
            if (explicitHeightDp != null) {
                if ((isForecastCardStyle || builtInId == BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST || (isCompactHeroWidget && !isWeatherFocusThreeDay)) && !compact) {
                    Modifier.heightIn(min = explicitHeightDp.dp)
                } else {
                    Modifier.height(explicitHeightDp.dp)
                }
            } else {
                Modifier
            },
        )
        .onGloballyPositioned { coords ->
            widgetBoundsInRoot = coords.boundsInRoot()
        }
        .testTag("builtin_widget_$builtInId")

    val innerContent: @Composable () -> Unit = {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = effectiveColumnHorizontalAlign,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (explicitHeightDp != null && isVerticalForecastWidget && !compact) {
                        Modifier.fillMaxHeight()
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (compact) {
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            when (builtInId) {
                BuiltInWidgetId.ANALOG_CLOCK -> {
                    AnalogClockWidget(
                        styleId = analogClockStyle,
                        colorMode = analogClockColorMode,
                        showSecondHand = analogClockShowSecondHand,
                        boundsInScreen = widgetBoundsInRoot,
                        interactive = !suppressChildTouches,
                        allowLiveTick = true,
                        modifier = if (explicitHeightDp != null) {
                            Modifier.wrapContentWidth().height(explicitHeightDp.dp)
                        } else if (compact) {
                            Modifier.wrapContentWidth().height(128.dp)
                        } else {
                            Modifier.wrapContentWidth()
                        },
                    )
                }

                BuiltInWidgetId.CLOCK -> {
                    StyledClockContent(
                        clockStyleId = clockStyleId,
                        clockTimeColorMode = clockTimeColorMode,
                        clockOverlapLayout = clockOverlapLayout,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayShortText = weekdayShortText,
                        weekdayFullText = weekdayFullText,
                        shortDateText = shortDateText,
                        ordinalDateText = ordinalDateText,
                        nextAlarmText = nextAlarmText,
                        showAlarm = true,
                        showBattery = true,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        scale = scale * 0.85f,
                        clockPrimaryFontScale = clockPrimaryFontScale,
                        clockSecondaryFontScale = clockSecondaryFontScale,
                        clockPrimaryFontFamily = clockPrimaryFontFamily,
                        clockSecondaryFontFamily = clockSecondaryFontFamily,
                        clockTextAlignment = clockTextAlignment,
                        clockDarkTranslucent = clockDarkTranslucent && !compact,
                        widgetAppearanceMode = widgetAppearanceMode,
                        clockGlassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        clockWidgetColorArgb = clockWidgetColorArgb,
                        labelFontColorArgb = if (compact) null else labelFontColorArgb,
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        showWeather = false,
                        animateSeconds = true,
                        textShadow = textShadow,
                        onClick = onOpenClockSettings,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        isOverWallpaper = !compact,
                        modifier = if (isStackedOverlapClock) Modifier.wrapContentWidth() else Modifier.fillMaxWidth(),
                    )
                }

                BuiltInWidgetId.FOUR_DAY_FORECAST -> {
                    FlipFourDayForecastWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        secondaryFont = secondaryFont,
                        scale = scale * 0.85f,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        compact = compact,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST -> {
                    VerticalThreeDayForecastWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        secondaryFont = secondaryFont,
                        scale = scale,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        compact = compact,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (explicitHeightDp != null && !compact) Modifier.fillMaxHeight() else Modifier),
                    )
                }

                BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> {
                    CompactWeatherHeroWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayShortText = weekdayShortText,
                        shortDateText = shortDateText,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        scale = scale,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        showCityName = showWeatherCityName,
                        forecastMode = WeatherFocusForecastMode.THREE_DAY,
                        showUvPrecip = weatherFocusShowUvPrecip,
                        showFooter = false,
                        assignedHeightDp = explicitHeightDp?.takeIf { !compact }?.dp,
                        compact = compact,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> {
                    CompactWeatherHeroWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayShortText = weekdayShortText,
                        shortDateText = shortDateText,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        scale = scale,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        showCityName = showWeatherCityName,
                        forecastMode = WeatherFocusForecastMode.FOUR_DAY,
                        showUvPrecip = weatherFocusShowUvPrecip,
                        showFooter = false,
                        compact = compact,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                BuiltInWidgetId.COMPACT_WEATHER_HERO -> {
                    CompactWeatherHeroWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayShortText = weekdayShortText,
                        shortDateText = shortDateText,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        scale = scale,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        showCityName = showWeatherCityName,
                        forecastMode = weatherFocusForecastMode,
                        showUvPrecip = weatherFocusShowUvPrecip,
                        showFooter = weatherFocusShowFooter,
                        assignedHeightDp = if (
                            WeatherFocusForecastMode.normalize(weatherFocusForecastMode) == WeatherFocusForecastMode.THREE_DAY
                        ) {
                            explicitHeightDp?.takeIf { !compact }?.dp
                        } else {
                            null
                        },
                        compact = compact,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = if (isWeatherFocusOff) Modifier.wrapContentWidth() else Modifier.fillMaxWidth(),
                    )
                }

                BuiltInWidgetId.COMPACT_DAY_HERO -> {
                    CompactDayHeroWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayShortText = weekdayShortText,
                        shortDateText = shortDateText,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        scale = scale,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        showCityName = showWeatherCityName,
                        compact = compact,
                        onClockClick = onOpenClockSettings,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = Modifier.wrapContentWidth(),
                    )
                }

                BuiltInWidgetId.COMPACT_TIME_HERO -> {
                    CompactTimeHeroWidget(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        timeText = timeText,
                        dateText = dateText,
                        weekdayFullText = weekdayFullText,
                        shortDateText = shortDateText,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        scale = scale,
                        glassOpacity = clockGlassOpacity,
                        backgroundMode = backgroundMode,
                        showCityName = showWeatherCityName,
                        compact = compact,
                        onClockClick = onOpenClockSettings,
                        onRequestWeatherPermission = onRequestWeatherPermission,
                        onOpenWeatherApp = onOpenWeatherApp,
                        modifier = Modifier.wrapContentWidth(),
                    )
                }

                BuiltInWidgetId.WEATHER -> {
                    BoxWithConstraints(modifier = Modifier.wrapContentWidth()) {
                        val weatherScale = if (compact) {
                            secondaryScale
                        } else {
                            computeResponsiveWidgetScale(
                                maxWidth = maxWidth,
                                maxHeight = maxHeight,
                                hasBoundedHeight = constraints.hasBoundedHeight,
                                baselineWidthDp = 160f,
                                baselineHeightDp = 28f,
                                userFontScale = secondaryScale,
                                minGeometryScale = 0.55f,
                                maxGeometryScale = 1.0f,
                            )
                        }
                        WeatherInlineSummaryRow(
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            scale = weatherScale,
                            secondaryFont = secondaryFont,
                            clockTextAlignment = clockTextAlignment,
                            foregroundColor = effectiveOpenColor,
                            secondaryColor = widgetTokens.secondaryColor,
                            permissionTint = widgetTokens.precipAccentColor,
                            textShadow = textShadow,
                            secondaryTextShadow = if (compact) null else widgetTokens.secondaryTextShadow,
                            accentTextShadow = widgetTokens.accentTextShadow,
                            dropShadowEnabled = widgetTokens.isTransparentBacked,
                            iconDropShadowColor = widgetTokens.iconDropShadowColor,
                            accentDropShadowColor = widgetTokens.accentDropShadowColor,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onOpenWeatherApp = onOpenWeatherApp,
                        )
                    }
                }

                BuiltInWidgetId.BATTERY_DATE -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val rowScale = if (compact) {
                            secondaryScale
                        } else {
                            computeResponsiveWidgetScale(
                                maxWidth = maxWidth,
                                maxHeight = maxHeight,
                                hasBoundedHeight = constraints.hasBoundedHeight,
                                baselineWidthDp = 180f,
                                baselineHeightDp = 26f,
                                userFontScale = secondaryScale,
                                minGeometryScale = 0.55f,
                                maxGeometryScale = 1.0f,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = if (compact) {
                                        resolveGlobalFontWeight(globalWeight)
                                    } else {
                                        resolveSmartDesktopFontWeight(effectiveOpenColor, FontWeight.Medium, globalWeight)
                                    },
                                    fontSize = (12f * rowScale).sp,
                                    shadow = textShadow,
                                ),
                                color = effectiveOpenColor,
                            )
                            BatteryInlineBadge(
                                batteryPercent = batteryPercent,
                                isCharging = isCharging,
                                scale = rowScale,
                                secondaryFont = secondaryFont,
                                foregroundColor = effectiveOpenColor,
                                adaptiveAccentColor = widgetTokens.adaptiveAccentColor,
                                sampledWallpaperLuminance = widgetTokens.sampledWallpaperLuminance,
                                textShadow = textShadow,
                                dropShadowEnabled = widgetTokens.isTransparentBacked,
                                accentDropShadowColor = widgetTokens.accentDropShadowColor,
                            )
                        }
                    }
                }

                else -> {
                    // CLOCK_WEATHER
                    Column(
                        horizontalAlignment = if (isStackedOverlapVertical) Alignment.Start else horizontalAlign,
                        modifier = if (isStackedOverlapClock) Modifier.wrapContentWidth() else Modifier.fillMaxWidth(),
                    ) {
                        StyledClockContent(
                            clockStyleId = clockStyleId,
                            clockTimeColorMode = clockTimeColorMode,
                            clockOverlapLayout = clockOverlapLayout,
                            timeText = timeText,
                            dateText = dateText,
                            weekdayShortText = weekdayShortText,
                            weekdayFullText = weekdayFullText,
                            shortDateText = shortDateText,
                            ordinalDateText = ordinalDateText,
                            nextAlarmText = nextAlarmText,
                            showAlarm = true,
                            showBattery = true,
                            batteryPercent = batteryPercent,
                            isCharging = isCharging,
                            scale = scale * 0.85f,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            clockPrimaryFontFamily = clockPrimaryFontFamily,
                            clockSecondaryFontFamily = clockSecondaryFontFamily,
                            clockTextAlignment = clockTextAlignment,
                            clockDarkTranslucent = clockDarkTranslucent && !compact,
                            widgetAppearanceMode = widgetAppearanceMode,
                            clockGlassOpacity = clockGlassOpacity,
                            backgroundMode = backgroundMode,
                            clockWidgetColorArgb = clockWidgetColorArgb,
                            labelFontColorArgb = if (compact) null else labelFontColorArgb,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            showWeather = true,
                            animateSeconds = true,
                            textShadow = textShadow,
                            onClick = onOpenClockSettings,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onOpenWeatherApp = onOpenWeatherApp,
                            isOverWallpaper = !compact,
                            modifier = if (isStackedOverlapClock) Modifier.wrapContentWidth() else Modifier.fillMaxWidth(),
                        )
                        if (!isSelfContainedClockStyle) {
                            Spacer(modifier = Modifier.height(6.dp))
                            WeatherInlineSummaryRow(
                                weatherState = weatherState,
                                useFahrenheit = useFahrenheit,
                                scale = secondaryScale,
                                secondaryFont = secondaryFont,
                                clockTextAlignment = clockTextAlignment,
                                foregroundColor = effectiveOpenColor,
                                secondaryColor = widgetTokens.secondaryColor,
                                permissionTint = widgetTokens.precipAccentColor,
                                textShadow = textShadow,
                                secondaryTextShadow = if (compact) null else widgetTokens.secondaryTextShadow,
                                accentTextShadow = widgetTokens.accentTextShadow,
                                dropShadowEnabled = widgetTokens.isTransparentBacked,
                                iconDropShadowColor = widgetTokens.iconDropShadowColor,
                                accentDropShadowColor = widgetTokens.accentDropShadowColor,
                                onRequestWeatherPermission = onRequestWeatherPermission,
                                onOpenWeatherApp = onOpenWeatherApp,
                            )
                        }
                    }
                }
            }
        }
    }

    if (compact) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.05f),
            border = BorderStroke(0.75.dp, VeilHairline),
            modifier = slotModifier,
        ) {
            innerContent()
        }
    } else {
        Box(modifier = slotModifier) {
            innerContent()
        }
    }
}

@Composable
private fun BatteryInlineBadge(
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    secondaryFont: androidx.compose.ui.text.font.FontFamily = LocalGlobalFontFamily.current,
    foregroundColor: Color = VeilMutedSilver,
    adaptiveAccentColor: Color = LocalVeilAccent.current,
    sampledWallpaperLuminance: Float = LocalAdaptiveContrast.current.wallpaperLuminance,
    textShadow: Shadow?,
    dropShadowEnabled: Boolean = false,
    accentDropShadowColor: Color = Color.Black.copy(alpha = 0.62f),
) {
    val globalWeight = LocalGlobalFontWeight.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        VeilVerticalBatteryIcon(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            iconSize = (14f * scale).dp,
            outlineColor = foregroundColor,
            adaptiveAccentColor = adaptiveAccentColor,
            backgroundLuminance = sampledWallpaperLuminance,
            dropShadowEnabled = dropShadowEnabled,
            shadowColor = accentDropShadowColor,
        )
        Spacer(modifier = Modifier.width((3f * scale).dp))
        Text(
            text = "$batteryPercent%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = secondaryFont,
                fontWeight = if (textShadow != null) {
                    resolveSmartDesktopFontWeight(foregroundColor, FontWeight.Medium, globalWeight)
                } else {
                    resolveGlobalFontWeight(globalWeight)
                },
                fontSize = (11f * scale).sp,
                shadow = textShadow,
            ),
            color = foregroundColor,
        )
    }
}

@Composable
private fun WeatherInlineSummaryRow(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    scale: Float,
    secondaryFont: androidx.compose.ui.text.font.FontFamily = LocalGlobalFontFamily.current,
    clockTextAlignment: String = ClockTextAlignment.LEFT,
    foregroundColor: Color = VeilSilver,
    secondaryColor: Color = foregroundColor,
    permissionTint: Color = foregroundColor,
    textShadow: Shadow?,
    secondaryTextShadow: Shadow? = textShadow,
    accentTextShadow: Shadow? = textShadow,
    dropShadowEnabled: Boolean = false,
    iconDropShadowColor: Color = Color.Black.copy(alpha = 0.62f),
    accentDropShadowColor: Color = iconDropShadowColor,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
) {
    val globalWeight = LocalGlobalFontWeight.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (clockTextAlignment) {
            ClockTextAlignment.CENTER -> Arrangement.Center
            ClockTextAlignment.RIGHT -> Arrangement.End
            else -> Arrangement.Start
        },
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                when (weatherState) {
                    is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                    else -> onOpenWeatherApp()
                }
            }
            .padding(vertical = 2.dp)
            .testTag("weather_inline_button"),
    ) {
        when (weatherState) {
            is WeatherState.Loaded -> {
                val displayTemp = if (useFahrenheit) {
                    "${(weatherState.temperatureC * 9.0 / 5.0 + 32.0).roundToInt()}°F"
                } else {
                    "${weatherState.temperatureC.roundToInt()}°C"
                }
                VeilAdaptiveIcon(
                    imageVector = widgetWeatherIconForCode(weatherState.weatherCode),
                    contentDescription = stringResource(R.string.cd_weather_icon),
                    tint = foregroundColor,
                    iconSize = (15f * scale).dp,
                    dropShadowEnabled = dropShadowEnabled,
                    shadowColor = iconDropShadowColor,
                )
                Spacer(modifier = Modifier.width((5f * scale).dp))
                Text(
                    text = "$displayTemp ${weatherState.summary}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = if (textShadow != null) {
                            resolveSmartDesktopFontWeight(foregroundColor, FontWeight.Medium, globalWeight)
                        } else {
                            resolveGlobalFontWeight(globalWeight)
                        },
                        fontSize = (11.5f * scale).sp,
                        lineHeight = (15f * scale).sp,
                        letterSpacing = 0.2.sp,
                        shadow = textShadow,
                    ),
                    color = foregroundColor,
                )
            }
            WeatherState.Loading -> {
                Text(
                    text = stringResource(R.string.weather_loading),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = secondaryFont,
                        fontWeight = if (secondaryTextShadow != null) {
                            resolveSmartDesktopFontWeight(secondaryColor, FontWeight.Medium, globalWeight)
                        } else {
                            resolveGlobalFontWeight(globalWeight)
                        },
                        fontSize = (11f * scale).sp,
                        lineHeight = (14.5f * scale).sp,
                        shadow = secondaryTextShadow,
                    ),
                    color = secondaryColor,
                )
            }
            WeatherState.NeedsPermission -> {
                VeilAdaptiveIcon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = stringResource(R.string.cd_weather_icon),
                    tint = permissionTint,
                    iconSize = (14f * scale).dp,
                    dropShadowEnabled = dropShadowEnabled,
                    shadowColor = accentDropShadowColor,
                )
                Spacer(modifier = Modifier.width((3f * scale).dp))
                Text(
                    text = stringResource(R.string.weather_tap_enable),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveAdaptiveAccentFontWeight(FontWeight.SemiBold, globalWeight = globalWeight),
                        fontSize = (11.5f * scale).sp,
                        lineHeight = (15f * scale).sp,
                        letterSpacing = 0.2.sp,
                        shadow = accentTextShadow,
                    ),
                    color = permissionTint,
                )
            }
            WeatherState.Unavailable -> {
                Text(
                    text = stringResource(R.string.weather_unavailable),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = secondaryFont,
                        fontWeight = if (secondaryTextShadow != null) {
                            resolveSmartDesktopFontWeight(secondaryColor, FontWeight.Medium, globalWeight)
                        } else {
                            resolveGlobalFontWeight(globalWeight)
                        },
                        fontSize = (11f * scale).sp,
                        lineHeight = (14.5f * scale).sp,
                        shadow = secondaryTextShadow,
                    ),
                    color = secondaryColor,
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
