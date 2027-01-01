package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.example.model.AnalogForecastStyleId
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ForecastSecondHandRed = Color(0xFFE8453C)
private val ForecastSecondHandRedNight = Color(0xFFFF6961)

@Composable
internal fun AnalogForecastClockDial(
    dialStyle: String = AnalogForecastStyleId.MINIMALIST_BATON,
    primaryInkColor: Color,
    secondaryInkColor: Color,
    ambientAccentColor: Color,
    isNightContrastActive: Boolean = false,
    dropShadowColor: Color = Color.Black.copy(alpha = 0.50f),
    animateSeconds: Boolean = true,
    fixedPreviewTime: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val safeStyle = AnalogForecastStyleId.normalize(dialStyle)
    val density = LocalDensity.current
    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(animateSeconds, fixedPreviewTime, isForegroundInteractive) {
        if (fixedPreviewTime) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        if (!animateSeconds || !isForegroundInteractive) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            val delayMs = (1000L - (nowMs % 1000L)).coerceIn(50L, 1000L)
            delay(delayMs)
        }
    }

    val (hour, minute, second) = remember(nowMs, fixedPreviewTime) {
        if (fixedPreviewTime) {
            Triple(10, 9, 36)
        } else {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            Triple(
                cal.get(Calendar.HOUR),
                cal.get(Calendar.MINUTE),
                cal.get(Calendar.SECOND),
            )
        }
    }

    val hourAngleDeg = ((hour % 12) + minute / 60f) * 30f
    val minuteAngleDeg = (minute + second / 60f) * 6f
    val secondAngleDeg = second * 6f
    val secondRed = if (isNightContrastActive) ForecastSecondHandRedNight else ForecastSecondHandRed
    val densityPx = density.density

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .testTag("analog_forecast_dial_$safeStyle"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 2f) {
                return@Canvas
            }
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val radius = (size.minDimension * 0.5f).coerceAtLeast(1f)
            val shadowShift = Offset(0f, (radius * 0.022f).coerceAtLeast(0.6f))

            when (safeStyle) {
                AnalogForecastStyleId.NEUMORPHIC_RECESSED -> drawNeumorphicRecessedDial(
                    center = center,
                    radius = radius,
                    shadowShift = shadowShift,
                    primaryInk = primaryInkColor,
                    secondRed = secondRed,
                    dropShadow = dropShadowColor,
                    hourAngleDeg = hourAngleDeg,
                    minuteAngleDeg = minuteAngleDeg,
                    secondAngleDeg = secondAngleDeg,
                    densityPx = densityPx,
                )

                AnalogForecastStyleId.AMBIENT_RING_GAUGE -> drawAmbientRingGaugeDial(
                    center = center,
                    radius = radius,
                    shadowShift = shadowShift,
                    ringAccent = ambientAccentColor,
                    dropShadow = dropShadowColor,
                    hourAngleDeg = hourAngleDeg,
                    minuteAngleDeg = minuteAngleDeg,
                    densityPx = densityPx,
                )

                AnalogForecastStyleId.DOT_MATRIX_MICRO_TICKS -> drawDotMatrixMicroTicksDial(
                    center = center,
                    radius = radius,
                    shadowShift = shadowShift,
                    primaryInk = primaryInkColor,
                    secondaryInk = secondaryInkColor,
                    ambientDotColor = ambientAccentColor,
                    dropShadow = dropShadowColor,
                    hourAngleDeg = hourAngleDeg,
                    minuteAngleDeg = minuteAngleDeg,
                    secondAngleDeg = secondAngleDeg,
                    densityPx = densityPx,
                )

                else -> drawMinimalistBatonDial(
                    center = center,
                    radius = radius,
                    shadowShift = shadowShift,
                    primaryInk = primaryInkColor,
                    secondRed = secondRed,
                    dropShadow = dropShadowColor,
                    hourAngleDeg = hourAngleDeg,
                    minuteAngleDeg = minuteAngleDeg,
                    secondAngleDeg = secondAngleDeg,
                    densityPx = densityPx,
                )
            }
        }
    }
}

