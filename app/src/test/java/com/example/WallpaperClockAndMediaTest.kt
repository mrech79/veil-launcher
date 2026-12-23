package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.session.PlaybackState
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.data.MediaPlaybackRepository
import com.example.data.OpenMeteoResponse
import com.example.data.SessionSelectionCandidate
import com.example.data.SpotifyAppRemoteController
import com.example.data.SpotifyConnectionState
import com.example.data.SpotifyDevice
import com.example.data.WallpaperConfigStore
import com.example.data.formatSpotifyConnectionErrorMessage
import com.example.data.selectPreferredSpotifyDevice
import com.example.data.wakeSpotifyInBackground
import com.example.model.BuiltInWidgetId
import com.example.model.ClockStyleId
import com.example.model.DailyWeatherForecast
import com.example.model.DualWallpaperConfig
import com.example.model.DynamicPreviewWeatherMode
import com.example.model.LauncherPreferences
import com.example.model.SeasonalAtmospherePreset
import com.example.model.SeasonalDynamicWeatherMapper
import com.example.model.SeasonalWallpaperConfig
import com.example.model.SeasonalWeatherCatalog
import com.example.model.SeasonalWeatherType
import com.example.model.SurfaceStyleId
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperShuffleResolver
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperSourceKind
import com.example.model.WeatherState
import com.example.model.WidgetAppearanceMode
import com.example.service.VeilWallpaperService
import com.example.ui.LauncherViewModel
import com.example.ui.components.LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE
import com.example.ui.components.MAX_DUSK_DAWN_PROGRESSION_ALPHA
import com.example.ui.components.WeatherVisualProfile
import com.example.ui.components.clampDuskDawnProgression
import com.example.ui.components.computeEffectiveDuskDawnAlpha
import com.example.ui.components.extractFlipClockTimeParts
import com.example.ui.components.formatCityLabels
import com.example.ui.components.formatCompactDegree
import com.example.ui.components.formatWindCardinal
import com.example.ui.components.formatWindSummary
import com.example.ui.components.mapWeatherToProfile
import com.example.ui.components.resolveClockPalette
import com.example.ui.components.resolveNextFourForecastDays
import com.example.ui.components.resolveWeatherVisualProfile
import com.example.ui.components.shortWeatherConditionLabel
import com.example.ui.components.twilightAttenuationForProfile
import com.example.wallpaper.TopLuminanceWeatherRules
import com.example.wallpaper.TwilightAtmosphereRules
import com.example.ui.resolveBedtimeSpotifyDismissedFlag
import com.example.ui.screens.HOME_ALIGNED_SCALE
import com.example.ui.screens.HOME_DRAG_FINGER_LIFT_DP
import com.example.ui.screens.HOME_GRID_COLUMNS
import com.example.ui.screens.HOME_GRID_ROWS
import com.example.ui.screens.computeFreeformMediaPlayerBounds
import com.example.ui.screens.isHomeGridFolderItem
import com.example.ui.screens.isHomeGridWidgetItem
import com.example.ui.screens.shouldShowBedtimeSpotifyButton
import com.example.ui.screens.snapToHomeGrid5x8
import com.example.ui.theme.AdaptiveContrastState
import com.example.wallpaper.SeasonalWallpaperEngine
import com.example.wallpaper.WallpaperMediaManager
import com.squareup.moshi.Moshi
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WallpaperClockAndMediaTest {

  @Test
  fun `clock palette supports follow theme translucent glass and custom tint modes`() {
    val normalContrast = AdaptiveContrastState()
    val redPalette = resolveClockPalette(
      clockDarkTranslucent = false,
      clockWidgetColorArgb = null,
      labelFontColorArgb = null,
      adaptiveContrast = normalContrast,
      widgetAppearanceMode = WidgetAppearanceMode.CUSTOM_TINT,
    )
    assertFalse(redPalette.isLightCard)
    assertEquals(Color.White, redPalette.cardForeground)
    assertEquals(Color(0xFFF6F6F6), redPalette.dialFace)
    assertEquals(Color(0xFF15171C), redPalette.dialTickAndHands)

    val whitePalette = resolveClockPalette(
      clockDarkTranslucent = false,
      clockWidgetColorArgb = 0xFFFFFFFFL,
      labelFontColorArgb = null,
      adaptiveContrast = normalContrast,
      widgetAppearanceMode = WidgetAppearanceMode.CUSTOM_TINT,
    )
    assertTrue(whitePalette.isLightCard)
    assertEquals(Color(0xFF12151C), whitePalette.cardForeground)
    assertEquals(Color(0xFF151922), whitePalette.dialFace)
    assertEquals(Color.White, whitePalette.dialTickAndHands)

    val translucentPalette = resolveClockPalette(
      clockDarkTranslucent = true,
      clockWidgetColorArgb = 0xFFFFFFFFL,
      labelFontColorArgb = null,
      adaptiveContrast = normalContrast,
      widgetAppearanceMode = WidgetAppearanceMode.TRANSLUCENT_GLASS,
    )
    assertTrue(translucentPalette.isDarkTranslucent)
    assertEquals(Color(0x9207111C), translucentPalette.cardBackground)
    assertTrue(translucentPalette.openTextForeground.luminance() >= 0.7f)

    val followLightTheme = resolveClockPalette(
      adaptiveContrast = normalContrast,
      widgetAppearanceMode = WidgetAppearanceMode.FOLLOW_THEME,
      surfaceStyle = SurfaceStyleId.LIGHT_TRANSLUCENT,
    )
    assertTrue(followLightTheme.isLightCard)
    assertTrue(followLightTheme.cardForeground.luminance() < 0.2f)
  }

  @Test
  fun `clock styles omit legacy and removed styles without duplicates and weather defaults to fahrenheit`() {
    assertTrue(LauncherPreferences().useFahrenheit)
    assertEquals(8, ClockStyleId.allIds.size)
    assertEquals(8, ClockStyleId.allIds.distinct().size)
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.LEGACY_GHOST_BLOCK))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.LEGACY_EDITORIAL_CARD))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.LEGACY_SPLIT_CAPSULE))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.DIGITAL_FORECAST_CARD))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.BOLD_NUMERIC_DAY))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.CHRONO_MONO))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.STACKED_THIN))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.COMPACT_FLIP_GLASS_CARD))
    assertEquals(ClockStyleId.FLIP_FORECAST_CARD, ClockStyleId.resolveActiveStyleId(ClockStyleId.COMPACT_FLIP_GLASS_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.ANALOG_FORECAST_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.FLIP_FORECAST_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.CONVEX_FLIP_GLASS_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.STACKED_SOFT))
    assertTrue(BuiltInWidgetId.allIds.contains(BuiltInWidgetId.FOUR_DAY_FORECAST))
  }

  @Test
  fun `wallpaper formatter scales cover and contain rectangles and formats target bitmap dimensions`() {
    val coverLandscapeIntoPortrait = WallpaperMediaManager.computeScaledDrawRect(
      srcW = 1920,
      srcH = 1080,
      targetW = 1080,
      targetH = 2340,
      fitMode = WallpaperFitMode.COVER,
    )
    assertEquals(2340f, coverLandscapeIntoPortrait.height(), 0.5f)
    assertTrue(coverLandscapeIntoPortrait.width() > 1080f)
    assertTrue(coverLandscapeIntoPortrait.left < 0f)

    val containLandscapeIntoPortrait = WallpaperMediaManager.computeScaledDrawRect(
      srcW = 1920,
      srcH = 1080,
      targetW = 1080,
      targetH = 2340,
      fitMode = WallpaperFitMode.CONTAIN,
    )
    assertEquals(1080f, containLandscapeIntoPortrait.width(), 0.5f)
    assertEquals(607.5f, containLandscapeIntoPortrait.height(), 1.0f)
    assertTrue(containLandscapeIntoPortrait.top > 0f)

    val source = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
    val formatted = WallpaperMediaManager.formatBitmapForWallpaper(
      source = source,
      targetW = 108,
      targetH = 234,
      fitMode = WallpaperFitMode.COVER,
    )
    assertEquals(108, formatted.width)
    assertEquals(234, formatted.height)
    source.recycle()
    formatted.recycle()
  }

  @Test
  fun `seasonal wallpaper engine configures and renders all five weather layers smoothly`() {
    val engine = SeasonalWallpaperEngine()
    val outBitmap = Bitmap.createBitmap(360, 720, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(outBitmap)
    val bgBitmap = Bitmap.createBitmap(360, 240, Bitmap.Config.ARGB_8888)

    SeasonalWeatherType.primaryChoices.forEach { weatherType ->
      val config = SeasonalWallpaperConfig(
        fitMode = WallpaperFitMode.COVER,
        slot1 = SeasonalWeatherCatalog.defaultSlot(weatherType),
        slot2 = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.FOG),
        loopDurationSec = 10,
      )
      engine.configure(config, 360, 720)
      engine.renderFrame(canvas, backgroundBitmap = null, dtSec = 0.016f, elapsedSec = 1.2f)
      engine.renderFrame(canvas, backgroundBitmap = bgBitmap, dtSec = 0.016f, elapsedSec = 2.4f)
    }

    bgBitmap.recycle()
    outBitmap.recycle()
  }

  @Test
  fun `dual wallpaper specs persist independently for home and lock screen`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    val homePhoto = WallpaperSlotSpec(
      kind = WallpaperKind.PHOTO,
      mediaPath = "/tmp/home_photo.jpg",
      displayName = "Mountain Dawn",
      fitMode = WallpaperFitMode.COVER,
      updatedAtMs = 1001L,
    )
    val lockSeasonal = WallpaperSlotSpec(
      kind = WallpaperKind.SEASONAL_VIDEO,
      mediaPath = "/tmp/lock_snow.mp4",
      displayName = "Snow + Fog",
      fitMode = WallpaperFitMode.CONTAIN,
      seasonalConfig = SeasonalWallpaperConfig(
        fitMode = WallpaperFitMode.CONTAIN,
        slot1 = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.SNOW),
        slot2 = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.FOG),
        loopDurationSec = 15,
      ),
      updatedAtMs = 2002L,
    )

    repo.setWallpaperSpecs(homeSpec = homePhoto, lockSpec = lockSeasonal)

    val loadedPrefs = repo.preferencesFlow.first()
    assertEquals(WallpaperKind.PHOTO, loadedPrefs.homeWallpaperSpec.kind)
    assertEquals("/tmp/home_photo.jpg", loadedPrefs.homeWallpaperSpec.mediaPath)
    assertEquals(WallpaperKind.SEASONAL_VIDEO, loadedPrefs.lockWallpaperSpec.kind)
    assertEquals("/tmp/lock_snow.mp4", loadedPrefs.lockWallpaperSpec.mediaPath)
    assertEquals(15, loadedPrefs.lockWallpaperSpec.seasonalConfig?.loopDurationSec)

    val mirrored = WallpaperConfigStore.read(context)
    assertEquals(homePhoto.kind, mirrored.home.kind)
    assertEquals(homePhoto.mediaPath, mirrored.home.mediaPath)
    assertEquals(lockSeasonal.kind, mirrored.lock.kind)
    assertEquals(lockSeasonal.mediaPath, mirrored.lock.mediaPath)
  }

  @Test
  fun `media session prioritization picks playing over paused and computes 15s seek math`() {
    val playingOverPaused = MediaPlaybackRepository.selectBestCandidateIndex(
      listOf(
        SessionSelectionCandidate(0, "com.spotify.music", PlaybackState.STATE_PAUSED, 9000L),
        SessionSelectionCandidate(1, "com.audible.application", PlaybackState.STATE_PLAYING, 5000L),
      ),
    )
    assertEquals(1, playingOverPaused)

    val recentPaused = MediaPlaybackRepository.selectBestCandidateIndex(
      listOf(
        SessionSelectionCandidate(0, "com.spotify.music", PlaybackState.STATE_PAUSED, 4000L),
        SessionSelectionCandidate(1, "com.audible.application", PlaybackState.STATE_PAUSED, 8000L),
      ),
    )
    assertEquals(1, recentPaused)

    val stoppedOnly = MediaPlaybackRepository.selectBestCandidateIndex(
      listOf(
        SessionSelectionCandidate(0, "com.spotify.music", PlaybackState.STATE_STOPPED, 9000L),
        SessionSelectionCandidate(1, "com.game.sfx", PlaybackState.STATE_NONE, 10000L),
      ),
    )
    assertNull(stoppedOnly)
    assertNull(MediaPlaybackRepository.selectBestCandidateIndex(emptyList()))

    val livePos = MediaPlaybackRepository.computeLivePositionMs(
      positionMs = 10_000L,
      durationMs = 120_000L,
      isPlaying = true,
      playbackSpeed = 1.5f,
      positionUpdateElapsedMs = 1_000L,
      currentElapsedMs = 5_000L,
    )
    assertEquals(16_000L, livePos)

    assertEquals(0L, MediaPlaybackRepository.computeSeekTargetMs(8_000L, -15_000L, 120_000L))
    assertEquals(120_000L, MediaPlaybackRepository.computeSeekTargetMs(112_000L, 15_000L, 120_000L))
    assertEquals(45_000L, MediaPlaybackRepository.computeSeekTargetMs(30_000L, 15_000L, 120_000L))
  }

  @Test
  fun `home media player only qualifies Spotify or Audible playing buffering or paused with active notification`() {
    assertTrue(
      MediaPlaybackRepository.isQualifyingHomeMediaSession(
        packageName = "com.spotify.music",
        playbackStateCode = PlaybackState.STATE_PLAYING,
        activeNotificationPackages = emptySet(),
      ),
    )
    assertTrue(
      MediaPlaybackRepository.isQualifyingHomeMediaSession(
        packageName = "com.audible.application",
        playbackStateCode = PlaybackState.STATE_BUFFERING,
        activeNotificationPackages = emptySet(),
      ),
    )

    assertTrue(
      MediaPlaybackRepository.isQualifyingHomeMediaSession(
        packageName = "com.spotify.music",
        playbackStateCode = PlaybackState.STATE_PAUSED,
        activeNotificationPackages = setOf("com.spotify.music"),
      ),
    )
    assertFalse(
      MediaPlaybackRepository.isQualifyingHomeMediaSession(
        packageName = "com.spotify.music",
        playbackStateCode = PlaybackState.STATE_PAUSED,
        activeNotificationPackages = emptySet(),
      ),
    )

    assertFalse(
      MediaPlaybackRepository.isQualifyingHomeMediaSession(
        packageName = "com.spotify.music",
        playbackStateCode = PlaybackState.STATE_STOPPED,
        activeNotificationPackages = setOf("com.spotify.music"),
      ),
    )
    assertFalse(
      MediaPlaybackRepository.isQualifyingHomeMediaSession(
        packageName = "com.google.android.apps.youtube.music",
        playbackStateCode = PlaybackState.STATE_PLAYING,
        activeNotificationPackages = setOf("com.google.android.apps.youtube.music"),
      ),
    )

    val selectedPaused = MediaPlaybackRepository.selectBestHomeCandidateIndex(
      candidates = listOf(
        SessionSelectionCandidate(0, "com.google.android.apps.youtube.music", PlaybackState.STATE_PLAYING, 9999L),
        SessionSelectionCandidate(1, "com.audible.application", PlaybackState.STATE_PAUSED, 5000L),
      ),
      activeNotificationPackages = setOf("com.audible.application"),
    )
    assertEquals(1, selectedPaused)
  }

  @Test
  fun `fog wrap margin covers horizontal swirl and lock screen video prompts activation if unsynced`() {
    val margin = SeasonalWallpaperEngine.computeFogWrapMarginPx(
      radiusX = 220f,
      swirlAmpX = 30f,
      turbulence = 1.5f,
      scaleFactor = 1.2f,
    )
    assertTrue(margin >= 220f + 54f)

    assertTrue(
      WallpaperMediaManager.shouldRequireLiveWallpaperActivation(
        homeIsVideo = true,
        lockIsVideo = true,
        isHomeLiveActive = true,
        isLockLiveActive = false,
      ),
    )
    assertFalse(
      WallpaperMediaManager.shouldRequireLiveWallpaperActivation(
        homeIsVideo = true,
        lockIsVideo = true,
        isHomeLiveActive = true,
        isLockLiveActive = true,
      ),
    )
  }

  @Test
  fun `live wallpaper lock state switching cleanly isolates lock screen from home screen`() {
    val homeSpec = WallpaperSlotSpec(kind = WallpaperKind.PHOTO, mediaPath = "/tmp/home.jpg")
    val lockSpec = WallpaperSlotSpec(kind = WallpaperKind.PHOTO, mediaPath = "/tmp/lock.jpg")
    val dual = DualWallpaperConfig(home = homeSpec, lock = lockSpec)

    assertEquals(
      lockSpec,
      VeilWallpaperService.resolveSlotSpecForLockState(dual, isPreview = false, isLockScreenShowing = true),
    )
    assertEquals(
      homeSpec,
      VeilWallpaperService.resolveSlotSpecForLockState(dual, isPreview = false, isLockScreenShowing = false),
    )
    assertEquals(
      homeSpec,
      VeilWallpaperService.resolveSlotSpecForLockState(dual, isPreview = true, isLockScreenShowing = true),
    )
  }

  @Test
  fun `live wallpaper choreographer frame delta matches 120Hz cadence and clamps resume spikes to 0_05s`() {
    assertEquals(0f, VeilWallpaperService.computeFrameDeltaSec(0L, 1_000_000_000L), 0.0001f)
    assertEquals(
      1f / 120f,
      VeilWallpaperService.computeFrameDeltaSec(1_000_000_000L, 1_008_333_333L),
      0.0002f,
    )
    assertEquals(
      0.05f,
      VeilWallpaperService.computeFrameDeltaSec(1_000_000_000L, 1_500_000_000L),
      0.0001f,
    )
  }

  @Test
  fun `home grid 5x16 snaps folders by center and widgets by top left with 150 percent scale and 52dp lift`() {
    assertEquals(5, HOME_GRID_COLUMNS)
    assertEquals(16, HOME_GRID_ROWS)
    assertEquals(1.5f, HOME_ALIGNED_SCALE, 0.001f)
    assertEquals(52f, HOME_DRAG_FINGER_LIFT_DP, 0.001f)

    assertTrue(isHomeGridFolderItem("folder_home"))
    assertFalse(isHomeGridFolderItem("music_player"))
    assertTrue(isHomeGridWidgetItem("builtin_header"))
    assertTrue(isHomeGridWidgetItem("header_clock"))
    assertFalse(isHomeGridWidgetItem("music_player"))
    assertFalse(isHomeGridWidgetItem("folder_home"))

    val snappedFolder = snapToHomeGrid5x8(
      candidateXdp = 169f,
      candidateYdp = 424f,
      itemWidthDp = 72f,
      itemHeightDp = 72f,
      canvasMaxWidthDp = 400f,
      canvasMinYDp = 80f,
      canvasMaxHeightDp = 880f,
      isWidget = false,
    )
    assertTrue(snappedFolder.isAligned)
    assertEquals(2, snappedFolder.targetCol)
    assertEquals(7, snappedFolder.targetRow)
    assertEquals(164f, snappedFolder.snappedXdp, 0.01f)
    assertEquals(419f, snappedFolder.snappedYdp, 0.01f)

    val unalignedFolder = snapToHomeGrid5x8(
      candidateXdp = 128f,
      candidateYdp = 344f,
      itemWidthDp = 72f,
      itemHeightDp = 72f,
      canvasMaxWidthDp = 400f,
      canvasMinYDp = 80f,
      canvasMaxHeightDp = 880f,
      isWidget = false,
    )
    assertFalse(unalignedFolder.isAligned)
    assertEquals(128f, unalignedFolder.snappedXdp, 0.01f)
    assertEquals(344f, unalignedFolder.snappedYdp, 0.01f)

    val snappedWidget = snapToHomeGrid5x8(
      candidateXdp = 85f,
      candidateYdp = 286f,
      itemWidthDp = 240f,
      itemHeightDp = 110f,
      canvasMaxWidthDp = 400f,
      canvasMinYDp = 80f,
      canvasMaxHeightDp = 880f,
      isWidget = true,
    )
    assertTrue(snappedWidget.isAligned)
    assertEquals(1, snappedWidget.targetCol)
    assertEquals(4, snappedWidget.targetRow)
    assertEquals(80f, snappedWidget.snappedXdp, 0.01f)
    assertEquals(280f, snappedWidget.snappedYdp, 0.01f)
  }

  @Test
  fun `freeform media player bounds span full horizontal and vertical canvas without grid snapping`() {
    assertFalse(isHomeGridWidgetItem("music_player"))
    assertFalse(isHomeGridFolderItem("music_player"))

    val bounds = computeFreeformMediaPlayerBounds(
      canvasMaxWidthDp = 364f,
      canvasMinYDp = -28f,
      canvasMaxHeightDp = 820f,
      itemWidthDp = 320f,
      itemHeightDp = 116f,
    )
    assertEquals(-20f, bounds.minXdp, 0.01f)
    assertEquals(64f, bounds.maxXdp, 0.01f)
    assertEquals(-28f, bounds.minYdp, 0.01f)
    assertEquals(704f, bounds.maxYdp, 0.01f)

    val arbitraryX = 17.35f.coerceIn(bounds.minXdp, bounds.maxXdp)
    val arbitraryY = 311.75f.coerceIn(bounds.minYdp, bounds.maxYdp)
    assertEquals(17.35f, arbitraryX, 0.001f)
    assertEquals(311.75f, arbitraryY, 0.001f)
  }

  @Test
  fun `seasonal wallpaper engine caches baked fog sprites across frames and clears cache on release`() {
    val engine = SeasonalWallpaperEngine()
    val outBitmap = Bitmap.createBitmap(240, 480, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(outBitmap)
    val config = SeasonalWallpaperConfig(
      fitMode = WallpaperFitMode.COVER,
      slot1 = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.FOG),
      slot2 = SeasonalWeatherCatalog.defaultSlot(SeasonalWeatherType.NONE),
      loopDurationSec = 10,
    )
    engine.configure(config, 240, 480)
    assertEquals(0, engine.fogSpriteCacheSize())

    engine.renderFrame(canvas, backgroundBitmap = null, dtSec = 0.016f, elapsedSec = 0.5f)
    val cachedCount = engine.fogSpriteCacheSize()
    assertTrue(cachedCount in 1..2)

    engine.renderFrame(canvas, backgroundBitmap = null, dtSec = 0.016f, elapsedSec = 1.0f)
    engine.renderFrame(canvas, backgroundBitmap = null, dtSec = 0.016f, elapsedSec = 1.5f)
    assertEquals(cachedCount, engine.fogSpriteCacheSize())

    engine.release()
    assertEquals(0, engine.fogSpriteCacheSize())
    outBitmap.recycle()
  }

  @Test
  fun `clock pre-add staging applies on confirm and restores snapshot on cancel`() = runBlocking<Unit> {
    val application = ApplicationProvider.getApplicationContext<Application>()
    val repo = LauncherPreferencesRepository(application)
    repo.setClockSettings(clockStyleId = ClockStyleId.STACKED_SOFT, showAlarm = true, showBattery = true)
    repo.setShowBuiltInWeather(true)

    suspend fun awaitPrefs(predicate: (LauncherPreferences) -> Boolean): LauncherPreferences =
      withTimeout(3_000L) {
        while (true) {
          Shadows.shadowOf(Looper.getMainLooper()).idle()
          val current = repo.preferencesFlow.first()
          if (predicate(current)) return@withTimeout current
          kotlinx.coroutines.delay(25L)
        }
        error("Unreachable")
      }

    val viewModel = LauncherViewModel(application)
    val collectJob = launch(Dispatchers.Unconfined) {
      viewModel.uiState.collect {}
    }
    try {
      withTimeout(3_000L) {
        while (viewModel.uiState.value.preferences.clockStyleId != ClockStyleId.STACKED_SOFT ||
          !viewModel.uiState.value.preferences.useFahrenheit
        ) {
          Shadows.shadowOf(Looper.getMainLooper()).idle()
          kotlinx.coroutines.delay(25L)
        }
      }

      val initialWidgetCount = viewModel.uiState.value.preferences.headerWidgets.size
      assertFalse(viewModel.hasWidgetConflictOnHome(BuiltInWidgetId.CLOCK_WEATHER))

      viewModel.openClockSettingsForNewWidget(
        builtInId = BuiltInWidgetId.CLOCK_WEATHER,
        label = "Clock & Weather",
        offsetXdp = 48f,
        offsetYdp = 140f,
      )
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertTrue(viewModel.uiState.value.isClockSettingsOpen)
      assertTrue(viewModel.uiState.value.isPendingClockWidgetInsert)

      viewModel.setClockSettings(
        clockStyleId = ClockStyleId.BOLD_BLOCK,
        showAlarm = false,
        showBattery = false,
      )
      awaitPrefs { it.clockStyleId == ClockStyleId.BOLD_BLOCK }

      viewModel.cancelPendingClockWidgetInsert()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertFalse(viewModel.uiState.value.isClockSettingsOpen)
      assertFalse(viewModel.uiState.value.isPendingClockWidgetInsert)

      val restored = awaitPrefs { it.clockStyleId == ClockStyleId.STACKED_SOFT && it.useFahrenheit }
      assertEquals(ClockStyleId.STACKED_SOFT, restored.clockStyleId)
      assertTrue(restored.useFahrenheit)
      assertEquals(initialWidgetCount, restored.headerWidgets.size)

      viewModel.openClockSettingsForNewWidget(
        builtInId = BuiltInWidgetId.CLOCK_WEATHER,
        label = "Clock & Weather",
        offsetXdp = 64f,
        offsetYdp = 180f,
      )
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      viewModel.setClockSettings(
        clockStyleId = ClockStyleId.ANALOG_FORECAST_CARD,
        showAlarm = true,
        showBattery = true,
      )
      awaitPrefs { it.clockStyleId == ClockStyleId.ANALOG_FORECAST_CARD }
      withTimeout(3_000L) {
        while (viewModel.uiState.value.preferences.clockStyleId != ClockStyleId.ANALOG_FORECAST_CARD) {
          Shadows.shadowOf(Looper.getMainLooper()).idle()
          kotlinx.coroutines.delay(25L)
        }
      }

      viewModel.confirmPendingClockWidgetInsert()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertFalse(viewModel.uiState.value.isClockSettingsOpen)
      assertFalse(viewModel.uiState.value.isPendingClockWidgetInsert)

      val confirmed = awaitPrefs { it.headerWidgets.size == initialWidgetCount + 1 }
      assertEquals(ClockStyleId.ANALOG_FORECAST_CARD, confirmed.clockStyleId)
      assertTrue(confirmed.useFahrenheit)
      assertEquals(BuiltInWidgetId.CLOCK_WEATHER, confirmed.headerWidgets.last().builtInId)
      assertEquals(ClockStyleId.ANALOG_FORECAST_CARD, confirmed.headerWidgets.last().clockStyleId)
    } finally {
      collectJob.cancel()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
  }

  @Test
  fun `flip clock time wind and weather formatters render 12h 24h metrics and 4 day labels cleanly`() {
    val pmCalendar = Calendar.getInstance(Locale.US).apply {
      set(2026, Calendar.MAY, 10, 15, 45, 0)
    }
    val parts12h = extractFlipClockTimeParts(
      timeText = "3:45",
      is24Hour = false,
      calendar = pmCalendar,
      locale = Locale.US,
    )
    assertEquals("03", parts12h.hour2Digit)
    assertEquals("3", parts12h.hourCompact)
    assertEquals("45", parts12h.minute2Digit)
    assertEquals("PM", parts12h.amPm)
    assertEquals("Sun 10 May", parts12h.dateShortText)
    assertEquals("Sunday", parts12h.weekdayFullText)
    assertEquals("May 10", parts12h.monthDayText)

    val parts24h = extractFlipClockTimeParts(
      timeText = "15:45",
      is24Hour = true,
      calendar = pmCalendar,
      locale = Locale.US,
    )
    assertEquals("15", parts24h.hour2Digit)
    assertEquals("15", parts24h.hourCompact)
    assertEquals("45", parts24h.minute2Digit)
    assertNull(parts24h.amPm)

    assertEquals("S", formatWindCardinal(180))
    assertEquals("N", formatWindCardinal(0))
    assertEquals("SW", formatWindCardinal(225))
    assertEquals("↑ 13.3 km/h S", formatWindSummary(13.3, 180, useFahrenheit = false, locale = Locale.US))
    assertEquals("↑ 10.0 mph W", formatWindSummary(16.0934, 270, useFahrenheit = true, locale = Locale.US))
    assertEquals("22°C", formatCompactDegree(22.0, useFahrenheit = false, includeUnit = true))
    assertEquals("72°F", formatCompactDegree(22.2, useFahrenheit = true, includeUnit = true))
    assertEquals("22°", formatCompactDegree(22.0, useFahrenheit = false, includeUnit = false))
    assertEquals("Clear Sky", shortWeatherConditionLabel(0))
    assertEquals("Fair", shortWeatherConditionLabel(1))
    assertEquals("Overcast", shortWeatherConditionLabel(3))
    assertEquals(listOf("MON", "TUE", "WED", "THU"), resolveNextFourForecastDays(pmCalendar, Locale.US))
    assertEquals("Paris" to "Paris, FR", formatCityLabels("Paris", "FR", "Local Weather"))
    assertEquals("Local Weather" to "Local Weather", formatCityLabels(null, null, "Local Weather"))
  }

  @Test
  fun `open meteo response parses extended wind humidity daily min and precip fields`() {
    val json = """
      {
        "current": {
          "temperature_2m": 22.1,
          "weather_code": 1,
          "is_day": 1,
          "wind_speed_10m": 13.3,
          "wind_direction_10m": 182,
          "relative_humidity_2m": 63
        },
        "daily": {
          "weather_code": [1, 0, 0, 0, 2],
          "temperature_2m_max": [24.0, 24.4, 23.2, 24.1, 26.0],
          "temperature_2m_min": [14.0, 14.2, 15.1, 13.0, 15.2],
          "precipitation_probability_max": [20, 63, 62, 81, 66]
        }
      }
    """.trimIndent()
    val moshi = Moshi.Builder().build()
    val adapter = moshi.adapter(OpenMeteoResponse::class.java)
    val parsed = adapter.fromJson(json)
    assertNotNull(parsed)
    assertEquals(13.3, parsed!!.current!!.windSpeed10m!!, 0.01)
    assertEquals(182, parsed.current!!.windDirection10m)
    assertEquals(63, parsed.current!!.relativeHumidity2m)
    assertEquals(5, parsed.daily!!.temperature2mMin.size)
    assertEquals(14.2, parsed.daily!!.temperature2mMin[1], 0.01)
    assertEquals(63, parsed.daily!!.precipitationProbabilityMax[1])
  }

  @Test
  fun `dynamic weather mapper maps day night cloud rain storm and snow conditions accurately`() {
    val clearDay = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 0, isDay = true)
    assertEquals(SeasonalAtmospherePreset.CLEAR_DAY, clearDay.first)
    assertEquals(SeasonalWeatherType.NONE, clearDay.second.type)
    assertEquals(SeasonalWeatherType.NONE, clearDay.third.type)

    val cloudy = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 3, isDay = true)
    assertEquals(SeasonalAtmospherePreset.CLOUDY_OVERCAST, cloudy.first)
    assertEquals(SeasonalWeatherType.FOG, cloudy.second.type)
    assertEquals(SeasonalWeatherType.NONE, cloudy.third.type)

    val drizzle = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 53, isDay = true)
    assertEquals(SeasonalAtmospherePreset.RAIN, drizzle.first)
    assertEquals(SeasonalWeatherType.RAIN, drizzle.second.type)
    assertEquals(SeasonalWeatherType.FOG, drizzle.third.type)
    assertEquals(220f, drizzle.second.params["density"] ?: 0f, 0.1f)

    val heavyRain = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 65, isDay = true)
    assertEquals(SeasonalAtmospherePreset.RAIN, heavyRain.first)
    assertEquals(SeasonalWeatherType.RAIN, heavyRain.second.type)
    assertEquals(SeasonalWeatherType.FOG, heavyRain.third.type)
    assertEquals(360f, heavyRain.second.params["density"] ?: 0f, 0.1f)

    val storm = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 95, isDay = false)
    assertEquals(SeasonalAtmospherePreset.THUNDERSTORM, storm.first)
    assertEquals(SeasonalWeatherType.RAIN, storm.second.type)
    assertEquals(SeasonalWeatherType.LIGHTNING, storm.third.type)

    val snow = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 75, isDay = true)
    assertEquals(SeasonalAtmospherePreset.SNOW, snow.first)
    assertEquals(SeasonalWeatherType.SNOW, snow.second.type)
    assertEquals(SeasonalWeatherType.FOG, snow.third.type)

    val clearNight = SeasonalDynamicWeatherMapper.mapWeatherToEffects(weatherCode = 0, isDay = false)
    assertEquals(SeasonalAtmospherePreset.CLEAR_NIGHT, clearNight.first)
    assertEquals(SeasonalWeatherType.NONE, clearNight.second.type)
    assertEquals(SeasonalWeatherType.NONE, clearNight.third.type)

    val applied = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
      config = SeasonalWallpaperConfig(fitMode = WallpaperFitMode.CONTAIN, loopDurationSec = 10),
      weatherState = WeatherState.Loaded(temperatureC = 18.0, weatherCode = 95, summary = "Thunderstorm", isDay = true),
    )
    assertTrue(applied.dynamicWeatherEnabled)
    assertEquals(SeasonalAtmospherePreset.THUNDERSTORM, applied.atmospherePreset)
    assertEquals(WallpaperFitMode.CONTAIN, applied.fitMode)
    assertEquals(10, applied.loopDurationSec)
  }

  @Test
  fun `seasonal wallpaper engine renders all dynamic atmosphere presets and differentiates day from night`() {
    val engine = SeasonalWallpaperEngine()
    val customPhoto = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.rgb(120, 150, 190))
    }
    val outBitmap = Bitmap.createBitmap(160, 320, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(outBitmap)

    fun topRegionLuminance(preset: String, bg: Bitmap?): Double {
      val cfg = SeasonalDynamicWeatherMapper.applyDynamicWeather(
        config = SeasonalWallpaperConfig(dynamicWeatherEnabled = true),
        weatherCode = when (preset) {
          SeasonalAtmospherePreset.CLOUDY_OVERCAST,
          SeasonalAtmospherePreset.OVERCAST_PRE_STORM,
          -> 3
          SeasonalAtmospherePreset.FOG -> 45
          SeasonalAtmospherePreset.RAIN -> 63
          SeasonalAtmospherePreset.THUNDERSTORM -> 95
          SeasonalAtmospherePreset.SNOW -> 73
          else -> 0
        },
        isDay = preset != SeasonalAtmospherePreset.CLEAR_NIGHT,
        precipitationProbability = if (preset == SeasonalAtmospherePreset.OVERCAST_PRE_STORM) 75 else null,
        isTwilight = preset == SeasonalAtmospherePreset.DUSK_DAWN,
      )
      engine.configure(cfg, 160, 320)
      engine.renderFrame(canvas, backgroundBitmap = bg, dtSec = 0.016f, elapsedSec = 1.2f)
      var total = 0.0
      for (y in 20..80 step 10) {
        for (x in 20..140 step 20) {
          total += ColorUtils.calculateLuminance(outBitmap.getPixel(x, y))
        }
      }
      return total
    }

    val allPresets = listOf(
      SeasonalAtmospherePreset.CLEAR_DAY,
      SeasonalAtmospherePreset.CLOUDY_OVERCAST,
      SeasonalAtmospherePreset.OVERCAST_PRE_STORM,
      SeasonalAtmospherePreset.FOG,
      SeasonalAtmospherePreset.RAIN,
      SeasonalAtmospherePreset.THUNDERSTORM,
      SeasonalAtmospherePreset.SNOW,
      SeasonalAtmospherePreset.DUSK_DAWN,
      SeasonalAtmospherePreset.CLEAR_NIGHT,
    )
    allPresets.forEach { preset ->
      topRegionLuminance(preset, null)
      assertEquals(preset, engine.activeAtmospherePreset())
      topRegionLuminance(preset, customPhoto)
      assertEquals(preset, engine.activeAtmospherePreset())
    }

    val clearDaySkyLuma = ColorUtils.calculateLuminance(
      SeasonalWallpaperEngine.skyPaletteForPreset(SeasonalAtmospherePreset.CLEAR_DAY)[1],
    )
    val cloudySkyLuma = ColorUtils.calculateLuminance(
      SeasonalWallpaperEngine.skyPaletteForPreset(SeasonalAtmospherePreset.CLOUDY_OVERCAST)[1],
    )
    val stormSkyLuma = ColorUtils.calculateLuminance(
      SeasonalWallpaperEngine.skyPaletteForPreset(SeasonalAtmospherePreset.THUNDERSTORM)[1],
    )
    val clearNightSkyLuma = ColorUtils.calculateLuminance(
      SeasonalWallpaperEngine.skyPaletteForPreset(SeasonalAtmospherePreset.CLEAR_NIGHT)[1],
    )
    assertTrue(clearDaySkyLuma > cloudySkyLuma * 0.5)
    assertTrue(clearDaySkyLuma > clearNightSkyLuma)
    assertTrue(cloudySkyLuma > stormSkyLuma)
    assertTrue(cloudySkyLuma > clearNightSkyLuma)

    engine.release()
    customPhoto.recycle()
    outBitmap.recycle()
  }

  @Test
  fun `wallpaper config store persists dynamicWeatherEnabled and atmospherePreset round-trip`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dynamicConfig = SeasonalDynamicWeatherMapper.applyDynamicWeather(
      config = SeasonalWallpaperConfig(fitMode = WallpaperFitMode.COVER, loopDurationSec = 15),
      weatherCode = 63,
      isDay = true,
    )
    val homeSpec = WallpaperSlotSpec(
      kind = WallpaperKind.SEASONAL_VIDEO,
      displayName = "Dynamic Live Weather",
      fitMode = WallpaperFitMode.COVER,
      seasonalConfig = dynamicConfig,
      updatedAtMs = 123456L,
    )
    WallpaperConfigStore.write(
      context = context,
      home = homeSpec,
      lock = WallpaperSlotSpec(),
      notifyService = false,
    )
    val restored = WallpaperConfigStore.read(context)
    assertEquals(WallpaperKind.SEASONAL_VIDEO, restored.home.kind)
    assertTrue(restored.home.seasonalConfig?.dynamicWeatherEnabled == true)
    assertEquals(SeasonalAtmospherePreset.RAIN, restored.home.seasonalConfig?.atmospherePreset)
    assertEquals(SeasonalWeatherType.RAIN, restored.home.seasonalConfig?.slot1?.type)
    assertEquals(SeasonalWeatherType.FOG, restored.home.seasonalConfig?.slot2?.type)
  }

  @Test
  fun `legacy built-in landscapes source kind falls back gracefully to system dark gradient`() {
    val legacyHub = WallpaperHubState(
      sourceKind = "built_in_landscapes",
    )
    val sanitized = legacyHub.sanitized()
    assertEquals(WallpaperSourceKind.SYSTEM, sanitized.sourceKind)
    assertEquals("Dark Gradient", sanitized.activeSourceSummary())
    assertEquals(null, sanitized.activeImagePath())
    assertEquals(WallpaperSourceKind.SYSTEM, WallpaperShuffleResolver.advanceNext(legacyHub).sourceKind)
  }

  @Test
  fun `dynamic preview cycle sunrise sunset grading and hub state persist through backup`() = runBlocking<Unit> {
    var mode = DynamicPreviewWeatherMode.AUTO
    val seen = mutableListOf(mode)
    repeat(DynamicPreviewWeatherMode.cycleOrder.size) {
      mode = DynamicPreviewWeatherMode.next(mode)
      seen.add(mode)
    }
    assertEquals(
      listOf(
        DynamicPreviewWeatherMode.AUTO,
        DynamicPreviewWeatherMode.SUNNY,
        DynamicPreviewWeatherMode.CLOUDY,
        DynamicPreviewWeatherMode.OVERCAST_PRE_STORM,
        DynamicPreviewWeatherMode.FOG,
        DynamicPreviewWeatherMode.RAIN,
        DynamicPreviewWeatherMode.STORM,
        DynamicPreviewWeatherMode.DUSK_DAWN,
        DynamicPreviewWeatherMode.NIGHT,
        DynamicPreviewWeatherMode.AUTO,
      ),
      seen,
    )

    val noonCal = Calendar.getInstance().apply {
      set(2026, Calendar.JUNE, 15, 13, 0, 0)
    }
    val duskCal = Calendar.getInstance().apply {
      set(2026, Calendar.JUNE, 15, 20, 15, 0)
    }
    val nightCal = Calendar.getInstance().apply {
      set(2026, Calendar.JUNE, 15, 22, 30, 0)
    }
    val weatherWithSun = WeatherState.Loaded(
      temperatureC = 21.0,
      weatherCode = 0,
      summary = "Clear sky",
      isDay = false,
      sunriseTimeIso = "2026-06-15T06:00",
      sunsetTimeIso = "2026-06-15T20:15",
    )
    assertTrue(SeasonalDynamicWeatherMapper.isDayFromWeatherOrClock(weatherWithSun, noonCal.timeInMillis))
    assertFalse(SeasonalDynamicWeatherMapper.isDayFromWeatherOrClock(weatherWithSun, nightCal.timeInMillis))
    assertTrue(SeasonalDynamicWeatherMapper.isTwilightFromWeatherOrClock(weatherWithSun, duskCal.timeInMillis))

    val duskLive = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
      config = SeasonalWallpaperConfig(),
      weatherState = weatherWithSun,
      previewOverrideMode = DynamicPreviewWeatherMode.AUTO,
      nowMs = duskCal.timeInMillis,
    )
    // Twilight is decoupled from weather conditions: live clear weather at dusk keeps its
    // underlying clear weather preset/profile while backlit twilight layers independently.
    assertEquals(SeasonalAtmospherePreset.CLEAR_DAY, duskLive.atmospherePreset)
    assertEquals(
      WeatherVisualProfile.CLEAR_SUN,
      mapWeatherToProfile(
        wmoCode = 0,
        isDay = true,
        sunriseTimeIso = "2026-06-15T06:00",
        sunsetTimeIso = "2026-06-15T20:15",
        nowMs = duskCal.timeInMillis,
      ),
    )

    val preStormWeather = weatherWithSun.copy(
      weatherCode = 3,
      precipitationProbabilityPercent = 75,
      dailyForecasts = listOf(
        DailyWeatherForecast(
          weatherCode = 3,
          temperatureMaxC = 22.0,
          precipitationProbabilityPercent = 75,
        ),
      ),
    )
    val preStormLive = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
      config = SeasonalWallpaperConfig(),
      weatherState = preStormWeather,
      previewOverrideMode = DynamicPreviewWeatherMode.AUTO,
      nowMs = noonCal.timeInMillis,
    )
    assertEquals(SeasonalAtmospherePreset.OVERCAST_PRE_STORM, preStormLive.atmospherePreset)
    assertEquals(
      WeatherVisualProfile.PRE_STORM_OVERCAST,
      mapWeatherToProfile(
        wmoCode = 3,
        precipitationProbability = 75,
        isDay = true,
        sunriseTimeIso = "2026-06-15T06:00",
        sunsetTimeIso = "2026-06-15T20:15",
        nowMs = noonCal.timeInMillis,
      ),
    )
    assertEquals(
      WeatherVisualProfile.DUSK_DAWN,
      resolveWeatherVisualProfile(
        previewOverrideMode = DynamicPreviewWeatherMode.DUSK_DAWN,
        wmoCode = 0,
        nowMs = noonCal.timeInMillis,
      ),
    )
    assertEquals(
      WeatherVisualProfile.PRE_STORM_OVERCAST,
      resolveWeatherVisualProfile(
        previewOverrideMode = DynamicPreviewWeatherMode.OVERCAST_PRE_STORM,
        wmoCode = 0,
        nowMs = noonCal.timeInMillis,
      ),
    )

    val stormPreview = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
      config = SeasonalWallpaperConfig(),
      weatherState = weatherWithSun,
      previewOverrideMode = DynamicPreviewWeatherMode.STORM,
      nowMs = noonCal.timeInMillis,
    )
    assertEquals(SeasonalAtmospherePreset.THUNDERSTORM, stormPreview.atmospherePreset)
    assertEquals(SeasonalWeatherType.LIGHTNING, stormPreview.slot2.type)

    val nightPreview = SeasonalDynamicWeatherMapper.applyDynamicWeatherFromState(
      config = SeasonalWallpaperConfig(),
      weatherState = weatherWithSun,
      previewOverrideMode = DynamicPreviewWeatherMode.NIGHT,
      nowMs = noonCal.timeInMillis,
    )
    assertEquals(SeasonalAtmospherePreset.CLEAR_NIGHT, nightPreview.atmospherePreset)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    val uploadedPhotoHub = WallpaperHubState(
      sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
      photoPoolPaths = listOf("/saved/photo_1.jpg", "/saved/photo_2.jpg"),
      photoPoolNames = listOf("Sunset Ridge", "Misty Pines"),
      activePhotoIndex = 1,
      previewWeatherMode = DynamicPreviewWeatherMode.DUSK_DAWN,
    )
    repo.setWallpaperHubState(uploadedPhotoHub)
    // Switching source mode to VIDEO or SYSTEM must preserve uploaded photo pool.
    val switchedToVideo = uploadedPhotoHub.copy(sourceKind = WallpaperSourceKind.VIDEO)
    repo.setWallpaperHubState(switchedToVideo)
    val persistedAfterVideo = repo.preferencesFlow.first().wallpaperHubState
    assertEquals(WallpaperSourceKind.VIDEO, persistedAfterVideo.sourceKind)
    assertEquals(uploadedPhotoHub.photoPoolPaths, persistedAfterVideo.photoPoolPaths)
    assertEquals(uploadedPhotoHub.photoPoolNames, persistedAfterVideo.photoPoolNames)
    assertEquals(1, persistedAfterVideo.activePhotoIndex)

    val customHub = persistedAfterVideo.copy(
      sourceKind = WallpaperSourceKind.SYSTEM,
      previewWeatherMode = DynamicPreviewWeatherMode.CLOUDY,
    )
    repo.setWallpaperHubState(customHub)
    assertEquals(customHub, repo.preferencesFlow.first().wallpaperHubState)

    val backupJson = repo.exportBackupJson()
    repo.setWallpaperHubState(WallpaperHubState())
    assertTrue(repo.importBackupJson(backupJson))
    assertEquals(customHub, repo.preferencesFlow.first().wallpaperHubState)
  }

  @Test
  fun `bedtime spotify enabled toggle persists, survives backup, gates icon visibility, and formats Throwable messages`() = runBlocking<Unit> {
    assertTrue(LauncherPreferences().bedtimeSpotifyEnabled)
    assertTrue(
      shouldShowBedtimeSpotifyButton(
        isBedtimeOrNightActive = true,
        bedtimeSpotifyEnabled = true,
        isDismissedForSession = false,
      ),
    )
    assertFalse(
      shouldShowBedtimeSpotifyButton(
        isBedtimeOrNightActive = false,
        bedtimeSpotifyEnabled = true,
        isDismissedForSession = false,
      ),
    )
    assertFalse(
      shouldShowBedtimeSpotifyButton(
        isBedtimeOrNightActive = true,
        bedtimeSpotifyEnabled = false,
        isDismissedForSession = false,
      ),
    )
    assertFalse(
      shouldShowBedtimeSpotifyButton(
        isBedtimeOrNightActive = true,
        bedtimeSpotifyEnabled = true,
        isDismissedForSession = true,
      ),
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    assertTrue(repo.preferencesFlow.first().bedtimeSpotifyEnabled)

    repo.setBedtimeSpotifyEnabled(false)
    assertFalse(repo.preferencesFlow.first().bedtimeSpotifyEnabled)

    val backupFalseJson = repo.exportBackupJson()
    repo.setBedtimeSpotifyEnabled(true)
    assertTrue(repo.preferencesFlow.first().bedtimeSpotifyEnabled)

    assertTrue(repo.importBackupJson(backupFalseJson))
    assertFalse(repo.preferencesFlow.first().bedtimeSpotifyEnabled)

    repo.setBedtimeSpotifyEnabled(true)
    assertTrue(repo.preferencesFlow.first().bedtimeSpotifyEnabled)

    val application = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = LauncherViewModel(application)
    val collectJob = launch(Dispatchers.Unconfined) {
      viewModel.uiState.collect {}
    }
    try {
      viewModel.dismissBedtimeSpotifyForSession()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      assertTrue(viewModel.uiState.value.isBedtimeSpotifyDismissedForSession)

      viewModel.setBedtimeSpotifyEnabled(false)
      withTimeout(3_000L) {
        while (viewModel.uiState.value.preferences.bedtimeSpotifyEnabled) {
          Shadows.shadowOf(Looper.getMainLooper()).idle()
          kotlinx.coroutines.delay(25L)
        }
      }
      assertFalse(viewModel.uiState.value.preferences.bedtimeSpotifyEnabled)

      viewModel.setBedtimeSpotifyEnabled(true)
      withTimeout(3_000L) {
        while (!viewModel.uiState.value.preferences.bedtimeSpotifyEnabled ||
          viewModel.uiState.value.isBedtimeSpotifyDismissedForSession
        ) {
          Shadows.shadowOf(Looper.getMainLooper()).idle()
          kotlinx.coroutines.delay(25L)
        }
      }
      assertTrue(viewModel.uiState.value.preferences.bedtimeSpotifyEnabled)
      assertFalse(viewModel.uiState.value.isBedtimeSpotifyDismissedForSession)
    } finally {
      collectJob.cancel()
      Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    val controller = SpotifyAppRemoteController(context)
    assertEquals(SpotifyConnectionState.NOT_AUTHORIZED, controller.connectionState.value)

    val authFailure = com.spotify.android.appremote.api.error.AuthenticationFailedException(
      "INVALID_CLIENT: Invalid redirect URI",
      null,
    )
    val formatted = formatSpotifyConnectionErrorMessage(
      baseMessage = "Authorize Veil in Spotify",
      throwable = authFailure,
    )
    assertTrue(formatted.contains("AuthenticationFailedException"))
    assertTrue(formatted.contains("INVALID_CLIENT: Invalid redirect URI"))

    val wrappedFailure = IllegalStateException(
      null,
      RuntimeException("SHA-1 fingerprint mismatch"),
    )
    val wrappedFormatted = formatSpotifyConnectionErrorMessage(
      baseMessage = "Couldn't connect",
      throwable = wrappedFailure,
    )
    assertTrue(wrappedFormatted.contains("IllegalStateException"))
    assertTrue(wrappedFormatted.contains("SHA-1 fingerprint mismatch"))
  }

  @Test
  fun `bedtime spotify session dismissal flag resets when bedtime starts or ends`() {
    assertFalse(
      resolveBedtimeSpotifyDismissedFlag(
        wasBedtimeActive = false,
        isBedtimeActive = true,
        currentlyDismissed = true,
      ),
    )
    assertTrue(
      resolveBedtimeSpotifyDismissedFlag(
        wasBedtimeActive = true,
        isBedtimeActive = true,
        currentlyDismissed = true,
      ),
    )
    assertFalse(
      resolveBedtimeSpotifyDismissedFlag(
        wasBedtimeActive = true,
        isBedtimeActive = false,
        currentlyDismissed = true,
      ),
    )
    assertFalse(
      resolveBedtimeSpotifyDismissedFlag(
        wasBedtimeActive = false,
        isBedtimeActive = false,
        currentlyDismissed = false,
      ),
    )
  }

  @Test
  fun `spotify web api 404 NO_ACTIVE_DEVICE discovers existing device and retries play`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    ShadowToast.reset()
    context.getSharedPreferences("veil_spotify_auth", Context.MODE_PRIVATE).edit()
      .clear()
      .putString("access_token", "valid-test-token")
      .putLong("token_expires_at_ms", System.currentTimeMillis() + 3_600_000L)
      .apply()

    val recordedCalls = mutableListOf<String>()
    val wakeUris = mutableListOf<String>()
    val sleepDelays = mutableListOf<Long>()
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        val url = req.url.toString()
        recordedCalls += "${req.method} $url"
        when {
          req.method == "PUT" && req.url.encodedPath == "/v1/me/player/play" &&
            req.url.queryParameter("device_id") == null -> {
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(404)
              .message("Not Found")
              .body(
                """{"error":{"status":404,"message":"Player command failed: No active device found","reason":"NO_ACTIVE_DEVICE"}}"""
                  .toResponseBody(jsonMediaType),
              )
              .build()
          }
          req.method == "GET" && req.url.encodedPath == "/v1/me/player/devices" -> {
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(
                """{"devices":[{"id":"local-phone-1","is_active":false,"is_restricted":false,"name":"Pixel Phone","type":"Smartphone","volume_percent":60}]}"""
                  .toResponseBody(jsonMediaType),
              )
              .build()
          }
          req.method == "PUT" && req.url.encodedPath == "/v1/me/player/play" &&
            req.url.queryParameter("device_id") == "local-phone-1" -> {
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(204)
              .message("No Content")
              .body("".toResponseBody(jsonMediaType))
              .build()
          }
          else -> error("Unexpected request: ${req.method} $url")
        }
      }
      .build()

    val controller = SpotifyAppRemoteController(
      appContext = context,
      httpClient = mockClient,
      webApiExecutor = { it.run() },
      wakeSpotifyAction = { _, uri -> wakeUris += uri },
      sleepAction = { delayMs -> sleepDelays += delayMs },
    )

    controller.playPlaylist(
      activityContext = context,
      spotifyUri = "spotify:playlist:37i9dQZF1DWZd79rJ6a7lp",
      playlistName = "Deep Sleep",
    )
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    assertEquals(
      listOf(
        "PUT https://api.spotify.com/v1/me/player/play",
        "GET https://api.spotify.com/v1/me/player/devices",
        "PUT https://api.spotify.com/v1/me/player/play?device_id=local-phone-1",
      ),
      recordedCalls,
    )
    assertTrue(wakeUris.isEmpty())
    assertTrue(sleepDelays.isEmpty())
    assertEquals(
      context.getString(R.string.bedtime_spotify_playing_playlist, "Deep Sleep"),
      ShadowToast.getTextOfLatestToast(),
    )
  }

  @Test
  fun `spotify web api 404 NO_ACTIVE_DEVICE wakes spotify, polls devices, and retries play`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    ShadowToast.reset()
    context.getSharedPreferences("veil_spotify_auth", Context.MODE_PRIVATE).edit()
      .clear()
      .putString("access_token", "valid-test-token")
      .putLong("token_expires_at_ms", System.currentTimeMillis() + 3_600_000L)
      .apply()

    val recordedCalls = mutableListOf<String>()
    val wakeUris = mutableListOf<String>()
    val sleepDelays = mutableListOf<Long>()
    var devicesCallCount = 0
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        val url = req.url.toString()
        recordedCalls += "${req.method} $url"
        when {
          req.method == "PUT" && req.url.encodedPath == "/v1/me/player/play" &&
            req.url.queryParameter("device_id") == null -> {
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(404)
              .message("Not Found")
              .body(
                """{"error":{"status":404,"message":"Player command failed: No active device found","reason":"NO_ACTIVE_DEVICE"}}"""
                  .toResponseBody(jsonMediaType),
              )
              .build()
          }
          req.method == "GET" && req.url.encodedPath == "/v1/me/player/devices" -> {
            devicesCallCount++
            val body = if (devicesCallCount < 3) {
              """{"devices":[]}"""
            } else {
              """{"devices":[{"id":"woken-phone-42","is_active":false,"is_restricted":false,"name":"Sleep Phone","type":"Smartphone","volume_percent":45}]}"""
            }
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(body.toResponseBody(jsonMediaType))
              .build()
          }
          req.method == "PUT" && req.url.encodedPath == "/v1/me/player/play" &&
            req.url.queryParameter("device_id") == "woken-phone-42" -> {
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(204)
              .message("No Content")
              .body("".toResponseBody(jsonMediaType))
              .build()
          }
          else -> error("Unexpected request: ${req.method} $url")
        }
      }
      .build()

    val controller = SpotifyAppRemoteController(
      appContext = context,
      httpClient = mockClient,
      webApiExecutor = { it.run() },
      wakeSpotifyAction = { _, uri -> wakeUris += uri },
      sleepAction = { delayMs -> sleepDelays += delayMs },
    )

    controller.playPlaylist(
      activityContext = context,
      spotifyUri = "spotify:playlist:37i9dQZF1DWZd79rJ6a7lp",
      playlistName = "Night Rain",
    )
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    assertEquals(listOf("spotify:playlist:37i9dQZF1DWZd79rJ6a7lp"), wakeUris)
    assertEquals(listOf(600L, 600L), sleepDelays)
    assertEquals(
      listOf(
        "PUT https://api.spotify.com/v1/me/player/play",
        "GET https://api.spotify.com/v1/me/player/devices",
        "GET https://api.spotify.com/v1/me/player/devices",
        "GET https://api.spotify.com/v1/me/player/devices",
        "PUT https://api.spotify.com/v1/me/player/play?device_id=woken-phone-42",
      ),
      recordedCalls,
    )
    assertEquals(
      context.getString(R.string.bedtime_spotify_playing_playlist, "Night Rain"),
      ShadowToast.getTextOfLatestToast(),
    )
  }

  @Test
  fun `spotify web api 404 NO_ACTIVE_DEVICE shows clear error toast only after all wake retries fail`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    ShadowToast.reset()
    context.getSharedPreferences("veil_spotify_auth", Context.MODE_PRIVATE).edit()
      .clear()
      .putString("access_token", "valid-test-token")
      .putLong("token_expires_at_ms", System.currentTimeMillis() + 3_600_000L)
      .apply()

    val wakeUris = mutableListOf<String>()
    val sleepDelays = mutableListOf<Long>()
    var devicesCalls = 0
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        when {
          req.method == "PUT" && req.url.encodedPath == "/v1/me/player/play" -> {
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(404)
              .message("Not Found")
              .body(
                """{"error":{"status":404,"message":"Player command failed: No active device found","reason":"NO_ACTIVE_DEVICE"}}"""
                  .toResponseBody(jsonMediaType),
              )
              .build()
          }
          req.method == "GET" && req.url.encodedPath == "/v1/me/player/devices" -> {
            devicesCalls++
            Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body("""{"devices":[]}""".toResponseBody(jsonMediaType))
              .build()
          }
          else -> error("Unexpected request: ${req.method} ${req.url}")
        }
      }
      .build()

    val controller = SpotifyAppRemoteController(
      appContext = context,
      httpClient = mockClient,
      webApiExecutor = { it.run() },
      wakeSpotifyAction = { _, uri -> wakeUris += uri },
      sleepAction = { delayMs -> sleepDelays += delayMs },
    )

    controller.playPlaylist(
      activityContext = context,
      spotifyUri = "spotify:playlist:37i9dQZF1DWZd79rJ6a7lp",
      playlistName = "Night Rain",
    )
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    assertEquals(1, wakeUris.size)
    assertEquals(listOf(600L, 600L, 600L), sleepDelays)
    assertEquals(4, devicesCalls)
    assertEquals(1, ShadowToast.shownToastCount())

    val latestToast = ShadowToast.getLatestToast()
    assertNotNull(latestToast)
    val shownText = (latestToast.view as? android.widget.TextView)?.text?.toString()
      ?: ShadowToast.getTextOfLatestToast()
    assertEquals(
      context.getString(R.string.bedtime_spotify_no_active_device),
      shownText,
    )
  }

  @Test
  fun `selectPreferredSpotifyDevice and wakeSpotifyInBackground target local Spotify package`() {
    val devices = listOf(
      SpotifyDevice("restricted", "Speaker", "Speaker", isActive = true, isRestricted = true, volumePercent = 50),
      SpotifyDevice("desktop", "Desktop", "Computer", isActive = false, isRestricted = false, volumePercent = 80),
      SpotifyDevice("phone", "Pixel 9", "Smartphone", isActive = false, isRestricted = false, volumePercent = 40),
    )
    assertEquals("phone", selectPreferredSpotifyDevice(devices, localModel = "Pixel 9")?.id)
    assertEquals("phone", selectPreferredSpotifyDevice(devices, localModel = "Other")?.id)

    val app = ApplicationProvider.getApplicationContext<Application>()
    val packageInfo = android.content.pm.PackageInfo().apply {
      packageName = "com.spotify.music"
    }
    Shadows.shadowOf(app.packageManager).installPackage(packageInfo)

    wakeSpotifyInBackground(app, "spotify:playlist:37i9dQZF1DWZd79rJ6a7lp")
    val broadcasts = Shadows.shadowOf(app).broadcastIntents.filter {
      it.action == Intent.ACTION_MEDIA_BUTTON && it.`package` == "com.spotify.music"
    }
    assertEquals(2, broadcasts.size)
  }

  @Test
  fun `dusk and dawn overlays soften saturation, cap progression intensity, and keep lock screen subtler`() {
    assertEquals(MAX_DUSK_DAWN_PROGRESSION_ALPHA, clampDuskDawnProgression(1.0f), 1e-4f)
    assertEquals(MAX_DUSK_DAWN_PROGRESSION_ALPHA, clampDuskDawnProgression(0.85f), 1e-4f)
    assertEquals(0.32f, clampDuskDawnProgression(0.32f), 1e-4f)
    assertEquals(0f, clampDuskDawnProgression(-0.2f), 1e-4f)

    val homeMax = computeEffectiveDuskDawnAlpha(rawAlpha = 1.0f, isLockScreen = false)
    val lockMax = computeEffectiveDuskDawnAlpha(rawAlpha = 1.0f, isLockScreen = true)
    assertEquals(MAX_DUSK_DAWN_PROGRESSION_ALPHA, homeMax, 1e-4f)
    assertEquals(MAX_DUSK_DAWN_PROGRESSION_ALPHA * LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE, lockMax, 1e-4f)
    assertTrue(lockMax < homeMax)

    assertEquals(
      SeasonalWallpaperEngine.MAX_DUSK_DAWN_PROGRESSION_ALPHA,
      SeasonalWallpaperEngine.computeDuskDawnProgressionScale(rawProgression = 1.5f, isLockScreen = false),
      1e-4f,
    )
    assertEquals(
      SeasonalWallpaperEngine.MAX_DUSK_DAWN_PROGRESSION_ALPHA * SeasonalWallpaperEngine.LOCK_SCREEN_DUSK_DAWN_ALPHA_SCALE,
      SeasonalWallpaperEngine.computeDuskDawnProgressionScale(rawProgression = 1.0f, isLockScreen = true),
      1e-4f,
    )

    // Verify weather-based twilight attenuation scales both sky-layer glow and cloud rim tint:
    // Clear/Partly Cloudy = 1.0f, Cloudy = 0.65f, Overcast/Fog = 0.35f, Rain/Storm = 0.25f.
    assertEquals(1.0f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.CLEAR_DAY), 1e-4f)
    assertEquals(1.0f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.CLEAR_NIGHT), 1e-4f)
    assertEquals(0.65f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.CLOUDY_OVERCAST), 1e-4f)
    assertEquals(0.35f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.OVERCAST_PRE_STORM), 1e-4f)
    assertEquals(0.35f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.FOG), 1e-4f)
    assertEquals(0.25f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.RAIN), 1e-4f)
    assertEquals(0.25f, TwilightAtmosphereRules.attenuationForPreset(SeasonalAtmospherePreset.THUNDERSTORM), 1e-4f)

    assertEquals(1.0f, twilightAttenuationForProfile(WeatherVisualProfile.CLEAR_SUN), 1e-4f)
    assertEquals(1.0f, twilightAttenuationForProfile(WeatherVisualProfile.CLEAR_NIGHT), 1e-4f)
    assertEquals(0.65f, twilightAttenuationForProfile(WeatherVisualProfile.OVERCAST), 1e-4f)
    assertEquals(0.35f, twilightAttenuationForProfile(WeatherVisualProfile.PRE_STORM_OVERCAST), 1e-4f)
    assertEquals(0.35f, twilightAttenuationForProfile(WeatherVisualProfile.FOG), 1e-4f)
    assertEquals(0.25f, twilightAttenuationForProfile(WeatherVisualProfile.LIGHT_RAIN), 1e-4f)
    assertEquals(0.25f, twilightAttenuationForProfile(WeatherVisualProfile.HEAVY_STORM), 1e-4f)

    val neutralLumaProfile = TopLuminanceWeatherRules.evaluate(0.20f)
    val clearTwilight = TwilightAtmosphereRules.resolveState(
      dawnWeight = 0f,
      duskWeight = 1f,
      weatherAttenuation = TwilightAtmosphereRules.ATTENUATION_CLEAR,
      weatherProfile = neutralLumaProfile,
      isLockScreen = false,
    )
    val clearLockTwilight = TwilightAtmosphereRules.resolveState(
      dawnWeight = 0f,
      duskWeight = 1f,
      weatherAttenuation = TwilightAtmosphereRules.ATTENUATION_CLEAR,
      weatherProfile = neutralLumaProfile,
      isLockScreen = true,
    )
    val cloudyTwilight = TwilightAtmosphereRules.resolveState(
      dawnWeight = 0f,
      duskWeight = 1f,
      weatherAttenuation = TwilightAtmosphereRules.ATTENUATION_CLOUDY,
      weatherProfile = neutralLumaProfile,
      isLockScreen = false,
    )
    val overcastTwilight = TwilightAtmosphereRules.resolveState(
      dawnWeight = 0f,
      duskWeight = 1f,
      weatherAttenuation = TwilightAtmosphereRules.ATTENUATION_OVERCAST_FOG,
      weatherProfile = neutralLumaProfile,
      isLockScreen = false,
    )
    val stormTwilight = TwilightAtmosphereRules.resolveState(
      dawnWeight = 0f,
      duskWeight = 1f,
      weatherAttenuation = TwilightAtmosphereRules.ATTENUATION_RAIN_STORM,
      weatherProfile = neutralLumaProfile,
      isLockScreen = false,
    )

    assertEquals(clearTwilight.skyGlowAlpha * 0.65f, cloudyTwilight.skyGlowAlpha, 1e-4f)
    assertEquals(clearTwilight.cloudRimAlpha * 0.65f, cloudyTwilight.cloudRimAlpha, 1e-4f)
    assertEquals(clearTwilight.skyGlowAlpha * 0.35f, overcastTwilight.skyGlowAlpha, 1e-4f)
    assertEquals(clearTwilight.cloudRimAlpha * 0.35f, overcastTwilight.cloudRimAlpha, 1e-4f)
    assertEquals(clearTwilight.skyGlowAlpha * 0.25f, stormTwilight.skyGlowAlpha, 1e-4f)
    assertEquals(clearTwilight.cloudRimAlpha * 0.25f, stormTwilight.cloudRimAlpha, 1e-4f)
    assertTrue(
      "Expected lock-screen twilight (${clearLockTwilight.skyGlowAlpha}) to be subtler than home (${clearTwilight.skyGlowAlpha})",
      clearLockTwilight.skyGlowAlpha < clearTwilight.skyGlowAlpha &&
        clearLockTwilight.cloudRimAlpha < clearTwilight.cloudRimAlpha,
    )

    val engine = SeasonalWallpaperEngine()
    val origR = 30
    val origG = 110
    val origB = 185
    val customPhoto = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.rgb(origR, origG, origB))
    }
    val homeOut = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888)
    val lockOut = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888)
    val duskConfig = SeasonalDynamicWeatherMapper.applyAtmospherePreset(
      config = SeasonalWallpaperConfig(dynamicWeatherEnabled = true),
      preset = SeasonalAtmospherePreset.DUSK_DAWN,
    )

    engine.configure(duskConfig, 120, 240, isLockScreen = false, duskDawnProgress = 1.0f)
    engine.renderFrame(android.graphics.Canvas(homeOut), backgroundBitmap = customPhoto, dtSec = 0.016f, elapsedSec = 0.5f)

    engine.configure(duskConfig, 120, 240, isLockScreen = true, duskDawnProgress = 1.0f)
    engine.renderFrame(android.graphics.Canvas(lockOut), backgroundBitmap = customPhoto, dtSec = 0.016f, elapsedSec = 0.5f)

    // Lower foreground (below horizon fade-out) must remain untouched by any flat full-screen amber wash.
    val lowerHomePixel = homeOut.getPixel(60, 210)
    assertEquals(origR, android.graphics.Color.red(lowerHomePixel))
    assertEquals(origG, android.graphics.Color.green(lowerHomePixel))
    assertEquals(origB, android.graphics.Color.blue(lowerHomePixel))

    engine.release()
    customPhoto.recycle()
    homeOut.recycle()
    lockOut.recycle()
  }
}
