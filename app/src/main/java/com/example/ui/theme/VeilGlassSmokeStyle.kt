package com.example.ui.theme

import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Strict Notification Orange Palette (#FF7A00–#FF9E2C luminous amber with deep shadows)
// Reserved EXCLUSIVELY for active notification states.
val VeilNotificationOrangeCore = Color(0xFFFF7A00)
val VeilNotificationAmberHighlight = Color(0xFFFF9E2C)
val VeilNotificationAmberGlow = Color(0xFFFFC875)
val VeilNotificationOrangeDeep = Color(0xFFC24600)
val VeilNotificationOrangeShadow = Color(0xFF3E1200)

// Sheer velvet-charcoal tint layered behind the smoke ribbons and frameless glass stack
val VeilOvercastBackdropTint = Color(0xFF0E1013)

// Default sheer ambient backdrop wisp colors (warm amber/copper silk for Notification/Message boxes)
val VeilBackdropWarmWispAccent = Color(0xFFD69E70)
val VeilBackdropWarmWispSecondary = Color(0xFF384D6B)

// High-contrast luminous cyan-blue smoke palette for Quick Search via the shared VeilGenieSmokeFunnelLayer
val VeilQuickSearchBlueSmokePalette = VeilGlassSmokePalette(
    isNotificationOrange = false,
    smokeHighlight = Color(0xFFB8EBFF),
    smokeCore = Color(0xFF4EB4FF),
    smokeDeep = Color(0xFF1C5AA8),
    smokeShadow = Color(0xFF142642),
    shellFill = Color(0xFF12325C).copy(alpha = 0.22f),
    readingScrim = Color(0xFF06111F).copy(alpha = 0.24f),
    rimBright = Color(0xFFB8EBFF).copy(alpha = 0.90f),
    rimMid = Color(0xFF4BA3FF).copy(alpha = 0.62f),
    rimShadow = Color(0xFF1554B8).copy(alpha = 0.44f),
    outerGlow = Color(0xFF4BA3FF).copy(alpha = 0.30f),
    bevelSpecular = Color(0xFFE6F7FF).copy(alpha = 0.34f),
    effectiveContentColor = Color(0xFFF2F8FF),
)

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

// Amber-green mystic smoke & glass tint tokens for the Bedtime Spotify orb
val VeilOrbAmberGreenSmokeCore = Color(0xFF4F8730)
val VeilOrbAmberGreenGlassTint = Color(0xFF4E7822)
val VeilOrbAmberGreenSmokeShadow = Color(0xFF0E210C)

/**
 * Root composition local driven by [com.example.model.LauncherPreferences.glassBoxEffectEnabled].
 */
val LocalGlassBoxEffectEnabled = compositionLocalOf { true }

/**
 * Shared genie transition timing constants tuned for a smooth, swirling emergence and retraction.
 */
object VeilGenieAnimationSpecs {
    const val OPEN_DURATION_MS = 600
    const val CLOSE_DURATION_MS = 520
    val OpenEasing = CubicBezierEasing(0.20f, 0.82f, 0.24f, 1.0f)
    val CloseEasing = CubicBezierEasing(0.38f, 0.0f, 0.78f, 0.38f)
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

val VeilOrbAmberGreenSmokePalette = OrbSmokePalette(
    highlightColor = Color(0xFFE5DF7A),
    midColor = Color(0xFF9FB83B),
    coreColor = VeilOrbAmberGreenSmokeCore,
    deepColor = Color(0xFF28501E),
    shadowColor = VeilOrbAmberGreenSmokeShadow,
    incandescentCenterColor = Color(0xFFF3F0B5),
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
 * Returns a [State] holding monotonically increasing continuous elapsed seconds driven by
 * [withFrameNanos] only while [VeilOrbSmokeAnimationController.isAnimationRunning] is `true`.
 * Eliminates periodic modulo wrap jumps so rising volumetric smoke flows endlessly and freezes
 * cleanly on `ACTION_SCREEN_OFF`, resuming from the exact timestamp on `ACTION_SCREEN_ON`.
 */
@Composable
fun rememberContinuousSmokeTimeSeconds(
    speedScale: Float = 1f,
): State<Double> {
    val isRunning by VeilOrbSmokeAnimationController.isAnimationRunningFlow.collectAsState()
    val elapsedState = remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(isRunning, speedScale) {
        if (!isRunning || speedScale <= 0f) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaNanos = (frameTimeNanos - lastFrameNanos).coerceIn(0L, 100_000_000L)
                    elapsedState.doubleValue += (deltaNanos.toDouble() / 1_000_000_000.0) * speedScale.toDouble()
                }
                lastFrameNanos = frameTimeNanos
            }
        }
    }

    return elapsedState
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
    isFreestanding: Boolean = false,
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
        isFreestanding && isHighlighted && isNotificationOrange -> VeilNotificationAmberHighlight.copy(alpha = 0.28f)
        isFreestanding && isNotificationOrange -> Color(0xFFFFD89E).copy(alpha = 0.15f)
        isHighlighted && isNotificationOrange -> VeilNotificationAmberHighlight.copy(alpha = 0.24f)
        isHighlighted -> Color.White.copy(alpha = 0.18f)
        isNotificationOrange -> Color(0xFFFFE7C2).copy(alpha = 0.11f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val baseFillBottom = when {
        tintOverride != null -> lerp(tintOverride, Color.Black, 0.12f)
        isFreestanding && isHighlighted && isNotificationOrange -> VeilNotificationOrangeCore.copy(alpha = 0.22f)
        isFreestanding && isNotificationOrange -> Color(0xFF281608).copy(alpha = 0.34f)
        isHighlighted && isNotificationOrange -> VeilNotificationOrangeCore.copy(alpha = 0.18f)
        isHighlighted -> palette.smokeCore.copy(alpha = 0.14f)
        isNotificationOrange -> VeilNotificationOrangeCore.copy(alpha = 0.08f)
        else -> palette.smokeShadow.copy(alpha = 0.12f)
    }
    val outerRimColor = when {
        isHighlighted && isNotificationOrange -> VeilNotificationAmberHighlight.copy(alpha = 0.88f)
        isFreestanding && isNotificationOrange -> Color(0xFFFFD180).copy(alpha = 0.56f)
        isHighlighted -> palette.rimBright.copy(alpha = 0.72f)
        isNotificationOrange -> Color(0xFFFFD8A3).copy(alpha = 0.28f)
        else -> palette.rimBright.copy(alpha = 0.24f)
    }
    val scrimOverlayColor = if (isFreestanding && isNotificationOrange) {
        Color(0xFF1A1109).copy(alpha = if (adaptive.isOverrideActive) 0.36f else 0.26f)
    } else {
        Color.Transparent
    }

    val shadowMod = if (isFreestanding) {
        this.drawWithCache {
            val cornerPx = 18.dp.toPx()
            val shadowSpreadPx = 6.dp.toPx()
            val shadowOffsetY = 4.dp.toPx()
            val glowSpreadPx = 5.dp.toPx()
            onDrawBehind {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        center = Offset(center.x, center.y + shadowOffsetY),
                        radius = maxOf(size.width, size.height) * 0.62f + shadowSpreadPx,
                    ),
                    topLeft = Offset(-shadowSpreadPx, -shadowSpreadPx + shadowOffsetY),
                    size = Size(size.width + shadowSpreadPx * 2f, size.height + shadowSpreadPx * 2f),
                    cornerRadius = CornerRadius(cornerPx + shadowSpreadPx, cornerPx + shadowSpreadPx),
                )
                if (isNotificationOrange) {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                VeilNotificationAmberHighlight.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = maxOf(size.width, size.height) * 0.58f + glowSpreadPx,
                        ),
                        topLeft = Offset(-glowSpreadPx, -glowSpreadPx),
                        size = Size(size.width + glowSpreadPx * 2f, size.height + glowSpreadPx * 2f),
                        cornerRadius = CornerRadius(cornerPx + glowSpreadPx, cornerPx + glowSpreadPx),
                    )
                }
            }
        }
    } else {
        this
    }

    return shadowMod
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
                    0.00f to Color.White.copy(
                        alpha = when {
                            isHighlighted -> 0.56f
                            isFreestanding -> 0.52f
                            else -> 0.42f
                        },
                    ),
                    0.42f to if (isFreestanding && isNotificationOrange) {
                        Color(0xFFFFD898).copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.12f)
                    },
                    0.75f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to outerRimColor,
                    0.48f to if (isFreestanding && isNotificationOrange) {
                        VeilNotificationAmberHighlight.copy(alpha = 0.34f)
                    } else {
                        outerRimColor.copy(alpha = outerRimColor.alpha * 0.50f)
                    },
                    1.00f to if (isFreestanding && isNotificationOrange) {
                        Color(0xFFFFC978).copy(alpha = 0.26f)
                    } else {
                        palette.rimShadow.copy(alpha = 0.22f)
                    },
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val bevelStrokePx = (if (isFreestanding) 1.9.dp else 1.6.dp).toPx()
            val rimStrokePx = (if (isHighlighted) 1.25.dp else if (isFreestanding) 1.05.dp else 0.85.dp).toPx()

            onDrawWithContent {
                drawOutline(outline = outline, brush = fillBrush)
                if (scrimOverlayColor.alpha > 0.005f) {
                    drawOutline(outline = outline, color = scrimOverlayColor)
                }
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
 * Reusable genie open/close atmospheric smoke plume and closing vortex rendered across the full
 * unclipped overlay above the blurred overcast backdrop.
 *
 * Uses a continuous domain-warped multi-octave AGSL [RuntimeShader] on Android 13+ hardware
 * canvases (matching [com.example.wallpaper.VolumetricCloudShader]) with a feathered multi-lobe
 * Canvas fallback on API < 33 or software canvases (matching
 * [com.example.wallpaper.TopLuminanceWeatherRules]).
 */
@Composable
fun VeilGenieSmokeFunnelLayer(
    progress: Float,
    isClosing: Boolean,
    orbOriginPx: Offset,
    boxBoundsPx: Rect,
    palette: VeilGlassSmokePalette,
    modifier: Modifier = Modifier,
    elapsedTimeSec: Double = 0.0,
    isSettledOpen: Boolean = false,
) {
    if (progress <= 0.005f) return
    val p = progress.coerceIn(0f, 1f)
    val burstCurve = sin(p * PI.toFloat()).coerceIn(0f, 1f)
    val ongoingDriftAlpha = 0.88f
    val plumeVisibility = when {
        isSettledOpen -> ongoingDriftAlpha
        isClosing -> (ongoingDriftAlpha * p + 0.24f * burstCurve).coerceIn(0f, 1f)
        else -> (ongoingDriftAlpha * p + 0.26f * burstCurve).coerceIn(0f, 1f)
    }
    if (plumeVisibility <= 0.01f) return

    val plumeRenderer = remember { GenieSmokePlumeRenderer() }
    DisposableEffect(plumeRenderer) {
        onDispose { plumeRenderer.release() }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val timeSec = elapsedTimeSec.toFloat()
        val pxPerDp = density.coerceAtLeast(1f)
        val boxCenter = boxBoundsPx.center
        val origin = Offset(
            x = orbOriginPx.x,
            y = orbOriginPx.y.coerceAtMost(size.height),
        )

        // 1) Full-viewport sheer folded silk smoke ribbons rising continuously from the orb.
        drawIntoCanvas { composeCanvas ->
            plumeRenderer.drawPlume(
                canvas = composeCanvas.nativeCanvas,
                width = size.width,
                height = size.height,
                pxPerDp = pxPerDp,
                elapsedSec = timeSec,
                orbOrigin = origin,
                boxBounds = boxBoundsPx,
                progress = p,
                isClosing = isClosing,
                visibility = plumeVisibility,
                palette = palette,
            )
        }

        // 2) Fine wispy silk tendrils curling softly from the orb rim into the lower ribbon fold
        //    (no glowing fireball core or ember sparks, preserving Screenshot 1's ethereal look).
        val orbDomeR = 30.dp.toPx()
        val tendrilCount = 4
        val tendrilAlphaScale = plumeVisibility * (0.24f + 0.76f * p)
        val tendrilStrokeCore = if (palette.isNotificationOrange) Color(0xFFD89A6C) else palette.smokeCore
        val tendrilStrokeEdge = if (palette.isNotificationOrange) Color(0xFFF3CCA2) else palette.smokeHighlight
        for (tIdx in 0 until tendrilCount) {
            val side = if (tIdx % 2 == 0) -1f else 1f
            val baseAngle = -PI.toFloat() * 0.5f + side * (0.22f + (tIdx / 2) * 0.34f)
            val swayPhase = timeSec * (0.62f + (tIdx % 3) * 0.14f) + tIdx * 1.63f
            val startR = orbDomeR * (0.30f + 0.22f * ((tIdx % 2)))
            val startPt = Offset(
                x = origin.x + cos(baseAngle) * startR,
                y = origin.y + sin(baseAngle) * startR * 0.65f,
            )
            val ctrl1 = Offset(
                x = origin.x + side * orbDomeR * (0.62f + 0.32f * sin(swayPhase)),
                y = origin.y - orbDomeR * (0.66f + 0.22f * cos(swayPhase * 0.8f)),
            )
            val ctrl2 = Offset(
                x = origin.x + side * orbDomeR * (1.08f + 0.42f * cos(swayPhase + 0.85f)),
                y = origin.y - orbDomeR * (1.72f + 0.38f * sin(swayPhase * 0.65f)),
            )
            val endPt = Offset(
                x = origin.x + side * orbDomeR * (0.82f + 0.58f * sin(swayPhase * 0.55f + 1.15f)),
                y = origin.y - orbDomeR * (3.05f + 0.55f * (tIdx % 2)),
            )
            val tendrilPath = Path().apply {
                moveTo(startPt.x, startPt.y)
                cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, endPt.x, endPt.y)
            }
            drawPath(
                path = tendrilPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        tendrilStrokeEdge.copy(alpha = 0.13f * tendrilAlphaScale),
                        tendrilStrokeCore.copy(alpha = 0.11f * tendrilAlphaScale),
                        Color.Transparent,
                    ),
                    startY = endPt.y,
                    endY = startPt.y,
                ),
                style = Stroke(width = (3.4f - (tIdx % 2) * 0.9f).dp.toPx(), cap = StrokeCap.Round),
                blendMode = BlendMode.Screen,
            )
        }

        // 4) Closing vortex helical arcs spiraling the retreating plume smoothly back into the orb.
        if (isClosing) {
            val plumeStart = Offset(origin.x, (origin.y - 22.dp.toPx()).coerceAtLeast(boxBoundsPx.center.y))
            val funnelTopY = boxBoundsPx.top + boxBoundsPx.height * (0.35f + 0.45f * (1f - p))
            val funnelTopCenter = Offset(boxCenter.x, funnelTopY)
            val neckTopHalfW = boxBoundsPx.width * (0.12f + 0.34f * p) * 1.05f
            val neckBottomHalfW = 18.dp.toPx() * (0.58f + 0.42f * (1f - p))
            val lightningAlpha = (burstCurve * 0.78f + p * 0.35f).coerceIn(0f, 1f)
            val vortexAngle = timeSec * 4.2f + (1f - p) * 8.5f
            val ringCount = 3
            val steps = 36

            for (arcIdx in 0 until ringCount) {
                val arcPhase = vortexAngle + arcIdx * (2f * PI.toFloat() / ringCount)
                val arcPath = Path()
                val tStart = 0.04f + arcIdx * 0.06f
                val tEnd = (0.96f - (ringCount - 1 - arcIdx) * 0.05f).coerceAtLeast(tStart + 0.25f)
                for (s in 0..steps) {
                    val frac = s / steps.toFloat()
                    val t = tStart + (tEnd - tStart) * frac
                    val yBase = funnelTopCenter.y + (plumeStart.y - funnelTopCenter.y) * t
                    val xAxis = funnelTopCenter.x + (plumeStart.x - funnelTopCenter.x) * t
                    val funnelRadius = (neckTopHalfW * (1f - t) + neckBottomHalfW * t) * (1.02f - 0.10f * arcIdx)
                    val turns = 2.35f + arcIdx * 0.35f
                    val theta = arcPhase + t * turns * 2f * PI.toFloat()
                    val crackle = sin(t * 32f + arcPhase * 2.1f + arcIdx * 3.1f) * (2.2f * (1f - t * 0.55f)).dp.toPx()
                    val hx = xAxis + cos(theta) * (funnelRadius + crackle)
                    val hy = yBase + sin(theta) * (funnelRadius * 0.20f)
                    if (s == 0) {
                        arcPath.moveTo(hx, hy)
                    } else {
                        arcPath.lineTo(hx, hy)
                    }
                }

                drawPath(
                    path = arcPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.smokeCore.copy(alpha = 0.52f * lightningAlpha),
                            palette.smokeHighlight.copy(alpha = 0.68f * lightningAlpha),
                            Color.Transparent,
                        ),
                        startY = minOf(funnelTopCenter.y, plumeStart.y),
                        endY = maxOf(funnelTopCenter.y, plumeStart.y),
                    ),
                    style = Stroke(width = (7.2f - arcIdx * 1.0f).dp.toPx(), cap = StrokeCap.Round),
                    blendMode = BlendMode.Screen,
                )
                drawPath(
                    path = arcPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.smokeHighlight.copy(alpha = 0.85f * lightningAlpha),
                            (if (palette.isNotificationOrange) {
                                Color(0xFFFFF4D1)
                            } else {
                                lerp(palette.smokeHighlight, Color.White, 0.72f)
                            }).copy(alpha = 0.90f * lightningAlpha),
                            Color.Transparent,
                        ),
                        startY = minOf(funnelTopCenter.y, plumeStart.y),
                        endY = maxOf(funnelTopCenter.y, plumeStart.y),
                    ),
                    style = Stroke(width = (2.1f - arcIdx * 0.25f).dp.toPx(), cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus,
                )
            }
        }
    }
}

