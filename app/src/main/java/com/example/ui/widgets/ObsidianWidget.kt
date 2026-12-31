package com.example.ui.widgets
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ObsidianFontMode
import com.example.data.model.ObsidianGlobalStyle
import com.example.data.model.ObsidianModuleType
import com.example.data.model.ObsidianSurfaceMode
import com.example.data.model.ObsidianWidgetInstanceConfig
import com.example.model.DailyWeatherForecast
import com.example.model.WeatherState
import com.example.ui.components.VolumetricWeatherArtwork
import com.example.ui.components.formatCompactDegree
import com.example.ui.components.resolveNextFourForecastDays
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.ObsidianTokens
import com.example.ui.theme.VeilSurfaceTier
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private const val OBSIDIAN_NATURAL_WIDTH_DP = 320f
private const val OBSIDIAN_CLOCK_HEIGHT_DP = 96f
private const val OBSIDIAN_WEATHER_HEIGHT_DP = 174f
private const val OBSIDIAN_CALENDAR_WEEK_HEIGHT_DP = 132f
private const val OBSIDIAN_CALENDAR_MONTH_HEIGHT_DP = 286f
private const val OBSIDIAN_MODULE_DIVIDER_GAP_DP = 28f
private const val OBSIDIAN_MIN_SCALE = 0.50f
private const val OBSIDIAN_MAX_SCALE = 2.00f
private const val OBSIDIAN_MAX_EVENT_DOTS = 3

/**
 * Display span for the [ObsidianWidget] calendar module.
 */
enum class ObsidianCalendarViewMode {
    WEEK,
    MONTH,
}

@Immutable
private data class ObsidianResolvedPalette(
    val cardColor: Color,
    val troughColor: Color,
    val accentColor: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val mutedInk: Color,
    val dividerColor: Color,
    val highlightShadow: Color,
    val ambientShadow: Color,
    val borderHighlight: Color,
    val borderShadow: Color,
    val troughInnerShadow: Color,
    val troughInnerCatchlight: Color,
    val isLightSurface: Boolean,
)

@Immutable
private data class ObsidianTypographyContext(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight,
    val fontScale: Float,
) {
    fun style(
        sizeSp: Float,
        color: Color,
        lineHeightSp: Float = sizeSp * 1.18f,
        letterSpacingSp: Float = 0f,
        tabular: Boolean = false,
    ): TextStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSynthesis = FontSynthesis.All,
        fontSize = (sizeSp * fontScale).coerceAtLeast(8f).sp,
        lineHeight = (lineHeightSp * fontScale).coerceAtLeast(10f).sp,
        letterSpacing = (letterSpacingSp * fontScale).sp,
        color = color,
        fontFeatureSettings = if (tabular) "tnum" else null,
    )
}

@Immutable
private data class CalendarDayCell(
    val millis: Long,
    val dateKey: String,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
    val isToday: Boolean,
    val eventCount: Int,
)

/**
 * Single modular Neumorphic Obsidian widget composable capable of rendering 1, 2, or all 3
 * modules ([ObsidianModuleType.CALENDAR], [ObsidianModuleType.WEATHER], [ObsidianModuleType.CLOCK])
 * driven by the shared [ObsidianGlobalStyle] and locked [ObsidianTokens].
 */
