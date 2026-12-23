package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.model.ClockOverlapLayout
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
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
private val MutedDateGrayDarkBg = Color(0xFFC2CAD6)
private val MutedDateGrayNightLift = Color(0xFFE2E7F0)
private val MutedDateGrayLightBg = Color(0xFF3F4856)

private const val MIN_DIGIT_CONTRAST_RATIO = 3.2
private const val MIN_DIGIT_LUMINANCE_GAP = 0.28f

private val FullMonthAbbreviations = listOf(
    Regex("\\bjanuary\\b", RegexOption.IGNORE_CASE) to "jan",
    Regex("\\bfebruary\\b", RegexOption.IGNORE_CASE) to "feb",
    Regex("\\bmarch\\b", RegexOption.IGNORE_CASE) to "mar",
    Regex("\\bapril\\b", RegexOption.IGNORE_CASE) to "apr",
    Regex("\\bmay\\b", RegexOption.IGNORE_CASE) to "may",
    Regex("\\bjune\\b", RegexOption.IGNORE_CASE) to "jun",
    Regex("\\bjuly\\b", RegexOption.IGNORE_CASE) to "jul",
    Regex("\\baugust\\b", RegexOption.IGNORE_CASE) to "aug",
    Regex("\\bseptember\\b", RegexOption.IGNORE_CASE) to "sep",
    Regex("\\boctober\\b", RegexOption.IGNORE_CASE) to "oct",
    Regex("\\bnovember\\b", RegexOption.IGNORE_CASE) to "nov",
    Regex("\\bdecember\\b", RegexOption.IGNORE_CASE) to "dec",
)

private val OrdinalSuffixRegex = Regex("(?<=\\d)(?i)(st|nd|rd|th)\\b")
private val CollapseSpacesRegex = Regex("\\s+")

