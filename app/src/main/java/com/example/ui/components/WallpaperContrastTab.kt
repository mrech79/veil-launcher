package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableDefaults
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AdaptiveNightContrastStatus
import com.example.model.DynamicPreviewWeatherMode
import com.example.model.SeasonalWallpaperConfig
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperSourceKind
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.veilSurface
import com.example.wallpaper.WallpaperMediaManager
import com.example.wallpaper.WallpaperSpecCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val SCROLL_PREVIEW_SETTLE_DELAY_MS = 140L
private const val PREVIEW_CARD_MAX_DECODE_PX = 512
private const val LIVE_WEATHER_THUMB_MAX_DECODE_PX = 256
private const val LANDSCAPE_ICON_THUMB_MAX_DECODE_PX = 128

private val PreviewFrameShape = RoundedCornerShape(14.dp)
private val LiveWeatherThumbShape = RoundedCornerShape(12.dp)
private val SourceTileShape = RoundedCornerShape(18.dp)
private val StatusPillShape = RoundedCornerShape(12.dp)

@Immutable
private data class WeatherOverlayTimeMeta(
    val isDay: Boolean? = null,
    val sunriseTimeIso: String? = null,
    val sunsetTimeIso: String? = null,
)

private fun WallpaperSlotSpec.usesLiveVideoSurface(): Boolean =
    kind == WallpaperKind.VIDEO && seasonalConfig == null && !mediaPath.isNullOrBlank()

/**
 * Holds the last committed snapshot of [value] while [isScrolling] is true, and immediately
 * flushes any newer background update once scrolling stops so background weather/brightness/status
 * polling never triggers full-container recompositions mid-scroll.
 */
@Composable
private fun <T> rememberFrozenWhileScrolling(
    value: T,
    isScrolling: Boolean,
): T {
    var displayed by remember { mutableStateOf(value) }
    if (!isScrolling && displayed != value) {
        displayed = value
    }
    return displayed
}

/**
 * Tab 3: Wallpaper & Contrast — Dual Home/Lock previews, wallpaper picker/shuffle controls,
 * unified Dynamic Weather & Time Effects card, Adaptive Night Contrast controls,
 * and Seasonal Studio entry.
 */
