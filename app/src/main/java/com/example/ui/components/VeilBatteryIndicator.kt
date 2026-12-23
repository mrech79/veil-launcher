package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilBatteryCriticalRed
import com.example.ui.theme.VeilBatteryLowAmber
import com.example.ui.theme.resolveAdaptiveAccentDropShadowColor
import com.example.ui.theme.resolveAdaptiveWarningColor
import com.example.ui.theme.resolveSmartDesktopFontWeight

enum class BatteryLevelTier {
    CRITICAL, // <= 10%
    LOW,      // 11%..20%
    NORMAL,   // > 20%
}

fun resolveBatteryLevelTier(batteryPercent: Int): BatteryLevelTier =
    when (batteryPercent.coerceIn(0, 100)) {
        in 0..10 -> BatteryLevelTier.CRITICAL
        in 11..20 -> BatteryLevelTier.LOW
        else -> BatteryLevelTier.NORMAL
    }

/**
 * Pure normalized inner fill fraction [0f..1f] for the vertical battery indicator.
 */
fun resolveVerticalBatteryFillFraction(batteryPercent: Int): Float =
    batteryPercent.coerceIn(0, 100) / 100f

/**
 * Resolves the vertical battery inner fill color:
 * - Normal (> 20%): global adaptive blue accent token ([adaptiveAccentColor]).
 * - Low (11%–20%): legible adaptive amber/orange warning color.
 * - Critical (<= 10%): legible adaptive red warning color.
 */
fun resolveAdaptiveBatteryFillColor(
    batteryPercent: Int,
    adaptiveAccentColor: Color,
    backgroundLuminance: Float = 0.25f,
    adaptive: AdaptiveContrastState = AdaptiveContrastState(),
): Color = when (resolveBatteryLevelTier(batteryPercent)) {
    BatteryLevelTier.CRITICAL -> resolveAdaptiveWarningColor(
        baseColor = VeilBatteryCriticalRed,
        backgroundLuminance = backgroundLuminance,
        adaptive = adaptive,
    )
    BatteryLevelTier.LOW -> resolveAdaptiveWarningColor(
        baseColor = VeilBatteryLowAmber,
        backgroundLuminance = backgroundLuminance,
        adaptive = adaptive,
    )
    BatteryLevelTier.NORMAL -> adaptiveAccentColor
}

/**
 * Global strictly-vertical dynamic battery icon shared across Veil Launcher widgets and overlays.
 *
 * - Inner fill height dynamically tracks [batteryPercent] (0–100%) upward from the bottom.
 * - Uses [adaptiveAccentColor] when > 20%, amber warning when 11%–20%, and red warning when <= 10%.
 * - Renders a crisp high-contrast lightning bolt inside the vertical body when [isCharging] is true.
 * - Applies a subtle dark drop shadow and translucent contrast backing so outline and fill remain
 *   razor-sharp on dark, light, warm sunset, cloud, and dim/bedtime wallpapers.
 */
