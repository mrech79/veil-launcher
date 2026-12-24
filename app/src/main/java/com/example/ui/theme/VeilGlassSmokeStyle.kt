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
        // Transparent amber-orange crystal glass matching the orb, paired with a rich warm
        // reading scrim so white notification & message text stays sharp over bright wallpapers.
        val shell = lerp(VeilNotificationOrangeCore, Color(0xFF4A1802), 0.36f)
            .copy(alpha = if (isAdaptiveNightActive) 0.28f else 0.20f)
        VeilGlassSmokePalette(
            isNotificationOrange = true,
            smokeHighlight = Color(0xFFFFE4A8),
            smokeCore = Color(0xFFFF8E24),
            smokeDeep = Color(0xFFC44200),
            smokeShadow = Color(0xFF5A1900),
            shellFill = shell,
            readingScrim = Color(0xFF1D0A02).copy(alpha = if (isAdaptiveNightActive) 0.38f else 0.28f),
            rimBright = Color(0xFFFFDDA0).copy(alpha = 0.92f),
            rimMid = VeilNotificationAmberHighlight.copy(alpha = 0.62f),
            rimShadow = VeilNotificationOrangeDeep.copy(alpha = 0.44f),
            outerGlow = VeilNotificationOrangeCore.copy(alpha = 0.32f),
            bevelSpecular = Color(0xFFFFF4DC).copy(alpha = 0.34f),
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
    highlightColor = Color(0xFFFFD480),
    midColor = Color(0xFFFF962B),
    coreColor = Color(0xFFFF6D00),
    deepColor = Color(0xFFB53B00),
    shadowColor = Color(0xFF571700),
    incandescentCenterColor = Color(0xFFFFECC0),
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
    highlightColor = Color(0xFFB8E4FF),
    midColor = Color(0xFF53B2FF),
    coreColor = Color(0xFF1A78FF),
    deepColor = Color(0xFF0E45B5),
    shadowColor = Color(0xFF061B4D),
    incandescentCenterColor = Color(0xFFE6F6FF),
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
 * Draws layered, counter-rotating billowing organic smoke clouds inside a clipped spherical glass
 * dome. Avoids any central circular "dot" glow by composing 3 offset depth layers of overlapping
 * sinusoidal puff lobes and curving edge wisps that visibly curl close to the inner glass rim.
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

    // Subtle transparent tinted glass wash (kept delicate so dense billowing smoke pops cleanly)
    if (fillScale > 0.005f) {
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.coreColor.copy(alpha = 0.14f * intensity * fillScale),
                    0.68f to palette.deepColor.copy(alpha = 0.16f * intensity * fillScale),
                    1.00f to palette.shadowColor.copy(alpha = 0.28f * intensity * fillScale),
                ),
                center = domeCenter,
                radius = radius,
            ),
            radius = radius,
            center = domeCenter,
        )
    }

    // Layer 1 (Back depth): slow clockwise shadowed billows wrapping out near the inner sphere edge
    val backLobes = 8
    val backShadowAlpha = (0.28f + 0.30f * fillScale) * intensity
    val backDeepAlpha = (0.34f + 0.34f * fillScale) * intensity
    for (i in 0 until backLobes) {
        val frac = i / backLobes.toFloat()
        val theta = baseAngle + frac * (2f * PI.toFloat()) + 0.32f * sin(baseAngle * 2f + i * 1.9f)
        val radialWave = 0.44f + 0.14f * sin(baseAngle * 1.5f + i * 2.3f)
        val lobeR = radius * (0.38f + 0.12f * cos(baseAngle * 2f + i * 1.7f))
        val cx = domeCenter.x + cos(theta) * radius * radialWave
        val cy = domeCenter.y + sin(theta) * radius * radialWave * 0.94f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.deepColor.copy(alpha = backDeepAlpha),
                    0.56f to palette.shadowColor.copy(alpha = backShadowAlpha),
                    1.00f to Color.Transparent,
                ),
                center = Offset(cx + lobeR * 0.10f, cy + lobeR * 0.18f),
                radius = lobeR,
            ),
            radius = lobeR,
            center = Offset(cx, cy),
        )
    }

    // Layer 2 (Mid-body cauliflower billows): counter-rotating overlapping saturated smoke puffs
    val midLobes = 10
    val midCoreAlpha = (0.52f + 0.32f * fillScale) * intensity
    val midBodyAlpha = (0.44f + 0.28f * fillScale) * intensity
    val midUnderAlpha = (0.22f + 0.26f * fillScale) * intensity
    for (i in 0 until midLobes) {
        val frac = i / midLobes.toFloat()
        val theta = -baseAngle * 1.25f + frac * (2f * PI.toFloat()) + 0.28f * cos(baseAngle * 2f - i * 1.3f)
        val ringBand = if (i % 3 == 0) 0.22f else if (i % 3 == 1) 0.42f else 0.56f
        val breathe = 0.86f + 0.18f * sin(baseAngle * 2.4f + i * 1.6f)
        val orbitR = radius * ringBand * breathe
        val cx = domeCenter.x + cos(theta) * orbitR
        val cy = domeCenter.y + sin(theta) * orbitR * 0.92f
        val lobeR = radius * (if (i % 2 == 0) 0.34f else 0.27f) * (0.90f + 0.14f * cos(baseAngle * 3f + i * 1.1f))

        // Sculpted underside shadow for genuine 3D billowing cloud tufts
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.shadowColor.copy(alpha = midUnderAlpha),
                    palette.deepColor.copy(alpha = midUnderAlpha * 0.55f),
                    Color.Transparent,
                ),
                center = Offset(cx + lobeR * 0.08f, cy + lobeR * 0.28f),
                radius = lobeR * 0.95f,
            ),
            radius = lobeR * 0.95f,
            center = Offset(cx + lobeR * 0.08f, cy + lobeR * 0.28f),
        )

        // Saturated organic puff body (offset top-left lit crest)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.midColor.copy(alpha = midBodyAlpha),
                    0.46f to palette.coreColor.copy(alpha = midCoreAlpha),
                    0.82f to palette.deepColor.copy(alpha = midCoreAlpha * 0.42f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(cx - lobeR * 0.22f, cy - lobeR * 0.24f),
                radius = lobeR,
            ),
            radius = lobeR,
            center = Offset(cx, cy),
        )
    }

    // Layer 3 (Rim-hugging curling wisps + asymmetric sunlit ridges): wraps right along the inner glass wall
    val wispCount = 4
    for (i in 0 until wispCount) {
        val startTheta = baseAngle * 1.45f + i * (2f * PI.toFloat() / wispCount)
        val rStart = radius * (0.64f + 0.12f * sin(baseAngle * 2f + i))
        val rCtrl1 = radius * 0.84f
        val rCtrl2 = radius * 0.78f
        val rEnd = radius * (0.46f + 0.14f * cos(baseAngle * 1.5f + i * 1.4f))
        val wispPath = Path().apply {
            moveTo(
                domeCenter.x + cos(startTheta) * rStart,
                domeCenter.y + sin(startTheta) * rStart,
            )
            cubicTo(
                x1 = domeCenter.x + cos(startTheta + 0.65f) * rCtrl1,
                y1 = domeCenter.y + sin(startTheta + 0.65f) * rCtrl1,
                x2 = domeCenter.x + cos(startTheta + 1.35f) * rCtrl2,
                y2 = domeCenter.y + sin(startTheta + 1.35f) * rCtrl2,
                x3 = domeCenter.x + cos(startTheta + 1.95f) * rEnd,
                y3 = domeCenter.y + sin(startTheta + 1.95f) * rEnd,
            )
        }
        drawPath(
            path = wispPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    palette.coreColor.copy(alpha = 0.42f * intensity),
                    palette.highlightColor.copy(alpha = 0.48f * intensity),
                    Color.Transparent,
                ),
                start = Offset(
                    domeCenter.x + cos(startTheta) * rStart,
                    domeCenter.y + sin(startTheta) * rStart,
                ),
                end = Offset(
                    domeCenter.x + cos(startTheta + 1.95f) * rEnd,
                    domeCenter.y + sin(startTheta + 1.95f) * rEnd,
                ),
            ),
            style = Stroke(width = (radius * 0.22f).coerceIn(3.5f, 11f), cap = StrokeCap.Round),
            blendMode = BlendMode.Screen,
        )
    }

    // Offset asymmetric sunlit puff crests (strictly off-center so there is never a glowing central dot)
    val crestCount = 6
    for (i in 0 until crestCount) {
        val theta = baseAngle * 1.6f + i * (2f * PI.toFloat() / crestCount) + 0.45f * sin(baseAngle + i)
        val orbitR = radius * (0.30f + 0.24f * ((i % 2).toFloat()))
        val cx = domeCenter.x + cos(theta) * orbitR
        val cy = domeCenter.y + sin(theta) * orbitR * 0.88f
        val crestR = radius * (0.20f + 0.08f * sin(baseAngle * 2.5f + i * 2.1f))
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.highlightColor.copy(alpha = 0.50f * intensity),
                    0.50f to palette.midColor.copy(alpha = 0.30f * intensity),
                    1.00f to Color.Transparent,
                ),
                center = Offset(cx - crestR * 0.16f, cy - crestR * 0.20f),
                radius = crestR,
            ),
            radius = crestR,
            center = Offset(cx, cy),
            blendMode = BlendMode.Screen,
        )
    }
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
 * Reusable genie open/close smoke plume, mushroom eruption, darkened atmospheric backdrop scrim,
 * and closing vortex with helical laser lightning arcs rendered between [orbOriginPx] and [boxBoundsPx].
 *
 * Renders on the overlay layer above the wallpaper and dynamic weather/rain/clouds so the smoke
 * plume and floating glass box cleanly overtake background effects while open.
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
    val ongoingDriftAlpha = 0.88f
    val funnelVisibility = when {
        isSettledOpen -> ongoingDriftAlpha
        isClosing -> (ongoingDriftAlpha * p + 0.52f * burstCurve).coerceIn(0f, 1f)
        else -> (ongoingDriftAlpha * p + 0.65f * burstCurve).coerceIn(0f, 1f)
    }
    if (funnelVisibility <= 0.01f) return
    val swirlPhase = if (isSettledOpen) {
        driftPhase * 2f
    } else if (isClosing) {
        (1f - p) * 2.8f + driftPhase * 0.8f
    } else {
        p * 1.55f + driftPhase * 0.8f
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
    val boxCenter = boxBoundsPx.center
    val boxBottomCenter = Offset(boxBoundsPx.center.x, boxBoundsPx.bottom + 2f)
    val orbCrownPx = Offset(orbOriginPx.x, orbOriginPx.y - 24.dp.toPx())
    val plumeStartY = if (orbCrownPx.y > boxBottomCenter.y) orbCrownPx.y else orbOriginPx.y
    val plumeStart = Offset(orbOriginPx.x, plumeStartY)

    // 1) Darkened atmospheric backdrop scrim above wallpaper & dynamic weather so the smoke plume
    //    and glass box become the primary visualization with high text legibility on bright walls.
    val scrimStrength = if (isClosing) {
        (progress * 0.92f).coerceIn(0f, 1f)
    } else {
        (progress * 1.15f).coerceIn(0f, 1f)
    }
    val scrimBaseColor = if (palette.isNotificationOrange) {
        Color(0xFF140702)
    } else {
        Color(0xFF070B14)
    }
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to scrimBaseColor.copy(alpha = 0.62f * scrimStrength),
                0.55f to scrimBaseColor.copy(alpha = 0.44f * scrimStrength),
                1.00f to scrimBaseColor.copy(alpha = 0.24f * scrimStrength),
            ),
            center = Offset(
                x = boxCenter.x,
                y = (boxCenter.y + plumeStart.y) * 0.5f,
            ),
            radius = maxOf(size.width, size.height) * 0.85f,
        ),
    )

    // Warm darkened amber-brown atmospheric halo directly behind the glass box & smoke plumes
    val haloRadius = maxOf(boxBoundsPx.width, boxBoundsPx.height) * 0.98f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeShadow.copy(alpha = 0.56f * scrimStrength),
                0.48f to palette.smokeDeep.copy(alpha = 0.30f * scrimStrength),
                1.00f to Color.Transparent,
            ),
            center = boxCenter,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = boxCenter,
    )

    // 2) Continuous billowing organic smoke plume surrounding & drifting outside all 4 edges of the
    //    open floating glass box (deep amber core, warm burnt-orange mid-wisps, bright gold edges).
    val surroundStrength = if (isClosing) {
        (progress * progress).coerceIn(0f, 1f)
    } else {
        ((progress - 0.12f) / 0.88f).coerceIn(0f, 1f)
    }
    if (surroundStrength > 0.01f) {
        val driftRad = swirlPhase * PI.toFloat()
        val padX = 40.dp.toPx()
        val padY = 36.dp.toPx()
        val plumeAnchors = arrayOf(
            // Top-left & top-right billowing crowns above the box
            Triple(boxBoundsPx.left + boxBoundsPx.width * 0.14f, boxBoundsPx.top - padY * 0.25f, 82.dp.toPx()),
            Triple(boxBoundsPx.left + boxBoundsPx.width * 0.52f, boxBoundsPx.top - padY * 0.38f, 94.dp.toPx()),
            Triple(boxBoundsPx.right - boxBoundsPx.width * 0.12f, boxBoundsPx.top - padY * 0.18f, 78.dp.toPx()),
            // Left & right overhanging billowing clouds
            Triple(boxBoundsPx.left - padX * 0.32f, boxBoundsPx.center.y - boxBoundsPx.height * 0.14f, 86.dp.toPx()),
            Triple(boxBoundsPx.left - padX * 0.24f, boxBoundsPx.bottom - boxBoundsPx.height * 0.16f, 76.dp.toPx()),
            Triple(boxBoundsPx.right + padX * 0.34f, boxBoundsPx.center.y - boxBoundsPx.height * 0.10f, 88.dp.toPx()),
            Triple(boxBoundsPx.right + padX * 0.26f, boxBoundsPx.bottom - boxBoundsPx.height * 0.18f, 78.dp.toPx()),
            // Bottom-left & bottom-right trailing billows curling outward
            Triple(boxBoundsPx.left + boxBoundsPx.width * 0.22f, boxBoundsPx.bottom + padY * 0.24f, 74.dp.toPx()),
            Triple(boxBoundsPx.right - boxBoundsPx.width * 0.22f, boxBoundsPx.bottom + padY * 0.24f, 74.dp.toPx()),
        )

        for (idx in plumeAnchors.indices) {
            val (ax, ay, baseR) = plumeAnchors[idx]
            val swayX = sin(driftRad + idx * 1.15f) * 14.dp.toPx()
            val swayY = cos(driftRad * 0.85f + idx * 1.6f) * 11.dp.toPx() - (if (!isClosing) 4.dp.toPx() else 0f)
            val puffCenter = Offset(ax + swayX, ay + swayY)
            val puffR = baseR * (0.88f + 0.14f * sin(driftRad * 1.4f + idx * 2.1f)) * (0.55f + 0.45f * surroundStrength)

            // Deep shadowed burnt-amber cloud body (normal blend so it dominates over bright wallpapers)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to palette.smokeDeep.copy(alpha = 0.56f * surroundStrength),
                        0.50f to palette.smokeShadow.copy(alpha = 0.34f * surroundStrength),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(puffCenter.x + puffR * 0.08f, puffCenter.y + puffR * 0.14f),
                    radius = puffR * 1.06f,
                ),
                radius = puffR * 1.06f,
                center = Offset(puffCenter.x + puffR * 0.08f, puffCenter.y + puffR * 0.14f),
            )
            // Warm glowing orange-gold billowing ridge
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to palette.smokeHighlight.copy(alpha = 0.44f * surroundStrength),
                        0.40f to palette.smokeCore.copy(alpha = 0.38f * surroundStrength),
                        0.76f to palette.smokeDeep.copy(alpha = 0.18f * surroundStrength),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(puffCenter.x - puffR * 0.16f, puffCenter.y - puffR * 0.18f),
                    radius = puffR * 0.92f,
                ),
                radius = puffR * 0.92f,
                center = puffCenter,
                blendMode = BlendMode.Screen,
            )
        }

        // Subtle golden curling specular smoke wisps sweeping behind & past box corners
        for (wIdx in 0 until 2) {
            val dir = if (wIdx == 0) 1f else -1f
            val wispPath = Path().apply {
                val sx = boxCenter.x + dir * (boxBoundsPx.width * 0.12f)
                val sy = boxBoundsPx.bottom + 14.dp.toPx()
                moveTo(sx, sy)
                cubicTo(
                    x1 = boxCenter.x + dir * (boxBoundsPx.width * 0.56f + sin(driftRad + wIdx) * 16.dp.toPx()),
                    y1 = boxBoundsPx.bottom - boxBoundsPx.height * 0.25f,
                    x2 = boxCenter.x + dir * (boxBoundsPx.width * 0.62f + cos(driftRad + wIdx * 1.7f) * 14.dp.toPx()),
                    y2 = boxBoundsPx.top + boxBoundsPx.height * 0.18f,
                    x3 = boxCenter.x + dir * (boxBoundsPx.width * 0.24f),
                    y3 = boxBoundsPx.top - 28.dp.toPx(),
                )
            }
            drawPath(
                path = wispPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.smokeHighlight.copy(alpha = 0.36f * surroundStrength),
                        palette.smokeCore.copy(alpha = 0.30f * surroundStrength),
                        Color.Transparent,
                    ),
                    startY = boxBoundsPx.top - 32.dp.toPx(),
                    endY = boxBoundsPx.bottom + 20.dp.toPx(),
                ),
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round),
                blendMode = BlendMode.Screen,
            )
        }

        // Subtle floating ambient ember sparks drifting outside the glass box edges
        val ambientEmbers = 10
        for (e in 0 until ambientEmbers) {
            val side = if (e % 2 == 0) -1f else 1f
            val riseFrac: Float = ((swirlPhase * 0.8f + e * 0.137f) % 1f + 1f) % 1f
            val ex = boxCenter.x + side * (boxBoundsPx.width * (0.48f + 0.18f * sin(e * 2.7f + driftRad)))
            val ey = (boxBoundsPx.bottom + 26.dp.toPx()) - riseFrac * (boxBoundsPx.height + 68.dp.toPx())
            val eAlpha: Float = sin(riseFrac * PI.toFloat()).coerceIn(0f, 1f) * 0.78f * surroundStrength
            val eRadius = (1.6f + (e % 3) * 0.75f).dp.toPx()
            drawCircle(
                color = palette.smokeHighlight.copy(alpha = eAlpha),
                radius = eRadius * 2.2f,
                center = Offset(ex, ey),
                blendMode = BlendMode.Screen,
            )
            drawCircle(
                color = Color(0xFFFFF8E4).copy(alpha = eAlpha),
                radius = eRadius,
                center = Offset(ex, ey),
                blendMode = BlendMode.Plus,
            )
        }
    }

    // 3) Opening Orb Radial Billowing Mushroom/Cloud Eruption (frame 00:01 -> 00:02)
    if (!isClosing && progress < 0.88f) {
        val eruptNorm = (progress / 0.88f).coerceIn(0f, 1f)
        val eruptAlpha = sin(eruptNorm * PI.toFloat()).coerceIn(0f, 1f)
        val petalCount = 11
        val ringSpreadPx = (16f + 56f * eruptNorm).dp.toPx()
        for (i in 0 until petalCount) {
            val angle = -PI.toFloat() * 1.10f + (i / (petalCount - 1).toFloat()) * (PI.toFloat() * 1.20f)
            val lobeDist = ringSpreadPx * (0.80f + 0.26f * sin(i * 1.9f + progress * 4f))
            val px = orbOriginPx.x + cos(angle) * lobeDist
            val py = (orbOriginPx.y - 10.dp.toPx()) + sin(angle) * lobeDist * 0.74f - 14.dp.toPx() * eruptNorm
            val pr = (18f + 16f * eruptNorm).dp.toPx() * (0.84f + 0.20f * cos(i * 2.3f))
            // Sculpted billowing orange mushroom cloud lobe
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to palette.smokeCore.copy(alpha = 0.78f * eruptAlpha),
                        0.55f to palette.smokeDeep.copy(alpha = 0.56f * eruptAlpha),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(px, py + pr * 0.14f),
                    radius = pr * 1.05f,
                ),
                radius = pr * 1.05f,
                center = Offset(px, py + pr * 0.14f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to palette.smokeHighlight.copy(alpha = 0.72f * eruptAlpha),
                        0.45f to palette.smokeCore.copy(alpha = 0.44f * eruptAlpha),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(px - pr * 0.16f, py - pr * 0.20f),
                    radius = pr * 0.85f,
                ),
                radius = pr * 0.85f,
                center = Offset(px, py),
                blendMode = BlendMode.Screen,
            )
        }
    }

    // 4) Central rising / twisting smoke funnel column connecting the orb crown to the floating box
    val neckScale = if (isSettledOpen) 0.86f else if (isClosing) 1.10f else 1.04f
    val funnelTopY = if (isClosing) {
        boxBoundsPx.top + boxBoundsPx.height * (0.35f + 0.45f * (1f - progress))
    } else {
        boxBottomCenter.y
    }
    val funnelTopCenter = Offset(boxCenter.x, funnelTopY)
    val neckTopHalfW = boxBoundsPx.width * (if (isClosing) 0.12f + 0.34f * progress else 0.18f + 0.24f * progress) * neckScale
    val neckBottomHalfW = 20.dp.toPx() * (0.58f + 0.42f * (1f - progress))
    val spanY = funnelTopCenter.y - plumeStart.y
    val midY = plumeStart.y + spanY * 0.50f
    val driftAmp = if (isSettledOpen) 12.dp.toPx() else 20.dp.toPx() * (if (isClosing) 1.35f else 0.82f)
    val driftX = sin(swirlPhase * PI.toFloat()) * driftAmp

    val funnelPath = Path().apply {
        moveTo(plumeStart.x - neckBottomHalfW, plumeStart.y)
        cubicTo(
            x1 = plumeStart.x - neckBottomHalfW * 0.70f + driftX * 0.55f,
            y1 = midY,
            x2 = funnelTopCenter.x - neckTopHalfW * 0.68f - driftX * 0.60f,
            y2 = midY + spanY * 0.28f,
            x3 = funnelTopCenter.x - neckTopHalfW,
            y3 = funnelTopCenter.y,
        )
        lineTo(funnelTopCenter.x + neckTopHalfW, funnelTopCenter.y)
        cubicTo(
            x1 = funnelTopCenter.x + neckTopHalfW * 0.68f - driftX * 0.60f,
            y1 = midY + spanY * 0.28f,
            x2 = plumeStart.x + neckBottomHalfW * 0.70f + driftX * 0.55f,
            y2 = midY,
            x3 = plumeStart.x + neckBottomHalfW,
            y3 = plumeStart.y,
        )
        close()
    }
    // Deep warm volumetric core of the funnel column (visible even on bright daylight wallpapers)
    drawPath(
        path = funnelPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeDeep.copy(alpha = 0.28f * visibility),
                0.42f to palette.smokeCore.copy(alpha = 0.54f * visibility),
                0.84f to palette.smokeDeep.copy(alpha = 0.58f * visibility),
                1.00f to palette.smokeCore.copy(alpha = 0.62f * visibility),
            ),
            startY = minOf(funnelTopCenter.y, plumeStart.y),
            endY = maxOf(funnelTopCenter.y, plumeStart.y),
        ),
    )
    // Bright sunlit highlight layer over the smoke column
    drawPath(
        path = funnelPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeHighlight.copy(alpha = 0.14f * visibility),
                0.40f to palette.smokeHighlight.copy(alpha = 0.44f * visibility),
                0.82f to palette.smokeCore.copy(alpha = 0.36f * visibility),
                1.00f to palette.smokeHighlight.copy(alpha = 0.52f * visibility),
            ),
            startY = minOf(funnelTopCenter.y, plumeStart.y),
            endY = maxOf(funnelTopCenter.y, plumeStart.y),
        ),
        blendMode = BlendMode.Screen,
    )

    // Twisting volumetric vortex puffs climbing (open) or funneling downward into the orb (close)
    val vortexPuffCount = if (isClosing) 7 else 4
    for (i in 0 until vortexPuffCount) {
        val rawT = if (isClosing) {
            1f - ((swirlPhase * 0.45f + i / vortexPuffCount.toFloat()) % 1f)
        } else {
            ((swirlPhase * 0.35f + i / vortexPuffCount.toFloat()) % 1f)
        }
        val puffY = plumeStart.y + spanY * (0.10f + 0.82f * rawT)
        val spiralW = neckBottomHalfW + (neckTopHalfW - neckBottomHalfW) * rawT
        val puffX = plumeStart.x + (funnelTopCenter.x - plumeStart.x) * rawT +
            sin(swirlPhase * 2.4f * PI.toFloat() + i * 1.9f) * spiralW * 0.45f
        val puffR = (16f + 28f * rawT).dp.toPx()
        val puffAlpha = sin(rawT * PI.toFloat()).coerceIn(0f, 1f) * (if (isClosing) 0.58f else 0.42f) * visibility
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.smokeHighlight.copy(alpha = puffAlpha),
                    0.44f to palette.smokeCore.copy(alpha = puffAlpha * 0.72f),
                    0.82f to palette.smokeDeep.copy(alpha = puffAlpha * 0.35f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(puffX, puffY),
                radius = puffR,
            ),
            radius = puffR,
            center = Offset(puffX, puffY),
            blendMode = BlendMode.Screen,
        )
    }

    // 5) Closing Vortex Helical "Laser Lightning" Spiral Rings + Inward Ember Sparks (frame 00:09)
    if (isClosing) {
        val lightningAlpha = (sin(progress * PI.toFloat()) * 0.75f + progress * 0.45f).coerceIn(0f, 1f)
        val ringCount = 3
        val steps = 36
        for (arcIdx in 0 until ringCount) {
            val arcPhase = swirlPhase * 3.4f * PI.toFloat() + arcIdx * (2f * PI.toFloat() / ringCount)
            val arcPath = Path()
            val tStart = 0.04f + arcIdx * 0.06f
            val tEnd = (0.96f - (ringCount - 1 - arcIdx) * 0.05f).coerceAtLeast(tStart + 0.25f)
            for (s in 0..steps) {
                val frac = s / steps.toFloat()
                val t = tStart + (tEnd - tStart) * frac // 0 = top wide rim, 1 = bottom orb crown
                val yBase = funnelTopCenter.y + (plumeStart.y - funnelTopCenter.y) * t
                val xAxis = funnelTopCenter.x + (plumeStart.x - funnelTopCenter.x) * t
                val funnelRadius = (neckTopHalfW * (1f - t) + neckBottomHalfW * t) * (1.04f - 0.10f * arcIdx)
                val turns = 2.35f + arcIdx * 0.35f
                val theta = arcPhase + t * turns * 2f * PI.toFloat()
                // Subtle electric micro-crackle jitter for neon laser-lightning feel
                val crackle = sin(t * 34f + arcPhase * 2.2f + arcIdx * 3.1f) * (2.6f * (1f - t * 0.55f)).dp.toPx()
                val hx = xAxis + cos(theta) * (funnelRadius + crackle)
                val hy = yBase + sin(theta) * (funnelRadius * 0.20f)
                if (s == 0) {
                    arcPath.moveTo(hx, hy)
                } else {
                    arcPath.lineTo(hx, hy)
                }
            }

            // Pass 1: Wide glowing amber-orange outer bloom
            drawPath(
                path = arcPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.smokeCore.copy(alpha = 0.56f * lightningAlpha),
                        palette.smokeHighlight.copy(alpha = 0.72f * lightningAlpha),
                        Color.Transparent,
                    ),
                    startY = minOf(funnelTopCenter.y, plumeStart.y),
                    endY = maxOf(funnelTopCenter.y, plumeStart.y),
                ),
                style = Stroke(width = (8.5f - arcIdx * 1.1f).dp.toPx(), cap = StrokeCap.Round),
                blendMode = BlendMode.Screen,
            )
            // Pass 2: Bright golden neon mid-arc
            drawPath(
                path = arcPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFFFB84D).copy(alpha = 0.82f * lightningAlpha),
                        Color(0xFFFFD88A).copy(alpha = 0.90f * lightningAlpha),
                        Color.Transparent,
                    ),
                    startY = minOf(funnelTopCenter.y, plumeStart.y),
                    endY = maxOf(funnelTopCenter.y, plumeStart.y),
                ),
                style = Stroke(width = (3.1f - arcIdx * 0.35f).dp.toPx(), cap = StrokeCap.Round),
                blendMode = BlendMode.Plus,
            )
            // Pass 3: Razor-sharp incandescent white-gold laser core
            drawPath(
                path = arcPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFFFFBEA).copy(alpha = 0.92f * lightningAlpha),
                        Color(0xFFFFF4D1).copy(alpha = 0.95f * lightningAlpha),
                        Color.Transparent,
                    ),
                    startY = minOf(funnelTopCenter.y, plumeStart.y),
                    endY = maxOf(funnelTopCenter.y, plumeStart.y),
                ),
                style = Stroke(width = (1.35f - arcIdx * 0.15f).dp.toPx(), cap = StrokeCap.Round),
                blendMode = BlendMode.Plus,
            )
        }

        // Spiraling glowing ember sparks pulling down into the orb crown
        val sparkCount = 14
        for (i in 0 until sparkCount) {
            val t = ((1f - progress) * 0.75f + i / sparkCount.toFloat()) % 1f
            val yBase = funnelTopCenter.y + (plumeStart.y - funnelTopCenter.y) * t
            val xAxis = funnelTopCenter.x + (plumeStart.x - funnelTopCenter.x) * t
            val r = (neckTopHalfW * (1f - t) + neckBottomHalfW * t) * (1.08f + 0.32f * sin(i * 3.7f))
            val ang = swirlPhase * 3.8f * PI.toFloat() + i * 2.1f
            val sx = xAxis + cos(ang) * r
            val sy = yBase + sin(ang) * r * 0.24f
            val sparkAlpha = sin(t * PI.toFloat()).coerceIn(0f, 1f) * lightningAlpha
            val sparkR = (1.5f + (i % 3) * 0.7f).dp.toPx()
            drawCircle(
                color = palette.smokeCore.copy(alpha = sparkAlpha * 0.85f),
                radius = sparkR * 2.6f,
                center = Offset(sx, sy),
                blendMode = BlendMode.Screen,
            )
            drawCircle(
                color = Color(0xFFFFF8E2).copy(alpha = sparkAlpha),
                radius = sparkR,
                center = Offset(sx, sy),
                blendMode = BlendMode.Plus,
            )
        }
    } else {
        // Gentle golden swirl ribbons riding up the open smoke column
        for (i in 0 until 2) {
            val phaseOffset = i * PI.toFloat()
            val twist = swirlPhase * 2f * PI.toFloat() + phaseOffset
            val ampTop = boxBoundsPx.width * (0.18f + 0.08f * i) * (0.35f + 0.65f * progress) * neckScale
            val ribbon = Path().apply {
                val sx = plumeStart.x + sin(twist) * 12.dp.toPx()
                moveTo(sx, plumeStart.y)
                cubicTo(
                    x1 = plumeStart.x + cos(twist + 1.0f) * ampTop * 0.45f,
                    y1 = plumeStart.y + spanY * 0.32f,
                    x2 = funnelTopCenter.x - sin(twist + 1.8f) * ampTop * 0.76f,
                    y2 = plumeStart.y + spanY * 0.72f,
                    x3 = funnelTopCenter.x + cos(twist + 2.4f) * ampTop * 0.54f,
                    y3 = funnelTopCenter.y,
                )
            }
            drawPath(
                path = ribbon,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.smokeHighlight.copy(alpha = (0.72f - i * 0.14f) * visibility),
                        Color(0xFFFFF5DC).copy(alpha = (0.48f - i * 0.12f) * visibility),
                        Color.Transparent,
                    ),
                    start = plumeStart,
                    end = funnelTopCenter,
                ),
                style = Stroke(
                    width = (if (isSettledOpen) 2.2f else 3.0f - i * 0.6f).dp.toPx(),
                    cap = StrokeCap.Round,
                ),
                blendMode = BlendMode.Screen,
            )
        }
    }

    // 6) Luminous crown flare anchored at the top of the orb dome
    val flareRadius = (if (isSettledOpen) 34.dp else 46.dp).toPx() + 18.dp.toPx() * (1f - progress)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to palette.smokeHighlight.copy(alpha = 0.62f * visibility),
                0.45f to palette.smokeCore.copy(alpha = 0.34f * visibility),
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
 * Shared outward radial smoke-ring burst drawn when tapping a notification row (frame 00:05).
 * Expands a soft amber-gold ring with ragged smoky lobes and outward streaks that clears smoothly
 * from the center as the Message box transitions in.
 */
