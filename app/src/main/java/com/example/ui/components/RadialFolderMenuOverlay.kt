package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FolderPopupDefaults
import com.example.model.HomeFolderUi
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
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
): RadialArcLayout {
    val safeWidth = screenWidthPx.coerceAtLeast(180f * density)
    val safeHeight = screenHeightPx.coerceAtLeast(320f * density)
    val slotClearancePx = 36f * density
    val leftLimitPx = maxOf(36f * density, safeInsets.leftPx + slotClearancePx)
    val rightLimitPx = minOf(safeWidth - 36f * density, safeWidth - safeInsets.rightPx - slotClearancePx)
        .coerceAtLeast(leftLimitPx)
    val topLimitPx = maxOf(42f * density, safeInsets.topPx + slotClearancePx)
    val bottomLimitPx = minOf(safeHeight - 40f * density, safeHeight - safeInsets.bottomPx - slotClearancePx)
        .coerceAtLeast(topLimitPx)

    val minPreferredChordPx = 48f * density
    val desiredSpanDeg = when {
        entryIds.size <= 1 -> 0f
        entryIds.size <= 6 -> 156f
        else -> ((entryIds.size - 1) * 30f).coerceIn(156f, 224f)
    }

    val candidateRadii = listOf(136f, 156f, 176f, 196f, 118f, 102f, 88f).map { it * density }
    val evaluatedCandidates = mutableListOf<RadialArcCandidate>()

    for (radiusPx in candidateRadii) {
        val interval = findLongestValidAngleInterval(
            originPx = originPx,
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
        minOf(it.chordDistancePx, 52f * density) + (it.maxAngleDeg - it.minAngleDeg) * 0.1f
    } ?: run {
        val centerTargetX = (leftLimitPx + rightLimitPx) * 0.5f
        val centerTargetY = (topLimitPx + bottomLimitPx) * 0.5f
        val towardCenterDeg = Math.toDegrees(
            atan2((centerTargetY - originPx.y).toDouble(), (centerTargetX - originPx.x).toDouble()),
        ).toFloat()
        val fallbackSpan = if (entryIds.size <= 1) 0f else 96f
        RadialArcCandidate(
            radiusPx = 96f * density,
            minAngleDeg = towardCenterDeg - fallbackSpan * 0.5f,
            maxAngleDeg = towardCenterDeg + fallbackSpan * 0.5f,
            chordDistancePx = minPreferredChordPx,
        )
    }

    val radiusPx = chosen.radiusPx
    val minAngleDeg = chosen.minAngleDeg
    val maxAngleDeg = chosen.maxAngleDeg

    val slots = when {
        entryIds.isEmpty() -> emptyList()
        entryIds.size == 1 -> {
            val midAngle = (minAngleDeg + maxAngleDeg) * 0.5f
            val rad = midAngle * PI.toFloat() / 180f
            listOf(
                RadialArcSlot(
                    entryId = entryIds.first(),
                    angleDeg = midAngle,
                    centerPx = Offset(
                        x = (originPx.x + radiusPx * cos(rad)).coerceIn(leftLimitPx, rightLimitPx),
                        y = (originPx.y + radiusPx * sin(rad)).coerceIn(topLimitPx, bottomLimitPx),
                    ),
                ),
            )
        }
        else -> {
            val step = (maxAngleDeg - minAngleDeg) / (entryIds.size - 1).toFloat()
            entryIds.mapIndexed { index, id ->
                val angleDeg = minAngleDeg + step * index
                val rad = angleDeg * PI.toFloat() / 180f
                RadialArcSlot(
                    entryId = id,
                    angleDeg = angleDeg,
                    centerPx = Offset(
                        x = (originPx.x + radiusPx * cos(rad)).coerceIn(leftLimitPx, rightLimitPx),
                        y = (originPx.y + radiusPx * sin(rad)).coerceIn(topLimitPx, bottomLimitPx),
                    ),
                )
            }
        }
    }

    return RadialArcLayout(
        originPx = originPx,
        radiusPx = radiusPx,
        minAngleDeg = minAngleDeg,
        maxAngleDeg = maxAngleDeg,
        innerDeadzonePx = 42f * density,
        outerCancelRadiusPx = radiusPx + 118f * density,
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
internal data class RadialFolderIconStyle(
    val untargetedIconTint: Color,
    val untargetedShadowTint: Color,
    val targetedIconTint: Color,
    val shouldTintUntargetedPackBitmap: Boolean,
)

internal fun resolveRadialFolderIconStyle(
    isLightWallpaper: Boolean,
    adaptiveContrast: AdaptiveContrastState,
): RadialFolderIconStyle {
    val untargetedTint = when {
        adaptiveContrast.isOverrideActive -> Color.White
        isLightWallpaper -> Color(0xFF10151E)
        else -> Color(0xFFF3F6FC)
    }
    val untargetedShadow = when {
        adaptiveContrast.isOverrideActive -> Color.Black.copy(alpha = 0.78f)
        isLightWallpaper -> Color.White.copy(alpha = 0.45f)
        else -> Color.Black.copy(alpha = 0.55f)
    }
    return RadialFolderIconStyle(
        untargetedIconTint = untargetedTint,
        untargetedShadowTint = untargetedShadow,
        targetedIconTint = Color(0xFF10151E),
        shouldTintUntargetedPackBitmap = adaptiveContrast.isOverrideActive,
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
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val accentColor = LocalMasterAccentColor.current ?: LocalVeilAccent.current
    val isLightWallpaper = LocalIsLightWallpaper.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val resolvedOpacity = resolveUnifiedSurfaceOpacity(surfaceOpacity, adaptiveContrast)
    val surfacePalette = remember(resolvedOpacity) {
        resolveUnifiedObsidianSurfacePalette(opacity = resolvedOpacity)
    }

    val entryIds = remember(folders) {
        buildList {
            add(RADIAL_BUTTON_SETTINGS_ID)
            folders.forEach { add("folder_${it.folder.id}") }
        }
    }

    val layout = remember(originInRootPx, screenSizePx, density.density, entryIds, safeInsets) {
        computeRadialArcLayout(
            originPx = originInRootPx,
            screenWidthPx = screenSizePx.first,
            screenHeightPx = screenSizePx.second,
            density = density.density,
            entryIds = entryIds,
            safeInsets = safeInsets,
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
        animationSpec = tween(durationMillis = 140),
        label = "radial_spotlight_alpha",
    )
    val animatedBeamX by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.x ?: originInRootPx.x,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "radial_beam_x",
    )
    val animatedBeamY by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.y ?: originInRootPx.y,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "radial_beam_y",
    )

    val iconStyle = remember(isLightWallpaper, adaptiveContrast) {
        resolveRadialFolderIconStyle(
            isLightWallpaper = isLightWallpaper,
            adaptiveContrast = adaptiveContrast,
        )
    }
    val untargetedIconTint = iconStyle.untargetedIconTint
    val untargetedShadowTint = iconStyle.untargetedShadowTint
    val targetedIconTint = iconStyle.targetedIconTint
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f) }

    AnimatedVisibility(
        visible = visible && originInRootPx != Offset.Zero,
        enter = fadeIn(animationSpec = tween(150)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = tween(170),
        ),
        exit = fadeOut(animationSpec = tween(130)) + scaleOut(
            targetScale = 0.90f,
            animationSpec = tween(130),
        ),
        modifier = modifier
            .fillMaxSize()
            .testTag("radial_folder_menu_overlay"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Soft frosted circular backdrop + spotlight cone + shimmering target halo
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = layout.originPx

                // 1) Wide circular frosted radial scrim
                val outerBackdropRadius = layout.radiusPx + 84.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            surfacePalette.cardColor.copy(alpha = 0.44f),
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = outerBackdropRadius,
                    ),
                    radius = outerBackdropRadius,
                    center = origin,
                )

                // 2) Inner frosted translucent orb right behind the 5-way button
                val innerOrbRadius = 104.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.06f),
                        ),
                        center = origin,
                        radius = innerOrbRadius,
                    ),
                    radius = innerOrbRadius,
                    center = origin,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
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

                        val baseHalfWidth = 10.dp.toPx()
                        val endHalfWidth = 31.dp.toPx()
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
                            beamTip.x - dirX * 33.dp.toPx(),
                            beamTip.y - dirY * 33.dp.toPx(),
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
                        val bloomRadius = 52.dp.toPx() * shimmerPulse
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
                        val haloRadius = 31.dp.toPx()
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

                        // Accent sparkles along the halo rim
                        drawSparkleStar(
                            center = Offset(
                                beamTip.x + haloRadius * cos((shimmerAngle - 45f) * PI.toFloat() / 180f),
                                beamTip.y + haloRadius * sin((shimmerAngle - 45f) * PI.toFloat() / 180f),
                            ),
                            armPx = 6.dp.toPx(),
                            alpha = spotlightAlpha * 0.92f,
                        )
                        drawSparkleStar(
                            center = Offset(
                                beamTip.x + haloRadius * cos((shimmerAngle + 145f) * PI.toFloat() / 180f),
                                beamTip.y + haloRadius * sin((shimmerAngle + 145f) * PI.toFloat() / 180f),
                            ),
                            armPx = 4.5.dp.toPx(),
                            alpha = spotlightAlpha * 0.78f,
                        )
                    }
                }
            }

            // 4) Arc item icons (index 0 = Button Settings at far-left; remaining = homeFolders)
            val iconBoxPx = with(density) { 48.dp.roundToPx() }
            layout.slots.forEach { slot ->
                val isTargeted = slot.entryId == activeSlotId
                val itemScale by animateFloatAsState(
                    targetValue = if (isTargeted) 1.35f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "radial_item_scale_${slot.entryId}",
                )

                val slotX = (slot.centerPx.x - iconBoxPx / 2f).roundToInt()
                val slotY = (slot.centerPx.y - iconBoxPx / 2f).roundToInt()

                if (slot.entryId == RADIAL_BUTTON_SETTINGS_ID) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset { IntOffset(slotX, slotY) }
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .testTag("radial_slot_button_settings"),
                    ) {
                        if (!isTargeted) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = untargetedShadowTint,
                                modifier = Modifier
                                    .offset(y = 0.8.dp)
                                    .size(28.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.radial_menu_button_settings_title),
                            tint = if (isTargeted) targetedIconTint else untargetedIconTint,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    val folderId = slot.entryId.removePrefix("folder_")
                    val folderUi = folders.firstOrNull { it.folder.id == folderId }
                    if (folderUi != null) {
                        val packBitmap = folderPackIcons[folderUi.folder.id]
                        val vector = folderIconForKey(folderUi.folder.iconKey)
                        val showFolderUnread = showNotificationDots && folderUi.hasUnread
                        val totalUnreadInFolder = folderUi.unreadCountsByBadgeKey.values.sum().coerceAtLeast(1)

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset { IntOffset(slotX, slotY) }
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                }
                                .testTag("radial_slot_folder_${folderUi.folder.id}"),
                        ) {
                            if (packBitmap != null) {
                                if (!isTargeted && iconStyle.shouldTintUntargetedPackBitmap) {
                                    Image(
                                        bitmap = packBitmap,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        colorFilter = monochromeTintColorFilter(untargetedShadowTint),
                                        modifier = Modifier
                                            .offset(y = 0.8.dp)
                                            .size(30.dp),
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
                                    modifier = Modifier.size(30.dp),
                                )
                            } else {
                                if (!isTargeted) {
                                    Icon(
                                        imageVector = vector,
                                        contentDescription = null,
                                        tint = untargetedShadowTint,
                                        modifier = Modifier
                                            .offset(y = 0.8.dp)
                                            .size(29.dp),
                                    )
                                }
                                Icon(
                                    imageVector = vector,
                                    contentDescription = folderUi.folder.name,
                                    tint = if (isTargeted) targetedIconTint else untargetedIconTint,
                                    modifier = Modifier.size(29.dp),
                                )
                            }

                            if (showFolderUnread) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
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

            // 5) Targeted folder uppercase title + "Swipe & Release to Open" caption directly above spotlight
            val targetTitle = when {
                activeSlot == null -> null
                activeSlot.entryId == RADIAL_BUTTON_SETTINGS_ID ->
                    stringResource(R.string.radial_menu_button_settings_title).uppercase()
                else -> folders
                    .firstOrNull { "folder_${it.folder.id}" == activeSlot.entryId }
                    ?.folder?.name?.uppercase()
            }
            val targetCaption = when {
                activeSlot == null -> null
                activeSlot.entryId == RADIAL_BUTTON_SETTINGS_ID ->
                    stringResource(R.string.radial_menu_button_settings_hint)
                else -> stringResource(R.string.radial_menu_swipe_release_hint)
            }

            if (activeSlot != null && targetTitle != null && targetCaption != null) {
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
