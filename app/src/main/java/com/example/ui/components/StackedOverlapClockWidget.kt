package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontBold
import com.example.ui.theme.LocalGlobalFontFamily
import com.example.ui.theme.LocalGlobalFontScale
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VeilLuminousSkyBlue
import com.example.ui.theme.resolveAdaptiveAccentColor
import com.example.ui.theme.resolveGlobalFontWeight
import com.example.ui.theme.resolveSmartDesktopFontWeight
import kotlin.math.abs

private val DefaultStackedHourBlue = VeilLuminousSkyBlue
private val DefaultStackedMinuteDark = Color(0xFF141A24)
private val NightSafeStackedMinuteSlate = Color(0xFF283242)

private const val MIN_DIGIT_CONTRAST_RATIO = 3.2
private const val MIN_DIGIT_LUMINANCE_GAP = 0.28f

@Immutable
data class StackedOverlapPalette(
    val hourColor: Color,
    val minuteColor: Color,
    val dateBatteryColor: Color,
    val batteryAccentColor: Color,
)

/**
 * Parses any clock display string into 2-digit hour and 2-digit minute with AM/PM stripped.
 */
internal fun parseTwoDigitHourMinute(timeText: String): Pair<String, String> {
    val cleaned = timeText
        .trim()
        .replace(Regex("\\s*(?i)(a\\.?m\\.?|p\\.?m\\.?)$"), "")
        .trim()
    val parts = cleaned.split(":")
    val rawHour = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull()
    val rawMinute = parts.getOrNull(1)?.filter { it.isDigit() }?.take(2)?.toIntOrNull()
    if (rawHour != null && rawMinute != null) {
        val hh = rawHour.coerceIn(0, 23).toString().padStart(2, '0')
        val mm = rawMinute.coerceIn(0, 59).toString().padStart(2, '0')
        return hh to mm
    }
    val digits = cleaned.filter { it.isDigit() }
    return when {
        digits.length >= 4 -> digits.substring(0, 2) to digits.substring(2, 4)
        digits.length == 3 -> "0${digits[0]}" to digits.substring(1, 3)
        else -> "02" to "43"
    }
}

/**
 * Formats the single-row vertical date string in lowercase without commas or ordinal suffixes
 * (e.g. "tuesday december 22").
 */
internal fun formatStackedOverlapDateLabel(
    weekdayFullText: String,
    ordinalDateText: String,
    shortDateText: String,
    dateText: String,
): String {
    val cleanWeekday = weekdayFullText.trim().lowercase()
    val stripSuffix = Regex("(?<=\\d)(?i)(st|nd|rd|th)\\b")
    val collapseSpaces = Regex("\\s+")
    val cleanOrdinal = ordinalDateText
        .trim()
        .replace(",", "")
        .replace(stripSuffix, "")
        .replace(collapseSpaces, " ")
        .lowercase()
    return when {
        cleanWeekday.isNotEmpty() && cleanOrdinal.isNotEmpty() -> {
            if (cleanOrdinal.contains(cleanWeekday)) cleanOrdinal else "$cleanWeekday $cleanOrdinal"
        }
        dateText.isNotBlank() -> {
            dateText
                .trim()
                .replace(",", "")
                .replace(stripSuffix, "")
                .replace(collapseSpaces, " ")
                .lowercase()
        }
        cleanWeekday.isNotEmpty() && shortDateText.isNotBlank() -> {
            "$cleanWeekday ${shortDateText.trim().lowercase()}"
        }
        else -> cleanWeekday.ifEmpty { shortDateText.trim().lowercase() }
    }
}

/**
 * Ensures the overlapping hour and minute digits maintain a minimum WCAG contrast ratio
 * and relative luminance gap so digit overlap remains razor sharp across wallpapers.
 */