/**
 * Reusable zero-allocation volumetric rising smoke plume renderer modeled after
 * [com.example.wallpaper.VolumetricCloudShader]. Uses domain-warped multi-octave billow FBM
 * AGSL on API 33+ hardware canvases and sculpted feathered multi-lobe Canvas wisps on API < 33
 * or software canvases. All motion is driven by monotonically increasing elapsed seconds so the
 * smoke never visibly resets or loops.
 */
private class GenieSmokePlumeRenderer {

    private var runtimeShader: RuntimeShader? = null
    private var shaderInitFailed = false
    private val agslPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        color = android.graphics.Color.WHITE
        alpha = 255
    }

    // Feathered Canvas fallback resources (allocated lazily only if AGSL is unavailable).
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }
    private val fallbackMatrix = Matrix()
    private val fallbackMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        isDither = true
    }
    private val verticalMaskShader = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            0x00FFFFFF,
            0x36FFFFFF,
            0x8EFFFFFF.toInt(),
            0xDCFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
            0xFFFFFFFF.toInt(),
        ),
        floatArrayOf(0.0f, 0.12f, 0.30f, 0.56f, 0.84f, 1.0f),
        Shader.TileMode.CLAMP,
    )
    private var cachedFallbackKey: Long = 0L
    private var cachedShadowShader: RadialGradient? = null
    private var cachedDeepShader: RadialGradient? = null
    private var cachedCoreShader: RadialGradient? = null
    private var cachedHighlightShader: RadialGradient? = null

    fun drawPlume(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        pxPerDp: Float,
        elapsedSec: Float,
        orbOrigin: Offset,
        boxBounds: Rect,
        progress: Float,
        isClosing: Boolean,
        visibility: Float,
        palette: VeilGlassSmokePalette,
    ) {
        if (visibility <= 0.005f || width <= 1f || height <= 1f) return
        val safeTime = if (elapsedSec.isFinite()) elapsedSec else 0f
        val safeDensity = if (pxPerDp.isFinite() && pxPerDp > 0.5f) pxPerDp else 1f

        val shadowC: Color
        val deepC: Color
        val coreC: Color
        val highlightC: Color
        if (palette.isNotificationOrange) {
            // Muted slate-blue shadow wisps + silky toasted copper/peach ribbon edges matching Screenshot 1
            shadowC = Color(0xFF2B3B52)
            deepC = Color(0xFF8C5638)
            coreC = Color(0xFFD69464)
            highlightC = Color(0xFFF5CBA0)
        } else {
            shadowC = palette.smokeShadow
            deepC = palette.smokeDeep
            coreC = palette.smokeCore
            highlightC = palette.smokeHighlight
        }

        if (renderAgslIfSupported(
                canvas = canvas,
                width = width,
                height = height,
                pxPerDp = safeDensity,
                elapsedSec = safeTime,
                orbOrigin = orbOrigin,
                boxBounds = boxBounds,
                progress = progress,
                isClosing = isClosing,
                visibility = visibility,
                shadowColor = shadowC,
                deepColor = deepC,
                coreColor = coreC,
                highlightColor = highlightC,
            )
        ) {
            return
        }

        drawFeatheredCanvasFallback(
            canvas = canvas,
            width = width,
            height = height,
            pxPerDp = safeDensity,
            elapsedSec = safeTime,
            orbOrigin = orbOrigin,
            boxBounds = boxBounds,
            progress = progress,
            isClosing = isClosing,
            visibility = visibility,
            shadowColor = shadowC,
            deepColor = deepC,
            coreColor = coreC,
            highlightColor = highlightC,
        )
    }

    private fun renderAgslIfSupported(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        pxPerDp: Float,
        elapsedSec: Float,
        orbOrigin: Offset,
        boxBounds: Rect,
        progress: Float,
        isClosing: Boolean,
        visibility: Float,
        shadowColor: Color,
        deepColor: Color,
        coreColor: Color,
        highlightColor: Color,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!canvas.isHardwareAccelerated || shaderInitFailed) return false

        val shader = runtimeShader ?: runCatching {
            RuntimeShader(AGSL_PLUME_SOURCE)
        }.getOrNull().also { created ->
            if (created == null) {
                shaderInitFailed = true
            } else {
                runtimeShader = created
            }
        } ?: return false

        return runCatching {
            shader.setFloatUniform("resolution", width, height)
            shader.setFloatUniform("pxPerDp", pxPerDp)
            shader.setFloatUniform("time", elapsedSec)
            shader.setFloatUniform("orbOrigin", orbOrigin.x, orbOrigin.y)
            shader.setFloatUniform(
                "boxBounds",
                boxBounds.left,
                boxBounds.top,
                boxBounds.right,
                boxBounds.bottom,
            )
            shader.setFloatUniform("progress", progress.coerceIn(0f, 1f))
            shader.setFloatUniform("isClosing", if (isClosing) 1f else 0f)
            shader.setFloatUniform("visibility", visibility.coerceIn(0f, 1f))
            shader.setFloatUniform("shadowColor", shadowColor.red, shadowColor.green, shadowColor.blue)
            shader.setFloatUniform("deepColor", deepColor.red, deepColor.green, deepColor.blue)
            shader.setFloatUniform("coreColor", coreColor.red, coreColor.green, coreColor.blue)
            shader.setFloatUniform("highlightColor", highlightColor.red, highlightColor.green, highlightColor.blue)
            agslPaint.shader = shader
            canvas.drawRect(0f, 0f, width, height, agslPaint)
            agslPaint.shader = null
            true
        }.getOrElse {
            agslPaint.shader = null
            shaderInitFailed = true
            false
        }
    }

    private fun drawFeatheredCanvasFallback(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        pxPerDp: Float,
        elapsedSec: Float,
        orbOrigin: Offset,
        boxBounds: Rect,
        progress: Float,
        isClosing: Boolean,
        visibility: Float,
        shadowColor: Color,
        deepColor: Color,
        coreColor: Color,
        highlightColor: Color,
    ) {
        ensureFallbackShaders(shadowColor, deepColor, coreColor, highlightColor)
        val shadowS = cachedShadowShader ?: return
        val deepS = cachedDeepShader ?: return
        val coreS = cachedCoreShader ?: return
        val highlightS = cachedHighlightShader ?: return

        val p = progress.coerceIn(0f, 1f)
        val minDim = minOf(width, height)
        val activeCrestFrac = if (isClosing) {
            (p * 1.15f).coerceIn(0.05f, 1.0f)
        } else {
            (p * 1.25f).coerceIn(0.08f, 1.0f)
        }

        val saveCount = canvas.saveLayer(0f, 0f, width, height, null)
        try {
            // Full-height sheer overlapping incense-smoke ribbons spanning bottom through top crest.
            val ribbonCount = 26
            for (i in 0 until ribbonCount) {
                val periodSec = 8.8f + (i % 5) * 1.45f
                val rawLife = (elapsedSec / periodSec) + (i * 0.618034f)
                val life = rawLife - kotlin.math.floor(rawLife)
                if (life > activeCrestFrac + 0.14f) continue

                val birthFade = (life / 0.12f).coerceIn(0f, 1f)
                val topDissolve = (1f - ((life - 0.78f) / 0.22f)).coerceIn(0f, 1f)
                val crestMask = if (life > activeCrestFrac) {
                    (1f - (life - activeCrestFrac) / 0.14f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val lifeAlpha = birthFade * topDissolve * crestMask * visibility
                if (lifeAlpha <= 0.01f) continue

                val sideAlt = if (i % 2 == 0) -1f else 1f
                val sCurveX = sin(life * 5.2f + i * 0.9f) * width * 0.18f +
                    cos(elapsedSec * 0.22f + i * 1.7f) * width * 0.08f
                val spreadX = sideAlt * width * (0.06f + 0.22f * ((i % 4) / 3f))
                val cx = (width * 0.50f + spreadX + sCurveX) * (if (isClosing) (0.45f + 0.55f * p) else 1f) +
                    orbOrigin.x * (if (isClosing) (0.55f * (1f - p)) else 0f)
                val cy = height * (1.06f - life * 1.18f * activeCrestFrac)

                // Slender angled veil lobes rather than thick round cloud blobs
                val rx = minDim * (0.14f + 0.16f * ((i % 3) / 2f))
                val ry = minDim * (0.28f + 0.20f * sin(life * PI.toFloat()))
                val angleDeg = sideAlt * (18f + 22f * sin(life * 3.8f + i)) + sin(elapsedSec * 0.18f + i) * 10f

                if (i % 4 == 0) {
                    drawFeatheredEllipse(canvas, cx - rx * 0.12f, cy - ry * 0.08f, rx * 1.15f, ry * 1.05f, angleDeg, shadowS, (0.20f * lifeAlpha).coerceIn(0f, 0.26f))
                }
                drawFeatheredEllipse(canvas, cx, cy, rx * 0.72f, ry, angleDeg, deepS, (0.22f * lifeAlpha).coerceIn(0f, 0.28f))
                drawFeatheredEllipse(canvas, cx - rx * 0.10f, cy - ry * 0.08f, rx * 0.40f, ry * 0.92f, angleDeg - sideAlt * 6f, coreS, (0.24f * lifeAlpha).coerceIn(0f, 0.30f))
                if (i % 2 == 0) {
                    drawFeatheredEllipse(canvas, cx - rx * 0.16f, cy - ry * 0.10f, rx * 0.18f, ry * 0.80f, angleDeg + 5f, highlightS, (0.26f * lifeAlpha).coerceIn(0f, 0.32f))
                }
            }

            // Gentle top & bottom edge feathering so the ribbons bleed naturally past the viewport
            fallbackMatrix.reset()
            fallbackMatrix.setScale(1f, height)
            verticalMaskShader.setLocalMatrix(fallbackMatrix)
            fallbackMaskPaint.shader = verticalMaskShader
            canvas.drawRect(0f, 0f, width, height, fallbackMaskPaint)
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun drawFeatheredEllipse(
        canvas: android.graphics.Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        angleDeg: Float,
        shader: Shader,
        alpha: Float,
    ) {
        val alphaByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaByte <= 0 || rx <= 0.5f || ry <= 0.5f) return

        fallbackPaint.shader = shader
        fallbackPaint.color = android.graphics.Color.WHITE
        fallbackPaint.alpha = alphaByte
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)
        fallbackMatrix.reset()
        fallbackMatrix.setScale(rx, ry)
        shader.setLocalMatrix(fallbackMatrix)
        canvas.drawOval(-rx, -ry, rx, ry, fallbackPaint)
        canvas.restore()
        fallbackPaint.shader = null
    }

    private fun ensureFallbackShaders(
        shadowColor: Color,
        deepColor: Color,
        coreColor: Color,
        highlightColor: Color,
    ) {
        val key = (shadowColor.value.toLong() xor (deepColor.value.toLong() shl 7) xor (coreColor.value.toLong() shl 15) xor (highlightColor.value.toLong() shl 23))
        if (cachedFallbackKey == key && cachedShadowShader != null) return
        cachedFallbackKey = key
        cachedShadowShader = makeFeatheredRadial(shadowColor, intArrayOf(0xC8, 0x76, 0x26, 0x00), floatArrayOf(0f, 0.30f, 0.62f, 1f))
        cachedDeepShader = makeFeatheredRadial(deepColor, intArrayOf(0xDC, 0x90, 0x38, 0x0C, 0x00), floatArrayOf(0f, 0.34f, 0.66f, 0.86f, 1f))
        cachedCoreShader = makeFeatheredRadial(coreColor, intArrayOf(0xF2, 0xB0, 0x52, 0x14, 0x00), floatArrayOf(0f, 0.28f, 0.58f, 0.80f, 1f))
        cachedHighlightShader = makeFeatheredRadial(highlightColor, intArrayOf(0xDC, 0x8E, 0x34, 0x0A, 0x00), floatArrayOf(0f, 0.28f, 0.60f, 0.84f, 1f))
    }

    private fun makeFeatheredRadial(
        color: Color,
        alphas: IntArray,
        stops: FloatArray,
    ): RadialGradient {
        val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
        val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
        val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
        val rgb = (r shl 16) or (g shl 8) or b
        val colors = IntArray(alphas.size) { idx -> (alphas[idx] shl 24) or rgb }
        return RadialGradient(0f, 0f, 1f, colors, stops, Shader.TileMode.CLAMP)
    }

    fun release() {
        runtimeShader = null
        cachedShadowShader = null
        cachedDeepShader = null
        cachedCoreShader = null
        cachedHighlightShader = null
        cachedFallbackKey = 0L
    }

    companion object {
        /**
         * Continuous domain-warped multi-octave rising smoke plume AGSL shader modeled directly
         * after [com.example.wallpaper.VolumetricCloudShader.AGSL_SOURCE]. Outputs premultiplied
         * RGBA over the full screen so wisps drift high over clock/weather widgets and dynamic
         * weather before dissolving organically at the sides and upper crest.
         */
        private const val AGSL_PLUME_SOURCE: String = """
            uniform float2 resolution;
            uniform float pxPerDp;
            uniform float time;
            uniform float2 orbOrigin;
            uniform float4 boxBounds;
            uniform float progress;
            uniform float isClosing;
            uniform float visibility;
            uniform float3 shadowColor;
            uniform float3 deepColor;
            uniform float3 coreColor;
            uniform float3 highlightColor;

            float hash12(float2 p) {
                float3 p3 = fract(float3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
            }

            float vnoise(float2 x) {
                float2 i = floor(x);
                float2 f = fract(x);
                float2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
                float a = hash12(i);
                float b = hash12(i + float2(1.0, 0.0));
                float c = hash12(i + float2(0.0, 1.0));
                float d = hash12(i + float2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            float2 rotOctave(float2 v) {
                return float2(v.x * 0.80 - v.y * 0.60, v.x * 0.60 + v.y * 0.80);
            }

            float smoothFbm3(float2 p) {
                float sum = 0.0;
                float amp = 0.54;
                for (int i = 0; i < 3; i++) {
                    sum += amp * vnoise(p);
                    p = rotOctave(p) * 2.04 + float2(17.3, 9.7);
                    amp *= 0.50;
                }
                return sum / 0.945;
            }

            // Sharp caustic membrane ridge field reproducing layered silk incense smoke folds.
            float silkRidgeFbm(float2 p) {
                float sum = 0.0;
                float amp = 0.56;
                float norm = 0.0;
                for (int i = 0; i < 4; i++) {
                    float n = vnoise(p);
                    float ridge = 1.0 - abs(2.0 * n - 1.0);
                    float sharp = ridge * ridge * ridge;
                    sum += amp * mix(ridge, sharp, 0.68);
                    norm += amp;
                    p = rotOctave(p) * 2.02 + float2(13.1, 7.4);
                    amp *= 0.48;
                }
                return sum / norm;
            }

            // Evaluates a single thin swirling veil sheet whose bright caustic contour folds
            // over softly while remaining transparent in its interior.
            float evalVeilSheet(float2 q, float freq, float phase, float sharpness) {
                float n = smoothFbm3(q * freq + float2(phase, phase * 0.63));
                float fold = clamp(1.0 - abs(2.0 * fract(n * 2.35 + q.x * 0.24) - 1.0), 0.0001, 1.0);
                float edge = pow(fold, sharpness);
                float body = pow(fold, 1.45) * 0.22;
                return clamp(edge * 0.92 + body, 0.0, 1.0);
            }

            half4 main(float2 fragCoord) {
                float2 res = max(resolution, float2(1.0));
                float d = max(pxPerDp, 1.0);
                float2 uv = fragCoord / res;
                float aspect = res.x / res.y;

                if (visibility <= 0.002) {
                    return half4(0.0);
                }

                float prog = clamp(progress, 0.0, 1.0);
                float closing = clamp(isClosing, 0.0, 1.0);
                float2 origin = float2(orbOrigin.x, min(orbOrigin.y, res.y));

                // Full-viewport open/close vertical sweep (no tight cutoff above the notification box),
                // matching the tall vertical scale of Screenshot 1.
                float crestReach = mix(smoothstep(0.0, 0.88, prog), sqrt(prog), closing);
                float topLimitY = mix(res.y * 1.04, -res.y * 0.08, crestReach);
                float topReveal = smoothstep(topLimitY - res.y * 0.14, topLimitY + res.y * 0.12, fragCoord.y);

                // Smoothly pull the full-height ribbons inward toward the orb only while closing.
                float boxCenterX = 0.5 * (boxBounds.x + boxBounds.z);
                float openAnchorX = mix(res.x * 0.50, boxCenterX, 0.18);
                float closePinch = mix(1.0, 0.36 + 0.64 * smoothstep(0.0, 0.88, prog), closing);
                float anchorX = mix(openAnchorX, origin.x, closing * (1.0 - smoothstep(0.15, 0.95, prog)) * 0.65);

                // Tall graceful S-curve centerline flowing from bottom up past the top crest.
                float rise = time * 0.105;
                float drift = time * 0.042;
                float yFromTop = uv.y;
                float sCurve = (
                    sin(yFromTop * 4.4 + drift * 2.2) * 0.10 +
                    cos(yFromTop * 2.1 - drift * 1.4 + 0.8) * 0.06
                );
                float centerX = anchorX + sCurve * res.x * 0.65;
                float dxNorm = (uv.x - (centerX / res.x)) * aspect;

                // Two-stage curl-like domain warp producing sweeping silk loops like Screenshot 1.
                float2 baseP = float2(dxNorm * 1.68, (uv.y - 0.48) * 1.72);
                float2 warp1 = float2(
                    smoothFbm3(baseP * 0.92 + float2(drift * 0.85, rise * 0.85 + 1.7)),
                    smoothFbm3(baseP * 0.92 + float2(4.9 - drift * 0.68, rise * 0.72 + 3.4))
                );
                float2 q1 = baseP + (warp1 - 0.5) * 1.38;

                float2 warp2 = float2(
                    smoothFbm3(q1 * 1.28 + float2(2.3 - drift * 0.55, rise * 1.05)),
                    smoothFbm3(q1 * 1.28 + float2(7.1 + drift * 0.50, rise * 0.92 + 5.2))
                );
                float2 q2 = q1 + (warp2 - 0.5) * 0.88 + float2(0.0, rise * 0.42);

                // Primary and secondary intersecting caustic silk ribbons.
                float ribbonMain = evalVeilSheet(q2, 0.95, 0.4 + drift * 0.3, 4.6);
                float ribbonCross = evalVeilSheet(float2(-q2.x * 0.92, q2.y * 1.08) + float2(2.4, -1.1), 1.18, 3.7 - drift * 0.25, 5.4);
                float causticCrest = silkRidgeFbm(q2 * 1.45 + float2(0.6, rise * 0.65));
                float fineFold = pow(clamp(causticCrest, 0.0001, 1.0), 2.15);

                // Cool slate-blue atmospheric shadow smoke tucked behind upper-center and mid-lower folds.
                float slateField = smoothFbm3(q1 * 0.85 + float2(5.2, rise * 0.58 + 2.1));
                float slateRibbon = evalVeilSheet(q1 * float2(0.88, 1.02) + float2(-1.4, 0.6), 0.78, 2.2, 2.8);
                float slateSmoke = clamp(slateRibbon * 0.65 + smoothstep(0.42, 0.82, slateField) * 0.35, 0.0, 1.0);

                // Asymmetric full-height spatial silhouette matching Screenshot 1:
                // - wide looping canopy in upper 45%,
                // - airy dark negative-space pocket in the mid-lower center (uv.y ~ 0.52..0.72),
                // - drifting lower-left & lower-right curling tendrils toward the bottom corners.
                float uY = (uv.y - 0.23) / 0.26;
                float upperCanopy = exp(-(uY * uY)) *
                    (1.0 - smoothstep(0.18 * closePinch, 0.50 * closePinch, abs(dxNorm - 0.02)));
                float lY = (uv.y - 0.78) / 0.28;
                float lX = (uv.x - 0.22 + 0.08 * sin(uv.y * 6.0 + drift * 2.0)) / (0.24 * closePinch);
                float sideTendrilLeft = exp(-(lY * lY + lX * lX));
                float rY = (uv.y - 0.74) / 0.30;
                float rX = (uv.x - 0.68 - 0.08 * cos(uv.y * 5.2 - drift * 1.8)) / (0.26 * closePinch);
                float sideTendrilRight = exp(-(rY * rY + rX * rX));
                float centralPillar = (1.0 - smoothstep(0.14 * closePinch, 0.44 * closePinch, abs(dxNorm))) *
                    (0.76 + 0.24 * smoothstep(0.0, 0.45, 1.0 - abs(uv.y - 0.44)));

                // Gentle dark hollow window in mid-lower center so the wallpaper & cards breathe clearly.
                float2 hollowDelta = float2((uv.x - 0.48) / 0.28, (uv.y - 0.60) / 0.16);
                float hollowPocket = 1.0 - 0.58 * exp(-dot(hollowDelta, hollowDelta) * 1.25);

                // Subtle vertical vignette so edges melt softly with zero hard border.
                float horizFade = 1.0 - smoothstep(0.32, 0.58, abs(uv.x - 0.5));
                float topEdgeSoft = smoothstep(-0.04, 0.08, uv.y);
                float bottomEdgeSoft = 1.0 - smoothstep(0.92, 1.04, uv.y);

                float macroShape = clamp(max(max(upperCanopy * 1.05, centralPillar * 0.78), max(sideTendrilLeft, sideTendrilRight)), 0.0, 1.0);
                float env = macroShape * hollowPocket * (0.48 + 0.52 * horizFade) * topEdgeSoft * bottomEdgeSoft * topReveal;

                // Subtle directional key light from upper-left to crisp the curled ribbon rims.
                float2 lightStep = float2(-0.032, -0.040);
                float ribbonLitSample = evalVeilSheet(q2 + lightStep, 0.95, 0.4 + drift * 0.3, 4.6);
                float slopeLit = clamp((ribbonMain - ribbonLitSample) * 2.2, -0.25, 0.65);

                // Compose delicate overlapping veil intensity (sheer body + bright crisp folds).
                float warmVeil = clamp(ribbonMain * 0.62 + ribbonCross * 0.44 + fineFold * 0.34, 0.0, 1.0) * env;
                float edgeLine = clamp(
                    pow(max(ribbonMain, 0.0001), 1.85) * 0.85 +
                        (ribbonCross * ribbonCross) * 0.68 +
                        pow(max(fineFold, 0.0001), 1.8) * 0.55,
                    0.0,
                    1.0
                ) * env;

                // Very faint rim connection near the orb when emerging/closing (no bright fireball glow).
                float2 dOrb = (fragCoord - float2(origin.x, origin.y - 8.0 * d)) / (min(res.x, res.y) * 0.24);
                float orbSoftKiss = exp(-dot(dOrb, dOrb) * 2.2) * (0.28 + 0.34 * closing) *
                    (1.0 - smoothstep(-20.0 * d, 24.0 * d, fragCoord.y - origin.y));

                // Slate-blue shadow wisps peak in the upper center crest and mid-lower folds.
                float slateMask = slateSmoke * env * (0.45 + 0.55 * (1.0 - smoothstep(0.12, 0.65, uv.y)));
                float lit = clamp(warmVeil * 0.72 + slopeLit + edgeLine * 0.58 + orbSoftKiss * 0.22, 0.0, 1.0);

                float3 rgb = mix(shadowColor, deepColor, smoothstep(0.06, 0.42, lit + warmVeil * 0.18));
                rgb = mix(rgb, coreColor, smoothstep(0.32, 0.74, lit));
                rgb = mix(rgb, highlightColor, clamp(edgeLine * 0.76 + max(slopeLit, 0.0) * 0.45, 0.0, 0.88));
                // Infuse cool slate-blue shadows into the sheerer low-luminance regions.
                float coolBlend = clamp(slateMask * (1.0 - edgeLine * 0.82) * 0.62, 0.0, 0.58);
                rgb = mix(rgb, shadowColor * 1.18, coolBlend);

                // Deliberately slightly more sheer than Screenshot 1 so live wallpaper & rain show softly.
                float outAlpha = clamp(
                    (warmVeil * 0.46 + edgeLine * 0.38 + slateMask * 0.16 + orbSoftKiss * 0.14) * visibility,
                    0.0,
                    0.66
                );

                return half4(half3(clamp(rgb, 0.0, 1.0) * outAlpha), half(outAlpha));
            }
        """
    }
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
 * Computes genie transform values (`scaleX`, `scaleY`, `translationX`, `translationY`, `rotationZ`,
 * `alpha`) so the box visibly swirls/unwinds upward out of the rising smoke plume on open and
 * funnels smoothly back down into the orb on close.
 */
@Immutable
data class GenieTransformState(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val rotationZ: Float = 0f,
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
    val ease = if (isClosing) {
        (p * p).coerceIn(0f, 1f)
    } else {
        (1f - inv * inv * inv).coerceIn(0f, 1f)
    }
    return GenieTransformState(
        scaleX = 0.90f + 0.10f * ease,
        scaleY = 0.90f + 0.10f * ease,
        translationX = deltaX * (1f - ease) * 0.22f,
        translationY = deltaY * (1f - ease) * 0.16f,
        rotationZ = 0f,
        alpha = if (isClosing) (p * 1.25f).coerceIn(0f, 1f) else (p * 1.40f).coerceIn(0f, 1f),
    )
}

/**
 * Reusable Compose wrapper driving the slower swirling genie open/close transition and continuous
 * volumetric smoke plume between [orbOriginPx] and [boxBoundsPx] (rising freely over widgets).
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

    val progressAnim = remember { Animatable(0f) }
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

    val elapsedTimeSecState = rememberContinuousSmokeTimeSeconds()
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
                elapsedTimeSec = elapsedTimeSecState.value,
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
                    rotationZ = transform.rotationZ
                    alpha = transform.alpha
                    transformOrigin = TransformOrigin(0.5f, 1.0f)
                },
            )
        }
    }
}

/**
 * Sheer, whisper-thin atmospheric backdrop wisps drifting gently across the dark charcoal-gray
 * [VeilOvercastBackdropTint] tint whenever the Notification, Message, or Quick Search overlay is
 * open. Uses a very low-contrast AGSL gossamer wisp shader on API 33+ hardware canvases and a
 * feathered Canvas fallback on API < 33 or software canvases so it never competes with the
 * foreground UI or central moving plume. Defaults to warm amber/copper silk tones and accepts
 * custom wisp colors (such as soft blue for Quick Search).
 */
@Composable
fun VeilAmbientBackdropWispsLayer(
    alpha: Float,
    modifier: Modifier = Modifier,
    smokeAccentColor: Color = VeilBackdropWarmWispAccent,
    smokeSecondaryColor: Color = VeilBackdropWarmWispSecondary,
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.005f) return

    val renderer = remember { AmbientBackdropWispsRenderer() }
    DisposableEffect(renderer) {
        onDispose { renderer.release() }
    }
    val elapsedTimeSecState = rememberContinuousSmokeTimeSeconds(speedScale = 0.42f)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawIntoCanvas { composeCanvas ->
            renderer.drawWisps(
                canvas = composeCanvas.nativeCanvas,
                width = size.width,
                height = size.height,
                elapsedSec = elapsedTimeSecState.value.toFloat(),
                masterAlpha = safeAlpha,
                accentColor = smokeAccentColor,
                secondaryColor = smokeSecondaryColor,
            )
        }
    }
}

