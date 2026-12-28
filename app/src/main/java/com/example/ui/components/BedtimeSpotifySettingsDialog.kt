package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SpotifyConnectionState
import com.example.model.BedtimeSpotifyDefaults
import com.example.model.BedtimeSpotifySwipeSlot
import com.example.model.SpotifySleepPlaylist
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.resolveBedtimeSleepTintPalette
import com.example.ui.theme.veilFocusGuard

internal fun bedtimeSpotifySlotLabelRes(slot: BedtimeSpotifySwipeSlot): Int = when (slot) {
    BedtimeSpotifySwipeSlot.TAP -> R.string.settings_cross_pad_tap
    BedtimeSpotifySwipeSlot.DOUBLE_TAP -> R.string.settings_cross_pad_double_tap
    BedtimeSpotifySwipeSlot.SWIPE_UP -> R.string.settings_cross_pad_up
    BedtimeSpotifySwipeSlot.SWIPE_LEFT -> R.string.settings_cross_pad_left
    BedtimeSpotifySwipeSlot.SWIPE_DOWN -> R.string.settings_cross_pad_down
    BedtimeSpotifySwipeSlot.SWIPE_RIGHT -> R.string.settings_cross_pad_right
}

/**
 * Crescent moon + musical note sleep icon tinted cleanly with the adaptive Bedtime color.
 */
@Composable
fun BedtimeSleepMoonMusicIcon(
    tint: Color,
    size: Dp = 26.dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(size * 0.88f)
                .align(Alignment.CenterStart),
        )
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(size * 0.50f)
                .align(Alignment.TopEnd)
                .offset(x = 1.dp, y = (-1).dp),
        )
    }
}

