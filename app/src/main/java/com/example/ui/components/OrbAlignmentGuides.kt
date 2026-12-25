package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalVeilAccent
import kotlin.math.abs

val ORB_CENTER_SNAP_RADIUS_DP: Dp = 7.dp
val ORB_ALIGNMENT_TOLERANCE_DP: Dp = 3.dp

enum class DraggedOrbKind {
    MAIN,
    MINI_SEARCH,
    SPOTIFY,
}

@Immutable
data class OrbSnapResult(
    val leftPx: Float,
    val topPx: Float,
    val snappedCenterX: Boolean,
    val snappedCenterY: Boolean,
)

private data class AlignmentSegment(
    val coordPx: Float,
    val startPx: Float,
    val endPx: Float,
    val isCenterMatch: Boolean,
)

fun computeCenteredVisualOrbRect(
    boxLeftPx: Float,
    boxTopPx: Float,
    boxSizePx: Float,
    visualSizePx: Float,
): Rect {
    val cx = boxLeftPx + boxSizePx * 0.5f
    val cy = boxTopPx + boxSizePx * 0.5f
    val half = visualSizePx * 0.5f
    return Rect(left = cx - half, top = cy - half, right = cx + half, bottom = cy + half)
}

fun computeOrbCenterSnap(
    rawLeftPx: Float,
    rawTopPx: Float,
    boxSizePx: Float,
    minLeftPx: Float,
    maxLeftPx: Float,
    minTopPx: Float,
    maxTopPx: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    snapRadiusPx: Float,
): OrbSnapResult {
    val rawCenterX = rawLeftPx + boxSizePx * 0.5f
    val rawCenterY = rawTopPx + boxSizePx * 0.5f
    val targetCenterX = containerWidthPx * 0.5f
    val targetCenterY = containerHeightPx * 0.5f

    val canSnapX = snapRadiusPx > 0f && abs(rawCenterX - targetCenterX) <= snapRadiusPx
    val canSnapY = snapRadiusPx > 0f && abs(rawCenterY - targetCenterY) <= snapRadiusPx

    val snappedLeft = if (canSnapX) {
        (targetCenterX - boxSizePx * 0.5f).coerceIn(minLeftPx, maxLeftPx)
    } else {
        rawLeftPx.coerceIn(minLeftPx, maxLeftPx)
    }
    val snappedTop = if (canSnapY) {
        (targetCenterY - boxSizePx * 0.5f).coerceIn(minTopPx, maxTopPx)
    } else {
        rawTopPx.coerceIn(minTopPx, maxTopPx)
    }

    val actualSnappedX = canSnapX && abs((snappedLeft + boxSizePx * 0.5f) - targetCenterX) <= 1f
    val actualSnappedY = canSnapY && abs((snappedTop + boxSizePx * 0.5f) - targetCenterY) <= 1f

    return OrbSnapResult(
        leftPx = snappedLeft,
        topPx = snappedTop,
        snappedCenterX = actualSnappedX,
        snappedCenterY = actualSnappedY,
    )
}

private fun MutableList<AlignmentSegment>.addOrMergeSegment(candidate: AlignmentSegment) {
    val existingIndex = indexOfFirst { abs(it.coordPx - candidate.coordPx) <= 1f }
    if (existingIndex >= 0) {
        val existing = this[existingIndex]
        this[existingIndex] = AlignmentSegment(
            coordPx = existing.coordPx,
            startPx = minOf(existing.startPx, candidate.startPx),
            endPx = maxOf(existing.endPx, candidate.endPx),
            isCenterMatch = existing.isCenterMatch || candidate.isCenterMatch,
        )
    } else {
        add(candidate)
    }
}

/**
 * Renders subtle dashed screen-center crosshairs plus orb-to-orb edge/center alignment guides.
 * Caller must mount this only while an orb drag is active for zero idle draw cost.
 */
