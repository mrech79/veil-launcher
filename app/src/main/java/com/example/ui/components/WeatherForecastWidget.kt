package com.example.ui.components

import android.os.Build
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClockWidgetDefaults
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private fun lerpFrostedAlpha(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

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
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val density = LocalDensity.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT

    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val unifiedAdaptive = rememberAnimatedUnifiedAdaptiveContrast(
        boundsInScreen = widgetBoundsInRoot,
        adaptive = adaptiveContrast,
    )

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
    val safeScale = scale.coerceIn(0.60f, 1.25f)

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

    val primaryInkTarget = when {
        forceDarkPreviewCard -> Color(0xFFF6F9FE)
        isTransparent && !compact -> unifiedAdaptive.foregroundColor
        isTransparent -> Color(0xFFF6F9FE)
        else -> widgetVisuals?.effectiveContentColor ?: Color(0xFFF6F9FE)
    }
    val primaryInk by animateColorAsState(
        targetValue = primaryInkTarget,
        animationSpec = animSpec,
        label = "weather_four_day_primary_ink",
    )
    val secondaryInkTarget = when {
        forceDarkPreviewCard -> Color(0xFFD8E4F2)
        isTransparent && !compact -> unifiedAdaptive.secondaryForegroundColor
        isTransparent -> Color(0xFFF6F9FE).copy(alpha = 0.86f)
        else -> primaryInkTarget.copy(alpha = 0.80f)
    }
    val secondaryInk by animateColorAsState(
        targetValue = secondaryInkTarget,
        animationSpec = animSpec,
        label = "weather_four_day_secondary_ink",
    )
    val isLightInk = primaryInk.luminance() > 0.45f
    val mutedInk = primaryInk.copy(alpha = if (isTransparent) 0.76f else 0.64f)
    val dividerColor = primaryInk.copy(alpha = if (isTransparent) 0.34f else 0.20f)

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

    val transparentShadowBlurPx = with(density) { 5.dp.toPx() }
    val transparentShadowOffsetYPx = with(density) { 1.5.dp.toPx() }
    val transparentTextShadowBase = if (isLightInk) Color.Black else Color.White
    val primaryShadow = if (isTransparent) {
        Shadow(
            color = transparentTextShadowBase.copy(alpha = if (isLightInk) 0.72f else 0.66f),
            offset = Offset(0f, transparentShadowOffsetYPx),
            blurRadius = transparentShadowBlurPx,
        )
    } else {
        resolveSmartDesktopTextShadow(primaryInk)
    }
    val secondaryShadow = if (isTransparent) {
        Shadow(
            color = transparentTextShadowBase.copy(alpha = if (isLightInk) 0.64f else 0.58f),
            offset = Offset(0f, transparentShadowOffsetYPx),
            blurRadius = transparentShadowBlurPx,
        )
    } else {
        resolveSmartDesktopTextShadow(secondaryInk)
    }
    val mutedShadow = if (isTransparent) {
        Shadow(
            color = transparentTextShadowBase.copy(alpha = if (isLightInk) 0.58f else 0.52f),
            offset = Offset(0f, transparentShadowOffsetYPx),
            blurRadius = transparentShadowBlurPx,
        )
    } else {
        resolveSmartDesktopTextShadow(mutedInk)
    }
    // Weather artwork (clouds/sun/snow) is bright, so always use a soft dark drop shadow
    // in Transparent mode to keep icons legible over both bright and dark wallpapers.
    val weatherIconShadowColor = Color.Black.copy(alpha = if (isLightInk) 0.58f else 0.36f)
    val pinShadowColor = transparentTextShadowBase.copy(alpha = if (isLightInk) 0.65f else 0.55f)

    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 2
    val heroIsDay = loaded?.isDay ?: !isNightMode
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val todayHighC = todayForecast?.temperatureMaxC ?: loaded?.temperatureC
    val todayLowC = todayForecast?.temperatureMinC ?: todayHighC

    val nextDays = remember(locale, dateText) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale)
    }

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
                    drawLine(
                        color = Color.White.copy(alpha = if (isNightMode) 0.14f else 0.34f),
                        start = Offset(cardCorner.toPx() * 0.45f, 1.dp.toPx()),
                        end = Offset(size.width - cardCorner.toPx() * 0.45f, 1.dp.toPx()),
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
            .clickable {
                when (weatherState) {
                    is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                    else -> onOpenWeatherApp()
                }
            }
            .semantics { contentDescription = cardActionDescription }
            .testTag("weather_four_day_forecast_widget"),
    ) {
        val isTight = compact || maxWidth < 230.dp
        val outerHorizontalPad = if (isTight) 12.dp else (18f * safeScale).dp
        val outerVerticalPad = if (isTight) 10.dp else (16f * safeScale).dp
        val heroIconSize = if (isTight) {
            58.dp
        } else {
            (maxWidth * 0.30f).coerceIn(84.dp, 112.dp)
        }
        val forecastIconSize = if (isTight) 22.dp else (30f * safeScale).dp

        val tempFontSp = if (isTight) 30f else 46f * safeScale
        val unitFontSp = if (isTight) 14f else 21f * safeScale
        val conditionFontSp = if (isTight) 12f else 15f * safeScale
        val cityFontSp = if (isTight) 10.5f else 12.5f * safeScale
        val badgeFontSp = if (isTight) 10f else 11.5f * safeScale

        val unitSuffix = if (useFahrenheit) "F" else "C"
        val tempDisplayAnnotated = remember(
            loaded?.temperatureC,
            useFahrenheit,
            primaryInk,
            primaryShadow,
            tempFontSp,
            unitFontSp,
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
                            fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.Bold),
                            color = primaryInk,
                            shadow = primaryShadow,
                        ),
                    ) {
                        append("$value°")
                    }
                    withStyle(
                        SpanStyle(
                            fontSize = unitFontSp.sp,
                            fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold),
                            color = primaryInk.copy(alpha = 0.82f),
                            shadow = primaryShadow,
                        ),
                    ) {
                        append(unitSuffix)
                    }
                } else {
                    withStyle(
                        SpanStyle(
                            fontSize = tempFontSp.sp,
                            fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.Bold),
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
                        .padding(end = if (isTight) 8.dp else 12.dp),
                ) {
                    Text(
                        text = tempDisplayAnnotated,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = primaryFont,
                            lineHeight = (tempFontSp * 1.04f).sp,
                            letterSpacing = (-1.2).sp,
                            shadow = primaryShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("weather_four_day_current_temp"),
                    )

                    Spacer(modifier = Modifier.height(if (isTight) 2.dp else 4.dp))

                    Text(
                        text = conditionLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold),
                            fontSize = conditionFontSp.sp,
                            lineHeight = (conditionFontSp * 1.2f).sp,
                            shadow = primaryShadow,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = primaryInk.copy(alpha = 0.94f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("weather_four_day_condition"),
                    )

                    Spacer(modifier = Modifier.height(if (isTight) 3.dp else 5.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("weather_four_day_location_row"),
                    ) {
                        ShadowedLocationPinIcon(
                            tint = secondaryInk,
                            dropShadowEnabled = isTransparent,
                            shadowColor = pinShadowColor,
                            iconSize = (if (isTight) 11.5f else 13.5f * safeScale).dp,
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = cityLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(secondaryInk, FontWeight.Medium),
                                fontSize = cityFontSp.sp,
                                lineHeight = (cityFontSp * 1.2f).sp,
                                shadow = secondaryShadow,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            color = secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isTight) 6.dp else 9.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(
                            if (isTransparent) {
                                if (isTight) 9.dp else 12.dp
                            } else {
                                if (isTight) 5.dp else 7.dp
                            },
                        ),
                    ) {
                        TemperaturePillBadge(
                            text = stringResource(R.string.weather_high_badge, highTempValue),
                            textColor = primaryInk.copy(alpha = 0.94f),
                            backgroundColor = pillBackground,
                            borderColor = pillBorder,
                            fontFamily = secondaryFont,
                            fontSizeSp = badgeFontSp,
                            compact = isTight,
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
                            textShadow = secondaryShadow,
                            modifier = Modifier.testTag("weather_four_day_low_badge"),
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(heroIconSize),
                ) {
                    ShadowedWeatherArtwork(
                        weatherCode = heroWeatherCode,
                        isDay = heroIsDay,
                        dropShadowEnabled = isTransparent,
                        shadowColor = weatherIconShadowColor,
                        blurRadius = 5.dp,
                        modifier = Modifier
                            .size(heroIconSize)
                            .testTag("weather_four_day_hero_icon"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isTight) 10.dp else 14.dp))

            // Subtle horizontal divider with uppercase "4-DAY FORECAST" label
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_four_day_divider"),
            ) {
                AdaptiveDividerLine(
                    color = dividerColor,
                    dropShadowEnabled = isTransparent,
                    shadowColor = transparentTextShadowBase.copy(alpha = if (isLightInk) 0.32f else 0.28f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.weather_four_day_forecast_label),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(mutedInk, FontWeight.SemiBold),
                        fontSize = (if (isTight) 8.5f else 10f * safeScale).sp,
                        letterSpacing = 1.2.sp,
                        shadow = mutedShadow,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = mutedInk,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = if (isTight) 7.dp else 10.dp),
                )
                AdaptiveDividerLine(
                    color = dividerColor,
                    dropShadowEnabled = isTransparent,
                    shadowColor = transparentTextShadowBase.copy(alpha = if (isLightInk) 0.32f else 0.28f),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(if (isTight) 8.dp else 11.dp))

            // Bottom Section: 4 evenly spaced daily forecast columns (tomorrow through day + 4)
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isTight) 2.dp else 4.dp),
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
                        Text(
                            text = dayAbbr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(secondaryInk, FontWeight.SemiBold),
                                fontSize = (if (isTight) 9f else 11f * safeScale).sp,
                                letterSpacing = 0.6.sp,
                                shadow = secondaryShadow,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            color = secondaryInk,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(modifier = Modifier.height(if (isTight) 3.dp else 5.dp))
                        ShadowedWeatherArtwork(
                            weatherCode = dayCode,
                            isDay = true,
                            dropShadowEnabled = isTransparent,
                            shadowColor = weatherIconShadowColor,
                            blurRadius = 4.5.dp,
                            modifier = Modifier.size(forecastIconSize),
                        )
                        Spacer(modifier = Modifier.height(if (isTight) 3.dp else 5.dp))
                        Text(
                            text = dayHigh,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold),
                                fontSize = (if (isTight) 10.5f else 13f * safeScale).sp,
                                shadow = primaryShadow,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            color = primaryInk,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = dayLow,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(mutedInk, FontWeight.Medium),
                                fontSize = (if (isTight) 9f else 11f * safeScale).sp,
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
private fun AdaptiveDividerLine(
    color: Color,
    dropShadowEnabled: Boolean,
    shadowColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(0.75.dp)
            .then(
                if (dropShadowEnabled) {
                    Modifier.drawBehind {
                        val haloH = 4.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, shadowColor, Color.Transparent),
                                startY = -haloH * 0.35f,
                                endY = size.height + haloH * 0.65f,
                            ),
                            topLeft = Offset(0f, -haloH * 0.35f),
                            size = size.copy(height = size.height + haloH),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .background(color),
    )
}

@Composable
private fun ShadowedLocationPinIcon(
    tint: Color,
    dropShadowEnabled: Boolean,
    shadowColor: Color,
    iconSize: Dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(iconSize),
    ) {
        if (dropShadowEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = shadowColor,
                    modifier = Modifier
                        .size(iconSize)
                        .offset(y = 1.dp)
                        .blur(radius = 4.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = shadowColor.copy(alpha = shadowColor.alpha * 0.6f),
                    modifier = Modifier
                        .size(iconSize)
                        .offset(y = 1.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun ShadowedWeatherArtwork(
    weatherCode: Int,
    isDay: Boolean,
    dropShadowEnabled: Boolean,
    shadowColor: Color,
    blurRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val shadowPaint = remember(shadowColor) {
        Paint().apply {
            colorFilter = ColorFilter.tint(shadowColor, BlendMode.SrcIn)
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier,
    ) {
        if (dropShadowEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(y = 1.5.dp)
                        .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .drawWithContent {
                            drawIntoCanvas { canvas ->
                                canvas.saveLayer(Rect(Offset.Zero, size), shadowPaint)
                                drawContent()
                                canvas.restore()
                            }
                        },
                ) {
                    VolumetricWeatherArtwork(
                        weatherCode = weatherCode,
                        isDay = isDay,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val center = Offset(size.width * 0.5f, size.height * 0.54f)
                            val radius = size.minDimension * 0.56f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        shadowColor.copy(alpha = shadowColor.alpha * 0.65f),
                                        shadowColor.copy(alpha = shadowColor.alpha * 0.25f),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = radius,
                                ),
                                radius = radius,
                                center = center,
                            )
                        },
                )
            }
        }
        VolumetricWeatherArtwork(
            weatherCode = weatherCode,
            isDay = isDay,
            modifier = Modifier.matchParentSize(),
        )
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
    textShadow: Shadow?,
    modifier: Modifier = Modifier,
) {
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
                            horizontal = if (compact) 7.dp else 9.dp,
                            vertical = if (compact) 2.5.dp else 4.dp,
                        )
                },
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = fontFamily,
                fontWeight = resolveSmartDesktopFontWeight(textColor, FontWeight.SemiBold),
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.15f).sp,
                shadow = textShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
