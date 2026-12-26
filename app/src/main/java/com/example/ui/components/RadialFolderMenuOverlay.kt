package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.AppItem
import com.example.model.ContactBubbleThread
import com.example.model.DeviceContact
import com.example.model.FolderPopupDefaults
import com.example.model.FolderQuickSlot
import com.example.model.HomeFolderUi
import com.example.model.NotificationPreviewPrivacy
import com.example.model.OrbCategoryIconMapper
import com.example.model.RadialFanDefaults
import com.example.model.RadialFanNotificationItem
import com.example.model.UnifiedVeilColorScale
import com.example.model.normalizeQuickSlots
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilGenieTransitionContainer
import com.example.ui.theme.VeilMiniOrbBlueGlassTint
import com.example.ui.theme.VeilNotificationAmberHighlight
import com.example.ui.theme.VeilNotificationOrangeCore
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.drawSwipeDismissSmokeTrail
import com.example.ui.theme.rememberOrbSmokeRotationPhase
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveVeilGlassSmokePalette
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilGlassItemPill
import com.example.ui.theme.veilGlassSmokeSurface
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val RADIAL_BUTTON_SETTINGS_ID = "__button_settings__"
const val RADIAL_ADAPTIVE_NOTIF_SLOT_ID = "__adaptive_notifications__"
const val RADIAL_BOTTOM_DEADZONE_HALF_ANGLE_DEG = 45f
const val RADIAL_UPPER_ARC_MIN_DEG = -225f
const val RADIAL_UPPER_ARC_MAX_DEG = 45f
const val RADIAL_CLEAR_LOCKIN_GRACE_MS = 220L
const val RADIAL_SLOT_DWELL_SETTLE_MS = 110L
const val RADIAL_UPWARD_LIFT_LOCK_START_DP = 8f
const val RADIAL_UPWARD_LIFT_DIRECTION_RATIO = 1.35f

@Immutable
data class RadialTierThresholdsDp(
    val enterLevel2UpDp: Float,
    val enterLevel3UpDp: Float,
    val stepBackDownDp: Float,
    val cancelDownDp: Float,
)

fun resolveRadialTierThresholdsDp(
    radialTierSlideDistanceDp: Float = RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
): RadialTierThresholdsDp {
    val baseDp = radialTierSlideDistanceDp.coerceIn(
        RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP,
        RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP,
    )
    return RadialTierThresholdsDp(
        enterLevel2UpDp = baseDp,
        enterLevel3UpDp = (baseDp * 0.94f).roundToInt().toFloat(),
        stepBackDownDp = (baseDp * 0.88f).roundToInt().toFloat(),
        cancelDownDp = (baseDp * 1.06f).roundToInt().toFloat(),
    )
}

/**
 * Returns true if [angleDeg] (in standard Android screen coordinates where 0° = right,
 * +90° = straight down toward the thumb, -90° = straight up) lies inside the restricted
 * bottom ~90° thumb-occlusion cone `(45°, 135°)`.
 */
