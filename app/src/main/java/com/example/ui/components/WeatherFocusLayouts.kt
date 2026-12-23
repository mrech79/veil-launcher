package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.WeatherState
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.resolveAdaptiveAccentFontWeight
import com.example.ui.theme.resolveSmartDesktopFontWeight
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact UV Index + Precipitation % row rendered directly below the ↑ H / ↓ L line
 * in Weather Focus when enabled.
 *
 * - UV index inherits the standard global text ink.
 * - Precipitation percentage uses the same adaptive accent blue used in the 4-Day Forecast.
 */
@Composable
internal fun WeatherFocusUvPrecipRow(
    weatherState: WeatherState,
    secondaryFont: FontFamily,
    fontSizeSp: Float,
    tokens: VeilWidgetAdaptiveTokens,
    modifier: Modifier = Modifier,
) {
    val globalWeight = LocalGlobalFontWeight.current
    val loaded = weatherState as? WeatherState.Loaded
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val uvValue = loaded?.uvIndex ?: todayForecast?.uvIndexMax
    val precipValue = loaded?.precipitationProbabilityPercent
        ?: todayForecast?.precipitationProbabilityPercent
    val uvNumberStr = uvValue?.roundToInt()?.toString() ?: "--"
    val uvText = stringResource(R.string.weather_focus_uv_label, uvNumberStr)
    val precipText = precipValue?.let { "$it%" } ?: "--%"
    val safeFontSp = fontSizeSp.safePositiveSp(default = 11f, min = 6.5f, max = 48f).value
    val iconSize = (safeFontSp * 1.05f).safePositiveDp(default = 12f, min = 8f, max = 24f)
    val precipAccent = tokens.adaptiveAccentColor

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = modifier.testTag("weather_focus_uv_precip_row"),
    ) {
        Text(
            text = uvText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = secondaryFont,
                fontWeight = resolveSmartDesktopFontWeight(
                    tokens.secondaryColor,
                    FontWeight.SemiBold,
                    globalWeight,
                ),
                fontSize = safeFontSp.sp,
                lineHeight = (safeFontSp * 1.2f).sp,
                shadow = tokens.secondaryTextShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = tokens.secondaryColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = " · ",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = secondaryFont,
                fontWeight = resolveSmartDesktopFontWeight(
                    tokens.mutedColor,
                    FontWeight.Medium,
                    globalWeight,
                ),
                fontSize = safeFontSp.sp,
                lineHeight = (safeFontSp * 1.2f).sp,
                shadow = tokens.mutedTextShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = tokens.mutedColor,
            maxLines = 1,
            softWrap = false,
        )
        VeilAdaptiveIcon(
            imageVector = Icons.Rounded.WaterDrop,
            contentDescription = stringResource(R.string.cd_precip_probability),
            tint = precipAccent,
            iconSize = iconSize,
            dropShadowEnabled = tokens.isTransparentBacked,
            shadowColor = tokens.accentDropShadowColor,
            blurRadius = 5.dp,
        )
        Spacer(modifier = Modifier.width((safeFontSp * 0.16f).safePositiveDp(default = 2f, min = 0.5f, max = 12f)))
        Text(
            text = precipText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = secondaryFont,
                fontWeight = resolveAdaptiveAccentFontWeight(
                    FontWeight.SemiBold,
                    globalWeight = globalWeight,
                ),
                fontSize = safeFontSp.sp,
                lineHeight = (safeFontSp * 1.2f).sp,
                shadow = tokens.accentTextShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = precipAccent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Side-by-side 3-Day Forecast body for Weather Focus matching the previous
 * Current + 3-Day Weather layout.
 */
@Composable
internal fun WeatherFocusThreeDaySection(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    currentTempStr: String,
    conditionLocationAnnotated: AnnotatedString,
    highStr: String,
    lowStr: String,
    showUvPrecip: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    tokens: VeilWidgetAdaptiveTokens,
    isTight: Boolean,
    safeScale: Float,
    fillHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val globalWeight = LocalGlobalFontWeight.current
    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 2
    val heroIsDay = loaded?.isDay ?: !tokens.isNightOverrideActive
    val primaryInk = tokens.primaryColor
    val secondaryInk = tokens.secondaryColor
    val primaryShadow = tokens.primaryTextShadow
    val secondaryShadow = tokens.secondaryTextShadow
    val precipAccent = tokens.adaptiveAccentColor
    val precipTextShadow = tokens.accentTextShadow

    val nextThreeDays = remember(locale) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale).take(3)
    }

    val resolvedScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
    val padScale = resolvedScale.safeWidgetScale(default = 1.0f, min = 0.66f, max = 1.32f)
    val columnGap = ((if (isTight) 8f else 10f) * padScale).safePositiveDp(min = 2f, max = 32f)
    val currentTempSp = ((if (isTight) 32f else 42f) * resolvedScale).safeCoerceIn(12f, 140f)
    val heroIconSize = ((if (isTight) 40f else 48f) * resolvedScale.safeWidgetScale(min = 0.66f, max = 1.42f))
        .safePositiveDp(min = 18f, max = 128f)
    val conditionSp = ((if (isTight) 12f else 14f) * resolvedScale).safeCoerceIn(7f, 44f)
    val todayHighLowSp = ((if (isTight) 11f else 12.5f) * resolvedScale).safeCoerceIn(6.5f, 40f)
    val uvPrecipSp = ((if (isTight) 10.5f else 12f) * resolvedScale).safeCoerceIn(6.5f, 38f)

    val daySp = ((if (isTight) 11.5f else 13.5f) * resolvedScale).safeCoerceIn(6.5f, 40f)
    val forecastIconSize = ((if (isTight) 22f else 27f) * resolvedScale.safeWidgetScale(min = 0.66f, max = 1.42f))
        .safePositiveDp(min = 12f, max = 72f)
    val forecastHighLowSp = ((if (isTight) 11f else 13f) * resolvedScale).safeCoerceIn(6.5f, 40f)
    val precipSp = ((if (isTight) 10.5f else 12f) * resolvedScale).safeCoerceIn(6.5f, 38f)

    val rowHeightModifier = if (fillHeight) {
        Modifier.fillMaxHeight()
    } else {
        Modifier.height(IntrinsicSize.Min)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(rowHeightModifier)
            .testTag("weather_focus_three_day_row"),
    ) {
        // Left column: current weather + optional UV / precip row
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
            modifier = Modifier
                .weight(0.45f)
                .testTag("weather_focus_three_day_left"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(((if (isTight) 6f else 8f) * padScale).dp),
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
                        .testTag("weather_focus_temp"),
                )
                VeilShadowedWeatherArtwork(
                    weatherCode = heroWeatherCode,
                    isDay = heroIsDay,
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.weatherArtworkShadowColor,
                    blurRadius = tokens.dropShadowBlurDp,
                    modifier = Modifier
                        .size(heroIconSize)
                        .testTag("weather_focus_hero_icon"),
                )
            }

            Spacer(modifier = Modifier.height(((if (isTight) 3.5f else 5.5f) * padScale).dp))

            Text(
                text = conditionLocationAnnotated,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = secondaryFont,
                    fontSize = conditionSp.sp,
                    lineHeight = (conditionSp * 1.2f).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("weather_focus_condition_location"),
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
                modifier = Modifier.testTag("weather_focus_high_low"),
            )

            if (showUvPrecip) {
                Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 4f) * padScale).dp))
                WeatherFocusUvPrecipRow(
                    weatherState = weatherState,
                    secondaryFont = secondaryFont,
                    fontSizeSp = uvPrecipSp,
                    tokens = tokens,
                )
            }
        }

        Spacer(modifier = Modifier.width(columnGap))

        // Right column: 3-Day Vertical Forecast spaced evenly inside the tightly bounded Row
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
                .testTag("weather_focus_three_day_right"),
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
                        .testTag("weather_focus_three_day_item_$idx"),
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

