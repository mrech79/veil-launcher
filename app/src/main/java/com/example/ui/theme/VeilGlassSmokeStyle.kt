package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Strict Notification Orange Palette (#FF7A00–#FF9E2C luminous amber with deep shadows)
// Reserved EXCLUSIVELY for active notification states.
val VeilNotificationOrangeCore = Color(0xFFFF7A00)
val VeilNotificationAmberHighlight = Color(0xFFFF9E2C)
val VeilNotificationAmberGlow = Color(0xFFFFC875)
val VeilNotificationOrangeDeep = Color(0xFFC24600)
val VeilNotificationOrangeShadow = Color(0xFF3E1200)

// Neutral white mystic smoke tokens for the clear idle Veil Orb
val VeilOrbWhiteSmokeHighlight = Color(0xFFFFFFFF)
val VeilOrbWhiteSmokeCore = Color(0xFFF2F6FC)
val VeilOrbWhiteSmokeMid = Color(0xFFDCE6F4)
val VeilOrbWhiteSmokeDeep = Color(0xFF9FB2CA)
val VeilOrbWhiteSmokeShadow = Color(0xFF5D708A)

// Blue mystic smoke & glass tint tokens for the reusable mini Quick Search orb
val VeilMiniOrbBlueSmokeCore = Color(0xFF4BA3FF)
val VeilMiniOrbBlueGlassTint = Color(0xFF1F6FE5)
val VeilMiniOrbBlueSmokeHighlight = Color(0xFFB5E0FF)
val VeilMiniOrbBlueSmokeDeep = Color(0xFF1554B8)
val VeilMiniOrbBlueSmokeShadow = Color(0xFF061E4F)

/**
 * Root composition local driven by [com.example.model.LauncherPreferences.glassBoxEffectEnabled].
 */
val LocalGlassBoxEffectEnabled = compositionLocalOf { true }

/**
 * Shared genie transition timing constants tuned to the reference video.
 */
object VeilGenieAnimationSpecs {
    const val OPEN_DURATION_MS = 420
    const val CLOSE_DURATION_MS = 380
    val OpenEasing = CubicBezierEasing(0.18f, 0.88f, 0.28f, 1.0f)
    val CloseEasing = CubicBezierEasing(0.42f, 0.0f, 0.84f, 0.45f)
}

/**
 * Optical color tokens for the global frosted glassy mystic-smoke surface material.
 * Strictly separates notification orange from standard theme/dynamic wallpaper colors.
 */
@Immutable
data class VeilGlassSmokePalette(
    val isNotificationOrange: Boolean,
    val smokeHighlight: Color,
    val smokeCore: Color,
    val smokeDeep: Color,
    val smokeShadow: Color,
    val shellFill: Color,
    val readingScrim: Color,
    val rimBright: Color,
    val rimMid: Color,
    val rimShadow: Color,
    val outerGlow: Color,
    val bevelSpecular: Color,
    val effectiveContentColor: Color,
)

/**
 * Resolves the unified glassy mystic-smoke palette.
 * - When [isNotificationOrange] is true, uses luminous amber #FF7A00–#FF9E2C with deep shadows.
 * - When [isNotificationOrange] is false, strictly tints from [theme] & [wallpaperTint] (never orange).
 */
fun resolveVeilGlassSmokePalette(
    isNotificationOrange: Boolean,
    theme: VeilThemeSpec,
    wallpaperTint: Color,
    isAdaptiveNightActive: Boolean = false,
): VeilGlassSmokePalette {
    val surfaceBase = Color(theme.surfaceBaseArgb.toInt()).copy(alpha = 1f)
    val onSurface = Color(theme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val preferDarkShell = isNotificationOrange || isAdaptiveNightActive || surfaceBase.luminance() < 0.48f

    return if (isNotificationOrange) {
        // Light translucent warm amber glass (~16% alpha) so internal luminous smoke reads clearly
        val shell = lerp(VeilNotificationOrangeCore, Color(0xFF3A1A04), 0.24f)
            .copy(alpha = if (isAdaptiveNightActive) 0.22f else 0.16f)
        VeilGlassSmokePalette(
            isNotificationOrange = true,
            smokeHighlight = Color(0xFFFFF3D6),
            smokeCore = Color(0xFFFFC166),
            smokeDeep = VeilNotificationOrangeCore,
            smokeShadow = Color(0xFF7A2A00),
            shellFill = shell,
            readingScrim = Color(0xFF1A0C04).copy(alpha = if (isAdaptiveNightActive) 0.24f else 0.12f),
            rimBright = Color(0xFFFFF1D6).copy(alpha = 0.88f),
            rimMid = VeilNotificationAmberHighlight.copy(alpha = 0.48f),
            rimShadow = VeilNotificationOrangeDeep.copy(alpha = 0.34f),
            outerGlow = VeilNotificationOrangeCore.copy(alpha = 0.24f),
            bevelSpecular = Color(0xFFFFF8E8).copy(alpha = 0.34f),
            effectiveContentColor = Color(0xFFFFF8F0),
        )
    } else {
        val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
        val secondaryAccent = Color(theme.secondaryAccentArgb.toInt()).copy(alpha = 1f)
        val blendedAccent = lerp(primaryAccent, wallpaperTint.copy(alpha = 1f), 0.35f)
        val deepTint = lerp(blendedAccent, secondaryAccent, 0.42f)
        val highlightTint = lerp(blendedAccent, Color.White, 0.50f)
        val shadowTint = if (preferDarkShell) {
            lerp(surfaceBase, Color(0xFF060B14), 0.55f)
        } else {
            lerp(deepTint, Color(0xFF1A2636), 0.45f)
        }
        val shellAlpha = if (preferDarkShell) {
            if (isAdaptiveNightActive) 0.50f else 0.36f
        } else {
            0.30f
        }
        val shell = lerp(surfaceBase, blendedAccent, 0.16f).copy(alpha = shellAlpha)
        val scrim = if (preferDarkShell) {
            Color(0xFF080D16).copy(alpha = if (isAdaptiveNightActive) 0.28f else 0.16f)
        } else {
            Color(0xFFF3F7FC).copy(alpha = 0.16f)
        }
        val contentInk = when {
            isAdaptiveNightActive -> AdaptiveNightSoftWhite
            preferDarkShell && onSurface.luminance() < 0.45f -> Color(0xFFF2F6FC)
            else -> onSurface
        }
        VeilGlassSmokePalette(
            isNotificationOrange = false,
            smokeHighlight = highlightTint,
            smokeCore = blendedAccent,
            smokeDeep = deepTint,
            smokeShadow = shadowTint,
            shellFill = shell,
            readingScrim = scrim,
            rimBright = lerp(Color.White, highlightTint, 0.40f).copy(alpha = if (preferDarkShell) 0.84f else 0.90f),
            rimMid = blendedAccent.copy(alpha = if (preferDarkShell) 0.44f else 0.50f),
            rimShadow = shadowTint.copy(alpha = 0.38f),
            outerGlow = blendedAccent.copy(alpha = if (preferDarkShell) 0.20f else 0.14f),
            bevelSpecular = Color.White.copy(alpha = if (preferDarkShell) 0.28f else 0.38f),
            effectiveContentColor = contentInk,
        )
    }
}

/**
 * Draws layered volumetric mystic smoke plumes drifting softly inside the active clip region.
 */
fun DrawScope.drawVolumetricMysticSmoke(
    palette: VeilGlassSmokePalette,
    phase: Float,
    intensity: Float = 1f,
) {
    if (intensity <= 0.005f || size.width <= 1f || size.height <= 1f) return
    val angle = phase * (2f * PI.toFloat())
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)

    // Layer 1: Broad drifting ambient smoke body (deep shadow + core)
    val c1 = Offset(
        x = w * (0.28f + 0.16f * sin(angle)),
        y = h * (0.64f + 0.14f * cos(angle * 0.9f)),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeCore.copy(alpha = 0.42f * intensity),
                0.45f to palette.smokeDeep.copy(alpha = 0.26f * intensity),
                1.00f to Color.Transparent,
            ),
            center = c1,
            radius = maxDim * 0.62f,
        ),
        radius = maxDim * 0.62f,
        center = c1,
        blendMode = BlendMode.Screen,
    )

    // Layer 2: Upper curling luminous plume
    val c2 = Offset(
        x = w * (0.74f + 0.14f * cos(angle + 1.1f)),
        y = h * (0.24f + 0.13f * sin(angle * 1.15f + 0.6f)),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeHighlight.copy(alpha = 0.38f * intensity),
                0.42f to palette.smokeCore.copy(alpha = 0.26f * intensity),
                0.78f to palette.smokeDeep.copy(alpha = 0.12f * intensity),
                1.00f to Color.Transparent,
            ),
            center = c2,
            radius = maxDim * 0.54f,
        ),
        radius = maxDim * 0.54f,
        center = c2,
        blendMode = BlendMode.Screen,
    )

    // Layer 3: Mid-body twisting counter-drift puff for depth
    val c3 = Offset(
        x = w * (0.52f + 0.20f * sin(angle * 1.3f + 2.4f)),
        y = h * (0.48f + 0.18f * cos(angle + 1.8f)),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeDeep.copy(alpha = 0.24f * intensity),
                0.55f to palette.smokeShadow.copy(alpha = 0.10f * intensity),
                1.00f to Color.Transparent,
            ),
            center = c3,
            radius = maxDim * 0.48f,
        ),
        radius = maxDim * 0.48f,
        center = c3,
    )

    // Layer 4: Delicate curling luminous smoke ribbon wispy arc
    val ribbonPath = Path().apply {
        val startX = w * (0.10f + 0.08f * sin(angle))
        val startY = h * (0.92f + 0.06f * cos(angle))
        moveTo(startX, startY)
        cubicTo(
            x1 = w * (0.28f + 0.16f * cos(angle + 0.7f)),
            y1 = h * (0.55f + 0.14f * sin(angle)),
            x2 = w * (0.68f + 0.14f * sin(angle + 1.6f)),
            y2 = h * (0.42f + 0.16f * cos(angle + 1.2f)),
            x3 = w * (0.90f + 0.08f * cos(angle + 2.1f)),
            y3 = h * (0.12f + 0.08f * sin(angle + 0.5f)),
        )
    }
    drawPath(
        path = ribbonPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                palette.smokeCore.copy(alpha = 0.24f * intensity),
                palette.smokeHighlight.copy(alpha = 0.20f * intensity),
                Color.Transparent,
            ),
            start = Offset(0f, h),
            end = Offset(w, 0f),
        ),
        style = Stroke(width = (maxDim * 0.075f).coerceIn(8f, 28f), cap = StrokeCap.Round),
    )

    // Layer 5: Secondary counter-swirling ember/mist wisp along lower edge
    val ribbonPath2 = Path().apply {
        moveTo(w * (0.86f + 0.08f * cos(angle + 0.9f)), h * 0.96f)
        cubicTo(
            x1 = w * (0.66f + 0.12f * sin(angle + 1.4f)),
            y1 = h * (0.72f + 0.10f * cos(angle)),
            x2 = w * (0.34f + 0.14f * cos(angle + 2.2f)),
            y2 = h * (0.62f + 0.12f * sin(angle + 1.1f)),
            x3 = w * (0.12f + 0.08f * sin(angle + 0.3f)),
            y3 = h * (0.28f + 0.10f * cos(angle + 0.8f)),
        )
    }
    drawPath(
        path = ribbonPath2,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                palette.smokeDeep.copy(alpha = 0.20f * intensity),
                palette.smokeHighlight.copy(alpha = 0.18f * intensity),
                Color.Transparent,
            ),
            start = Offset(w, h),
            end = Offset(0f, 0f),
        ),
        style = Stroke(width = (maxDim * 0.055f).coerceIn(6f, 20f), cap = StrokeCap.Round),
    )
}

