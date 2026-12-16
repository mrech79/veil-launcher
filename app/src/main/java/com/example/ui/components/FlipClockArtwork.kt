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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
        when (weatherCode) {
            0 -> {
                if (isDay) {
                    drawVolumetricSun(Offset(w * 0.50f, h * 0.50f), size.minDimension * 0.34f, rays = true)
                } else {
                    drawVolumetricMoon(Offset(w * 0.50f, h * 0.50f), size.minDimension * 0.33f)
                }
            }

            1, 2 -> {
                if (isDay) {
                    drawVolumetricSun(Offset(w * 0.42f, h * 0.42f), size.minDimension * 0.28f, rays = true)
                } else {
                    drawVolumetricMoon(Offset(w * 0.40f, h * 0.40f), size.minDimension * 0.27f)
                }
                drawVolumetricCloud(
                    center = Offset(w * 0.56f, h * 0.62f),
                    cloudWidth = w * 0.70f,
                    cloudHeight = h * 0.42f,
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
                drawVolumetricSun(Offset(w * 0.45f, h * 0.45f), size.minDimension * 0.28f, rays = true)
                drawVolumetricCloud(
                    center = Offset(w * 0.55f, h * 0.62f),
                    cloudWidth = w * 0.66f,
                    cloudHeight = h * 0.38f,
                    stormTint = false,
                )
            }
        }
    }
}

private fun DrawScope.drawVolumetricSun(center: Offset, radius: Float, rays: Boolean) {
    // Soft luminous solar aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xBBFFD54F),
                Color(0x55FFB300),
                Color.Transparent,
            ),
            center = center,
            radius = radius * 1.75f,
        ),
        radius = radius * 1.75f,
        center = center,
    )
    if (rays) {
        for (i in 0 until 12) {
            val angle = i * (2.0 * PI / 12.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = Color(0xCCFFE082),
                start = Offset(center.x + radius * 1.06f * cosA, center.y + radius * 1.06f * sinA),
                end = Offset(center.x + radius * 1.38f * cosA, center.y + radius * 1.38f * sinA),
                strokeWidth = (radius * 0.10f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round,
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF59D),
                Color(0xFFFFCA28),
                Color(0xFFF57C00),
            ),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.28f,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawVolumetricMoon(center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x66DCE4F2),
                Color.Transparent,
            ),
            center = center,
            radius = radius * 1.55f,
        ),
        radius = radius * 1.55f,
        center = center,
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFF2F5FA),
                Color(0xFF9EA8BA),
                Color(0xFF3E4756),
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = Color(0x336C7587),
        radius = radius * 0.20f,
        center = Offset(center.x - radius * 0.25f, center.y - radius * 0.16f),
    )
    drawCircle(
        color = Color(0x2B5B6475),
        radius = radius * 0.13f,
        center = Offset(center.x + radius * 0.18f, center.y + radius * 0.28f),
    )
}

private fun DrawScope.drawVolumetricCloud(
    center: Offset,
    cloudWidth: Float,
    cloudHeight: Float,
    stormTint: Boolean,
) {
    val topWhite = if (stormTint) Color(0xFFE3E9F2) else Color(0xFFFFFFFF)
    val midCloud = if (stormTint) Color(0xFFB3C0D1) else Color(0xFFE9EFF7)
    val baseShadow = if (stormTint) Color(0xFF7D8DA3) else Color(0xFFBDC8D8)

    // Drop shadow under cloud
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4509111E), Color.Transparent),
            center = Offset(center.x, center.y + cloudHeight * 0.42f),
            radius = cloudWidth * 0.56f,
        ),
        topLeft = Offset(center.x - cloudWidth * 0.52f, center.y + cloudHeight * 0.22f),
        size = Size(cloudWidth * 1.04f, cloudHeight * 0.40f),
    )

    val puffBrush = Brush.verticalGradient(
        colors = listOf(topWhite, midCloud, baseShadow),
        startY = center.y - cloudHeight * 0.62f,
        endY = center.y + cloudHeight * 0.50f,
    )

    // Left lobe
    drawCircle(
        brush = puffBrush,
        radius = cloudHeight * 0.34f,
        center = Offset(center.x - cloudWidth * 0.25f, center.y + cloudHeight * 0.12f),
    )
    // Main upper-center lobe
    drawCircle(
        brush = puffBrush,
        radius = cloudHeight * 0.45f,
        center = Offset(center.x - cloudWidth * 0.04f, center.y - cloudHeight * 0.08f),
    )
    // Secondary right-upper lobe
    drawCircle(
        brush = puffBrush,
        radius = cloudHeight * 0.36f,
        center = Offset(center.x + cloudWidth * 0.18f, center.y + cloudHeight * 0.04f),
    )
    // Far right lobe
    drawCircle(
        brush = puffBrush,
        radius = cloudHeight * 0.28f,
        center = Offset(center.x + cloudWidth * 0.31f, center.y + cloudHeight * 0.18f),
    )
    // Smooth bottom base unifying lobes
    drawRoundRect(
        brush = puffBrush,
        topLeft = Offset(center.x - cloudWidth * 0.38f, center.y + cloudHeight * 0.05f),
        size = Size(cloudWidth * 0.78f, cloudHeight * 0.41f),
        cornerRadius = CornerRadius(cloudHeight * 0.22f, cloudHeight * 0.22f),
    )
}

private fun DrawScope.drawRainStreaks(w: Float, h: Float) {
    val dropColor = Color(0xFF64B5F6)
    val startY = h * 0.66f
    val len = h * 0.22f
    val xs = listOf(0.32f, 0.50f, 0.68f)
    xs.forEachIndexed { idx, xFrac ->
        val x = w * xFrac
        val yOffset = if (idx % 2 == 1) h * 0.05f else 0f
        drawLine(
            color = dropColor,
            start = Offset(x, startY + yOffset),
            end = Offset(x - w * 0.05f, startY + len + yOffset),
            strokeWidth = (w * 0.06f).coerceAtLeast(1.8f),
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
    dots.forEach { pos ->
        drawCircle(
            color = Color(0xFFEBF5FF),
            radius = (w * 0.045f).coerceAtLeast(1.8f),
            center = pos,
        )
    }
}

private fun DrawScope.drawLightningBolt(w: Float, h: Float) {
    val path = Path().apply {
        moveTo(w * 0.52f, h * 0.56f)
        lineTo(w * 0.43f, h * 0.74f)
        lineTo(w * 0.53f, h * 0.74f)
        lineTo(w * 0.45f, h * 0.92f)
        lineTo(w * 0.61f, h * 0.70f)
        lineTo(w * 0.51f, h * 0.70f)
        close()
    }
    drawPath(path = path, color = Color(0xFFFFD54F))
}

private fun DrawScope.drawFogBands(w: Float, h: Float) {
    val stroke = (h * 0.06f).coerceAtLeast(1.8f)
    listOf(0.68f, 0.80f).forEachIndexed { idx, yFrac ->
        val inset = if (idx == 0) 0.18f else 0.24f
        drawLine(
            color = Color(0xCCD8E2EE),
            start = Offset(w * inset, h * yFrac),
            end = Offset(w * (1f - inset), h * yFrac),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