fun DrawScope.drawRadialSmokeRingBurst(
    centerPx: Offset,
    maxRadiusPx: Float,
    progress: Float,
    palette: VeilGlassSmokePalette,
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.005f || p >= 0.995f || maxRadiusPx <= 1f) return

    val eased = 1f - (1f - p) * (1f - p)
    val ringRadius = maxRadiusPx * (0.14f + 0.86f * eased)
    val ringAlpha = (sin(p * PI.toFloat()) * 0.85f + (1f - p) * 0.25f).coerceIn(0f, 1f)
    val ringThickness = (22f * (1f - 0.55f * eased)).dp.toPx()

    // Soft smoky outer amber ring clearing cleanly from the center
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color.Transparent,
                0.52f to Color.Transparent,
                0.76f to palette.smokeDeep.copy(alpha = 0.42f * ringAlpha),
                0.88f to palette.smokeHighlight.copy(alpha = 0.72f * ringAlpha),
                1.00f to Color.Transparent,
            ),
            center = centerPx,
            radius = ringRadius + ringThickness,
        ),
        radius = ringRadius + ringThickness,
        center = centerPx,
        blendMode = BlendMode.Screen,
    )

    // Ragged organic smoke lobes + outward-fanning streaks around the expanding perimeter
    val lobeCount = 14
    for (i in 0 until lobeCount) {
        val theta = i * (2f * PI.toFloat() / lobeCount) + p * 0.45f
        val jitter = 0.86f + 0.24f * sin(i * 2.7f + p * 3f)
        val r = ringRadius * jitter
        val cx = centerPx.x + cos(theta) * r
        val cy = centerPx.y + sin(theta) * r * 0.82f
        val puffR = (14f + 12f * (1f - p)).dp.toPx() * (0.78f + 0.30f * cos(i * 1.9f))

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.smokeHighlight.copy(alpha = 0.56f * ringAlpha),
                    0.46f to palette.smokeCore.copy(alpha = 0.42f * ringAlpha),
                    1.00f to Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = puffR,
            ),
            radius = puffR,
            center = Offset(cx, cy),
            blendMode = BlendMode.Screen,
        )

        // Fanning smoky streak extending outward from the ring
        val innerR = (r * 0.76f).coerceAtLeast(4f)
        val outerR = r + (16f + 22f * eased).dp.toPx()
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    palette.smokeHighlight.copy(alpha = 0.55f * ringAlpha),
                    Color.Transparent,
                ),
                start = Offset(centerPx.x + cos(theta) * innerR, centerPx.y + sin(theta) * innerR * 0.82f),
                end = Offset(centerPx.x + cos(theta) * outerR, centerPx.y + sin(theta) * outerR * 0.82f),
            ),
            start = Offset(centerPx.x + cos(theta) * innerR, centerPx.y + sin(theta) * innerR * 0.82f),
            end = Offset(centerPx.x + cos(theta) * outerR, centerPx.y + sin(theta) * outerR * 0.82f),
            strokeWidth = (2.6f * (1f - p * 0.5f)).dp.toPx(),
            cap = StrokeCap.Round,
            blendMode = BlendMode.Plus,
        )
    }

    // Crisp luminous gold inner shockwave rim
    drawCircle(
        color = Color(0xFFFFF4D2).copy(alpha = 0.68f * ringAlpha * (1f - p * 0.35f)),
        radius = ringRadius,
        center = centerPx,
        style = Stroke(width = (2.0f * (1f - p * 0.4f)).dp.toPx()),
        blendMode = BlendMode.Plus,
    )
}

