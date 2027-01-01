package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalAmbientWidgetTextEnabled
import com.example.ui.theme.LocalAmbientWidgetTextOpacity
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.VEIL_ACCENT_SHADOW_BLUR_DP
import com.example.ui.theme.VeilLuminousSkyBlue
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.WALLPAPER_TEXT_SHADOW_ALPHA
import com.example.ui.theme.WALLPAPER_TEXT_SHADOW_BLUR_RADIUS
import com.example.ui.theme.WallpaperTextShadow
import com.example.ui.theme.rememberAdaptiveAccentAppearance
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.rememberEffectiveWallpaperLuminance
import com.example.ui.theme.resolveAdaptiveAccentColor
import com.example.ui.theme.resolveAdaptiveAccentDropShadowColor
import com.example.ui.theme.resolveAdaptiveAccentTextShadow
import com.example.ui.theme.resolveAmbientWidgetInkSet

/**
 * Unified adaptive contrast and transparent drop-shadow tokens shared across all Veil widgets
 * (Clock & Weather, Weather & 4-Day Forecast, 4-Day Forecast, Minimal Clock, Local Weather,
 * Battery & Date, and every clock style).
 */
@Immutable
data class VeilWidgetAdaptiveTokens(
    val primaryColor: Color,
    val secondaryColor: Color,
    val mutedColor: Color,
    val dividerColor: Color,
    val monochromeIconTint: Color,
    val adaptiveAccentColor: Color,
    val precipAccentColor: Color,
    val isLightInk: Boolean,
    val isTransparentBacked: Boolean,
    val isNightOverrideActive: Boolean,
    val sampledWallpaperLuminance: Float,
    val primaryTextShadow: Shadow?,
    val secondaryTextShadow: Shadow?,
    val mutedTextShadow: Shadow?,
    val accentTextShadow: Shadow,
    val iconDropShadowColor: Color,
    val accentDropShadowColor: Color,
    val weatherArtworkShadowColor: Color,
    val dividerShadowColor: Color,
    val dropShadowBlurDp: Dp,
    val accentDropShadowBlurDp: Dp = VEIL_ACCENT_SHADOW_BLUR_DP.dp,
)

/**
 * Single shared adaptive contrast & drop-shadow resolver for all Veil widgets.
 *
 * - Driven by wallpaper region luminance, screen brightness, and Bedtime Mode via
 *   [rememberAnimatedUnifiedAdaptiveContrast] and the global [LocalVeilAccent] token.
 * - Dark, dim, or overcast skies (sRGB luma <= 0.72) and Bedtime / low-brightness states always
 *   resolve to crisp white foreground ink; only genuinely bright wallpapers switch to dark charcoal.
 * - [adaptiveAccentColor] (aliased by [precipAccentColor]) replaces hardcoded blues globally,
 *   staying luminous sky blue by default, lifting luminance over dark/dim regions, and pairing
 *   with a subtle dark drop shadow ([accentTextShadow] / [accentDropShadowColor]) over bright
 *   or warm wallpapers like sunsets and clouds.
 */
