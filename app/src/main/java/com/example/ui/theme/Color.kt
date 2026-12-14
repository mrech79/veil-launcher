package com.example.ui.theme

import android.app.WallpaperColors
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils

// Minimalist translucent obsidian & frosted silver palette designed to float over any live wallpaper
val VeilIceCyan = Color(0xFF9CE7FF)
val VeilSilver = Color(0xFFF3F6FA)
val VeilMutedSilver = Color(0xFFB8C2CE)
val VeilSubtleSilver = Color(0xFF7D8794)
val UnreadFolderOrange = Color(0xFFFF6D00)

val VeilDarkGlass = Color(0xCC0D1017)
val VeilDarkGlassDeep = Color(0xE80A0C12)
val VeilPopupBase = Color(0xFF0A0C12)
val VeilPopupBorder = Color(0x24FFFFFF)
val VeilTileLabel = Color(0xFFE0E0E0)
val VeilCardGlass = Color(0xBA11151E)
val VeilChipGlass = Color(0x33FFFFFF)
val VeilHairline = Color(0x26FFFFFF)
val VeilHairlineStrong = Color(0x45FFFFFF)

val VeilErrorSoft = Color(0xFFFF8A80)
val VeilSuccessSoft = Color(0xFF80E2B5)

val AdaptiveOffWhiteNormal = Color(0xFFF2F2F2)
val AdaptiveOffWhiteLowDim = Color(0xFFF5F5F5)
val AdaptiveCharcoal = Color(0xFF1A1A1A)

const val NORMAL_LUMINANCE_THRESHOLD = 0.48f
const val OVERRIDE_LUMINANCE_THRESHOLD = 0.72f
const val ADAPTIVE_CONTRAST_ANIMATION_MS = 250

@Immutable
data class AdaptiveContrastState(
    val brightnessFraction: Float = 1f,
    val isLowBrightness: Boolean = false,
    val isDimOrBedtime: Boolean = false,
    val dimLiftFactor: Float = 0f,
) {
    val isOverrideActive: Boolean
        get() = isLowBrightness || isDimOrBedtime || dimLiftFactor >= 0.99f

    val luminanceThreshold: Float
        get() = if (isOverrideActive) OVERRIDE_LUMINANCE_THRESHOLD else NORMAL_LUMINANCE_THRESHOLD
}

@Immutable
data class AdaptiveElementAppearance(
    val foregroundColor: Color,
    val haloColor: Color,
    val haloRadiusDp: Float,
    val isLightForeground: Boolean,
) {
    fun toTextShadow(density: Density): Shadow = Shadow(
        color = haloColor,
        offset = Offset.Zero,
        blurRadius = with(density) { haloRadiusDp.dp.toPx() },
    )
}

val LocalVeilAccent = compositionLocalOf { VeilIceCyan }
val LocalWallpaperTint = compositionLocalOf { VeilIceCyan }
val LocalIsLightWallpaper = compositionLocalOf { false }
val LocalAdaptiveContrast = compositionLocalOf { AdaptiveContrastState() }

/**
 * Resolves hybrid adaptive text/icon foreground tint and soft opposite-polarity contrast halo
 * for a sampled wallpaper region luminance [0f..1f] and current [AdaptiveContrastState].
 *
 * Normal mode (threshold = 0.48):
 * - luminance < 0.48 -> #F2F2F2 with 1.5dp ~33% black shadow
 * - luminance >= 0.48 -> #1A1A1A with 1.5dp ~33% white halo
 *
 * Low-brightness (< 10%) or Bedtime/Grayscale mode (threshold = 0.72):
 * - luminance < 0.72 -> #F5F5F5 with 2.0dp 45% black shadow
 * - luminance >= 0.72 -> #1A1A1A with 1.5dp ~33% white halo
 */
fun resolveAdaptiveElementAppearance(
    backgroundLuminance: Float,
    adaptive: AdaptiveContrastState,
    explicitColor: Color? = null,
): AdaptiveElementAppearance {
    val overrideActive = adaptive.isOverrideActive
    if (explicitColor != null) {
        val isExplicitDark = explicitColor.luminance() < 0.35f
        if (!overrideActive) {
            return AdaptiveElementAppearance(
                foregroundColor = explicitColor,
                haloColor = if (isExplicitDark) {
                    Color.White.copy(alpha = 0.33f)
                } else {
                    Color.Black.copy(alpha = 0.33f)
                },
                haloRadiusDp = 1.5f,
                isLightForeground = !isExplicitDark,
            )
        }
        val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
        if (bgLuma >= OVERRIDE_LUMINANCE_THRESHOLD && isExplicitDark) {
            return AdaptiveElementAppearance(
                foregroundColor = explicitColor,
                haloColor = Color.White.copy(alpha = 0.33f),
                haloRadiusDp = 1.5f,
                isLightForeground = false,
            )
        }
        val resolvedOverride = if (bgLuma < OVERRIDE_LUMINANCE_THRESHOLD) {
            resolveAdaptiveContrastColor(explicitColor, adaptive)
        } else {
            AdaptiveCharcoal
        }
        val isDarkFg = resolvedOverride.luminance() < 0.35f
        return AdaptiveElementAppearance(
            foregroundColor = resolvedOverride,
            haloColor = if (isDarkFg) {
                Color.White.copy(alpha = 0.33f)
            } else {
                Color.Black.copy(alpha = 0.45f)
            },
            haloRadiusDp = if (isDarkFg) 1.5f else 2.0f,
            isLightForeground = !isDarkFg,
        )
    }

    val threshold = if (overrideActive) OVERRIDE_LUMINANCE_THRESHOLD else NORMAL_LUMINANCE_THRESHOLD
    val useLightForeground = backgroundLuminance.coerceIn(0f, 1f) < threshold
    return if (useLightForeground) {
        AdaptiveElementAppearance(
            foregroundColor = if (overrideActive) AdaptiveOffWhiteLowDim else AdaptiveOffWhiteNormal,
            haloColor = Color.Black.copy(alpha = if (overrideActive) 0.45f else 0.33f),
            haloRadiusDp = if (overrideActive) 2.0f else 1.5f,
            isLightForeground = true,
        )
    } else {
        AdaptiveElementAppearance(
            foregroundColor = AdaptiveCharcoal,
            haloColor = Color.White.copy(alpha = 0.33f),
            haloRadiusDp = 1.5f,
            isLightForeground = false,
        )
    }
}