@Composable
fun OrbAlignmentGuidesOverlay(
    draggedRect: Rect,
    otherRects: List<Rect>,
    snappedCenterX: Boolean,
    snappedCenterY: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val neutralInk = if (adaptiveContrast.isOverrideActive || !isLightWallpaper) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val tolerancePx = with(density) { ORB_ALIGNMENT_TOLERANCE_DP.toPx() }
    val extendPx = with(density) { 14.dp.toPx() }
    val centerDashEffect = remember(density) {
        with(density) {
            PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f)
        }
    }
    val alignDashEffect = remember(density) {
        with(density) {
            PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
        }
    }

    val verticalMatches = remember(draggedRect, otherRects, tolerancePx, extendPx) {
        buildList {
            if (draggedRect.isEmpty) return@buildList
            val dragXAnchors = listOf(
                draggedRect.left to false,
                draggedRect.center.x to true,
                draggedRect.right to false,
            )
            otherRects.forEach { other ->
                if (other.isEmpty) return@forEach
                val otherXAnchors = listOf(
                    other.left to false,
                    other.center.x to true,
                    other.right to false,
                )
                val segTop = minOf(draggedRect.top, other.top) - extendPx
                val segBottom = maxOf(draggedRect.bottom, other.bottom) + extendPx
                for ((dx, dCenter) in dragXAnchors) {
                    for ((ox, oCenter) in otherXAnchors) {
                        if (abs(dx - ox) <= tolerancePx) {
                            addOrMergeSegment(
                                AlignmentSegment(
                                    coordPx = ox,
                                    startPx = segTop,
                                    endPx = segBottom,
                                    isCenterMatch = dCenter && oCenter,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
    val horizontalMatches = remember(draggedRect, otherRects, tolerancePx, extendPx) {
        buildList {
            if (draggedRect.isEmpty) return@buildList
            val dragYAnchors = listOf(
                draggedRect.top to false,
                draggedRect.center.y to true,
                draggedRect.bottom to false,
            )
            otherRects.forEach { other ->
                if (other.isEmpty) return@forEach
                val otherYAnchors = listOf(
                    other.top to false,
                    other.center.y to true,
                    other.bottom to false,
                )
                val segLeft = minOf(draggedRect.left, other.left) - extendPx
                val segRight = maxOf(draggedRect.right, other.right) + extendPx
                for ((dy, dCenter) in dragYAnchors) {
                    for ((oy, oCenter) in otherYAnchors) {
                        if (abs(dy - oy) <= tolerancePx) {
                            addOrMergeSegment(
                                AlignmentSegment(
                                    coordPx = oy,
                                    startPx = segLeft,
                                    endPx = segRight,
                                    isCenterMatch = dCenter && oCenter,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("orb_alignment_guides_overlay"),
    ) {
        val midX = size.width * 0.5f
        val midY = size.height * 0.5f
        val baseStrokePx = 1.dp.toPx()
        val activeStrokePx = 1.35.dp.toPx()

        // Vertical screen-center crosshair (highlights when orb center.x snaps to midX)
        drawLine(
            color = if (snappedCenterX) accentColor.copy(alpha = 0.80f) else neutralInk.copy(alpha = 0.28f),
            start = Offset(midX, 0f),
            end = Offset(midX, size.height),
            strokeWidth = if (snappedCenterX) activeStrokePx else baseStrokePx,
            cap = StrokeCap.Round,
            pathEffect = centerDashEffect,
        )

        // Horizontal screen-center crosshair (highlights when orb center.y snaps to midY)
        drawLine(
            color = if (snappedCenterY) accentColor.copy(alpha = 0.80f) else neutralInk.copy(alpha = 0.28f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = if (snappedCenterY) activeStrokePx else baseStrokePx,
            cap = StrokeCap.Round,
            pathEffect = centerDashEffect,
        )

        // Orb-to-orb vertical alignment lines (edges and centers)
        verticalMatches.forEach { seg ->
            val clampedStart = seg.startPx.coerceIn(0f, size.height)
            val clampedEnd = seg.endPx.coerceIn(0f, size.height)
            drawLine(
                color = if (seg.isCenterMatch) {
                    accentColor.copy(alpha = 0.72f)
                } else {
                    neutralInk.copy(alpha = 0.52f)
                },
                start = Offset(seg.coordPx, clampedStart),
                end = Offset(seg.coordPx, clampedEnd),
                strokeWidth = if (seg.isCenterMatch) 1.25.dp.toPx() else baseStrokePx,
                cap = StrokeCap.Round,
                pathEffect = alignDashEffect,
            )
        }

        // Orb-to-orb horizontal alignment lines (edges and centers)
        horizontalMatches.forEach { seg ->
            val clampedStart = seg.startPx.coerceIn(0f, size.width)
            val clampedEnd = seg.endPx.coerceIn(0f, size.width)
            drawLine(
                color = if (seg.isCenterMatch) {
                    accentColor.copy(alpha = 0.72f)
                } else {
                    neutralInk.copy(alpha = 0.52f)
                },
                start = Offset(clampedStart, seg.coordPx),
                end = Offset(clampedEnd, seg.coordPx),
                strokeWidth = if (seg.isCenterMatch) 1.25.dp.toPx() else baseStrokePx,
                cap = StrokeCap.Round,
                pathEffect = alignDashEffect,
            )
        }
    }
}