/**
 * Color palette driving the rotating volumetric mystic smoke core inside a glass orb.
 */
@Immutable
data class OrbSmokePalette(
    val highlightColor: Color,
    val midColor: Color,
    val coreColor: Color,
    val deepColor: Color,
    val shadowColor: Color,
    val incandescentCenterColor: Color,
)

val VeilOrbNotificationOrangeSmokePalette = OrbSmokePalette(
    highlightColor = Color(0xFFFFF2D1),
    midColor = Color(0xFFFFC46B),
    coreColor = VeilNotificationOrangeCore,
    deepColor = VeilNotificationOrangeDeep,
    shadowColor = Color(0xFF7A2A00),
    incandescentCenterColor = Color(0xFFFFFAF0),
)

val VeilOrbWhiteSmokePalette = OrbSmokePalette(
    highlightColor = VeilOrbWhiteSmokeHighlight,
    midColor = VeilOrbWhiteSmokeCore,
    coreColor = VeilOrbWhiteSmokeMid,
    deepColor = VeilOrbWhiteSmokeDeep,
    shadowColor = VeilOrbWhiteSmokeShadow,
    incandescentCenterColor = Color.White,
)

val VeilOrbBlueSmokePalette = OrbSmokePalette(
    highlightColor = VeilMiniOrbBlueSmokeHighlight,
    midColor = VeilMiniOrbBlueSmokeCore,
    coreColor = VeilMiniOrbBlueGlassTint,
    deepColor = VeilMiniOrbBlueSmokeDeep,
    shadowColor = VeilMiniOrbBlueSmokeShadow,
    incandescentCenterColor = Color(0xFFDFF2FF),
)

