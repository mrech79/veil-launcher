package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class FlipClockTimeParts(
    val hour2Digit: String,
    val hourCompact: String,
    val minute2Digit: String,
    val amPm: String?,
    val dateShortText: String,
    val weekdayFullText: String,
    val monthDayText: String,
)

fun extractFlipClockTimeParts(
    timeText: String,
    is24Hour: Boolean,
    calendar: Calendar = Calendar.getInstance(),
    locale: Locale = Locale.getDefault(),
): FlipClockTimeParts {
    val cleanParts = timeText.trim().split(":")
    val parsedHour = cleanParts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull()
    val parsedMinute = cleanParts.getOrNull(1)?.filter { it.isDigit() }?.take(2)?.toIntOrNull()

    val minute = (parsedMinute ?: calendar.get(Calendar.MINUTE)).coerceIn(0, 59)
    val minute2Digit = minute.toString().padStart(2, '0')

    val fallbackHour = if (is24Hour) {
        calendar.get(Calendar.HOUR_OF_DAY)
    } else {
        calendar.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    }
    val rawHour = parsedHour ?: fallbackHour
    val hourCompact = if (is24Hour) {
        rawHour.coerceIn(0, 23).toString().padStart(2, '0')
    } else {
        val h12 = rawHour.let {
            when {
                it == 0 -> 12
                it > 12 -> it % 12
                else -> it
            }
        }.coerceIn(1, 12)
        h12.toString()
    }
    val hour2Digit = hourCompact.padStart(2, '0')
    val amPm = if (is24Hour) {
        null
    } else {
        SimpleDateFormat("a", locale).format(calendar.time).uppercase(locale)
    }

    val dayAbbr = SimpleDateFormat("EEE", locale).format(calendar.time)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        .trimEnd('.')
    val dayNum = calendar.get(Calendar.DAY_OF_MONTH)
    val monthAbbr = SimpleDateFormat("MMM", locale).format(calendar.time)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        .trimEnd('.')
    val dateShortText = "$dayAbbr $dayNum $monthAbbr"

    val weekdayFullText = SimpleDateFormat("EEEE", locale).format(calendar.time)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    val monthFull = SimpleDateFormat("MMMM", locale).format(calendar.time)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    val monthDayText = "$monthFull $dayNum"

    return FlipClockTimeParts(
        hour2Digit = hour2Digit,
        hourCompact = hourCompact,
        minute2Digit = minute2Digit,
        amPm = amPm,
        dateShortText = dateShortText,
        weekdayFullText = weekdayFullText,
        monthDayText = monthDayText,
    )
}

fun formatWindCardinal(degrees: Int?): String {
    if (degrees == null) return ""
    val normalized = ((degrees % 360) + 360) % 360
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = ((normalized + 22.5) / 45.0).toInt() % 8
    return dirs[idx]
}

fun formatWindSummary(
    windSpeedKmh: Double?,
    windDirectionDegrees: Int?,
    useFahrenheit: Boolean,
    locale: Locale = Locale.getDefault(),
): String {
    if (windSpeedKmh == null) return "↑ —"
    val cardinal = formatWindCardinal(windDirectionDegrees)
    val speedFormatted = if (useFahrenheit) {
        val mph = windSpeedKmh * 0.621371
        String.format(locale, "%.1f mph", mph)
    } else {
        String.format(locale, "%.1f km/h", windSpeedKmh)
    }
    return if (cardinal.isNotEmpty()) {
        "↑ $speedFormatted $cardinal"
    } else {
        "↑ $speedFormatted"
    }
}

fun shortWeatherConditionLabel(weatherCode: Int): String = when (weatherCode) {
    0 -> "Clear Sky"
    1 -> "Fair"
    2 -> "Partly Cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 65, 66, 67 -> "Rain"
    71, 73, 75, 77 -> "Snow"
    80, 81, 82 -> "Showers"
    85, 86 -> "Snow"
    95, 96, 99 -> "Storm"
    else -> "Clear"
}

fun formatCompactDegree(
    tempC: Double,
    useFahrenheit: Boolean,
    includeUnit: Boolean,
): String {
    val value = if (useFahrenheit) {
        (tempC * 9.0 / 5.0 + 32.0).roundToInt()
    } else {
        tempC.roundToInt()
    }
    return if (includeUnit) {
        "$value°${if (useFahrenheit) "F" else "C"}"
    } else {
        "$value°"
    }
}

