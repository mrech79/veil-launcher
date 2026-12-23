package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.model.BedtimeSpotifyDefaults
import com.example.model.FolderPopupDefaults
import com.example.model.SpotifySleepPlaylist
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalGlobalFontWeight
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.VeilPopupBase
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveBedtimeSleepTintPalette
import com.example.ui.theme.resolveSmartDesktopFontWeight
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

const val BEDTIME_SPOTIFY_RADIAL_SETTINGS_ID = "__bedtime_spotify_settings__"
private const val BEDTIME_PLAYLIST_SLOT_PREFIX = "bedtime_playlist_"

sealed interface BedtimeSpotifyRadialTarget {
    data object Settings : BedtimeSpotifyRadialTarget
    data class Playlist(val playlist: SpotifySleepPlaylist) : BedtimeSpotifyRadialTarget
}

fun buildBedtimeSpotifyRadialEntryIds(
    playlists: List<SpotifySleepPlaylist>,
): List<String> = buildList {
    add(BEDTIME_SPOTIFY_RADIAL_SETTINGS_ID)
    playlists.take(BedtimeSpotifyDefaults.MAX_PLAYLISTS).forEach { playlist ->
        add("$BEDTIME_PLAYLIST_SLOT_PREFIX${playlist.id}")
    }
}

fun resolveBedtimeSpotifyRadialTarget(
    slot: RadialArcSlot?,
    playlists: List<SpotifySleepPlaylist>,
): BedtimeSpotifyRadialTarget? {
    slot ?: return null
    if (slot.entryId == BEDTIME_SPOTIFY_RADIAL_SETTINGS_ID) {
        return BedtimeSpotifyRadialTarget.Settings
    }
    val playlistId = slot.entryId.removePrefix(BEDTIME_PLAYLIST_SLOT_PREFIX)
    val match = playlists.firstOrNull { it.id == playlistId } ?: return null
    return BedtimeSpotifyRadialTarget.Playlist(match)
}

/**
 * Radial fan overlay matching Veil's Veil Orb fan design:
 * - Spotlight cone, dashed radial guideline, and shimmering halo ring
 * - Up to 4 saved Spotify playlists + a Settings slot
 * - Supports both drag-and-release AND tap-to-select when held & opened
 */