/**
 * Smoothly blends between two [OrbSmokePalette] instances.
 */
fun lerpOrbSmokePalette(
    start: OrbSmokePalette,
    stop: OrbSmokePalette,
    fraction: Float,
): OrbSmokePalette {
    val t = fraction.coerceIn(0f, 1f)
    return OrbSmokePalette(
        highlightColor = lerp(start.highlightColor, stop.highlightColor, t),
        midColor = lerp(start.midColor, stop.midColor, t),
        coreColor = lerp(start.coreColor, stop.coreColor, t),
        deepColor = lerp(start.deepColor, stop.deepColor, t),
        shadowColor = lerp(start.shadowColor, stop.shadowColor, t),
        incandescentCenterColor = lerp(start.incandescentCenterColor, stop.incandescentCenterColor, t),
    )
}

/**
 * Derives a volumetric [OrbSmokePalette] from a primary [smokeColor] and optional [glassTint].
 */
fun resolveOrbSmokePalette(
    smokeColor: Color,
    glassTint: Color = Color.Transparent,
): OrbSmokePalette {
    val base = smokeColor.copy(alpha = 1f)
    val tint = if (glassTint.alpha > 0.01f) glassTint.copy(alpha = 1f) else base
    val isVeryLight = base.luminance() >= 0.85f
    return if (isVeryLight && glassTint.alpha <= 0.01f) {
        VeilOrbWhiteSmokePalette.copy(
            highlightColor = lerp(VeilOrbWhiteSmokeHighlight, base, 0.5f),
            midColor = base,
        )
    } else {
        OrbSmokePalette(
            highlightColor = lerp(base, Color.White, 0.58f),
            midColor = lerp(base, Color.White, 0.22f),
            coreColor = base,
            deepColor = lerp(tint, Color.Black, 0.34f),
            shadowColor = lerp(tint, Color.Black, 0.68f),
            incandescentCenterColor = lerp(base, Color.White, 0.78f),
        )
    }
}

/**
 * Shared pause/resume animation clock state controlling the volumetric mystic smoke across both
 * the clear/white main Veil Orb and the mini blue Quick Search orb.
 *
 * When paused ([isAnimationRunning] == false), zero frame callbacks are scheduled and the
 * elapsed phase freezes in place so both orbs resume seamlessly from their exact paused state.
 */
object VeilOrbSmokeAnimationController {
    private val _isAnimationRunningFlow = MutableStateFlow(true)
    val isAnimationRunningFlow: StateFlow<Boolean> = _isAnimationRunningFlow.asStateFlow()

    var isAnimationRunning: Boolean
        get() = _isAnimationRunningFlow.value
        set(value) {
            setRunning(value)
        }

    fun setRunning(running: Boolean) {
        _isAnimationRunningFlow.value = running
    }

    fun pause() {
        _isAnimationRunningFlow.value = false
    }

    fun resume() {
        _isAnimationRunningFlow.value = true
    }
}

/**
 * Returns a [State] holding the normalized `[0f, 1f)` smoke rotation phase driven by
 * [withFrameNanos] only while [VeilOrbSmokeAnimationController.isAnimationRunning] is `true`.
 * Reading `.value` solely inside a `Canvas` draw block avoids per-frame recompositions and
 * guarantees zero frame ticks while paused.
 */
