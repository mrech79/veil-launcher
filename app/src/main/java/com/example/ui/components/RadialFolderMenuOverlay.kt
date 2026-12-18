package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FolderPopupDefaults
import com.example.model.HomeFolderUi
import com.example.model.NotificationPreviewPrivacy
import com.example.model.RadialFanNotificationItem
import com.example.model.UnifiedVeilColorScale
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val RADIAL_BUTTON_SETTINGS_ID = "__button_settings__"

sealed interface RadialArcTarget {
    data object ButtonSettings : RadialArcTarget
    data class Folder(val folderId: String) : RadialArcTarget
}

@Immutable
data class RadialArcSlot(
    val entryId: String,
    val angleDeg: Float,
    val centerPx: Offset,
)

@Immutable
data class RadialArcLayout(
    val originPx: Offset,
    val radiusPx: Float,
    val minAngleDeg: Float,
    val maxAngleDeg: Float,
    val innerDeadzonePx: Float,
    val outerCancelRadiusPx: Float,
    val slots: List<RadialArcSlot>,
)

@Immutable
data class RadialArcSafeInsets(
    val leftPx: Float = 0f,
    val topPx: Float = 0f,
    val rightPx: Float = 0f,
    val bottomPx: Float = 0f,
)

private data class RadialAngleInterval(
    val startDeg: Float,
    val endDeg: Float,
    val allValid: Boolean = false,
) {
    val spanDeg: Float get() = endDeg - startDeg
}

private data class RadialArcCandidate(
    val radiusPx: Float,
    val minAngleDeg: Float,
    val maxAngleDeg: Float,
    val chordDistancePx: Float,
)

private fun findLongestValidAngleInterval(
    originPx: Offset,
    radiusPx: Float,
    leftLimitPx: Float,
    rightLimitPx: Float,
    topLimitPx: Float,
    bottomLimitPx: Float,
): RadialAngleInterval? {
    val valid = BooleanArray(360)
    var validCount = 0
    for (i in 0 until 360) {
        val deg = i - 180
        val rad = deg * PI.toFloat() / 180f
        val x = originPx.x + radiusPx * cos(rad)
        val y = originPx.y + radiusPx * sin(rad)
        val inside = x in leftLimitPx..rightLimitPx && y in topLimitPx..bottomLimitPx
        valid[i] = inside
        if (inside) validCount++
    }
    if (validCount == 360) {
        return RadialAngleInterval(startDeg = -180f, endDeg = 180f, allValid = true)
    }
    if (validCount == 0) {
        return null
    }

    val runs = mutableListOf<RadialAngleInterval>()
    var idx = 0
    while (idx < 360) {
        if (!valid[idx]) {
            idx++
            continue
        }
        val runStart = idx
        while (idx + 1 < 360 && valid[idx + 1]) {
            idx++
        }
        val runEnd = idx
        runs.add(
            RadialAngleInterval(
                startDeg = (runStart - 180).toFloat(),
                endDeg = (runEnd - 180).toFloat(),
            ),
        )
        idx++
    }

    // Merge wrap-around interval across +179 -> -180 so leftward arcs remain contiguous.
    if (runs.size >= 2 && valid[0] && valid[359]) {
        val first = runs.removeAt(0)
        val last = runs.removeAt(runs.lastIndex)
        runs.add(
            RadialAngleInterval(
                startDeg = last.startDeg,
                endDeg = first.endDeg + 360f,
            ),
        )
    }

    return runs.maxWithOrNull(
        compareBy<RadialAngleInterval> { it.spanDeg }
            .thenBy { -abs(((it.startDeg + it.endDeg) * 0.5f) - (-90f)) },
    )
}