@Composable
internal fun WallpaperOverviewBody(
    homeSpec: WallpaperSlotSpec,
    lockSpec: WallpaperSlotSpec,
    hubState: WallpaperHubState,
    weatherState: WeatherState,
    useFahrenheit: Boolean,
    isVeilLiveWallpaperActive: Boolean,
    isBusy: Boolean,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    adaptiveNightContrastEnabled: Boolean,
    adaptiveContrastStatus: AdaptiveNightContrastStatus,
    onSetAdaptiveNightContrastEnabled: (Boolean) -> Unit,
    onSetAdaptiveContrastBrightnessThresholdPercent: (Int) -> Unit,
    onUploadPhoto: () -> Unit,
    onSelectSavedPhotos: () -> Unit,
    onApplySavedPhotoStatic: () -> Unit,
    onClearSavedPhotos: () -> Unit,
    onUploadVideo: () -> Unit,
    onSelectBuiltInLandscapes: () -> Unit,
    onApplyBuiltInLandscapeStatic: () -> Unit,
    onAdvanceShuffleNext: () -> Unit,
    dynamicWeatherEffectsEnabled: Boolean,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit,
    onCyclePreviewWeather: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onOpenSeasonalStudio: (SeasonalWallpaperConfig?) -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
    onActivateSystemLiveWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var isScrolling by remember { mutableStateOf(false) }
    var isScrollSettled by remember { mutableStateOf(true) }

    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .collectLatest { scrolling ->
                isScrolling = scrolling
                if (scrolling) {
                    isScrollSettled = false
                } else if (!isScrollSettled) {
                    delay(SCROLL_PREVIEW_SETTLE_DELAY_MS)
                    isScrollSettled = true
                }
            }
    }

    // Freeze background-polled state updates while actively scrolling so weather/brightness/wallpaper
    // status ticks cannot trigger full-container re-renders or invalidate glass surfaces mid-scroll.
    val displayedWeatherState = rememberFrozenWhileScrolling(weatherState, isScrolling)
    val displayedAdaptiveContrastStatus = rememberFrozenWhileScrolling(adaptiveContrastStatus, isScrolling)
    val displayedWallpaperLuminance = rememberFrozenWhileScrolling(wallpaperLuminance, isScrolling)
    val displayedIsAdaptiveNightActive = rememberFrozenWhileScrolling(isAdaptiveNightActive, isScrolling)
    val displayedIsVeilLiveWallpaperActive = rememberFrozenWhileScrolling(isVeilLiveWallpaperActive, isScrolling)

    val needsLiveActivation = (
        homeSpec.kind == WallpaperKind.VIDEO ||
            homeSpec.kind == WallpaperKind.SEASONAL_VIDEO ||
            lockSpec.kind == WallpaperKind.VIDEO ||
            lockSpec.kind == WallpaperKind.SEASONAL_VIDEO
        ) && !displayedIsVeilLiveWallpaperActive

    val loadedWeather = displayedWeatherState as? WeatherState.Loaded
    val weatherTimeMeta = remember(
        loadedWeather?.isDay,
        loadedWeather?.sunriseTimeIso,
        loadedWeather?.sunsetTimeIso,
    ) {
        WeatherOverlayTimeMeta(
            isDay = loadedWeather?.isDay,
            sunriseTimeIso = loadedWeather?.sunriseTimeIso,
            sunsetTimeIso = loadedWeather?.sunsetTimeIso,
        )
    }
    val isPreviewOverride = hubState.previewWeatherMode != DynamicPreviewWeatherMode.AUTO
    val activeWeatherProfile = remember(
        hubState.previewWeatherMode,
        loadedWeather?.weatherCode,
        loadedWeather?.dailyForecasts?.firstOrNull()?.precipitationProbabilityPercent,
        loadedWeather?.isDay,
        loadedWeather?.sunriseTimeIso,
        loadedWeather?.sunsetTimeIso,
    ) {
        resolveWeatherVisualProfile(
            previewOverrideMode = hubState.previewWeatherMode,
            wmoCode = loadedWeather?.weatherCode,
            precipitationProbability = loadedWeather?.dailyForecasts?.firstOrNull()?.precipitationProbabilityPercent,
            isDay = loadedWeather?.isDay,
            sunriseTimeIso = loadedWeather?.sunriseTimeIso,
            sunsetTimeIso = loadedWeather?.sunsetTimeIso,
        )
    }

    var resolvedHubImagePath by remember(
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
        resolvedHubImagePath = withContext(Dispatchers.IO) {
            hubState.activeImagePath { item ->
                WallpaperMediaManager.ensureLandscapeAssetFile(context, item)?.absolutePath
            }
        }
    }
    val displayedHubImagePath = rememberFrozenWhileScrolling(resolvedHubImagePath, isScrolling)

    val previewBackdropSpec = remember(homeSpec, displayedHubImagePath, hubState.sourceKind) {
        when {
            homeSpec.kind != WallpaperKind.SYSTEM -> homeSpec
            !displayedHubImagePath.isNullOrBlank() -> WallpaperSlotSpec(
                kind = WallpaperKind.PHOTO,
                mediaPath = displayedHubImagePath,
                displayName = hubState.activeSourceSummary(),
                fitMode = WallpaperFitMode.COVER,
                updatedAtMs = 1L,
            )
            else -> WallpaperSlotSpec(
                kind = WallpaperKind.SEASONAL_VIDEO,
                displayName = hubState.activeSourceSummary(),
                fitMode = WallpaperFitMode.COVER,
                seasonalConfig = SeasonalWallpaperConfig(
                    fitMode = WallpaperFitMode.COVER,
                    slot1 = com.example.model.SeasonalWeatherCatalog.defaultSlot(
                        com.example.model.SeasonalWeatherType.NONE,
                    ),
                    slot2 = com.example.model.SeasonalWeatherCatalog.defaultSlot(
                        com.example.model.SeasonalWeatherType.NONE,
                    ),
                    dynamicWeatherEnabled = false,
                ),
                updatedAtMs = 1L,
            )
        }
    }

    val isPreviewAnimating = isScrollSettled

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(
                state = scrollState,
                flingBehavior = ScrollableDefaults.flingBehavior(),
            )
            .padding(bottom = 12.dp)
            .testTag("theme_hub_wallpaper_contrast_tab_content"),
    ) {
        if (needsLiveActivation) {
            WallpaperLiveActivationBanner(
                wallpaperLuminance = displayedWallpaperLuminance,
                isAdaptiveNightActive = displayedIsAdaptiveNightActive,
                onActivateSystemLiveWallpaper = onActivateSystemLiveWallpaper,
            )
        }

        // Dual Home Screen & Lock Screen Previews
        WallpaperDualPreviewRow(
            homeSpec = homeSpec,
            lockSpec = lockSpec,
            accentColor = accentColor,
            weatherOverlayProfile = if (dynamicWeatherEffectsEnabled) activeWeatherProfile else null,
            weatherOverlayIsPreviewOverride = isPreviewOverride,
            weatherTimeMeta = weatherTimeMeta,
            isPreviewAnimating = isPreviewAnimating,
            onOpenSeasonalStudio = onOpenSeasonalStudio,
            onClearSlot = onClearSlot,
        )

        // 3-Block Source Selector: Upload Photo (single/multi) | Upload Video | Built-In Landscapes
        WallpaperSourceSelectorRow(
            hubState = hubState,
            accentColor = accentColor,
            isBusy = isBusy,
            onUploadPhoto = onUploadPhoto,
            onSelectSavedPhotos = onSelectSavedPhotos,
            onUploadVideo = onUploadVideo,
            onSelectBuiltInLandscapes = onSelectBuiltInLandscapes,
            onApplyBuiltInLandscapeStatic = onApplyBuiltInLandscapeStatic,
            onAdvanceShuffleNext = onAdvanceShuffleNext,
        )

        // Saved Uploaded Photos bar (shown when Upload Photo is active and saved photos exist)
        SavedUploadedPhotosBar(
            hubState = hubState,
            isBusy = isBusy,
            wallpaperLuminance = displayedWallpaperLuminance,
            isAdaptiveNightActive = displayedIsAdaptiveNightActive,
            onApplySavedPhotoStatic = onApplySavedPhotoStatic,
            onUploadPhoto = onUploadPhoto,
            onClearSavedPhotos = onClearSavedPhotos,
        )

        // Single Unified "Dynamic Weather & Time Effects" Card
        DynamicWeatherEffectsCard(
            dynamicWeatherEffectsEnabled = dynamicWeatherEffectsEnabled,
            weatherState = displayedWeatherState,
            hubState = hubState,
            useFahrenheit = useFahrenheit,
            isBusy = isBusy,
            accentColor = accentColor,
            wallpaperLuminance = displayedWallpaperLuminance,
            isAdaptiveNightActive = displayedIsAdaptiveNightActive,
            previewBackdropSpec = previewBackdropSpec,
            activeWeatherProfile = activeWeatherProfile,
            weatherTimeMeta = weatherTimeMeta,
            isPreviewOverride = isPreviewOverride,
            isPreviewAnimating = isPreviewAnimating,
            onToggleDynamicWeatherEffects = onToggleDynamicWeatherEffects,
            onCyclePreviewWeather = onCyclePreviewWeather,
            onRequestWeatherPermission = onRequestWeatherPermission,
        )

        // Adaptive Night Contrast controls consolidated onto Tab 3 (VeilCard + VeilSwitch + VeilSlider)
        AdaptiveNightContrastVeilCard(
            adaptiveNightContrastEnabled = adaptiveNightContrastEnabled,
            adaptiveContrastStatus = displayedAdaptiveContrastStatus,
            onSetAdaptiveNightContrastEnabled = onSetAdaptiveNightContrastEnabled,
            onSetAdaptiveContrastBrightnessThresholdPercent = onSetAdaptiveContrastBrightnessThresholdPercent,
            wallpaperLuminance = displayedWallpaperLuminance,
            isAdaptiveNightActive = displayedIsAdaptiveNightActive,
        )

        // Seasonal Video Wallpaper Studio Entry
        SeasonalStudioEntryCard(
            isBusy = isBusy,
            wallpaperLuminance = displayedWallpaperLuminance,
            isAdaptiveNightActive = displayedIsAdaptiveNightActive,
            onOpenSeasonalStudio = onOpenSeasonalStudio,
        )
    }
}