@Composable
fun BedtimeSpotifyRadialOverlay(
    visible: Boolean,
    isTapSelectionMode: Boolean,
    originInRootPx: Offset,
    screenSizePx: Pair<Float, Float>,
    playlists: List<SpotifySleepPlaylist>,
    defaultPlaylistId: String?,
    activeSlotId: String?,
    surfaceOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    onSelectPlaylist: (SpotifySleepPlaylist) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val sleepPalette = remember(wallpaperPrimaryColor) {
        resolveBedtimeSleepTintPalette(wallpaperPrimaryColor)
    }
    val adaptiveContrast = LocalAdaptiveContrast.current
    val resolvedOpacity = resolveUnifiedSurfaceOpacity(surfaceOpacity, adaptiveContrast)
    val surfacePalette = remember(resolvedOpacity) {
        resolveUnifiedObsidianSurfacePalette(opacity = resolvedOpacity)
    }

    val boundedPlaylists = remember(playlists) {
        playlists.take(BedtimeSpotifyDefaults.MAX_PLAYLISTS)
    }
    val entryIds = remember(boundedPlaylists) {
        buildBedtimeSpotifyRadialEntryIds(boundedPlaylists)
    }
    val layout = remember(originInRootPx, screenSizePx, density.density, entryIds) {
        computeRadialArcLayout(
            originPx = originInRootPx,
            screenWidthPx = screenSizePx.first,
            screenHeightPx = screenSizePx.second,
            density = density.density,
            entryIds = entryIds,
        )
    }
    val activeSlot = remember(layout, activeSlotId) {
        layout.slots.firstOrNull { it.entryId == activeSlotId }
    }

    BackHandler(enabled = visible && isTapSelectionMode) {
        onDismiss()
    }

    val spotlightAlpha by animateFloatAsState(
        targetValue = if (activeSlot != null) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "bedtime_radial_spotlight_alpha",
    )
    val animatedBeamX by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.x ?: originInRootPx.x,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "bedtime_radial_beam_x",
    )
    val animatedBeamY by animateFloatAsState(
        targetValue = activeSlot?.centerPx?.y ?: originInRootPx.y,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "bedtime_radial_beam_y",
    )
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
            .testTag("bedtime_spotify_radial_overlay"),
    ) {
        val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
        val shimmerAngleState: androidx.compose.runtime.State<Float>
        val shimmerPulseState: androidx.compose.runtime.State<Float>
        if (isForegroundInteractive) {
            val shimmerTransition = rememberInfiniteTransition(label = "bedtime_spotify_radial_shimmer")
            shimmerAngleState = shimmerTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "bedtime_radial_shimmer_rotation",
            )
            shimmerPulseState = shimmerTransition.animateFloat(
                initialValue = 0.86f,
                targetValue = 1.14f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1050, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bedtime_radial_shimmer_pulse",
            )
        } else {
            shimmerAngleState = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
            shimmerPulseState = remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isTapSelectionMode) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            // 1) Frosted radial scrim + spotlight beam matching Veil's Veil Orb fan design
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = layout.originPx
                val shimmerAngle = shimmerAngleState.value
                val shimmerPulse = shimmerPulseState.value

                val outerBackdropRadius = layout.radiusPx + 84.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            surfacePalette.cardColor.copy(alpha = 0.48f),
                            sleepPalette.glowColor.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = outerBackdropRadius,
                    ),
                    radius = outerBackdropRadius,
                    center = origin,
                )

                val innerOrbRadius = 104.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            sleepPalette.iconColor.copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.04f),
                        ),
                        center = origin,
                        radius = innerOrbRadius,
                    ),
                    radius = innerOrbRadius,
                    center = origin,
                )
                drawCircle(
                    color = sleepPalette.ringBorderColor,
                    radius = innerOrbRadius,
                    center = origin,
                    style = Stroke(width = 0.9.dp.toPx()),
                )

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
                                    sleepPalette.iconColor.copy(alpha = 0.05f * spotlightAlpha),
                                    sleepPalette.iconColor.copy(alpha = 0.22f * spotlightAlpha),
                                    sleepPalette.iconColor.copy(alpha = 0.36f * spotlightAlpha),
                                ),
                                start = origin,
                                end = beamTip,
                            ),
                        )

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
                                color = sleepPalette.iconColor.copy(alpha = 0.72f * spotlightAlpha),
                                start = dashStart,
                                end = dashEnd,
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = dashEffect,
                                cap = StrokeCap.Round,
                            )
                        }

                        val bloomRadius = 52.dp.toPx() * shimmerPulse
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.48f * spotlightAlpha),
                                    sleepPalette.iconColor.copy(alpha = 0.24f * spotlightAlpha),
                                    Color.Transparent,
                                ),
                                center = beamTip,
                                radius = bloomRadius,
                            ),
                            radius = bloomRadius,
                            center = beamTip,
                        )

                        val haloRadius = 31.dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.90f * spotlightAlpha),
                                    sleepPalette.iconColor.copy(alpha = 0.72f * spotlightAlpha),
                                ),
                                center = beamTip,
                                radius = haloRadius,
                            ),
                            radius = haloRadius,
                            center = beamTip,
                        )

                        rotate(degrees = shimmerAngle, pivot = beamTip) {
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.98f * spotlightAlpha),
                                        sleepPalette.iconColor.copy(alpha = 0.85f * spotlightAlpha),
                                        Color.White.copy(alpha = 0.45f * spotlightAlpha),
                                        Color.White.copy(alpha = 0.98f * spotlightAlpha),
                                    ),
                                    center = beamTip,
                                ),
                                radius = haloRadius,
                                center = beamTip,
                                style = Stroke(width = 2.4.dp.toPx()),
                            )
                        }

                        drawSleepSparkleStar(
                            center = Offset(
                                beamTip.x + haloRadius * cos((shimmerAngle - 45f) * PI.toFloat() / 180f),
                                beamTip.y + haloRadius * sin((shimmerAngle - 45f) * PI.toFloat() / 180f),
                            ),
                            armPx = 6.dp.toPx(),
                            alpha = spotlightAlpha * 0.92f,
                        )
                    }
                }
            }

            // 2) Arc item icons (index 0 = Settings; remaining = up to 4 saved playlists)
            val iconBoxPx = with(density) { 48.dp.roundToPx() }
            layout.slots.forEach { slot ->
                val isTargeted = slot.entryId == activeSlotId
                val itemScale by animateFloatAsState(
                    targetValue = if (isTargeted) 1.32f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "bedtime_radial_item_scale_${slot.entryId}",
                )
                val slotX = (slot.centerPx.x - iconBoxPx / 2f).roundToInt()
                val slotY = (slot.centerPx.y - iconBoxPx / 2f).roundToInt()

                if (slot.entryId == BEDTIME_SPOTIFY_RADIAL_SETTINGS_ID) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { IntOffset(slotX - with(density) { 16.dp.roundToPx() }, slotY) }
                            .widthIn(min = 80.dp)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isTargeted) Color.Transparent else VeilPopupBase.copy(alpha = 0.72f),
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isTargeted) Color.Transparent else sleepPalette.ringBorderColor,
                                    shape = CircleShape,
                                )
                                .clickable(onClick = onOpenSettings)
                                .testTag("bedtime_spotify_fan_settings"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.bedtime_spotify_radial_settings_title),
                                tint = if (isTargeted) Color(0xFF10151E) else sleepPalette.iconColor,
                                modifier = Modifier.size(25.dp),
                            )
                        }
                        if (!isTargeted) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = VeilPopupBase.copy(alpha = 0.76f),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.bedtime_spotify_radial_settings_title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VeilSilver,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                } else {
                    val playlistId = slot.entryId.removePrefix(BEDTIME_PLAYLIST_SLOT_PREFIX)
                    val playlistIndex = boundedPlaylists.indexOfFirst { it.id == playlistId }
                    val playlist = boundedPlaylists.getOrNull(playlistIndex)
                    if (playlist != null) {
                        val isDefault = playlist.id == defaultPlaylistId ||
                            (defaultPlaylistId == null && playlistIndex == 0)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .offset { IntOffset(slotX - with(density) { 20.dp.roundToPx() }, slotY) }
                                .widthIn(min = 88.dp, max = 108.dp)
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isTargeted) Color.Transparent else sleepPalette.containerFillColor,
                                    )
                                    .border(
                                        width = if (isDefault) 1.5.dp else 1.dp,
                                        color = when {
                                            isTargeted -> Color.Transparent
                                            isDefault -> sleepPalette.activeRingColor
                                            else -> sleepPalette.ringBorderColor
                                        },
                                        shape = CircleShape,
                                    )
                                    .clickable { onSelectPlaylist(playlist) }
                                    .testTag("bedtime_spotify_fan_playlist_$playlistIndex"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = playlist.name,
                                    tint = if (isTargeted) Color(0xFF10151E) else sleepPalette.iconColor,
                                    modifier = Modifier.size(24.dp),
                                )
                                if (isDefault && !isTargeted) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(sleepPalette.iconColor),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color(0xFF10151E),
                                            modifier = Modifier.size(10.dp),
                                        )
                                    }
                                }
                            }
                            if (!isTargeted) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VeilPopupBase.copy(alpha = 0.78f),
                                    border = BorderStroke(0.5.dp, sleepPalette.ringBorderColor),
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VeilSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3) Spotlight uppercase title + caption above active slot
            val targetTitle = when {
                activeSlot == null -> null
                activeSlot.entryId == BEDTIME_SPOTIFY_RADIAL_SETTINGS_ID ->
                    stringResource(R.string.bedtime_spotify_radial_settings_title).uppercase()
                else -> {
                    val playlistId = activeSlot.entryId.removePrefix(BEDTIME_PLAYLIST_SLOT_PREFIX)
                    boundedPlaylists.firstOrNull { it.id == playlistId }?.name?.uppercase()
                }
            }
            val targetCaption = when {
                activeSlot == null -> null
                activeSlot.entryId == BEDTIME_SPOTIFY_RADIAL_SETTINGS_ID ->
                    stringResource(R.string.bedtime_spotify_radial_settings_hint)
                else -> stringResource(R.string.bedtime_spotify_radial_play_hint)
            }

            if (activeSlot != null && targetTitle != null && targetCaption != null) {
                val labelBoxWidthDp = 196.dp
                val labelWidthPx = with(density) { labelBoxWidthDp.toPx() }
                val labelHeightPx = with(density) { 54.dp.toPx() }
                val safePadPx = with(density) { 12.dp.toPx() }
                val minY = with(density) { 48.dp.toPx() }
                val aboveOffsetPx = with(density) { 46.dp.toPx() }
                val labelX = (animatedBeamX - labelWidthPx / 2f)
                    .coerceIn(safePadPx, (screenSizePx.first - labelWidthPx - safePadPx).coerceAtLeast(safePadPx))
                val labelY = (animatedBeamY - aboveOffsetPx - labelHeightPx)
                    .coerceAtLeast(minY)

                val titleShadow = resolveSmartDesktopTextShadow(Color.White)
                val captionColor = Color.White
                val captionShadow = resolveSmartDesktopTextShadow(captionColor)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset { IntOffset(labelX.roundToInt(), labelY.roundToInt()) }
                        .size(width = labelBoxWidthDp, height = 54.dp)
                        .testTag("bedtime_spotify_spotlight_caption"),
                ) {
                    Text(
                        text = targetTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = resolveSmartDesktopFontWeight(Color.White, FontWeight.Bold, LocalGlobalFontWeight.current),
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
                            fontWeight = resolveSmartDesktopFontWeight(captionColor, FontWeight.Medium, LocalGlobalFontWeight.current),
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

private fun DrawScope.drawSleepSparkleStar(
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
