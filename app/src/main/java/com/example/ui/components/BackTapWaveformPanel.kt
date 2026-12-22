package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.service.BackTapTelemetrySnapshot
import com.example.service.SensorLaneSnapshot
import com.example.service.WaveformPeakMarker
import com.example.ui.theme.JetBrainsMonoFontFamily

private val LinearAccelCyan = Color(0xFF38BDF8)
private val GyroAmber = Color(0xFFF59E0B)
private val CapturedGreen = Color(0xFF4ADE80)
private val NoSignalMutedAmber = Color(0xFFFBBF24)

/**
 * Compact stacked per-sensor live sparkline/waveform panel rendered inside the
 * Register Tap calibration modal so users can visually inspect linear-acceleration
 * tap spikes, gyroscope variance, and optional raw-accelerometer activity.
 */
@Composable
fun BackTapWaveformPanel(
    telemetry: BackTapTelemetrySnapshot,
    modifier: Modifier = Modifier,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.68f)
    val rawAccelColor = contentColor.copy(alpha = 0.72f)
    val showRawLane = telemetry.rawAccel.subscribed
    val peakMarkersOnRawFallback = !telemetry.linearAccel.subscribed && showRawLane

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("back_tap_waveform_panel"),
    ) {
        // Ultra-compact status header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val indicatorColor = when {
                    telemetry.isFrozen -> CapturedGreen
                    telemetry.isCapturingWindow -> LinearAccelCyan
                    else -> contentColor.copy(alpha = 0.55f)
                }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(indicatorColor),
                )
                Text(
                    text = stringResource(
                        when {
                            telemetry.isFrozen -> R.string.back_tap_waveform_status_captured
                            telemetry.isCapturingWindow -> R.string.back_tap_waveform_status_capturing
                            else -> R.string.back_tap_waveform_status_live
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                    ),
                    color = if (telemetry.isFrozen) {
                        CapturedGreen
                    } else if (telemetry.isCapturingWindow) {
                        LinearAccelCyan
                    } else {
                        mutedColor
                    },
                    modifier = Modifier.testTag("back_tap_waveform_status_label"),
                )
            }
            Text(
                text = stringResource(R.string.back_tap_waveform_window_span),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                ),
                color = contentColor.copy(alpha = 0.52f),
            )
        }

        // Lane 1: Linear Acceleration (m/s²) with tap peak dots
        SensorWaveformLane(
            label = stringResource(R.string.back_tap_waveform_lane_linear),
            unitSuffix = stringResource(R.string.back_tap_waveform_unit_mps2),
            lane = telemetry.linearAccel,
            lineColor = LinearAccelCyan,
            canvasHeight = 48.dp,
            highlightStartFraction = telemetry.highlightStartFraction,
            highlightEndFraction = telemetry.highlightEndFraction,
            peakMarkers = if (!peakMarkersOnRawFallback) telemetry.peakMarkers else emptyList(),
            referencePeakMarkers = emptyList(),
            isFrozen = telemetry.isFrozen,
            testTag = "back_tap_waveform_lane_linear",
        )

        // Lane 2: Gyroscope (rad/s) with faint vertical reference guides aligned to tap peaks
        SensorWaveformLane(
            label = stringResource(R.string.back_tap_waveform_lane_gyro),
            unitSuffix = stringResource(R.string.back_tap_waveform_unit_rads),
            lane = telemetry.gyroscope,
            lineColor = GyroAmber,
            canvasHeight = 44.dp,
            highlightStartFraction = telemetry.highlightStartFraction,
            highlightEndFraction = telemetry.highlightEndFraction,
            peakMarkers = emptyList(),
            referencePeakMarkers = telemetry.peakMarkers,
            isFrozen = telemetry.isFrozen,
            testTag = "back_tap_waveform_lane_gyro",
        )

        // Lane 3 (optional): Raw Accelerometer delta (m/s²) when subscribed
        if (showRawLane) {
            SensorWaveformLane(
                label = stringResource(R.string.back_tap_waveform_lane_raw),
                unitSuffix = stringResource(R.string.back_tap_waveform_unit_mps2),
                lane = telemetry.rawAccel,
                lineColor = rawAccelColor,
                canvasHeight = 44.dp,
                highlightStartFraction = telemetry.highlightStartFraction,
                highlightEndFraction = telemetry.highlightEndFraction,
                peakMarkers = if (peakMarkersOnRawFallback) telemetry.peakMarkers else emptyList(),
                referencePeakMarkers = if (!peakMarkersOnRawFallback) telemetry.peakMarkers else emptyList(),
                isFrozen = telemetry.isFrozen,
                testTag = "back_tap_waveform_lane_raw",
            )
        }
    }
}

