package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PendingWallpaperDraft
import com.example.model.SeasonalWallpaperConfig
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperTarget
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.wallpaper.WallpaperSpecCanvas

@Composable
fun WallpaperStyleDialog(
    homeSpec: WallpaperSlotSpec,
    lockSpec: WallpaperSlotSpec,
    pendingDraft: PendingWallpaperDraft?,
    isVeilLiveWallpaperActive: Boolean,
    isBusy: Boolean,
    onPickPhotoUri: (android.net.Uri) -> Unit,
    onPickVideoUri: (android.net.Uri) -> Unit,
    onOpenSeasonalStudio: (SeasonalWallpaperConfig?) -> Unit,
    onToggleDraftFitMode: () -> Unit,
    onApplyDraft: (WallpaperTarget) -> Unit,
    onDiscardDraft: () -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
    onActivateSystemLiveWallpaper: () -> Unit,
    onOpenSystemWallpaperChooser: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    var selectedTarget by remember(pendingDraft) { mutableStateOf(WallpaperTarget.BOTH) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickPhotoUri(uri)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickVideoUri(uri)
        }
    }

    Dialog(
        onDismissRequest = {
            if (pendingDraft != null) {
                onDiscardDraft()
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler {
            if (pendingDraft != null) {
                onDiscardDraft()
            } else {
                onDismiss()
            }
        }

        Surface(
            color = VeilDarkGlassDeep.copy(alpha = 0.96f),
            contentColor = VeilSilver,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wallpaper_style_dialog"),
        ) {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (pendingDraft != null) {
                            IconButton(
                                onClick = onDiscardDraft,
                                modifier = Modifier.testTag("wallpaper_draft_back"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.picker_done),
                                    tint = VeilSilver,
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Wallpaper,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pendingDraft != null) {
                                    stringResource(R.string.wallpaper_apply_title)
                                } else {
                                    stringResource(R.string.wallpaper_style_title)
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = VeilSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (pendingDraft != null) {
                                    pendingDraft.displayName
                                } else {
                                    stringResource(R.string.wallpaper_style_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VeilMutedSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (pendingDraft == null) {
                            TextButton(
                                onClick = onOpenSystemWallpaperChooser,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("wallpaper_system_picker_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.wallpaper_system_picker_btn),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("wallpaper_style_close_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.picker_done),
                                tint = VeilMutedSilver,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (pendingDraft == null) {
                        WallpaperOverviewBody(
                            homeSpec = homeSpec,
                            lockSpec = lockSpec,
                            isVeilLiveWallpaperActive = isVeilLiveWallpaperActive,
                            isBusy = isBusy,
                            accentColor = accentColor,
                            onUploadPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onUploadVideo = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                )
                            },
                            onOpenSeasonalStudio = onOpenSeasonalStudio,
                            onClearSlot = onClearSlot,
                            onActivateSystemLiveWallpaper = onActivateSystemLiveWallpaper,
                        )
                    } else {
                        WallpaperApplyDraftBody(
                            draft = pendingDraft,
                            selectedTarget = selectedTarget,
                            isBusy = isBusy,
                            accentColor = accentColor,
                            onSelectTarget = { selectedTarget = it },
                            onToggleFitMode = onToggleDraftFitMode,
                            onApply = { onApplyDraft(selectedTarget) },
                            onCancel = onDiscardDraft,
                        )
                    }
                }

                if (isBusy) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = VeilDarkGlassDeep,
                            border = BorderStroke(1.dp, VeilHairlineStrong),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = stringResource(R.string.wallpaper_apply_processing),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VeilSilver,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperOverviewBody(
    homeSpec: WallpaperSlotSpec,
    lockSpec: WallpaperSlotSpec,
    isVeilLiveWallpaperActive: Boolean,
    isBusy: Boolean,
    accentColor: Color,
    onUploadPhoto: () -> Unit,
    onUploadVideo: () -> Unit,
    onOpenSeasonalStudio: (SeasonalWallpaperConfig?) -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
    onActivateSystemLiveWallpaper: () -> Unit,
) {
    val needsLiveActivation = (
        homeSpec.kind == WallpaperKind.VIDEO ||
            homeSpec.kind == WallpaperKind.SEASONAL_VIDEO ||
            lockSpec.kind == WallpaperKind.VIDEO ||
            lockSpec.kind == WallpaperKind.SEASONAL_VIDEO
        ) && !isVeilLiveWallpaperActive

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        if (needsLiveActivation) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.wallpaper_activate_live_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = VeilSilver,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.wallpaper_activate_live_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                        )
                    }
                    Button(
                        onClick = onActivateSystemLiveWallpaper,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF06131A),
                        ),
                        modifier = Modifier.testTag("wallpaper_activate_live_btn"),
                    ) {
                        Text(stringResource(R.string.wallpaper_activate_live_btn))
                    }
                }
            }
        }

        // Dual Home Screen & Lock Screen Previews
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            WallpaperSlotPreviewCard(
                title = stringResource(R.string.wallpaper_home_screen_label),
                icon = Icons.Outlined.Home,
                spec = homeSpec,
                accentColor = accentColor,
                onClick = if (homeSpec.kind == WallpaperKind.SEASONAL_VIDEO) {
                    { onOpenSeasonalStudio(homeSpec.seasonalConfig ?: SeasonalWallpaperConfig()) }
                } else {
                    null
                },
                onClear = { onClearSlot(WallpaperTarget.HOME) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("wallpaper_preview_card_home"),
            )

            WallpaperSlotPreviewCard(
                title = stringResource(R.string.wallpaper_lock_screen_label),
                icon = Icons.Outlined.Lock,
                spec = lockSpec,
                accentColor = accentColor,
                onClick = if (lockSpec.kind == WallpaperKind.SEASONAL_VIDEO) {
                    { onOpenSeasonalStudio(lockSpec.seasonalConfig ?: SeasonalWallpaperConfig()) }
                } else {
                    null
                },
                onClear = { onClearSlot(WallpaperTarget.LOCK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("wallpaper_preview_card_lock"),
            )
        }

        // Upload Photo / Upload Video Row
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MediaUploadActionCard(
                title = stringResource(R.string.wallpaper_upload_photo),
                subtitle = "Crop & scale to screen",
                icon = Icons.Outlined.PhotoLibrary,
                accentColor = accentColor,
                enabled = !isBusy,
                onClick = onUploadPhoto,
                modifier = Modifier
                    .weight(1f)
                    .testTag("wallpaper_upload_photo_btn"),
            )

            MediaUploadActionCard(
                title = stringResource(R.string.wallpaper_upload_video),
                subtitle = "Loop MP4 / gallery clip",
                icon = Icons.Outlined.VideoLibrary,
                accentColor = accentColor,
                enabled = !isBusy,
                onClick = onUploadVideo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("wallpaper_upload_video_btn"),
            )
        }

        // Featured Seasonal Video Wallpaper Studio Entry (Part 2)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF0E2942),
                            Color(0xFF1A2246),
                            Color(0xFF281944),
                        ),
                    ),
                )
                .clickable(enabled = !isBusy) { onOpenSeasonalStudio(null) }
                .testTag("wallpaper_open_seasonal_studio_btn"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF38BDF8), Color(0xFF6366F1)),
                            ),
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wallpaper_create_seasonal_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.wallpaper_create_seasonal_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilSilver.copy(alpha = 0.82f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun WallpaperSlotPreviewCard(
    title: String,
    icon: ImageVector,
    spec: WallpaperSlotSpec,
    accentColor: Color,
    onClick: (() -> Unit)?,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kindLabel = when (spec.kind) {
        WallpaperKind.PHOTO -> stringResource(R.string.wallpaper_kind_photo)
        WallpaperKind.VIDEO -> stringResource(R.string.wallpaper_kind_video)
        WallpaperKind.SEASONAL_VIDEO -> stringResource(R.string.wallpaper_kind_seasonal)
        else -> stringResource(R.string.wallpaper_kind_system)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = VeilCardGlass,
        border = BorderStroke(1.dp, VeilHairlineStrong),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (spec.kind != WallpaperKind.SYSTEM) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.wallpaper_reset_default),
                            tint = VeilMutedSilver,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A0F1B))
                    .border(1.dp, VeilHairline, RoundedCornerShape(14.dp)),
            ) {
                if (spec.kind == WallpaperKind.SYSTEM) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Smartphone,
                            contentDescription = null,
                            tint = VeilMutedSilver,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = stringResource(R.string.wallpaper_kind_system),
                            style = MaterialTheme.typography.labelSmall,
                            color = VeilMutedSilver,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    WallpaperSpecCanvas(
                        spec = spec,
                        isPlaying = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Bottom type badge inside phone frame
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = spec.displayName?.takeIf { it.isNotBlank() } ?: kindLabel,
                style = MaterialTheme.typography.bodySmall,
                color = VeilMutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MediaUploadActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VeilCardGlass,
        border = BorderStroke(1.dp, VeilHairlineStrong),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = VeilSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = VeilMutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WallpaperApplyDraftBody(
    draft: PendingWallpaperDraft,
    selectedTarget: WallpaperTarget,
    isBusy: Boolean,
    accentColor: Color,
    onSelectTarget: (WallpaperTarget) -> Unit,
    onToggleFitMode: () -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
) {
    val previewSpec = remember(draft) {
        WallpaperSlotSpec(
            kind = draft.kind,
            mediaPath = draft.mediaPath,
            displayName = draft.displayName,
            fitMode = draft.fitMode,
            seasonalConfig = draft.seasonalConfig,
            updatedAtMs = 1L,
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // Large Live Preview Card
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .width(190.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF05070C))
                    .border(1.5.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(22.dp)),
            ) {
                WallpaperSpecCanvas(
                    spec = previewSpec,
                    isPlaying = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Metadata + Cover/Contain Toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val details = listOfNotNull(
                draft.formattedDimensions?.let { "Formatted $it" },
                draft.sourceDimensions?.takeIf { draft.formattedDimensions == null },
                draft.durationLabel,
            ).joinToString(" · ").ifBlank { draft.displayName }

            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = VeilMutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            OutlinedButton(
                onClick = onToggleFitMode,
                border = BorderStroke(1.dp, VeilHairlineStrong),
                modifier = Modifier.testTag("wallpaper_draft_fit_toggle"),
            ) {
                Text(
                    text = if (draft.fitMode == WallpaperFitMode.CONTAIN) {
                        stringResource(R.string.wallpaper_fit_contain)
                    } else {
                        stringResource(R.string.wallpaper_fit_cover)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = VeilSilver,
                )
            }
        }

        // Target Options: Home / Lock Screen / Home & Lock Screen
        WallpaperTargetOptionRow(
            title = stringResource(R.string.wallpaper_home_screen_label),
            subtitle = "Applies only to Home Screen; keeps your Lock Screen separate",
            icon = Icons.Outlined.Home,
            selected = selectedTarget == WallpaperTarget.HOME,
            accentColor = accentColor,
            onClick = { onSelectTarget(WallpaperTarget.HOME) },
            testTag = "wallpaper_target_home",
        )

        WallpaperTargetOptionRow(
            title = stringResource(R.string.wallpaper_lock_screen_label),
            subtitle = "Applies only to Lock Screen; keeps your Home Screen separate",
            icon = Icons.Outlined.Lock,
            selected = selectedTarget == WallpaperTarget.LOCK,
            accentColor = accentColor,
            onClick = { onSelectTarget(WallpaperTarget.LOCK) },
            testTag = "wallpaper_target_lock",
        )

        WallpaperTargetOptionRow(
            title = stringResource(R.string.wallpaper_both_screens_label),
            subtitle = "Applies to both Home and Lock Screen together",
            icon = Icons.Outlined.Wallpaper,
            selected = selectedTarget == WallpaperTarget.BOTH,
            accentColor = accentColor,
            onClick = { onSelectTarget(WallpaperTarget.BOTH) },
            testTag = "wallpaper_target_both",
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !isBusy,
                border = BorderStroke(1.dp, VeilHairlineStrong),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Text(stringResource(android.R.string.cancel), color = VeilSilver)
            }

            Button(
                onClick = onApply,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color(0xFF06131A),
                ),
                modifier = Modifier
                    .weight(1.6f)
                    .height(50.dp)
                    .testTag("wallpaper_apply_confirm_btn"),
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_apply_cta),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun WallpaperTargetOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accentColor.copy(alpha = 0.14f) else VeilCardGlass,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accentColor else VeilHairline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else VeilMutedSilver,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = VeilSilver,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = VeilMutedSilver,
                )
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) accentColor else VeilMutedSilver,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