fun isAngleInBottomDeadZone(angleDeg: Float): Boolean {
    var normalized = angleDeg % 360f
    if (normalized < 0f) normalized += 360f
    return normalized > (90f - RADIAL_BOTTOM_DEADZONE_HALF_ANGLE_DEG) &&
        normalized < (90f + RADIAL_BOTTOM_DEADZONE_HALF_ANGLE_DEG)
}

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
    arcAnchorPx: Offset,
    domeOriginPx: Offset,
    radiusPx: Float,
    leftLimitPx: Float,
    rightLimitPx: Float,
    topLimitPx: Float,
    bottomLimitPx: Float,
): RadialAngleInterval? {
    // Strictly scan only the 270° upper/side arc [-225°, +45°], completely excluding
    // the bottom 90° thumb-occlusion cone (45°, 135°).
    val minDegInt = RADIAL_UPPER_ARC_MIN_DEG.toInt()
    val maxDegInt = RADIAL_UPPER_ARC_MAX_DEG.toInt()
    val sampleCount = maxDegInt - minDegInt + 1
    val valid = BooleanArray(sampleCount)
    var validCount = 0
    for (i in 0 until sampleCount) {
        val deg = minDegInt + i
        val rad = deg * PI.toFloat() / 180f
        val x = arcAnchorPx.x + radiusPx * cos(rad)
        val y = arcAnchorPx.y + radiusPx * sin(rad)
        val insideBounds = x in leftLimitPx..rightLimitPx && y in topLimitPx..bottomLimitPx
        val actualFromDomeDeg = Math.toDegrees(
            atan2((y - domeOriginPx.y).toDouble(), (x - domeOriginPx.x).toDouble()),
        ).toFloat()
        val outsideDeadZone = !isAngleInBottomDeadZone(actualFromDomeDeg)
        val ok = insideBounds && outsideDeadZone
        valid[i] = ok
        if (ok) validCount++
    }
    if (validCount == sampleCount) {
        return RadialAngleInterval(
            startDeg = RADIAL_UPPER_ARC_MIN_DEG,
            endDeg = RADIAL_UPPER_ARC_MAX_DEG,
            allValid = true,
        )
    }
    if (validCount == 0) {
        return null
    }

    val runs = mutableListOf<RadialAngleInterval>()
    var idx = 0
    while (idx < sampleCount) {
        if (!valid[idx]) {
            idx++
            continue
        }
        val runStart = idx
        while (idx + 1 < sampleCount && valid[idx + 1]) {
            idx++
        }
        val runEnd = idx
        runs.add(
            RadialAngleInterval(
                startDeg = (minDegInt + runStart).toFloat(),
                endDeg = (minDegInt + runEnd).toFloat(),
            ),
        )
        idx++
    }

    // Prefer longest contiguous interval; on ties prefer the interval centered closest to straight up (-90°)
    // biased gently inward when the dome sits near a horizontal edge.
    val screenCenterX = (leftLimitPx + rightLimitPx) * 0.5f
    val inwardPreferenceDeg = when {
        domeOriginPx.x < screenCenterX - 60f -> -45f
        domeOriginPx.x > screenCenterX + 60f -> -135f
        else -> -90f
    }
    return runs.maxWithOrNull(
        compareBy<RadialAngleInterval> { it.spanDeg }
            .thenBy { -abs(((it.startDeg + it.endDeg) * 0.5f) - inwardPreferenceDeg) },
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

    // If the center button sits near/past a screen edge or system bar inset, bias the arc anchor
    // inward into safe bounds while never pushing downward into the bottom thumb cone.
    val arcAnchorPx = Offset(
        x = originPx.x.coerceIn(leftLimitPx, rightLimitPx),
        y = originPx.y.coerceIn(topLimitPx, bottomLimitPx),
    )

    val minPreferredChordPx = maxOf(58f, 54f * clampedScale) * density
    val desiredSpanDeg = when {
        entryIds.size <= 1 -> 0f
        entryIds.size <= 6 -> 166f
        else -> ((entryIds.size - 1) * 32f).coerceIn(166f, 258f)
    }

    val candidateRadii = listOf(176f, 194f, 212f, 160f, 144f, 126f, 108f, 92f, 78f).map { it * density }
    val evaluatedCandidates = mutableListOf<RadialArcCandidate>()

    for (radiusPx in candidateRadii) {
        val interval = findLongestValidAngleInterval(
            arcAnchorPx = arcAnchorPx,
            domeOriginPx = originPx,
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
                    else -> (interval.startDeg + interval.endDeg) * 0.5f
                }
                centerAngle to centerAngle
            }
            interval.allValid ||
                (interval.startDeg <= -90f - halfDesired && interval.endDeg >= -90f + halfDesired) -> {
                (-90f - halfDesired).coerceAtLeast(RADIAL_UPPER_ARC_MIN_DEG) to
                    (-90f + halfDesired).coerceAtMost(RADIAL_UPPER_ARC_MAX_DEG)
            }
            else -> {
                val usedSpan = minOf(interval.spanDeg, desiredSpanDeg)
                val midAngle = (interval.startDeg + interval.endDeg) * 0.5f
                val rawMin = (midAngle - usedSpan * 0.5f).coerceAtLeast(interval.startDeg)
                val rawMax = (rawMin + usedSpan).coerceAtMost(interval.endDeg)
                rawMin.coerceAtLeast(RADIAL_UPPER_ARC_MIN_DEG) to
                    rawMax.coerceAtMost(RADIAL_UPPER_ARC_MAX_DEG)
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
        // Fallback strictly constrained to the 270° upper/side arc [-225°, +45°], biased inward from screen edges.
        val screenCenterX = (leftLimitPx + rightLimitPx) * 0.5f
        val fallbackMid = when {
            originPx.x < screenCenterX - 40f -> -25f
            originPx.x > screenCenterX + 40f -> -155f
            else -> -90f
        }
        val fallbackSpan = if (entryIds.size <= 1) 0f else 96f
        val fMin = (fallbackMid - fallbackSpan * 0.5f).coerceIn(RADIAL_UPPER_ARC_MIN_DEG, RADIAL_UPPER_ARC_MAX_DEG)
        val fMax = (fallbackMid + fallbackSpan * 0.5f).coerceIn(fMin, RADIAL_UPPER_ARC_MAX_DEG)
        RadialArcCandidate(
            radiusPx = 96f * density,
            minAngleDeg = fMin,
            maxAngleDeg = fMax,
            chordDistancePx = minPreferredChordPx,
        )
    }

    val radiusPx = chosen.radiusPx
    val chosenMinAngleDeg = chosen.minAngleDeg.coerceIn(RADIAL_UPPER_ARC_MIN_DEG, RADIAL_UPPER_ARC_MAX_DEG)
    val chosenMaxAngleDeg = chosen.maxAngleDeg.coerceIn(chosenMinAngleDeg, RADIAL_UPPER_ARC_MAX_DEG)

    fun clampOutsideBottomDeadZone(candidate: Offset): Offset {
        val clampedX = candidate.x.coerceIn(leftLimitPx, rightLimitPx)
        // Geometric guarantee: y <= origin.y + |x - origin.x| iff angle from origin is outside (45°, 135°).
        val maxNonDeadZoneY = originPx.y + abs(clampedX - originPx.x) - 0.5f
        val effectiveBottom = minOf(bottomLimitPx, maxNonDeadZoneY).coerceAtLeast(topLimitPx)
        val clampedY = candidate.y.coerceIn(topLimitPx, effectiveBottom)
        return Offset(x = clampedX, y = clampedY)
    }

    val rawPositions = when {
        entryIds.isEmpty() -> emptyList()
        entryIds.size == 1 -> {
            val midAngle = (chosenMinAngleDeg + chosenMaxAngleDeg) * 0.5f
            val rad = midAngle * PI.toFloat() / 180f
            listOf(
                entryIds.first() to clampOutsideBottomDeadZone(
                    Offset(
                        x = arcAnchorPx.x + radiusPx * cos(rad),
                        y = arcAnchorPx.y + radiusPx * sin(rad),
                    ),
                ),
            )
        }
        else -> {
            val step = (chosenMaxAngleDeg - chosenMinAngleDeg) / (entryIds.size - 1).toFloat()
            entryIds.mapIndexed { index, id ->
                val angleDeg = chosenMinAngleDeg + step * index
                val rad = angleDeg * PI.toFloat() / 180f
                id to clampOutsideBottomDeadZone(
                    Offset(
                        x = arcAnchorPx.x + radiusPx * cos(rad),
                        y = arcAnchorPx.y + radiusPx * sin(rad),
                    ),
                )
            }
        }
    }

    val chosenMidAngle = (chosenMinAngleDeg + chosenMaxAngleDeg) * 0.5f
    val slots = rawPositions.mapIndexed { idx, (id, centerPx) ->
        var slotAngleDeg = if (arcAnchorPx == originPx &&
            !isAngleInBottomDeadZone(
                Math.toDegrees(
                    atan2((centerPx.y - originPx.y).toDouble(), (centerPx.x - originPx.x).toDouble()),
                ).toFloat(),
            )
        ) {
            if (rawPositions.size <= 1) chosenMidAngle
            else chosenMinAngleDeg + ((chosenMaxAngleDeg - chosenMinAngleDeg) / (rawPositions.size - 1).toFloat()) * idx
        } else {
            Math.toDegrees(
                atan2((centerPx.y - originPx.y).toDouble(), (centerPx.x - originPx.x).toDouble()),
            ).toFloat()
        }
        while (slotAngleDeg > RADIAL_UPPER_ARC_MAX_DEG + 1f && slotAngleDeg - 360f >= RADIAL_UPPER_ARC_MIN_DEG - 1f) {
            slotAngleDeg -= 360f
        }
        while (slotAngleDeg < RADIAL_UPPER_ARC_MIN_DEG - 1f && slotAngleDeg + 360f <= RADIAL_UPPER_ARC_MAX_DEG + 1f) {
            slotAngleDeg += 360f
        }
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

    val rawAngleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (isAngleInBottomDeadZone(rawAngleDeg)) {
        return null
    }

    val midAngleDeg = (layout.minAngleDeg + layout.maxAngleDeg) * 0.5f
    var angleDeg = rawAngleDeg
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

sealed interface AdaptiveBubbleDisplay {
    data class SingleApp(val app: AppItem) : AdaptiveBubbleDisplay
    data class DualApps(val firstApp: AppItem, val secondApp: AppItem) : AdaptiveBubbleDisplay
    data class OverflowApps(val mostRecentApp: AppItem, val additionalAppCount: Int) : AdaptiveBubbleDisplay
}

@Immutable
sealed interface SubArcSlot {
    val slotId: String

    @Immutable
    data class PinnedApp(
        override val slotId: String,
        val quickSlot: FolderQuickSlot,
        val app: AppItem?,
        val activeNotifications: List<RadialFanNotificationItem>,
    ) : SubArcSlot {
        val hasActiveAlert: Boolean get() = activeNotifications.isNotEmpty()
    }

    @Immutable
    data class PinnedContact(
        override val slotId: String,
        val quickSlot: FolderQuickSlot,
        val contact: DeviceContact?,
        val activeThread: ContactBubbleThread?,
    ) : SubArcSlot {
        val hasActiveAlert: Boolean get() = activeThread != null
    }

    @Immutable
    data class AdaptiveNotificationBubble(
        override val slotId: String = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
        val display: AdaptiveBubbleDisplay,
        val notifications: List<RadialFanNotificationItem>,
        val distinctAppCount: Int,
        val stackedApps: List<AppItem> = emptyList(),
    ) : SubArcSlot {
        val totalNotificationCount: Int get() = notifications.size
        val latestNotification: RadialFanNotificationItem? get() = notifications.firstOrNull()
        val showCountBadge: Boolean get() = distinctAppCount >= 2 || notifications.size >= 2
    }
}

@Immutable
data class FolderSubArcModel(
    val folderId: String,
    val pinnedSlots: List<SubArcSlot>,
    val adaptiveNotificationSlot: SubArcSlot.AdaptiveNotificationBubble?,
) {
    val allSlots: List<SubArcSlot>
        get() = if (adaptiveNotificationSlot != null) {
            pinnedSlots + adaptiveNotificationSlot
        } else {
            pinnedSlots
        }

    fun findSlot(slotId: String?): SubArcSlot? =
        if (slotId == null) null else allSlots.firstOrNull { it.slotId == slotId }
}

@Immutable
data class RadialSubArcSlotLayout(
    val slotId: String,
    val angleDeg: Float,
    val centerPx: Offset,
    val hitRadiusPx: Float,
)

@Immutable
data class RadialSubArcLayout(
    val folderId: String,
    val anchorCenterPx: Offset,
    val subRadiusPx: Float,
    val slots: List<RadialSubArcSlotLayout>,
)

sealed interface NotificationBoxSelection {
    data class NotificationRow(val index: Int) : NotificationBoxSelection
    data object ClearAllButton : NotificationBoxSelection
}

@Immutable
data class ExpandedNotificationBoxModel(
    val sourceSlotId: String,
    val headerTitle: String,
    val displayedNotifications: List<RadialFanNotificationItem>,
    val allAlertsToClear: List<RadialFanNotificationItem>,
    val defaultSelection: NotificationBoxSelection,
    val requiresClearGrace: Boolean,
    val isSingleAppMode: Boolean,
    val groupedAlertsBySbnKey: Map<String, List<RadialFanNotificationItem>> = emptyMap(),
)

/**
 * Resolves a folder's predictable 4-slot sub-arc plus adaptive 5th notification bubble
 * with strict deduplication: pinned favorite apps and pinned contact quick-message bubbles
 * NEVER appear inside the 5th adaptive notification bubble.
 */
fun resolveFolderSubArcModel(
    folderUi: HomeFolderUi,
    folderNotifications: List<RadialFanNotificationItem>,
    allAppsByComponentKey: Map<String, AppItem> = emptyMap(),
    allAppsByPackageName: Map<String, AppItem> = emptyMap(),
    deviceContactsByKey: Map<String, DeviceContact> = emptyMap(),
    pinnedContactThreadsByKey: Map<String, ContactBubbleThread> = emptyMap(),
    allRadialNotifications: List<RadialFanNotificationItem> = folderNotifications,
    showNotificationDots: Boolean = true,
): FolderSubArcModel {
    val normalizedSlots = folderUi.folder.quickSlots.normalizeQuickSlots()
    val folderAppsByKey = folderUi.apps.associateBy { it.componentKey }
    val folderAppsByPkg = folderUi.apps.associateBy { it.packageName }

    val pinnedAppComponentKeys = mutableSetOf<String>()
    val pinnedAppPackageNames = mutableSetOf<String>()
    val pinnedAppBadgeKeys = mutableSetOf<String>()
    val pinnedContactSbnKeys = mutableSetOf<String>()
    val pinnedContactConversationIds = mutableSetOf<String>()
    val pinnedContactNamesLower = mutableSetOf<String>()

    val pinnedSlots = normalizedSlots.map { slot ->
        if (slot.isApp) {
            val compKey = slot.appComponentKey.orEmpty()
            val pkgName = slot.appPackageName.orEmpty()
            val resolvedApp = allAppsByComponentKey[compKey]
                ?: folderAppsByKey[compKey]
                ?: folderAppsByPkg[pkgName]
                ?: allAppsByPackageName[pkgName]
            if (compKey.isNotBlank()) pinnedAppComponentKeys.add(compKey)
            if (pkgName.isNotBlank()) pinnedAppPackageNames.add(pkgName)
            if (resolvedApp != null) {
                pinnedAppComponentKeys.add(resolvedApp.componentKey)
                pinnedAppPackageNames.add(resolvedApp.packageName)
                pinnedAppBadgeKeys.add(resolvedApp.badgeKey())
            }
            val appAlerts = if (showNotificationDots) {
                allRadialNotifications
                    .filter { notif ->
                        (compKey.isNotBlank() && notif.app.componentKey == compKey) ||
                            (pkgName.isNotBlank() && notif.packageName == pkgName) ||
                            (resolvedApp != null && notif.badgeKey == resolvedApp.badgeKey())
                    }
                    .sortedByDescending { it.timestampMs }
            } else {
                emptyList()
            }
            SubArcSlot.PinnedApp(
                slotId = slot.id,
                quickSlot = slot,
                app = resolvedApp,
                activeNotifications = appAlerts,
            )
        } else {
            val lookupKey = slot.contactLookupKey.orEmpty()
            val contact = if (lookupKey.isNotBlank()) deviceContactsByKey[lookupKey] else null
            val activeThread = if (showNotificationDots && lookupKey.isNotBlank()) {
                pinnedContactThreadsByKey[lookupKey]
            } else {
                null
            }
            val contactName = (contact?.displayName ?: slot.contactDisplayName.orEmpty()).trim().lowercase()
            if (contactName.isNotEmpty()) pinnedContactNamesLower.add(contactName)
            if (activeThread != null) {
                pinnedContactSbnKeys.addAll(activeThread.sbnKeys)
                if (activeThread.latestSbnKey.isNotBlank()) pinnedContactSbnKeys.add(activeThread.latestSbnKey)
                pinnedContactConversationIds.addAll(activeThread.conversationIds.map { it.trim().lowercase() })
                val senderLower = activeThread.senderName.trim().lowercase()
                if (senderLower.isNotEmpty()) pinnedContactNamesLower.add(senderLower)
            }
            SubArcSlot.PinnedContact(
                slotId = slot.id,
                quickSlot = slot,
                contact = contact,
                activeThread = activeThread,
            )
        }
    }

    val nonFavoriteAlerts = if (showNotificationDots) {
        folderNotifications
            .filter { notif ->
                val matchesPinnedApp = notif.app.componentKey in pinnedAppComponentKeys ||
                    notif.packageName in pinnedAppPackageNames ||
                    notif.badgeKey in pinnedAppBadgeKeys
                val convLower = notif.conversationId?.trim()?.lowercase().orEmpty()
                val titleLower = notif.title.trim().lowercase()
                val matchesPinnedContact = notif.sbnKey in pinnedContactSbnKeys ||
                    (convLower.isNotEmpty() && convLower in pinnedContactConversationIds) ||
                    (titleLower.isNotEmpty() && titleLower in pinnedContactNamesLower)
                !matchesPinnedApp && !matchesPinnedContact
            }
            .sortedByDescending { it.timestampMs }
    } else {
        emptyList()
    }

    val adaptiveSlot = if (nonFavoriteAlerts.isEmpty()) {
        null
    } else {
        val distinctApps = linkedMapOf<String, AppItem>()
        nonFavoriteAlerts.forEach { notif ->
            val appKey = notif.app.componentKey.ifBlank { notif.badgeKey }
            if (appKey !in distinctApps) {
                distinctApps[appKey] = notif.app
            }
        }
        val appsByRecency = distinctApps.values.toList()
        val display = when (appsByRecency.size) {
            1 -> AdaptiveBubbleDisplay.SingleApp(appsByRecency[0])
            2 -> AdaptiveBubbleDisplay.DualApps(appsByRecency[0], appsByRecency[1])
            else -> AdaptiveBubbleDisplay.OverflowApps(
                mostRecentApp = appsByRecency[0],
                additionalAppCount = appsByRecency.size - 1,
            )
        }
        SubArcSlot.AdaptiveNotificationBubble(
            slotId = RADIAL_ADAPTIVE_NOTIF_SLOT_ID,
            display = display,
            notifications = nonFavoriteAlerts,
            distinctAppCount = appsByRecency.size,
            stackedApps = appsByRecency,
        )
    }

    return FolderSubArcModel(
        folderId = folderUi.folder.id,
        pinnedSlots = pinnedSlots,
        adaptiveNotificationSlot = adaptiveSlot,
    )
}

/**
 * Computes screen-safe positions for a spotlighted folder's Level 2 shortcuts (Slots 1–4 +
 * optional adaptive 5th notification bubble) arranged in a flattened, shallow horizontal bow
 * with +32dp outward/above clearance and guaranteed non-overlapping clearance from all Level 1 icons.
 */
fun computeRadialSubArcLayout(
    primaryLayout: RadialArcLayout,
    folderSlot: RadialArcSlot,
    subArcModel: FolderSubArcModel,
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    iconScale: Float = 1.0f,
): RadialSubArcLayout {
    val subSlots = subArcModel.allSlots
    if (subSlots.isEmpty()) {
        return RadialSubArcLayout(
            folderId = subArcModel.folderId,
            anchorCenterPx = folderSlot.centerPx,
            subRadiusPx = 0f,
            slots = emptyList(),
        )
    }

    val safeDensity = density.coerceAtLeast(0.5f)
    val clampedScale = iconScale.coerceIn(0.85f, 1.35f)
    val bubbleClearancePx = 30f * safeDensity * clampedScale
    val leftLimit = maxOf(bubbleClearancePx, safeInsets.leftPx + bubbleClearancePx)
    val rightLimit = minOf(screenWidthPx - bubbleClearancePx, screenWidthPx - safeInsets.rightPx - bubbleClearancePx)
        .coerceAtLeast(leftLimit)
    val topLimit = maxOf(34f * safeDensity, safeInsets.topPx + bubbleClearancePx)
    val bottomLimit = minOf(
        screenHeightPx - bubbleClearancePx,
        screenHeightPx - safeInsets.bottomPx - bubbleClearancePx,
    ).coerceAtLeast(topLimit)

    val anchor = folderSlot.centerPx
    val count = subSlots.size

    // Generous inter-bubble spacing across a flattened, shallow near-horizontal bow.
    val desiredSpacingPx = 58f * safeDensity * clampedScale
    val maxAvailWidthPx = (rightLimit - leftLimit).coerceAtLeast(0f)
    val effectiveSpacingPx = if (count <= 1) {
        0f
    } else {
        minOf(desiredSpacingPx, maxAvailWidthPx / (count - 1).toFloat())
    }
    val totalHalfWidthPx = effectiveSpacingPx * (count - 1) * 0.5f

    // Very gentle shallow curvature so outer bubbles never dip into neighboring Level 1 folders.
    val maxBowDropPx = when {
        count <= 2 -> 0f
        count == 3 -> 6f * safeDensity
        count == 4 -> 10f * safeDensity
        else -> 13f * safeDensity
    }

    // +32dp extra clearance above the selected Level 1 folder (66dp baseline + 32dp = 98dp).
    val baseClearancePx = 98f * safeDensity * clampedScale
    val minLevel1ClearancePx = 60f * safeDensity * clampedScale
    val level1Centers = primaryLayout.slots.map { it.centerPx }
    val arcTopY = level1Centers.minOfOrNull { it.y } ?: anchor.y
    val arcBottomY = level1Centers.maxOfOrNull { it.y } ?: anchor.y

    val minBowCenterX = (leftLimit + totalHalfWidthPx).coerceAtMost(rightLimit)
    val maxBowCenterX = (rightLimit - totalHalfWidthPx).coerceAtLeast(minBowCenterX)
    val screenCenterX = (leftLimit + rightLimit) * 0.5f
    val preferredBowCenterX = anchor.x.coerceIn(minBowCenterX, maxBowCenterX)

    fun buildCenters(bowCenterX: Float, bowCenterY: Float): List<Offset> {
        val midIdx = (count - 1) * 0.5f
        return List(count) { idx ->
            val offsetIndex = idx - midIdx
            val normT = if (midIdx > 0f) offsetIndex / midIdx else 0f
            val x = (bowCenterX + offsetIndex * effectiveSpacingPx).coerceIn(leftLimit, rightLimit)
            val y = (bowCenterY + maxBowDropPx * normT * normT).coerceIn(topLimit, bottomLimit)
            Offset(x, y)
        }
    }

    fun minClearanceToLevel1(centers: List<Offset>): Float {
        if (level1Centers.isEmpty()) return Float.MAX_VALUE
        var minDist = Float.MAX_VALUE
        for (b in centers) {
            for (f in level1Centers) {
                val d = hypot(b.x - f.x, b.y - f.y)
                if (d < minDist) minDist = d
            }
        }
        return minDist
    }

    val maxBowCenterY = (bottomLimit - maxBowDropPx).coerceAtLeast(topLimit)
    val startAboveY = (anchor.y - baseClearancePx).coerceIn(topLimit, maxBowCenterY)
    val aboveArcY = (arcTopY - minLevel1ClearancePx - maxBowDropPx - 4f * safeDensity)
        .coerceIn(topLimit, maxBowCenterY)

    var bestCenters = buildCenters(preferredBowCenterX, startAboveY)
    var bestClearance = minClearanceToLevel1(bestCenters)

    val stepYPx = 8f * safeDensity
    val upwardCandidatesY = buildList {
        var y = startAboveY
        while (y >= topLimit) {
            add(y)
            y -= stepYPx
        }
        if (lastOrNull() != topLimit) add(topLimit)
        if (aboveArcY in topLimit..maxBowCenterY) add(aboveArcY)
    }.distinct()

    var foundClearAbove = false
    for (candY in upwardCandidatesY) {
        val centers = buildCenters(preferredBowCenterX, candY)
        val clearance = minClearanceToLevel1(centers)
        if (clearance >= minLevel1ClearancePx) {
            bestCenters = centers
            bestClearance = clearance
            foundClearAbove = true
            break
        }
        if (clearance > bestClearance) {
            bestCenters = centers
            bestClearance = clearance
        }
    }

    // Fallback when dome sits near the very top edge and upward space is exhausted.
    if (!foundClearAbove) {
        val candidateXs = listOf(
            preferredBowCenterX,
            screenCenterX.coerceIn(minBowCenterX, maxBowCenterX),
            minBowCenterX,
            maxBowCenterX,
        ).distinct()
        val belowStartY = maxOf(
            anchor.y + baseClearancePx * 0.85f,
            arcBottomY + minLevel1ClearancePx + 4f * safeDensity,
        ).coerceIn(topLimit, maxBowCenterY)
        val fallbackYs = buildList {
            add(topLimit)
            var y = belowStartY
            while (y <= maxBowCenterY) {
                add(y)
                y += stepYPx
            }
        }.distinct()
        for (candY in fallbackYs) {
            for (candX in candidateXs) {
                val centers = buildCenters(candX, candY)
                val clearance = minClearanceToLevel1(centers)
                if (clearance > bestClearance) {
                    bestCenters = centers
                    bestClearance = clearance
                }
                if (bestClearance >= minLevel1ClearancePx) break
            }
            if (bestClearance >= minLevel1ClearancePx) break
        }
    }

    val hitRadiusPx = 28f * safeDensity * clampedScale
    val layoutSlots = subSlots.mapIndexed { index, subSlot ->
        val center = bestCenters[index]
        val angleDeg = Math.toDegrees(
            atan2((center.y - anchor.y).toDouble(), (center.x - anchor.x).toDouble()),
        ).toFloat()
        RadialSubArcSlotLayout(
            slotId = subSlot.slotId,
            angleDeg = angleDeg,
            centerPx = center,
            hitRadiusPx = hitRadiusPx,
        )
    }

    val avgRadius = layoutSlots
        .map { hypot(it.centerPx.x - anchor.x, it.centerPx.y - anchor.y) }
        .average()
        .toFloat()
        .coerceAtLeast(baseClearancePx)

    return RadialSubArcLayout(
        folderId = subArcModel.folderId,
        anchorCenterPx = anchor,
        subRadiusPx = avgRadius,
        slots = layoutSlots,
    )
}

fun hitTestRadialSubArcSlot(
    subLayout: RadialSubArcLayout,
    pointerPx: Offset,
): RadialSubArcSlotLayout? {
    if (subLayout.slots.isEmpty()) return null
    val closest = subLayout.slots.minByOrNull { (it.centerPx - pointerPx).getDistance() } ?: return null
    val dist = (closest.centerPx - pointerPx).getDistance()
    return if (dist <= closest.hitRadiusPx * 1.18f) closest else null
}

/**
 * Builds the grouped notification box model (deduplicated per chat/app) and default one-thumb auto pre-selection:
 * - 1 app with 1+ alerts: deduplicates per chat/conversation (latest first) while preserving distinct alerts
 *   and auto pre-selects the latest notification (row 0).
 * - 2+ apps with alerts: deduplicates to the latest notification per app (latest first) and
 *   auto pre-selects the brighter orange "Clear Notifications" button with a short lock-in grace period.
 */
fun buildExpandedNotificationBoxModel(
    sourceSlotId: String,
    headerTitle: String,
    notifications: List<RadialFanNotificationItem>,
): ExpandedNotificationBoxModel {
    val sortedDesc = notifications
        .sortedByDescending { it.timestampMs }
        .distinctBy { it.sbnKey }
    val groupedByApp = linkedMapOf<String, MutableList<RadialFanNotificationItem>>()
    sortedDesc.forEach { item ->
        val appKey = item.app.componentKey.ifBlank { item.badgeKey }
        groupedByApp.getOrPut(appKey) { mutableListOf() }.add(item)
    }

    val isSingleApp = groupedByApp.size <= 1
    val groupedAlertsBySbnKey = linkedMapOf<String, List<RadialFanNotificationItem>>()
    val displayed = if (isSingleApp) {
        val groupedByChat = linkedMapOf<String, MutableList<RadialFanNotificationItem>>()
        sortedDesc.forEach { item ->
            val chatKey = item.conversationId
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
                ?.let { "conv:$it" }
                ?: "sbn:${item.sbnKey}"
            groupedByChat.getOrPut(chatKey) { mutableListOf() }.add(item)
        }
        groupedByChat.values.map { chatItems ->
            val latest = chatItems.first()
            groupedAlertsBySbnKey[latest.sbnKey] = chatItems
            latest
        }
    } else {
        groupedByApp.values.map { appItems ->
            val latest = appItems.first()
            groupedAlertsBySbnKey[latest.sbnKey] = appItems
            latest
        }
    }
    val defaultSelection = if (isSingleApp && displayed.isNotEmpty()) {
        NotificationBoxSelection.NotificationRow(0)
    } else {
        NotificationBoxSelection.ClearAllButton
    }
    return ExpandedNotificationBoxModel(
        sourceSlotId = sourceSlotId,
        headerTitle = headerTitle,
        displayedNotifications = displayed,
        allAlertsToClear = sortedDesc,
        defaultSelection = defaultSelection,
        requiresClearGrace = !isSingleApp,
        isSingleAppMode = isSingleApp,
        groupedAlertsBySbnKey = groupedAlertsBySbnKey,
    )
}

/**
 * Computes screen-safe bounds for the expanded themed notification box anchored above/inward
 * from the active sub-arc bubble so it never clips off-screen or sits beneath the thumb.
 */
fun computeExpandedNotificationBoxBounds(
    bubbleCenterPx: Offset,
    rowCount: Int,
    screenWidthPx: Float,
    screenHeightPx: Float,
    density: Float,
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    anchorRadiusDp: Float = 30f,
    clearanceAboveTopDp: Float = 64f,
): Rect {
    val safeDensity = density.coerceAtLeast(0.5f)
    val safePadPx = 12f * safeDensity
    val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
    val rightMarginPx = maxOf(safePadPx, safeInsets.rightPx + safePadPx)
    val maxAvailWidthPx = (screenWidthPx - leftSafeX - rightMarginPx).coerceAtLeast(180f * safeDensity)
    val boxWidthPx = minOf(286f * safeDensity, maxAvailWidthPx)

    val visibleRows = rowCount.coerceIn(1, 3)
    val desiredBoxHeightPx = (36f + visibleRows * 56f + 56f + 16f) * safeDensity

    val screenCenterX = screenWidthPx * 0.5f
    val desiredCenterX = bubbleCenterPx.x * 0.65f + screenCenterX * 0.35f
    val maxLeftX = (screenWidthPx - boxWidthPx - rightMarginPx).coerceAtLeast(leftSafeX)
    val leftX = (desiredCenterX - boxWidthPx * 0.5f).coerceIn(leftSafeX, maxLeftX)

    val topSafeY = maxOf(16f * safeDensity, safeInsets.topPx + safePadPx)
    val minBoxHeightPx = 132f * safeDensity
    val maxBottomSafeY = (screenHeightPx - safeInsets.bottomPx - safePadPx)
        .coerceAtLeast(topSafeY + minBoxHeightPx)

    // Keep the bottom edge cleanly 64.dp above the top of the orb so the smoke corridor is clear.
    val anchorTopY = bubbleCenterPx.y - (anchorRadiusDp * safeDensity)
    val preferredBottomY = anchorTopY - (clearanceAboveTopDp * safeDensity)
    val bottomY = preferredBottomY.coerceIn(topSafeY + minBoxHeightPx, maxBottomSafeY)
    val maxAllowedHeightPx = (bottomY - topSafeY).coerceAtLeast(minBoxHeightPx)
    val boxHeightPx = minOf(desiredBoxHeightPx, maxAllowedHeightPx)
    val topY = (bottomY - boxHeightPx).coerceAtLeast(topSafeY)

    return Rect(
        left = leftX,
        top = topY,
        right = leftX + boxWidthPx,
        bottom = bottomY,
    )
}

enum class RadialFanTier {
    CANCELLED,
    LEVEL_1_FOLDERS,
    LEVEL_2_SUB_ARC,
    LEVEL_3_NOTIFICATION_BOX,
}

@Immutable
data class RadialFanGestureState(
    val tier: RadialFanTier = RadialFanTier.LEVEL_1_FOLDERS,
    val activeSlotId: String? = null,
    val tierAnchorPx: Offset = Offset.Zero,
    val slotEnteredAtMs: Long = 0L,
    val isLevel1UpwardLiftLocked: Boolean = false,
    val maxTangentialDriftPx: Float = 0f,
    val slotEntryPointerPx: Offset = Offset.Zero,
    val level1LiftAnchorPx: Offset = Offset.Zero,
    val lastPointerPx: Offset = Offset.Zero,
    val level2AnchorPx: Offset = Offset.Zero,
    val level2EntrySlotIndex: Int = 0,
    val cancelledAnchorPx: Offset = Offset.Zero,
    val cancelledFromSlotId: String? = null,
    val isStackScrollLocked: Boolean = false,
    val stackLockAnchorYPx: Float = 0f,
    val highlightedNotificationIndex: Int? = null,
    val isClearAllArmed: Boolean = false,
    val clearAllAnchorYPx: Float = 0f,
    val activeSubSlotId: String? = null,
    val isNotificationBoxOpen: Boolean = false,
    val notificationBoxSelection: NotificationBoxSelection? = null,
    val notificationBoxAnchorYPx: Float = 0f,
    val isClearAutoPreSelected: Boolean = false,
    val clearPreSelectEnteredAtMs: Long = 0L,
) {
    val isCancelled: Boolean get() = tier == RadialFanTier.CANCELLED
}

/**
 * Enforces the short lock-in grace period when "Clear Notifications" was auto pre-selected
 * on a 2+ app bubble so a fast accidental drag does not wipe active alerts.
 */
fun canCommitClearNotifications(
    state: RadialFanGestureState,
    nowMs: Long,
): Boolean {
    if (state.notificationBoxSelection != NotificationBoxSelection.ClearAllButton) return false
    if (!state.isClearAutoPreSelected) return true
    return (nowMs - state.clearPreSelectEnteredAtMs) >= RADIAL_CLEAR_LOCKIN_GRACE_MS
}

fun resolveSubSlotNotificationBoxModel(
    subArcModel: FolderSubArcModel?,
    subSlotId: String?,
    folderName: String = "",
): ExpandedNotificationBoxModel? {
    val subSlot = subArcModel?.findSlot(subSlotId) ?: return null
    return when (subSlot) {
        is SubArcSlot.AdaptiveNotificationBubble -> if (subSlot.notifications.isNotEmpty()) {
            buildExpandedNotificationBoxModel(
                sourceSlotId = subSlot.slotId,
                headerTitle = folderName.ifBlank { "Notifications" },
                notifications = subSlot.notifications,
            )
        } else {
            null
        }
        is SubArcSlot.PinnedApp -> if (subSlot.hasActiveAlert) {
            buildExpandedNotificationBoxModel(
                sourceSlotId = subSlot.slotId,
                headerTitle = subSlot.app?.label ?: subSlot.quickSlot.appLabel.orEmpty(),
                notifications = subSlot.activeNotifications,
            )
        } else {
            null
        }
        is SubArcSlot.PinnedContact -> null
    }
}

private fun computeSlotOutwardUnitDir(
    layout: RadialArcLayout,
    slot: RadialArcSlot,
): Offset {
    val dx = slot.centerPx.x - layout.originPx.x
    val dy = slot.centerPx.y - layout.originPx.y
    val len = hypot(dx, dy)
    return if (len > 0.001f) {
        Offset(dx / len, dy / len)
    } else {
        val rad = slot.angleDeg * PI.toFloat() / 180f
        Offset(cos(rad), sin(rad))
    }
}

private fun hasAdjacentUpperSlot(
    layout: RadialArcLayout,
    slot: RadialArcSlot,
): Boolean {
    return layout.slots.any { other ->
        if (other.entryId == slot.entryId) return@any false
        val dyToOther = slot.centerPx.y - other.centerPx.y
        if (dyToOther <= 12f) return@any false
        val dxToOther = abs(other.centerPx.x - slot.centerPx.x)
        val rawDiff = abs(other.angleDeg - slot.angleDeg)
        val angularDist = minOf(rawDiff, 360f - rawDiff)
        angularDist <= 75f && dyToOther >= dxToOther * 0.65f
    }
}

fun stepRadialFanGesture(
    current: RadialFanGestureState,
    layout: RadialArcLayout,
    pointerPx: Offset,
    density: Float,
    folderNotificationCounts: Map<String, Int>,
    clearAllPillBoundsPx: Rect? = null,
    subArcLayouts: Map<String, RadialSubArcLayout> = emptyMap(),
    subArcModels: Map<String, FolderSubArcModel> = emptyMap(),
    nowMs: Long = 0L,
    radialTierSlideDistanceDp: Float = RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
): RadialFanGestureState {
    val safeDensity = density.coerceAtLeast(0.5f)
    val scrollStepPx = 36f * safeDensity
    val scrubStepPx = 30f * safeDensity
    val level2ScrubStepXPx = 34f * safeDensity
    val tierThresholdsDp = resolveRadialTierThresholdsDp(radialTierSlideDistanceDp)
    val cancelDownThresholdPx = tierThresholdsDp.cancelDownDp * safeDensity
    val enterLevel2UpThresholdPx = tierThresholdsDp.enterLevel2UpDp * safeDensity
    val exitLevel2DownThresholdPx = tierThresholdsDp.stepBackDownDp * safeDensity
    val exitLevel3DownThresholdPx = tierThresholdsDp.stepBackDownDp * safeDensity
    val unlockDownThresholdPx = 42f * safeDensity
    val lockUpwardThresholdPx = 28f * safeDensity
    val upwardLiftLockStartPx = RADIAL_UPWARD_LIFT_LOCK_START_DP * safeDensity
    val settleTangentialLimitPx = 10f * safeDensity

    val dxOrigin = pointerPx.x - layout.originPx.x
    val dyOrigin = pointerPx.y - layout.originPx.y
    val distFromOrigin = hypot(dxOrigin, dyOrigin)
    val rawAngleFromOriginDeg = Math.toDegrees(atan2(dyOrigin.toDouble(), dxOrigin.toDouble())).toFloat()
    val inCenterDeadZone = distFromOrigin < layout.innerDeadzonePx
    val inBottomCancelCone = distFromOrigin >= 16f * safeDensity && isAngleInBottomDeadZone(rawAngleFromOriginDeg)

    val currentFolderId = current.activeSlotId?.takeIf { it.startsWith("folder_") }?.removePrefix("folder_")
    val activeSubLayout = currentFolderId?.let { subArcLayouts[it] }
    val activeSubModel = currentFolderId?.let { subArcModels[it] }
    val orderedSubSlots = activeSubLayout?.slots?.sortedBy { it.centerPx.x }.orEmpty()

    val effectiveTierAnchorPx = when {
        current.tierAnchorPx != Offset.Zero -> current.tierAnchorPx
        current.level1LiftAnchorPx != Offset.Zero -> current.level1LiftAnchorPx
        else -> current.slotEntryPointerPx
    }

    fun makeCancelledState(fromSlotId: String?): RadialFanGestureState = RadialFanGestureState(
        tier = RadialFanTier.CANCELLED,
        activeSlotId = null,
        lastPointerPx = pointerPx,
        cancelledAnchorPx = pointerPx,
        cancelledFromSlotId = fromSlotId,
    )

    fun makeReturnToLevel1State(): RadialFanGestureState = current.copy(
        tier = RadialFanTier.LEVEL_1_FOLDERS,
        tierAnchorPx = pointerPx,
        slotEnteredAtMs = nowMs,
        isLevel1UpwardLiftLocked = false,
        maxTangentialDriftPx = 0f,
        slotEntryPointerPx = pointerPx,
        level1LiftAnchorPx = pointerPx,
        lastPointerPx = pointerPx,
        level2AnchorPx = Offset.Zero,
        level2EntrySlotIndex = 0,
        activeSubSlotId = null,
        isNotificationBoxOpen = false,
        notificationBoxSelection = null,
        notificationBoxAnchorYPx = 0f,
        isClearAutoPreSelected = false,
        clearPreSelectEnteredAtMs = 0L,
    )

    fun makeSubSlotHighlightedState(
        subSlot: RadialSubArcSlotLayout,
        clampedAnchorX: Float,
        level2BaseY: Float,
        entrySlotIndex: Int,
    ): RadialFanGestureState {
        // Immediately auto-open the notification box for the dedicated notification bubble
        // or ANY Level 2 pinned app with 1+ active notifications (Contacts return null and stay unchanged).
        val boxModel = resolveSubSlotNotificationBoxModel(activeSubModel, subSlot.slotId)
            ?.takeIf { it.displayedNotifications.isNotEmpty() }
        if (boxModel != null) {
            val autoClear = boxModel.requiresClearGrace &&
                boxModel.defaultSelection == NotificationBoxSelection.ClearAllButton
            return current.copy(
                tier = RadialFanTier.LEVEL_3_NOTIFICATION_BOX,
                activeSubSlotId = subSlot.slotId,
                tierAnchorPx = pointerPx,
                level2AnchorPx = Offset(clampedAnchorX, level2BaseY),
                level2EntrySlotIndex = entrySlotIndex,
                isLevel1UpwardLiftLocked = false,
                maxTangentialDriftPx = 0f,
                lastPointerPx = pointerPx,
                isStackScrollLocked = false,
                highlightedNotificationIndex = null,
                isClearAllArmed = false,
                isNotificationBoxOpen = true,
                notificationBoxSelection = boxModel.defaultSelection,
                notificationBoxAnchorYPx = pointerPx.y,
                isClearAutoPreSelected = autoClear,
                clearPreSelectEnteredAtMs = if (autoClear) nowMs else 0L,
            )
        }
        return current.copy(
            tier = RadialFanTier.LEVEL_2_SUB_ARC,
            activeSubSlotId = subSlot.slotId,
            tierAnchorPx = Offset(clampedAnchorX, level2BaseY),
            level2AnchorPx = Offset(clampedAnchorX, level2BaseY),
            level2EntrySlotIndex = entrySlotIndex,
            isLevel1UpwardLiftLocked = false,
            maxTangentialDriftPx = 0f,
            lastPointerPx = pointerPx,
            isStackScrollLocked = false,
            highlightedNotificationIndex = null,
            isClearAllArmed = false,
            isNotificationBoxOpen = false,
            notificationBoxSelection = null,
            notificationBoxAnchorYPx = 0f,
            isClearAutoPreSelected = false,
            clearPreSelectEnteredAtMs = 0L,
        )
    }

    // -------------------------------------------------------------------------
    // TIER 3: Auto-Opened Notification Box (vertical scrubbing + horizontal Level 2 switching + step-down to Level 1)
    // -------------------------------------------------------------------------
    if (
        (current.tier == RadialFanTier.LEVEL_3_NOTIFICATION_BOX || current.isNotificationBoxOpen) &&
        currentFolderId != null &&
        activeSubLayout != null &&
        activeSubModel != null &&
        orderedSubSlots.isNotEmpty()
    ) {
        val entryIdx = current.level2EntrySlotIndex.coerceIn(0, orderedSubSlots.lastIndex)
        val currentSubIdx = orderedSubSlots
            .indexOfFirst { it.slotId == current.activeSubSlotId }
            .takeIf { it >= 0 }
            ?: entryIdx
        val level2ScrubAnchorX = when {
            current.level2AnchorPx != Offset.Zero -> current.level2AnchorPx.x
            current.tierAnchorPx != Offset.Zero -> current.tierAnchorPx.x
            else -> pointerPx.x
        }
        val maxDeltaX = (orderedSubSlots.lastIndex - entryIdx) * level2ScrubStepXPx + level2ScrubStepXPx * 0.45f
        val minDeltaX = (0 - entryIdx) * level2ScrubStepXPx - level2ScrubStepXPx * 0.45f
        val clampedAnchorX = level2ScrubAnchorX.coerceIn(
            pointerPx.x - maxDeltaX,
            pointerPx.x - minDeltaX,
        )

        val boxModel = resolveSubSlotNotificationBoxModel(activeSubModel, current.activeSubSlotId)
            ?.takeIf { it.displayedNotifications.isNotEmpty() }
        if (boxModel == null) {
            return makeSubSlotHighlightedState(
                subSlot = orderedSubSlots[currentSubIdx],
                clampedAnchorX = clampedAnchorX,
                level2BaseY = pointerPx.y,
                entrySlotIndex = entryIdx,
            )
        }

        val rowCount = boxModel.displayedNotifications.size
        val baseIdx = when (val def = boxModel.defaultSelection) {
            is NotificationBoxSelection.NotificationRow -> def.index.coerceIn(0, (rowCount - 1).coerceAtLeast(0))
            NotificationBoxSelection.ClearAllButton -> rowCount
        }
        val level3AnchorY = if (current.tierAnchorPx != Offset.Zero) {
            current.tierAnchorPx.y
        } else {
            current.notificationBoxAnchorYPx
        }
        val deltaY = pointerPx.y - level3AnchorY

        // Allow seamless horizontal scrubbing across neighboring Level 2 icons (e.g., passing over
        // an alert icon to reach another app/contact or moving off the notification bubble), while
        // guarding against small horizontal drift during vertical alert scrubbing.
        val slotEntryX = if (current.tierAnchorPx != Offset.Zero) current.tierAnchorPx.x else pointerPx.x
        val currentSlotCenterX = level2ScrubAnchorX + (currentSubIdx - entryIdx) * level2ScrubStepXPx
        val isActivelyVerticalScrubbing = abs(deltaY) >= scrubStepPx * 0.80f
        val horizGuardPx = if (isActivelyVerticalScrubbing) {
            level2ScrubStepXPx * 1.15f
        } else {
            level2ScrubStepXPx * 0.35f
        }
        val canSwitchRight = currentSubIdx < orderedSubSlots.lastIndex &&
            pointerPx.x >= maxOf(currentSlotCenterX + level2ScrubStepXPx * 0.5f, slotEntryX + horizGuardPx)
        val canSwitchLeft = currentSubIdx > 0 &&
            pointerPx.x <= minOf(currentSlotCenterX - level2ScrubStepXPx * 0.5f, slotEntryX - horizGuardPx)

        if (canSwitchRight || canSwitchLeft) {
            val rawStepOffset = ((pointerPx.x - level2ScrubAnchorX) / level2ScrubStepXPx).roundToInt()
            val rawTargetIdx = (entryIdx + rawStepOffset).coerceIn(0, orderedSubSlots.lastIndex)
            val nextSubIdx = if (canSwitchRight) {
                rawTargetIdx.coerceAtLeast(currentSubIdx + 1)
            } else {
                rawTargetIdx.coerceAtMost(currentSubIdx - 1)
            }
            return makeSubSlotHighlightedState(
                subSlot = orderedSubSlots[nextSubIdx],
                clampedAnchorX = clampedAnchorX,
                level2BaseY = pointerPx.y,
                entrySlotIndex = entryIdx,
            )
        }

        // Exit back to Level 1 when sliding >= stepBackDownDp past the bottom of the notification box
        // or pulling back into the center dead-zone.
        val bottomItemOffsetPx = (rowCount - baseIdx) * scrubStepPx
        val shouldDropToLevel1 = deltaY >= bottomItemOffsetPx + exitLevel3DownThresholdPx ||
            (distFromOrigin < layout.innerDeadzonePx * 0.70f && deltaY > upwardLiftLockStartPx)
        if (shouldDropToLevel1) {
            return makeReturnToLevel1State()
        }

        val stepOffset = (deltaY / scrubStepPx).toInt()
        val targetIdx = (baseIdx + stepOffset).coerceIn(0, rowCount)
        val nextSelection = if (targetIdx >= rowCount) {
            NotificationBoxSelection.ClearAllButton
        } else {
            NotificationBoxSelection.NotificationRow(targetIdx)
        }
        val stillAutoClear = current.isClearAutoPreSelected &&
            nextSelection == NotificationBoxSelection.ClearAllButton
        // Gently track anchor on excessive upward overshoot past row 0 so pulling down responds promptly.
        val minAllowedAnchorY = pointerPx.y + baseIdx * scrubStepPx + scrubStepPx * 0.65f
        val adjustedAnchorY = minOf(level3AnchorY, minAllowedAnchorY)
        return current.copy(
            tier = RadialFanTier.LEVEL_3_NOTIFICATION_BOX,
            isNotificationBoxOpen = true,
            notificationBoxSelection = nextSelection,
            tierAnchorPx = Offset(slotEntryX, adjustedAnchorY),
            level2AnchorPx = Offset(clampedAnchorX, current.level2AnchorPx.y),
            notificationBoxAnchorYPx = adjustedAnchorY,
            isClearAutoPreSelected = stillAutoClear,
            lastPointerPx = pointerPx,
        )
    }

    // -------------------------------------------------------------------------
    // TIER 2: Locked Sub-Arc (4 Pinned Slots + Adaptive 5th Notification Bubble)
    // - Horizontal movement scrubs smoothly across active folder's Level 2 bubbles (never switches folders)
    // - Highlighting the adaptive notification bubble or any Level 2 app with 1+ active notifications
    //   immediately auto-opens the notification box (Contacts remain excluded)
    // - Slide down >= stepBackDownDp from tierAnchorPx -> returns to Level 1
    // -------------------------------------------------------------------------
    if (
        current.tier == RadialFanTier.LEVEL_2_SUB_ARC &&
        currentFolderId != null &&
        activeSubLayout != null &&
        activeSubModel != null &&
        orderedSubSlots.isNotEmpty()
    ) {
        val level2Anchor = if (current.tierAnchorPx != Offset.Zero) {
            current.tierAnchorPx
        } else {
            current.level2AnchorPx
        }
        val level2ScrubAnchorX = if (current.level2AnchorPx != Offset.Zero) {
            current.level2AnchorPx.x
        } else {
            level2Anchor.x
        }
        val downwardFromLevel2 = pointerPx.y - level2Anchor.y
        val pulledDownIntoCenter = distFromOrigin < layout.innerDeadzonePx * 0.70f &&
            downwardFromLevel2 > upwardLiftLockStartPx
        if (downwardFromLevel2 >= exitLevel2DownThresholdPx || pulledDownIntoCenter) {
            return makeReturnToLevel1State()
        }

        val entryIdx = current.level2EntrySlotIndex.coerceIn(0, orderedSubSlots.lastIndex)
        val deltaX = pointerPx.x - level2ScrubAnchorX
        val stepOffset = (deltaX / level2ScrubStepXPx).roundToInt()
        val targetIdx = (entryIdx + stepOffset).coerceIn(0, orderedSubSlots.lastIndex)
        val nextSubSlot = orderedSubSlots[targetIdx]

        // Gently clamp horizontal anchor at arc ends so reversing direction scrubs immediately.
        val maxDeltaX = (orderedSubSlots.lastIndex - entryIdx) * level2ScrubStepXPx + level2ScrubStepXPx * 0.45f
        val minDeltaX = (0 - entryIdx) * level2ScrubStepXPx - level2ScrubStepXPx * 0.45f
        val clampedAnchorX = level2ScrubAnchorX.coerceIn(
            pointerPx.x - maxDeltaX,
            pointerPx.x - minDeltaX,
        )

        return makeSubSlotHighlightedState(
            subSlot = nextSubSlot,
            clampedAnchorX = clampedAnchorX,
            level2BaseY = level2Anchor.y,
            entrySlotIndex = entryIdx,
        )
    }

    // -------------------------------------------------------------------------
    // Legacy locked stack-scroll mode (only when a folder has no sub-arc model/slots)
    // -------------------------------------------------------------------------
    if (current.isStackScrollLocked) {
        val folderId = current.activeSlotId?.removePrefix("folder_")
        val count = folderId?.let { folderNotificationCounts[it] } ?: 0
        if (folderId != null && count > 0) {
            val upwardTravelPx = current.stackLockAnchorYPx - pointerPx.y
            val shouldUnlock = distFromOrigin < layout.innerDeadzonePx * 0.85f ||
                upwardTravelPx < -unlockDownThresholdPx
            if (!shouldUnlock) {
                val rawIndex = if (upwardTravelPx <= 0f) 0 else (upwardTravelPx / scrollStepPx).toInt()
                val clampedIndex = rawIndex.coerceIn(0, count - 1)
                val maxTrackedAnchorY = pointerPx.y + (count - 1) * scrollStepPx + scrollStepPx * 0.75f
                val adjustedAnchorY = minOf(current.stackLockAnchorYPx, maxTrackedAnchorY)
                return current.copy(
                    tier = RadialFanTier.LEVEL_1_FOLDERS,
                    stackLockAnchorYPx = adjustedAnchorY,
                    highlightedNotificationIndex = clampedIndex,
                    lastPointerPx = pointerPx,
                    isClearAllArmed = false,
                    activeSubSlotId = null,
                    isNotificationBoxOpen = false,
                    notificationBoxSelection = null,
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Settings gear Clear All pill arming/disarming
    // -------------------------------------------------------------------------
    if (current.tier == RadialFanTier.LEVEL_1_FOLDERS && current.activeSlotId == RADIAL_BUTTON_SETTINGS_ID) {
        val inflatedPill = clearAllPillBoundsPx?.inflate(12f * safeDensity)
        val insidePill = inflatedPill?.contains(pointerPx) == true
        val upwardFromGear = if (effectiveTierAnchorPx != Offset.Zero) {
            effectiveTierAnchorPx.y - pointerPx.y
        } else {
            0f
        }
        val horizFromGear = if (effectiveTierAnchorPx != Offset.Zero) {
            abs(pointerPx.x - effectiveTierAnchorPx.x)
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
                    tier = RadialFanTier.LEVEL_1_FOLDERS,
                    activeSlotId = RADIAL_BUTTON_SETTINGS_ID,
                    isClearAllArmed = true,
                    lastPointerPx = pointerPx,
                )
            }
        } else if (
            insidePill ||
            (upwardFromGear >= lockUpwardThresholdPx && horizFromGear <= 64f * safeDensity)
        ) {
            return current.copy(
                tier = RadialFanTier.LEVEL_1_FOLDERS,
                activeSlotId = RADIAL_BUTTON_SETTINGS_ID,
                isStackScrollLocked = false,
                highlightedNotificationIndex = null,
                isClearAllArmed = true,
                clearAllAnchorYPx = pointerPx.y,
                lastPointerPx = pointerPx,
                activeSubSlotId = null,
                isNotificationBoxOpen = false,
                notificationBoxSelection = null,
            )
        }
    }

    val hitSlot = hitTestRadialSlot(layout, pointerPx)

    // -------------------------------------------------------------------------
    // CANCELLED state: stay cancelled until thumb returns cleanly to a valid Level 1 slot
    // -------------------------------------------------------------------------
    if (current.tier == RadialFanTier.CANCELLED) {
        if (inCenterDeadZone || inBottomCancelCone || hitSlot == null) {
            return current.copy(
                tier = RadialFanTier.CANCELLED,
                activeSlotId = null,
                lastPointerPx = pointerPx,
            )
        }
        val stillNearCancelledSlot = hitSlot.entryId == current.cancelledFromSlotId &&
            pointerPx.y > current.cancelledAnchorPx.y - 24f * safeDensity
        if (stillNearCancelledSlot) {
            return current.copy(
                tier = RadialFanTier.CANCELLED,
                activeSlotId = null,
                lastPointerPx = pointerPx,
            )
        }
        return RadialFanGestureState(
            tier = RadialFanTier.LEVEL_1_FOLDERS,
            activeSlotId = hitSlot.entryId,
            tierAnchorPx = pointerPx,
            slotEnteredAtMs = nowMs,
            isLevel1UpwardLiftLocked = false,
            maxTangentialDriftPx = 0f,
            slotEntryPointerPx = pointerPx,
            level1LiftAnchorPx = pointerPx,
            lastPointerPx = pointerPx,
        )
    }

    // -------------------------------------------------------------------------
    // TIER 1: Exit / Cancel Route (downward >= cancelDownDp from tierAnchorPx, or center dead-zone / bottom 90° cone)
    // -------------------------------------------------------------------------
    val cancelAnchorPx = if (current.slotEntryPointerPx != Offset.Zero) {
        current.slotEntryPointerPx
    } else {
        effectiveTierAnchorPx
    }
    if (current.activeSlotId != null && cancelAnchorPx != Offset.Zero) {
        val downwardFromAnchor = pointerPx.y - cancelAnchorPx.y
        val horizFromAnchor = abs(pointerPx.x - cancelAnchorPx.x)
        val predominantlyDown = downwardFromAnchor >= cancelDownThresholdPx &&
            downwardFromAnchor >= horizFromAnchor * 0.9f
        if (predominantlyDown) {
            return makeCancelledState(current.activeSlotId)
        }
    }
    if (inBottomCancelCone || (inCenterDeadZone && (current.activeSlotId != null || current.lastPointerPx != Offset.Zero))) {
        return makeCancelledState(current.activeSlotId)
    }

    // -------------------------------------------------------------------------
    // TIER 1 -> TIER 2: Angle-independent equal-effort entry (Path A outward push + Path B dwell & straight-up lift)
    // -------------------------------------------------------------------------
    val currentSlot = current.activeSlotId?.let { id -> layout.slots.firstOrNull { it.entryId == id } }
    val hasSubArcForCurrent = currentSlot != null &&
        activeSubLayout != null &&
        activeSubModel != null &&
        orderedSubSlots.isNotEmpty()

    fun enterLevel2State(): RadialFanGestureState {
        val centerIdx = (orderedSubSlots.size - 1) / 2
        val entryIdx = orderedSubSlots.indices.minWithOrNull(
            compareBy<Int> { abs(orderedSubSlots[it].centerPx.x - pointerPx.x) }
                .thenBy { abs(it - centerIdx) },
        ) ?: centerIdx
        return makeSubSlotHighlightedState(
            subSlot = orderedSubSlots[entryIdx],
            clampedAnchorX = pointerPx.x,
            level2BaseY = pointerPx.y,
            entrySlotIndex = entryIdx,
        )
    }

    var upwardLiftSlotLocked = current.isLevel1UpwardLiftLocked
    var currentTangentialDriftPx = 0f
    var currentOutwardDeltaPx = 0f
    var hasUpperNeighbor = false

    if (currentSlot != null && effectiveTierAnchorPx != Offset.Zero) {
        val slotUnitDir = computeSlotOutwardUnitDir(layout, currentSlot)
        val slotTangentDir = Offset(-slotUnitDir.y, slotUnitDir.x)
        val deltaFromAnchor = pointerPx - effectiveTierAnchorPx
        val outwardDeltaPx = deltaFromAnchor.x * slotUnitDir.x + deltaFromAnchor.y * slotUnitDir.y
        val lateralDriftPx = abs(deltaFromAnchor.x * slotTangentDir.x + deltaFromAnchor.y * slotTangentDir.y)
        currentOutwardDeltaPx = outwardDeltaPx
        currentTangentialDriftPx = lateralDriftPx
        hasUpperNeighbor = hasAdjacentUpperSlot(layout, currentSlot)

        val upwardFromAnchor = effectiveTierAnchorPx.y - pointerPx.y
        val horizFromAnchor = abs(pointerPx.x - effectiveTierAnchorPx.x)
        val isPredominantlyUpward = upwardFromAnchor >= upwardLiftLockStartPx &&
            upwardFromAnchor >= horizFromAnchor * RADIAL_UPWARD_LIFT_DIRECTION_RATIO

        val dwellElapsedMs = nowMs - current.slotEnteredAtMs
        val isSettledOnSlot = dwellElapsedMs >= RADIAL_SLOT_DWELL_SETTLE_MS &&
            current.maxTangentialDriftPx <= settleTangentialLimitPx

        if (upwardLiftSlotLocked) {
            val stillLiftingUpward = upwardFromAnchor >= upwardLiftLockStartPx * 0.5f &&
                upwardFromAnchor >= horizFromAnchor * 1.15f
            if (!stillLiftingUpward) {
                upwardLiftSlotLocked = false
            }
        } else if (isSettledOnSlot && isPredominantlyUpward) {
            upwardLiftSlotLocked = true
        }

        if (hasSubArcForCurrent) {
            // Path A — Outward Radial Push (any angle across the 270° arc)
            val pathAOutwardPush = outwardDeltaPx >= enterLevel2UpThresholdPx &&
                lateralDriftPx < outwardDeltaPx
            if (pathAOutwardPush) {
                return enterLevel2State()
            }

            // Path B — Brief Dwell + Straight-Up Lift (protects far-left/far-right folders from switching upward)
            val pathBDwellUpwardLift = upwardLiftSlotLocked &&
                upwardFromAnchor >= enterLevel2UpThresholdPx &&
                upwardFromAnchor >= horizFromAnchor * RADIAL_UPWARD_LIFT_DIRECTION_RATIO
            if (pathBDwellUpwardLift) {
                return enterLevel2State()
            }

            // Direct straight-up lift on folders without an adjacent upper neighbor (e.g., North or sparse arcs)
            if (!hasUpperNeighbor) {
                val stillAlignedWithFolder = hitSlot == null || hitSlot.entryId == current.activeSlotId
                val stepDx = if (current.lastPointerPx != Offset.Zero) abs(pointerPx.x - current.lastPointerPx.x) else 0f
                val stepDyUp = if (current.lastPointerPx != Offset.Zero) {
                    (current.lastPointerPx.y - pointerPx.y).coerceAtLeast(0f)
                } else {
                    upwardFromAnchor.coerceAtLeast(0f)
                }
                val horizontalSweepSlowed = stepDx <= maxOf(14f * safeDensity, stepDyUp * 0.85f)
                if (
                    stillAlignedWithFolder &&
                    horizontalSweepSlowed &&
                    upwardFromAnchor >= enterLevel2UpThresholdPx &&
                    upwardFromAnchor >= horizFromAnchor * RADIAL_UPWARD_LIFT_DIRECTION_RATIO
                ) {
                    return enterLevel2State()
                }
            }
        }
    }

    // Legacy fallback: folder with active notifications but no sub-arc slots -> stack-scroll mode
    if (!hasSubArcForCurrent && currentFolderId != null) {
        val activeCount = folderNotificationCounts[currentFolderId] ?: 0
        if (activeCount > 0 && effectiveTierAnchorPx != Offset.Zero) {
            val upwardFromEntry = effectiveTierAnchorPx.y - pointerPx.y
            val horizontalFromEntry = abs(pointerPx.x - effectiveTierAnchorPx.x)
            val isTopSector = currentSlot != null && abs(currentSlot.angleDeg - (-90f)) <= 32f
            val minDistForTopLock = minOf(layout.radiusPx * 0.58f, 108f * safeDensity)
            val meetsDistance = !isTopSector || distFromOrigin >= minDistForTopLock
            val mostlyUpward = upwardFromEntry >= lockUpwardThresholdPx &&
                upwardFromEntry >= horizontalFromEntry * 0.88f
            val stillAlignedWithFolder = hitSlot == null ||
                hitSlot.entryId == current.activeSlotId ||
                upwardLiftSlotLocked ||
                (currentSlot != null && pointerPx.y < currentSlot.centerPx.y && horizontalFromEntry < 56f * safeDensity)

            if (meetsDistance && mostlyUpward && stillAlignedWithFolder) {
                return current.copy(
                    tier = RadialFanTier.LEVEL_1_FOLDERS,
                    isStackScrollLocked = true,
                    stackLockAnchorYPx = pointerPx.y,
                    highlightedNotificationIndex = 0,
                    isClearAllArmed = false,
                    lastPointerPx = pointerPx,
                )
            }
        }
    }

    // Hold activeSlotId locked while a settled upward lift is underway so far-left/far-right folders never hop upward.
    if (upwardLiftSlotLocked && current.activeSlotId != null) {
        return current.copy(
            tier = RadialFanTier.LEVEL_1_FOLDERS,
            tierAnchorPx = effectiveTierAnchorPx,
            slotEntryPointerPx = effectiveTierAnchorPx,
            level1LiftAnchorPx = effectiveTierAnchorPx,
            isLevel1UpwardLiftLocked = true,
            lastPointerPx = pointerPx,
            isStackScrollLocked = false,
            highlightedNotificationIndex = null,
            isClearAllArmed = false,
            activeSubSlotId = null,
            isNotificationBoxOpen = false,
            notificationBoxSelection = null,
            isClearAutoPreSelected = false,
            clearPreSelectEnteredAtMs = 0L,
        )
    }

    // -------------------------------------------------------------------------
    // TIER 1: Standard 270° arc folder highlighting
    // -------------------------------------------------------------------------
    return if (hitSlot?.entryId != current.activeSlotId) {
        if (hitSlot != null) {
            RadialFanGestureState(
                tier = RadialFanTier.LEVEL_1_FOLDERS,
                activeSlotId = hitSlot.entryId,
                tierAnchorPx = pointerPx,
                slotEnteredAtMs = nowMs,
                isLevel1UpwardLiftLocked = false,
                maxTangentialDriftPx = 0f,
                slotEntryPointerPx = pointerPx,
                level1LiftAnchorPx = pointerPx,
                lastPointerPx = pointerPx,
            )
        } else {
            makeCancelledState(current.activeSlotId)
        }
    } else if (hitSlot != null) {
        val downwardFromAnchor = if (effectiveTierAnchorPx != Offset.Zero) {
            pointerPx.y - effectiveTierAnchorPx.y
        } else {
            0f
        }
        val upwardFromAnchor = -downwardFromAnchor
        val horizFromAnchor = if (effectiveTierAnchorPx != Offset.Zero) {
            abs(pointerPx.x - effectiveTierAnchorPx.x)
        } else {
            0f
        }
        val isPredominantlyDownward = downwardFromAnchor >= upwardLiftLockStartPx &&
            downwardFromAnchor >= horizFromAnchor * 0.9f
        val isPredominantlyUpward = upwardFromAnchor >= upwardLiftLockStartPx &&
            upwardFromAnchor >= horizFromAnchor * RADIAL_UPWARD_LIFT_DIRECTION_RATIO

        // Re-anchor settle/lift baseline during active tangential browsing or non-outward downward
        // settling within the same slot, while keeping cancelAnchorPx intact on downward slides.
        val isOutwardPushInProgress = currentOutwardDeltaPx > 0f &&
            currentTangentialDriftPx < currentOutwardDeltaPx
        val isTangentialBrowse = !isPredominantlyDownward &&
            currentTangentialDriftPx > settleTangentialLimitPx &&
            (hasUpperNeighbor || !isPredominantlyUpward)
        val isDownwardSettle = effectiveTierAnchorPx != Offset.Zero &&
            pointerPx.y > effectiveTierAnchorPx.y &&
            !isOutwardPushInProgress
        val nextAnchorPx = if (effectiveTierAnchorPx == Offset.Zero || isTangentialBrowse || isDownwardSettle) {
            pointerPx
        } else {
            effectiveTierAnchorPx
        }
        val nextCancelAnchorPx = if (cancelAnchorPx == Offset.Zero || isTangentialBrowse) {
            pointerPx
        } else {
            cancelAnchorPx
        }
        val nextSlotEnteredAtMs = if (effectiveTierAnchorPx == Offset.Zero || isTangentialBrowse) {
            nowMs
        } else {
            current.slotEnteredAtMs
        }
        val nextMaxTangentialDriftPx = if (effectiveTierAnchorPx == Offset.Zero || isTangentialBrowse || isDownwardSettle) {
            0f
        } else {
            maxOf(current.maxTangentialDriftPx, currentTangentialDriftPx)
        }
        current.copy(
            tier = RadialFanTier.LEVEL_1_FOLDERS,
            tierAnchorPx = nextAnchorPx,
            slotEnteredAtMs = nextSlotEnteredAtMs,
            isLevel1UpwardLiftLocked = false,
            maxTangentialDriftPx = nextMaxTangentialDriftPx,
            slotEntryPointerPx = nextCancelAnchorPx,
            level1LiftAnchorPx = nextAnchorPx,
            lastPointerPx = pointerPx,
            isStackScrollLocked = false,
            highlightedNotificationIndex = null,
            isClearAllArmed = false,
            activeSubSlotId = null,
            isNotificationBoxOpen = false,
            notificationBoxSelection = null,
            isClearAutoPreSelected = false,
            clearPreSelectEnteredAtMs = 0L,
        )
    } else {
        RadialFanGestureState(
            tier = RadialFanTier.LEVEL_1_FOLDERS,
            lastPointerPx = pointerPx,
        )
    }
}

/**
 * Computes screen-edge-clamped bounds for the frosted-glass notification stack directly above
 * the expanded fan arc so it never clips off-screen even when the Veil Orb sits at the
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
    safeInsets: RadialArcSafeInsets = RadialArcSafeInsets(),
    globalFolderColorArgb: Long? = null,
    menuIconScale: Float = 1.0f,
    useMonochromeIcons: Boolean = true,
    useFilledColorIcons: Boolean = false,
    useVeilGlassIcons: Boolean = false,
    folderNotificationsByFolderId: Map<String, List<RadialFanNotificationItem>> = emptyMap(),
    isStackScrollLocked: Boolean = false,
    highlightedNotificationIndex: Int? = null,
    isClearAllArmed: Boolean = false,
    notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    subArcModelsByFolderId: Map<String, FolderSubArcModel> = emptyMap(),
    activeSubSlotId: String? = null,
    isNotificationBoxOpen: Boolean = false,
    isInteractiveNotificationBox: Boolean = false,
    notificationBoxSelection: NotificationBoxSelection? = null,
    isClearAutoPreSelected: Boolean = false,
    clearPreSelectEnteredAtMs: Long = 0L,
    gestureTier: RadialFanTier = RadialFanTier.LEVEL_1_FOLDERS,
    radialTierSlideDistanceDp: Float = RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
    onClearLockInReadyHaptic: () -> Unit = {},
    onClearAllPillBoundsChanged: (Rect?) -> Unit = {},
    onClearAllNotifications: () -> Unit = {},
    onOpenNotification: (RadialFanNotificationItem) -> Unit = {},
    onLaunchPinnedApp: (AppItem) -> Unit = {},
    onOpenPinnedContactQuickReply: (FolderQuickSlot) -> Unit = {},
    onClearRadialAlertItems: (List<RadialFanNotificationItem>) -> Unit = {},
    onDismissNotificationItems: (List<RadialFanNotificationItem>) -> Unit = onClearRadialAlertItems,
    onOpenAdaptiveNotificationBubble: (SubArcSlot.AdaptiveNotificationBubble) -> Unit = {},
    onDismissInteractiveNotificationBox: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val accentColor = LocalVeilAccent.current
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
    val effectiveGlobalFolderColor = remember(globalFolderColorArgb) {
        UnifiedVeilColorScale.colorFromArgb(globalFolderColorArgb)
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
    val folderOrbStyles = remember(folders, useVeilGlassIcons) {
        if (useVeilGlassIcons) {
            folders.associate { it.folder.id to OrbCategoryIconMapper.resolveFolder(it.folder) }
        } else {
            emptyMap()
        }
    }
    val activeOrbPrimaryColor = when {
        !useVeilGlassIcons || activeSlot == null -> accentColor
        activeSlot.entryId == RADIAL_BUTTON_SETTINGS_ID -> VeilMiniOrbBlueGlassTint
        else -> {
            val activeFolderId = activeSlot.entryId.removePrefix("folder_")
            folderOrbStyles[activeFolderId]?.primaryColor ?: OrbCategoryIconMapper.customFolderStyle.primaryColor
        }
    }
    val activeOrbSecondaryColor = when {
        !useVeilGlassIcons || activeSlot == null -> accentColor
        activeSlot.entryId == RADIAL_BUTTON_SETTINGS_ID -> VeilSilver
        else -> {
            val activeFolderId = activeSlot.entryId.removePrefix("folder_")
            folderOrbStyles[activeFolderId]?.secondaryColor ?: OrbCategoryIconMapper.customFolderStyle.secondaryColor
        }
    }

    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
    val shimmerAngle: Float
    val shimmerPulse: Float
    if (isForegroundInteractive) {
        val shimmerTransition = rememberInfiniteTransition(label = "radial_spotlight_shimmer")
        shimmerAngle = shimmerTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radial_shimmer_rotation",
        ).value
        shimmerPulse = shimmerTransition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "radial_shimmer_pulse",
        ).value
    } else {
        shimmerAngle = 0f
        shimmerPulse = 1f
    }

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

    BackHandler(enabled = visible && isInteractiveNotificationBox) {
        onDismissInteractiveNotificationBox()
    }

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
        val scrimDismissModifier = if (isInteractiveNotificationBox) {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismissInteractiveNotificationBox,
            )
        } else {
            Modifier
        }
        Box(modifier = Modifier.fillMaxSize().then(scrimDismissModifier)) {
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

                // 2) Subtle optical glass refraction ring framing the Veil Orb convex dome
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
                                colors = if (useVeilGlassIcons) {
                                    listOf(
                                        activeOrbPrimaryColor.copy(alpha = 0.03f * spotlightAlpha),
                                        activeOrbPrimaryColor.copy(alpha = 0.14f * spotlightAlpha),
                                        activeOrbPrimaryColor.copy(alpha = 0.24f * spotlightAlpha),
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.05f * spotlightAlpha),
                                        Color.White.copy(alpha = 0.22f * spotlightAlpha),
                                        Color.White.copy(alpha = 0.36f * spotlightAlpha),
                                    )
                                },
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
                                color = if (useVeilGlassIcons) {
                                    activeOrbPrimaryColor.copy(alpha = 0.72f * spotlightAlpha)
                                } else {
                                    Color.White.copy(alpha = 0.72f * spotlightAlpha)
                                },
                                start = dashStart,
                                end = dashEnd,
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = dashEffect,
                                cap = StrokeCap.Round,
                            )
                        }

                        // Soft outer bloom behind targeted icon
                        val bloomRadius = (54f * haloScale).dp.toPx() * shimmerPulse
                        if (useVeilGlassIcons) {
                            // Soft category-colored bloom behind selected GlassOrbIcon (no solid white circle)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        activeOrbPrimaryColor.copy(alpha = 0.34f * spotlightAlpha),
                                        activeOrbSecondaryColor.copy(alpha = 0.16f * spotlightAlpha),
                                        Color.Transparent,
                                    ),
                                    center = beamTip,
                                    radius = bloomRadius,
                                ),
                                radius = bloomRadius,
                                center = beamTip,
                            )
                        } else {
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
            }

            // 4) Arc item icons (index 0 = Veil Orb Settings at far-left; remaining = homeFolders)
            val slotBoxDp = (if (useVeilGlassIcons || useFilledColorIcons) 54f else 50f) * clampedIconScale
            val slotBoxSize = slotBoxDp.coerceAtLeast(48f).dp
            val iconBoxPx = with(density) { slotBoxSize.roundToPx() }
            val glassOrbSize = (48f * clampedIconScale).dp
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

            val isLevel2Or3Locked = gestureTier == RadialFanTier.LEVEL_2_SUB_ARC ||
                gestureTier == RadialFanTier.LEVEL_3_NOTIFICATION_BOX
            layout.slots.forEach { slot ->
                val isTargeted = slot.entryId == activeSlotId && gestureTier != RadialFanTier.CANCELLED
                val itemScale by animateFloatAsState(
                    targetValue = if (isTargeted && !useVeilGlassIcons) 1.35f else 1.0f,
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "radial_item_scale_${slot.entryId}",
                )
                val itemAlpha by animateFloatAsState(
                    targetValue = when {
                        gestureTier == RadialFanTier.CANCELLED -> 0.50f
                        isLevel2Or3Locked && !isTargeted -> 0.42f
                        else -> 1.0f
                    },
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "radial_item_alpha_${slot.entryId}",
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
                                alpha = itemAlpha
                            }
                            .testTag("radial_slot_button_settings"),
                    ) {
                        if (useVeilGlassIcons) {
                            GlassOrbIcon(
                                icon = Icons.Outlined.Settings,
                                primaryColor = VeilMiniOrbBlueGlassTint,
                                secondaryColor = VeilSilver,
                                size = glassOrbSize,
                                isSelected = isTargeted,
                                contentDescription = stringResource(R.string.radial_menu_button_settings_title),
                                tintIcon = true,
                            )
                        } else if (useFilledColorIcons) {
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
                        val subModel = subArcModelsByFolderId[folderUi.folder.id]
                        val pinnedContactAlertCount = subModel?.pinnedSlots
                            ?.filterIsInstance<SubArcSlot.PinnedContact>()
                            ?.sumOf { it.activeThread?.unreadCount ?: 0 }
                            ?: 0
                        val totalUnreadInFolder = fanNotifications.size + pinnedContactAlertCount
                        val showFolderUnread = showNotificationDots && totalUnreadInFolder > 0

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset { IntOffset(slotX, slotY) }
                                .size(slotBoxSize)
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                    alpha = itemAlpha
                                }
                                .testTag("radial_slot_folder_${folderUi.folder.id}"),
                        ) {
                            when {
                                useVeilGlassIcons -> {
                                    val orbStyle = folderOrbStyles[folderUi.folder.id]
                                        ?: OrbCategoryIconMapper.resolveFolder(folderUi.folder)
                                    GlassOrbIcon(
                                        style = orbStyle,
                                        size = glassOrbSize,
                                        isSelected = isTargeted,
                                        contentDescription = folderUi.folder.name,
                                    )
                                }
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

            if (gestureTier == RadialFanTier.CANCELLED) {
                val cancelPillWidthDp = 176.dp
                val cancelPillWidthPx = with(density) { cancelPillWidthDp.toPx() }
                val cancelPillHeightPx = with(density) { 40.dp.toPx() }
                val safePadPx = with(density) { 12.dp.toPx() }
                val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
                val rightSafeX = (screenSizePx.first - cancelPillWidthPx - maxOf(safePadPx, safeInsets.rightPx + safePadPx))
                    .coerceAtLeast(leftSafeX)
                val topSafeY = maxOf(with(density) { 20.dp.toPx() }, safeInsets.topPx + safePadPx)
                val bottomSafeY = (screenSizePx.second - safeInsets.bottomPx - cancelPillHeightPx - safePadPx)
                    .coerceAtLeast(topSafeY)
                val pillX = (layout.originPx.x - cancelPillWidthPx * 0.5f).coerceIn(leftSafeX, rightSafeX)
                val pillY = (layout.originPx.y - with(density) { 88.dp.toPx() } - cancelPillHeightPx)
                    .coerceIn(topSafeY, bottomSafeY)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .offset { IntOffset(pillX.roundToInt(), pillY.roundToInt()) }
                        .width(cancelPillWidthDp)
                        .veilSurface(
                            tier = VeilSurfaceTier.OVERLAY,
                            componentKey = VeilComponentKeys.RADIAL_FAN,
                            shape = RoundedCornerShape(50),
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                        .testTag("radial_cancel_banner"),
                ) {
                    Text(
                        text = stringResource(R.string.radial_menu_release_to_cancel),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        color = radialVisuals.effectiveContentColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            } else if (activeSlot != null && isSettingsActive) {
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
                val activeSubArcModel = subArcModelsByFolderId[activeFolderId]
                val hasSubArcSlots = activeSubArcModel != null && activeSubArcModel.allSlots.isNotEmpty()
                val activeSubArcLayout = remember(
                    layout,
                    activeSlot,
                    activeSubArcModel,
                    screenSizePx,
                    density.density,
                    safeInsets,
                    clampedIconScale,
                ) {
                    if (activeSubArcModel != null && activeSubArcModel.allSlots.isNotEmpty()) {
                        computeRadialSubArcLayout(
                            primaryLayout = layout,
                            folderSlot = activeSlot,
                            subArcModel = activeSubArcModel,
                            screenWidthPx = screenSizePx.first,
                            screenHeightPx = screenSizePx.second,
                            density = density.density,
                            safeInsets = safeInsets,
                            iconScale = clampedIconScale,
                        )
                    } else {
                        null
                    }
                }

                if (activeFolderUi != null && hasSubArcSlots && activeSubArcModel != null && activeSubArcLayout != null) {
                    RadialFolderSubArcLayer(
                        subArcModel = activeSubArcModel,
                        subArcLayout = activeSubArcLayout,
                        activeSubSlotId = activeSubSlotId,
                        isLevel2Locked = isLevel2Or3Locked,
                        accentColor = accentColor,
                        appPackIcons = appPackIcons,
                        useMonochromeIcons = useMonochromeIcons,
                        onLaunchPinnedApp = onLaunchPinnedApp,
                        onOpenPinnedContactQuickReply = onOpenPinnedContactQuickReply,
                        onOpenAdaptiveNotificationBubble = onOpenAdaptiveNotificationBubble,
                    )

                    val activeBoxModel = remember(
                        activeSubArcModel,
                        activeSubSlotId,
                        activeFolderUi.folder.name,
                        isNotificationBoxOpen,
                    ) {
                        if (isNotificationBoxOpen) {
                            resolveSubSlotNotificationBoxModel(
                                subArcModel = activeSubArcModel,
                                subSlotId = activeSubSlotId,
                                folderName = activeFolderUi.folder.name,
                            )
                        } else {
                            null
                        }
                    }
                    val activeBubbleLayout = remember(activeSubArcLayout, activeSubSlotId) {
                        activeSubArcLayout.slots.firstOrNull { it.slotId == activeSubSlotId }
                    }

                    val showNotificationBoxNow = isNotificationBoxOpen && activeBoxModel != null && activeBubbleLayout != null
                    var lastShownBoxModel by remember { mutableStateOf<ExpandedNotificationBoxModel?>(null) }
                    var lastShownBoxBounds by remember { mutableStateOf<Rect?>(null) }
                    var lastShownSelection by remember { mutableStateOf<NotificationBoxSelection?>(null) }

                    if (showNotificationBoxNow && activeBoxModel != null && activeBubbleLayout != null) {
                        val computedBoxBounds = remember(
                            activeBubbleLayout,
                            activeBoxModel.displayedNotifications.size,
                            screenSizePx,
                            density.density,
                            safeInsets,
                        ) {
                            computeExpandedNotificationBoxBounds(
                                bubbleCenterPx = activeBubbleLayout.centerPx,
                                rowCount = activeBoxModel.displayedNotifications.size,
                                screenWidthPx = screenSizePx.first,
                                screenHeightPx = screenSizePx.second,
                                density = density.density,
                                safeInsets = safeInsets,
                            )
                        }
                        lastShownBoxModel = activeBoxModel
                        lastShownBoxBounds = computedBoxBounds
                        lastShownSelection = notificationBoxSelection ?: activeBoxModel.defaultSelection
                    }

                    val genieBoxModel = if (showNotificationBoxNow) activeBoxModel else lastShownBoxModel
                    val genieBoxBounds = lastShownBoxBounds
                    val genieBoxSelection = if (showNotificationBoxNow) {
                        notificationBoxSelection ?: activeBoxModel?.defaultSelection
                    } else {
                        lastShownSelection
                    }

                    if (genieBoxModel != null && genieBoxBounds != null && genieBoxSelection != null) {
                        var isClearLockInReady by remember(
                            genieBoxModel.sourceSlotId,
                            isClearAutoPreSelected,
                            clearPreSelectEnteredAtMs,
                        ) {
                            mutableStateOf(!isClearAutoPreSelected)
                        }
                        LaunchedEffect(
                            genieBoxModel.sourceSlotId,
                            isClearAutoPreSelected,
                            clearPreSelectEnteredAtMs,
                        ) {
                            if (isClearAutoPreSelected) {
                                isClearLockInReady = false
                                delay(RADIAL_CLEAR_LOCKIN_GRACE_MS)
                                isClearLockInReady = true
                                onClearLockInReadyHaptic()
                            } else {
                                isClearLockInReady = true
                            }
                        }

                        VeilGenieTransitionContainer(
                            visible = showNotificationBoxNow,
                            orbOriginPx = originInRootPx,
                            boxBoundsPx = genieBoxBounds,
                            isNotificationOrange = true,
                            onExited = {
                                if (!showNotificationBoxNow) {
                                    lastShownBoxModel = null
                                    lastShownBoxBounds = null
                                    lastShownSelection = null
                                }
                            },
                        ) { genieModifier ->
                            ExpandedRadialNotificationBox(
                                model = genieBoxModel,
                                boundsPx = genieBoxBounds,
                                selection = genieBoxSelection,
                                isInteractiveMode = isInteractiveNotificationBox,
                                isClearAutoPreSelected = isClearAutoPreSelected && !isInteractiveNotificationBox,
                                isClearLockInReady = if (isInteractiveNotificationBox) true else isClearLockInReady,
                                accentColor = accentColor,
                                notificationPreviewPrivacy = notificationPreviewPrivacy,
                                appPackIcons = appPackIcons,
                                useMonochromeIcons = useMonochromeIcons,
                                onOpenNotification = onOpenNotification,
                                onDismissNotificationItems = onDismissNotificationItems,
                                onClearNotifications = {
                                    onClearRadialAlertItems(genieBoxModel.allAlertsToClear)
                                },
                                modifier = genieModifier,
                            )
                        }
                    } else {
                        val hoveredSubSlot = activeSubArcModel.findSlot(activeSubSlotId)
                        val targetTitle = when {
                            isLevel2Or3Locked && hoveredSubSlot is SubArcSlot.PinnedApp ->
                                (hoveredSubSlot.app?.label ?: hoveredSubSlot.quickSlot.appLabel.orEmpty()).uppercase()
                            isLevel2Or3Locked && hoveredSubSlot is SubArcSlot.PinnedContact ->
                                (hoveredSubSlot.contact?.displayName ?: hoveredSubSlot.quickSlot.contactDisplayName.orEmpty()).uppercase()
                            isLevel2Or3Locked && hoveredSubSlot is SubArcSlot.AdaptiveNotificationBubble ->
                                activeFolderUi.folder.name.uppercase()
                            else -> activeFolderUi.folder.name.uppercase()
                        }
                        val targetCaption = if (isLevel2Or3Locked) {
                            stringResource(R.string.radial_menu_level2_scrub_hint)
                        } else {
                            stringResource(R.string.radial_menu_slide_up_shortcuts)
                        }
                        val labelBoxWidthDp = 196.dp
                        val labelWidthPx = with(density) { labelBoxWidthDp.toPx() }
                        val labelHeightPx = with(density) { 48.dp.toPx() }
                        val safePadPx = with(density) { 12.dp.toPx() }
                        val topSafeY = maxOf(with(density) { 16.dp.toPx() }, safeInsets.topPx + safePadPx)
                        val bottomSafeY = (screenSizePx.second - safeInsets.bottomPx - labelHeightPx - safePadPx)
                            .coerceAtLeast(topSafeY)
                        val leftSafeX = maxOf(safePadPx, safeInsets.leftPx + safePadPx)
                        val rightSafeX = (screenSizePx.first - labelWidthPx - maxOf(safePadPx, safeInsets.rightPx + safePadPx))
                            .coerceAtLeast(leftSafeX)
                        val highestSubY = activeSubArcLayout.slots.minOfOrNull { it.centerPx.y } ?: activeSlot.centerPx.y
                        val labelX = (activeSlot.centerPx.x - labelWidthPx / 2f).coerceIn(leftSafeX, rightSafeX)
                        val preferredAboveY = minOf(activeSlot.centerPx.y, highestSubY) - with(density) { 38.dp.toPx() } - labelHeightPx
                        val labelY = if (preferredAboveY >= topSafeY) {
                            preferredAboveY.coerceAtMost(bottomSafeY)
                        } else {
                            topSafeY
                        }
                        val titleShadow = resolveSmartDesktopTextShadow(Color.White)
                        val captionColor = Color.White
                        val captionShadow = resolveSmartDesktopTextShadow(captionColor)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .offset { IntOffset(labelX.roundToInt(), labelY.roundToInt()) }
                                .size(width = labelBoxWidthDp, height = 48.dp)
                                .testTag("radial_spotlight_caption"),
                        ) {
                            Text(
                                text = targetTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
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
                                    shadow = captionShadow,
                                ),
                                color = captionColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else if (activeFolderUi != null && activeFolderNotifications.isNotEmpty()) {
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
                    val captionColor = Color.White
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
    groupedCount: Int = 1,
    showPerAppClearAction: Boolean = false,
    onClearRow: (() -> Unit)? = null,
    isFreestanding: Boolean = false,
) {
    val rowScale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radial_notif_row_scale_${item.sbnKey}",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) RADIAL_LEVEL3_ICON_SELECTED_SCALE else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radial_notif_row_icon_scale_${item.sbnKey}",
    )
    val selectionProgress by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radial_notif_row_pop_${item.sbnKey}",
    )
    val rowShape = RoundedCornerShape(if (isFreestanding) 18.dp else 14.dp)
    val tightTextShadow = remember(isFreestanding) {
        if (isFreestanding) {
            Shadow(
                color = Color.Black.copy(alpha = 0.62f),
                offset = Offset(0f, 1f),
                blurRadius = 4f,
            )
        } else {
            null
        }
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
        shape = rowShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = if (isSelected) 6.dp else 0.dp,
        modifier = Modifier
            .zIndex(if (isSelected) 1f else 0f)
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .veilGlassItemPill(
                shape = rowShape,
                isNotificationOrange = true,
                isHighlighted = isSelected,
                isFreestanding = isFreestanding,
            )
            .clickable(onClick = onClick)
            .testTag("radial_notification_item_${item.sbnKey}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 10.dp,
                    end = if (showPerAppClearAction && onClearRow != null) 2.dp else 10.dp,
                    top = 7.dp,
                    bottom = 7.dp,
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .zIndex(if (isSelected) 1f else 0f)
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                        clip = false
                    }
                    .drawBehind {
                        drawSubArcSelectionPop(
                            selectionProgress = selectionProgress,
                            glowColor = UnreadFolderOrange,
                            ringColor = Color(0xFFFFF3DF),
                            ringRadiusFraction = 0.58f,
                        )
                    },
            ) {
                MonochromeAppIcon(
                    app = item.app,
                    size = 26.dp,
                    tint = if (isSelected) Color.White else accentColor,
                    showGlassBackdrop = false,
                    packBitmap = appPackIcon,
                    monochrome = useMonochromeIcons,
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            shadow = tightTextShadow,
                        ),
                        color = primaryInkColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (groupedCount > 1) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .widthIn(min = 18.dp)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(UnreadFolderOrange.copy(alpha = 0.90f))
                                .padding(horizontal = 4.dp)
                                .testTag("radial_notif_row_count_${item.sbnKey}"),
                        ) {
                            Text(
                                text = if (groupedCount > 99) "99+" else groupedCount.toString(),
                                color = Color.White,
                                fontSize = 9.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    text = displayBody,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        shadow = tightTextShadow,
                    ),
                    color = primaryInkColor.copy(alpha = if (isSelected) 0.94f else if (isFreestanding) 0.84f else 0.74f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showPerAppClearAction && onClearRow != null) {
                val clearCd = stringResource(R.string.radial_notif_clear_app_cd, item.app.label)
                IconButton(
                    onClick = onClearRow,
                    modifier = Modifier.testTag("radial_notif_clear_row_${item.sbnKey}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = clearCd,
                        tint = primaryInkColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Optical translucent orange glass bubble matching the Veil Orb rim bead refractive aesthetic.
 */
private fun DrawScope.drawOpticalOrangeGlassBubble(
    center: Offset,
    radius: Float,
    isHighlighted: Boolean,
) {
    // 1) Outer warm orange caustic bloom
    val bloomRadius = radius * if (isHighlighted) 1.56f else 1.32f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFF9826).copy(alpha = if (isHighlighted) 0.52f else 0.34f),
                0.55f to Color(0xFFFF6D00).copy(alpha = if (isHighlighted) 0.24f else 0.14f),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = bloomRadius,
        ),
        radius = bloomRadius,
        center = center,
    )

    // 2) Translucent amber-to-tangerine optical glass body
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFC56B).copy(alpha = if (isHighlighted) 0.92f else 0.80f),
                0.42f to UnreadFolderOrange.copy(alpha = if (isHighlighted) 0.88f else 0.74f),
                0.80f to Color(0xFFEA5200).copy(alpha = if (isHighlighted) 0.92f else 0.80f),
                1.00f to Color(0xFFB53200).copy(alpha = 0.90f),
            ),
            center = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f),
            radius = radius * 1.18f,
        ),
        radius = radius,
        center = center,
    )

    // 3) Lower-right internal refracted caustic bounce
    val innerCausticCenter = Offset(center.x + radius * 0.26f, center.y + radius * 0.28f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE59E).copy(alpha = 0.62f),
                Color(0xFFFF9800).copy(alpha = 0.16f),
                Color.Transparent,
            ),
            center = innerCausticCenter,
            radius = radius * 0.56f,
        ),
        radius = radius * 0.56f,
        center = innerCausticCenter,
    )

    // 4) Upper-left specular reflection highlight
    val glintCenter = Offset(center.x - radius * 0.32f, center.y - radius * 0.34f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.84f),
                Color(0xFFFFF0D4).copy(alpha = 0.30f),
                Color.Transparent,
            ),
            center = glintCenter,
            radius = radius * 0.44f,
        ),
        radius = radius * 0.44f,
        center = glintCenter,
    )

    // 5) Sweep-gradient refractive glass rim stroke
    drawCircle(
        brush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFFFB25E).copy(alpha = 0.70f),
                0.25f to Color(0xFF8C2500).copy(alpha = 0.55f),
                0.55f to Color(0xFFFFD8A8).copy(alpha = 0.82f),
                0.70f to Color.White.copy(alpha = if (isHighlighted) 0.98f else 0.84f),
                0.88f to Color(0xFFFF9A3D).copy(alpha = 0.62f),
                1.00f to Color(0xFFFFB25E).copy(alpha = 0.70f),
            ),
            center = center,
        ),
        radius = radius - 0.8.dp.toPx(),
        center = center,
        style = Stroke(width = if (isHighlighted) 2.0.dp.toPx() else 1.25.dp.toPx()),
    )
}