private class AmbientBackdropWispsRenderer {
    private var runtimeShader: RuntimeShader? = null
    private var shaderInitFailed = false
    private val agslPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        color = android.graphics.Color.WHITE
        alpha = 255
    }
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
    }
    private val fallbackMatrix = Matrix()
    private var cachedAccentColor: Color = Color.Unspecified
    private var cachedSecondaryColor: Color = Color.Unspecified
    private var accentWispShader: RadialGradient? = null
    private var secondaryWispShader: RadialGradient? = null

    fun drawWisps(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        masterAlpha: Float,
        accentColor: Color,
        secondaryColor: Color,
    ) {
        if (masterAlpha <= 0.005f || width <= 1f || height <= 1f) return
        val safeTime = if (elapsedSec.isFinite()) elapsedSec else 0f

        if (renderAgslIfSupported(canvas, width, height, safeTime, masterAlpha, accentColor, secondaryColor)) {
            return
        }
        drawCanvasFallback(canvas, width, height, safeTime, masterAlpha, accentColor, secondaryColor)
    }

    private fun ensureFallbackShaders(
        accentColor: Color,
        secondaryColor: Color,
    ): Pair<RadialGradient, RadialGradient> {
        val currentAccent = accentWispShader
        val currentSecondary = secondaryWispShader
        if (currentAccent != null &&
            currentSecondary != null &&
            cachedAccentColor == accentColor &&
            cachedSecondaryColor == secondaryColor
        ) {
            return currentAccent to currentSecondary
        }
        cachedAccentColor = accentColor
        cachedSecondaryColor = secondaryColor
        val accentHighlight = lerp(accentColor, Color.White, 0.22f)
        val accentMid = lerp(accentColor, Color.Black, 0.20f)
        val accentEdge = lerp(accentColor, Color.Black, 0.65f)
        val createdAccent = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                accentHighlight.copy(alpha = 0.133f).toArgb(),
                accentMid.copy(alpha = 0.063f).toArgb(),
                accentEdge.copy(alpha = 0f).toArgb(),
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
        )
        val secondaryHighlight = lerp(secondaryColor, Color.White, 0.16f)
        val secondaryMid = lerp(secondaryColor, Color.Black, 0.28f)
        val secondaryEdge = lerp(secondaryColor, Color.Black, 0.72f)
        val createdSecondary = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(
                secondaryHighlight.copy(alpha = 0.118f).toArgb(),
                secondaryMid.copy(alpha = 0.055f).toArgb(),
                secondaryEdge.copy(alpha = 0f).toArgb(),
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        accentWispShader = createdAccent
        secondaryWispShader = createdSecondary
        return createdAccent to createdSecondary
    }

    private fun renderAgslIfSupported(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        masterAlpha: Float,
        accentColor: Color,
        secondaryColor: Color,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (!canvas.isHardwareAccelerated || shaderInitFailed) return false

        val shader = runtimeShader ?: runCatching {
            RuntimeShader(AGSL_AMBIENT_WISPS_SOURCE)
        }.getOrNull().also { created ->
            if (created == null) {
                shaderInitFailed = true
            } else {
                runtimeShader = created
            }
        } ?: return false

        return runCatching {
            shader.setFloatUniform("resolution", width, height)
            shader.setFloatUniform("time", elapsedSec)
            shader.setFloatUniform("alpha", masterAlpha.coerceIn(0f, 1f))
            shader.setFloatUniform(
                "primaryColor",
                accentColor.red.coerceIn(0f, 1f),
                accentColor.green.coerceIn(0f, 1f),
                accentColor.blue.coerceIn(0f, 1f),
            )
            shader.setFloatUniform(
                "secondaryColor",
                secondaryColor.red.coerceIn(0f, 1f),
                secondaryColor.green.coerceIn(0f, 1f),
                secondaryColor.blue.coerceIn(0f, 1f),
            )
            agslPaint.shader = shader
            canvas.drawRect(0f, 0f, width, height, agslPaint)
            agslPaint.shader = null
            true
        }.getOrElse {
            agslPaint.shader = null
            shaderInitFailed = true
            false
        }
    }

    private fun drawCanvasFallback(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        masterAlpha: Float,
        accentColor: Color,
        secondaryColor: Color,
    ) {
        val (accentShader, secondaryShader) = ensureFallbackShaders(accentColor, secondaryColor)
        val wispSpecs = 5
        for (i in 0 until wispSpecs) {
            val phase = elapsedSec * (0.14f + (i % 3) * 0.04f) + i * 1.42f
            val cx = width * (0.18f + 0.64f * ((i + 0.5f) / wispSpecs.toFloat()) + 0.08f * sin(phase))
            val cy = height * (0.16f + 0.68f * ((i * 3 % wispSpecs) / wispSpecs.toFloat()) + 0.07f * cos(phase * 0.85f))
            val rx = width * (0.42f + 0.14f * sin(phase * 0.7f))
            val ry = height * (0.12f + 0.05f * cos(phase * 0.9f))
            val angleDeg = -22f + i * 12f + 6f * sin(phase * 0.5f)
            val shader = if (i % 2 == 0) accentShader else secondaryShader
            val alphaByte = ((0.42f + 0.18f * (i % 2)) * masterAlpha * 255f).roundToInt().coerceIn(0, 255)
            if (alphaByte <= 0) continue

            fallbackPaint.shader = shader
            fallbackPaint.color = android.graphics.Color.WHITE
            fallbackPaint.alpha = alphaByte
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angleDeg)
            fallbackMatrix.reset()
            fallbackMatrix.setScale(rx, ry)
            shader.setLocalMatrix(fallbackMatrix)
            canvas.drawOval(-rx, -ry, rx, ry, fallbackPaint)
            canvas.restore()
            fallbackPaint.shader = null
        }
    }

    fun release() {
        runtimeShader = null
        accentWispShader = null
        secondaryWispShader = null
        cachedAccentColor = Color.Unspecified
        cachedSecondaryColor = Color.Unspecified
    }

    companion object {
        private const val AGSL_AMBIENT_WISPS_SOURCE: String = """
            uniform float2 resolution;
            uniform float time;
            uniform float alpha;
            uniform float3 primaryColor;
            uniform float3 secondaryColor;

            float hash12(float2 p) {
                float3 p3 = fract(float3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
            }

            float vnoise(float2 x) {
                float2 i = floor(x);
                float2 f = fract(x);
                float2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
                float a = hash12(i);
                float b = hash12(i + float2(1.0, 0.0));
                float c = hash12(i + float2(0.0, 1.0));
                float d = hash12(i + float2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            float2 rot(float2 v) {
                return float2(v.x * 0.80 - v.y * 0.60, v.x * 0.60 + v.y * 0.80);
            }

            float fbm3(float2 p) {
                float sum = 0.0;
                float amp = 0.54;
                for (int i = 0; i < 3; i++) {
                    sum += amp * vnoise(p);
                    p = rot(p) * 2.02 + float2(11.3, 6.7);
                    amp *= 0.50;
                }
                return sum / 0.945;
            }

            half4 main(float2 fragCoord) {
                float2 res = max(resolution, float2(1.0));
                float aspect = res.x / res.y;
                float2 uv = fragCoord / res;
                float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5) * 2.6;

                float drift = time * 0.085;
                float2 w1 = float2(
                    fbm3(p * 0.95 + float2(drift, -drift * 0.42)),
                    fbm3(p * 0.95 + float2(4.2 - drift * 0.6, drift * 0.55 + 2.1))
                );
                float2 wp = p + (w1 - 0.5) * 1.15;

                // Whisper-thin folded ambient silk wisps harmonizing with the active orb palette
                float n1 = fbm3(wp * float2(1.45, 1.95) + float2(-drift * 0.72, drift * 0.34 + 1.4));
                float n2 = fbm3(wp * float2(1.75, 1.25) + float2(drift * 0.54 + 5.7, -drift * 0.30));

                float fold1 = pow(clamp(1.0 - abs(2.0 * n1 - 1.0), 0.0001, 1.0), 3.6);
                float fold2 = smoothstep(0.46, 0.84, n2);
                float silk = clamp(fold1 * 0.80 + fold2 * 0.28, 0.0, 1.0);

                // Soft perimeter fade keeping the edges airy and sheer
                float radialMask = 1.0 - smoothstep(0.36, 0.96, length(float2((uv.x - 0.5) * 1.08, (uv.y - 0.5) * 0.94)));
                float wispAlpha = silk * (0.34 + 0.66 * radialMask) * 0.11 * clamp(alpha, 0.0, 1.0);

                float3 rgb = mix(secondaryColor, primaryColor, smoothstep(0.30, 0.82, fold1));

                return half4(half3(rgb * wispAlpha), half(wispAlpha));
            }
        """
    }
}