@Composable
fun ObsidianWidget(
    instanceConfig: ObsidianWidgetInstanceConfig,
    globalStyle: ObsidianGlobalStyle,
    timeText: String,
    fullDateText: String,
    weatherState: WeatherState,
    batteryPercent: Int,
    isCharging: Boolean = false,
    nextAlarmText: String? = null,
    useFahrenheit: Boolean = false,
    eventCountsByDateKey: Map<String, Int> = emptyMap(),
    selectedDateMillis: Long = remember { System.currentTimeMillis() },
    onDateSelected: ((Long) -> Unit)? = null,
    onOpenCalendar: (() -> Unit)? = null,
    onOpenWeather: (() -> Unit)? = null,
    onOpenClock: (() -> Unit)? = null,
    onOpenBattery: (() -> Unit)? = null,
    onOpenAlarm: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val activeModules = remember(instanceConfig.enabledModules) {
        instanceConfig.enabledModules.distinct()
    }
    if (activeModules.isEmpty()) return

    var calendarViewMode by remember(instanceConfig.id) {
        mutableStateOf(ObsidianCalendarViewMode.WEEK)
    }

    val palette = rememberObsidianPalette(globalStyle = globalStyle)
    val globalFontFamily = LocalGlobalFontFamily.current
    val globalFontScale = LocalGlobalFontScale.current
    val themeWeight = MaterialTheme.typography.bodyMedium.fontWeight ?: FontWeight.Normal
    val resolvedFontWeight = when (globalStyle.fontMode) {
        ObsidianFontMode.THEME -> themeWeight
        ObsidianFontMode.EXTRA_LIGHT -> ObsidianTokens.DisplayWeight
    }

    val requestedScale = instanceConfig.scaleFactor
        .takeIf { it.isFinite() && it > 0f }
        ?.coerceIn(OBSIDIAN_MIN_SCALE, OBSIDIAN_MAX_SCALE)
        ?: 1.0f

    val estimatedBaseHeightDp = remember(activeModules, calendarViewMode) {
        val modulesHeight = activeModules.sumOf { module ->
            when (module) {
                ObsidianModuleType.CLOCK -> OBSIDIAN_CLOCK_HEIGHT_DP.toDouble()
                ObsidianModuleType.WEATHER -> OBSIDIAN_WEATHER_HEIGHT_DP.toDouble()
                ObsidianModuleType.CALENDAR -> if (calendarViewMode == ObsidianCalendarViewMode.MONTH) {
                    OBSIDIAN_CALENDAR_MONTH_HEIGHT_DP.toDouble()
                } else {
                    OBSIDIAN_CALENDAR_WEEK_HEIGHT_DP.toDouble()
                }
            }
        }.toFloat()
        val dividersHeight = (activeModules.size - 1).coerceAtLeast(0) * OBSIDIAN_MODULE_DIVIDER_GAP_DP
        modulesHeight + dividersHeight + (ObsidianTokens.CardPadding.value * 2f)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val naturalWidthDp = OBSIDIAN_NATURAL_WIDTH_DP * requestedScale
        val naturalHeightDp = estimatedBaseHeightDp * requestedScale

        val widthFit = if (maxWidth.value.isFinite() && maxWidth.value > 0f) {
            (maxWidth.value / naturalWidthDp).coerceAtMost(1f)
        } else {
            1f
        }
        val heightFit = if (constraints.hasBoundedHeight && maxHeight.value.isFinite() && maxHeight.value > 0f) {
            (maxHeight.value / naturalHeightDp).coerceAtMost(1f)
        } else {
            1f
        }

        val effectiveScale = (requestedScale * minOf(widthFit, heightFit))
            .coerceIn(OBSIDIAN_MIN_SCALE, OBSIDIAN_MAX_SCALE)
        val cardRadius = ObsidianTokens.CardRadius * effectiveScale
        val troughRadius = ObsidianTokens.TroughRadius * effectiveScale
        val cardPadding = ObsidianTokens.CardPadding * effectiveScale
        val moduleGap = (14f * effectiveScale).dp

        val typography = remember(globalFontFamily, resolvedFontWeight, globalFontScale, effectiveScale) {
            ObsidianTypographyContext(
                fontFamily = globalFontFamily,
                fontWeight = resolvedFontWeight,
                fontScale = globalFontScale * effectiveScale,
            )
        }

        val loadedWeather = weatherState as? WeatherState.Loaded

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("obsidian_widget_card")
                .obsidianNeumorphicCard(
                    cornerRadius = cardRadius,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                )
                .padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(moduleGap),
        ) {
            activeModules.forEachIndexed { index, module ->
                when (module) {
                    ObsidianModuleType.CLOCK -> ObsidianClockModule(
                        timeText = timeText,
                        fullDateText = fullDateText,
                        sunriseTimeIso = loadedWeather?.sunriseTimeIso,
                        sunsetTimeIso = loadedWeather?.sunsetTimeIso,
                        batteryPercent = batteryPercent,
                        isCharging = isCharging,
                        nextAlarmText = nextAlarmText,
                        palette = palette,
                        type = typography,
                        scale = effectiveScale,
                        onOpenClock = onOpenClock,
                        onOpenBattery = onOpenBattery,
                        onOpenAlarm = onOpenAlarm,
                    )

                    ObsidianModuleType.WEATHER -> ObsidianWeatherModule(
                        weatherState = weatherState,
                        useFahrenheit = useFahrenheit,
                        troughRadius = troughRadius,
                        palette = palette,
                        type = typography,
                        scale = effectiveScale,
                        onOpenWeather = onOpenWeather,
                    )

                    ObsidianModuleType.CALENDAR -> ObsidianCalendarModule(
                        viewMode = calendarViewMode,
                        onViewModeChange = { calendarViewMode = it },
                        selectedDateMillis = selectedDateMillis,
                        eventCountsByDateKey = eventCountsByDateKey,
                        troughRadius = troughRadius,
                        palette = palette,
                        type = typography,
                        scale = effectiveScale,
                        onDateSelected = onDateSelected,
                        onOpenCalendar = onOpenCalendar,
                    )
                }

                if (index < activeModules.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = palette.dividerColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberObsidianPalette(globalStyle: ObsidianGlobalStyle): ObsidianResolvedPalette {
    val veilTheme = LocalVeilTheme.current
    val wallpaperPrimary = LocalWallpaperPrimaryColor.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptive = LocalAdaptiveContrast.current
    val isNightOverride = adaptive.isOverrideActive
    val accent = globalStyle.accentColor

    return remember(globalStyle, veilTheme, wallpaperPrimary, wallpaperTint, isNightOverride, accent) {
        when (globalStyle.surfaceMode) {
            ObsidianSurfaceMode.CUSTOM_DARKNESS -> {
                val darknessAlpha = globalStyle.customDarknessAlpha.coerceIn(0f, 1f)
                val cardColor = ObsidianTokens.CardBase.copy(alpha = darknessAlpha)
                val troughColor = ObsidianTokens.RecessedTrough.copy(alpha = darknessAlpha)
                val primaryInk = if (isNightOverride) Color.White else Color(0xFFF3F6F9)
                ObsidianResolvedPalette(
                    cardColor = cardColor,
                    troughColor = troughColor,
                    accentColor = accent,
                    primaryInk = primaryInk,
                    secondaryInk = primaryInk.copy(alpha = if (isNightOverride) 0.90f else 0.78f),
                    mutedInk = primaryInk.copy(alpha = if (isNightOverride) 0.74f else 0.56f),
                    dividerColor = primaryInk.copy(alpha = 0.10f),
                    highlightShadow = Color.White.copy(alpha = 0.075f * darknessAlpha.coerceAtLeast(0.25f)),
                    ambientShadow = Color.Black.copy(alpha = 0.60f * darknessAlpha.coerceAtLeast(0.25f)),
                    borderHighlight = Color.White.copy(alpha = 0.14f),
                    borderShadow = Color.Black.copy(alpha = 0.36f),
                    troughInnerShadow = Color.Black.copy(alpha = 0.48f),
                    troughInnerCatchlight = Color.White.copy(alpha = 0.06f),
                    isLightSurface = false,
                )
            }

            ObsidianSurfaceMode.FOLLOW_THEME_AMBIENT -> {
                val themeBase = Color(veilTheme.surfaceBaseArgb.toInt()).copy(alpha = 1f)
                val ambientHue = lerp(wallpaperPrimary, wallpaperTint, 0.35f)
                val ambientBase = lerp(themeBase, ambientHue, 0.24f)
                val isLightAmbient = !isNightOverride && ambientBase.luminance() > 0.55f
                val cardOpaque = if (isLightAmbient) {
                    lerp(ambientBase, Color(0xFFF2F5F8), 0.38f)
                } else {
                    lerp(ObsidianTokens.CardBase, ambientBase, 0.48f)
                }
                val tierAlpha = veilTheme.surfaceTiers[VeilSurfaceTier.ELEVATED]?.opacity ?: 0.90f
                val surfaceAlpha = if (isNightOverride) {
                    maxOf(tierAlpha, 0.90f)
                } else {
                    tierAlpha.coerceIn(0.68f, 0.98f)
                }
                val cardColor = cardOpaque.copy(alpha = surfaceAlpha)
                val troughOpaque = if (isLightAmbient) {
                    lerp(cardOpaque, Color.Black, 0.08f)
                } else {
                    lerp(cardOpaque, Color.Black, 0.34f)
                }
                val troughColor = troughOpaque.copy(alpha = surfaceAlpha)
                val primaryInk = when {
                    isNightOverride -> Color.White
                    isLightAmbient -> Color(veilTheme.onSurfaceArgb.toInt()).takeIf { it.luminance() < 0.45f }
                        ?: Color(0xFF14181F)
                    else -> Color(veilTheme.onSurfaceArgb.toInt()).takeIf { it.luminance() > 0.45f }
                        ?: Color(0xFFF3F6F9)
                }
                ObsidianResolvedPalette(
                    cardColor = cardColor,
                    troughColor = troughColor,
                    accentColor = accent,
                    primaryInk = primaryInk,
                    secondaryInk = primaryInk.copy(alpha = if (isNightOverride) 0.90f else 0.78f),
                    mutedInk = primaryInk.copy(alpha = if (isNightOverride) 0.74f else 0.56f),
                    dividerColor = primaryInk.copy(alpha = 0.12f),
                    highlightShadow = if (isLightAmbient) {
                        Color.White.copy(alpha = 0.58f)
                    } else {
                        Color.White.copy(alpha = 0.085f)
                    },
                    ambientShadow = Color.Black.copy(alpha = if (isLightAmbient) 0.18f else 0.56f),
                    borderHighlight = Color.White.copy(alpha = if (isLightAmbient) 0.52f else 0.15f),
                    borderShadow = Color.Black.copy(alpha = if (isLightAmbient) 0.12f else 0.34f),
                    troughInnerShadow = Color.Black.copy(alpha = if (isLightAmbient) 0.16f else 0.46f),
                    troughInnerCatchlight = Color.White.copy(alpha = if (isLightAmbient) 0.45f else 0.07f),
                    isLightSurface = isLightAmbient,
                )
            }
        }
    }
}

private fun Modifier.obsidianNeumorphicCard(
    cornerRadius: Dp,
    shadowDepth: Float,
    palette: ObsidianResolvedPalette,
): Modifier = drawBehind {
    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) {
        return@drawBehind
    }
    val depth = shadowDepth.coerceIn(0f, 1.5f)
    val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
    val cr = CornerRadius(radiusPx, radiusPx)

    if (depth > 0f) {
        drawIntoCanvas { canvas ->
            val highlightPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().apply {
                    isAntiAlias = true
                    this.color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        10.dp.toPx() * depth,
                        -3.dp.toPx() * depth,
                        -3.dp.toPx() * depth,
                        palette.highlightShadow.toArgb(),
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, highlightPaint)

            val ambientPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().apply {
                    isAntiAlias = true
                    this.color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(
                        14.dp.toPx() * depth,
                        5.dp.toPx() * depth,
                        7.dp.toPx() * depth,
                        palette.ambientShadow.toArgb(),
                    )
                }
            }
            canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, ambientPaint)
        }
    }

    drawRoundRect(
        color = palette.cardColor,
        cornerRadius = cr,
    )

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (palette.isLightSurface) 0.18f else 0.045f),
                Color.Transparent,
                Color.Black.copy(alpha = if (palette.isLightSurface) 0.04f else 0.09f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        cornerRadius = cr,
    )

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.borderHighlight, Color.Transparent, palette.borderShadow),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        cornerRadius = cr,
        style = Stroke(width = 1.dp.toPx()),
    )
}

