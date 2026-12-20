package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ADAPTIVE_CONTRAST_ANIMATION_MS
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.rememberAnimatedUnifiedAdaptiveContrast
import com.example.ui.theme.resolveSmartDesktopTextShadow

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
    val precipAccentColor: Color,
    val isLightInk: Boolean,
    val isTransparentBacked: Boolean,
    val isNightOverrideActive: Boolean,
    val primaryTextShadow: Shadow?,
    val secondaryTextShadow: Shadow?,
    val mutedTextShadow: Shadow?,
    val iconDropShadowColor: Color,
    val weatherArtworkShadowColor: Color,
    val dividerShadowColor: Color,
    val dropShadowBlurDp: Dp,
)

/**
 * Single shared adaptive contrast & drop-shadow resolver for all Veil widgets.
 *
 * - Driven by wallpaper region luminance, screen brightness, and Bedtime Mode via
 *   [rememberAnimatedUnifiedAdaptiveContrast].
 * - Dark, dim, or overcast skies (sRGB luma <= 0.72) and Bedtime / low-brightness states always
 *   resolve to crisp white foreground ink; only genuinely bright wallpapers switch to dark charcoal.
 * - Whenever [isTransparent] is true (Transparent background mode or an unbacked widget floating
 *   directly over the wallpaper), automatically supplies a subtle diffused drop shadow (~4.5–5dp
 *   blur) for all text, dividers, monochrome icons, and full-color weather artwork.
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
    val unifiedContrast = rememberAnimatedUnifiedAdaptiveContrast(
        boundsInScreen = boundsInScreen,
        adaptive = adaptive,
    )
    val isNightOverride = adaptive.isOverrideActive && !forceLightPreviewInk
    val animSpec = tween<Color>(durationMillis = ADAPTIVE_CONTRAST_ANIMATION_MS)

    val targetPrimary = when {
        forceLightPreviewInk -> Color(0xFFF6F9FE)
        isTransparent -> unifiedContrast.foregroundColor
        isNightOverride -> Color.White
        else -> cardContentColor ?: Color(0xFFF6F9FE)
    }
    val targetSecondary = when {
        forceLightPreviewInk -> Color(0xFFD8E4F2)
        isTransparent -> unifiedContrast.secondaryForegroundColor
        isNightOverride -> Color.White.copy(alpha = 0.88f)
        else -> targetPrimary.copy(alpha = 0.82f)
    }
    val targetMuted = when {
        forceLightPreviewInk -> Color(0xFFF6F9FE).copy(alpha = 0.72f)
        isTransparent -> targetPrimary.copy(alpha = 0.78f)
        else -> targetPrimary.copy(alpha = 0.66f)
    }
    val targetDivider = when {
        forceLightPreviewInk -> Color(0xFFF6F9FE).copy(alpha = 0.24f)
        isTransparent -> targetPrimary.copy(alpha = 0.36f)
        else -> targetPrimary.copy(alpha = 0.22f)
    }
    val targetIsLightInk = targetPrimary.luminance() > 0.45f
    val targetPrecipAccent = when {
        forceLightPreviewInk -> Color(0xFF7FD0FF)
        isNightOverride -> Color(0xFF7FD0FF)
        targetIsLightInk -> Color(0xFF7FD0FF)
        else -> Color(0xFF0369A1)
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
    val precipAccentColor by animateColorAsState(
        targetValue = targetPrecipAccent,
        animationSpec = animSpec,
        label = "veil_widget_precip_accent",
    )

    val isLightInk = primaryColor.luminance() > 0.45f
    val dropShadowBlurDp = 5.dp
    val shadowBlurPx = with(density) { dropShadowBlurDp.toPx() }
    val mutedShadowBlurPx = with(density) { 4.5.dp.toPx() }
    val shadowOffsetYPx = with(density) { (if (isLightInk) 1.5f else 1.0f).dp.toPx() }
    val textShadowBase = if (isLightInk) Color.Black else Color.White

    val applyTransparentShadow = isTransparent
    val primaryTextShadow = if (applyTransparentShadow) {
        Shadow(
            color = textShadowBase.copy(alpha = if (isLightInk) 0.70f else 0.64f),
            offset = Offset(0f, shadowOffsetYPx),
            blurRadius = shadowBlurPx,
        )
    } else {
        resolveSmartDesktopTextShadow(primaryColor)
    }
    val secondaryTextShadow = if (applyTransparentShadow) {
        Shadow(
            color = textShadowBase.copy(alpha = if (isLightInk) 0.64f else 0.58f),
            offset = Offset(0f, shadowOffsetYPx),
            blurRadius = shadowBlurPx,
        )
    } else {
        resolveSmartDesktopTextShadow(secondaryColor)
    }
    val mutedTextShadow = if (applyTransparentShadow) {
        Shadow(
            color = textShadowBase.copy(alpha = if (isLightInk) 0.58f else 0.52f),
            offset = Offset(0f, shadowOffsetYPx),
            blurRadius = mutedShadowBlurPx,
        )
    } else {
        resolveSmartDesktopTextShadow(mutedColor)
    }

    val iconDropShadowColor = textShadowBase.copy(alpha = if (isLightInk) 0.64f else 0.58f)
    // Full-color volumetric weather artwork (sun/clouds/snow) is luminous, so a soft dark drop shadow
    // keeps icons crisp over both dark/overcast and bright wallpapers.
    val weatherArtworkShadowColor = Color.Black.copy(alpha = if (isLightInk) 0.58f else 0.36f)
    val dividerShadowColor = textShadowBase.copy(alpha = if (isLightInk) 0.34f else 0.30f)

    return VeilWidgetAdaptiveTokens(
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        mutedColor = mutedColor,
        dividerColor = dividerColor,
        monochromeIconTint = primaryColor,
        precipAccentColor = precipAccentColor,
        isLightInk = isLightInk,
        isTransparentBacked = applyTransparentShadow,
        isNightOverrideActive = isNightOverride,
        primaryTextShadow = primaryTextShadow,
        secondaryTextShadow = secondaryTextShadow,
        mutedTextShadow = mutedTextShadow,
        iconDropShadowColor = iconDropShadowColor,
        weatherArtworkShadowColor = weatherArtworkShadowColor,
        dividerShadowColor = dividerShadowColor,
        dropShadowBlurDp = dropShadowBlurDp,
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
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(iconSize),
    ) {
        if (dropShadowEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                    tint = shadowColor,
                    modifier = Modifier
                        .size(iconSize)
                        .offset(y = 1.dp)
                        .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                )
            } else {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                    tint = shadowColor.copy(alpha = (shadowColor.alpha * 0.55f).coerceIn(0f, 1f)),
                    modifier = Modifier
                        .size(iconSize)
                        .offset(y = 1.dp),
                )
            }
        }
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(y = 1.5.dp)
                        .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .drawWithContent {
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
                            val center = Offset(size.width * 0.5f, size.height * 0.54f)
                            val radius = size.minDimension * 0.56f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        shadowColor.copy(alpha = (shadowColor.alpha * 0.65f).coerceIn(0f, 1f)),
                                        shadowColor.copy(alpha = (shadowColor.alpha * 0.25f).coerceIn(0f, 1f)),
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
    Box(
        modifier = modifier
            .height(thickness)
            .then(
                if (dropShadowEnabled) {
                    Modifier.drawBehind {
                        val haloH = 4.5.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, shadowColor, Color.Transparent),
                                startY = -haloH * 0.35f,
                                endY = size.height + haloH * 0.65f,
                            ),
                            topLeft = Offset(0f, -haloH * 0.35f),
                            size = size.copy(height = size.height + haloH),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .background(color),
    )
}