private const val RADIAL_SUB_ARC_SELECTED_SCALE = 1.34f
private const val RADIAL_LEVEL3_ICON_SELECTED_SCALE = 1.32f
private const val RADIAL_SUB_ARC_SELECTED_Z_INDEX = 2f

private fun DrawScope.drawSubArcSelectionPop(
    selectionProgress: Float,
    glowColor: Color,
    ringColor: Color,
    ringRadiusFraction: Float = 0.51f,
) {
    if (selectionProgress <= 0.01f) return
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val baseRadius = size.minDimension * 0.5f

    // 1) Soft grounded drop shadow so the elevated icon visually lifts off adjacent slots
    val shadowCenter = Offset(center.x, center.y + 3.dp.toPx())
    val shadowRadius = baseRadius * 1.24f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color.Black.copy(alpha = 0.34f * selectionProgress),
                0.55f to Color.Black.copy(alpha = 0.16f * selectionProgress),
                1.00f to Color.Transparent,
            ),
            center = shadowCenter,
            radius = shadowRadius,
        ),
        radius = shadowRadius,
        center = shadowCenter,
    )

    // 2) Subtle outer ambient halo glow
    val glowRadius = baseRadius * 1.48f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to glowColor.copy(alpha = 0.42f * selectionProgress),
                0.52f to glowColor.copy(alpha = 0.20f * selectionProgress),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )

    // 3) Crisp outer focus ring
    val ringRadius = size.minDimension * ringRadiusFraction
    drawCircle(
        color = ringColor.copy(alpha = 0.90f * selectionProgress),
        radius = ringRadius,
        center = center,
        style = Stroke(width = 1.6.dp.toPx()),
    )
}

