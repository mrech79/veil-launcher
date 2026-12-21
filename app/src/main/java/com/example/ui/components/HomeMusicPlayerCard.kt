package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaPlaybackRepository
import com.example.model.AppItem
import com.example.model.MusicPlaybackState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.effectiveSurfaceLuminance
import com.example.ui.theme.isLightGlassSurface
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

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
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardShape = RoundedCornerShape(24.dp)
    val cardVisuals = remember(veilTheme, adaptiveContrast) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.ELEVATED,
            componentKey = VeilComponentKeys.CLOCK_WIDGETS,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }

    val canOpenPlayer = musicApp != null || !playback.activePackageName.isNullOrBlank()
    val statusFallback = if (playback.isPlaying) {
        stringResource(R.string.music_now_playing)
    } else {
        stringResource(R.string.music_paused)
    }

    val titleText = playback.mediaTitle?.takeIf { it.isNotBlank() }
        ?: musicApp?.label
        ?: statusFallback
    val subtitleText = when {
        !playback.mediaArtist.isNullOrBlank() -> playback.mediaArtist
        !playback.mediaTitle.isNullOrBlank() && musicApp != null -> musicApp.label
        titleText != statusFallback -> statusFallback
        else -> null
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

    val hasDuration = playback.durationMs > 0L

    DisposableEffect(hasDuration) {
        if (!hasDuration) {
            onScrubberBoundsInRootChanged?.invoke(Rect.Zero)
            onScrubbingChanged?.invoke(false)
        }
        onDispose {
            onScrubberBoundsInRootChanged?.invoke(Rect.Zero)
            onScrubbingChanged?.invoke(false)
        }
    }

    CompositionLocalProvider(LocalContentColor provides cardVisuals.effectiveContentColor) {
        val surfaceLuma = remember(cardVisuals, adaptiveContrast.wallpaperLuminance) {
            cardVisuals.effectiveSurfaceLuminance(adaptiveContrast.wallpaperLuminance)
        }
        val isLightSurface = cardVisuals.isLightGlassSurface(adaptiveContrast.isOverrideActive)
        val primaryColor = resolveAdaptiveColor(
            baseColor = LocalContentColor.current,
            backgroundLuminance = surfaceLuma,
            adaptive = adaptiveContrast,
            allowLightSurfaceDeepening = isLightSurface,
            rescueDarkOnDarkSurface = !isLightSurface,
        )
        val secondaryColor = primaryColor.copy(alpha = 0.76f)
        val mutedColor = primaryColor.copy(alpha = 0.56f)
        val controlTint = primaryColor.copy(alpha = 0.90f)
        val rimBorderColor = primaryColor.copy(alpha = 0.14f)

        Surface(
            shape = cardShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, rimBorderColor),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = modifier
                .fillMaxWidth()
                .veilSurface(
                    tier = VeilSurfaceTier.ELEVATED,
                    componentKey = VeilComponentKeys.CLOCK_WIDGETS,
                    shape = cardShape,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                )
                .testTag("home_music_player_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 10.dp,
                        end = 10.dp,
                        top = 6.dp,
                        bottom = if (hasDuration) 2.dp else 6.dp,
                    ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = canOpenPlayer, onClick = onOpenMusicApp)
                            .padding(start = 2.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        if (musicApp?.iconBitmap != null) {
                            MonochromeAppIcon(
                                app = musicApp,
                                size = 30.dp,
                                tint = primaryColor,
                                showGlassBackdrop = false,
                                monochrome = false,
                                tightContrastShadow = false,
                                modifier = Modifier.clip(CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(primaryColor.copy(alpha = 0.12f))
                                    .border(0.75.dp, primaryColor.copy(alpha = 0.16f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = musicApp?.label,
                                    tint = primaryColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 13.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                color = primaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (subtitleText != null) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    color = secondaryColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        IconButton(
                            onClick = onRewind15,
                            modifier = Modifier.testTag("music_rewind_15_button"),
                        ) {
                            Skip15Icon(
                                isForward = false,
                                tint = controlTint,
                                contentDescription = stringResource(R.string.cd_music_rewind_15),
                            )
                        }

                        IconButton(
                            onClick = onPlayPause,
                            modifier = Modifier.testTag("music_play_pause_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(primaryColor.copy(alpha = 0.14f))
                                    .border(0.75.dp, primaryColor.copy(alpha = 0.20f), CircleShape),
                            ) {
                                Icon(
                                    imageVector = if (playback.isPlaying) {
                                        Icons.Rounded.Pause
                                    } else {
                                        Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = stringResource(R.string.cd_music_play_pause),
                                    tint = primaryColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = onFastForward15,
                            modifier = Modifier.testTag("music_forward_15_button"),
                        ) {
                            Skip15Icon(
                                isForward = true,
                                tint = controlTint,
                                contentDescription = stringResource(R.string.cd_music_forward_15),
                            )
                        }
                    }
                }

                if (hasDuration) {
                    CompactMediaProgressPill(
                        positionMs = displayPositionMs,
                        durationMs = playback.durationMs,
                        isScrubbing = isScrubbing,
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        mutedColor = mutedColor,
                        onScrubStart = { targetMs ->
                            if (!isScrubbing) {
                                isScrubbing = true
                                onScrubbingChanged?.invoke(true)
                            }
                            scrubPositionMs = targetMs
                        },
                        onScrubMove = { targetMs ->
                            scrubPositionMs = targetMs
                        },
                        onScrubFinish = { targetMs ->
                            isScrubbing = false
                            onScrubbingChanged?.invoke(false)
                            onSeekTo(targetMs)
                        },
                        onScrubCancel = {
                            if (isScrubbing) {
                                isScrubbing = false
                                onScrubbingChanged?.invoke(false)
                            }
                        },
                        onBoundsInRootChanged = onScrubberBoundsInRootChanged,
                    )
                }
            }
        }
    }
}

@Composable
private fun Skip15Icon(
    isForward: Boolean,
    tint: Color,
    contentDescription: String,
) {
    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Rounded.Replay,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(25.dp)
                .graphicsLayer {
                    if (isForward) {
                        scaleX = -1f
                    }
                },
        )
        Text(
            text = "15",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 7.5.sp,
                lineHeight = 7.5.sp,
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = tint,
            modifier = Modifier.offset(y = 1.5.dp),
        )
    }
}

@Composable
private fun CompactMediaProgressPill(
    positionMs: Long,
    durationMs: Long,
    isScrubbing: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    mutedColor: Color,
    onScrubStart: (Long) -> Unit,
    onScrubMove: (Long) -> Unit,
    onScrubFinish: (Long) -> Unit,
    onScrubCancel: () -> Unit,
    onBoundsInRootChanged: ((Rect) -> Unit)?,
) {
    val density = LocalDensity.current
    val cdSeekSlider = stringResource(R.string.cd_music_seek_slider)
    val safeDurationMs = durationMs.coerceAtLeast(1L)
    val fraction = (positionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
    val pillShape = RoundedCornerShape(14.dp)

    var outerRootLeftPx by remember { mutableFloatStateOf(0f) }
    var trackRootLeftPx by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    val latestDurationMs by rememberUpdatedState(safeDurationMs)
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubMove by rememberUpdatedState(onScrubMove)
    val latestOnScrubFinish by rememberUpdatedState(onScrubFinish)
    val latestOnScrubCancel by rememberUpdatedState(onScrubCancel)

    val thumbDiameterDp by animateDpAsState(
        targetValue = if (isScrubbing) 13.dp else 10.dp,
        label = "media_scrubber_thumb_size",
    )

    val timeLabel = remember(positionMs, safeDurationMs, secondaryColor, mutedColor) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = secondaryColor,
                    fontWeight = FontWeight.Medium,
                ),
            ) {
                append(formatMediaDuration(positionMs))
            }
            withStyle(
                SpanStyle(
                    color = mutedColor,
                    fontWeight = FontWeight.Normal,
                ),
            ) {
                append(" / ")
                append(formatMediaDuration(safeDurationMs))
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onGloballyPositioned { coords ->
                outerRootLeftPx = coords.positionInRoot().x
                if (onBoundsInRootChanged != null) {
                    val raw = coords.boundsInRoot()
                    val padX = with(density) { 12.dp.toPx() }
                    val minTargetPx = with(density) { 48.dp.toPx() }
                    val extraY = ((minTargetPx - raw.height) / 2f).coerceAtLeast(0f)
                    onBoundsInRootChanged(
                        Rect(
                            left = raw.left - padX,
                            top = raw.top - extraY,
                            right = raw.right + padX,
                            bottom = raw.bottom + extraY,
                        ),
                    )
                }
            }
            .pointerInput(Unit) {
                fun positionForX(x: Float): Long {
                    val effectiveWidth = trackWidthPx
                    val f = if (effectiveWidth > 1f) {
                        val localTrackLeft = trackRootLeftPx - outerRootLeftPx
                        ((x - localTrackLeft) / effectiveWidth).coerceIn(0f, 1f)
                    } else {
                        (x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    }
                    return (f * latestDurationMs).toLong()
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var latestTargetMs = positionForX(down.position.x)
                    latestOnScrubStart(latestTargetMs)
                    var finishedCleanly = false
                    try {
                        var activePointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activePointerId }
                                ?: event.changes.firstOrNull()
                                ?: break
                            activePointerId = change.id
                            if (!change.pressed) {
                                change.consume()
                                finishedCleanly = true
                                break
                            }
                            change.consume()
                            latestTargetMs = positionForX(change.position.x)
                            latestOnScrubMove(latestTargetMs)
                        }
                    } finally {
                        if (finishedCleanly) {
                            latestOnScrubFinish(latestTargetMs)
                        } else {
                            latestOnScrubCancel()
                        }
                    }
                }
            }
            .semantics {
                contentDescription = cdSeekSlider
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = fraction,
                    range = 0f..1f,
                )
                setProgress { targetFraction ->
                    val targetMs = (targetFraction.coerceIn(0f, 1f) * latestDurationMs).toLong()
                    latestOnScrubFinish(targetMs)
                    true
                }
            }
            .testTag("music_progress_slider"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(pillShape)
                .background(primaryColor.copy(alpha = 0.08f), pillShape)
                .border(0.75.dp, primaryColor.copy(alpha = 0.14f), pillShape)
                .padding(horizontal = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .height(20.dp)
                    .onGloballyPositioned { coords ->
                        trackRootLeftPx = coords.positionInRoot().x
                        trackWidthPx = coords.size.width.toFloat()
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.18f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(primaryColor.copy(alpha = 0.86f)),
                    )
                }

                val thumbDiameterPx = with(density) { thumbDiameterDp.toPx() }
                val travelPx = (trackWidthPx - thumbDiameterPx).coerceAtLeast(0f)
                val thumbOffsetX = (fraction * travelPx).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x = thumbOffsetX, y = 0) }
                        .size(thumbDiameterDp)
                        .clip(CircleShape)
                        .background(primaryColor),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
            )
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
