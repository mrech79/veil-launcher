package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.PendingWallpaperDraft
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilThemeSpec
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.wallpaper.WallpaperSpecCanvas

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
    onAppendPhotoUris: (List<android.net.Uri>) -> Unit = onPickPhotoUris,
    onSelectSavedPhotos: () -> Unit = {},
    onSelectPhotoFromCollection: (Int) -> Unit = {},
    onRemovePhotoFromCollection: (Int) -> Unit = {},
    onShufflePhotos: () -> Unit = {},
    onClearSavedPhotos: () -> Unit = {},
    onPickVideoUri: (android.net.Uri) -> Unit = {},
    onPickVideoUris: (List<android.net.Uri>) -> Unit = { uris -> uris.firstOrNull()?.let(onPickVideoUri) },
    onAppendVideoUris: (List<android.net.Uri>) -> Unit = onPickVideoUris,
    onSelectSavedVideos: () -> Unit = {},
    onSelectVideoFromCollection: (Int) -> Unit = {},
    onRemoveVideoFromCollection: (Int) -> Unit = {},
    onShuffleVideos: () -> Unit = {},
    onClearSavedVideos: () -> Unit = {},
    onPickDirectSlotMedia: (WallpaperTarget, android.net.Uri) -> Unit = { _, _ -> },
    onSetPhotoShuffleTarget: (WallpaperTarget) -> Unit = {},
    onSetVideoShuffleTarget: (WallpaperTarget) -> Unit = {},
    onSetDayNightSplitPercent: (Int) -> Unit = {},
    onSetTwilightOffsetMinutes: (Int) -> Unit = {},
    dynamicWeatherEffectsEnabled: Boolean = true,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit = {},
    onCyclePreviewWeather: () -> Unit,
    onCyclePreviewLight: () -> Unit = {},
    onRequestWeatherPermission: () -> Unit,
    onToggleDraftFitMode: () -> Unit,
    onApplyDraft: (WallpaperTarget) -> Unit,
    onDiscardDraft: () -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
    onActivateSystemLiveWallpaper: () -> Unit,
    onOpenSystemWallpaperChooser: () -> Unit,
    onDismiss: () -> Unit,
    activeTheme: VeilThemeSpec = LocalVeilTheme.current,
    activeThemeId: String = activeTheme.id,
    customThemes: List<VeilThemeSpec> = emptyList(),
    activeThemeMasterEdits: VeilMasterThemeEdits? = null,
    onSelectVeilTheme: (String) -> Unit = {},
    onSaveCustomTheme: (VeilThemeSpec) -> Unit = {},
    onDeleteCustomTheme: (String) -> Unit = {},
    onUpdateMasterThemeEdits: (VeilMasterThemeEdits?) -> Unit = {},
    onRestoreDefaultTheme: () -> Unit = {},
    globalFontFamily: String = "Google Sans",
    globalFontScale: Float = 1.0f,
    globalSurfaceOpacity: Float = com.example.model.FolderPopupDefaults.DEFAULT_OPACITY,
    useAmbientWidgetText: Boolean = false,
    ambientWidgetTextOpacity: Float = com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT,
    useAmbientOrbSmoke: Boolean = false,
    onSetGlobalFontFamily: (String) -> Unit = {},
    onSetGlobalFontScale: (Float) -> Unit = {},
    onSetGlobalSurfaceOpacity: (Float) -> Unit = {},
    onSetUseAmbientWidgetText: (Boolean) -> Unit = {},
    onSetAmbientWidgetTextOpacity: (Float) -> Unit = {},
    onSetUseAmbientOrbSmoke: (Boolean) -> Unit = {},
    initialTab: WallpaperThemeHubTab = WallpaperThemeHubTab.THEMES,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isAdaptiveNightActive = adaptiveContrast.isOverrideActive
    val accentColor = Color(activeTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val hubSurfaceBase = Color(activeTheme.surfaceBaseArgb.toInt()).copy(alpha = 0.96f)
    val hubOnSurface = Color(activeTheme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val hubOnSurfaceMuted = Color(activeTheme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)

    var selectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var displayPendingDraft by remember { mutableStateOf(pendingDraft) }
    LaunchedEffect(visible, pendingDraft) {
        if (visible) {
            displayPendingDraft = pendingDraft
        }
    }
    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = visible
    var wasTransitionVisible by remember { mutableStateOf(false) }

    var selectedTarget by remember(displayPendingDraft) { mutableStateOf(WallpaperTarget.BOTH) }
    var activeCollectionModalKind by remember { mutableStateOf<WallpaperCollectionKind?>(null) }
    var retainedCollectionModalKind by remember { mutableStateOf<WallpaperCollectionKind?>(null) }
    if (activeCollectionModalKind != null) {
        retainedCollectionModalKind = activeCollectionModalKind
    }

    var isDismissing by remember { mutableStateOf(false) }
    var swipeDismissInFlight by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            isDismissing = false
            swipeDismissInFlight = false
        }
    }

    // Clear transient modal & dismiss flags only after the unified exit animation finishes,
    // preventing a stacked inner fade-out or 1-frame snap while Wallpaper & Style is closing.
    LaunchedEffect(visibilityState.currentState, visibilityState.targetState, visibilityState.isIdle) {
        if (visibilityState.currentState || visibilityState.targetState) {
            wasTransitionVisible = true
        } else if (visibilityState.isIdle && wasTransitionVisible) {
            wasTransitionVisible = false
            activeCollectionModalKind = null
            retainedCollectionModalKind = null
            isDismissing = false
            swipeDismissInFlight = false
        }
    }

    val dismissController = LocalVeilMenuDismissController.current
    val requestDismiss: () -> Unit = {
        if (visible && !isDismissing) {
            isDismissing = true
            swipeDismissInFlight = true
            dismissController.markDismissInFlight()
            onDismiss()
        }
    }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(50),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickPhotoUris(uris)
        }
    }

    val appendPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(50),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAppendPhotoUris(uris)
        }
    }

    val multiVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(25),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickVideoUris(uris)
        }
    }

    val appendVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(25),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAppendVideoUris(uris)
        }
    }

    val directHomeMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickDirectSlotMedia(WallpaperTarget.HOME, uri)
        }
    }

    val directLockMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickDirectSlotMedia(WallpaperTarget.LOCK, uri)
        }
    }

    VeilDismissAllEffect(
        enabled = visible && !isDismissing,
        onDismiss = requestDismiss,
    )

    val isPreviewHostActive = visible && !isDismissing && !swipeDismissInFlight

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(35f),
    ) {
        BackHandler(enabled = visible && !isDismissing && !swipeDismissInFlight) {
            if (displayPendingDraft != null) {
                onDiscardDraft()
            } else {
                requestDismiss()
            }
        }

        Surface(
            color = hubSurfaceBase,
            contentColor = hubOnSurface,
            modifier = Modifier
                .fillMaxSize()
                .veilBottomHomeSwipeToDismiss(
                    enabled = visible && !isDismissing && !swipeDismissInFlight,
                    onSwipeUpDismiss = {
                        if (visible && !isDismissing && !swipeDismissInFlight) {
                            isDismissing = true
                            swipeDismissInFlight = true
                            dismissController.dismissAll()
                        }
                    },
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("wallpaper_style_dialog"),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.statusBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        )
                        .navigationBarsPadding()
                        .padding(top = 10.dp),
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
                                    tint = hubOnSurface,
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
                                style = MaterialTheme.typography.titleLarge,
                                color = hubOnSurface,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("wallpaper_style_header_title"),
                            )
                            Text(
                                text = if (displayPendingDraft != null) {
                                    displayPendingDraft?.displayName.orEmpty()
                                } else {
                                    stringResource(R.string.wallpaper_style_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = hubOnSurfaceMuted,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (displayPendingDraft == null && selectedTab == WallpaperThemeHubTab.WALLPAPER_CONTRAST) {
                            TextButton(
                                onClick = onOpenSystemWallpaperChooser,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("wallpaper_system_picker_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.wallpaper_system_picker_btn),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    softWrap = true,
                                    maxLines = 2,
                                )
                            }
                        }

                        IconButton(
                            onClick = requestDismiss,
                            modifier = Modifier.testTag("wallpaper_style_close_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.picker_done),
                                tint = hubOnSurfaceMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val activeDraft = displayPendingDraft
                    if (activeDraft == null) {
                        VeilHubSegmentedTabBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isAdaptiveNightActive,
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        when (selectedTab) {
                            WallpaperThemeHubTab.THEMES -> {
                                VeilThemesGalleryTab(
                                    activeTheme = activeTheme,
                                    activeThemeId = activeThemeId,
                                    customThemes = customThemes,
                                    wallpaperLuminance = wallpaperLuminance,
                                    isAdaptiveNightActive = isAdaptiveNightActive,
                                    onSelectTheme = onSelectVeilTheme,
                                    onSaveCustomTheme = onSaveCustomTheme,
                                    onDeleteCustomTheme = onDeleteCustomTheme,
                                    onRestoreDefaultTheme = onRestoreDefaultTheme,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            WallpaperThemeHubTab.CUSTOMIZE -> {
                                VeilCustomizeTab(
                                    activeTheme = activeTheme,
                                    masterEdits = activeThemeMasterEdits,
                                    wallpaperLuminance = wallpaperLuminance,
                                    isAdaptiveNightActive = isAdaptiveNightActive,
                                    onUpdateMasterEdits = onUpdateMasterThemeEdits,
                                    globalFontFamily = globalFontFamily,
                                    globalFontScale = globalFontScale,
                                    globalSurfaceOpacity = globalSurfaceOpacity,
                                    useAmbientWidgetText = useAmbientWidgetText,
                                    ambientWidgetTextOpacity = ambientWidgetTextOpacity,
                                    useAmbientOrbSmoke = useAmbientOrbSmoke,
                                    onSetGlobalFontFamily = onSetGlobalFontFamily,
                                    onSetGlobalFontScale = onSetGlobalFontScale,
                                    onSetGlobalSurfaceOpacity = onSetGlobalSurfaceOpacity,
                                    onSetUseAmbientWidgetText = onSetUseAmbientWidgetText,
                                    onSetAmbientWidgetTextOpacity = onSetAmbientWidgetTextOpacity,
                                    onSetUseAmbientOrbSmoke = onSetUseAmbientOrbSmoke,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            WallpaperThemeHubTab.WALLPAPER_CONTRAST -> {
                                val handleUploadPhoto = remember(multiPhotoPickerLauncher) {
                                    {
                                        multiPhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    }
                                }
                                val handleUploadVideo = remember(multiVideoPickerLauncher) {
                                    {
                                        multiVideoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                        )
                                    }
                                }
                                val handlePickDirectHome = remember(directHomeMediaPickerLauncher) {
                                    {
                                        directHomeMediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                        )
                                    }
                                }
                                val handlePickDirectLock = remember(directLockMediaPickerLauncher) {
                                    {
                                        directLockMediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                        )
                                    }
                                }
                                WallpaperOverviewBody(
                                    homeSpec = homeSpec,
                                    lockSpec = lockSpec,
                                    hubState = hubState,
                                    weatherState = weatherState,
                                    useFahrenheit = useFahrenheit,
                                    isVeilLiveWallpaperActive = isVeilLiveWallpaperActive,
                                    isBusy = isBusy,
                                    isHostVisible = isPreviewHostActive && activeCollectionModalKind == null,
                                    accentColor = accentColor,
                                    wallpaperLuminance = wallpaperLuminance,
                                    isAdaptiveNightActive = isAdaptiveNightActive,
                                    onUploadPhoto = handleUploadPhoto,
                                    onSelectSavedPhotos = onSelectSavedPhotos,
                                    onShufflePhotos = onShufflePhotos,
                                    onOpenPhotoCollectionManager = {
                                        activeCollectionModalKind = WallpaperCollectionKind.PHOTOS
                                    },
                                    onClearSavedPhotos = onClearSavedPhotos,
                                    onUploadVideo = handleUploadVideo,
                                    onSelectSavedVideos = onSelectSavedVideos,
                                    onShuffleVideos = onShuffleVideos,
                                    onOpenVideoCollectionManager = {
                                        activeCollectionModalKind = WallpaperCollectionKind.VIDEOS
                                    },
                                    onClearSavedVideos = onClearSavedVideos,
                                    dynamicWeatherEffectsEnabled = dynamicWeatherEffectsEnabled,
                                    onToggleDynamicWeatherEffects = onToggleDynamicWeatherEffects,
                                    onSetTwilightOffsetMinutes = onSetTwilightOffsetMinutes,
                                    onCyclePreviewWeather = onCyclePreviewWeather,
                                    onCyclePreviewLight = onCyclePreviewLight,
                                    onRequestWeatherPermission = onRequestWeatherPermission,
                                    onPickDirectHome = handlePickDirectHome,
                                    onPickDirectLock = handlePickDirectLock,
                                    onSetPhotoShuffleTarget = onSetPhotoShuffleTarget,
                                    onSetVideoShuffleTarget = onSetVideoShuffleTarget,
                                    onClearSlot = onClearSlot,
                                    onActivateSystemLiveWallpaper = onActivateSystemLiveWallpaper,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        WallpaperApplyDraftBody(
                            draft = activeDraft,
                            hubState = hubState,
                            weatherState = weatherState,
                            selectedTarget = selectedTarget,
                            isBusy = isBusy,
                            isHostVisible = isPreviewHostActive,
                            accentColor = accentColor,
                            onSelectTarget = { selectedTarget = it },
                            onToggleFitMode = onToggleDraftFitMode,
                            onApply = { onApplyDraft(selectedTarget) },
                        )
                    }
                }
                }

                if (isBusy) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        VeilCard(
                            tier = VeilSurfaceTier.OVERLAY,
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isAdaptiveNightActive,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = stringResource(R.string.wallpaper_apply_processing),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                val isCollectionModalVisible = activeCollectionModalKind != null && displayPendingDraft == null
                AnimatedVisibility(
                    visible = isCollectionModalVisible,
                    enter = fadeIn(animationSpec = tween(150, easing = FastOutSlowInEasing)),
                    exit = fadeOut(animationSpec = tween(150, easing = FastOutLinearInEasing)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val modalKind = activeCollectionModalKind ?: retainedCollectionModalKind
                    if (modalKind != null) {
                        val isPhotoModal = modalKind == WallpaperCollectionKind.PHOTOS
                        WallpaperCollectionManagerModal(
                            kind = modalKind,
                            itemPaths = if (isPhotoModal) hubState.photoPoolPaths else hubState.effectiveVideoPaths(),
                            itemNames = if (isPhotoModal) hubState.photoPoolNames else hubState.effectiveVideoNames(),
                            activeIndex = if (isPhotoModal) hubState.activePhotoIndex else hubState.activeVideoIndex,
                            isCollectionActive = if (isPhotoModal) {
                                hubState.sourceKind == com.example.model.WallpaperSourceKind.UPLOADED_PHOTOS
                            } else {
                                hubState.sourceKind == com.example.model.WallpaperSourceKind.VIDEO
                            },
                            isSolarShuffle = if (isPhotoModal) hubState.isPhotoSolarShuffle else hubState.isVideoSolarShuffle,
                            brightnessScores = if (isPhotoModal) {
                                hubState.photoBrightnessScores
                            } else {
                                hubState.videoBrightnessScores
                            },
                            isBusy = isBusy,
                            accentColor = accentColor,
                            dayNightSplitPercent = hubState.dayNightSplitPercent,
                            onDayNightSplitChange = onSetDayNightSplitPercent,
                            onSelectItem = { idx ->
                                if (isPhotoModal) onSelectPhotoFromCollection(idx) else onSelectVideoFromCollection(idx)
                            },
                            onRemoveItem = { idx ->
                                if (isPhotoModal) onRemovePhotoFromCollection(idx) else onRemoveVideoFromCollection(idx)
                            },
                            onAddMore = {
                                if (isPhotoModal) {
                                    appendPhotoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                } else {
                                    appendVideoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                    )
                                }
                            },
                            onDismiss = { activeCollectionModalKind = null },
                            backHandlerEnabled = isCollectionModalVisible,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperApplyDraftBody(
    draft: PendingWallpaperDraft,
    hubState: WallpaperHubState,
    weatherState: WeatherState,
    selectedTarget: WallpaperTarget,
    isBusy: Boolean,
    isHostVisible: Boolean = true,
    accentColor: Color,
    onSelectTarget: (WallpaperTarget) -> Unit,
    onToggleFitMode: () -> Unit,
    onApply: () -> Unit,
) {
    val previewSpec = remember(draft) {
        WallpaperSlotSpec(
            kind = draft.kind,
            mediaPath = draft.mediaPath,
            displayName = draft.displayName,
            fitMode = draft.fitMode,
            updatedAtMs = 1L,
            tracksHubSource = draft.tracksHubSource,
            brightnessScore = draft.brightnessScore,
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
                    isPlaying = isHostVisible,
                    maxDecodeDimensionPx = 768,
                    hubState = hubState,
                    weatherState = weatherState,
                    useStaticVideoPreview = !isHostVisible,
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
                softWrap = true,
                maxLines = 2,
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

        Button(
            onClick = onApply,
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color(0xFF06131A),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("wallpaper_apply_confirm_btn"),
        ) {
            Text(
                text = stringResource(R.string.wallpaper_apply_cta),
            )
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
                    style = MaterialTheme.typography.titleSmall,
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