@Composable
private fun WallpaperLiveActivationBanner(
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onActivateSystemLiveWallpaper: () -> Unit,
) {
    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.wallpaper_activate_live_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.wallpaper_activate_live_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                )
            }
            VeilPillButton(
                onClick = onActivateSystemLiveWallpaper,
                selected = true,
                tier = VeilSurfaceTier.SUBTLE,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.testTag("wallpaper_activate_live_btn"),
            ) {
                Text(stringResource(R.string.wallpaper_activate_live_btn))
            }
        }
    }
}

@Composable
private fun WallpaperDualPreviewRow(
    homeSpec: WallpaperSlotSpec,
    lockSpec: WallpaperSlotSpec,
    accentColor: Color,
    weatherOverlayProfile: WeatherVisualProfile?,
    weatherOverlayIsPreviewOverride: Boolean,
    weatherTimeMeta: WeatherOverlayTimeMeta,
    isPreviewAnimating: Boolean,
    onOpenSeasonalStudio: (SeasonalWallpaperConfig?) -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
) {
    val homeClick = remember(homeSpec.kind, homeSpec.seasonalConfig, onOpenSeasonalStudio) {
        if (homeSpec.kind == WallpaperKind.SEASONAL_VIDEO) {
            { onOpenSeasonalStudio(homeSpec.seasonalConfig ?: SeasonalWallpaperConfig()) }
        } else {
            null
        }
    }
    val lockClick = remember(lockSpec.kind, lockSpec.seasonalConfig, onOpenSeasonalStudio) {
        if (lockSpec.kind == WallpaperKind.SEASONAL_VIDEO) {
            { onOpenSeasonalStudio(lockSpec.seasonalConfig ?: SeasonalWallpaperConfig()) }
        } else {
            null
        }
    }
    val clearHome = remember(onClearSlot) { { onClearSlot(WallpaperTarget.HOME) } }
    val clearLock = remember(onClearSlot) { { onClearSlot(WallpaperTarget.LOCK) } }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        WallpaperSlotPreviewCard(
            title = stringResource(R.string.wallpaper_home_screen_label),
            icon = Icons.Outlined.Home,
            spec = homeSpec,
            accentColor = accentColor,
            weatherOverlayProfile = weatherOverlayProfile,
            weatherOverlayIsPreviewOverride = weatherOverlayIsPreviewOverride,
            weatherTimeMeta = weatherTimeMeta,
            isPreviewAnimating = isPreviewAnimating,
            onClick = homeClick,
            onClear = clearHome,
            modifier = Modifier
                .weight(1f)
                .testTag("wallpaper_preview_card_home"),
        )

        WallpaperSlotPreviewCard(
            title = stringResource(R.string.wallpaper_lock_screen_label),
            icon = Icons.Outlined.Lock,
            spec = lockSpec,
            accentColor = accentColor,
            isPreviewAnimating = isPreviewAnimating,
            isLockScreen = true,
            onClick = lockClick,
            onClear = clearLock,
            modifier = Modifier
                .weight(1f)
                .testTag("wallpaper_preview_card_lock"),
        )
    }
}