@Composable
private fun RadialFolderSubArcLayer(
    subArcModel: FolderSubArcModel,
    subArcLayout: RadialSubArcLayout,
    activeSubSlotId: String?,
    isLevel2Locked: Boolean = false,
    accentColor: Color,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    onLaunchPinnedApp: (AppItem) -> Unit,
    onOpenPinnedContactQuickReply: (FolderQuickSlot) -> Unit,
    onOpenAdaptiveNotificationBubble: (SubArcSlot.AdaptiveNotificationBubble) -> Unit = {},
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val density = LocalDensity.current
    val bubbleSizeDp = 48.dp
    val bubblePx = with(density) { bubbleSizeDp.toPx() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle radial tether connectors from spotlighted folder to each sub-slot
        Canvas(modifier = Modifier.fillMaxSize()) {
            val anchor = subArcLayout.anchorCenterPx
            subArcLayout.slots.forEach { slotLayout ->
                val isTargeted = isLevel2Locked && slotLayout.slotId == activeSubSlotId
                val isAdaptive = slotLayout.slotId == RADIAL_ADAPTIVE_NOTIF_SLOT_ID
                val dx = slotLayout.centerPx.x - anchor.x
                val dy = slotLayout.centerPx.y - anchor.y
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val ux = dx / dist
                val uy = dy / dist
                val start = Offset(anchor.x + ux * 24.dp.toPx(), anchor.y + uy * 24.dp.toPx())
                val end = Offset(slotLayout.centerPx.x - ux * 24.dp.toPx(), slotLayout.centerPx.y - uy * 24.dp.toPx())
                if (hypot(end.x - start.x, end.y - start.y) > 4f) {
                    drawLine(
                        color = when {
                            isAdaptive -> UnreadFolderOrange.copy(alpha = if (isTargeted) 0.94f else if (isLevel2Locked) 0.56f else 0.40f)
                            isTargeted -> Color.White.copy(alpha = 0.92f)
                            isLevel2Locked -> Color.White.copy(alpha = 0.34f)
                            else -> Color.White.copy(alpha = 0.24f)
                        },
                        start = start,
                        end = end,
                        strokeWidth = if (isTargeted) 1.9.dp.toPx() else 1.1.dp.toPx(),
                        pathEffect = if (isTargeted) null else dashEffect,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        subArcLayout.slots.forEach { slotLayout ->
            val slot = subArcModel.findSlot(slotLayout.slotId) ?: return@forEach
            val isTargeted = slot.slotId == activeSubSlotId
            val scale by animateFloatAsState(
                targetValue = if (isTargeted) RADIAL_SUB_ARC_SELECTED_SCALE else 1.0f,
                animationSpec = spring(
                    dampingRatio = 0.66f,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "radial_sub_slot_scale_${slot.slotId}",
            )
            val selectionProgress by animateFloatAsState(
                targetValue = if (isTargeted) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "radial_sub_slot_pop_${slot.slotId}",
            )
            val slotZIndex = when {
                isTargeted -> RADIAL_SUB_ARC_SELECTED_Z_INDEX
                selectionProgress > 0.05f -> 1f
                else -> 0f
            }
            val x = (slotLayout.centerPx.x - bubblePx / 2f).roundToInt()
            val y = (slotLayout.centerPx.y - bubblePx / 2f).roundToInt()

            when (slot) {
                is SubArcSlot.PinnedApp -> {
                    val appLabel = slot.app?.label ?: slot.quickSlot.appLabel.orEmpty()
                    val hasAlert = slot.hasActiveAlert
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .zIndex(slotZIndex)
                            .offset { IntOffset(x, y) }
                            .size(bubbleSizeDp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                clip = false
                            }
                            .drawBehind {
                                drawSubArcSelectionPop(
                                    selectionProgress = selectionProgress,
                                    glowColor = if (hasAlert) UnreadFolderOrange else accentColor,
                                    ringColor = if (hasAlert) Color(0xFFFFF3DF) else Color.White,
                                    ringRadiusFraction = if (hasAlert) 0.53f else 0.51f,
                                )
                            }
                            .semantics { contentDescription = appLabel }
                            .clickable {
                                slot.app?.let(onLaunchPinnedApp)
                            }
                            .testTag("radial_sub_slot_app_${slot.slotId}"),
                    ) {
                        if (hasAlert) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawOpticalOrangeGlassBubble(
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = (size.minDimension * 0.46f),
                                    isHighlighted = isTargeted,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .veilSurface(
                                        tier = VeilSurfaceTier.OVERLAY,
                                        componentKey = VeilComponentKeys.RADIAL_FAN,
                                        shape = CircleShape,
                                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                                    )
                                    .border(
                                        width = if (isTargeted) 1.8.dp else 1.dp,
                                        color = if (isTargeted) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.28f),
                                        shape = CircleShape,
                                    ),
                            )
                        }

                        if (slot.app != null) {
                            MonochromeAppIcon(
                                app = slot.app,
                                size = 26.dp,
                                tint = if (hasAlert || isTargeted) Color.White else accentColor,
                                showGlassBackdrop = false,
                                packBitmap = appPackIcons[slot.app.componentKey],
                                monochrome = useMonochromeIcons && !hasAlert,
                            )
                        } else {
                            Text(
                                text = appLabel.take(2).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }

                        if (hasAlert) {
                            SubArcOrangeCountBadge(
                                text = if (slot.activeNotifications.size > 9) "9+" else slot.activeNotifications.size.toString(),
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                }

                is SubArcSlot.PinnedContact -> {
                    val displayName = slot.contact?.displayName ?: slot.quickSlot.contactDisplayName.orEmpty()
                    val initials = slot.activeThread?.initials
                        ?: slot.quickSlot.contactInitials?.takeIf { it.isNotBlank() }
                        ?: displayName.take(2).uppercase()
                    val photoBitmap = slot.activeThread?.photoBitmap ?: slot.contact?.photoBitmap
                    val hasAlert = slot.hasActiveAlert
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .zIndex(slotZIndex)
                            .offset { IntOffset(x, y) }
                            .size(bubbleSizeDp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                clip = false
                            }
                            .drawBehind {
                                drawSubArcSelectionPop(
                                    selectionProgress = selectionProgress,
                                    glowColor = if (hasAlert) UnreadFolderOrange else accentColor,
                                    ringColor = if (hasAlert) Color(0xFFFFF3DF) else Color.White,
                                    ringRadiusFraction = if (hasAlert) 0.53f else 0.51f,
                                )
                            }
                            .semantics { contentDescription = displayName }
                            .clickable { onOpenPinnedContactQuickReply(slot.quickSlot) }
                            .testTag("radial_sub_slot_contact_${slot.slotId}"),
                    ) {
                        if (hasAlert) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawOpticalOrangeGlassBubble(
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = size.minDimension * 0.48f,
                                    isHighlighted = isTargeted,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .veilSurface(
                                        tier = VeilSurfaceTier.OVERLAY,
                                        componentKey = VeilComponentKeys.RADIAL_FAN,
                                        shape = CircleShape,
                                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                                    )
                                    .border(
                                        width = if (isTargeted) 1.8.dp else 1.dp,
                                        color = if (isTargeted) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.30f),
                                        shape = CircleShape,
                                    ),
                            )
                        }

                        val avatarAccent = if (hasAlert) UnreadFolderOrange else accentColor
                        ContactAvatarCircle(
                            name = displayName,
                            initials = initials,
                            photoBitmap = photoBitmap,
                            size = 36.dp,
                            ringColor = avatarAccent.copy(alpha = 0.85f),
                            fallbackContainerColor = avatarAccent.copy(alpha = 0.24f),
                            fallbackTextColor = Color.White,
                        )

                        if (hasAlert) {
                            val unread = slot.activeThread?.unreadCount ?: 1
                            SubArcOrangeCountBadge(
                                text = if (unread > 9) "9+" else unread.toString(),
                                modifier = Modifier.align(Alignment.TopEnd),
                            )
                        }
                    }
                }

                is SubArcSlot.AdaptiveNotificationBubble -> {
                    val totalCount = slot.notifications.size
                    val countBadgeText = if (totalCount > 99) "99+" else totalCount.toString()
                    val bubbleCd = "${stringResource(R.string.radial_notif_bubble_cd)} ($totalCount)"
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .zIndex(slotZIndex)
                            .offset { IntOffset(x, y) }
                            .size(bubbleSizeDp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                clip = false
                            }
                            .drawBehind {
                                drawSubArcSelectionPop(
                                    selectionProgress = selectionProgress,
                                    glowColor = UnreadFolderOrange,
                                    ringColor = Color(0xFFFFF3DF),
                                    ringRadiusFraction = 0.53f,
                                )
                            }
                            .semantics { contentDescription = bubbleCd }
                            .clickable { onOpenAdaptiveNotificationBubble(slot) }
                            .testTag("radial_sub_slot_adaptive_notifications"),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawOpticalOrangeGlassBubble(
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = size.minDimension * 0.47f,
                                isHighlighted = isTargeted,
                            )
                        }

                        when (val display = slot.display) {
                            is AdaptiveBubbleDisplay.SingleApp -> {
                                MonochromeAppIcon(
                                    app = display.app,
                                    size = 25.dp,
                                    tint = Color.White,
                                    showGlassBackdrop = false,
                                    packBitmap = appPackIcons[display.app.componentKey],
                                    monochrome = false,
                                )
                                if (totalCount >= 2) {
                                    SubArcOrangeCountBadge(
                                        text = countBadgeText,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .testTag("radial_adaptive_count_badge"),
                                    )
                                }
                            }
                            is AdaptiveBubbleDisplay.DualApps -> {
                                AdaptiveStackedAppIcons(
                                    primaryApp = display.firstApp,
                                    secondaryApp = display.secondApp,
                                    tertiaryApp = null,
                                    appPackIcons = appPackIcons,
                                )
                                SubArcOrangeCountBadge(
                                    text = countBadgeText,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag("radial_adaptive_count_badge"),
                                )
                            }
                            is AdaptiveBubbleDisplay.OverflowApps -> {
                                AdaptiveStackedAppIcons(
                                    primaryApp = display.mostRecentApp,
                                    secondaryApp = slot.stackedApps.getOrNull(1),
                                    tertiaryApp = slot.stackedApps.getOrNull(2),
                                    appPackIcons = appPackIcons,
                                )
                                SubArcOrangeCountBadge(
                                    text = countBadgeText,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag("radial_adaptive_overflow_badge"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Stacked multi-app icons inside the 5th notification bubble, keeping the most recent app
 * prominent in the foreground while tucking secondary app icons behind it.
 */
@Composable
private fun AdaptiveStackedAppIcons(
    primaryApp: AppItem,
    secondaryApp: AppItem?,
    tertiaryApp: AppItem?,
    appPackIcons: Map<String, ImageBitmap>,
) {
    Box(modifier = Modifier.size(36.dp)) {
        if (tertiaryApp != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.36f), CircleShape),
            ) {
                MonochromeAppIcon(
                    app = tertiaryApp,
                    size = 11.dp,
                    tint = Color.White,
                    showGlassBackdrop = false,
                    packBitmap = appPackIcons[tertiaryApp.componentKey],
                    monochrome = false,
                )
            }
        }
        if (secondaryApp != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(19.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.30f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.48f), CircleShape),
            ) {
                MonochromeAppIcon(
                    app = secondaryApp,
                    size = 14.dp,
                    tint = Color.White,
                    showGlassBackdrop = false,
                    packBitmap = appPackIcons[secondaryApp.componentKey],
                    monochrome = false,
                )
            }
        }
        // Most recent app sits prominently in the foreground
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .zIndex(1f)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A0900).copy(alpha = 0.34f))
                .border(1.25.dp, Color.White.copy(alpha = 0.90f), CircleShape),
        ) {
            MonochromeAppIcon(
                app = primaryApp,
                size = 19.dp,
                tint = Color.White,
                showGlassBackdrop = false,
                packBitmap = appPackIcons[primaryApp.componentKey],
                monochrome = false,
            )
        }
    }
}

@Composable
private fun SubArcOrangeCountBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(min = 17.dp)
            .height(17.dp)
            .clip(CircleShape)
            .background(Color(0xFF1A0900).copy(alpha = 0.90f))
            .border(1.dp, Color(0xFFFFD18A).copy(alpha = 0.92f), CircleShape)
            .padding(horizontal = 4.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 8.5.sp,
            lineHeight = 9.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SwipeableRadialNotificationRow(
    item: RadialFanNotificationItem,
    isSelected: Boolean,
    isSwipeEnabled: Boolean,
    groupedCount: Int,
    primaryInkColor: Color,
    accentColor: Color,
    notificationPreviewPrivacy: String,
    appPackIcon: ImageBitmap?,
    useMonochromeIcons: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    isFreestanding: Boolean = false,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val veilTheme = LocalVeilTheme.current
    val wallpaperTint = LocalWallpaperTint.current
    val adaptive = LocalAdaptiveContrast.current
    val smokePalette = remember(veilTheme, wallpaperTint, adaptive.isOverrideActive) {
        resolveVeilGlassSmokePalette(
            isNotificationOrange = true,
            theme = veilTheme,
            wallpaperTint = wallpaperTint,
            isAdaptiveNightActive = adaptive.isOverrideActive,
        )
    }
    val smokePhaseState = rememberOrbSmokeRotationPhase(rotationDurationMs = 5_400)

    val dismissThresholdPx = with(density) { 86.dp.toPx() }
    val offsetX = remember(item.sbnKey) { Animatable(0f) }
    val dissipationAnim = remember(item.sbnKey) { Animatable(0f) }
    var isDismissing by remember(item.sbnKey) { mutableStateOf(false) }
    var dismissDirection by remember(item.sbnKey) { mutableStateOf(1f) }

    val dragProgress = (abs(offsetX.value) / dismissThresholdPx).coerceIn(0f, 1f)
    val activeDirection = when {
        isDismissing -> dismissDirection
        offsetX.value >= 0f -> 1f
        else -> -1f
    }
    val swipeModifier = if (isSwipeEnabled && !isDismissing) {
        Modifier.draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { delta ->
                scope.launch {
                    offsetX.snapTo(offsetX.value + delta)
                }
            },
            onDragStopped = { velocity ->
                val shouldDismiss = abs(offsetX.value) >= dismissThresholdPx || abs(velocity) >= 950f
                if (shouldDismiss) {
                    val direction = when {
                        offsetX.value > 0f -> 1f
                        offsetX.value < 0f -> -1f
                        velocity >= 0f -> 1f
                        else -> -1f
                    }
                    dismissDirection = direction
                    isDismissing = true
                    scope.launch {
                        coroutineScope {
                            launch {
                                offsetX.animateTo(
                                    targetValue = direction * dismissThresholdPx * 2.5f,
                                    animationSpec = tween(durationMillis = 155),
                                )
                            }
                            launch {
                                dissipationAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 230),
                                )
                            }
                        }
                        onDismiss()
                    }
                } else {
                    scope.launch {
                        offsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    }
                }
            },
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(swipeModifier),
    ) {
        if (dragProgress > 0.02f || isDismissing) {
            // Amber-orange curling smoke wisps & tiny floating embers trailing along the swipe path
            Canvas(
                modifier = Modifier.matchParentSize(),
            ) {
                drawSwipeDismissSmokeTrail(
                    dragFraction = if (isDismissing) 1f else dragProgress,
                    direction = activeDirection,
                    dissipationProgress = dissipationAnim.value,
                    phase = smokePhaseState.value,
                    palette = smokePalette,
                )
            }
        }

        // Row body clips/dissolves smoothly into smoke along its receding edge as the user drags
        val rowAlpha = if (isDismissing) {
            (1f - dissipationAnim.value * 1.45f).coerceIn(0f, 1f)
        } else {
            (1f - dragProgress * 0.42f).coerceIn(0.45f, 1f)
        }
        if (rowAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = offsetX.value
                        alpha = rowAlpha
                        clip = dragProgress > 0.02f || isDismissing
                        shape = RoundedCornerShape(if (isFreestanding) 18.dp else 14.dp)
                    },
            ) {
                RadialNotificationStackRow(
                    item = item,
                    isSelected = isSelected,
                    primaryInkColor = primaryInkColor,
                    accentColor = accentColor,
                    notificationPreviewPrivacy = notificationPreviewPrivacy,
                    appPackIcon = appPackIcon,
                    useMonochromeIcons = useMonochromeIcons,
                    onClick = onOpen,
                    groupedCount = groupedCount,
                    showPerAppClearAction = isSwipeEnabled,
                    onClearRow = if (isSwipeEnabled) onDismiss else null,
                    isFreestanding = isFreestanding,
                )
            }
        }
    }
}

