package com.example.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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

private fun buildBowedGlassPath(
    width: Float,
    height: Float,
    cornerPx: Float,
    bowPx: Float,
): Path {
    val r = cornerPx.coerceAtMost(minOf(width, height) * 0.40f).coerceAtLeast(1f)
    val bow = bowPx.coerceIn(0f, height * 0.14f)
    return Path().apply {
        moveTo(0f, bow + r)
        quadraticTo(0f, bow, r, bow)
        // Control point at -bow puts midpoint peak cleanly at y = 0 inside bounds
        quadraticTo(width * 0.5f, -bow, width - r, bow)
        quadraticTo(width, bow, width, bow + r)
        lineTo(width, height - bow - r)
        quadraticTo(width, height - bow, width - r, height - bow)
        // Control point at height + bow puts midpoint bottom peak cleanly at y = height inside bounds
        quadraticTo(width * 0.5f, height + bow, r, height - bow)
        quadraticTo(0f, height - bow, 0f, height - bow - r)
        close()
    }
}

private fun buildBowedTopRimPath(
    width: Float,
    height: Float,
    cornerPx: Float,
    bowPx: Float,
    insetPx: Float,
): Path {
    val r = cornerPx.coerceAtMost(minOf(width, height) * 0.40f).coerceAtLeast(1f)
    val bow = bowPx.coerceIn(0f, height * 0.14f)
    val xStart = (r * 0.55f).coerceAtLeast(insetPx)
    val xEnd = (width - xStart).coerceAtLeast(xStart + 1f)
    return Path().apply {
        moveTo(xStart, bow + insetPx)
        quadraticTo(width * 0.5f, -bow + insetPx, xEnd, bow + insetPx)
    }
}

private fun buildBowedBottomRimPath(
    width: Float,
    height: Float,
    cornerPx: Float,
    bowPx: Float,
    insetPx: Float,
): Path {
    val r = cornerPx.coerceAtMost(minOf(width, height) * 0.40f).coerceAtLeast(1f)
    val bow = bowPx.coerceIn(0f, height * 0.14f)
    val xStart = (r * 0.55f).coerceAtLeast(insetPx)
    val xEnd = (width - xStart).coerceAtLeast(xStart + 1f)
    return Path().apply {
        moveTo(xStart, height - bow - insetPx)
        quadraticTo(width * 0.5f, height + bow - insetPx, xEnd, height - bow - insetPx)
    }
}

private class BowedConvexGlassShape(
    private val cornerRadius: Dp,
    private val bowAmount: Dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cornerPx = with(density) { cornerRadius.toPx() }
        val bowPx = with(density) { bowAmount.toPx() }
        return Outline.Generic(
            buildBowedGlassPath(
                width = size.width,
                height = size.height,
                cornerPx = cornerPx,
                bowPx = bowPx,
            ),
        )
    }
}

private fun buildHalfBowedTilePath(
    width: Float,
    height: Float,
    cornerPx: Float,
    bowPx: Float,
    bulgeSide: Int,
): Path {
    val r = cornerPx.coerceAtMost(minOf(width, height) * 0.38f).coerceAtLeast(1f)
    val bow = bowPx.coerceIn(0f, height * 0.08f)
    return if (bulgeSide < 0) {
        // Left tile: left/outer edge slightly recessed, right/inner edge raised toward center
        Path().apply {
            moveTo(0f, bow + r)
            quadraticTo(0f, bow, r, bow)
            quadraticTo(width * 0.56f, bow * 0.12f, width - r, 0f)
            quadraticTo(width, 0f, width, r)
            lineTo(width, height - r)
            quadraticTo(width, height, width - r, height)
            quadraticTo(width * 0.56f, height - bow * 0.12f, r, height - bow)
            quadraticTo(0f, height - bow, 0f, height - bow - r)
            close()
        }
    } else {
        // Right tile: left/inner edge raised toward center, right/outer edge slightly recessed
        Path().apply {
            moveTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            quadraticTo(width * 0.44f, bow * 0.12f, width - r, bow)
            quadraticTo(width, bow, width, bow + r)
            lineTo(width, height - bow - r)
            quadraticTo(width, height - bow, width - r, height - bow)
            quadraticTo(width * 0.44f, height - bow * 0.12f, r, height)
            quadraticTo(0f, height, 0f, height - r)
            close()
        }
    }
}

private class HalfBowedTileShape(
    private val cornerRadius: Dp,
    private val bowAmount: Dp,
    private val bulgeSide: Int,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cornerPx = with(density) { cornerRadius.toPx() }
        val bowPx = with(density) { bowAmount.toPx() }
        return Outline.Generic(
            buildHalfBowedTilePath(
                width = size.width,
                height = size.height,
                cornerPx = cornerPx,
                bowPx = bowPx,
                bulgeSide = bulgeSide,
            ),
        )
    }
}