@Composable
fun VeilVerticalBatteryIcon(
    batteryPercent: Int,
    isCharging: Boolean,
    iconSize: Dp,
    outlineColor: Color,
    adaptiveAccentColor: Color = LocalVeilAccent.current,
    backgroundLuminance: Float = LocalAdaptiveContrast.current.wallpaperLuminance,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
    dropShadowEnabled: Boolean = true,
    shadowColor: Color = resolveAdaptiveAccentDropShadowColor(
        backgroundLuminance = backgroundLuminance,
        isNightOverrideActive = adaptive.isOverrideActive,
    ),
    contentDescriptionOverride: String? = null,
    modifier: Modifier = Modifier,
) {
    val clampedPercent = batteryPercent.coerceIn(0, 100)
    val defaultA11y = if (isCharging) {
        "${stringResource(R.string.cd_battery_charging)} $clampedPercent%"
    } else {
        "${stringResource(R.string.cd_battery_level)} $clampedPercent%"
    }
    val resolvedA11y = contentDescriptionOverride ?: defaultA11y

    val targetFillColor = remember(clampedPercent, adaptiveAccentColor, backgroundLuminance, adaptive) {
        resolveAdaptiveBatteryFillColor(
            batteryPercent = clampedPercent,
            adaptiveAccentColor = adaptiveAccentColor,
            backgroundLuminance = backgroundLuminance,
            adaptive = adaptive,
        )
    }
    val fillColor by animateColorAsState(
        targetValue = targetFillColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "veil_vertical_battery_fill_color",
    )
    val animatedFillFraction by animateFloatAsState(
        targetValue = resolveVerticalBatteryFillFraction(clampedPercent),
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "veil_vertical_battery_fill_level",
    )

    val safeIconSize = iconSize.safePositive(minDp = 6.dp, maxDp = 120.dp)
    val widthDp = (safeIconSize * 0.62f).coerceAtLeast(6.dp)
    val shouldDrawShadow = dropShadowEnabled || backgroundLuminance >= 0.40f || adaptive.isOverrideActive

    Canvas(
        modifier = modifier
            .size(width = widthDp, height = safeIconSize)
            .semantics { contentDescription = resolvedA11y },
    ) {
        val w = size.width
        val h = size.height
        if (!w.isFinite() || !h.isFinite() || w <= 1f || h <= 1f) return@Canvas
        val strokePx = (h * 0.088f).safeCoerceIn(1.dp.toPx(), 1.65.dp.toPx())

        // Vertical geometry: centered terminal nub at top, main vertical body below
        val capWidth = (w * 0.44f).coerceAtLeast(2.4.dp.toPx()).coerceAtMost(w)
        val capHeight = (h * 0.11f).safeCoerceIn(1.2.dp.toPx(), 2.4.dp.toPx()).coerceAtMost(h * 0.35f)
        val capLeft = (w - capWidth) * 0.5f
        val capCorner = (capHeight * 0.55f).coerceAtLeast(1f)

        val bodyTop = capHeight + strokePx * 0.35f
        val bodyLeft = strokePx * 0.5f
        val bodyWidth = (w - strokePx).coerceAtLeast(3f)
        val bodyHeight = (h - bodyTop - strokePx * 0.5f).coerceAtLeast(4f)
        val bodyCorner = (bodyWidth * 0.22f).safeCoerceIn(1.4.dp.toPx(), 3.dp.toPx())

        // 1. Subtle dark drop shadow behind cap and vertical body for bright/warm wallpaper legibility
        if (shouldDrawShadow) {
            val spreadOuter = 1.5.dp.toPx()
            val spreadInner = 0.75.dp.toPx()
            val shadowOffsetY = 0.85.dp.toPx()
            val baseAlpha = shadowColor.alpha.coerceIn(0f, 1f)

            // Soft outer halo pass
            drawRoundRect(
                color = shadowColor.copy(alpha = (baseAlpha * 0.34f).coerceIn(0f, 1f)),
                topLeft = Offset(bodyLeft - spreadOuter, bodyTop + shadowOffsetY - spreadOuter * 0.6f),
                size = Size(bodyWidth + spreadOuter * 2f, bodyHeight + spreadOuter * 1.6f),
                cornerRadius = CornerRadius(bodyCorner + spreadOuter, bodyCorner + spreadOuter),
            )
            // Tight inner contrast drop shadow pass
            drawRoundRect(
                color = shadowColor.copy(alpha = (baseAlpha * 0.62f).coerceIn(0f, 1f)),
                topLeft = Offset(bodyLeft - spreadInner, bodyTop + shadowOffsetY - spreadInner * 0.4f),
                size = Size(bodyWidth + spreadInner * 2f, bodyHeight + spreadInner * 1.2f),
                cornerRadius = CornerRadius(bodyCorner + spreadInner, bodyCorner + spreadInner),
            )
            drawRoundRect(
                color = shadowColor.copy(alpha = (baseAlpha * 0.55f).coerceIn(0f, 1f)),
                topLeft = Offset(capLeft - spreadInner * 0.7f, shadowOffsetY * 0.5f),
                size = Size(capWidth + spreadInner * 1.4f, capHeight + spreadInner * 0.8f),
                cornerRadius = CornerRadius(capCorner + spreadInner, capCorner + spreadInner),
            )
        }

        // 2. Subtle dark interior cavity backing so empty area & fill stay distinct on light/sunset skies
        val interiorBackingAlpha = when {
            shouldDrawShadow && backgroundLuminance >= 0.42f -> 0.40f
            shouldDrawShadow -> 0.30f
            else -> 0.20f
        }
        drawRoundRect(
            color = Color.Black.copy(alpha = interiorBackingAlpha),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(bodyCorner, bodyCorner),
        )

        // 3. Dynamic vertical inner fill (grows upward from bottom based on 0..100%)
        val innerInset = strokePx * 0.95f
        val innerLeft = bodyLeft + innerInset
        val innerTop = bodyTop + innerInset
        val innerWidth = (bodyWidth - innerInset * 2f).coerceAtLeast(1.5f)
        val innerHeight = (bodyHeight - innerInset * 2f).coerceAtLeast(2f)
        val innerCorner = (bodyCorner - innerInset * 0.65f).coerceAtLeast(0.8f)

        val innerClipPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = innerLeft,
                    top = innerTop,
                    right = innerLeft + innerWidth,
                    bottom = innerTop + innerHeight,
                    cornerRadius = CornerRadius(innerCorner, innerCorner),
                ),
            )
        }

        if (animatedFillFraction > 0.001f) {
            val minVisibleSliver = if (clampedPercent > 0) {
                (innerHeight * 0.08f).coerceAtLeast(1.2.dp.toPx()).coerceAtMost(innerHeight)
            } else {
                0f
            }
            val fillHeight = (innerHeight * animatedFillFraction).safeCoerceIn(minVisibleSliver, innerHeight)
            val fillTop = innerTop + innerHeight - fillHeight
            clipPath(innerClipPath) {
                drawRect(
                    color = fillColor,
                    topLeft = Offset(innerLeft, fillTop),
                    size = Size(innerWidth, fillHeight),
                )
            }
        }

        // 4. Crisp vertical battery outline + top terminal cap
        val effectiveOutline = outlineColor.copy(alpha = outlineColor.alpha.coerceAtLeast(0.90f))
        drawRoundRect(
            color = effectiveOutline,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(bodyCorner, bodyCorner),
            style = Stroke(width = strokePx),
        )
        drawRoundRect(
            color = effectiveOutline,
            topLeft = Offset(capLeft, 0f),
            size = Size(capWidth, capHeight + strokePx * 0.25f),
            cornerRadius = CornerRadius(capCorner, capCorner),
        )

        // 5. High-contrast vertical charging lightning bolt inside body when charging
        if (isCharging) {
            val cx = bodyLeft + bodyWidth * 0.5f
            val cy = bodyTop + bodyHeight * 0.5f
            val boltH = (bodyHeight * 0.64f).coerceAtLeast(4.5.dp.toPx())
            val boltW = (bodyWidth * 0.62f).coerceAtLeast(3.dp.toPx())
            val boltPath = Path().apply {
                moveTo(cx + boltW * 0.14f, cy - boltH * 0.50f)
                lineTo(cx - boltW * 0.42f, cy + boltH * 0.04f)
                lineTo(cx - boltW * 0.02f, cy + boltH * 0.04f)
                lineTo(cx - boltW * 0.16f, cy + boltH * 0.50f)
                lineTo(cx + boltW * 0.42f, cy - boltH * 0.05f)
                lineTo(cx + boltW * 0.02f, cy - boltH * 0.05f)
                close()
            }
            // Dark outline stroke under the bolt keeps it clearly visible over any fill color
            drawPath(
                path = boltPath,
                color = Color.Black.copy(alpha = 0.78f),
                style = Stroke(
                    width = (strokePx * 1.15f).coerceIn(1.dp.toPx(), 1.8.dp.toPx()),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawPath(
                path = boltPath,
                color = Color.White,
            )
        }
    }
}

