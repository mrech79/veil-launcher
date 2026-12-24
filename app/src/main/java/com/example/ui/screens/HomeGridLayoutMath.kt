package com.example.ui.screens

import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.example.model.AppItem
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

internal data class PreviewSidePlacement(
    val alignEnd: Boolean,
    val maxPreviewWidthDp: Float,
)

internal fun resolveNotificationPreviewSide(
    anchorLeftDp: Float,
    anchorWidthDp: Float,
    canvasMaxWidthDp: Float,
    preferAlignEndOnTie: Boolean,
    preferredMaxWidthDp: Float = 260f,
): PreviewSidePlacement {
    val safeCanvas = canvasMaxWidthDp.coerceAtLeast(1f)
    val safeLeft = anchorLeftDp.coerceIn(0f, safeCanvas)
    val safeRight = (anchorLeftDp + anchorWidthDp).coerceIn(safeLeft, safeCanvas)
    val availableLeftDp = safeRight
    val availableRightDp = (safeCanvas - safeLeft).coerceAtLeast(0f)
    val alignEnd = if (kotlin.math.abs(availableLeftDp - availableRightDp) <= 2f) {
        preferAlignEndOnTie
    } else {
        availableLeftDp > availableRightDp
    }
    val availableForSide = if (alignEnd) availableLeftDp else availableRightDp
    val minUsefulWidth = minOf(anchorWidthDp.coerceAtLeast(120f), preferredMaxWidthDp, safeCanvas)
    val maxPreviewWidthDp = availableForSide.coerceIn(minUsefulWidth, preferredMaxWidthDp.coerceAtMost(safeCanvas))
    return PreviewSidePlacement(
        alignEnd = alignEnd,
        maxPreviewWidthDp = maxPreviewWidthDp,
    )
}

internal data class HomeNotificationLayoutCandidate(
    val itemId: String,
    val restingLeftDp: Float,
    val restingTopDp: Float,
    val baseWidthDp: Float,
    val baseHeightDp: Float,
    val expandedLeftDp: Float,
    val expandedRightDp: Float,
    val expandedHeightDp: Float,
    val isShowingPreview: Boolean,
)

internal fun computeNotificationPreviewPushOffsets(
    candidates: List<HomeNotificationLayoutCandidate>,
    minVerticalGapDp: Float = 6f,
): Map<String, Float> {
    if (candidates.size <= 1 || candidates.none { it.isShowingPreview }) {
        return emptyMap()
    }
    val sorted = candidates.sortedWith(
        compareBy<HomeNotificationLayoutCandidate>(
            { it.restingTopDp },
            { it.restingLeftDp },
            { it.itemId },
        ),
    )
    val effectiveTop = FloatArray(sorted.size) { sorted[it].restingTopDp }
    val wasPushed = BooleanArray(sorted.size)

    for (i in sorted.indices) {
        val pusher = sorted[i]
        if (!pusher.isShowingPreview && !wasPushed[i]) continue

        val pusherTop = effectiveTop[i]
        val pusherHeight = if (pusher.isShowingPreview) {
            maxOf(pusher.baseHeightDp, pusher.expandedHeightDp)
        } else {
            pusher.baseHeightDp
        }
        val pusherExpandedBottom = pusherTop + pusherHeight
        val pLeft = minOf(pusher.restingLeftDp, pusher.expandedLeftDp)
        val pRight = maxOf(pusher.restingLeftDp + pusher.baseWidthDp, pusher.expandedRightDp)

        for (j in (i + 1) until sorted.size) {
            val target = sorted[j]
            val minBelowThreshold = pusher.restingTopDp + minOf(pusher.baseHeightDp * 0.55f, 24f)
            if (target.restingTopDp < minBelowThreshold) continue

            val tLeft = minOf(target.restingLeftDp, target.expandedLeftDp)
            val tRight = maxOf(target.restingLeftDp + target.baseWidthDp, target.expandedRightDp)
            val horizontalOverlap = minOf(pRight, tRight) - maxOf(pLeft, tLeft)
            if (horizontalOverlap <= 4f) continue

            val requiredTop = pusherExpandedBottom + minVerticalGapDp
            if (requiredTop > effectiveTop[j]) {
                effectiveTop[j] = requiredTop
                wasPushed[j] = true
            }
        }
    }

    return buildMap {
        for (i in sorted.indices) {
            val pushDp = (effectiveTop[i] - sorted[i].restingTopDp).coerceAtLeast(0f)
            if (pushDp > 0.5f) {
                put(sorted[i].itemId, pushDp)
            }
        }
    }
}

internal fun resolveWorkUserHandle(
    userManager: UserManager?,
    myUserHandle: UserHandle = Process.myUserHandle(),
): UserHandle? {
    if (userManager == null) return null
    val profiles = runCatching { userManager.userProfiles }.getOrNull().orEmpty()
    return profiles.firstOrNull { it != myUserHandle }
}

internal fun shouldShowWorkProfileToggle(
    folderName: String,
    apps: List<AppItem>,
    hasManagedWorkProfile: Boolean,
): Boolean {
    if (!hasManagedWorkProfile) return false
    return folderName.trim().equals("Work", ignoreCase = true) ||
        apps.any { it.isWorkProfile }
}

internal fun shouldShowBedtimeSpotifyButton(
    isBedtimeOrNightActive: Boolean,
    bedtimeSpotifyEnabled: Boolean,
    isDismissedForSession: Boolean,
    isManualOverrideEnabled: Boolean = false,
): Boolean = (isBedtimeOrNightActive && bedtimeSpotifyEnabled && !isDismissedForSession) ||
    isManualOverrideEnabled
