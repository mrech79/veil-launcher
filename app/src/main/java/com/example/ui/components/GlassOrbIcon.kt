package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.OrbIconStyle
import com.example.ui.theme.LocalVeilTheme

private val OrbDeepObsidian = Color(0xFF060912)
private val OrbGlassCore = Color(0xFF0C1220)

/**
 * Reusable glowing circular glass orb icon matching Veil Launcher's unified glass aesthetic:
 * - Soft radial outer glow halo (zero blur filters for smooth radial fan animations)
 * - Dark translucent radial-gradient glass interior tinted by the orb's accent hues
 * - Luminous gradient rim from [primaryColor] to [secondaryColor] with subtle glass specular arc
 * - Smooth spring scale-up (`1.12f`) and intensified colored rim/halo when [isSelected] is true
 *   (no flat white highlight ring)
 */
@Composable
fun GlassOrbIcon(
    icon: ImageVector,
    primaryColor: Color,
    secondaryColor: Color,
    size: Dp = 48.dp,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tintIcon: Boolean = false,
) {
    val veilTheme = LocalVeilTheme.current
    val motionSpec = veilTheme.motion.snappy.toAnimationSpec<Float>()

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.12f else 1f,
        animationSpec = motionSpec,
        label = "glass_orb_scale",
    )
    val selectionProgress by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = motionSpec,
        label = "glass_orb_selection",
    )

    val specularFactor = veilTheme.specularStrength.coerceIn(0.35f, 1.0f)
    val painter = rememberVectorPainter(image = icon)
    val iconColorFilter = if (tintIcon) {
        ColorFilter.tint(lerp(primaryColor, secondaryColor, 0.35f))
    } else {
        null
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val diameter = this.size.minDimension
                val radius = diameter / 2f
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val blendedAccent = lerp(primaryColor, secondaryColor, 0.45f)

                // 1. Lightweight multi-stop radial outer glow halo (no RenderEffect / blur filter)
                val outerGlowRadius = radius * (1.42f + 0.24f * selectionProgress)
                val outerGlowAlpha = 0.24f + 0.26f * selectionProgress
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to primaryColor.copy(alpha = outerGlowAlpha * 0.90f),
                        0.52f to blendedAccent.copy(alpha = outerGlowAlpha * 0.62f),
                        0.76f to secondaryColor.copy(alpha = outerGlowAlpha * 0.26f),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = outerGlowRadius,
                    ),
                    radius = outerGlowRadius,
                    center = center,
                )

                val innerHaloRadius = radius * (1.16f + 0.14f * selectionProgress)
                val innerHaloAlpha = 0.32f + 0.34f * selectionProgress
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.68f to blendedAccent.copy(alpha = innerHaloAlpha * 0.45f),
                        0.84f to primaryColor.copy(alpha = innerHaloAlpha),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = innerHaloRadius,
                    ),
                    radius = innerHaloRadius,
                    center = center,
                )

                // 2. Dark translucent radial-gradient glass interior
                val topLeftLight = Offset(center.x - radius * 0.26f, center.y - radius * 0.30f)
                val bottomRightBounce = Offset(center.x + radius * 0.34f, center.y + radius * 0.36f)
                val interiorUpperTint = lerp(OrbGlassCore, primaryColor, 0.26f + 0.14f * selectionProgress)
                val interiorMidTint = lerp(OrbGlassCore, blendedAccent, 0.14f + 0.10f * selectionProgress)
                val interiorEdgeTint = lerp(OrbDeepObsidian, secondaryColor, 0.16f + 0.12f * selectionProgress)

                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to interiorUpperTint.copy(alpha = 0.84f),
                        0.52f to interiorMidTint.copy(alpha = 0.88f),
                        0.88f to interiorEdgeTint.copy(alpha = 0.90f),
                        1.0f to interiorEdgeTint.copy(alpha = 0.94f),
                        center = topLeftLight,
                        radius = radius * 1.48f,
                    ),
                    radius = radius,
                    center = center,
                )

                // Secondary colored subsurface glow inside the lower-right glass curve
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to secondaryColor.copy(alpha = 0.22f + 0.18f * selectionProgress),
                        0.65f to primaryColor.copy(alpha = 0.08f + 0.08f * selectionProgress),
                        1.0f to Color.Transparent,
                        center = bottomRightBounce,
                        radius = radius * 0.95f,
                    ),
                    radius = radius,
                    center = center,
                )

                // Soft central backlight behind the vector icon so it pops inside dark glass
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to primaryColor.copy(alpha = 0.22f + 0.18f * selectionProgress),
                        0.58f to secondaryColor.copy(alpha = 0.08f + 0.08f * selectionProgress),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = radius * 0.72f,
                    ),
                    radius = radius * 0.72f,
                    center = center,
                )

                // 3. Soft inner rim refraction ring
                val rimStrokeWidth = (diameter * (0.046f + 0.024f * selectionProgress))
                    .coerceAtLeast(1.5f)
                val rimTopLeft = Offset(center.x - radius, center.y - radius)
                val rimBottomRight = Offset(center.x + radius, center.y + radius)

                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.28f + 0.20f * selectionProgress),
                            secondaryColor.copy(alpha = 0.22f + 0.18f * selectionProgress),
                        ),
                        start = rimTopLeft,
                        end = rimBottomRight,
                    ),
                    radius = (radius - rimStrokeWidth * 1.15f).coerceAtLeast(1f),
                    center = center,
                    style = Stroke(width = rimStrokeWidth * 1.6f),
                )

                // 4. Luminous colored border rim (intensifies own colors on selection; never flat white)
                val brightPrimary = lerp(primaryColor, Color.White, 0.08f + 0.16f * selectionProgress)
                val brightMid = lerp(blendedAccent, Color.White, 0.04f + 0.12f * selectionProgress)
                val brightSecondary = lerp(secondaryColor, Color.White, 0.06f + 0.14f * selectionProgress)
                val rimAlpha = 0.88f + 0.12f * selectionProgress

                drawCircle(
                    brush = Brush.linearGradient(
                        0.0f to brightPrimary.copy(alpha = rimAlpha),
                        0.52f to brightMid.copy(alpha = rimAlpha * 0.96f),
                        1.0f to brightSecondary.copy(alpha = rimAlpha),
                        start = rimTopLeft,
                        end = rimBottomRight,
                    ),
                    radius = (radius - rimStrokeWidth * 0.5f).coerceAtLeast(1f),
                    center = center,
                    style = Stroke(width = rimStrokeWidth),
                )

                // 5. Delicate top glass specular crescent for spherical depth
                val specularInset = rimStrokeWidth * 1.1f
                val specularDiameter = (diameter - specularInset * 2f).coerceAtLeast(2f)
                val specularAlpha = (0.24f * specularFactor).coerceIn(0.08f, 0.28f)
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = specularAlpha),
                            primaryColor.copy(alpha = specularAlpha * 0.35f),
                            Color.Transparent,
                        ),
                        startY = center.y - radius + specularInset,
                        endY = center.y - radius * 0.18f,
                    ),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(center.x - specularDiameter / 2f, center.y - specularDiameter / 2f),
                    size = Size(specularDiameter, specularDiameter),
                    style = Stroke(
                        width = (diameter * 0.022f).coerceAtLeast(1f),
                        cap = StrokeCap.Round,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(0.60f),
            contentScale = ContentScale.Fit,
            colorFilter = iconColorFilter,
        )
    }
}

/**
 * Convenience overload consuming an [OrbIconStyle] resolved by `OrbCategoryIconMapper`.
 */
@Composable
fun GlassOrbIcon(
    style: OrbIconStyle,
    size: Dp = 48.dp,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier,
    contentDescription: String? = style.contentDescription.ifBlank { null },
    tintIcon: Boolean = false,
) {
    GlassOrbIcon(
        icon = style.icon,
        primaryColor = style.primaryColor,
        secondaryColor = style.secondaryColor,
        size = size,
        isSelected = isSelected,
        modifier = modifier,
        contentDescription = contentDescription,
        tintIcon = tintIcon,
    )
}
