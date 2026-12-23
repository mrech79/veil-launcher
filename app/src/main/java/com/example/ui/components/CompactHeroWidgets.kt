package com.example.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClockWidgetDefaults
import com.example.model.WeatherFocusForecastMode
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveAccentFontWeight
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun lerpCompactHeroAlpha(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

@Composable
private fun rememberTimeWithMeridiem(timeText: String): String {
    val context = LocalContext.current
    val is24Hour = remember(context, timeText) { DateFormat.is24HourFormat(context) }
    val locale = Locale.getDefault()
    return remember(timeText, is24Hour, locale) {
        val trimmed = timeText.trim()
        if (is24Hour || trimmed.isEmpty()) {
            trimmed
        } else if (trimmed.contains("AM", ignoreCase = true) || trimmed.contains("PM", ignoreCase = true)) {
            trimmed
        } else {
            val period = SimpleDateFormat("a", locale).format(Date())
            "$trimmed $period"
        }
    }
}

@Composable
private fun CompactHeroWidgetSurface(
    scale: Float,
    glassOpacity: Float,
    backgroundMode: String,
    compact: Boolean,
    forceDarkPreviewCard: Boolean,
    cardActionDescription: String,
    testTag: String,
    onClick: () -> Unit,
    interactive: Boolean = true,
    assignedHeightDp: Dp? = null,
    wrapWidth: Boolean = false,
    baselineWidthDp: Float = 248f,
    baselineHeightDp: Float = 130f,
    minGeometryScale: Float = 0.40f,
    maxGeometryScale: Float = 3.0f,
    modifier: Modifier = Modifier,
    content: @Composable (
        tokens: VeilWidgetAdaptiveTokens,
        isTight: Boolean,
        safeScale: Float,
        hasExactAssignedHeight: Boolean,
        maxWidth: Dp,
    ) -> Unit,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val safeScale = scale.coerceIn(0.55f, 1.35f)

    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    val widgetVisuals = remember(
        veilTheme,
        inheritTheme,
        adaptiveContrast.wallpaperLuminance,
        isNightMode,
    ) {
        if (inheritTheme) {
            resolveVeilSurfaceVisuals(
                theme = veilTheme,
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.CLOCK_WIDGETS,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = isNightMode,
            )
        } else {
            null
        }
    }

    val glassFraction = glassOpacity.coerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )
    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val frostedBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF04070D), wallpaperTint, 0.10f)
        } else {
            lerp(Color(0xFF080D16), wallpaperTint, 0.16f)
        }
    }
    val glassTopColor by animateColorAsState(
        targetValue = frostedBase.copy(
            alpha = if (isNightMode) {
                lerpCompactHeroAlpha(0.42f, 0.94f, glassFraction)
            } else {
                lerpCompactHeroAlpha(0.24f, 0.92f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_hero_glass_top",
    )
    val glassBottomColor by animateColorAsState(
        targetValue = frostedBase.copy(
            alpha = if (isNightMode) {
                lerpCompactHeroAlpha(0.48f, 0.96f, glassFraction)
            } else {
                lerpCompactHeroAlpha(0.28f, 0.95f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_hero_glass_bottom",
    )

    val lacksCardBacking = isTransparent ||
        (inheritTheme && widgetVisuals != null && widgetVisuals.baseColor.alpha < 0.14f && widgetVisuals.scrimColor.alpha < 0.10f)
    val tokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = widgetBoundsInRoot,
        isTransparent = lacksCardBacking && !compact,
        cardContentColor = widgetVisuals?.effectiveContentColor,
        forceLightPreviewInk = forceDarkPreviewCard,
        adaptive = adaptiveContrast,
    )

    val cardCorner = if (compact) 16.dp else (22f * safeScale).dp
    val cardShape = RoundedCornerShape(cardCorner)
    val cardBorderColor = if (isNightMode) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.28f)
    val cardSurfaceModifier = when {
        isTransparent -> Modifier.background(Color.Transparent)
        inheritTheme -> Modifier.veilSurface(
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.CLOCK_WIDGETS,
            shape = cardShape,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = isNightMode,
        )
        else -> {
            val glassBrush = Brush.verticalGradient(colors = listOf(glassTopColor, glassBottomColor))
            Modifier
                .clip(cardShape)
                .background(glassBrush)
                .border(width = 1.dp, color = cardBorderColor, shape = cardShape)
                .drawBehind {
                    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f) return@drawBehind
                    val insetPx = (cardCorner.toPx() * 0.45f).coerceAtMost(size.width * 0.45f)
                    drawLine(
                        color = Color.White.copy(alpha = if (isNightMode) 0.14f else 0.34f),
                        start = Offset(insetPx, 1.dp.toPx()),
                        end = Offset((size.width - insetPx).coerceAtLeast(insetPx), 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
        }
    }

    val safeAssignedHeightDp = assignedHeightDp?.takeIf { it.value.isFinite() && it.value >= 1f }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (wrapWidth) Modifier.wrapContentWidth() else Modifier.fillMaxWidth())
            .then(if (safeAssignedHeightDp != null) Modifier.height(safeAssignedHeightDp) else Modifier)
            .onGloballyPositioned { coords ->
                widgetBoundsInRoot = coords.boundsInRoot()
            }
            .then(cardSurfaceModifier)
            .then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { contentDescription = cardActionDescription }
            .testTag(testTag),
    ) {
        val isTight = compact
        val safeMaxWidth = if (constraints.hasBoundedWidth && maxWidth.value.isFinite()) {
            maxWidth.coerceAtLeast(1.dp)
        } else {
            baselineWidthDp.safePositiveDp(min = 80f, max = 600f)
        }
        val hasExactAssignedHeight = safeAssignedHeightDp != null ||
            (constraints.hasBoundedHeight && constraints.minHeight == constraints.maxHeight && constraints.maxHeight > 0)
        val hasBoundedHeight = safeAssignedHeightDp != null ||
            (constraints.hasBoundedHeight && maxHeight.value.isFinite() && maxHeight.value >= 1f)
        val responsiveScale = if (compact) {
            safeScale.safeWidgetScale(default = 0.9f, min = 0.40f, max = 1.50f)
        } else {
            computeResponsiveWidgetScale(
                maxWidth = safeMaxWidth,
                maxHeight = safeAssignedHeightDp ?: maxHeight,
                hasBoundedHeight = hasBoundedHeight,
                baselineWidthDp = baselineWidthDp,
                baselineHeightDp = baselineHeightDp,
                userFontScale = scale,
                minGeometryScale = minGeometryScale,
                maxGeometryScale = maxGeometryScale,
            )
        }
        content(tokens, isTight, responsiveScale, hasExactAssignedHeight, safeMaxWidth)
    }
}

@Composable
private fun CompactBatteryInlineSegment(
    batteryPercent: Int,
    isCharging: Boolean,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    tokens: VeilWidgetAdaptiveTokens,
) {
    val globalWeight = LocalGlobalFontWeight.current
    val labelTint = tokens.secondaryColor
    val safeSp = fontSizeSp.safeCoerceIn(6f, 48f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        VeilVerticalBatteryIcon(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            iconSize = (safeSp * 1.18f).safePositiveDp(min = 8f, max = 56f),
            outlineColor = labelTint,
            adaptiveAccentColor = tokens.adaptiveAccentColor,
            backgroundLuminance = tokens.sampledWallpaperLuminance,
            dropShadowEnabled = tokens.isTransparentBacked,
            shadowColor = tokens.accentDropShadowColor,
        )
        Spacer(modifier = Modifier.width((safeSp * 0.22f).safePositiveDp(min = 1f, max = 14f)))
        Text(
            text = "$batteryPercent%",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = fontFamily,
                fontWeight = resolveSmartDesktopFontWeight(labelTint, FontWeight.SemiBold, globalWeight),
                fontSize = safeSp.sp,
                lineHeight = (safeSp * 1.2f).sp,
                shadow = tokens.secondaryTextShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = labelTint,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CompactDotDivider(
    fontFamily: FontFamily,
    fontSizeSp: Float,
    tokens: VeilWidgetAdaptiveTokens,
) {
    val globalWeight = LocalGlobalFontWeight.current
    val safeSp = fontSizeSp.safeCoerceIn(6f, 48f)
    Text(
        text = " • ",
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = fontFamily,
            fontWeight = resolveSmartDesktopFontWeight(tokens.mutedColor, FontWeight.Medium, globalWeight),
            fontSize = safeSp.sp,
            lineHeight = (safeSp * 1.2f).sp,
            shadow = tokens.mutedTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
        color = tokens.mutedColor,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun CompactWeatherBottomBar(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    showCityName: Boolean = false,
    secondaryFont: FontFamily,
    fontSizeSp: Float,
    iconSize: Dp,
    tokens: VeilWidgetAdaptiveTokens,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    testTag: String,
    interactive: Boolean = true,
) {
    val globalWeight = LocalGlobalFontWeight.current
    val isNightOverride = tokens.isNightOverrideActive
    val safeSp = fontSizeSp.safeCoerceIn(6f, 48f)
    val safeIconSize = iconSize.safePositive(minDp = 8.dp, maxDp = 72.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .wrapContentWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        when (weatherState) {
                            is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                            else -> onOpenWeatherApp()
                        }
                    }
                } else {
                    Modifier
                },
            )
            .padding(vertical = 2.dp)
            .testTag(testTag),
    ) {
        when (weatherState) {
            is WeatherState.Loaded -> {
                val tempStr = formatCompactDegree(weatherState.temperatureC, useFahrenheit, includeUnit = false)
                val todayForecast = weatherState.dailyForecasts.firstOrNull()
                val highStr = formatCompactDegree(
                    todayForecast?.temperatureMaxC ?: weatherState.temperatureC,
                    useFahrenheit,
                    includeUnit = false,
                )
                val lowStr = formatCompactDegree(
                    todayForecast?.temperatureMinC ?: weatherState.temperatureC,
                    useFahrenheit,
                    includeUnit = false,
                )
                val city = weatherState.cityName?.trim()?.takeIf { it.isNotEmpty() }
                val primaryConditionText = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.Bold, globalWeight),
                            color = tokens.primaryColor,
                            shadow = tokens.primaryTextShadow,
                        ),
                    ) {
                        append(tempStr)
                    }
                    withStyle(
                        SpanStyle(
                            fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.SemiBold, globalWeight),
                            color = tokens.primaryColor,
                            shadow = tokens.primaryTextShadow,
                        ),
                    ) {
                        append(" ${weatherState.summary}")
                    }
                    if (showCityName && city != null) {
                        withStyle(
                            SpanStyle(
                                fontWeight = resolveSmartDesktopFontWeight(tokens.mutedColor, FontWeight.Medium, globalWeight),
                                color = tokens.mutedColor,
                                shadow = tokens.mutedTextShadow,
                            ),
                        ) {
                            append(" • ")
                        }
                        withStyle(
                            SpanStyle(
                                fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.Medium, globalWeight),
                                color = tokens.secondaryColor,
                                shadow = tokens.secondaryTextShadow,
                            ),
                        ) {
                            append(city)
                        }
                    }
                }
                val highLowLabel = stringResource(R.string.weather_high_low_compact, highStr, lowStr)

                VeilShadowedWeatherArtwork(
                    weatherCode = weatherState.weatherCode,
                    isDay = weatherState.isDay && !isNightOverride,
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.weatherArtworkShadowColor,
                    blurRadius = 4.5.dp,
                    modifier = Modifier.size(safeIconSize),
                )
                Spacer(modifier = Modifier.width((safeSp * 0.5f).safePositiveDp(min = 2f, max = 20f)))
                Text(
                    text = primaryConditionText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontSize = safeSp.sp,
                        lineHeight = (safeSp * 1.24f).sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                CompactDotDivider(
                    fontFamily = secondaryFont,
                    fontSizeSp = safeSp,
                    tokens = tokens,
                )
                Text(
                    text = highLowLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.SemiBold, globalWeight),
                        fontSize = safeSp.sp,
                        lineHeight = (safeSp * 1.24f).sp,
                        shadow = tokens.secondaryTextShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = tokens.secondaryColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            WeatherState.NeedsPermission -> {
                VeilAdaptiveIcon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = stringResource(R.string.cd_weather_icon),
                    tint = tokens.adaptiveAccentColor,
                    iconSize = (safeSp * 1.25f).safePositiveDp(min = 9f, max = 48f),
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.accentDropShadowColor,
                )
                Spacer(modifier = Modifier.width((safeSp * 0.35f).safePositiveDp(min = 2f, max = 16f)))
                Text(
                    text = stringResource(R.string.weather_tap_enable),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveAdaptiveAccentFontWeight(FontWeight.SemiBold, globalWeight = globalWeight),
                        fontSize = safeSp.sp,
                        shadow = tokens.accentTextShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = tokens.adaptiveAccentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            WeatherState.Loading, WeatherState.Unavailable -> {
                Text(
                    text = stringResource(
                        if (weatherState == WeatherState.Loading) {
                            R.string.weather_loading
                        } else {
                            R.string.weather_unavailable
                        },
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.Medium, globalWeight),
                        fontSize = safeSp.sp,
                        shadow = tokens.secondaryTextShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = tokens.secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 1. Unified Weather Focus widget:
 * - Forecast Mode: Off (compact current weather), 3-Day (side-by-side), or 4-Day (stacked).
 * - Optional UV & Precipitation row directly below the ↑ H / ↓ L line.
 * - Optional bottom status row ("Tue, Dec 22 • 3:18 PM • [battery] 49%") with divider; when hidden,
 *   the divider and its vertical spacing are completely omitted.
 */
@Composable
fun CompactWeatherHeroWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    shortDateText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    showCityName: Boolean = false,
    forecastMode: String = WeatherFocusForecastMode.OFF,
    showUvPrecip: Boolean = false,
    showFooter: Boolean = true,
    assignedHeightDp: Dp? = null,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val resolvedForecastMode = WeatherFocusForecastMode.normalize(forecastMode)
    val timeWithPeriod = rememberTimeWithMeridiem(timeText)
    val loaded = weatherState as? WeatherState.Loaded
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val highStr = (todayForecast?.temperatureMaxC ?: loaded?.temperatureC)?.let {
        formatCompactDegree(it, useFahrenheit, includeUnit = false)
    } ?: "--°"
    val lowStr = (todayForecast?.temperatureMinC ?: loaded?.temperatureC)?.let {
        formatCompactDegree(it, useFahrenheit, includeUnit = false)
    } ?: "--°"
    val currentTempStr = loaded?.let {
        formatCompactDegree(it.temperatureC, useFahrenheit, includeUnit = false)
    } ?: "--°"

    val conditionLabel = when (weatherState) {
        is WeatherState.Loaded -> weatherState.summary
        WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
        WeatherState.Loading -> stringResource(R.string.weather_loading)
        WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
    }
    val cityLabel = loaded?.cityName?.trim()?.takeIf { it.isNotEmpty() }
    val statusDateLabel = remember(weekdayShortText, shortDateText, dateText) {
        when {
            weekdayShortText.isNotBlank() && shortDateText.isNotBlank() -> "$weekdayShortText, $shortDateText"
            dateText.isNotBlank() -> dateText
            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
        }
    }
    val cardActionDescription = when (weatherState) {
        is WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
        else -> stringResource(R.string.widget_builtin_weather_focus)
    }

    val isCompactOffMode = resolvedForecastMode == WeatherFocusForecastMode.OFF
    val isTransparentBackground = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val uvExtraHeight = if (showUvPrecip) 18f else 0f
    val baselineWidthDp = when (resolvedForecastMode) {
        WeatherFocusForecastMode.THREE_DAY -> 308f
        WeatherFocusForecastMode.FOUR_DAY -> 292f
        else -> if (showFooter) 172f else 138f
    }
    val baselineHeightDp = when (resolvedForecastMode) {
        WeatherFocusForecastMode.THREE_DAY -> (if (showFooter) 152f else 120f) + uvExtraHeight
        WeatherFocusForecastMode.FOUR_DAY -> (if (showFooter) 236f else 204f) + uvExtraHeight
        else -> (if (showFooter) 136f else 104f) + uvExtraHeight
    }

    CompactHeroWidgetSurface(
        scale = scale,
        glassOpacity = glassOpacity,
        backgroundMode = backgroundMode,
        compact = compact,
        forceDarkPreviewCard = forceDarkPreviewCard,
        cardActionDescription = cardActionDescription,
        testTag = "compact_weather_hero_widget",
        onClick = {
            when (weatherState) {
                is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                else -> onOpenWeatherApp()
            }
        },
        interactive = interactive,
        assignedHeightDp = assignedHeightDp,
        wrapWidth = isCompactOffMode,
        baselineWidthDp = baselineWidthDp,
        baselineHeightDp = baselineHeightDp,
        modifier = modifier,
    ) { tokens, isTight, safeScale, hasExactAssignedHeight, _ ->
        val globalWeight = LocalGlobalFontWeight.current
        val boundedScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
        val padScale = boundedScale.safeCoerceIn(0.66f, 1.32f)
        val outerHPad = if (isTransparentBackground) {
            if (isCompactOffMode) 0.dp else (2f * padScale).dp
        } else {
            when (resolvedForecastMode) {
                WeatherFocusForecastMode.THREE_DAY -> if (isTight) (10f * padScale).dp else (12f * padScale).dp
                WeatherFocusForecastMode.FOUR_DAY -> if (isTight) (10f * padScale).dp else (14f * padScale).dp
                else -> if (isTight) (8f * padScale).dp else (10f * padScale).dp
            }
        }
        val outerVPad = if (isTransparentBackground) {
            if (isCompactOffMode) (2f * padScale).dp else (4f * padScale).dp
        } else {
            when (resolvedForecastMode) {
                WeatherFocusForecastMode.THREE_DAY -> if (isTight) (6f * padScale).dp else (9f * padScale).dp
                WeatherFocusForecastMode.FOUR_DAY -> if (isTight) (10f * padScale).dp else (12f * padScale).dp
                else -> if (isTight) (8f * padScale).dp else (9f * padScale).dp
            }
        }
        val heroTempSp = ((if (isTight) 40f else 46f) * boundedScale).safeCoerceIn(12f, 150f)
        val conditionSp = ((if (isTight) 12.5f else 14.5f) * boundedScale).safeCoerceIn(7f, 48f)
        val highLowSp = ((if (isTight) 11.5f else 13f) * boundedScale).safeCoerceIn(7f, 44f)
        val uvPrecipSp = ((if (isTight) 11f else 12f) * boundedScale).safeCoerceIn(6.5f, 40f)
        val statusSp = if (isCompactOffMode) {
            ((if (isTight) 9.5f else 10.5f) * boundedScale).safeCoerceIn(6.5f, 36f)
        } else {
            ((if (isTight) 9.5f else 12f) * boundedScale).safeCoerceIn(6.5f, 40f)
        }
        val tempIconGap = (9f * padScale).safePositiveDp(min = 8f, max = 10f)
        val heroIconSize = if (isTight) {
            (40f * boundedScale.safeCoerceIn(0.75f, 1.20f)).safePositiveDp(min = 34f, max = 54f)
        } else {
            (46f * boundedScale.safeCoerceIn(0.40f, 3.0f)).safePositiveDp(min = 16f, max = 148f)
        }

        val conditionLocationAnnotated = remember(
            conditionLabel,
            cityLabel,
            showCityName,
            tokens.primaryColor,
            tokens.secondaryColor,
            tokens.mutedColor,
            tokens.primaryTextShadow,
            tokens.secondaryTextShadow,
            tokens.mutedTextShadow,
            globalWeight,
        ) {
            buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.SemiBold, globalWeight),
                        color = tokens.primaryColor,
                        shadow = tokens.primaryTextShadow,
                    ),
                ) {
                    append(conditionLabel)
                }
                if (showCityName && cityLabel != null) {
                    withStyle(
                        SpanStyle(
                            fontWeight = resolveSmartDesktopFontWeight(tokens.mutedColor, FontWeight.Medium, globalWeight),
                            color = tokens.mutedColor,
                            shadow = tokens.mutedTextShadow,
                        ),
                    ) {
                        append(" • ")
                    }
                    withStyle(
                        SpanStyle(
                            fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.Medium, globalWeight),
                            color = tokens.secondaryColor,
                            shadow = tokens.secondaryTextShadow,
                        ),
                    ) {
                        append(cityLabel)
                    }
                }
            }
        }

        val outerColumnHeightModifier = when {
            resolvedForecastMode == WeatherFocusForecastMode.THREE_DAY && hasExactAssignedHeight -> Modifier.fillMaxHeight()
            resolvedForecastMode == WeatherFocusForecastMode.THREE_DAY -> Modifier.height(IntrinsicSize.Min)
            else -> Modifier
        }

        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .then(if (isCompactOffMode) Modifier.width(IntrinsicSize.Max) else Modifier.fillMaxWidth())
                .then(outerColumnHeightModifier)
                .padding(horizontal = outerHPad, vertical = outerVPad),
        ) {
            when (resolvedForecastMode) {
                WeatherFocusForecastMode.THREE_DAY -> {
                    WeatherFocusThreeDaySection(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        currentTempStr = currentTempStr,
                        conditionLocationAnnotated = conditionLocationAnnotated,
                        highStr = highStr,
                        lowStr = lowStr,
                        showUvPrecip = showUvPrecip,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        tokens = tokens,
                        isTight = isTight,
                        safeScale = safeScale,
                        fillHeight = hasExactAssignedHeight && !showFooter,
                        modifier = if (hasExactAssignedHeight && showFooter) {
                            Modifier.weight(1f)
                        } else {
                            Modifier
                        },
                    )
                }

                WeatherFocusForecastMode.FOUR_DAY -> {
                    WeatherFocusFourDaySection(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        dateText = dateText,
                        conditionLabel = conditionLabel,
                        cityLabel = cityLabel,
                        showCityName = showCityName,
                        highStr = highStr,
                        lowStr = lowStr,
                        showUvPrecip = showUvPrecip,
                        primaryFont = primaryFont,
                        secondaryFont = secondaryFont,
                        tokens = tokens,
                        isTight = isTight,
                        safeScale = safeScale,
                    )
                }

                else -> {
                    Column(
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(tempIconGap),
                            modifier = Modifier.testTag("weather_focus_hero_row"),
                        ) {
                            Text(
                                text = currentTempStr,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = primaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.Bold, globalWeight),
                                    fontSize = heroTempSp.sp,
                                    lineHeight = (heroTempSp * 1.06f).sp,
                                    letterSpacing = (-1.4).sp,
                                    shadow = tokens.primaryTextShadow,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = tokens.primaryColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("weather_focus_temp"),
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(heroIconSize),
                            ) {
                                VeilShadowedWeatherArtwork(
                                    weatherCode = loaded?.weatherCode ?: 2,
                                    isDay = loaded?.isDay ?: !tokens.isNightOverrideActive,
                                    dropShadowEnabled = tokens.isTransparentBacked,
                                    shadowColor = tokens.weatherArtworkShadowColor,
                                    blurRadius = tokens.dropShadowBlurDp,
                                    modifier = Modifier
                                        .size(heroIconSize)
                                        .testTag("weather_focus_hero_icon"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 3.5f) * padScale).dp))

                        Text(
                            text = conditionLocationAnnotated,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = secondaryFont,
                                fontSize = conditionSp.sp,
                                lineHeight = (conditionSp * 1.22f).sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("weather_focus_condition_location"),
                        )

                        Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 3.5f) * padScale).dp))

                        Text(
                            text = stringResource(R.string.weather_high_low_arrows, highStr, lowStr),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.SemiBold, globalWeight),
                                fontSize = highLowSp.sp,
                                lineHeight = (highLowSp * 1.22f).sp,
                                shadow = tokens.secondaryTextShadow,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            color = tokens.secondaryColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("weather_focus_high_low"),
                        )

                        if (showUvPrecip) {
                            Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 3.5f) * padScale).dp))
                            WeatherFocusUvPrecipRow(
                                weatherState = weatherState,
                                secondaryFont = secondaryFont,
                                fontSizeSp = uvPrecipSp,
                                tokens = tokens,
                            )
                        }
                    }
                }
            }

            if (showFooter) {
                Spacer(modifier = Modifier.height(((if (isTight) 8f else 11f) * padScale).dp))

                VeilAdaptiveDividerLine(
                    color = tokens.dividerColor,
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.dividerShadowColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_focus_footer_divider"),
                )

                Spacer(modifier = Modifier.height(((if (isTight) 7f else 9f) * padScale).dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .then(if (isCompactOffMode) Modifier.wrapContentWidth() else Modifier.fillMaxWidth())
                        .testTag("weather_focus_status_line"),
                ) {
                    Text(
                        text = statusDateLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.Medium, globalWeight),
                            fontSize = statusSp.sp,
                            lineHeight = (statusSp * 1.2f).sp,
                            shadow = tokens.secondaryTextShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = tokens.secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    CompactDotDivider(
                        fontFamily = secondaryFont,
                        fontSizeSp = statusSp,
                        tokens = tokens,
                    )
                    Text(
                        text = timeWithPeriod,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.SemiBold, globalWeight),
                            fontSize = statusSp.sp,
                            lineHeight = (statusSp * 1.2f).sp,
                            shadow = tokens.primaryTextShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = tokens.primaryColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                    CompactDotDivider(
                        fontFamily = secondaryFont,
                        fontSizeSp = statusSp,
                        tokens = tokens,
                    )
                    CompactBatteryInlineSegment(
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        fontFamily = secondaryFont,
                        fontSizeSp = statusSp,
                        tokens = tokens,
                    )
                }
            }
        }
    }
}