@Composable
fun rememberVeilWidgetAdaptiveTokens(
    boundsInScreen: Rect = Rect.Zero,
    isTransparent: Boolean = true,
    cardContentColor: Color? = null,
    forceLightPreviewInk: Boolean = false,
    adaptive: AdaptiveContrastState = LocalAdaptiveContrast.current,
): VeilWidgetAdaptiveTokens {
    val density = LocalDensity.current
    val baseGlobalAccent = LocalVeilAccent.current
    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val wallpaperTintColor = LocalWallpaperTint.current
    val ambientTextEnabled = LocalAmbientWidgetTextEnabled.current
    val ambientTextOpacity = LocalAmbientWidgetTextOpacity.current
    val effectiveLuminance = if (forceLightPreviewInk) {
        0.18f
    } else {
        rememberEffectiveWallpaperLuminance(
            boundsInScreen = boundsInScreen,
            adaptive = adaptive,
        )
    }
    val unifiedContrast = rememberAnimatedUnifiedAdaptiveContrast(
        boundsInScreen = boundsInScreen,
        adaptive = adaptive,
    )
    val isNightOverride = adaptive.isOverrideActive && !forceLightPreviewInk
    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)

    val cardBaseInk = cardContentColor ?: Color(0xFFF6F9FE)
    val ambientBgLuma = when {
        forceLightPreviewInk -> 0.18f
        isTransparent -> effectiveLuminance
        cardBaseInk.luminance() > 0.45f -> 0.16f
        else -> 0.82f
    }
    val ambientInkSet = remember(
        ambientTextEnabled,
        ambientTextOpacity,
        ambientBgLuma,
        wallpaperPrimaryColor,
        wallpaperTintColor,
        baseGlobalAccent,
        adaptive,
        forceLightPreviewInk,
    ) {
        if (ambientTextEnabled) {
            resolveAmbientWidgetInkSet(
                backgroundLuminance = ambientBgLuma,
                wallpaperPrimaryColor = wallpaperPrimaryColor,
                wallpaperTintColor = wallpaperTintColor,
                veilAccentColor = baseGlobalAccent,
                adaptive = adaptive,
                opacity = ambientTextOpacity,
                forceLightPreviewInk = forceLightPreviewInk,
            )
        } else {
            null
        }
    }

    val targetPrimary = when {
        ambientInkSet != null -> ambientInkSet.primaryColor
        forceLightPreviewInk -> Color.White
        isTransparent -> if (isNightOverride) unifiedContrast.foregroundColor else Color.White
        isNightOverride -> Color.White
        else -> cardBaseInk
    }
    val targetSecondary = when {
        ambientInkSet != null -> ambientInkSet.secondaryColor
        forceLightPreviewInk -> Color.White
        isTransparent -> if (isNightOverride) unifiedContrast.secondaryForegroundColor else Color.White
        isNightOverride -> Color.White.copy(alpha = 0.88f)
        else -> targetPrimary.copy(alpha = 0.82f)
    }
    val targetMuted = when {
        ambientInkSet != null -> ambientInkSet.mutedColor
        forceLightPreviewInk -> Color.White
        isTransparent -> if (isNightOverride) targetPrimary.copy(alpha = 0.90f) else Color.White
        else -> targetPrimary.copy(alpha = 0.66f)
    }
    val targetDivider = when {
        ambientInkSet != null -> ambientInkSet.dividerColor
        forceLightPreviewInk -> Color.White.copy(alpha = 0.28f)
        isTransparent -> Color.White.copy(alpha = 0.36f)
        else -> targetPrimary.copy(alpha = 0.22f)
    }
    val targetIsLightInk = targetPrimary.luminance() > 0.45f
    val accentBgLuma = when {
        forceLightPreviewInk -> 0.18f
        isTransparent -> effectiveLuminance
        targetIsLightInk -> 0.16f
        else -> 0.82f
    }
    val targetAdaptiveAccent = remember(
        baseGlobalAccent,
        accentBgLuma,
        adaptive,
        forceLightPreviewInk,
    ) {
        resolveAdaptiveAccentColor(
            baseColor = if (forceLightPreviewInk) VeilLuminousSkyBlue else baseGlobalAccent,
            backgroundLuminance = accentBgLuma,
            adaptive = if (forceLightPreviewInk) AdaptiveContrastState(wallpaperLuminance = 0.18f) else adaptive,
        )
    }
    val targetAccentDropShadow = remember(accentBgLuma, isNightOverride) {
        resolveAdaptiveAccentDropShadowColor(
            backgroundLuminance = accentBgLuma,
            isNightOverrideActive = isNightOverride,
        )
    }

    val primaryColor by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = animSpec,
        label = "veil_widget_primary_ink",
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = animSpec,
        label = "veil_widget_secondary_ink",
    )
    val mutedColor by animateColorAsState(
        targetValue = targetMuted,
        animationSpec = animSpec,
        label = "veil_widget_muted_ink",
    )
    val dividerColor by animateColorAsState(
        targetValue = targetDivider,
        animationSpec = animSpec,
        label = "veil_widget_divider_ink",
    )
    val adaptiveAccentColor by animateColorAsState(
        targetValue = targetAdaptiveAccent,
        animationSpec = animSpec,
        label = "veil_widget_adaptive_accent",
    )
    val accentDropShadowColor by animateColorAsState(
        targetValue = targetAccentDropShadow,
        animationSpec = animSpec,
        label = "veil_widget_accent_shadow",
    )

    val isLightInk = primaryColor.luminance() > 0.45f
    val dropShadowBlurDp = WALLPAPER_TEXT_SHADOW_BLUR_RADIUS.dp
    val applyTransparentShadow = isTransparent
    val primaryTextShadow = if (applyTransparentShadow) WallpaperTextShadow else null
    val secondaryTextShadow = if (applyTransparentShadow) WallpaperTextShadow else null
    val mutedTextShadow = if (applyTransparentShadow) WallpaperTextShadow else null
    val accentTextShadow = resolveAdaptiveAccentTextShadow(
        accentColor = adaptiveAccentColor,
        backgroundLuminance = accentBgLuma,
        isNightOverrideActive = isNightOverride,
        density = density,
        isTransparent = applyTransparentShadow,
    )

    val iconDropShadowColor = Color.Black.copy(alpha = WALLPAPER_TEXT_SHADOW_ALPHA)
    // Full-color volumetric weather artwork (sun/clouds/snow) is luminous, so a soft dark drop shadow
    // keeps icons crisp over both dark/overcast and bright wallpapers.
    val weatherArtworkShadowColor = Color.Black.copy(alpha = WALLPAPER_TEXT_SHADOW_ALPHA)
    val dividerShadowColor = Color.Black.copy(alpha = 0.34f)

    return VeilWidgetAdaptiveTokens(
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        mutedColor = mutedColor,
        dividerColor = dividerColor,
        monochromeIconTint = primaryColor,
        adaptiveAccentColor = adaptiveAccentColor,
        precipAccentColor = adaptiveAccentColor,
        isLightInk = isLightInk,
        isTransparentBacked = applyTransparentShadow,
        isNightOverrideActive = isNightOverride,
        sampledWallpaperLuminance = accentBgLuma,
        primaryTextShadow = primaryTextShadow,
        secondaryTextShadow = secondaryTextShadow,
        mutedTextShadow = mutedTextShadow,
        accentTextShadow = accentTextShadow,
        iconDropShadowColor = iconDropShadowColor,
        accentDropShadowColor = accentDropShadowColor,
        weatherArtworkShadowColor = weatherArtworkShadowColor,
        dividerShadowColor = dividerShadowColor,
        dropShadowBlurDp = dropShadowBlurDp,
        accentDropShadowBlurDp = VEIL_ACCENT_SHADOW_BLUR_DP.dp,
    )
}

