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
import com.example.model.SurfaceStyleId
import kotlin.math.roundToInt

// Minimalist translucent obsidian & frosted silver palette designed to float over any live wallpaper
val VeilLuminousSkyBlue = Color(0xFF24DBFF)
val VeilSilver = Color(0xFFF3F6FA)
val VeilMutedSilver = Color(0xFFB8C2CE)
val UnreadFolderOrange = Color(0xFFFF6D00)
val VeilBatteryLowAmber = Color(0xFFFFB74D)
val VeilBatteryCriticalRed = Color(0xFFFF5252)

val VeilDarkGlass = Color(0xCC0D1017)
val VeilDarkGlassDeep = Color(0xE80A0C12)
val VeilPopupBase = Color(0xFF0A0C12)
val VeilPopupBorder = Color(0x24FFFFFF)
val VeilCardGlass = Color(0xBA11151E)
val VeilChipGlass = Color(0x33FFFFFF)
val VeilHairline = Color(0x26FFFFFF)
val VeilHairlineStrong = Color(0x45FFFFFF)

val VeilLightPopupBase = Color(0xFFF2F6FC)
val VeilLightPopupBorder = Color(0x380F172A)

val VeilErrorSoft = Color(0xFFFF8A80)
val VeilSuccessSoft = Color(0xFF80E2B5)

val AdaptiveOffWhiteNormal = Color(0xFFF2F2F2)
val AdaptiveCharcoal = Color(0xFF1A1A1A)

// Unified Adaptive Night Contrast tokens
val AdaptiveNightSoftWhite = Color(0xFFF2F4F7)
val AdaptiveDayCharcoal = Color(0xFF1A1C1E)

// Tuned so dark, dim, and overcast skies (sRGB luma <= 0.72) always default to crisp white text,
// switching to dark charcoal only on genuinely bright wallpapers (snow, bright sky, white/pastel).
const val NORMAL_LUMINANCE_THRESHOLD = 0.72f
const val OVERRIDE_LUMINANCE_THRESHOLD = 0.86f
const val ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD = 0.72f
const val ADAPTIVE_CONTRAST_ANIMATION_MS = 250

@Immutable
data class AdaptiveContrastState(
    val brightnessFraction: Float = 1f,
    val isLowBrightness: Boolean = false,
    val isDimOrBedtime: Boolean = false,
    val dimLiftFactor: Float = 0f,
    val adaptiveNightContrastEnabled: Boolean = true,
    val brightnessThresholdPercent: Int = 15,
    val wallpaperLuminance: Float = 0.25f,
) {
    val brightnessPercent: Int
        get() = (brightnessFraction.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)

    val isLightWallpaperRegion: Boolean
        get() = wallpaperLuminance > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD

    val isOverrideActive: Boolean
        get() = adaptiveNightContrastEnabled && (isLowBrightness || isDimOrBedtime || dimLiftFactor >= 0.99f)

    val luminanceThreshold: Float
        get() = if (isOverrideActive) OVERRIDE_LUMINANCE_THRESHOLD else NORMAL_LUMINANCE_THRESHOLD
}

@Immutable
data class UnifiedAdaptiveContrastAppearance(
    val foregroundColor: Color,
    val secondaryForegroundColor: Color,
    val containerScrimColor: Color,
    val textShadowColor: Color,
    val textShadowBlurDp: Float,
    val isDarkForeground: Boolean,
    val isNightOverrideActive: Boolean,
) {
    fun toTextShadow(density: Density): Shadow? = resolveSmartDesktopTextShadow(foregroundColor)
}

@Immutable
data class ResolvedSurfacePalette(
    val containerBase: Color,
    val cardColor: Color,
    val borderColor: Color,
    val effectiveLuminance: Float,
    val isLightSurface: Boolean,
)

@Immutable
data class AdaptiveElementAppearance(
    val foregroundColor: Color,
    val haloColor: Color,
    val haloRadiusDp: Float,
    val isLightForeground: Boolean,
) {
    fun toTextShadow(density: Density): Shadow? = resolveSmartDesktopTextShadow(foregroundColor)
}

// Canonical Pixel-lock-screen-style wallpaper text shadow shared across all transparent UI
const val WALLPAPER_TEXT_SHADOW_ALPHA = 0.60f
const val WALLPAPER_TEXT_SHADOW_OFFSET_Y = 1.5f
const val WALLPAPER_TEXT_SHADOW_BLUR_RADIUS = 5.0f

val WallpaperTextShadow: Shadow = Shadow(
    color = Color.Black.copy(alpha = WALLPAPER_TEXT_SHADOW_ALPHA),
    offset = Offset(0f, WALLPAPER_TEXT_SHADOW_OFFSET_Y),
    blurRadius = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS,
)

val SmartDesktopLightTextShadow: Shadow = WallpaperTextShadow

fun resolveSmartDesktopTextShadow(textColor: Color): Shadow? =
    if (textColor.luminance() > 0.45f) WallpaperTextShadow else null

val LocalVeilAccent = compositionLocalOf { VeilLuminousSkyBlue }
val LocalWallpaperTint = compositionLocalOf { VeilLuminousSkyBlue }
val LocalWallpaperPrimaryColor = compositionLocalOf { VeilLuminousSkyBlue }
val LocalIsLightWallpaper = compositionLocalOf { false }
val LocalAdaptiveContrast = compositionLocalOf { AdaptiveContrastState() }
val LocalSurfaceStyle = compositionLocalOf { SurfaceStyleId.AUTO_GLASS }

/**
 * Shorthand global adaptive accent token consumed across Veil Launcher widgets,
 * precipitation indicators, active page indicators, and vertical battery fills.
 */
val veilAccent: Color
    @Composable get() = LocalVeilAccent.current

