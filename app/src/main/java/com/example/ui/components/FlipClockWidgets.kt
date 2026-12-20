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
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.example.model.WeatherWidgetBackgroundMode
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private fun lerpGlassAlpha(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

@Composable
private fun WeatherPrecipUvRow(
    precipPercent: Int?,
    uvIndex: Double?,
    textStyle: TextStyle,
    textColor: Color,
    precipIconTint: Color,
    iconSize: Dp,
    itemSpacing: Dp,
    horizontalArrangement: Arrangement.Horizontal,
    dropShadowEnabled: Boolean = false,
    iconShadowColor: Color = Color.Black.copy(alpha = 0.62f),
    modifier: Modifier = Modifier,
) {
    val precipText = precipPercent?.let { "$it%" } ?: "--%"
    val uvText = uvIndex?.let { "UV ${it.roundToInt()}" } ?: "UV --"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement,
        modifier = modifier,
    ) {
        VeilAdaptiveIcon(
            imageVector = Icons.Rounded.WaterDrop,
            contentDescription = stringResource(R.string.cd_precip_probability),
            tint = precipIconTint,
            iconSize = iconSize,
            dropShadowEnabled = dropShadowEnabled,
            shadowColor = iconShadowColor,
        )
        Spacer(modifier = Modifier.width(if (iconSize < 9.dp) 1.5.dp else 2.5.dp))
        Text(
            text = precipText,
            style = textStyle,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(itemSpacing))
        Text(
            text = "·",
            style = textStyle,
            color = textColor.copy(alpha = (textColor.alpha * 0.72f).coerceIn(0f, 1f)),
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.width(itemSpacing))
        Text(
            text = uvText,
            style = textStyle,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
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
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    forceDarkPreviewCard: Boolean = false,
    showBattery: Boolean = false,
    batteryPercent: Int = 100,
    isCharging: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard && !isTransparent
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

    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val lacksCardBacking = isTransparent ||
        (inheritTheme && widgetVisuals != null && widgetVisuals.baseColor.alpha < 0.14f && widgetVisuals.scrimColor.alpha < 0.10f)
    val tokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = widgetBoundsInRoot,
        isTransparent = lacksCardBacking,
        cardContentColor = widgetVisuals?.effectiveContentColor,
        forceLightPreviewInk = forceDarkPreviewCard,
        adaptive = adaptiveContrast,
    )
    val stripTextPrimary = tokens.primaryColor
    val stripTextSecondary = tokens.secondaryColor
    val precipAccent = tokens.precipAccentColor
    val stripPrimaryTextShadow = tokens.primaryTextShadow
    val stripSecondaryTextShadow = tokens.secondaryTextShadow

    val timeParts = remember(timeText, is24Hour, locale) {
        extractFlipClockTimeParts(timeText = timeText, is24Hour = is24Hour, locale = locale)
    }
    val safeScale = scale.coerceIn(0.42f, 1.35f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                widgetBoundsInRoot = coords.boundsInRoot()
            }
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClockClick,
                    )
                } else {
                    Modifier
                },
            )
            .testTag("flip_forecast_clock_widget"),
    ) {
        val compact = isPreview || maxWidth < 210.dp || scale <= 0.50f
        val tileHorizontalInset = if (compact) 4.dp else 10.dp
        val tileGap = if (compact) 6.dp else 12.dp
        val tileWidth = ((maxWidth - tileHorizontalInset * 2 - tileGap) / 2f).coerceAtLeast(36.dp)
        val tileAspectRatio = if (compact) 1.44f else 1.28f
        val tileHeight = if (compact) {
            tileWidth / tileAspectRatio
        } else {
            (tileWidth / tileAspectRatio) * safeScale.coerceIn(0.86f, 1.16f)
        }
        val digitScaleFactor = if (compact) {
            0.80f
        } else {
            (0.76f * safeScale.coerceIn(0.75f, 1.16f)).coerceIn(0.54f, 0.86f)
        }
        val digitFontSize = (tileHeight.value * digitScaleFactor).sp
        val amPmSize = (if (compact) 6.5f else 12f * safeScale).sp
        val tileCorner = if (compact) 7.dp else (14f * safeScale.coerceAtMost(1.15f)).dp
        val glassCorner = if (compact) 9.dp else (18f * safeScale.coerceAtMost(1.15f)).dp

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

        val batteryWidthDp = if (compact) 20.dp else (34f * safeScale).dp
        val batteryHeightDp = if (compact) 9.5.dp else (15f * safeScale).dp
        val batteryGapDp = if (compact) 3.dp else (5f * safeScale).dp

        val dateStyle = MaterialTheme.typography.titleMedium.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(stripTextPrimary, FontWeight.Bold),
            shadow = stripPrimaryTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val dateFontSize = rememberMaxFitSingleLineFontSize(
            text = timeParts.dateShortText,
            style = dateStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = if (compact) 5.5f else 9.5f,
            maxSp = if (compact) 6.8f else 14f * safeScale,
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
        val tempMaxWidthPx = with(density) {
            (sideColumnWidth - (if (showBattery) batteryWidthDp + batteryGapDp else 0.dp))
                .coerceAtLeast(18.dp)
                .toPx()
        }
        val tempFontSize = rememberMaxFitSingleLineFontSize(
            text = tempText,
            style = tempStyle,
            maxWidthPx = tempMaxWidthPx,
            minSp = if (compact) 7f else 12.5f,
            maxSp = if (compact) 9f else 20f * safeScale,
        )

        val precipPercent = loaded?.precipitationProbabilityPercent
            ?: loaded?.dailyForecasts?.firstOrNull()?.precipitationProbabilityPercent
        val uvIndex = loaded?.uvIndex ?: loaded?.dailyForecasts?.firstOrNull()?.uvIndexMax
        val precipDisplayText = precipPercent?.let { "$it%" } ?: "--%"
        val uvDisplayText = uvIndex?.let { "UV ${it.roundToInt()}" } ?: "UV --"
        val precipUvSpacing = if (compact) 2.5.dp else (4.5f * safeScale).dp
        val precipIconSize = if (compact) 6.5.dp else (11.5f * safeScale).dp
        val precipUvReservedPx = with(density) {
            (precipIconSize + precipUvSpacing * 2 + 4.dp).toPx()
        }
        val precipUvStyle = MaterialTheme.typography.labelMedium.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(stripTextSecondary, FontWeight.Medium),
            shadow = stripSecondaryTextShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val precipUvFontSize = rememberMaxFitSingleLineFontSize(
            text = "$precipDisplayText·$uvDisplayText",
            style = precipUvStyle,
            maxWidthPx = (sideColumnMaxWidthPx - precipUvReservedPx).coerceAtLeast(18f),
            minSp = if (compact) 5f else 9f,
            maxSp = if (compact) 5.8f else 12f * safeScale,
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
                    if (!isTransparent) {
                        if (inheritTheme) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(top = tileHeight * 0.45f)
                                    .veilSurface(
                                        tier = VeilSurfaceTier.ELEVATED,
                                        componentKey = VeilComponentKeys.CLOCK_WIDGETS,
                                        shape = unifiedGlassShape,
                                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                        isAdaptiveNightActive = isNightMode,
                                    ),
                            )
                        } else {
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
                        }
                    }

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
                                .then(
                                    if (interactive) {
                                        Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {
                                                when (weatherState) {
                                                    is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                                                    else -> onOpenWeatherApp()
                                                }
                                            },
                                        )
                                    } else {
                                        Modifier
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
                                    Text(
                                        text = timeParts.dateShortText,
                                        style = dateStyle.copy(fontSize = dateFontSize),
                                        color = stripTextPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                    when (weatherState) {
                                        is WeatherState.NeedsPermission -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                VeilAdaptiveIcon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = stringResource(R.string.cd_weather_icon),
                                                    tint = stripTextSecondary,
                                                    iconSize = if (compact) 7.dp else 12.dp,
                                                    dropShadowEnabled = tokens.isTransparentBacked,
                                                    shadowColor = tokens.iconDropShadowColor,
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(batteryGapDp, Alignment.End),
                                    ) {
                                        if (showBattery) {
                                            HorizontalBatteryBadge(
                                                batteryPercent = batteryPercent,
                                                isCharging = isCharging,
                                                contentColor = stripTextPrimary,
                                                fontFamily = secondaryFont,
                                                fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                                width = batteryWidthDp,
                                                height = batteryHeightDp,
                                                dropShadowEnabled = tokens.isTransparentBacked,
                                                shadowColor = tokens.iconDropShadowColor,
                                            )
                                        }
                                        Text(
                                            text = tempText,
                                            style = tempStyle.copy(fontSize = tempFontSize),
                                            color = stripTextPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (loaded != null) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        WeatherPrecipUvRow(
                                            precipPercent = precipPercent,
                                            uvIndex = uvIndex,
                                            textStyle = precipUvStyle.copy(
                                                fontSize = precipUvFontSize,
                                                lineHeight = (precipUvFontSize.value * 1.08f).sp,
                                            ),
                                            textColor = stripTextSecondary,
                                            precipIconTint = precipAccent,
                                            iconSize = precipIconSize,
                                            itemSpacing = precipUvSpacing,
                                            horizontalArrangement = Arrangement.End,
                                            dropShadowEnabled = tokens.isTransparentBacked,
                                            iconShadowColor = tokens.iconDropShadowColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Top-level sibling on highest zIndex: top half overlaps flip tiles, bottom protrudes 8-12dp past glass
                VeilShadowedWeatherArtwork(
                    weatherCode = heroWeatherCode,
                    isDay = heroIsDay,
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.weatherArtworkShadowColor,
                    blurRadius = tokens.dropShadowBlurDp,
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
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    compact: Boolean = false,
    forceDarkPreviewCard: Boolean = false,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard && !isTransparent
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
    val safeScale = scale.coerceIn(0.45f, 1.35f)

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
    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val lacksCardBacking = isTransparent ||
        (inheritTheme && widgetVisuals != null && widgetVisuals.baseColor.alpha < 0.14f && widgetVisuals.scrimColor.alpha < 0.10f)
    val tokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = widgetBoundsInRoot,
        isTransparent = lacksCardBacking && !compact,
        cardContentColor = widgetVisuals?.effectiveContentColor,
        forceLightPreviewInk = forceDarkPreviewCard,
        adaptive = adaptiveContrast,
    )
    val forecastTextPrimary = tokens.primaryColor
    val forecastTextSecondary = tokens.secondaryColor
    val forecastPrimaryShadow = tokens.primaryTextShadow
    val forecastSecondaryShadow = tokens.secondaryTextShadow
    val precipAccent = tokens.precipAccentColor
    val precipTextShadow = tokens.secondaryTextShadow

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
            .onGloballyPositioned { coords ->
                widgetBoundsInRoot = coords.boundsInRoot()
            }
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

            val cardSurfaceModifier = when {
                isTransparent -> Modifier.clip(cardShape)
                inheritTheme -> Modifier.veilSurface(
                    tier = VeilSurfaceTier.ELEVATED,
                    componentKey = VeilComponentKeys.CLOCK_WIDGETS,
                    shape = cardShape,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = isNightMode,
                )
                else -> Modifier
                    .clip(cardShape)
                    .background(cardBrush)
                    .border(0.85.dp, borderColor, cardShape)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .then(cardSurfaceModifier)
                    .then(
                        if (interactive) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenWeatherApp,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(
                        horizontal = if (compact) 2.dp else 3.dp,
                        vertical = ((if (compact) 4f else 6f) * safeScale.coerceAtLeast(0.85f)).dp,
                    ),
            ) {
                val daySp = (if (compact) 8f else 11.5f) * safeScale
                val condSp = (if (compact) 7f else 9.5f) * safeScale
                val highLowSp = (if (compact) 7.5f else 10.5f) * safeScale
                val precipSp = (if (compact) 7.5f else 10.5f) * safeScale
                Text(
                    text = dayAbbr,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(forecastTextPrimary, FontWeight.SemiBold),
                        fontSize = daySp.sp,
                        lineHeight = (daySp * 1.22f).sp,
                        shadow = forecastPrimaryShadow,
                    ),
                    color = forecastTextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
                VeilShadowedWeatherArtwork(
                    weatherCode = dayCode,
                    isDay = idx != 2,
                    dropShadowEnabled = tokens.isTransparentBacked,
                    shadowColor = tokens.weatherArtworkShadowColor,
                    blurRadius = 4.5.dp,
                    modifier = Modifier.size(((if (compact) 18f else 27f) * safeScale.coerceAtMost(1.22f)).dp),
                )
                Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
                Text(
                    text = shortWeatherConditionLabel(dayCode),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(forecastTextSecondary, FontWeight.Normal),
                        fontSize = condSp.sp,
                        lineHeight = (condSp * 1.22f).sp,
                        shadow = forecastSecondaryShadow,
                    ),
                    color = forecastTextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = highLowText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(forecastTextPrimary, FontWeight.SemiBold),
                        fontSize = highLowSp.sp,
                        lineHeight = (highLowSp * 1.22f).sp,
                        shadow = forecastPrimaryShadow,
                    ),
                    color = forecastTextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = precipText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = secondaryFont,
                        fontWeight = resolveSmartDesktopFontWeight(precipAccent, FontWeight.SemiBold),
                        fontSize = precipSp.sp,
                        lineHeight = (precipSp * 1.22f).sp,
                        shadow = precipTextShadow,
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
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    forceDarkPreviewCard: Boolean = false,
    showBattery: Boolean = false,
    batteryPercent: Int = 100,
    isCharging: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(context)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isNightMode = adaptiveContrast.isOverrideActive
    val wallpaperTint = LocalWallpaperTint.current
    val veilTheme = LocalVeilTheme.current
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val inheritTheme = veilTheme.widgetsInheritTheme && !forceDarkPreviewCard && !isTransparent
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
    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val lacksCardBacking = isTransparent ||
        (inheritTheme && widgetVisuals != null && widgetVisuals.baseColor.alpha < 0.14f && widgetVisuals.scrimColor.alpha < 0.10f)
    val tokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = widgetBoundsInRoot,
        isTransparent = lacksCardBacking,
        cardContentColor = widgetVisuals?.effectiveContentColor,
        forceLightPreviewInk = forceDarkPreviewCard,
        adaptive = adaptiveContrast,
    )
    val footerPrimaryInk = tokens.primaryColor
    val footerSecondaryInk = tokens.secondaryColor
    val footerMutedInk = tokens.mutedColor
    val footerPrimaryShadow = tokens.primaryTextShadow
    val footerSecondaryShadow = tokens.secondaryTextShadow
    val footerMutedShadow = tokens.mutedTextShadow
    val precipAccent = tokens.precipAccentColor

    val timeParts = remember(timeText, is24Hour, locale) {
        extractFlipClockTimeParts(timeText = timeText, is24Hour = is24Hour, locale = locale)
    }
    val safeScale = scale.coerceIn(0.42f, 1.35f)
    val loaded = weatherState as? WeatherState.Loaded

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                widgetBoundsInRoot = coords.boundsInRoot()
            }
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClockClick,
                    )
                } else {
                    Modifier
                },
            )
            .testTag("convex_flip_glass_clock_widget"),
    ) {
        val compact = isPreview || maxWidth < 210.dp || scale <= 0.50f
        val topCardInset = if (compact) 8.dp else 16.dp
        val tileHorizontalInset = if (compact) 8.dp else 14.dp
        val tileGap = if (compact) 8.dp else 16.dp
        val smokedCorner = if (compact) 10.dp else (18f * safeScale.coerceAtMost(1.15f)).dp
        val tileCorner = if (compact) 8.dp else (16f * safeScale).dp.coerceIn(10.dp, 18.dp)
        val tileWidthApprox = ((maxWidth - tileHorizontalInset * 2 - tileGap) / 2f).coerceAtLeast(36.dp)
        val tileHeight = if (compact) 44.dp else minOf((114f * safeScale).dp, tileWidthApprox * 1.05f)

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

        val leftPrimaryStyle = MaterialTheme.typography.titleSmall.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(footerPrimaryInk, FontWeight.SemiBold),
            shadow = footerPrimaryShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val displayedLeftTitle = when (weatherState) {
            is WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
            is WeatherState.Loaded -> weatherState.summary
            WeatherState.Loading -> stringResource(R.string.weather_loading)
            WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
        }
        val leftPrimaryFontSize = rememberMaxFitSingleLineFontSize(
            text = displayedLeftTitle,
            style = leftPrimaryStyle,
            maxWidthPx = sideColumnMaxWidthPx,
            minSp = if (compact) 6f else 10f,
            maxSp = if (compact) 8f else 16f * safeScale,
        )

        val batteryWidthDp = if (compact) 20.dp else (34f * safeScale).dp
        val batteryHeightDp = if (compact) 9.5.dp else (15f * safeScale).dp
        val batteryGapDp = if (compact) 3.dp else (5f * safeScale).dp

        val precipPercent = loaded?.precipitationProbabilityPercent
            ?: loaded?.dailyForecasts?.firstOrNull()?.precipitationProbabilityPercent
        val uvIndex = loaded?.uvIndex ?: loaded?.dailyForecasts?.firstOrNull()?.uvIndexMax
        val precipDisplayText = precipPercent?.let { "$it%" } ?: "--%"
        val uvDisplayText = uvIndex?.let { "UV ${it.roundToInt()}" } ?: "UV --"
        val precipUvSpacing = if (compact) 2.5.dp else (4.5f * safeScale).dp
        val precipIconSize = if (compact) 6.5.dp else (11.5f * safeScale).dp
        val leftMetaMaxWidthPx = with(density) {
            (sideColumnWidth - (if (showBattery) batteryWidthDp + batteryGapDp else 0.dp) -
                precipIconSize - precipUvSpacing * 2 - 4.dp)
                .coerceAtLeast(16.dp)
                .toPx()
        }
        val precipUvStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = secondaryFont,
            fontWeight = resolveSmartDesktopFontWeight(footerSecondaryInk, FontWeight.Medium),
            shadow = footerSecondaryShadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
        val precipUvFontSize = rememberMaxFitSingleLineFontSize(
            text = "$precipDisplayText·$uvDisplayText",
            style = precipUvStyle,
            maxWidthPx = leftMetaMaxWidthPx,
            minSp = if (compact) 5f else 9f,
            maxSp = if (compact) 5.8f else 12f * safeScale,
        )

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
                        .then(
                            if (isTransparent) {
                                Modifier
                            } else {
                                Modifier.drawBehind {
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
                                }
                            },
                        ),
                ) {
                    val backingModifier = when {
                        isTransparent -> Modifier.fillMaxWidth()
                        inheritTheme -> Modifier
                            .fillMaxWidth()
                            .veilSurface(
                                tier = VeilSurfaceTier.ELEVATED,
                                componentKey = VeilComponentKeys.CLOCK_WIDGETS,
                                shape = smokedShape,
                                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                isAdaptiveNightActive = isNightMode,
                            )
                        else -> Modifier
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
                            }
                    }

                    Surface(
                        shape = smokedShape,
                        color = Color.Transparent,
                        border = if (inheritTheme || isTransparent) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = backingModifier,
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
                                    .then(
                                        if (interactive) {
                                            Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    when (weatherState) {
                                                        is WeatherState.NeedsPermission -> onRequestWeatherPermission()
                                                        else -> onOpenWeatherApp()
                                                    }
                                                },
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(
                                        start = footerOuterPad,
                                        end = footerOuterPad,
                                        top = if (compact) 2.dp else (4f * safeScale).dp,
                                        bottom = if (compact) 4.dp else (7f * safeScale).dp,
                                    )
                                    .testTag("convex_flip_weather_footer"),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = displayedLeftTitle,
                                        style = leftPrimaryStyle.copy(
                                            fontSize = leftPrimaryFontSize,
                                            lineHeight = (leftPrimaryFontSize.value * 1.08f).sp,
                                        ),
                                        color = footerPrimaryInk.copy(alpha = 0.96f),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (loaded != null) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(batteryGapDp),
                                        ) {
                                            WeatherPrecipUvRow(
                                                precipPercent = precipPercent,
                                                uvIndex = uvIndex,
                                                textStyle = precipUvStyle.copy(fontSize = precipUvFontSize),
                                                textColor = footerSecondaryInk,
                                                precipIconTint = precipAccent,
                                                iconSize = precipIconSize,
                                                itemSpacing = precipUvSpacing,
                                                horizontalArrangement = Arrangement.Start,
                                                dropShadowEnabled = tokens.isTransparentBacked,
                                                iconShadowColor = tokens.iconDropShadowColor,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (showBattery) {
                                                HorizontalBatteryBadge(
                                                    batteryPercent = batteryPercent,
                                                    isCharging = isCharging,
                                                    contentColor = footerPrimaryInk,
                                                    fontFamily = secondaryFont,
                                                    fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                                    width = batteryWidthDp,
                                                    height = batteryHeightDp,
                                                    dropShadowEnabled = tokens.isTransparentBacked,
                                                    shadowColor = tokens.iconDropShadowColor,
                                                )
                                            }
                                        }
                                    } else if (showBattery) {
                                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                                        HorizontalBatteryBadge(
                                            batteryPercent = batteryPercent,
                                            isCharging = isCharging,
                                            contentColor = footerPrimaryInk,
                                            fontFamily = secondaryFont,
                                            fontSize = (if (compact) 5f else 8.5f * safeScale).sp,
                                            width = batteryWidthDp,
                                            height = batteryHeightDp,
                                            dropShadowEnabled = tokens.isTransparentBacked,
                                            shadowColor = tokens.iconDropShadowColor,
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
                                                    fontWeight = resolveSmartDesktopFontWeight(footerPrimaryInk, FontWeight.Normal),
                                                    fontSize = (if (compact) 10.5f else 24f * safeScale).sp,
                                                    shadow = footerPrimaryShadow,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                color = footerPrimaryInk,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCompactDegree(todayHigh, useFahrenheit, includeUnit = false),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(footerPrimaryInk, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = footerPrimaryShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = footerPrimaryInk.copy(alpha = 0.92f),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = formatCompactDegree(todayLow, useFahrenheit, includeUnit = false),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = secondaryFont,
                                                        fontWeight = resolveSmartDesktopFontWeight(footerMutedInk, FontWeight.Normal),
                                                        fontSize = (if (compact) 5.5f else 11.5f * safeScale).sp,
                                                        shadow = footerMutedShadow,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    color = footerMutedInk,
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
            VeilShadowedWeatherArtwork(
                weatherCode = loaded?.weatherCode ?: 3,
                isDay = loaded?.isDay ?: !isNightMode,
                dropShadowEnabled = tokens.isTransparentBacked,
                shadowColor = tokens.weatherArtworkShadowColor,
                blurRadius = tokens.dropShadowBlurDp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
    dropShadowEnabled: Boolean = false,
    shadowColor: Color = Color.Black.copy(alpha = 0.55f),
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

            if (dropShadowEnabled) {
                val shadowSpread = 1.5.dp.toPx()
                drawRoundRect(
                    color = shadowColor.copy(alpha = (shadowColor.alpha * 0.45f).coerceIn(0f, 1f)),
                    topLeft = Offset(strokePx * 0.5f - shadowSpread * 0.5f, strokePx * 0.5f + 1.dp.toPx()),
                    size = Size(bodyWidth + shadowSpread, bodyHeight + shadowSpread * 0.6f),
                    cornerRadius = CornerRadius(corner + shadowSpread * 0.5f, corner + shadowSpread * 0.5f),
                )
            }

            // Subtle dark interior backing for high legibility of percentage inside
            drawRoundRect(
                color = Color.Black.copy(alpha = if (dropShadowEnabled) 0.52f else 0.42f),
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
