package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.ObsidianFontMode
import com.example.data.model.ObsidianGlobalStyle
import com.example.data.model.ObsidianModuleType
import com.example.data.model.ObsidianSurfaceMode
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.model.AnalogForecastStyleId
import com.example.model.BuiltInWidgetId
import com.example.model.ClockOverlapLayout
import com.example.model.ClockStyleId
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.model.ClockWidgetDefaults
import com.example.model.LauncherPreferences
import com.example.model.LauncherUiState
import com.example.model.ObsidianWidgetDefaults
import com.example.model.WeatherFocusForecastMode
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetSettingsTarget
import com.example.ui.screens.UnifiedColorScaleControl
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalAmbientWidgetTextEnabled
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.resolveAmbientAnalogColors
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.ui.theme.veilSurface
import com.example.ui.theme.veilImeContainerPadding
import kotlin.math.abs
import kotlin.math.roundToInt

private data class ResolvedWidgetStyleState(
    val builtInId: String,
    val clockStyleId: String,
    val backgroundMode: String,
    val glassOpacity: Float,
    val primaryFontFamily: String,
    val secondaryFontFamily: String,
    val textAlignment: String,
    val fontScale: Float,
    val clockTimeColorMode: String,
    val clockOverlapLayout: String,
    val weatherFocusForecastMode: String = WeatherFocusForecastMode.OFF,
    val weatherFocusShowUvPrecip: Boolean = false,
    val weatherFocusShowFooter: Boolean = true,
    val analogClockStyle: String = AnalogClockStyleId.MINIMAL_DOTS,
    val analogClockColorMode: String = AnalogClockColorMode.AUTO,
    val analogClockShowSecondHand: Boolean = false,
    val analogForecastStyle: String = AnalogForecastStyleId.MINIMALIST_BATON,
    val obsidianEnabledModules: List<ObsidianModuleType> = ObsidianModuleType.entries,
)

private fun defaultBackgroundModeFor(
    builtInId: String,
    prefs: LauncherPreferences,
): String = when (builtInId) {
    BuiltInWidgetId.ANALOG_CLOCK,
    BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST,
    BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER,
    -> WeatherWidgetBackgroundMode.TRANSPARENT
    BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST,
    BuiltInWidgetId.COMPACT_WEATHER_HERO,
    BuiltInWidgetId.COMPACT_DAY_HERO,
    BuiltInWidgetId.COMPACT_TIME_HERO,
    -> prefs.weatherFourDayBackgroundMode
    else -> WeatherWidgetBackgroundMode.GLASS
}