// Global locked drop-shadow parameters aligned with WallpaperTextShadow
const val VEIL_ACCENT_SHADOW_ALPHA_MIN = 0.58f
const val VEIL_ACCENT_SHADOW_ALPHA_STRONG = 0.64f
const val VEIL_ACCENT_SHADOW_BLUR_DP = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS
const val VEIL_ACCENT_SHADOW_OFFSET_Y_DP = WALLPAPER_TEXT_SHADOW_OFFSET_Y

@Immutable
data class AdaptiveAccentAppearance(
    val color: Color,
    val dropShadowColor: Color,
    val dropShadowBlurDp: Float,
    val backgroundLuminance: Float,
    val isNightOverrideActive: Boolean,
) {
    fun toTextShadow(density: Density, isTransparent: Boolean = true): Shadow =
        resolveAdaptiveAccentTextShadow(
            accentColor = color,
            backgroundLuminance = backgroundLuminance,
            isNightOverrideActive = isNightOverrideActive,
            density = density,
            isTransparent = isTransparent,
        )
}

/**
 * Resolves the global adaptive accent color from [baseColor] (defaulting to high-contrast luminous
 * electric sky-blue / cyan [VeilLuminousSkyBlue]) for the sampled [backgroundLuminance] and
 * [AdaptiveContrastState]:
 * - Preserves vivid luminous electric sky-blue / cyan chroma (#4FC3F7 to #00E5FF) across dark,
 *   warm sunset, peach, cloud-filled, and bright daylight backgrounds.
 * - Always paired with the globally locked dark drop shadow ([resolveAdaptiveAccentTextShadow] /
 *   [resolveAdaptiveAccentDropShadowColor]).
 */
fun resolveAdaptiveAccentColor(
    baseColor: Color = VeilLuminousSkyBlue,
    backgroundLuminance: Float = 0.25f,
    adaptive: AdaptiveContrastState = AdaptiveContrastState(),
): Color {
    if (baseColor.alpha <= 0.001f) return baseColor
    val opaqueArgb = baseColor.copy(alpha = 1f).toArgb()
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(opaqueArgb, hsl)
    val isNeutral = hsl[1] < 0.14f
    val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
    val adjusted = hsl.copyOf()

    when {
        adaptive.isOverrideActive -> {
            if (isNeutral) {
                adjusted[1] = adjusted[1].coerceAtMost(0.10f)
                adjusted[2] = adjusted[2].coerceIn(0.76f, 0.88f)
            } else {
                adjusted[1] = adjusted[1].coerceIn(0.84f, 1.00f)
                adjusted[2] = maxOf(adjusted[2], 0.64f).coerceIn(0.62f, 0.76f)
            }
        }
        bgLuma <= 0.42f -> {
            val darkBoost = ((0.42f - bgLuma) / 0.42f).coerceIn(0f, 1f)
            if (isNeutral) {
                adjusted[1] = adjusted[1].coerceAtMost(0.10f)
                adjusted[2] = maxOf(adjusted[2], 0.74f + 0.08f * darkBoost).coerceIn(0.72f, 0.86f)
            } else {
                adjusted[1] = adjusted[1].coerceIn(0.84f, 1.00f)
                adjusted[2] = maxOf(adjusted[2], 0.58f + 0.08f * darkBoost).coerceIn(0.58f, 0.72f)
            }
        }
        bgLuma <= ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD -> {
            if (isNeutral) {
                adjusted[1] = adjusted[1].coerceAtMost(0.10f)
                adjusted[2] = adjusted[2].coerceIn(0.68f, 0.82f)
            } else {
                // Warm orange, peach, and cloud-filled sunsets: keep electric sky-blue/cyan luminous
                adjusted[1] = adjusted[1].coerceIn(0.88f, 1.00f)
                adjusted[2] = adjusted[2].coerceIn(0.55f, 0.66f)
            }
        }
        else -> {
            val brightFactor = ((bgLuma - ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD) /
                (1f - ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD)).coerceIn(0f, 1f)
            if (isNeutral) {
                adjusted[1] = adjusted[1].coerceAtMost(0.10f)
                adjusted[2] = (0.34f - 0.10f * brightFactor).coerceIn(0.22f, 0.36f)
            } else {
                adjusted[1] = adjusted[1].coerceIn(0.90f, 1.00f)
                adjusted[2] = (0.58f - 0.08f * brightFactor).coerceIn(0.50f, 0.60f)
            }
        }
    }

    var resultArgb = ColorUtils.HSLToColor(adjusted)
    if ((adaptive.isOverrideActive || bgLuma <= 0.42f) && ColorUtils.calculateLuminance(resultArgb) < 0.44) {
        adjusted[2] = (adjusted[2] + 0.06f).coerceAtMost(0.78f)
        resultArgb = ColorUtils.HSLToColor(adjusted)
    }
    return Color(resultArgb).copy(alpha = baseColor.alpha)
}

/**
 * Resolves legible amber/red warning fill tones (e.g., low/critical battery) across dark, bright,
 * warm, and dim/bedtime conditions while preserving vivid warning hue recognition.
 */
