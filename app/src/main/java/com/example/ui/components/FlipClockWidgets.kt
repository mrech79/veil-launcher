package com.example.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.ClockWidgetDefaults
import com.example.model.WeatherState
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import java.util.Calendar
import java.util.Locale

private fun lerpGlassAlpha(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

@Composable
fun FlipForecastClockWidget(
    timeText: String,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    isPreview: Boolean = false,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    showBattery: Boolean = false,
    batteryPercent: Int = 100,
    isCharging: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val isLightWallpaper = LocalIsLightWallpaper.current
    val wallpaperTint = LocalWallpaperTint.current
    val glassFraction = glassOpacity.coerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )

    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val tileTop by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF212630) else Color(0xFFFAFBFD),
        animationSpec = animSpec,
        label = "flip_tile_top",
    )
    val tileBottom by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF0C0F14) else Color(0xFFCCD3DF),
        animationSpec = animSpec,
        label = "flip_tile_bottom",
    )
    val tileDigitColor by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFFF2F6FC) else Color(0xFF141820),
        animationSpec = animSpec,
        label = "flip_tile_digit",
    )
    val tileBorderColor by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF38404F) else Color(0xFF8C96A6),
        animationSpec = animSpec,
        label = "flip_tile_border",
    )

    // Unified translucent frosted-glass housing pulling in wallpaper tint, controlled solely by glassOpacity
    val unifiedGlassBase = remember(isNightMode, isLightWallpaper, wallpaperTint) {
        when {
            isNightMode -> lerp(Color(0xFF0B111B), wallpaperTint, 0.24f)
            isLightWallpaper -> lerp(Color(0xFFEAF2FA), wallpaperTint, 0.44f)
            else -> lerp(Color(0xFF0F1724), wallpaperTint, 0.30f)
        }
    }
    val unifiedTopAlpha = if (isNightMode) {
        lerpGlassAlpha(0.38f, 0.88f, glassFraction)
    } else {
        lerpGlassAlpha(0.12f, 0.75f, glassFraction)
    }
    val unifiedBottomAlpha = if (isNightMode) {
        lerpGlassAlpha(0.35f, 0.83f, glassFraction)
    } else {
        lerpGlassAlpha(0.10f, 0.70f, glassFraction)
    }
    val glassTop by animateColorAsState(
        targetValue = unifiedGlassBase.copy(alpha = unifiedTopAlpha),
        animationSpec = animSpec,
        label = "flip_unified_glass_top",
    )
    val glassBottom by animateColorAsState(
        targetValue = unifiedGlassBase.copy(alpha = unifiedBottomAlpha),
        animationSpec = animSpec,
        label = "flip_unified_glass_bottom",
    )

    // Adaptive text colors inside the translucent unified glass housing (always 100% foreground opacity)
    val useLightTextOnUnifiedGlass = isPreview || isNightMode || !isLightWallpaper
    val stripTextPrimary by animateColorAsState(
        targetValue = if (useLightTextOnUnifiedGlass) Color(0xFFF6F9FE) else Color(0xFF121923),
        animationSpec = animSpec,
        label = "flip_strip_text_primary",
    )
    val stripTextSecondary by animateColorAsState(
        targetValue = if (useLightTextOnUnifiedGlass) Color(0xFFD5E0ED) else Color(0xFF283546),
        animationSpec = animSpec,
        label = "flip_strip_text_secondary",
    )
    val stripPrimaryTextShadow = resolveSmartDesktopTextShadow(stripTextPrimary)
    val stripSecondaryTextShadow = resolveSmartDesktopTextShadow(stripTextSecondary)

    // Dark-tinted translucent glass for the 4-day forecast cards (tint only; foreground stays 100%)
    val forecastCardBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF070B12), wallpaperTint, 0.10f)
        } else {
            lerp(Color(0xFF0D1420), wallpaperTint, 0.18f)
        }
    }
    val forecastCardTop by animateColorAsState(
        targetValue = forecastCardBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.35f, 0.86f, glassFraction)
            } else {
                lerpGlassAlpha(0.10f, 0.72f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "flip_forecast_card_top",
    )
    val forecastCardBottom by animateColorAsState(
        targetValue = forecastCardBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.38f, 0.88f, glassFraction)
            } else {
                lerpGlassAlpha(0.10f, 0.66f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "flip_forecast_card_bottom",
    )
    val forecastTextPrimary = Color(0xFFF5F8FD)
    val forecastTextSecondary = Color(0xFFD2DCE8)
    val forecastPrimaryShadow = resolveSmartDesktopTextShadow(forecastTextPrimary)
    val forecastSecondaryShadow = resolveSmartDesktopTextShadow(forecastTextSecondary)
    val precipAccent by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF63BEFA) else Color(0xFF7FD0FF),
        animationSpec = animSpec,
        label = "flip_precip_accent",
    )
    val precipTextShadow = resolveSmartDesktopTextShadow(precipAccent)

    val timeParts = remember(timeText, is24Hour, locale) {
        extractFlipClockTimeParts(timeText = timeText, is24Hour = is24Hour, locale = locale)
    }
    val nextDays = remember(timeText, locale) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale)
    }
    val safeScale = scale.coerceIn(0.42f, 1.25f)
    val fallbackCity = stringResource(R.string.weather_local_fallback)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClockClick,
            )
            .testTag("flip_forecast_clock_widget"),
    ) {
        val compact = isPreview || maxWidth < 210.dp || scale <= 0.50f
        val tileHorizontalInset = if (compact) 4.dp else 10.dp
        val tileGap = if (compact) 5.dp else 10.dp
        val tileWidth = ((maxWidth - tileHorizontalInset * 2 - tileGap) / 2f).coerceAtLeast(36.dp)
        val tileAspectRatio = if (compact) 1.44f else 1.28f
        val tileHeight = tileWidth / tileAspectRatio
        val digitFontSize = (tileHeight.value * 0.88f).sp
        val amPmSize = (if (compact) 6.5f else 12.5f * safeScale).sp
        val tileCorner = if (compact) 7.dp else (14f * safeScale).dp
        val glassCorner = if (compact) 9.dp else (18f * safeScale).dp
        val weatherIconSize = if (compact) 18.dp else (38f * safeScale).dp

        val loaded = weatherState as? WeatherState.Loaded
        val heroWeatherCode = loaded?.weatherCode ?: 1
        val heroIsDay = loaded?.isDay ?: !isNightMode
        val (cityLabel, _) = remember(loaded?.cityName, loaded?.countryCode, fallbackCity) {
            formatCityLabels(loaded?.cityName, loaded?.countryCode, fallbackCity)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Unified frosted-glass housing spanning behind lower flip tiles + weather/date strip
            Box(modifier = Modifier.fillMaxWidth()) {
                val unifiedGlassShape = RoundedCornerShape(glassCorner)
                val unifiedGlassBrush = Brush.verticalGradient(colors = listOf(glassTop, glassBottom))
                val unifiedGlassBorder = if (isNightMode) {
                    Color.White.copy(alpha = 0.16f)
                } else {
                    Color.White.copy(alpha = 0.34f)
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = tileHeight * 0.45f)
                        .clip(unifiedGlassShape)
                        .background(unifiedGlassBrush)
                        .border(width = 1.dp, color = unifiedGlassBorder, shape = unifiedGlassShape)
                        .drawBehind {
                            // Subtle frosted upper specular rim inside the unified housing
                            drawLine(
                                color = Color.White.copy(alpha = if (isNightMode) 0.14f else 0.38f),
                                start = Offset(glassCorner.toPx() * 0.45f, 1.dp.toPx()),
                                end = Offset(size.width - glassCorner.toPx() * 0.45f, 1.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        },
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(tileGap),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = tileHorizontalInset),
                    ) {
                        MechanicalSplitFlapTile(
                            digitText = timeParts.hour2Digit,
                            digitColor = tileDigitColor,
                            topSurfaceColor = tileTop,
                            bottomSurfaceColor = tileBottom,
                            borderColor = tileBorderColor,
                            isNightMode = isNightMode,
                            showMechanicalHinges = true,
                            showLayeredCardStack = true,
                            cornerRadius = tileCorner,
                            fontFamily = primaryFont,
                            digitFontSize = digitFontSize,
                            digitFontWeight = FontWeight.Black,
                            amPmText = null,
                            amPmSize = amPmSize,
                            modifier = Modifier
                                .weight(1f)
                                .height(tileHeight),
                        )
                        MechanicalSplitFlapTile(
                            digitText = timeParts.minute2Digit,
                            digitColor = tileDigitColor,
                            topSurfaceColor = tileTop,
                            bottomSurfaceColor = tileBottom,
                            borderColor = tileBorderColor,
                            isNightMode = isNightMode,
                            showMechanicalHinges = true,
                            showLayeredCardStack = true,
                            cornerRadius = tileCorner,
                            fontFamily = primaryFont,
                            digitFontSize = digitFontSize,
                            digitFontWeight = FontWeight.Black,
                            amPmText = timeParts.amPm,
                            amPmSize = amPmSize,
                            modifier = Modifier
                                .weight(1f)
                                .height(tileHeight),
                        )
                    }

                    // Weather & Date Metadata Strip sitting directly inside the unified frosted glass surface
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    when (weatherState) {
                                        is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                                        else -> onOpenWeatherApp()
                                    }
                                },
                            )
                            .padding(
                                start = if (compact) 8.dp else 14.dp,
                                end = if (compact) 8.dp else 14.dp,
                                top = if (compact) 6.dp else 13.dp,
                                bottom = if (compact) 5.dp else 11.dp,
                            )
                            .testTag("flip_forecast_weather_strip"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = timeParts.dateShortText,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.Bold),
                                            fontSize = (if (compact) 7f else 14.5f * safeScale).sp,
                                            shadow = stripPrimaryTextShadow,
                                        ),
                                        color = stripTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (showBattery) {
                                        FlipWidgetBatteryInline(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            color = stripTextPrimary.copy(alpha = 0.90f),
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                            iconSize = if (compact) 8.dp else (14f * safeScale).dp,
                                            fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.SemiBold),
                                            textShadow = stripPrimaryTextShadow,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(if (compact) 1.dp else 3.dp))
                                when (weatherState) {
                                    is WeatherState.NeedsPermission -> {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocationOn,
                                                contentDescription = stringResource(R.string.cd_weather_icon),
                                                tint = stripTextSecondary,
                                                modifier = Modifier.size(if (compact) 8.dp else 13.dp),
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = stringResource(R.string.weather_tap_enable),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = secondaryFont,
                                                    fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                    fontSize = (if (compact) 6f else 12f * safeScale).sp,
                                                    shadow = stripSecondaryTextShadow,
                                                ),
                                                color = stripTextSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }

                                    is WeatherState.Loaded -> {
                                        Text(
                                            text = formatWindSummary(
                                                windSpeedKmh = weatherState.windSpeedKmh,
                                                windDirectionDegrees = weatherState.windDirectionDegrees,
                                                useFahrenheit = useFahrenheit,
                                                locale = locale,
                                            ),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                shadow = stripSecondaryTextShadow,
                                            ),
                                            color = stripTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    WeatherState.Loading -> {
                                        Text(
                                            text = stringResource(R.string.weather_loading),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                fontSize = (if (compact) 6f else 12f * safeScale).sp,
                                                shadow = stripSecondaryTextShadow,
                                            ),
                                            color = stripTextSecondary,
                                            maxLines = 1,
                                        )
                                    }

                                    WeatherState.Unavailable -> {
                                        Text(
                                            text = stringResource(R.string.weather_unavailable),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                fontSize = (if (compact) 6f else 12f * safeScale).sp,
                                                shadow = stripSecondaryTextShadow,
                                            ),
                                            color = stripTextSecondary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(if (compact) 6.dp else 12.dp))

                            Column(
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text(
                                    text = if (loaded != null) {
                                        formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = true)
                                    } else {
                                        "--°"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = secondaryFont,
                                        fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.Bold),
                                        fontSize = (if (compact) 9.5f else 22f * safeScale).sp,
                                        shadow = stripPrimaryTextShadow,
                                    ),
                                    color = stripTextPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (loaded != null) cityLabel else fallbackCity,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = secondaryFont,
                                        fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                        fontSize = (if (compact) 6f else 13f * safeScale).sp,
                                        shadow = stripSecondaryTextShadow,
                                    ),
                                    color = stripTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = if (compact) 64.dp else (112f * safeScale).dp),
                                )
                            }
                        }
                    }
                }

                // Centered 38dp Volumetric Weather Icon anchored slightly higher into the tile gap
                VolumetricWeatherArtwork(
                    weatherCode = heroWeatherCode,
                    isDay = heroIsDay,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = tileHeight - weatherIconSize * 0.72f)
                        .size(weatherIconSize)
                        .zIndex(2f),
                )
            }

            if (!compact) {
                Spacer(modifier = Modifier.height(8.dp))
                // Bottom 4-Day Forecast Row (sleeker, narrower cards with dark-tinted translucent glass)
                val cardBrush = Brush.verticalGradient(colors = listOf(forecastCardTop, forecastCardBottom))
                val cardShape = RoundedCornerShape((11f * safeScale).dp)
                val borderColor = if (isNightMode) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.24f)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .testTag("flip_forecast_daily_row"),
                ) {
                    nextDays.forEachIndexed { idx, dayAbbr ->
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

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(cardShape)
                                .background(cardBrush)
                                .border(0.85.dp, borderColor, cardShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onOpenWeatherApp,
                                )
                                .padding(horizontal = 3.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = dayAbbr,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(forecastTextPrimary, FontWeight.SemiBold),
                                    fontSize = (11.5f * safeScale).sp,
                                    shadow = forecastPrimaryShadow,
                                ),
                                color = forecastTextPrimary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            VolumetricWeatherArtwork(
                                weatherCode = dayCode,
                                isDay = idx != 2,
                                modifier = Modifier.size((27f * safeScale).dp),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = shortWeatherConditionLabel(dayCode),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(forecastTextSecondary, FontWeight.Normal),
                                    fontSize = (9.5f * safeScale).sp,
                                    shadow = forecastSecondaryShadow,
                                ),
                                color = forecastTextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = highLowText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(forecastTextPrimary, FontWeight.SemiBold),
                                    fontSize = (10.5f * safeScale).sp,
                                    shadow = forecastPrimaryShadow,
                                ),
                                color = forecastTextPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = precipText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(precipAccent, FontWeight.SemiBold),
                                    fontSize = (10.5f * safeScale).sp,
                                    shadow = precipTextShadow,
                                ),
                                color = precipAccent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompactFlipGlassClockWidget(
    timeText: String,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    isPreview: Boolean = false,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    showBattery: Boolean = false,
    batteryPercent: Int = 100,
    isCharging: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val isNightMode = LocalAdaptiveContrast.current.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val glassFraction = glassOpacity.coerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )

    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val tileTop by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFFE3E7EE) else Color(0xFFFAFBFD),
        animationSpec = animSpec,
        label = "compact_flip_tile_top",
    )
    val tileBottom by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFFAEB6C4) else Color(0xFFC6CDD8),
        animationSpec = animSpec,
        label = "compact_flip_tile_bottom",
    )

    // Translucent smoked-glass vertical gradient: background tint controlled by glassOpacity, wallpaper hue preserved
    val smokedTopBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF0A0F18), wallpaperTint, 0.14f)
        } else {
            lerp(Color(0xFF101722), wallpaperTint, 0.22f)
        }
    }
    val smokedMidBase = remember(isNightMode, wallpaperTint) {
        lerp(Color(0xFF090D14), wallpaperTint, if (isNightMode) 0.08f else 0.14f)
    }
    val smokedBottomBase = remember(isNightMode, wallpaperTint) {
        lerp(Color(0xFF04060A), wallpaperTint, if (isNightMode) 0.05f else 0.08f)
    }
    val smokedGlassTop by animateColorAsState(
        targetValue = smokedTopBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.35f, 0.78f, glassFraction)
            } else {
                lerpGlassAlpha(0.10f, 0.62f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_flip_glass_top",
    )
    val smokedGlassMid by animateColorAsState(
        targetValue = smokedMidBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.40f, 0.84f, glassFraction)
            } else {
                lerpGlassAlpha(0.13f, 0.70f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_flip_glass_mid",
    )
    val smokedGlassBottom by animateColorAsState(
        targetValue = smokedBottomBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.45f, 0.88f, glassFraction)
            } else {
                lerpGlassAlpha(0.16f, 0.75f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_flip_glass_bottom",
    )
    val footerLightShadow = resolveSmartDesktopTextShadow(Color.White)

    val timeParts = remember(timeText, is24Hour, locale) {
        extractFlipClockTimeParts(timeText = timeText, is24Hour = is24Hour, locale = locale)
    }
    val safeScale = scale.coerceIn(0.42f, 1.25f)
    val fallbackCity = stringResource(R.string.weather_local_fallback)
    val loaded = weatherState as? WeatherState.Loaded
    val (shortCity, _) = remember(loaded?.cityName, loaded?.countryCode, fallbackCity) {
        formatCityLabels(loaded?.cityName, loaded?.countryCode, fallbackCity)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClockClick,
            )
            .testTag("compact_flip_glass_clock_widget"),
    ) {
        val compact = isPreview || maxWidth < 210.dp || scale <= 0.50f
        val topCardInset = if (compact) 8.dp else 18.dp
        val tileHorizontalInset = if (compact) 10.dp else 22.dp
        val tileGap = if (compact) 8.dp else 16.dp
        val smokedCorner = if (compact) 10.dp else (18f * safeScale).dp
        val tileCorner = if (compact) 6.dp else (11f * safeScale).dp
        val tileHeight = if (compact) 44.dp else (114f * safeScale).dp
        val weatherIconSize = if (compact) 26.dp else (64f * safeScale).dp

        val smokedShape = RoundedCornerShape(smokedCorner)
        val smokedBrush = Brush.verticalGradient(
            0.00f to smokedGlassTop,
            0.46f to smokedGlassMid,
            1.00f to smokedGlassBottom,
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            // Lower Curved Dark Smoked-Glass Backing Plate with drop shadow & inward edge shading
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topCardInset)
                    .drawBehind {
                        // Soft curved bottom drop shadow beneath the backing plate
                        val radiusPx = smokedCorner.toPx()
                        val shadowInset = if (compact) 3.dp.toPx() else 7.dp.toPx()
                        val shadowDrop = if (compact) 2.5.dp.toPx() else 6.dp.toPx()
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.08f),
                                    Color.Black.copy(alpha = 0.42f),
                                ),
                                startY = size.height * 0.5f,
                                endY = size.height + shadowDrop,
                            ),
                            topLeft = Offset(shadowInset, shadowDrop),
                            size = Size((size.width - shadowInset * 2f).coerceAtLeast(1f), size.height),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                    },
            ) {
                Surface(
                    shape = smokedShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(smokedShape)
                        .background(smokedBrush)
                        .drawBehind {
                            // Subtle inward left/right edge shading for curved dimensional bend
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Black.copy(alpha = 0.26f),
                                    0.12f to Color.Transparent,
                                    0.88f to Color.Transparent,
                                    1.00f to Color.Black.copy(alpha = 0.26f),
                                ),
                            )
                            // Top rim inner highlight + bottom inner bevel
                            drawLine(
                                color = Color.White.copy(alpha = 0.26f),
                                start = Offset(smokedCorner.toPx() * 0.45f, 1.dp.toPx()),
                                end = Offset(size.width - smokedCorner.toPx() * 0.45f, 1.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                            drawLine(
                                color = Color.Black.copy(alpha = 0.36f),
                                start = Offset(smokedCorner.toPx() * 0.45f, size.height - 1.dp.toPx()),
                                end = Offset(size.width - smokedCorner.toPx() * 0.45f, size.height - 1.dp.toPx()),
                                strokeWidth = 1.2.dp.toPx(),
                            )
                        },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Spacer reserving space for the overlapping top silver flip tiles
                        Spacer(modifier = Modifier.height(if (compact) 36.dp else (98f * safeScale).dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        when (weatherState) {
                                            is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                                            else -> onOpenWeatherApp()
                                        }
                                    },
                                )
                                .padding(
                                    horizontal = if (compact) 8.dp else 16.dp,
                                    vertical = if (compact) 5.dp else 12.dp,
                                )
                                .testTag("compact_flip_weather_footer"),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                when (weatherState) {
                                    is WeatherState.NeedsPermission -> {
                                        Text(
                                            text = stringResource(R.string.weather_tap_enable),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
                                                fontSize = (if (compact) 7.5f else 15f * safeScale).sp,
                                                shadow = footerLightShadow,
                                            ),
                                            color = Color.White.copy(alpha = 0.94f),
                                            maxLines = 1,
                                        )
                                        if (showBattery) {
                                            FlipWidgetBatteryInline(
                                                batteryPercent = batteryPercent,
                                                isCharging = isCharging,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontFamily = secondaryFont,
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                iconSize = if (compact) 7.5.dp else (13f * safeScale).dp,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
                                                textShadow = footerLightShadow,
                                                showLeadingBullet = false,
                                            )
                                        }
                                    }

                                    is WeatherState.Loaded -> {
                                        Text(
                                            text = shortCity,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
                                                fontSize = (if (compact) 7.5f else 15.5f * safeScale).sp,
                                                shadow = footerLightShadow,
                                            ),
                                            color = Color.White.copy(alpha = 0.96f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = weatherState.summary,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = secondaryFont,
                                                    fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                    fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                                    shadow = footerLightShadow,
                                                ),
                                                color = Color.White.copy(alpha = 0.82f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (showBattery) {
                                                FlipWidgetBatteryInline(
                                                    batteryPercent = batteryPercent,
                                                    isCharging = isCharging,
                                                    color = Color.White.copy(alpha = 0.82f),
                                                    fontFamily = secondaryFont,
                                                    fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                    iconSize = if (compact) 7.5.dp else (13f * safeScale).dp,
                                                    fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
                                                    textShadow = footerLightShadow,
                                                )
                                            }
                                        }
                                    }

                                    WeatherState.Loading -> {
                                        Text(
                                            text = stringResource(R.string.weather_loading),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                                shadow = footerLightShadow,
                                            ),
                                            color = Color.White.copy(alpha = 0.82f),
                                            maxLines = 1,
                                        )
                                        if (showBattery) {
                                            FlipWidgetBatteryInline(
                                                batteryPercent = batteryPercent,
                                                isCharging = isCharging,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontFamily = secondaryFont,
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                iconSize = if (compact) 7.5.dp else (13f * safeScale).dp,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
                                                textShadow = footerLightShadow,
                                                showLeadingBullet = false,
                                            )
                                        }
                                    }

                                    WeatherState.Unavailable -> {
                                        Text(
                                            text = stringResource(R.string.weather_unavailable),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                                shadow = footerLightShadow,
                                            ),
                                            color = Color.White.copy(alpha = 0.82f),
                                            maxLines = 1,
                                        )
                                        if (showBattery) {
                                            FlipWidgetBatteryInline(
                                                batteryPercent = batteryPercent,
                                                isCharging = isCharging,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontFamily = secondaryFont,
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                iconSize = if (compact) 7.5.dp else (13f * safeScale).dp,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
                                                textShadow = footerLightShadow,
                                                showLeadingBullet = false,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(if (compact) 22.dp else 58.dp))

                            if (loaded != null) {
                                val today = loaded.dailyForecasts.firstOrNull()
                                val todayHigh = today?.temperatureMaxC ?: loaded.temperatureC
                                val todayLow = today?.temperatureMinC ?: loaded.temperatureC
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                                ) {
                                    Text(
                                        text = formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = false),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                            fontSize = (if (compact) 11f else 28f * safeScale).sp,
                                            shadow = footerLightShadow,
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatCompactDegree(todayHigh, useFahrenheit, includeUnit = false),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                shadow = footerLightShadow,
                                            ),
                                            color = Color.White.copy(alpha = 0.92f),
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = formatCompactDegree(todayLow, useFahrenheit, includeUnit = false),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = secondaryFont,
                                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                                shadow = footerLightShadow,
                                            ),
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Elevated Silver-White Metallic Split-Flap Tiles
            Row(
                horizontalArrangement = Arrangement.spacedBy(tileGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = tileHorizontalInset)
                    .zIndex(1f),
            ) {
                val compactTileDigitSize = (if (compact) 31f else 88f * safeScale).sp
                val compactHeaderSize = (if (compact) 6f else 12.5f * safeScale).sp
                val compactAmPmSize = (if (compact) 6f else 11.5f * safeScale).sp
                val digitTopOffset = if (compact) 7.dp else (14f * safeScale).dp

                MechanicalSplitFlapTile(
                    digitText = timeParts.hourCompact,
                    topHeaderText = timeParts.weekdayFullText,
                    digitColor = Color(0xFF141820),
                    headerColor = Color(0xFF2B323F),
                    topSurfaceColor = tileTop,
                    bottomSurfaceColor = tileBottom,
                    borderColor = Color.White.copy(alpha = 0.78f),
                    isNightMode = false,
                    showMechanicalHinges = false,
                    showLayeredCardStack = false,
                    cornerRadius = tileCorner,
                    fontFamily = primaryFont,
                    headerFontFamily = secondaryFont,
                    digitFontSize = compactTileDigitSize,
                    digitFontWeight = FontWeight.ExtraBold,
                    digitTopPadding = digitTopOffset,
                    headerFontSize = compactHeaderSize,
                    amPmText = null,
                    amPmSize = compactAmPmSize,
                    modifier = Modifier
                        .weight(1f)
                        .height(tileHeight),
                )
                MechanicalSplitFlapTile(
                    digitText = timeParts.minute2Digit,
                    topHeaderText = timeParts.monthDayText,
                    digitColor = Color(0xFF141820),
                    headerColor = Color(0xFF2B323F),
                    topSurfaceColor = tileTop,
                    bottomSurfaceColor = tileBottom,
                    borderColor = Color.White.copy(alpha = 0.78f),
                    isNightMode = false,
                    showMechanicalHinges = false,
                    showLayeredCardStack = false,
                    cornerRadius = tileCorner,
                    fontFamily = primaryFont,
                    headerFontFamily = secondaryFont,
                    digitFontSize = compactTileDigitSize,
                    digitFontWeight = FontWeight.ExtraBold,
                    digitTopPadding = digitTopOffset,
                    headerFontSize = compactHeaderSize,
                    amPmText = timeParts.amPm,
                    amPmSize = compactAmPmSize,
                    modifier = Modifier
                        .weight(1f)
                        .height(tileHeight),
                )
            }

            // Centered Volumetric Weather Icon overlapping lower center gap between tiles
            VolumetricWeatherArtwork(
                weatherCode = loaded?.weatherCode ?: 3,
                isDay = loaded?.isDay ?: !isNightMode,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = if (compact) (-5).dp else (-10).dp)
                    .size(weatherIconSize)
                    .zIndex(2f),
            )
        }
    }
}