internal fun enforceOverlapDigitContrastGap(
    hourColor: Color,
    minuteColor: Color,
    minContrastRatio: Double = MIN_DIGIT_CONTRAST_RATIO,
    minLuminanceGap: Float = MIN_DIGIT_LUMINANCE_GAP,
    preferLightHour: Boolean = true,
): Pair<Color, Color> {
    val hourHsl = FloatArray(3)
    val minuteHsl = FloatArray(3)
    ColorUtils.colorToHSL(hourColor.copy(alpha = 1f).toArgb(), hourHsl)
    ColorUtils.colorToHSL(minuteColor.copy(alpha = 1f).toArgb(), minuteHsl)

    repeat(18) {
        val hArgb = ColorUtils.HSLToColor(hourHsl)
        val mArgb = ColorUtils.HSLToColor(minuteHsl)
        val hLuma = ColorUtils.calculateLuminance(hArgb).toFloat()
        val mLuma = ColorUtils.calculateLuminance(mArgb).toFloat()
        val contrast = ColorUtils.calculateContrast(hArgb, mArgb)
        val lumaGap = abs(hLuma - mLuma)
        if (contrast >= minContrastRatio && lumaGap >= minLuminanceGap) {
            return Color(hArgb).copy(alpha = 1f) to Color(mArgb).copy(alpha = 1f)
        }
        if (preferLightHour) {
            hourHsl[2] = (hourHsl[2] + 0.04f).coerceAtMost(0.90f)
            minuteHsl[2] = (minuteHsl[2] - 0.05f).coerceAtLeast(0.06f)
        } else {
            hourHsl[2] = (hourHsl[2] - 0.04f).coerceAtLeast(0.08f)
            minuteHsl[2] = (minuteHsl[2] + 0.05f).coerceAtMost(0.92f)
        }
    }

    val finalHour = Color(ColorUtils.HSLToColor(hourHsl)).copy(alpha = 1f)
    val finalMinute = Color(ColorUtils.HSLToColor(minuteHsl)).copy(alpha = 1f)
    return finalHour to finalMinute
}

/**
 * Resolves overlapping digit colors and date/battery ink for [ClockStyleId.STACKED_OVERLAP].
 * - [ClockTimeColorMode.DEFAULT]: Iconic luminous blue hour overlapping dark charcoal minute.
 * - [ClockTimeColorMode.DYNAMIC]: Adapts from wallpaper colors while enforcing minimum contrast/luminance gap.
 */
internal fun resolveStackedOverlapPalette(
    timeColorMode: String,
    wallpaperPrimaryColor: Color,
    wallpaperTintColor: Color,
    veilAccentColor: Color,
    dateInkColor: Color,
    adaptiveAccentColor: Color,
    backgroundLuminance: Float,
    adaptive: AdaptiveContrastState,
    forceLightPreviewInk: Boolean,
): StackedOverlapPalette {
    val safeMode = ClockTimeColorMode.normalize(timeColorMode)
    val effectiveAdaptive = if (forceLightPreviewInk) {
        AdaptiveContrastState(wallpaperLuminance = 0.18f)
    } else {
        adaptive
    }
    val effectiveBgLuma = if (forceLightPreviewInk) 0.18f else backgroundLuminance.coerceIn(0f, 1f)
    val opaqueDateInk = (if (forceLightPreviewInk) Color.White else dateInkColor).copy(alpha = 1f)

    val (rawHour, rawMinute) = when (safeMode) {
        ClockTimeColorMode.DYNAMIC -> {
            val baseHourHsl = FloatArray(3)
            ColorUtils.colorToHSL(
                resolveAdaptiveAccentColor(
                    baseColor = veilAccentColor,
                    backgroundLuminance = effectiveBgLuma,
                    adaptive = effectiveAdaptive,
                ).copy(alpha = 1f).toArgb(),
                baseHourHsl,
            )
            // Keep vibrant chromatic identity for the dynamic hour digit
            if (baseHourHsl[1] >= 0.10f) {
                baseHourHsl[1] = baseHourHsl[1].coerceIn(0.62f, 0.96f)
            }
            baseHourHsl[2] = when {
                effectiveAdaptive.isOverrideActive -> baseHourHsl[2].coerceIn(0.64f, 0.78f)
                effectiveBgLuma <= 0.42f -> baseHourHsl[2].coerceIn(0.60f, 0.76f)
                else -> baseHourHsl[2].coerceIn(0.56f, 0.72f)
            }

            // Build a deeper complementary/analogous dark layer from wallpaper tint/primary
            val tintHsl = FloatArray(3)
            val blendedBase = androidx.compose.ui.graphics.lerp(
                wallpaperPrimaryColor.copy(alpha = 1f),
                wallpaperTintColor.copy(alpha = 1f),
                0.5f,
            )
            ColorUtils.colorToHSL(blendedBase.toArgb(), tintHsl)
            // Subtle hue shift if virtually identical to hour so the overlap silhouette reads crisply
            val hueDelta = abs(tintHsl[0] - baseHourHsl[0]).let { d -> minOf(d, 360f - d) }
            if (hueDelta < 18f) {
                tintHsl[0] = (tintHsl[0] + 28f) % 360f
            }
            tintHsl[1] = tintHsl[1].coerceIn(0.18f, 0.56f)
            tintHsl[2] = when {
                effectiveAdaptive.isOverrideActive -> 0.18f
                effectiveBgLuma <= 0.25f -> 0.16f
                else -> 0.12f
            }

            val dynamicHour = Color(ColorUtils.HSLToColor(baseHourHsl)).copy(alpha = 1f)
            val dynamicMinute = Color(ColorUtils.HSLToColor(tintHsl)).copy(alpha = 1f)
            enforceOverlapDigitContrastGap(
                hourColor = dynamicHour,
                minuteColor = dynamicMinute,
                preferLightHour = true,
            )
        }

        else -> {
            val defaultHour = resolveAdaptiveAccentColor(
                baseColor = DefaultStackedHourBlue,
                backgroundLuminance = effectiveBgLuma,
                adaptive = effectiveAdaptive,
            ).copy(alpha = 1f)
            val defaultMinute = if (effectiveAdaptive.isOverrideActive && effectiveBgLuma < 0.22f) {
                NightSafeStackedMinuteSlate
            } else {
                DefaultStackedMinuteDark
            }
            enforceOverlapDigitContrastGap(
                hourColor = defaultHour,
                minuteColor = defaultMinute,
                preferLightHour = true,
            )
        }
    }

    // Battery icon fill keeps high legibility without assuming white-on-fill
    val batteryFillAccent = if (safeMode == ClockTimeColorMode.DYNAMIC) {
        if (rawHour.luminance() > 0.18f) rawHour else adaptiveAccentColor.copy(alpha = 1f)
    } else {
        adaptiveAccentColor.copy(alpha = 1f)
    }

    return StackedOverlapPalette(
        hourColor = rawHour,
        minuteColor = rawMinute,
        dateBatteryColor = opaqueDateInk,
        batteryAccentColor = batteryFillAccent,
    )
}