fun resolveNextFourForecastDays(
    calendar: Calendar = Calendar.getInstance(),
    locale: Locale = Locale.getDefault(),
): List<String> {
    val cal = (calendar.clone() as Calendar)
    val fmt = SimpleDateFormat("EEE", locale)
    return (1..4).map {
        cal.add(Calendar.DAY_OF_YEAR, 1)
        fmt.format(cal.time).trimEnd('.').uppercase(locale)
    }
}

fun formatCityLabels(
    cityName: String?,
    countryCode: String?,
    fallback: String,
): Pair<String, String> {
    val cleanCity = cityName?.trim()?.takeIf { it.isNotEmpty() }
    val cleanCountry = countryCode?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
    val shortCity = cleanCity ?: fallback
    val cityWithCountry = when {
        cleanCity != null && cleanCountry != null -> "$cleanCity, $cleanCountry"
        cleanCity != null -> cleanCity
        else -> fallback
    }
    return shortCity to cityWithCountry
}

@Composable
fun VolumetricWeatherArtwork(
    weatherCode: Int,
    isDay: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (!w.isFinite() || !h.isFinite() || w <= 0.5f || h <= 0.5f) return@Canvas
        when (weatherCode) {
            0 -> {
                if (isDay) {
                    drawVolumetricSun(Offset(w * 0.50f, h * 0.50f), size.minDimension * 0.31f, rays = true)
                } else {
                    drawVolumetricMoon(Offset(w * 0.50f, h * 0.50f), size.minDimension * 0.31f)
                }
            }

            1, 2 -> {
                if (isDay) {
                    drawVolumetricSun(Offset(w * 0.44f, h * 0.43f), size.minDimension * 0.28f, rays = true)
                } else {
                    drawVolumetricMoon(Offset(w * 0.41f, h * 0.41f), size.minDimension * 0.27f)
                }
                drawVolumetricCloud(
                    center = Offset(w * 0.55f, h * 0.61f),
                    cloudWidth = w * 0.72f,
                    cloudHeight = h * 0.44f,
                    stormTint = false,
                )
            }

            3 -> {
                drawVolumetricCloud(
                    center = Offset(w * 0.58f, h * 0.44f),
                    cloudWidth = w * 0.56f,
                    cloudHeight = h * 0.34f,
                    stormTint = true,
                )
                drawVolumetricCloud(
                    center = Offset(w * 0.48f, h * 0.56f),
                    cloudWidth = w * 0.78f,
                    cloudHeight = h * 0.46f,
                    stormTint = false,
                )
            }

            45, 48 -> {
                drawVolumetricCloud(
                    center = Offset(w * 0.50f, h * 0.44f),
                    cloudWidth = w * 0.72f,
                    cloudHeight = h * 0.40f,
                    stormTint = false,
                )
                drawFogBands(w, h)
            }

            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> {
                drawVolumetricCloud(
                    center = Offset(w * 0.50f, h * 0.42f),
                    cloudWidth = w * 0.76f,
                    cloudHeight = h * 0.44f,
                    stormTint = true,
                )
                drawRainStreaks(w, h)
            }

            71, 73, 75, 77, 85, 86 -> {
                drawVolumetricCloud(
                    center = Offset(w * 0.50f, h * 0.42f),
                    cloudWidth = w * 0.76f,
                    cloudHeight = h * 0.44f,
                    stormTint = false,
                )
                drawSnowFlakes(w, h)
            }

            95, 96, 99 -> {
                drawVolumetricCloud(
                    center = Offset(w * 0.50f, h * 0.40f),
                    cloudWidth = w * 0.78f,
                    cloudHeight = h * 0.44f,
                    stormTint = true,
                )
                drawLightningBolt(w, h)
            }

            else -> {
                drawVolumetricSun(Offset(w * 0.45f, h * 0.44f), size.minDimension * 0.28f, rays = true)
                drawVolumetricCloud(
                    center = Offset(w * 0.55f, h * 0.61f),
                    cloudWidth = w * 0.70f,
                    cloudHeight = h * 0.42f,
                    stormTint = false,
                )
            }
        }
    }
}