@Composable
private fun rememberMaxFitSingleLineFontSize(
    text: String,
    style: TextStyle,
    maxWidthPx: Float,
    minSp: Float,
    maxSp: Float,
): TextUnit {
    val textMeasurer = rememberTextMeasurer()
    return remember(text, style.fontFamily, style.fontWeight, maxWidthPx, minSp, maxSp) {
        if (text.isBlank() || maxWidthPx <= 4f) {
            minSp.sp
        } else {
            var candidate = maxSp
            while (candidate > minSp) {
                val measured = textMeasurer.measure(
                    text = text,
                    style = style.copy(fontSize = candidate.sp),
                    maxLines = 1,
                    softWrap = false,
                )
                if (measured.size.width <= maxWidthPx) {
                    return@remember candidate.sp
                }
                candidate -= 0.5f
            }
            minSp.sp
        }
    }
}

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
    val density = LocalDensity.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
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

    // Darker smoked translucent glass housing so the opacity slider has a stronger darkening effect
    val unifiedGlassBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF030509), wallpaperTint, 0.10f)
        } else {
            lerp(Color(0xFF05080F), wallpaperTint, 0.15f)
        }
    }
    val unifiedTopAlpha = if (isNightMode) {
        lerpGlassAlpha(0.42f, 0.96f, glassFraction)
    } else {
        lerpGlassAlpha(0.24f, 0.95f, glassFraction)
    }
    val unifiedBottomAlpha = if (isNightMode) {
        lerpGlassAlpha(0.46f, 0.95f, glassFraction)
    } else {
        lerpGlassAlpha(0.22f, 0.93f, glassFraction)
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

    val stripTextPrimary = Color(0xFFF6F9FE)
    val stripTextSecondary = Color(0xFFD7E2EF)
    val stripPrimaryTextShadow = resolveSmartDesktopTextShadow(stripTextPrimary)
    val stripSecondaryTextShadow = resolveSmartDesktopTextShadow(stripTextSecondary)

    val timeParts = remember(timeText, is24Hour, locale) {
        extractFlipClockTimeParts(timeText = timeText, is24Hour = is24Hour, locale = locale)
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
        val tileGap = if (compact) 6.dp else 12.dp
        val tileWidth = ((maxWidth - tileHorizontalInset * 2 - tileGap) / 2f).coerceAtLeast(36.dp)
        val tileAspectRatio = if (compact) 1.44f else 1.28f
        val tileHeight = tileWidth / tileAspectRatio
        val digitFontSize = (tileHeight.value * 0.80f).sp
        val amPmSize = (if (compact) 6.5f else 12f * safeScale).sp
        val tileCorner = if (compact) 7.dp else (14f * safeScale).dp
        val glassCorner = if (compact) 9.dp else (18f * safeScale).dp

        val weatherIconSize = if (compact) {
            minOf(maxWidth * 0.40f, tileHeight * 1.06f).coerceIn(38.dp, 54.dp)
        } else {
            val estStrip = (46f * safeScale).dp
            val estProtrusion = (11f * safeScale).dp.coerceIn(8.dp, 12.dp)
            val estOverlap = (tileHeight * 0.46f).coerceIn(34.dp, 64.dp)
            (estStrip + estProtrusion + estOverlap).coerceIn(76.dp, minOf(maxWidth * 0.48f, 168.dp)) * 1.15f
        }
        val bottomProtrusion = if (compact) 6.dp else (11f * safeScale).dp.coerceIn(8.dp, 12.dp)
        val fourDayClearance = if (compact) 2.dp else 6.dp
        val stripOuterPad = if (compact) 5.dp else 12.dp
        val centerSpacerWidth = if (compact) 36.dp else maxOf(72.dp, weatherIconSize * 0.66f)
        val sideColumnWidth = ((maxWidth - centerSpacerWidth) / 2f - stripOuterPad)
            .coerceAtLeast(if (compact) 26.dp else 54.dp)
        val sideColumnMaxWidthPx = with(density) { sideColumnWidth.toPx() }

        val loaded = weatherState as? WeatherState.Loaded
        val heroWeatherCode = loaded?.weatherCode ?: 1
        val heroIsDay = loaded?.isDay ?: !isNightMode
        val (cityLabel, _) = remember(loaded?.cityName, loaded?.countryCode, fallbackCity) {
            formatCityLabels(loaded?.cityName, loaded?.countryCode, fallbackCity)
        }
        val displayedCity = if (loaded != null) cityLabel else fallbackCity
        val cityBaseStyle = MaterialTheme.typography.labelLarge.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.SemiBold),
            shadow = stripSecondaryTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val cityMinSp = if (compact) 6f else 10f
        val maximizedCityFontSize = rememberMaxFitSingleLineFontSize(
            text = displayedCity,
            style = cityBaseStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = cityMinSp,
            maxSp = if (compact) 9.5f else 19f * safeScale,
        )

        val batteryWidthDp = if (compact) 20.dp else (34f * safeScale).dp
        val batteryHeightDp = if (compact) 9.5.dp else (15f * safeScale).dp
        val batteryGapDp = if (compact) 3.dp else (5f * safeScale).dp
        val leftDateMaxWidthPx = with(density) {
            (sideColumnWidth - (if (showBattery) batteryWidthDp + batteryGapDp else 0.dp))
                .coerceAtLeast(18.dp)
                .toPx()
        }

        val dateStyle = MaterialTheme.typography.titleMedium.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.Bold),
            shadow = stripPrimaryTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val dateFontSize = rememberMaxFitSingleLineFontSize(
            text = timeParts.dateShortText,
            style = dateStyle,
            maxWidthPx = leftDateMaxWidthPx,
            minSp = if (compact) 5.5f else 9.5f,
            maxSp = if (compact) 6.5f else 13.5f * safeScale,
        )

        val windText = if (loaded != null) {
            formatWindSummary(
                windSpeedKmh = loaded.windSpeedKmh,
                windDirectionDegrees = loaded.windDirectionDegrees,
                useFahrenheit = useFahrenheit,
                locale = locale,
            )
        } else {
            ""
        }
        val windStyle = MaterialTheme.typography.labelMedium.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
            shadow = stripSecondaryTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val windFontSize = rememberMaxFitSingleLineFontSize(
            text = windText.ifEmpty { "↑ 10.0 km/h" },
            style = windStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = if (compact) 5f else 9f,
            maxSp = if (compact) 5.5f else 12f * safeScale,
        )

        val tempText = if (loaded != null) {
            formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = true)
        } else {
            "--°"
        }
        val tempStyle = MaterialTheme.typography.titleLarge.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.Bold),
            shadow = stripPrimaryTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val tempFontSize = rememberMaxFitSingleLineFontSize(
            text = tempText,
            style = tempStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = if (compact) 7.5f else 13f,
            maxSp = if (compact) 9f else 20f * safeScale,
        )

        val isTightForBatteryAndCity = showBattery && (
            sideColumnWidth < (if (compact) 46.dp else (92f * safeScale).dp) ||
                maximizedCityFontSize.value < (if (compact) 6.5f else 11.5f)
            )

        // Outermost root Box (no clip/clipToBounds) with bottom breathing gap above 4-day forecast cards
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = fourDayClearance),
        ) {
            // Outermost root Box (no clip/clipToBounds)
Box(
    modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 6.dp),
) {
                // Inner housing + metadata strip; padding reserves unclipped protrusion below glass edge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = bottomProtrusion),
                ) {
                    val unifiedGlassShape = RoundedCornerShape(glassCorner)
                    val unifiedGlassBrush = Brush.verticalGradient(colors = listOf(glassTop, glassBottom))
                    val unifiedGlassBorder = if (isNightMode) {
                        Color.White.copy(alpha = 0.16f)
                    } else {
                        Color.White.copy(alpha = 0.30f)
                    }

                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(top = tileHeight * 0.45f)
                            .clip(unifiedGlassShape)
                            .background(unifiedGlassBrush)
                            .border(width = 1.dp, color = unifiedGlassBorder, shape = unifiedGlassShape)
                            .drawBehind {
                                drawLine(
                                    color = Color.White.copy(alpha = if (isNightMode) 0.14f else 0.34f),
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

                        // Weather & Date Metadata Strip inside the transparent glass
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
                                    start = stripOuterPad,
                                    end = stripOuterPad,
                                    top = if (compact) 3.dp else (5f * safeScale).dp,
                                    bottom = if (compact) 4.dp else (7f * safeScale).dp,
                                )
                                .testTag("flip_forecast_weather_strip"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(batteryGapDp),
                                    ) {
                                        Text(
                                            text = timeParts.dateShortText,
                                            style = dateStyle.copy(fontSize = dateFontSize),
                                            color = stripTextPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (showBattery && !isTightForBatteryAndCity) {
                                            HorizontalBatteryBadge(
                                                batteryPercent = batteryPercent,
                                                isCharging = isCharging,
                                                contentColor = stripTextPrimary,
                                                fontFamily = secondaryFont,
                                                fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                                width = batteryWidthDp,
                                                height = batteryHeightDp,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                    when (weatherState) {
                                        is WeatherState.NeedsPermission -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = stringResource(R.string.cd_weather_icon),
                                                    tint = stripTextSecondary,
                                                    modifier = Modifier.size(if (compact) 7.dp else 12.dp),
                                                )
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text(
                                                    text = stringResource(R.string.weather_tap_enable),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = stripSecondaryTextShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = stripTextSecondary,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }

                                        is WeatherState.Loaded -> {
                                            Text(
                                                text = windText,
                                                style = windStyle.copy(fontSize = windFontSize),
                                                color = stripTextSecondary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        WeatherState.Loading -> {
                                            Text(
                                                text = stringResource(R.string.weather_loading),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = secondaryFont,
                                                    fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                    fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                    shadow = stripSecondaryTextShadow,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                color = stripTextSecondary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        WeatherState.Unavailable -> {
                                            Text(
                                                text = stringResource(R.string.weather_unavailable),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = secondaryFont,
                                                    fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Normal),
                                                    fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                    shadow = stripSecondaryTextShadow,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                color = stripTextSecondary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }

                                // Reserved center clearance so floating weather artwork never overlaps metadata
                                Spacer(modifier = Modifier.width(centerSpacerWidth))

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = tempText,
                                        style = tempStyle.copy(fontSize = tempFontSize),
                                        color = stripTextPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isTightForBatteryAndCity) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        HorizontalBatteryBadge(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            contentColor = stripTextPrimary,
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                            width = batteryWidthDp,
                                            height = batteryHeightDp,
                                        )
                                    } else {
                                        Text(
                                            text = displayedCity,
                                            style = cityBaseStyle.copy(
                                                fontSize = maximizedCityFontSize,
                                                lineHeight = (maximizedCityFontSize.value * 1.08f).sp,
                                            ),
                                            color = stripTextSecondary,
                                            textAlign = TextAlign.End,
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

                // Top-level sibling on highest zIndex: top half overlaps flip tiles, bottom protrudes 8-12dp past glass
                VolumetricWeatherArtwork(
                    weatherCode = heroWeatherCode,
                    isDay = heroIsDay,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(x = (-10).dp, y = bottomProtrusion + 10.dp)
                        .size(weatherIconSize)
                        .zIndex(10f),
                )
            }
        }
    }
}

@Composable
fun FlipFourDayForecastWidget(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    secondaryFont: FontFamily,
    scale: Float,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    compact: Boolean = false,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val glassFraction = glassOpacity.coerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )
    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val safeScale = scale.coerceIn(0.45f, 1.25f)

    val forecastCardBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF030509), wallpaperTint, 0.10f)
        } else {
            lerp(Color(0xFF060A12), wallpaperTint, 0.15f)
        }
    }
    val forecastCardTop by animateColorAsState(
        targetValue = forecastCardBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.40f, 0.95f, glassFraction)
            } else {
                lerpGlassAlpha(0.22f, 0.93f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "standalone_forecast_card_top",
    )
    val forecastCardBottom by animateColorAsState(
        targetValue = forecastCardBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.44f, 0.96f, glassFraction)
            } else {
                lerpGlassAlpha(0.24f, 0.95f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "standalone_forecast_card_bottom",
    )
    val forecastTextPrimary = Color(0xFFF5F8FD)
    val forecastTextSecondary = Color(0xFFD2DCE8)
    val forecastPrimaryShadow = resolveSmartDesktopTextShadow(forecastTextPrimary)
    val forecastSecondaryShadow = resolveSmartDesktopTextShadow(forecastTextSecondary)
    val precipAccent by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF63BEFA) else Color(0xFF7FD0FF),
        animationSpec = animSpec,
        label = "standalone_precip_accent",
    )
    val precipTextShadow = resolveSmartDesktopTextShadow(precipAccent)

    val loaded = weatherState as? WeatherState.Loaded
    val heroWeatherCode = loaded?.weatherCode ?: 1
    val nextDays = remember(locale) {
        resolveNextFourForecastDays(Calendar.getInstance(), locale)
    }
    val cardBrush = Brush.verticalGradient(colors = listOf(forecastCardTop, forecastCardBottom))
    val cardShape = RoundedCornerShape(if (compact) 9.dp else (11f * safeScale).dp)
    val borderColor = if (isNightMode) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.28f)

    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = if (compact) 2.dp else 4.dp,
                end = if (compact) 2.dp else 4.dp,
                top = if (compact) 2.dp else 4.dp,
            )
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
                    .padding(
                        horizontal = if (compact) 2.dp else 3.dp,
                        vertical = if (compact) 4.dp else 6.dp,
                    ),
            ) {
                Text(
                    text = dayAbbr,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(forecastTextPrimary, FontWeight.SemiBold),
                        fontSize = (if (compact) 8f else 11.5f * safeScale).sp,
                        shadow = forecastPrimaryShadow,
                    ),
                    color = forecastTextPrimary,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
                VolumetricWeatherArtwork(
                    weatherCode = dayCode,
                    isDay = idx != 2,
                    modifier = Modifier.size(if (compact) 18.dp else (27f * safeScale).dp),
                )
                Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
                Text(
                    text = shortWeatherConditionLabel(dayCode),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(forecastTextSecondary, FontWeight.Normal),
                        fontSize = (if (compact) 7f else 9.5f * safeScale).sp,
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
                        fontSize = (if (compact) 7.5f else 10.5f * safeScale).sp,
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
                        fontSize = (if (compact) 7.5f else 10.5f * safeScale).sp,
                        shadow = precipTextShadow,
                    ),
                    color = precipAccent,
                    maxLines = 1,
                )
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
    val density = LocalDensity.current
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

    // Smoked-glass vertical gradient with darker minimum floor & strong darkening reach
    val smokedTopBase = remember(isNightMode, wallpaperTint) {
        if (isNightMode) {
            lerp(Color(0xFF04070E), wallpaperTint, 0.12f)
        } else {
            lerp(Color(0xFF090E18), wallpaperTint, 0.18f)
        }
    }
    val smokedMidBase = remember(isNightMode, wallpaperTint) {
        lerp(Color(0xFF05080F), wallpaperTint, if (isNightMode) 0.08f else 0.12f)
    }
    val smokedBottomBase = remember(isNightMode, wallpaperTint) {
        lerp(Color(0xFF020408), wallpaperTint, if (isNightMode) 0.05f else 0.08f)
    }
    val smokedGlassTop by animateColorAsState(
        targetValue = smokedTopBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.40f, 0.90f, glassFraction)
            } else {
                lerpGlassAlpha(0.20f, 0.88f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_flip_glass_top",
    )
    val smokedGlassMid by animateColorAsState(
        targetValue = smokedMidBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.44f, 0.94f, glassFraction)
            } else {
                lerpGlassAlpha(0.23f, 0.92f, glassFraction)
            },
        ),
        animationSpec = animSpec,
        label = "compact_flip_glass_mid",
    )
    val smokedGlassBottom by animateColorAsState(
        targetValue = smokedBottomBase.copy(
            alpha = if (isNightMode) {
                lerpGlassAlpha(0.48f, 0.96f, glassFraction)
            } else {
                lerpGlassAlpha(0.26f, 0.94f, glassFraction)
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
        val topCardInset = if (compact) 8.dp else 16.dp
        val tileHorizontalInset = if (compact) 8.dp else 14.dp
        val tileGap = if (compact) 8.dp else 16.dp
        val smokedCorner = if (compact) 10.dp else (18f * safeScale).dp
        val tileCorner = if (compact) 6.dp else (11f * safeScale).dp
        val glassBowAmount = if (compact) 1.5.dp else (3.6f * safeScale).dp
        val cardBowAmount = if (compact) 0.8.dp else (1.8f * safeScale).dp
        val tileWidthApprox = ((maxWidth - tileHorizontalInset * 2 - tileGap) / 2f).coerceAtLeast(36.dp)
        val tileHeight = if (compact) 44.dp else minOf((114f * safeScale).dp, tileWidthApprox * 0.92f)

        val weatherIconSize = if (compact) {
            minOf(maxWidth * 0.40f, tileHeight * 1.05f).coerceIn(36.dp, 52.dp)
        } else {
            val estFooter = (50f * safeScale).dp
            val estProtrusion = (11f * safeScale).dp.coerceIn(8.dp, 12.dp)
            val estOverlap = (tileHeight * 0.46f).coerceIn(34.dp, 58.dp)
            (estFooter + estProtrusion + estOverlap).coerceIn(74.dp, minOf(maxWidth * 0.48f, (144f * safeScale).dp))
        }
        val bottomProtrusion = if (compact) 6.dp else (11f * safeScale).dp.coerceIn(8.dp, 12.dp)
        val footerOuterPad = if (compact) 6.dp else 14.dp
        val centerSpacerWidth = if (compact) 36.dp else maxOf(72.dp, weatherIconSize * 0.66f)
        val sideColumnWidth = ((maxWidth - centerSpacerWidth) / 2f - footerOuterPad)
            .coerceAtLeast(if (compact) 26.dp else 54.dp)
        val sideColumnMaxWidthPx = with(density) { sideColumnWidth.toPx() }

        val cityBaseStyle = MaterialTheme.typography.titleSmall.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
            shadow = footerLightShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val displayedLeftTitle = when (weatherState) {
            is WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
            is WeatherState.Loaded -> shortCity
            WeatherState.Loading -> stringResource(R.string.weather_loading)
            WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
        }
        val maximizedCityFontSize = rememberMaxFitSingleLineFontSize(
            text = displayedLeftTitle,
            style = cityBaseStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = if (compact) 6f else 10f,
            maxSp = if (compact) 10f else 20f * safeScale,
        )

        val batteryWidthDp = if (compact) 20.dp else (34f * safeScale).dp
        val batteryHeightDp = if (compact) 9.5.dp else (15f * safeScale).dp
        val batteryGapDp = if (compact) 3.dp else (5f * safeScale).dp
        val leftSummaryMaxWidthPx = with(density) {
            (sideColumnWidth - (if (showBattery) batteryWidthDp + batteryGapDp else 0.dp))
                .coerceAtLeast(18.dp)
                .toPx()
        }
        val summaryStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
            shadow = footerLightShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val summaryFontSize = rememberMaxFitSingleLineFontSize(
            text = loaded?.summary.orEmpty(),
            style = summaryStyle,
            maxWidthPx = leftSummaryMaxWidthPx,
            minSp = if (compact) 5.5f else 9.5f,
            maxSp = if (compact) 6f else 12.5f * safeScale,
        )

        val isCityTight = sideColumnWidth < (if (compact) 46.dp else (92f * safeScale).dp) ||
            maximizedCityFontSize.value < (if (compact) 6.5f else 11.5f)
        val replaceCityWithBattery = showBattery && loaded != null && (compact || isCityTight)

        val smokedShape = remember(smokedCorner, glassBowAmount) {
            BowedConvexGlassShape(cornerRadius = smokedCorner, bowAmount = glassBowAmount)
        }
        val smokedBrush = Brush.verticalGradient(
            0.00f to smokedGlassTop,
            0.46f to smokedGlassMid,
            1.00f to smokedGlassBottom,
        )

        // Outermost root Box (no clip/clipToBounds)
        Box(modifier = Modifier.fillMaxWidth()) {
            // Inner plate + cards container; bottomProtrusion guarantees unclipped 8-12dp icon overhang below glass edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = bottomProtrusion),
            ) {
                // Lower Convex-Bowed Dark Smoked-Glass Backing Plate
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = topCardInset)
                        .drawBehind {
                            val radiusPx = smokedCorner.toPx()
                            val bowPx = glassBowAmount.toPx()
                            val shadowInset = if (compact) 3.dp.toPx() else 7.dp.toPx()
                            val shadowDrop = if (compact) 3.dp.toPx() else 7.dp.toPx()
                            val shadowW = (size.width - shadowInset * 2f).coerceAtLeast(2f)
                            val shadowPath = buildBowedGlassPath(
                                width = shadowW,
                                height = size.height,
                                cornerPx = radiusPx,
                                bowPx = bowPx * 1.15f,
                            )
                            shadowPath.translate(Offset(shadowInset, shadowDrop))
                            drawPath(
                                path = shadowPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.08f),
                                        Color.Black.copy(alpha = 0.44f),
                                    ),
                                    startY = size.height * 0.45f,
                                    endY = size.height + shadowDrop + bowPx,
                                ),
                            )
                        },
                ) {
                    Surface(
                        shape = smokedShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(smokedShape)
                            .background(smokedBrush)
                            .drawBehind {
                                val cornerPx = smokedCorner.toPx()
                                val bowPx = glassBowAmount.toPx()
                                val insetPx = 1.dp.toPx()
                                // Center-forward convex dome specular glow
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.14f),
                                            Color.White.copy(alpha = 0.05f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                                        radius = size.width * 0.54f,
                                    ),
                                )
                                // Recessed side vignette curving outer edges away from viewer
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0.00f to Color.Black.copy(alpha = 0.34f),
                                        0.16f to Color.Transparent,
                                        0.84f to Color.Transparent,
                                        1.00f to Color.Black.copy(alpha = 0.34f),
                                    ),
                                )
                                // Bowed curved top specular highlight strongest at center peak
                                drawPath(
                                    path = buildBowedTopRimPath(
                                        width = size.width,
                                        height = size.height,
                                        cornerPx = cornerPx,
                                        bowPx = bowPx,
                                        insetPx = insetPx,
                                    ),
                                    brush = Brush.horizontalGradient(
                                        0.00f to Color.White.copy(alpha = 0.10f),
                                        0.50f to Color.White.copy(alpha = 0.44f),
                                        1.00f to Color.White.copy(alpha = 0.10f),
                                    ),
                                    style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round),
                                )
                                // Bowed bottom shadow rim
                                drawPath(
                                    path = buildBowedBottomRimPath(
                                        width = size.width,
                                        height = size.height,
                                        cornerPx = cornerPx,
                                        bowPx = bowPx,
                                        insetPx = insetPx,
                                    ),
                                    color = Color.Black.copy(alpha = 0.42f),
                                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round),
                                )
                            },
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Align footer directly below bottom of hour/minute cards
                            Spacer(
                                modifier = Modifier.height(
                                    (tileHeight - topCardInset + (if (compact) 1.dp else (3f * safeScale).dp))
                                        .coerceAtLeast(20.dp),
                                ),
                            )

                            Row(
                                verticalAlignment = Alignment.Top,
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
                                        start = footerOuterPad,
                                        end = footerOuterPad,
                                        top = if (compact) 2.dp else 4.dp,
                                        bottom = (if (compact) 4.dp else 7.dp) + glassBowAmount * 0.55f,
                                    )
                                    .testTag("compact_flip_weather_footer"),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (replaceCityWithBattery) {
                                        HorizontalBatteryBadge(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            contentColor = Color.White,
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                            width = batteryWidthDp,
                                            height = batteryHeightDp,
                                        )
                                    } else {
                                        Text(
                                            text = displayedLeftTitle,
                                            style = cityBaseStyle.copy(
                                                fontSize = maximizedCityFontSize,
                                                lineHeight = (maximizedCityFontSize.value * 1.08f).sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.96f),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (loaded != null) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(batteryGapDp),
                                        ) {
                                            Text(
                                                text = weatherState.summary,
                                                style = summaryStyle.copy(fontSize = summaryFontSize),
                                                color = Color.White.copy(alpha = 0.82f),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (showBattery && !replaceCityWithBattery) {
                                                HorizontalBatteryBadge(
                                                    batteryPercent = batteryPercent,
                                                    isCharging = isCharging,
                                                    contentColor = Color.White,
                                                    fontFamily = secondaryFont,
                                                    fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                                    width = batteryWidthDp,
                                                    height = batteryHeightDp,
                                                )
                                            }
                                        }
                                    } else if (showBattery) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        HorizontalBatteryBadge(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            contentColor = Color.White,
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                            width = batteryWidthDp,
                                            height = batteryHeightDp,
                                        )
                                    }
                                }

                                // Reserved center clearance so floating weather artwork never overlaps metadata
                                Spacer(modifier = Modifier.width(centerSpacerWidth))

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (loaded != null) {
                                        val today = loaded.dailyForecasts.firstOrNull()
                                        val todayHigh = today?.temperatureMaxC ?: loaded.temperatureC
                                        val todayLow = today?.temperatureMinC ?: loaded.temperatureC
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp, Alignment.End),
                                        ) {
                                            Text(
                                                text = formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = false),
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontFamily = secondaryFont,
                                                    fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                    fontSize = (if (compact) 10.5f else 24f * safeScale).sp,
                                                    shadow = footerLightShadow,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCompactDegree(todayHigh, useFahrenheit, includeUnit = false),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = footerLightShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = Color.White.copy(alpha = 0.92f),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = formatCompactDegree(todayLow, useFahrenheit, includeUnit = false),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = footerLightShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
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
                }

                // Elevated Silver-White Metallic Split-Flap Tiles with subtle center-outward 3D bow
                Row(
                    horizontalArrangement = Arrangement.spacedBy(tileGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = tileHorizontalInset)
                        .zIndex(1f),
                ) {
                    val compactTileDigitSize = minOf(
                        if (compact) 29f else 80f * safeScale,
                        tileHeight.value * 0.70f,
                    ).sp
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
                        bulgeSide = -1,
                        bulgeBowAmount = cardBowAmount,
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
                        bulgeSide = 1,
                        bulgeBowAmount = cardBowAmount,
                        modifier = Modifier
                            .weight(1f)
                            .height(tileHeight),
                    )
                }
            }

            // Top-level sibling on highest zIndex: top half overlaps flip tiles, bottom protrudes 8-12dp past glass
            VolumetricWeatherArtwork(
                weatherCode = loaded?.weatherCode ?: 3,
                isDay = loaded?.isDay ?: !isNightMode,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(x = 8.dp, y = bottomProtrusion + 14.dp)
                    .size(weatherIconSize)
                    .zIndex(10f),
            )
        }
    }
}

