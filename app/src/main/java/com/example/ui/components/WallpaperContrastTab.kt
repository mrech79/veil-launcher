package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DynamicPreviewLightMode
import com.example.model.DynamicPreviewWeatherMode
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperSourceKind
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalWallpaperLuminanceSampler
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.wallpaper.AdaptiveNightDimming
import com.example.wallpaper.GlassPaneRainShader
import com.example.wallpaper.RainStormBehindGlassCanvas
import com.example.wallpaper.StormLightningRules
import com.example.wallpaper.TopLuminanceWeatherRules
import com.example.wallpaper.WallpaperMediaManager
import com.example.wallpaper.WallpaperSpecCanvas
import com.example.wallpaper.glassPaneRainEffect
import com.example.wallpaper.rememberActiveTopLuminance
import com.example.wallpaper.rememberAdaptiveNightDimmingStrength
import com.example.wallpaper.rememberEffectiveWallpaperBrightness
import com.example.wallpaper.rememberGlassPaneWeatherClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.model.TwilightScheduleResolver

private const val SCROLL_PREVIEW_SETTLE_DELAY_MS = 140L
private const val TWILIGHT_CLOCK_REFRESH_MS = 15_000L
private const val PREVIEW_CARD_MAX_DECODE_PX = 512
private const val LIVE_WEATHER_THUMB_MAX_DECODE_PX = 256

private val PreviewFrameShape = RoundedCornerShape(14.dp)
private val LiveWeatherThumbShape = RoundedCornerShape(12.dp)
private val SourceTileShape = RoundedCornerShape(18.dp)
private val ControlPillShape = RoundedCornerShape(12.dp)
private val TrashTint = Color(0xFFF87171)
private val TwilightAmberActive = Color(0xFFF59E0B)

@Immutable
private data class WeatherOverlayTimeMeta(
    val isDay: Boolean? = null,
    val sunriseTimeIso: String? = null,
    val sunsetTimeIso: String? = null,
)