fun resolveAdaptiveWarningColor(
    baseColor: Color,
    backgroundLuminance: Float = 0.25f,
    adaptive: AdaptiveContrastState = AdaptiveContrastState(),
): Color {
    if (baseColor.alpha <= 0.001f) return baseColor
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(baseColor.copy(alpha = 1f).toArgb(), hsl)
    val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
    val adjusted = hsl.copyOf()

    when {
        adaptive.isOverrideActive -> {
            adjusted[1] = adjusted[1].coerceIn(0.78f, 0.96f)
            adjusted[2] = adjusted[2].coerceIn(0.62f, 0.72f)
        }
        bgLuma <= 0.42f -> {
            val darkBoost = ((0.42f - bgLuma) / 0.42f).coerceIn(0f, 1f)
            adjusted[1] = adjusted[1].coerceIn(0.80f, 0.98f)
            adjusted[2] = (0.60f + 0.06f * darkBoost).coerceIn(0.58f, 0.70f)
        }
        bgLuma <= ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD -> {
            adjusted[1] = adjusted[1].coerceIn(0.84f, 0.98f)
            adjusted[2] = adjusted[2].coerceIn(0.54f, 0.64f)
        }
        else -> {
            val brightFactor = ((bgLuma - ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD) /
                (1f - ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD)).coerceIn(0f, 1f)
            adjusted[1] = adjusted[1].coerceIn(0.86f, 0.98f)
            adjusted[2] = (0.52f - 0.08f * brightFactor).coerceIn(0.42f, 0.54f)
        }
    }
    return Color(ColorUtils.HSLToColor(adjusted)).copy(alpha = baseColor.alpha)
}

/**
 * Locked deep-black drop-shadow color (66%–70% opacity) paired with luminous electric sky-blue
 * accent text, active page indicators, and vertical battery outlines/fills so glyph boundaries
 * stay crisp even over warm orange, peach, and cloud-filled sunset backgrounds.
 */
fun resolveAdaptiveAccentDropShadowColor(
    backgroundLuminance: Float = 0.25f,
    isNightOverrideActive: Boolean = false,
): Color {
    val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
    val alpha = when {
        isNightOverrideActive -> VEIL_ACCENT_SHADOW_ALPHA_STRONG
        bgLuma >= 0.42f -> VEIL_ACCENT_SHADOW_ALPHA_STRONG
        else -> VEIL_ACCENT_SHADOW_ALPHA_MIN
    }
    return Color.Black.copy(alpha = alpha)
}

/**
 * Globally locked tight dark drop shadow behind blue accent text on transparent surfaces:
 * dark charcoal/black at ~58%–64% opacity, 5px blur, and 1.5px downward offset.
 * Returns a transparent no-op shadow when rendered inside solid/opaque cards.
 */
fun resolveAdaptiveAccentTextShadow(
    accentColor: Color,
    backgroundLuminance: Float = 0.25f,
    isNightOverrideActive: Boolean = false,
    density: Density,
    isTransparent: Boolean = true,
): Shadow {
    if (!isTransparent) {
        return Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)
    }
    val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
    val shadowColor = resolveAdaptiveAccentDropShadowColor(
        backgroundLuminance = bgLuma,
        isNightOverrideActive = isNightOverrideActive,
    )
    return Shadow(
        color = shadowColor,
        offset = Offset(0f, WALLPAPER_TEXT_SHADOW_OFFSET_Y),
        blurRadius = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS,
    )
}

@Composable
fun rememberEffectiveWallpaperLuminance(
    boundsInScreen: Rect = Rect.Zero,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
): Float {
    val sampler = LocalWallpaperLuminanceSampler.current
    val screenSize = LocalScreenBoundsSize.current
    val samplerRevision = sampler?.revision ?: 0
    return remember(sampler, samplerRevision, boundsInScreen, screenSize, adaptive.wallpaperLuminance) {
        if (sampler != null && sampler.hasSampledBitmap && boundsInScreen != Rect.Zero && screenSize.width > 0 && screenSize.height > 0) {
            sampler.sampleRegionLuminance(boundsInScreen, screenSize)
        } else {
            adaptive.wallpaperLuminance
        }
    }
}

@Composable
fun rememberAdaptiveAccentAppearance(
    boundsInScreen: Rect = Rect.Zero,
    baseAccent: Color = LocalVeilAccent.current,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
    forceLightPreview: Boolean = false,
): AdaptiveAccentAppearance {
    val effectiveLuminance = if (forceLightPreview) {
        0.18f
    } else {
        rememberEffectiveWallpaperLuminance(boundsInScreen = boundsInScreen, adaptive = adaptive)
    }
    val effectiveAdaptive = if (forceLightPreview) AdaptiveContrastState(wallpaperLuminance = 0.18f) else adaptive
    val targetColor = remember(baseAccent, effectiveLuminance, effectiveAdaptive, forceLightPreview) {
        resolveAdaptiveAccentColor(
            baseColor = if (forceLightPreview) VeilLuminousSkyBlue else baseAccent,
            backgroundLuminance = effectiveLuminance,
            adaptive = effectiveAdaptive,
        )
    }
    val animatedColor = animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "adaptive_accent_color",
    ).value
    val targetShadowColor = remember(effectiveLuminance, effectiveAdaptive.isOverrideActive) {
        resolveAdaptiveAccentDropShadowColor(
            backgroundLuminance = effectiveLuminance,
            isNightOverrideActive = effectiveAdaptive.isOverrideActive,
        )
    }
    val animatedShadowColor = animateColorAsState(
        targetValue = targetShadowColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "adaptive_accent_shadow_color",
    ).value
    return AdaptiveAccentAppearance(
        color = animatedColor,
        dropShadowColor = animatedShadowColor,
        dropShadowBlurDp = VEIL_ACCENT_SHADOW_BLUR_DP,
        backgroundLuminance = effectiveLuminance,
        isNightOverrideActive = effectiveAdaptive.isOverrideActive,
    )
}

const val ADAPTIVE_NIGHT_CONTRAST_MIN_OPACITY = 0.18f

fun resolveUnifiedSurfaceOpacity(
    opacity: Float,
    adaptive: AdaptiveContrastState = AdaptiveContrastState(),
): Float = opacity.coerceIn(0f, 1f)

/**
 * Unified dark frosted obsidian backdrop & hairline border used consistently across
 * Pop-up Folders, All Apps Drawer, Veil Orb, Edge Panel card, and Edge Bar.
 */