private fun deriveWallpaperHslColor(
    wallpaperTint: Color,
    minSaturation: Float,
    maxSaturation: Float,
    minLightness: Float,
    maxLightness: Float,
): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(wallpaperTint.copy(alpha = 1f).toArgb(), hsl)
    hsl[1] = if (hsl[1] < 0.05f) {
        hsl[1]
    } else {
        hsl[1].coerceIn(minSaturation, maxSaturation)
    }
    hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
    return Color(ColorUtils.HSLToColor(hsl))
}

@Composable
fun ConvexFlipGlassClockWidget(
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
    val density = LocalDensity.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val isNightMode = LocalAdaptiveContrast.current.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val glassFraction = glassOpacity.coerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )

    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val dynamicDarkGlassTintRaw = remember(wallpaperTint) {
        deriveWallpaperHslColor(
            wallpaperTint = wallpaperTint,
            minSaturation = 0.25f,
            maxSaturation = 0.45f,
            minLightness = 0.14f,
            maxLightness = 0.22f,
        )
    }
    val dynamicDarkTextColorRaw = remember(wallpaperTint) {
        deriveWallpaperHslColor(
            wallpaperTint = wallpaperTint,
            minSaturation = 0.30f,
            maxSaturation = 0.55f,
            minLightness = 0.10f,
            maxLightness = 0.16f,
        )
    }
    val dynamicDarkGlassTint by animateColorAsState(
        targetValue = dynamicDarkGlassTintRaw,
        animationSpec = animSpec,
        label = "convex_flip_glass_tint",
    )
    val dynamicDarkTextColor by animateColorAsState(
        targetValue = dynamicDarkTextColorRaw,
        animationSpec = animSpec,
        label = "convex_flip_text_tint",
    )

    val defaultGlass = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY
    val smokedTopAlpha = if (glassFraction <= defaultGlass) {
        lerpGlassAlpha(0.04f, 0.22f, glassFraction / defaultGlass)
    } else {
        lerpGlassAlpha(0.22f, 0.56f, (glassFraction - defaultGlass) / (1f - defaultGlass))
    }
    val smokedBottomAlpha = if (glassFraction <= defaultGlass) {
        lerpGlassAlpha(0.18f, 0.78f, glassFraction / defaultGlass)
    } else {
        lerpGlassAlpha(0.78f, 0.96f, (glassFraction - defaultGlass) / (1f - defaultGlass))
    }
    val smokedGlassTop by animateColorAsState(
        targetValue = dynamicDarkGlassTint.copy(alpha = smokedTopAlpha),
        animationSpec = animSpec,
        label = "convex_flip_glass_top",
    )
    val smokedGlassBottom by animateColorAsState(
        targetValue = dynamicDarkGlassTint.copy(alpha = smokedBottomAlpha),
        animationSpec = animSpec,
        label = "convex_flip_glass_bottom",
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
            .testTag("convex_flip_glass_clock_widget"),
    ) {
        val compact = isPreview || maxWidth < 210.dp || scale <= 0.50f
        val topCardInset = if (compact) 8.dp else 16.dp
        val tileHorizontalInset = if (compact) 8.dp else 14.dp
        val tileGap = if (compact) 8.dp else 16.dp
        val smokedCorner = if (compact) 10.dp else (18f * safeScale).dp
        val tileCorner = if (compact) 8.dp else (16f * safeScale).dp.coerceIn(10.dp, 18.dp)
        val tileWidthApprox = ((maxWidth - tileHorizontalInset * 2 - tileGap) / 2f).coerceAtLeast(36.dp)
        val tileHeight = if (compact) 44.dp else minOf((114f * safeScale).dp, tileWidthApprox * 0.92f)

        val weatherIconSize = if (compact) {
            minOf(maxWidth * 0.40f, tileHeight * 1.05f).coerceIn(36.dp, 52.dp)
        } else {
            val estFooter = (50f * safeScale).dp
            val estProtrusion = (11f * safeScale).dp.coerceIn(8.dp, 12.dp)
            val estOverlap = (tileHeight * 0.46f).coerceIn(34.dp, 58.dp)
            (estFooter + estProtrusion + estOverlap).coerceIn(74.dp, minOf(maxWidth * 0.48f, (168f * safeScale).dp)) * 1.15f
        }
        val bottomProtrusion = if (compact) 6.dp else (11f * safeScale).dp.coerceIn(8.dp, 12.dp)
        val footerOuterPad = if (compact) 6.dp else 14.dp
        val centerSpacerWidth = if (compact) 36.dp else maxOf(72.dp, weatherIconSize * 0.66f)
        val sideColumnWidth = ((maxWidth - centerSpacerWidth) / 2f - footerOuterPad)
            .coerceAtLeast(if (compact) 26.dp else 54.dp)
        val sideColumnMaxWidthPx = with(density) { sideColumnWidth.toPx() }

        val cityBaseStyle = MaterialTheme.typography.titleSmall.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.SemiBold),
            shadow = footerLightShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val displayedLeftTitle = when (weatherState) {
            is WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
            is WeatherState.Loaded -> shortCity
            WeatherState.Loading -> stringResource(R.string.weather_loading)
            WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
        }
        val maximizedCityFontSize = rememberMaxFitSingleLineFontSize(
            text = displayedLeftTitle,
            style = cityBaseStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = if (compact) 6f else 10f,
            maxSp = if (compact) 10f else 20f * safeScale,
        )

        val batteryWidthDp = if (compact) 20.dp else (34f * safeScale).dp
        val batteryHeightDp = if (compact) 9.5.dp else (15f * safeScale).dp
        val batteryGapDp = if (compact) 3.dp else (5f * safeScale).dp
        val leftSummaryMaxWidthPx = with(density) {
            (sideColumnWidth - (if (showBattery) batteryWidthDp + batteryGapDp else 0.dp))
                .coerceAtLeast(18.dp)
                .toPx()
        }
        val summaryStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
            shadow = footerLightShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val summaryFontSize = rememberMaxFitSingleLineFontSize(
            text = loaded?.summary.orEmpty(),
            style = summaryStyle,
            maxWidthPx = leftSummaryMaxWidthPx,
            minSp = if (compact) 5.5f else 9.5f,
            maxSp = if (compact) 6f else 12.5f * safeScale,
        )

        val isCityTight = sideColumnWidth < (if (compact) 46.dp else (92f * safeScale).dp) ||
            maximizedCityFontSize.value < (if (compact) 6.5f else 11.5f)
        val replaceCityWithBattery = showBattery && loaded != null && (compact || isCityTight)

        val smokedShape = RoundedCornerShape(smokedCorner)
        val smokedBrush = Brush.verticalGradient(
            0.00f to smokedGlassTop,
            1.00f to smokedGlassBottom,
        )

        // Outermost root Box (no clip/clipToBounds)