@Composable
fun rememberOrbSmokeRotationPhase(
    rotationDurationMs: Int,
): State<Float> {
    val isRunning by VeilOrbSmokeAnimationController.isAnimationRunningFlow.collectAsState()
    val phaseState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRunning, rotationDurationMs) {
        if (!isRunning || rotationDurationMs <= 0) return@LaunchedEffect
        val durationNanos = rotationDurationMs.toLong() * 1_000_000L
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaNanos = (frameTimeNanos - lastFrameNanos).coerceAtLeast(0L)
                    val clampedDelta = deltaNanos.coerceAtMost(100_000_000L)
                    val nextPhase = (phaseState.floatValue + clampedDelta.toFloat() / durationNanos.toFloat()) % 1f
                    phaseState.floatValue = if (nextPhase < 0f) nextPhase + 1f else nextPhase
                }
                lastFrameNanos = frameTimeNanos
            }
        }
    }

    return phaseState
}

/**
 * Draws a continuously rotating volumetric mystic smoke core inside a clipped spherical glass dome.
 * Use [baseFillAlphaScale] = `0f` for a clear/transparent shell (such as the idle white-smoke Orb)
 * and `1f` when a rich tinted smoke interior fill is desired (such as notification orange or mini blue).
 */
fun DrawScope.drawOrbRotatingSmoke(
    domeCenter: Offset,
    radius: Float,
    rotationPhase: Float,
    palette: OrbSmokePalette,
    intensity: Float = 1f,
    baseFillAlphaScale: Float = 1f,
) {
    if (intensity <= 0.005f || radius <= 1f) return
    val baseAngle = rotationPhase * (2f * PI.toFloat())
    val fillScale = baseFillAlphaScale.coerceIn(0f, 1f)

    // Light translucent tinted glass wash (kept around 12-18% alpha so smoke glows crisply inside)
    if (fillScale > 0.005f) {
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.coreColor.copy(alpha = 0.18f * intensity * fillScale),
                    0.62f to palette.deepColor.copy(alpha = 0.14f * intensity * fillScale),
                    1.00f to palette.shadowColor.copy(alpha = 0.24f * intensity * fillScale),
                ),
                center = domeCenter,
                radius = radius,
            ),
            radius = radius,
            center = domeCenter,
        )
    }

    // Swirling billowing 3D cloud lobes rotating smoothly inside the sphere
    val lobeCount = 7
    val undersideAlpha = 0.14f + 0.14f * fillScale
    for (i in 0 until lobeCount) {
        val theta = baseAngle + (i * (2f * PI.toFloat() / lobeCount))
        val breathe = 0.86f + 0.14f * sin(baseAngle * 2f + i * 1.4f)
        val orbitR = radius * (if (i % 2 == 0) 0.34f else 0.22f) * breathe
        val lobeCenter = Offset(
            x = domeCenter.x + cos(theta) * orbitR,
            y = domeCenter.y + sin(theta * 1.05f) * orbitR * 0.86f,
        )
        val lobeRadius = radius * (if (i % 2 == 0) 0.46f else 0.38f) * breathe

        // Soft underside depth for volumetric puff separation (never muddy)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.deepColor.copy(alpha = undersideAlpha * intensity),
                    Color.Transparent,
                ),
                center = Offset(lobeCenter.x, lobeCenter.y + lobeRadius * 0.22f),
                radius = lobeRadius * 1.02f,
            ),
            radius = lobeRadius * 1.02f,
            center = Offset(lobeCenter.x, lobeCenter.y + lobeRadius * 0.22f),
        )

        // Bright warm-white / luminous puff crest blended with Screen so smoke stands out unmistakably
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.highlightColor.copy(alpha = 0.68f * intensity),
                    0.38f to palette.midColor.copy(alpha = 0.56f * intensity),
                    0.74f to palette.coreColor.copy(alpha = 0.34f * intensity),
                    1.00f to Color.Transparent,
                ),
                center = Offset(lobeCenter.x - lobeRadius * 0.18f, lobeCenter.y - lobeRadius * 0.22f),
                radius = lobeRadius,
            ),
            radius = lobeRadius,
            center = lobeCenter,
            blendMode = BlendMode.Screen,
        )
    }

    // Incandescent swirling core highlight using additive Plus blending for crisp inner luminosity
    val coreOffset = Offset(
        x = domeCenter.x + cos(-baseAngle * 1.4f) * radius * 0.12f,
        y = domeCenter.y + sin(-baseAngle * 1.4f) * radius * 0.10f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.incandescentCenterColor.copy(alpha = 0.58f * intensity),
                0.42f to palette.highlightColor.copy(alpha = 0.42f * intensity),
                1.00f to Color.Transparent,
            ),
            center = coreOffset,
            radius = radius * 0.44f,
        ),
        radius = radius * 0.44f,
        center = coreOffset,
        blendMode = BlendMode.Plus,
    )
}

/**
 * Unified global glassy mystic-smoke surface modifier.
 * Renders a frosted translucent glass shell, ambient outer glow, slow-drifting volumetric mystic
 * smoke behind sharp readable text/controls, soft inner bevel/specular sheen, and luminous outer
 * rim. When [LocalGlassBoxEffectEnabled] is false, degrades cleanly to standard [veilSurface].
 */