fun computeRadialArcLayout(
    originPx: Offset,
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    entryIds: List<String>,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    iconScale: Float = 1.0f,
): RadialArcLayout {
    val safeWidth = screenWidthPx.coerceAtLeast(180f * density)
    val safeHeight = screenHeightPx.coerceAtLeast(320f * density)
    val clampedScale = iconScale.coerceIn(0.85f, 1.45f)
    val slotClearancePx = maxOf(42f, 38f * clampedScale) * density
    val leftLimitPx = maxOf(42f * density, safeInsets.leftPx + slotClearancePx)
    val rightLimitPx = minOf(safeWidth - 42f * density, safeWidth - safeInsets.rightPx - slotClearancePx)
        .coerceAtLeast(leftLimitPx)
    val topLimitPx = maxOf(48f * density, safeInsets.topPx + slotClearancePx)
    val bottomLimitPx = minOf(safeHeight - 44f * density, safeHeight - safeInsets.bottomPx - slotClearancePx)
        .coerceAtLeast(topLimitPx)

    // If the center button sits near/past an edge or system bar inset, shift the arc anchor
    // inward into safe bounds so the expanded fan never clips off-screen.
    val arcAnchorPx = Offset(
        x = originPx.x.coerceIn(leftLimitPx, rightLimitPx),
        y = originPx.y.coerceIn(topLimitPx, bottomLimitPx),
    )

    val minPreferredChordPx = maxOf(58f, 54f * clampedScale) * density
    val desiredSpanDeg = when {
        entryIds.size <= 1 -> 0f
        entryIds.size <= 6 -> 166f
        else -> ((entryIds.size - 1) * 31f).coerceIn(166f, 228f)
    }

    val candidateRadii = listOf(176f, 194f, 212f, 160f, 144f, 126f, 108f, 92f).map { it * density }
    val evaluatedCandidates = mutableListOf<RadialArcCandidate>()

    for (radiusPx in candidateRadii) {
        val interval = findLongestValidAngleInterval(
            originPx = arcAnchorPx,
            radiusPx = radiusPx,
            leftLimitPx = leftLimitPx,
            rightLimitPx = rightLimitPx,
            topLimitPx = topLimitPx,
            bottomLimitPx = bottomLimitPx,
        ) ?: continue
        if (entryIds.size > 1 && interval.spanDeg < 24f) continue

        val halfDesired = desiredSpanDeg * 0.5f
        val (minAngleDeg, maxAngleDeg) = when {
            entryIds.size <= 1 -> {
                val centerAngle = when {
                    interval.allValid || (-90f in interval.startDeg..interval.endDeg) -> -90f
                    270f in interval.startDeg..interval.endDeg -> -90f
                    else -> (interval.startDeg + interval.endDeg) * 0.5f
                }
                centerAngle to centerAngle
            }
            interval.allValid ||
                (interval.startDeg <= -90f - halfDesired && interval.endDeg >= -90f + halfDesired) ||
                (interval.startDeg <= 270f - halfDesired && interval.endDeg >= 270f + halfDesired) -> {
                (-90f - halfDesired) to (-90f + halfDesired)
            }
            else -> {
                val usedSpan = minOf(interval.spanDeg, desiredSpanDeg)
                val midAngle = (interval.startDeg + interval.endDeg) * 0.5f
                (midAngle - usedSpan * 0.5f) to (midAngle + usedSpan * 0.5f)
            }
        }

        val chordPx = if (entryIds.size <= 1) {
            minPreferredChordPx
        } else {
            val stepHalfRad = ((maxAngleDeg - minAngleDeg) / (entryIds.size - 1).toFloat()) * 0.5f * PI.toFloat() / 180f
            2f * radiusPx * sin(stepHalfRad).coerceAtLeast(0f)
        }

        val candidate = RadialArcCandidate(
            radiusPx = radiusPx,
            minAngleDeg = minAngleDeg,
            maxAngleDeg = maxAngleDeg,
            chordDistancePx = chordPx,
        )
        evaluatedCandidates.add(candidate)

        if (chordPx >= minPreferredChordPx && (entryIds.size <= 1 || (maxAngleDeg - minAngleDeg) >= 36f)) {
            break
        }
    }

    val chosen = evaluatedCandidates.firstOrNull {
        it.chordDistancePx >= minPreferredChordPx && (entryIds.size <= 1 || (it.maxAngleDeg - it.minAngleDeg) >= 36f)
    } ?: evaluatedCandidates.maxByOrNull {
        minOf(it.chordDistancePx, 64f * density) + (it.maxAngleDeg - it.minAngleDeg) * 0.12f
    } ?: run {
        val centerTargetX = (leftLimitPx + rightLimitPx) * 0.5f
        val centerTargetY = (topLimitPx + bottomLimitPx) * 0.5f
        val towardCenterDeg = Math.toDegrees(
            atan2((centerTargetY - arcAnchorPx.y).toDouble(), (centerTargetX - arcAnchorPx.x).toDouble()),
        ).toFloat()
        val fallbackSpan = if (entryIds.size <= 1) 0f else 96f
        RadialArcCandidate(
            radiusPx = 104f * density,
            minAngleDeg = towardCenterDeg - fallbackSpan * 0.5f,
            maxAngleDeg = towardCenterDeg + fallbackSpan * 0.5f,
            chordDistancePx = minPreferredChordPx,
        )
    }

    val radiusPx = chosen.radiusPx
    val chosenMinAngleDeg = chosen.minAngleDeg
    val chosenMaxAngleDeg = chosen.maxAngleDeg

    val rawPositions = when {
        entryIds.isEmpty() -> emptyList()
        entryIds.size == 1 -> {
            val midAngle = (chosenMinAngleDeg + chosenMaxAngleDeg) * 0.5f
            val rad = midAngle * PI.toFloat() / 180f
            listOf(
                entryIds.first() to Offset(
                    x = (arcAnchorPx.x + radiusPx * cos(rad)).coerceIn(leftLimitPx, rightLimitPx),
                    y = (arcAnchorPx.y + radiusPx * sin(rad)).coerceIn(topLimitPx, bottomLimitPx),
                ),
            )
        }
        else -> {
            val step = (chosenMaxAngleDeg - chosenMinAngleDeg) / (entryIds.size - 1).toFloat()
            entryIds.mapIndexed { index, id ->
                val angleDeg = chosenMinAngleDeg + step * index
                val rad = angleDeg * PI.toFloat() / 180f
                id to Offset(
                    x = (arcAnchorPx.x + radiusPx * cos(rad)).coerceIn(leftLimitPx, rightLimitPx),
                    y = (arcAnchorPx.y + radiusPx * sin(rad)).coerceIn(topLimitPx, bottomLimitPx),
                )
            }
        }
    }

    val chosenMidAngle = (chosenMinAngleDeg + chosenMaxAngleDeg) * 0.5f
    val slots = rawPositions.map { (id, centerPx) ->
        var slotAngleDeg = if (arcAnchorPx == originPx) {
            // Preserve exact arc parameterization when unshifted
            val idx = rawPositions.indexOfFirst { it.first == id }
            if (rawPositions.size <= 1) chosenMidAngle
            else chosenMinAngleDeg + ((chosenMaxAngleDeg - chosenMinAngleDeg) / (rawPositions.size - 1).toFloat()) * idx
        } else {
            Math.toDegrees(
                atan2((centerPx.y - originPx.y).toDouble(), (centerPx.x - originPx.x).toDouble()),
            ).toFloat()
        }
        while (slotAngleDeg - chosenMidAngle > 180f) slotAngleDeg -= 360f
        while (slotAngleDeg - chosenMidAngle < -180f) slotAngleDeg += 360f
        RadialArcSlot(
            entryId = id,
            angleDeg = slotAngleDeg,
            centerPx = centerPx,
        )
    }

    val minAngleDeg = slots.minOfOrNull { it.angleDeg } ?: chosenMinAngleDeg
    val maxAngleDeg = slots.maxOfOrNull { it.angleDeg } ?: chosenMaxAngleDeg

    return RadialArcLayout(
        originPx = originPx,
        radiusPx = radiusPx,
        minAngleDeg = minAngleDeg,
        maxAngleDeg = maxAngleDeg,
        innerDeadzonePx = 42f * density,
        outerCancelRadiusPx = radiusPx + 124f * density,
        slots = slots,
    )
}

fun hitTestRadialSlot(
    layout: RadialArcLayout,
    fingerPx: Offset,
): RadialArcSlot? {
    if (layout.slots.isEmpty()) return null
    val dx = fingerPx.x - layout.originPx.x
    val dy = fingerPx.y - layout.originPx.y
    val dist = hypot(dx, dy)
    if (dist < layout.innerDeadzonePx || dist > layout.outerCancelRadiusPx) {
        return null
    }

    val midAngleDeg = (layout.minAngleDeg + layout.maxAngleDeg) * 0.5f
    var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    while (angleDeg - midAngleDeg > 180f) angleDeg -= 360f
    while (angleDeg - midAngleDeg < -180f) angleDeg += 360f

    val stepDeg = if (layout.slots.size >= 2) {
        (layout.maxAngleDeg - layout.minAngleDeg) / (layout.slots.size - 1).toFloat()
    } else {
        36f
    }
    val angularMargin = minOf(24f, maxOf(14f, stepDeg * 0.65f))
    if (angleDeg < layout.minAngleDeg - angularMargin ||
        angleDeg > layout.maxAngleDeg + angularMargin
    ) {
        return null
    }

    return layout.slots.minByOrNull { abs(it.angleDeg - angleDeg) }
}

fun resolveRadialTarget(
    slot: RadialArcSlot?,
    folders: List<HomeFolderUi>,
): RadialArcTarget? {
    slot ?: return null
    if (slot.entryId == RADIAL_BUTTON_SETTINGS_ID) return RadialArcTarget.ButtonSettings
    val folderId = slot.entryId.removePrefix("folder_")
    return if (folders.any { it.folder.id == folderId }) {
        RadialArcTarget.Folder(folderId)
    } else {
        null
    }
}

@Immutable
data class RadialRimNotificationDot(
    val folderId: String,
    val angleDeg: Float,
    val directionUnit: Offset,
    val rimOffsetPx: Offset,
    val unreadCount: Int,
)

/**
 * Mirrors each folder's orange notification dot onto the outer rim of the central 5-way circle,
 * aligned along the exact angle/vector pointing toward that folder's actual screen-edge-adjusted
 * slot position on the expanded fan arc.
 */
fun computeRadialRimNotificationDots(
    layout: RadialArcLayout,
    unreadCountByFolderId: Map<String, Int>,
    rimRadiusPx: Float,
): List<RadialRimNotificationDot> {
    if (layout.slots.isEmpty() || unreadCountByFolderId.isEmpty() || rimRadiusPx <= 0f) {
        return emptyList()
    }
    return buildList {
        layout.slots.forEach { slot ->
            if (!slot.entryId.startsWith("folder_")) return@forEach
            val folderId = slot.entryId.removePrefix("folder_")
            val count = unreadCountByFolderId[folderId] ?: 0
            if (count <= 0) return@forEach

            val dx = slot.centerPx.x - layout.originPx.x
            val dy = slot.centerPx.y - layout.originPx.y
            val dist = hypot(dx, dy)
            val (unitX, unitY, angleDeg) = if (dist > 0.001f) {
                Triple(
                    dx / dist,
                    dy / dist,
                    Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat(),
                )
            } else {
                val rad = slot.angleDeg * PI.toFloat() / 180f
                Triple(cos(rad), sin(rad), slot.angleDeg)
            }
            add(
                RadialRimNotificationDot(
                    folderId = folderId,
                    angleDeg = angleDeg,
                    directionUnit = Offset(unitX, unitY),
                    rimOffsetPx = Offset(unitX * rimRadiusPx, unitY * rimRadiusPx),
                    unreadCount = count,
                ),
            )
        }
    }
}