/**
 * Monochrome icon renderer for Veil widgets that automatically applies a subtle diffused drop
 * shadow (~4.5dp blur) whenever [dropShadowEnabled] is true (transparent / unbacked widgets).
 */
@Composable
fun VeilAdaptiveIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    iconSize: Dp,
    dropShadowEnabled: Boolean,
    shadowColor: Color,
    blurRadius: Dp = 4.5.dp,
    modifier: Modifier = Modifier,
) {
    val safeIconSize = iconSize.safePositive(minDp = 1.dp, maxDp = 240.dp)
    val safeBlurRadius = blurRadius.safePositive(minDp = 0.dp, maxDp = 32.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(safeIconSize),
    ) {
        if (dropShadowEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && safeBlurRadius > 0.dp) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                    tint = shadowColor,
                    modifier = Modifier
                        .size(safeIconSize)
                        .offset(y = 1.dp)
                        .blur(radius = safeBlurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                )
            } else {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                    tint = shadowColor.copy(alpha = (shadowColor.alpha * 0.55f).safeCoerceIn(0f, 1f)),
                    modifier = Modifier
                        .size(safeIconSize)
                        .offset(y = 1.dp),
                )
            }
        }
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(safeIconSize),
        )
    }
}

/**
 * Volumetric weather artwork renderer that automatically applies a soft diffused drop shadow
 * (~4.5–5dp blur) whenever [dropShadowEnabled] is true (transparent / unbacked widgets).
 */
