package com.example.ui.components

import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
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
import com.example.model.ClockFontFamilyId
import com.example.model.ClockStyleId
import com.example.model.ClockTextAlignment
import com.example.model.ClockWidgetDefaults
import com.example.model.StackedWidgetPage
import com.example.model.UnifiedVeilColorScale
import com.example.model.WeatherState
import com.example.model.WidgetAppearanceMode
import com.example.model.WidgetSlotConfig
import com.example.ui.screens.UnifiedColorScaleControl
import com.example.ui.theme.CaveatFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.RubikFontFamily
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import kotlin.math.roundToInt
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.rememberWallpaperRegionContrast
import com.example.ui.theme.resolveAdaptiveColor
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

const val BUILTIN_HEADER_WIDGET_KEY = "builtin_header"

data class FloatingMenuAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isDestructive: Boolean = false,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
fun FloatingGlassActionMenuPopup(
    expanded: Boolean,
    focusable: Boolean,
    actions: List<FloatingMenuAction>,
    onDismiss: () -> Unit,
    offset: IntOffset = IntOffset.Zero,
    alignment: Alignment = Alignment.TopCenter,
    menuTestTag: String = "floating_action_menu",
) {
    if (!expanded || actions.isEmpty()) return
    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = focusable,
            dismissOnBackPress = focusable,
            dismissOnClickOutside = focusable,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xEC0D121A),
            border = BorderStroke(1.dp, VeilHairlineStrong),
            shadowElevation = 14.dp,
            modifier = Modifier
                .width(236.dp)
                .testTag(menuTestTag),
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                actions.forEachIndexed { index, action ->
                    val contentTint = if (action.isDestructive) VeilErrorSoft else VeilSilver
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(enabled = focusable) {
                                onDismiss()
                                action.onClick()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag(action.testTag),
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = if (action.isDestructive) VeilErrorSoft else LocalVeilAccent.current,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (index < actions.lastIndex) {
                        HorizontalDivider(color = VeilHairline.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

fun resolveClockFontFamily(fontFamilyId: String, presetFallback: FontFamily): FontFamily = when (fontFamilyId) {
    ClockFontFamilyId.OUTFIT -> OutfitFontFamily
    ClockFontFamilyId.PLUS_JAKARTA -> PlusJakartaFontFamily
    ClockFontFamilyId.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    ClockFontFamilyId.RUBIK -> RubikFontFamily
    ClockFontFamilyId.PACIFICO -> PacificoFontFamily
    ClockFontFamilyId.CAVEAT -> CaveatFontFamily
    else -> presetFallback
}

fun resolveClockHorizontalAlignment(clockTextAlignment: String): Alignment.Horizontal = when (clockTextAlignment) {
    ClockTextAlignment.CENTER -> Alignment.CenterHorizontally
    ClockTextAlignment.RIGHT -> Alignment.End
    else -> Alignment.Start
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuiltInHeaderCard(
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    weekdayFullText: String = weekdayShortText,
    shortDateText: String,
    ordinalDateText: String = shortDateText,
    nextAlarmText: String?,
    clockStyleId: String,
    clockPrimaryFontFamily: String,
    clockSecondaryFontFamily: String,
    clockTextAlignment: String,
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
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
    canvasMaxWidthDp: Float,
    canvasMaxHeightDp: Float,
    canvasMinYDp: Float = 0f,
    editingWidgetKey: String?,
    widgetHost: LauncherWidgetHost,
    onSnapDragPosition: (
        itemId: String,
        candidateXdp: Float,
        candidateYdp: Float,
        itemWidthDp: Float,
        itemHeightDp: Float,
    ) -> Offset,
    onItemDragFinished: () -> Unit,
    onReportRestingBounds: (itemId: String, boundsDp: Rect) -> Unit,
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
    onRemoveDisplayedBuiltInHeaderPage: (StackedWidgetPage?) -> Unit,
    onOpenClockSettings: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!showBuiltInClock && !showBuiltInWeather && builtInStackedPages.isEmpty()) return

    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val masterAccentArgb = masterAccent?.toArgb()?.toLong()?.and(0xFFFFFFFFL)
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
    val effectiveTextShadow = if (widgetAppearanceMode == WidgetAppearanceMode.TRANSLUCENT_GLASS || clockDarkTranslucent) {
        null
    } else {
        resolveSmartDesktopTextShadow(clockPalette.openTextForeground)
    }

    var liveTopOffsetDp by remember {
        mutableFloatStateOf(topOffsetDp.coerceIn(canvasMinYDp, (canvasMaxHeightDp - 48f).coerceAtLeast(24f)))
    }
    var liveOffsetXDp by remember { mutableFloatStateOf(builtInOffsetXDp) }
    var liveFontScale by remember { mutableFloatStateOf(fontScale) }
    var liveWidthFraction by remember { mutableFloatStateOf(builtInWidthFraction) }
    var isBuiltInDragging by remember { mutableStateOf(false) }
    var measuredWidthDp by remember { mutableFloatStateOf(canvasMaxWidthDp.coerceAtLeast(160f)) }
    var measuredHeightDp by remember { mutableFloatStateOf(140f) }

    var showHoldMenu by remember { mutableStateOf(false) }
    var holdMenuFocusable by remember { mutableStateOf(false) }
    var suppressChildClicks by remember { mutableStateOf(false) }

    LaunchedEffect(topOffsetDp, builtInOffsetXDp, fontScale, builtInWidthFraction, isBuiltInDragging, canvasMinYDp) {
        if (!isBuiltInDragging) {
            liveTopOffsetDp = topOffsetDp.coerceIn(canvasMinYDp, (canvasMaxHeightDp - 48f).coerceAtLeast(24f))
            liveOffsetXDp = builtInOffsetXDp.coerceIn(0f, (canvasMaxWidthDp - 80f).coerceAtLeast(24f))
            liveFontScale = fontScale.coerceIn(0.75f, 1.45f)
            liveWidthFraction = builtInWidthFraction.coerceIn(0.45f, 1.0f)
        }
    }

    var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var headerBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val latestCoords by rememberUpdatedState(itemCoords)
    val headerUnifiedContrast = rememberAnimatedUnifiedAdaptiveContrast(headerBoundsInRoot)

    LaunchedEffect(liveOffsetXDp, liveTopOffsetDp, measuredWidthDp, measuredHeightDp, isBuiltInDragging) {
        if (!isBuiltInDragging) {
            onReportRestingBounds(
                BUILTIN_HEADER_WIDGET_KEY,
                Rect(
                    left = liveOffsetXDp,
                    top = liveTopOffsetDp,
                    right = liveOffsetXDp + measuredWidthDp,
                    bottom = liveTopOffsetDp + measuredHeightDp,
                ),
            )
        }
    }

    val isBuiltInEditing = editingWidgetKey == BUILTIN_HEADER_WIDGET_KEY
    val latestBuiltInEditing by rememberUpdatedState(isBuiltInEditing)
    val latestCommitBuiltIn by rememberUpdatedState(onCommitBuiltInHeaderTransform)
    val latestSnapDrag by rememberUpdatedState(onSnapDragPosition)
    val latestDragFinished by rememberUpdatedState(onItemDragFinished)
    val builtInScaleAnim by animateFloatAsState(
        targetValue = if (isBuiltInEditing || isBuiltInDragging) 1.015f else 1f,
        animationSpec = spring(),
        label = "builtin_header_edit_scale",
    )

    val clampedScale = liveFontScale.coerceIn(0.75f, 1.45f)
    val totalBuiltInPages = 1 + builtInStackedPages.size
    val showAsStack = builtInStackable || builtInStackedPages.isNotEmpty()
    val latestHasMultiPageStack by rememberUpdatedState(showAsStack && builtInStackedPages.isNotEmpty())
    val pagerState = rememberPagerState(pageCount = { totalBuiltInPages })
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (totalBuiltInPages - 1).coerceAtLeast(0))
    val currentExtraPage = if (currentPageIndex > 0) {
        builtInStackedPages.getOrNull(currentPageIndex - 1)
    } else {
        null
    }
    val hasCustomBuiltInLayout = topOffsetDp > 1f || abs(builtInOffsetXDp) > 1f ||
        builtInWidthFraction < 0.99f || abs(fontScale - 1.0f) > 0.02f

    val targetWidth = (canvasMaxWidthDp * liveWidthFraction.coerceIn(0.45f, 1.0f)).coerceAtLeast(140f).dp
    val maxCanvasX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
    val maxCanvasY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = with(density) { liveOffsetXDp.coerceIn(0f, maxCanvasX).dp.roundToPx() },
                    y = with(density) { liveTopOffsetDp.coerceIn(canvasMinYDp, maxCanvasY).dp.roundToPx() },
                )
            }
            .width(targetWidth)
            .zIndex(if (isBuiltInEditing || isBuiltInDragging || showHoldMenu) 25f else 1f)
            .graphicsLayer {
                scaleX = builtInScaleAnim
                scaleY = builtInScaleAnim
            }
            .onSizeChanged { size ->
                measuredWidthDp = size.width / density.density
                measuredHeightDp = size.height / density.density
            }
            .onGloballyPositioned { coords ->
                itemCoords = coords
                headerBoundsInRoot = coords.boundsInRoot()
            }
            .pointerInput(BUILTIN_HEADER_WIDGET_KEY, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                fun toRoot(localPos: Offset): Offset =
                    latestCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (latestBuiltInEditing) return@awaitEachGesture
                    suppressChildClicks = false

                    val touchSlop = viewConfiguration.touchSlop
                    val holdJitterSlop = (touchSlop * 1.5f).coerceAtLeast(22f)
                    val dragBreakSlop = (touchSlop * 0.5f).coerceAtLeast(6f)
                    val longPressMs = minOf(viewConfiguration.longPressTimeoutMillis, 260L)
                    val downUptimeMs = down.uptimeMillis
                    val anchorRootPos = toRoot(down.position)
                    var movedBeforeTimeout = false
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
                                movedBeforeTimeout = true
                                break
                            }
                            val delta = toRoot(change.position) - anchorRootPos
                            val isPagerSwipe = latestHasMultiPageStack &&
                                abs(delta.x) > touchSlop &&
                                abs(delta.x) > abs(delta.y)
                            if (isPagerSwipe || delta.getDistance() > holdJitterSlop) {
                                movedBeforeTimeout = true
                                break
                            }
                        }
                        true
                    }

                    if (movedBeforeTimeout && !consumedByOther && !latestHasMultiPageStack) {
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

                    val timedOutOnHold = earlyExit == null && !movedBeforeTimeout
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
                        val dragStartY = liveTopOffsetDp
                        val dragStartRootPos = anchorRootPos

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            event.changes.forEach { it.consume() }
                            if (!change.pressed) {
                                if (hasStartedDrag) {
                                    isBuiltInDragging = false
                                    latestDragFinished()
                                    latestCommitBuiltIn(
                                        liveTopOffsetDp,
                                        liveOffsetXDp,
                                        liveFontScale,
                                        liveWidthFraction,
                                    )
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
                                    isBuiltInDragging = true
                                }
                            }
                            if (hasStartedDrag) {
                                val maxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
                                val maxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
                                val rawXdp = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                    .coerceIn(0f, maxX)
                                val rawYdp = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                    .coerceIn(canvasMinYDp, maxY)
                                val snapped = latestSnapDrag(
                                    BUILTIN_HEADER_WIDGET_KEY,
                                    rawXdp,
                                    rawYdp,
                                    measuredWidthDp,
                                    measuredHeightDp,
                                )
                                liveOffsetXDp = snapped.x.coerceIn(0f, maxX)
                                liveTopOffsetDp = snapped.y.coerceIn(canvasMinYDp, maxY)
                            }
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
            )
            .testTag("top_header_widget"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            @Composable
            fun BuiltInHeaderPrimaryPage() {
                val alignedHorizontal = resolveClockHorizontalAlignment(clockTextAlignment)
                val isForecastCardStyle = showBuiltInClock && (
                    clockStyleId == ClockStyleId.ANALOG_FORECAST_CARD ||
                        clockStyleId == ClockStyleId.DIGITAL_FORECAST_CARD ||
                        clockStyleId == ClockStyleId.FLIP_FORECAST_CARD ||
                        clockStyleId == ClockStyleId.COMPACT_FLIP_GLASS_CARD
                    )
                val headerScrimColor = Color.Transparent
                Column(
                    horizontalAlignment = alignedHorizontal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(headerScrimColor)
                        .then(
                            if (!isForecastCardStyle) {
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (showBuiltInClock) {
                        StyledClockContent(
                            clockStyleId = clockStyleId,
                            timeText = timeText,
                            dateText = dateText,
                            weekdayShortText = weekdayShortText,
                            weekdayFullText = weekdayFullText,
                            shortDateText = shortDateText,
                            ordinalDateText = ordinalDateText,
                            nextAlarmText = nextAlarmText,
                            showAlarm = showClockAlarm,
                            showBattery = showClockBattery,
                            batteryPercent = batteryPercent,
                            isCharging = isCharging,
                            scale = clampedScale,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            clockPrimaryFontFamily = clockPrimaryFontFamily,
                            clockSecondaryFontFamily = clockSecondaryFontFamily,
                            clockTextAlignment = clockTextAlignment,
                            clockDarkTranslucent = clockDarkTranslucent,
                            widgetAppearanceMode = widgetAppearanceMode,
                            clockGlassOpacity = clockGlassOpacity,
                            clockWidgetColorArgb = clockWidgetColorArgb,
                            labelFontColorArgb = labelFontColorArgb,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            showWeather = showBuiltInWeather,
                            animateSeconds = true,
                            textShadow = effectiveTextShadow,
                            onClick = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onOpenClockSettings()
                            },
                            onRequestWeatherPermission = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onRequestWeatherPermission()
                            },
                            onOpenWeatherApp = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onOpenWeatherApp()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (showBuiltInWeather && !isForecastCardStyle) {
                        if (showBuiltInClock) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        val secondaryFont = resolveClockFontFamily(clockSecondaryFontFamily, PlusJakartaFontFamily)
                        val weatherScale = clampedScale * 1.0f
                        var weatherBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
                        val weatherUnifiedContrast = rememberAnimatedUnifiedAdaptiveContrast(
                            boundsInScreen = if (weatherBoundsInRoot != Rect.Zero) weatherBoundsInRoot else headerBoundsInRoot,
                        )
                        val matchedWeatherColor = weatherUnifiedContrast.foregroundColor
                        val weatherTextShadow = resolveSmartDesktopTextShadow(matchedWeatherColor)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = when (clockTextAlignment) {
                                ClockTextAlignment.CENTER -> Arrangement.Center
                                ClockTextAlignment.RIGHT -> Arrangement.End
                                else -> Arrangement.Start
                            },
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    weatherBoundsInRoot = coords.boundsInRoot()
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) {
                                        when (weatherState) {
                                            is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                                            else -> onOpenWeatherApp()
                                        }
                                    }
                                }
                                .padding(vertical = 2.dp)
                                .testTag("header_weather_button"),
                        ) {
                            val metaStyle = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(matchedWeatherColor, FontWeight.Medium),
                                fontSize = (12f * weatherScale).sp,
                                lineHeight = (16f * weatherScale).sp,
                                letterSpacing = 0.2.sp,
                                shadow = weatherTextShadow,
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
                                        tint = matchedWeatherColor,
                                        modifier = Modifier.size((15f * clampedScale).dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "$displayTemp ${weatherState.summary}",
                                        style = metaStyle,
                                        color = matchedWeatherColor,
                                    )
                                }
                                WeatherState.Loading -> {
                                    Text(
                                        text = stringResource(R.string.weather_loading),
                                        style = metaStyle,
                                        color = matchedWeatherColor.copy(alpha = 0.78f),
                                    )
                                }
                                WeatherState.NeedsPermission -> {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = stringResource(R.string.cd_weather_icon),
                                        tint = matchedWeatherColor,
                                        modifier = Modifier.size((14f * clampedScale).dp),
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.weather_tap_enable),
                                        style = metaStyle,
                                        color = matchedWeatherColor,
                                    )
                                }
                                WeatherState.Unavailable -> {
                                    Text(
                                        text = stringResource(R.string.weather_unavailable),
                                        style = metaStyle,
                                        color = matchedWeatherColor.copy(alpha = 0.78f),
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
                    userScrollEnabled = !isBuiltInEditing && !isBuiltInDragging,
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
                            weekdayFullText = weekdayFullText,
                            shortDateText = shortDateText,
                            ordinalDateText = ordinalDateText,
                            nextAlarmText = nextAlarmText,
                            clockStyleId = clockStyleId,
                            clockPrimaryFontFamily = clockPrimaryFontFamily,
                            clockSecondaryFontFamily = clockSecondaryFontFamily,
                            clockTextAlignment = clockTextAlignment,
                            clockDarkTranslucent = clockDarkTranslucent,
                            widgetAppearanceMode = widgetAppearanceMode,
                            clockGlassOpacity = clockGlassOpacity,
                            clockWidgetColorArgb = clockWidgetColorArgb,
                            labelFontColorArgb = labelFontColorArgb,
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
                            suppressChildTouches = isBuiltInEditing || isBuiltInDragging || showHoldMenu || suppressChildClicks,
                            onOpenClockSettings = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onOpenClockSettings()
                            },
                            onRequestWeatherPermission = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onRequestWeatherPermission()
                            },
                            onOpenWeatherApp = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onOpenWeatherApp()
                            },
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

        // Long-press action menu (disappears automatically if drag starts)
        val menuActions = buildList {
            add(
                FloatingMenuAction(
                    id = "customize",
                    label = stringResource(R.string.widget_action_customize),
                    icon = Icons.Outlined.Tune,
                    testTag = "builtin_header_menu_customize",
                    onClick = onOpenClockSettings,
                ),
            )
            add(
                FloatingMenuAction(
                    id = "resize",
                    label = stringResource(R.string.widget_action_resize_stack),
                    icon = Icons.Outlined.AspectRatio,
                    testTag = "builtin_header_menu_resize",
                    onClick = { onEnterWidgetEditMode(BUILTIN_HEADER_WIDGET_KEY) },
                ),
            )
            if (totalBuiltInPages < WidgetSlotConfig.MAX_HEADER_STACK_SIZE) {
                add(
                    FloatingMenuAction(
                        id = "add_stack",
                        label = stringResource(R.string.widget_action_add_to_stack),
                        icon = Icons.Outlined.Add,
                        testTag = "builtin_header_menu_add_stack",
                        onClick = onRequestAddBuiltInStackPage,
                    ),
                )
            }
            add(
                FloatingMenuAction(
                    id = "remove",
                    label = stringResource(
                        if (currentExtraPage != null) R.string.widget_action_remove_page else R.string.widget_action_remove,
                    ),
                    icon = Icons.Outlined.DeleteOutline,
                    isDestructive = true,
                    testTag = "builtin_header_menu_remove",
                    onClick = { onRemoveDisplayedBuiltInHeaderPage(currentExtraPage) },
                ),
            )
        }
        val showMenuBelow = liveTopOffsetDp < 150f
        FloatingGlassActionMenuPopup(
            expanded = showHoldMenu && !isBuiltInEditing,
            focusable = holdMenuFocusable,
            actions = menuActions,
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
            menuTestTag = "builtin_header_action_menu",
        )

        if (isBuiltInEditing) {
            // Body drag overlay in edit mode
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(BUILTIN_HEADER_WIDGET_KEY, canvasMaxWidthDp, canvasMaxHeightDp, canvasMinYDp) {
                        var dragStartX = liveOffsetXDp
                        var dragStartY = liveTopOffsetDp
                        var dragStartRootPos = Offset.Zero
                        fun toRoot(localPos: Offset): Offset =
                            latestCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                isBuiltInDragging = true
                                dragStartX = liveOffsetXDp
                                dragStartY = liveTopOffsetDp
                                dragStartRootPos = toRoot(startOffset)
                            },
                            onDragCancel = {
                                isBuiltInDragging = false
                                latestDragFinished()
                            },
                            onDragEnd = {
                                isBuiltInDragging = false
                                latestDragFinished()
                                latestCommitBuiltIn(
                                    liveTopOffsetDp,
                                    liveOffsetXDp,
                                    liveFontScale,
                                    liveWidthFraction,
                                )
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val currentRootPos = toRoot(change.position)
                                val maxX = (canvasMaxWidthDp - measuredWidthDp).coerceAtLeast(0f)
                                val maxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
                                val rawXdp = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / density.density)
                                    .coerceIn(0f, maxX)
                                val rawYdp = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / density.density)
                                    .coerceIn(canvasMinYDp, maxY)
                                val snapped = latestSnapDrag(
                                    BUILTIN_HEADER_WIDGET_KEY,
                                    rawXdp,
                                    rawYdp,
                                    measuredWidthDp,
                                    measuredHeightDp,
                                )
                                liveOffsetXDp = snapped.x.coerceIn(0f, maxX)
                                liveTopOffsetDp = snapped.y.coerceIn(canvasMinYDp, maxY)
                            },
                        )
                    },
            )

            ResizeHandleEdge(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-24).dp),
                onDragDelta = { delta ->
                    val deltaDp = delta.y / density.density
                    val maxY = (canvasMaxHeightDp - measuredHeightDp).coerceAtLeast(canvasMinYDp)
                    liveTopOffsetDp = (liveTopOffsetDp + deltaDp).coerceIn(canvasMinYDp, maxY)
                },
                onDragFinished = {
                    latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                },
            )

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

            ResizeHandleEdge(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 24.dp),
                onDragDelta = { delta ->
                    val deltaDp = delta.x / density.density
                    val maxWidthDp = canvasMaxWidthDp.coerceAtLeast(120f)
                    liveWidthFraction = (liveWidthFraction + deltaDp / maxWidthDp).coerceIn(0.45f, 1.0f)
                },
                onDragFinished = {
                    latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                },
            )

            ResizeHandleEdge(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-24).dp),
                onDragDelta = { delta ->
                    val deltaDp = delta.x / density.density
                    val maxWidthDp = canvasMaxWidthDp.coerceAtLeast(120f)
                    val oldFraction = liveWidthFraction
                    val nextFraction = (oldFraction - deltaDp / maxWidthDp).coerceIn(0.45f, 1.0f)
                    val actualDeltaDp = (oldFraction - nextFraction) * maxWidthDp
                    liveWidthFraction = nextFraction
                    liveOffsetXDp = (liveOffsetXDp + actualDeltaDp).coerceIn(0f, (canvasMaxWidthDp - 80f).coerceAtLeast(0f))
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

                        if (currentExtraPage != null) {
                            IconButton(
                                onClick = { onRemoveDisplayedBuiltInHeaderPage(currentExtraPage) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyledClockContent(
    clockStyleId: String,
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    weekdayFullText: String = weekdayShortText,
    shortDateText: String,
    ordinalDateText: String = shortDateText,
    nextAlarmText: String?,
    showAlarm: Boolean,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    clockPrimaryFontScale: Float = 1.0f,
    clockSecondaryFontScale: Float = 1.0f,
    clockPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    clockTextAlignment: String = ClockTextAlignment.LEFT,
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    weatherState: WeatherState = WeatherState.Unavailable,
    useFahrenheit: Boolean = true,
    showWeather: Boolean = true,
    animateSeconds: Boolean = false,
    textShadow: Shadow?,
    onClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit = {},
    onOpenWeatherApp: () -> Unit = {},
    isOverWallpaper: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val safeWeekday = weekdayShortText.ifBlank { dateText.take(3) }
    val safeWeekdayFull = weekdayFullText.ifBlank { safeWeekday }
    val safeShortDate = shortDateText.ifBlank { dateText }
    val safeOrdinalDate = ordinalDateText.ifBlank { safeShortDate }
    val primaryScale = scale * 1.5f
    val secondaryScale = scale * 1.0f
    val horizontalAlign = resolveClockHorizontalAlignment(clockTextAlignment)
    val boxContentAlign = when (clockTextAlignment) {
        ClockTextAlignment.CENTER -> Alignment.Center
        ClockTextAlignment.RIGHT -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val secondaryFont = resolveClockFontFamily(clockSecondaryFontFamily, PlusJakartaFontFamily)
    val density = LocalDensity.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val masterAccent = LocalMasterAccentColor.current
    val masterAccentArgb = masterAccent?.toArgb()?.toLong()?.and(0xFFFFFFFFL)
    val palette = remember(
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
    var clockBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val unifiedClockContrast = rememberAnimatedUnifiedAdaptiveContrast(clockBoundsInRoot)
    val useAdaptiveOverWallpaper = isOverWallpaper
    val matchedOpenColor = if (useAdaptiveOverWallpaper) {
        unifiedClockContrast.foregroundColor
    } else {
        palette.openTextForeground
    }
    val effectiveShadow = when {
        useAdaptiveOverWallpaper -> resolveSmartDesktopTextShadow(matchedOpenColor)
        textShadow != null -> resolveSmartDesktopTextShadow(matchedOpenColor)
        else -> null
    }

    Column(
        horizontalAlignment = horizontalAlign,
        modifier = modifier
            .onGloballyPositioned { coords ->
                clockBoundsInRoot = coords.boundsInRoot()
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .testTag("header_clock_text"),
    ) {
        when (clockStyleId) {
            ClockStyleId.ANALOG_FORECAST_CARD -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, PlusJakartaFontFamily)
                ForecastCardClockWidget(
                    isAnalog = true,
                    palette = palette,
                    timeText = timeText,
                    weekdayFullText = safeWeekdayFull,
                    ordinalDateText = safeOrdinalDate,
                    weatherState = weatherState,
                    useFahrenheit = useFahrenheit,
                    showWeather = showWeather,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = scale,
                    animateSeconds = animateSeconds,
                    onClockClick = onClick,
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ClockStyleId.DIGITAL_FORECAST_CARD -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, OutfitFontFamily)
                ForecastCardClockWidget(
                    isAnalog = false,
                    palette = palette,
                    timeText = timeText,
                    weekdayFullText = safeWeekdayFull,
                    ordinalDateText = safeOrdinalDate,
                    weatherState = weatherState,
                    useFahrenheit = useFahrenheit,
                    showWeather = showWeather,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = scale,
                    animateSeconds = false,
                    onClockClick = onClick,
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ClockStyleId.FLIP_FORECAST_CARD -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, OutfitFontFamily)
                FlipForecastClockWidget(
                    timeText = timeText,
                    weatherState = weatherState,
                    useFahrenheit = useFahrenheit,
                    glassOpacity = clockGlassOpacity,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = scale,
                    isPreview = scale <= 0.50f,
                    onClockClick = onClick,
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ClockStyleId.COMPACT_FLIP_GLASS_CARD -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, PlusJakartaFontFamily)
                CompactFlipGlassClockWidget(
                    timeText = timeText,
                    weatherState = weatherState,
                    useFahrenheit = useFahrenheit,
                    glassOpacity = clockGlassOpacity,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = scale,
                    isPreview = scale <= 0.50f,
                    onClockClick = onClick,
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ClockStyleId.BOLD_NUMERIC_DAY -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, RubikFontFamily)
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Black,
                        fontSize = (28f * primaryScale).sp,
                        lineHeight = (30f * primaryScale).sp,
                        letterSpacing = (-0.5f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = (32f * primaryScale).sp,
                        lineHeight = (34f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(3.dp))
                ClockStatusRow(
                    timeText = null,
                    shortDateText = safeShortDate,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    fontFamily = secondaryFont,
                    textAlignment = clockTextAlignment,
                    textShadow = effectiveShadow,
                    uppercase = true,
                    foregroundColor = matchedOpenColor,
                )
            }

            ClockStyleId.CHRONO_MONO -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, JetBrainsMonoFontFamily)
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = (34f * primaryScale).sp,
                        lineHeight = (37f * primaryScale).sp,
                        letterSpacing = (1.2f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.32f)
                        .height(1.dp)
                        .background(matchedOpenColor.copy(alpha = 0.32f)),
                )
                Spacer(modifier = Modifier.height(5.dp))
                ClockStatusRow(
                    timeText = null,
                    shortDateText = dateText,
                    nextAlarmText = if (showAlarm) nextAlarmText else null,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = secondaryScale,
                    fontFamily = secondaryFont,
                    textAlignment = clockTextAlignment,
                    textShadow = effectiveShadow,
                    uppercase = true,
                    foregroundColor = matchedOpenColor,
                )
            }

            ClockStyleId.STACKED_THIN, ClockStyleId.STACKED_SOFT -> {
                val isSoft = clockStyleId == ClockStyleId.STACKED_SOFT
                val density = LocalDensity.current
                var statusBarHeightPx by remember { mutableFloatStateOf(0f) }
                val cutPaddingPx = with(density) { (2f * secondaryScale).dp.toPx() }
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, OutfitFontFamily)
                val stackedColor = if (isSoft && !clockDarkTranslucent) {
                    matchedOpenColor.copy(alpha = 0.80f)
                } else {
                    matchedOpenColor
                }

                Box(
                    contentAlignment = boxContentAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    // Offscreen layer so BlendMode.Clear punches a 100% transparent horizontal bar through the letters
                    Box(
                        contentAlignment = boxContentAlign,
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
                                fontFamily = primaryFont,
                                fontWeight = if (isSoft) FontWeight.Light else FontWeight.ExtraLight,
                                fontSize = (65f * primaryScale).sp,
                                lineHeight = (67f * primaryScale).sp,
                                letterSpacing = (10f * primaryScale).sp,
                                shadow = effectiveShadow,
                            ),
                            color = stackedColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.graphicsLayer { scaleY = 1.14f },
                        )
                    }

                    // Full-transparent status row aligned inside the cutout band
                    ClockStatusRow(
                        timeText = timeText,
                        shortDateText = safeShortDate.uppercase(),
                        nextAlarmText = if (showAlarm) nextAlarmText else null,
                        showBattery = showBattery,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        scale = secondaryScale,
                        fontFamily = secondaryFont,
                        textAlignment = clockTextAlignment,
                        textShadow = effectiveShadow,
                        uppercase = true,
                        hideDots = true,
                        itemSpacingDp = (13f * secondaryScale).coerceAtLeast(5f),
                        fontSizeScale = 0.80f,
                        foregroundColor = stackedColor,
                        modifier = Modifier
                            .onSizeChanged { statusBarHeightPx = it.height.toFloat() }
                            .padding(horizontal = (6f * secondaryScale).dp, vertical = (1f * secondaryScale).dp),
                    )
                }
            }

            ClockStyleId.CURSIVE -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, PacificoFontFamily)
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = (33.5f * primaryScale).sp,
                        lineHeight = (39f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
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
                    fontFamily = secondaryFont,
                    textAlignment = clockTextAlignment,
                    textShadow = effectiveShadow,
                    uppercase = false,
                    foregroundColor = matchedOpenColor,
                )
            }

            ClockStyleId.BOLD_BLOCK -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, RubikFontFamily)
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Black,
                        fontSize = (36f * primaryScale).sp,
                        lineHeight = (39f * primaryScale).sp,
                        letterSpacing = (-0.67f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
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
                    fontFamily = secondaryFont,
                    textAlignment = clockTextAlignment,
                    textShadow = effectiveShadow,
                    uppercase = false,
                    foregroundColor = matchedOpenColor,
                )
            }

            ClockStyleId.HANDWRITTEN -> {
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, CaveatFontFamily)
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = (38.5f * primaryScale).sp,
                        lineHeight = (41.5f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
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
                    fontFamily = secondaryFont,
                    textAlignment = clockTextAlignment,
                    textShadow = effectiveShadow,
                    uppercase = false,
                    foregroundColor = matchedOpenColor,
                )
            }

            else -> {
                // MINIMAL
                val primaryFont = resolveClockFontFamily(clockPrimaryFontFamily, OutfitFontFamily)
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = FontWeight.Light,
                        fontSize = (36f * primaryScale).sp,
                        lineHeight = (39f * primaryScale).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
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
                    fontFamily = secondaryFont,
                    textAlignment = clockTextAlignment,
                    textShadow = effectiveShadow,
                    uppercase = true,
                    foregroundColor = matchedOpenColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClockStatusRow(
    timeText: String?,
    shortDateText: String,
    nextAlarmText: String?,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    fontFamily: FontFamily = PlusJakartaFontFamily,
    textAlignment: String = ClockTextAlignment.LEFT,
    textShadow: Shadow?,
    uppercase: Boolean,
    hideDots: Boolean = false,
    itemSpacingDp: Float = 8f,
    fontSizeScale: Float = 1f,
    foregroundColor: Color = VeilSilver,
    modifier: Modifier = Modifier,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val resolvedForegroundColor by animateColorAsState(
        targetValue = resolveAdaptiveColor(
            baseColor = foregroundColor,
            backgroundLuminance = if (isLightWallpaper) 0.78f else 0.25f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = false,
        ),
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "clock_status_row_adaptive_color",
    )
    val effectiveScale = scale * fontSizeScale
    val smartShadow = if (textShadow != null) resolveSmartDesktopTextShadow(resolvedForegroundColor) else null
    val metaStyle = MaterialTheme.typography.labelMedium.copy(
        fontFamily = fontFamily,
        fontWeight = if (textShadow != null) {
            resolveSmartDesktopFontWeight(resolvedForegroundColor, FontWeight.Medium)
        } else {
            FontWeight.Medium
        },
        fontSize = (12.5f * effectiveScale).sp,
        lineHeight = (15.5f * effectiveScale).sp,
        letterSpacing = if (uppercase) (1.0f * effectiveScale).sp else 0.2.sp,
        shadow = smartShadow,
    )

    val rowAlignment = when (textAlignment) {
        ClockTextAlignment.CENTER -> Alignment.CenterHorizontally
        ClockTextAlignment.RIGHT -> Alignment.End
        else -> Alignment.Start
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(itemSpacingDp.dp, rowAlignment),
        verticalArrangement = Arrangement.Center,
        modifier = modifier,
    ) {
        if (!timeText.isNullOrBlank()) {
            Text(
                text = timeText,
                style = metaStyle,
                color = resolvedForegroundColor,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            if (!hideDots) {
                Text(
                    text = "·",
                    style = metaStyle,
                    color = resolvedForegroundColor.copy(alpha = (resolvedForegroundColor.alpha * 0.72f).coerceIn(0f, 1f)),
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }

        Text(
            text = shortDateText,
            style = metaStyle,
            color = resolvedForegroundColor,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .testTag("header_date_text"),
        )

        if (!nextAlarmText.isNullOrBlank()) {
            if (!hideDots) {
                Text(
                    text = "·",
                    style = metaStyle,
                    color = resolvedForegroundColor.copy(alpha = (resolvedForegroundColor.alpha * 0.72f).coerceIn(0f, 1f)),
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
                    tint = resolvedForegroundColor,
                    modifier = Modifier.size((13.5f * effectiveScale).dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = nextAlarmText,
                    style = metaStyle,
                    color = resolvedForegroundColor,
                )
            }
        }

        if (showBattery) {
            if (!hideDots) {
                Text(
                    text = "·",
                    style = metaStyle,
                    color = resolvedForegroundColor.copy(alpha = (resolvedForegroundColor.alpha * 0.72f).coerceIn(0f, 1f)),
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
                    tint = resolvedForegroundColor,
                    modifier = Modifier.size((13.5f * effectiveScale).dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "$batteryPercent%",
                    style = metaStyle,
                    color = resolvedForegroundColor,
                )
            }
        }
    }
}

@Composable
private fun ClockFontFamilyPickerRow(
    title: String,
    selectedFontId: String,
    accentColor: Color,
    tagPrefix: String,
    onSelect: (String) -> Unit,
) {
    val fontOptions = listOf(
        ClockFontFamilyId.PRESET to stringResource(R.string.clock_font_preset),
        ClockFontFamilyId.OUTFIT to stringResource(R.string.clock_font_outfit),
        ClockFontFamilyId.PLUS_JAKARTA to stringResource(R.string.clock_font_plus_jakarta),
        ClockFontFamilyId.JETBRAINS_MONO to stringResource(R.string.clock_font_jetbrains_mono),
        ClockFontFamilyId.RUBIK to stringResource(R.string.clock_font_rubik),
        ClockFontFamilyId.PACIFICO to stringResource(R.string.clock_font_pacifico),
        ClockFontFamilyId.CAVEAT to stringResource(R.string.clock_font_caveat),
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            fontOptions.forEach { (fontId, label) ->
                val selected = fontId == selectedFontId
                val previewFamily = resolveClockFontFamily(fontId, OutfitFontFamily)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else VeilCardGlass,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else VeilHairlineStrong,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(fontId) }
                        .testTag("${tagPrefix}_$fontId"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = if (fontId == ClockFontFamilyId.PRESET) PlusJakartaFontFamily else previewFamily,
                            ),
                            color = if (selected) accentColor else VeilSilver,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClockSettingsDialog(
    selectedStyleId: String,
    showAlarm: Boolean,
    showBattery: Boolean,
    showWeather: Boolean,
    darkTranslucent: Boolean,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    cardColorArgb: Long?,
    labelFontColorArgb: Long?,
    primaryFontFamily: String,
    secondaryFontFamily: String,
    textAlignment: String,
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    weekdayFullText: String = weekdayShortText,
    shortDateText: String,
    ordinalDateText: String = shortDateText,
    weatherState: WeatherState = WeatherState.Unavailable,
    useFahrenheit: Boolean = true,
    nextAlarmText: String?,
    batteryPercent: Int,
    isCharging: Boolean,
    onSelectStyle: (String) -> Unit,
    onSetShowAlarm: (Boolean) -> Unit,
    onSetShowBattery: (Boolean) -> Unit,
    onSetShowWeather: (Boolean) -> Unit,
    onSetDarkTranslucent: (Boolean) -> Unit,
    onSetWidgetAppearanceMode: (String) -> Unit = { mode ->
        onSetDarkTranslucent(mode == WidgetAppearanceMode.TRANSLUCENT_GLASS)
    },
    onSetGlassOpacity: (Float) -> Unit = {},
    onSetCardColorArgb: (Long?) -> Unit,
    onSetFontFamilies: (primaryFont: String, secondaryFont: String) -> Unit,
    onSetTextAlignment: (String) -> Unit,
    onSetUseFahrenheit: (Boolean) -> Unit = {},
    isPendingWidgetInsert: Boolean = false,
    onConfirmPendingInsert: () -> Unit = {},
    onCancelPendingInsert: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val context = LocalContext.current
    val styles = listOf(
        ClockStyleId.ANALOG_FORECAST_CARD to stringResource(R.string.clock_style_analog_forecast),
        ClockStyleId.DIGITAL_FORECAST_CARD to stringResource(R.string.clock_style_digital_forecast),
        ClockStyleId.FLIP_FORECAST_CARD to stringResource(R.string.clock_style_flip_forecast),
        ClockStyleId.COMPACT_FLIP_GLASS_CARD to stringResource(R.string.clock_style_compact_flip_glass),
        ClockStyleId.BOLD_NUMERIC_DAY to stringResource(R.string.clock_style_bold_numeric_day),
        ClockStyleId.CHRONO_MONO to stringResource(R.string.clock_style_chrono_mono),
        ClockStyleId.STACKED_THIN to stringResource(R.string.clock_style_stacked_thin),
        ClockStyleId.STACKED_SOFT to stringResource(R.string.clock_style_stacked_soft),
        ClockStyleId.CURSIVE to stringResource(R.string.clock_style_cursive),
        ClockStyleId.BOLD_BLOCK to stringResource(R.string.clock_style_bold_block),
        ClockStyleId.HANDWRITTEN to stringResource(R.string.clock_style_handwritten),
        ClockStyleId.MINIMAL to stringResource(R.string.clock_style_minimal),
    )

    Dialog(
        onDismissRequest = {
            if (isPendingWidgetInsert) onCancelPendingInsert() else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 780.dp)
                .testTag("clock_settings_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VeilDarkGlassDeep,
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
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
                                .height(104.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(tileBrush)
                                .clickable { onSelectStyle(styleId) }
                                .testTag("clock_style_option_$styleId"),
                        ) {
                            val isStackedPreview = styleId == ClockStyleId.STACKED_THIN ||
                                styleId == ClockStyleId.STACKED_SOFT
                            val isCardPreview = styleId == ClockStyleId.ANALOG_FORECAST_CARD ||
                                styleId == ClockStyleId.DIGITAL_FORECAST_CARD ||
                                styleId == ClockStyleId.FLIP_FORECAST_CARD ||
                                styleId == ClockStyleId.COMPACT_FLIP_GLASS_CARD
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(
                                            when {
                                                isCardPreview -> Alignment.BottomCenter
                                                isStackedPreview -> Alignment.Center
                                                else -> Alignment.CenterStart
                                            },
                                        )
                                        .padding(top = if (isCardPreview) 16.dp else 0.dp),
                                ) {
                                    StyledClockContent(
                                        clockStyleId = styleId,
                                        timeText = timeText,
                                        dateText = dateText,
                                        weekdayShortText = weekdayShortText,
                                        weekdayFullText = weekdayFullText,
                                        shortDateText = shortDateText,
                                        ordinalDateText = ordinalDateText,
                                        nextAlarmText = if (showAlarm) nextAlarmText else null,
                                        showAlarm = showAlarm,
                                        showBattery = showBattery,
                                        batteryPercent = batteryPercent,
                                        isCharging = isCharging,
                                        scale = when {
                                            isCardPreview -> 0.44f
                                            isStackedPreview -> 0.48f
                                            else -> 0.54f
                                        },
                                        clockPrimaryFontFamily = ClockFontFamilyId.PRESET,
                                        clockSecondaryFontFamily = ClockFontFamilyId.PRESET,
                                        clockTextAlignment = if (isStackedPreview) ClockTextAlignment.CENTER else ClockTextAlignment.LEFT,
                                        clockDarkTranslucent = darkTranslucent,
                                        widgetAppearanceMode = widgetAppearanceMode,
                                        clockGlassOpacity = glassOpacity,
                                        clockWidgetColorArgb = cardColorArgb,
                                        labelFontColorArgb = labelFontColorArgb,
                                        weatherState = weatherState,
                                        useFahrenheit = useFahrenheit,
                                        showWeather = showWeather,
                                        animateSeconds = false,
                                        textShadow = null,
                                        isOverWallpaper = false,
                                        onClick = { onSelectStyle(styleId) },
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.align(Alignment.TopEnd),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

                // Unified Left / Center / Right alignment for primary, secondary, and weather text
                Text(
                    text = stringResource(R.string.clock_alignment_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val alignments = listOf(
                        Triple(ClockTextAlignment.LEFT, stringResource(R.string.clock_alignment_left), Icons.Outlined.FormatAlignLeft),
                        Triple(ClockTextAlignment.CENTER, stringResource(R.string.clock_alignment_center), Icons.Outlined.FormatAlignCenter),
                        Triple(ClockTextAlignment.RIGHT, stringResource(R.string.clock_alignment_right), Icons.Outlined.FormatAlignRight),
                    )
                    alignments.forEach { (mode, label, icon) ->
                        val selected = textAlignment == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accentColor.copy(alpha = 0.20f) else VeilCardGlass,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accentColor else VeilHairlineStrong,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetTextAlignment(mode) }
                                .testTag("clock_alignment_$mode"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) accentColor else VeilMutedSilver,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) accentColor else VeilSilver,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

                // Primary and secondary font family pickers
                ClockFontFamilyPickerRow(
                    title = stringResource(R.string.clock_font_primary_family_label),
                    selectedFontId = primaryFontFamily,
                    accentColor = accentColor,
                    tagPrefix = "clock_primary_font_family",
                    onSelect = { nextFont -> onSetFontFamilies(nextFont, secondaryFontFamily) },
                )
                Spacer(modifier = Modifier.height(10.dp))
                ClockFontFamilyPickerRow(
                    title = stringResource(R.string.clock_font_secondary_family_label),
                    selectedFontId = secondaryFontFamily,
                    accentColor = accentColor,
                    tagPrefix = "clock_secondary_font_family",
                    onSelect = { nextFont -> onSetFontFamilies(primaryFontFamily, nextFont) },
                )

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

                // Glass Opacity slider (0%..100%, step 5%, default 45%) for Flip Forecast & Compact Flip Glass
                val clampedGlassOpacity = glassOpacity.coerceIn(
                    ClockWidgetDefaults.MIN_GLASS_OPACITY,
                    ClockWidgetDefaults.MAX_GLASS_OPACITY,
                )
                val opacityPercent = (clampedGlassOpacity * 100f).roundToInt()
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.clock_setting_glass_opacity),
                                style = MaterialTheme.typography.bodyLarge,
                                color = VeilSilver,
                            )
                            Text(
                                text = stringResource(R.string.clock_setting_glass_opacity_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeilMutedSilver,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "$opacityPercent%",
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            modifier = Modifier.testTag("clock_setting_glass_opacity_value"),
                        )
                    }
                    Slider(
                        value = clampedGlassOpacity,
                        onValueChange = { raw ->
                            val snapped = ((raw.coerceIn(0f, 1f) * 20f).roundToInt() / 20f).coerceIn(0f, 1f)
                            onSetGlassOpacity(snapped)
                        },
                        valueRange = ClockWidgetDefaults.MIN_GLASS_OPACITY..ClockWidgetDefaults.MAX_GLASS_OPACITY,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = VeilHairlineStrong,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clock_setting_glass_opacity_slider"),
                    )
                }

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))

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
                        .heightIn(min = 48.dp)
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

                // Weather toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetShowWeather(!showWeather) }
                        .padding(vertical = 6.dp)
                        .testTag("clock_setting_weather_toggle"),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_setting_show_weather),
                            style = MaterialTheme.typography.bodyLarge,
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.clock_setting_show_weather_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = showWeather,
                        onCheckedChange = onSetShowWeather,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF06131A),
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = VeilMutedSilver,
                            uncheckedTrackColor = VeilCardGlass,
                            uncheckedBorderColor = VeilHairlineStrong,
                        ),
                    )
                }

                // Temperature unit selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_temp_unit),
                            style = MaterialTheme.typography.bodyLarge,
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.settings_temp_unit_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = useFahrenheit,
                            onClick = { onSetUseFahrenheit(true) },
                            label = { Text(stringResource(R.string.settings_unit_f)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = VeilMutedSilver,
                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                selectedLabelColor = accentColor,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clock_setting_use_fahrenheit"),
                        )
                        FilterChip(
                            selected = !useFahrenheit,
                            onClick = { onSetUseFahrenheit(false) },
                            label = { Text(stringResource(R.string.settings_unit_c)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = VeilMutedSilver,
                                selectedContainerColor = accentColor.copy(alpha = 0.20f),
                                selectedLabelColor = accentColor,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clock_setting_use_celsius"),
                        )
                    }
                }
                }

                HorizontalDivider(color = VeilHairline)

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    if (isPendingWidgetInsert) {
                        OutlinedButton(
                            onClick = onCancelPendingInsert,
                            border = BorderStroke(1.dp, VeilHairlineStrong),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clock_settings_cancel_btn"),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_cancel),
                                color = VeilSilver,
                            )
                        }
                        Button(
                            onClick = onConfirmPendingInsert,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF06131A),
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clock_settings_apply_btn"),
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    } else {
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
                            modifier = Modifier.heightIn(min = 48.dp),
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
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clock_settings_done_btn"),
                        ) {
                            Text(stringResource(R.string.picker_done))
                        }
                    }
                }
            }
        }
    }
}