/**
 * Shared swipe-to-dismiss amber smoke trail & ember sparks drawn along a horizontally swiped
 * notification row (frame 00:04). Curls upward and dissipates smoothly as [dissipationProgress]
 * advances from `0f` to `1f`.
 */
fun DrawScope.drawSwipeDismissSmokeTrail(
    dragFraction: Float,
    direction: Float,
    dissipationProgress: Float,
    phase: Float,
    palette: VeilGlassSmokePalette,
) {
    val activeStrength = (dragFraction.coerceIn(0f, 1f) * (1f - dissipationProgress * 0.85f)).coerceIn(0f, 1f)
    if (activeStrength <= 0.01f || size.width <= 1f || size.height <= 1f) return

    val w = size.width
    val h = size.height
    val isSwipingRight = direction >= 0f
    val risePx = dissipationProgress * 26.dp.toPx()
    val angle = phase * 2f * PI.toFloat()

    // Soft warm amber-brown dissolved wake spanning the revealed swipe track
    val trailWidth = (w * (0.28f + 0.72f * dragFraction.coerceIn(0f, 1f))).coerceAtMost(w)
    val startX = if (isSwipingRight) 0f else w - trailWidth
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = if (isSwipingRight) {
                listOf(
                    palette.smokeShadow.copy(alpha = 0.36f * activeStrength),
                    palette.smokeDeep.copy(alpha = 0.48f * activeStrength),
                    palette.smokeCore.copy(alpha = 0.24f * activeStrength),
                    Color.Transparent,
                )
            } else {
                listOf(
                    Color.Transparent,
                    palette.smokeCore.copy(alpha = 0.24f * activeStrength),
                    palette.smokeDeep.copy(alpha = 0.48f * activeStrength),
                    palette.smokeShadow.copy(alpha = 0.36f * activeStrength),
                )
            },
            startX = startX,
            endX = startX + trailWidth,
        ),
        topLeft = Offset(startX, -risePx * 0.25f),
        size = Size(trailWidth, h),
        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
    )

    // Curling amber-orange smoke puffs trailing along the swipe path & lifting upward on dismiss
    val puffCount = 9
    for (i in 0 until puffCount) {
        val frac = i / (puffCount - 1).toFloat()
        val xAlong = if (isSwipingRight) {
            startX + trailWidth * (0.10f + 0.90f * frac)
        } else {
            startX + trailWidth * (0.90f - 0.90f * frac)
        }
        val curlUp = (1f - frac) * 10.dp.toPx() * dragFraction + risePx * (0.65f + 0.55f * (1f - frac))
        val yPos = h * (0.50f + 0.24f * sin(angle + i * 1.45f)) - curlUp
        val puffR = (12f + 14f * (0.45f + 0.55f * frac)).dp.toPx() * (0.75f + 0.35f * dragFraction)
        val alpha = activeStrength * (0.34f + 0.44f * frac)

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.smokeDeep.copy(alpha = alpha * 0.72f),
                    0.60f to palette.smokeShadow.copy(alpha = alpha * 0.36f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(xAlong, yPos + puffR * 0.16f),
                radius = puffR * 1.05f,
            ),
            radius = puffR * 1.05f,
            center = Offset(xAlong, yPos + puffR * 0.16f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to palette.smokeHighlight.copy(alpha = alpha * 0.78f),
                    0.46f to palette.smokeCore.copy(alpha = alpha * 0.54f),
                    1.00f to Color.Transparent,
                ),
                center = Offset(xAlong - puffR * 0.14f, yPos - puffR * 0.16f),
                radius = puffR * 0.90f,
            ),
            radius = puffR * 0.90f,
            center = Offset(xAlong, yPos),
            blendMode = BlendMode.Screen,
        )
    }

    // Wavy golden smoke ribbon trailing from the receding row edge
    val leadingEdgeX = if (isSwipingRight) startX + trailWidth else startX
    val ribbonStart = if (isSwipingRight) startX + 8.dp.toPx() else w - 8.dp.toPx()
    val wispPath = Path().apply {
        moveTo(leadingEdgeX, h * 0.50f - risePx * 0.3f)
        cubicTo(
            x1 = (leadingEdgeX + ribbonStart) * 0.5f,
            y1 = h * (0.20f + 0.15f * sin(angle)) - risePx * 0.7f,
            x2 = (leadingEdgeX + ribbonStart * 2f) / 3f,
            y2 = h * (0.78f + 0.12f * cos(angle + 1.2f)) - risePx,
            x3 = ribbonStart,
            y3 = h * 0.22f - risePx * 1.2f,
        )
    }
    drawPath(
        path = wispPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                palette.smokeHighlight.copy(alpha = 0.65f * activeStrength),
                palette.smokeCore.copy(alpha = 0.52f * activeStrength),
                Color.Transparent,
            ),
        ),
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
        blendMode = BlendMode.Screen,
    )

    // Tiny glowing golden-orange ember sparks drifting along & upward off the swipe trail
    val emberCount = 8
    for (e in 0 until emberCount) {
        val ef = (e + 0.5f) / emberCount.toFloat()
        val ex = if (isSwipingRight) startX + trailWidth * ef else startX + trailWidth * (1f - ef)
        val ey = h * (0.22f + 0.56f * ((sin(e * 3.1f + angle) + 1f) * 0.5f)) - risePx * (0.8f + ef * 0.6f)
        val er = (1.3f + (e % 3) * 0.55f).dp.toPx()
        drawCircle(
            color = palette.smokeCore.copy(alpha = 0.85f * activeStrength),
            radius = er * 2.3f,
            center = Offset(ex, ey),
            blendMode = BlendMode.Screen,
        )
        drawCircle(
            color = Color(0xFFFFF8E2).copy(alpha = 0.95f * activeStrength),
            radius = er,
            center = Offset(ex, ey),
            blendMode = BlendMode.Plus,
        )
    }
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
