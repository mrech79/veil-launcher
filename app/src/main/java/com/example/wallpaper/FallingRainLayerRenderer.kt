package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared background falling rain layer for both **Rain** (`storminess = 0f`) and **Storm**
 * (`storminess = 1f`).
 *
 * Renders crisp, short-to-medium translucent silver-white rain streaks angled ~12–15° (falling
 * top-right to bottom-left) across the full background scene so they look like rain falling
 * through the air and catching ambient light—drawn behind the glass-pane droplets so droplets
 * refract the falling rain naturally.
 *
 * Completely stateless with respect to frame deltas: streak coordinates derive directly from
 * `elapsedSec`, so pausing the host animation ticker freezes rain cleanly with zero jumps and
 * zero per-frame allocations.
 */
class FallingRainLayerRenderer(
    seed: Int = 7319,
) {
    private data class StreakSpec(
        val xNorm: Float,
        val yNorm: Float,
        val depth: Float, // 0f = distant soft streak, 1f = crisp near-air streak
        val speedNormPerSec: Float, // screen heights per second (base Rain speed)
        val lengthFraction: Float, // fraction of screen height
        val angleJitterDeg: Float, // subtle natural +-0.8 deg variation
        val alphaBase: Float,
        val widthDp: Float,
        val tierRank: Float, // 0f..1f used to smoothly scale density from Rain -> Storm
    )

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // 230 pre-allocated streaks sorted organically across 3 depth strata:
    // - Rain (`storminess = 0`): renders ~100 streaks (tierRank <= 0.44) for moderate natural sprinkling.
    // - Storm (`storminess = 1`): renders all ~230 streaks (tierRank <= 1.0) at faster fall speed.
    private val streaks: List<StreakSpec> = List(TOTAL_STREAK_COUNT) { i ->
        val h1 = hash01(i * 1973 + seed)
        val h2 = hash01(i * 4211 + seed * 3 + 17)
        val h3 = hash01(i * 6827 + seed * 7 + 41)
        val h4 = hash01(i * 9137 + seed * 11 + 83)
        val h5 = hash01(i * 12347 + seed * 13 + 29)

        // Biased depth distribution: ~45% far/mid background, ~35% mid, ~20% crisp foreground air.
        val depth = (h3 * h3 * 0.45f + h3 * 0.55f).coerceIn(0f, 1f)
        val tierRank = i.toFloat() / TOTAL_STREAK_COUNT.toFloat()

        StreakSpec(
            xNorm = h1,
            yNorm = h2,
            depth = depth,
            speedNormPerSec = 0.72f + depth * 0.66f + h4 * 0.16f,
            lengthFraction = 0.022f + depth * 0.036f + h5 * 0.012f,
            angleJitterDeg = (h4 - 0.5f) * 1.6f,
            alphaBase = 0.16f + depth * 0.30f + h5 * 0.06f,
            widthDp = 0.68f + depth * 0.72f,
            tierRank = tierRank,
        )
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        elapsedSec: Float,
        masterAlpha: Float,
        storminess: Float,
        topLuminance: Float,
        overallBrightness: Float,
        lightningFlash: Float = 0f,
    ) {
        val safeAlpha = masterAlpha.coerceIn(0f, 1f)
        if (safeAlpha <= 0.002f || width <= 1f || height <= 1f) return

        val storm = storminess.coerceIn(0f, 1f)
        val flash = lightningFlash.coerceIn(0f, 1f)
        val safeTime = if (elapsedSec.isFinite()) (elapsedSec % 86_400f) else 0f
        val safeTop = if (topLuminance.isFinite()) topLuminance.coerceIn(0f, 1f) else TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
        val safeOverall = if (overallBrightness.isFinite()) overallBrightness.coerceIn(0f, 1f) else safeTop
        val envLuma = (safeTop * 0.45f + safeOverall * 0.55f).coerceIn(0f, 1f)

        val minDim = min(width, height)
        val pxScale = max(0.75f, minDim / 412f)

        // Rain falls top-right to bottom-left at ~12.8° in Rain and ~14.4° in Storm.
        val baseAngleDeg = lerp(RAIN_BASE_ANGLE_DEG, STORM_BASE_ANGLE_DEG, storm)
        val densityCutoff = lerp(RAIN_DENSITY_FRACTION, 1.0f, storm)
        val speedMultiplier = lerp(1.0f, STORM_SPEED_MULTIPLIER, storm)
        val lengthMultiplier = lerp(1.0f, STORM_LENGTH_MULTIPLIER, storm)

        // Subtle ambient light adaptation so streaks catch light on both dark and bright scenes
        // without turning into a harsh opaque white curtain.
        val lumaVisibility = lerp(0.84f, 1.08f, smoothstep(0.08f, 0.78f, envLuma))
        val stormCrispBoost = lerp(1.0f, 1.16f, storm)
        val flashBoost = 1f + flash * 0.34f
        val combinedAlphaScale = safeAlpha * lumaVisibility * stormCrispBoost * flashBoost

        // Cool translucent silver-white tone, warming slightly toward crisp white-blue during cloud flashes.
        val rCol = lerp(224f, 244f, (envLuma * 0.6f + flash * 0.4f).coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        val gCol = lerp(234f, 250f, (envLuma * 0.55f + flash * 0.45f).coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        val bCol = lerp(246f, 255f, (envLuma * 0.45f + flash * 0.55f).coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)

        val padX = width * 0.16f
        val padY = height * 0.12f
        val wrapW = width + padX * 2f
        val wrapH = height + padY * 2f

        for (i in streaks.indices) {
            val s = streaks[i]
            // Smoothly fade in Storm-only streaks as storminess transitions from 0 -> 1.
            val rankFade = smoothstep(densityCutoff + 0.04f, densityCutoff - 0.04f, s.tierRank)
            if (rankFade <= 0.005f) continue

            val angleRad = (baseAngleDeg + s.angleJitterDeg) * (PI.toFloat() / 180f)
            val sinA = sin(angleRad)
            val cosA = cos(angleRad)

            val fallSpeedPx = s.speedNormPerSec * speedMultiplier * height
            val travelPx = fallSpeedPx * safeTime

            // Top-right to bottom-left motion: X decreases (-sinA), Y increases (+cosA).
            val headX = wrapPositive(s.xNorm * wrapW - travelPx * sinA, wrapW) - padX
            val headY = wrapPositive(s.yNorm * wrapH + travelPx * cosA, wrapH) - padY

            val streakLen = s.lengthFraction * lengthMultiplier * height
            val tailX = headX + streakLen * sinA
            val tailY = headY - streakLen * cosA

            if (headY < -streakLen && tailY < -streakLen) continue
            if (tailY > height + streakLen && headY > height + streakLen) continue
            if (headX < -streakLen && tailX < -streakLen) continue
            if (headX > width + streakLen && tailX > width + streakLen) continue

            val alpha = (s.alphaBase * rankFade * combinedAlphaScale).coerceIn(0f, 0.72f)
            val bodyAlphaByte = (alpha * 0.58f * 255f).roundToInt().coerceIn(0, 255)
            if (bodyAlphaByte <= 1) continue

            val strokeW = s.widthDp * pxScale * lerp(0.95f, 1.08f, storm)

            // Full subtle tapered tail-to-head streak body.
            strokePaint.strokeWidth = strokeW
            strokePaint.color = Color.argb(bodyAlphaByte, rCol, gCol, bCol)
            canvas.drawLine(tailX, tailY, headX, headY, strokePaint)

            // Brighter crisp leading lower half so each droplet catches ambient light naturally.
            val midX = tailX + (headX - tailX) * 0.44f
            val midY = tailY + (headY - tailY) * 0.44f
            val leadAlphaByte = (alpha * 0.96f * 255f).roundToInt().coerceIn(0, 255)
            strokePaint.strokeWidth = strokeW * 0.88f
            strokePaint.color = Color.argb(leadAlphaByte, min(255, rCol + 10), min(255, gCol + 5), 255)
            canvas.drawLine(midX, midY, headX, headY, strokePaint)
        }
    }

    private fun wrapPositive(value: Float, period: Float): Float {
        val m = value % period
        return if (m < 0f) m + period else m
    }

    private fun hash01(seed: Int): Float {
        var x = seed
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = x xor (x ushr 16)
        return ((x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val denom = edge1 - edge0
        if (denom == 0f) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / denom).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    companion object {
        private const val TOTAL_STREAK_COUNT = 230
        private const val RAIN_DENSITY_FRACTION = 0.43f // ~100 streaks in Rain, ~230 in Storm
        private const val RAIN_BASE_ANGLE_DEG = 12.8f
        private const val STORM_BASE_ANGLE_DEG = 14.4f
        private const val STORM_SPEED_MULTIPLIER = 1.42f
        private const val STORM_LENGTH_MULTIPLIER = 1.24f
    }
}