private fun DrawScope.drawVolumetricSun(center: Offset, radius: Float, rays: Boolean) {
    if (!radius.isFinite() || radius <= 0.5f) return
    // Wide, diffused solar bloom that fades organically into the sky
    val auraRadius = (radius * 1.90f).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xECFFF176),
                0.42f to Color(0xAAFFD54F),
                0.70f to Color(0x48FFB300),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = auraRadius,
        ),
        radius = auraRadius,
        center = center,
    )

    if (rays) {
        // Wider, softly tapered rays that blend seamlessly into the corona and fade outward
        val rayCount = 10
        val rStart = radius * 0.62f
        val rMid = radius * 1.16f
        val rTip = radius * 1.50f
        val rayBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.38f to Color(0xE0FFE57F),
                0.68f to Color(0x88FFD54F),
                0.88f to Color(0x2EFFB74D),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = rTip,
        )
        for (i in 0 until rayCount) {
            val angle = i * (2.0 * PI / rayCount)
            val baseSpread = 0.25
            val midSpread = 0.11
            val leftBaseX = center.x + rStart * cos(angle - baseSpread).toFloat()
            val leftBaseY = center.y + rStart * sin(angle - baseSpread).toFloat()
            val rightBaseX = center.x + rStart * cos(angle + baseSpread).toFloat()
            val rightBaseY = center.y + rStart * sin(angle + baseSpread).toFloat()
            val leftMidX = center.x + rMid * cos(angle - midSpread).toFloat()
            val leftMidY = center.y + rMid * sin(angle - midSpread).toFloat()
            val rightMidX = center.x + rMid * cos(angle + midSpread).toFloat()
            val rightMidY = center.y + rMid * sin(angle + midSpread).toFloat()
            val tipX = center.x + rTip * cos(angle).toFloat()
            val tipY = center.y + rTip * sin(angle).toFloat()

            val rayPath = Path().apply {
                moveTo(leftBaseX, leftBaseY)
                quadraticTo(leftMidX, leftMidY, tipX, tipY)
                quadraticTo(rightMidX, rightMidY, rightBaseX, rightBaseY)
                close()
            }
            drawPath(path = rayPath, brush = rayBrush)
        }
    }

    // Soft transitional corona bridge so the sun disc merges smoothly into the rays without a dark edge
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFF9C4),
                0.68f to Color(0xFFFFD54F),
                0.86f to Color(0xBBFFB74D),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = radius * 1.18f,
        ),
        radius = radius * 1.18f,
        center = center,
    )

    // Luminous central sun core with soft outer edge blending (no harsh darkened rim)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFFDE7),
                0.42f to Color(0xFFFFE57F),
                0.78f to Color(0xFFFFCA28),
                0.94f to Color(0xF5FFB74D),
                1.00f to Color(0xD6FFA726),
            ),
            center = Offset(center.x - radius * 0.20f, center.y - radius * 0.20f),
            radius = radius * 1.22f,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawVolumetricMoon(center: Offset, radius: Float) {
    if (!radius.isFinite() || radius <= 0.5f) return
    // Soft diffused pale cool-white / blue-silver outer glow
    val glowRadius = (radius * 1.85f).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0x80E4EEFF),
                0.46f to Color(0x46B8CBE8),
                0.76f to Color(0x188CA6CE),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )

    // Base lunar sphere with directional silver-white to cool slate shading
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFF9FBFF),
                0.38f to Color(0xFFE3EAF5),
                0.72f to Color(0xFFA7B4C9),
                0.92f to Color(0xFF727F96),
                1.00f to Color(0xFF566278),
            ),
            center = Offset(center.x - radius * 0.34f, center.y - radius * 0.34f),
            radius = radius * 1.48f,
        ),
        radius = radius,
        center = center,
    )

    // Clipped surface texture: maria washes, subtle highlands, ridges, and layered craters
    val moonClip = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius,
            ),
        )
    }
    clipPath(moonClip) {
        // Subtle lunar maria (soft low-opacity cool slate regions)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2A55637A), Color.Transparent),
                center = Offset(center.x - radius * 0.16f, center.y - radius * 0.10f),
                radius = radius * 0.56f,
            ),
            topLeft = Offset(center.x - radius * 0.62f, center.y - radius * 0.48f),
            size = Size(radius * 0.92f, radius * 0.72f),
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x244B586E), Color.Transparent),
                center = Offset(center.x + radius * 0.28f, center.y + radius * 0.18f),
                radius = radius * 0.48f,
            ),
            topLeft = Offset(center.x - radius * 0.10f, center.y - radius * 0.14f),
            size = Size(radius * 0.76f, radius * 0.64f),
        )

        // Faint highland ridge / light arc across upper-left quadrant
        drawArc(
            color = Color(0x28FFFFFF),
            startAngle = 195f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.78f, center.y - radius * 0.76f),
            size = Size(radius * 1.44f, radius * 1.36f),
            style = Stroke(width = (radius * 0.055f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )
        drawArc(
            color = Color(0x1C434F63),
            startAngle = 25f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.46f, center.y - radius * 0.36f),
            size = Size(radius * 1.04f, radius * 0.92f),
            style = Stroke(width = (radius * 0.045f).coerceAtLeast(0.8f), cap = StrokeCap.Round),
        )

        // Textured craters with soft inner basin shadow and directional rim highlight
        drawMoonCrater(
            cx = center.x - radius * 0.26f,
            cy = center.y - radius * 0.18f,
            rx = radius * 0.22f,
            ry = radius * 0.19f,
        )
        drawMoonCrater(
            cx = center.x + radius * 0.22f,
            cy = center.y + radius * 0.28f,
            rx = radius * 0.15f,
            ry = radius * 0.13f,
        )
        drawMoonCrater(
            cx = center.x + radius * 0.28f,
            cy = center.y - radius * 0.26f,
            rx = radius * 0.11f,
            ry = radius * 0.10f,
        )
        drawMoonCrater(
            cx = center.x - radius * 0.36f,
            cy = center.y + radius * 0.30f,
            rx = radius * 0.09f,
            ry = radius * 0.08f,
        )
        drawMoonCrater(
            cx = center.x + radius * 0.02f,
            cy = center.y + radius * 0.05f,
            rx = radius * 0.075f,
            ry = radius * 0.07f,
        )

        // Soft upper-left atmospheric limb catchlight
        drawArc(
            color = Color(0x40FFFFFF),
            startAngle = 148f,
            sweepAngle = 112f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.96f, center.y - radius * 0.96f),
            size = Size(radius * 1.92f, radius * 1.92f),
            style = Stroke(width = (radius * 0.05f).coerceAtLeast(0.9f), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawMoonCrater(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
) {
    // Soft outer rim highlight on the side facing away from the upper-left light (lit inner lower-right wall)
    drawOval(
        color = Color(0x28F2F6FF),
        topLeft = Offset(cx - rx + rx * 0.10f, cy - ry + ry * 0.10f),
        size = Size(rx * 2f, ry * 2f),
    )
    // Shaded inner basin
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(Color(0x36475469), Color(0x1678869D)),
            start = Offset(cx - rx, cy - ry),
            end = Offset(cx + rx, cy + ry),
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f),
    )
    // Faint inner crevice rim stroke on the shadowed upper-left edge
    drawArc(
        color = Color(0x2A3D495C),
        startAngle = 145f,
        sweepAngle = 125f,
        useCenter = false,
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = (rx * 0.16f).coerceAtLeast(0.7f), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawVolumetricCloud(
    center: Offset,
    cloudWidth: Float,
    cloudHeight: Float,
    stormTint: Boolean,
) {
    if (!cloudWidth.isFinite() || !cloudHeight.isFinite() || cloudWidth <= 0.5f || cloudHeight <= 0.5f) return
    val topHighlight = if (stormTint) Color(0xFFEDF2F8) else Color(0xFFFFFFFF)
    val topWhite = if (stormTint) Color(0xFFD5DFEC) else Color(0xFFF6F9FE)
    val midCloud = if (stormTint) Color(0xFFA2B2C6) else Color(0xFFE0E8F3)
    val baseShadow = if (stormTint) Color(0xFF6B7B92) else Color(0xFFAFBDD0)
    val deepUnderside = if (stormTint) Color(0xFF536278) else Color(0xFF94A5BC)

    // Soft ambient shadow beneath cloud
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4808101C), Color.Transparent),
            center = Offset(center.x, center.y + cloudHeight * 0.42f),
            radius = cloudWidth * 0.56f,
        ),
        topLeft = Offset(center.x - cloudWidth * 0.52f, center.y + cloudHeight * 0.22f),
        size = Size(cloudWidth * 1.04f, cloudHeight * 0.40f),
    )

    // Back-layer lobes (slightly cooler to give depth against the main foreground puff)
    val backPuffBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to topWhite.copy(alpha = 0.96f),
            0.52f to midCloud,
            1.00f to baseShadow,
        ),
        startY = center.y - cloudHeight * 0.55f,
        endY = center.y + cloudHeight * 0.50f,
    )
    val leftCenter = Offset(center.x - cloudWidth * 0.25f, center.y + cloudHeight * 0.12f)
    val leftRadius = cloudHeight * 0.34f
    drawCircle(brush = backPuffBrush, radius = leftRadius, center = leftCenter)

    val rightUpperCenter = Offset(center.x + cloudWidth * 0.18f, center.y + cloudHeight * 0.04f)
    val rightUpperRadius = cloudHeight * 0.36f
    drawCircle(brush = backPuffBrush, radius = rightUpperRadius, center = rightUpperCenter)

    val farRightCenter = Offset(center.x + cloudWidth * 0.31f, center.y + cloudHeight * 0.18f)
    val farRightRadius = cloudHeight * 0.28f
    drawCircle(brush = backPuffBrush, radius = farRightRadius, center = farRightCenter)

    // Subtle soft shadow crease behind foreground main puff for puff-overlap depth
    val mainCenter = Offset(center.x - cloudWidth * 0.04f, center.y - cloudHeight * 0.08f)
    val mainRadius = cloudHeight * 0.45f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                if (stormTint) Color(0x30364254) else Color(0x20687991),
                Color.Transparent,
            ),
            center = Offset(mainCenter.x + mainRadius * 0.10f, mainCenter.y + mainRadius * 0.14f),
            radius = mainRadius * 1.15f,
        ),
        radius = mainRadius * 1.15f,
        center = Offset(mainCenter.x + mainRadius * 0.10f, mainCenter.y + mainRadius * 0.14f),
    )

    // Main foreground upper-center lobe with multi-stop vertical & volumetric highlight
    val mainPuffBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to topHighlight,
            0.34f to topWhite,
            0.72f to midCloud,
            1.00f to baseShadow,
        ),
        startY = mainCenter.y - mainRadius,
        endY = center.y + cloudHeight * 0.46f,
    )
    drawCircle(brush = mainPuffBrush, radius = mainRadius, center = mainCenter)

    // Unifying cloud base with cooler slate-gray underside
    val baseBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to midCloud,
            0.55f to baseShadow,
            1.00f to deepUnderside,
        ),
        startY = center.y + cloudHeight * 0.04f,
        endY = center.y + cloudHeight * 0.47f,
    )
    drawRoundRect(
        brush = baseBrush,
        topLeft = Offset(center.x - cloudWidth * 0.38f, center.y + cloudHeight * 0.05f),
        size = Size(cloudWidth * 0.78f, cloudHeight * 0.41f),
        cornerRadius = CornerRadius(cloudHeight * 0.22f, cloudHeight * 0.22f),
    )

    // Soft top-edge rim highlights on upper puffs
    val rimColor = if (stormTint) Color(0x3CEFF5FC) else Color(0x66FFFFFF)
    val rimStroke = (cloudHeight * 0.04f).coerceAtLeast(0.8f)
    drawArc(
        color = rimColor,
        startAngle = 205f,
        sweepAngle = 115f,
        useCenter = false,
        topLeft = Offset(mainCenter.x - mainRadius * 0.90f, mainCenter.y - mainRadius * 0.90f),
        size = Size(mainRadius * 1.80f, mainRadius * 1.80f),
        style = Stroke(width = rimStroke, cap = StrokeCap.Round),
    )
    drawArc(
        color = rimColor.copy(alpha = rimColor.alpha * 0.70f),
        startAngle = 220f,
        sweepAngle = 95f,
        useCenter = false,
        topLeft = Offset(rightUpperCenter.x - rightUpperRadius * 0.88f, rightUpperCenter.y - rightUpperRadius * 0.88f),
        size = Size(rightUpperRadius * 1.76f, rightUpperRadius * 1.76f),
        style = Stroke(width = rimStroke * 0.85f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawRainStreaks(w: Float, h: Float) {
    val startY = h * 0.65f
    val len = h * 0.23f
    val strokeW = (w * 0.058f).coerceAtLeast(1.8f)
    val xs = listOf(0.32f, 0.50f, 0.68f)
    xs.forEachIndexed { idx, xFrac ->
        val x = w * xFrac
        val yOffset = if (idx % 2 == 1) h * 0.05f else 0f
        val pStart = Offset(x, startY + yOffset)
        val pEnd = Offset(x - w * 0.05f, startY + len + yOffset)

        // Subtle atmospheric mist halo around droplet
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0x3664B5F6), Color(0x18B3E5FC)),
                start = pStart,
                end = pEnd,
            ),
            start = pStart,
            end = pEnd,
            strokeWidth = strokeW * 1.75f,
            cap = StrokeCap.Round,
        )

        // Main droplet with soft gradient from mist tail to luminous sky-blue tip
        drawLine(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x4090CAF9),
                    0.45f to Color(0xDD64B5F6),
                    0.85f to Color(0xFF81D4FA),
                    1.00f to Color(0xFFE1F5FE),
                ),
                start = pStart,
                end = pEnd,
            ),
            start = pStart,
            end = pEnd,
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )

        // Crisp inner specular sheen near the lower half of the drop
        val sheenStart = Offset(
            x = pStart.x + (pEnd.x - pStart.x) * 0.45f,
            y = pStart.y + (pEnd.y - pStart.y) * 0.45f,
        )
        val sheenEnd = Offset(
            x = pStart.x + (pEnd.x - pStart.x) * 0.88f,
            y = pStart.y + (pEnd.y - pStart.y) * 0.88f,
        )
        drawLine(
            color = Color(0x70FFFFFF),
            start = sheenStart,
            end = sheenEnd,
            strokeWidth = (strokeW * 0.32f).coerceAtLeast(0.7f),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowFlakes(w: Float, h: Float) {
    val dots = listOf(
        Offset(w * 0.33f, h * 0.72f),
        Offset(w * 0.50f, h * 0.80f),
        Offset(w * 0.67f, h * 0.72f),
    )
    val baseR = (w * 0.045f).coerceAtLeast(1.8f)
    dots.forEach { pos ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x60E1F5FE), Color.Transparent),
                center = pos,
                radius = baseR * 2.0f,
            ),
            radius = baseR * 2.0f,
            center = pos,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFCDE6FF)),
                center = Offset(pos.x - baseR * 0.25f, pos.y - baseR * 0.25f),
                radius = baseR * 1.25f,
            ),
            radius = baseR,
            center = pos,
        )
    }
}