/**
 * Rotates a single-row layout 90 degrees clockwise (reading top-to-bottom) while swapping
 * measured width and height so Compose aligns it flush to the widget's right edge with no clipping.
 */
private fun Modifier.verticalRailClockwise(): Modifier = layout { measurable, constraints ->
    val looseConstraints = constraints.copy(
        minWidth = 0,
        minHeight = 0,
        maxWidth = constraints.maxHeight,
        maxHeight = constraints.maxWidth,
    )
    val placeable = measurable.measure(looseConstraints)
    layout(placeable.height, placeable.width) {
        val x = (placeable.height - placeable.width) / 2
        val y = (placeable.width - placeable.height) / 2
        placeable.placeWithLayer(x, y) {
            rotationZ = 90f
        }
    }
}

@Composable
fun StackedOverlapClockWidget(
    timeText: String,
    weekdayFullText: String,
    ordinalDateText: String,
    shortDateText: String,
    dateText: String,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    scale: Float,
    clockTextAlignment: String,
    timeColorMode: String,
    dateInkColor: Color,
    adaptiveAccentColor: Color,
    sampledWallpaperLuminance: Float,
    textShadow: Shadow?,
    dropShadowEnabled: Boolean,
    accentDropShadowColor: Color,
    forceLightPreviewInk: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val globalFontFamily = LocalGlobalFontFamily.current
    val globalFontScale = LocalGlobalFontScale.current
    val globalBold = LocalGlobalFontBold.current
    val adaptive = LocalAdaptiveContrast.current
    val wallpaperPrimary = LocalWallpaperPrimaryColor.current
    val wallpaperTint = LocalWallpaperTint.current
    val veilAccent = LocalVeilAccent.current

    val (hourText, minuteText) = remember(timeText) {
        parseTwoDigitHourMinute(timeText)
    }
    val dateLabel = remember(weekdayFullText, ordinalDateText, shortDateText, dateText) {
        formatStackedOverlapDateLabel(
            weekdayFullText = weekdayFullText,
            ordinalDateText = ordinalDateText,
            shortDateText = shortDateText,
            dateText = dateText,
        )
    }
    val clampedBattery = batteryPercent.coerceIn(0, 100)
    val effectiveAdaptive = if (forceLightPreviewInk) {
        AdaptiveContrastState(wallpaperLuminance = 0.18f)
    } else {
        adaptive
    }
    val effectiveBgLuma = if (forceLightPreviewInk) 0.18f else sampledWallpaperLuminance

    val targetPalette = remember(
        timeColorMode,
        wallpaperPrimary,
        wallpaperTint,
        veilAccent,
        dateInkColor,
        adaptiveAccentColor,
        effectiveBgLuma,
        effectiveAdaptive,
        forceLightPreviewInk,
    ) {
        resolveStackedOverlapPalette(
            timeColorMode = timeColorMode,
            wallpaperPrimaryColor = wallpaperPrimary,
            wallpaperTintColor = wallpaperTint,
            veilAccentColor = veilAccent,
            dateInkColor = dateInkColor,
            adaptiveAccentColor = adaptiveAccentColor,
            backgroundLuminance = effectiveBgLuma,
            adaptive = effectiveAdaptive,
            forceLightPreviewInk = forceLightPreviewInk,
        )
    }

    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)
    val hourColor by animateColorAsState(
        targetValue = targetPalette.hourColor,
        animationSpec = animSpec,
        label = "stacked_overlap_hour_color",
    )
    val minuteColor by animateColorAsState(
        targetValue = targetPalette.minuteColor,
        animationSpec = animSpec,
        label = "stacked_overlap_minute_color",
    )
    val dateBatteryColor by animateColorAsState(
        targetValue = targetPalette.dateBatteryColor,
        animationSpec = animSpec,
        label = "stacked_overlap_date_battery_color",
    )
    val batteryAccentColor by animateColorAsState(
        targetValue = targetPalette.batteryAccentColor,
        animationSpec = animSpec,
        label = "stacked_overlap_battery_accent",
    )

    val clockA11y = "$hourText:$minuteText"
    val dateA11y = if (showBattery) {
        val batteryLabel = if (isCharging) {
            "${stringResource(R.string.cd_battery_charging)} $clampedBattery%"
        } else {
            "${stringResource(R.string.cd_battery_level)} $clampedBattery%"
        }
        "$dateLabel, $batteryLabel"
    } else {
        dateLabel
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stacked_overlap_clock_widget"),
    ) {
        val responsiveScale = computeResponsiveWidgetScale(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            hasBoundedHeight = constraints.hasBoundedHeight,
            baselineWidthDp = 220f,
            baselineHeightDp = 132f,
            userFontScale = (scale * globalFontScale).coerceIn(0.60f, 1.55f),
            minGeometryScale = 0.56f,
            maxGeometryScale = 1.48f,
            minFinalScale = 0.50f,
            maxFinalScale = 1.55f,
        )

        val railGapDp = (6f * responsiveScale).coerceIn(3f, 10f)
        val reservedRailWidthDp = (18f * responsiveScale).coerceIn(11f, 26f)
        val horizontalPaddingDp = (2f * responsiveScale).coerceIn(0f, 6f)
        val maxDigitWidthDp = (maxWidth.value - reservedRailWidthDp - railGapDp - horizontalPaddingDp * 2f)
            .coerceAtLeast(44f)

        val widthCapSp = maxDigitWidthDp / 1.24f
        val heightCapSp = if (constraints.hasBoundedHeight) {
            ((maxHeight.value - 4f).coerceAtLeast(36f)) / 1.62f
        } else {
            null
        }
        val baseDigitSp = 74f * responsiveScale
        val digitSp = listOfNotNull(baseDigitSp, widthCapSp, heightCapSp)
            .minOrNull()
            ?.coerceIn(22f, 118f)
            ?: baseDigitSp.coerceIn(22f, 118f)

        val digitLineHeightSp = (digitSp * 0.88f).sp
        val overlapStepYDp = (digitSp * 0.64f).dp
        val minuteStaggerXDp = (digitSp * 0.06f).dp
        val estimatedStackHeightDp = (digitSp * 0.86f) + overlapStepYDp.value

        val railBudgetDp = if (constraints.hasBoundedHeight) {
            maxOf(estimatedStackHeightDp, maxHeight.value)
        } else {
            estimatedStackHeightDp
        }
        val baseRailFontSp = (11.5f * responsiveScale).coerceIn(7.5f, 15.5f)
        val batteryChars = if (showBattery) 5 else 0
        val estimatedRailLengthDp = ((dateLabel.length + batteryChars) * baseRailFontSp * 0.58f) +
            if (showBattery) baseRailFontSp * 2.1f else 0f
        val railFitScale = if (estimatedRailLengthDp > railBudgetDp * 1.08f && estimatedRailLengthDp > 0f) {
            ((railBudgetDp * 1.08f) / estimatedRailLengthDp).coerceIn(0.60f, 1.0f)
        } else {
            1.0f
        }
        val railFontSp = (baseRailFontSp * railFitScale).coerceIn(6.5f, 15.5f)
        val railBatteryIconHeightDp = (railFontSp * 1.12f).coerceIn(7.5f, 16f).dp
        val railItemSpacingDp = (railFontSp * 0.62f).coerceIn(3f, 9f).dp

        val digitWeight = resolveGlobalFontWeight(FontWeight.ExtraBold, globalBold)
        val railWeight = resolveSmartDesktopFontWeight(dateBatteryColor, FontWeight.SemiBold, globalBold)
        val digitLetterSpacing = (-digitSp * 0.045f).sp
        val digitStyleBase = MaterialTheme.typography.displayLarge.copy(
            fontFamily = globalFontFamily,
            fontWeight = digitWeight,
            fontSize = digitSp.sp,
            lineHeight = digitLineHeightSp,
            letterSpacing = digitLetterSpacing,
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            shadow = textShadow,
        )
        val minuteShadow = if (textShadow != null) {
            textShadow.copy(
                color = textShadow.color.copy(alpha = textShadow.color.alpha.coerceAtLeast(0.62f)),
            )
        } else {
            null
        }
        val railTextStyle = MaterialTheme.typography.labelSmall.copy(
            fontFamily = globalFontFamily,
            fontWeight = railWeight,
            fontSize = railFontSp.sp,
            lineHeight = (railFontSp * 1.15f).sp,
            letterSpacing = (0.4f * railFitScale).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            shadow = textShadow,
        )

        val digitsBoxAlignment = when (clockTextAlignment) {
            ClockTextAlignment.CENTER -> Alignment.Center
            ClockTextAlignment.RIGHT -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPaddingDp.dp),
        ) {
            Box(
                contentAlignment = digitsBoxAlignment,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = clockA11y }
                    .testTag("stacked_overlap_digits_box"),
            ) {
                Box(modifier = Modifier) {
                    Text(
                        text = minuteText,
                        style = digitStyleBase.copy(shadow = minuteShadow),
                        color = minuteColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .zIndex(0f)
                            .padding(top = overlapStepYDp, start = minuteStaggerXDp)
                            .testTag("stacked_overlap_minute_text"),
                    )
                    Text(
                        text = hourText,
                        style = digitStyleBase,
                        color = hourColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .zIndex(1f)
                            .testTag("stacked_overlap_hour_text"),
                    )
                }
            }

            Spacer(modifier = Modifier.width(railGapDp.dp))

            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .semantics(mergeDescendants = true) { contentDescription = dateA11y }
                    .testTag("stacked_overlap_vertical_rail"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(railItemSpacingDp),
                    modifier = Modifier.verticalRailClockwise(),
                ) {
                    Text(
                        text = dateLabel,
                        style = railTextStyle,
                        color = dateBatteryColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("stacked_overlap_date_text"),
                    )
                    if (showBattery) {
                        VeilVerticalBatteryBadge(
                            batteryPercent = clampedBattery,
                            isCharging = isCharging,
                            contentColor = dateBatteryColor,
                            fontFamily = globalFontFamily,
                            fontSize = railFontSp.sp,
                            iconHeight = railBatteryIconHeightDp,
                            adaptiveAccentColor = batteryAccentColor,
                            backgroundLuminance = effectiveBgLuma,
                            adaptive = effectiveAdaptive,
                            textShadow = textShadow,
                            dropShadowEnabled = dropShadowEnabled,
                            shadowColor = accentDropShadowColor,
                            modifier = Modifier.testTag("stacked_overlap_battery_badge"),
                        )
                    }
                }
            }
        }
    }
}
