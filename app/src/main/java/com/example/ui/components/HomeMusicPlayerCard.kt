package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaPlaybackRepository
import com.example.model.AppItem
import com.example.model.MusicPlaybackState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun HomeMusicPlayerCard(
    playback: MusicPlaybackState,
    musicApp: AppItem?,
    onOpenMusicApp: () -> Unit,
    onRewind15: () -> Unit,
    onPlayPause: () -> Unit,
    onFastForward15: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubberBoundsInRootChanged: ((Rect) -> Unit)? = null,
    onScrubbingChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val cardLuma = remember(cardVisuals, adaptiveContrast) {
        val bgLuma = adaptiveContrast.wallpaperLuminance.coerceIn(0f, 1f)
        val baseLuma = bgLuma + (cardVisuals.baseColor.luminance() - bgLuma) * cardVisuals.baseColor.alpha
        if (cardVisuals.scrimColor.alpha > 0.001f) {
            baseLuma + (cardVisuals.scrimColor.luminance() - baseLuma) * cardVisuals.scrimColor.alpha
        } else {
            baseLuma
        }.coerceIn(0f, 1f)
    }
    val isLightSurface = !adaptiveContrast.isOverrideActive &&
        cardVisuals.effectiveContentColor.luminance() < 0.45f
    val canOpenPlayer = musicApp != null || !playback.activePackageName.isNullOrBlank()
    val hasArtwork = playback.artwork != null
    val statusFallback = if (playback.isPlaying) {
        stringResource(R.string.music_now_playing)
    } else {
        stringResource(R.string.music_paused)
    }

    val titleText = playback.mediaTitle?.takeIf { it.isNotBlank() }
        ?: musicApp?.label
        ?: statusFallback
    val subtitleText = when {
        !playback.mediaArtist.isNullOrBlank() && musicApp != null ->
            "${playback.mediaArtist} · ${musicApp.label}"
        !playback.mediaArtist.isNullOrBlank() -> playback.mediaArtist
        !playback.mediaTitle.isNullOrBlank() && musicApp != null -> musicApp.label
        else -> statusFallback
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(playback.positionMs) }
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(
        playback.isPlaying,
        playback.positionMs,
        playback.positionUpdateElapsedMs,
        playback.playbackSpeed,
        playback.durationMs,
    ) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        if (!playback.isPlaying || playback.durationMs <= 0L) return@LaunchedEffect
        while (true) {
            delay(500L)
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    val displayPositionMs = if (isScrubbing) {
        scrubPositionMs
    } else {
        MediaPlaybackRepository.computeLivePositionMs(
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            isPlaying = playback.isPlaying,
            playbackSpeed = playback.playbackSpeed,
            positionUpdateElapsedMs = playback.positionUpdateElapsedMs,
            currentElapsedMs = nowElapsedMs,
        )
    }

    val cardSurfaceLuma = if (hasArtwork) 0.08f else cardLuma
    val rawPrimaryBase = if (!hasArtwork && isLightSurface && !adaptiveContrast.isOverrideActive) {
        Color(0xFF121620)
    } else {
        if (hasArtwork || adaptiveContrast.isOverrideActive) Color.White else VeilSilver
    }
    val primaryTextColor = if (!hasArtwork && adaptiveContrast.isOverrideActive) {
        Color.White
    } else {
        resolveAdaptiveColor(
            baseColor = rawPrimaryBase,
            backgroundLuminance = cardSurfaceLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = !hasArtwork && isLightSurface,
        )
    }
    val resolvedAccentTint = resolveAdaptiveColor(
        baseColor = accentColor,
        backgroundLuminance = cardSurfaceLuma,
        adaptive = adaptiveContrast,
        allowLightSurfaceDeepening = !hasArtwork && isLightSurface,
    )
    val secondaryTextColor = when {
        hasArtwork -> primaryTextColor.copy(alpha = 0.80f)
        adaptiveContrast.isOverrideActive -> Color(0xFFF8FAFC).copy(alpha = 0.88f)
        else -> resolvedAccentTint
    }
    val density = LocalDensity.current
    val nightTextShadow = remember(hasArtwork, adaptiveContrast.isOverrideActive, density) {
        if (!hasArtwork && adaptiveContrast.isOverrideActive) {
            Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(0f, with(density) { 0.8.dp.toPx() }),
                blurRadius = with(density) { 1.4.dp.toPx() },
            )
        } else {
            null
        }
    }
    val controlTint = primaryTextColor.copy(alpha = 0.90f)
    val cdSeekSlider = stringResource(R.string.cd_music_seek_slider)
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)

    Surface(
        shape = cardShape,
        color = if (hasArtwork) Color(0xFF0A0D12) else Color.Transparent,
        border = if (hasArtwork) BorderStroke(1.dp, VeilHairlineStrong) else null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!hasArtwork) {
                    Modifier.veilSurface(
                        tier = VeilSurfaceTier.ELEVATED,
                        shape = cardShape,
                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    )
                } else {
                    Modifier
                },
            )
            .testTag("home_music_player_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (playback.artwork != null) {
                Image(
                    bitmap = playback.artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF080B10).copy(alpha = 0.62f),
                                    Color(0xFF05070B).copy(alpha = 0.88f),
                                ),
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = canOpenPlayer, onClick = onOpenMusicApp)
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                    ) {
                        if (musicApp != null) {
                            MonochromeAppIcon(
                                app = musicApp,
                                size = 34.dp,
                                tint = primaryTextColor,
                                showGlassBackdrop = false,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = primaryTextColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    shadow = nightTextShadow,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall.copy(shadow = nightTextShadow),
                                color = secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = onRewind15,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_rewind_15_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = stringResource(R.string.cd_music_rewind_15),
                                    tint = controlTint,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = "15",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = controlTint,
                                    modifier = Modifier.offset(y = 1.5.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = onPlayPause,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasArtwork) {
                                        Color.White.copy(alpha = 0.20f)
                                    } else {
                                        accentColor.copy(alpha = 0.18f)
                                    },
                                )
                                .testTag("music_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) {
                                    Icons.Rounded.Pause
                                } else {
                                    Icons.Rounded.PlayArrow
                                },
                                contentDescription = stringResource(R.string.cd_music_play_pause),
                                tint = if (hasArtwork) Color.White else accentColor,
                            )
                        }

                        IconButton(
                            onClick = onFastForward15,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("music_forward_15_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = stringResource(R.string.cd_music_forward_15),
                                    tint = controlTint,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .graphicsLayer { scaleX = -1f },
                                )
                                Text(
                                    text = "15",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = controlTint,
                                    modifier = Modifier.offset(y = 1.5.dp),
                                )
                            }
                        }
                    }
                }

                DisposableEffect(playback.durationMs > 0L) {
                    if (playback.durationMs <= 0L) {
                        onScrubberBoundsInRootChanged?.invoke(Rect.Zero)
                        onScrubbingChanged?.invoke(false)
                    }
                    onDispose {
                        onScrubberBoundsInRootChanged?.invoke(Rect.Zero)
                        onScrubbingChanged?.invoke(false)
                    }
                }

                if (playback.durationMs > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val sliderFraction = (displayPositionMs.toFloat() / playback.durationMs.toFloat())
                        .coerceIn(0f, 1f)
                    Slider(
                        value = sliderFraction,
                        onValueChange = { fraction ->
                            if (!isScrubbing) {
                                isScrubbing = true
                                onScrubbingChanged?.invoke(true)
                            }
                            scrubPositionMs = (fraction.coerceIn(0f, 1f) * playback.durationMs).toLong()
                        },
                        onValueChangeFinished = {
                            val target = scrubPositionMs
                            isScrubbing = false
                            onScrubbingChanged?.invoke(false)
                            onSeekTo(target)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = if (hasArtwork) Color.White else accentColor,
                            activeTrackColor = if (hasArtwork) Color.White else accentColor,
                            inactiveTrackColor = primaryTextColor.copy(alpha = 0.24f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .onGloballyPositioned { coords ->
                                if (onScrubberBoundsInRootChanged != null) {
                                    val raw = coords.boundsInRoot()
                                    val padX = with(density) { 12.dp.toPx() }
                                    val minTargetPx = with(density) { 48.dp.toPx() }
                                    val extraY = ((minTargetPx - raw.height) / 2f)
                                        .coerceAtLeast(with(density) { 8.dp.toPx() })
                                    onScrubberBoundsInRootChanged(
                                        Rect(
                                            left = raw.left - padX,
                                            top = raw.top - extraY,
                                            right = raw.right + padX,
                                            bottom = raw.bottom + extraY,
                                        ),
                                    )
                                }
                            }
                            .semantics { contentDescription = cdSeekSlider }
                            .testTag("music_progress_slider"),
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = formatMediaDuration(displayPositionMs),
                            style = MaterialTheme.typography.labelSmall.copy(shadow = nightTextShadow),
                            color = primaryTextColor.copy(alpha = 0.82f),
                        )
                        Text(
                            text = formatMediaDuration(playback.durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(shadow = nightTextShadow),
                            color = primaryTextColor.copy(alpha = 0.82f),
                        )
                    }
                }
            }
        }
    }
}

private fun formatMediaDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