private fun DrawScope.drawLightningBolt(w: Float, h: Float) {
    val boltCenter = Offset(w * 0.51f, h * 0.73f)
    // Soft radial warm-yellow / cyan-white outer glow halo behind the bolt
    val haloRadius = w * 0.36f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0x88FFF59D),
                0.38f to Color(0x46FFE082),
                0.68f to Color(0x2880DEEA),
                1.00f to Color.Transparent,
            ),
            center = boltCenter,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = boltCenter,
    )

    val path = Path().apply {
        moveTo(w * 0.52f, h * 0.56f)
        lineTo(w * 0.43f, h * 0.74f)
        lineTo(w * 0.53f, h * 0.74f)
        lineTo(w * 0.45f, h * 0.92f)
        lineTo(w * 0.61f, h * 0.70f)
        lineTo(w * 0.51f, h * 0.70f)
        close()
    }

    // Soft outer corona stroke hugging the bolt edges
    drawPath(
        path = path,
        color = Color(0x66FFE57F),
        style = Stroke(
            width = (w * 0.045f).coerceAtLeast(1.4f),
            join = StrokeJoin.Round,
            cap = StrokeCap.Round,
        ),
    )

    // Luminous illuminated bolt fill
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFFFFF),
                0.35f to Color(0xFFFFEE58),
                0.78f to Color(0xFFFFCA28),
                1.00f to Color(0xFFFFA726),
            ),
            start = Offset(w * 0.52f, h * 0.56f),
            end = Offset(w * 0.45f, h * 0.92f),
        ),
    )
}

private fun DrawScope.drawFogBands(w: Float, h: Float) {
    val stroke = (h * 0.058f).coerceAtLeast(1.8f)
    listOf(0.68f, 0.80f).forEachIndexed { idx, yFrac ->
        val inset = if (idx == 0) 0.17f else 0.23f
        val start = Offset(w * inset, h * yFrac)
        val end = Offset(w * (1f - inset), h * yFrac)
        // Soft diffused mist halo
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color(0x42CFDCEB), Color.Transparent),
                startX = start.x,
                endX = end.x,
            ),
            start = start,
            end = end,
            strokeWidth = stroke * 1.9f,
            cap = StrokeCap.Round,
        )
        // Layered fog band tapering smoothly into transparency at both ends
        drawLine(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x22D8E2EE),
                    0.22f to Color(0xDCEAF1FA),
                    0.78f to Color(0xD8D8E2EE),
                    1.00f to Color(0x22D8E2EE),
                ),
                startX = start.x,
                endX = end.x,
            ),
            start = start,
            end = end,
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