private fun Modifier.obsidianRecessedTrough(
    cornerRadius: Dp,
    shadowDepth: Float,
    palette: ObsidianResolvedPalette,
): Modifier = clip(RoundedCornerShape(cornerRadius)).drawBehind {
    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) {
        return@drawBehind
    }
    val depth = shadowDepth.coerceIn(0f, 1.5f)
    val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
    val cr = CornerRadius(radiusPx, radiusPx)

    drawRoundRect(
        color = palette.troughColor,
        cornerRadius = cr,
    )

    if (depth > 0f) {
        val innerBandH = (8.dp.toPx() * depth).coerceAtMost(size.height * 0.35f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(palette.troughInnerShadow, Color.Transparent),
                startY = 0f,
                endY = innerBandH,
            ),
            cornerRadius = cr,
        )

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.troughInnerShadow,
                    Color.Transparent,
                    palette.troughInnerCatchlight,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
            topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
            size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
            cornerRadius = cr,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@Composable
private fun ObsidianClockModule(
    timeText: String,
    fullDateText: String,
    sunriseTimeIso: String?,
    sunsetTimeIso: String?,
    batteryPercent: Int,
    isCharging: Boolean,
    nextAlarmText: String?,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onOpenClock: (() -> Unit)?,
    onOpenBattery: (() -> Unit)?,
    onOpenAlarm: (() -> Unit)?,
) {
    val sunriseLabel = remember(sunriseTimeIso) { formatIsoSunTime(sunriseTimeIso) }
    val sunsetLabel = remember(sunsetTimeIso) { formatIsoSunTime(sunsetTimeIso) }
    val hasAlarm = !nextAlarmText.isNullOrBlank()
    val clampedBattery = batteryPercent.coerceIn(0, 100)
    val batteryIcon = resolveBatteryIcon(clampedBattery, isCharging)
    val statusIconSize = (13f * scale).dp

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy((6f * scale).dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .testTag("obsidian_clock_hero")
                    .then(
                        if (onOpenClock != null) {
                            Modifier
                                .clip(RoundedCornerShape((12f * scale).dp))
                                .clickable(onClick = onOpenClock)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Text(
                    text = timeText.ifBlank { "--:--" },
                    style = type.style(
                        sizeSp = 46f,
                        lineHeightSp = 48f,
                        letterSpacingSp = -1.2f,
                        color = palette.primaryInk,
                        tabular = true,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }

            Spacer(modifier = Modifier.width((10f * scale).dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy((3f * scale).dp),
            ) {
                if (sunriseLabel != null || sunsetLabel != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((6f * scale).dp),
                    ) {
                        if (sunriseLabel != null) {
                            CompactMetaToken(
                                icon = Icons.Rounded.WbTwilight,
                                contentDescription = stringResource(R.string.obsidian_cd_sunrise),
                                text = sunriseLabel,
                                iconTint = palette.accentColor,
                                textColor = palette.secondaryInk,
                                iconSize = statusIconSize,
                                type = type,
                            )
                        }
                        if (sunsetLabel != null) {
                            CompactMetaToken(
                                icon = Icons.Rounded.NightsStay,
                                contentDescription = stringResource(R.string.obsidian_cd_sunset),
                                text = sunsetLabel,
                                iconTint = palette.mutedInk,
                                textColor = palette.secondaryInk,
                                iconSize = statusIconSize,
                                type = type,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((3f * scale).dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape((8f * scale).dp))
                        .then(if (onOpenBattery != null) Modifier.clickable(onClick = onOpenBattery) else Modifier),
                ) {
                    CompactMetaToken(
                        icon = batteryIcon,
                        contentDescription = stringResource(
                            if (isCharging) R.string.cd_battery_charging else R.string.cd_battery_level,
                        ),
                        text = "$clampedBattery%",
                        iconTint = if (isCharging) palette.accentColor else palette.secondaryInk,
                        textColor = palette.secondaryInk,
                        iconSize = statusIconSize,
                        type = type,
                    )
                }

                if (hasAlarm) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((3f * scale).dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape((8f * scale).dp))
                            .then(if (onOpenAlarm != null) Modifier.clickable(onClick = onOpenAlarm) else Modifier),
                    ) {
                        CompactMetaToken(
                            icon = Icons.Outlined.Alarm,
                            contentDescription = stringResource(R.string.cd_active_alarm),
                            text = nextAlarmText.orEmpty(),
                            iconTint = palette.accentColor,
                            textColor = palette.primaryInk,
                            iconSize = statusIconSize,
                            type = type,
                        )
                    }
                }
            }
        }

        Text(
            text = fullDateText,
            style = type.style(
                sizeSp = 14f,
                lineHeightSp = 18f,
                letterSpacingSp = 0.2f,
                color = palette.secondaryInk,
            ),
            textAlign = TextAlign.Start,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CompactMetaToken(
    icon: ImageVector,
    contentDescription: String,
    text: String,
    iconTint: Color,
    textColor: Color,
    iconSize: Dp,
    type: ObsidianTypographyContext,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
        Text(
            text = text,
            style = type.style(
                sizeSp = 11.5f,
                lineHeightSp = 14f,
                color = textColor,
                tabular = true,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ObsidianWeatherModule(
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    troughRadius: Dp,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onOpenWeather: (() -> Unit)?,
) {
    val loaded = weatherState as? WeatherState.Loaded
    val todayForecast = loaded?.dailyForecasts?.firstOrNull()
    val heroIconSize = (54f * scale).dp
    val upcomingFour = remember(loaded?.dailyForecasts) {
        loaded?.dailyForecasts?.drop(1)?.take(4).orEmpty()
    }
    val nextDayLabels = remember { resolveNextFourForecastDays() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy((12f * scale).dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("obsidian_weather_hero")
                .then(
                    if (onOpenWeather != null) {
                        Modifier
                            .clip(RoundedCornerShape((16f * scale).dp))
                            .clickable(onClick = onOpenWeather)
                    } else {
                        Modifier
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (loaded != null) {
                VolumetricWeatherArtwork(
                    weatherCode = loaded.weatherCode,
                    isDay = loaded.isDay,
                    modifier = Modifier.size(heroIconSize),
                )
            } else {
                Box(
                    modifier = Modifier.size(heroIconSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when (weatherState) {
                            WeatherState.Unavailable -> Icons.Outlined.CloudOff
                            else -> Icons.Rounded.WbSunny
                        },
                        contentDescription = stringResource(R.string.cd_weather_icon),
                        tint = palette.mutedInk,
                        modifier = Modifier.size((30f * scale).dp),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy((2f * scale).dp),
            ) {
                if (loaded != null) {
                    Text(
                        text = formatCompactDegree(loaded.temperatureC, useFahrenheit, includeUnit = false),
                        style = type.style(
                            sizeSp = 38f,
                            lineHeightSp = 40f,
                            letterSpacingSp = -1.0f,
                            color = palette.primaryInk,
                            tabular = true,
                        ),
                        maxLines = 1,
                    )

                    val highTemp = todayForecast?.temperatureMaxC?.let {
                        formatCompactDegree(it, useFahrenheit, includeUnit = false)
                    }
                    val lowTemp = todayForecast?.temperatureMinC?.let {
                        formatCompactDegree(it, useFahrenheit, includeUnit = false)
                    }
                    val uvValue = loaded.uvIndex ?: todayForecast?.uvIndexMax
                    val precipValue = loaded.precipitationProbabilityPercent
                        ?: todayForecast?.precipitationProbabilityPercent

                    if (highTemp != null || lowTemp != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (highTemp != null) {
                                Text(
                                    text = stringResource(R.string.weather_high_badge, highTemp),
                                    style = type.style(sizeSp = 12f, color = palette.secondaryInk, tabular = true),
                                    maxLines = 1,
                                )
                            }
                            if (lowTemp != null) {
                                Text(
                                    text = stringResource(R.string.weather_low_badge, lowTemp),
                                    style = type.style(sizeSp = 12f, color = palette.mutedInk, tabular = true),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (uvValue != null || precipValue != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uvValue != null) {
                                Text(
                                    text = stringResource(R.string.weather_focus_uv_label, uvValue.roundToInt().toString()),
                                    style = type.style(sizeSp = 11f, color = palette.mutedInk, tabular = true),
                                    maxLines = 1,
                                )
                            }
                            if (precipValue != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WaterDrop,
                                        contentDescription = stringResource(R.string.cd_precip_probability),
                                        tint = palette.accentColor,
                                        modifier = Modifier.size((11f * scale).dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.obsidian_precip_format, precipValue.coerceIn(0, 100)),
                                        style = type.style(sizeSp = 11f, color = palette.accentColor, tabular = true),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.obsidian_weather_placeholder_temp),
                        style = type.style(sizeSp = 32f, lineHeightSp = 34f, color = palette.mutedInk, tabular = true),
                    )
                    Text(
                        text = when (weatherState) {
                            WeatherState.NeedsPermission -> stringResource(R.string.weather_tap_enable)
                            WeatherState.Loading -> stringResource(R.string.weather_loading)
                            WeatherState.Unavailable -> stringResource(R.string.weather_unavailable)
                            is WeatherState.Loaded -> ""
                        },
                        style = type.style(sizeSp = 12f, color = palette.secondaryInk),
                        maxLines = 1,
                    )
                }
            }
        }

        if (upcomingFour.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .obsidianRecessedTrough(
                        cornerRadius = troughRadius,
                        shadowDepth = ObsidianTokens.ShadowDepth,
                        palette = palette,
                    )
                    .padding(horizontal = (12f * scale).dp, vertical = (12f * scale).dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                upcomingFour.forEachIndexed { index, forecast ->
                    ForecastTroughColumn(
                        dayLabel = nextDayLabels.getOrElse(index) { "" },
                        forecast = forecast,
                        useFahrenheit = useFahrenheit,
                        palette = palette,
                        type = type,
                        scale = scale,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastTroughColumn(
    dayLabel: String,
    forecast: DailyWeatherForecast,
    useFahrenheit: Boolean,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((4f * scale).dp),
    ) {
        Text(
            text = dayLabel,
            style = type.style(
                sizeSp = 10.5f,
                lineHeightSp = 12f,
                letterSpacingSp = 0.6f,
                color = palette.mutedInk,
            ),
            maxLines = 1,
        )
        VolumetricWeatherArtwork(
            weatherCode = forecast.weatherCode,
            isDay = true,
            modifier = Modifier.size((24f * scale).dp),
        )
        Text(
            text = formatCompactDegree(forecast.temperatureMaxC, useFahrenheit, includeUnit = false),
            style = type.style(sizeSp = 12.5f, color = palette.primaryInk, tabular = true),
            maxLines = 1,
        )
        forecast.temperatureMinC?.let { minTemp ->
            Text(
                text = formatCompactDegree(minTemp, useFahrenheit, includeUnit = false),
                style = type.style(sizeSp = 11f, color = palette.mutedInk, tabular = true),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ObsidianCalendarModule(
    viewMode: ObsidianCalendarViewMode,
    onViewModeChange: (ObsidianCalendarViewMode) -> Unit,
    selectedDateMillis: Long,
    eventCountsByDateKey: Map<String, Int>,
    troughRadius: Dp,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onDateSelected: ((Long) -> Unit)?,
    onOpenCalendar: (() -> Unit)?,
) {
    val locale = remember { Locale.getDefault() }
    var anchorMillis by remember(selectedDateMillis) { mutableStateOf(selectedDateMillis) }

    val selectedKey = remember(selectedDateMillis) { formatDateKey(selectedDateMillis) }
    val todayKey = remember { formatDateKey(System.currentTimeMillis()) }

    val headerLabel = remember(anchorMillis, locale) {
        val cal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
        SimpleDateFormat("MMM yyyy", locale).format(cal.time)
    }

    val weekdayHeaders = remember(locale) {
        val cal = Calendar.getInstance(locale)
        val firstDay = cal.firstDayOfWeek
        val fmt = SimpleDateFormat("EEE", locale)
        (0..6).map { offset ->
            cal.set(Calendar.DAY_OF_WEEK, ((firstDay - 1 + offset) % 7) + 1)
            fmt.format(cal.time).trimEnd('.').take(1).uppercase(locale)
        }
    }

    val calendarRows = remember(anchorMillis, viewMode, todayKey, eventCountsByDateKey, locale) {
        buildCalendarRows(
            anchorMillis = anchorMillis,
            viewMode = viewMode,
            todayKey = todayKey,
            eventCountsByDateKey = eventCountsByDateKey,
            locale = locale,
        )
    }

    fun shiftPeriod(delta: Int) {
        val cal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
        if (viewMode == ObsidianCalendarViewMode.WEEK) {
            cal.add(Calendar.WEEK_OF_YEAR, delta)
        } else {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, delta)
        }
        anchorMillis = cal.timeInMillis
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy((10f * scale).dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
                modifier = Modifier.weight(1f),
            ) {
                CalendarModeTogglePill(
                    viewMode = viewMode,
                    onViewModeChange = onViewModeChange,
                    palette = palette,
                    type = type,
                    scale = scale,
                )
                Text(
                    text = headerLabel,
                    style = type.style(sizeSp = 13f, color = palette.secondaryInk),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape((8f * scale).dp))
                        .then(if (onOpenCalendar != null) Modifier.clickable(onClick = onOpenCalendar) else Modifier),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size((32f * scale).dp)
                        .clip(CircleShape)
                        .testTag("obsidian_calendar_prev")
                        .clickable(onClick = { shiftPeriod(-1) }),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.obsidian_cd_calendar_prev),
                        tint = palette.secondaryInk,
                        modifier = Modifier.size((20f * scale).dp),
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size((32f * scale).dp)
                        .clip(CircleShape)
                        .testTag("obsidian_calendar_next")
                        .clickable(onClick = { shiftPeriod(1) }),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.obsidian_cd_calendar_next),
                        tint = palette.secondaryInk,
                        modifier = Modifier.size((20f * scale).dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .obsidianRecessedTrough(
                    cornerRadius = troughRadius,
                    shadowDepth = ObsidianTokens.ShadowDepth,
                    palette = palette,
                )
                .padding(horizontal = (10f * scale).dp, vertical = (10f * scale).dp),
            verticalArrangement = Arrangement.spacedBy((6f * scale).dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        style = type.style(sizeSp = 10f, letterSpacingSp = 0.5f, color = palette.mutedInk),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                }
            }

            AnimatedContent(
                targetState = calendarRows,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "obsidian_calendar_rows",
            ) { rows ->
                Column(verticalArrangement = Arrangement.spacedBy((4f * scale).dp)) {
                    rows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            week.forEach { cell ->
                                CalendarDayCellItem(
                                    cell = cell,
                                    isSelected = cell.dateKey == selectedKey,
                                    palette = palette,
                                    type = type,
                                    scale = scale,
                                    onClick = {
                                        onDateSelected?.invoke(cell.millis)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarModeTogglePill(
    viewMode: ObsidianCalendarViewMode,
    onViewModeChange: (ObsidianCalendarViewMode) -> Unit,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.troughColor)
            .border(0.75.dp, palette.borderShadow.copy(alpha = 0.5f), CircleShape)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CalendarModeSegment(
            label = stringResource(R.string.obsidian_calendar_week),
            selected = viewMode == ObsidianCalendarViewMode.WEEK,
            palette = palette,
            type = type,
            scale = scale,
            testTag = "obsidian_calendar_mode_week",
            onClick = { onViewModeChange(ObsidianCalendarViewMode.WEEK) },
        )
        CalendarModeSegment(
            label = stringResource(R.string.obsidian_calendar_month),
            selected = viewMode == ObsidianCalendarViewMode.MONTH,
            palette = palette,
            type = type,
            scale = scale,
            testTag = "obsidian_calendar_mode_month",
            onClick = { onViewModeChange(ObsidianCalendarViewMode.MONTH) },
        )
    }
}

@Composable
private fun CalendarModeSegment(
    label: String,
    selected: Boolean,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    testTag: String,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.accentColor.copy(alpha = 0.24f) else Color.Transparent,
        animationSpec = tween(160),
        label = "obsidian_cal_mode_bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) palette.primaryInk else palette.mutedInk,
        animationSpec = tween(160),
        label = "obsidian_cal_mode_ink",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height((26f * scale).dp)
            .clip(CircleShape)
            .background(bgColor)
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = (10f * scale).dp),
    ) {
        Text(
            text = label,
            style = type.style(sizeSp = 11f, lineHeightSp = 13f, color = textColor),
            maxLines = 1,
        )
    }
}

@Composable
private fun CalendarDayCellItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    palette: ObsidianResolvedPalette,
    type: ObsidianTypographyContext,
    scale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val circleSize = (28f * scale).dp
    val textColor = when {
        cell.isToday -> palette.primaryInk
        isSelected -> palette.accentColor
        cell.inCurrentMonth -> palette.primaryInk.copy(alpha = 0.88f)
        else -> palette.mutedInk.copy(alpha = 0.42f)
    }
    val dotCount = cell.eventCount.coerceIn(0, OBSIDIAN_MAX_EVENT_DOTS)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .heightIn(min = (34f * scale).dp)
            .clip(RoundedCornerShape((10f * scale).dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .then(
                    when {
                        cell.isToday -> Modifier.background(palette.accentColor.copy(alpha = 0.30f))
                        isSelected -> Modifier.border(1.dp, palette.accentColor.copy(alpha = 0.72f), CircleShape)
                        else -> Modifier
                    },
                ),
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                style = type.style(sizeSp = 12f, lineHeightSp = 14f, color = textColor, tabular = true),
                maxLines = 1,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height((5f * scale).dp),
        ) {
            repeat(dotCount) {
                Box(
                    modifier = Modifier
                        .size((3.5f * scale).dp)
                        .clip(CircleShape)
                        .background(
                            if (cell.inCurrentMonth) palette.accentColor else palette.mutedInk.copy(alpha = 0.5f),
                        ),
                )
            }
        }
    }
}

private fun resolveBatteryIcon(batteryPercent: Int, isCharging: Boolean): ImageVector = when {
    isCharging -> Icons.Outlined.BatteryChargingFull
    batteryPercent <= 15 -> Icons.Outlined.BatteryAlert
    batteryPercent >= 90 -> Icons.Outlined.BatteryFull
    else -> Icons.Outlined.BatteryStd
}

private fun formatIsoSunTime(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val timePart = iso.substringAfter('T', missingDelimiterValue = "").take(5)
    if (timePart.length != 5 || timePart[2] != ':') return null
    val hour = timePart.substring(0, 2).toIntOrNull() ?: return null
    val minute = timePart.substring(3, 5).toIntOrNull() ?: return null
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return SimpleDateFormat("h:mm", Locale.getDefault()).format(cal.time)
}

private fun formatDateKey(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(
        Locale.US,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
    )
}

private fun buildCalendarRows(
    anchorMillis: Long,
    viewMode: ObsidianCalendarViewMode,
    todayKey: String,
    eventCountsByDateKey: Map<String, Int>,
    locale: Locale,
): List<List<CalendarDayCell>> {
    val anchorCal = Calendar.getInstance(locale).apply { timeInMillis = anchorMillis }
    val targetMonth = anchorCal.get(Calendar.MONTH)
    val firstDayOfWeek = anchorCal.firstDayOfWeek

    val cursor = (anchorCal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    return when (viewMode) {
        ObsidianCalendarViewMode.WEEK -> {
            val offsetFromWeekStart = (cursor.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            cursor.add(Calendar.DAY_OF_YEAR, -offsetFromWeekStart)
            listOf(
                (0..6).map {
                    val key = formatDateKey(cursor.timeInMillis)
                    val cell = CalendarDayCell(
                        millis = cursor.timeInMillis,
                        dateKey = key,
                        dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
                        inCurrentMonth = cursor.get(Calendar.MONTH) == targetMonth,
                        isToday = key == todayKey,
                        eventCount = eventCountsByDateKey[key] ?: 0,
                    )
                    cursor.add(Calendar.DAY_OF_YEAR, 1)
                    cell
                },
            )
        }

        ObsidianCalendarViewMode.MONTH -> {
            cursor.set(Calendar.DAY_OF_MONTH, 1)
            val leadingDays = (cursor.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
            val daysInMonth = cursor.getActualMaximum(Calendar.DAY_OF_MONTH)
            val totalWeeks = ((leadingDays + daysInMonth + 6) / 7).coerceIn(4, 6)
            cursor.add(Calendar.DAY_OF_YEAR, -leadingDays)

            (0 until totalWeeks).map {
                (0..6).map {
                    val key = formatDateKey(cursor.timeInMillis)
                    val cell = CalendarDayCell(
                        millis = cursor.timeInMillis,
                        dateKey = key,
                        dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
                        inCurrentMonth = cursor.get(Calendar.MONTH) == targetMonth,
                        isToday = key == todayKey,
                        eventCount = eventCountsByDateKey[key] ?: 0,
                    )
                    cursor.add(Calendar.DAY_OF_YEAR, 1)
                    cell
                }
            }
        }
    }
}