@Composable
fun Modifier.veilGlassSmokeSurface(
    tier: VeilSurfaceTier,
    isNotificationOrange: Boolean,
    componentKey: String? = null,
    shape: Shape? = null,
    wallpaperLuminance: Float = 0.5f,
    isAdaptiveNightActive: Boolean = false,
): Modifier {
    val glassBoxEnabled = LocalGlassBoxEffectEnabled.current
    val theme = LocalVeilTheme.current
    val wallpaperTint = LocalWallpaperTint.current
    val resolvedShape = remember(shape, theme.shape, tier) {
        shape ?: theme.shape.shapeForTier(tier)
    }

    if (!glassBoxEnabled) {
        return this
            .veilSurface(
                tier = tier,
                componentKey = componentKey,
                shape = resolvedShape,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
            )
            .let { baseMod ->
                if (isNotificationOrange) {
                    baseMod.drawWithCache {
                        val outline = resolvedShape.createOutline(size, layoutDirection, this)
                        val strokePx = 1.25.dp.toPx()
                        onDrawWithContent {
                            drawContent()
                            drawOutline(
                                outline = outline,
                                color = VeilNotificationOrangeCore.copy(alpha = 0.72f),
                                style = Stroke(width = strokePx * 2f),
                            )
                        }
                    }
                } else {
                    baseMod
                }
            }
    }

    val palette = remember(isNotificationOrange, theme, wallpaperTint, isAdaptiveNightActive) {
        resolveVeilGlassSmokePalette(
            isNotificationOrange = isNotificationOrange,
            theme = theme,
            wallpaperTint = wallpaperTint,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )
    }

    val smokePhaseState = rememberOrbSmokeRotationPhase(rotationDurationMs = 14_000)

    return this
        .drawWithCache {
            val cornerPx = 26.dp.toPx()
            val glowSpreadPx = 10.dp.toPx()
            val shadowSpreadPx = 8.dp.toPx()
            val shadowOffsetY = 6.dp.toPx()
            onDrawBehind {
                // Soft outer ambient drop shadow for true lifted 3D depth over the wallpaper
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.30f),
                            Color.Black.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        center = Offset(center.x, center.y + shadowOffsetY),
                        radius = maxOf(size.width, size.height) * 0.66f + shadowSpreadPx,
                    ),
                    topLeft = Offset(-shadowSpreadPx, -shadowSpreadPx + shadowOffsetY),
                    size = Size(size.width + shadowSpreadPx * 2f, size.height + shadowSpreadPx * 2f),
                    cornerRadius = CornerRadius(cornerPx + shadowSpreadPx, cornerPx + shadowSpreadPx),
                )
                // Subtle ambient glow halo behind the frosted glass shell
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.outerGlow,
                            palette.outerGlow.copy(alpha = palette.outerGlow.alpha * 0.32f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = maxOf(size.width, size.height) * 0.68f + glowSpreadPx,
                    ),
                    topLeft = Offset(-glowSpreadPx, -glowSpreadPx),
                    size = Size(size.width + glowSpreadPx * 2f, size.height + glowSpreadPx * 2f),
                    cornerRadius = CornerRadius(cornerPx + glowSpreadPx, cornerPx + glowSpreadPx),
                )
            }
        }
        .clip(resolvedShape)
        .drawWithCache {
            val outline = resolvedShape.createOutline(size, layoutDirection, this)
            val rimStrokePx = 1.25.dp.toPx()
            val innerBevelPx = 2.4.dp.toPx()
            val innerGlowPx = 5.dp.toPx()

            // Unified 3D glass diagonal fill (lighter translucent top-left, slightly deeper bottom-right)
            val glassFillBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to lerp(palette.shellFill, Color.White, 0.22f).copy(
                        alpha = (palette.shellFill.alpha * 0.86f).coerceIn(0.10f, 0.56f),
                    ),
                    0.48f to palette.shellFill,
                    1.00f to lerp(palette.shellFill, palette.smokeDeep, 0.24f).copy(
                        alpha = (palette.shellFill.alpha * 1.16f).coerceIn(0.14f, 0.62f),
                    ),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            // Soft top-left crown specular sheen across glass surface
            val crownSheenBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.bevelSpecular,
                    0.34f to palette.bevelSpecular.copy(alpha = palette.bevelSpecular.alpha * 0.24f),
                    0.72f to Color.Transparent,
                    1.00f to palette.smokeCore.copy(alpha = 0.08f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            // Distinct top/left specular inner rim bevel fading cleanly out toward bottom/right
            val innerBevelBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = if (palette.isNotificationOrange) 0.58f else 0.52f),
                    0.36f to palette.rimBright.copy(alpha = 0.28f),
                    0.68f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            // Subtle inner edge glow for 3D refractive thickness
            val innerGlowBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.rimBright.copy(alpha = 0.20f),
                    0.50f to palette.smokeCore.copy(alpha = 0.08f),
                    1.00f to palette.rimShadow.copy(alpha = 0.20f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.rimBright,
                    0.38f to palette.rimMid,
                    0.72f to palette.rimShadow,
                    1.00f to palette.rimBright.copy(alpha = palette.rimBright.alpha * 0.52f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )

            onDrawWithContent {
                // 1) Translucent 3D diagonal gradient glass fill
                drawOutline(outline = outline, brush = glassFillBrush)

                // 2) Slow-drifting luminous volumetric mystic smoke inside the glass body
                drawVolumetricMysticSmoke(
                    palette = palette,
                    phase = smokePhaseState.value,
                    intensity = if (palette.isNotificationOrange) 0.92f else 0.72f,
                )

                // 3) Light contrast reading scrim so text & controls stay razor sharp
                drawOutline(outline = outline, color = palette.readingScrim)

                // 4) Soft top-left crown specular sheen
                drawOutline(outline = outline, brush = crownSheenBrush)

                // 5) Crisp foreground content (text, icons, interactive controls)
                drawContent()

                // 6) Subtle inner edge glow + top/left specular inner rim bevel + crisp outer glass rim
                drawOutline(
                    outline = outline,
                    brush = innerGlowBrush,
                    style = Stroke(width = innerGlowPx * 2f),
                )
                drawOutline(
                    outline = outline,
                    brush = innerBevelBrush,
                    style = Stroke(width = innerBevelPx * 2f),
                )
                drawOutline(
                    outline = outline,
                    brush = rimBrush,
                    style = Stroke(width = rimStrokePx * 2f),
                )
            }
        }
}