@Immutable
data class StackedOverlapPalette(
    val hourColor: Color,
    val minuteColor: Color,
    val dateBatteryColor: Color,
    val batteryAccentColor: Color,
    val accentBarColor: Color,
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

private fun abbreviateMonthNamesLower(raw: String): String {
    var result = raw
        .trim()
        .replace(",", "")
        .replace(OrdinalSuffixRegex, "")
        .replace(CollapseSpacesRegex, " ")
        .lowercase()
    FullMonthAbbreviations.forEach { (pattern, abbr) ->
        result = result.replace(pattern, abbr)
    }
    return result
}

/**
 * Returns lowercase weekday and shortened lowercase month-day parts (e.g., "tuesday" to "dec 22").
 */
internal fun formatStackedOverlapShortDateParts(
    weekdayFullText: String,
    ordinalDateText: String,
    shortDateText: String,
    dateText: String,
): Pair<String, String> {
    var weekday = abbreviateMonthNamesLower(weekdayFullText)
    val cleanShort = abbreviateMonthNamesLower(shortDateText)
    val cleanOrdinal = abbreviateMonthNamesLower(ordinalDateText)
    val cleanDate = abbreviateMonthNamesLower(dateText)

    val monthDayCandidate = when {
        cleanShort.isNotEmpty() -> cleanShort
        cleanOrdinal.isNotEmpty() -> cleanOrdinal
        else -> cleanDate
    }

    var monthDay = monthDayCandidate
    if (weekday.isNotEmpty()) {
        monthDay = monthDay
            .replace(Regex("^${Regex.escape(weekday)}\\s+"), "")
            .trim()
    } else {
        val tokens = monthDay.split(" ").filter { it.isNotBlank() }
        if (tokens.size >= 3) {
            weekday = tokens.first()
            monthDay = tokens.drop(1).joinToString(" ")
        }
    }

    return weekday to monthDay
}

/**
 * Formats the single-row vertical date string with shortened lowercase month names
 * (e.g., "tuesday dec 22").
 */
internal fun formatStackedOverlapDateLabel(
    weekdayFullText: String,
    ordinalDateText: String,
    shortDateText: String,
    dateText: String,
): String {
    val (weekday, monthDay) = formatStackedOverlapShortDateParts(
        weekdayFullText = weekdayFullText,
        ordinalDateText = ordinalDateText,
        shortDateText = shortDateText,
        dateText = dateText,
    )
    return when {
        weekday.isNotEmpty() && monthDay.isNotEmpty() -> "$weekday $monthDay"
        weekday.isNotEmpty() -> weekday
        else -> monthDay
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
 * Resolves overlapping digit colors, opaque muted gray date/battery ink, and accent bar color
 * for [ClockStyleId.STACKED_OVERLAP].
 * - [ClockTimeColorMode.DEFAULT]: Iconic cyan-blue hour overlapping dark charcoal minute.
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
    val effectiveBgLuma = if (forceLightPreviewInk) 0.18f else backgroundLuminance.safeCoerceIn(0f, 1f)

    // Keep opaque muted gray for date & battery percentage text across both layouts,
    // lifting cleanly for Adaptive Night Contrast (<15% brightness / Bedtime Mode)
    // and darkening on bright wallpapers so opaque legibility is always preserved.
    val opaqueMutedGray = when {
        forceLightPreviewInk -> MutedDateGrayDarkBg
        effectiveAdaptive.isOverrideActive -> MutedDateGrayNightLift
        effectiveBgLuma >= 0.52f -> MutedDateGrayLightBg
        else -> {
            // Respect wallpaper-aware ink tint slightly while preserving muted neutral gray.
            val neutralBase = MutedDateGrayDarkBg
            androidx.compose.ui.graphics.lerp(neutralBase, dateInkColor.copy(alpha = 1f), 0.18f)
                .copy(alpha = 1f)
        }
    }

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
            if (baseHourHsl[1] >= 0.10f) {
                baseHourHsl[1] = baseHourHsl[1].coerceIn(0.62f, 0.96f)
            }
            baseHourHsl[2] = when {
                effectiveAdaptive.isOverrideActive -> baseHourHsl[2].coerceIn(0.64f, 0.78f)
                effectiveBgLuma <= 0.42f -> baseHourHsl[2].coerceIn(0.60f, 0.76f)
                else -> baseHourHsl[2].coerceIn(0.56f, 0.72f)
            }

            val tintHsl = FloatArray(3)
            val blendedBase = androidx.compose.ui.graphics.lerp(
                wallpaperPrimaryColor.copy(alpha = 1f),
                wallpaperTintColor.copy(alpha = 1f),
                0.5f,
            )
            ColorUtils.colorToHSL(blendedBase.toArgb(), tintHsl)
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

    val batteryFillAccent = if (safeMode == ClockTimeColorMode.DYNAMIC) {
        if (rawHour.luminance() > 0.18f) rawHour else adaptiveAccentColor.copy(alpha = 1f)
    } else {
        rawHour
    }

    return StackedOverlapPalette(
        hourColor = rawHour,
        minuteColor = rawMinute,
        dateBatteryColor = opaqueMutedGray,
        batteryAccentColor = batteryFillAccent,
        accentBarColor = rawHour,
    )
}

/**
 * Rotates a single-row layout 90 degrees clockwise (reading top-to-bottom) while swapping
 * measured width and height. When the parent constrains height exactly, the rotated row spans
 * that exact vertical height so the date starts at the top numeral edge and the battery ends
 * at the bottom numeral edge.
 */
private fun Modifier.verticalRailClockwise(): Modifier = layout { measurable, constraints ->
    val safeTargetLength = constraints.maxHeight.coerceAtLeast(0)
    val safeMinWidth = if (constraints.hasFixedHeight && safeTargetLength != Constraints.Infinity) {
        safeTargetLength
    } else {
        0
    }
    val safeMaxHeight = constraints.maxWidth.coerceAtLeast(0)
    val looseConstraints = Constraints(
        minWidth = safeMinWidth.coerceAtMost(safeTargetLength),
        maxWidth = safeTargetLength,
        minHeight = 0,
        maxHeight = safeMaxHeight,
    )
    val placeable = measurable.measure(looseConstraints)
    layout(placeable.height.coerceAtLeast(0), placeable.width.coerceAtLeast(0)) {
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
    layoutMode: String = ClockOverlapLayout.VERTICAL,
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
    val globalWeight = LocalGlobalFontWeight.current
    val adaptive = LocalAdaptiveContrast.current
    val wallpaperPrimary = LocalWallpaperPrimaryColor.current
    val wallpaperTint = LocalWallpaperTint.current
    val veilAccent = LocalVeilAccent.current

    val safeLayoutMode = ClockOverlapLayout.normalize(layoutMode)
    val (hourText, minuteText) = remember(timeText) {
        parseTwoDigitHourMinute(timeText)
    }
    val (weekdayLabel, shortMonthDayLabel) = remember(
        weekdayFullText,
        ordinalDateText,
        shortDateText,
        dateText,
    ) {
        formatStackedOverlapShortDateParts(
            weekdayFullText = weekdayFullText,
            ordinalDateText = ordinalDateText,
            shortDateText = shortDateText,
            dateText = dateText,
        )
    }
    val dateLabel = remember(weekdayLabel, shortMonthDayLabel) {
        when {
            weekdayLabel.isNotEmpty() && shortMonthDayLabel.isNotEmpty() -> "$weekdayLabel $shortMonthDayLabel"
            weekdayLabel.isNotEmpty() -> weekdayLabel
            else -> shortMonthDayLabel
        }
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
    val accentBarColor by animateColorAsState(
        targetValue = targetPalette.accentBarColor,
        animationSpec = animSpec,
        label = "stacked_overlap_accent_bar_color",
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

    val minuteShadow = if (textShadow != null) {
        textShadow.copy(
            color = textShadow.color.copy(alpha = textShadow.color.alpha.coerceAtLeast(0.62f)),
        )
    } else {
        null
    }

    val isVerticalMode = safeLayoutMode == ClockOverlapLayout.VERTICAL
    val outerAlignment = if (isVerticalMode) {
        Alignment.CenterStart
    } else {
        when (clockTextAlignment) {
            ClockTextAlignment.CENTER -> Alignment.Center
            ClockTextAlignment.RIGHT -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    }

    BoxWithConstraints(
        contentAlignment = outerAlignment,
        modifier = modifier
            .wrapContentWidth(align = if (isVerticalMode) Alignment.Start else Alignment.CenterHorizontally)
            .testTag("stacked_overlap_clock_widget"),
    ) {
        val hasBoundedHeight = constraints.hasBoundedHeight
        val safeMaxWidthDp = maxWidth.value.takeIf { it.isFinite() && it >= 1f } ?: if (isVerticalMode) 124f else 196f
        val safeMaxHeightDp = maxHeight.value.takeIf { it.isFinite() && it >= 1f } ?: if (isVerticalMode) 122f else 102f
        val userFontScale = (scale.safeWidgetScale() * globalFontScale.safeWidgetScale()).safeCoerceIn(0.60f, 1.55f)
        val responsiveScale = computeResponsiveWidgetScale(
            maxWidth = safeMaxWidthDp.dp,
            maxHeight = safeMaxHeightDp.dp,
            hasBoundedHeight = hasBoundedHeight,
            baselineWidthDp = if (isVerticalMode) 124f else 196f,
            baselineHeightDp = if (isVerticalMode) 122f else 102f,
            userFontScale = userFontScale,
        )

        val digitWeight = resolveGlobalFontWeight(globalWeight)
        val railWeight = resolveSmartDesktopFontWeight(dateBatteryColor, FontWeight.SemiBold, globalWeight)

        if (safeLayoutMode == ClockOverlapLayout.HORIZONTAL) {
            HorizontalOverlapClockContent(
                hourText = hourText,
                minuteText = minuteText,
                weekdayLabel = weekdayLabel,
                monthDayLabel = shortMonthDayLabel,
                showBattery = showBattery,
                clampedBattery = clampedBattery,
                isCharging = isCharging,
                maxWidthDp = safeMaxWidthDp,
                maxHeightDp = safeMaxHeightDp,
                hasBoundedHeight = hasBoundedHeight,
                responsiveScale = responsiveScale,
                globalFontFamily = globalFontFamily,
                digitWeight = digitWeight,
                dateWeight = railWeight,
                hourColor = hourColor,
                minuteColor = minuteColor,
                dateBatteryColor = dateBatteryColor,
                batteryAccentColor = batteryAccentColor,
                accentBarColor = accentBarColor,
                effectiveBgLuma = effectiveBgLuma,
                effectiveAdaptive = effectiveAdaptive,
                textShadow = textShadow,
                minuteShadow = minuteShadow,
                dropShadowEnabled = dropShadowEnabled,
                accentDropShadowColor = accentDropShadowColor,
                clockA11y = clockA11y,
                dateA11y = dateA11y,
            )
        } else {
            VerticalOverlapClockContent(
                hourText = hourText,
                minuteText = minuteText,
                dateLabel = dateLabel,
                showBattery = showBattery,
                clampedBattery = clampedBattery,
                isCharging = isCharging,
                maxWidthDp = safeMaxWidthDp,
                maxHeightDp = safeMaxHeightDp,
                hasBoundedHeight = hasBoundedHeight,
                responsiveScale = responsiveScale,
                globalFontFamily = globalFontFamily,
                digitWeight = digitWeight,
                railWeight = railWeight,
                hourColor = hourColor,
                minuteColor = minuteColor,
                dateBatteryColor = dateBatteryColor,
                batteryAccentColor = batteryAccentColor,
                effectiveBgLuma = effectiveBgLuma,
                effectiveAdaptive = effectiveAdaptive,
                textShadow = textShadow,
                minuteShadow = minuteShadow,
                dropShadowEnabled = dropShadowEnabled,
                accentDropShadowColor = accentDropShadowColor,
                clockA11y = clockA11y,
                dateA11y = dateA11y,
            )
        }
    }
}

@Composable
private fun HorizontalOverlapClockContent(
    hourText: String,
    minuteText: String,
    weekdayLabel: String,
    monthDayLabel: String,
    showBattery: Boolean,
    clampedBattery: Int,
    isCharging: Boolean,
    maxWidthDp: Float,
    maxHeightDp: Float,
    hasBoundedHeight: Boolean,
    responsiveScale: Float,
    globalFontFamily: FontFamily,
    digitWeight: FontWeight,
    dateWeight: FontWeight,
    hourColor: Color,
    minuteColor: Color,
    dateBatteryColor: Color,
    batteryAccentColor: Color,
    accentBarColor: Color,
    effectiveBgLuma: Float,
    effectiveAdaptive: AdaptiveContrastState,
    textShadow: Shadow?,
    minuteShadow: Shadow?,
    dropShadowEnabled: Boolean,
    accentDropShadowColor: Color,
    clockA11y: String,
    dateA11y: String,
) {
    val safeScale = responsiveScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
    val availableWidthDp = maxWidthDp.takeIf { it.isFinite() && it > 0f }?.coerceAtLeast(80f) ?: 196f
    val widthCapSp = (availableWidthDp / 2.20f).safeCoerceIn(24f, 220f)
    val heightCapSp = if (hasBoundedHeight && maxHeightDp.isFinite() && maxHeightDp > 0f) {
        (maxHeightDp.coerceAtLeast(44f) / 1.38f).safeCoerceIn(24f, 220f)
    } else {
        null
    }
    val baseDigitSp = (70f * safeScale).safeCoerceIn(24f, 220f)
    val digitSp = listOfNotNull(baseDigitSp, widthCapSp, heightCapSp)
        .minOrNull()
        ?.safeCoerceIn(24f, 220f)
        ?: baseDigitSp

    val digitLetterSpacing = (-digitSp * 0.045f).sp
    val digitStyleBase = MaterialTheme.typography.displayLarge.copy(
        fontFamily = globalFontFamily,
        fontWeight = digitWeight,
        fontSize = digitSp.sp,
        lineHeight = (digitSp * 0.90f).sp,
        letterSpacing = digitLetterSpacing,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        shadow = textShadow,
    )

    val overlapXDp = (digitSp * 0.14f).safePositiveDp(min = 0f, max = 48f)
    val footerTopGapDp = (digitSp * 0.06f).safePositiveDp(min = 2f, max = 16f)
    val dateSp = (digitSp * 0.19f).safeCoerceIn(8.5f, 42f)
    val dateLineHeightSp = (dateSp * 1.12f).sp
    val barWidthDp = (dateSp * 0.22f).safePositiveDp(min = 2f, max = 8f)
    val barGapDp = (dateSp * 0.50f).safePositiveDp(min = 4f, max = 18f)
    // Reduced-size vertical battery icon tucked cleanly against the right edge of the last digit
    val batteryFontSp = (dateSp * 0.88f).safeCoerceIn(7.5f, 36f)
    val batteryIconHeightDp = (batteryFontSp * 1.02f).safePositiveDp(min = 8.5f, max = 36f)

    val dateTextStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = globalFontFamily,
        fontWeight = dateWeight,
        fontSize = dateSp.sp,
        lineHeight = dateLineHeightSp,
        letterSpacing = 0.2.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        shadow = textShadow,
    )

    Layout(
        modifier = Modifier
            .testTag("stacked_overlap_horizontal_layout"),
        content = {
            // 0: Minute digits (underneath)
            Text(
                text = minuteText,
                style = digitStyleBase.copy(shadow = minuteShadow),
                color = minuteColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .zIndex(0f)
                    .testTag("stacked_overlap_minute_text"),
            )
            // 1: Hour digits (on top, overlapping slightly into minute)
            Text(
                text = hourText,
                style = digitStyleBase,
                color = hourColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .zIndex(1f)
                    .semantics { contentDescription = clockA11y }
                    .testTag("stacked_overlap_hour_text"),
            )
            // 2: Footer constrained to exact digits width (left of '0' to right of '3')
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .semantics(mergeDescendants = true) { contentDescription = dateA11y }
                    .testTag("stacked_overlap_horizontal_footer"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(IntrinsicSize.Min)
                        .padding(end = if (showBattery) 6.dp else 0.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(barWidthDp)
                            .fillMaxHeight()
                            .then(
                                if (dropShadowEnabled || effectiveBgLuma >= 0.40f || effectiveAdaptive.isOverrideActive) {
                                    Modifier.shadow(
                                        elevation = 1.5.dp,
                                        shape = RoundedCornerShape(barWidthDp),
                                        ambientColor = accentDropShadowColor,
                                        spotColor = accentDropShadowColor,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .background(accentBarColor, RoundedCornerShape(barWidthDp))
                            .testTag("stacked_overlap_date_accent_bar"),
                    )
                    Spacer(modifier = Modifier.width(barGapDp))
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.testTag("stacked_overlap_date_column"),
                    ) {
                        if (weekdayLabel.isNotEmpty()) {
                            Text(
                                text = weekdayLabel,
                                style = dateTextStyle,
                                color = dateBatteryColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("stacked_overlap_weekday_text"),
                            )
                        }
                        if (monthDayLabel.isNotEmpty()) {
                            Text(
                                text = monthDayLabel,
                                style = dateTextStyle,
                                color = dateBatteryColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("stacked_overlap_monthday_text"),
                            )
                        }
                    }
                }
                if (showBattery) {
                    VeilVerticalBatteryBadge(
                        batteryPercent = clampedBattery,
                        isCharging = isCharging,
                        contentColor = dateBatteryColor,
                        fontFamily = globalFontFamily,
                        fontSize = batteryFontSp.sp,
                        iconHeight = batteryIconHeightDp,
                        adaptiveAccentColor = batteryAccentColor,
                        backgroundLuminance = effectiveBgLuma,
                        adaptive = effectiveAdaptive,
                        textShadow = textShadow,
                        dropShadowEnabled = dropShadowEnabled,
                        shadowColor = accentDropShadowColor,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .testTag("stacked_overlap_battery_badge"),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val minutePlaceable = measurables[0].measure(loose)
        val hourPlaceable = measurables[1].measure(loose)
        val rawOverlapPx = overlapXDp.roundToPx().coerceAtLeast(0)
        val maxSafeOverlapPx = (minOf(hourPlaceable.width, minutePlaceable.width) * 0.28f).toInt().coerceAtLeast(0)
        val overlapPx = rawOverlapPx.safeCoerceIn(0, maxSafeOverlapPx)

        val safeMaxWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth.coerceAtLeast(1)
        } else {
            Int.MAX_VALUE
        }
        val digitsWidth = (hourPlaceable.width + minutePlaceable.width - overlapPx)
            .coerceAtMost(safeMaxWidth)
            .coerceAtLeast(1)
        val digitsHeight = maxOf(hourPlaceable.height, minutePlaceable.height).coerceAtLeast(1)
        val footerGapPx = footerTopGapDp.roundToPx().coerceAtLeast(0)
        val footerMaxHeight = if (constraints.hasBoundedHeight) {
            (constraints.maxHeight - digitsHeight - footerGapPx).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }

        val footerPlaceable = measurables[2].measure(
            Constraints(
                minWidth = digitsWidth,
                maxWidth = digitsWidth,
                minHeight = 0,
                maxHeight = footerMaxHeight,
            ),
        )

        val totalHeight = (digitsHeight + footerGapPx + footerPlaceable.height).coerceAtLeast(1)
        layout(digitsWidth, totalHeight) {
            minutePlaceable.placeRelative(
                x = (digitsWidth - minutePlaceable.width).coerceAtLeast(0),
                y = 0,
                zIndex = 0f,
            )
            hourPlaceable.placeRelative(
                x = 0,
                y = 0,
                zIndex = 1f,
            )
            footerPlaceable.placeRelative(
                x = 0,
                y = digitsHeight + footerGapPx,
            )
        }
    }
}

@Composable
private fun VerticalOverlapClockContent(
    hourText: String,
    minuteText: String,
    dateLabel: String,
    showBattery: Boolean,
    clampedBattery: Int,
    isCharging: Boolean,
    maxWidthDp: Float,
    maxHeightDp: Float,
    hasBoundedHeight: Boolean,
    responsiveScale: Float,
    globalFontFamily: FontFamily,
    digitWeight: FontWeight,
    railWeight: FontWeight,
    hourColor: Color,
    minuteColor: Color,
    dateBatteryColor: Color,
    batteryAccentColor: Color,
    effectiveBgLuma: Float,
    effectiveAdaptive: AdaptiveContrastState,
    textShadow: Shadow?,
    minuteShadow: Shadow?,
    dropShadowEnabled: Boolean,
    accentDropShadowColor: Color,
    clockA11y: String,
    dateA11y: String,
) {
    val safeScale = responsiveScale.safeWidgetScale(default = 1.0f, min = 0.35f, max = 3.0f)
    val safeMaxW = maxWidthDp.takeIf { it.isFinite() && it > 0f } ?: 124f
    val railGapDp = (5f * safeScale).safeCoerceIn(3f, 16f)
    val reservedRailWidthDp = (16f * safeScale).safeCoerceIn(10f, 48f)
    val maxDigitWidthDp = (safeMaxW - reservedRailWidthDp - railGapDp)
        .coerceAtLeast(44f)

    val widthCapSp = (maxDigitWidthDp / 1.24f).safeCoerceIn(22f, 220f)
    val heightCapSp = if (hasBoundedHeight && maxHeightDp.isFinite() && maxHeightDp > 0f) {
        (maxHeightDp.coerceAtLeast(36f) / 1.56f).safeCoerceIn(22f, 220f)
    } else {
        null
    }
    val baseDigitSp = (74f * safeScale).safeCoerceIn(22f, 220f)
    val digitSp = listOfNotNull(baseDigitSp, widthCapSp, heightCapSp)
        .minOrNull()
        ?.safeCoerceIn(22f, 220f)
        ?: baseDigitSp

    val digitLineHeightSp = (digitSp * 0.88f).sp
    val overlapStepYDp = (digitSp * 0.64f).safePositiveDp(min = 8f, max = 180f)
    val minuteStaggerXDp = (digitSp * 0.06f).safePositiveDp(min = 0f, max = 24f)
    val estimatedStackHeightDp = ((digitSp * 0.86f) + overlapStepYDp.value).coerceAtLeast(1f)

    val baseRailFontSp = (11.2f * safeScale).safeCoerceIn(7.5f, 34f)
    val batteryChars = if (showBattery) 5 else 0
    val estimatedRailLengthDp = ((dateLabel.length + batteryChars) * baseRailFontSp * 0.57f) +
        if (showBattery) baseRailFontSp * 2.0f else 0f
    val railFitScale = if (estimatedRailLengthDp.isFinite() &&
        estimatedRailLengthDp > estimatedStackHeightDp * 0.98f &&
        estimatedRailLengthDp > 0f
    ) {
        ((estimatedStackHeightDp * 0.98f) / estimatedRailLengthDp).safeCoerceIn(0.56f, 1.0f)
    } else {
        1.0f
    }
    val railFontSp = (baseRailFontSp * railFitScale).safeCoerceIn(6.2f, 34f)
    val railBatteryIconHeightDp = (railFontSp * 1.08f).safePositiveDp(min = 7.2f, max = 36f)
    val railItemSpacingDp = (railFontSp * 0.55f).safePositiveDp(min = 3f, max = 16f)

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
    val railTextStyle: TextStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = globalFontFamily,
        fontWeight = railWeight,
        fontSize = railFontSp.sp,
        lineHeight = (railFontSp * 1.10f).sp,
        letterSpacing = (0.35f * railFitScale).sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        shadow = textShadow,
    )

    Layout(
        modifier = Modifier
            .testTag("stacked_overlap_vertical_layout"),
        content = {
            // 0: Tightly wrapped overlapping stacked digits (no unbounded weight spacer)
            Box(
                modifier = Modifier
                    .semantics { contentDescription = clockA11y }
                    .testTag("stacked_overlap_digits_box"),
            ) {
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

            // 1: Vertical date + compact battery column constrained to exact top/bottom of digits
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .semantics(mergeDescendants = true) { contentDescription = dateA11y }
                    .testTag("stacked_overlap_vertical_rail"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (showBattery) {
                        Arrangement.SpaceBetween
                    } else {
                        Arrangement.Center
                    },
                    modifier = Modifier.verticalRailClockwise(),
                ) {
                    Text(
                        text = dateLabel,
                        style = railTextStyle,
                        color = dateBatteryColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .then(
                                if (showBattery) {
                                    Modifier.padding(end = railItemSpacingDp)
                                } else {
                                    Modifier
                                },
                            )
                            .testTag("stacked_overlap_date_text"),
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
        },
    ) { measurables, constraints ->
        val railGapPx = railGapDp.dp.roundToPx().coerceAtLeast(0)
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val digitsPlaceable = measurables[0].measure(loose)
        val digitsHeight = digitsPlaceable.height.coerceAtLeast(1)
        val remainingRailWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth - digitsPlaceable.width - railGapPx).coerceAtLeast(1)
        } else {
            Constraints.Infinity
        }

        // Exact height constraint pins the rotated date + battery rail flush to the top & bottom of digits
        val railPlaceable = measurables[1].measure(
            Constraints(
                minWidth = 0,
                maxWidth = remainingRailWidth,
                minHeight = digitsHeight,
                maxHeight = digitsHeight,
            ),
        )

        val maxTotalWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth.coerceAtLeast(1)
        } else {
            Int.MAX_VALUE
        }
        val totalWidth = (digitsPlaceable.width + railGapPx + railPlaceable.width)
            .coerceAtMost(maxTotalWidth)
            .coerceAtLeast(1)
        layout(totalWidth, digitsHeight) {
            digitsPlaceable.placeRelative(x = 0, y = 0)
            railPlaceable.placeRelative(x = digitsPlaceable.width + railGapPx, y = 0)
        }
    }
}