Box(
    modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 6.dp),
) {
            // Inner plate + cards container; bottomProtrusion guarantees unclipped icon overhang below glass edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = bottomProtrusion),
            ) {
                // Wider Dynamic Wallpaper-Tinted Smoked-Glass Backing Plate
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = topCardInset)
                        .drawBehind {
                            val radiusPx = smokedCorner.toPx()
                            val shadowInset = if (compact) 3.dp.toPx() else 7.dp.toPx()
                            val shadowDrop = if (compact) 3.dp.toPx() else 6.dp.toPx()
                            val shadowW = (size.width - shadowInset * 2f).coerceAtLeast(2f)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.08f),
                                        Color.Black.copy(alpha = 0.42f),
                                    ),
                                    startY = size.height * 0.45f,
                                    endY = size.height + shadowDrop,
                                ),
                                topLeft = Offset(shadowInset, shadowDrop),
                                size = Size(shadowW, size.height),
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
                                drawLine(
                                    color = Color.White.copy(alpha = 0.28f),
                                    start = Offset(smokedCorner.toPx() * 0.45f, 1.dp.toPx()),
                                    end = Offset(size.width - smokedCorner.toPx() * 0.45f, 1.dp.toPx()),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            },
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(
                                modifier = Modifier.height(
                                    (tileHeight - topCardInset + (if (compact) 1.dp else (3f * safeScale).dp))
                                        .coerceAtLeast(20.dp),
                                ),
                            )

                            Row(
                                verticalAlignment = Alignment.Top,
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
                                        start = footerOuterPad,
                                        end = footerOuterPad,
                                        top = if (compact) 2.dp else 4.dp,
                                        bottom = if (compact) 4.dp else 7.dp,
                                    )
                                    .testTag("convex_flip_weather_footer"),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (replaceCityWithBattery) {
                                        HorizontalBatteryBadge(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            contentColor = Color.White,
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                            width = batteryWidthDp,
                                            height = batteryHeightDp,
                                        )
                                    } else {
                                        Text(
                                            text = displayedLeftTitle,
                                            style = cityBaseStyle.copy(
                                                fontSize = maximizedCityFontSize,
                                                lineHeight = (maximizedCityFontSize.value * 1.08f).sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.96f),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (loaded != null) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(batteryGapDp),
                                        ) {
                                            Text(
                                                text = weatherState.summary,
                                                style = summaryStyle.copy(fontSize = summaryFontSize),
                                                color = Color.White.copy(alpha = 0.84f),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (showBattery && !replaceCityWithBattery) {
                                                HorizontalBatteryBadge(
                                                    batteryPercent = batteryPercent,
                                                    isCharging = isCharging,
                                                    contentColor = Color.White,
                                                    fontFamily = secondaryFont,
                                                    fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                                    width = batteryWidthDp,
                                                    height = batteryHeightDp,
                                                )
                                            }
                                        }
                                    } else if (showBattery) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        HorizontalBatteryBadge(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            contentColor = Color.White,
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                            width = batteryWidthDp,
                                            height = batteryHeightDp,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(centerSpacerWidth))

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (loaded != null) {
                                        val today = loaded.dailyForecasts.firstOrNull()
                                        val todayHigh = today?.temperatureMaxC ?: loaded.temperatureC
                                        val todayLow = today?.temperatureMinC ?: loaded.temperatureC
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp, Alignment.End),
                                        ) {
                                            Text(
                                                text = formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = false),
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontFamily = secondaryFont,
                                                    fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                    fontSize = (if (compact) 10.5f else 24f * safeScale).sp,
                                                    shadow = footerLightShadow,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCompactDegree(todayHigh, useFahrenheit, includeUnit = false),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = footerLightShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = Color.White.copy(alpha = 0.92f),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = formatCompactDegree(todayLow, useFahrenheit, includeUnit = false),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = footerLightShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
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
                }

                // Horizontal Convex Bowed Card Time Tiles (no split line, no hinges)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(tileGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = tileHorizontalInset)
                        .zIndex(1f),
                ) {
                    val convexDigitSize = minOf(
                        if (compact) 29f else 80f * safeScale,
                        tileHeight.value * 0.70f,
                    ).sp
                    val convexHeaderSize = (if (compact) 6f else 12.5f * safeScale).sp
                    val convexAmPmSize = (if (compact) 6f else 11.5f * safeScale).sp
                    val digitTopOffset = if (compact) 7.dp else (14f * safeScale).dp

                    ConvexBowedTimeTile(
                        digitText = timeParts.hourCompact,
                        topHeaderText = timeParts.weekdayFullText,
                        digitColor = dynamicDarkTextColor,
                        headerColor = dynamicDarkTextColor.copy(alpha = 0.76f),
                        cornerRadius = tileCorner,
                        fontFamily = primaryFont,
                        headerFontFamily = secondaryFont,
                        digitFontSize = convexDigitSize,
                        digitTopPadding = digitTopOffset,
                        headerFontSize = convexHeaderSize,
                        amPmText = null,
                        amPmSize = convexAmPmSize,
                        modifier = Modifier
                            .weight(1f)
                            .height(tileHeight),
                    )
                    ConvexBowedTimeTile(
                        digitText = timeParts.minute2Digit,
                        topHeaderText = timeParts.monthDayText,
                        digitColor = dynamicDarkTextColor,
                        headerColor = dynamicDarkTextColor.copy(alpha = 0.76f),
                        cornerRadius = tileCorner,
                        fontFamily = primaryFont,
                        headerFontFamily = secondaryFont,
                        digitFontSize = convexDigitSize,
                        digitTopPadding = digitTopOffset,
                        headerFontSize = convexHeaderSize,
                        amPmText = timeParts.amPm,
                        amPmSize = convexAmPmSize,
                        modifier = Modifier
                            .weight(1f)
                            .height(tileHeight),
                    )
                }
            }

            // Top-level sibling on highest zIndex: exact breakout pattern from Flip Forecast & Compact Flip Glass
            VolumetricWeatherArtwork(
                weatherCode = loaded?.weatherCode ?: 3,
                isDay = loaded?.isDay ?: !isNightMode,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    //.offset(y = bottomProtrusion + 8.dp) 
                    .offset(x = 8.dp, y = bottomProtrusion + 14.dp)                   
                    .size(weatherIconSize)
                    .zIndex(10f),
            )
        }
    }
}

