package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

private const val MAX_SUBTLE_BLUR_DP = 14f
private const val MAX_ELEVATED_BLUR_DP = 22f
private const val MAX_OVERLAY_BLUR_DP = 28f

private const val EXTREME_BRIGHT_WALLPAPER_LUMA = 0.72f
private const val EXTREME_DARK_WALLPAPER_LUMA = 0.14f

/**
 * Returns the tier-matched [RoundedCornerShape] derived from [VeilShapeSpec].
 */
fun VeilShapeSpec.shapeForTier(tier: VeilSurfaceTier): RoundedCornerShape {
    val radiusDp = when (tier) {
        VeilSurfaceTier.SUBTLE -> smallCornerDp
        VeilSurfaceTier.ELEVATED -> mediumCornerDp
        VeilSurfaceTier.OVERLAY -> largeCornerDp
    }.coerceAtLeast(0f)
    return RoundedCornerShape(radiusDp.dp)
}

/**
 * Caps blur radius cleanly by [VeilSurfaceTier] to keep surface rendering fast and free of
 * stacked heavy live `RenderEffect` passes.
 */
fun resolveSafeBlurRadiusDp(
    tier: VeilSurfaceTier,
    requestedBlurDp: Float,
): Float {
    val cap = when (tier) {
        VeilSurfaceTier.SUBTLE -> MAX_SUBTLE_BLUR_DP
        VeilSurfaceTier.ELEVATED -> MAX_ELEVATED_BLUR_DP
        VeilSurfaceTier.OVERLAY -> MAX_OVERLAY_BLUR_DP
    }
    return requestedBlurDp.coerceIn(0f, cap)
}

/**
 * Resolved optical colors, scrims, and dual-tone specular border tokens for a single
 * [VeilSurfaceTier] rendered via [Modifier.veilSurface].
 */
@Immutable
data class VeilResolvedSurfaceVisuals(
    val spec: VeilSurfaceSpec,
    val safeBlurRadiusDp: Float,
    val baseColor: Color,
    val sheenTopColor: Color,
    val sheenBottomColor: Color,
    val causticHighlightColor: Color,
    val scrimColor: Color,
    val borderHighlightColor: Color,
    val borderShadowColor: Color,
    val effectiveContentColor: Color,
)

/**
 * Returns the composited container fill color matching [Modifier.veilSurface] for Material
 * containers such as [androidx.compose.material3.DropdownMenu] that accept a single container color.
 */
fun VeilResolvedSurfaceVisuals.effectiveContainerColor(): Color =
    if (scrimColor.alpha > 0.001f) scrimColor.compositeOver(baseColor) else baseColor

/**
 * Returns a dual-tone specular [BorderStroke] matching [Modifier.veilSurface] so menu edges remain
 * crisp on both bright Ambient/Light glass and dark/smoked glass.
 */
fun VeilResolvedSurfaceVisuals.toMenuBorderStroke(): BorderStroke {
    val midHighlight = borderHighlightColor.copy(
        alpha = (borderHighlightColor.alpha * 0.35f).coerceIn(0f, 1f),
    )
    return BorderStroke(
        width = spec.borderWidthDp.dp.coerceAtLeast(1.dp),
        brush = Brush.linearGradient(
            colors = listOf(
                borderHighlightColor,
                midHighlight,
                borderShadowColor,
            ),
        ),
    )
}

/**
 * Estimates the composite luminance of this glass surface over [wallpaperLuminance].
 */
fun VeilResolvedSurfaceVisuals.effectiveSurfaceLuminance(wallpaperLuminance: Float): Float {
    val bgLuma = wallpaperLuminance.coerceIn(0f, 1f)
    val baseLuma = bgLuma + (baseColor.luminance() - bgLuma) * baseColor.alpha
    return if (scrimColor.alpha > 0.001f) {
        baseLuma + (scrimColor.luminance() - baseLuma) * scrimColor.alpha
    } else {
        baseLuma
    }.coerceIn(0f, 1f)
}

/**
 * Returns true when this resolved surface renders light glass requiring dark ink and deepened
 * accent/destructive icons.
 */
fun VeilResolvedSurfaceVisuals.isLightGlassSurface(isAdaptiveNightActive: Boolean): Boolean =
    !isAdaptiveNightActive && effectiveContentColor.luminance() < 0.45f

/**
 * Resolves an accent or semantic tint (such as leading menu icons or destructive labels) so it
 * remains legible on both bright Ambient/Light glass and dark/night glass.
 */