@Composable
fun VeilShadowedWeatherArtwork(
    weatherCode: Int,
    isDay: Boolean,
    dropShadowEnabled: Boolean,
    shadowColor: Color,
    blurRadius: Dp = 5.dp,
    modifier: Modifier = Modifier,
) {
    val safeBlurRadius = blurRadius.safePositive(minDp = 0.dp, maxDp = 32.dp)
    val shadowPaint = remember(shadowColor) {
        Paint().apply {
            colorFilter = ColorFilter.tint(shadowColor, BlendMode.SrcIn)
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier,
    ) {
        if (dropShadowEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && safeBlurRadius > 0.dp) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(y = 1.5.dp)
                        .blur(radius = safeBlurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .drawWithContent {
                            if (!size.width.isFinite() || !size.height.isFinite() ||
                                size.width <= 0.5f || size.height <= 0.5f
                            ) {
                                return@drawWithContent
                            }
                            drawIntoCanvas { canvas ->
                                canvas.saveLayer(Rect(Offset.Zero, size), shadowPaint)
                                drawContent()
                                canvas.restore()
                            }
                        },
                ) {
                    VolumetricWeatherArtwork(
                        weatherCode = weatherCode,
                        isDay = isDay,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            if (!size.width.isFinite() || !size.height.isFinite() ||
                                size.minDimension <= 0.5f
                            ) {
                                return@drawBehind
                            }
                            val center = Offset(size.width * 0.5f, size.height * 0.54f)
                            val radius = (size.minDimension * 0.56f).coerceAtLeast(1f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        shadowColor.copy(alpha = (shadowColor.alpha * 0.65f).safeCoerceIn(0f, 1f)),
                                        shadowColor.copy(alpha = (shadowColor.alpha * 0.25f).safeCoerceIn(0f, 1f)),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = radius,
                                ),
                                radius = radius,
                                center = center,
                            )
                        },
                )
            }
        }
        VolumetricWeatherArtwork(
            weatherCode = weatherCode,
            isDay = isDay,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/**
 * Horizontal divider line with adaptive contrast and a soft diffused vertical shadow halo when
 * rendered in transparent / unbacked mode.
 */
@Composable
fun VeilAdaptiveDividerLine(
    color: Color,
    dropShadowEnabled: Boolean,
    shadowColor: Color,
    thickness: Dp = 0.75.dp,
    modifier: Modifier = Modifier,
) {
    val safeThickness = thickness.safePositive(minDp = 0.5.dp, maxDp = 16.dp)
    Box(
        modifier = modifier
            .height(safeThickness)
            .then(
                if (dropShadowEnabled) {
                    Modifier.drawBehind {
                        if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0.5f) {
                            return@drawBehind
                        }
                        val haloH = 4.5.dp.toPx().coerceAtLeast(1f)
                        val startY = -haloH * 0.35f
                        val endY = (size.height + haloH * 0.65f).coerceAtLeast(startY + 1f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, shadowColor, Color.Transparent),
                                startY = startY,
                                endY = endY,
                            ),
                            topLeft = Offset(0f, startY),
                            size = Size(size.width, (endY - startY).coerceAtLeast(1f)),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .background(color),
    )
}

/**
 * Shared stacked-widget page indicator bar using the global adaptive accent token for the active
 * pill and a subtle dark drop shadow backing so both active and inactive pills remain sharp over
 * bright skies, sunsets, clouds, and dark wallpapers.
 */
@Composable
fun VeilAdaptivePageIndicatorRow(
    pageCount: Int,
    currentPageIndex: Int,
    onSelectPage: (Int) -> Unit,
    boundsInScreen: Rect = Rect.Zero,
    modifier: Modifier = Modifier,
) {
    val safePageCount = pageCount.coerceAtLeast(0)
    if (safePageCount <= 0) return
    val accentAppearance = rememberAdaptiveAccentAppearance(boundsInScreen = boundsInScreen)
    val shadowColor = accentAppearance.dropShadowColor
    val inactiveColor = VeilSilver.copy(alpha = 0.52f)

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        repeat(safePageCount) { idx ->
            val active = idx == currentPageIndex
            val pillColor = if (active) accentAppearance.color else inactiveColor
            Box(
                modifier = Modifier
                    .height(5.dp)
                    .width(if (active) 18.dp else 5.dp)
                    .drawBehind {
                        if (!size.width.isFinite() || !size.height.isFinite() ||
                            size.width <= 0.5f || size.height <= 0.5f
                        ) {
                            return@drawBehind
                        }
                        val spread = 1.6.dp.toPx()
                        val offsetY = 1.dp.toPx()
                        val r = ((size.height + spread) * 0.5f).coerceAtLeast(0.5f)
                        drawRoundRect(
                            color = shadowColor.copy(alpha = (shadowColor.alpha * (if (active) 0.55f else 0.38f)).safeCoerceIn(0f, 1f)),
                            topLeft = Offset(-spread * 0.5f, offsetY - spread * 0.35f),
                            size = Size(size.width + spread, size.height + spread),
                            cornerRadius = CornerRadius(r, r),
                        )
                    }
                    .clip(CircleShape)
                    .background(pillColor)
                    .clickable { onSelectPage(idx) },
            )
        }
    }
}

/**
 * Computes a bidirectional proportional scale multiplier for Veil widgets.
 *
 * - When both width and height are bounded (e.g., an explicitly resized widget bounding box),
 *   computes `min(availableWidth / naturalContentWidth, availableHeight / naturalContentHeight)`
 *   clamped to a safe sanity range (`0.40f..3.0f`) so widgets expand proportionally when enlarged
 *   just as they shrink proportionally when constrained.
 * - When height is unbounded (default unresized placement), renders at natural `1.0f` sizing
 *   (respecting [userFontScale] / `globalFontScale`) and shrinks proportionally only if width
 *   is narrower than `naturalContentWidth`.
 */
internal fun Float.safeWidgetScale(
    default: Float = 1.0f,
    min: Float = 0.30f,
    max: Float = 3.0f,
): Float {
    val safeMin = min.takeIf { it.isFinite() && it > 0f } ?: 0.30f
    val safeMax = max.takeIf { it.isFinite() && it >= safeMin } ?: safeMin
    val safeValue = takeIf { it.isFinite() && it > 0f } ?: default
    return safeValue.safeCoerceIn(safeMin, safeMax)
}

internal fun Float.safePositiveDp(
    default: Float = 1f,
    min: Float = 0.5f,
    max: Float = 600f,
): Dp {
    val safeMin = min.takeIf { it.isFinite() && it >= 0f } ?: 0f
    val safeMax = max.takeIf { it.isFinite() && it >= safeMin } ?: safeMin
    val safeVal = takeIf { it.isFinite() && it >= 0f } ?: default
    return safeVal.safeCoerceIn(safeMin, safeMax).dp
}

internal fun Dp.safePositive(
    minDp: Dp = 1.dp,
    maxDp: Dp = 600.dp,
): Dp = value.safePositiveDp(default = minDp.value, min = minDp.value, max = maxDp.value)

internal fun Float.safePositiveSp(
    default: Float = 12f,
    min: Float = 6f,
    max: Float = 220f,
): TextUnit {
    val safeMin = min.takeIf { it.isFinite() && it > 0f } ?: 1f
    val safeMax = max.takeIf { it.isFinite() && it >= safeMin } ?: safeMin
    val safeVal = takeIf { it.isFinite() && it > 0f } ?: default
    return safeVal.safeCoerceIn(safeMin, safeMax).sp
}

internal fun TextUnit.safePositive(
    minSp: Float = 6f,
    maxSp: Float = 220f,
    fallbackSp: Float = 12f,
): TextUnit = if (isSpecified) {
    value.safePositiveSp(default = fallbackSp, min = minSp, max = maxSp)
} else {
    fallbackSp.safePositiveSp(default = minSp, min = minSp, max = maxSp)
}

fun computeResponsiveWidgetScale(
    maxWidth: Dp,
    maxHeight: Dp,
    hasBoundedHeight: Boolean,
    baselineWidthDp: Float,
    baselineHeightDp: Float,
    userFontScale: Float,
    minGeometryScale: Float = 0.40f,
    maxGeometryScale: Float = 3.0f,
    minFinalScale: Float = 0.40f,
    maxFinalScale: Float = 3.0f,
): Float {
    val safeUserScale = userFontScale.safeWidgetScale(default = 1.0f, min = 0.65f, max = 1.50f)
    val safeBaseW = baselineWidthDp.takeIf { it.isFinite() && it > 0f } ?: 200f
    val safeBaseH = baselineHeightDp.takeIf { it.isFinite() && it > 0f } ?: 120f
    val naturalContentWidthDp = (safeBaseW * safeUserScale).coerceAtLeast(1f)
    val naturalContentHeightDp = (safeBaseH * safeUserScale).coerceAtLeast(1f)

    val hasValidWidth = maxWidth.value.isFinite() && maxWidth.value > 0f
    val hasValidHeight = hasBoundedHeight && maxHeight.value.isFinite() && maxHeight.value > 0f

    val widthRatio = if (hasValidWidth) {
        (maxWidth.value / naturalContentWidthDp).takeIf { it.isFinite() && it > 0f } ?: 1f
    } else {
        1f
    }
    val heightRatio = if (hasValidHeight) {
        (maxHeight.value / naturalContentHeightDp).takeIf { it.isFinite() && it > 0f } ?: 1f
    } else {
        1f
    }

    val minScaleFloor = minGeometryScale.safeCoerceIn(0.30f, 3.0f)
    val maxScaleCeiling = maxGeometryScale.safeCoerceIn(minScaleFloor, 3.0f)
    val rawFitRatio = if (hasValidHeight) {
        minOf(widthRatio, heightRatio)
    } else {
        minOf(1f, widthRatio)
    }
    val fitRatio = rawFitRatio.safeCoerceIn(minScaleFloor, maxScaleCeiling)
    val safeMinFinal = minFinalScale.safeCoerceIn(0.30f, 3.0f)
    val safeMaxFinal = maxFinalScale.safeCoerceIn(safeMinFinal, 3.0f)
    return (safeUserScale * fitRatio).safeCoerceIn(safeMinFinal, safeMaxFinal)
}


