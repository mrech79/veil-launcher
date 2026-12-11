package com.example.ui.theme

import android.app.WallpaperColors
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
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

@Immutable
data class AdaptiveContrastState(
    val brightnessFraction: Float = 1f,
    val isDimOrBedtime: Boolean = false,
    val dimLiftFactor: Float = 0f,
)

val LocalVeilAccent = compositionLocalOf { VeilIceCyan }
val LocalWallpaperTint = compositionLocalOf { VeilIceCyan }
val LocalIsLightWallpaper = compositionLocalOf { false }
val LocalAdaptiveContrast = compositionLocalOf { AdaptiveContrastState() }

/**
 * Preserves the exact selected color at or above 10% perceived brightness, then shifts icons
 * and labels to brightest white below 10% brightness or during Bedtime, Night Light, Extra Dim,
 * Power Save, and scheduled Nighttime modes.
 */
fun resolveAdaptiveContrastColor(
    color: Color,
    adaptive: AdaptiveContrastState,
    isDarkSurface: Boolean = true,
): Color {
    if (!isDarkSurface || adaptive.dimLiftFactor <= 0.01f) return color
    if (color.luminance() >= 0.99f) return color
    val brightestWhite = Color.White.copy(alpha = color.alpha)
    val amount = adaptive.dimLiftFactor.coerceIn(0f, 1.0f)
    return lerp(color, brightestWhite, amount)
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
