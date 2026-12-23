package com.example.ui.components

import android.content.Intent
import android.provider.AlarmClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.LauncherWidgetHost
import com.example.model.BuiltInWidgetId
import com.example.model.ClockFontFamilyId
import com.example.model.ClockOverlapLayout
import com.example.model.ClockStyleId
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.model.ClockWidgetDefaults
import com.example.model.StackedWidgetPage
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetAppearanceMode
import com.example.model.WidgetSettingsTarget
import com.example.model.WidgetSlotConfig
import com.example.ui.theme.GoogleSansFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.WallpaperTextShadow
import com.example.ui.theme.resolveGlobalFontWeight
import com.example.ui.theme.resolveMenuAdaptiveTint
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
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
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val accentColor = LocalVeilAccent.current
    val menuShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
    val menuVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val resolvedAccentTint = remember(accentColor, menuVisuals, adaptiveContrast) {
        resolveMenuAdaptiveTint(
            baseColor = accentColor,
            visuals = menuVisuals,
            adaptive = adaptiveContrast,
        )
    }
    val resolvedDestructiveTint = remember(menuVisuals, adaptiveContrast) {
        resolveMenuAdaptiveTint(
            baseColor = VeilErrorSoft,
            visuals = menuVisuals,
            adaptive = adaptiveContrast,
        )
    }
    val density = LocalDensity.current
    val topSafeInsetPx = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .getTop(density)
        .coerceAtLeast(0)
    val bottomSafeInsetPx = WindowInsets.navigationBars
        .getBottom(density)
        .coerceAtLeast(0)
    val leftSafeInsetPx = WindowInsets.displayCutout
        .getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr)
        .coerceAtLeast(0)
    val rightSafeInsetPx = WindowInsets.displayCutout
        .getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr)
        .coerceAtLeast(0)
    val edgePadPx = with(density) { 12.dp.roundToPx() }.coerceAtLeast(0)
    val positionProvider = remember(
        alignment,
        offset,
        topSafeInsetPx,
        bottomSafeInsetPx,
        leftSafeInsetPx,
        rightSafeInsetPx,
        edgePadPx,
    ) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): IntOffset {
                val aligned = alignment.align(
                    size = popupContentSize,
                    space = anchorBounds.size,
                    layoutDirection = layoutDirection,
                )
                val screenWidth = windowSize.width.coerceAtLeast(1)
                val screenHeight = windowSize.height.coerceAtLeast(1)
                val menuWidth = popupContentSize.width.coerceAtLeast(1)
                val menuHeight = popupContentSize.height.coerceAtLeast(1)
                val screenMaxX = (screenWidth - menuWidth).coerceAtLeast(0)
                val screenMaxY = (screenHeight - menuHeight).coerceAtLeast(0)
                val rawX = anchorBounds.left + aligned.x + offset.x
                val rawY = anchorBounds.top + aligned.y + offset.y
                val minX = (leftSafeInsetPx + edgePadPx).safeCoerceIn(0, screenMaxX)
                val maxX = (screenWidth - rightSafeInsetPx - edgePadPx - menuWidth)
                    .safeCoerceIn(minX, screenMaxX)
                val minY = (topSafeInsetPx + edgePadPx).safeCoerceIn(0, screenMaxY)
                val maxY = (screenHeight - bottomSafeInsetPx - edgePadPx - menuHeight)
                    .safeCoerceIn(minY, screenMaxY)
                return IntOffset(
                    x = rawX.safeCoerceIn(minX, maxX).safeCoerceIn(0, screenMaxX),
                    y = rawY.safeCoerceIn(minY, maxY).safeCoerceIn(0, screenMaxY),
                )
            }
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = focusable,
            dismissOnBackPress = focusable,
            dismissOnClickOutside = focusable,
        ),
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 250.dp, max = 310.dp)
                .veilSurface(
                    tier = VeilSurfaceTier.OVERLAY,
                    shape = menuShape,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                )
                .testTag(menuTestTag),
        ) {
            CompositionLocalProvider(LocalContentColor provides menuVisuals.effectiveContentColor) {
                val contentColor = LocalContentColor.current
                val dividerColor = contentColor.copy(alpha = 0.14f)
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                ) {
                    actions.forEachIndexed { index, action ->
                        val labelColor = if (action.isDestructive) resolvedDestructiveTint else contentColor
                        val iconTint = if (action.isDestructive) resolvedDestructiveTint else resolvedAccentTint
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
                                tint = iconTint,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            val menuTextShadow = if (
                                menuVisuals.baseColor.alpha < 0.55f &&
                                menuVisuals.scrimColor.alpha < 0.25f &&
                                labelColor.luminance() > 0.45f
                            ) {
                                WallpaperTextShadow
                            } else {
                                null
                            }
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    shadow = menuTextShadow,
                                ),
                                color = labelColor,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (index < actions.lastIndex) {
                            HorizontalDivider(
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun resolveClockFontFamily(fontFamilyId: String, presetFallback: FontFamily = GoogleSansFontFamily): FontFamily =
    LocalGlobalFontFamily.current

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
    clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    clockPrimaryFontFamily: String,
    clockSecondaryFontFamily: String,
    clockTextAlignment: String,
    clockDarkTranslucent: Boolean = false,
    widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    builtInHeaderBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    weatherFourDayBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    showClockAlarm: Boolean,
    showClockBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    showWeatherCityName: Boolean = false,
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
    onWidgetDragStart: (String) -> Unit = {},
    onWidgetDragEnd: (String) -> Unit = {},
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
    onOpenWidgetSettings: (WidgetSettingsTarget) -> Unit = { onOpenClockSettings() },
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
    val textShadow = WallpaperTextShadow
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

    val safeCanvasMaxWidthDp = canvasMaxWidthDp.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 240f
    val safeCanvasMaxHeightDp = canvasMaxHeightDp.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 240f
    val safeCanvasMinYDp = canvasMinYDp.takeIf { it.isFinite() } ?: 0f

    val isStackedOverlapHeader = showBuiltInClock &&
        ClockStyleId.resolveActiveStyleId(clockStyleId) == ClockStyleId.STACKED_OVERLAP
    val isVerticalStackedOverlapHeader = isStackedOverlapHeader &&
        ClockOverlapLayout.normalize(clockOverlapLayout) == ClockOverlapLayout.VERTICAL
    val headerMinWidthFraction = (if (isVerticalStackedOverlapHeader) {
        WidgetSlotConfig.STACKED_OVERLAP_VERTICAL_MIN_WIDTH_FRACTION
    } else {
        WidgetSlotConfig.DEFAULT_MIN_WIDTH_FRACTION
    }).safeCoerceIn(0.1f, 1.0f)

    val initialMaxTopDp = (safeCanvasMaxHeightDp - 48f).coerceAtLeast(safeCanvasMinYDp)
    val initialMaxXDp = (safeCanvasMaxWidthDp - 80f).coerceAtLeast(0f)

    var liveTopOffsetDp by remember {
        mutableFloatStateOf(topOffsetDp.safeCoerceIn(safeCanvasMinYDp, initialMaxTopDp))
    }
    var liveOffsetXDp by remember { mutableFloatStateOf(builtInOffsetXDp.safeCoerceIn(0f, initialMaxXDp)) }
    var liveFontScale by remember {
        mutableFloatStateOf(
            fontScale.safeCoerceIn(
                ClockWidgetDefaults.MIN_FONT_SCALE,
                ClockWidgetDefaults.MAX_FONT_SCALE,
            ),
        )
    }
    var liveWidthFraction by remember {
        mutableFloatStateOf(builtInWidthFraction.safeCoerceIn(headerMinWidthFraction, 1.0f))
    }
    var isBuiltInDragging by remember { mutableStateOf(false) }
    var measuredWidthDp by remember { mutableFloatStateOf(safeCanvasMaxWidthDp.coerceAtLeast(1f)) }
    var measuredHeightDp by remember { mutableFloatStateOf(140f) }

    var showHoldMenu by remember { mutableStateOf(false) }
    var holdMenuFocusable by remember { mutableStateOf(false) }
    var suppressChildClicks by remember { mutableStateOf(false) }

    LaunchedEffect(
        topOffsetDp,
        builtInOffsetXDp,
        fontScale,
        builtInWidthFraction,
        isBuiltInDragging,
        safeCanvasMinYDp,
        safeCanvasMaxWidthDp,
        safeCanvasMaxHeightDp,
        headerMinWidthFraction,
    ) {
        if (!isBuiltInDragging) {
            liveTopOffsetDp = topOffsetDp.safeCoerceIn(safeCanvasMinYDp, (safeCanvasMaxHeightDp - 48f).coerceAtLeast(safeCanvasMinYDp))
            liveOffsetXDp = builtInOffsetXDp.safeCoerceIn(0f, (safeCanvasMaxWidthDp - 80f).coerceAtLeast(0f))
            liveFontScale = fontScale.safeCoerceIn(
                ClockWidgetDefaults.MIN_FONT_SCALE,
                ClockWidgetDefaults.MAX_FONT_SCALE,
            )
            liveWidthFraction = builtInWidthFraction.safeCoerceIn(headerMinWidthFraction, 1.0f)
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
    val latestOnWidgetDragStart by rememberUpdatedState(onWidgetDragStart)
    val latestOnWidgetDragEnd by rememberUpdatedState(onWidgetDragEnd)
    val latestSafeCanvasMaxWidthDp by rememberUpdatedState(safeCanvasMaxWidthDp)
    val latestSafeCanvasMaxHeightDp by rememberUpdatedState(safeCanvasMaxHeightDp)
    val latestSafeCanvasMinYDp by rememberUpdatedState(safeCanvasMinYDp)
    val latestHeaderMinWidthFraction by rememberUpdatedState(headerMinWidthFraction)

    DisposableEffect(BUILTIN_HEADER_WIDGET_KEY) {
        onDispose {
            latestOnWidgetDragEnd(BUILTIN_HEADER_WIDGET_KEY)
        }
    }
    val builtInScaleAnim by animateFloatAsState(
        targetValue = if (isBuiltInEditing || isBuiltInDragging) 1.015f else 1f,
        animationSpec = spring(),
        label = "builtin_header_edit_scale",
    )

    val clampedScale = liveFontScale.safeCoerceIn(
        ClockWidgetDefaults.MIN_FONT_SCALE,
        ClockWidgetDefaults.MAX_FONT_SCALE,
    )
    val totalBuiltInPages = 1 + builtInStackedPages.size
    val showAsStack = builtInStackable || builtInStackedPages.isNotEmpty()
    val latestHasMultiPageStack by rememberUpdatedState(showAsStack && builtInStackedPages.isNotEmpty())
    val pagerState = rememberPagerState(pageCount = { totalBuiltInPages })
    val currentPageIndex = pagerState.currentPage.safeCoerceIn(0, (totalBuiltInPages - 1).coerceAtLeast(0))
    val currentExtraPage = if (currentPageIndex > 0) {
        builtInStackedPages.getOrNull(currentPageIndex - 1)
    } else {
        null
    }
    val hasCustomBuiltInLayout = topOffsetDp > 1f || abs(builtInOffsetXDp) > 1f ||
        builtInWidthFraction < 0.99f || abs(fontScale - 1.0f) > 0.02f

    val minTargetWidthDp = minOf(88f, safeCanvasMaxWidthDp).coerceAtLeast(1f)
    val maxTargetWidthDp = safeCanvasMaxWidthDp.coerceAtLeast(minTargetWidthDp)
    val targetWidth = (safeCanvasMaxWidthDp * liveWidthFraction.safeCoerceIn(headerMinWidthFraction, 1.0f))
        .safeCoerceIn(minTargetWidthDp, maxTargetWidthDp)
        .coerceAtLeast(1f)
        .dp
    val maxCanvasX = (safeCanvasMaxWidthDp - measuredWidthDp.coerceAtLeast(1f)).coerceAtLeast(0f)
    val maxCanvasY = (safeCanvasMaxHeightDp - measuredHeightDp.coerceAtLeast(1f)).coerceAtLeast(safeCanvasMinYDp)

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = with(density) { liveOffsetXDp.safeCoerceIn(0f, maxCanvasX).dp.roundToPx() },
                    y = with(density) { liveTopOffsetDp.safeCoerceIn(safeCanvasMinYDp, maxCanvasY).dp.roundToPx() },
                )
            }
            .width(targetWidth)
            .zIndex(if (isBuiltInEditing || isBuiltInDragging || showHoldMenu) 25f else 1f)
            .graphicsLayer {
                scaleX = builtInScaleAnim
                scaleY = builtInScaleAnim
            }
            .onSizeChanged { size ->
                val safeDensity = density.density.coerceAtLeast(0.5f)
                measuredWidthDp = (size.width / safeDensity).coerceAtLeast(1f)
                measuredHeightDp = (size.height / safeDensity).coerceAtLeast(1f)
            }
            .onGloballyPositioned { coords ->
                itemCoords = coords
                headerBoundsInRoot = coords.boundsInRoot()
            }
            .pointerInput(BUILTIN_HEADER_WIDGET_KEY) {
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

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    event.changes.forEach { it.consume() }
                                    if (hasStartedDrag) {
                                        hasStartedDrag = false
                                        isBuiltInDragging = false
                                        latestDragFinished()
                                        latestOnWidgetDragEnd(BUILTIN_HEADER_WIDGET_KEY)
                                    }
                                    break
                                }
                                event.changes.forEach { it.consume() }
                                if (!change.pressed) {
                                    if (hasStartedDrag) {
                                        hasStartedDrag = false
                                        isBuiltInDragging = false
                                        latestDragFinished()
                                        latestOnWidgetDragEnd(BUILTIN_HEADER_WIDGET_KEY)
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
                                        latestOnWidgetDragStart(BUILTIN_HEADER_WIDGET_KEY)
                                    }
                                }
                                if (hasStartedDrag) {
                                    val safeDensity = density.density.coerceAtLeast(0.5f)
                                    val curWidthDp = measuredWidthDp.coerceAtLeast(1f)
                                    val curHeightDp = measuredHeightDp.coerceAtLeast(1f)
                                    val maxCanvasW = latestSafeCanvasMaxWidthDp
                                    val maxCanvasH = latestSafeCanvasMaxHeightDp
                                    val minCanvasY = latestSafeCanvasMinYDp
                                    val maxX = (maxCanvasW - curWidthDp).coerceAtLeast(0f)
                                    val maxY = (maxCanvasH - curHeightDp).coerceAtLeast(minCanvasY)
                                    val rawXdp = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / safeDensity)
                                        .safeCoerceIn(0f, maxX)
                                    val rawYdp = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / safeDensity)
                                        .safeCoerceIn(minCanvasY, maxY)
                                    val snapped = latestSnapDrag(
                                        BUILTIN_HEADER_WIDGET_KEY,
                                        rawXdp,
                                        rawYdp,
                                        curWidthDp,
                                        curHeightDp,
                                    )
                                    liveOffsetXDp = snapped.x.safeCoerceIn(0f, maxX)
                                    liveTopOffsetDp = snapped.y.safeCoerceIn(minCanvasY, maxY)
                                }
                            }
                        } finally {
                            if (hasStartedDrag) {
                                isBuiltInDragging = false
                                latestDragFinished()
                                latestOnWidgetDragEnd(BUILTIN_HEADER_WIDGET_KEY)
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
                        clockStyleId == ClockStyleId.FLIP_FORECAST_CARD ||
                        clockStyleId == ClockStyleId.CONVEX_FLIP_GLASS_CARD
                    )
                val isSelfContainedClockStyle = isForecastCardStyle || (
                    showBuiltInClock && clockStyleId == ClockStyleId.STACKED_OVERLAP
                    )
                val headerScrimColor = Color.Transparent
                Column(
                    horizontalAlignment = if (isVerticalStackedOverlapHeader) Alignment.Start else alignedHorizontal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!isSelfContainedClockStyle) {
                                Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(headerScrimColor)
                                    .padding(vertical = 2.dp)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (showBuiltInClock) {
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
                            scale = clampedScale,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            clockPrimaryFontFamily = clockPrimaryFontFamily,
                            clockSecondaryFontFamily = clockSecondaryFontFamily,
                            clockTextAlignment = clockTextAlignment,
                            clockDarkTranslucent = clockDarkTranslucent,
                            widgetAppearanceMode = widgetAppearanceMode,
                            clockGlassOpacity = clockGlassOpacity,
                            backgroundMode = builtInHeaderBackgroundMode,
                            clockWidgetColorArgb = clockWidgetColorArgb,
                            labelFontColorArgb = labelFontColorArgb,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            showWeather = showBuiltInWeather,
                            animateSeconds = true,
                            textShadow = effectiveTextShadow,
                            onClick = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) {
                                    onOpenWidgetSettings(WidgetSettingsTarget.BuiltInHeader)
                                }
                            },
                            onRequestWeatherPermission = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onRequestWeatherPermission()
                            },
                            onOpenWeatherApp = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) onOpenWeatherApp()
                            },
                            modifier = if (isStackedOverlapHeader) Modifier.wrapContentWidth() else Modifier.fillMaxWidth(),
                        )
                    }

                    if (showBuiltInWeather && !isSelfContainedClockStyle) {
                        if (showBuiltInClock) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        val secondaryFont = LocalGlobalFontFamily.current
                        val weatherScale = (clampedScale * LocalGlobalFontScale.current.safeWidgetScale(default = 1f))
                            .safeWidgetScale(default = 1f)
                        var weatherBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
                        val weatherTokens = rememberVeilWidgetAdaptiveTokens(
                            boundsInScreen = if (weatherBoundsInRoot != Rect.Zero) weatherBoundsInRoot else headerBoundsInRoot,
                            isTransparent = true,
                        )
                        val matchedWeatherColor = weatherTokens.primaryColor
                        val weatherSecondaryColor = weatherTokens.secondaryColor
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
                                fontWeight = resolveSmartDesktopFontWeight(matchedWeatherColor, FontWeight.Medium, LocalGlobalFontWeight.current),
                                fontSize = (12f * weatherScale).safePositiveSp(12f),
                                lineHeight = (16f * weatherScale).safePositiveSp(16f),
                                letterSpacing = 0.2.sp,
                                shadow = weatherTokens.primaryTextShadow,
                            )
                            val secondaryMetaStyle = metaStyle.copy(
                                shadow = weatherTokens.secondaryTextShadow,
                            )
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
                                        tint = matchedWeatherColor,
                                        iconSize = (15f * clampedScale).safePositiveDp(15f, min = 6f),
                                        dropShadowEnabled = weatherTokens.isTransparentBacked,
                                        shadowColor = weatherTokens.iconDropShadowColor,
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
                                        style = secondaryMetaStyle,
                                        color = weatherSecondaryColor,
                                    )
                                }
                                WeatherState.NeedsPermission -> {
                                    VeilAdaptiveIcon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = stringResource(R.string.cd_weather_icon),
                                        tint = matchedWeatherColor,
                                        iconSize = (14f * clampedScale).safePositiveDp(14f, min = 6f),
                                        dropShadowEnabled = weatherTokens.isTransparentBacked,
                                        shadowColor = weatherTokens.iconDropShadowColor,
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
                                        style = secondaryMetaStyle,
                                        color = weatherSecondaryColor,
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
                            clockTimeColorMode = clockTimeColorMode,
                            clockOverlapLayout = clockOverlapLayout,
                            clockPrimaryFontFamily = clockPrimaryFontFamily,
                            clockSecondaryFontFamily = clockSecondaryFontFamily,
                            clockTextAlignment = clockTextAlignment,
                            clockDarkTranslucent = clockDarkTranslucent,
                            widgetAppearanceMode = widgetAppearanceMode,
                            clockGlassOpacity = clockGlassOpacity,
                            weatherFourDayBackgroundMode = weatherFourDayBackgroundMode,
                            clockWidgetColorArgb = clockWidgetColorArgb,
                            labelFontColorArgb = labelFontColorArgb,
                            showClockAlarm = showClockAlarm,
                            showClockBattery = showClockBattery,
                            batteryPercent = batteryPercent,
                            isCharging = isCharging,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            showWeatherCityName = showWeatherCityName,
                            fontScale = clampedScale,
                            clockPrimaryFontScale = clockPrimaryFontScale,
                            clockSecondaryFontScale = clockSecondaryFontScale,
                            compact = false,
                            suppressChildTouches = isBuiltInEditing || isBuiltInDragging || showHoldMenu || suppressChildClicks,
                            onOpenClockSettings = {
                                if (!isBuiltInEditing && !suppressChildClicks && !showHoldMenu) {
                                    onOpenWidgetSettings(WidgetSettingsTarget.BuiltInHeaderStackPage(extraPage.id))
                                }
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
                VeilAdaptivePageIndicatorRow(
                    pageCount = totalBuiltInPages,
                    currentPageIndex = currentPageIndex,
                    onSelectPage = { idx ->
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(idx)
                        }
                    },
                    boundsInScreen = headerBoundsInRoot,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                )
            }
        }

        // Long-press action menu (disappears automatically if drag starts)
        val canCustomizeCurrentPage = currentExtraPage == null ||
            currentExtraPage.type == WidgetSlotConfig.TYPE_BUILTIN
        val menuActions = buildList {
            if (canCustomizeCurrentPage) {
                add(
                    FloatingMenuAction(
                        id = "customize",
                        label = stringResource(R.string.widget_action_customize),
                        icon = Icons.Outlined.Tune,
                        testTag = "builtin_header_menu_customize",
                        onClick = {
                            val target = if (currentExtraPage != null) {
                                WidgetSettingsTarget.BuiltInHeaderStackPage(currentExtraPage.id)
                            } else {
                                WidgetSettingsTarget.BuiltInHeader
                            }
                            onOpenWidgetSettings(target)
                        },
                    ),
                )
            }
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
            Box(
                modifier = Modifier.matchParentSize(),
            ) {
                // Body drag overlay in edit mode
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(BUILTIN_HEADER_WIDGET_KEY) {
                            var dragStartX = liveOffsetXDp
                            var dragStartY = liveTopOffsetDp
                            var dragStartRootPos = Offset.Zero
                            fun toRoot(localPos: Offset): Offset =
                                latestCoords?.takeIf { it.isAttached }?.localToRoot(localPos) ?: localPos

                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    isBuiltInDragging = true
                                    latestOnWidgetDragStart(BUILTIN_HEADER_WIDGET_KEY)
                                    dragStartX = liveOffsetXDp
                                    dragStartY = liveTopOffsetDp
                                    dragStartRootPos = toRoot(startOffset)
                                },
                                onDragCancel = {
                                    isBuiltInDragging = false
                                    latestDragFinished()
                                    latestOnWidgetDragEnd(BUILTIN_HEADER_WIDGET_KEY)
                                },
                                onDragEnd = {
                                    isBuiltInDragging = false
                                    latestDragFinished()
                                    latestOnWidgetDragEnd(BUILTIN_HEADER_WIDGET_KEY)
                                    latestCommitBuiltIn(
                                        liveTopOffsetDp,
                                        liveOffsetXDp,
                                        liveFontScale,
                                        liveWidthFraction,
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val safeDensity = density.density.coerceAtLeast(0.5f)
                                    val curWidthDp = measuredWidthDp.coerceAtLeast(1f)
                                    val curHeightDp = measuredHeightDp.coerceAtLeast(1f)
                                    val currentRootPos = toRoot(change.position)
                                    val maxCanvasW = latestSafeCanvasMaxWidthDp
                                    val maxCanvasH = latestSafeCanvasMaxHeightDp
                                    val minCanvasY = latestSafeCanvasMinYDp
                                    val maxX = (maxCanvasW - curWidthDp).coerceAtLeast(0f)
                                    val maxY = (maxCanvasH - curHeightDp).coerceAtLeast(minCanvasY)
                                    val rawXdp = (dragStartX + (currentRootPos.x - dragStartRootPos.x) / safeDensity)
                                        .safeCoerceIn(0f, maxX)
                                    val rawYdp = (dragStartY + (currentRootPos.y - dragStartRootPos.y) / safeDensity)
                                        .safeCoerceIn(minCanvasY, maxY)
                                    val snapped = latestSnapDrag(
                                        BUILTIN_HEADER_WIDGET_KEY,
                                        rawXdp,
                                        rawYdp,
                                        curWidthDp,
                                        curHeightDp,
                                    )
                                    liveOffsetXDp = snapped.x.safeCoerceIn(0f, maxX)
                                    liveTopOffsetDp = snapped.y.safeCoerceIn(minCanvasY, maxY)
                                },
                            )
                        },
                )

                ResizeHandleEdge(
                    gestureKey = "$BUILTIN_HEADER_WIDGET_KEY:top",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset {
                            val offPx = with(density) {
                                minOf(24f, measuredHeightDp.coerceAtLeast(1f) * 0.5f)
                                    .coerceAtLeast(1f)
                                    .dp
                                    .roundToPx()
                            }
                            IntOffset(0, -offPx)
                        },
                    onDragDelta = { delta ->
                        if (!delta.x.isFinite() || !delta.y.isFinite()) return@ResizeHandleEdge
                        val safeDensity = density.density.coerceAtLeast(0.5f)
                        val deltaDp = delta.y / safeDensity
                        val minCanvasY = latestSafeCanvasMinYDp
                        val maxY = (latestSafeCanvasMaxHeightDp - measuredHeightDp.coerceAtLeast(1f)).coerceAtLeast(minCanvasY)
                        liveTopOffsetDp = (liveTopOffsetDp + deltaDp).safeCoerceIn(minCanvasY, maxY)
                    },
                    onDragFinished = {
                        latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                    },
                )

                ResizeHandleEdge(
                    gestureKey = "$BUILTIN_HEADER_WIDGET_KEY:bottom",
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset {
                            val offPx = with(density) {
                                minOf(24f, measuredHeightDp.coerceAtLeast(1f) * 0.5f)
                                    .coerceAtLeast(1f)
                                    .dp
                                    .roundToPx()
                            }
                            IntOffset(0, offPx)
                        },
                    onDragDelta = { delta ->
                        if (!delta.x.isFinite() || !delta.y.isFinite()) return@ResizeHandleEdge
                        val safeDensity = density.density.coerceAtLeast(0.5f)
                        val deltaDp = delta.y / safeDensity
                        liveFontScale = (liveFontScale + deltaDp / 140f).safeCoerceIn(
                            ClockWidgetDefaults.MIN_FONT_SCALE,
                            ClockWidgetDefaults.MAX_FONT_SCALE,
                        )
                    },
                    onDragFinished = {
                        latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                    },
                )

                ResizeHandleEdge(
                    gestureKey = "$BUILTIN_HEADER_WIDGET_KEY:end",
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset {
                            val offPx = with(density) {
                                minOf(24f, measuredWidthDp.coerceAtLeast(1f) * 0.5f)
                                    .coerceAtLeast(1f)
                                    .dp
                                    .roundToPx()
                            }
                            IntOffset(offPx, 0)
                        },
                    onDragDelta = { delta ->
                        if (!delta.x.isFinite() || !delta.y.isFinite()) return@ResizeHandleEdge
                        val safeDensity = density.density.coerceAtLeast(0.5f)
                        val deltaDp = delta.x / safeDensity
                        val maxWidthDp = latestSafeCanvasMaxWidthDp.coerceAtLeast(1f)
                        val minFrac = latestHeaderMinWidthFraction.safeCoerceIn(0.15f, 1.0f)
                        val nextFraction = (liveWidthFraction + deltaDp / maxWidthDp)
                            .safeCoerceIn(minFrac, 1.0f)
                        liveWidthFraction = nextFraction
                        val nextWidthDp = (maxWidthDp * nextFraction).coerceAtLeast(1f)
                        val nextMaxX = (maxWidthDp - nextWidthDp).coerceAtLeast(0f)
                        liveOffsetXDp = liveOffsetXDp.safeCoerceIn(0f, nextMaxX)
                    },
                    onDragFinished = {
                        latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                    },
                )

                ResizeHandleEdge(
                    gestureKey = "$BUILTIN_HEADER_WIDGET_KEY:start",
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset {
                            val offPx = with(density) {
                                minOf(24f, measuredWidthDp.coerceAtLeast(1f) * 0.5f)
                                    .coerceAtLeast(1f)
                                    .dp
                                    .roundToPx()
                            }
                            IntOffset(-offPx, 0)
                        },
                    onDragDelta = { delta ->
                        if (!delta.x.isFinite() || !delta.y.isFinite()) return@ResizeHandleEdge
                        val safeDensity = density.density.coerceAtLeast(0.5f)
                        val deltaDp = delta.x / safeDensity
                        val maxWidthDp = latestSafeCanvasMaxWidthDp.coerceAtLeast(1f)
                        val minFrac = latestHeaderMinWidthFraction.safeCoerceIn(0.15f, 1.0f)
                        val oldFraction = liveWidthFraction.safeCoerceIn(minFrac, 1.0f)
                        val nextFraction = (oldFraction - deltaDp / maxWidthDp)
                            .safeCoerceIn(minFrac, 1.0f)
                        val actualDeltaDp = (oldFraction - nextFraction) * maxWidthDp
                        liveWidthFraction = nextFraction
                        val nextWidthDp = (maxWidthDp * nextFraction).coerceAtLeast(1f)
                        val nextMaxX = (maxWidthDp - nextWidthDp).coerceAtLeast(0f)
                        liveOffsetXDp = (liveOffsetXDp + actualDeltaDp).safeCoerceIn(0f, nextMaxX)
                    },
                    onDragFinished = {
                        latestCommitBuiltIn(liveTopOffsetDp, liveOffsetXDp, liveFontScale, liveWidthFraction)
                    },
                )
            }

            val veilTheme = LocalVeilTheme.current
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
            val toolbarPositionProvider = rememberWidgetEditToolbarPositionProvider(preferBelow = true)
            Popup(
                popupPositionProvider = toolbarPositionProvider,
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
                        .testTag("builtin_header_edit_toolbar"),
                ) {
                    CompositionLocalProvider(LocalContentColor provides toolbarVisuals.effectiveContentColor) {
                        val toolbarContentColor = LocalContentColor.current
                        val toolbarMutedColor = toolbarContentColor.copy(alpha = 0.72f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (showAsStack) toolbarAccent.copy(alpha = 0.18f) else Color.Transparent,
                                    )
                                    .clickable { onSetBuiltInStackable(!builtInStackable) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("builtin_header_stack_toggle"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = stringResource(R.string.widget_stack_toggle),
                                    tint = if (showAsStack) toolbarAccent else toolbarContentColor,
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
                                    color = if (showAsStack) toolbarAccent else toolbarContentColor,
                                )
                            }

                            if (totalBuiltInPages < WidgetSlotConfig.MAX_HEADER_STACK_SIZE) {
                                IconButton(
                                    onClick = onRequestAddBuiltInStackPage,
                                    modifier = Modifier.testTag("builtin_header_add_stack"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = stringResource(R.string.widget_stack_add),
                                        tint = toolbarAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (currentExtraPage != null) {
                                IconButton(
                                    onClick = { onRemoveDisplayedBuiltInHeaderPage(currentExtraPage) },
                                    modifier = Modifier.testTag("builtin_header_remove_stack_page"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Remove,
                                        contentDescription = stringResource(R.string.widget_stack_remove_page),
                                        tint = toolbarMutedColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (hasCustomBuiltInLayout) {
                                IconButton(
                                    onClick = {
                                        val resetY = 0f.safeCoerceIn(safeCanvasMinYDp, maxCanvasY)
                                        liveTopOffsetDp = resetY
                                        liveOffsetXDp = 0f
                                        liveFontScale = 1.0f
                                        liveWidthFraction = 1.0f
                                        latestCommitBuiltIn(resetY, 0f, 1.0f, 1.0f)
                                    },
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
                                onClick = onExitWidgetEditMode,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyledClockContent(
    clockStyleId: String,
    clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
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
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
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
    forceLightPreviewInk: Boolean = false,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val safeWeekday = weekdayShortText.ifBlank { dateText.take(3) }
    val safeWeekdayFull = weekdayFullText.ifBlank { safeWeekday }
    val safeShortDate = shortDateText.ifBlank { dateText }
    val safeOrdinalDate = ordinalDateText.ifBlank { safeShortDate }
    val globalFontFamily = LocalGlobalFontFamily.current
    val safeInputScale = scale.safeWidgetScale(default = 1f)
    val globalFontScale = LocalGlobalFontScale.current.safeWidgetScale(default = 1f)
    val primaryScale = (safeInputScale * globalFontScale * 1.5f).safeWidgetScale(default = 1.5f, min = 0.25f, max = 4f)
    val secondaryScale = (safeInputScale * globalFontScale).safeWidgetScale(default = 1f, min = 0.25f, max = 3f)
    val horizontalAlign = resolveClockHorizontalAlignment(clockTextAlignment)
    val boxContentAlign = when (clockTextAlignment) {
        ClockTextAlignment.CENTER -> Alignment.Center
        ClockTextAlignment.RIGHT -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    val secondaryFont = globalFontFamily
    val density = LocalDensity.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val surfaceStyle = LocalSurfaceStyle.current
    val isLightWallpaper = if (forceLightPreviewInk) false else LocalIsLightWallpaper.current
    val masterAccent = if (forceLightPreviewInk) null else LocalMasterAccentColor.current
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
        forceLightPreviewInk,
    ) {
        resolveClockPalette(
            clockDarkTranslucent = if (forceLightPreviewInk) false else clockDarkTranslucent,
            clockWidgetColorArgb = if (forceLightPreviewInk) null else clockWidgetColorArgb,
            labelFontColorArgb = if (forceLightPreviewInk) null else labelFontColorArgb,
            adaptiveContrast = adaptiveContrast,
            widgetAppearanceMode = widgetAppearanceMode,
            surfaceStyle = surfaceStyle,
            masterAccentColorArgb = masterAccentArgb,
            isLightWallpaper = isLightWallpaper,
        )
    }
    var clockBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val useAdaptiveOverWallpaper = isOverWallpaper && !forceLightPreviewInk
    val clockTokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = clockBoundsInRoot,
        isTransparent = useAdaptiveOverWallpaper,
        cardContentColor = palette.openTextForeground,
        forceLightPreviewInk = forceLightPreviewInk,
        adaptive = adaptiveContrast,
    )
    val matchedOpenColor = clockTokens.primaryColor
    val effectiveShadow = when {
        forceLightPreviewInk -> WallpaperTextShadow
        useAdaptiveOverWallpaper -> clockTokens.primaryTextShadow
        textShadow != null -> clockTokens.primaryTextShadow
        else -> null
    }

    val resolvedStyleId = ClockStyleId.resolveActiveStyleId(clockStyleId)
    val isVerticalStackedOverlap = resolvedStyleId == ClockStyleId.STACKED_OVERLAP &&
        ClockOverlapLayout.normalize(clockOverlapLayout) == ClockOverlapLayout.VERTICAL

    Column(
        horizontalAlignment = if (isVerticalStackedOverlap) Alignment.Start else horizontalAlign,
        modifier = modifier
            .onGloballyPositioned { coords ->
                clockBoundsInRoot = coords.boundsInRoot()
            }
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .testTag("header_clock_text"),
    ) {
        when (resolvedStyleId) {
            ClockStyleId.ANALOG_FORECAST_CARD -> {
                val primaryFont = globalFontFamily
                ForecastCardClockWidget(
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
                    backgroundMode = backgroundMode,
                    glassOpacity = clockGlassOpacity,
                    forceDarkPreviewCard = forceLightPreviewInk,
                    onClockClick = onClick,
                    onRequestWeatherPermission = onRequestWeatherPermission,
                    onOpenWeatherApp = onOpenWeatherApp,
                    interactive = interactive,
                    modifier = Modifier.fillMaxWidth(),
                )
            }


            ClockStyleId.FLIP_FORECAST_CARD -> {
                val primaryFont = globalFontFamily
                FlipForecastClockWidget(
                    timeText = timeText,
                    weatherState = weatherState,
                    useFahrenheit = useFahrenheit,
                    glassOpacity = clockGlassOpacity,
                    backgroundMode = backgroundMode,
                    forceDarkPreviewCard = forceLightPreviewInk,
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
                    interactive = interactive,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ClockStyleId.CONVEX_FLIP_GLASS_CARD -> {
                val primaryFont = globalFontFamily
                ConvexFlipGlassClockWidget(
                    timeText = timeText,
                    weatherState = weatherState,
                    useFahrenheit = useFahrenheit,
                    glassOpacity = clockGlassOpacity,
                    backgroundMode = backgroundMode,
                    forceDarkPreviewCard = forceLightPreviewInk,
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
                    interactive = interactive,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            ClockStyleId.STACKED_SOFT -> {
                val density = LocalDensity.current
                var statusBarHeightPx by remember { mutableFloatStateOf(0f) }
                val cutPaddingPx = with(density) { (2f * secondaryScale).safePositiveDp(2f, min = 0.5f).toPx() }
                val primaryFont = globalFontFamily
                val stackedColor = if (forceLightPreviewInk) Color.White else matchedOpenColor

                Box(
                    contentAlignment = boxContentAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = (8f * safeInputScale).safePositiveDp(8f, min = 1f)),
                ) {
                    // Offscreen layer so BlendMode.Clear punches a 100% transparent horizontal bar through the letters
                    Box(
                        contentAlignment = boxContentAlign,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0.5f || size.height <= 0.5f) {
                                    return@drawWithContent
                                }
                                val minCut = (size.height * 0.12f).coerceAtLeast(0f)
                                val maxCut = (size.height * 0.42f).coerceAtLeast(minCut)
                                val cutHeight = (statusBarHeightPx + cutPaddingPx * 2f)
                                    .safeCoerceIn(minCut, maxCut)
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
                                fontWeight = resolveGlobalFontWeight(LocalGlobalFontWeight.current),
                                fontSize = (65f * primaryScale).safePositiveSp(65f, max = 260f),
                                lineHeight = (67f * primaryScale).safePositiveSp(67f, max = 270f),
                                letterSpacing = (10f * primaryScale).safePositiveSp(10f, min = 0f, max = 48f),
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
                        itemSpacingDp = (13f * secondaryScale).safeCoerceIn(5f, 36f),
                        fontSizeScale = 0.80f,
                        foregroundColor = matchedOpenColor,
                        secondaryColor = clockTokens.secondaryColor,
                        adaptiveAccentColor = clockTokens.adaptiveAccentColor,
                        sampledWallpaperLuminance = clockTokens.sampledWallpaperLuminance,
                        dropShadowEnabled = clockTokens.isTransparentBacked,
                        iconDropShadowColor = clockTokens.iconDropShadowColor,
                        accentDropShadowColor = clockTokens.accentDropShadowColor,
                        forceLightPreviewInk = forceLightPreviewInk,
                        modifier = Modifier
                            .onSizeChanged { statusBarHeightPx = it.height.toFloat().coerceAtLeast(0f) }
                            .padding(
                                horizontal = (6f * secondaryScale).safePositiveDp(6f, min = 1f),
                                vertical = (1f * secondaryScale).safePositiveDp(1f, min = 0.5f),
                            ),
                    )
                }
            }

            ClockStyleId.STACKED_OVERLAP -> {
                StackedOverlapClockWidget(
                    timeText = timeText,
                    weekdayFullText = safeWeekdayFull,
                    ordinalDateText = safeOrdinalDate,
                    shortDateText = safeShortDate,
                    dateText = dateText,
                    showBattery = showBattery,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    scale = scale,
                    clockTextAlignment = clockTextAlignment,
                    timeColorMode = clockTimeColorMode,
                    layoutMode = clockOverlapLayout,
                    dateInkColor = matchedOpenColor,
                    adaptiveAccentColor = clockTokens.adaptiveAccentColor,
                    sampledWallpaperLuminance = clockTokens.sampledWallpaperLuminance,
                    textShadow = effectiveShadow,
                    dropShadowEnabled = clockTokens.isTransparentBacked,
                    accentDropShadowColor = clockTokens.accentDropShadowColor,
                    forceLightPreviewInk = forceLightPreviewInk,
                    modifier = Modifier.wrapContentWidth(),
                )
            }

            ClockStyleId.CURSIVE -> {
                val primaryFont = globalFontFamily
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = resolveGlobalFontWeight(LocalGlobalFontWeight.current),
                        fontSize = (33.5f * primaryScale).safePositiveSp(33.5f),
                        lineHeight = (39f * primaryScale).safePositiveSp(39f),
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height((2.5f * secondaryScale).safePositiveDp(2.5f, min = 0.5f)))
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
                    secondaryColor = clockTokens.secondaryColor,
                    adaptiveAccentColor = clockTokens.adaptiveAccentColor,
                    sampledWallpaperLuminance = clockTokens.sampledWallpaperLuminance,
                    dropShadowEnabled = clockTokens.isTransparentBacked,
                    iconDropShadowColor = clockTokens.iconDropShadowColor,
                    accentDropShadowColor = clockTokens.accentDropShadowColor,
                    forceLightPreviewInk = forceLightPreviewInk,
                )
            }

            ClockStyleId.BOLD_BLOCK -> {
                val primaryFont = globalFontFamily
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = resolveGlobalFontWeight(LocalGlobalFontWeight.current),
                        fontSize = (36f * primaryScale).safePositiveSp(36f),
                        lineHeight = (39f * primaryScale).safePositiveSp(39f),
                        letterSpacing = (-0.67f * primaryScale).safeCoerceIn(-4f, 0f).sp,
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height((2.5f * secondaryScale).safePositiveDp(2.5f, min = 0.5f)))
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
                    secondaryColor = clockTokens.secondaryColor,
                    adaptiveAccentColor = clockTokens.adaptiveAccentColor,
                    sampledWallpaperLuminance = clockTokens.sampledWallpaperLuminance,
                    dropShadowEnabled = clockTokens.isTransparentBacked,
                    iconDropShadowColor = clockTokens.iconDropShadowColor,
                    accentDropShadowColor = clockTokens.accentDropShadowColor,
                    forceLightPreviewInk = forceLightPreviewInk,
                )
            }

            ClockStyleId.HANDWRITTEN -> {
                val primaryFont = globalFontFamily
                Text(
                    text = "$safeWeekday.",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = resolveGlobalFontWeight(LocalGlobalFontWeight.current),
                        fontSize = (38.5f * primaryScale).safePositiveSp(38.5f),
                        lineHeight = (41.5f * primaryScale).safePositiveSp(41.5f),
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(vertical = (4f * safeInputScale).safePositiveDp(4f, min = 0.5f))
                        .graphicsLayer { rotationZ = -4f },
                )
                Spacer(modifier = Modifier.height((2.5f * secondaryScale).safePositiveDp(2.5f, min = 0.5f)))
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
                    secondaryColor = clockTokens.secondaryColor,
                    adaptiveAccentColor = clockTokens.adaptiveAccentColor,
                    sampledWallpaperLuminance = clockTokens.sampledWallpaperLuminance,
                    dropShadowEnabled = clockTokens.isTransparentBacked,
                    iconDropShadowColor = clockTokens.iconDropShadowColor,
                    accentDropShadowColor = clockTokens.accentDropShadowColor,
                    forceLightPreviewInk = forceLightPreviewInk,
                )
            }

            else -> {
                // MINIMAL
                val primaryFont = globalFontFamily
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = primaryFont,
                        fontWeight = resolveGlobalFontWeight(LocalGlobalFontWeight.current),
                        fontSize = (36f * primaryScale).safePositiveSp(36f),
                        lineHeight = (39f * primaryScale).safePositiveSp(39f),
                        shadow = effectiveShadow,
                    ),
                    color = matchedOpenColor,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height((4f * secondaryScale).safePositiveDp(4f, min = 0.5f)))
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
                    secondaryColor = clockTokens.secondaryColor,
                    adaptiveAccentColor = clockTokens.adaptiveAccentColor,
                    sampledWallpaperLuminance = clockTokens.sampledWallpaperLuminance,
                    dropShadowEnabled = clockTokens.isTransparentBacked,
                    iconDropShadowColor = clockTokens.iconDropShadowColor,
                    accentDropShadowColor = clockTokens.accentDropShadowColor,
                    forceLightPreviewInk = forceLightPreviewInk,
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
    fontFamily: FontFamily = LocalGlobalFontFamily.current,
    textAlignment: String = ClockTextAlignment.LEFT,
    textShadow: Shadow?,
    uppercase: Boolean,
    hideDots: Boolean = false,
    itemSpacingDp: Float = 8f,
    fontSizeScale: Float = 1f,
    foregroundColor: Color = VeilSilver,
    secondaryColor: Color = foregroundColor,
    adaptiveAccentColor: Color = LocalVeilAccent.current,
    sampledWallpaperLuminance: Float = LocalAdaptiveContrast.current.wallpaperLuminance,
    dropShadowEnabled: Boolean = false,
    iconDropShadowColor: Color = Color.Black.copy(alpha = 0.62f),
    accentDropShadowColor: Color = iconDropShadowColor,
    forceLightPreviewInk: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val globalWeight = LocalGlobalFontWeight.current
    val resolvedForegroundColor = if (forceLightPreviewInk) Color.White else foregroundColor
    val resolvedAccentColor = if (forceLightPreviewInk) com.example.ui.theme.VeilLuminousSkyBlue else adaptiveAccentColor
    val resolvedBatteryLuma = if (forceLightPreviewInk) 0.18f else sampledWallpaperLuminance
    val resolvedDotColor = if (forceLightPreviewInk) Color.White else secondaryColor
    val effectiveScale = (scale.safeWidgetScale(default = 1f) * fontSizeScale.safeWidgetScale(default = 1f))
        .safeWidgetScale(default = 1f)
    val safeSpacingDp = itemSpacingDp.safePositiveDp(8f, min = 0f, max = 64f)
    val metaStyle = MaterialTheme.typography.labelMedium.copy(
        fontFamily = fontFamily,
        fontWeight = resolveSmartDesktopFontWeight(resolvedForegroundColor, FontWeight.Medium, globalWeight),
        fontSize = (12.5f * effectiveScale).safePositiveSp(12.5f),
        lineHeight = (15.5f * effectiveScale).safePositiveSp(15.5f),
        letterSpacing = if (uppercase) (1.0f * effectiveScale).safeCoerceIn(0f, 8f).sp else 0.2.sp,
        shadow = textShadow,
    )

    val rowAlignment = when (textAlignment) {
        ClockTextAlignment.CENTER -> Alignment.CenterHorizontally
        ClockTextAlignment.RIGHT -> Alignment.End
        else -> Alignment.Start
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(safeSpacingDp, rowAlignment),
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
                    color = resolvedDotColor,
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
                    color = resolvedDotColor,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("header_alarm_row"),
            ) {
                VeilAdaptiveIcon(
                    imageVector = Icons.Outlined.Alarm,
                    contentDescription = stringResource(R.string.cd_active_alarm),
                    tint = resolvedForegroundColor,
                    iconSize = (13.5f * effectiveScale).safePositiveDp(13.5f, min = 6f),
                    dropShadowEnabled = dropShadowEnabled,
                    shadowColor = iconDropShadowColor,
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
                    color = resolvedDotColor,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("header_battery_row"),
            ) {
                VeilVerticalBatteryIcon(
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    iconSize = (13.5f * effectiveScale).safePositiveDp(13.5f, min = 6f),
                    outlineColor = resolvedForegroundColor,
                    adaptiveAccentColor = resolvedAccentColor,
                    backgroundLuminance = resolvedBatteryLuma,
                    dropShadowEnabled = dropShadowEnabled,
                    shadowColor = accentDropShadowColor,
                )
                Spacer(modifier = Modifier.width(2.5.dp))
                Text(
                    text = "$batteryPercent%",
                    style = metaStyle,
                    color = resolvedForegroundColor,
                )
            }
        }
    }
}