private fun resolveTargetWidgetStyleState(
    target: WidgetSettingsTarget,
    prefs: LauncherPreferences,
): ResolvedWidgetStyleState? = when (target) {
    WidgetSettingsTarget.BuiltInHeader -> ResolvedWidgetStyleState(
        builtInId = BuiltInWidgetId.CLOCK_WEATHER,
        clockStyleId = ClockStyleId.resolveActiveStyleId(prefs.clockStyleId),
        backgroundMode = prefs.builtInHeaderBackgroundMode,
        glassOpacity = prefs.folderPopupOpacity,
        primaryFontFamily = prefs.clockPrimaryFontFamily,
        secondaryFontFamily = prefs.clockSecondaryFontFamily,
        textAlignment = prefs.clockTextAlignment,
        fontScale = prefs.headerFontScale.coerceIn(
            ClockWidgetDefaults.MIN_FONT_SCALE,
            ClockWidgetDefaults.MAX_FONT_SCALE,
        ),
        clockTimeColorMode = ClockTimeColorMode.normalize(prefs.clockTimeColorMode),
        clockOverlapLayout = ClockOverlapLayout.normalize(prefs.clockOverlapLayout),
        analogForecastStyle = AnalogForecastStyleId.normalize(prefs.analogForecastStyle),
    )

    is WidgetSettingsTarget.BuiltInHeaderStackPage -> {
        val rawPage = prefs.builtInHeaderStackedPages.firstOrNull { it.id == target.pageId }
            ?: return null
        val page = rawPage.migrateLegacyWeatherWidget()
        val builtInId = page.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER
        ResolvedWidgetStyleState(
            builtInId = builtInId,
            clockStyleId = ClockStyleId.resolveActiveStyleId(page.clockStyleId ?: prefs.clockStyleId),
            backgroundMode = page.backgroundMode ?: defaultBackgroundModeFor(builtInId, prefs),
            glassOpacity = prefs.folderPopupOpacity,
            primaryFontFamily = page.primaryFontFamily ?: prefs.clockPrimaryFontFamily,
            secondaryFontFamily = page.secondaryFontFamily ?: prefs.clockSecondaryFontFamily,
            textAlignment = page.textAlignment ?: prefs.clockTextAlignment,
            fontScale = (page.fontScale ?: ClockWidgetDefaults.DEFAULT_FONT_SCALE).coerceIn(
                ClockWidgetDefaults.MIN_FONT_SCALE,
                ClockWidgetDefaults.MAX_FONT_SCALE,
            ),
            clockTimeColorMode = ClockTimeColorMode.normalize(page.clockTimeColorMode ?: prefs.clockTimeColorMode),
            clockOverlapLayout = ClockOverlapLayout.normalize(page.clockOverlapLayout ?: prefs.clockOverlapLayout),
            weatherFocusForecastMode = WeatherFocusForecastMode.normalize(page.weatherFocusForecastMode),
            weatherFocusShowUvPrecip = page.weatherFocusShowUvPrecip ?: false,
            weatherFocusShowFooter = page.weatherFocusShowFooter ?: true,
            analogClockStyle = AnalogClockStyleId.normalize(page.analogClockStyle),
            analogClockColorMode = AnalogClockColorMode.normalize(page.analogClockColorMode),
            analogClockShowSecondHand = page.analogClockShowSecondHand ?: false,
            analogForecastStyle = AnalogForecastStyleId.normalize(page.analogForecastStyle ?: prefs.analogForecastStyle),
            obsidianEnabledModules = ObsidianWidgetDefaults.normalizeModules(page.obsidianEnabledModules),
        )
    }

    is WidgetSettingsTarget.HeaderWidget -> {
        val rawSlot = prefs.headerWidgets.firstOrNull { it.id == target.slotId } ?: return null
        val slot = rawSlot.migrateLegacyWeatherWidget()
        val pages = slot.resolvedPages()
        val page = if (target.pageId != null) {
            pages.firstOrNull { it.id == target.pageId } ?: pages.firstOrNull()
        } else {
            pages.firstOrNull()
        }?.migrateLegacyWeatherWidget() ?: return null
        val builtInId = page.builtInId ?: slot.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER
        ResolvedWidgetStyleState(
            builtInId = builtInId,
            clockStyleId = ClockStyleId.resolveActiveStyleId(
                page.clockStyleId ?: slot.clockStyleId ?: prefs.clockStyleId,
            ),
            backgroundMode = page.backgroundMode
                ?: slot.backgroundMode
                ?: defaultBackgroundModeFor(builtInId, prefs),
            glassOpacity = prefs.folderPopupOpacity,
            primaryFontFamily = page.primaryFontFamily
                ?: slot.primaryFontFamily
                ?: prefs.clockPrimaryFontFamily,
            secondaryFontFamily = page.secondaryFontFamily
                ?: slot.secondaryFontFamily
                ?: prefs.clockSecondaryFontFamily,
            textAlignment = page.textAlignment
                ?: slot.textAlignment
                ?: prefs.clockTextAlignment,
            fontScale = (page.fontScale ?: slot.fontScale ?: ClockWidgetDefaults.DEFAULT_FONT_SCALE)
                .coerceIn(ClockWidgetDefaults.MIN_FONT_SCALE, ClockWidgetDefaults.MAX_FONT_SCALE),
            clockTimeColorMode = ClockTimeColorMode.normalize(
                page.clockTimeColorMode ?: slot.clockTimeColorMode ?: prefs.clockTimeColorMode,
            ),
            clockOverlapLayout = ClockOverlapLayout.normalize(
                page.clockOverlapLayout ?: slot.clockOverlapLayout ?: prefs.clockOverlapLayout,
            ),
            weatherFocusForecastMode = WeatherFocusForecastMode.normalize(
                page.weatherFocusForecastMode ?: slot.weatherFocusForecastMode,
            ),
            weatherFocusShowUvPrecip = page.weatherFocusShowUvPrecip ?: slot.weatherFocusShowUvPrecip ?: false,
            weatherFocusShowFooter = page.weatherFocusShowFooter ?: slot.weatherFocusShowFooter ?: true,
            analogClockStyle = AnalogClockStyleId.normalize(page.analogClockStyle ?: slot.analogClockStyle),
            analogClockColorMode = AnalogClockColorMode.normalize(page.analogClockColorMode ?: slot.analogClockColorMode),
            analogClockShowSecondHand = page.analogClockShowSecondHand ?: slot.analogClockShowSecondHand ?: false,
            analogForecastStyle = AnalogForecastStyleId.normalize(
                page.analogForecastStyle ?: slot.analogForecastStyle ?: prefs.analogForecastStyle,
            ),
            obsidianEnabledModules = ObsidianWidgetDefaults.normalizeModules(
                page.obsidianEnabledModules ?: slot.obsidianEnabledModules,
            ),
        )
    }

    is WidgetSettingsTarget.FolderWidget -> {
        val folder = prefs.folders.firstOrNull { it.id == target.folderId } ?: return null
        val rawSlot = folder.topWidget ?: return null
        val slot = rawSlot.migrateLegacyWeatherWidget()
        val pages = slot.resolvedPages()
        val page = if (target.pageId != null) {
            pages.firstOrNull { it.id == target.pageId } ?: pages.firstOrNull()
        } else {
            pages.firstOrNull()
        }?.migrateLegacyWeatherWidget() ?: return null
        val builtInId = page.builtInId ?: slot.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER
        ResolvedWidgetStyleState(
            builtInId = builtInId,
            clockStyleId = ClockStyleId.resolveActiveStyleId(
                page.clockStyleId ?: slot.clockStyleId ?: prefs.clockStyleId,
            ),
            backgroundMode = page.backgroundMode
                ?: slot.backgroundMode
                ?: defaultBackgroundModeFor(builtInId, prefs),
            glassOpacity = prefs.folderPopupOpacity,
            primaryFontFamily = page.primaryFontFamily
                ?: slot.primaryFontFamily
                ?: prefs.clockPrimaryFontFamily,
            secondaryFontFamily = page.secondaryFontFamily
                ?: slot.secondaryFontFamily
                ?: prefs.clockSecondaryFontFamily,
            textAlignment = page.textAlignment
                ?: slot.textAlignment
                ?: prefs.clockTextAlignment,
            fontScale = (page.fontScale ?: slot.fontScale ?: ClockWidgetDefaults.DEFAULT_FONT_SCALE)
                .coerceIn(ClockWidgetDefaults.MIN_FONT_SCALE, ClockWidgetDefaults.MAX_FONT_SCALE),
            clockTimeColorMode = ClockTimeColorMode.normalize(
                page.clockTimeColorMode ?: slot.clockTimeColorMode ?: prefs.clockTimeColorMode,
            ),
            clockOverlapLayout = ClockOverlapLayout.normalize(
                page.clockOverlapLayout ?: slot.clockOverlapLayout ?: prefs.clockOverlapLayout,
            ),
            weatherFocusForecastMode = WeatherFocusForecastMode.normalize(
                page.weatherFocusForecastMode ?: slot.weatherFocusForecastMode,
            ),
            weatherFocusShowUvPrecip = page.weatherFocusShowUvPrecip ?: slot.weatherFocusShowUvPrecip ?: false,
            weatherFocusShowFooter = page.weatherFocusShowFooter ?: slot.weatherFocusShowFooter ?: true,
            analogClockStyle = AnalogClockStyleId.normalize(page.analogClockStyle ?: slot.analogClockStyle),
            analogClockColorMode = AnalogClockColorMode.normalize(page.analogClockColorMode ?: slot.analogClockColorMode),
            analogClockShowSecondHand = page.analogClockShowSecondHand ?: slot.analogClockShowSecondHand ?: false,
            analogForecastStyle = AnalogForecastStyleId.normalize(
                page.analogForecastStyle ?: slot.analogForecastStyle ?: prefs.analogForecastStyle,
            ),
            obsidianEnabledModules = ObsidianWidgetDefaults.normalizeModules(
                page.obsidianEnabledModules ?: slot.obsidianEnabledModules,
            ),
        )
    }
}

@Composable
private fun widgetTitleFor(builtInId: String, clockStyleId: String): String = when (builtInId) {
    BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> stringResource(R.string.widget_builtin_weather_four_day)
    BuiltInWidgetId.FOUR_DAY_FORECAST -> stringResource(R.string.widget_builtin_four_day_forecast)
    BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST -> stringResource(R.string.widget_builtin_vertical_three_day_forecast)
    BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> stringResource(R.string.widget_builtin_current_three_day_weather)
    BuiltInWidgetId.COMPACT_WEATHER_HERO -> stringResource(R.string.widget_builtin_weather_focus)
    BuiltInWidgetId.COMPACT_DAY_HERO -> stringResource(R.string.widget_builtin_day_focus)
    BuiltInWidgetId.COMPACT_TIME_HERO -> stringResource(R.string.widget_builtin_time_focus)
    BuiltInWidgetId.WEATHER -> stringResource(R.string.widget_builtin_weather)
    BuiltInWidgetId.BATTERY_DATE -> stringResource(R.string.widget_builtin_battery_date)
    BuiltInWidgetId.ANALOG_CLOCK -> stringResource(R.string.widget_builtin_analog_clock)
    BuiltInWidgetId.CLOCK -> stringResource(R.string.widget_builtin_clock)
    BuiltInWidgetId.OBSIDIAN -> stringResource(R.string.widget_builtin_obsidian)
    else -> when (ClockStyleId.resolveActiveStyleId(clockStyleId)) {
        ClockStyleId.ANALOG_FORECAST_CARD -> stringResource(R.string.clock_style_analog_forecast)
        ClockStyleId.FLIP_FORECAST_CARD -> stringResource(R.string.clock_style_flip_forecast)
        ClockStyleId.CONVEX_FLIP_GLASS_CARD -> stringResource(R.string.clock_style_convex_flip_glass)
        ClockStyleId.STACKED_OVERLAP -> stringResource(R.string.clock_style_stacked_overlap)
        ClockStyleId.HANDWRITTEN -> stringResource(R.string.clock_style_handwritten)
        else -> stringResource(R.string.clock_style_minimal)
    }
}