@Immutable
data class RadialFanGestureState(
    val activeSlotId: String? = null,
    val slotEntryPointerPx: Offset = Offset.Zero,
    val isStackScrollLocked: Boolean = false,
    val stackLockAnchorYPx: Float = 0f,
    val highlightedNotificationIndex: Int? = null,
    val isClearAllArmed: Boolean = false,
    val clearAllAnchorYPx: Float = 0f,
)

fun stepRadialFanGesture(
    current: RadialFanGestureState,
    layout: RadialArcLayout,
    pointerPx: Offset,
    density: Float,
    folderNotificationCounts: Map<String, Int>,
    clearAllPillBoundsPx: Rect? = null,
): RadialFanGestureState {
    val safeDensity = density.coerceAtLeast(0.5f)
    val scrollStepPx = 36f * safeDensity
    val unlockDownThresholdPx = 42f * safeDensity
    val lockUpwardThresholdPx = 28f * safeDensity

    // 1) Locked stack-scroll mode: horizontal wobble cannot switch adjacent folders.
    if (current.isStackScrollLocked) {
        val folderId = current.activeSlotId?.removePrefix("folder_")
        val count = folderId?.let { folderNotificationCounts[it] } ?: 0
        if (folderId != null && count > 0) {
            val distFromOrigin = hypot(
                pointerPx.x - layout.originPx.x,
                pointerPx.y - layout.originPx.y,
            )
            val upwardTravelPx = current.stackLockAnchorYPx - pointerPx.y
            val shouldUnlock = distFromOrigin < layout.innerDeadzonePx * 0.85f ||
                upwardTravelPx < -unlockDownThresholdPx
            if (!shouldUnlock) {
                val rawIndex = if (upwardTravelPx <= 0f) 0 else (upwardTravelPx / scrollStepPx).toInt()
                val clampedIndex = rawIndex.coerceIn(0, count - 1)
                // Prevent excess dead-slack above the highest notification so pulling down scrolls back immediately.
                val maxTrackedAnchorY = pointerPx.y + (count - 1) * scrollStepPx + scrollStepPx * 0.75f
                val adjustedAnchorY = minOf(current.stackLockAnchorYPx, maxTrackedAnchorY)
                return current.copy(
                    stackLockAnchorYPx = adjustedAnchorY,
                    highlightedNotificationIndex = clampedIndex,
                    isClearAllArmed = false,
                )
            }
        }
    }

    // 2) Settings gear Clear All pill arming/disarming.
    if (current.activeSlotId == RADIAL_BUTTON_SETTINGS_ID) {
        val inflatedPill = clearAllPillBoundsPx?.inflate(12f * safeDensity)
        val insidePill = inflatedPill?.contains(pointerPx) == true
        val upwardFromGear = if (current.slotEntryPointerPx != Offset.Zero) {
            current.slotEntryPointerPx.y - pointerPx.y
        } else {
            0f
        }
        val horizFromGear = if (current.slotEntryPointerPx != Offset.Zero) {
            abs(pointerPx.x - current.slotEntryPointerPx.x)
        } else {
            Float.MAX_VALUE
        }

        if (current.isClearAllArmed) {
            val stillArmed = insidePill || (
                pointerPx.y <= current.clearAllAnchorYPx + 22f * safeDensity &&
                    horizFromGear <= 84f * safeDensity
                )
            if (stillArmed) {
                return current.copy(
                    activeSlotId = RADIAL_BUTTON_SETTINGS_ID,
                    isClearAllArmed = true,
                )
            }
        } else if (
            insidePill ||
            (upwardFromGear >= lockUpwardThresholdPx && horizFromGear <= 64f * safeDensity)
        ) {
            return current.copy(
                activeSlotId = RADIAL_BUTTON_SETTINGS_ID,
                isStackScrollLocked = false,
                highlightedNotificationIndex = null,
                isClearAllArmed = true,
                clearAllAnchorYPx = pointerPx.y,
            )
        }
    }

    // 3) Check transition from a spotlighted folder with active notifications into stack-scroll mode.
    val hitSlot = hitTestRadialSlot(layout, pointerPx)
    if (current.activeSlotId != null && current.activeSlotId.startsWith("folder_")) {
        val currentFolderId = current.activeSlotId.removePrefix("folder_")
        val activeCount = folderNotificationCounts[currentFolderId] ?: 0
        if (activeCount > 0 && current.slotEntryPointerPx != Offset.Zero) {
            val upwardFromEntry = current.slotEntryPointerPx.y - pointerPx.y
            val horizontalFromEntry = abs(pointerPx.x - current.slotEntryPointerPx.x)
            val currentSlot = layout.slots.firstOrNull { it.entryId == current.activeSlotId }
            val distFromOrigin = hypot(
                pointerPx.x - layout.originPx.x,
                pointerPx.y - layout.originPx.y,
            )
            val isTopSector = currentSlot != null && abs(currentSlot.angleDeg - (-90f)) <= 32f
            val minDistForTopLock = minOf(layout.radiusPx * 0.58f, 108f * safeDensity)
            val meetsDistance = !isTopSector || distFromOrigin >= minDistForTopLock
            val mostlyUpward = upwardFromEntry >= lockUpwardThresholdPx &&
                upwardFromEntry >= horizontalFromEntry * 0.88f
            val stillAlignedWithFolder = hitSlot == null ||
                hitSlot.entryId == current.activeSlotId ||
                (currentSlot != null && pointerPx.y < currentSlot.centerPx.y && horizontalFromEntry < 56f * safeDensity)

            if (meetsDistance && mostlyUpward && stillAlignedWithFolder) {
                return current.copy(
                    isStackScrollLocked = true,
                    stackLockAnchorYPx = pointerPx.y,
                    highlightedNotificationIndex = 0,
                    isClearAllArmed = false,
                )
            }
        }
    }

    // 4) Standard arc slot hit-testing.
    return if (hitSlot?.entryId != current.activeSlotId) {
        RadialFanGestureState(
            activeSlotId = hitSlot?.entryId,
            slotEntryPointerPx = if (hitSlot != null) pointerPx else Offset.Zero,
            isStackScrollLocked = false,
            stackLockAnchorYPx = 0f,
            highlightedNotificationIndex = null,
            isClearAllArmed = false,
            clearAllAnchorYPx = 0f,
        )
    } else if (hitSlot != null) {
        // Track the lowest resting Y while staying on the same slot so a slight upward slide responds immediately.
        val nextEntryPointer = if (pointerPx.y > current.slotEntryPointerPx.y) {
            pointerPx
        } else {
            current.slotEntryPointerPx
        }
        current.copy(
            slotEntryPointerPx = nextEntryPointer,
            isStackScrollLocked = false,
            highlightedNotificationIndex = null,
            isClearAllArmed = false,
        )
    } else {
        RadialFanGestureState()
    }
}

