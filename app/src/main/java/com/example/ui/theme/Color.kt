package com.example.ui.theme

import android.app.WallpaperColors
import android.os.Build
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

// Minimalist translucent obsidian & frosted silver palette designed to float over any live wallpaper
val VeilIceCyan = Color(0xFF9CE7FF)
val VeilSilver = Color(0xFFF3F6FA)
val VeilMutedSilver = Color(0xFFB8C2CE)
val VeilSubtleSilver = Color(0xFF7D8794)

val VeilDarkGlass = Color(0xCC0D1017)
val VeilDarkGlassDeep = Color(0xE80A0C12)
val VeilCardGlass = Color(0xBA11151E)
val VeilChipGlass = Color(0x33FFFFFF)
val VeilHairline = Color(0x26FFFFFF)
val VeilHairlineStrong = Color(0x45FFFFFF)

val VeilErrorSoft = Color(0xFFFF8A80)
val VeilSuccessSoft = Color(0xFF80E2B5)

val LocalVeilAccent = compositionLocalOf { VeilIceCyan }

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
