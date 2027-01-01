package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AnalogForecastStyleId
import com.example.model.ClockWidgetDefaults
import com.example.model.SurfaceStyleId
import com.example.model.UnifiedVeilColorScale
import com.example.model.WeatherState
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetAppearanceMode
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalAmbientWidgetTextEnabled
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilLuminousSkyBlue
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveAmbientAnalogColors
import com.example.ui.theme.resolveSurfacePalette
import com.example.ui.theme.resolveUnifiedAdaptiveContrast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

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
    isLightWallpaper: Boolean = false,
): ResolvedClockPalette {
    val effectiveMode = widgetAppearanceMode ?: if (clockDarkTranslucent) {
        WidgetAppearanceMode.TRANSLUCENT_GLASS
    } else {
        WidgetAppearanceMode.CUSTOM_TINT
    }

    val hasExplicitOpenColor = labelFontColorArgb != null
    val openBaseColor = if (widgetAppearanceMode == null && clockDarkTranslucent) {
        Color(0x9607111C)
    } else {
        UnifiedVeilColorScale.colorFromArgb(labelFontColorArgb)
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
        val isLightCard = surface.isLightSurface && !adaptiveContrast.isOverrideActive
        val cardBg = surface.cardColor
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
            baseColor = if (isLightCard) VeilLuminousSkyBlue else Color(0xFFFF5252),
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
    scale: Float,
    animateSeconds: Boolean,
    analogForecastStyle: String = AnalogForecastStyleId.MINIMALIST_BATON,
    backgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    glassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    forceDarkPreviewCard: Boolean = false,
    onClockClick: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val safeDialStyle = AnalogForecastStyleId.normalize(analogForecastStyle)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val globalFontFamily = LocalGlobalFontFamily.current
    val ambientTextEnabled = LocalAmbientWidgetTextEnabled.current
    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val wallpaperTintColor = LocalWallpaperTint.current
    val baseGlobalAccent = LocalVeilAccent.current
    val density = LocalDensity.current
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
    val dialAmbientAccent = remember(
        ambientTextEnabled,
        tokens.primaryColor,
        tokens.sampledWallpaperLuminance,
        tokens.adaptiveAccentColor,
        wallpaperPrimaryColor,
        wallpaperTintColor,
        baseGlobalAccent,
        adaptiveContrast,
        forceDarkPreviewCard,
    ) {
        if (ambientTextEnabled) {
            tokens.primaryColor
        } else {
            val analogColors = resolveAmbientAnalogColors(
                wallpaperLuminance = if (forceDarkPreviewCard) 0.16f else tokens.sampledWallpaperLuminance,
                wallpaperPrimaryColor = wallpaperPrimaryColor,
                wallpaperTintColor = wallpaperTintColor,
                veilAccentColor = baseGlobalAccent,
                adaptive = adaptiveContrast,
                forceLightPreviewInk = forceDarkPreviewCard,
            )
            lerp(analogColors.ringColor, tokens.adaptiveAccentColor, 0.35f)
        }
    }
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
            val horizontalPad = (16f * padScale).safePositiveDp(16f, min = 6f)
            val verticalPad = (12f * padScale).safePositiveDp(12f, min = 4f)
            val columnGapDp = ((if (compactCard) 10f else 18f) * padScale).safePositiveDp(14f, min = 6f)
            val isConnectorDividerStyle = safeDialStyle == AnalogForecastStyleId.NEUMORPHIC_RECESSED

            var measuredRightHeightPx by remember { mutableIntStateOf(0) }
            val fallbackDialDp = (if (compactCard) 72f else 132f * cardScale.safeCoerceIn(0.65f, 1.35f))
                .safePositiveDp(116f, min = 44f)
            val innerWidthDp = (safeMaxWidth - horizontalPad * 2f - columnGapDp).coerceAtLeast(64.dp)
            val maxAllowedDialDp = (innerWidthDp * 0.44f).coerceAtLeast(44.dp)
            val measuredRightHeightDp = if (measuredRightHeightPx > 0) {
                with(density) { measuredRightHeightPx.toDp() }
            } else {
                fallbackDialDp
            }
            val dialSize = measuredRightHeightDp.coerceIn(minOf(44.dp, maxAllowedDialDp), maxAllowedDialDp)
            val dividerLeftExtendDp = if (isConnectorDividerStyle) {
                columnGapDp + (dialSize * 0.02f)
            } else {
                0.dp
            }
            val dividerLeftExtendPx = with(density) { dividerLeftExtendDp.toPx() }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = verticalPad),
            ) {
                AnalogForecastClockDial(
                    dialStyle = safeDialStyle,
                    primaryInkColor = resolvedCardForeground,
                    secondaryInkColor = resolvedCardSecondary,
                    ambientAccentColor = dialAmbientAccent,
                    isNightContrastActive = tokens.isNightOverrideActive,
                    dropShadowColor = tokens.iconDropShadowColor,
                    animateSeconds = animateSeconds,
                    modifier = Modifier.size(dialSize),
                )

                Spacer(modifier = Modifier.width(columnGapDp))

                Column(
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier
                        .weight(1f)
                        .onSizeChanged { size ->
                            if (size.height > 0 && size.height != measuredRightHeightPx) {
                                measuredRightHeightPx = size.height
                            }
                        },
                ) {
                    val weekdaySp = ((if (compactCard) 10f else 15.5f) * cardScale).safePositiveSp(14f)
                    val ordinalDateSp = ((if (compactCard) 13f else 22.5f) * cardScale).safePositiveSp(19f)
                    Text(
                        text = weekdayFullText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = globalFontFamily,
                            fontSize = weekdaySp,
                            lineHeight = (weekdaySp.value * 1.18f).safePositiveSp(17f),
                            shadow = cardTextShadow,
                        ),
                        color = resolvedCardForeground,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = ordinalDateText,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = globalFontFamily,
                            fontSize = ordinalDateSp,
                            lineHeight = (ordinalDateSp.value * 1.14f).safePositiveSp(22f),
                            shadow = cardTextShadow,
                        ),
                        color = resolvedCardForeground,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(((if (compactCard) 5f else 8f) * padScale).dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .drawBehind {
                                if (!size.width.isFinite() || size.width <= 1f) return@drawBehind
                                val strokePx = 1.dp.toPx()
                                val y = size.height * 0.5f
                                val startX = -dividerLeftExtendPx
                                val endX = size.width
                                if (tokens.isTransparentBacked) {
                                    drawLine(
                                        color = tokens.dividerShadowColor,
                                        start = Offset(startX, y + 0.8.dp.toPx()),
                                        end = Offset(endX, y + 0.8.dp.toPx()),
                                        strokeWidth = strokePx,
                                    )
                                }
                                drawLine(
                                    color = tokens.dividerColor,
                                    start = Offset(startX, y),
                                    end = Offset(endX, y),
                                    strokeWidth = strokePx,
                                )
                            },
                    )
                    Spacer(modifier = Modifier.height(((if (compactCard) 5f else 9f) * padScale).dp))

                    if (showWeather) {
                        when (weatherState) {
                            is WeatherState.NeedsPermission -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Start,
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
                                            fontFamily = globalFontFamily,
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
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
                                        fontFamily = globalFontFamily,
                                        compact = compactCard,
                                        scale = cardScale,
                                        textShadow = cardTextShadow,
                                        secondaryTextShadow = cardSecondaryShadow,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        iconShadowColor = tokens.iconDropShadowColor,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ForecastColumnCell(
                                        weatherCode = day1?.weatherCode ?: weatherState.weatherCode,
                                        tempText = day1Temp,
                                        labelText = day1Label,
                                        foreground = resolvedCardForeground,
                                        secondaryForeground = resolvedCardSecondary,
                                        fontFamily = globalFontFamily,
                                        compact = compactCard,
                                        scale = cardScale,
                                        textShadow = cardTextShadow,
                                        secondaryTextShadow = cardSecondaryShadow,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        iconShadowColor = tokens.iconDropShadowColor,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ForecastColumnCell(
                                        weatherCode = day2?.weatherCode ?: day1?.weatherCode ?: weatherState.weatherCode,
                                        tempText = day2Temp,
                                        labelText = day2Label,
                                        foreground = resolvedCardForeground,
                                        secondaryForeground = resolvedCardSecondary,
                                        fontFamily = globalFontFamily,
                                        compact = compactCard,
                                        scale = cardScale,
                                        textShadow = cardTextShadow,
                                        secondaryTextShadow = cardSecondaryShadow,
                                        dropShadowEnabled = tokens.isTransparentBacked,
                                        iconShadowColor = tokens.iconDropShadowColor,
                                        modifier = Modifier.weight(1f),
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
                                        fontFamily = globalFontFamily,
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
                                    fontFamily = globalFontFamily,
                                    fontSize = metaSp.sp,
                                    lineHeight = (metaSp * 1.22f).sp,
                                    shadow = cardTextShadow,
                                ),
                                color = resolvedCardForeground,
                                textAlign = TextAlign.Start,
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
    modifier: Modifier = Modifier,
) {
    val safeScale = scale.safeWidgetScale(default = 1f, min = 0.56f, max = 1.68f)
    val tempSp = ((if (compact) 9.5f else 15.5f) * safeScale).safePositiveSp(13f)
    val labelSp = ((if (compact) 7.5f else 11.5f) * safeScale).safePositiveSp(10.5f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(((if (compact) 1.5f else 2.5f) * safeScale.safeCoerceIn(0.68f, 1.32f)).safePositiveDp(2f, min = 0.5f)),
        modifier = modifier,
    ) {
        VeilAdaptiveIcon(
            imageVector = widgetWeatherIconForCode(weatherCode),
            contentDescription = stringResource(R.string.cd_weather_icon),
            tint = foreground,
            iconSize = ((if (compact) 13f else 24f) * safeScale.safeCoerceIn(0.66f, 1.42f)).safePositiveDp(20f, min = 10f),
            dropShadowEnabled = dropShadowEnabled,
            shadowColor = iconShadowColor,
        )
        Text(
            text = tempText,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = fontFamily,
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