/**
 * Lightweight unified 3D glass modifier for inner item pills inside floating Veil boxes
 * (notification rows, message composer/container pills, music badges & scrubber track).
 * Renders a translucent diagonal gradient fill, distinct top/left specular inner bevel fading
 * out toward bottom/right, and subtle inner edge glow without per-pill smoke animations.
 */
@Composable
fun Modifier.veilGlassItemPill(
    shape: Shape,
    isNotificationOrange: Boolean = false,
    isHighlighted: Boolean = false,
    tintOverride: Color? = null,
): Modifier {
    val glassBoxEnabled = LocalGlassBoxEffectEnabled.current
    val theme = LocalVeilTheme.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptive = LocalAdaptiveContrast.current
    val palette = remember(isNotificationOrange, theme, wallpaperTint, adaptive.isOverrideActive) {
        resolveVeilGlassSmokePalette(
            isNotificationOrange = isNotificationOrange,
            theme = theme,
            wallpaperTint = wallpaperTint,
            isAdaptiveNightActive = adaptive.isOverrideActive,
        )
    }
    if (!glassBoxEnabled) return this

    val baseFillTop = when {
        tintOverride != null -> lerp(tintOverride, Color.White, 0.14f)
        isHighlighted && isNotificationOrange -> VeilNotificationAmberHighlight.copy(alpha = 0.24f)
        isHighlighted -> Color.White.copy(alpha = 0.18f)
        isNotificationOrange -> Color(0xFFFFE7C2).copy(alpha = 0.11f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val baseFillBottom = when {
        tintOverride != null -> lerp(tintOverride, Color.Black, 0.12f)
        isHighlighted && isNotificationOrange -> VeilNotificationOrangeCore.copy(alpha = 0.18f)
        isHighlighted -> palette.smokeCore.copy(alpha = 0.14f)
        isNotificationOrange -> VeilNotificationOrangeCore.copy(alpha = 0.08f)
        else -> palette.smokeShadow.copy(alpha = 0.12f)
    }
    val outerRimColor = when {
        isHighlighted && isNotificationOrange -> VeilNotificationAmberHighlight.copy(alpha = 0.85f)
        isHighlighted -> palette.rimBright.copy(alpha = 0.72f)
        isNotificationOrange -> Color(0xFFFFD8A3).copy(alpha = 0.28f)
        else -> palette.rimBright.copy(alpha = 0.24f)
    }

    return this
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val fillBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to baseFillTop,
                    1.00f to baseFillBottom,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val bevelBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = if (isHighlighted) 0.56f else 0.42f),
                    0.42f to Color.White.copy(alpha = 0.12f),
                    0.75f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to outerRimColor,
                    0.50f to outerRimColor.copy(alpha = outerRimColor.alpha * 0.50f),
                    1.00f to palette.rimShadow.copy(alpha = 0.22f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val bevelStrokePx = 1.6.dp.toPx()
            val rimStrokePx = (if (isHighlighted) 1.25.dp else 0.85.dp).toPx()

            onDrawWithContent {
                drawOutline(outline = outline, brush = fillBrush)
                drawContent()
                drawOutline(
                    outline = outline,
                    brush = bevelBrush,
                    style = Stroke(width = bevelStrokePx),
                )
                drawOutline(
                    outline = outline,
                    brush = rimBrush,
                    style = Stroke(width = rimStrokePx * 2f),
                )
            }
        }
}

/**
 * Reusable genie open/close smoke funnel overlay rendered between [orbOriginPx] and [boxBoundsPx].
 * - Open (`isClosing == false`): smoke surges up out of the Orb and expands into the box above.
 * - Close (`isClosing == true`): box condenses into a swirling luminous funnel vortex back to the Orb.
 */
@Composable
fun VeilGenieSmokeFunnelLayer(
    progress: Float,
    isClosing: Boolean,
    orbOriginPx: Offset,
    boxBoundsPx: Rect,
    palette: VeilGlassSmokePalette,
    modifier: Modifier = Modifier,
    driftPhase: Float = 0f,
    isSettledOpen: Boolean = false,
) {
    if (progress <= 0.005f) return
    val p = progress.coerceIn(0f, 1f)
    val burstCurve = sin(p * PI.toFloat()).coerceIn(0f, 1f)
    val ongoingDriftAlpha = 0.48f
    val funnelVisibility = when {
        isSettledOpen -> ongoingDriftAlpha
        isClosing -> (ongoingDriftAlpha * p + 0.38f * burstCurve).coerceIn(0f, 1f)
        else -> (ongoingDriftAlpha * p + 0.56f * burstCurve).coerceIn(0f, 1f)
    }
    if (funnelVisibility <= 0.01f) return
    val swirlPhase = if (isSettledOpen) {
        driftPhase * 2f
    } else if (isClosing) {
        (1f - p) * 2.0f + driftPhase * 0.8f
    } else {
        p * 1.35f + driftPhase * 0.8f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawGenieSmokeFunnel(
            progress = p,
            isClosing = isClosing,
            swirlPhase = swirlPhase,
            visibility = funnelVisibility,
            orbOriginPx = orbOriginPx,
            boxBoundsPx = boxBoundsPx,
            palette = palette,
            isSettledOpen = isSettledOpen,
        )
    }
}

private fun DrawScope.drawGenieSmokeFunnel(
    progress: Float,
    isClosing: Boolean,
    swirlPhase: Float,
    visibility: Float,
    orbOriginPx: Offset,
    boxBoundsPx: Rect,
    palette: VeilGlassSmokePalette,
    isSettledOpen: Boolean,
) {
    val boxBottomCenter = Offset(boxBoundsPx.center.x, boxBoundsPx.bottom + 2f)
    val orbCrownPx = Offset(orbOriginPx.x, orbOriginPx.y - 24.dp.toPx())
    val plumeStartY = if (orbCrownPx.y > boxBottomCenter.y) orbCrownPx.y else orbOriginPx.y
    val plumeStart = Offset(orbOriginPx.x, plumeStartY)

    val neckScale = if (isSettledOpen) 0.82f else 1f
    val neckTopHalfW = boxBoundsPx.width * (0.16f + 0.24f * progress) * neckScale
    val neckBottomHalfW = 20.dp.toPx() * (0.62f + 0.38f * (1f - progress))
    val spanY = boxBottomCenter.y - plumeStart.y
    val midY = plumeStart.y + spanY * 0.50f
    val driftAmp = if (isSettledOpen) 11.dp.toPx() else 16.dp.toPx() * (if (isClosing) 1.2f else 0.78f)
    val driftX = sin(swirlPhase * PI.toFloat()) * driftAmp

    // Soft translucent rising volumetric smoke funnel bridging the orb crown to the bottom of the box
    val funnelPath = Path().apply {
        moveTo(plumeStart.x - neckBottomHalfW, plumeStart.y)
        cubicTo(
            x1 = plumeStart.x - neckBottomHalfW * 0.65f + driftX * 0.45f,
            y1 = midY,
            x2 = boxBottomCenter.x - neckTopHalfW * 0.68f - driftX * 0.55f,
            y2 = midY + spanY * 0.28f,
            x3 = boxBottomCenter.x - neckTopHalfW,
            y3 = boxBottomCenter.y,
        )
        lineTo(boxBottomCenter.x + neckTopHalfW, boxBottomCenter.y)
        cubicTo(
            x1 = boxBottomCenter.x + neckTopHalfW * 0.68f - driftX * 0.55f,
            y1 = midY + spanY * 0.28f,
            x2 = plumeStart.x + neckBottomHalfW * 0.65f + driftX * 0.45f,
            y2 = midY,
            x3 = plumeStart.x + neckBottomHalfW,
            y3 = plumeStart.y,
        )
        close()
    }
    drawPath(
        path = funnelPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeHighlight.copy(alpha = 0.06f * visibility),
                0.35f to palette.smokeHighlight.copy(alpha = 0.34f * visibility),
                0.78f to palette.smokeCore.copy(alpha = 0.30f * visibility),
                1.00f to palette.smokeHighlight.copy(alpha = 0.42f * visibility),
            ),
            startY = minOf(boxBottomCenter.y, plumeStart.y),
            endY = maxOf(boxBottomCenter.y, plumeStart.y),
        ),
        blendMode = BlendMode.Screen,
    )

    // Bright warm-white / pale-gold swirling vortex ribbons drifting across the clearance corridor
    val ribbonCount = if (isClosing) 3 else 2
    for (i in 0 until ribbonCount) {
        val phaseOffset = i * (2f * PI.toFloat() / ribbonCount)
        val twist = swirlPhase * 2f * PI.toFloat() + phaseOffset
        val ampTop = boxBoundsPx.width * (0.20f + 0.09f * i) * (0.35f + 0.65f * progress) * neckScale
        val ribbon = Path().apply {
            val sx = plumeStart.x + sin(twist) * 12.dp.toPx()
            moveTo(sx, plumeStart.y)
            cubicTo(
                x1 = plumeStart.x + cos(twist + 1.0f) * ampTop * 0.45f,
                y1 = plumeStart.y + spanY * 0.32f,
                x2 = boxBottomCenter.x - sin(twist + 1.8f) * ampTop * 0.78f,
                y2 = plumeStart.y + spanY * 0.72f,
                x3 = boxBottomCenter.x + cos(twist + 2.4f) * ampTop * 0.56f,
                y3 = boxBottomCenter.y,
            )
        }
        drawPath(
            path = ribbon,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    palette.smokeHighlight.copy(alpha = (0.76f - i * 0.14f) * visibility),
                    Color.White.copy(alpha = (0.54f - i * 0.12f) * visibility),
                    Color.Transparent,
                ),
                start = plumeStart,
                end = boxBottomCenter,
            ),
            style = Stroke(
                width = (if (isSettledOpen) 2.4f else 3.2f - i * 0.7f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
            blendMode = BlendMode.Screen,
        )
    }

    // Soft additive mist puffs drifting gently underneath the floating box
    val puffCount = 3
    for (i in 0 until puffCount) {
        val localP = ((swirlPhase * 0.35f + i / puffCount.toFloat()) % 1f)
        val puffY = plumeStart.y + spanY * (0.18f + 0.70f * localP)
        val puffX = plumeStart.x + (boxBottomCenter.x - plumeStart.x) * localP +
            sin(swirlPhase * 2f * PI.toFloat() + i * 2.1f) * 16.dp.toPx()
        val puffRadius = (18f + 20f * localP).dp.toPx()
        val puffAlpha = sin(localP * PI.toFloat()).coerceIn(0f, 1f) * 0.36f * visibility
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.smokeHighlight.copy(alpha = puffAlpha),
                    palette.smokeCore.copy(alpha = puffAlpha * 0.45f),
                    Color.Transparent,
                ),
                center = Offset(puffX, puffY),
                radius = puffRadius,
            ),
            radius = puffRadius,
            center = Offset(puffX, puffY),
            blendMode = BlendMode.Screen,
        )
    }

    // Luminous crown flare resting above the orb dome
    val flareRadius = (if (isSettledOpen) 34.dp else 44.dp).toPx() + 18.dp.toPx() * (1f - progress)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeHighlight.copy(alpha = 0.56f * visibility),
                0.48f to palette.smokeCore.copy(alpha = 0.28f * visibility),
                1.00f to Color.Transparent,
            ),
            center = plumeStart,
            radius = flareRadius,
        ),
        radius = flareRadius,
        center = plumeStart,
        blendMode = BlendMode.Plus,
    )
}