fun resolveUnifiedObsidianSurfacePalette(
    opacity: Float,
): ResolvedSurfacePalette {
    val baseAlpha = opacity.coerceIn(0f, 1f)
    return ResolvedSurfacePalette(
        containerBase = VeilPopupBase,
        cardColor = VeilPopupBase.copy(alpha = baseAlpha),
        borderColor = VeilPopupBorder.copy(
            alpha = (VeilPopupBorder.alpha * baseAlpha.coerceIn(0.25f, 1f)).coerceIn(0f, 1f),
        ),
        effectiveLuminance = 0.08f,
        isLightSurface = false,
    )
}

/**
 * Resolves backdrop colors for glass containers honoring the user's Master Theme Surface Style.
 * Adaptive Night Contrast affects text/icons only and never turns container shades white.
 */
fun resolveSurfacePalette(
    surfaceStyle: String = SurfaceStyleId.AUTO_GLASS,
    isLightWallpaper: Boolean = false,
    adaptive: AdaptiveContrastState = AdaptiveContrastState(),
    opacityOverride: Float? = null,
): ResolvedSurfacePalette {
    val useLight = when (surfaceStyle) {
        SurfaceStyleId.LIGHT_TRANSLUCENT -> true
        SurfaceStyleId.DARK_TRANSLUCENT -> false
        SurfaceStyleId.CLEAR -> false
        else -> isLightWallpaper
    }
    return when {
        surfaceStyle == SurfaceStyleId.CLEAR -> {
            val baseAlpha = opacityOverride?.coerceIn(0.08f, 0.45f) ?: 0.16f
            val clearTint = if (isLightWallpaper) {
                Color.White.copy(alpha = baseAlpha)
            } else {
                Color(0xFF0A0D14).copy(alpha = baseAlpha)
            }
            ResolvedSurfacePalette(
                containerBase = if (isLightWallpaper) Color.White else Color(0xFF0A0D14),
                cardColor = clearTint,
                borderColor = if (isLightWallpaper) Color.Black.copy(alpha = 0.20f) else VeilHairline,
                effectiveLuminance = if (isLightWallpaper) 0.72f else 0.14f,
                isLightSurface = isLightWallpaper,
            )
        }
        useLight -> {
            val baseAlpha = opacityOverride?.coerceIn(0f, 1f) ?: 0.78f
            ResolvedSurfacePalette(
                containerBase = VeilLightPopupBase,
                cardColor = VeilLightPopupBase.copy(alpha = baseAlpha),
                borderColor = VeilLightPopupBorder.copy(alpha = (0.28f * (opacityOverride ?: 1f).coerceIn(0.25f, 1f))),
                effectiveLuminance = 0.84f,
                isLightSurface = true,
            )
        }
        else -> {
            val baseAlpha = opacityOverride?.coerceIn(0f, 1f) ?: 0.76f
            ResolvedSurfacePalette(
                containerBase = VeilPopupBase,
                cardColor = VeilPopupBase.copy(alpha = baseAlpha),
                borderColor = VeilPopupBorder.copy(alpha = (VeilPopupBorder.alpha * (opacityOverride ?: 1f).coerceIn(0.25f, 1f)).coerceIn(0f, 1f)),
                effectiveLuminance = 0.08f,
                isLightSurface = false,
            )
        }
    }
}

/**
 * Single final foreground color post-processor applied right before drawing app icons, folder glyphs,
 * labels, and widget text/clock hands.
 *
 * Uses HSL (Hue, Saturation, Lightness) luminance shifting rather than flat color replacement:
 * - When screen is dark (brightness < 15%, Bedtime/Night Mode active, or dark low-contrast background):
 *   enforces a minimum Lightness floor of 78%–90%. Neutral darks shift smoothly toward soft off-white;
 *   saturated dark colors preserve Hue and lift Lightness into a bright, legible pastel tint.
 * - When screen is bright/daytime on a light wallpaper or light surface:
 *   enforces a maximum Lightness ceiling of 20%–30% so light icons/text deepen for crisp contrast.
 * - Automatically reverts to the exact user-selected [baseColor] when brightness >= 15%, Bedtime Mode
 *   is off, and foreground contrast against the local surface is adequate.
 */