@Composable
private fun FlipWidgetBatteryInline(
    batteryPercent: Int,
    isCharging: Boolean,
    color: Color,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    iconSize: Dp,
    fontWeight: FontWeight = FontWeight.Medium,
    textShadow: Shadow? = null,
    showLeadingBullet: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showLeadingBullet) {
            Text(
                text = " • ",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = fontFamily,
                    fontWeight = fontWeight,
                    fontSize = fontSize,
                    shadow = textShadow,
                ),
                color = color.copy(alpha = (color.alpha * 0.85f).coerceIn(0f, 1f)),
                maxLines = 1,
            )
        }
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
            tint = color,
            modifier = Modifier.size(iconSize),
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = "$batteryPercent%",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                fontSize = fontSize,
                shadow = textShadow,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun MechanicalSplitFlapTile(
    digitText: String,
    digitColor: Color,
    topSurfaceColor: Color,
    bottomSurfaceColor: Color,
    borderColor: Color,
    isNightMode: Boolean,
    showMechanicalHinges: Boolean,
    cornerRadius: Dp,
    fontFamily: FontFamily,
    digitFontSize: TextUnit,
    amPmText: String?,
    amPmSize: TextUnit,
    modifier: Modifier = Modifier,
    showLayeredCardStack: Boolean = false,
    digitFontWeight: FontWeight = FontWeight.ExtraBold,
    digitTopPadding: Dp = 0.dp,
    topHeaderText: String? = null,
    headerColor: Color = digitColor.copy(alpha = 0.85f),
    headerFontFamily: FontFamily = fontFamily,
    headerFontSize: TextUnit = amPmSize,
) {
    val tileShape = RoundedCornerShape(cornerRadius)
    val tileBrush = Brush.verticalGradient(
        0.00f to topSurfaceColor,
        0.49f to topSurfaceColor.copy(alpha = 0.96f),
        0.51f to bottomSurfaceColor.copy(alpha = 0.96f),
        1.00f to bottomSurfaceColor,
    )

    Box(
        modifier = modifier
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val stackScale = if (cornerRadius < 8.dp) 0.55f else 1f
                if (showLayeredCardStack) {
                    val lip2Offset = 3.dp.toPx() * stackScale
                    val lip2Inset = 1.6.dp.toPx() * stackScale
                    val lip1Offset = 1.5.dp.toPx() * stackScale
                    val lip1Inset = 0.8.dp.toPx() * stackScale

                    // Drop shadow beneath the stacked flaps
                    drawRoundRect(
                        color = Color.Black.copy(alpha = if (isNightMode) 0.50f else 0.28f),
                        topLeft = Offset(0f, lip2Offset + 2.2.dp.toPx() * stackScale),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                    // Lower stacked flap lip (~3dp offset)
                    drawRoundRect(
                        color = lerp(bottomSurfaceColor, Color.Black, if (isNightMode) 0.44f else 0.26f),
                        topLeft = Offset(lip2Inset, lip2Offset),
                        size = Size((size.width - lip2Inset * 2f).coerceAtLeast(1f), size.height),
                        cornerRadius = CornerRadius(radiusPx * 0.92f, radiusPx * 0.92f),
                    )
                    // Upper stacked flap lip (~1.5dp offset)
                    drawRoundRect(
                        color = lerp(bottomSurfaceColor, Color.Black, if (isNightMode) 0.24f else 0.12f),
                        topLeft = Offset(lip1Inset, lip1Offset),
                        size = Size((size.width - lip1Inset * 2f).coerceAtLeast(1f), size.height),
                        cornerRadius = CornerRadius(radiusPx * 0.96f, radiusPx * 0.96f),
                    )
                } else {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = if (isNightMode) 0.45f else 0.30f),
                        topLeft = Offset(0f, 3.dp.toPx() * stackScale),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                }
            }
            .clip(tileShape)
            .background(tileBrush)
            .border(width = 1.dp, color = borderColor, shape = tileShape)
            .drawBehind {
                // Subtle vertical metallic sheen / gloss highlight across the upper flap
                val upperFlapHeight = size.height * 0.495f
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.White.copy(alpha = if (isNightMode) 0.15f else 0.42f),
                        0.45f to Color.White.copy(alpha = if (isNightMode) 0.05f else 0.14f),
                        1.00f to Color.Transparent,
                        startY = 0f,
                        endY = upperFlapHeight,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, upperFlapHeight),
                )
                // Glossy inner top rim highlight
                drawLine(
                    color = Color.White.copy(alpha = if (isNightMode) 0.20f else 0.76f),
                    start = Offset(cornerRadius.toPx() * 0.4f, 1.5.dp.toPx()),
                    end = Offset(size.width - cornerRadius.toPx() * 0.4f, 1.5.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx(),
                )
                if (showMechanicalHinges) {
                    val midY = size.height * 0.5f
                    // Split hairline
                    drawLine(
                        color = Color.Black.copy(alpha = if (isNightMode) 0.82f else 0.52f),
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                    drawLine(
                        color = Color.White.copy(alpha = if (isNightMode) 0.08f else 0.50f),
                        start = Offset(0f, midY + 1.2.dp.toPx()),
                        end = Offset(size.width, midY + 1.2.dp.toPx()),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                    // 3D metallic cylindrical hinge notches on left and right edges
                    val hingeW = (size.width * 0.055f).coerceIn(3.dp.toPx(), 8.dp.toPx())
                    val hingeH = (size.height * 0.14f).coerceIn(7.dp.toPx(), 18.dp.toPx())
                    val hingeBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF9EA6B4), Color(0xFFF3F6FA), Color(0xFF3E4552)),
                        startY = midY - hingeH / 2f,
                        endY = midY + hingeH / 2f,
                    )
                    drawRoundRect(
                        brush = hingeBrush,
                        topLeft = Offset(1.dp.toPx(), midY - hingeH / 2f),
                        size = Size(hingeW, hingeH),
                        cornerRadius = CornerRadius(hingeW * 0.4f, hingeW * 0.4f),
                    )
                    drawRoundRect(
                        brush = hingeBrush,
                        topLeft = Offset(size.width - hingeW - 1.dp.toPx(), midY - hingeH / 2f),
                        size = Size(hingeW, hingeH),
                        cornerRadius = CornerRadius(hingeW * 0.4f, hingeW * 0.4f),
                    )
                }
            },
    ) {
        if (topHeaderText != null) {
            Text(
                text = topHeaderText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = headerFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = headerFontSize,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = headerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = if (cornerRadius < 8.dp) 3.dp else 6.dp,
                        start = 4.dp,
                        end = 4.dp,
                    ),
            )
        }

        Text(
            text = digitText,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = fontFamily,
                fontWeight = digitFontWeight,
                fontSize = digitFontSize,
                lineHeight = digitFontSize,
                letterSpacing = (-1.5).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = digitColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = if (topHeaderText != null) digitTopPadding else 0.dp),
        )

        if (!amPmText.isNullOrBlank()) {
            Text(
                text = amPmText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = headerFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = amPmSize,
                ),
                color = digitColor.copy(alpha = 0.78f),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 4.dp),
            )
        }
    }
}
