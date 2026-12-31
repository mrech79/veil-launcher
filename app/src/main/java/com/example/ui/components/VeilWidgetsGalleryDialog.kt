package com.example.ui.components

import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import com.example.R
import com.example.data.model.ObsidianGlobalStyle
import com.example.data.model.ObsidianModuleType
import com.example.data.model.ObsidianWidgetInstanceConfig
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.model.BuiltInWidgetId
import com.example.model.ClockFontFamilyId
import com.example.model.ClockOverlapLayout
import com.example.model.ClockStyleId
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.model.ClockWidgetDefaults
import com.example.model.DailyWeatherForecast
import com.example.model.WeatherFocusForecastMode
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetAppearanceMode
import com.example.ui.widgets.ObsidianWidget
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.WallpaperTextShadow
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilLuminousSkyBlue
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.configureVeilDialogWindow
import com.example.ui.theme.findDialogWindow
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.ui.theme.veilSurface
import com.example.ui.theme.veilImeContainerPadding
import kotlin.math.roundToInt

private val PreviewCardInkPrimary = Color(0xFFF6F9FE)
private val PreviewCardInkSecondary = Color(0xFFD5E1EF)
private val PreviewCardBackdropTop = Color(0xFF141C28)
private val PreviewCardBackdropBottom = Color(0xFF0C1119)

@Immutable
data class VeilWidgetPreviewData(
    val timeText: String = "9:41",
    val dateText: String = "Wednesday, May 14",
    val weekdayShortText: String = "Wed",
    val weekdayFullText: String = "Wednesday",
    val shortDateText: String = "May 14",
    val ordinalDateText: String = "14th May",
    val nextAlarmText: String? = "7:00 AM",
    val batteryPercent: Int = 86,
    val isCharging: Boolean = false,
    val weatherState: WeatherState = WeatherState.Unavailable,
    val useFahrenheit: Boolean = true,
    val showWeatherCityName: Boolean = false,
)

private data class VeilGalleryWidgetItem(
    val key: String,
    val builtInId: String,
    val clockStyleId: String? = null,
    val titleRes: Int,
    val fullSpan: Boolean = false,
)

internal fun resolvePreviewWeatherState(weatherState: WeatherState): WeatherState.Loaded {
    if (weatherState is WeatherState.Loaded) return weatherState
    return WeatherState.Loaded(
        temperatureC = 22.0,
        weatherCode = 2,
        summary = "Partly Cloudy",
        isDay = true,
        precipitationProbabilityPercent = 10,
        uvIndex = 5.0,
        cityName = "San Francisco",
        dailyForecasts = listOf(
            DailyWeatherForecast(weatherCode = 2, temperatureMaxC = 23.0, temperatureMinC = 14.0, precipitationProbabilityPercent = 10, uvIndexMax = 5.0),
            DailyWeatherForecast(weatherCode = 0, temperatureMaxC = 25.0, temperatureMinC = 15.0, precipitationProbabilityPercent = 0, uvIndexMax = 6.0),
            DailyWeatherForecast(weatherCode = 61, temperatureMaxC = 19.0, temperatureMinC = 13.0, precipitationProbabilityPercent = 65, uvIndexMax = 3.0),
            DailyWeatherForecast(weatherCode = 1, temperatureMaxC = 22.0, temperatureMinC = 14.0, precipitationProbabilityPercent = 15, uvIndexMax = 5.0),
        ),
    )
}