/**
 * Compact vertical battery + percentage readout used in tight widget headers/footers (such as
 * Flip Clock widgets) while keeping the battery strictly vertical and preserving existing layout width.
 */
@Composable
fun VeilVerticalBatteryBadge(
    batteryPercent: Int,
    isCharging: Boolean,
    contentColor: Color,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    iconHeight: Dp,
    adaptiveAccentColor: Color = LocalVeilAccent.current,
    backgroundLuminance: Float = LocalAdaptiveContrast.current.wallpaperLuminance,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
    textShadow: Shadow? = null,
    dropShadowEnabled: Boolean = true,
    shadowColor: Color = resolveAdaptiveAccentDropShadowColor(
        backgroundLuminance = backgroundLuminance,
        isNightOverrideActive = adaptive.isOverrideActive,
    ),
    modifier: Modifier = Modifier,
) {
    val globalWeight = LocalGlobalFontWeight.current
    val clamped = batteryPercent.coerceIn(0, 100)
    val safeFontSize = fontSize.safePositive(minSp = 6f, maxSp = 72f, fallbackSp = 10f)
    val safeIconHeight = iconHeight.safePositive(minDp = 6.dp, maxDp = 96.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (safeIconHeight < 11.dp) 1.5.dp else 2.5.dp),
        modifier = modifier,
    ) {
        VeilVerticalBatteryIcon(
            batteryPercent = clamped,
            isCharging = isCharging,
            iconSize = safeIconHeight,
            outlineColor = contentColor,
            adaptiveAccentColor = adaptiveAccentColor,
            backgroundLuminance = backgroundLuminance,
            adaptive = adaptive,
            dropShadowEnabled = dropShadowEnabled,
            shadowColor = shadowColor,
        )
        Text(
            text = "$clamped%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = fontFamily,
                fontWeight = resolveSmartDesktopFontWeight(contentColor, FontWeight.SemiBold, globalWeight),
                fontSize = safeFontSize,
                lineHeight = (safeFontSize.value * 1.15f).safePositiveSp(min = 7f, max = 96f),
                letterSpacing = (-0.2).sp,
                shadow = textShadow,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