private fun dialPoint(center: Offset, radius: Float, angleDegFrom12: Float): Offset {
    val rad = (angleDegFrom12 - 90f) * (PI / 180.0)
    return Offset(
        x = center.x + (cos(rad) * radius).toFloat(),
        y = center.y + (sin(rad) * radius).toFloat(),
    )
}

/**
 * Option 1: Minimalist Baton — frameless sheer dark obsidian dial circle with 12 thin pill
 * hour marks (longer/brighter at 12, 3, 6, 9), clean tapered hands, and a thin red second hand.
 */
private fun DrawScope.drawMinimalistBatonDial(
    center: Offset,
    radius: Float,
    shadowShift: Offset,
    primaryInk: Color,
    secondRed: Color,
    dropShadow: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    densityPx: Float,
) {
    // Soft shadow under sheer dial
    drawCircle(
        color = dropShadow.copy(alpha = 0.28f),
        radius = radius * 0.99f,
        center = center + Offset(0f, radius * 0.02f),
    )

    // Sheer dark obsidian dial disc (lets wallpaper show subtly through)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF3A464D).copy(alpha = 0.62f),
                Color(0xFF1D252A).copy(alpha = 0.72f),
                Color(0xFF10161B).copy(alpha = 0.78f),
            ),
            center = Offset(center.x - radius * 0.24f, center.y - radius * 0.26f),
            radius = radius * 1.48f,
        ),
        radius = radius * 0.97f,
        center = center,
    )

    // Hairline sheer edge highlight (frameless, no heavy bezel)
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.22f),
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
        radius = radius * 0.97f,
        center = center,
        style = Stroke(width = (radius * 0.018f).coerceAtLeast(0.8f * densityPx)),
    )

    // 12 thin pill hour marks (cardinal marks longer, thicker, brighter)
    for (i in 0 until 12) {
        val isCardinal = i % 3 == 0
        val deg = i * 30f
        val outerR = radius * 0.88f
        val innerR = radius * if (isCardinal) 0.70f else 0.74f
        val strokeW = (radius * if (isCardinal) 0.046f else 0.028f).coerceAtLeast(0.9f * densityPx)
        drawLine(
            color = primaryInk.copy(alpha = if (isCardinal) 0.96f else 0.72f),
            start = dialPoint(center, outerR, deg),
            end = dialPoint(center, innerR, deg),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }

    // Tapered hour hand
    drawTaperedHand(
        center = center,
        angleDeg = hourAngleDeg,
        length = radius * 0.49f,
        tailLength = radius * 0.06f,
        baseHalfWidth = radius * 0.036f,
        tipHalfWidth = radius * 0.014f,
        color = primaryInk.copy(alpha = 0.96f),
        shadowColor = dropShadow.copy(alpha = 0.40f),
        shadowShift = shadowShift,
    )

    // Tapered minute hand
    drawTaperedHand(
        center = center,
        angleDeg = minuteAngleDeg,
        length = radius * 0.71f,
        tailLength = radius * 0.07f,
        baseHalfWidth = radius * 0.028f,
        tipHalfWidth = radius * 0.012f,
        color = primaryInk.copy(alpha = 0.98f),
        shadowColor = dropShadow.copy(alpha = 0.42f),
        shadowShift = shadowShift,
    )

    // Thin red second hand with counterweight tail
    val secStart = dialPoint(center, radius * 0.20f, secondAngleDeg + 180f)
    val secEnd = dialPoint(center, radius * 0.78f, secondAngleDeg)
    val secStroke = (radius * 0.022f).coerceAtLeast(1.0f * densityPx)
    drawLine(
        color = dropShadow.copy(alpha = 0.34f),
        start = secStart + shadowShift * 0.7f,
        end = secEnd + shadowShift * 0.7f,
        strokeWidth = secStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = secondRed,
        start = secStart,
        end = secEnd,
        strokeWidth = secStroke,
        cap = StrokeCap.Round,
    )

    // Crisp collar + red pin
    drawCircle(
        color = primaryInk.copy(alpha = 0.95f),
        radius = radius * 0.068f,
        center = center,
    )
    drawCircle(
        color = secondRed,
        radius = radius * 0.036f,
        center = center,
    )
}

