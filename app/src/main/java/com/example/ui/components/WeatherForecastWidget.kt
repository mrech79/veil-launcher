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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private fun lerpFrostedAlpha(start: Float, stop: Float, fraction: Float): Float =
    (start + (stop - start) * fraction.safeCoerceIn(0f, 1f)).safeCoerceIn(0f, 1f)

@Composable
fun WeatherAndFourDayForecastWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    dateText: String,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    showCityName: Boolean = false,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val adaptiveContrast = LocalAdaptiveContrast.current
    val globalWeight = LocalGlobalFontWeight.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT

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
    val outerSafeScale = scale.safeWidgetScale(default = 1.0f, min = 0.55f, max = 1.35f)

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
                lerpFrostedAlpha(0.42f, 0.94f, glassFraction)
            } else {
                lerpFrostedAlpha(0.24f, 0.92f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "weather_four_day_glass_top",
    )
    val glassBottomColor by animateColorAsState(
        targetValue = frostedBase.copy(
            alpha = if (isNightMode) {
                lerpFrostedAlpha(0.48f, 0.96f, glassFraction)
            } else {
                lerpFrostedAlpha(0.28f, 0.95f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "weather_four_day_glass_bottom",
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
    val mutedInk = tokens.mutedColor
    val dividerColor = tokens.dividerColor
    val isLightInk = tokens.isLightInk

    val pillFillAlpha = if (isLightInk) {
        lerpFrostedAlpha(0.10f, 0.22f, glassFraction)
    } else {
        lerpFrostedAlpha(0.06f, 0.14f, glassFraction)
    }
    val pillBorderAlpha = if (isLightInk) {
        lerpFrostedAlpha(0.16f, 0.30f, glassFraction)
    } else {
        lerpFrostedAlpha(0.10f, 0.22f, glassFraction)
    }
    val pillBackground = if (isTransparent) {
        Color.Transparent
    } else if (isLightInk) {
        Color.White.copy(alpha = pillFillAlpha)
    } else {
        Color.Black.copy(alpha = pillFillAlpha)
    }
    val pillBorder = if (isTransparent) {
        Color.Transparent
    } else if (isLightInk) {
        Color.White.copy(alpha = pillBorderAlpha)
    } else {
        Color.Black.copy(alpha = pillBorderAlpha)
    }

    val primaryShadow = tokens.primaryTextShadow
    val secondaryShadow = tokens.secondaryTextShadow
    val mutedShadow = tokens.mutedTextShadow

    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 2
    val heroIsDay = loaded?.isDay ?: !isNightMode
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val todayHighC = todayForecast?.temperatureMaxC ?: loaded?.temperatureC
    val todayLowC = todayForecast?.temperatureMinC ?: todayHighC

    val nextDays = remember(locale, dateText) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale)
    }

    val cardCorner = if (compact) 16.dp else (22f * outerSafeScale).safePositiveDp(default = 22f, min = 4f, max = 40f)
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
                    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 2f) {
                        return@drawBehind
                    }
                    val insetPx = (cardCorner.toPx() * 0.45f).safeCoerceIn(0f, size.width * 0.45f)
                    val endX = (size.width - insetPx).coerceAtLeast(insetPx + 0.5f)
                    drawLine(
                        color = Color.White.copy(alpha = if (isNightMode) 0.14f else 0.34f),
                        start = Offset(insetPx, 1.dp.toPx()),
                        end = Offset(endX, 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
        }
    }

    val cardActionDescription = when (weatherState) {
        is WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
        else -> stringResource(R.string.widget_builtin_weather_four_day)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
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
            .semantics { contentDescription = cardActionDescription }
            .testTag("weather_four_day_forecast_widget"),
    ) {
        val safeMaxWidth = maxWidth.safePositive(minDp = 1.dp, maxDp = 2000.dp)
        val isTight = compact || safeMaxWidth < 230.dp
        val safeScale = if (compact) {
            scale.safeWidgetScale(default = 1.0f, min = 0.55f, max = 1.35f)
        } else {
            computeResponsiveWidgetScale(
                maxWidth = safeMaxWidth,
                maxHeight = maxHeight,
                hasBoundedHeight = constraints.hasBoundedHeight,
                baselineWidthDp = 352f,
                baselineHeightDp = 210f,
                userFontScale = scale,
            )
        }
        val padScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.68f, max = 1.32f)
        val outerHorizontalPad = ((if (isTight) 12f else 18f) * padScale).safePositiveDp(min = 4f, max = 48f)
        val outerVerticalPad = ((if (isTight) 10f else 16f) * padScale).safePositiveDp(min = 4f, max = 48f)
        val heroIconSize = if (isTight) {
            (58f * safeScale.safeWidgetScale(min = 0.70f, max = 1.25f)).safePositiveDp(min = 24f, max = 148f)
        } else {
            (98f * safeScale).safePositiveDp(min = 58f, max = 148f)
        }
        val forecastIconSize = ((if (isTight) 22f else 30f) * safeScale.safeWidgetScale(min = 0.68f, max = 1.42f))
            .safePositiveDp(min = 12f, max = 84f)

        val tempFontSp = ((if (isTight) 30f else 46f) * safeScale).safeCoerceIn(12f, 140f)
        val unitFontSp = ((if (isTight) 14f else 21f) * safeScale).safeCoerceIn(8f, 64f)
        val conditionFontSp = ((if (isTight) 12f else 15f) * safeScale).safeCoerceIn(7f, 48f)
        val cityFontSp = ((if (isTight) 10.5f else 12.5f) * safeScale).safeCoerceIn(7f, 40f)
        val badgeFontSp = ((if (isTight) 10f else 11.5f) * safeScale).safeCoerceIn(7f, 36f)
        val dividerLabelSp = ((if (isTight) 8.5f else 10f) * safeScale).safeCoerceIn(6.5f, 32f)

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

        val conditionLabel = when (weatherState) {
            is WeatherState.Loaded -> weatherState.summary
            WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
            WeatherState.Loading -> stringResource(R.string.weather_loading)
            WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
        }
        val cityLabel = loaded?.cityName?.trim()?.takeIf { it.isNotEmpty() }
            ?: stringResource(R.string.weather_location_fallback)

        val highTempValue = todayHighC?.let { formatCompactDegree(it, useFahrenheit, includeUnit = false) } ?: "--°"
        val lowTempValue = todayLowC?.let { formatCompactDegree(it, useFahrenheit, includeUnit = false) } ?: "--°"

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = outerHorizontalPad, vertical = outerVerticalPad),
        ) {
            // Top Section: Current Weather (Left info column + Right large weather icon)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_four_day_top_section"),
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
                        modifier = Modifier.testTag("weather_four_day_current_temp"),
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
                        modifier = Modifier.testTag("weather_four_day_condition"),
                    )

                    if (showCityName) {
                        Spacer(modifier = Modifier.height(((if (isTight) 3f else 5f) * padScale).dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("weather_four_day_location_row"),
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

                    Spacer(modifier = Modifier.height(((if (isTight) 6f else 9f) * padScale).dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(
                            (
                                if (isTransparent) {
                                    if (isTight) 9f else 12f
                                } else {
                                    if (isTight) 5f else 7f
                                } * padScale
                            ).dp,
                        ),
                    ) {
                        TemperaturePillBadge(
                            text = stringResource(R.string.weather_high_badge, highTempValue),
                            textColor = primaryInk,
                            backgroundColor = pillBackground,
                            borderColor = pillBorder,
                            fontFamily = secondaryFont,
                            fontSizeSp = badgeFontSp,
                            compact = isTight,
                            scale = padScale,
                            globalWeight = globalWeight,
                            textShadow = primaryShadow,
                            modifier = Modifier.testTag("weather_four_day_high_badge"),
                        )
                        TemperaturePillBadge(
                            text = stringResource(R.string.weather_low_badge, lowTempValue),
                            textColor = secondaryInk,
                            backgroundColor = pillBackground,
                            borderColor = pillBorder,
                            fontFamily = secondaryFont,
                            fontSizeSp = badgeFontSp,
                            compact = isTight,
                            scale = padScale,
                            globalWeight = globalWeight,
                            textShadow = secondaryShadow,
                            modifier = Modifier.testTag("weather_four_day_low_badge"),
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
                            .testTag("weather_four_day_hero_icon"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(((if (isTight) 10f else 14f) * padScale).dp))

            // Subtle horizontal divider with uppercase "4-DAY FORECAST" label
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_four_day_divider"),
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

            Spacer(modifier = Modifier.height(((if (isTight) 8f else 11f) * padScale).dp))

            // Bottom Section: 4 evenly spaced daily forecast columns (tomorrow through day + 4)
            Row(
                horizontalArrangement = Arrangement.spacedBy(((if (isTight) 2f else 4f) * padScale).dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_four_day_forecast_row"),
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
                            .testTag("weather_four_day_column_$idx"),
                    ) {
                        val dayAbbrSp = ((if (isTight) 9f else 11f) * safeScale).safeCoerceIn(6.5f, 36f)
                        val dayHighSp = ((if (isTight) 10.5f else 13f) * safeScale).safeCoerceIn(7f, 42f)
                        val dayLowSp = ((if (isTight) 9f else 11f) * safeScale).safeCoerceIn(6.5f, 36f)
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
}

@Composable
private fun TemperaturePillBadge(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    borderColor: Color,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    compact: Boolean,
    scale: Float = 1f,
    globalWeight: FontWeight = FontWeight.Normal,
    textShadow: Shadow?,
    modifier: Modifier = Modifier,
) {
    val safeScale = scale.safeWidgetScale(default = 1.0f, min = 0.40f, max = 2.5f)
    val safeFontSp = fontSizeSp.safePositiveSp(default = 11f, min = 6.5f, max = 48f).value
    val isTransparentPill = backgroundColor == Color.Transparent && borderColor == Color.Transparent
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (isTransparentPill) {
                    Modifier.background(Color.Transparent)
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(backgroundColor)
                        .border(width = 0.75.dp, color = borderColor, shape = CircleShape)
                        .padding(
                            horizontal = ((if (compact) 7f else 9f) * safeScale).safePositiveDp(min = 2f, max = 32f),
                            vertical = ((if (compact) 2.5f else 4f) * safeScale).safePositiveDp(min = 1f, max = 20f),
                        )
                },
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = fontFamily,
                fontWeight = resolveSmartDesktopFontWeight(textColor, FontWeight.SemiBold, globalWeight),
                fontSize = safeFontSp.sp,
                lineHeight = (safeFontSp * 1.15f).sp,
                shadow = textShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