@Composable
private fun SensorWaveformLane(
    label: String,
    unitSuffix: String,
    lane: SensorLaneSnapshot,
    lineColor: Color,
    canvasHeight: Dp,
    highlightStartFraction: Float?,
    highlightEndFraction: Float?,
    peakMarkers: List<WaveformPeakMarker>,
    referencePeakMarkers: List<WaveformPeakMarker>,
    isFrozen: Boolean,
    testTag: String,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.65f)
    val surfaceBg = contentColor.copy(alpha = 0.06f)
    val borderColor = if (isFrozen) {
        CapturedGreen.copy(alpha = 0.34f)
    } else if (lane.hasRecentSignal) {
        lineColor.copy(alpha = 0.24f)
    } else {
        contentColor.copy(alpha = 0.12f)
    }

    val liveValueText = stringResource(
        R.string.back_tap_waveform_live_value,
        lane.currentValue,
        unitSuffix,
    )
    val peakText = stringResource(
        R.string.back_tap_waveform_peak_value,
        lane.sessionPeak,
    )
    val noSignalText = stringResource(R.string.back_tap_waveform_no_signal)
    val laneCd = if (lane.hasRecentSignal) {
        "$label $liveValueText, $peakText"
    } else {
        "$label $noSignalText"
    }

    val strokePath = remember { Path() }
    val fillPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = surfaceBg,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = laneCd }
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            // Top metric row: Sensor Name | Live Value + Peak (or No signal badge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (lane.hasRecentSignal) lineColor else contentColor.copy(alpha = 0.28f)),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                        ),
                        color = contentColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!lane.hasRecentSignal) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = NoSignalMutedAmber.copy(alpha = 0.14f),
                            border = BorderStroke(0.5.dp, NoSignalMutedAmber.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("${testTag}_no_signal"),
                        ) {
                            Text(
                                text = noSignalText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = NoSignalMutedAmber,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    } else {
                        Text(
                            text = liveValueText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = lineColor,
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = peakText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = mutedColor,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Lightweight Canvas sparkline/waveform
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(canvasHeight),
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val topPad = 4.dp.toPx()
                val bottomPad = 3.dp.toPx()
                val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = h - bottomPad

                // Subtle 50% and 0% gridlines
                val gridColor = contentColor.copy(alpha = 0.08f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, topPad + plotH * 0.5f),
                    end = Offset(w, topPad + plotH * 0.5f),
                    strokeWidth = 0.75.dp.toPx(),
                )
                drawLine(
                    color = contentColor.copy(alpha = 0.14f),
                    start = Offset(0f, baseY),
                    end = Offset(w, baseY),
                    strokeWidth = 0.75.dp.toPx(),
                )

                // Active / captured window highlight band
                if (highlightStartFraction != null && highlightEndFraction != null) {
                    val xStart = (highlightStartFraction.coerceIn(0f, 1f)) * w
                    val xEnd = (highlightEndFraction.coerceIn(0f, 1f)) * w
                    if (xEnd > xStart) {
                        val bandTint = if (isFrozen) CapturedGreen else lineColor
                        drawRect(
                            color = bandTint.copy(alpha = if (isFrozen) 0.13f else 0.10f),
                            topLeft = Offset(xStart, 0f),
                            size = Size(xEnd - xStart, h),
                        )
                        drawLine(
                            color = bandTint.copy(alpha = 0.35f),
                            start = Offset(xStart, 0f),
                            end = Offset(xStart, h),
                            strokeWidth = 1.dp.toPx(),
                        )
                        drawLine(
                            color = bandTint.copy(alpha = 0.35f),
                            start = Offset(xEnd, 0f),
                            end = Offset(xEnd, h),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }

                // Faint vertical alignment ticks from tap peaks on companion lanes
                for (ref in referencePeakMarkers) {
                    val rx = ref.xFraction.coerceIn(0f, 1f) * w
                    drawLine(
                        color = LinearAccelCyan.copy(alpha = 0.28f),
                        start = Offset(rx, topPad),
                        end = Offset(rx, baseY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                // Build waveform stroke + area fill path from max-pooled buckets
                val buckets = lane.buckets
                val bucketCount = buckets.size
                val maxScale = lane.maxScale.coerceAtLeast(0.5f)
                strokePath.reset()
                fillPath.reset()

                var hasAnyPoint = false
                var segmentOpen = false
                var segmentStartX = 0f
                var lastX = 0f

                for (i in 0 until bucketCount) {
                    val v = buckets[i]
                    if (v.isNaN()) {
                        if (segmentOpen) {
                            fillPath.lineTo(lastX, baseY)
                            fillPath.lineTo(segmentStartX, baseY)
                            fillPath.close()
                            segmentOpen = false
                        }
                        continue
                    }
                    val x = if (bucketCount > 1) {
                        (i.toFloat() / (bucketCount - 1).toFloat()) * w
                    } else {
                        w
                    }
                    val norm = (v / maxScale).coerceIn(0f, 1f)
                    val y = baseY - norm * plotH

                    if (!segmentOpen) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, baseY)
                        fillPath.lineTo(x, y)
                        segmentStartX = x
                        segmentOpen = true
                    } else {
                        strokePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    lastX = x
                    hasAnyPoint = true
                }

                if (segmentOpen) {
                    fillPath.lineTo(lastX, baseY)
                    fillPath.lineTo(segmentStartX, baseY)
                    fillPath.close()
                }

                if (hasAnyPoint) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lineColor.copy(alpha = 0.24f),
                                lineColor.copy(alpha = 0.02f),
                            ),
                            startY = topPad,
                            endY = baseY,
                        ),
                    )
                    drawPath(
                        path = strokePath,
                        color = lineColor,
                        style = Stroke(
                            width = 1.75.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                } else {
                    // Flatlined hint line when no samples are present
                    drawLine(
                        color = contentColor.copy(alpha = 0.16f),
                        start = Offset(0f, baseY - 1.dp.toPx()),
                        end = Offset(w, baseY - 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                // Detected tap peak markers/dots on the primary acceleration curve
                for (marker in peakMarkers) {
                    val mx = marker.xFraction.coerceIn(0f, 1f) * w
                    val norm = (marker.valueMps2 / maxScale).coerceIn(0f, 1f)
                    val my = baseY - norm * plotH

                    drawLine(
                        color = lineColor.copy(alpha = 0.35f),
                        start = Offset(mx, my),
                        end = Offset(mx, baseY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                    drawCircle(
                        color = lineColor.copy(alpha = 0.32f),
                        radius = 5.5.dp.toPx(),
                        center = Offset(mx, my),
                    )
                    drawCircle(
                        color = lineColor,
                        radius = 3.dp.toPx(),
                        center = Offset(mx, my),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 1.3.dp.toPx(),
                        center = Offset(mx, my),
                    )
                }
            }
        }
    }
}