private fun DrawScope.drawTaperedHand(
    center: Offset,
    angleDeg: Float,
    length: Float,
    tailLength: Float,
    baseHalfWidth: Float,
    tipHalfWidth: Float,
    color: Color,
    shadowColor: Color,
    shadowShift: Offset,
) {
    val path = Path().apply {
        moveTo(center.x - baseHalfWidth, center.y + tailLength)
        lineTo(center.x + baseHalfWidth, center.y + tailLength)
        lineTo(center.x + tipHalfWidth, center.y - length)
        lineTo(center.x - tipHalfWidth, center.y - length)
        close()
    }
    rotate(degrees = angleDeg, pivot = center + shadowShift) {
        drawPath(
            path = Path().apply {
                moveTo(center.x + shadowShift.x - baseHalfWidth, center.y + shadowShift.y + tailLength)
                lineTo(center.x + shadowShift.x + baseHalfWidth, center.y + shadowShift.y + tailLength)
                lineTo(center.x + shadowShift.x + tipHalfWidth, center.y + shadowShift.y - length)
                lineTo(center.x + shadowShift.x - tipHalfWidth, center.y + shadowShift.y - length)
                close()
            },
            color = shadowColor,
        )
    }
    rotate(degrees = angleDeg, pivot = center) {
        drawPath(path = path, color = color)
        drawCircle(
            color = color,
            radius = tipHalfWidth,
            center = Offset(center.x, center.y - length),
        )
        drawCircle(
            color = color,
            radius = baseHalfWidth,
            center = Offset(center.x, center.y + tailLength),
        )
    }
}

/**
 * Option 2: Neumorphic Recessed Dial — soft punched-in dark circular well with inner shadow,
 * only 4 cardinal ticks at 12, 3, 6, 9, soft rounded hands, and a thin red second hand.
 */