/**
 * Stacked 4-Day Forecast body for Weather Focus matching the previous
 * Weather & 4-Day Forecast layout.
 */
@Composable
internal fun WeatherFocusFourDaySection(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    dateText: String,
    conditionLabel: String,
    cityLabel: String?,
    showCityName: Boolean,
    highStr: String,
    lowStr: String,
    showUvPrecip: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    tokens: VeilWidgetAdaptiveTokens,
    isTight: Boolean,
    safeScale: Float,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val globalWeight = LocalGlobalFontWeight.current
    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 2
    val heroIsDay = loaded?.isDay ?: !tokens.isNightOverrideActive
    val primaryInk = tokens.primaryColor
    val secondaryInk = tokens.secondaryColor
    val mutedInk = tokens.mutedColor
    val dividerColor = tokens.dividerColor
    val primaryShadow = tokens.primaryTextShadow
    val secondaryShadow = tokens.secondaryTextShadow
    val mutedShadow = tokens.mutedTextShadow

    val nextDays = remember(locale, dateText) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale)
    }

    val resolvedScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
    val padScale = resolvedScale.safeWidgetScale(default = 1.0f, min = 0.68f, max = 1.32f)
    val heroIconSize = if (isTight) {
        (58f * resolvedScale.safeWidgetScale(min = 0.70f, max = 1.25f)).safePositiveDp(min = 24f, max = 144f)
    } else {
        (94f * resolvedScale).safePositiveDp(min = 58f, max = 144f)
    }
    val forecastIconSize = ((if (isTight) 22f else 30f) * resolvedScale.safeWidgetScale(min = 0.68f, max = 1.42f))
        .safePositiveDp(min = 12f, max = 84f)

    val tempFontSp = ((if (isTight) 30f else 46f) * resolvedScale).safeCoerceIn(12f, 140f)
    val unitFontSp = ((if (isTight) 14f else 21f) * resolvedScale).safeCoerceIn(8f, 64f)
    val conditionFontSp = ((if (isTight) 12f else 15f) * resolvedScale).safeCoerceIn(7f, 48f)
    val cityFontSp = ((if (isTight) 10.5f else 12.5f) * resolvedScale).safeCoerceIn(7f, 40f)
    val highLowSp = ((if (isTight) 10.5f else 12.5f) * resolvedScale).safeCoerceIn(7f, 40f)
    val uvPrecipSp = ((if (isTight) 10f else 12f) * resolvedScale).safeCoerceIn(6.5f, 38f)
    val dividerLabelSp = ((if (isTight) 8.5f else 10f) * resolvedScale).safeCoerceIn(6.5f, 32f)

    val unitSuffix = if (useFahrenheit) "F" else "C"
    val tempDisplayAnnotated = remember(
        loaded?.temperatureC,
        useFahrenheit,
        primaryInk,
        primaryShadow,
        tempFontSp,
        unitFontSp,
        globalWeight,
    ) {
        buildAnnotatedString {
            if (loaded != null) {
                val value = if (useFahrenheit) {
                    (loaded.temperatureC * 9.0 / 5.0 + 32.0).roundToInt()
                } else {
                    loaded.temperatureC.roundToInt()
                }
                withStyle(
                    SpanStyle(
                        fontSize = tempFontSp.sp,
                        fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.Bold, globalWeight),
                        color = primaryInk,
                        shadow = primaryShadow,
                    ),
                ) {
                    append("$value°")
                }
                withStyle(
                    SpanStyle(
                        fontSize = unitFontSp.sp,
                        fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                        color = primaryInk,
                        shadow = primaryShadow,
                    ),
                ) {
                    append(unitSuffix)
                }
            } else {
                withStyle(
                    SpanStyle(
                        fontSize = tempFontSp.sp,
                        fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.Bold, globalWeight),
                        color = primaryInk,
                        shadow = primaryShadow,
                    ),
                ) {
                    append("--°")
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_focus_four_day_top"),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = ((if (isTight) 8f else 12f) * padScale).dp),
            ) {
                Text(
                    text = tempDisplayAnnotated,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = primaryFont,
                        lineHeight = (tempFontSp * 1.08f).sp,
                        letterSpacing = (-1.2).sp,
                        shadow = primaryShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("weather_focus_temp"),
                )

                Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 4.5f) * padScale).dp))

                Text(
                    text = conditionLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                        fontSize = conditionFontSp.sp,
                        lineHeight = (conditionFontSp * 1.24f).sp,
                        shadow = primaryShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("weather_focus_condition_location"),
                )

                if (showCityName && cityLabel != null) {
                    Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 4f) * padScale).dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("weather_focus_location_row"),
                    ) {
                        VeilAdaptiveIcon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = secondaryInk,
                            iconSize = ((if (isTight) 11.5f else 13.5f) * safeScale).dp,
                            dropShadowEnabled = tokens.isTransparentBacked,
                            shadowColor = tokens.iconDropShadowColor,
                        )
                        Spacer(modifier = Modifier.width((3f * padScale).dp))
                        Text(
                            text = cityLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(secondaryInk, FontWeight.Medium, globalWeight),
                                fontSize = cityFontSp.sp,
                                lineHeight = (cityFontSp * 1.24f).sp,
                                shadow = secondaryShadow,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            color = secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(((if (isTight) 3f else 5f) * padScale).dp))

                Text(
                    text = stringResource(R.string.weather_high_low_arrows, highStr, lowStr),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(secondaryInk, FontWeight.SemiBold, globalWeight),
                        fontSize = highLowSp.sp,
                        lineHeight = (highLowSp * 1.24f).sp,
                        shadow = secondaryShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = secondaryInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("weather_focus_high_low"),
                )

                if (showUvPrecip) {
                    Spacer(modifier = Modifier.height(((if (isTight) 2.5f else 4f) * padScale).dp))
                    WeatherFocusUvPrecipRow(
                        weatherState = weatherState,
                        secondaryFont = secondaryFont,
                        fontSizeSp = uvPrecipSp,
                        tokens = tokens,
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(heroIconSize),
            ) {
                VeilShadowedWeatherArtwork(
                    weatherCode = heroWeatherCode,
                    isDay = heroIsDay,
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.weatherArtworkShadowColor,
                    blurRadius = tokens.dropShadowBlurDp,
                    modifier = Modifier
                        .size(heroIconSize)
                        .testTag("weather_focus_hero_icon"),
                )
            }
        }

        Spacer(modifier = Modifier.height(((if (isTight) 9f else 13f) * padScale).dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_focus_four_day_divider"),
        ) {
            VeilAdaptiveDividerLine(
                color = dividerColor,
                dropShadowEnabled = tokens.isTransparentBacked,
                shadowColor = tokens.dividerShadowColor,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.weather_four_day_forecast_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = secondaryFont,
                    fontWeight = resolveSmartDesktopFontWeight(mutedInk, FontWeight.SemiBold, globalWeight),
                    fontSize = dividerLabelSp.sp,
                    lineHeight = (dividerLabelSp * 1.24f).sp,
                    letterSpacing = 1.2.sp,
                    shadow = mutedShadow,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = mutedInk,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = ((if (isTight) 7f else 10f) * padScale).safePositiveDp(min = 2f, max = 32f)),
            )
            VeilAdaptiveDividerLine(
                color = dividerColor,
                dropShadowEnabled = tokens.isTransparentBacked,
                shadowColor = tokens.dividerShadowColor,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(((if (isTight) 7f else 10f) * padScale).dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(((if (isTight) 2f else 4f) * padScale).dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_focus_four_day_row"),
        ) {
            nextDays.forEachIndexed { idx, dayAbbr ->
                val forecast = loaded?.dailyForecasts?.getOrNull(idx + 1)
                val dayCode = forecast?.weatherCode ?: heroWeatherCode
                val dayHigh = forecast?.temperatureMaxC?.let {
                    formatCompactDegree(it, useFahrenheit, includeUnit = false)
                } ?: "--°"
                val dayLow = (forecast?.temperatureMinC ?: forecast?.temperatureMaxC)?.let {
                    formatCompactDegree(it, useFahrenheit, includeUnit = false)
                } ?: "--°"

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_focus_four_day_col_$idx"),
                ) {
                    val dayAbbrSp = ((if (isTight) 9f else 11f) * resolvedScale).safeCoerceIn(6.5f, 36f)
                    val dayHighSp = ((if (isTight) 10.5f else 13f) * resolvedScale).safeCoerceIn(7f, 42f)
                    val dayLowSp = ((if (isTight) 9f else 11f) * resolvedScale).safeCoerceIn(6.5f, 36f)
                    Text(
                        text = dayAbbr,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(secondaryInk, FontWeight.SemiBold, globalWeight),
                            fontSize = dayAbbrSp.sp,
                            lineHeight = (dayAbbrSp * 1.24f).sp,
                            letterSpacing = 0.6.sp,
                            shadow = secondaryShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = secondaryInk,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.height(((if (isTight) 3f else 5f) * padScale).dp))
                    VeilShadowedWeatherArtwork(
                        weatherCode = dayCode,
                        isDay = true,
                        dropShadowEnabled = tokens.isTransparentBacked,
                        shadowColor = tokens.weatherArtworkShadowColor,
                        blurRadius = 4.5.dp,
                        modifier = Modifier.size(forecastIconSize),
                    )
                    Spacer(modifier = Modifier.height(((if (isTight) 3f else 5f) * padScale).dp))
                    Text(
                        text = dayHigh,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                            fontSize = dayHighSp.sp,
                            lineHeight = (dayHighSp * 1.22f).sp,
                            shadow = primaryShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = primaryInk,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.height((2f * padScale).dp))
                    Text(
                        text = dayLow,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(mutedInk, FontWeight.Medium, globalWeight),
                            fontSize = dayLowSp.sp,
                            lineHeight = (dayLowSp * 1.22f).sp,
                            shadow = mutedShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = mutedInk,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