@Composable
private fun WallpaperSourceSelectorRow(
    hubState: WallpaperHubState,
    accentColor: Color,
    isBusy: Boolean,
    onUploadPhoto: () -> Unit,
    onSelectSavedPhotos: () -> Unit,
    onUploadVideo: () -> Unit,
    onSelectBuiltInLandscapes: () -> Unit,
    onApplyBuiltInLandscapeStatic: () -> Unit,
    onAdvanceShuffleNext: () -> Unit,
) {
    val activeLandscape = hubState.activeLandscape()
    val isPhotosSelected = hubState.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS
    val isVideoSelected = hubState.sourceKind == WallpaperSourceKind.VIDEO
    val isLandscapesSelected = hubState.sourceKind == WallpaperSourceKind.BUILT_IN_LANDSCAPES
    val hasSavedPhotos = hubState.photoPoolPaths.isNotEmpty()

    val onPhotoTileClick = remember(isPhotosSelected, hasSavedPhotos, onSelectSavedPhotos, onUploadPhoto) {
        {
            if (!isPhotosSelected && hasSavedPhotos) {
                onSelectSavedPhotos()
            } else {
                onUploadPhoto()
            }
        }
    }
    val onLandscapeTileClick = remember(isLandscapesSelected, onAdvanceShuffleNext, onSelectBuiltInLandscapes) {
        {
            if (isLandscapesSelected) {
                onAdvanceShuffleNext()
            } else {
                onSelectBuiltInLandscapes()
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        SourceTileCard(
            title = stringResource(R.string.wallpaper_upload_photo),
            subtitle = when {
                hubState.isMultiPhotoShuffling -> stringResource(
                    R.string.wallpaper_upload_photo_shuffling,
                    hubState.photoPoolPaths.size,
                )
                isPhotosSelected && hubState.activePhotoName() != null -> hubState.activePhotoName()
                hasSavedPhotos && hubState.photoPoolPaths.size > 1 -> stringResource(
                    R.string.wallpaper_upload_photo_saved_multi,
                    hubState.photoPoolPaths.size,
                )
                hasSavedPhotos -> stringResource(R.string.wallpaper_upload_photo_saved_single)
                else -> null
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
            onClick = onPhotoTileClick,
            onNextClick = onAdvanceShuffleNext,
            nextButtonTestTag = "wallpaper_photo_next_btn",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("wallpaper_upload_photo_btn"),
        )

        SourceTileCard(
            title = stringResource(R.string.wallpaper_upload_video),
            subtitle = if (isVideoSelected) hubState.activeVideoName else null,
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
            secondaryActionLabel = if (isLandscapesSelected) {
                stringResource(R.string.wallpaper_apply_landscape_cta)
            } else {
                null
            },
            onSecondaryActionClick = onApplyBuiltInLandscapeStatic,
            onClick = onLandscapeTileClick,
            onNextClick = onLandscapeTileClick,
            nextButtonTestTag = "wallpaper_landscape_next_btn",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("wallpaper_builtin_landscapes_btn"),
        )
    }
}

@Composable
private fun SavedUploadedPhotosBar(
    hubState: WallpaperHubState,
    isBusy: Boolean,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onApplySavedPhotoStatic: () -> Unit,
    onUploadPhoto: () -> Unit,
    onClearSavedPhotos: () -> Unit,
) {
    val isPhotosSelected = hubState.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS
    val hasSavedPhotos = hubState.photoPoolPaths.isNotEmpty()

    AnimatedVisibility(
        visible = isPhotosSelected && hasSavedPhotos,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        VeilCard(
            tier = VeilSurfaceTier.SUBTLE,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .testTag("wallpaper_saved_photos_bar"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hubState.activeSourceSummary(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (hubState.photoPoolPaths.size > 1) {
                            stringResource(
                                R.string.wallpaper_upload_photo_saved_multi,
                                hubState.photoPoolPaths.size,
                            )
                        } else {
                            stringResource(R.string.wallpaper_upload_photo_saved_single)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalContentColor.current.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }

                VeilPillButton(
                    onClick = onApplySavedPhotoStatic,
                    enabled = !isBusy,
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("wallpaper_saved_photo_apply_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.wallpaper_apply_landscape_cta),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }

                VeilPillButton(
                    onClick = onUploadPhoto,
                    enabled = !isBusy,
                    tier = VeilSurfaceTier.SUBTLE,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("wallpaper_saved_photo_change_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.wallpaper_change_photos),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }

                IconButton(
                    onClick = onClearSavedPhotos,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("wallpaper_clear_saved_photos_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.wallpaper_delete_saved_photos_cd),
                        tint = LocalContentColor.current.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicWeatherEffectsCard(
    dynamicWeatherEffectsEnabled: Boolean,
    weatherState: WeatherState,
    hubState: WallpaperHubState,
    useFahrenheit: Boolean,
    isBusy: Boolean,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    previewBackdropSpec: WallpaperSlotSpec,
    activeWeatherProfile: WeatherVisualProfile,
    weatherTimeMeta: WeatherOverlayTimeMeta,
    isPreviewOverride: Boolean,
    isPreviewAnimating: Boolean,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit,
    onCyclePreviewWeather: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
) {
    val usesVideoSurface = previewBackdropSpec.usesLiveVideoSurface()
    val cardCompositingStrategy = if (usesVideoSurface) {
        CompositingStrategy.Auto
    } else {
        CompositingStrategy.Offscreen
    }

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = cardCompositingStrategy }
            .testTag("wallpaper_dynamic_weather_effects_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isBusy) {
                        val next = !dynamicWeatherEffectsEnabled
                        if (next && weatherState is WeatherState.NeedsPermission) {
                            onRequestWeatherPermission()
                        }
                        onToggleDynamicWeatherEffects(next)
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            accentColor.copy(alpha = if (dynamicWeatherEffectsEnabled) 0.22f else 0.10f),
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (dynamicWeatherEffectsEnabled) {
                            accentColor
                        } else {
                            LocalContentColor.current.copy(alpha = 0.72f)
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_dynamic_weather_effects_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_dynamic_weather_effects_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                    )
                }

                VeilSwitch(
                    checked = dynamicWeatherEffectsEnabled,
                    onCheckedChange = { next ->
                        if (next && weatherState is WeatherState.NeedsPermission) {
                            onRequestWeatherPermission()
                        }
                        onToggleDynamicWeatherEffects(next)
                    },
                    enabled = !isBusy,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("wallpaper_dynamic_weather_effects_switch"),
                )
            }

            AnimatedVisibility(
                visible = dynamicWeatherEffectsEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val activePreviewLabel = DynamicPreviewWeatherMode.label(hubState.previewWeatherMode)
                val liveStatusText = when {
                    isPreviewOverride ->
                        "Previewing $activePreviewLabel • ${hubState.activeSourceSummary()}"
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

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallpaper_dynamic_panel"),
                ) {
                    HorizontalDivider(color = VeilHairline)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Live procedural weather & time preview on active wallpaper (isolated hardware layer)
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .aspectRatio(9f / 16f)
                                .graphicsLayer {
                                    shape = LiveWeatherThumbShape
                                    clip = true
                                    compositingStrategy = cardCompositingStrategy
                                }
                                .background(Color(0xFF05070C))
                                .border(1.dp, accentColor.copy(alpha = 0.55f), LiveWeatherThumbShape)
                                .testTag("wallpaper_dynamic_live_preview"),
                        ) {
                            WallpaperSpecCanvas(
                                spec = previewBackdropSpec,
                                isPlaying = isPreviewAnimating,
                                maxDecodeDimensionPx = LIVE_WEATHER_THUMB_MAX_DECODE_PX,
                                modifier = Modifier.fillMaxSize(),
                            )
                            DynamicWeatherOverlay(
                                profile = activeWeatherProfile,
                                enabled = isPreviewAnimating,
                                alpha = 1f,
                                isDay = weatherTimeMeta.isDay,
                                sunriseTimeIso = weatherTimeMeta.sunriseTimeIso,
                                sunsetTimeIso = weatherTimeMeta.sunsetTimeIso,
                                isPreviewOverride = isPreviewOverride,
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
                                color = LocalContentColor.current,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = weatherState is WeatherState.NeedsPermission) {
                                        onRequestWeatherPermission()
                                    }
                                    .testTag("wallpaper_dynamic_status_line"),
                            )

                            // Preview Weather Cycler Button (Auto + Sunny, Cloudy, Overcast (Pre-Storm), Fog, Rain, Storm, Dusk/Dawn, Clear Night)
                            VeilPillButton(
                                onClick = onCyclePreviewWeather,
                                enabled = !isBusy,
                                selected = isPreviewOverride,
                                tier = VeilSurfaceTier.SUBTLE,
                                wallpaperLuminance = wallpaperLuminance,
                                isAdaptiveNightActive = isAdaptiveNightActive,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wallpaper_preview_weather_btn"),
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
                                        activePreviewLabel,
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
private fun SeasonalStudioEntryCard(
    isBusy: Boolean,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onOpenSeasonalStudio: (SeasonalWallpaperConfig?) -> Unit,
) {
    val openStudioClick = remember(isBusy, onOpenSeasonalStudio) {
        if (!isBusy) {
            { onOpenSeasonalStudio(null) }
        } else {
            null
        }
    }
    val studioGradient = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFF38BDF8), Color(0xFF6366F1)),
        )
    }

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        contentPadding = PaddingValues(12.dp),
        onClick = openStudioClick,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .testTag("wallpaper_open_seasonal_studio_btn"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(studioGradient),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.wallpaper_create_seasonal_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.wallpaper_create_seasonal_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.78f),
                )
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
    isPreviewAnimating: Boolean,
    onClick: (() -> Unit)?,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    isLockScreen: Boolean = false,
    weatherOverlayProfile: WeatherVisualProfile? = null,
    weatherOverlayIsPreviewOverride: Boolean = false,
    weatherTimeMeta: WeatherOverlayTimeMeta = WeatherOverlayTimeMeta(),
) {
    val kindLabel = when (spec.kind) {
        WallpaperKind.PHOTO -> stringResource(R.string.wallpaper_kind_photo)
        WallpaperKind.VIDEO -> stringResource(R.string.wallpaper_kind_video)
        WallpaperKind.SEASONAL_VIDEO -> stringResource(R.string.wallpaper_kind_seasonal)
        else -> stringResource(R.string.wallpaper_kind_system)
    }
    val usesVideoSurface = spec.usesLiveVideoSurface()
    val layerCompositingStrategy = if (usesVideoSurface) {
        CompositingStrategy.Auto
    } else {
        CompositingStrategy.Offscreen
    }

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        contentPadding = PaddingValues(8.dp),
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            compositingStrategy = layerCompositingStrategy
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                    .graphicsLayer {
                        shape = PreviewFrameShape
                        clip = true
                        compositingStrategy = layerCompositingStrategy
                    }
                    .background(Color(0xFF0A0F1B))
                    .border(1.dp, VeilHairline, PreviewFrameShape),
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
                        isPlaying = isPreviewAnimating,
                        maxDecodeDimensionPx = PREVIEW_CARD_MAX_DECODE_PX,
                        isLockScreen = isLockScreen,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (weatherOverlayProfile != null) {
                    DynamicWeatherOverlay(
                        profile = weatherOverlayProfile,
                        enabled = isPreviewAnimating,
                        alpha = 1f,
                        isDay = weatherTimeMeta.isDay,
                        sunriseTimeIso = weatherTimeMeta.sunriseTimeIso,
                        sunsetTimeIso = weatherTimeMeta.sunsetTimeIso,
                        isPreviewOverride = weatherOverlayIsPreviewOverride,
                        isLockScreen = isLockScreen,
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
private fun rememberDownsampledDrawableThumbnail(
    drawableResId: Int?,
    maxDimPx: Int = LANDSCAPE_ICON_THUMB_MAX_DECODE_PX,
): ImageBitmap? {
    val context = LocalContext.current
    var thumbnail by remember(drawableResId, maxDimPx) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(drawableResId, maxDimPx) {
        val resId = drawableResId ?: run {
            thumbnail = null
            return@LaunchedEffect
        }
        thumbnail = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, bounds)
                var sampleSize = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                if (largest > maxDimPx && maxDimPx > 0) {
                    while ((largest / (sampleSize * 2)) >= maxDimPx) {
                        sampleSize *= 2
                    }
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                BitmapFactory.decodeResource(context.resources, resId, decodeOpts)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return thumbnail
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
    val previewThumb = rememberDownsampledDrawableThumbnail(previewDrawableResId)

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = SourceTileShape,
        contentPadding = PaddingValues(9.dp),
        onClick = if (enabled) onClick else null,
        modifier = modifier.then(
            if (selected) {
                Modifier.border(1.5.dp, accentColor, SourceTileShape)
            } else {
                Modifier
            },
        ),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize(),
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
                        if (previewThumb != null) {
                            Image(
                                bitmap = previewThumb,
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

/**
 * Adaptive Night Contrast card built with VeilCard / VeilSwitch / VeilSlider primitives
 * for Tab 3 (Wallpaper & Contrast).
 */
@Composable
fun AdaptiveNightContrastVeilCard(
    adaptiveNightContrastEnabled: Boolean,
    adaptiveContrastStatus: AdaptiveNightContrastStatus,
    onSetAdaptiveNightContrastEnabled: (Boolean) -> Unit,
    onSetAdaptiveContrastBrightnessThresholdPercent: (Int) -> Unit,
    modifier: Modifier = Modifier,
    wallpaperLuminance: Float? = null,
    isAdaptiveNightActive: Boolean? = null,
) {
    val theme = LocalVeilTheme.current
    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val wallpaperLuma: Float
    val isNightActive: Boolean
    if (wallpaperLuminance != null && isAdaptiveNightActive != null) {
        wallpaperLuma = wallpaperLuminance
        isNightActive = isAdaptiveNightActive
    } else {
        val adaptiveContrast = LocalAdaptiveContrast.current
        wallpaperLuma = wallpaperLuminance ?: adaptiveContrast.wallpaperLuminance
        isNightActive = isAdaptiveNightActive ?: adaptiveContrast.isOverrideActive
    }

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuma,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .testTag("wallpaper_hub_adaptive_night_card"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_adaptive_night_contrast_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.settings_adaptive_night_contrast_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                )
            }
            VeilSwitch(
                checked = adaptiveNightContrastEnabled,
                onCheckedChange = onSetAdaptiveNightContrastEnabled,
                wallpaperLuminance = wallpaperLuma,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier.testTag("wallpaper_hub_adaptive_night_switch"),
            )
        }

        AnimatedVisibility(
            visible = adaptiveNightContrastEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_adaptive_brightness_threshold_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = contentColor,
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_adaptive_brightness_threshold_desc,
                                adaptiveContrastStatus.thresholdPercent,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedColor,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${adaptiveContrastStatus.thresholdPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = primaryAccent,
                    )
                }

                VeilSlider(
                    value = adaptiveContrastStatus.thresholdPercent.toFloat().coerceIn(5f, 50f),
                    onValueChange = { onSetAdaptiveContrastBrightnessThresholdPercent(it.roundToInt()) },
                    valueRange = 5f..50f,
                    wallpaperLuminance = wallpaperLuma,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier.testTag("wallpaper_hub_adaptive_threshold_slider"),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val wallpaperLumaPercent = (adaptiveContrastStatus.wallpaperLuminance * 100f).roundToInt().coerceIn(0, 100)
        val brightnessLabel = stringResource(
            R.string.settings_adaptive_status_brightness,
            adaptiveContrastStatus.brightnessPercent,
        )
        val bedtimeLabel = stringResource(
            if (adaptiveContrastStatus.isBedtimeOrNightActive) {
                R.string.settings_adaptive_status_bedtime_active
            } else {
                R.string.settings_adaptive_status_bedtime_off
            },
        )
        val wallpaperLabel = stringResource(
            if (adaptiveContrastStatus.isLightWallpaperRegion) {
                R.string.settings_adaptive_status_wallpaper_light
            } else {
                R.string.settings_adaptive_status_wallpaper_dark
            },
            wallpaperLumaPercent,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .veilSurface(
                    tier = VeilSurfaceTier.SUBTLE,
                    shape = StatusPillShape,
                    wallpaperLuminance = wallpaperLuma,
                    isAdaptiveNightActive = isNightActive,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("wallpaper_hub_adaptive_status"),
        ) {
            Text(
                text = "$brightnessLabel  ·  $bedtimeLabel  ·  $wallpaperLabel",
                style = MaterialTheme.typography.labelSmall,
                color = if (adaptiveContrastStatus.isNightOverrideActive) primaryAccent else mutedColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