/**
 * Computes screen-edge-clamped bounds for the frosted-glass notification stack directly above
 * the expanded fan arc so it never clips off-screen even when the 5-way button sits at the
 * extreme left, right, top, or bottom edge.
 */
fun computeRadialNotificationStackBounds(
    layout: RadialArcLayout,
    activeSlot: RadialArcSlot,
    visibleRowCount: Int,
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
): Rect {
    val safeDensity = density.coerceAtLeast(0.5f)
    val safePadPx = 12f * safeDensity
    val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
    val rightMarginPx = maxOf(safePadPx, safeInsets.rightPx + safePadPx)
    val maxAvailWidthPx = (screenWidthPx - leftSafeX - rightMarginPx).coerceAtLeast(160f * safeDensity)
    val stackWidthPx = minOf(280f * safeDensity, maxAvailWidthPx)

    val rows = visibleRowCount.coerceIn(1, 3)
    val stackHeightPx = (36f + rows * 58f + 16f) * safeDensity

    val arcMinX = layout.slots.minOfOrNull { it.centerPx.x } ?: activeSlot.centerPx.x
    val arcMaxX = layout.slots.maxOfOrNull { it.centerPx.x } ?: activeSlot.centerPx.x
    val arcCenterX = (arcMinX + arcMaxX) * 0.5f
    val desiredCenterX = activeSlot.centerPx.x * 0.45f + arcCenterX * 0.55f
    val maxLeftX = (screenWidthPx - stackWidthPx - rightMarginPx).coerceAtLeast(leftSafeX)
    val leftX = (desiredCenterX - stackWidthPx * 0.5f).coerceIn(leftSafeX, maxLeftX)

    val topSafeY = maxOf(16f * safeDensity, safeInsets.topPx + safePadPx)
    val bottomSafeY = (screenHeightPx - safeInsets.bottomPx - stackHeightPx - safePadPx)
        .coerceAtLeast(topSafeY)

    val arcTopY = layout.slots.minOfOrNull { it.centerPx.y } ?: layout.originPx.y
    val arcBottomY = layout.slots.maxOfOrNull { it.centerPx.y } ?: layout.originPx.y
    val preferredAboveTopY = arcTopY - (44f * safeDensity) - stackHeightPx

    val topY = if (preferredAboveTopY >= topSafeY) {
        preferredAboveTopY.coerceAtMost(bottomSafeY)
    } else if (arcTopY < screenHeightPx * 0.36f) {
        // Button is pinned near the top edge; place stack below the arc cleanly within bounds.
        maxOf(layout.originPx.y + 44f * safeDensity, arcBottomY + 42f * safeDensity)
            .coerceIn(topSafeY, bottomSafeY)
    } else {
        topSafeY
    }

    return Rect(
        left = leftX,
        top = topY,
        right = leftX + stackWidthPx,
        bottom = topY + stackHeightPx,
    )
}

fun computeRadialClearAllPillBounds(
    slotCenterPx: Offset,
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
): Rect {
    val safeDensity = density.coerceAtLeast(0.5f)
    val safePadPx = 12f * safeDensity
    val pillWidthPx = minOf(196f * safeDensity, (screenWidthPx - safePadPx * 2f).coerceAtLeast(140f * safeDensity))
    val pillHeightPx = 88f * safeDensity

    val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
    val rightSafeX = (screenWidthPx - pillWidthPx - maxOf(safePadPx, safeInsets.rightPx + safePadPx))
        .coerceAtLeast(leftSafeX)
    val topSafeY = maxOf(20f * safeDensity, safeInsets.topPx + safePadPx)
    val bottomSafeY = (screenHeightPx - safeInsets.bottomPx - pillHeightPx - safePadPx)
        .coerceAtLeast(topSafeY)

    val leftX = (slotCenterPx.x - pillWidthPx * 0.5f).coerceIn(leftSafeX, rightSafeX)
    val preferredAboveY = slotCenterPx.y - (46f * safeDensity) - pillHeightPx
    val preferredBelowY = slotCenterPx.y + (42f * safeDensity)
    val topY = if (preferredAboveY >= topSafeY) {
        preferredAboveY.coerceAtMost(bottomSafeY)
    } else {
        preferredBelowY.coerceIn(topSafeY, bottomSafeY)
    }
    return Rect(
        left = leftX,
        top = topY,
        right = leftX + pillWidthPx,
        bottom = topY + pillHeightPx,
    )
}

@Immutable
internal data class RadialFolderIconStyle(
    val untargetedIconTint: Color,
    val untargetedShadowTint: Color,
    val targetedIconTint: Color,
    val shouldTintUntargetedPackBitmap: Boolean,
)

internal fun resolveRadialFolderIconStyle(
    isLightWallpaper: Boolean,
    adaptiveContrast: AdaptiveContrastState,
    globalFolderColor: Color? = null,
    hasBlurredDarkBackdrop: Boolean = false,
    useFilledColorIcons: Boolean = false,
): RadialFolderIconStyle {
    val untargetedTint = when {
        adaptiveContrast.isOverrideActive -> Color.White
        globalFolderColor != null -> resolveAdaptiveColor(
            baseColor = globalFolderColor,
            backgroundLuminance = if (hasBlurredDarkBackdrop) 0.20f else if (isLightWallpaper) 0.78f else 0.18f,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = !hasBlurredDarkBackdrop && isLightWallpaper,
            rescueDarkOnDarkSurface = hasBlurredDarkBackdrop,
        )
        hasBlurredDarkBackdrop -> Color(0xFFF3F6FC)
        isLightWallpaper -> Color(0xFF10151E)
        else -> Color(0xFFF3F6FC)
    }
    val untargetedShadow = when {
        adaptiveContrast.isOverrideActive -> Color.Black.copy(alpha = 0.78f)
        hasBlurredDarkBackdrop -> Color.Black.copy(alpha = 0.58f)
        isLightWallpaper -> Color.White.copy(alpha = 0.45f)
        else -> Color.Black.copy(alpha = 0.55f)
    }
    return RadialFolderIconStyle(
        untargetedIconTint = untargetedTint,
        untargetedShadowTint = untargetedShadow,
        targetedIconTint = Color(0xFF10151E),
        shouldTintUntargetedPackBitmap = adaptiveContrast.isOverrideActive ||
            (!useFilledColorIcons && globalFolderColor != null),
    )
}