private fun WallpaperSlotSpec.usesLiveVideoSurface(): Boolean =
    kind == WallpaperKind.VIDEO && !mediaPath.isNullOrBlank()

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
 * Tab 3: Wallpaper & Contrast — Dual Home/Lock previews, 2-column Photo & Video collection cards
 * with Collection Manager modal, and unified Dynamic Weather & Time Effects card.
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
    isHostVisible: Boolean = true,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onUploadPhoto: () -> Unit,
    onSelectSavedPhotos: () -> Unit,
    onShufflePhotos: () -> Unit,
    onOpenPhotoCollectionManager: () -> Unit,
    onClearSavedPhotos: () -> Unit,
    onUploadVideo: () -> Unit,
    onSelectSavedVideos: () -> Unit,
    onShuffleVideos: () -> Unit,
    onOpenVideoCollectionManager: () -> Unit,
    onClearSavedVideos: () -> Unit,
    dynamicWeatherEffectsEnabled: Boolean,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit,
    onSetTwilightOffsetMinutes: (Int) -> Unit = {},
    onCyclePreviewWeather: () -> Unit,
    onCyclePreviewLight: () -> Unit = {},
    onRequestWeatherPermission: () -> Unit,
    onPickDirectHome: () -> Unit = {},
    onPickDirectLock: () -> Unit = {},
    onSetPhotoShuffleTarget: (WallpaperTarget) -> Unit = {},
    onSetVideoShuffleTarget: (WallpaperTarget) -> Unit = {},
    onClearSlot: (WallpaperTarget) -> Unit,
    onActivateSystemLiveWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var isScrolling by remember { mutableStateOf(false) }
    var isScrollSettled by remember { mutableStateOf(true) }
    var pendingDeleteAllKind by remember { mutableStateOf<WallpaperCollectionKind?>(null) }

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
    val displayedWallpaperLuminance = rememberFrozenWhileScrolling(wallpaperLuminance, isScrolling)
    val displayedIsAdaptiveNightActive = rememberFrozenWhileScrolling(isAdaptiveNightActive, isScrolling)
    val displayedIsVeilLiveWallpaperActive = rememberFrozenWhileScrolling(isVeilLiveWallpaperActive, isScrolling)

    val needsLiveActivation = (
        homeSpec.kind == WallpaperKind.VIDEO ||
            lockSpec.kind == WallpaperKind.VIDEO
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

    val resolvedHubImagePath = remember(
        hubState.sourceKind,
        hubState.activePhotoIndex,
        hubState.photoPoolPaths,
    ) {
        hubState.activeImagePath()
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
                kind = WallpaperKind.DARK_GRADIENT,
                displayName = "Dark Gradient",
                fitMode = WallpaperFitMode.COVER,
                updatedAtMs = 1L,
            )
        }
    }

    val resolvedHomeVideoPath = remember(
        homeSpec.kind,
        homeSpec.mediaPath,
        homeSpec.tracksHubSource,
        hubState.activeVideoPath,
        hubState.videoPoolPaths,
    ) {
        if (homeSpec.kind == WallpaperKind.VIDEO) {
            WallpaperMediaManager.resolveValidVideoPath(
                hubState = hubState,
                preferredPath = homeSpec.mediaPath,
                allowPoolFallback = homeSpec.tracksHubSource,
            )
        } else {
            null
        }
    }
    val resolvedLockVideoPath = remember(
        lockSpec.kind,
        lockSpec.mediaPath,
        lockSpec.tracksHubSource,
        hubState.activeVideoPath,
        hubState.videoPoolPaths,
    ) {
        if (lockSpec.kind == WallpaperKind.VIDEO) {
            WallpaperMediaManager.resolveValidVideoPath(
                hubState = hubState,
                preferredPath = lockSpec.mediaPath,
                allowPoolFallback = lockSpec.tracksHubSource,
            )
        } else {
            null
        }
    }
    val lockSharesHomeVideo = resolvedHomeVideoPath != null &&
        resolvedLockVideoPath != null &&
        resolvedHomeVideoPath == resolvedLockVideoPath
    val weatherPreviewSharesActiveVideo = remember(
        previewBackdropSpec.kind,
        previewBackdropSpec.mediaPath,
        previewBackdropSpec.tracksHubSource,
        resolvedHomeVideoPath,
        resolvedLockVideoPath,
        hubState.activeVideoPath,
        hubState.videoPoolPaths,
    ) {
        if (previewBackdropSpec.kind != WallpaperKind.VIDEO) {
            false
        } else {
            val previewPath = WallpaperMediaManager.resolveValidVideoPath(
                hubState = hubState,
                preferredPath = previewBackdropSpec.mediaPath,
                allowPoolFallback = previewBackdropSpec.tracksHubSource,
            )
            previewPath != null && (previewPath == resolvedHomeVideoPath || previewPath == resolvedLockVideoPath)
        }
    }

    val forceStaticVideoPreviews = !isHostVisible
    val isPreviewAnimating = isHostVisible && isScrollSettled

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
            hubState = hubState,
            weatherState = weatherState,
            accentColor = accentColor,
            weatherOverlayProfile = if (dynamicWeatherEffectsEnabled) activeWeatherProfile else null,
            weatherOverlayIsPreviewOverride = isPreviewOverride,
            weatherTimeMeta = weatherTimeMeta,
            isPreviewAnimating = isPreviewAnimating,
            homeUsesStaticVideoPreview = forceStaticVideoPreviews,
            lockUsesStaticVideoPreview = forceStaticVideoPreviews || lockSharesHomeVideo,
            isBusy = isBusy,
            onPickDirectHome = onPickDirectHome,
            onPickDirectLock = onPickDirectLock,
            onClearSlot = onClearSlot,
        )

        // 2-Column Photo & Video Collection Cards
        WallpaperSourceSelectorRow(
            homeSpec = homeSpec,
            lockSpec = lockSpec,
            hubState = hubState,
            accentColor = accentColor,
            isBusy = isBusy,
            onUploadPhoto = onUploadPhoto,
            onSelectSavedPhotos = onSelectSavedPhotos,
            onShufflePhotos = onShufflePhotos,
            onOpenPhotoCollectionManager = onOpenPhotoCollectionManager,
            onRequestDeleteAllPhotos = { pendingDeleteAllKind = WallpaperCollectionKind.PHOTOS },
            onSelectPhotoTarget = onSetPhotoShuffleTarget,
            onUploadVideo = onUploadVideo,
            onSelectSavedVideos = onSelectSavedVideos,
            onShuffleVideos = onShuffleVideos,
            onOpenVideoCollectionManager = onOpenVideoCollectionManager,
            onRequestDeleteAllVideos = { pendingDeleteAllKind = WallpaperCollectionKind.VIDEOS },
            onSelectVideoTarget = onSetVideoShuffleTarget,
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
            useStaticVideoPreview = forceStaticVideoPreviews || !dynamicWeatherEffectsEnabled || weatherPreviewSharesActiveVideo,
            onToggleDynamicWeatherEffects = onToggleDynamicWeatherEffects,
            onCyclePreviewWeather = onCyclePreviewWeather,
            onCyclePreviewLight = onCyclePreviewLight,
            onRequestWeatherPermission = onRequestWeatherPermission,
        )

        // Always-Visible Dusk / Dawn Filter Offset & Start/Stop Time Preview Card
        TwilightOffsetPreviewCard(
            offsetMinutes = hubState.twilightOffsetMinutes,
            weatherState = displayedWeatherState,
            cachedSunriseMinutes = hubState.cachedSunriseMinutes,
            cachedSunsetMinutes = hubState.cachedSunsetMinutes,
            accentColor = accentColor,
            wallpaperLuminance = displayedWallpaperLuminance,
            isAdaptiveNightActive = displayedIsAdaptiveNightActive,
            isBusy = isBusy,
            onSelectOffset = onSetTwilightOffsetMinutes,
        )
    }

    val confirmDeleteKind = pendingDeleteAllKind
    if (confirmDeleteKind != null) {
        val count = if (confirmDeleteKind == WallpaperCollectionKind.PHOTOS) {
            hubState.photoPoolPaths.size
        } else {
            hubState.effectiveVideoPaths().size
        }
        DeleteAllCollectionConfirmDialog(
            kind = confirmDeleteKind,
            itemCount = count,
            onConfirm = {
                pendingDeleteAllKind = null
                if (confirmDeleteKind == WallpaperCollectionKind.PHOTOS) {
                    onClearSavedPhotos()
                } else {
                    onClearSavedVideos()
                }
            },
            onDismiss = { pendingDeleteAllKind = null },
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
                    style = MaterialTheme.typography.titleSmall,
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
    hubState: WallpaperHubState,
    weatherState: WeatherState,
    accentColor: Color,
    weatherOverlayProfile: WeatherVisualProfile?,
    weatherOverlayIsPreviewOverride: Boolean,
    weatherTimeMeta: WeatherOverlayTimeMeta,
    isPreviewAnimating: Boolean,
    homeUsesStaticVideoPreview: Boolean = false,
    lockUsesStaticVideoPreview: Boolean,
    isBusy: Boolean,
    onPickDirectHome: () -> Unit,
    onPickDirectLock: () -> Unit,
    onClearSlot: (WallpaperTarget) -> Unit,
) {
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
            hubState = hubState,
            weatherState = weatherState,
            accentColor = accentColor,
            weatherOverlayProfile = weatherOverlayProfile,
            weatherOverlayIsPreviewOverride = weatherOverlayIsPreviewOverride,
            weatherTimeMeta = weatherTimeMeta,
            isPreviewAnimating = isPreviewAnimating,
            useStaticVideoPreview = homeUsesStaticVideoPreview,
            onClick = if (!isBusy) onPickDirectHome else null,
            onClear = clearHome,
            modifier = Modifier
                .weight(1f)
                .testTag("wallpaper_preview_card_home"),
        )

        WallpaperSlotPreviewCard(
            title = stringResource(R.string.wallpaper_lock_screen_label),
            icon = Icons.Outlined.Lock,
            spec = lockSpec,
            hubState = hubState,
            weatherState = weatherState,
            accentColor = accentColor,
            isPreviewAnimating = isPreviewAnimating,
            isLockScreen = true,
            useStaticVideoPreview = lockUsesStaticVideoPreview,
            onClick = if (!isBusy) onPickDirectLock else null,
            onClear = clearLock,
            modifier = Modifier
                .weight(1f)
                .testTag("wallpaper_preview_card_lock"),
        )
    }
}

