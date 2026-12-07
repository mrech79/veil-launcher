package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.MusicPlaybackState
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver

@Composable
fun HomeMusicPlayerCard(
    playback: MusicPlaybackState,
    musicApp: AppItem?,
    onOpenMusicApp: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = LocalVeilAccent.current
    val canOpenPlayer = musicApp != null || !playback.activePackageName.isNullOrBlank()
    val statusFallback = if (playback.isPlaying) {
        stringResource(R.string.music_now_playing)
    } else {
        stringResource(R.string.music_paused)
    }
    val subtitleText = when {
        !playback.mediaTitle.isNullOrBlank() && !playback.mediaArtist.isNullOrBlank() ->
            "${playback.mediaTitle} · ${playback.mediaArtist}"
        !playback.mediaTitle.isNullOrBlank() -> playback.mediaTitle
        else -> statusFallback
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VeilCardGlass,
        border = BorderStroke(1.dp, VeilHairlineStrong),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_music_player_card"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    MonochromeAppIcon(app = musicApp, size = 32.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = musicApp?.label ?: stringResource(R.string.music_now_playing),
                        style = MaterialTheme.typography.titleMedium,
                        color = VeilSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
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
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("music_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_music_prev),
                        tint = VeilMutedSilver,
                    )
                }

                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .testTag("music_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = stringResource(R.string.cd_music_play_pause),
                        tint = accentColor,
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("music_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_music_next),
                        tint = VeilMutedSilver,
                    )
                }
            }
        }
    }
}