@Composable
private fun ExpandedRadialNotificationBox(
    model: ExpandedNotificationBoxModel,
    boundsPx: Rect,
    selection: NotificationBoxSelection,
    isInteractiveMode: Boolean = false,
    isClearAutoPreSelected: Boolean,
    isClearLockInReady: Boolean,
    accentColor: Color,
    notificationPreviewPrivacy: String,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    onOpenNotification: (RadialFanNotificationItem) -> Unit,
    onDismissNotificationItems: (List<RadialFanNotificationItem>) -> Unit = {},
    onClearNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val density = LocalDensity.current
    val widthDp = with(density) { boundsPx.width.toDp() }
    val boxShape = RoundedCornerShape(veilTheme.shape.largeCornerDp.dp)
    val primaryInk = Color(0xFFFFF8F0)
    val mutedInk = primaryInk.copy(alpha = 0.76f)

    val notifications = model.displayedNotifications
    val listState = rememberLazyListState()
    val activeRowIdx = (selection as? NotificationBoxSelection.NotificationRow)?.index ?: 0

    // Keep the scrubbed row smoothly scrolled into view during one-thumb gesture navigation
    LaunchedEffect(activeRowIdx, isInteractiveMode, notifications.size) {
        if (!isInteractiveMode && activeRowIdx in notifications.indices) {
            listState.animateScrollToItem(activeRowIdx)
        }
    }

    val isClearSelected = !isInteractiveMode && selection == NotificationBoxSelection.ClearAllButton
    val clearButtonScale by animateFloatAsState(
        targetValue = if (isClearSelected) 1.03f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radial_expanded_clear_scale",
    )
    val clearIconScale by animateFloatAsState(
        targetValue = if (isClearSelected) RADIAL_LEVEL3_ICON_SELECTED_SCALE else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radial_expanded_clear_icon_scale",
    )
    val clearSelectionProgress by animateFloatAsState(
        targetValue = if (isClearSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "radial_expanded_clear_pop",
    )
    val clearButtonBg = when {
        isClearSelected && isClearLockInReady -> Color(0xFFFF7A1A)
        isClearSelected && !isClearLockInReady -> UnreadFolderOrange.copy(alpha = 0.72f)
        else -> UnreadFolderOrange.copy(alpha = 0.86f)
    }
    val clearButtonBorder = when {
        isClearSelected && isClearLockInReady -> Color(0xFFFFF0D4)
        isClearSelected -> Color(0xFFFFC56B).copy(alpha = 0.82f)
        else -> Color(0xFFFFB25E).copy(alpha = 0.45f)
    }
    val clearButtonLabel = when {
        isClearSelected && isClearAutoPreSelected && !isClearLockInReady ->
            stringResource(R.string.radial_notif_clear_hold_hint)
        model.allAlertsToClear.size <= 1 ->
            stringResource(R.string.radial_notif_clear_one)
        else ->
            stringResource(R.string.radial_notif_clear_many, model.allAlertsToClear.size)
    }

    val maxBoxHeightDp = with(density) { boundsPx.height.toDp() }.coerceIn(160.dp, 356.dp)
    val maxListHeightDp = (maxBoxHeightDp - 116.dp).coerceIn(96.dp, 224.dp)
    var measuredBoxHeightPx by remember { mutableIntStateOf(0) }

    Surface(
        shape = boxShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
        modifier = modifier
            .offset {
                val effectiveHeightPx = if (measuredBoxHeightPx > 0) {
                    measuredBoxHeightPx.toFloat()
                } else {
                    boundsPx.height
                }
                val anchoredTopPx = (boundsPx.bottom - effectiveHeightPx).coerceAtLeast(boundsPx.top)
                IntOffset(boundsPx.left.roundToInt(), anchoredTopPx.roundToInt())
            }
            .width(widthDp)
            .heightIn(max = maxBoxHeightDp)
            .onSizeChanged { size ->
                if (size.height > 0 && size.height != measuredBoxHeightPx) {
                    measuredBoxHeightPx = size.height
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .veilGlassSmokeSurface(
                tier = VeilSurfaceTier.OVERLAY,
                isNotificationOrange = true,
                componentKey = VeilComponentKeys.NOTIFICATIONS,
                shape = boxShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .testTag("radial_expanded_notification_box"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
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
                    text = model.headerTitle.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        letterSpacing = 0.9.sp,
                    ),
                    color = primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (isInteractiveMode) {
                        stringResource(R.string.radial_notif_interactive_hint)
                    } else {
                        stringResource(R.string.radial_notif_scrub_hint)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                    ),
                    color = mutedInk,
                    maxLines = 1,
                )
            }

            // Thumb-scrollable deduplicated notification stack (with swipe-to-dismiss & per-app clear)
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                userScrollEnabled = isInteractiveMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = maxListHeightDp)
                    .testTag("radial_expanded_notification_list"),
            ) {
                itemsIndexed(
                    items = notifications,
                    key = { _, item -> item.sbnKey },
                ) { idx, item ->
                    val isRowSelected = !isInteractiveMode && selection == NotificationBoxSelection.NotificationRow(idx)
                    val groupedForRow = model.groupedAlertsBySbnKey[item.sbnKey].orEmpty()
                        .ifEmpty { listOf(item) }
                    SwipeableRadialNotificationRow(
                        item = item,
                        isSelected = isRowSelected,
                        isSwipeEnabled = isInteractiveMode,
                        groupedCount = groupedForRow.size,
                        primaryInkColor = primaryInk,
                        accentColor = accentColor,
                        notificationPreviewPrivacy = notificationPreviewPrivacy,
                        appPackIcon = appPackIcons[item.app.componentKey],
                        useMonochromeIcons = useMonochromeIcons,
                        onOpen = { onOpenNotification(item) },
                        onDismiss = { onDismissNotificationItems(groupedForRow) },
                    )
                }
            }

            // Brighter orange Clear Notification(s) button at the bottom of the box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = clearButtonBg,
                border = BorderStroke(if (isClearSelected) 1.6.dp else 1.dp, clearButtonBorder),
                shadowElevation = if (isClearSelected) 8.dp else 2.dp,
                modifier = Modifier
                    .zIndex(if (isClearSelected) 1f else 0f)
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .graphicsLayer {
                        scaleX = clearButtonScale
                        scaleY = clearButtonScale
                    }
                    .clickable(onClick = onClearNotifications)
                    .testTag("radial_expanded_clear_notifications_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = clearIconScale
                                scaleY = clearIconScale
                                clip = false
                            }
                            .drawBehind {
                                drawSubArcSelectionPop(
                                    selectionProgress = clearSelectionProgress,
                                    glowColor = Color(0xFFFFE5B8),
                                    ringColor = Color.White,
                                    ringRadiusFraction = 0.62f,
                                )
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ClearAll,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = clearButtonLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