fun resolveMenuAdaptiveTint(
    baseColor: Color,
    visuals: VeilResolvedSurfaceVisuals,
    adaptive: AdaptiveContrastState,
): Color {
    val isLightSurface = visuals.isLightGlassSurface(adaptive.isOverrideActive)
    val surfaceLuma = visuals.effectiveSurfaceLuminance(adaptive.wallpaperLuminance)
    val effectiveBgLuma = if (isLightSurface) {
        maxOf(surfaceLuma, adaptive.luminanceThreshold)
    } else {
        surfaceLuma
    }
    return resolveAdaptiveColor(
        baseColor = baseColor,
        backgroundLuminance = effectiveBgLuma,
        adaptive = adaptive,
        allowLightSurfaceDeepening = isLightSurface,
        rescueDarkOnDarkSurface = !isLightSurface,
    )
}

/**
 * Computes optical fill, glass-mode sheen, dual-tone specular border, and readable contrast scrim
 * for [theme] at [tier] under [wallpaperLuminance] and [isAdaptiveNightActive].
 */
fun resolveVeilSurfaceVisuals(
    theme: VeilThemeSpec,
    tier: VeilSurfaceTier,
    componentKey: String? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
): VeilResolvedSurfaceVisuals {
    val luma = wallpaperLuminance.coerceIn(0f, 1f)
    val spec = resolveEffectiveSurfaceSpec(
        theme = theme,
        tier = tier,
        componentKey = componentKey,
        wallpaperLuminance = luma,
        isAdaptiveNightActive = isAdaptiveNightActive,
    )
    val safeBlurDp = resolveSafeBlurRadiusDp(tier = tier, requestedBlurDp = spec.blurRadiusDp)

    val rawSurfaceBase = Color(theme.surfaceBaseArgb.toInt()).copy(alpha = 1f)
    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val secondaryAccent = Color(theme.secondaryAccentArgb.toInt()).copy(alpha = 1f)
    val onSurface = Color(theme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val specular = theme.specularStrength.coerceIn(0f, 1f)
    val blurDiffusionFactor = (safeBlurDp / MAX_OVERLAY_BLUR_DP).coerceIn(0f, 1f)

    val tintedBase: Color
    val effectiveOpacity: Float
    val sheenTop: Color
    val sheenBottom: Color
    val causticHighlight: Color

    when (theme.glassMode) {
        VeilGlassMode.FROSTED -> {
            tintedBase = lerp(rawSurfaceBase, primaryAccent, (spec.tintStrength * 0.42f).coerceIn(0f, 0.45f))
            effectiveOpacity = spec.opacity.coerceIn(0.08f, 0.94f)
            val topAlpha = (0.06f + specular * 0.09f + blurDiffusionFactor * 0.04f).coerceIn(0f, 0.22f)
            sheenTop = Color.White.copy(alpha = topAlpha)
            sheenBottom = Color.Black.copy(alpha = (0.06f * spec.shadowAlpha).coerceIn(0f, 0.14f))
            causticHighlight = Color.Transparent
        }

        VeilGlassMode.CLEAR -> {
            tintedBase = lerp(rawSurfaceBase, primaryAccent, (spec.tintStrength * 0.30f).coerceIn(0f, 0.30f))
            effectiveOpacity = spec.opacity.coerceIn(0.06f, 0.72f)
            val topAlpha = (0.09f + specular * 0.12f).coerceIn(0f, 0.26f)
            sheenTop = lerp(Color.White, secondaryAccent, 0.22f).copy(alpha = topAlpha)
            sheenBottom = secondaryAccent.copy(alpha = (0.04f + specular * 0.05f).coerceIn(0f, 0.12f))
            causticHighlight = Color.White.copy(alpha = (0.10f * specular).coerceIn(0f, 0.16f))
        }

        VeilGlassMode.TINTED -> {
            val washRatio = spec.tintStrength.coerceIn(0.18f, 0.65f)
            tintedBase = lerp(rawSurfaceBase, primaryAccent, washRatio)
            effectiveOpacity = spec.opacity.coerceIn(0.12f, 0.94f)
            sheenTop = lerp(Color.White, primaryAccent, 0.35f)
                .copy(alpha = (0.07f + specular * 0.09f).coerceIn(0f, 0.22f))
            sheenBottom = secondaryAccent.copy(alpha = (0.06f + washRatio * 0.08f).coerceIn(0f, 0.18f))
            causticHighlight = Color.Transparent
        }

        VeilGlassMode.LIQUID -> {
            tintedBase = lerp(rawSurfaceBase, primaryAccent, (spec.tintStrength * 0.48f).coerceIn(0f, 0.50f))
            effectiveOpacity = spec.opacity.coerceIn(0.10f, 0.90f)
            val curvature = theme.shape.domeCurvature.coerceIn(0.2f, 1f)
            val topAlpha = (0.10f + specular * curvature * 0.16f).coerceIn(0f, 0.30f)
            sheenTop = lerp(Color.White, secondaryAccent, 0.18f).copy(alpha = topAlpha)
            sheenBottom = lerp(primaryAccent, secondaryAccent, 0.5f)
                .copy(alpha = (0.05f + specular * 0.08f).coerceIn(0f, 0.16f))
            causticHighlight = Color.White.copy(alpha = (0.14f * specular * curvature).coerceIn(0f, 0.22f))
        }

        VeilGlassMode.SMOKED -> {
            val obsidianAnchor = Color(0xFF07090E)
            val smokedAnchor = lerp(rawSurfaceBase, obsidianAnchor, 0.55f)
            tintedBase = lerp(smokedAnchor, primaryAccent, (spec.tintStrength * 0.28f).coerceIn(0f, 0.28f))
            effectiveOpacity = spec.opacity.coerceIn(0.24f, 0.95f)
            sheenTop = lerp(Color.White, primaryAccent, 0.25f)
                .copy(alpha = (0.04f + specular * 0.06f).coerceIn(0f, 0.14f))
            sheenBottom = Color.Black.copy(alpha = (0.10f + spec.shadowAlpha * 0.10f).coerceIn(0f, 0.24f))
            causticHighlight = Color.Transparent
        }

        VeilGlassMode.AMBIENT -> {
            tintedBase = lerp(rawSurfaceBase, primaryAccent, (spec.tintStrength * 0.52f).coerceIn(0f, 0.55f))
            effectiveOpacity = spec.opacity.coerceIn(0.10f, 0.94f)
            val isLightBase = tintedBase.luminance() >= 0.50f
            sheenTop = if (isLightBase) {
                Color.White.copy(alpha = (0.14f + specular * 0.10f).coerceIn(0f, 0.28f))
            } else {
                lerp(Color.White, primaryAccent, 0.20f)
                    .copy(alpha = (0.08f + specular * 0.10f).coerceIn(0f, 0.22f))
            }
            sheenBottom = if (isLightBase) {
                Color(0xFF0F172A).copy(alpha = 0.06f)
            } else {
                secondaryAccent.copy(alpha = 0.06f)
            }
            causticHighlight = Color.Transparent
        }
    }

    val onSurfaceIsLight = onSurface.luminance() >= 0.45f
    val isExtremeBright = luma >= EXTREME_BRIGHT_WALLPAPER_LUMA
    val isExtremeDark = luma <= EXTREME_DARK_WALLPAPER_LUMA
    val surfaceTooTransparent = effectiveOpacity < 0.52f

    var scrimColor = Color.Transparent
    var resolvedContentColor = onSurface

    when {
        isAdaptiveNightActive -> {
            // Ensure readable contrast under Bedtime / low-brightness OLED viewing.
            if (onSurfaceIsLight) {
                val neededAlpha = (0.24f + (0.58f - effectiveOpacity).coerceAtLeast(0f) * 0.65f)
                    .coerceIn(0.20f, 0.58f)
                scrimColor = Color(0xFF080B12).copy(alpha = neededAlpha)
                resolvedContentColor = lerp(onSurface, AdaptiveNightSoftWhite, 0.35f)
            } else {
                val neededAlpha = (0.28f + (0.60f - effectiveOpacity).coerceAtLeast(0f) * 0.60f)
                    .coerceIn(0.24f, 0.62f)
                scrimColor = Color(0xFF080B12).copy(alpha = neededAlpha)
                resolvedContentColor = AdaptiveNightSoftWhite
            }
        }

        isExtremeBright && onSurfaceIsLight && surfaceTooTransparent -> {
            // Bright snow/sky wallpaper behind light foreground text: enforce dark contrast scrim.
            val brightSeverity = ((luma - EXTREME_BRIGHT_WALLPAPER_LUMA) / (1f - EXTREME_BRIGHT_WALLPAPER_LUMA))
                .coerceIn(0f, 1f)
            val scrimAlpha = (0.22f + brightSeverity * 0.16f + (0.52f - effectiveOpacity) * 0.48f)
                .coerceIn(0.20f, 0.52f)
            scrimColor = Color(0xFF0B111C).copy(alpha = scrimAlpha)
        }

        isExtremeDark && !onSurfaceIsLight && surfaceTooTransparent -> {
            // Pitch-dark wallpaper behind dark foreground text: enforce soft frosted light scrim.
            val darkSeverity = ((EXTREME_DARK_WALLPAPER_LUMA - luma) / EXTREME_DARK_WALLPAPER_LUMA)
                .coerceIn(0f, 1f)
            val scrimAlpha = (0.24f + darkSeverity * 0.16f + (0.52f - effectiveOpacity) * 0.50f)
                .coerceIn(0.22f, 0.54f)
            scrimColor = Color(0xFFF3F6FB).copy(alpha = scrimAlpha)
        }
    }

    val accentEdgeMix = when (theme.glassMode) {
        VeilGlassMode.TINTED, VeilGlassMode.LIQUID -> 0.28f
        VeilGlassMode.AMBIENT -> 0.22f
        else -> 0.12f
    }
    val highlightAlpha = (spec.borderHighlightAlpha + if (isExtremeDark) 0.06f else 0f)
        .coerceIn(0f, 1f)
    val shadowAlpha = (spec.borderShadowAlpha + if (isExtremeBright) 0.10f else 0f)
        .coerceIn(0f, 1f)

    val borderHighlightColor = lerp(Color.White, primaryAccent, accentEdgeMix).copy(alpha = highlightAlpha)
    val borderShadowColor = Color(0xFF06080E).copy(alpha = shadowAlpha)

    return VeilResolvedSurfaceVisuals(
        spec = spec,
        safeBlurRadiusDp = safeBlurDp,
        baseColor = tintedBase.copy(alpha = effectiveOpacity),
        sheenTopColor = sheenTop,
        sheenBottomColor = sheenBottom,
        causticHighlightColor = causticHighlight,
        scrimColor = scrimColor,
        borderHighlightColor = borderHighlightColor,
        borderShadowColor = borderShadowColor,
        effectiveContentColor = resolvedContentColor,
    )
}

/**
 * Reusable Master Theme glass surface modifier powered by [LocalVeilTheme].
 *
 * Resolves [VeilSurfaceSpec] via [resolveEffectiveSurfaceSpec], applies glass-mode-aware translucent
 * fills, caps blur cleanly by [VeilSurfaceTier], enforces readable scrims under adaptive night or
 * extreme wallpaper luminance, and renders a crisp dual-tone specular border.
 */
@Composable
fun Modifier.veilSurface(
    tier: VeilSurfaceTier,
    componentKey: String? = null,
    shape: Shape? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
): Modifier {
    val theme = LocalVeilTheme.current
    val resolvedShape = remember(shape, theme.shape, tier) {
        shape ?: theme.shape.shapeForTier(tier)
    }
    val visuals = remember(theme, tier, componentKey, wallpaperLuminance, isAdaptiveNightActive) {
        resolveVeilSurfaceVisuals(
            theme = theme,
            tier = tier,
            componentKey = componentKey,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
    }

    return this
        .clip(resolvedShape)
        .drawWithCache {
            val outline = resolvedShape.createOutline(size, layoutDirection, this)
            val borderStrokePx = (visuals.spec.borderWidthDp.dp.toPx()).coerceAtLeast(0f)
            val sheenBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to visuals.sheenTopColor,
                    0.48f to Color.Transparent,
                    1.0f to visuals.sheenBottomColor,
                ),
            )
            val causticBrush = if (visuals.causticHighlightColor.alpha > 0.001f) {
                Brush.linearGradient(
                    colors = listOf(
                        visuals.causticHighlightColor,
                        Color.Transparent,
                        visuals.causticHighlightColor.copy(alpha = visuals.causticHighlightColor.alpha * 0.45f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height * 0.65f),
                )
            } else {
                null
            }
            val midHighlight = visuals.borderHighlightColor.copy(
                alpha = (visuals.borderHighlightColor.alpha * 0.35f).coerceIn(0f, 1f),
            )
            val borderBrush = Brush.linearGradient(
                colors = listOf(
                    visuals.borderHighlightColor,
                    midHighlight,
                    visuals.borderShadowColor,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )

            onDrawWithContent {
                drawOutline(outline = outline, color = visuals.baseColor)
                drawOutline(outline = outline, brush = sheenBrush)
                if (causticBrush != null) {
                    drawOutline(outline = outline, brush = causticBrush)
                }
                if (visuals.scrimColor.alpha > 0.001f) {
                    drawOutline(outline = outline, color = visuals.scrimColor)
                }
                drawContent()
                if (borderStrokePx > 0.1f) {
                    // Draw stroke along the clipped outline so the inner half forms a sharp dual-tone rim.
                    drawOutline(
                        outline = outline,
                        brush = borderBrush,
                        style = Stroke(width = borderStrokePx * 2f),
                    )
                }
            }
        }
}
