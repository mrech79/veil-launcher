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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

private fun lerpVerticalForecastAlpha(start: Float, stop: Float, fraction: Float): Float =
    (start + (stop - start) * fraction.safeCoerceIn(0f, 1f)).safeCoerceIn(0f, 1f)

/**
 * Compact standalone vertical 3-day forecast widget designed to sit neatly beside
 * the current-day weather widget without overlapping the date/time/battery row below it.
 *
 * Displays only the next 3 days (tomorrow through day + 3) in evenly spaced rows:
 * - Left: 3-letter day abbreviation (e.g., WED, THU, FRI)
 * - Center-left: compact volumetric weather condition icon
 * - Right: High / Low temperature with precipitation % directly beneath in the
 *   global luminous sky-blue/cyan accent token.
 *
 * Never renders a city name, respecting the compact forecast layout.
 */
@Composable
fun VerticalThreeDayForecastWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    backgroundMode: String = WeatherWidgetBackgroundMode.TRANSPARENT,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onRequestWeatherPermission: () -> Unit = {},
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
                lerpVerticalForecastAlpha(0.40f, 0.95f, glassFraction)
            } else {
                lerpVerticalForecastAlpha(0.22f, 0.93f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "vertical_three_day_glass_top",
    )
    val glassBottom by animateColorAsState(
        targetValue = cardBase.copy(
            alpha = if (isNightMode) {
                lerpVerticalForecastAlpha(0.44f, 0.96f, glassFraction)
            } else {
                lerpVerticalForecastAlpha(0.24f, 0.95f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "vertical_three_day_glass_bottom",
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
    val primaryShadow = tokens.primaryTextShadow
    val precipAccent = tokens.adaptiveAccentColor
    val precipTextShadow = tokens.accentTextShadow

    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 1
    val nextThreeDays = remember(locale) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale).take(3)
    }

    val cardShape = RoundedCornerShape(
        if (compact) 12.dp else (16f * outerSafeScale).safePositiveDp(default = 16f, min = 4f, max = 40f),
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
        else -> stringResource(R.string.widget_builtin_vertical_three_day_forecast)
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
            .semantics { contentDescription = actionDescription }
            .testTag("vertical_three_day_forecast_widget"),
    ) {
        val safeMaxWidth = maxWidth.safePositive(minDp = 1.dp, maxDp = 2000.dp)
        val isTight = compact || safeMaxWidth < 190.dp
        val hasBoundedHeight = constraints.hasBoundedHeight
        val safeScale = if (compact) {
            scale.safeWidgetScale(default = 1.0f, min = 0.45f, max = 1.35f)
        } else {
            computeResponsiveWidgetScale(
                maxWidth = safeMaxWidth,
                maxHeight = maxHeight,
                hasBoundedHeight = hasBoundedHeight,
                baselineWidthDp = 176f,
                baselineHeightDp = 128f,
                userFontScale = scale,
            )
        }
        val padScale = safeScale.safeWidgetScale(default = 1.0f, min = 0.66f, max = 1.32f)
        val hPad = ((if (isTight) 6f else 10f) * padScale).safePositiveDp(min = 2f, max = 32f)
        val vPad = ((if (isTight) 4f else 6f) * padScale).safePositiveDp(min = 1f, max = 24f)
        val rowGap = ((if (isTight) 4f else 6f) * padScale).safePositiveDp(min = 1f, max = 24f)

        val daySp = ((if (isTight) 11.5f else 13.5f) * safeScale).safeCoerceIn(6.5f, 40f)
        val iconSize = ((if (isTight) 22f else 27f) * safeScale.safeWidgetScale(min = 0.66f, max = 1.42f))
            .safePositiveDp(min = 12f, max = 72f)
        val highLowSp = ((if (isTight) 11f else 13f) * safeScale).safeCoerceIn(6.5f, 40f)
        val precipSp = ((if (isTight) 10.5f else 12f) * safeScale).safeCoerceIn(6.5f, 38f)

        Column(
            verticalArrangement = if (hasBoundedHeight) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.spacedBy(rowGap)
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(if (hasBoundedHeight) Modifier.fillMaxHeight() else Modifier)
                .padding(horizontal = hPad, vertical = vPad)
                .testTag("vertical_three_day_rows"),
        ) {
            nextThreeDays.forEachIndexed { idx, dayAbbr ->
                val forecast = loaded?.dailyForecasts?.getOrNull(idx + 1)
                val dayCode = forecast?.weatherCode ?: heroWeatherCode
                val highTemp = forecast?.temperatureMaxC ?: loaded?.temperatureC
                val lowTemp = forecast?.temperatureMinC ?: highTemp
                val precip = forecast?.precipitationProbabilityPercent ?: loaded?.humidityPercent
                val highLowText = if (highTemp != null && lowTemp != null) {
                    "${formatCompactDegree(highTemp, useFahrenheit, false)} / ${formatCompactDegree(lowTemp, useFahrenheit, false)}"
                } else {
                    "--° / --°"
                }
                val precipText = precip?.let { "$it%" } ?: "--%"

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = ((if (isTight) 1f else 1.5f) * padScale).dp)
                        .testTag("vertical_three_day_row_$idx"),
                ) {
                    // Left: 3-letter day label
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(0.30f),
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

                    // Center-left: compact weather condition icon (shifted slightly left for balance)
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(0.24f),
                    ) {
                        VeilShadowedWeatherArtwork(
                            weatherCode = dayCode,
                            isDay = true,
                            dropShadowEnabled = tokens.isTransparentBacked,
                            shadowColor = tokens.weatherArtworkShadowColor,
                            blurRadius = 4.dp,
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // Right: High / Low temp with precipitation % directly beneath in luminous sky-blue/cyan
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(0.46f),
                    ) {
                        Text(
                            text = highLowText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = secondaryFont,
                                fontWeight = resolveSmartDesktopFontWeight(primaryInk, FontWeight.SemiBold, globalWeight),
                                fontSize = highLowSp.sp,
                                lineHeight = (highLowSp * 1.16f).sp,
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