private fun DrawScope.drawNeumorphicRecessedDial(
    center: Offset,
    radius: Float,
    shadowShift: Offset,
    primaryInk: Color,
    secondRed: Color,
    dropShadow: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    densityPx: Float,
) {
    val wellRadius = radius * 0.96f

    // Soft ambient outer neumorphic pillow edge
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.78f to Color(0xFF42505A).copy(alpha = 0.28f),
                0.92f to Color(0xFF28333A).copy(alpha = 0.20f),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = radius * 1.12f,
        ),
        radius = radius * 1.12f,
        center = center,
    )

    // Matte dark recessed well base
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF141B20),
                Color(0xFF1F272E),
                Color(0xFF252E36),
            ),
            start = Offset(center.x - wellRadius, center.y - wellRadius),
            end = Offset(center.x + wellRadius, center.y + wellRadius),
        ),
        radius = wellRadius,
        center = center,
    )

    // Multi-step soft inner shadow along top-left well wall (punched-in depth)
    for (step in 0 until 4) {
        val inset = wellRadius * (0.015f + step * 0.022f)
        val arcR = (wellRadius - inset).coerceAtLeast(1f)
        drawArc(
            color = Color.Black.copy(alpha = (0.34f - step * 0.07f).coerceAtLeast(0.05f)),
            startAngle = 155f,
            sweepAngle = 195f,
            useCenter = false,
            topLeft = Offset(center.x - arcR, center.y - arcR),
            size = Size(arcR * 2f, arcR * 2f),
            style = Stroke(width = (wellRadius * 0.048f).coerceAtLeast(1.2f * densityPx), cap = StrokeCap.Round),
        )
    }

    // Subtle soft catch-light along bottom-right inner wall
    val highlightR = (wellRadius - wellRadius * 0.018f).coerceAtLeast(1f)
    drawArc(
        color = Color.White.copy(alpha = 0.14f),
        startAngle = 10f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - highlightR, center.y - highlightR),
        size = Size(highlightR * 2f, highlightR * 2f),
        style = Stroke(width = (wellRadius * 0.028f).coerceAtLeast(0.9f * densityPx), cap = StrokeCap.Round),
    )

    // Outer recessed rim line
    drawCircle(
        color = Color.Black.copy(alpha = 0.26f),
        radius = wellRadius,
        center = center,
        style = Stroke(width = (radius * 0.016f).coerceAtLeast(0.8f * densityPx)),
    )

    // ONLY 4 cardinal pill ticks at 12, 3, 6, 9
    val cardinalStroke = (radius * 0.046f).coerceAtLeast(1.1f * densityPx)
    for (i in 0 until 4) {
        val deg = i * 90f
        val start = dialPoint(center, wellRadius * 0.88f, deg)
        val end = dialPoint(center, wellRadius * 0.72f, deg)
        drawLine(
            color = Color.Black.copy(alpha = 0.36f),
            start = start + Offset(0f, -0.6f * densityPx),
            end = end + Offset(0f, -0.6f * densityPx),
            strokeWidth = cardinalStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = primaryInk.copy(alpha = 0.90f),
            start = start,
            end = end,
            strokeWidth = cardinalStroke,
            cap = StrokeCap.Round,
        )
    }

    // Soft rounded hour hand
    val hourStroke = (radius * 0.068f).coerceAtLeast(1.8f * densityPx)
    val hourEnd = dialPoint(center, wellRadius * 0.46f, hourAngleDeg)
    drawLine(
        color = dropShadow.copy(alpha = 0.45f),
        start = center + shadowShift,
        end = hourEnd + shadowShift,
        strokeWidth = hourStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = primaryInk.copy(alpha = 0.96f),
        start = center,
        end = hourEnd,
        strokeWidth = hourStroke,
        cap = StrokeCap.Round,
    )

    // Soft rounded minute hand
    val minuteStroke = (radius * 0.052f).coerceAtLeast(1.4f * densityPx)
    val minuteEnd = dialPoint(center, wellRadius * 0.68f, minuteAngleDeg)
    drawLine(
        color = dropShadow.copy(alpha = 0.45f),
        start = center + shadowShift,
        end = minuteEnd + shadowShift,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = primaryInk.copy(alpha = 0.98f),
        start = center,
        end = minuteEnd,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Round,
    )

    // Thin red second hand
    val secStart = dialPoint(center, wellRadius * 0.19f, secondAngleDeg + 180f)
    val secEnd = dialPoint(center, wellRadius * 0.76f, secondAngleDeg)
    val secStroke = (radius * 0.022f).coerceAtLeast(1.0f * densityPx)
    drawLine(
        color = dropShadow.copy(alpha = 0.32f),
        start = secStart + shadowShift * 0.7f,
        end = secEnd + shadowShift * 0.7f,
        strokeWidth = secStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = secondRed,
        start = secStart,
        end = secEnd,
        strokeWidth = secStroke,
        cap = StrokeCap.Round,
    )

    // Soft center collar + red pin
    drawCircle(
        color = primaryInk.copy(alpha = 0.94f),
        radius = wellRadius * 0.068f,
        center = center,
    )
    drawCircle(
        color = secondRed,
        radius = wellRadius * 0.036f,
        center = center,
    )
}

/**
 * Option 3: Ambient Ring Gauge — completely transparent face showing the wallpaper through it,
 * a thin ~2dp ambient-tinted outer ring with a tiny notch at 12 o'clock, zero internal ticks,
 * and sleek open-outline hands meeting a hollow center ring.
 */