@Composable
private fun ConvexBowedTimeTile(
    digitText: String,
    digitColor: Color,
    cornerRadius: Dp,
    fontFamily: FontFamily,
    digitFontSize: TextUnit,
    amPmText: String?,
    amPmSize: TextUnit,
    modifier: Modifier = Modifier,
    digitTopPadding: Dp = 0.dp,
    topHeaderText: String? = null,
    headerColor: Color = digitColor.copy(alpha = 0.76f),
    headerFontFamily: FontFamily = fontFamily,
    headerFontSize: TextUnit = amPmSize,
) {
    val tileShape = RoundedCornerShape(cornerRadius)
    val cylindricalBrush = Brush.verticalGradient(
        0.00f to Color(0xFFE2E4E8),
        0.38f to Color(0xFFFFFFFF),
        0.78f to Color(0xFFD1D5DB),
        1.00f to Color(0xFF9CA3AF),
    )

    Box(
        modifier = modifier
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val shadowScale = if (cornerRadius < 10.dp) 0.55f else 1f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.30f),
                    topLeft = Offset(0f, 3.2.dp.toPx() * shadowScale),
                    size = size,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }
            .clip(tileShape)
            .background(cylindricalBrush)
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.75f),
                    start = Offset(radiusPx * 0.45f, 1.dp.toPx()),
                    end = Offset(size.width - radiusPx * 0.45f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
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
                        top = if (cornerRadius < 10.dp) 3.dp else 6.dp,
                        start = 4.dp,
                        end = 4.dp,
                    ),
            )
        }

        Text(
            text = digitText,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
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

@Composable
private fun HorizontalBatteryBadge(
    batteryPercent: Int,
    isCharging: Boolean,
    contentColor: Color,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val clamped = batteryPercent.coerceIn(0, 100)
    val a11yLabel = if (isCharging) {
        "${stringResource(R.string.cd_battery_charging)} $clamped%"
    } else {
        "${stringResource(R.string.cd_battery_level)} $clamped%"
    }
    val fillTint = contentColor

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = width, height = height)
            .semantics { contentDescription = a11yLabel }
            .testTag("flip_widget_battery_badge"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = (size.height * 0.085f).coerceIn(1.dp.toPx(), 1.6.dp.toPx())
            val nubWidth = (size.width * 0.085f).coerceAtLeast(2.dp.toPx())
            val bodyWidth = (size.width - nubWidth - strokePx * 0.5f).coerceAtLeast(4f)
            val bodyHeight = (size.height - strokePx).coerceAtLeast(4f)
            val corner = bodyHeight * 0.24f

            // Subtle dark interior backing for high legibility of percentage inside
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.42f),
                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(corner, corner),
            )

            // Horizontal charge fill level inside body
            val pad = strokePx * 1.15f
            val innerW = (bodyWidth - pad * 2f).coerceAtLeast(1f)
            val innerH = (bodyHeight - pad * 2f).coerceAtLeast(1f)
            val fillW = (innerW * (clamped / 100f)).coerceIn(0f, innerW)
            if (fillW > 0.5f) {
                drawRoundRect(
                    color = fillTint.copy(alpha = if (isCharging) 0.58f else 0.42f),
                    topLeft = Offset(strokePx * 0.5f + pad, strokePx * 0.5f + pad),
                    size = Size(fillW, innerH),
                    cornerRadius = CornerRadius(corner * 0.6f, corner * 0.6f),
                )
            }

            // Battery outline
            drawRoundRect(
                color = contentColor.copy(alpha = 0.88f),
                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokePx),
            )

            // Positive terminal nub on right end
            val nubH = bodyHeight * 0.44f
            drawRoundRect(
                color = contentColor.copy(alpha = 0.88f),
                topLeft = Offset(bodyWidth + strokePx * 0.8f, (size.height - nubH) * 0.5f),
                size = Size(nubWidth - strokePx * 0.3f, nubH),
                cornerRadius = CornerRadius(nubWidth * 0.5f, nubWidth * 0.5f),
            )
        }

        // Centered percentage inside battery icon body (offset slightly left of right nub)
        Text(
            text = "$clamped%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize,
                letterSpacing = (-0.3).sp,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, 0.7f),
                    blurRadius = 2.5f,
                ),
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(end = width * 0.08f),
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
    bulgeSide: Int = 0,
    bulgeBowAmount: Dp = 0.dp,
) {
    val tileShape: Shape = remember(cornerRadius, bulgeSide, bulgeBowAmount) {
        if (bulgeSide != 0 && bulgeBowAmount > 0.dp) {
            HalfBowedTileShape(
                cornerRadius = cornerRadius,
                bowAmount = bulgeBowAmount,
                bulgeSide = bulgeSide,
            )
        } else {
            RoundedCornerShape(cornerRadius)
        }
    }
    val tileBrush = Brush.verticalGradient(
        0.00f to topSurfaceColor,
        0.49f to topSurfaceColor.copy(alpha = 0.96f),
        0.51f to bottomSurfaceColor.copy(alpha = 0.96f),
        1.00f to bottomSurfaceColor,
    )

    Box(
        modifier = modifier
            .then(
                if (bulgeSide != 0) {
                    Modifier.graphicsLayer {
                        cameraDistance = 15f * density
                        // Left card (-1) tilts inner right edge toward viewer (-Y rot); right card (+1) mirrors (+Y rot)
                        rotationY = if (bulgeSide < 0) -3.4f else 3.4f
                        transformOrigin = if (bulgeSide < 0) {
                            TransformOrigin(1f, 0.5f)
                        } else {
                            TransformOrigin(0f, 0.5f)
                        }
                    }
                } else {
                    Modifier
                },
            )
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
                } else if (bulgeSide != 0) {
                    val bowPx = bulgeBowAmount.toPx()
                    val shadowPath = buildHalfBowedTilePath(
                        width = size.width,
                        height = size.height,
                        cornerPx = radiusPx,
                        bowPx = bowPx,
                        bulgeSide = bulgeSide,
                    )
                    shadowPath.translate(Offset(0f, 3.2.dp.toPx() * stackScale))
                    drawPath(
                        path = shadowPath,
                        color = Color.Black.copy(alpha = if (isNightMode) 0.46f else 0.34f),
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
                if (bulgeSide != 0) {
                    // Curved horizontal dome shading: brighter near inner center spine, softly shaded at outer edge
                    val horizontalSheen = if (bulgeSide < 0) {
                        Brush.horizontalGradient(
                            0.00f to Color.Black.copy(alpha = 0.08f),
                            0.55f to Color.Transparent,
                            1.00f to Color.White.copy(alpha = 0.18f),
                        )
                    } else {
                        Brush.horizontalGradient(
                            0.00f to Color.White.copy(alpha = 0.18f),
                            0.45f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.08f),
                        )
                    }
                    drawRect(brush = horizontalSheen)
                }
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