/**
 * 2. Compact Day Hero ("Day Focus" - 3-Char Day Abbreviation):
 * - Very large, bold 3-character uppercase weekday abbreviation ("SUN", "MON", "TUE") as primary focal point.
 * - Sub-row: "10:14 AM • Dec 20, 2026 • [battery] 75%" with subtle dot dividers.
 * - Bottom weather bar: Compact weather icon, "51° Clear • St. Augustine • H 58° L 43°".
 */
@Composable
fun CompactDayHeroWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    timeText: String,
    dateText: String,
    weekdayShortText: String,
    shortDateText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    showCityName: Boolean = false,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val timeWithPeriod = rememberTimeWithMeridiem(timeText)
    val dayAbbr = remember(weekdayShortText, locale) {
        val raw = weekdayShortText.trim().ifEmpty {
            SimpleDateFormat("EEE", locale).format(Date())
        }
        raw.take(3).uppercase(locale)
    }
    val dateWithYear = remember(shortDateText, dateText, locale) {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val base = shortDateText.trim().ifEmpty {
            SimpleDateFormat("MMM d", locale).format(Date())
        }
        if (base.contains(year.toString())) base else "$base, $year"
    }

    val isTransparentBackground = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT

    CompactHeroWidgetSurface(
        scale = scale,
        glassOpacity = glassOpacity,
        backgroundMode = backgroundMode,
        compact = compact,
        forceDarkPreviewCard = forceDarkPreviewCard,
        cardActionDescription = stringResource(R.string.widget_builtin_day_focus),
        testTag = "compact_day_hero_widget",
        onClick = onClockClick,
        interactive = interactive,
        wrapWidth = true,
        baselineWidthDp = if (showCityName) 256f else 224f,
        baselineHeightDp = 128f,
        modifier = modifier,
    ) { tokens, isTight, safeScale, _, _ ->
        val globalWeight = LocalGlobalFontWeight.current
        val boundedScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
        val padScale = boundedScale.safeCoerceIn(0.68f, 1.32f)
        val outerHPad = if (isTransparentBackground) {
            0.dp
        } else if (isTight) {
            (10f * padScale).dp
        } else {
            (12f * padScale).dp
        }
        val outerVPad = if (isTransparentBackground) {
            (2f * padScale).dp
        } else if (isTight) {
            (8f * padScale).dp
        } else {
            (11f * padScale).dp
        }
        val heroDaySp = ((if (isTight) 34f else 54f) * boundedScale).safeCoerceIn(12f, 172f)
        val subRowSp = ((if (isTight) 9.5f else 12.5f) * boundedScale).safeCoerceIn(6.5f, 44f)
        val weatherBarSp = ((if (isTight) 9.5f else 12f) * boundedScale).safeCoerceIn(6.5f, 42f)
        val weatherIconSize = ((if (isTight) 18f else 22f) * boundedScale).safePositiveDp(min = 9f, max = 72f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .padding(horizontal = outerHPad, vertical = outerVPad),
        ) {
            Text(
                text = dayAbbr,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = primaryFont,
                    fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.ExtraBold, globalWeight),
                    fontSize = heroDaySp.sp,
                    lineHeight = (heroDaySp * 1.08f).sp,
                    letterSpacing = ((if (isTight) 2.2f else 3.8f) * padScale).sp,
                    shadow = tokens.primaryTextShadow,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = tokens.primaryColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("day_focus_hero_abbr"),
            )

            Spacer(modifier = Modifier.height(((if (isTight) 3.5f else 5.5f) * padScale).dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .wrapContentWidth()
                    .testTag("day_focus_sub_row"),
            ) {
                Text(
                    text = timeWithPeriod,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.SemiBold, globalWeight),
                        fontSize = subRowSp.sp,
                        lineHeight = (subRowSp * 1.2f).sp,
                        shadow = tokens.primaryTextShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = tokens.primaryColor,
                    maxLines = 1,
                    softWrap = false,
                )
                CompactDotDivider(
                    fontFamily = secondaryFont,
                    fontSizeSp = subRowSp,
                    tokens = tokens,
                )
                Text(
                    text = dateWithYear,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.Medium, globalWeight),
                        fontSize = subRowSp.sp,
                        lineHeight = (subRowSp * 1.2f).sp,
                        shadow = tokens.secondaryTextShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = tokens.secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                CompactDotDivider(
                    fontFamily = secondaryFont,
                    fontSizeSp = subRowSp,
                    tokens = tokens,
                )
                CompactBatteryInlineSegment(
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    fontFamily = secondaryFont,
                    fontSizeSp = subRowSp,
                    tokens = tokens,
                )
            }

            Spacer(modifier = Modifier.height(((if (isTight) 7f else 10f) * padScale).dp))

            VeilAdaptiveDividerLine(
                color = tokens.dividerColor,
                dropShadowEnabled = tokens.isTransparentBacked,
                shadowColor = tokens.dividerShadowColor,
                modifier = Modifier.fillMaxWidth(0.92f),
            )

            Spacer(modifier = Modifier.height(((if (isTight) 6f else 9f) * padScale).dp))

            CompactWeatherBottomBar(
                weatherState = weatherState,
                useFahrenheit = useFahrenheit,
                showCityName = showCityName,
                secondaryFont = secondaryFont,
                fontSizeSp = weatherBarSp,
                iconSize = weatherIconSize,
                tokens = tokens,
                onRequestWeatherPermission = onRequestWeatherPermission,
                onOpenWeatherApp = onOpenWeatherApp,
                testTag = "day_focus_weather_bar",
                interactive = interactive,
            )
        }
    }
}

