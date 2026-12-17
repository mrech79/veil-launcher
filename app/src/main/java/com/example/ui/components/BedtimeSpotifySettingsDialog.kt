package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.SpotifyConnectionState
import com.example.model.BedtimeSpotifyDefaults
import com.example.model.SpotifySleepPlaylist
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveBedtimeSleepTintPalette

/**
 * Settings dialog for managing up to 4 Bedtime Spotify playlists:
 * add a playlist (auto-converting share URLs to `spotify:playlist:<id>`), set Default for quick
 * tap, or remove playlists.
 */
@Composable
fun BedtimeSpotifySettingsDialog(
    playlists: List<SpotifySleepPlaylist>,
    defaultPlaylistId: String?,
    spotifyConnectionState: SpotifyConnectionState = SpotifyConnectionState.NOT_AUTHORIZED,
    onAuthorizeSpotify: () -> Unit = {},
    onAddPlaylist: (name: String, urlOrUri: String, setAsDefault: Boolean) -> Unit,
    onSetDefaultPlaylist: (String) -> Unit,
    onRemovePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val sleepPalette = remember(wallpaperPrimaryColor) {
        resolveBedtimeSleepTintPalette(wallpaperPrimaryColor)
    }

    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var showValidationError by remember { mutableStateOf(false) }

    val parsedUri = remember(urlInput) {
        BedtimeSpotifyDefaults.parsePlaylistUri(urlInput)
    }
    val canAddMore = playlists.size < BedtimeSpotifyDefaults.MAX_PLAYLISTS
    val hasValidName = nameInput.trim().isNotEmpty()
    val effectiveDefaultId = defaultPlaylistId?.takeIf { defId ->
        playlists.any { it.id == defId }
    } ?: playlists.firstOrNull()?.id

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = VeilDarkGlassDeep,
            border = BorderStroke(1.dp, VeilHairlineStrong),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("bedtime_spotify_settings_dialog"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = sleepPalette.containerFillColor,
                        border = BorderStroke(1.dp, sleepPalette.ringBorderColor),
                        modifier = Modifier.size(42.dp),
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            BedtimeSleepMoonMusicIcon(
                                tint = sleepPalette.iconColor,
                                size = 22.dp,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_settings_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = VeilSilver,
                        )
                        Text(
                            text = stringResource(R.string.bedtime_spotify_settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sleepPalette.containerFillColor,
                        border = BorderStroke(0.75.dp, sleepPalette.ringBorderColor),
                    ) {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_saved_count, playlists.size),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = sleepPalette.iconColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                HorizontalDivider(color = VeilHairline)

                if (playlists.isEmpty()) {
                    Text(
                        text = stringResource(R.string.bedtime_spotify_empty_list),
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilMutedSilver,
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .testTag("bedtime_spotify_empty_state"),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEachIndexed { index, playlist ->
                            val isDefault = playlist.id == effectiveDefaultId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VeilCardGlass,
                                border = BorderStroke(
                                    width = if (isDefault) 1.1.dp else 0.75.dp,
                                    color = if (isDefault) sleepPalette.activeRingColor else VeilHairline,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onSetDefaultPlaylist(playlist.id) }
                                    .testTag("bedtime_spotify_playlist_row_$index"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                ) {
                                    IconButton(
                                        onClick = { onSetDefaultPlaylist(playlist.id) },
                                        modifier = Modifier.testTag("bedtime_spotify_set_default_$index"),
                                    ) {
                                        Icon(
                                            imageVector = if (isDefault) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                            contentDescription = stringResource(
                                                R.string.bedtime_spotify_set_default_cd,
                                                playlist.name,
                                            ),
                                            tint = if (isDefault) sleepPalette.iconColor else VeilMutedSilver,
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 4.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = playlist.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = VeilSilver,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isDefault) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = sleepPalette.iconColor.copy(alpha = 0.18f),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.bedtime_spotify_default_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = sleepPalette.iconColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = playlist.spotifyUri,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeilMutedSilver,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemovePlaylist(playlist.id) },
                                        modifier = Modifier.testTag("bedtime_spotify_remove_$index"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(
                                                R.string.bedtime_spotify_remove_cd,
                                                playlist.name,
                                            ),
                                            tint = VeilErrorSoft,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = VeilHairline)

                if (canAddMore) {
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = sleepPalette.iconColor,
                        unfocusedBorderColor = VeilHairlineStrong,
                        focusedLabelColor = sleepPalette.iconColor,
                        unfocusedLabelColor = VeilMutedSilver,
                        focusedTextColor = VeilSilver,
                        unfocusedTextColor = VeilSilver,
                        cursorColor = sleepPalette.iconColor,
                    )

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            showValidationError = false
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.bedtime_spotify_name_label)) },
                        placeholder = {
                            Text(
                                stringResource(R.string.bedtime_spotify_name_placeholder),
                                color = VeilMutedSilver.copy(alpha = 0.65f),
                            )
                        },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bedtime_spotify_name_input"),
                    )

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            showValidationError = false
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.bedtime_spotify_url_label)) },
                        placeholder = {
                            Text(
                                stringResource(R.string.bedtime_spotify_url_placeholder),
                                color = VeilMutedSilver.copy(alpha = 0.65f),
                            )
                        },
                        isError = showValidationError && parsedUri == null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bedtime_spotify_url_input"),
                    )

                    when {
                        parsedUri != null -> {
                            Text(
                                text = stringResource(R.string.bedtime_spotify_converted_preview, parsedUri),
                                style = MaterialTheme.typography.labelSmall,
                                color = sleepPalette.iconColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        showValidationError -> {
                            Text(
                                text = stringResource(R.string.bedtime_spotify_invalid_url),
                                style = MaterialTheme.typography.labelSmall,
                                color = VeilErrorSoft,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanUri = BedtimeSpotifyDefaults.parsePlaylistUri(urlInput)
                            val cleanName = nameInput.trim()
                            if (cleanUri != null && cleanName.isNotEmpty()) {
                                onAddPlaylist(cleanName, cleanUri, playlists.isEmpty())
                                nameInput = ""
                                urlInput = ""
                                showValidationError = false
                            } else {
                                showValidationError = true
                            }
                        },
                        enabled = hasValidName && urlInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = sleepPalette.iconColor,
                            contentColor = Color(0xFF0C1219),
                            disabledContainerColor = sleepPalette.iconColor.copy(alpha = 0.28f),
                            disabledContentColor = Color(0xFF0C1219).copy(alpha = 0.55f),
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("bedtime_spotify_add_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_add_button),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.bedtime_spotify_max_reached),
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilMutedSilver,
                        modifier = Modifier.testTag("bedtime_spotify_max_reached_text"),
                    )
                }

                HorizontalDivider(color = VeilHairline)

                val isConnected = spotifyConnectionState == SpotifyConnectionState.CONNECTED
                val isConnecting = spotifyConnectionState == SpotifyConnectionState.CONNECTING
                val statusText = when (spotifyConnectionState) {
                    SpotifyConnectionState.CONNECTED ->
                        stringResource(R.string.bedtime_spotify_status_connected)
                    SpotifyConnectionState.CONNECTING ->
                        stringResource(R.string.bedtime_spotify_status_connecting)
                    SpotifyConnectionState.NOT_AUTHORIZED ->
                        stringResource(R.string.bedtime_spotify_status_not_authorized)
                }
                val statusColor = when (spotifyConnectionState) {
                    SpotifyConnectionState.CONNECTED -> Color(0xFF7BE8A6)
                    SpotifyConnectionState.CONNECTING -> sleepPalette.iconColor
                    SpotifyConnectionState.NOT_AUTHORIZED -> VeilErrorSoft
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VeilCardGlass,
                    border = BorderStroke(0.75.dp, VeilHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.bedtime_spotify_auth_label),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = VeilMutedSilver,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("bedtime_spotify_connection_status"),
                            ) {
                                if (isConnecting) {
                                    CircularProgressIndicator(
                                        color = statusColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(10.dp),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(statusColor),
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isConnected || isConnecting) statusColor else VeilSilver,
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onAuthorizeSpotify()
                            },
                            enabled = !isConnecting,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = sleepPalette.ringBorderColor,
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = sleepPalette.iconColor,
                                disabledContentColor = sleepPalette.iconColor.copy(alpha = 0.55f),
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("bedtime_spotify_authorize_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.bedtime_spotify_authorize_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bedtime_spotify_settings_done"),
                    ) {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_settings_done),
                            color = sleepPalette.iconColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
