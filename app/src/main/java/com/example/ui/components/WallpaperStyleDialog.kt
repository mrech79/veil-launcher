package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.DynamicPreviewWeatherMode
import com.example.model.PendingWallpaperDraft
import com.example.model.SeasonalAtmospherePreset
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalWallpaperConfig
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperSourceKind
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.wallpaper.WallpaperMediaManager
import com.example.wallpaper.WallpaperSpecCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WallpaperStyleDialog(
    visible: Boolean = true,
    homeSpec: WallpaperSlotSpec,
    lockSpec: WallpaperSlotSpec,
    hubState: WallpaperHubState,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    pendingDraft: PendingWallpaperDraft?,
    isVeilLiveWallpaperActive: Boolean,
    isBusy: Boolean,
    onPickPhotoUris: (List<android.net.Uri>) -> Unit,
    onPickVideoUri: (android.net.Uri) -> Unit,
    onSelectBuiltInLandscapes: () -> Unit,
    onApplyBuiltInLandscapeStatic: () -> Unit,
    onAdvanceShuffleNext: () -> Unit,
    onToggleMakeDynamic: (Boolean) -> Unit,
    dynamicWeatherEffectsEnabled: Boolean = true,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit = {},
    onCyclePreviewWeather: () -> Unit,
    onSetDynamicWallpaper: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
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
    var displayPendingDraft by remember { mutableStateOf(pendingDraft) }
    if (visible) {
        displayPendingDraft = pendingDraft
    }
    var selectedTarget by remember(displayPendingDraft) { mutableStateOf(WallpaperTarget.BOTH) }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(50),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickPhotoUris(uris)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickVideoUri(uri)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 190)),
        exit = fadeOut(animationSpec = tween(durationMillis = 170)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(35f),
    ) {
        BackHandler(enabled = visible) {
            if (displayPendingDraft != null) {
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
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
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (displayPendingDraft != null) {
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
                                text = if (displayPendingDraft != null) {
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
                                text = if (displayPendingDraft != null) {
                                    displayPendingDraft?.displayName.orEmpty()
                                } else {
                                    stringResource(R.string.wallpaper_style_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VeilMutedSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (displayPendingDraft == null) {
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

                    Spacer(modifier = Modifier.height(8.dp))

                    val activeDraft = displayPendingDraft
                    if (activeDraft == null) {
                        WallpaperOverviewBody(
                            homeSpec = homeSpec,
                            lockSpec = lockSpec,
                            hubState = hubState,
                            weatherState = weatherState,
                            useFahrenheit = useFahrenheit,
                            isVeilLiveWallpaperActive = isVeilLiveWallpaperActive,
                            isBusy = isBusy,
                            accentColor = accentColor,
                            onUploadPhoto = {
                                multiPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onUploadVideo = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                )
                            },
                            onSelectBuiltInLandscapes = onSelectBuiltInLandscapes,
                            onApplyBuiltInLandscapeStatic = onApplyBuiltInLandscapeStatic,
                            onAdvanceShuffleNext = onAdvanceShuffleNext,
                            onToggleMakeDynamic = onToggleMakeDynamic,
                            dynamicWeatherEffectsEnabled = dynamicWeatherEffectsEnabled,
                            onToggleDynamicWeatherEffects = onToggleDynamicWeatherEffects,
                            onCyclePreviewWeather = onCyclePreviewWeather,
                            onSetDynamicWallpaper = onSetDynamicWallpaper,
                            onRequestWeatherPermission = onRequestWeatherPermission,
                            onOpenSeasonalStudio = onOpenSeasonalStudio,
                            onClearSlot = onClearSlot,
                            onActivateSystemLiveWallpaper = onActivateSystemLiveWallpaper,
                        )
                    } else {
                        WallpaperApplyDraftBody(
                            draft = activeDraft,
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
    hubState: WallpaperHubState,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    isVeilLiveWallpaperActive: Boolean,
    isBusy: Boolean,
    accentColor: Color,
    onUploadPhoto: () -> Unit,
    onUploadVideo: () -> Unit,
    onSelectBuiltInLandscapes: () -> Unit,
    onApplyBuiltInLandscapeStatic: () -> Unit,
    onAdvanceShuffleNext: () -> Unit,
    onToggleMakeDynamic: (Boolean) -> Unit,
    dynamicWeatherEffectsEnabled: Boolean,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit,
    onCyclePreviewWeather: () -> Unit,
    onSetDynamicWallpaper: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenSeasonalStudio: (SeasonalWallpaperConfig?) -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
    onActivateSystemLiveWallpaper: () -> Unit,
) {
    val context = LocalContext.current
    val needsLiveActivation = (
        homeSpec.kind == WallpaperKind.VIDEO ||
            homeSpec.kind == WallpaperKind.SEASONAL_VIDEO ||
            lockSpec.kind == WallpaperKind.VIDEO ||
            lockSpec.kind == WallpaperKind.SEASONAL_VIDEO
        ) && !isVeilLiveWallpaperActive

    val activeLandscape = hubState.activeLandscape()
    var resolvedDynamicImagePath by remember(
        hubState.sourceKind,
        hubState.activePhotoIndex,
        hubState.activeLandscapeIndex,
        hubState.photoPoolPaths,
    ) {
        mutableStateOf<String?>(hubState.activePhotoPath())
    }
    LaunchedEffect(
        hubState.sourceKind,
        hubState.activePhotoIndex,
        hubState.activeLandscapeIndex,
        hubState.photoPoolPaths,
    ) {
        resolvedDynamicImagePath = withContext(Dispatchers.IO) {
            hubState.activeImagePath { item ->
                WallpaperMediaManager.ensureLandscapeAssetFile(context, item)?.absolutePath
            }
        }
    }

    val dynamicPreviewSpec = remember(
        hubState,
        weatherState,
        resolvedDynamicImagePath,
    ) {
        val base = SeasonalWallpaperConfig(
            backgroundPhotoPath = resolvedDynamicImagePath,
            backgroundPhotoName = hubState.activeSourceSummary(),
            fitMode = WallpaperFitMode.COVER,
            dynamicWeatherEnabled = true,
        )
        val resolved = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
            config = base,
            weatherState = weatherState,
            previewOverrideMode = hubState.previewWeatherMode,
        )
        WallpaperSlotSpec(
            kind = WallpaperKind.SEASONAL_VIDEO,
            displayName = hubState.activeSourceSummary(),
            fitMode = WallpaperFitMode.COVER,
            seasonalConfig = resolved,
            updatedAtMs = 1L,
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                onClick = if (homeSpec.kind == WallpaperKind.SEASONAL_VIDEO && !hubState.makeDynamicEnabled) {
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
                onClick = if (lockSpec.kind == WallpaperKind.SEASONAL_VIDEO && !hubState.makeDynamicEnabled) {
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

        // 3-Block Source Selector: Upload Photo (single/multi) | Upload Video | Built-In Landscapes
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            val isPhotosSelected = hubState.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS
            val isVideoSelected = hubState.sourceKind == WallpaperSourceKind.VIDEO
            val isLandscapesSelected = hubState.sourceKind == WallpaperSourceKind.BUILT_IN_LANDSCAPES

            SourceTileCard(
                title = stringResource(R.string.wallpaper_upload_photo),
                subtitle = if (hubState.isMultiPhotoShuffling) {
                    stringResource(
                        R.string.wallpaper_upload_photo_shuffling,
                        hubState.photoPoolPaths.size,
                    )
                } else if (isPhotosSelected && hubState.activePhotoName() != null) {
                    hubState.activePhotoName()
                } else {
                    null
                },
                icon = Icons.Outlined.PhotoLibrary,
                selected = isPhotosSelected,
                accentColor = accentColor,
                enabled = !isBusy,
                badgeText = if (hubState.isMultiPhotoShuffling) {
                    stringResource(R.string.wallpaper_upload_photo_shuffling, hubState.photoPoolPaths.size)
                } else {
                    null
                },
                showNextButton = hubState.isMultiPhotoShuffling,
                onClick = onUploadPhoto,
                onNextClick = onAdvanceShuffleNext,
                nextButtonTestTag = "wallpaper_photo_next_btn",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("wallpaper_upload_photo_btn"),
            )

            SourceTileCard(
                title = stringResource(R.string.wallpaper_upload_video),
                subtitle = null,
                icon = Icons.Outlined.VideoLibrary,
                selected = isVideoSelected,
                accentColor = accentColor,
                enabled = !isBusy,
                onClick = onUploadVideo,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("wallpaper_upload_video_btn"),
            )

            SourceTileCard(
                title = stringResource(R.string.wallpaper_builtin_landscapes),
                subtitle = null,
                icon = Icons.Outlined.Landscape,
                previewDrawableResId = activeLandscape.drawableResId,
                selected = isLandscapesSelected,
                accentColor = accentColor,
                enabled = !isBusy,
                showNextButton = true,
                secondaryActionLabel = if (isLandscapesSelected && !hubState.makeDynamicEnabled) {
                    stringResource(R.string.wallpaper_apply_landscape_cta)
                } else {
                    null
                },
                onSecondaryActionClick = onApplyBuiltInLandscapeStatic,
                onClick = {
                    if (isLandscapesSelected) {
                        onAdvanceShuffleNext()
                    } else {
                        onSelectBuiltInLandscapes()
                    }
                },
                onNextClick = {
                    if (isLandscapesSelected) {
                        onAdvanceShuffleNext()
                    } else {
                        onSelectBuiltInLandscapes()
                    }
                },
                nextButtonTestTag = "wallpaper_landscape_next_btn",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("wallpaper_builtin_landscapes_btn"),
            )
        }

        // Centered Make Dynamic Toggle Button directly beneath the 3 source tiles
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val isDynamic = hubState.makeDynamicEnabled
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isDynamic) accentColor.copy(alpha = 0.22f) else VeilCardGlass,
                border = BorderStroke(
                    width = if (isDynamic) 1.5.dp else 1.dp,
                    color = if (isDynamic) accentColor else VeilHairlineStrong,
                ),
                shadowElevation = if (isDynamic) 8.dp else 0.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = !isBusy) {
                        val nextEnabled = !isDynamic
                        if (nextEnabled && weatherState is WeatherState.NeedsPermission) {
                            onRequestWeatherPermission()
                        }
                        onToggleMakeDynamic(nextEnabled)
                    }
                    .testTag("wallpaper_make_dynamic_btn"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (isDynamic) accentColor else VeilSilver,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.wallpaper_make_dynamic),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isDynamic) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (isDynamic) Color.White else VeilSilver,
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isDynamic) accentColor else VeilMutedSilver.copy(alpha = 0.4f)),
                    )
                }
            }
        }

        // Expanded Make Dynamic Live Weather, Preview Pill & Apply Card
        AnimatedVisibility(
            visible = hubState.makeDynamicEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val activePresetLabel = SeasonalAtmospherePreset.displayName(
                dynamicPreviewSpec.seasonalConfig?.atmospherePreset ?: SeasonalAtmospherePreset.CLEAR_DAY,
            )
            val liveStatusText = when {
                hubState.previewWeatherMode != DynamicPreviewWeatherMode.AUTO ->
                    "Previewing $activePresetLabel • ${hubState.activeSourceSummary()}"
                weatherState is WeatherState.Loaded -> {
                    val tempText = formatCompactDegree(
                        tempC = weatherState.temperatureC,
                        useFahrenheit = useFahrenheit,
                        includeUnit = true,
                    )
                    stringResource(
                        R.string.wallpaper_studio_dynamic_synced,
                        tempText,
                        weatherState.summary,
                        hubState.activeSourceSummary(),
                    )
                }
                weatherState is WeatherState.NeedsPermission ->
                    stringResource(
                        R.string.wallpaper_studio_dynamic_location_needed,
                        hubState.activeSourceSummary(),
                    )
                weatherState is WeatherState.Loading ->
                    stringResource(
                        R.string.wallpaper_studio_dynamic_loading,
                        hubState.activeSourceSummary(),
                    )
                else ->
                    stringResource(
                        R.string.wallpaper_studio_dynamic_unavailable,
                        hubState.activeSourceSummary(),
                    )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeilCardGlass,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallpaper_dynamic_panel"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    // Live mini dynamic preview reflecting active image + atmosphere preset
                    Box(
                        modifier = Modifier
                            .width(74.dp)
                            .aspectRatio(9f / 16f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF05070C))
                            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .testTag("wallpaper_dynamic_live_preview"),
                    ) {
                        WallpaperSpecCanvas(
                            spec = dynamicPreviewSpec,
                            isPlaying = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = liveStatusText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFFE0F2FE),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = weatherState is WeatherState.NeedsPermission) {
                                    onRequestWeatherPermission()
                                }
                                .testTag("wallpaper_dynamic_status_line"),
                        )

                        // Preview Weather Cycle Pill (Auto, Sunny, Cloudy, Rain, Storm, Night)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !isBusy, onClick = onCyclePreviewWeather)
                                .testTag("wallpaper_preview_weather_btn"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.wallpaper_preview_weather_prefix,
                                        DynamicPreviewWeatherMode.label(hubState.previewWeatherMode),
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = VeilSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Button(
                            onClick = onSetDynamicWallpaper,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF06131A),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("wallpaper_set_dynamic_btn"),
                        ) {
                            Text(
                                text = stringResource(R.string.wallpaper_set_dynamic_cta),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Dynamic Weather Effects procedural home overlay toggle
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = VeilCardGlass,
            border = BorderStroke(
                width = 1.dp,
                color = if (dynamicWeatherEffectsEnabled) accentColor.copy(alpha = 0.42f) else VeilHairlineStrong,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = !isBusy) {
                    val next = !dynamicWeatherEffectsEnabled
                    if (next && weatherState is WeatherState.NeedsPermission) {
                        onRequestWeatherPermission()
                    }
                    onToggleDynamicWeatherEffects(next)
                }
                .testTag("wallpaper_dynamic_weather_effects_card"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_dynamic_weather_effects_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = VeilSilver,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_dynamic_weather_effects_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilMutedSilver,
                    )
                }
                Switch(
                    checked = dynamicWeatherEffectsEnabled,
                    onCheckedChange = { next ->
                        if (next && weatherState is WeatherState.NeedsPermission) {
                            onRequestWeatherPermission()
                        }
                        onToggleDynamicWeatherEffects(next)
                    },
                    enabled = !isBusy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF06131A),
                        checkedTrackColor = accentColor,
                        uncheckedThumbColor = VeilMutedSilver,
                        uncheckedTrackColor = Color.Transparent,
                        uncheckedBorderColor = VeilHairlineStrong,
                    ),
                    modifier = Modifier.testTag("wallpaper_dynamic_weather_effects_switch"),
                )
            }
        }

        // Seasonal Video Wallpaper Studio Entry (Enabled in Manual Mode, Locked when Make Dynamic is ON)
        val studioLocked = hubState.makeDynamicEnabled
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(
                width = 1.dp,
                color = if (studioLocked) VeilHairline else accentColor.copy(alpha = 0.42f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (studioLocked) 0.52f else 1f)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = if (studioLocked) {
                            listOf(
                                Color(0xFF141923),
                                Color(0xFF171C28),
                            )
                        } else {
                            listOf(
                                Color(0xFF0E2942),
                                Color(0xFF1A2246),
                                Color(0xFF281944),
                            )
                        },
                    ),
                )
                .clickable(enabled = !isBusy && !studioLocked) { onOpenSeasonalStudio(null) }
                .testTag("wallpaper_open_seasonal_studio_btn"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (studioLocked) {
                                    listOf(Color(0xFF334155), Color(0xFF475569))
                                } else {
                                    listOf(Color(0xFF38BDF8), Color(0xFF6366F1))
                                },
                            ),
                        ),
                ) {
                    Icon(
                        imageVector = if (studioLocked) Icons.Outlined.Lock else Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wallpaper_create_seasonal_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (studioLocked) {
                            stringResource(R.string.wallpaper_create_seasonal_locked_desc)
                        } else {
                            stringResource(R.string.wallpaper_create_seasonal_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VeilSilver.copy(alpha = 0.82f),
                    )
                }
            }
        }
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
            modifier = Modifier.padding(8.dp),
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
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onClear)
                            .padding(4.dp),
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

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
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
private fun SourceTileCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewDrawableResId: Int? = null,
    badgeText: String? = null,
    showNextButton: Boolean = false,
    onNextClick: (() -> Unit)? = null,
    nextButtonTestTag: String? = null,
    secondaryActionLabel: String? = null,
    onSecondaryActionClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) accentColor.copy(alpha = 0.14f) else VeilCardGlass,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else VeilHairlineStrong,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(9.dp),
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = if (selected) 0.24f else 0.14f)),
                    ) {
                        if (previewDrawableResId != null) {
                            Image(
                                painter = painterResource(id = previewDrawableResId),
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }

                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                    ),
                    color = VeilSilver,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badgeText != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.18f),
                        modifier = Modifier.padding(vertical = 2.dp),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                } else if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                        ),
                        color = VeilMutedSilver,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (showNextButton && onNextClick != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, VeilHairlineStrong),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = enabled, onClick = onNextClick)
                            .then(
                                if (nextButtonTestTag != null) Modifier.testTag(nextButtonTestTag) else Modifier,
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.wallpaper_shuffle_next),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = VeilSilver,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.wallpaper_shuffle_next),
                                tint = accentColor,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    if (secondaryActionLabel != null && onSecondaryActionClick != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentColor.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = enabled, onClick = onSecondaryActionClick)
                                .testTag("wallpaper_landscape_apply_btn"),
                        ) {
                            Text(
                                text = secondaryActionLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accentColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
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