private fun DrawScope.drawAmbientRingGaugeDial(
    center: Offset,
    radius: Float,
    shadowShift: Offset,
    ringAccent: Color,
    dropShadow: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    densityPx: Float,
) {
    val ringStroke = (2.1f * densityPx).coerceIn(1.3f * densityPx, radius * 0.085f)
    val ringR = (radius - ringStroke * 0.5f - 0.5f * densityPx).coerceAtLeast(1f)
    val handStroke = (1.5f * densityPx).coerceIn(0.9f * densityPx, radius * 0.060f)
    val hubOuterR = (radius * 0.085f).coerceAtLeast(handStroke * 1.4f)

    // Soft drop shadow behind ring for legibility over varied wallpapers
    drawCircle(
        color = dropShadow.copy(alpha = 0.42f),
        radius = ringR,
        center = center + shadowShift,
        style = Stroke(width = ringStroke * 1.08f),
    )
    // Thin ambient-tinted outer ring (strictly transparent interior)
    drawCircle(
        color = ringAccent,
        radius = ringR,
        center = center,
        style = Stroke(width = ringStroke),
    )

    // Tiny inward notch at 12 o'clock (zero other internal ticks)
    val notchStart = dialPoint(center, ringR, 0f)
    val notchEnd = dialPoint(center, (ringR - radius * 0.11f).coerceAtLeast(1f), 0f)
    drawLine(
        color = dropShadow.copy(alpha = 0.42f),
        start = notchStart + shadowShift * 0.8f,
        end = notchEnd + shadowShift * 0.8f,
        strokeWidth = ringStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = ringAccent,
        start = notchStart,
        end = notchEnd,
        strokeWidth = ringStroke,
        cap = StrokeCap.Round,
    )

    // Open-outline hollow capsule hands
    fun drawOutlineHand(angleDeg: Float, length: Float, capsuleWidth: Float) {
        val halfW = capsuleWidth * 0.5f
        val startDist = hubOuterR
        val handLen = (length - startDist).coerceAtLeast(halfW)
        val topLeft = Offset(center.x - halfW, center.y - length)
        val rectSize = Size(capsuleWidth, handLen)
        val corner = CornerRadius(halfW, halfW)

        rotate(degrees = angleDeg, pivot = center + shadowShift) {
            drawRoundRect(
                color = dropShadow.copy(alpha = 0.42f),
                topLeft = topLeft + shadowShift,
                size = rectSize,
                cornerRadius = corner,
                style = Stroke(width = handStroke),
            )
        }
        rotate(degrees = angleDeg, pivot = center) {
            drawRoundRect(
                color = ringAccent,
                topLeft = topLeft,
                size = rectSize,
                cornerRadius = corner,
                style = Stroke(width = handStroke),
            )
        }
    }

    drawOutlineHand(
        angleDeg = hourAngleDeg,
        length = ringR * 0.54f,
        capsuleWidth = (radius * 0.095f).coerceAtLeast(handStroke * 2.2f),
    )
    drawOutlineHand(
        angleDeg = minuteAngleDeg,
        length = ringR * 0.74f,
        capsuleWidth = (radius * 0.080f).coerceAtLeast(handStroke * 2.0f),
    )

    // Open circular hollow pivot ring
    drawCircle(
        color = dropShadow.copy(alpha = 0.42f),
        radius = hubOuterR,
        center = center + shadowShift,
        style = Stroke(width = handStroke),
    )
    drawCircle(
        color = ringAccent,
        radius = hubOuterR,
        center = center,
        style = Stroke(width = handStroke),
    )
}

/**
 * Option 4: Dot Matrix + Micro-Ticks — slim matte dark ring with subtle minute micro-dots,
 * 12 hour dots (the 4 cardinal dots slightly larger and ambient-tinted), crisp straight hands,
 * thin muted second hand, and a muted translucent center cap.
 */
