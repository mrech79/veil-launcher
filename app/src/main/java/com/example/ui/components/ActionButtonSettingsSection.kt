package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.SpotifyConnectionState
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.BedtimeSpotifyDefaults
import com.example.model.BedtimeSpotifySwipeSlot
import com.example.model.HomeFolderUi
import com.example.model.RadialFanDefaults
import com.example.model.SpotifySleepPlaylist
import com.example.model.VeilOrbSpecialActions
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperPrimaryColor
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilStepperControl
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.resolveBedtimeSleepTintPalette
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ActionButtonSettingsContent(
    primaryButtonApp: AppItem?,
    doubleTapButtonApp: AppItem? = null,
    secondaryButtonApp: AppItem?,
    swipeLeftButtonApp: AppItem?,
    swipeDownButtonApp: AppItem?,
    swipeRightButtonApp: AppItem?,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    useFilledColorIcons: Boolean,
    actionButtonHorizontalBias: Float,
    actionButtonVerticalBias: Float,
    actionButtonHapticEnabled: Boolean = true,
    miniSearchOrbEnabled: Boolean = true,
    bedtimeSpotifyEnabled: Boolean = true,
    bedtimeSpotifyManualOverrideEnabled: Boolean = false,
    bedtimeSpotifySlots: List<SpotifySleepPlaylist?> = List(BedtimeSpotifyDefaults.SLOT_COUNT) { null },
    defaultSpotifySleepPlaylistId: String? = null,
    bedtimeSpotifyOrbHorizontalBias: Float? = null,
    bedtimeSpotifyOrbVerticalBias: Float? = null,
    spotifyConnectionState: SpotifyConnectionState = SpotifyConnectionState.NOT_AUTHORIZED,
    radialTierSlideDistanceDp: Float = RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
    homeFolders: List<HomeFolderUi>,
    folderPackIcons: Map<String, ImageBitmap>,
    fanFoldersTitle: String,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onPickPrimaryButton: () -> Unit,
    onPickDoubleTapButton: () -> Unit = {},
    onPickSecondaryButton: () -> Unit,
    onPickSwipeLeftButton: () -> Unit,
    onPickSwipeDownButton: () -> Unit,
    onPickSwipeRightButton: () -> Unit,
    onResetActionButtonPosition: () -> Unit,
    onMoveActionButtonOnHome: () -> Unit,
    onSetActionButtonHapticEnabled: (Boolean) -> Unit = {},
    onSetMiniSearchOrbEnabled: (Boolean) -> Unit = {},
    onSetBedtimeSpotifyEnabled: (Boolean) -> Unit = {},
    onSetBedtimeSpotifyManualOverrideEnabled: (Boolean) -> Unit = {},
    onEditBedtimeSpotifySlot: (Int) -> Unit = {},
    onSwapBedtimeSpotifySlots: (Int, Int) -> Unit = { _, _ -> },
    onMoveBedtimeSpotifyOrbOnHome: () -> Unit = {},
    onResetBedtimeSpotifyOrbPosition: () -> Unit = {},
    onAuthorizeSpotify: () -> Unit = {},
    onSetRadialTierSlideDistanceDp: (Float) -> Unit = {},
    onCreateFanFolder: () -> Unit,
    onEditFanFolder: (AppFolder) -> Unit,
    onMoveFolderToDesktop: (String) -> Unit,
    onReorderFanFolders: (List<String>) -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineColor = contentColor.copy(alpha = 0.14f)

    Text(
        text = stringResource(R.string.settings_cross_pad_hint),
        style = MaterialTheme.typography.bodySmall,
        color = mutedColor,
        modifier = Modifier.padding(bottom = 10.dp),
    )

    // Interactive Veil Orb cross-pad layout (UP, LEFT, 1-TAP / 2-TAP, RIGHT, DOWN)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Top: Swipe Up
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            CrossPadActionNode(
                directionLabel = stringResource(R.string.settings_cross_pad_up),
                app = secondaryButtonApp,
                packBitmap = secondaryButtonApp?.let { appPackIcons[it.componentKey] },
                useMonochromeIcons = useMonochromeIcons,
                accentColor = accentColor,
                isCenter = false,
                onClick = onPickSecondaryButton,
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .testTag("setting_secondary_button_app"),
            )
        }

        // Middle Row: Swipe Left | Center 1-Tap & 2-Tap | Swipe Right
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            CrossPadActionNode(
                directionLabel = stringResource(R.string.settings_cross_pad_left),
                app = swipeLeftButtonApp,
                packBitmap = swipeLeftButtonApp?.let { appPackIcons[it.componentKey] },
                useMonochromeIcons = useMonochromeIcons,
                accentColor = accentColor,
                isCenter = false,
                onClick = onPickSwipeLeftButton,
                modifier = Modifier
                    .weight(1f)
                    .testTag("setting_swipe_left_button_app"),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1.12f),
            ) {
                CrossPadActionNode(
                    directionLabel = stringResource(R.string.settings_cross_pad_tap),
                    app = primaryButtonApp,
                    packBitmap = primaryButtonApp?.let { appPackIcons[it.componentKey] },
                    useMonochromeIcons = useMonochromeIcons,
                    accentColor = accentColor,
                    isCenter = true,
                    minHeight = 64.dp,
                    onClick = onPickPrimaryButton,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setting_primary_button_app"),
                )
                CrossPadActionNode(
                    directionLabel = stringResource(R.string.settings_cross_pad_double_tap),
                    app = doubleTapButtonApp,
                    packBitmap = doubleTapButtonApp?.let { appPackIcons[it.componentKey] },
                    useMonochromeIcons = useMonochromeIcons,
                    accentColor = accentColor,
                    isCenter = true,
                    minHeight = 64.dp,
                    onClick = onPickDoubleTapButton,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setting_double_tap_button_app"),
                )
            }

            CrossPadActionNode(
                directionLabel = stringResource(R.string.settings_cross_pad_right),
                app = swipeRightButtonApp,
                packBitmap = swipeRightButtonApp?.let { appPackIcons[it.componentKey] },
                useMonochromeIcons = useMonochromeIcons,
                accentColor = accentColor,
                isCenter = false,
                onClick = onPickSwipeRightButton,
                modifier = Modifier
                    .weight(1f)
                    .testTag("setting_swipe_right_button_app"),
            )
        }

        // Bottom: Swipe Down
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            CrossPadActionNode(
                directionLabel = stringResource(R.string.settings_cross_pad_down),
                app = swipeDownButtonApp,
                packBitmap = swipeDownButtonApp?.let { appPackIcons[it.componentKey] },
                useMonochromeIcons = useMonochromeIcons,
                accentColor = accentColor,
                isCenter = false,
                onClick = onPickSwipeDownButton,
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .testTag("setting_swipe_down_button_app"),
            )
        }
    }

    val isOrbNotificationShortcutAssigned = listOf(
        primaryButtonApp,
        doubleTapButtonApp,
        secondaryButtonApp,
        swipeLeftButtonApp,
        swipeDownButtonApp,
        swipeRightButtonApp,
    ).any { it != null && VeilOrbSpecialActions.isOpenOrbNotificationBoxKey(it.componentKey) }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setting_orb_notifications_shortcut_status"),
    ) {
        Icon(
            imageVector = Icons.Outlined.Notifications,
            contentDescription = null,
            tint = if (isOrbNotificationShortcutAssigned) accentColor else mutedColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(
                if (isOrbNotificationShortcutAssigned) {
                    R.string.settings_orb_notifications_status_on
                } else {
                    R.string.settings_orb_notifications_status_off
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (isOrbNotificationShortcutAssigned) contentColor else mutedColor,
        )
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))

    val isButtonAtDefaultCorner =
        actionButtonHorizontalBias >= 0.995f &&
            actionButtonVerticalBias >= 0.995f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_action_button_position_title),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_action_button_position_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (!isButtonAtDefaultCorner) {
            TextButton(
                onClick = onResetActionButtonPosition,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("setting_action_button_reset_position"),
            ) {
                Text(
                    text = stringResource(R.string.settings_action_button_reset_pos_btn),
                    style = MaterialTheme.typography.labelLarge,
                    color = mutedColor,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        VeilPillButton(
            onClick = onMoveActionButtonOnHome,
            selected = true,
            tier = VeilSurfaceTier.SUBTLE,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("setting_action_button_move_position"),
        ) {
            Icon(
                imageVector = Icons.Outlined.OpenWith,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.settings_action_button_move_btn),
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                maxLines = 1,
            )
        }
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSetActionButtonHapticEnabled(!actionButtonHapticEnabled) }
            .padding(vertical = 4.dp)
            .testTag("setting_action_button_haptic"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_action_button_haptic_title),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_action_button_haptic_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = actionButtonHapticEnabled,
            onCheckedChange = onSetActionButtonHapticEnabled,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag("setting_action_button_haptic_switch"),
        )
    }

    HorizontalDivider(color = hairlineColor.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSetMiniSearchOrbEnabled(!miniSearchOrbEnabled) }
            .padding(vertical = 4.dp)
            .testTag("setting_mini_search_orb"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_mini_search_orb_title),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_mini_search_orb_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = miniSearchOrbEnabled,
            onCheckedChange = onSetMiniSearchOrbEnabled,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag("setting_mini_search_orb_switch"),
        )
    }

    HorizontalDivider(color = hairlineColor.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSetBedtimeSpotifyEnabled(!bedtimeSpotifyEnabled) }
            .padding(vertical = 4.dp)
            .testTag("setting_bedtime_spotify_enabled"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_bedtime_spotify_enabled_title),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_bedtime_spotify_enabled_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = bedtimeSpotifyEnabled,
            onCheckedChange = onSetBedtimeSpotifyEnabled,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag("setting_bedtime_spotify_enabled_switch"),
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                onSetBedtimeSpotifyManualOverrideEnabled(!bedtimeSpotifyManualOverrideEnabled)
            }
            .padding(vertical = 4.dp)
            .testTag("setting_bedtime_spotify_manual_override"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_bedtime_spotify_manual_override_title),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_bedtime_spotify_manual_override_desc),
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = bedtimeSpotifyManualOverrideEnabled,
            onCheckedChange = onSetBedtimeSpotifyManualOverrideEnabled,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag("setting_bedtime_spotify_manual_override_switch"),
        )
    }

    val wallpaperPrimaryColor = LocalWallpaperPrimaryColor.current
    val sleepPalette = remember(wallpaperPrimaryColor) {
        resolveBedtimeSleepTintPalette(wallpaperPrimaryColor)
    }
    val paddedSpotifySlots = remember(bedtimeSpotifySlots) {
        List(BedtimeSpotifyDefaults.SLOT_COUNT) { idx -> bedtimeSpotifySlots.getOrNull(idx) }
    }
    val assignedSpotifyCount = remember(paddedSpotifySlots) {
        paddedSpotifySlots.count { it != null }
    }
    val effectiveDefaultSpotifyId = remember(paddedSpotifySlots, defaultSpotifySleepPlaylistId) {
        defaultSpotifySleepPlaylistId?.takeIf { targetId ->
            paddedSpotifySlots.any { it?.id == targetId }
        } ?: paddedSpotifySlots.firstOrNull { it != null }?.id
    }
    val isSpotifyOrbAtDefaultPos =
        bedtimeSpotifyOrbHorizontalBias == null || bedtimeSpotifyOrbVerticalBias == null

    Spacer(modifier = Modifier.height(10.dp))

    // Spotify orb position (defaults symmetrically opposite the blue Quick Search orb)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .testTag("setting_bedtime_spotify_position_row"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_bedtime_spotify_position_title),
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = if (isSpotifyOrbAtDefaultPos) {
                    stringResource(R.string.settings_bedtime_spotify_position_default_desc)
                } else {
                    stringResource(
                        R.string.settings_bedtime_spotify_position_custom_desc,
                        (bedtimeSpotifyOrbHorizontalBias!!.coerceIn(0f, 1f) * 100f).roundToInt(),
                        (bedtimeSpotifyOrbVerticalBias!!.coerceIn(0f, 1f) * 100f).roundToInt(),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        if (!isSpotifyOrbAtDefaultPos) {
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onResetBedtimeSpotifyOrbPosition,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("setting_bedtime_spotify_reset_position"),
            ) {
                Text(
                    text = stringResource(R.string.settings_action_button_reset_pos_btn),
                    style = MaterialTheme.typography.labelLarge,
                    color = mutedColor,
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        VeilPillButton(
            onClick = onMoveBedtimeSpotifyOrbOnHome,
            selected = true,
            tier = VeilSurfaceTier.SUBTLE,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("setting_bedtime_spotify_move_position"),
        ) {
            Icon(
                imageVector = Icons.Outlined.OpenWith,
                contentDescription = null,
                tint = sleepPalette.iconColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.settings_action_button_move_btn),
                style = MaterialTheme.typography.labelLarge,
                color = sleepPalette.iconColor,
                maxLines = 1,
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 6-slot Bedtime Spotify playlist cross-pad mirroring the orange Veil Orb
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_bedtime_spotify_slots_title),
            style = MaterialTheme.typography.titleSmall,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.settings_bedtime_spotify_slots_desc, assignedSpotifyCount),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Top: Swipe Up (slot index 2)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val upSlot = BedtimeSpotifySwipeSlot.SWIPE_UP
                val upPlaylist = paddedSpotifySlots[upSlot.index]
                CrossPadPlaylistNode(
                    directionLabel = stringResource(bedtimeSpotifySlotLabelRes(upSlot)),
                    playlist = upPlaylist,
                    isDefault = upPlaylist != null && upPlaylist.id == effectiveDefaultSpotifyId,
                    accentColor = sleepPalette.iconColor,
                    isCenter = false,
                    onClick = { onEditBedtimeSpotifySlot(upSlot.index) },
                    modifier = Modifier
                        .fillMaxWidth(0.36f)
                        .testTag("setting_spotify_slot_${upSlot.key}"),
                )
            }

            // Middle: Swipe Left (3) | Center 1-Tap (0) & 2-Tap (1) | Swipe Right (5)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val leftSlot = BedtimeSpotifySwipeSlot.SWIPE_LEFT
                val leftPlaylist = paddedSpotifySlots[leftSlot.index]
                CrossPadPlaylistNode(
                    directionLabel = stringResource(bedtimeSpotifySlotLabelRes(leftSlot)),
                    playlist = leftPlaylist,
                    isDefault = leftPlaylist != null && leftPlaylist.id == effectiveDefaultSpotifyId,
                    accentColor = sleepPalette.iconColor,
                    isCenter = false,
                    onClick = { onEditBedtimeSpotifySlot(leftSlot.index) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("setting_spotify_slot_${leftSlot.key}"),
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1.12f),
                ) {
                    val tapSlot = BedtimeSpotifySwipeSlot.TAP
                    val tapPlaylist = paddedSpotifySlots[tapSlot.index]
                    CrossPadPlaylistNode(
                        directionLabel = stringResource(bedtimeSpotifySlotLabelRes(tapSlot)),
                        playlist = tapPlaylist,
                        isDefault = tapPlaylist != null && tapPlaylist.id == effectiveDefaultSpotifyId,
                        accentColor = sleepPalette.iconColor,
                        isCenter = true,
                        minHeight = 64.dp,
                        onClick = { onEditBedtimeSpotifySlot(tapSlot.index) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_spotify_slot_${tapSlot.key}"),
                    )
                    val doubleTapSlot = BedtimeSpotifySwipeSlot.DOUBLE_TAP
                    val doubleTapPlaylist = paddedSpotifySlots[doubleTapSlot.index]
                    CrossPadPlaylistNode(
                        directionLabel = stringResource(bedtimeSpotifySlotLabelRes(doubleTapSlot)),
                        playlist = doubleTapPlaylist,
                        isDefault = doubleTapPlaylist != null && doubleTapPlaylist.id == effectiveDefaultSpotifyId,
                        accentColor = sleepPalette.iconColor,
                        isCenter = true,
                        minHeight = 64.dp,
                        onClick = { onEditBedtimeSpotifySlot(doubleTapSlot.index) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_spotify_slot_${doubleTapSlot.key}"),
                    )
                }

                val rightSlot = BedtimeSpotifySwipeSlot.SWIPE_RIGHT
                val rightPlaylist = paddedSpotifySlots[rightSlot.index]
                CrossPadPlaylistNode(
                    directionLabel = stringResource(bedtimeSpotifySlotLabelRes(rightSlot)),
                    playlist = rightPlaylist,
                    isDefault = rightPlaylist != null && rightPlaylist.id == effectiveDefaultSpotifyId,
                    accentColor = sleepPalette.iconColor,
                    isCenter = false,
                    onClick = { onEditBedtimeSpotifySlot(rightSlot.index) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("setting_spotify_slot_${rightSlot.key}"),
                )
            }

            // Bottom: Swipe Down (slot index 4)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val downSlot = BedtimeSpotifySwipeSlot.SWIPE_DOWN
                val downPlaylist = paddedSpotifySlots[downSlot.index]
                CrossPadPlaylistNode(
                    directionLabel = stringResource(bedtimeSpotifySlotLabelRes(downSlot)),
                    playlist = downPlaylist,
                    isDefault = downPlaylist != null && downPlaylist.id == effectiveDefaultSpotifyId,
                    accentColor = sleepPalette.iconColor,
                    isCenter = false,
                    onClick = { onEditBedtimeSpotifySlot(downSlot.index) },
                    modifier = Modifier
                        .fillMaxWidth(0.36f)
                        .testTag("setting_spotify_slot_${downSlot.key}"),
                )
            }
        }

        if (assignedSpotifyCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_spotify_slots_reorder_list"),
            ) {
                BedtimeSpotifySwipeSlot.orderedSlots.forEach { slot ->
                    val playlist = paddedSpotifySlots[slot.index] ?: return@forEach
                    val slotLabel = stringResource(bedtimeSpotifySlotLabelRes(slot))
                    val isDefault = playlist.id == effectiveDefaultSpotifyId
                    val canMoveUp = slot.index > 0
                    val canMoveDown = slot.index < BedtimeSpotifyDefaults.SLOT_COUNT - 1
                    VeilCard(
                        tier = VeilSurfaceTier.SUBTLE,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                        contentPadding = PaddingValues(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        onClick = { onEditBedtimeSpotifySlot(slot.index) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_spotify_slot_row_${slot.key}"),
                    ) {
                        val rowContentColor = LocalContentColor.current
                        val rowMutedColor = rowContentColor.copy(alpha = 0.72f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = if (isDefault) Icons.Rounded.Star else Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = sleepPalette.iconColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        R.string.settings_bedtime_spotify_slot_row_label,
                                        slotLabel,
                                        playlist.name,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = rowContentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = playlist.spotifyUri,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rowMutedColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onSwapBedtimeSpotifySlots(slot.index, slot.index - 1) },
                                enabled = canMoveUp,
                                modifier = Modifier.testTag("setting_spotify_slot_move_up_${slot.key}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = stringResource(
                                        R.string.settings_bedtime_spotify_reorder_up_cd,
                                        playlist.name,
                                    ),
                                    tint = if (canMoveUp) sleepPalette.iconColor else rowMutedColor.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onSwapBedtimeSpotifySlots(slot.index, slot.index + 1) },
                                enabled = canMoveDown,
                                modifier = Modifier.testTag("setting_spotify_slot_move_down_${slot.key}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = stringResource(
                                        R.string.settings_bedtime_spotify_reorder_down_cd,
                                        playlist.name,
                                    ),
                                    tint = if (canMoveDown) sleepPalette.iconColor else rowMutedColor.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val isSpotifyConnected = spotifyConnectionState == SpotifyConnectionState.CONNECTED
        val isSpotifyConnecting = spotifyConnectionState == SpotifyConnectionState.CONNECTING
        val spotifyStatusText = when (spotifyConnectionState) {
            SpotifyConnectionState.CONNECTED -> stringResource(R.string.bedtime_spotify_status_connected)
            SpotifyConnectionState.CONNECTING -> stringResource(R.string.bedtime_spotify_status_connecting)
            SpotifyConnectionState.NOT_AUTHORIZED -> stringResource(R.string.bedtime_spotify_status_not_authorized)
        }
        val spotifyStatusColor = when (spotifyConnectionState) {
            SpotifyConnectionState.CONNECTED -> Color(0xFF7BE8A6)
            SpotifyConnectionState.CONNECTING -> sleepPalette.iconColor
            SpotifyConnectionState.NOT_AUTHORIZED -> VeilErrorSoft
        }
        VeilCard(
            tier = VeilSurfaceTier.SUBTLE,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setting_bedtime_spotify_auth_card"),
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
                    ) {
                        if (isSpotifyConnecting) {
                            CircularProgressIndicator(
                                color = spotifyStatusColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(10.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(spotifyStatusColor),
                            )
                        }
                        Text(
                            text = spotifyStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSpotifyConnected || isSpotifyConnecting) spotifyStatusColor else cardContentColor,
                        )
                    }
                }
                VeilPillButton(
                    onClick = onAuthorizeSpotify,
                    enabled = !isSpotifyConnecting,
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setting_bedtime_spotify_authorize_button"),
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
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))

    val clampedTierSlideDp = radialTierSlideDistanceDp.coerceIn(
        RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP,
        RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP,
    )
    val displayTierSlideDpInt = clampedTierSlideDp.roundToInt()
    val isTierSlideDefault =
        abs(clampedTierSlideDp - RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP) < 0.5f

    VeilCard(
        tier = VeilSurfaceTier.SUBTLE,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setting_radial_tier_slide_distance_card"),
    ) {
        val cardContentColor = LocalContentColor.current
        val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_radial_tier_slide_distance_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = cardContentColor,
                    )
                    Text(
                        text = stringResource(R.string.settings_radial_tier_slide_distance_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = cardMutedColor,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!isTierSlideDefault) {
                        TextButton(
                            onClick = {
                                onSetRadialTierSlideDistanceDp(RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setting_radial_tier_slide_distance_reset"),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_radial_tier_slide_distance_reset),
                                style = MaterialTheme.typography.labelMedium,
                                color = cardMutedColor,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.settings_radial_tier_slide_distance_value,
                                displayTierSlideDpInt,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                            ),
                            color = accentColor,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("setting_radial_tier_slide_distance_value"),
                        )
                    }
                }
            }

            val minSlideDp = RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP.roundToInt()
            val maxSlideDp = RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP.roundToInt()
            val slideTitle = stringResource(R.string.settings_radial_tier_slide_distance_title)
            VeilStepperControl(
                valueLabel = stringResource(
                    R.string.settings_radial_tier_slide_distance_value,
                    displayTierSlideDpInt,
                ),
                onDecrement = {
                    val next = (displayTierSlideDpInt - 2).coerceIn(minSlideDp, maxSlideDp).toFloat()
                    onSetRadialTierSlideDistanceDp(next)
                },
                onIncrement = {
                    val next = (displayTierSlideDpInt + 2).coerceIn(minSlideDp, maxSlideDp).toFloat()
                    onSetRadialTierSlideDistanceDp(next)
                },
                canDecrement = displayTierSlideDpInt > minSlideDp,
                canIncrement = displayTierSlideDpInt < maxSlideDp,
                decrementContentDescription = stringResource(R.string.cd_stepper_decrease, slideTitle),
                incrementContentDescription = stringResource(R.string.cd_stepper_increase, slideTitle),
                accentColor = accentColor,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                decrementTestTag = "setting_radial_tier_slide_distance_decrease",
                incrementTestTag = "setting_radial_tier_slide_distance_increase",
                valueTestTag = "setting_radial_tier_slide_distance_stepper_value",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_radial_tier_slide_distance_stepper"),
            )
        }
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))

    val fanFolders = remember(homeFolders) {
        homeFolders.filter { it.folder.showInRadialFan }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fanFoldersTitle,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
            )
            Text(
                text = if (fanFolders.size > 1) {
                    stringResource(R.string.settings_fan_folder_reorder_hint)
                } else {
                    stringResource(R.string.settings_fan_folders_desc)
                },
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        VeilPillButton(
            onClick = onCreateFanFolder,
            selected = true,
            tier = VeilSurfaceTier.SUBTLE,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("setting_fan_folders_new_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.CreateNewFolder,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.settings_fan_folders_new),
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                maxLines = 1,
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (fanFolders.isEmpty()) {
        VeilCard(
            tier = VeilSurfaceTier.SUBTLE,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setting_fan_folders_empty"),
        ) {
            Text(
                text = stringResource(R.string.settings_fan_folders_empty),
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
        }
    } else {
        ReorderableFanFoldersList(
            fanFolders = fanFolders,
            folderPackIcons = folderPackIcons,
            useFilledColorIcons = useFilledColorIcons,
            accentColor = accentColor,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            onEditFanFolder = onEditFanFolder,
            onMoveFolderToDesktop = onMoveFolderToDesktop,
            onReorderFanFolders = onReorderFanFolders,
        )
    }
}

internal fun computeDragReorderTargetIndex(
    fromIndex: Int,
    dragOffsetY: Float,
    itemHeightsPx: List<Float>,
    spacingPx: Float,
): Int {
    if (itemHeightsPx.size <= 1 || fromIndex !in itemHeightsPx.indices) return fromIndex
    val centers = FloatArray(itemHeightsPx.size)
    var cursor = 0f
    for (i in itemHeightsPx.indices) {
        val h = itemHeightsPx[i].coerceAtLeast(48f)
        centers[i] = cursor + h * 0.5f
        cursor += h + spacingPx
    }
    val draggedCenter = centers[fromIndex] + dragOffsetY
    var target = fromIndex
    while (target < itemHeightsPx.lastIndex) {
        val nextMid = (centers[target] + centers[target + 1]) * 0.5f
        if (draggedCenter >= nextMid) {
            target++
        } else {
            break
        }
    }
    while (target > 0) {
        val prevMid = (centers[target] + centers[target - 1]) * 0.5f
        if (draggedCenter <= prevMid) {
            target--
        } else {
            break
        }
    }
    return target
}

internal fun reorderListMovingIndex(
    ids: List<String>,
    fromIndex: Int,
    toIndex: Int,
): List<String> {
    if (fromIndex !in ids.indices || toIndex !in ids.indices || fromIndex == toIndex) {
        return ids
    }
    val mutable = ids.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable
}

@Composable
private fun ReorderableFanFoldersList(
    fanFolders: List<HomeFolderUi>,
    folderPackIcons: Map<String, ImageBitmap>,
    useFilledColorIcons: Boolean,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onEditFanFolder: (AppFolder) -> Unit,
    onMoveFolderToDesktop: (String) -> Unit,
    onReorderFanFolders: (List<String>) -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val spacingPx = with(density) { 8.dp.toPx() }
    val liftedShadowPx = with(density) { 14.dp.toPx() }

    val latestFolders by rememberUpdatedState(fanFolders)
    val latestOnReorder by rememberUpdatedState(onReorderFanFolders)
    val latestHapticsEnabled by rememberUpdatedState(veilTheme.motion.hapticsEnabled)

    val rowHeightsPx = remember { mutableStateMapOf<String, Float>() }
    var activeDragId by remember { mutableStateOf<String?>(null) }
    var activeFromIndex by remember { mutableIntStateOf(-1) }
    var targetDropIndex by remember { mutableIntStateOf(-1) }
    val dragTranslationY = remember { mutableFloatStateOf(0f) }
    val settlingOffsetY = remember { Animatable(0f) }
    var settlingId by remember { mutableStateOf<String?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setting_fan_folders_list"),
    ) {
        fanFolders.forEachIndexed { index, folderUi ->
            val folder = folderUi.folder
            val packBitmap = folderPackIcons[folder.id]
            val appCountLabel = if (folderUi.apps.size == 1) {
                stringResource(R.string.settings_fan_folders_app_count_one, 1)
            } else {
                stringResource(R.string.settings_fan_folders_app_count_many, folderUi.apps.size)
            }
            val editCd = stringResource(R.string.settings_fan_folder_edit_cd, folder.name)
            val removeCd = stringResource(R.string.settings_fan_folder_remove_cd, folder.name)
            val dragHandleCd = stringResource(R.string.settings_fan_folder_drag_handle_cd, folder.name)

            val isDraggingAny = activeDragId != null
            val isDragged = activeDragId == folder.id
            val isSettling = settlingId == folder.id
            val showDropAbove = isDraggingAny &&
                targetDropIndex == index &&
                targetDropIndex < activeFromIndex
            val showDropBelow = isDraggingAny &&
                targetDropIndex == index &&
                targetDropIndex >= activeFromIndex

            if (showDropAbove) {
                FanFolderDropTargetDivider(accentColor = accentColor)
            }

            val cardScale by animateFloatAsState(
                targetValue = if (isDragged) 1.03f else 1f,
                animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                label = "fan_folder_drag_scale_${folder.id}",
            )
            val cardTilt by animateFloatAsState(
                targetValue = if (isDragged) 1.15f else 0f,
                animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                label = "fan_folder_drag_tilt_${folder.id}",
            )
            val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
            var handleCoords by remember(folder.id) { mutableStateOf<LayoutCoordinates?>(null) }

            VeilCard(
                tier = VeilSurfaceTier.ELEVATED,
                shape = cardShape,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragged) 10f else if (isSettling) 5f else 0f)
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            rowHeightsPx[folder.id] = size.height.toFloat()
                        }
                    }
                    .graphicsLayer {
                        translationY = when {
                            isDragged -> dragTranslationY.floatValue
                            isSettling -> settlingOffsetY.value
                            else -> 0f
                        }
                        scaleX = cardScale
                        scaleY = cardScale
                        rotationZ = cardTilt
                        shadowElevation = if (isDragged) liftedShadowPx else 0f
                    }
                    .then(
                        if (isDragged) {
                            Modifier.border(
                                width = 1.5.dp,
                                color = accentColor.copy(alpha = 0.78f),
                                shape = cardShape,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .testTag("setting_fan_folder_row_${folder.id}"),
            ) {
                val rowContentColor = LocalContentColor.current
                val rowMutedColor = rowContentColor.copy(alpha = 0.72f)
                val rowHairlineColor = rowContentColor.copy(alpha = 0.14f)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditFanFolder(folder) }
                                .semantics { contentDescription = editCd }
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .border(1.dp, accentColor.copy(alpha = 0.32f), CircleShape),
                            ) {
                                if (packBitmap != null) {
                                    Image(
                                        bitmap = packBitmap,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    FolderVectorGlyph(
                                        iconKey = folder.iconKey,
                                        useFilledColor = useFilledColorIcons,
                                        tint = accentColor,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = rowContentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = appCountLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = rowMutedColor,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (fanFolders.size > 1) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .onGloballyPositioned { coords -> handleCoords = coords }
                                    .semantics { contentDescription = dragHandleCd }
                                    .pointerInput(folder.id) {
                                        val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                                        val grabSlopPx = 6f
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var currentLocalPos = down.position
                                            var dragStarted = false
                                            var pointerReleased = false

                                            while (!pointerReleased && !dragStarted) {
                                                val event = withTimeoutOrNull(longPressTimeoutMs) {
                                                    awaitPointerEvent(PointerEventPass.Main)
                                                }
                                                if (event == null) {
                                                    dragStarted = true
                                                    break
                                                }
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null || !change.pressed) {
                                                    pointerReleased = true
                                                    break
                                                }
                                                val deltaY = change.position.y - down.position.y
                                                currentLocalPos = change.position
                                                if (abs(deltaY) >= grabSlopPx) {
                                                    change.consume()
                                                    dragStarted = true
                                                    break
                                                }
                                            }

                                            if (pointerReleased && !dragStarted) return@awaitEachGesture

                                            val currentList = latestFolders
                                            val startIdx = currentList.indexOfFirst { it.folder.id == folder.id }
                                            if (startIdx !in currentList.indices) return@awaitEachGesture

                                            val capturedHeights = currentList.map { item ->
                                                rowHeightsPx[item.folder.id] ?: with(density) { 104.dp.toPx() }
                                            }
                                            if (latestHapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            activeDragId = folder.id
                                            activeFromIndex = startIdx
                                            targetDropIndex = startIdx
                                            dragTranslationY.floatValue = 0f

                                            var lastRootY = handleCoords?.localToRoot(currentLocalPos)?.y
                                                ?: currentLocalPos.y
                                            if (currentLocalPos.y != down.position.y) {
                                                val initialDy = currentLocalPos.y - down.position.y
                                                dragTranslationY.floatValue = initialDy
                                                targetDropIndex = computeDragReorderTargetIndex(
                                                    fromIndex = startIdx,
                                                    dragOffsetY = initialDy,
                                                    itemHeightsPx = capturedHeights,
                                                    spacingPx = spacingPx,
                                                )
                                            }

                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Main)
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null || !change.pressed) break
                                                val rootY = handleCoords?.localToRoot(change.position)?.y
                                                val dy = if (rootY != null) {
                                                    val d = rootY - lastRootY
                                                    lastRootY = rootY
                                                    d
                                                } else {
                                                    change.positionChange().y
                                                }
                                                change.consume()
                                                dragTranslationY.floatValue += dy
                                                val nextTarget = computeDragReorderTargetIndex(
                                                    fromIndex = startIdx,
                                                    dragOffsetY = dragTranslationY.floatValue,
                                                    itemHeightsPx = capturedHeights,
                                                    spacingPx = spacingPx,
                                                )
                                                if (nextTarget != targetDropIndex) {
                                                    targetDropIndex = nextTarget
                                                    if (latestHapticsEnabled) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            }

                                            val finalFrom = activeFromIndex
                                            val finalTo = targetDropIndex
                                            val releaseOffset = dragTranslationY.floatValue
                                            activeDragId = null
                                            activeFromIndex = -1
                                            targetDropIndex = -1
                                            dragTranslationY.floatValue = 0f

                                            if (finalFrom != finalTo && finalTo in currentList.indices) {
                                                val reorderedIds = reorderListMovingIndex(
                                                    ids = currentList.map { it.folder.id },
                                                    fromIndex = finalFrom,
                                                    toIndex = finalTo,
                                                )
                                                latestOnReorder(reorderedIds)
                                                if (latestHapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            } else if (abs(releaseOffset) > 1f) {
                                                settlingId = folder.id
                                                scope.launch {
                                                    settlingOffsetY.snapTo(releaseOffset)
                                                    settlingOffsetY.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
                                                    )
                                                    if (settlingId == folder.id) {
                                                        settlingId = null
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .testTag("setting_fan_folder_drag_handle_${folder.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = null,
                                    tint = if (isDragged) accentColor else rowMutedColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = rowHairlineColor.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                    ) {
                        TextButton(
                            onClick = { onMoveFolderToDesktop(folder.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = removeCd }
                                .testTag("setting_fan_folder_move_desktop_${folder.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_fan_folder_move_to_desktop),
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (showDropBelow) {
                FanFolderDropTargetDivider(accentColor = accentColor)
            }
        }
    }
}

@Composable
private fun FanFolderDropTargetDivider(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("setting_fan_folder_drop_indicator"),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.72f)),
        )
        Text(
            text = stringResource(R.string.settings_fan_folder_drop_here),
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.72f)),
        )
    }
}

@Composable
private fun CrossPadActionNode(
    directionLabel: String,
    app: AppItem?,
    packBitmap: ImageBitmap?,
    useMonochromeIcons: Boolean,
    accentColor: Color,
    isCenter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 74.dp,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val isAssigned = app != null
    val nodeShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    val accentBorderColor = when {
        isAssigned -> accentColor.copy(alpha = 0.62f)
        isCenter -> hairlineStrongColor
        else -> Color.Transparent
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = minHeight)
            .veilSurface(
                tier = if (isCenter || isAssigned) VeilSurfaceTier.ELEVATED else VeilSurfaceTier.SUBTLE,
                shape = nodeShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .then(
                if (isAssigned || isCenter) {
                    Modifier.border(
                        width = if (isCenter) 1.25.dp else 1.dp,
                        color = accentBorderColor,
                        shape = nodeShape,
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (isCenter && isAssigned) {
                    Modifier.background(accentColor.copy(alpha = 0.14f), nodeShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = if (minHeight < 70.dp) 7.dp else 10.dp),
    ) {
        Text(
            text = directionLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (isAssigned || isCenter) accentColor else mutedColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(if (minHeight < 70.dp) 4.dp else 6.dp))
        if (app != null) {
            if (VeilOrbSpecialActions.isQuickSearchKey(app.componentKey)) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(if (minHeight < 70.dp) 20.dp else 24.dp),
                )
            } else if (VeilOrbSpecialActions.isOpenOrbNotificationBoxKey(app.componentKey)) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(if (minHeight < 70.dp) 20.dp else 24.dp),
                )
            } else {
                MonochromeAppIcon(
                    app = app,
                    size = if (minHeight < 70.dp) 22.dp else 24.dp,
                    packBitmap = packBitmap,
                    monochrome = useMonochromeIcons,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(
                imageVector = if (isCenter) Icons.Outlined.TouchApp else Icons.Outlined.Add,
                contentDescription = null,
                tint = mutedColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_button_not_assigned),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CrossPadPlaylistNode(
    directionLabel: String,
    playlist: SpotifySleepPlaylist?,
    isDefault: Boolean,
    accentColor: Color,
    isCenter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 74.dp,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val isAssigned = playlist != null
    val nodeShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    val accentBorderColor = when {
        isAssigned -> accentColor.copy(alpha = 0.62f)
        isCenter -> hairlineStrongColor
        else -> Color.Transparent
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = minHeight)
            .veilSurface(
                tier = if (isCenter || isAssigned) VeilSurfaceTier.ELEVATED else VeilSurfaceTier.SUBTLE,
                shape = nodeShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .then(
                if (isAssigned || isCenter) {
                    Modifier.border(
                        width = if (isCenter) 1.25.dp else 1.dp,
                        color = accentBorderColor,
                        shape = nodeShape,
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (isCenter && isAssigned) {
                    Modifier.background(accentColor.copy(alpha = 0.14f), nodeShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = if (minHeight < 70.dp) 7.dp else 10.dp),
    ) {
        Text(
            text = directionLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (isAssigned || isCenter) accentColor else mutedColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(if (minHeight < 70.dp) 4.dp else 6.dp))
        if (playlist != null) {
            Icon(
                imageVector = if (isDefault) Icons.Rounded.Star else Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(if (minHeight < 70.dp) 18.dp else 22.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        } else {
            Icon(
                imageVector = if (isCenter) Icons.Outlined.TouchApp else Icons.Outlined.Add,
                contentDescription = null,
                tint = mutedColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_bedtime_spotify_slot_empty),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
