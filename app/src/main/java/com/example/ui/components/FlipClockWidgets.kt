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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.WeatherState
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.LocalAdaptiveContrast
import java.util.Calendar
import java.util.Locale

@Composable
fun FlipForecastClockWidget(
    timeText: String,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    isPreview: Boolean = false,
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

    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val tileTop by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF212630) else Color(0xFFFAFBFD),
        animationSpec = animSpec,
        label = "flip_tile_top",
    )
    val tileBottom by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF0C0F14) else Color(0xFFD0D6E0),
        animationSpec = animSpec,
        label = "flip_tile_bottom",
    )
    val tileDigitColor by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFFF0F4FA) else Color(0xFF141820),
        animationSpec = animSpec,
        label = "flip_tile_digit",
    )
    val tileBorderColor by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF343B48) else Color(0xFF8C96A6),
        animationSpec = animSpec,
        label = "flip_tile_border",
    )
    val stripTop by animateColorAsState(
        targetValue = if (isNightMode) Color(0xCC111722) else Color(0xD8F1F8FE),
        animationSpec = animSpec,
        label = "flip_strip_top",
    )
    val stripBottom by animateColorAsState(
        targetValue = if (isNightMode) Color(0xDF090E16) else Color(0xC2CBE1F4),
        animationSpec = animSpec,
        label = "flip_strip_bottom",
    )
    val stripTextPrimary by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFFF3F6FB) else Color(0xFF161D28),
        animationSpec = animSpec,
        label = "flip_strip_text_primary",
    )
    val stripTextSecondary by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFFD1DBE8) else Color(0xFF2B384A),
        animationSpec = animSpec,
        label = "flip_strip_text_secondary",
    )
    val precipAccent by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF56B4EE) else Color(0xFF154E85),
        animationSpec = animSpec,
        label = "flip_precip_accent",
    )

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
        val tileGap = if (compact) 4.dp else 10.dp
        val digitFontSize = (if (compact) 23f else 64f * safeScale).sp
        val amPmSize = (if (compact) 6.5f else 13f * safeScale).sp
        val tileCorner = if (compact) 7.dp else (16f * safeScale).dp
        val stripCorner = if (compact) 7.dp else (14f * safeScale).dp
        val weatherIconSize = if (compact) 28.dp else (82f * safeScale).dp

        val loaded = weatherState as? WeatherState.Loaded
        val heroWeatherCode = loaded?.weatherCode ?: 1
        val heroIsDay = loaded?.isDay ?: !isNightMode
        val (cityLabel, _) = remember(loaded?.cityName, loaded?.countryCode, fallbackCity) {
            formatCityLabels(loaded?.cityName, loaded?.countryCode, fallbackCity)
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Top Split-Flap Clock + Middle Weather Strip with Centered Volumetric Weather Icon
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(tileGap),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MechanicalSplitFlapTile(
                            digitText = timeParts.hour2Digit,
                            digitColor = tileDigitColor,
                            topSurfaceColor = tileTop,
                            bottomSurfaceColor = tileBottom,
                            borderColor = tileBorderColor,
                            isNightMode = isNightMode,
                            showMechanicalHinges = true,
                            cornerRadius = tileCorner,
                            fontFamily = primaryFont,
                            digitFontSize = digitFontSize,
                            amPmText = null,
                            amPmSize = amPmSize,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(if (compact) 1.32f else 1.06f),
                        )
                        MechanicalSplitFlapTile(
                            digitText = timeParts.minute2Digit,
                            digitColor = tileDigitColor,
                            topSurfaceColor = tileTop,
                            bottomSurfaceColor = tileBottom,
                            borderColor = tileBorderColor,
                            isNightMode = isNightMode,
                            showMechanicalHinges = true,
                            cornerRadius = tileCorner,
                            fontFamily = primaryFont,
                            digitFontSize = digitFontSize,
                            amPmText = timeParts.amPm,
                            amPmSize = amPmSize,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(if (compact) 1.32f else 1.06f),
                        )
                    }

                    // Middle Weather & Location Bar
                    val stripBrush = Brush.verticalGradient(colors = listOf(stripTop, stripBottom))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = stripCorner, bottomEnd = stripCorner, topStart = 4.dp, topEnd = 4.dp))
                            .background(stripBrush)
                            .border(
                                width = 1.dp,
                                color = if (isNightMode) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(bottomStart = stripCorner, bottomEnd = stripCorner, topStart = 4.dp, topEnd = 4.dp),
                            )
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
                                horizontal = if (compact) 6.dp else 14.dp,
                                vertical = if (compact) 4.dp else 10.dp,
                            )
                            .testTag("flip_forecast_weather_strip"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = timeParts.dateShortText,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = secondaryFont,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = (if (compact) 7.5f else 16f * safeScale).sp,
                                    ),
                                    color = stripTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                                                    fontSize = (if (compact) 6f else 12f * safeScale).sp,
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
                                                fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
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
                                                fontSize = (if (compact) 6f else 12f * safeScale).sp,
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
                                                fontSize = (if (compact) 6f else 12f * safeScale).sp,
                                            ),
                                            color = stripTextSecondary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(if (compact) 18.dp else 54.dp))

                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = if (loaded != null) {
                                        formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = true)
                                    } else {
                                        "--°"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = secondaryFont,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = (if (compact) 9.5f else 22f * safeScale).sp,
                                    ),
                                    color = stripTextPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (loaded != null) cityLabel else fallbackCity,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = secondaryFont,
                                        fontSize = (if (compact) 6f else 13f * safeScale).sp,
                                    ),
                                    color = stripTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Centered Volumetric Weather Icon overlapping clock/strip seam
                VolumetricWeatherArtwork(
                    weatherCode = heroWeatherCode,
                    isDay = heroIsDay,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = if (compact) (-4).dp else (-10).dp)
                        .size(weatherIconSize)
                        .zIndex(2f),
                )
            }

            if (!compact) {
                Spacer(modifier = Modifier.height(6.dp))
                // Bottom 4-Day Forecast Row
                val cardBrush = Brush.verticalGradient(colors = listOf(stripTop, stripBottom))
                val cardShape = RoundedCornerShape((12f * safeScale).dp)
                val borderColor = if (isNightMode) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flip_forecast_daily_row"),
                ) {
                    nextDays.forEachIndexed { idx, dayAbbr ->
                        val forecast = loaded?.dailyForecasts?.getOrNull(idx + 1)
                        val dayCode = forecast?.weatherCode ?: heroWeatherCode
                        val highTemp = forecast?.temperatureMaxC ?: loaded?.temperatureC
                        val lowTemp = forecast?.temperatureMinC ?: highTemp
                        val precip = forecast?.precipitationProbabilityPercent ?: loaded?.humidityPercent
                        val highLowText = if (highTemp != null && lowTemp != null) {
                            "${formatCompactDegree(highTemp, useFahrenheit, false).trimEnd('°')} / ${formatCompactDegree(lowTemp, useFahrenheit, false)}"
                        } else {
                            "-- / --°"
                        }
                        val precipText = precip?.let { "$it%" } ?: "--%"

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(cardShape)
                                .background(cardBrush)
                                .border(0.9.dp, borderColor, cardShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onOpenWeatherApp,
                                )
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = dayAbbr,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (12f * safeScale).sp,
                                ),
                                color = stripTextPrimary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            VolumetricWeatherArtwork(
                                weatherCode = dayCode,
                                isDay = idx != 2,
                                modifier = Modifier.size((28f * safeScale).dp),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = shortWeatherConditionLabel(dayCode),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = secondaryFont,
                                    fontSize = (10f * safeScale).sp,
                                ),
                                color = stripTextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = highLowText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = (11f * safeScale).sp,
                                ),
                                color = stripTextPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = precipText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (11f * safeScale).sp,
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
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val isNightMode = LocalAdaptiveContrast.current.isOverrideActive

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
    val smokedGlassTop by animateColorAsState(
        targetValue = if (isNightMode) Color(0xDD0B1018) else Color(0xCC182231),
        animationSpec = animSpec,
        label = "compact_flip_glass_top",
    )
    val smokedGlassBottom by animateColorAsState(
        targetValue = if (isNightMode) Color(0xF005080D) else Color(0xE8070B12),
        animationSpec = animSpec,
        label = "compact_flip_glass_bottom",
    )

    val timeParts = remember(timeText, is24Hour, locale) {
        extractFlipClockTimeParts(timeText = timeText, is24Hour = is24Hour, locale = locale)
    }
    val safeScale = scale.coerceIn(0.42f, 1.25f)
    val fallbackCity = stringResource(R.string.weather_local_fallback)
    val loaded = weatherState as? WeatherState.Loaded
    val (_, cityWithCountry) = remember(loaded?.cityName, loaded?.countryCode, fallbackCity) {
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
        val tileCorner = if (compact) 6.dp else (10f * safeScale).dp
        val weatherIconSize = if (compact) 26.dp else (64f * safeScale).dp

        val smokedShape = RoundedCornerShape(smokedCorner)
        val smokedBrush = Brush.verticalGradient(colors = listOf(smokedGlassTop, smokedGlassBottom))

        Box(modifier = Modifier.fillMaxWidth()) {
            // Lower Dark Smoked-Glass Card
            Surface(
                shape = smokedShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topCardInset)
                    .clip(smokedShape)
                    .background(smokedBrush),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Spacer reserving space for the overlapping top silver flip tiles
                    Spacer(modifier = Modifier.height(if (compact) 34.dp else (96f * safeScale).dp))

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
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = (if (compact) 7.5f else 15f * safeScale).sp,
                                        ),
                                        color = Color.White.copy(alpha = 0.94f),
                                        maxLines = 1,
                                    )
                                }

                                is WeatherState.Loaded -> {
                                    Text(
                                        text = cityWithCountry,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = secondaryFont,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = (if (compact) 7.5f else 15.5f * safeScale).sp,
                                        ),
                                        color = Color.White.copy(alpha = 0.95f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = weatherState.summary,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                        ),
                                        color = Color.White.copy(alpha = 0.80f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                WeatherState.Loading -> {
                                    Text(
                                        text = stringResource(R.string.weather_loading),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                        ),
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                    )
                                }

                                WeatherState.Unavailable -> {
                                    Text(
                                        text = stringResource(R.string.weather_unavailable),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 6.5f else 13.5f * safeScale).sp,
                                        ),
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(if (compact) 22.dp else 56.dp))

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
                                        fontWeight = FontWeight.Normal,
                                        fontSize = (if (compact) 11f else 28f * safeScale).sp,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCompactDegree(todayHigh, useFahrenheit, includeUnit = false),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
                                        ),
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = formatCompactDegree(todayLow, useFahrenheit, includeUnit = false),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 6f else 12.5f * safeScale).sp,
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

            // Elevated Silver-White Metallic Split-Flap Tiles
            Row(
                horizontalArrangement = Arrangement.spacedBy(tileGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = tileHorizontalInset)
                    .zIndex(1f),
            ) {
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
                    cornerRadius = tileCorner,
                    fontFamily = primaryFont,
                    headerFontFamily = secondaryFont,
                    digitFontSize = (if (compact) 20f else 54f * safeScale).sp,
                    headerFontSize = (if (compact) 6f else 13f * safeScale).sp,
                    amPmText = null,
                    amPmSize = (if (compact) 6f else 12f * safeScale).sp,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 42.dp else (112f * safeScale).dp),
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
                    cornerRadius = tileCorner,
                    fontFamily = primaryFont,
                    headerFontFamily = secondaryFont,
                    digitFontSize = (if (compact) 20f else 54f * safeScale).sp,
                    headerFontSize = (if (compact) 6f else 13f * safeScale).sp,
                    amPmText = timeParts.amPm,
                    amPmSize = (if (compact) 6f else 12f * safeScale).sp,
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 42.dp else (112f * safeScale).dp),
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
    digitFontSize: androidx.compose.ui.unit.TextUnit,
    amPmText: String?,
    amPmSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    topHeaderText: String? = null,
    headerColor: Color = digitColor.copy(alpha = 0.85f),
    headerFontFamily: FontFamily = fontFamily,
    headerFontSize: androidx.compose.ui.unit.TextUnit = amPmSize,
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
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (isNightMode) 0.45f else 0.30f),
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }
            .clip(tileShape)
            .background(tileBrush)
            .border(width = 1.dp, color = borderColor, shape = tileShape)
            .drawBehind {
                // Glossy inner top rim highlight
                drawLine(
                    color = Color.White.copy(alpha = if (isNightMode) 0.18f else 0.72f),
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
                    fontWeight = FontWeight.Medium,
                    fontSize = headerFontSize,
                ),
                color = headerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 5.dp, start = 4.dp, end = 4.dp),
            )
        }

        Text(
            text = digitText,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = fontFamily,
                fontWeight = if (showMechanicalHinges) FontWeight.Bold else FontWeight.Medium,
                fontSize = digitFontSize,
                lineHeight = digitFontSize,
                letterSpacing = (-1).sp,
            ),
            color = digitColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = if (topHeaderText != null) (if (digitFontSize.value < 30f) 7.dp else 14.dp) else 0.dp),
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