@Composable
fun VeilWidgetsGalleryDialog(
    previewData: VeilWidgetPreviewData,
    obsidianGlobalStyle: ObsidianGlobalStyle = ObsidianGlobalStyle(),
    onSelectWidget: (builtInId: String, label: String, clockStyleId: String?) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val previewWeather = remember(previewData.weatherState) {
        resolvePreviewWeatherState(previewData.weatherState)
    }

    val clockItems = remember {
        listOf(
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.ANALOG_FORECAST_CARD}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.ANALOG_FORECAST_CARD,
                titleRes = R.string.clock_style_analog_forecast,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.FLIP_FORECAST_CARD}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.FLIP_FORECAST_CARD,
                titleRes = R.string.clock_style_flip_forecast,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.CONVEX_FLIP_GLASS_CARD}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.CONVEX_FLIP_GLASS_CARD,
                titleRes = R.string.clock_style_convex_flip_glass,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.ANALOG_CLOCK}",
                builtInId = BuiltInWidgetId.ANALOG_CLOCK,
                titleRes = R.string.widget_builtin_analog_clock,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.STACKED_SOFT}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.STACKED_SOFT,
                titleRes = R.string.clock_style_stacked_soft,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.STACKED_OVERLAP}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.STACKED_OVERLAP,
                titleRes = R.string.clock_style_stacked_overlap,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.CURSIVE}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.CURSIVE,
                titleRes = R.string.clock_style_cursive,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.BOLD_BLOCK}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.BOLD_BLOCK,
                titleRes = R.string.clock_style_bold_block,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.HANDWRITTEN}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.HANDWRITTEN,
                titleRes = R.string.clock_style_handwritten,
            ),
            VeilGalleryWidgetItem(
                key = "clock_${ClockStyleId.MINIMAL}",
                builtInId = BuiltInWidgetId.CLOCK_WEATHER,
                clockStyleId = ClockStyleId.MINIMAL,
                titleRes = R.string.clock_style_minimal,
            ),
        )
    }

    val weatherItems = remember {
        listOf(
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.COMPACT_WEATHER_HERO}",
                builtInId = BuiltInWidgetId.COMPACT_WEATHER_HERO,
                titleRes = R.string.widget_builtin_weather_focus,
                fullSpan = true,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.COMPACT_DAY_HERO}",
                builtInId = BuiltInWidgetId.COMPACT_DAY_HERO,
                titleRes = R.string.widget_builtin_day_focus,
                fullSpan = true,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.COMPACT_TIME_HERO}",
                builtInId = BuiltInWidgetId.COMPACT_TIME_HERO,
                titleRes = R.string.widget_builtin_time_focus,
                fullSpan = true,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.FOUR_DAY_FORECAST}",
                builtInId = BuiltInWidgetId.FOUR_DAY_FORECAST,
                titleRes = R.string.widget_builtin_four_day_forecast,
                fullSpan = true,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST}",
                builtInId = BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST,
                titleRes = R.string.widget_builtin_vertical_three_day_forecast,
                fullSpan = true,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.WEATHER}",
                builtInId = BuiltInWidgetId.WEATHER,
                titleRes = R.string.widget_builtin_weather,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.CLOCK}",
                builtInId = BuiltInWidgetId.CLOCK,
                clockStyleId = ClockStyleId.MINIMAL,
                titleRes = R.string.widget_builtin_clock,
            ),
        )
    }

    val essentialItems = remember {
        listOf(
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.OBSIDIAN}",
                builtInId = BuiltInWidgetId.OBSIDIAN,
                titleRes = R.string.widget_builtin_obsidian,
                fullSpan = true,
            ),
            VeilGalleryWidgetItem(
                key = "builtin_${BuiltInWidgetId.BATTERY_DATE}",
                builtInId = BuiltInWidgetId.BATTERY_DATE,
                titleRes = R.string.widget_builtin_battery_date,
                fullSpan = true,
            ),
        )
    }

    val dismissController = LocalVeilMenuDismissController.current
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnBack by rememberUpdatedState(onBack)
    val visibleState = remember { MutableTransitionState(false) }
    var isDismissing by remember { mutableStateOf(false) }
    var dismissNotified by remember { mutableStateOf(false) }
    var pendingExitCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        if (!isDismissing) {
            visibleState.targetState = true
        }
    }

    val requestDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            pendingExitCallback = latestOnDismiss
            dismissController.markDismissInFlight()
            visibleState.targetState = false
        }
    }

    val requestBack: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            pendingExitCallback = latestOnBack
            dismissController.markDismissInFlight()
            visibleState.targetState = false
        }
    }

    LaunchedEffect(
        isDismissing,
        visibleState.currentState,
        visibleState.targetState,
        visibleState.isIdle,
    ) {
        if (isDismissing && !dismissNotified && !visibleState.currentState && !visibleState.targetState && visibleState.isIdle) {
            dismissNotified = true
            pendingExitCallback?.invoke() ?: latestOnDismiss()
        }
    }

    VeilDismissAllEffect(enabled = !isDismissing, onDismiss = requestDismiss)

    val parentDensity = LocalDensity.current
    val parentTopSafeInsetDp = with(parentDensity) {
        WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .getTop(parentDensity)
            .toDp()
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val win = findDialogWindow(dialogView)
            if (win != null) {
                configureVeilDialogWindow(win = win, fullScreen = true, disableSystemDim = true)
                val stateBits = win.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE
                if (stateBits != WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN) {
                    val adjustBits = win.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
                    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or adjustBits)
                }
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

        BackHandler(enabled = !isDismissing, onBack = requestBack)

        val dialogShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
        val galleryVisuals = resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
        )
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing)),
            exit = fadeOut(animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .veilBottomHomeSwipeToDismiss(
                    enabled = !isDismissing,
                    onSwipeUpDismiss = {
                        if (!isDismissing) {
                            isDismissing = true
                            pendingExitCallback = latestOnDismiss
                            visibleState.targetState = false
                            dismissController.dismissAll()
                        }
                    },
                )
                .clickable(
                    enabled = !isDismissing,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = requestDismiss,
                ),
        ) {
            Box(
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .veilImeContainerPadding(enableImeNestedScroll = false)
                    .padding(top = fallbackExtraTopDp + 12.dp, bottom = 12.dp)
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 600.dp)
                    .heightIn(max = 760.dp)
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.94f,
                            animationSpec = veilTheme.motion.settle.toAnimationSpec(),
                        ),
                        exit = scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing),
                        ),
                    )
                    .veilSurface(
                        tier = VeilSurfaceTier.OVERLAY,
                        shape = dialogShape,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("veil_widgets_gallery_dialog"),
            ) {
                CompositionLocalProvider(LocalContentColor provides galleryVisuals.effectiveContentColor) {
                    val contentColor = LocalContentColor.current
                    val mutedColor = contentColor.copy(alpha = 0.72f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(
                                onClick = requestBack,
                                modifier = Modifier.testTag("veil_widgets_gallery_back_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = contentColor,
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.Widgets,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.veil_widgets_gallery_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = contentColor,
                                    softWrap = true,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.veil_widgets_gallery_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedColor,
                                    softWrap = true,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = requestDismiss,
                                modifier = Modifier.testTag("veil_widgets_gallery_close_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.picker_cancel),
                                    tint = mutedColor,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        CompositionLocalProvider(
                            LocalIsLightWallpaper provides false,
                        ) {
                            val consumeVerticalOverscroll = remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource,
                                    ): Offset = Offset(x = 0f, y = available.y)

                                    override suspend fun onPostFling(
                                        consumed: Velocity,
                                        available: Velocity,
                                    ): Velocity = Velocity(x = 0f, y = available.y)
                                }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(max = 620.dp)
                                    .nestedScroll(consumeVerticalOverscroll)
                                    .testTag("veil_widgets_gallery_grid"),
                            ) {
                                item(
                                    key = "header_clocks",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Text(
                                        text = stringResource(R.string.veil_widgets_section_clocks).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                                    )
                                }

                                items(
                                    items = clockItems,
                                    key = { it.key },
                                    span = { item -> GridItemSpan(if (item.fullSpan) maxLineSpan else 1) },
                                ) { item ->
                                    val title = stringResource(item.titleRes)
                                    VeilGalleryPreviewCard(
                                        title = title,
                                        testTag = "veil_gallery_item_${item.key}",
                                        onClick = { onSelectWidget(item.builtInId, title, item.clockStyleId) },
                                        minPreviewHeightDp = 96,
                                    ) {
                                        VeilWidgetLivePreviewContent(
                                            builtInId = item.builtInId,
                                            clockStyleId = item.clockStyleId ?: ClockStyleId.STACKED_SOFT,
                                            previewData = previewData,
                                            previewWeather = previewWeather,
                                            backgroundMode = if (item.builtInId == BuiltInWidgetId.ANALOG_CLOCK) {
                                                WeatherWidgetBackgroundMode.TRANSPARENT
                                            } else {
                                                WeatherWidgetBackgroundMode.GLASS
                                            },
                                            glassOpacity = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
                                            primaryFontFamily = ClockFontFamilyId.PRESET,
                                            secondaryFontFamily = ClockFontFamilyId.PRESET,
                                            textAlignment = ClockTextAlignment.CENTER,
                                            previewScale = 0.48f,
                                        )
                                    }
                                }

                                item(
                                    key = "header_weather",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Text(
                                        text = stringResource(R.string.veil_widgets_section_weather).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                    )
                                }

                                items(
                                    items = weatherItems,
                                    key = { it.key },
                                    span = { item -> GridItemSpan(if (item.fullSpan) maxLineSpan else 1) },
                                ) { item ->
                                    val title = stringResource(item.titleRes)
                                    VeilGalleryPreviewCard(
                                        title = title,
                                        testTag = "veil_gallery_item_${item.key}",
                                        onClick = { onSelectWidget(item.builtInId, title, item.clockStyleId) },
                                        minPreviewHeightDp = if (item.fullSpan) 108 else 86,
                                    ) {
                                        VeilWidgetLivePreviewContent(
                                            builtInId = item.builtInId,
                                            clockStyleId = item.clockStyleId ?: ClockStyleId.MINIMAL,
                                            previewData = previewData,
                                            previewWeather = previewWeather,
                                            backgroundMode = if (
                                                item.builtInId == BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST ||
                                                item.builtInId == BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER
                                            ) {
                                                WeatherWidgetBackgroundMode.TRANSPARENT
                                            } else {
                                                WeatherWidgetBackgroundMode.GLASS
                                            },
                                            glassOpacity = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
                                            primaryFontFamily = ClockFontFamilyId.PRESET,
                                            secondaryFontFamily = ClockFontFamilyId.PRESET,
                                            textAlignment = ClockTextAlignment.CENTER,
                                            previewScale = when (item.builtInId) {
                                                BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST -> 0.90f
                                                BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> 0.84f
                                                else -> if (item.fullSpan) 0.78f else 0.56f
                                            },
                                        )
                                    }
                                }

                                item(
                                    key = "header_essentials",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Text(
                                        text = stringResource(R.string.veil_widgets_section_essentials).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                    )
                                }

                                items(
                                    items = essentialItems,
                                    key = { it.key },
                                    span = { item -> GridItemSpan(if (item.fullSpan) maxLineSpan else 1) },
                                ) { item ->
                                    val title = stringResource(item.titleRes)
                                    VeilGalleryPreviewCard(
                                        title = title,
                                        testTag = "veil_gallery_item_${item.key}",
                                        onClick = { onSelectWidget(item.builtInId, title, item.clockStyleId) },
                                        minPreviewHeightDp = if (item.builtInId == BuiltInWidgetId.OBSIDIAN) 140 else 64,
                                    ) {
                                        VeilWidgetLivePreviewContent(
                                            builtInId = item.builtInId,
                                            clockStyleId = ClockStyleId.MINIMAL,
                                            previewData = previewData,
                                            previewWeather = previewWeather,
                                            backgroundMode = WeatherWidgetBackgroundMode.GLASS,
                                            glassOpacity = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
                                            primaryFontFamily = ClockFontFamilyId.PRESET,
                                            secondaryFontFamily = ClockFontFamilyId.PRESET,
                                            textAlignment = ClockTextAlignment.CENTER,
                                            previewScale = 0.86f,
                                            obsidianGlobalStyle = obsidianGlobalStyle,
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
}

@Composable
private fun VeilGalleryPreviewCard(
    title: String,
    testTag: String,
    minPreviewHeightDp: Int,
    onClick: () -> Unit,
    previewContent: @Composable () -> Unit,
) {
    val cardShape = RoundedCornerShape(16.dp)
    val hairlineStrongColor = LocalContentColor.current.copy(alpha = 0.26f)
    val cardBackdrop = remember {
        Brush.verticalGradient(
            colors = listOf(PreviewCardBackdropTop, PreviewCardBackdropBottom),
        )
    }
    Surface(
        shape = cardShape,
        color = VeilDarkGlassDeep,
        border = BorderStroke(1.dp, hairlineStrongColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBackdrop)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minPreviewHeightDp.dp),
            ) {
                previewContent()
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = PreviewCardInkPrimary,
                softWrap = true,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun VeilWidgetLivePreviewContent(
    builtInId: String,
    clockStyleId: String,
    previewData: VeilWidgetPreviewData,
    previewWeather: WeatherState.Loaded,
    backgroundMode: String,
    glassOpacity: Float,
    primaryFontFamily: String,
    secondaryFontFamily: String,
    textAlignment: String,
    previewScale: Float,
    fontScale: Float = ClockWidgetDefaults.DEFAULT_FONT_SCALE,
    clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    weatherFocusForecastMode: String = WeatherFocusForecastMode.OFF,
    weatherFocusShowUvPrecip: Boolean = false,
    weatherFocusShowFooter: Boolean = true,
    analogClockStyle: String = AnalogClockStyleId.MINIMAL_DOTS,
    analogClockColorMode: String = AnalogClockColorMode.AUTO,
    analogClockShowSecondHand: Boolean = false,
    allowAnalogLiveTick: Boolean = false,
    obsidianGlobalStyle: ObsidianGlobalStyle = ObsidianGlobalStyle(),
    obsidianEnabledModules: List<ObsidianModuleType> = ObsidianModuleType.entries,
) {
    val clampedFontScale = LocalGlobalFontScale.current
    val effectiveScale = previewScale * clampedFontScale
    val primaryFont = LocalGlobalFontFamily.current
    val secondaryFont = LocalGlobalFontFamily.current
    val previewShadow = WallpaperTextShadow

    CompositionLocalProvider(
        LocalIsLightWallpaper provides false,
    ) {
        when (builtInId) {
            BuiltInWidgetId.OBSIDIAN -> {
                ObsidianWidget(
                    instanceConfig = ObsidianWidgetInstanceConfig(
                        id = "preview",
                        enabledModules = obsidianEnabledModules,
                    ),
                    globalStyle = obsidianGlobalStyle,
                    timeText = previewData.timeText,
                    fullDateText = previewData.dateText.ifBlank {
                        stringResource(R.string.obsidian_preview_full_date)
                    },
                    weatherState = previewWeather,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    nextAlarmText = previewData.nextAlarmText,
                    useFahrenheit = previewData.useFahrenheit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.ANALOG_CLOCK -> {
                val dialSize = (180f * previewScale).coerceIn(82f, 168f).dp
                AnalogClockWidget(
                    styleId = analogClockStyle,
                    colorMode = analogClockColorMode,
                    showSecondHand = analogClockShowSecondHand,
                    forceLightPreviewInk = true,
                    interactive = false,
                    allowLiveTick = allowAnalogLiveTick,
                    modifier = Modifier.size(dialSize),
                )
            }

            BuiltInWidgetId.COMPACT_WEATHER_HERO -> {
                CompactWeatherHeroWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayShortText = previewData.weekdayShortText,
                    shortDateText = previewData.shortDateText,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.55f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    showCityName = previewData.showWeatherCityName,
                    forecastMode = weatherFocusForecastMode,
                    showUvPrecip = weatherFocusShowUvPrecip,
                    showFooter = weatherFocusShowFooter,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onRequestWeatherPermission = {},
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.COMPACT_DAY_HERO -> {
                CompactDayHeroWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayShortText = previewData.weekdayShortText,
                    shortDateText = previewData.shortDateText,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.55f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    showCityName = previewData.showWeatherCityName,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onClockClick = {},
                    onRequestWeatherPermission = {},
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.COMPACT_TIME_HERO -> {
                CompactTimeHeroWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayFullText = previewData.weekdayFullText,
                    shortDateText = previewData.shortDateText,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.55f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    showCityName = previewData.showWeatherCityName,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onClockClick = {},
                    onRequestWeatherPermission = {},
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> {
                CompactWeatherHeroWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayShortText = previewData.weekdayShortText,
                    shortDateText = previewData.shortDateText,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.55f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    showCityName = previewData.showWeatherCityName,
                    forecastMode = WeatherFocusForecastMode.FOUR_DAY,
                    showUvPrecip = weatherFocusShowUvPrecip,
                    showFooter = false,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onRequestWeatherPermission = {},
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.FOUR_DAY_FORECAST -> {
                FlipFourDayForecastWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.50f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST -> {
                VerticalThreeDayForecastWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.55f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
            }

            BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> {
                CompactWeatherHeroWidget(
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayShortText = previewData.weekdayShortText,
                    shortDateText = previewData.shortDateText,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    primaryFont = primaryFont,
                    secondaryFont = secondaryFont,
                    scale = effectiveScale.coerceIn(0.55f, 1.25f),
                    glassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    showCityName = previewData.showWeatherCityName,
                    forecastMode = WeatherFocusForecastMode.THREE_DAY,
                    showUvPrecip = weatherFocusShowUvPrecip,
                    showFooter = false,
                    compact = false,
                    forceDarkPreviewCard = true,
                    onRequestWeatherPermission = {},
                    onOpenWeatherApp = {},
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            BuiltInWidgetId.WEATHER -> {
                val displayTemp = if (previewData.useFahrenheit) {
                    "${(previewWeather.temperatureC * 9.0 / 5.0 + 32.0).roundToInt()}°F"
                } else {
                    "${previewWeather.temperatureC.roundToInt()}°C"
                }
                val horizontalArrangement = when (textAlignment) {
                    ClockTextAlignment.LEFT -> Arrangement.Start
                    ClockTextAlignment.RIGHT -> Arrangement.End
                    else -> Arrangement.Center
                }
                val tempSp = 16f * clampedFontScale
                val summarySp = 11f * clampedFontScale
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = horizontalArrangement,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = (10f * clampedFontScale).dp),
                ) {
                    Icon(
                        imageVector = widgetWeatherIconForCode(previewWeather.weatherCode),
                        contentDescription = stringResource(R.string.cd_weather_icon),
                        tint = PreviewCardInkPrimary,
                        modifier = Modifier.size((22f * clampedFontScale).dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = displayTemp,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = secondaryFont,
                                fontSize = tempSp.sp,
                                lineHeight = (tempSp * 1.2f).sp,
                                shadow = previewShadow,
                            ),
                            color = PreviewCardInkPrimary,
                            maxLines = 1,
                        )
                        Text(
                            text = previewWeather.summary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = secondaryFont,
                                fontSize = summarySp.sp,
                                lineHeight = (summarySp * 1.24f).sp,
                                shadow = previewShadow,
                            ),
                            color = PreviewCardInkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            BuiltInWidgetId.BATTERY_DATE -> {
                val dateSp = 14f * clampedFontScale
                val batterySp = 12f * clampedFontScale
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = (10f * clampedFontScale).dp),
                ) {
                    Text(
                        text = previewData.dateText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = secondaryFont,
                            fontSize = dateSp.sp,
                            lineHeight = (dateSp * 1.24f).sp,
                            shadow = previewShadow,
                        ),
                        color = PreviewCardInkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    VeilVerticalBatteryIcon(
                        batteryPercent = previewData.batteryPercent,
                        isCharging = previewData.isCharging,
                        iconSize = (16f * clampedFontScale).dp,
                        outlineColor = PreviewCardInkSecondary,
                        adaptiveAccentColor = VeilLuminousSkyBlue,
                        backgroundLuminance = 0.18f,
                        dropShadowEnabled = true,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${previewData.batteryPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = secondaryFont,
                            fontSize = batterySp.sp,
                            lineHeight = (batterySp * 1.24f).sp,
                            shadow = previewShadow,
                        ),
                        color = PreviewCardInkPrimary,
                        maxLines = 1,
                    )
                }
            }

            BuiltInWidgetId.CLOCK -> {
                StyledClockContent(
                    clockStyleId = clockStyleId,
                    clockTimeColorMode = clockTimeColorMode,
                    clockOverlapLayout = clockOverlapLayout,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayShortText = previewData.weekdayShortText,
                    weekdayFullText = previewData.weekdayFullText,
                    shortDateText = previewData.shortDateText,
                    ordinalDateText = previewData.ordinalDateText,
                    nextAlarmText = previewData.nextAlarmText,
                    showAlarm = true,
                    showBattery = true,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    scale = effectiveScale,
                    clockPrimaryFontFamily = primaryFontFamily,
                    clockSecondaryFontFamily = secondaryFontFamily,
                    clockTextAlignment = textAlignment,
                    clockDarkTranslucent = false,
                    widgetAppearanceMode = WidgetAppearanceMode.FOLLOW_THEME,
                    clockGlassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    showWeather = false,
                    animateSeconds = false,
                    textShadow = previewShadow,
                    onClick = {},
                    isOverWallpaper = false,
                    forceLightPreviewInk = true,
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            else -> {
                // BuiltInWidgetId.CLOCK_WEATHER
                StyledClockContent(
                    clockStyleId = clockStyleId,
                    clockTimeColorMode = clockTimeColorMode,
                    clockOverlapLayout = clockOverlapLayout,
                    timeText = previewData.timeText,
                    dateText = previewData.dateText,
                    weekdayShortText = previewData.weekdayShortText,
                    weekdayFullText = previewData.weekdayFullText,
                    shortDateText = previewData.shortDateText,
                    ordinalDateText = previewData.ordinalDateText,
                    nextAlarmText = previewData.nextAlarmText,
                    showAlarm = true,
                    showBattery = true,
                    batteryPercent = previewData.batteryPercent,
                    isCharging = previewData.isCharging,
                    scale = effectiveScale,
                    clockPrimaryFontFamily = primaryFontFamily,
                    clockSecondaryFontFamily = secondaryFontFamily,
                    clockTextAlignment = textAlignment,
                    clockDarkTranslucent = false,
                    widgetAppearanceMode = WidgetAppearanceMode.FOLLOW_THEME,
                    clockGlassOpacity = glassOpacity,
                    backgroundMode = backgroundMode,
                    weatherState = previewWeather,
                    useFahrenheit = previewData.useFahrenheit,
                    showWeather = true,
                    animateSeconds = false,
                    textShadow = previewShadow,
                    onClick = {},
                    isOverWallpaper = false,
                    forceLightPreviewInk = true,
                    interactive = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