/**
 * Computes genie transform values (`scaleX`, `scaleY`, `translationX`, `translationY`, `alpha`)
 * for smoothly expanding out of [orbOriginPx] or pinching back into a swirling funnel toward it.
 */
@Immutable
data class GenieTransformState(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val alpha: Float,
)

fun computeGenieTransform(
    progress: Float,
    isClosing: Boolean,
    boxBoundsPx: Rect,
    orbOriginPx: Offset,
): GenieTransformState {
    val p = progress.coerceIn(0f, 1f)
    val deltaX = orbOriginPx.x - boxBoundsPx.center.x
    val deltaY = orbOriginPx.y - boxBoundsPx.bottom
    val inv = 1f - p
    return if (isClosing) {
        // Funnel pinch: horizontally narrows faster as it drops back into the Orb
        val pinch = (p * p).coerceIn(0f, 1f)
        GenieTransformState(
            scaleX = 0.12f + 0.88f * pinch,
            scaleY = 0.08f + 0.92f * p,
            translationX = deltaX * (inv * inv),
            translationY = deltaY * inv,
            alpha = (p * 1.35f).coerceIn(0f, 1f),
        )
    } else {
        // Surge expand: rises quickly out of the Orb and blooms open laterally
        val bloom = (1f - inv * inv).coerceIn(0f, 1f)
        GenieTransformState(
            scaleX = 0.16f + 0.84f * bloom,
            scaleY = 0.10f + 0.90f * p,
            translationX = deltaX * (inv * 0.85f),
            translationY = deltaY * inv,
            alpha = (p * 1.8f).coerceIn(0f, 1f),
        )
    }
}