fun resolveAdaptiveColor(
    baseColor: Color,
    backgroundLuminance: Float = 0.30f,
    adaptive: AdaptiveContrastState = AdaptiveContrastState(),
    allowLightSurfaceDeepening: Boolean = true,
    rescueDarkOnDarkSurface: Boolean = false,
): Color {
    if (baseColor.alpha <= 0.001f) return baseColor
    val opaqueArgb = baseColor.copy(alpha = 1f).toArgb()
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(opaqueArgb, hsl)

    val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
    val isNightOrBedtime = adaptive.isOverrideActive
    val approxBgGray = (bgLuma * 255f).toInt().coerceIn(0, 255)
    val approxBgArgb = android.graphics.Color.rgb(approxBgGray, approxBgGray, approxBgGray)
    val contrastRatio = runCatching {
        ColorUtils.calculateContrast(opaqueArgb, approxBgArgb)
    }.getOrDefault(4.5)

    // Case 1: Low-brightness (<15% OLED float) or Bedtime/Night Mode active
    // (plus opt-in dark-surface rescue for icons inside solid dark glass pills).
    val isDarkTrigger = isNightOrBedtime ||
        (rescueDarkOnDarkSurface && bgLuma < 0.22f && hsl[2] < 0.45f && contrastRatio < 2.6)
    if (isDarkTrigger) {
        if (hsl[2] >= 0.78f) {
            return baseColor
        }
        val shiftedHsl = hsl.copyOf()
        if (shiftedHsl[1] < 0.16f) {
            // Neutral darks/blacks -> soft off-white within 78%–90% Lightness floor
            shiftedHsl[1] = shiftedHsl[1].coerceAtMost(0.08f)
            shiftedHsl[2] = (0.84f + (hsl[2] / 0.78f) * 0.05f).coerceIn(0.78f, 0.90f)
        } else {
            // Saturated dark colors preserve Hue and lift Lightness to bright legible pastel tint
            shiftedHsl[1] = shiftedHsl[1].coerceIn(0.42f, 0.88f)
            shiftedHsl[2] = (0.79f + (hsl[2] / 0.78f) * 0.08f).coerceIn(0.78f, 0.89f)
        }
        val amount = adaptive.dimLiftFactor.coerceIn(0f, 1f).let {
            if (isNightOrBedtime && it > 0.01f) it else 1f
        }
        val targetColor = Color(ColorUtils.HSLToColor(shiftedHsl)).copy(alpha = baseColor.alpha)
        return if (amount >= 0.99f) targetColor else lerp(baseColor, targetColor, amount)
    }

    // Case 2: Bright daytime screen on a light wallpaper/surface -> enforce 20%–30% Lightness ceiling
    val isLightTrigger = allowLightSurfaceDeepening &&
        !isNightOrBedtime &&
        bgLuma >= adaptive.luminanceThreshold
    if (isLightTrigger) {
        if (hsl[2] <= 0.30f) {
            return baseColor
        }
        val deepenedHsl = hsl.copyOf()
        if (deepenedHsl[1] < 0.16f) {
            deepenedHsl[1] = deepenedHsl[1].coerceAtMost(0.10f)
            deepenedHsl[2] = (0.20f + ((hsl[2] - 0.30f) / 0.70f) * 0.05f).coerceIn(0.20f, 0.30f)
        } else {
            deepenedHsl[1] = deepenedHsl[1].coerceIn(0.40f, 0.85f)
            deepenedHsl[2] = (0.23f + (1f - hsl[2]) * 0.05f).coerceIn(0.20f, 0.30f)
        }
        return Color(ColorUtils.HSLToColor(deepenedHsl)).copy(alpha = baseColor.alpha)
    }

    return baseColor
}

/**
 * Resolves hybrid adaptive text/icon foreground tint and soft opposite-polarity contrast halo
 * for a sampled wallpaper region luminance [0f..1f] and current [AdaptiveContrastState].
 */
