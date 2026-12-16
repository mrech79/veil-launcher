package com.example.ui.screens

import kotlin.math.abs
import kotlin.math.roundToInt

const val HOME_GRID_COLUMNS = 5
const val HOME_GRID_ROWS = 16
const val HOME_ALIGNED_SCALE = 1.5f
const val HOME_DRAG_FINGER_LIFT_DP = 52f

data class HomeGridSnapResult(
    val snappedXdp: Float,
    val snappedYdp: Float,
    val isAligned: Boolean,
    val targetCol: Int,
    val targetRow: Int,
    val cellWidthDp: Float,
    val cellHeightDp: Float,
)

data class ActiveHomeGridDragState(
    val itemId: String,
    val isWidget: Boolean,
    val targetCol: Int,
    val targetRow: Int,
    val isAligned: Boolean,
    val itemWidthDp: Float,
    val itemHeightDp: Float,
)

fun isHomeGridWidgetItem(itemId: String): Boolean =
    itemId == "builtin_header" ||
        itemId.startsWith("header_")

fun isHomeGridFolderItem(itemId: String): Boolean =
    itemId.startsWith("folder_")

data class FreeformDragBounds(
    val minXdp: Float,
    val maxXdp: Float,
    val minYdp: Float,
    val maxYdp: Float,
)

fun computeFreeformMediaPlayerBounds(
    canvasMaxWidthDp: Float,
    canvasMinYDp: Float,
    canvasMaxHeightDp: Float,
    itemWidthDp: Float,
    itemHeightDp: Float,
    horizontalMarginBleedDp: Float = 20f,
): FreeformDragBounds {
    val bleed = horizontalMarginBleedDp.coerceAtLeast(0f)
    val minX = -bleed
    val maxX = (canvasMaxWidthDp - itemWidthDp + bleed).coerceAtLeast(minX)
    val maxY = (canvasMaxHeightDp - itemHeightDp).coerceAtLeast(canvasMinYDp)
    return FreeformDragBounds(
        minXdp = minX,
        maxXdp = maxX,
        minYdp = canvasMinYDp,
        maxYdp = maxY,
    )
}

fun snapToHomeGrid5x8(
    candidateXdp: Float,
    candidateYdp: Float,
    itemWidthDp: Float,
    itemHeightDp: Float,
    canvasMaxWidthDp: Float,
    canvasMinYDp: Float,
    canvasMaxHeightDp: Float,
    isWidget: Boolean,
    columns: Int = HOME_GRID_COLUMNS,
    rows: Int = HOME_GRID_ROWS,
): HomeGridSnapResult {
    val safeCols = columns.coerceAtLeast(1)
    val safeRows = rows.coerceAtLeast(1)
    val safeWidth = canvasMaxWidthDp.coerceAtLeast(100f)
    val usableHeight = (canvasMaxHeightDp - canvasMinYDp).coerceAtLeast(80f)
    val cellWidthDp = safeWidth / safeCols.toFloat()
    val cellHeightDp = usableHeight / safeRows.toFloat()

    val maxX = (safeWidth - itemWidthDp).coerceAtLeast(0f)
    val maxY = (canvasMaxHeightDp - itemHeightDp).coerceAtLeast(canvasMinYDp)
    val clampedX = candidateXdp.coerceIn(0f, maxX)
    val clampedY = candidateYdp.coerceIn(canvasMinYDp, maxY)

    val anchorX: Float
    val anchorY: Float
    val targetCol: Int
    val targetRow: Int

    if (isWidget) {
        val rawCol = ((clampedX / cellWidthDp).roundToInt()).coerceIn(0, safeCols - 1)
        val rawRow = (((clampedY - canvasMinYDp) / cellHeightDp).roundToInt()).coerceIn(0, safeRows - 1)
        targetCol = rawCol
        targetRow = rawRow
        anchorX = (rawCol * cellWidthDp).coerceIn(0f, maxX)
        anchorY = (canvasMinYDp + rawRow * cellHeightDp).coerceIn(canvasMinYDp, maxY)
    } else {
        val centerBasedX = itemWidthDp <= cellWidthDp * 1.15f
        targetCol = if (centerBasedX) {
            (((clampedX + itemWidthDp * 0.5f) / cellWidthDp) - 0.5f)
                .roundToInt()
                .coerceIn(0, safeCols - 1)
        } else {
            (clampedX / cellWidthDp)
                .roundToInt()
                .coerceIn(0, safeCols - 1)
        }
        targetRow = ((((clampedY + itemHeightDp * 0.5f) - canvasMinYDp) / cellHeightDp) - 0.5f)
            .roundToInt()
            .coerceIn(0, safeRows - 1)

        anchorX = if (centerBasedX) {
            ((targetCol + 0.5f) * cellWidthDp - itemWidthDp * 0.5f).coerceIn(0f, maxX)
        } else {
            (targetCol * cellWidthDp).coerceIn(0f, maxX)
        }
        anchorY = (canvasMinYDp + (targetRow + 0.5f) * cellHeightDp - itemHeightDp * 0.5f)
            .coerceIn(canvasMinYDp, maxY)
    }

    val snapRadiusX = (cellWidthDp * 0.28f).coerceIn(10f, 18f)
    val snapRadiusY = (cellHeightDp * 0.28f).coerceIn(10f, 18f)
    val isAligned = abs(clampedX - anchorX) <= snapRadiusX &&
        abs(clampedY - anchorY) <= snapRadiusY

    return HomeGridSnapResult(
        snappedXdp = if (isAligned) anchorX else clampedX,
        snappedYdp = if (isAligned) anchorY else clampedY,
        isAligned = isAligned,
        targetCol = targetCol,
        targetRow = targetRow,
        cellWidthDp = cellWidthDp,
        cellHeightDp = cellHeightDp,
    )
}