/**
 * 3. Compact Time Hero ("Time Focus"):
 * - Huge, bold current time (e.g. "10:14") centered at the top.
 * - Sub-row directly underneath: "Sunday, Dec 20 • [battery] 75%".
 * - Bottom weather bar: Compact weather icon, "51° Clear • St. Augustine • H 58° L 43°".
 */
@Composable
fun CompactTimeHeroWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    timeText: String,
    dateText: String,
    weekdayFullText: String,
    shortDateText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    showCityName: Boolean = false,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val fullDayDate = remember(weekdayFullText, shortDateText, dateText) {
        when {
            weekdayFullText.isNotBlank() && shortDateText.isNotBlank() -> "$weekdayFullText, $shortDateText"
            dateText.isNotBlank() -> dateText
            else -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
        }
    }

    val isTransparentBackground = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT

    CompactHeroWidgetSurface(
        scale = scale,
        glassOpacity = glassOpacity,
        backgroundMode = backgroundMode,
        compact = compact,
        forceDarkPreviewCard = forceDarkPreviewCard,
        cardActionDescription = stringResource(R.string.widget_builtin_time_focus),
        testTag = "compact_time_hero_widget",
        onClick = onClockClick,
        interactive = interactive,
        wrapWidth = true,
        baselineWidthDp = if (showCityName) 256f else 224f,
        baselineHeightDp = 130f,
        modifier = modifier,
    ) { tokens, isTight, safeScale, _, _ ->
        val globalWeight = LocalGlobalFontWeight.current
        val boundedScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
        val padScale = boundedScale.safeCoerceIn(0.68f, 1.32f)
        val outerHPad = if (isTransparentBackground) {
            0.dp
        } else if (isTight) {
            (10f * padScale).dp
        } else {
            (12f * padScale).dp
        }
        val outerVPad = if (isTransparentBackground) {
            (2f * padScale).dp
        } else if (isTight) {
            (8f * padScale).dp
        } else {
            (11f * padScale).dp
        }
        val heroTimeSp = ((if (isTight) 36f else 58f) * boundedScale).safeCoerceIn(12f, 180f)
        val subRowSp = ((if (isTight) 10f else 13f) * boundedScale).safeCoerceIn(6.5f, 44f)
        val weatherBarSp = ((if (isTight) 9.5f else 12f) * boundedScale).safeCoerceIn(6.5f, 42f)
        val weatherIconSize = ((if (isTight) 18f else 22f) * boundedScale).safePositiveDp(min = 9f, max = 72f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .padding(horizontal = outerHPad, vertical = outerVPad),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = primaryFont,
                    fontWeight = resolveSmartDesktopFontWeight(tokens.primaryColor, FontWeight.ExtraBold, globalWeight),
                    fontSize = heroTimeSp.sp,
                    lineHeight = (heroTimeSp * 1.08f).sp,
                    letterSpacing = (-1.6).sp,
                    shadow = tokens.primaryTextShadow,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = tokens.primaryColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("time_focus_hero_clock"),
            )

            Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 4.5f) * padScale).dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .wrapContentWidth()
                    .testTag("time_focus_sub_row"),
            ) {
                Text(
                    text = fullDayDate,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(tokens.secondaryColor, FontWeight.Medium, globalWeight),
                        fontSize = subRowSp.sp,
                        lineHeight = (subRowSp * 1.2f).sp,
                        shadow = tokens.secondaryTextShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = tokens.secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                CompactDotDivider(
                    fontFamily = secondaryFont,
                    fontSizeSp = subRowSp,
                    tokens = tokens,
                )
                CompactBatteryInlineSegment(
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    fontFamily = secondaryFont,
                    fontSizeSp = subRowSp,
                    tokens = tokens,
                )
            }

            Spacer(modifier = Modifier.height(((if (isTight) 7f else 10f) * padScale).dp))

            VeilAdaptiveDividerLine(
                color = tokens.dividerColor,
                dropShadowEnabled = tokens.isTransparentBacked,
                shadowColor = tokens.dividerShadowColor,
                modifier = Modifier.fillMaxWidth(0.92f),
            )

            Spacer(modifier = Modifier.height(((if (isTight) 6f else 9f) * padScale).dp))

            CompactWeatherBottomBar(
                weatherState = weatherState,
                useFahrenheit = useFahrenheit,
                showCityName = showCityName,
                secondaryFont = secondaryFont,
                fontSizeSp = weatherBarSp,
                iconSize = weatherIconSize,
                tokens = tokens,
                onRequestWeatherPermission = onRequestWeatherPermission,
                onOpenWeatherApp = onOpenWeatherApp,
                testTag = "time_focus_weather_bar",
                interactive = interactive,
            )
        }
    }
}