/**
 * Reusable Compose wrapper driving the genie open/close transition and swirling smoke funnel
 * between [orbOriginPx] and [boxBoundsPx].
 */
@Composable
fun VeilGenieTransitionContainer(
    visible: Boolean,
    orbOriginPx: Offset,
    boxBoundsPx: Rect,
    isNotificationOrange: Boolean,
    onExited: () -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    val glassBoxEnabled = LocalGlassBoxEffectEnabled.current
    val theme = LocalVeilTheme.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptive = LocalAdaptiveContrast.current
    val palette = remember(isNotificationOrange, theme, wallpaperTint, adaptive.isOverrideActive) {
        resolveVeilGlassSmokePalette(
            isNotificationOrange = isNotificationOrange,
            theme = theme,
            wallpaperTint = wallpaperTint,
            isAdaptiveNightActive = adaptive.isOverrideActive,
        )
    }

    val progressAnim = remember { Animatable(if (visible) 0f else 0f) }
    val isClosing = !visible

    LaunchedEffect(visible) {
        if (visible) {
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = VeilGenieAnimationSpecs.OPEN_DURATION_MS,
                    easing = VeilGenieAnimationSpecs.OpenEasing,
                ),
            )
        } else {
            progressAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = VeilGenieAnimationSpecs.CLOSE_DURATION_MS,
                    easing = VeilGenieAnimationSpecs.CloseEasing,
                ),
            )
            onExited()
        }
    }

    val safeOrigin = if (orbOriginPx != Offset.Zero) {
        orbOriginPx
    } else {
        Offset(boxBoundsPx.center.x, boxBoundsPx.bottom + 80f)
    }

    val driftPhaseState = rememberOrbSmokeRotationPhase(rotationDurationMs = 7_500)
    val progress = progressAnim.value
    val isSettledOpen = visible && progress >= 0.99f
    val transform = computeGenieTransform(
        progress = progress,
        isClosing = isClosing,
        boxBoundsPx = boxBoundsPx,
        orbOriginPx = safeOrigin,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (glassBoxEnabled && progress > 0.01f) {
            VeilGenieSmokeFunnelLayer(
                progress = progress,
                isClosing = isClosing,
                orbOriginPx = safeOrigin,
                boxBoundsPx = boxBoundsPx,
                palette = palette,
                driftPhase = driftPhaseState.value,
                isSettledOpen = isSettledOpen,
            )
        }
        if (progress > 0.01f || visible) {
            content(
                Modifier.graphicsLayer {
                    scaleX = transform.scaleX
                    scaleY = transform.scaleY
                    translationX = transform.translationX
                    translationY = transform.translationY
                    alpha = transform.alpha
                    transformOrigin = TransformOrigin(0.5f, 1.0f)
                },
            )
        }
    }
}