@Composable
fun rememberAnimatedAdaptiveAppearance(
    backgroundLuminance: Float,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
    explicitColor: Color? = null,
): AdaptiveElementAppearance {
    val target = remember(backgroundLuminance, adaptive, explicitColor) {
        resolveAdaptiveElementAppearance(backgroundLuminance, adaptive, explicitColor)
    }
    val foregroundColor = animateColorAsState(
        targetValue = target.foregroundColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "adaptive_element_fg",
    ).value
    val haloColor = animateColorAsState(
        targetValue = target.haloColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "adaptive_element_halo_color",
    ).value
    val haloRadiusDp = animateFloatAsState(
        targetValue = target.haloRadiusDp,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "adaptive_element_halo_radius",
    ).value
    return AdaptiveElementAppearance(
        foregroundColor = foregroundColor,
        haloColor = haloColor,
        haloRadiusDp = haloRadiusDp,
        isLightForeground = target.isLightForeground,
    )
}

@Composable
fun rememberWallpaperRegionContrast(
    boundsInScreen: Rect,
    explicitColor: Color? = null,
): AdaptiveElementAppearance {
    val sampler = LocalWallpaperLuminanceSampler.current
    val screenSize = LocalScreenBoundsSize.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val samplerRevision = sampler?.revision ?: 0
    val isLightWallpaper = LocalIsLightWallpaper.current
    val fallbackLuma = if (isLightWallpaper) 0.78f else WallpaperLuminanceSampler.DEFAULT_DARK_LUMINANCE
    val sampledLuminance = remember(sampler, samplerRevision, boundsInScreen, screenSize, fallbackLuma) {
        if (sampler != null && boundsInScreen != Rect.Zero && screenSize.width > 0 && screenSize.height > 0) {
            sampler.sampleRegionLuminance(boundsInScreen, screenSize)
        } else {
            fallbackLuma
        }
    }
    return rememberAnimatedAdaptiveAppearance(
        backgroundLuminance = sampledLuminance,
        adaptive = adaptiveContrast,
        explicitColor = explicitColor,
    )
}

/**
 * Preserves the exact selected color when adaptive override is inactive, then shifts dark-surface
 * accents cleanly toward high-contrast white when low brightness or Bedtime/Grayscale is active.
 */
fun resolveAdaptiveContrastColor(
    color: Color,
    adaptive: AdaptiveContrastState,
    isDarkSurface: Boolean = true,
): Color {
    if (!isDarkSurface || !adaptive.isOverrideActive) return color
    if (color.luminance() >= 0.99f) return color
    val offWhite = AdaptiveOffWhiteLowDim.copy(alpha = color.alpha)
    val amount = adaptive.dimLiftFactor.coerceIn(0f, 1.0f).let { if (it <= 0.01f) 1.0f else it }
    return lerp(color, offWhite, amount)
}

internal fun computeIsLightWallpaper(colors: WallpaperColors?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colors == null) {
        return false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull() ?: return false
    val primaryLuma = ColorUtils.calculateLuminance(primaryArgb)
    val secondaryArgb = runCatching { colors.secondaryColor?.toArgb() }.getOrNull()
    val effectiveLuma = if (secondaryArgb != null) {
        primaryLuma * 0.70 + ColorUtils.calculateLuminance(secondaryArgb) * 0.30
    } else {
        primaryLuma
    }
    return effectiveLuma >= 0.52
}

internal fun computeRawWallpaperTint(colors: WallpaperColors?): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colors == null) {
        return VeilIceCyan
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull()
        ?: return VeilIceCyan
    val primary = Color(primaryArgb).copy(alpha = 1f)
    val secondaryArgb = runCatching { colors.secondaryColor?.toArgb() }.getOrNull()
    return if (secondaryArgb != null) {
        lerp(primary, Color(secondaryArgb).copy(alpha = 1f), 0.25f)
    } else {
        primary
    }
}

internal fun computeVeilAccentFromWallpaperColors(colors: WallpaperColors?): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colors == null) {
        return VeilIceCyan
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull()
        ?: return VeilIceCyan
    val wallpaperColor = Color(primaryArgb).copy(alpha = 1f)
    // Blend 40% extracted wallpaper primary tint with 60% VeilIceCyan
    val blended = lerp(VeilIceCyan, wallpaperColor, 0.40f)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(blended.toArgb(), hsl)
    // Clamp minimum lightness and ensure sufficient relative luminance over dark glass
    hsl[2] = hsl[2].coerceIn(0.70f, 0.88f)
    var adjustedArgb = ColorUtils.HSLToColor(hsl)
    if (ColorUtils.calculateLuminance(adjustedArgb) < 0.42) {
        hsl[2] = hsl[2].coerceAtLeast(0.76f)
        adjustedArgb = ColorUtils.HSLToColor(hsl)
    }
    return Color(adjustedArgb).copy(alpha = 1f)
}