/**
 * Settings dialog for managing up to 6 Bedtime Spotify playlists:
 * add a playlist (auto-converting share URLs to `spotify:<type>:<id>`), set Default for quick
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

    val normalizedUri = remember(urlInput) {
        BedtimeSpotifyDefaults.normalizeSpotifyUri(urlInput).takeIf { it.isNotEmpty() }
    }
    val canAddMore = playlists.size < BedtimeSpotifyDefaults.MAX_PLAYLISTS
    val hasValidName = nameInput.trim().isNotEmpty()
    val effectiveDefaultId = defaultPlaylistId?.takeIf { defId ->
        playlists.any { it.id == defId }
    } ?: playlists.firstOrNull()?.id

    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("bedtime_spotify_settings_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val hairlineColor = contentColor.copy(alpha = 0.14f)
        val hairlineStrongColor = contentColor.copy(alpha = 0.26f)

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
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
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.bedtime_spotify_settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = sleepPalette.containerFillColor,
                    border = BorderStroke(0.75.dp, sleepPalette.ringBorderColor),
                ) {
                    Text(
                        text = stringResource(R.string.bedtime_spotify_saved_count, playlists.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = sleepPalette.iconColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            HorizontalDivider(color = hairlineColor)

            if (playlists.isEmpty()) {
                Text(
                    text = stringResource(R.string.bedtime_spotify_empty_list),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag("bedtime_spotify_empty_state"),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEachIndexed { index, playlist ->
                        val isDefault = playlist.id == effectiveDefaultId
                        val rowShape = RoundedCornerShape(14.dp)
                        VeilCard(
                            tier = VeilSurfaceTier.ELEVATED,
                            shape = rowShape,
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isNightActive,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            onClick = { onSetDefaultPlaylist(playlist.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isDefault) {
                                        Modifier.border(1.1.dp, sleepPalette.activeRingColor, rowShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("bedtime_spotify_playlist_row_$index"),
                        ) {
                            val cardContentColor = LocalContentColor.current
                            val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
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
                                        tint = if (isDefault) sleepPalette.iconColor else cardMutedColor,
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
                                            ),
                                            color = cardContentColor,
                                            softWrap = true,
                                            maxLines = 2,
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
                                        color = cardMutedColor,
                                        softWrap = true,
                                        maxLines = 2,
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

            HorizontalDivider(color = hairlineColor)

            if (canAddMore) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = sleepPalette.iconColor,
                    unfocusedBorderColor = hairlineStrongColor,
                    focusedLabelColor = sleepPalette.iconColor,
                    unfocusedLabelColor = mutedColor,
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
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
                            color = mutedColor.copy(alpha = 0.65f),
                        )
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .veilFocusGuard(scrollKey = nameInput)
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
                            color = mutedColor.copy(alpha = 0.65f),
                        )
                    },
                    isError = showValidationError && normalizedUri == null,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .veilFocusGuard(
                            extraBottomClearance = 28.dp,
                            scrollKey = urlInput,
                        )
                        .testTag("bedtime_spotify_url_input"),
                )

                when {
                    normalizedUri != null -> {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_converted_preview, normalizedUri),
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

                VeilPillButton(
                    onClick = {
                        val cleanUri = BedtimeSpotifyDefaults.normalizeSpotifyUri(urlInput)
                        val cleanName = nameInput.trim()
                        if (cleanUri.isNotEmpty() && cleanName.isNotEmpty()) {
                            onAddPlaylist(cleanName, cleanUri, playlists.isEmpty())
                            nameInput = ""
                            urlInput = ""
                            showValidationError = false
                        } else {
                            showValidationError = true
                        }
                    },
                    enabled = hasValidName && urlInput.isNotBlank(),
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bedtime_spotify_add_button"),
                ) {
                    Text(
                        text = stringResource(R.string.bedtime_spotify_add_button),
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.bedtime_spotify_max_reached),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                    modifier = Modifier.testTag("bedtime_spotify_max_reached_text"),
                )
            }

            HorizontalDivider(color = hairlineColor)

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

            VeilCard(
                tier = VeilSurfaceTier.ELEVATED,
                shape = RoundedCornerShape(14.dp),
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val cardContentColor = LocalContentColor.current
                val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_auth_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = cardMutedColor,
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
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isConnected || isConnecting) statusColor else cardContentColor,
                            )
                        }
                    }

                    VeilPillButton(
                        onClick = {
                            onDismiss()
                            onAuthorizeSpotify()
                        },
                        enabled = !isConnecting,
                        tier = VeilSurfaceTier.SUBTLE,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bedtime_spotify_authorize_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.bedtime_spotify_authorize_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = sleepPalette.iconColor,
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
                    )
                }
            }
        }
    }
}

/**
 * Slot editor dialog for one of the 6 Bedtime Spotify Orb directional slots.
 * Mirrors the Veil Orb cross-pad slot UX, letting the user add, edit, set as default,
 * swap/reorder to another slot, or clear the slot.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BedtimeSpotifySlotEditorDialog(
    slotIndex: Int,
    existingPlaylist: SpotifySleepPlaylist?,
    allSlots: List<SpotifySleepPlaylist?>,
    isDefault: Boolean,
    onSave: (name: String, urlOrUri: String, setAsDefault: Boolean, targetSlotIndex: Int) -> Unit,
    onClear: (slotIndex: Int) -> Unit,
    onSwapSlot: (fromSlotIndex: Int, toSlotIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val slot = BedtimeSpotifySwipeSlot.fromIndex(slotIndex) ?: BedtimeSpotifySwipeSlot.TAP
    val slotLabel = stringResource(bedtimeSpotifySlotLabelRes(slot))

    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val sleepPalette = remember(wallpaperPrimaryColor) {
        resolveBedtimeSleepTintPalette(wallpaperPrimaryColor)
    }
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive

    var nameInput by remember(slotIndex, existingPlaylist?.id) {
        mutableStateOf(existingPlaylist?.name.orEmpty())
    }
    var urlInput by remember(slotIndex, existingPlaylist?.id) {
        mutableStateOf(existingPlaylist?.spotifyUri.orEmpty())
    }
    var setAsDefault by remember(slotIndex, existingPlaylist?.id, isDefault) {
        mutableStateOf(isDefault || allSlots.none { it != null })
    }
    var showValidationError by remember { mutableStateOf(false) }

    val normalizedUri = remember(urlInput) {
        BedtimeSpotifyDefaults.normalizeSpotifyUri(urlInput).takeIf { it.isNotEmpty() }
    }
    val hasValidName = nameInput.trim().isNotEmpty()

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("bedtime_spotify_slot_editor_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val hairlineColor = contentColor.copy(alpha = 0.14f)
        val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = sleepPalette.iconColor,
            unfocusedBorderColor = hairlineStrongColor,
            focusedLabelColor = sleepPalette.iconColor,
            unfocusedLabelColor = mutedColor,
            focusedTextColor = contentColor,
            unfocusedTextColor = contentColor,
            cursorColor = sleepPalette.iconColor,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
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
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        BedtimeSleepMoonMusicIcon(
                            tint = sleepPalette.iconColor,
                            size = 20.dp,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_bedtime_spotify_slot_editor_title, slotLabel),
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.bedtime_spotify_settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
            }

            HorizontalDivider(color = hairlineColor)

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
                        color = mutedColor.copy(alpha = 0.65f),
                    )
                },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .veilFocusGuard(scrollKey = nameInput)
                    .testTag("bedtime_spotify_slot_name_input"),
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
                        color = mutedColor.copy(alpha = 0.65f),
                    )
                },
                isError = showValidationError && normalizedUri == null,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .veilFocusGuard(
                        extraBottomClearance = 28.dp,
                        scrollKey = urlInput,
                    )
                    .testTag("bedtime_spotify_slot_url_input"),
            )

            when {
                normalizedUri != null -> {
                    Text(
                        text = stringResource(R.string.bedtime_spotify_converted_preview, normalizedUri),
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("bedtime_spotify_slot_default_row"),
            ) {
                Text(
                    text = stringResource(R.string.settings_bedtime_spotify_slot_set_default),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                VeilSwitch(
                    checked = setAsDefault,
                    onCheckedChange = { setAsDefault = it },
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier.testTag("bedtime_spotify_slot_default_switch"),
                )
            }

            if (existingPlaylist != null) {
                HorizontalDivider(color = hairlineColor)
                Text(
                    text = stringResource(R.string.settings_bedtime_spotify_slot_move_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedColor,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BedtimeSpotifySwipeSlot.orderedSlots.forEach { targetSlot ->
                        val isCurrent = targetSlot.index == slot.index
                        val targetLabel = stringResource(bedtimeSpotifySlotLabelRes(targetSlot))
                        VeilPillButton(
                            onClick = {
                                if (!isCurrent) {
                                    onSwapSlot(slot.index, targetSlot.index)
                                    onDismiss()
                                }
                            },
                            enabled = !isCurrent,
                            selected = isCurrent,
                            tier = VeilSurfaceTier.SUBTLE,
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isNightActive,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("bedtime_spotify_slot_move_to_${targetSlot.key}"),
                        ) {
                            Text(
                                text = targetLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCurrent) sleepPalette.iconColor else contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = hairlineColor)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (existingPlaylist != null) {
                    TextButton(
                        onClick = {
                            onClear(slot.index)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bedtime_spotify_slot_clear_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_bedtime_spotify_slot_clear),
                            color = VeilErrorSoft,
                        )
                    }
                } else {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bedtime_spotify_slot_cancel_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.picker_cancel),
                            color = mutedColor,
                        )
                    }
                }

                VeilPillButton(
                    onClick = {
                        val cleanUri = BedtimeSpotifyDefaults.normalizeSpotifyUri(urlInput)
                        val cleanName = nameInput.trim()
                        if (cleanUri.isNotEmpty() && cleanName.isNotEmpty()) {
                            onSave(cleanName, cleanUri, setAsDefault, slot.index)
                            onDismiss()
                        } else {
                            showValidationError = true
                        }
                    },
                    enabled = hasValidName && urlInput.isNotBlank(),
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("bedtime_spotify_slot_save_button"),
                ) {
                    Text(
                        text = stringResource(R.string.settings_bedtime_spotify_slot_save),
                        color = sleepPalette.iconColor,
                    )
                }
            }
        }
    }
}