@Composable
fun RadialFolderMenuOverlay(
    visible: Boolean,
    originInRootPx: Offset,
    screenSizePx: Pair<Float, Float>,
    folders: List<HomeFolderUi>,
    folderPackIcons: Map<String, ImageBitmap>,
    activeSlotId: String?,
    showNotificationDots: Boolean,
    surfaceOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    globalFolderColorArgb: Long? = null,
    menuIconScale: Float = 1.0f,
    useMonochromeIcons: Boolean = true,
    useFilledColorIcons: Boolean = false,
    folderNotificationsByFolderId: Map<String, List<RadialFanNotificationItem>> = emptyMap(),
    isStackScrollLocked: Boolean = false,
    highlightedNotificationIndex: Int? = null,
    isClearAllArmed: Boolean = false,
    notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    onClearAllPillBoundsChanged: (Rect?) -> Unit = {},
    onClearAllNotifications: () -> Unit = {},
    onOpenNotification: (RadialFanNotificationItem) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val masterAccent = LocalMasterAccentColor.current
    val accentColor = masterAccent ?: LocalVeilAccent.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val radialVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            componentKey = VeilComponentKeys.RADIAL_FAN,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val resolvedOpacity = radialVisuals.spec.opacity
    val clampedIconScale = menuIconScale.coerceIn(0.80f, 1.50f)
    val effectiveGlobalFolderColor = remember(globalFolderColorArgb, masterAccent) {
        UnifiedVeilColorScale.colorFromArgb(globalFolderColorArgb) ?: masterAccent
    }

    val entryIds = remember(folders) {
        buildList {
            add(RADIAL_BUTTON_SETTINGS_ID)
            folders.forEach { add("folder_${it.folder.id}") }
        }
    }

    val layout = remember(originInRootPx, screenSizePx, density.density, entryIds, safeInsets, clampedIconScale) {
        computeRadialArcLayout(
            originPx = originInRootPx,
            screenWidthPx = screenSizePx.first,
            screenHeightPx = screenSizePx.second,
            density = density.density,
            entryIds = entryIds,
            safeInsets = safeInsets,
            iconScale = clampedIconScale,
        )
    }

    val activeSlot = remember(layout, activeSlotId) {
        layout.slots.firstOrNull { it.entryId == activeSlotId }
    }

    val shimmerTransition = rememberInfiniteTransition(label = "radial_spotlight_shimmer")
    val shimmerAngle by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radial_shimmer_rotation",
    )
    val shimmerPulse by shimmerTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radial_shimmer_pulse",
    )

    val spotlightAlpha by animateFloatAsState(
        targetValue = if (activeSlot != null) 1f else 0f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_spotlight_alpha",
    )
    val animatedBeamX by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.x ?: originInRootPx.x,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_beam_x",
    )
    val animatedBeamY by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.y ?: originInRootPx.y,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_beam_y",
    )

    val iconStyle = remember(isLightWallpaper, adaptiveContrast, effectiveGlobalFolderColor, useFilledColorIcons) {
        resolveRadialFolderIconStyle(
            isLightWallpaper = isLightWallpaper,
            adaptiveContrast = adaptiveContrast,
            globalFolderColor = effectiveGlobalFolderColor,
            hasBlurredDarkBackdrop = true,
            useFilledColorIcons = useFilledColorIcons,
        )
    }
    val untargetedIconTint = iconStyle.untargetedIconTint
    val untargetedShadowTint = iconStyle.untargetedShadowTint
    val targetedIconTint = iconStyle.targetedIconTint
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f) }

    AnimatedVisibility(
        visible = visible && originInRootPx != Offset.Zero,
        enter = fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()) + scaleIn(
            initialScale = 0.88f,
            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
        ),
        exit = fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()) + scaleOut(
            targetScale = 0.90f,
            animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        ),
        modifier = modifier
            .fillMaxSize()
            .testTag("radial_folder_menu_overlay"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val haloScale = clampedIconScale.coerceIn(0.95f, 1.30f)
            // Soft frosted circular backdrop + spotlight cone + shimmering target halo
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = layout.originPx

                // 1) Wide circular frosted radial scrim
                val outerBackdropRadius = layout.radiusPx + 88.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            radialVisuals.baseColor.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = outerBackdropRadius,
                    ),
                    radius = outerBackdropRadius,
                    center = origin,
                )

                // 2) Subtle optical glass refraction ring framing the 5-way convex dome
                val innerOrbRadius = 104.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isLightWallpaper) 0.14f else 0.10f),
                            Color.White.copy(alpha = 0.04f),
                        ),
                        center = origin,
                        radius = innerOrbRadius,
                    ),
                    radius = innerOrbRadius,
                    center = origin,
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (isLightWallpaper) 0.30f else 0.20f),
                    radius = innerOrbRadius,
                    center = origin,
                    style = Stroke(width = 0.9.dp.toPx()),
                )

                // 3) Active spotlight cone, dashed line, and shimmering halo ring
                if (spotlightAlpha > 0.02f) {
                    val beamTip = Offset(animatedBeamX, animatedBeamY)
                    val vec = beamTip - origin
                    val beamLen = hypot(vec.x, vec.y)
                    if (beamLen > 8f) {
                        val dirX = vec.x / beamLen
                        val dirY = vec.y / beamLen
                        val perpX = -dirY
                        val perpY = dirX

                        val haloRadius = (33f * haloScale).dp.toPx()
                        val baseHalfWidth = 10.dp.toPx()
                        val endHalfWidth = haloRadius
                        val startLeft = Offset(origin.x + perpX * baseHalfWidth, origin.y + perpY * baseHalfWidth)
                        val startRight = Offset(origin.x - perpX * baseHalfWidth, origin.y - perpY * baseHalfWidth)
                        val endLeft = Offset(beamTip.x + perpX * endHalfWidth, beamTip.y + perpY * endHalfWidth)
                        val endRight = Offset(beamTip.x - perpX * endHalfWidth, beamTip.y - perpY * endHalfWidth)

                        val conePath = Path().apply {
                            moveTo(startLeft.x, startLeft.y)
                            lineTo(endLeft.x, endLeft.y)
                            lineTo(endRight.x, endRight.y)
                            lineTo(startRight.x, startRight.y)
                            close()
                        }
                        drawPath(
                            path = conePath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.05f * spotlightAlpha),
                                    Color.White.copy(alpha = 0.22f * spotlightAlpha),
                                    Color.White.copy(alpha = 0.36f * spotlightAlpha),
                                ),
                                start = origin,
                                end = beamTip,
                            ),
                        )

                        // Dashed radial guideline from button rim to halo edge
                        val dashStart = Offset(
                            origin.x + dirX * 36.dp.toPx(),
                            origin.y + dirY * 36.dp.toPx(),
                        )
                        val dashEnd = Offset(
                            beamTip.x - dirX * (haloRadius + 2.dp.toPx()),
                            beamTip.y - dirY * (haloRadius + 2.dp.toPx()),
                        )
                        if (hypot(dashEnd.x - dashStart.x, dashEnd.y - dashStart.y) > 8f) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.72f * spotlightAlpha),
                                start = dashStart,
                                end = dashEnd,
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = dashEffect,
                                cap = StrokeCap.Round,
                            )
                        }

                        // Soft outer bloom behind targeted icon
                        val bloomRadius = (54f * haloScale).dp.toPx() * shimmerPulse
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.56f * spotlightAlpha),
                                    accentColor.copy(alpha = 0.18f * spotlightAlpha),
                                    Color.Transparent,
                                ),
                                center = beamTip,
                                radius = bloomRadius,
                            ),
                            radius = bloomRadius,
                            center = beamTip,
                        )

                        // Bright luminous halo orb around targeted icon
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.90f * spotlightAlpha),
                                    Color(0xFFEBF4FF).copy(alpha = 0.72f * spotlightAlpha),
                                ),
                                center = beamTip,
                                radius = haloRadius,
                            ),
                            radius = haloRadius,
                            center = beamTip,
                        )

                        // Rotating shimmer highlight ring
                        rotate(degrees = shimmerAngle, pivot = beamTip) {
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.98f * spotlightAlpha),
                                        Color(0xFFFFF4D6).copy(alpha = 0.85f * spotlightAlpha),
                                        accentColor.copy(alpha = 0.55f * spotlightAlpha),
                                        Color.White.copy(alpha = 0.40f * spotlightAlpha),
                                        Color.White.copy(alpha = 0.98f * spotlightAlpha),
                                    ),
                                    center = beamTip,
                                ),
                                radius = haloRadius,
                                center = beamTip,
                                style = Stroke(width = 2.4.dp.toPx()),
                            )
                        }
                    }
                }
            }

            // 4) Arc item icons (index 0 = Button Settings at far-left; remaining = homeFolders)
            val slotBoxDp = (if (useFilledColorIcons) 54f else 50f) * clampedIconScale
            val slotBoxSize = slotBoxDp.coerceAtLeast(48f).dp
            val iconBoxPx = with(density) { slotBoxSize.roundToPx() }
            val filledBadgeSize = (48f * clampedIconScale).dp
            val filledPadding = (7f * clampedIconScale).dp
            val filledGlyphSize = (34f * clampedIconScale).dp
            val outlineGlyphSize = (30f * clampedIconScale).dp
            val filledUntargetedBackingColor = when {
                adaptiveContrast.isOverrideActive -> Color(0xFF080B12).copy(alpha = 0.78f)
                isLightWallpaper -> Color(0xFF0E131D).copy(alpha = 0.64f)
                else -> Color(0xFF0E131D).copy(alpha = 0.48f)
            }
            val filledUntargetedBorderColor = when {
                adaptiveContrast.isOverrideActive -> Color.White.copy(alpha = 0.36f)
                effectiveGlobalFolderColor != null -> effectiveGlobalFolderColor.copy(alpha = 0.42f)
                isLightWallpaper -> Color.White.copy(alpha = 0.32f)
                else -> Color.White.copy(alpha = 0.24f)
            }
            val outlineUntargetedBackingColor = when {
                adaptiveContrast.isOverrideActive -> Color(0xFF080B12).copy(alpha = 0.56f)
                else -> Color(0xFF0E131D).copy(alpha = 0.32f)
            }
            val outlineUntargetedBorderColor = untargetedIconTint.copy(
                alpha = if (adaptiveContrast.isOverrideActive) 0.32f else 0.22f,
            )

            layout.slots.forEach { slot ->
                val isTargeted = slot.entryId == activeSlotId
                val itemScale by animateFloatAsState(
                    targetValue = if (isTargeted) 1.35f else 1.0f,
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "radial_item_scale_${slot.entryId}",
                )

                val slotX = (slot.centerPx.x - iconBoxPx / 2f).roundToInt()
                val slotY = (slot.centerPx.y - iconBoxPx / 2f).roundToInt()

                if (slot.entryId == RADIAL_BUTTON_SETTINGS_ID) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset { IntOffset(slotX, slotY) }
                            .size(slotBoxSize)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .testTag("radial_slot_button_settings"),
                    ) {
                        if (useFilledColorIcons) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(filledBadgeSize)
                                    .clip(CircleShape)
                                    .then(
                                        if (!isTargeted) {
                                            Modifier
                                                .background(filledUntargetedBackingColor)
                                                .border(1.dp, filledUntargetedBorderColor, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(filledPadding),
                            ) {
                                Image(
                                    imageVector = FilledFolderIcons.SettingsGear,
                                    contentDescription = stringResource(R.string.radial_menu_button_settings_title),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(filledGlyphSize),
                                )
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size((42f * clampedIconScale).dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (!isTargeted) {
                                            Modifier
                                                .background(outlineUntargetedBackingColor)
                                                .border(0.75.dp, outlineUntargetedBorderColor, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                if (!isTargeted) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = null,
                                        tint = untargetedShadowTint,
                                        modifier = Modifier
                                            .offset(y = 0.8.dp)
                                            .size(outlineGlyphSize),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.radial_menu_button_settings_title),
                                    tint = if (isTargeted) targetedIconTint else untargetedIconTint,
                                    modifier = Modifier.size(outlineGlyphSize),
                                )
                            }
                        }
                    }
                } else {
                    val folderId = slot.entryId.removePrefix("folder_")
                    val folderUi = folders.firstOrNull { it.folder.id == folderId }
                    if (folderUi != null) {
                        val packBitmap = folderPackIcons[folderUi.folder.id]
                        val vector = folderIconForKey(folderUi.folder.iconKey)
                        val fanNotifications = folderNotificationsByFolderId[folderUi.folder.id].orEmpty()
                        val showFolderUnread = showNotificationDots && fanNotifications.isNotEmpty()
                        val totalUnreadInFolder = fanNotifications.size

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset { IntOffset(slotX, slotY) }
                                .size(slotBoxSize)
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                }
                                .testTag("radial_slot_folder_${folderUi.folder.id}"),
                        ) {
                            when {
                                packBitmap != null -> {
                                    val packSize = (32f * clampedIconScale).dp
                                    if (!isTargeted && iconStyle.shouldTintUntargetedPackBitmap) {
                                        Image(
                                            bitmap = packBitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            colorFilter = monochromeTintColorFilter(untargetedShadowTint),
                                            modifier = Modifier
                                                .offset(y = 0.8.dp)
                                                .size(packSize),
                                        )
                                    }
                                    Image(
                                        bitmap = packBitmap,
                                        contentDescription = folderUi.folder.name,
                                        contentScale = ContentScale.Fit,
                                        colorFilter = when {
                                            isTargeted -> monochromeTintColorFilter(targetedIconTint)
                                            iconStyle.shouldTintUntargetedPackBitmap ->
                                                monochromeTintColorFilter(untargetedIconTint)
                                            else -> null
                                        },
                                        modifier = Modifier.size(packSize),
                                    )
                                }
                                useFilledColorIcons -> {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(filledBadgeSize)
                                            .clip(CircleShape)
                                            .then(
                                                if (!isTargeted) {
                                                    Modifier
                                                        .background(filledUntargetedBackingColor)
                                                        .border(1.dp, filledUntargetedBorderColor, CircleShape)
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .padding(filledPadding),
                                    ) {
                                        Image(
                                            imageVector = filledFolderIconForKey(folderUi.folder.iconKey),
                                            contentDescription = folderUi.folder.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(filledGlyphSize),
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size((42f * clampedIconScale).dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (!isTargeted) {
                                                    Modifier
                                                        .background(outlineUntargetedBackingColor)
                                                        .border(0.75.dp, outlineUntargetedBorderColor, CircleShape)
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    ) {
                                        if (!isTargeted) {
                                            Icon(
                                                imageVector = vector,
                                                contentDescription = null,
                                                tint = untargetedShadowTint,
                                                modifier = Modifier
                                                    .offset(y = 0.8.dp)
                                                    .size(outlineGlyphSize),
                                            )
                                        }
                                        Icon(
                                            imageVector = vector,
                                            contentDescription = folderUi.folder.name,
                                            tint = if (isTargeted) targetedIconTint else untargetedIconTint,
                                            modifier = Modifier.size(outlineGlyphSize),
                                        )
                                    }
                                }
                            }

                            if (showFolderUnread) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 4.dp, end = 4.dp)
                                        .size(if (totalUnreadInFolder > 9) 13.dp else 10.dp)
                                        .clip(CircleShape)
                                        .background(UnreadFolderOrange)
                                        .border(1.dp, Color.Black.copy(alpha = 0.72f), CircleShape),
                                ) {
                                    if (totalUnreadInFolder <= 9) {
                                        Text(
                                            text = totalUnreadInFolder.toString(),
                                            color = Color.White,
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 7.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5) Spotlighted UI:
            //    - Settings gear icon -> reveal "Clear All" pill/chip action (fan-only clear)
            //    - Folder with active notifications -> frosted-glass thumb-scroll notification stack above arc
            //    - Folder with zero notifications -> uppercase folder title + "Swipe & Release to Open"
            val isSettingsActive = activeSlot?.entryId == RADIAL_BUTTON_SETTINGS_ID
            LaunchedEffect(visible, isSettingsActive) {
                if (!visible || !isSettingsActive) {
                    onClearAllPillBoundsChanged(null)
                }
            }

            val totalFanNotificationCount = remember(folderNotificationsByFolderId) {
                folderNotificationsByFolderId.values.sumOf { it.size }
            }

            if (activeSlot != null && isSettingsActive) {
                val pillContainerBounds = remember(
                    activeSlot,
                    screenSizePx,
                    density.density,
                    safeInsets,
                ) {
                    computeRadialClearAllPillBounds(
                        slotCenterPx = activeSlot.centerPx,
                        screenWidthPx = screenSizePx.first,
                        screenHeightPx = screenSizePx.second,
                        density = density.density,
                        safeInsets = safeInsets,
                    )
                }
                RadialSettingsClearAllArea(
                    boundsPx = pillContainerBounds,
                    totalNotificationCount = totalFanNotificationCount,
                    isArmed = isClearAllArmed,
                    surfaceColor = radialVisuals.baseColor.copy(alpha = resolvedOpacity.coerceIn(0.76f, 0.92f)),
                    accentColor = accentColor,
                    onPillBoundsChanged = onClearAllPillBoundsChanged,
                    onClearAllClick = onClearAllNotifications,
                )
            } else if (activeSlot != null) {
                val activeFolderId = activeSlot.entryId.removePrefix("folder_")
                val activeFolderUi = folders.firstOrNull { it.folder.id == activeFolderId }
                val activeFolderNotifications = if (showNotificationDots) {
                    folderNotificationsByFolderId[activeFolderId].orEmpty()
                } else {
                    emptyList()
                }

                if (activeFolderUi != null && activeFolderNotifications.isNotEmpty()) {
                    val visibleRowCount = minOf(activeFolderNotifications.size, 3)
                    val stackBounds = remember(
                        layout,
                        activeSlot,
                        visibleRowCount,
                        screenSizePx,
                        density.density,
                        safeInsets,
                    ) {
                        computeRadialNotificationStackBounds(
                            layout = layout,
                            activeSlot = activeSlot,
                            visibleRowCount = visibleRowCount,
                            screenWidthPx = screenSizePx.first,
                            screenHeightPx = screenSizePx.second,
                            density = density.density,
                            safeInsets = safeInsets,
                        )
                    }
                    RadialNotificationStackCard(
                        folderName = activeFolderUi.folder.name,
                        notifications = activeFolderNotifications,
                        boundsPx = stackBounds,
                        isStackScrollLocked = isStackScrollLocked,
                        highlightedIndex = highlightedNotificationIndex,
                        surfaceColor = radialVisuals.baseColor.copy(alpha = resolvedOpacity.coerceIn(0.78f, 0.94f)),
                        accentColor = accentColor,
                        notificationPreviewPrivacy = notificationPreviewPrivacy,
                        appPackIcons = appPackIcons,
                        useMonochromeIcons = useMonochromeIcons,
                        onOpenNotification = onOpenNotification,
                    )
                } else if (activeFolderUi != null) {
                    val targetTitle = activeFolderUi.folder.name.uppercase()
                    val targetCaption = stringResource(R.string.radial_menu_swipe_release_hint)
                    val labelBoxWidthDp = 196.dp
                    val labelWidthPx = with(density) { labelBoxWidthDp.toPx() }
                    val labelHeightPx = with(density) { 54.dp.toPx() }
                    val safePadPx = with(density) { 12.dp.toPx() }
                    val topSafeY = maxOf(with(density) { 20.dp.toPx() }, safeInsets.topPx + safePadPx)
                    val bottomSafeY = (screenSizePx.second - safeInsets.bottomPx - labelHeightPx - safePadPx)
                        .coerceAtLeast(topSafeY)
                    val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
                    val rightSafeX = (screenSizePx.first - labelWidthPx - maxOf(safePadPx, safeInsets.rightPx + safePadPx))
                        .coerceAtLeast(leftSafeX)
                    val aboveOffsetPx = with(density) { 46.dp.toPx() }
                    val belowOffsetPx = with(density) { 42.dp.toPx() }
                    val labelX = (animatedBeamX - labelWidthPx / 2f).coerceIn(leftSafeX, rightSafeX)
                    val preferredAboveY = animatedBeamY - aboveOffsetPx - labelHeightPx
                    val preferredBelowY = animatedBeamY + belowOffsetPx
                    val labelY = if (preferredAboveY >= topSafeY) {
                        preferredAboveY.coerceAtMost(bottomSafeY)
                    } else {
                        preferredBelowY.coerceIn(topSafeY, bottomSafeY)
                    }

                    val titleShadow = resolveSmartDesktopTextShadow(Color.White)
                    val captionColor = Color.White.copy(alpha = 0.92f)
                    val captionShadow = resolveSmartDesktopTextShadow(captionColor)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { IntOffset(labelX.roundToInt(), labelY.roundToInt()) }
                            .size(width = labelBoxWidthDp, height = 54.dp)
                            .testTag("radial_spotlight_caption"),
                    ) {
                        Text(
                            text = targetTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Bold),
                                letterSpacing = 1.sp,
                                shadow = titleShadow,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = targetCaption,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                fontWeight = resolveSmartDesktopFontWeight(captionColor, FontWeight.Medium),
                                shadow = captionShadow,
                            ),
                            color = captionColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadialSettingsClearAllArea(
    boundsPx: Rect,
    totalNotificationCount: Int,
    isArmed: Boolean,
    surfaceColor: Color,
    accentColor: Color,
    onPillBoundsChanged: (Rect?) -> Unit,
    onClearAllClick: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val density = LocalDensity.current
    val widthDp = with(density) { boundsPx.width.toDp() }
    val pillVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            componentKey = VeilComponentKeys.RADIAL_FAN,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val pillScale by animateFloatAsState(
        targetValue = if (isArmed) 1.08f else 1.0f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_clear_all_pill_scale",
    )
    val titleShadow = resolveSmartDesktopTextShadow(Color.White)
    val clearAllCd = stringResource(R.string.cd_radial_clear_all)
    val pillInk = if (isArmed) Color.White else pillVisuals.effectiveContentColor

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .offset { IntOffset(boundsPx.left.roundToInt(), boundsPx.top.roundToInt()) }
            .width(widthDp)
            .testTag("radial_settings_clear_all_area"),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isArmed) UnreadFolderOrange.copy(alpha = 0.88f) else Color.Transparent,
            border = if (isArmed) BorderStroke(1.6.dp, Color.White.copy(alpha = 0.92f)) else null,
            shadowElevation = if (isArmed) 10.dp else 5.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = pillScale
                    scaleY = pillScale
                }
                .then(
                    if (!isArmed) {
                        Modifier.veilSurface(
                            tier = VeilSurfaceTier.OVERLAY,
                            componentKey = VeilComponentKeys.RADIAL_FAN,
                            shape = RoundedCornerShape(50),
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                    } else {
                        Modifier
                    },
                )
                .onGloballyPositioned { coords ->
                    onPillBoundsChanged(coords.boundsInRoot())
                }
                .semantics { contentDescription = clearAllCd }
                .clickable(onClick = onClearAllClick)
                .testTag("radial_clear_all_pill"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ClearAll,
                    contentDescription = null,
                    tint = pillInk,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.radial_menu_clear_all),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = pillInk,
                    maxLines = 1,
                )
                if (totalNotificationCount > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .widthIn(min = 18.dp)
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(if (isArmed) Color.White else UnreadFolderOrange)
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = if (totalNotificationCount > 99) "99+" else totalNotificationCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (isArmed) Color(0xFF141820) else Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Text(
            text = if (isArmed) {
                stringResource(R.string.radial_menu_clear_all_release_hint)
            } else {
                stringResource(R.string.radial_menu_button_settings_title).uppercase()
            },
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Bold),
                letterSpacing = 0.8.sp,
                shadow = titleShadow,
            ),
            color = if (isArmed) accentColor else Color.White.copy(alpha = 0.94f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RadialNotificationStackCard(
    folderName: String,
    notifications: List<RadialFanNotificationItem>,
    boundsPx: Rect,
    isStackScrollLocked: Boolean,
    highlightedIndex: Int?,
    surfaceColor: Color,
    accentColor: Color,
    notificationPreviewPrivacy: String,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    onOpenNotification: (RadialFanNotificationItem) -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val density = LocalDensity.current
    val widthDp = with(density) { boundsPx.width.toDp() }
    val activeIdx = (highlightedIndex ?: 0).coerceIn(0, (notifications.size - 1).coerceAtLeast(0))
    val stackVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            componentKey = VeilComponentKeys.NOTIFICATIONS,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val stackPrimaryInk = stackVisuals.effectiveContentColor
    val stackMutedInk = stackPrimaryInk.copy(alpha = 0.74f)

    // Display a smooth sliding window of up to 3 rows, ordered bottom-to-top so index 0 (newest)
    // sits closest to the thumb and sliding upward moves selection visually upward through the stack.
    val maxVisible = 3
    val windowStart = when {
        notifications.size <= maxVisible -> 0
        else -> (activeIdx - 1).coerceIn(0, notifications.size - maxVisible)
    }
    val windowEndExclusive = minOf(notifications.size, windowStart + maxVisible)
    val displayIndicesTopToBottom = (windowStart until windowEndExclusive).reversed()

    val cardScale by animateFloatAsState(
        targetValue = if (isStackScrollLocked) 1.02f else 1.0f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_stack_card_scale",
    )
    val stackShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)

    Surface(
        shape = stackShape,
        color = Color.Transparent,
        border = if (isStackScrollLocked) BorderStroke(1.4.dp, accentColor.copy(alpha = 0.86f)) else null,
        shadowElevation = 12.dp,
        modifier = Modifier
            .offset { IntOffset(boundsPx.left.roundToInt(), boundsPx.top.roundToInt()) }
            .width(widthDp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .veilSurface(
                tier = VeilSurfaceTier.OVERLAY,
                componentKey = VeilComponentKeys.NOTIFICATIONS,
                shape = stackShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .testTag("radial_notification_stack"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Header: Folder name + orange count badge + thumb-scroll status hint
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(UnreadFolderOrange),
                    )
                    Text(
                        text = folderName.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                        ),
                        color = stackPrimaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (isStackScrollLocked) {
                            stringResource(R.string.radial_menu_stack_release_hint)
                        } else {
                            stringResource(R.string.radial_menu_stack_slide_hint)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (isStackScrollLocked) accentColor else stackMutedInk,
                        maxLines = 1,
                    )
                }

                // Stacked notifications + side scroll indicator dots
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        displayIndicesTopToBottom.forEach { itemIndex ->
                            val item = notifications[itemIndex]
                            val isSelected = isStackScrollLocked && itemIndex == activeIdx
                            RadialNotificationStackRow(
                                item = item,
                                isSelected = isSelected,
                                primaryInkColor = stackPrimaryInk,
                                accentColor = accentColor,
                                notificationPreviewPrivacy = notificationPreviewPrivacy,
                                appPackIcon = appPackIcons[item.app.componentKey],
                                useMonochromeIcons = useMonochromeIcons,
                                onClick = { onOpenNotification(item) },
                            )
                        }
                    }

                    // Side scroll indicator dots (vertical column ordered top = oldest -> bottom = newest)
                    val dotCount = minOf(notifications.size, 7)
                    val activeDotIndex = if (notifications.size <= 1) {
                        0
                    } else if (notifications.size <= dotCount) {
                        activeIdx
                    } else {
                        ((activeIdx.toFloat() / (notifications.size - 1).toFloat()) * (dotCount - 1))
                            .roundToInt()
                            .coerceIn(0, dotCount - 1)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .testTag("radial_notification_stack_dots"),
                    ) {
                        for (dotIdx in (dotCount - 1) downTo 0) {
                            val isDotActive = dotIdx == activeDotIndex
                            val dotHeight by animateDpAsState(
                                targetValue = if (isDotActive) 13.dp else 4.dp,
                                animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                                label = "radial_stack_dot_$dotIdx",
                            )
                            val dotColor = when {
                                isDotActive && isStackScrollLocked -> UnreadFolderOrange
                                isDotActive -> stackPrimaryInk.copy(alpha = 0.90f)
                                else -> stackPrimaryInk.copy(alpha = 0.30f)
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = dotHeight)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadialNotificationStackRow(
    item: RadialFanNotificationItem,
    isSelected: Boolean,
    primaryInkColor: Color,
    accentColor: Color,
    notificationPreviewPrivacy: String,
    appPackIcon: ImageBitmap?,
    useMonochromeIcons: Boolean,
    onClick: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val rowScale by animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 1.0f,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "radial_notif_row_scale_${item.sbnKey}",
    )
    val rowBg = if (isSelected) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.08f)
    }
    val rowBorder = if (isSelected) {
        UnreadFolderOrange.copy(alpha = 0.92f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    val displayTitle = when (notificationPreviewPrivacy) {
        NotificationPreviewPrivacy.DOT_ONLY -> item.app.label
        NotificationPreviewPrivacy.APP_NAME_ONLY -> item.app.label
        else -> item.title.ifBlank { item.app.label }
    }
    val displayBody = when (notificationPreviewPrivacy) {
        NotificationPreviewPrivacy.FULL -> item.message.ifBlank {
            stringResource(R.string.notification_preview_default_message)
        }
        else -> stringResource(R.string.notification_preview_default_message)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = rowBg,
        border = BorderStroke(if (isSelected) 1.35.dp else 0.75.dp, rowBorder),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .clickable(onClick = onClick)
            .testTag("radial_notification_item_${item.sbnKey}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            MonochromeAppIcon(
                app = item.app,
                size = 26.dp,
                tint = if (isSelected) Color.White else accentColor,
                showGlassBackdrop = false,
                packBitmap = appPackIcon,
                monochrome = useMonochromeIcons,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = primaryInkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = displayBody,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    ),
                    color = primaryInkColor.copy(alpha = if (isSelected) 0.94f else 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun DrawScope.drawSparkleStar(
    center: Offset,
    armPx: Float,
    alpha: Float,
) {
    if (alpha <= 0.02f) return
    val color = Color.White.copy(alpha = alpha)
    drawLine(
        color = color,
        start = Offset(center.x - armPx, center.y),
        end = Offset(center.x + armPx, center.y),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - armPx),
        end = Offset(center.x, center.y + armPx),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = color,
        radius = armPx * 0.28f,
        center = center,
    )
}