@Composable
fun VeilWidgetSettingsSheet(
    target: WidgetSettingsTarget?,
    state: LauncherUiState,
    onUpdateStyle: (
        target: WidgetSettingsTarget,
        clockStyleId: String?,
        backgroundMode: String?,
        glassOpacity: Float?,
        primaryFontFamily: String?,
        secondaryFontFamily: String?,
        textAlignment: String?,
        fontScale: Float?,
        clockTimeColorMode: String?,
        clockOverlapLayout: String?,
        weatherFocusForecastMode: String?,
        weatherFocusShowUvPrecip: Boolean?,
        weatherFocusShowFooter: Boolean?,
        analogClockStyle: String?,
        analogClockColorMode: String?,
        analogClockShowSecondHand: Boolean?,
        obsidianEnabledModules: List<String>?,
        analogForecastStyle: String?,
    ) -> Unit,
    onSetShowWeatherCityName: (Boolean) -> Unit = {},
    onSetShowWeatherTopScrim: (Boolean) -> Unit = {},
    onSetObsidianAccentColorArgb: (Long) -> Unit = {},
    onSetObsidianSurfaceMode: (String) -> Unit = {},
    onSetObsidianCustomDarknessAlpha: (Float) -> Unit = {},
    onSetObsidianFontMode: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val dismissController = LocalVeilMenuDismissController.current
    val resolved = remember(target, state.preferences) {
        target?.let { resolveTargetWidgetStyleState(it, state.preferences) }
    }
    val visible = target != null && resolved != null

    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = visible
    var wasTransitionVisible by remember { mutableStateOf(false) }
    var heldTarget by remember { mutableStateOf<WidgetSettingsTarget?>(null) }
    var heldStyle by remember { mutableStateOf<ResolvedWidgetStyleState?>(null) }
    if (target != null && resolved != null) {
        heldTarget = target
        heldStyle = resolved
    }

    var isDismissing by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            isDismissing = false
        }
    }
    LaunchedEffect(visibilityState.currentState, visibilityState.targetState, visibilityState.isIdle) {
        if (visibilityState.currentState || visibilityState.targetState) {
            wasTransitionVisible = true
        } else if (visibilityState.isIdle && wasTransitionVisible) {
            wasTransitionVisible = false
            heldTarget = null
            heldStyle = null
            isDismissing = false
        }
    }

    val requestDismiss: () -> Unit = {
        if (visible && !isDismissing) {
            isDismissing = true
            dismissController.markDismissInFlight()
            onDismiss()
        }
    }

    VeilDismissAllEffect(enabled = visible && !isDismissing, onDismiss = requestDismiss)

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 165, easing = FastOutLinearInEasing)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f),
    ) {
        val activeTarget = target ?: heldTarget ?: return@AnimatedVisibility
        val activeStyle = resolved ?: heldStyle ?: return@AnimatedVisibility

        BackHandler(enabled = visible && !isDismissing) {
            requestDismiss()
        }

        val isObsidianWidget = activeStyle.builtInId == BuiltInWidgetId.OBSIDIAN
        val isAnalogClockWidget = activeStyle.builtInId == BuiltInWidgetId.ANALOG_CLOCK
        val isClockWidget = activeStyle.builtInId == BuiltInWidgetId.CLOCK_WEATHER ||
            activeStyle.builtInId == BuiltInWidgetId.CLOCK
        val isAnalogForecastClockStyle = isClockWidget &&
            activeStyle.clockStyleId == ClockStyleId.ANALOG_FORECAST_CARD
        val isGlassClockStyle = isAnalogForecastClockStyle || (
            isClockWidget && (
                activeStyle.clockStyleId == ClockStyleId.FLIP_FORECAST_CARD ||
                    activeStyle.clockStyleId == ClockStyleId.CONVEX_FLIP_GLASS_CARD
                )
            )
        val isWeatherFocusWidget = activeStyle.builtInId == BuiltInWidgetId.COMPACT_WEATHER_HERO
        val isCompactHeroWidget = isWeatherFocusWidget ||
            activeStyle.builtInId == BuiltInWidgetId.COMPACT_DAY_HERO ||
            activeStyle.builtInId == BuiltInWidgetId.COMPACT_TIME_HERO
        val supportsGlassMode = isGlassClockStyle ||
            activeStyle.builtInId == BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST ||
            activeStyle.builtInId == BuiltInWidgetId.FOUR_DAY_FORECAST ||
            activeStyle.builtInId == BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST ||
            activeStyle.builtInId == BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER ||
            isCompactHeroWidget
        val supportsPrimaryFont = isClockWidget ||
            activeStyle.builtInId == BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST ||
            isCompactHeroWidget
        val isStackedOverlapClockStyle = isClockWidget &&
            activeStyle.clockStyleId == ClockStyleId.STACKED_OVERLAP
        val supportsTextAlignment = (isClockWidget && !isGlassClockStyle) ||
            activeStyle.builtInId == BuiltInWidgetId.WEATHER
        val obsidianGlobalStyle = remember(
            state.preferences.obsidianAccentColorArgb,
            state.preferences.obsidianSurfaceMode,
            state.preferences.obsidianCustomDarknessAlpha,
            state.preferences.obsidianFontMode,
        ) {
            state.preferences.toObsidianGlobalStyle()
        }
        var previewObsidianModules by remember(activeTarget) {
            mutableStateOf<List<ObsidianModuleType>?>(null)
        }
        LaunchedEffect(activeStyle.obsidianEnabledModules) {
            if (previewObsidianModules == activeStyle.obsidianEnabledModules) {
                previewObsidianModules = null
            }
        }
        val displayedObsidianModules = previewObsidianModules ?: activeStyle.obsidianEnabledModules

        val previewData = remember(
            state.timeText,
            state.dateText,
            state.weekdayShortText,
            state.weekdayFullText,
            state.shortDateText,
            state.ordinalDateText,
            state.nextAlarmText,
            state.batteryPercent,
            state.isCharging,
            state.weatherState,
            state.preferences.useFahrenheit,
            state.preferences.showWeatherCityName,
        ) {
            VeilWidgetPreviewData(
                timeText = state.timeText,
                dateText = state.dateText,
                weekdayShortText = state.weekdayShortText,
                weekdayFullText = state.weekdayFullText,
                shortDateText = state.shortDateText,
                ordinalDateText = state.ordinalDateText,
                nextAlarmText = state.nextAlarmText,
                batteryPercent = state.batteryPercent,
                isCharging = state.isCharging,
                weatherState = state.weatherState,
                useFahrenheit = state.preferences.useFahrenheit,
                showWeatherCityName = state.preferences.showWeatherCityName,
            )
        }
        val previewWeather = remember(state.weatherState) {
            resolvePreviewWeatherState(state.weatherState)
        }

        val dialogShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
        val sheetVisuals = resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .veilBottomHomeSwipeToDismiss(
                    enabled = visible && !isDismissing,
                    onSwipeUpDismiss = {
                        if (visible && !isDismissing) {
                            isDismissing = true
                            dismissController.dismissAll()
                        }
                    },
                )
                .clickable(
                    enabled = visible && !isDismissing,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = requestDismiss,
                ),
        ) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .veilImeContainerPadding()
                    .padding(vertical = 12.dp)
                    .fillMaxWidth(0.93f)
                    .widthIn(max = 560.dp)
                    .heightIn(max = 740.dp)
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.95f,
                            animationSpec = veilTheme.motion.settle.toAnimationSpec(),
                        ),
                        exit = scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(durationMillis = 165, easing = FastOutLinearInEasing),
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
                    .testTag("veil_widget_settings_sheet"),
            ) {
                CompositionLocalProvider(LocalContentColor provides sheetVisuals.effectiveContentColor) {
                    val contentColor = LocalContentColor.current
                    val mutedColor = contentColor.copy(alpha = 0.72f)
                    val hairlineColor = contentColor.copy(alpha = 0.14f)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = widgetTitleFor(activeStyle.builtInId, activeStyle.clockStyleId),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.widget_settings_title),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = requestDismiss,
                                    modifier = Modifier.testTag("widget_settings_close_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.picker_done),
                                        tint = mutedColor,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Live preview on a clean dark backdrop
                            val previewBrush = Brush.linearGradient(
                                colors = listOf(VeilDarkGlassDeep, Color(0xFF1A2638)),
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 96.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(previewBrush)
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            ) {
                                VeilWidgetLivePreviewContent(
                                    builtInId = activeStyle.builtInId,
                                    clockStyleId = activeStyle.clockStyleId,
                                    previewData = previewData,
                                    previewWeather = previewWeather,
                                    backgroundMode = activeStyle.backgroundMode,
                                    glassOpacity = activeStyle.glassOpacity,
                                    primaryFontFamily = activeStyle.primaryFontFamily,
                                    secondaryFontFamily = activeStyle.secondaryFontFamily,
                                    textAlignment = activeStyle.textAlignment,
                                    previewScale = if (isClockWidget) 0.72f else 0.86f,
                                    fontScale = activeStyle.fontScale,
                                    clockTimeColorMode = activeStyle.clockTimeColorMode,
                                    clockOverlapLayout = activeStyle.clockOverlapLayout,
                                    weatherFocusForecastMode = activeStyle.weatherFocusForecastMode,
                                    weatherFocusShowUvPrecip = activeStyle.weatherFocusShowUvPrecip,
                                    weatherFocusShowFooter = activeStyle.weatherFocusShowFooter,
                                    analogClockStyle = activeStyle.analogClockStyle,
                                    analogClockColorMode = activeStyle.analogClockColorMode,
                                    analogClockShowSecondHand = activeStyle.analogClockShowSecondHand,
                                    analogForecastStyle = activeStyle.analogForecastStyle,
                                    allowAnalogLiveTick = isAnalogClockWidget || isAnalogForecastClockStyle,
                                    obsidianGlobalStyle = obsidianGlobalStyle,
                                    obsidianEnabledModules = displayedObsidianModules,
                                )
                            }

                            if (isObsidianWidget) {
                                Spacer(modifier = Modifier.height(16.dp))
                                ObsidianModuleSelector(
                                    targetKey = activeTarget,
                                    enabledModules = activeStyle.obsidianEnabledModules,
                                    accentColor = obsidianGlobalStyle.accentColor,
                                    onPreviewOrderChanged = { nextPreview ->
                                        previewObsidianModules = nextPreview
                                    },
                                    onModulesChanged = { nextModules ->
                                        previewObsidianModules = nextModules
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, null, null,
                                            null, null, null, null, null, null, nextModules.map { it.name }, null,
                                        )
                                    },
                                )
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                ObsidianThemeStyleSection(
                                    globalStyle = obsidianGlobalStyle,
                                    onAccentColorArgbChange = onSetObsidianAccentColorArgb,
                                    onSurfaceModeChange = { mode -> onSetObsidianSurfaceMode(mode.name) },
                                    onCustomDarknessAlphaChange = onSetObsidianCustomDarknessAlpha,
                                    onFontModeChange = { mode -> onSetObsidianFontMode(mode.name) },
                                )
                            }

                            if (isAnalogClockWidget) {
                                Spacer(modifier = Modifier.height(16.dp))
                                AnalogClockStyleSelector(
                                    selectedStyle = activeStyle.analogClockStyle,
                                    colorMode = activeStyle.analogClockColorMode,
                                    showSecondHand = activeStyle.analogClockShowSecondHand,
                                    accentColor = accentColor,
                                    onSelectStyle = { styleId ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, null, null,
                                            null, null, null, styleId, null, null, null, null,
                                        )
                                    },
                                )
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                AnalogClockColorModeSelector(
                                    selectedMode = activeStyle.analogClockColorMode,
                                    accentColor = accentColor,
                                    onSelectMode = { mode ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, null, null,
                                            null, null, null, null, mode, null, null, null,
                                        )
                                    },
                                )
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onUpdateStyle(
                                                activeTarget, null, null, null, null, null, null, null, null, null,
                                                null, null, null, null, null, !activeStyle.analogClockShowSecondHand, null, null,
                                            )
                                        }
                                        .padding(vertical = 6.dp)
                                        .testTag("analog_clock_second_hand_toggle"),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.analog_clock_show_second_hand_label),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = contentColor,
                                        )
                                        Text(
                                            text = stringResource(R.string.analog_clock_show_second_hand_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = mutedColor,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    VeilSwitch(
                                        checked = activeStyle.analogClockShowSecondHand,
                                        onCheckedChange = { checked ->
                                            onUpdateStyle(
                                                activeTarget, null, null, null, null, null, null, null, null, null,
                                                null, null, null, null, null, checked, null, null,
                                            )
                                        },
                                        wallpaperLuminance = wallpaperLuminance,
                                        isAdaptiveNightActive = isNightActive,
                                    )
                                }
                            }

                            if (isAnalogForecastClockStyle) {
                                Spacer(modifier = Modifier.height(16.dp))
                                AnalogForecastStyleSelector(
                                    selectedStyle = activeStyle.analogForecastStyle,
                                    accentColor = accentColor,
                                    isNightContrastActive = isNightActive,
                                    onSelectStyle = { styleId ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, null, null,
                                            null, null, null, null, null, null, null, styleId,
                                        )
                                    },
                                )
                                if (supportsGlassMode) {
                                    HorizontalDivider(
                                        color = hairlineColor,
                                        modifier = Modifier.padding(vertical = 14.dp),
                                    )
                                }
                            }

                            if (supportsGlassMode) {
                                if (!isAnalogForecastClockStyle) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                                WidgetBackgroundStyleSelector(
                                    selectedMode = activeStyle.backgroundMode,
                                    onSelectMode = { mode ->
                                        onUpdateStyle(
                                            activeTarget, null, mode, null, null, null, null, null, null, null,
                                            null, null, null, null, null, null, null, null,
                                        )
                                    },
                                )
                            }

                            if (isWeatherFocusWidget) {
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                WeatherFocusForecastModeSelector(
                                    selectedMode = activeStyle.weatherFocusForecastMode,
                                    accentColor = accentColor,
                                    onSelectMode = { mode ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, null, null,
                                            mode, null, null, null, null, null, null, null,
                                        )
                                    },
                                )
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onUpdateStyle(
                                                activeTarget, null, null, null, null, null, null, null, null, null,
                                                null, !activeStyle.weatherFocusShowUvPrecip, null, null, null, null, null, null,
                                            )
                                        }
                                        .padding(vertical = 6.dp)
                                        .testTag("weather_focus_uv_precip_toggle"),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.weather_focus_uv_precip_label),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = contentColor,
                                        )
                                        Text(
                                            text = stringResource(R.string.weather_focus_uv_precip_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = mutedColor,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    VeilSwitch(
                                        checked = activeStyle.weatherFocusShowUvPrecip,
                                        onCheckedChange = { checked ->
                                            onUpdateStyle(
                                                activeTarget, null, null, null, null, null, null, null, null, null,
                                                null, checked, null, null, null, null, null, null,
                                            )
                                        },
                                        wallpaperLuminance = wallpaperLuminance,
                                        isAdaptiveNightActive = isNightActive,
                                    )
                                }
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onUpdateStyle(
                                                activeTarget, null, null, null, null, null, null, null, null, null,
                                                null, null, !activeStyle.weatherFocusShowFooter, null, null, null, null, null,
                                            )
                                        }
                                        .padding(vertical = 6.dp)
                                        .testTag("weather_focus_footer_toggle"),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.weather_focus_footer_label),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = contentColor,
                                        )
                                        Text(
                                            text = stringResource(R.string.weather_focus_footer_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = mutedColor,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    VeilSwitch(
                                        checked = activeStyle.weatherFocusShowFooter,
                                        onCheckedChange = { checked ->
                                            onUpdateStyle(
                                                activeTarget, null, null, null, null, null, null, null, null, null,
                                                null, null, checked, null, null, null, null, null,
                                            )
                                        },
                                        wallpaperLuminance = wallpaperLuminance,
                                        isAdaptiveNightActive = isNightActive,
                                    )
                                }
                            }

                            if (isStackedOverlapClockStyle) {
                                Spacer(modifier = Modifier.height(16.dp))
                                ClockOverlapLayoutSelector(
                                    selectedLayout = activeStyle.clockOverlapLayout,
                                    accentColor = accentColor,
                                    onSelectLayout = { layout ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, null, layout,
                                            null, null, null, null, null, null, null, null,
                                        )
                                    },
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                ClockTimeColorModeSelector(
                                    selectedMode = activeStyle.clockTimeColorMode,
                                    accentColor = accentColor,
                                    onSelectMode = { mode ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, null, null, mode, null,
                                            null, null, null, null, null, null, null, null,
                                        )
                                    },
                                )
                            }

                            if (supportsTextAlignment) {
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                WidgetTextAlignmentSelector(
                                    selectedAlignment = activeStyle.textAlignment,
                                    accentColor = accentColor,
                                    onSelectAlignment = { alignment ->
                                        onUpdateStyle(
                                            activeTarget, null, null, null, null, null, alignment, null, null, null,
                                            null, null, null, null, null, null, null, null,
                                        )
                                    },
                                )
                            }

                            if (!isAnalogClockWidget && !isObsidianWidget) {
                                HorizontalDivider(
                                    color = hairlineColor,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSetShowWeatherCityName(!state.preferences.showWeatherCityName)
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("widget_show_city_name_toggle"),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.widget_show_city_name_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = contentColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.widget_show_city_name_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = mutedColor,
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                VeilSwitch(
                                    checked = state.preferences.showWeatherCityName,
                                    onCheckedChange = onSetShowWeatherCityName,
                                    wallpaperLuminance = wallpaperLuminance,
                                    isAdaptiveNightActive = isNightActive,
                                )
                            }

                            HorizontalDivider(
                                color = hairlineColor,
                                modifier = Modifier.padding(vertical = 14.dp),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSetShowWeatherTopScrim(!state.preferences.showWeatherTopScrim)
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("widget_show_top_scrim_toggle"),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.widget_show_top_scrim_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = contentColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.widget_show_top_scrim_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = mutedColor,
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                VeilSwitch(
                                    checked = state.preferences.showWeatherTopScrim,
                                    onCheckedChange = onSetShowWeatherTopScrim,
                                    wallpaperLuminance = wallpaperLuminance,
                                    isAdaptiveNightActive = isNightActive,
                                )
                            }
                            }
                        }

                        HorizontalDivider(color = hairlineColor)

                        Row(
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            VeilPillButton(
                                onClick = requestDismiss,
                                selected = true,
                                tier = VeilSurfaceTier.ELEVATED,
                                wallpaperLuminance = wallpaperLuminance,
                                isAdaptiveNightActive = isNightActive,
                                modifier = Modifier.testTag("widget_settings_done_btn"),
                            ) {
                                Text(stringResource(R.string.picker_done))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetBackgroundStyleSelector(
    selectedMode: String,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val options = listOf(
        Triple(
            WeatherWidgetBackgroundMode.GLASS,
            stringResource(R.string.weather_widget_bg_glass),
            Icons.Outlined.Layers,
        ),
        Triple(
            WeatherWidgetBackgroundMode.TRANSPARENT,
            stringResource(R.string.weather_widget_bg_transparent),
            Icons.Outlined.Wallpaper,
        ),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.widget_bg_style_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.widget_bg_style_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (mode, label, icon) ->
                val selected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("widget_bg_mode_$mode"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accentColor else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTextAlignmentSelector(
    selectedAlignment: String,
    accentColor: Color,
    onSelectAlignment: (String) -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val options = listOf(
        Triple(
            ClockTextAlignment.LEFT,
            stringResource(R.string.clock_alignment_left),
            Icons.AutoMirrored.Outlined.FormatAlignLeft,
        ),
        Triple(
            ClockTextAlignment.CENTER,
            stringResource(R.string.clock_alignment_center),
            Icons.Outlined.FormatAlignCenter,
        ),
        Triple(
            ClockTextAlignment.RIGHT,
            stringResource(R.string.clock_alignment_right),
            Icons.AutoMirrored.Outlined.FormatAlignRight,
        ),
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.clock_alignment_label),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (alignmentId, label, icon) ->
                val selected = selectedAlignment == alignmentId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectAlignment(alignmentId) }
                        .testTag("widget_text_alignment_$alignmentId"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accentColor else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockTimeColorModeSelector(
    selectedMode: String,
    accentColor: Color,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val options = listOf(
        Triple(
            ClockTimeColorMode.DEFAULT,
            stringResource(R.string.clock_time_color_mode_default),
            Icons.Outlined.Palette,
        ),
        Triple(
            ClockTimeColorMode.DYNAMIC,
            stringResource(R.string.clock_time_color_mode_dynamic),
            Icons.Outlined.Wallpaper,
        ),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.clock_time_color_mode_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.clock_time_color_mode_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (mode, label, icon) ->
                val selected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("clock_time_color_mode_$mode"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accentColor else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockOverlapLayoutSelector(
    selectedLayout: String,
    accentColor: Color,
    onSelectLayout: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val options = listOf(
        Triple(
            ClockOverlapLayout.HORIZONTAL,
            stringResource(R.string.clock_overlap_layout_horizontal),
            Icons.Outlined.ViewColumn,
        ),
        Triple(
            ClockOverlapLayout.VERTICAL,
            stringResource(R.string.clock_overlap_layout_vertical),
            Icons.Outlined.ViewStream,
        ),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.clock_overlap_layout_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.clock_overlap_layout_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (layout, label, icon) ->
                val selected = selectedLayout == layout
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectLayout(layout) }
                        .testTag("clock_overlap_layout_$layout"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accentColor else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherFocusForecastModeSelector(
    selectedMode: String,
    accentColor: Color,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val options = listOf(
        WeatherFocusForecastMode.OFF to stringResource(R.string.weather_focus_forecast_off),
        WeatherFocusForecastMode.THREE_DAY to stringResource(R.string.weather_focus_forecast_three_day),
        WeatherFocusForecastMode.FOUR_DAY to stringResource(R.string.weather_focus_forecast_four_day),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.weather_focus_forecast_mode_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.weather_focus_forecast_mode_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (mode, label) ->
                val selected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("weather_focus_forecast_mode_$mode"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalogClockStyleSelector(
    selectedStyle: String,
    colorMode: String,
    showSecondHand: Boolean,
    accentColor: Color,
    onSelectStyle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val options = listOf(
        AnalogClockStyleId.MINIMAL_DOTS to stringResource(R.string.analog_clock_style_minimal_dots),
        AnalogClockStyleId.OUTLINE_TICKS to stringResource(R.string.analog_clock_style_outline_ticks),
        AnalogClockStyleId.TAPERED_CLASSIC to stringResource(R.string.analog_clock_style_tapered_classic),
        AnalogClockStyleId.SLIM_MINIMAL to stringResource(R.string.analog_clock_style_slim_minimal),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.analog_clock_style_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.analog_clock_style_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        options.chunked(2).forEachIndexed { rowIndex, rowItems ->
            if (rowIndex > 0) Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rowItems.forEach { (styleId, label) ->
                    val selected = selectedStyle == styleId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accentColor.copy(alpha = 0.18f) else VeilDarkGlassDeep.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accentColor else hairlineStrongColor,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 96.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStyle(styleId) }
                            .testTag("analog_clock_style_option_$styleId"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            AnalogClockWidget(
                                styleId = styleId,
                                colorMode = colorMode,
                                showSecondHand = showSecondHand,
                                forceLightPreviewInk = true,
                                interactive = false,
                                allowLiveTick = false,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) accentColor else contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalogForecastStyleSelector(
    selectedStyle: String,
    accentColor: Color,
    isNightContrastActive: Boolean,
    onSelectStyle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val ambientTextEnabled = LocalAmbientWidgetTextEnabled.current
    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val wallpaperTintColor = LocalWallpaperTint.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val previewAmbientAccent = remember(
        ambientTextEnabled,
        accentColor,
        wallpaperPrimaryColor,
        wallpaperTintColor,
        adaptiveContrast,
    ) {
        if (ambientTextEnabled) {
            accentColor
        } else {
            val analogColors = resolveAmbientAnalogColors(
                wallpaperLuminance = 0.16f,
                wallpaperPrimaryColor = wallpaperPrimaryColor,
                wallpaperTintColor = wallpaperTintColor,
                veilAccentColor = accentColor,
                adaptive = adaptiveContrast,
                forceLightPreviewInk = true,
            )
            lerp(analogColors.ringColor, accentColor, 0.35f)
        }
    }
    val previewPrimaryInk = Color.White.copy(alpha = 0.96f)
    val previewSecondaryInk = Color.White.copy(alpha = 0.68f)
    val options = listOf(
        AnalogForecastStyleId.MINIMALIST_BATON to stringResource(R.string.analog_forecast_style_minimalist_baton),
        AnalogForecastStyleId.NEUMORPHIC_RECESSED to stringResource(R.string.analog_forecast_style_neumorphic_recessed),
        AnalogForecastStyleId.AMBIENT_RING_GAUGE to stringResource(R.string.analog_forecast_style_ambient_ring_gauge),
        AnalogForecastStyleId.DOT_MATRIX_MICRO_TICKS to stringResource(R.string.analog_forecast_style_dot_matrix),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.analog_forecast_style_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.analog_forecast_style_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        options.chunked(2).forEachIndexed { rowIndex, rowItems ->
            if (rowIndex > 0) Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                rowItems.forEach { (styleId, label) ->
                    val selected = selectedStyle == styleId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accentColor.copy(alpha = 0.18f) else VeilDarkGlassDeep.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accentColor else hairlineStrongColor,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 104.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStyle(styleId) }
                            .testTag("analog_forecast_style_option_$styleId"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            AnalogForecastClockDial(
                                dialStyle = styleId,
                                primaryInkColor = previewPrimaryInk,
                                secondaryInkColor = previewSecondaryInk,
                                ambientAccentColor = previewAmbientAccent,
                                isNightContrastActive = isNightContrastActive,
                                animateSeconds = false,
                                fixedPreviewTime = true,
                                modifier = Modifier.size(56.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) accentColor else contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalogClockColorModeSelector(
    selectedMode: String,
    accentColor: Color,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val options = listOf(
        Triple(
            AnalogClockColorMode.AUTO,
            stringResource(R.string.analog_clock_color_mode_auto),
            Icons.Outlined.AccessTime,
        ),
        Triple(
            AnalogClockColorMode.DYNAMIC,
            stringResource(R.string.analog_clock_color_mode_dynamic),
            Icons.Outlined.Palette,
        ),
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.analog_clock_color_mode_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.analog_clock_color_mode_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { (mode, label, icon) ->
                val selected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accentColor else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectMode(mode) }
                        .testTag("analog_clock_color_mode_$mode"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) accentColor else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accentColor else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ObsidianModuleSelector(
    targetKey: Any,
    enabledModules: List<ObsidianModuleType>,
    accentColor: Color,
    onPreviewOrderChanged: (List<ObsidianModuleType>?) -> Unit,
    onModulesChanged: (List<ObsidianModuleType>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.06f)
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rowSpacing = 8.dp
    val rowSpacingPx = with(density) { rowSpacing.toPx() }
    val defaultRowHeightPx = with(density) { 52.dp.toPx() }

    val initialRowOrder = remember(targetKey) {
        val enabledDistinct = enabledModules.distinct()
        enabledDistinct + ObsidianModuleType.entries.filterNot { it in enabledDistinct }
    }
    var rowOrder by remember(targetKey) { mutableStateOf(initialRowOrder) }
    var draggingModule by remember(targetKey) { mutableStateOf<ObsidianModuleType?>(null) }
    var dragStartSlotTopPx by remember(targetKey) { mutableFloatStateOf(0f) }
    var dragDesiredTopPx by remember(targetKey) { mutableFloatStateOf(0f) }
    val rowHeightsPx = remember(targetKey) { mutableStateMapOf<ObsidianModuleType, Int>() }
    val settleStartTopPx = remember(targetKey) { mutableStateMapOf<ObsidianModuleType, Float>() }

    val enabledDistinct = remember(enabledModules) { enabledModules.distinct() }
    val enabledSet = remember(enabledDistinct) { enabledDistinct.toSet() }

    LaunchedEffect(enabledDistinct, draggingModule) {
        if (draggingModule == null) {
            val currentEnabledInOrder = rowOrder.filter { it in enabledSet }
            if (currentEnabledInOrder != enabledDistinct) {
                val disabledRemainder = rowOrder.filterNot { it in enabledSet }
                rowOrder = enabledDistinct + disabledRemainder
            }
        }
    }

    val latestRowOrder by rememberUpdatedState(rowOrder)
    val latestEnabledDistinct by rememberUpdatedState(enabledDistinct)
    val latestEnabledSet by rememberUpdatedState(enabledSet)
    val latestOnModulesChanged by rememberUpdatedState(onModulesChanged)
    val latestOnPreviewOrderChanged by rememberUpdatedState(onPreviewOrderChanged)

    fun heightPxOf(module: ObsidianModuleType): Float =
        rowHeightsPx[module]?.toFloat() ?: defaultRowHeightPx

    fun slotTopPxOf(order: List<ObsidianModuleType>, target: ObsidianModuleType): Float {
        var top = 0f
        for (item in order) {
            if (item == target) break
            top += heightPxOf(item) + rowSpacingPx
        }
        return top
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.obsidian_settings_modules_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.obsidian_settings_modules_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(rowSpacing)) {
            rowOrder.forEachIndexed { index, module ->
                key(module) {
                    val label = stringResource(
                        when (module) {
                            ObsidianModuleType.CALENDAR -> R.string.obsidian_module_calendar
                            ObsidianModuleType.WEATHER -> R.string.obsidian_module_weather
                            ObsidianModuleType.CLOCK -> R.string.obsidian_module_clock
                        },
                    )
                    val icon = when (module) {
                        ObsidianModuleType.CALENDAR -> Icons.Outlined.CalendarMonth
                        ObsidianModuleType.WEATHER -> Icons.Outlined.Cloud
                        ObsidianModuleType.CLOCK -> Icons.Outlined.AccessTime
                    }
                    val reorderCd = stringResource(R.string.obsidian_cd_reorder_module, label)
                    val checked = module in enabledSet
                    val isLastEnabled = checked && enabledDistinct.size <= 1
                    val isDragging = draggingModule == module

                    val targetSlotTopPx = slotTopPxOf(rowOrder, module)
                    val previousSlotTop = remember(module) { mutableFloatStateOf(targetSlotTopPx) }
                    val swapOffsetY = remember(module) { Animatable(0f) }

                    LaunchedEffect(index, isDragging) {
                        if (isDragging) return@LaunchedEffect
                        val pendingSettleTop = settleStartTopPx.remove(module)
                        val newTop = slotTopPxOf(latestRowOrder, module)
                        val fromTop = pendingSettleTop ?: previousSlotTop.floatValue
                        if (abs(fromTop - newTop) > 1f) {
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
                        if (!isDragging && !swapOffsetY.isRunning && !settleStartTopPx.containsKey(module)) {
                            previousSlotTop.floatValue = targetSlotTopPx
                        }
                    }

                    val dragTranslationY = if (isDragging) {
                        dragDesiredTopPx - targetSlotTopPx
                    } else {
                        swapOffsetY.value
                    }
                    val dragScale by animateFloatAsState(
                        targetValue = if (isDragging) 1.025f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "obsidian_module_row_scale_${module.name}",
                    )
                    val dragElevation by animateDpAsState(
                        targetValue = if (isDragging) 10.dp else 0.dp,
                        animationSpec = tween(durationMillis = 140),
                        label = "obsidian_module_row_elevation_${module.name}",
                    )
                    val handleTint by animateColorAsState(
                        targetValue = when {
                            isDragging -> accentColor
                            checked -> mutedColor.copy(alpha = 0.85f)
                            else -> mutedColor.copy(alpha = 0.55f)
                        },
                        animationSpec = tween(durationMillis = 140),
                        label = "obsidian_module_handle_tint_${module.name}",
                    )
                    val containerColor by animateColorAsState(
                        targetValue = when {
                            isDragging && checked -> accentColor.copy(alpha = 0.24f)
                            isDragging -> contentColor.copy(alpha = 0.14f)
                            checked -> accentColor.copy(alpha = 0.14f)
                            else -> containerTintColor
                        },
                        animationSpec = tween(durationMillis = 140),
                        label = "obsidian_module_row_bg_${module.name}",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = when {
                            isDragging -> accentColor
                            checked -> accentColor.copy(alpha = 0.85f)
                            else -> hairlineStrongColor
                        },
                        animationSpec = tween(durationMillis = 140),
                        label = "obsidian_module_row_border_${module.name}",
                    )

                    val toggleModule: () -> Unit = {
                        if (!isLastEnabled) {
                            val nextEnabledSet = if (checked) {
                                enabledSet - module
                            } else {
                                enabledSet + module
                            }
                            val next = rowOrder.filter { it in nextEnabledSet }
                            if (next.isNotEmpty()) {
                                onModulesChanged(next)
                            }
                        }
                    }

                    val rowShape = RoundedCornerShape(12.dp)
                    val dragElevationPx = with(density) { dragElevation.toPx() }
                    Surface(
                        shape = rowShape,
                        color = containerColor,
                        border = BorderStroke(
                            width = if (isDragging) 1.75.dp else if (checked) 1.5.dp else 1.dp,
                            color = borderColor,
                        ),
                        modifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .onSizeChanged { sz ->
                                if (sz.height > 0) {
                                    rowHeightsPx[module] = sz.height
                                }
                            }
                            .graphicsLayer {
                                scaleX = dragScale
                                scaleY = dragScale
                                translationY = dragTranslationY
                                shadowElevation = dragElevationPx
                                shape = rowShape
                                clip = false
                            }
                            .clip(rowShape)
                            .clickable(
                                enabled = !isLastEnabled && draggingModule == null,
                                role = Role.Checkbox,
                                onClick = toggleModule,
                            )
                            .testTag("obsidian_module_checkbox_${module.name}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 10.dp, top = 2.dp, bottom = 2.dp),
                        ) {
                            var handleCoords by remember(module) { mutableStateOf<LayoutCoordinates?>(null) }
                            val latestHandleCoords by rememberUpdatedState(handleCoords)

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .semantics {
                                        contentDescription = reorderCd
                                    }
                                    .testTag("obsidian_module_drag_handle_${module.name}")
                                    .onGloballyPositioned { coords -> handleCoords = coords }
                                    .pointerInput(module, targetKey, rowSpacingPx) {
                                        fun toRoot(localPos: Offset): Offset =
                                            latestHandleCoords?.takeIf { it.isAttached }?.localToRoot(localPos)
                                                ?: localPos

                                        awaitEachGesture {
                                            val down = awaitFirstDown(
                                                requireUnconsumed = false,
                                                pass = PointerEventPass.Initial,
                                            )
                                            down.consume()
                                            val startRootY = toRoot(down.position).y
                                            val initialOrder = latestRowOrder
                                            val startTop = slotTopPxOf(initialOrder, module)

                                            dragStartSlotTopPx = startTop
                                            dragDesiredTopPx = startTop
                                            draggingModule = module
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                            var lastPointerId = down.id
                                            try {
                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                                    val change = event.changes.firstOrNull { it.id == lastPointerId }
                                                        ?: event.changes.firstOrNull()
                                                        ?: break
                                                    lastPointerId = change.id
                                                    event.changes.forEach { it.consume() }
                                                    if (!change.pressed) break

                                                    val currentRootY = toRoot(change.position).y
                                                    val rawDeltaY = currentRootY - startRootY
                                                    val orderNow = latestRowOrder
                                                    val activeHeight = heightPxOf(module)
                                                    val totalHeight = orderNow.sumOf { heightPxOf(it).toDouble() }.toFloat() +
                                                        rowSpacingPx * (orderNow.size - 1).coerceAtLeast(0)
                                                    val maxTop = (totalHeight - activeHeight).coerceAtLeast(0f)
                                                    val desiredTop = (dragStartSlotTopPx + rawDeltaY).coerceIn(0f, maxTop)
                                                    dragDesiredTopPx = desiredTop

                                                    val mutableOrder = orderNow.toMutableList()
                                                    var curIdx = mutableOrder.indexOf(module)
                                                    var swapped = false
                                                    if (curIdx >= 0) {
                                                        while (curIdx > 0) {
                                                            val prevModule = mutableOrder[curIdx - 1]
                                                            val prevTop = slotTopPxOf(mutableOrder, prevModule)
                                                            val prevMid = prevTop + heightPxOf(prevModule) * 0.5f
                                                            if (desiredTop < prevMid) {
                                                                mutableOrder[curIdx] = prevModule
                                                                mutableOrder[curIdx - 1] = module
                                                                curIdx -= 1
                                                                swapped = true
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                        while (curIdx < mutableOrder.lastIndex) {
                                                            val nextModule = mutableOrder[curIdx + 1]
                                                            val nextTop = slotTopPxOf(mutableOrder, nextModule)
                                                            val nextMid = nextTop + heightPxOf(nextModule) * 0.5f
                                                            if (desiredTop + activeHeight > nextMid) {
                                                                mutableOrder[curIdx] = nextModule
                                                                mutableOrder[curIdx + 1] = module
                                                                curIdx += 1
                                                                swapped = true
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                    }

                                                    if (swapped) {
                                                        rowOrder = mutableOrder
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val previewOrder = mutableOrder.filter { it in latestEnabledSet }
                                                        if (previewOrder.isNotEmpty()) {
                                                            latestOnPreviewOrderChanged(previewOrder)
                                                        }
                                                    }
                                                }
                                            } finally {
                                                val finalOrder = latestRowOrder
                                                settleStartTopPx[module] = dragDesiredTopPx
                                                draggingModule = null
                                                val nextEnabled = finalOrder.filter { it in latestEnabledSet }
                                                if (nextEnabled.isNotEmpty() && nextEnabled != latestEnabledDistinct) {
                                                    latestOnModulesChanged(nextEnabled)
                                                } else {
                                                    latestOnPreviewOrderChanged(null)
                                                }
                                            }
                                        }
                                    },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = null,
                                    tint = handleTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (checked) accentColor else mutedColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Checkbox(
                                checked = checked,
                                enabled = !isLastEnabled,
                                onCheckedChange = { toggleModule() },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = accentColor,
                                    uncheckedColor = mutedColor,
                                    checkmarkColor = contentColor,
                                    disabledCheckedColor = accentColor.copy(alpha = 0.55f),
                                ),
                            )
                        }
                    }
                }
            }
        }
        if (enabledDistinct.size <= 1) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.obsidian_settings_modules_min_hint),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
    }
}

@Composable
private fun ObsidianThemeStyleSection(
    globalStyle: ObsidianGlobalStyle,
    onAccentColorArgbChange: (Long) -> Unit,
    onSurfaceModeChange: (ObsidianSurfaceMode) -> Unit,
    onCustomDarknessAlphaChange: (Float) -> Unit,
    onFontModeChange: (ObsidianFontMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineColor = contentColor.copy(alpha = 0.14f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val accentArgb = remember(globalStyle.accentColor) {
        globalStyle.accentColor.toArgb().toLong() and 0xFFFFFFFFL
    }
    val isDefaultAccent = accentArgb == ObsidianWidgetDefaults.DEFAULT_ACCENT_COLOR_ARGB
    val uiAccent = globalStyle.accentColor

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("obsidian_theme_style_section"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = null,
                tint = uiAccent,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.obsidian_settings_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                )
                Text(
                    text = stringResource(R.string.obsidian_settings_section_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        UnifiedColorScaleControl(
            label = stringResource(R.string.obsidian_settings_accent_label),
            subtitle = stringResource(R.string.obsidian_settings_accent_desc),
            selectedArgb = accentArgb,
            defaultLabel = stringResource(R.string.obsidian_settings_accent_default),
            isDefaultSelected = isDefaultAccent,
            onSelectArgb = { nextArgb ->
                onAccentColorArgbChange(nextArgb ?: ObsidianWidgetDefaults.DEFAULT_ACCENT_COLOR_ARGB)
            },
            defaultTestTag = "obsidian_accent_default_btn",
            scaleTestTag = "obsidian_accent_color_scale",
            hexInputTestTag = "obsidian_accent_hex_input",
        )

        HorizontalDivider(
            color = hairlineColor,
            modifier = Modifier.padding(vertical = 14.dp),
        )

        Text(
            text = stringResource(R.string.obsidian_settings_surface_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.obsidian_settings_surface_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        val surfaceOptions = listOf(
            Triple(
                ObsidianSurfaceMode.CUSTOM_DARKNESS,
                stringResource(R.string.obsidian_settings_surface_custom),
                Icons.Outlined.Layers,
            ),
            Triple(
                ObsidianSurfaceMode.FOLLOW_THEME_AMBIENT,
                stringResource(R.string.obsidian_settings_surface_follow_theme),
                Icons.Outlined.Wallpaper,
            ),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            surfaceOptions.forEach { (mode, label, icon) ->
                val selected = globalStyle.surfaceMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) uiAccent.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) uiAccent else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSurfaceModeChange(mode) }
                        .testTag("obsidian_surface_mode_${mode.name}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) uiAccent else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) uiAccent else contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = globalStyle.surfaceMode == ObsidianSurfaceMode.CUSTOM_DARKNESS,
            enter = fadeIn(tween(180)) + expandVertically(tween(180)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                val darknessPercent = (globalStyle.customDarknessAlpha.coerceIn(0f, 1f) * 100f).roundToInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.obsidian_settings_darkness_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.obsidian_settings_darkness_percent, darknessPercent),
                        style = MaterialTheme.typography.labelMedium,
                        color = uiAccent,
                    )
                }
                Slider(
                    value = globalStyle.customDarknessAlpha.coerceIn(0f, 1f),
                    onValueChange = onCustomDarknessAlphaChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = uiAccent,
                        activeTrackColor = uiAccent,
                        inactiveTrackColor = hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obsidian_custom_darkness_slider"),
                )
            }
        }

        HorizontalDivider(
            color = hairlineColor,
            modifier = Modifier.padding(vertical = 14.dp),
        )

        Text(
            text = stringResource(R.string.obsidian_settings_font_label),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.obsidian_settings_font_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        val fontOptions = listOf(
            Triple(
                ObsidianFontMode.THEME,
                stringResource(R.string.obsidian_settings_font_theme),
                Icons.Outlined.Palette,
            ),
            Triple(
                ObsidianFontMode.EXTRA_LIGHT,
                stringResource(R.string.obsidian_settings_font_extra_light),
                Icons.Outlined.TextFields,
            ),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            fontOptions.forEach { (mode, label, icon) ->
                val selected = globalStyle.fontMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) uiAccent.copy(alpha = 0.20f) else containerTintColor,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) uiAccent else hairlineStrongColor,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onFontModeChange(mode) }
                        .testTag("obsidian_font_mode_${mode.name}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) uiAccent else mutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) uiAccent else contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

