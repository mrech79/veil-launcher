package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClockWidgetDefaults
import com.example.model.SurfaceStyleId
import com.example.model.UnifiedVeilColorScale
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetAppearanceMode
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilLuminousSkyBlue
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSurfacePalette
import com.example.ui.theme.resolveUnifiedAdaptiveContrast
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class ResolvedClockPalette(
    val cardBackground: Color,
    val cardHighlightTop: Color,
    val cardHighlightRim: Color,
    val cardShadowBottom: Color,
    val cardBorder: Color,
    val openTextForeground: Color,
    val cardForeground: Color,
    val dialFace: Color,
    val dialInnerRing: Color,
    val dialBezelLight: Color,
    val dialBezelMid: Color,
    val dialBezelDark: Color,
    val dialTickAndHands: Color,
    val secondHandAccent: Color,
    val dividerColor: Color,
    val isLightCard: Boolean,
    val isDarkTranslucent: Boolean,
)

fun resolveClockPalette(
    clockDarkTranslucent: Boolean = false,
    clockWidgetColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    adaptiveContrast: AdaptiveContrastState = AdaptiveContrastState(),
    widgetAppearanceMode: String? = null,
    surfaceStyle: String = SurfaceStyleId.AUTO_GLASS,
    masterAccentColorArgb: Long? = null,
    isLightWallpaper: Boolean = false,
): ResolvedClockPalette {
    val effectiveMode = widgetAppearanceMode ?: if (clockDarkTranslucent) {
        WidgetAppearanceMode.TRANSLUCENT_GLASS
    } else {
        WidgetAppearanceMode.CUSTOM_TINT
    }

    val hasExplicitOpenColor = labelFontColorArgb != null || masterAccentColorArgb != null
    val openBaseColor = if (widgetAppearanceMode == null && clockDarkTranslucent) {
        Color(0x9607111C)
    } else {
        UnifiedVeilColorScale.colorFromArgb(labelFontColorArgb)
            ?: UnifiedVeilColorScale.colorFromArgb(masterAccentColorArgb)
            ?: VeilSilver
    }
    val openBgLuma = if (isLightWallpaper) {
        maxOf(adaptiveContrast.wallpaperLuminance, 0.78f)
    } else {
        adaptiveContrast.wallpaperLuminance
    }
    val openTextForeground = when {
        adaptiveContrast.isOverrideActive -> Color.White
        !hasExplicitOpenColor -> resolveUnifiedAdaptiveContrast(
            adaptive = adaptiveContrast,
            regionLuminance = openBgLuma,
        ).foregroundColor
        else -> resolveAdaptiveColor(
            baseColor = openBaseColor,
            backgroundLuminance = openBgLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = false,
        )
    }

    if (effectiveMode == WidgetAppearanceMode.FOLLOW_THEME) {
        val surface = resolveSurfacePalette(
            surfaceStyle = surfaceStyle,
            isLightWallpaper = isLightWallpaper,
            adaptive = adaptiveContrast,
            opacityOverride = if (surfaceStyle == SurfaceStyleId.CLEAR) 0.18f else 0.72f,
        )
        val masterTint = UnifiedVeilColorScale.colorFromArgb(masterAccentColorArgb)
        val isLightCard = surface.isLightSurface && !adaptiveContrast.isOverrideActive
        val cardBg = if (masterTint != null && surfaceStyle != SurfaceStyleId.CLEAR) {
            lerp(surface.cardColor, masterTint.copy(alpha = surface.cardColor.alpha), 0.18f)
        } else {
            surface.cardColor
        }
        val fgBase = if (isLightCard) Color(0xFF12151C) else Color.White
        val fg = resolveAdaptiveColor(
            baseColor = fgBase,
            backgroundLuminance = surface.effectiveLuminance,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = isLightCard,
        )
        val dialFace = if (isLightCard || adaptiveContrast.isOverrideActive) {
            Color(0xCC0D131D)
        } else {
            Color(0xFFF6F6F6)
        }
        val dialIsLightFace = !isLightCard && !adaptiveContrast.isOverrideActive
        val rawHands = if (dialIsLightFace) Color(0xFF15171C) else Color.White.copy(alpha = 0.94f)
        val dialTickAndHands = resolveAdaptiveColor(
            baseColor = rawHands,
            backgroundLuminance = if (dialIsLightFace) 0.92f else 0.06f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = dialIsLightFace,
        )
        val secondAccent = resolveAdaptiveColor(
            baseColor = masterTint ?: if (isLightCard) VeilLuminousSkyBlue else Color(0xFFFF5252),
            backgroundLuminance = if (dialIsLightFace) 0.92f else 0.06f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = dialIsLightFace,
        )
        return ResolvedClockPalette(
            cardBackground = cardBg,
            cardHighlightTop = lerp(cardBg, Color.White, if (isLightCard) 0.24f else 0.14f),
            cardHighlightRim = if (isLightCard) Color.White.copy(alpha = 0.70f) else Color.White.copy(alpha = 0.42f),
            cardShadowBottom = if (isLightCard) Color.Black.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.72f),
            cardBorder = surface.borderColor,
            openTextForeground = openTextForeground,
            cardForeground = fg,
            dialFace = dialFace,
            dialInnerRing = if (dialIsLightFace) Color(0xFF8E939D) else Color.White.copy(alpha = 0.28f),
            dialBezelLight = lerp(cardBg.copy(alpha = 1f), Color.White, if (isLightCard) 0.85f else 0.48f),
            dialBezelMid = if (isLightCard) Color(0xFFDCE3ED) else Color(0xCC243040),
            dialBezelDark = if (isLightCard) Color(0xFF6B778A) else Color(0xF505080D),
            dialTickAndHands = dialTickAndHands,
            secondHandAccent = secondAccent,
            dividerColor = fg.copy(alpha = 0.24f),
            isLightCard = isLightCard,
            isDarkTranslucent = !isLightCard,
        )
    }

    if (effectiveMode == WidgetAppearanceMode.TRANSLUCENT_GLASS) {
        val cardBg = Color(0x9207111C)
        val fg = resolveAdaptiveColor(
            baseColor = VeilSilver,
            backgroundLuminance = 0.06f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = false,
        )
        val dialTickAndHands = resolveAdaptiveColor(
            baseColor = Color.White.copy(alpha = 0.94f),
            backgroundLuminance = 0.06f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = false,
        )
        return ResolvedClockPalette(
            cardBackground = cardBg,
            cardHighlightTop = Color(0xA8162436),
            cardHighlightRim = Color.White.copy(alpha = 0.44f),
            cardShadowBottom = Color.Black.copy(alpha = 0.80f),
            cardBorder = VeilHairlineStrong,
            openTextForeground = openTextForeground,
            cardForeground = fg,
            dialFace = Color(0xCC0D131D),
            dialInnerRing = Color.White.copy(alpha = 0.28f),
            dialBezelLight = Color(0xD876879D),
            dialBezelMid = Color(0xCC243040),
            dialBezelDark = Color(0xF505080D),
            dialTickAndHands = dialTickAndHands,
            secondHandAccent = Color(0xFFFF5252),
            dividerColor = fg.copy(alpha = 0.24f),
            isLightCard = false,
            isDarkTranslucent = true,
        )
    }

    val cardBg = UnifiedVeilColorScale.colorFromArgb(clockWidgetColorArgb)
        ?: Color(ClockWidgetDefaults.DEFAULT_CARD_COLOR_ARGB.toInt())
    val cardLuma = cardBg.luminance()
    val isLightCard = cardLuma >= 0.42f && !adaptiveContrast.isOverrideActive
    val effectiveCardBg = if (cardLuma >= 0.42f && adaptiveContrast.isOverrideActive) {
        lerp(cardBg, Color(0xFF0E131D), 0.78f)
    } else {
        cardBg
    }
    val effectiveCardLuma = effectiveCardBg.luminance()
    val rawCardFg = if (isLightCard) Color(0xFF12151C) else Color.White
    val cardFg = resolveAdaptiveColor(
        baseColor = rawCardFg,
        backgroundLuminance = effectiveCardLuma,
        adaptive = adaptiveContrast,
        allowLightSurfaceDeepening = isLightCard,
    )

    val dialFace = if (isLightCard || adaptiveContrast.isOverrideActive) Color(0xFF151922) else Color(0xFFF6F6F6)
    val rawDialHands = if (isLightCard || adaptiveContrast.isOverrideActive) Color.White else Color(0xFF15171C)
    val dialFaceIsLight = !isLightCard && !adaptiveContrast.isOverrideActive
    val dialTickAndHands = resolveAdaptiveColor(
        baseColor = rawDialHands,
        backgroundLuminance = if (dialFaceIsLight) 0.92f else 0.06f,
        adaptive = adaptiveContrast,
        allowLightSurfaceDeepening = dialFaceIsLight,
    )
    val dialInnerRing = if (isLightCard || adaptiveContrast.isOverrideActive) {
        Color.White.copy(alpha = 0.34f)
    } else {
        Color(0xFF8E939D)
    }
    val secondHandAccent = if (isLightCard || adaptiveContrast.isOverrideActive) {
        Color(0xFFFF5252)
    } else {
        Color(0xFFD32F2F)
    }

    val bezelLight = lerp(effectiveCardBg, Color.White, if (isLightCard) 0.90f else 0.62f)
    val bezelMid = if (isLightCard) {
        lerp(effectiveCardBg, Color.Black, 0.14f)
    } else {
        lerp(effectiveCardBg, Color.White, 0.08f)
    }
    val bezelDark = lerp(effectiveCardBg, Color.Black, if (isLightCard) 0.56f else 0.76f)
    val cardHighlightTop = lerp(effectiveCardBg, Color.White, if (isLightCard) 0.28f else 0.14f)
    val cardHighlightRim = lerp(effectiveCardBg, Color.White, if (isLightCard) 0.90f else 0.56f)
    val cardShadowBottom = lerp(effectiveCardBg, Color.Black, if (isLightCard) 0.48f else 0.72f)
    val borderColor = if (isLightCard) {
        Color.Black.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.22f)
    }

    return ResolvedClockPalette(
        cardBackground = effectiveCardBg,
        cardHighlightTop = cardHighlightTop,
        cardHighlightRim = cardHighlightRim,
        cardShadowBottom = cardShadowBottom,
        cardBorder = borderColor,
        openTextForeground = openTextForeground,
        cardForeground = cardFg,
        dialFace = dialFace,
        dialInnerRing = dialInnerRing,
        dialBezelLight = bezelLight,
        dialBezelMid = bezelMid,
        dialBezelDark = bezelDark,
        dialTickAndHands = dialTickAndHands,
        secondHandAccent = secondHandAccent,
        dividerColor = cardFg.copy(alpha = 0.28f),
        isLightCard = isLightCard,
        isDarkTranslucent = false,
    )
}