private fun DrawScope.drawDotMatrixMicroTicksDial(
    center: Offset,
    radius: Float,
    shadowShift: Offset,
    primaryInk: Color,
    secondaryInk: Color,
    ambientDotColor: Color,
    dropShadow: Color,
    hourAngleDeg: Float,
    minuteAngleDeg: Float,
    secondAngleDeg: Float,
    densityPx: Float,
) {
    val rimWidth = (radius * 0.068f).coerceAtLeast(1.8f * densityPx)
    val outerR = radius * 0.97f
    val faceR = (outerR - rimWidth).coerceAtLeast(1f)

    // Soft cast shadow under dial
    drawCircle(
        color = dropShadow.copy(alpha = 0.34f),
        radius = outerR,
        center = center + Offset(0f, radius * 0.024f),
    )

    // Slim matte dark outer ring
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF39434B),
                Color(0xFF232B31),
                Color(0xFF1A2026),
            ),
            start = Offset(center.x - outerR, center.y - outerR),
            end = Offset(center.x + outerR, center.y + outerR),
        ),
        radius = outerR,
        center = center,
    )
    // Subtle outer hairline catch-light
    drawCircle(
        color = Color.White.copy(alpha = 0.16f),
        radius = outerR,
        center = center,
        style = Stroke(width = (0.9f * densityPx)),
    )

    // Matte dark charcoal inner face
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF232B32),
                Color(0xFF171D23),
            ),
            center = Offset(center.x, center.y - faceR * 0.16f),
            radius = faceR * 1.25f,
        ),
        radius = faceR,
        center = center,
    )

    // Dot matrix: 48 tiny minute micro-dots + 12 distinct hour dots (4 cardinal larger & ambient-tinted)
    val dotOrbitR = faceR * 0.82f
    val microDotR = (faceR * 0.014f).coerceAtLeast(0.6f * densityPx)
    val hourDotR = (faceR * 0.028f).coerceAtLeast(1.0f * densityPx)
    val cardinalDotR = (faceR * 0.050f).coerceAtLeast(1.7f * densityPx)

    for (i in 0 until 60) {
        val deg = i * 6f
        val pt = dialPoint(center, dotOrbitR, deg)
        when {
            i % 15 == 0 -> drawCircle(
                color = ambientDotColor.copy(alpha = 0.96f),
                radius = cardinalDotR,
                center = pt,
            )

            i % 5 == 0 -> drawCircle(
                color = ambientDotColor.copy(alpha = 0.72f),
                radius = hourDotR,
                center = pt,
            )

            else -> drawCircle(
                color = secondaryInk.copy(alpha = 0.36f),
                radius = microDotR,
                center = pt,
            )
        }
    }

    // Crisp straight hour hand
    val hourStroke = (faceR * 0.062f).coerceAtLeast(1.4f * densityPx)
    val hourStart = dialPoint(center, faceR * 0.07f, hourAngleDeg + 180f)
    val hourEnd = dialPoint(center, faceR * 0.48f, hourAngleDeg)
    drawLine(
        color = dropShadow.copy(alpha = 0.42f),
        start = hourStart + shadowShift,
        end = hourEnd + shadowShift,
        strokeWidth = hourStroke,
        cap = StrokeCap.Butt,
    )
    drawLine(
        color = primaryInk.copy(alpha = 0.96f),
        start = hourStart,
        end = hourEnd,
        strokeWidth = hourStroke,
        cap = StrokeCap.Butt,
    )

    // Crisp straight minute hand
    val minuteStroke = (faceR * 0.044f).coerceAtLeast(1.1f * densityPx)
    val minuteStart = dialPoint(center, faceR * 0.08f, minuteAngleDeg + 180f)
    val minuteEnd = dialPoint(center, faceR * 0.72f, minuteAngleDeg)
    drawLine(
        color = dropShadow.copy(alpha = 0.42f),
        start = minuteStart + shadowShift,
        end = minuteEnd + shadowShift,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Butt,
    )
    drawLine(
        color = primaryInk.copy(alpha = 0.98f),
        start = minuteStart,
        end = minuteEnd,
        strokeWidth = minuteStroke,
        cap = StrokeCap.Butt,
    )

    // Thin muted metallic/ambient second hand
    val secStart = dialPoint(center, faceR * 0.18f, secondAngleDeg + 180f)
    val secEnd = dialPoint(center, faceR * 0.76f, secondAngleDeg)
    val secStroke = (faceR * 0.020f).coerceAtLeast(0.8f * densityPx)
    drawLine(
        color = secondaryInk.copy(alpha = 0.72f),
        start = secStart,
        end = secEnd,
        strokeWidth = secStroke,
        cap = StrokeCap.Round,
    )

    // Muted translucent center cap
    drawCircle(
        color = Color(0xFF141A1F).copy(alpha = 0.65f),
        radius = faceR * 0.082f,
        center = center,
    )
    drawCircle(
        color = secondaryInk.copy(alpha = 0.50f),
        radius = faceR * 0.072f,
        center = center,
    )
    drawCircle(
        color = primaryInk.copy(alpha = 0.75f),
        radius = faceR * 0.072f,
        center = center,
        style = Stroke(width = (0.8f * densityPx)),
    )
    drawCircle(
        color = Color(0xFF1A2228).copy(alpha = 0.55f),
        radius = faceR * 0.026f,
        center = center,
    )
}