private fun resolveDisplayedCardBadgeAndTarget(
    itemCount: Int,
    homeTracksSource: Boolean,
    lockTracksSource: Boolean,
): Pair<Boolean, WallpaperTarget?> {
    val activeTarget = when {
        homeTracksSource && lockTracksSource -> WallpaperTarget.BOTH
        homeTracksSource -> WallpaperTarget.HOME
        lockTracksSource -> WallpaperTarget.LOCK
        else -> null
    }
    return if (activeTarget != null && itemCount > 0) {
        true to activeTarget
    } else {
        false to null
    }
}

@Composable
private fun WallpaperSourceSelectorRow(
    homeSpec: WallpaperSlotSpec,
    lockSpec: WallpaperSlotSpec,
    hubState: WallpaperHubState,
    accentColor: Color,
    isBusy: Boolean,
    onUploadPhoto: () -> Unit,
    onSelectSavedPhotos: () -> Unit,
    onShufflePhotos: () -> Unit,
    onOpenPhotoCollectionManager: () -> Unit,
    onRequestDeleteAllPhotos: () -> Unit,
    onSelectPhotoTarget: (WallpaperTarget) -> Unit,
    onUploadVideo: () -> Unit,
    onSelectSavedVideos: () -> Unit,
    onShuffleVideos: () -> Unit,
    onOpenVideoCollectionManager: () -> Unit,
    onRequestDeleteAllVideos: () -> Unit,
    onSelectVideoTarget: (WallpaperTarget) -> Unit,
) {
    val homeTracksPhoto = homeSpec.tracksHubSource && homeSpec.kind == WallpaperKind.PHOTO
    val lockTracksPhoto = lockSpec.tracksHubSource && lockSpec.kind == WallpaperKind.PHOTO
    val homeTracksVideo = homeSpec.tracksHubSource && homeSpec.kind == WallpaperKind.VIDEO
    val lockTracksVideo = lockSpec.tracksHubSource && lockSpec.kind == WallpaperKind.VIDEO
    val isPhotosSelected = hubState.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS &&
        (homeTracksPhoto || lockTracksPhoto)
    val isVideoSelected = hubState.sourceKind == WallpaperSourceKind.VIDEO &&
        (homeTracksVideo || lockTracksVideo)
    val photoCount = hubState.photoPoolPaths.size
    val videoCount = hubState.effectiveVideoPaths().size
    val (showPhotoModeBadge, displayedPhotoTarget) = resolveDisplayedCardBadgeAndTarget(
        itemCount = photoCount,
        homeTracksSource = homeTracksPhoto,
        lockTracksSource = lockTracksPhoto,
    )
    val (showVideoModeBadge, displayedVideoTarget) = resolveDisplayedCardBadgeAndTarget(
        itemCount = videoCount,
        homeTracksSource = homeTracksVideo,
        lockTracksSource = lockTracksVideo,
    )

    val onPhotoCardClick = remember(isPhotosSelected, photoCount, onSelectSavedPhotos, onUploadPhoto, onOpenPhotoCollectionManager) {
        {
            when {
                photoCount == 0 -> onUploadPhoto()
                !isPhotosSelected -> onSelectSavedPhotos()
                else -> onOpenPhotoCollectionManager()
            }
        }
    }
    val onVideoCardClick = remember(isVideoSelected, videoCount, onSelectSavedVideos, onUploadVideo, onOpenVideoCollectionManager) {
        {
            when {
                videoCount == 0 -> onUploadVideo()
                !isVideoSelected -> onSelectSavedVideos()
                else -> onOpenVideoCollectionManager()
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
        CollectionSourceCard(
            kind = WallpaperCollectionKind.PHOTOS,
            title = stringResource(R.string.wallpaper_upload_photo),
            icon = Icons.Outlined.PhotoLibrary,
            itemCount = photoCount,
            showModeBadge = showPhotoModeBadge,
            isSolarShuffle = hubState.isPhotoSolarShuffle,
            selected = isPhotosSelected,
            selectedTarget = displayedPhotoTarget,
            accentColor = accentColor,
            enabled = !isBusy,
            onCardClick = onPhotoCardClick,
            onSelectTarget = onSelectPhotoTarget,
            onShuffleClick = onShufflePhotos,
            onChangeClick = onOpenPhotoCollectionManager,
            onDeleteAllClick = onRequestDeleteAllPhotos,
            cardTestTag = "wallpaper_upload_photo_btn",
            targetTestTagPrefix = "wallpaper_photo_target",
            shuffleTestTag = "wallpaper_photo_shuffle_btn",
            changeTestTag = "wallpaper_photo_change_btn",
            deleteAllTestTag = "wallpaper_photo_delete_all_btn",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )

        CollectionSourceCard(
            kind = WallpaperCollectionKind.VIDEOS,
            title = stringResource(R.string.wallpaper_upload_video),
            icon = Icons.Outlined.VideoLibrary,
            itemCount = videoCount,
            showModeBadge = showVideoModeBadge,
            isSolarShuffle = hubState.isVideoSolarShuffle,
            selected = isVideoSelected,
            selectedTarget = displayedVideoTarget,
            accentColor = accentColor,
            enabled = !isBusy,
            onCardClick = onVideoCardClick,
            onSelectTarget = onSelectVideoTarget,
            onShuffleClick = onShuffleVideos,
            onChangeClick = onOpenVideoCollectionManager,
            onDeleteAllClick = onRequestDeleteAllVideos,
            cardTestTag = "wallpaper_upload_video_btn",
            targetTestTagPrefix = "wallpaper_video_target",
            shuffleTestTag = "wallpaper_video_shuffle_btn",
            changeTestTag = "wallpaper_video_change_btn",
            deleteAllTestTag = "wallpaper_video_delete_all_btn",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun CollectionSourceCard(
    kind: WallpaperCollectionKind,
    title: String,
    icon: ImageVector,
    itemCount: Int,
    showModeBadge: Boolean,
    isSolarShuffle: Boolean,
    selected: Boolean,
    selectedTarget: WallpaperTarget?,
    accentColor: Color,
    enabled: Boolean,
    onCardClick: () -> Unit,
    onSelectTarget: (WallpaperTarget) -> Unit,
    onShuffleClick: () -> Unit,
    onChangeClick: () -> Unit,
    onDeleteAllClick: () -> Unit,
    cardTestTag: String,
    targetTestTagPrefix: String,
    shuffleTestTag: String,
    changeTestTag: String,
    deleteAllTestTag: String,
    modifier: Modifier = Modifier,
) {
    val countLabel = formatCollectionCount(kind = kind, count = itemCount)
    val canShuffle = enabled && itemCount > 1
    val canDeleteAll = enabled && itemCount > 0

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = SourceTileShape,
        contentPadding = PaddingValues(12.dp),
        onClick = if (enabled) onCardClick else null,
        modifier = modifier
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, accentColor, SourceTileShape)
                } else {
                    Modifier
                },
            )
            .testTag(cardTestTag),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize(),
        ) {
            // Top section: icon, selection check, title, item count, subtle mode badge
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = if (selected) 0.24f else 0.14f)),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                    ),
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                    ),
                    color = VeilMutedSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (showModeBadge) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSolarShuffle) {
                            accentColor.copy(alpha = 0.16f)
                        } else {
                            Color.White.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(
                            width = 0.75.dp,
                            color = if (isSolarShuffle) accentColor.copy(alpha = 0.35f) else VeilHairline,
                        ),
                    ) {
                        Text(
                            text = stringResource(
                                if (isSolarShuffle) {
                                    R.string.wallpaper_mode_solar_shuffle
                                } else {
                                    R.string.wallpaper_mode_pinned
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                            ),
                            color = if (isSolarShuffle) accentColor else VeilMutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Compact Home / Lock / Both shuffle target selector inside each upload card
            ShuffleTargetChipRow(
                sourceTitle = title,
                selectedTarget = selectedTarget,
                accentColor = accentColor,
                enabled = enabled,
                testTagPrefix = targetTestTagPrefix,
                onSelectTarget = onSelectTarget,
            )

            // Compact controls footer: Shuffle (row 1), Change + Delete All (row 2)
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Shuffle button (full card width)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(ControlPillShape)
                        .background(
                            if (canShuffle) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (canShuffle) accentColor.copy(alpha = 0.45f) else VeilHairline,
                            shape = ControlPillShape,
                        )
                        .clickable(enabled = canShuffle, onClick = onShuffleClick)
                        .alpha(if (canShuffle) 1f else 0.42f)
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag(shuffleTestTag),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = if (canShuffle) accentColor else VeilMutedSilver,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.wallpaper_action_shuffle),
                            style = MaterialTheme.typography.labelSmall,
                            color = VeilSilver,
                            maxLines = 1,
                        )
                    }
                }

                // Change + Delete All compact row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(ControlPillShape)
                            .background(Color.White.copy(alpha = 0.07f))
                            .border(1.dp, VeilHairlineStrong, ControlPillShape)
                            .clickable(enabled = enabled, onClick = onChangeClick)
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag(changeTestTag),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GridView,
                                contentDescription = null,
                                tint = VeilSilver,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.wallpaper_action_change),
                                style = MaterialTheme.typography.labelSmall,
                                color = VeilSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(ControlPillShape)
                            .background(
                                if (canDeleteAll) TrashTint.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f),
                            )
                            .border(
                                width = 1.dp,
                                color = if (canDeleteAll) TrashTint.copy(alpha = 0.35f) else VeilHairline,
                                shape = ControlPillShape,
                            )
                            .clickable(enabled = canDeleteAll, onClick = onDeleteAllClick)
                            .alpha(if (canDeleteAll) 1f else 0.38f)
                            .padding(horizontal = 9.dp, vertical = 7.dp)
                            .testTag(deleteAllTestTag),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.wallpaper_action_delete_all_cd),
                            tint = if (canDeleteAll) TrashTint else VeilMutedSilver,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShuffleTargetChipRow(
    sourceTitle: String,
    selectedTarget: WallpaperTarget?,
    accentColor: Color,
    enabled: Boolean,
    testTagPrefix: String,
    onSelectTarget: (WallpaperTarget) -> Unit,
) {
    val onAccentColor = remember(accentColor) {
        if (accentColor.luminance() > 0.45f) Color(0xFF070C14) else Color.White
    }
    val options = listOf(
        Triple(WallpaperTarget.HOME, R.string.wallpaper_target_chip_home, "home"),
        Triple(WallpaperTarget.LOCK, R.string.wallpaper_target_chip_lock, "lock"),
        Triple(WallpaperTarget.BOTH, R.string.wallpaper_target_chip_both, "both"),
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { (target, labelRes, tagSuffix) ->
            val isSelected = selectedTarget == target
            val label = stringResource(labelRes)
            val cdText = stringResource(R.string.wallpaper_target_selector_cd, sourceTitle, label)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = enabled) { onSelectTarget(target) }
                    .semantics(mergeDescendants = true) {
                        contentDescription = cdText
                    }
                    .testTag("${testTagPrefix}_$tagSuffix"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) accentColor else Color.White.copy(alpha = 0.06f),
                        )
                        .border(
                            width = if (isSelected) 0.dp else 1.dp,
                            color = if (isSelected) Color.Transparent else VeilHairline,
                            shape = RoundedCornerShape(8.dp),
                        ),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                        ),
                        color = if (isSelected) onAccentColor else VeilMutedSilver,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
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
    useStaticVideoPreview: Boolean = false,
    onToggleDynamicWeatherEffects: (Boolean) -> Unit,
    onCyclePreviewWeather: () -> Unit,
    onCyclePreviewLight: () -> Unit = {},
    onRequestWeatherPermission: () -> Unit,
) {
    val usesVideoSurface = previewBackdropSpec.usesLiveVideoSurface() && !useStaticVideoPreview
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
                        style = MaterialTheme.typography.titleSmall,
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
                val safePreviewLightMode = DynamicPreviewLightMode.sanitize(hubState.previewLightMode)
                val isPreviewLightOverride = safePreviewLightMode != DynamicPreviewLightMode.AUTO
                val activePreviewLightLabel = DynamicPreviewLightMode.label(safePreviewLightMode)
                val liveStatusText = when {
                    isPreviewOverride || isPreviewLightOverride -> {
                        val previewSummary = buildString {
                            append(activePreviewLabel)
                            if (isPreviewLightOverride) {
                                append(" • ")
                                append(activePreviewLightLabel)
                            }
                        }
                        "Previewing $previewSummary • ${hubState.activeSourceSummary()}"
                    }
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
                            val previewFallbackTopLuma = LocalWallpaperLuminanceSampler.current?.topSkyLuminance
                                ?: TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
                            val previewTopLuminance = rememberActiveTopLuminance(
                                spec = previewBackdropSpec,
                                fallbackTopLuminance = previewFallbackTopLuma,
                                hubState = hubState,
                                weatherState = weatherState,
                            )
                            val previewOverallBrightness = rememberEffectiveWallpaperBrightness(
                                spec = previewBackdropSpec,
                                fallbackBrightness = wallpaperLuminance,
                                hubState = hubState,
                                weatherState = weatherState,
                            )
                            val isPreviewStorm = activeWeatherProfile == WeatherVisualProfile.HEAVY_STORM
                            val isPreviewRainOrStorm = activeWeatherProfile == WeatherVisualProfile.LIGHT_RAIN || isPreviewStorm
                            val previewUsesAgslRain = isPreviewRainOrStorm &&
                                GlassPaneRainShader.isSupported() &&
                                previewBackdropSpec.kind != WallpaperKind.SYSTEM
                            val previewNightAttenuation = StormLightningRules.computeNightAttenuation(
                                LocalAdaptiveContrast.current,
                            )
                            val previewClock = rememberGlassPaneWeatherClock(
                                isPlaying = isPreviewAnimating && previewUsesAgslRain,
                                stormIntensity = if (previewUsesAgslRain && isPreviewStorm) 1f else 0f,
                                topLuminance = previewTopLuminance,
                                nightAttenuation = previewNightAttenuation,
                            )
                            val (previewSunriseMinutes, previewSunsetMinutes) =
                                TwilightScheduleResolver.resolveSunMinutes(
                                    weatherState = weatherState,
                                    cachedSunriseMinutes = hubState.cachedSunriseMinutes,
                                    cachedSunsetMinutes = hubState.cachedSunsetMinutes,
                                )
                            val previewDimmingStrength = rememberAdaptiveNightDimmingStrength(
                                brightnessScore = AdaptiveNightDimming.resolveActiveBrightnessScore(
                                    spec = previewBackdropSpec,
                                    hubState = hubState,
                                ),
                                sunriseMinutes = previewSunriseMinutes,
                                sunsetMinutes = previewSunsetMinutes,
                                isPlaying = isPreviewAnimating,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .glassPaneRainEffect(
                                        clockState = previewClock,
                                        intensity = if (previewUsesAgslRain) 1f else 0f,
                                        topLuminance = previewTopLuminance,
                                        overallBrightness = previewOverallBrightness,
                                        storminess = if (isPreviewStorm) 1f else 0f,
                                    ),
                            ) {
                                WallpaperSpecCanvas(
                                    spec = previewBackdropSpec,
                                    isPlaying = isPreviewAnimating,
                                    maxDecodeDimensionPx = LIVE_WEATHER_THUMB_MAX_DECODE_PX,
                                    hubState = hubState,
                                    weatherState = weatherState,
                                    enableAdaptiveNightDimming = false,
                                    suppressInternalRainEffect = previewUsesAgslRain,
                                    useStaticVideoPreview = useStaticVideoPreview,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (previewUsesAgslRain) {
                                    RainStormBehindGlassCanvas(
                                        clockState = previewClock,
                                        rainIntensity = 1f,
                                        stormIntensity = if (isPreviewStorm) 1f else 0f,
                                        topLuminance = previewTopLuminance,
                                        overallBrightness = previewOverallBrightness,
                                        sunriseMinutes = previewSunriseMinutes,
                                        sunsetMinutes = previewSunsetMinutes,
                                        twilightOffsetMinutes = hubState.twilightOffsetMinutes,
                                        previewLightMode = safePreviewLightMode,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            DynamicWeatherOverlay(
                                profile = activeWeatherProfile,
                                enabled = isPreviewAnimating,
                                alpha = 1f,
                                isDay = weatherTimeMeta.isDay,
                                sunriseTimeIso = weatherTimeMeta.sunriseTimeIso,
                                sunsetTimeIso = weatherTimeMeta.sunsetTimeIso,
                                cachedSunriseMinutes = hubState.cachedSunriseMinutes,
                                cachedSunsetMinutes = hubState.cachedSunsetMinutes,
                                twilightOffsetMinutes = hubState.twilightOffsetMinutes,
                                previewLightMode = safePreviewLightMode,
                                isPreviewOverride = isPreviewOverride,
                                topLuminance = previewTopLuminance,
                                overallWallpaperBrightness = previewOverallBrightness,
                                rainShaderAppliedOnBackdrop = previewUsesAgslRain,
                                adaptiveNightDimmingStrength = previewDimmingStrength,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = liveStatusText,
                                style = MaterialTheme.typography.bodySmall,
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
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            VeilPillButton(
                                onClick = onCyclePreviewLight,
                                enabled = !isBusy,
                                selected = isPreviewLightOverride,
                                tier = VeilSurfaceTier.SUBTLE,
                                wallpaperLuminance = wallpaperLuminance,
                                isAdaptiveNightActive = isAdaptiveNightActive,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wallpaper_preview_light_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.wallpaper_preview_light_prefix,
                                        activePreviewLightLabel,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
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
private fun TwilightOffsetPreviewCard(
    offsetMinutes: Int,
    weatherState: WeatherState,
    cachedSunriseMinutes: Int?,
    cachedSunsetMinutes: Int?,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    isBusy: Boolean,
    onSelectOffset: (Int) -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val isForegroundInteractive by com.example.ui.rememberIsForegroundInteractive()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isForegroundInteractive) {
        nowMs = System.currentTimeMillis()
        if (!isForegroundInteractive) return@LaunchedEffect
        while (true) {
            delay(TWILIGHT_CLOCK_REFRESH_MS)
            nowMs = System.currentTimeMillis()
        }
    }

    val safeOffset = TwilightScheduleResolver.sanitizeOffsetMinutes(offsetMinutes)
    val snapshot = remember(
        weatherState,
        cachedSunriseMinutes,
        cachedSunsetMinutes,
        safeOffset,
        nowMs,
    ) {
        TwilightScheduleResolver.resolveSnapshot(
            weatherState = weatherState,
            cachedSunriseMinutes = cachedSunriseMinutes,
            cachedSunsetMinutes = cachedSunsetMinutes,
            offsetMinutes = safeOffset,
            nowMs = nowMs,
        )
    }

    val onAccentColor = remember(accentColor) {
        if (accentColor.luminance() > 0.45f) Color(0xFF070C14) else Color.White
    }
    val dawnRange = remember(snapshot.dawnStartMinutes, snapshot.dawnEndMinutes, is24Hour) {
        "${TwilightScheduleResolver.formatClockMinutes(snapshot.dawnStartMinutes, is24Hour)} – " +
            TwilightScheduleResolver.formatClockMinutes(snapshot.dawnEndMinutes, is24Hour)
    }
    val duskRange = remember(snapshot.duskStartMinutes, snapshot.duskEndMinutes, is24Hour) {
        "${TwilightScheduleResolver.formatClockMinutes(snapshot.duskStartMinutes, is24Hour)} – " +
            TwilightScheduleResolver.formatClockMinutes(snapshot.duskEndMinutes, is24Hour)
    }
    val mutedColor = LocalContentColor.current.copy(alpha = 0.68f)

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .testTag("twilight_offset_preview_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Header + Source Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.twilight_offset_title),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (snapshot.isLiveSunTimes) {
                        accentColor.copy(alpha = 0.14f)
                    } else {
                        Color.White.copy(alpha = 0.06f)
                    },
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = if (snapshot.isLiveSunTimes) accentColor.copy(alpha = 0.36f) else VeilHairline,
                    ),
                    modifier = Modifier.testTag("twilight_source_pill"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        if (snapshot.isLiveSunTimes) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accentColor),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .border(1.1.dp, mutedColor, CircleShape),
                            )
                        }
                        Text(
                            text = stringResource(
                                if (snapshot.isLiveSunTimes) {
                                    R.string.twilight_source_live
                                } else {
                                    R.string.twilight_source_cached
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                            ),
                            color = if (snapshot.isLiveSunTimes) accentColor else mutedColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Single horizontal row of 5 chips: Off, ±30m, ±60m, ±90m, ±120m
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TwilightScheduleResolver.ALLOWED_OFFSETS.forEach { option ->
                    val selected = safeOffset == option
                    val label = if (option == 0) {
                        stringResource(R.string.twilight_offset_off)
                    } else {
                        TwilightScheduleResolver.offsetLabel(option)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(enabled = !isBusy) {
                                nowMs = System.currentTimeMillis()
                                onSelectOffset(option)
                            }
                            .testTag("twilight_offset_chip_$option"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) accentColor else Color.White.copy(alpha = 0.06f),
                                )
                                .border(
                                    width = if (selected) 0.dp else 1.dp,
                                    color = if (selected) Color.Transparent else VeilHairline,
                                    shape = RoundedCornerShape(10.dp),
                                ),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (selected) onAccentColor else LocalContentColor.current.copy(alpha = 0.86f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Two compact monospace/tabular rows for Dawn & Dusk start – end times + Active/Inactive dots
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.04f),
                border = BorderStroke(1.dp, VeilHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TwilightWindowRow(
                        label = stringResource(R.string.twilight_window_dawn),
                        timeRange = dawnRange,
                        isActive = snapshot.isDawnActive,
                        testTag = "twilight_row_dawn",
                    )
                    HorizontalDivider(color = VeilHairline.copy(alpha = 0.65f))
                    TwilightWindowRow(
                        label = stringResource(R.string.twilight_window_dusk),
                        timeRange = duskRange,
                        isActive = snapshot.isDuskActive,
                        testTag = "twilight_row_dusk",
                    )
                }
            }
        }
    }
}

@Composable
private fun TwilightWindowRow(
    label: String,
    timeRange: String,
    isActive: Boolean,
    testTag: String,
) {
    val statusText = stringResource(
        if (isActive) R.string.twilight_status_active else R.string.twilight_status_inactive,
    )
    val cdText = stringResource(R.string.twilight_status_cd, label, statusText)
    val dimDotColor = LocalContentColor.current.copy(alpha = 0.25f)
    val labelColor = if (isActive) {
        LocalContentColor.current
    } else {
        LocalContentColor.current.copy(alpha = 0.72f)
    }
    val timeColor = if (isActive) {
        TwilightAmberActive
    } else {
        LocalContentColor.current.copy(alpha = 0.82f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$cdText, $timeRange"
            }
            .testTag(testTag),
    ) {
        Canvas(
            modifier = Modifier
                .size(14.dp)
                .testTag("${testTag}_status_dot"),
        ) {
            if (isActive) {
                drawCircle(
                    color = TwilightAmberActive.copy(alpha = 0.28f),
                    radius = size.minDimension * 0.5f,
                )
                drawCircle(
                    color = TwilightAmberActive,
                    radius = size.minDimension * 0.27f,
                )
            } else {
                drawCircle(
                    color = dimDotColor,
                    radius = size.minDimension * 0.25f,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                ),
                color = labelColor,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                ),
                color = if (isActive) TwilightAmberActive else LocalContentColor.current.copy(alpha = 0.42f),
                maxLines = 1,
                softWrap = false,
            )
        }

        Text(
            text = timeRange,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum",
            ),
            color = timeColor,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = Modifier.testTag("${testTag}_range"),
        )
    }
}

@Composable
private fun WallpaperSlotPreviewCard(
    title: String,
    icon: ImageVector,
    spec: WallpaperSlotSpec,
    hubState: WallpaperHubState,
    weatherState: WeatherState,
    accentColor: Color,
    isPreviewAnimating: Boolean,
    onClick: (() -> Unit)?,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    isLockScreen: Boolean = false,
    useStaticVideoPreview: Boolean = false,
    weatherOverlayProfile: WeatherVisualProfile? = null,
    weatherOverlayIsPreviewOverride: Boolean = false,
    weatherTimeMeta: WeatherOverlayTimeMeta = WeatherOverlayTimeMeta(),
) {
    val isDirectOverride = !spec.tracksHubSource &&
        (spec.kind == WallpaperKind.PHOTO || spec.kind == WallpaperKind.VIDEO)
    val kindLabel = when {
        spec.kind == WallpaperKind.PHOTO && isDirectOverride -> stringResource(R.string.wallpaper_kind_photo_direct)
        spec.kind == WallpaperKind.VIDEO && isDirectOverride -> stringResource(R.string.wallpaper_kind_video_direct)
        spec.kind == WallpaperKind.PHOTO -> stringResource(R.string.wallpaper_kind_photo)
        spec.kind == WallpaperKind.VIDEO -> stringResource(R.string.wallpaper_kind_video)
        spec.kind == WallpaperKind.DARK_GRADIENT -> stringResource(R.string.wallpaper_kind_dark_gradient)
        else -> stringResource(R.string.wallpaper_kind_system)
    }
    val pickContentDescription = stringResource(R.string.wallpaper_preview_pick_cd, title)
    val usesVideoSurface = spec.usesLiveVideoSurface() && !useStaticVideoPreview
    val layerCompositingStrategy = if (usesVideoSurface) {
        CompositingStrategy.Auto
    } else {
        CompositingStrategy.Offscreen
    }

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        contentPadding = PaddingValues(8.dp),
        onClick = onClick,
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = layerCompositingStrategy
            }
            .semantics {
                contentDescription = pickContentDescription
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
                    style = MaterialTheme.typography.labelLarge,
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
                val cardFallbackTopLuma = LocalWallpaperLuminanceSampler.current?.topSkyLuminance
                    ?: TopLuminanceWeatherRules.DEFAULT_TOP_LUMINANCE
                val cardTopLuminance = rememberActiveTopLuminance(
                    spec = spec,
                    fallbackTopLuminance = cardFallbackTopLuma,
                    hubState = hubState,
                    weatherState = weatherState,
                )
                val cardOverallBrightness = rememberEffectiveWallpaperBrightness(
                    spec = spec,
                    fallbackBrightness = cardFallbackTopLuma,
                    hubState = hubState,
                    weatherState = weatherState,
                )
                val cardIsStorm = weatherOverlayProfile == WeatherVisualProfile.HEAVY_STORM
                val cardIsRainOrStorm = weatherOverlayProfile == WeatherVisualProfile.LIGHT_RAIN || cardIsStorm
                val cardUsesAgslRain = cardIsRainOrStorm &&
                    GlassPaneRainShader.isSupported() &&
                    spec.kind != WallpaperKind.SYSTEM
                val cardNightAttenuation = StormLightningRules.computeNightAttenuation(
                    LocalAdaptiveContrast.current,
                )
                val cardClock = rememberGlassPaneWeatherClock(
                    isPlaying = isPreviewAnimating && cardUsesAgslRain,
                    stormIntensity = if (cardUsesAgslRain && cardIsStorm) 1f else 0f,
                    topLuminance = cardTopLuminance,
                    nightAttenuation = cardNightAttenuation,
                )

                val (cardSunriseMinutes, cardSunsetMinutes) =
                    TwilightScheduleResolver.resolveSunMinutes(
                        weatherState = weatherState,
                        cachedSunriseMinutes = hubState.cachedSunriseMinutes,
                        cachedSunsetMinutes = hubState.cachedSunsetMinutes,
                    )
                val cardOverlayDimmingStrength = if (spec.kind != WallpaperKind.SYSTEM && weatherOverlayProfile != null) {
                    rememberAdaptiveNightDimmingStrength(
                        brightnessScore = AdaptiveNightDimming.resolveActiveBrightnessScore(
                            spec = spec,
                            hubState = hubState,
                        ),
                        sunriseMinutes = cardSunriseMinutes,
                        sunsetMinutes = cardSunsetMinutes,
                        isPlaying = isPreviewAnimating,
                    )
                } else {
                    0f
                }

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
                        Text(
                            text = stringResource(R.string.wallpaper_preview_tap_to_pick),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .glassPaneRainEffect(
                                clockState = cardClock,
                                intensity = if (cardUsesAgslRain) 1f else 0f,
                                topLuminance = cardTopLuminance,
                                overallBrightness = cardOverallBrightness,
                                storminess = if (cardIsStorm) 1f else 0f,
                            ),
                    ) {
                        WallpaperSpecCanvas(
                            spec = spec,
                            isPlaying = isPreviewAnimating,
                            maxDecodeDimensionPx = PREVIEW_CARD_MAX_DECODE_PX,
                            isLockScreen = isLockScreen,
                            hubState = hubState,
                            weatherState = weatherState,
                            enableAdaptiveNightDimming = weatherOverlayProfile == null,
                            suppressInternalRainEffect = cardUsesAgslRain,
                            useStaticVideoPreview = useStaticVideoPreview,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (cardUsesAgslRain) {
                            RainStormBehindGlassCanvas(
                                clockState = cardClock,
                                rainIntensity = 1f,
                                stormIntensity = if (cardIsStorm) 1f else 0f,
                                topLuminance = cardTopLuminance,
                                overallBrightness = cardOverallBrightness,
                                sunriseMinutes = cardSunriseMinutes,
                                sunsetMinutes = cardSunsetMinutes,
                                twilightOffsetMinutes = hubState.twilightOffsetMinutes,
                                previewLightMode = hubState.previewLightMode,
                                isLockScreen = isLockScreen,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                if (weatherOverlayProfile != null) {
                    DynamicWeatherOverlay(
                        profile = weatherOverlayProfile,
                        enabled = isPreviewAnimating,
                        alpha = 1f,
                        isDay = weatherTimeMeta.isDay,
                        sunriseTimeIso = weatherTimeMeta.sunriseTimeIso,
                        sunsetTimeIso = weatherTimeMeta.sunsetTimeIso,
                        cachedSunriseMinutes = hubState.cachedSunriseMinutes,
                        cachedSunsetMinutes = hubState.cachedSunsetMinutes,
                        twilightOffsetMinutes = hubState.twilightOffsetMinutes,
                        previewLightMode = hubState.previewLightMode,
                        isPreviewOverride = weatherOverlayIsPreviewOverride,
                        isLockScreen = isLockScreen,
                        topLuminance = cardTopLuminance,
                        overallWallpaperBrightness = cardOverallBrightness,
                        rainShaderAppliedOnBackdrop = cardUsesAgslRain,
                        adaptiveNightDimmingStrength = cardOverlayDimmingStrength,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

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