@Composable
private fun SculptedClockDialFrame(
    palette: ResolvedClockPalette,
    bezelThickness: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val bezelStops = remember(palette.dialBezelLight, palette.dialBezelMid, palette.dialBezelDark) {
        arrayOf(
            0.00f to palette.dialBezelLight,
            0.26f to lerp(palette.dialBezelLight, palette.dialBezelMid, 0.52f),
            0.52f to palette.dialBezelMid,
            0.80f to palette.dialBezelDark,
            1.00f to lerp(palette.dialBezelDark, Color.Black, 0.34f),
        )
    }
    val bezelGradient = remember(bezelStops) {
        Brush.linearGradient(colorStops = bezelStops)
    }
    val outerRimGradient = remember(palette.dialBezelLight, palette.dialBezelDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (palette.isLightCard) 0.65f else 0.44f),
                palette.dialBezelDark.copy(alpha = 0.85f),
            ),
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .drawBehind {
                if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 2f) {
                    return@drawBehind
                }
                val radius = (size.minDimension / 2f).coerceAtLeast(1f)
                // Offset cast shadow beneath the bezel so the dial pops off the card
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (palette.isLightCard) 0.38f else 0.56f),
                            Color.Black.copy(alpha = if (palette.isLightCard) 0.16f else 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.53f, size.height * 0.56f),
                        radius = (radius * 1.16f).coerceAtLeast(1f),
                    ),
                    radius = (radius * 1.15f).coerceAtLeast(1f),
                    center = Offset(size.width * 0.53f, size.height * 0.56f),
                )
            }
            .clip(CircleShape)
            .background(bezelGradient)
            .border(1.25.dp, outerRimGradient, CircleShape)
            .drawWithContent {
                drawContent()
                if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 2f) {
                    return@drawWithContent
                }
                val strokePx = bezelThickness.toPx().coerceAtLeast(0.5f)
                val ringRadius = (size.minDimension - strokePx) / 2f
                val inset = strokePx * 0.18f
                val arcSize = Size(
                    width = (size.width - inset * 2f).coerceAtLeast(1f),
                    height = (size.height - inset * 2f).coerceAtLeast(1f),
                )
                // Glossy upper-left specular arc along the rounded 3-D torus rim
                drawArc(
                    color = Color.White.copy(alpha = if (palette.isLightCard) 0.58f else 0.40f),
                    startAngle = 192f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = (strokePx * 0.24f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
                )
                // Deep bottom-right bevel shadow arc along the outer curvature
                drawArc(
                    color = Color.Black.copy(alpha = 0.42f),
                    startAngle = 12f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = (strokePx * 0.26f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
                )
                // Subtle inner rim ring separating raised bezel from recessed face
                drawCircle(
                    color = Color.Black.copy(alpha = 0.32f),
                    radius = (ringRadius - strokePx * 0.46f).coerceAtLeast(1f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            .padding(bezelThickness)
            .clip(CircleShape)
            .background(palette.dialFace)
            .drawWithContent {
                drawContent()
                if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 2f) {
                    return@drawWithContent
                }
                // Inner cast shadow inside the dial well (top-left bevel depth)
                val shadowInset = 1.5.dp.toPx()
                drawArc(
                    color = Color.Black.copy(alpha = if (palette.isLightCard) 0.42f else 0.22f),
                    startAngle = 185f,
                    sweepAngle = 155f,
                    useCenter = false,
                    topLeft = Offset(shadowInset, shadowInset),
                    size = Size(
                        (size.width - shadowInset * 2f).coerceAtLeast(1f),
                        (size.height - shadowInset * 2f).coerceAtLeast(1f),
                    ),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            },
    ) {
        content()
    }
}

@Composable
fun AnalogClockDial(
    palette: ResolvedClockPalette,
    animateSeconds: Boolean,
    bezelThickness: Dp = 9.dp,
    modifier: Modifier = Modifier,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(animateSeconds) {
        if (!animateSeconds) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            val delayMs = (1000L - (nowMs % 1000L)).coerceIn(50L, 1000L)
            delay(delayMs)
        }
    }

    val cal = remember(nowMs) {
        Calendar.getInstance().apply { timeInMillis = nowMs }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)

    SculptedClockDialFrame(
        palette = palette,
        bezelThickness = bezelThickness,
        modifier = modifier,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 2f) {
                return@Canvas
            }
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f).coerceAtLeast(1f)

            // 60 tick marks around perimeter (12 bold hour ticks + 48 minute ticks)
            for (i in 0 until 60) {
                val isHourTick = i % 5 == 0
                val angleRad = (i * 6f - 90f) * (PI / 180.0)
                val outerR = radius * 0.92f
                val innerR = radius * (if (isHourTick) 0.77f else 0.84f)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                drawLine(
                    color = palette.dialTickAndHands.copy(alpha = if (isHourTick) 0.96f else 0.75f),
                    start = Offset(center.x + outerR * cosA, center.y + outerR * sinA),
                    end = Offset(center.x + innerR * cosA, center.y + innerR * sinA),
                    strokeWidth = radius * (if (isHourTick) 0.044f else 0.022f),
                    cap = StrokeCap.Butt,
                )
            }

            // Concentric inner dial circle & small hub ring
            drawCircle(
                color = palette.dialInnerRing,
                radius = radius * 0.62f,
                center = center,
                style = Stroke(width = (radius * 0.016f).coerceAtLeast(1f)),
            )
            drawCircle(
                color = palette.dialInnerRing,
                radius = radius * 0.17f,
                center = center,
                style = Stroke(width = (radius * 0.016f).coerceAtLeast(1f)),
            )

            val hourAngleRad = ((hour % 12 + minute / 60f) * 30f - 90f) * (PI / 180.0)
            val minuteAngleRad = ((minute + second / 60f) * 6f - 90f) * (PI / 180.0)
            val secondAngleRad = (second * 6f - 90f) * (PI / 180.0)

            // Hour hand
            drawLine(
                color = palette.dialTickAndHands,
                start = Offset(
                    center.x - radius * 0.11f * cos(hourAngleRad).toFloat(),
                    center.y - radius * 0.11f * sin(hourAngleRad).toFloat(),
                ),
                end = Offset(
                    center.x + radius * 0.49f * cos(hourAngleRad).toFloat(),
                    center.y + radius * 0.49f * sin(hourAngleRad).toFloat(),
                ),
                strokeWidth = radius * 0.084f,
                cap = StrokeCap.Round,
            )

            // Minute hand
            drawLine(
                color = palette.dialTickAndHands,
                start = Offset(
                    center.x - radius * 0.13f * cos(minuteAngleRad).toFloat(),
                    center.y - radius * 0.13f * sin(minuteAngleRad).toFloat(),
                ),
                end = Offset(
                    center.x + radius * 0.72f * cos(minuteAngleRad).toFloat(),
                    center.y + radius * 0.72f * sin(minuteAngleRad).toFloat(),
                ),
                strokeWidth = radius * 0.064f,
                cap = StrokeCap.Round,
            )

            // Center collar
            drawCircle(
                color = palette.dialTickAndHands,
                radius = radius * 0.088f,
                center = center,
            )

            // Red/accent second hand with counterweight ring dot
            val secCos = cos(secondAngleRad).toFloat()
            val secSin = sin(secondAngleRad).toFloat()
            drawLine(
                color = palette.secondHandAccent,
                start = Offset(center.x - radius * 0.20f * secCos, center.y - radius * 0.20f * secSin),
                end = Offset(center.x + radius * 0.78f * secCos, center.y + radius * 0.78f * secSin),
                strokeWidth = (radius * 0.024f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = palette.secondHandAccent,
                radius = radius * 0.048f,
                center = Offset(center.x + radius * 0.54f * secCos, center.y + radius * 0.54f * secSin),
            )
            drawCircle(
                color = palette.secondHandAccent,
                radius = radius * 0.052f,
                center = center,
            )
        }
    }
}

