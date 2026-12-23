package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClockWidgetDefaults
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
import java.util.Calendar
import java.util.Locale

private fun lerpCombinedWeatherAlpha(start: Float, stop: Float, fraction: Float): Float =
    (start + (stop - start) * fraction.safeCoerceIn(0f, 1f)).safeCoerceIn(0f, 1f)

/**
 * Combined "Current + 3-Day Weather" side-by-side widget with NO date, time, battery, or city row.
 * Designed to pair cleanly above a separate date/time/battery widget.
 *
 * Uses a single shared Row:
 * - Left column (Current Weather only): current temperature, volumetric condition icon,
 *   condition label, and ↑ H / ↓ L.
 * - Right column (3-Day Vertical Forecast): next 3 days (e.g., WED, THU, FRI) with compact
 *   weather icon, high/low temp, and cyan precipitation %, distributed evenly top-to-bottom
 *   via Arrangement.SpaceBetween when resized taller.
 */
@Composable
fun CurrentAndThreeDayWeatherWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.TRANSPARENT,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onRequestWeatherPermission: () -> Unit = {},
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    assignedHeightDp: Dp? = null,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val adaptiveContrast = LocalAdaptiveContrast.current
    val globalWeight = LocalGlobalFontWeight.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard && !isTransparent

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

    val glassFraction = glassOpacity.safeCoerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )
    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val outerSafeScale = scale.safeWidgetScale(default = 1.0f, min = 0.45f, max = 1.35f)

    val cardBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF030509), wallpaperTint, 0.10f)
        } else {
            lerp(Color(0xFF060A12), wallpaperTint, 0.15f)
        }
    }
    val glassTop by animateColorAsState(
        targetValue = cardBase.copy(
            alpha = if (isNightMode) {
                lerpCombinedWeatherAlpha(0.40f, 0.95f, glassFraction)
            } else {
                lerpCombinedWeatherAlpha(0.22f, 0.93f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "current_three_day_glass_top",
    )
    val glassBottom by animateColorAsState(
        targetValue = cardBase.copy(
            alpha = if (isNightMode) {
                lerpCombinedWeatherAlpha(0.44f, 0.96f, glassFraction)
            } else {
                lerpCombinedWeatherAlpha(0.24f, 0.95f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "current_three_day_glass_bottom",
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
    val primaryInk = tokens.primaryColor
    val secondaryInk = tokens.secondaryColor
    val primaryShadow = tokens.primaryTextShadow
    val secondaryShadow = tokens.secondaryTextShadow
    val precipAccent = tokens.adaptiveAccentColor
    val precipTextShadow = tokens.accentTextShadow

    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 1
    val heroIsDay = loaded?.isDay ?: !isNightMode
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val currentTempStr = loaded?.let {
        formatCompactDegree(it.temperatureC, useFahrenheit, includeUnit = false)
    } ?: "--°"
    val highStr = (todayForecast?.temperatureMaxC ?: loaded?.temperatureC)?.let {
        formatCompactDegree(it, useFahrenheit, includeUnit = false)
    } ?: "--°"
    val lowStr = (todayForecast?.temperatureMinC ?: loaded?.temperatureC)?.let {
        formatCompactDegree(it, useFahrenheit, includeUnit = false)
    } ?: "--°"
    val conditionLabel = when (weatherState) {
        is WeatherState.Loaded -> weatherState.summary
        WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
        WeatherState.Loading -> stringResource(R.string.weather_loading)
        WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
    }
    val nextThreeDays = remember(locale) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale).take(3)
    }

    val cardShape = RoundedCornerShape(
        if (compact) 14.dp else (18f * outerSafeScale).safePositiveDp(default = 18f, min = 4f, max = 40f),
    )
    val borderColor = if (isNightMode) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.28f)
    val cardSurfaceModifier = when {
        isTransparent -> Modifier.background(Color.Transparent)
        inheritTheme -> Modifier.veilSurface(
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.CLOCK_WIDGETS,
            shape = cardShape,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = isNightMode,
        )
        else -> Modifier
            .clip(cardShape)
            .background(Brush.verticalGradient(colors = listOf(glassTop, glassBottom)))
            .border(width = 0.85.dp, color = borderColor, shape = cardShape)
    }

    val actionDescription = when (weatherState) {
        is WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
        else -> stringResource(R.string.widget_builtin_current_three_day_weather)
    }

    val safeAssignedHeight = assignedHeightDp?.takeIf { it.value.isFinite() && it >= 1.dp }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (safeAssignedHeight != null) Modifier.height(safeAssignedHeight) else Modifier)
            .onGloballyPositioned { coords ->
                widgetBoundsInRoot = coords.boundsInRoot()
            }
            .then(cardSurfaceModifier)
            .then(
                if (interactive) {
                    Modifier.clickable {
                        when (weatherState) {
                            is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                            else -> onOpenWeatherApp()
                        }
                    }
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = actionDescription }
            .testTag("current_three_day_weather_widget"),
    ) {
        val safeMaxWidth = maxWidth.safePositive(minDp = 1.dp, maxDp = 2000.dp)
        val isTight = compact || safeMaxWidth < 300.dp

        // Bound the shared Row to the widget's exact assigned height when explicitly resized,
        // or to IntrinsicSize.Min so loose parent bounds (e.g. full-screen Box) never stretch
        // the 3-day forecast column away from the current weather block.
        val hasExactAssignedHeight = safeAssignedHeight != null ||
            (constraints.hasBoundedHeight && constraints.minHeight == constraints.maxHeight && constraints.maxHeight > 0)
        val safeScale = if (compact) {
            scale.safeWidgetScale(default = 1.0f, min = 0.45f, max = 1.35f)
        } else {
            computeResponsiveWidgetScale(
                maxWidth = safeMaxWidth,
                maxHeight = safeAssignedHeight ?: maxHeight,
                hasBoundedHeight = hasExactAssignedHeight,
                baselineWidthDp = 352f,
                baselineHeightDp = 126f,
                userFontScale = scale,
            )
        }
        val padScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.66f, max = 1.32f)
        val outerHPad = ((if (isTight) 10f else 14f) * padScale).safePositiveDp(min = 3f, max = 40f)
        val outerVPad = ((if (isTight) 6f else 8f) * padScale).safePositiveDp(min = 2f, max = 32f)
        val columnGap = ((if (isTight) 10f else 14f) * padScale).safePositiveDp(min = 3f, max = 40f)

        val currentTempSp = ((if (isTight) 32f else 42f) * safeScale).safeCoerceIn(12f, 140f)
        val heroIconSize = ((if (isTight) 40f else 48f) * safeScale.safeWidgetScale(min = 0.66f, max = 1.42f))
            .safePositiveDp(min = 18f, max = 128f)
        val conditionSp = ((if (isTight) 12.5f else 14.5f) * safeScale).safeCoerceIn(7f, 48f)
        val todayHighLowSp = ((if (isTight) 11.5f else 13f) * safeScale).safeCoerceIn(6.5f, 40f)

        val daySp = ((if (isTight) 11.5f else 13.5f) * safeScale).safeCoerceIn(6.5f, 40f)
        val forecastIconSize = ((if (isTight) 22f else 27f) * safeScale.safeWidgetScale(min = 0.66f, max = 1.42f))
            .safePositiveDp(min = 12f, max = 72f)
        val forecastHighLowSp = ((if (isTight) 11f else 13f) * safeScale).safeCoerceIn(6.5f, 40f)
        val precipSp = ((if (isTight) 10.5f else 12f) * safeScale).safeCoerceIn(6.5f, 38f)

        val rowHeightModifier = if (hasExactAssignedHeight) {
            Modifier.fillMaxHeight()
        } else {
            Modifier.height(IntrinsicSize.Min)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(rowHeightModifier)
                .padding(horizontal = outerHPad, vertical = outerVPad)
                .testTag("current_three_day_row"),
        ) {
            // Left column: Current Weather only (no date, time, battery %, or city name)
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start,
                modifier = Modifier
                    .weight(0.45f)
                    .testTag("current_three_day_left_column"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(((if (isTight) 6f else 8f) * padScale).dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = currentTempStr,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = primaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.Bold, globalWeight),
                            fontSize = currentTempSp.sp,
                            lineHeight = (currentTempSp * 1.05f).sp,
                            letterSpacing = (-1.2).sp,
                            shadow = primaryShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = primaryInk,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("current_three_day_temp"),
                    )
                    VeilShadowedWeatherArtwork(
                        weatherCode = heroWeatherCode,
                        isDay = heroIsDay,
                        dropShadowEnabled = tokens.isTransparentBacked,
                        shadowColor = tokens.weatherArtworkShadowColor,
                        blurRadius = tokens.dropShadowBlurDp,
                        modifier = Modifier
                            .size(heroIconSize)
                            .testTag("current_three_day_hero_icon"),
                    )
                }

                Spacer(modifier = Modifier.height(((if (isTight) 4f else 6f) * padScale).dp))

                Text(
                    text = conditionLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                        fontSize = conditionSp.sp,
                        lineHeight = (conditionSp * 1.2f).sp,
                        shadow = primaryShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("current_three_day_condition"),
                )

                Spacer(modifier = Modifier.height(((if (isTight) 3f else 4.5f) * padScale).dp))

                Text(
                    text = stringResource(R.string.weather_high_low_arrows, highStr, lowStr),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(secondaryInk, FontWeight.SemiBold, globalWeight),
                        fontSize = todayHighLowSp.sp,
                        lineHeight = (todayHighLowSp * 1.2f).sp,
                        shadow = secondaryShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = secondaryInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("current_three_day_high_low"),
                )
            }

            Spacer(modifier = Modifier.width(columnGap))

            // Right column: 3-Day Vertical Forecast spaced evenly inside the bounded Row
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .testTag("current_three_day_right_column"),
            ) {
                nextThreeDays.forEachIndexed { idx, dayAbbr ->
                    val forecast = loaded?.dailyForecasts?.getOrNull(idx + 1)
                    val dayCode = forecast?.weatherCode ?: heroWeatherCode
                    val dayHighTemp = forecast?.temperatureMaxC ?: loaded?.temperatureC
                    val dayLowTemp = forecast?.temperatureMinC ?: dayHighTemp
                    val precip = forecast?.precipitationProbabilityPercent ?: loaded?.humidityPercent
                    val highLowText = if (dayHighTemp != null && dayLowTemp != null) {
                        "${formatCompactDegree(dayHighTemp, useFahrenheit, false)} / ${formatCompactDegree(dayLowTemp, useFahrenheit, false)}"
                    } else {
                        "--° / --°"
                    }
                    val precipText = precip?.let { "$it%" } ?: "--%"

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("current_three_day_row_$idx"),
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(0.29f),
                        ) {
                            Text(
                                text = dayAbbr,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                                    fontSize = daySp.sp,
                                    lineHeight = (daySp * 1.16f).sp,
                                    letterSpacing = 0.5.sp,
                                    shadow = primaryShadow,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = primaryInk,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.weight(0.23f),
                        ) {
                            VeilShadowedWeatherArtwork(
                                weatherCode = dayCode,
                                isDay = true,
                                dropShadowEnabled = tokens.isTransparentBacked,
                                shadowColor = tokens.weatherArtworkShadowColor,
                                blurRadius = 4.dp,
                                modifier = Modifier.size(forecastIconSize),
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(0.48f),
                        ) {
                            Text(
                                text = highLowText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                                    fontSize = forecastHighLowSp.sp,
                                    lineHeight = (forecastHighLowSp * 1.16f).sp,
                                    shadow = primaryShadow,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = primaryInk,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height((1f * padScale).dp))
                            Text(
                                text = precipText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveAdaptiveAccentFontWeight(FontWeight.SemiBold, globalWeight = globalWeight),
                                    fontSize = precipSp.sp,
                                    lineHeight = (precipSp * 1.16f).sp,
                                    shadow = precipTextShadow,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = precipAccent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