fun resolveAdaptiveElementAppearance(
    backgroundLuminance: Float,
    adaptive: AdaptiveContrastState,
    explicitColor: Color? = null,
): AdaptiveElementAppearance {
    val bgLuma = backgroundLuminance.coerceIn(0f, 1f)
    if (explicitColor != null) {
        val resolvedColor = resolveAdaptiveColor(
            baseColor = explicitColor,
            backgroundLuminance = bgLuma,
            adaptive = adaptive,
            allowLightSurfaceDeepening = false,
            rescueDarkOnDarkSurface = false,
        )
        val isDarkFg = resolvedColor.luminance() < 0.35f
        val overrideActive = adaptive.isOverrideActive
        return AdaptiveElementAppearance(
            foregroundColor = resolvedColor,
            haloColor = if (isDarkFg) {
                Color.Transparent
            } else {
                Color.Black.copy(alpha = if (overrideActive) 0.85f else WALLPAPER_TEXT_SHADOW_ALPHA)
            },
            haloRadiusDp = if (!isDarkFg && overrideActive) 1.4f else WALLPAPER_TEXT_SHADOW_BLUR_RADIUS,
            isLightForeground = !isDarkFg,
        )
    }

    val overrideActive = adaptive.isOverrideActive
    if (overrideActive) {
        // Low light / Bedtime / Extra Dim: crisp white glyphs & text with tight dark stroke shadow
        return AdaptiveElementAppearance(
            foregroundColor = Color.White,
            haloColor = Color.Black.copy(alpha = 0.85f),
            haloRadiusDp = 1.4f,
            isLightForeground = true,
        )
    }

    // Daytime wallpaper-facing rule: always crisp 100% opaque white ink with single tight dark drop shadow
    return AdaptiveElementAppearance(
        foregroundColor = Color.White,
        haloColor = Color.Black.copy(alpha = WALLPAPER_TEXT_SHADOW_ALPHA),
        haloRadiusDp = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS,
        isLightForeground = true,
    )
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
    val fallbackLuma = if (isLightWallpaper) 0.78f else 0.25f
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
 * Single source of truth for Adaptive Night Contrast across Veil widgets, folder glyphs,
 * and home screen labels:
 * - Brightness < threshold OR Bedtime/Night/Extra Dim Mode active (with Adaptive Night Contrast enabled):
 *   crisp white (#FFFFFF) foreground regardless of wallpaper luminance.
 * - Normal brightness >= threshold AND Bedtime/Night Mode OFF:
 *   - Genuinely bright wallpaper region (luminance > 0.72): high-contrast dark charcoal (#1A1C1E).
 *   - Dark, dim, or overcast wallpaper region (luminance <= 0.72): crisp white (#FFFFFF).
 */
fun resolveUnifiedAdaptiveContrast(
    adaptive: AdaptiveContrastState,
    regionLuminance: Float = adaptive.wallpaperLuminance,
): UnifiedAdaptiveContrastAppearance {
    return if (adaptive.isOverrideActive) {
        UnifiedAdaptiveContrastAppearance(
            foregroundColor = Color.White,
            secondaryForegroundColor = Color.White.copy(alpha = 0.90f),
            containerScrimColor = Color.Transparent,
            textShadowColor = Color.Black.copy(alpha = 0.74f),
            textShadowBlurDp = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS,
            isDarkForeground = false,
            isNightOverrideActive = true,
        )
    } else {
        // Single daytime wallpaper-facing rule: 100% opaque crisp white ink + tight dark drop shadow
        UnifiedAdaptiveContrastAppearance(
            foregroundColor = Color.White,
            secondaryForegroundColor = Color.White,
            containerScrimColor = Color.Transparent,
            textShadowColor = Color.Black.copy(alpha = WALLPAPER_TEXT_SHADOW_ALPHA),
            textShadowBlurDp = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS,
            isDarkForeground = false,
            isNightOverrideActive = false,
        )
    }
}

@Composable
fun rememberAnimatedUnifiedAdaptiveContrast(
    boundsInScreen: Rect = Rect.Zero,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
): UnifiedAdaptiveContrastAppearance {
    val effectiveLuminance = rememberEffectiveWallpaperLuminance(
        boundsInScreen = boundsInScreen,
        adaptive = adaptive,
    )
    val target = remember(adaptive, effectiveLuminance) {
        resolveUnifiedAdaptiveContrast(
            adaptive = adaptive,
            regionLuminance = effectiveLuminance,
        )
    }
    val foregroundColor = animateColorAsState(
        targetValue = target.foregroundColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "unified_adaptive_fg",
    ).value
    val secondaryForegroundColor = animateColorAsState(
        targetValue = target.secondaryForegroundColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "unified_adaptive_secondary_fg",
    ).value
    val containerScrimColor = animateColorAsState(
        targetValue = target.containerScrimColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "unified_adaptive_scrim",
    ).value
    val textShadowColor = animateColorAsState(
        targetValue = target.textShadowColor,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "unified_adaptive_shadow_color",
    ).value
    val textShadowBlurDp = animateFloatAsState(
        targetValue = target.textShadowBlurDp,
        animationSpec = tween(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS),
        label = "unified_adaptive_shadow_blur",
    ).value
    return UnifiedAdaptiveContrastAppearance(
        foregroundColor = foregroundColor,
        secondaryForegroundColor = secondaryForegroundColor,
        containerScrimColor = containerScrimColor,
        textShadowColor = textShadowColor,
        textShadowBlurDp = textShadowBlurDp,
        isDarkForeground = target.isDarkForeground,
        isNightOverrideActive = target.isNightOverrideActive,
    )
}

/**
 * Legacy-signature bridge delegating directly into the unified HSL [resolveAdaptiveColor] pipeline.
 */
fun resolveAdaptiveContrastColor(
    color: Color,
    adaptive: AdaptiveContrastState,
    isDarkSurface: Boolean = true,
): Color = resolveAdaptiveColor(
    baseColor = color,
    backgroundLuminance = if (isDarkSurface) 0.25f else 0.80f,
    adaptive = adaptive,
    allowLightSurfaceDeepening = !isDarkSurface,
)

internal fun computeIsLightWallpaper(colors: WallpaperColors?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colors == null) {
        return false
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull()
    val secondaryArgb = runCatching { colors.secondaryColor?.toArgb() }.getOrNull()
    val weightedSrgbLuma = if (primaryArgb != null) {
        val primaryLuma = WallpaperLuminanceSampler.pixelRelativeLuminance(primaryArgb)
        if (secondaryArgb != null) {
            primaryLuma * 0.70f + WallpaperLuminanceSampler.pixelRelativeLuminance(secondaryArgb) * 0.30f
        } else {
            primaryLuma
        }
    } else {
        null
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val hintsDarkText = (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
        return if (weightedSrgbLuma != null) {
            hintsDarkText && weightedSrgbLuma > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD
        } else {
            hintsDarkText
        }
    }
    return (weightedSrgbLuma ?: 0f) > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD
}

@Immutable
data class BedtimeSleepTintPalette(
    val iconColor: Color,
    val containerFillColor: Color,
    val ringBorderColor: Color,
    val activeRingColor: Color,
    val glowColor: Color,
)

/**
 * Computes a lightened, softened sleep-friendly color palette from the wallpaper's primary color
 * using HSL via [ColorUtils] so the Bedtime Spotify control remains gentle and legible in dimmed
 * Bedtime Mode.
 */
fun resolveBedtimeSleepTintPalette(
    wallpaperPrimaryColor: Color,
): BedtimeSleepTintPalette {
    val opaquePrimaryArgb = wallpaperPrimaryColor.copy(alpha = 1f).toArgb()
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(opaquePrimaryArgb, hsl)

    val originalSaturation = hsl[1].coerceIn(0f, 1f)
    val originalLightness = hsl[2].coerceIn(0f, 1f)

    // Soften saturation and lift lightness into a pastel 0.80..0.90 range for crisp dark-mode legibility
    val iconHsl = hsl.copyOf()
    if (originalSaturation < 0.12f) {
        iconHsl[1] = originalSaturation.coerceAtMost(0.08f)
        iconHsl[2] = (0.82f + originalLightness * 0.08f).coerceIn(0.80f, 0.90f)
    } else {
        iconHsl[1] = (originalSaturation * 0.68f).coerceIn(0.24f, 0.56f)
        iconHsl[2] = (0.80f + originalLightness * 0.10f).coerceIn(0.80f, 0.90f)
    }
    var iconArgb = ColorUtils.HSLToColor(iconHsl)
    if (ColorUtils.calculateLuminance(iconArgb) < 0.52) {
        iconHsl[2] = iconHsl[2].coerceAtLeast(0.86f)
        iconArgb = ColorUtils.HSLToColor(iconHsl)
    }
    val iconColor = Color(iconArgb).copy(alpha = 0.96f)

    // Soft pastel hue for the subtle translucent background ring & surface tint
    val ringHsl = iconHsl.copyOf().apply {
        this[1] = if (originalSaturation < 0.12f) this[1] else (originalSaturation * 0.54f).coerceIn(0.20f, 0.48f)
        this[2] = (0.74f + originalLightness * 0.12f).coerceIn(0.72f, 0.88f)
    }
    val softPastelColor = Color(ColorUtils.HSLToColor(ringHsl))
    val containerFillColor = lerp(
        VeilPopupBase.copy(alpha = 0.66f),
        softPastelColor.copy(alpha = 0.22f),
        0.34f,
    )

    return BedtimeSleepTintPalette(
        iconColor = iconColor,
        containerFillColor = containerFillColor,
        ringBorderColor = softPastelColor.copy(alpha = 0.38f),
        activeRingColor = iconColor.copy(alpha = 0.88f),
        glowColor = softPastelColor.copy(alpha = 0.24f),
    )
}

internal fun computeRawWallpaperPrimaryColor(colors: WallpaperColors?): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colors == null) {
        return VeilLuminousSkyBlue
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull()
        ?: return VeilLuminousSkyBlue
    return Color(primaryArgb).copy(alpha = 1f)
}

internal fun computeRawWallpaperTint(colors: WallpaperColors?): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colors == null) {
        return VeilLuminousSkyBlue
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull()
        ?: return VeilLuminousSkyBlue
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
        return VeilLuminousSkyBlue
    }
    val primaryArgb = runCatching { colors.primaryColor.toArgb() }.getOrNull()
        ?: return VeilLuminousSkyBlue
    val wallpaperColor = Color(primaryArgb).copy(alpha = 1f)
    // Blend 20% extracted wallpaper primary tint with 80% luminous electric sky-blue/cyan for high-contrast clarity
    val blended = lerp(VeilLuminousSkyBlue, wallpaperColor, 0.20f)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(blended.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.82f, 1.00f)
    hsl[2] = hsl[2].coerceIn(0.56f, 0.72f)
    var adjustedArgb = ColorUtils.HSLToColor(hsl)
    if (ColorUtils.calculateLuminance(adjustedArgb) < 0.44) {
        hsl[2] = hsl[2].coerceAtLeast(0.64f)
        adjustedArgb = ColorUtils.HSLToColor(hsl)
    }
    return Color(adjustedArgb).copy(alpha = 1f)
}

const val AMBIENT_WIDGET_TEXT_OPACITY_MIN = 0.35f
const val AMBIENT_WIDGET_TEXT_OPACITY_MAX = 1.0f
const val AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT = 0.85f
const val AMBIENT_MIN_CONTRAST_RATIO = 4.2

val AmbientAutoLightRing = Color(0xFFF5F7FA)
val AmbientAutoLightTicks = Color(0xFFE5EAF2)
val AmbientAutoLightHands = Color(0xFFFFFFFF)
val AmbientAutoLightSecond = Color(0xFFD0D9E6)

val AmbientAutoDarkRing = AdaptiveDayCharcoal
val AmbientAutoDarkTicks = Color(0xFF23272E)
val AmbientAutoDarkHands = Color(0xFF111316)
val AmbientAutoDarkSecond = Color(0xFF3E4652)

val AmbientNightSoftRing = AdaptiveNightSoftWhite
val AmbientNightSoftTicks = Color(0xFFE6ECF5)
val AmbientNightSoftHands = Color(0xFFF8FAFC)
val AmbientNightSoftSecond = Color(0xFFCBD5E1)

@Immutable
data class AmbientAnalogColors(
    val ringColor: Color,
    val handsColor: Color,
    val ticksColor: Color,
    val secondColor: Color,
    val isNightContrastActive: Boolean,
    val isLightInk: Boolean,
)

@Immutable
data class AmbientWidgetInkSet(
    val primaryColor: Color,
    val secondaryColor: Color,
    val mutedColor: Color,
    val dividerColor: Color,
    val isLightInk: Boolean,
)

/**
 * Ensures [candidate] achieves at least [minContrastRatio] against a neutral gray background
 * representing [backgroundLuminance] by nudging HSL lightness in the preferred direction.
 */
fun enforceAmbientContrastFloor(
    candidate: Color,
    backgroundLuminance: Float,
    preferLightInk: Boolean,
    minContrastRatio: Double = AMBIENT_MIN_CONTRAST_RATIO,
): Color {
    val bgL = backgroundLuminance.coerceIn(0f, 1f)
    val bgGray = (bgL * 255f).toInt().coerceIn(0, 255)
    val bgArgb = android.graphics.Color.rgb(bgGray, bgGray, bgGray)

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(candidate.copy(alpha = 1f).toArgb(), hsl)

    repeat(24) {
        val currentArgb = ColorUtils.HSLToColor(hsl)
        if (ColorUtils.calculateContrast(currentArgb, bgArgb) >= minContrastRatio) {
            return Color(currentArgb).copy(alpha = 1f)
        }
        hsl[2] = if (preferLightInk) {
            (hsl[2] + 0.04f).coerceAtMost(0.97f)
        } else {
            (hsl[2] - 0.04f).coerceAtLeast(0.05f)
        }
    }

    return if (preferLightInk) AmbientNightSoftHands else AmbientAutoDarkHands
}

/**
 * Shared dynamic ambient tint calculation extracted from the analog clock so clock hands/ring/ticks
 * and ambient-tinted widget text/monochrome icons derive identical theme/wallpaper colors.
 */
fun resolveAmbientAnalogColors(
    wallpaperLuminance: Float,
    wallpaperPrimaryColor: Color,
    wallpaperTintColor: Color,
    veilAccentColor: Color,
    adaptive: AdaptiveContrastState,
    forceLightPreviewInk: Boolean = false,
): AmbientAnalogColors {
    val effectiveLuma = if (forceLightPreviewInk) 0.16f else wallpaperLuminance.coerceIn(0f, 1f)
    val isNightActive = !forceLightPreviewInk &&
        (adaptive.isOverrideActive || adaptive.brightnessPercent < 15)
    val isLightWallpaper = !forceLightPreviewInk && !isNightActive &&
        effectiveLuma > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD

    if (isNightActive) {
        val ring = enforceAmbientContrastFloor(
            candidate = lerp(AmbientNightSoftRing, veilAccentColor, 0.18f),
            backgroundLuminance = minOf(effectiveLuma, 0.18f),
            preferLightInk = true,
            minContrastRatio = 7.0,
        )
        val second = enforceAmbientContrastFloor(
            candidate = lerp(AmbientNightSoftSecond, veilAccentColor, 0.30f),
            backgroundLuminance = minOf(effectiveLuma, 0.18f),
            preferLightInk = true,
            minContrastRatio = 5.5,
        )
        return AmbientAnalogColors(
            ringColor = ring,
            handsColor = AmbientNightSoftHands,
            ticksColor = AmbientNightSoftTicks,
            secondColor = second,
            isNightContrastActive = true,
            isLightInk = true,
        )
    }

    val preferLight = !isLightWallpaper
    val blendedAccent = lerp(wallpaperPrimaryColor.copy(alpha = 1f), veilAccentColor.copy(alpha = 1f), 0.45f)
    val tintBase = lerp(wallpaperTintColor.copy(alpha = 1f), blendedAccent, 0.50f)

    val ring = enforceAmbientContrastFloor(
        candidate = lerp(tintBase, if (preferLight) AmbientAutoLightRing else AmbientAutoDarkRing, 0.30f),
        backgroundLuminance = effectiveLuma,
        preferLightInk = preferLight,
    )
    val hands = enforceAmbientContrastFloor(
        candidate = lerp(blendedAccent, if (preferLight) AmbientAutoLightHands else AmbientAutoDarkHands, 0.52f),
        backgroundLuminance = effectiveLuma,
        preferLightInk = preferLight,
    )
    val ticks = enforceAmbientContrastFloor(
        candidate = lerp(tintBase, if (preferLight) AmbientAutoLightTicks else AmbientAutoDarkTicks, 0.44f),
        backgroundLuminance = effectiveLuma,
        preferLightInk = preferLight,
    )
    val second = enforceAmbientContrastFloor(
        candidate = blendedAccent,
        backgroundLuminance = effectiveLuma,
        preferLightInk = preferLight,
    )
    return AmbientAnalogColors(
        ringColor = ring,
        handsColor = hands,
        ticksColor = ticks,
        secondColor = second,
        isNightContrastActive = false,
        isLightInk = preferLight,
    )
}

/**
 * Resolves widget text and monochrome icon colors using the analog clock's exact ambient tint,
 * multiplied by [opacity] (clamped to [AMBIENT_WIDGET_TEXT_OPACITY_MIN]..[AMBIENT_WIDGET_TEXT_OPACITY_MAX]).
 */
fun resolveAmbientWidgetInkSet(
    backgroundLuminance: Float,
    wallpaperPrimaryColor: Color,
    wallpaperTintColor: Color,
    veilAccentColor: Color,
    adaptive: AdaptiveContrastState,
    opacity: Float = AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT,
    forceLightPreviewInk: Boolean = false,
): AmbientWidgetInkSet {
    val safeOpacity = opacity.coerceIn(
        AMBIENT_WIDGET_TEXT_OPACITY_MIN,
        AMBIENT_WIDGET_TEXT_OPACITY_MAX,
    )
    val analog = resolveAmbientAnalogColors(
        wallpaperLuminance = backgroundLuminance,
        wallpaperPrimaryColor = wallpaperPrimaryColor,
        wallpaperTintColor = wallpaperTintColor,
        veilAccentColor = veilAccentColor,
        adaptive = adaptive,
        forceLightPreviewInk = forceLightPreviewInk,
    )
    val primaryBase = if (analog.isNightContrastActive) analog.ringColor else analog.handsColor
    val secondaryBase = if (analog.isNightContrastActive) analog.ringColor else analog.ticksColor
    return AmbientWidgetInkSet(
        primaryColor = primaryBase.copy(alpha = safeOpacity),
        secondaryColor = secondaryBase.copy(alpha = (safeOpacity * 0.90f).coerceIn(0f, 1f)),
        mutedColor = secondaryBase.copy(alpha = (safeOpacity * 0.78f).coerceIn(0f, 1f)),
        dividerColor = primaryBase.copy(alpha = (safeOpacity * 0.34f).coerceIn(0.12f, 0.38f)),
        isLightInk = analog.isLightInk,
    )
}

/**
 * Shifts an ambient base color in HSL space for glass orb smoke tinting.
 * Clamps saturation to [satFloor]..[satCeiling] and lightness to `0.30f..0.90f` so orbs stay
 * distinctly contrasted even on monochrome wallpapers while keeping the glassy core crisp.
 */
fun Color.shiftAmbientOrb(
    hueDelta: Float,
    satScale: Float = 1.0f,
    satFloor: Float = 0f,
    lightnessDelta: Float = 0f,
    satCeiling: Float = 0.55f,
): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(this.toArgb(), hsl)
    hsl[0] = (hsl[0] + hueDelta + 360f) % 360f
    hsl[1] = (hsl[1] * satScale).coerceIn(satFloor, satCeiling)
    hsl[2] = (hsl[2] + lightnessDelta).coerceIn(0.30f, 0.90f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * Derives the shared ambient base color for glass orb smoke tinting directly from the analog
 * clock's [resolveAmbientAnalogColors] calculation (no duplicate wallpaper sampling).
 */
fun resolveAmbientOrbBaseColor(
    backgroundLuminance: Float,
    wallpaperPrimaryColor: Color,
    wallpaperTintColor: Color,
    veilAccentColor: Color,
    adaptive: AdaptiveContrastState,
): Color {
    val analog = resolveAmbientAnalogColors(
        wallpaperLuminance = backgroundLuminance,
        wallpaperPrimaryColor = wallpaperPrimaryColor,
        wallpaperTintColor = wallpaperTintColor,
        veilAccentColor = veilAccentColor,
        adaptive = adaptive,
    )
    return if (analog.isNightContrastActive) analog.ringColor else analog.secondColor
}