@Composable
fun ForecastCardClockWidget(
    palette: ResolvedClockPalette,
    timeText: String,
    weekdayFullText: String,
    ordinalDateText: String,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    showWeather: Boolean,
    nextAlarmText: String?,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    primaryFont: FontFamily,
    secondaryFont: FontFamily,
    scale: Float,
    animateSeconds: Boolean,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    forceDarkPreviewCard: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val nightGlassActive = adaptiveContrast.isOverrideActive
    val isTransparent = backgroundMode == WeatherWidgetBackgroundMode.TRANSPARENT
    val glassFraction = glassOpacity.coerceIn(
        ClockWidgetDefaults.MIN_GLASS_OPACITY,
        ClockWidgetDefaults.MAX_GLASS_OPACITY,
    )
    val cardBgLuma = palette.cardBackground.luminance()
    val cardBackedForeground = remember(palette.cardForeground, palette.isLightCard, cardBgLuma, adaptiveContrast) {
        resolveAdaptiveColor(
            baseColor = palette.cardForeground,
            backgroundLuminance = cardBgLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = palette.isLightCard,
        )
    }
    var widgetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val tokens = rememberVeilWidgetAdaptiveTokens(
        boundsInScreen = widgetBoundsInRoot,
        isTransparent = isTransparent,
        cardContentColor = cardBackedForeground,
        forceLightPreviewInk = forceDarkPreviewCard,
        adaptive = adaptiveContrast,
    )
    val resolvedCardForeground = tokens.primaryColor
    val resolvedCardSecondary = tokens.secondaryColor
    val cardTextShadow = tokens.primaryTextShadow
    val cardSecondaryShadow = tokens.secondaryTextShadow
    val safeScale = scale.safeWidgetScale(default = 1f, min = 0.55f, max = 1.35f)
    val cornerRadius = (28f * safeScale.coerceAtMost(1.15f)).safePositiveDp(28f, min = 4f)
    val cardShape = RoundedCornerShape(cornerRadius)
    val effectiveAlphaScale = (0.28f + 0.72f * glassFraction).coerceIn(0.20f, 1.0f)
    val cardSurfaceBrush = remember(
        palette.cardHighlightTop,
        palette.cardBackground,
        palette.isDarkTranslucent,
        nightGlassActive,
        effectiveAlphaScale,
        forceDarkPreviewCard,
    ) {
        if (forceDarkPreviewCard) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF141C2B).copy(alpha = (0.42f + 0.50f * glassFraction).coerceIn(0.24f, 0.94f)),
                    Color(0xFF0A0F1A).copy(alpha = (0.50f + 0.46f * glassFraction).coerceIn(0.30f, 0.96f)),
                ),
            )
        } else {
            val topScaled = palette.cardHighlightTop.copy(
                alpha = (palette.cardHighlightTop.alpha * effectiveAlphaScale).coerceIn(0.14f, 0.96f),
            )
            val midScaled = palette.cardBackground.copy(
                alpha = (palette.cardBackground.alpha * effectiveAlphaScale).coerceIn(0.18f, 0.96f),
            )
            val bottomTint = when {
                nightGlassActive -> Color.White.copy(alpha = 0.16f * effectiveAlphaScale)
                palette.isDarkTranslucent -> Color(0xA604080F).copy(alpha = (0.65f * effectiveAlphaScale).coerceIn(0.18f, 0.95f))
                else -> lerp(palette.cardBackground, Color.Black, 0.20f).copy(
                    alpha = (palette.cardBackground.alpha * effectiveAlphaScale).coerceIn(0.20f, 0.96f),
                )
            }
            Brush.verticalGradient(
                colors = listOf(
                    topScaled,
                    midScaled,
                    bottomTint,
                ),
            )
        }
    }
    val cardBevelBorderBrush = remember(
        palette.cardHighlightRim,
        palette.cardBorder,
        palette.cardShadowBottom,
    ) {
        Brush.verticalGradient(
            colors = listOf(
                palette.cardHighlightRim,
                palette.cardBorder,
                palette.cardShadowBottom,
            ),
        )
    }
    val (day1Label, day2Label) = remember(weekdayFullText, ordinalDateText) {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val tomorrow = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val dayAfter = fmt.format(cal.time)
        tomorrow to dayAfter
    }

    val containerSurfaceModifier = if (isTransparent) {
        Modifier.clip(cardShape)
    } else {
        Modifier
            .drawBehind {
                if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) {
                    return@drawBehind
                }
                val radiusPx = cornerRadius.toPx()
                // Elevated 3-D ambient + drop shadow under the pill card
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (palette.isDarkTranslucent) 0.24f else 0.36f),
                    topLeft = Offset(0f, 5.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (palette.isDarkTranslucent) 0.14f else 0.18f),
                    topLeft = Offset(0f, 9.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }
            .clip(cardShape)
            .background(cardSurfaceBrush)
            .border(width = (2.2f * safeScale.safeCoerceIn(0.6f, 1.15f)).safePositiveDp(2.2f, min = 0.5f), brush = cardBevelBorderBrush, shape = cardShape)
            .drawWithContent {
                drawContent()
                if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 2f || size.height <= 2f) {
                    return@drawWithContent
                }
                // Crisp inner 3-D top rim highlight for extruded look
                val radiusPx = cornerRadius.toPx()
                val inset = 1.5.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (palette.isLightCard && !forceDarkPreviewCard) 0.52f else 0.32f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.26f),
                        ),
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (size.width - inset * 2f).coerceAtLeast(1f),
                        (size.height - inset * 2f).coerceAtLeast(1f),
                    ),
                    cornerRadius = CornerRadius((radiusPx - inset).coerceAtLeast(2f)),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                widgetBoundsInRoot = coords.boundsInRoot()
            }
            .then(containerSurfaceModifier)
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
            ),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
        ) {
            val globalWeight = LocalGlobalFontWeight.current
            val safeMaxWidth = maxWidth.takeIf { it.value.isFinite() && it >= 1.dp } ?: 240.dp
            val compactCard = safeMaxWidth < 210.dp
            val cardScale = (if (compactCard) {
                safeScale
            } else {
                computeResponsiveWidgetScale(
                    maxWidth = safeMaxWidth,
                    maxHeight = maxHeight,
                    hasBoundedHeight = constraints.hasBoundedHeight,
                    baselineWidthDp = 352f,
                    baselineHeightDp = 165f,
                    userFontScale = scale,
                )
            }).safeWidgetScale(default = 1f)
            val padScale = cardScale.safeCoerceIn(0.68f, 1.32f)
            val dialSize = (if (compactCard) 56f else 108f * cardScale.safeCoerceIn(0.62f, 1.42f))
                .safePositiveDp(88f, min = 24f)
            val bezelThickness = (if (compactCard) 4.8f else 9.5f * cardScale.safeCoerceIn(0.65f, 1.35f))
                .safePositiveDp(7f, min = 2f)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = (14f * padScale).safePositiveDp(14f, min = 4f),
                        vertical = (12f * padScale).safePositiveDp(12f, min = 4f),
                    ),
            ) {
                AnalogClockDial(
                    palette = palette,
                    animateSeconds = animateSeconds,
                    bezelThickness = bezelThickness,
                    modifier = Modifier.size(dialSize),
                )

                Spacer(modifier = Modifier.width(((if (compactCard) 8f else 14f) * padScale).safePositiveDp(10f, min = 2f)))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    val weekdaySp = ((if (compactCard) 8.5f else 13f) * cardScale).safePositiveSp(12f)
                    val ordinalDateSp = ((if (compactCard) 11.5f else 20f) * cardScale).safePositiveSp(16f)
                    Text(
                        text = weekdayFullText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = secondaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(resolvedCardForeground, FontWeight.Medium, globalWeight),
                            fontSize = weekdaySp,
                            lineHeight = (weekdaySp.value * 1.22f).safePositiveSp(15f),
                            shadow = cardTextShadow,
                        ),
                        color = resolvedCardForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ordinalDateText,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = primaryFont,
                            fontWeight = resolveSmartDesktopFontWeight(resolvedCardForeground, FontWeight.Medium, globalWeight),
                            fontSize = ordinalDateSp,
                            lineHeight = (ordinalDateSp.value * 1.16f).safePositiveSp(19f),
                            shadow = cardTextShadow,
                        ),
                        color = resolvedCardForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(((if (compactCard) 4f else 7f) * padScale).dp))
                    VeilAdaptiveDividerLine(
                        color = tokens.dividerColor,
                        dropShadowEnabled = tokens.isTransparentBacked,
                        shadowColor = tokens.dividerShadowColor,
                        thickness = 1.dp,
                        modifier = Modifier.fillMaxWidth(0.92f),
                    )
                    Spacer(modifier = Modifier.height(((if (compactCard) 4f else 8f) * padScale).dp))

                    if (showWeather) {
                        when (weatherState) {
                            is WeatherState.NeedsPermission -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .then(
                                            if (interactive) {
                                                Modifier.clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = onRequestWeatherPermission,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(vertical = 4.dp)
                                        .testTag("forecast_card_weather_permission"),
                                ) {
                                    VeilAdaptiveIcon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = stringResource(R.string.cd_weather_icon),
                                        tint = resolvedCardForeground,
                                        iconSize = (14f * cardScale).dp,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        shadowColor = tokens.iconDropShadowColor,
                                    )
                                    Spacer(modifier = Modifier.width((4f * padScale).dp))
                                    val permSp = (if (compactCard) 8f else 11.5f) * cardScale
                                    Text(
                                        text = stringResource(R.string.weather_tap_enable),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = secondaryFont,
                                            fontWeight = resolveSmartDesktopFontWeight(resolvedCardForeground, FontWeight.Medium, globalWeight),
                                            fontSize = permSp.sp,
                                            lineHeight = (permSp * 1.22f).sp,
                                            shadow = cardTextShadow,
                                        ),
                                        color = resolvedCardForeground,
                                        maxLines = 1,
                                    )
                                }
                            }

                            is WeatherState.Loaded -> {
                                val day1 = weatherState.dailyForecasts.getOrNull(1)
                                val day2 = weatherState.dailyForecasts.getOrNull(2)
                                val nowTemp = formatWeatherTemp(weatherState.temperatureC, useFahrenheit)
                                val day1Temp = formatWeatherTemp(
                                    day1?.temperatureMaxC ?: weatherState.temperatureC,
                                    useFahrenheit,
                                )
                                val day2Temp = formatWeatherTemp(
                                    day2?.temperatureMaxC ?: day1?.temperatureMaxC ?: weatherState.temperatureC,
                                    useFahrenheit,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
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
                                        .testTag("header_weather_button"),
                                ) {
                                    ForecastColumnCell(
                                        weatherCode = weatherState.weatherCode,
                                        tempText = nowTemp,
                                        labelText = stringResource(R.string.weather_now),
                                        foreground = resolvedCardForeground,
                                        secondaryForeground = resolvedCardSecondary,
                                        fontFamily = secondaryFont,
                                        compact = compactCard,
                                        scale = cardScale,
                                        textShadow = cardTextShadow,
                                        secondaryTextShadow = cardSecondaryShadow,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        iconShadowColor = tokens.iconDropShadowColor,
                                    )
                                    ForecastColumnCell(
                                        weatherCode = day1?.weatherCode ?: weatherState.weatherCode,
                                        tempText = day1Temp,
                                        labelText = day1Label,
                                        foreground = resolvedCardForeground,
                                        secondaryForeground = resolvedCardSecondary,
                                        fontFamily = secondaryFont,
                                        compact = compactCard,
                                        scale = cardScale,
                                        textShadow = cardTextShadow,
                                        secondaryTextShadow = cardSecondaryShadow,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        iconShadowColor = tokens.iconDropShadowColor,
                                    )
                                    ForecastColumnCell(
                                        weatherCode = day2?.weatherCode ?: day1?.weatherCode ?: weatherState.weatherCode,
                                        tempText = day2Temp,
                                        labelText = day2Label,
                                        foreground = resolvedCardForeground,
                                        secondaryForeground = resolvedCardSecondary,
                                        fontFamily = secondaryFont,
                                        compact = compactCard,
                                        scale = cardScale,
                                        textShadow = cardTextShadow,
                                        secondaryTextShadow = cardSecondaryShadow,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        iconShadowColor = tokens.iconDropShadowColor,
                                    )
                                }
                            }

                            WeatherState.Loading, WeatherState.Unavailable -> {
                                val statusSp = (if (compactCard) 8f else 11f) * cardScale
                                Text(
                                    text = stringResource(
                                        if (weatherState == WeatherState.Loading) {
                                            R.string.weather_loading
                                        } else {
                                            R.string.weather_unavailable
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = secondaryFont,
                                        fontWeight = resolveSmartDesktopFontWeight(resolvedCardForeground, FontWeight.Medium, globalWeight),
                                        fontSize = statusSp.sp,
                                        lineHeight = (statusSp * 1.22f).sp,
                                        shadow = cardTextShadow,
                                    ),
                                    color = resolvedCardForeground,
                                    modifier = Modifier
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
                                        .padding(vertical = 4.dp)
                                        .testTag("header_weather_button"),
                                )
                            }
                        }
                    } else {
                        val parts = buildList {
                            add(timeText)
                            if (!nextAlarmText.isNullOrBlank()) add(nextAlarmText)
                            if (showBattery) add("$batteryPercent%${if (isCharging) " ⚡" else ""}")
                        }
                        if (parts.isNotEmpty()) {
                            val metaSp = (if (compactCard) 8.5f else 12f) * cardScale
                            Text(
                                text = parts.joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = secondaryFont,
                                    fontWeight = resolveSmartDesktopFontWeight(resolvedCardForeground, FontWeight.Medium, globalWeight),
                                    fontSize = metaSp.sp,
                                    lineHeight = (metaSp * 1.22f).sp,
                                    shadow = cardTextShadow,
                                ),
                                color = resolvedCardForeground,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastColumnCell(
    weatherCode: Int,
    tempText: String,
    labelText: String,
    foreground: Color,
    secondaryForeground: Color = foreground,
    fontFamily: FontFamily,
    compact: Boolean,
    scale: Float,
    textShadow: Shadow? = null,
    secondaryTextShadow: Shadow? = textShadow,
    dropShadowEnabled: Boolean = false,
    iconShadowColor: Color = Color.Black.copy(alpha = 0.62f),
) {
    val globalWeight = LocalGlobalFontWeight.current
    val safeScale = scale.safeWidgetScale(default = 1f, min = 0.56f, max = 1.68f)
    val tempSp = ((if (compact) 9f else 15f) * safeScale).safePositiveSp(12f)
    val labelSp = ((if (compact) 7.5f else 11f) * safeScale).safePositiveSp(10f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(((if (compact) 1f else 2f) * safeScale.safeCoerceIn(0.68f, 1.32f)).safePositiveDp(2f, min = 0.5f)),
    ) {
        VeilAdaptiveIcon(
            imageVector = widgetWeatherIconForCode(weatherCode),
            contentDescription = stringResource(R.string.cd_weather_icon),
            tint = foreground,
            iconSize = ((if (compact) 12f else 22f) * safeScale.safeCoerceIn(0.66f, 1.42f)).safePositiveDp(18f, min = 8f),
            dropShadowEnabled = dropShadowEnabled,
            shadowColor = iconShadowColor,
        )
        Text(
            text = tempText,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = fontFamily,
                fontWeight = resolveSmartDesktopFontWeight(foreground, FontWeight.Medium, globalWeight),
                fontSize = tempSp,
                lineHeight = (tempSp.value * 1.18f).safePositiveSp(14f),
                shadow = textShadow,
            ),
            color = foreground,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = labelText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = fontFamily,
                fontWeight = resolveSmartDesktopFontWeight(secondaryForeground, FontWeight.Medium, globalWeight),
                fontSize = labelSp,
                lineHeight = (labelSp.value * 1.2f).safePositiveSp(12f),
                shadow = secondaryTextShadow,
            ),
            color = secondaryForeground,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun formatWeatherTemp(tempC: Double, useFahrenheit: Boolean): String {
    return if (useFahrenheit) {
        "${(tempC * 9.0 / 5.0 + 32.0).roundToInt()}°F"
    } else {
        "${tempC.roundToInt()}°C"
    }
}
