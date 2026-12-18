package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.UiModeManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import androidx.core.graphics.ColorUtils
import com.example.data.LauncherPreferencesRepository
import com.example.data.MediaPlaybackRepository
import com.example.data.PlacesAutocompleteRepository
import com.example.data.SessionSelectionCandidate
import com.example.data.SpotifyAppRemoteController
import com.example.data.SpotifyConnectionState
import com.example.data.SpotifyDevice
import com.example.data.WallpaperConfigStore
import com.example.data.formatSpotifyConnectionErrorMessage
import com.example.data.selectPreferredSpotifyDevice
import com.example.data.wakeSpotifyInBackground
import com.example.model.AppFolder
import com.example.model.AppsLoadState
import com.example.model.BuiltInWidgetId
import com.example.model.ClockStyleId
import com.example.model.DeviceContact
import com.example.model.DrawerProfileFilter
import com.example.model.BuiltInLandscapeCatalog
import com.example.model.DualWallpaperConfig
import com.example.model.DynamicPreviewWeatherMode
import com.example.model.FolderPopupDefaults
import com.example.model.FolderPopupLayout
import com.example.model.HealthConnectAvailability
import com.example.model.HealthEdgePillDefaults
import com.example.model.HealthEdgeSide
import com.example.model.HealthMetricType
import com.example.model.HealthMetricsSnapshot
import com.example.model.HomeFolderUi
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
import com.example.model.ContactBubbleThread
import com.example.service.ActiveNotificationEntry
import com.example.service.VeilAccessibilityService
import com.example.service.VeilNotificationListener
import com.example.service.VeilWallpaperService
import com.example.model.AppItem
import com.example.model.DualButtonIconKey
import com.example.model.FolderIconKey
import com.example.model.RadialFanNotificationItem
import com.example.ui.LauncherViewModel
import com.example.ui.buildRadialFanNotificationsByFolderId
import com.example.ui.filterRadialFanNotifications
import com.example.data.OpenMeteoResponse
import com.example.ui.components.ConvexFlipGlassClockWidget
import com.example.ui.components.DualActionButton
import com.example.ui.components.FlipForecastClockWidget
import com.example.ui.components.FlipFourDayForecastWidget
import com.example.ui.components.RADIAL_BUTTON_SETTINGS_ID
import com.example.ui.components.RadialArcTarget
import com.example.ui.components.RadialFanGestureState
import com.example.ui.components.RadialRimNotificationDot
import com.example.ui.components.resolveGlassDomeOpticalPalette
import com.example.ui.components.buildHealthPillDisplayMetrics
import com.example.ui.components.computeRadialArcLayout
import com.example.ui.components.computeRadialClearAllPillBounds
import com.example.ui.components.computeRadialNotificationStackBounds
import com.example.ui.components.computeRadialRimNotificationDots
import com.example.ui.components.extractFlipClockTimeParts
import com.example.ui.components.filledFolderIconForKey
import com.example.ui.components.folderIconForKey
import com.example.ui.components.formatCityLabels
import com.example.ui.components.formatCompactDegree
import com.example.ui.components.formatWindCardinal
import com.example.ui.components.formatWindSummary
import com.example.ui.components.resolveNextFourForecastDays
import com.example.ui.components.shortWeatherConditionLabel
import com.example.ui.components.stepRadialFanGesture
import com.squareup.moshi.Moshi
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import com.example.ui.components.WallpaperStyleDialog
import com.example.ui.components.WallpaperThemeHubTab
import com.example.ui.components.hitTestRadialSlot
import com.example.ui.components.resolveClockPalette
import com.example.ui.components.resolveDualActionButtonIconColor
import com.example.ui.components.resolveRadialFolderIconStyle
import com.example.ui.components.resolveRadialTarget
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.screens.DrawerInstantResult
import com.example.ui.screens.HOME_ALIGNED_SCALE
import com.example.ui.screens.HOME_DRAG_FINGER_LIFT_DP
import com.example.ui.screens.HOME_GRID_COLUMNS
import com.example.ui.screens.HOME_GRID_ROWS
import com.example.ui.screens.HomeNotificationLayoutCandidate
import com.example.ui.screens.buildPlaceNavigationIntents
import com.example.ui.screens.computeFreeformMediaPlayerBounds
import com.example.ui.screens.computeNotificationPreviewPushOffsets
import com.example.ui.screens.evaluateDrawerQuery
import com.example.ui.screens.isHomeGridFolderItem
import com.example.ui.screens.isHomeGridWidgetItem
import com.example.ui.screens.matchDrawerContacts
import com.example.ui.screens.normalizeDrawerDecimalPeriodInput
import com.example.ui.screens.resolveNotificationPreviewSide
import com.example.data.LauncherWidgetHost
import com.example.model.AdaptiveNightContrastStatus
import com.example.model.LauncherUiState
import com.example.ui.resolveBedtimeSpotifyDismissedFlag
import com.example.ui.screens.AllAppsDrawer
import com.example.ui.screens.FolderEditorDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.SettingsGroupId
import com.example.ui.screens.buildSystemSettingIntentCandidates
import com.example.ui.screens.computeDragReorderTargetIndex
import com.example.ui.screens.matchDrawerSystemSettings
import com.example.ui.screens.reorderListMovingIndex
import com.example.ui.screens.shouldShowBedtimeSpotifyButton
import com.example.ui.screens.shouldShowWorkProfileToggle
import com.example.ui.screens.snapToHomeGrid5x8
import com.example.ui.theme.AdaptiveCharcoal
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.AdaptiveDayCharcoal
import com.example.ui.theme.AdaptiveNightSoftWhite
import com.example.ui.theme.AdaptiveOffWhiteNormal
import com.example.ui.theme.NORMAL_LUMINANCE_THRESHOLD
import com.example.ui.theme.OVERRIDE_LUMINANCE_THRESHOLD
import com.example.ui.theme.LocalScreenBoundsSize
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperLuminanceSampler
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilGlassMode
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilPopupBase
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemePresetIds
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.WallpaperLuminanceSampler
import com.example.ui.theme.mapLegacyTransparencyToComponentOverrides
import com.example.ui.theme.resolveActiveVeilTheme
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import com.example.ui.theme.resolveSafeBlurRadiusDp
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
import com.example.ui.theme.convertLinearToGammaSliderFraction
import com.example.ui.theme.readAdaptiveContrastState
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveAdaptiveContrastColor
import com.example.ui.theme.resolveAdaptiveElementAppearance
import com.example.ui.theme.resolveSurfacePalette
import com.example.ui.theme.resolveUnifiedAdaptiveContrast
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import com.example.wallpaper.SeasonalWallpaperEngine
import com.example.wallpaper.WallpaperMediaManager
import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.toArgb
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
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Veil", appName)
  }

  @Test
  fun `wallpaper sampler computes per-element relative luminance per screen region`() {
    // Top half black (#000000 -> L=0.0), bottom half white (#FFFFFF -> L=1.0)
    val bitmap = Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888).apply {
      for (y in 0 until 100) {
        for (x in 0 until 100) {
          setPixel(x, y, android.graphics.Color.BLACK)
        }
      }
      for (y in 100 until 200) {
        for (x in 0 until 100) {
          setPixel(x, y, android.graphics.Color.WHITE)
        }
      }
    }
    val sampler = WallpaperLuminanceSampler(testBitmap = bitmap)
    val screen = IntSize(width = 1000, height = 2000)

    val topHeaderRect = Rect(40f, 100f, 900f, 400f)
    val bottomIconRect = Rect(40f, 1200f, 400f, 1400f)
    val straddlingRect = Rect(40f, 900f, 400f, 1100f)

    assertEquals(0.0f, sampler.sampleRegionLuminance(topHeaderRect, screen), 0.01f)
    assertEquals(1.0f, sampler.sampleRegionLuminance(bottomIconRect, screen), 0.01f)
    assertEquals(0.50f, sampler.sampleRegionLuminance(straddlingRect, screen), 0.08f)
  }

  @Test
  fun `hybrid adaptive contrast switches at 0_48 normally and raises threshold to 0_72 under low brightness or bedtime grayscale`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    // Raw SCREEN_BRIGHTNESS = 60 (>= 38 == >=15% slider) -> normal threshold 0.48f
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", -1f)
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 60)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer", -1)

    val normalState = readAdaptiveContrastState(context, config)
    assertFalse(normalState.isOverrideActive)
    assertEquals(NORMAL_LUMINANCE_THRESHOLD, normalState.luminanceThreshold, 0.001f)

    val darkRegionNormal = resolveAdaptiveElementAppearance(0.47f, normalState)
    assertEquals(AdaptiveOffWhiteNormal, darkRegionNormal.foregroundColor)
    assertEquals(1.5f, darkRegionNormal.haloRadiusDp, 0.01f)
    assertEquals(0.33f, darkRegionNormal.haloColor.alpha, 0.02f)

    val midLightRegionNormal = resolveAdaptiveElementAppearance(0.55f, normalState)
    assertEquals(AdaptiveCharcoal, midLightRegionNormal.foregroundColor)
    assertEquals(1.5f, midLightRegionNormal.haloRadiusDp, 0.01f)
    assertEquals(0.33f, midLightRegionNormal.haloColor.alpha, 0.02f)

    // Raw SCREEN_BRIGHTNESS = 25 (< 38 == <15% brightness) -> threshold 0.72f
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 25)
    val lowBrightnessState = readAdaptiveContrastState(context, config)
    assertTrue(lowBrightnessState.isLowBrightness)
    assertTrue(lowBrightnessState.isOverrideActive)
    assertEquals(OVERRIDE_LUMINANCE_THRESHOLD, lowBrightnessState.luminanceThreshold, 0.001f)

    val midLightLowBright = resolveAdaptiveElementAppearance(0.65f, lowBrightnessState)
    assertEquals(Color.White, midLightLowBright.foregroundColor)
    assertEquals(1.4f, midLightLowBright.haloRadiusDp, 0.01f)
    assertEquals(0.85f, midLightLowBright.haloColor.alpha, 0.02f)

    val veryBrightLowBright = resolveAdaptiveElementAppearance(0.85f, lowBrightnessState)
    assertEquals(Color.White, veryBrightLowBright.foregroundColor)
    assertEquals(1.4f, veryBrightLowBright.haloRadiusDp, 0.01f)
    assertEquals(0.85f, veryBrightLowBright.haloColor.alpha, 0.02f)

    // Perceptual screen_brightness_float curve: 0.005f (~10% slider) triggers, 0.01f (~16% slider) stays normal
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 25)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.005f)
    val floatLowState = readAdaptiveContrastState(context, config)
    assertTrue(floatLowState.isLowBrightness)
    assertTrue(floatLowState.isOverrideActive)
    assertTrue(floatLowState.brightnessPercent < 15)

    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 64)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.01f)
    val floatNormalState = readAdaptiveContrastState(context, config)
    assertFalse(floatNormalState.isLowBrightness)
    assertFalse(floatNormalState.isOverrideActive)
    assertTrue(floatNormalState.brightnessPercent >= 15)

    // Bedtime / Grayscale daltonizer override at normal brightness -> crisp white glyph + tight shadow & HSL lift
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", -1f)
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 200)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 1)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer", 0)
    val grayscaleState = readAdaptiveContrastState(context, config)
    assertTrue(grayscaleState.isDimOrBedtime)
    assertTrue(grayscaleState.isOverrideActive)
    assertEquals(OVERRIDE_LUMINANCE_THRESHOLD, grayscaleState.luminanceThreshold, 0.001f)
    assertEquals(Color.White, resolveAdaptiveElementAppearance(0.60f, grayscaleState).foregroundColor)
    val shiftedNeutral = resolveAdaptiveContrastColor(Color(0xFF202020), grayscaleState)
    val shiftedHsl = FloatArray(3)
    ColorUtils.colorToHSL(shiftedNeutral.toArgb(), shiftedHsl)
    assertTrue(shiftedHsl[2] in 0.78f..0.90f)

    // Automatic revert: brightness >= 38 AND Bedtime/Grayscale turned off -> restores 0.48 threshold & 1.5dp ~33% shadow
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 60)
    val revertedState = readAdaptiveContrastState(context, config)
    assertFalse(revertedState.isLowBrightness)
    assertFalse(revertedState.isDimOrBedtime)
    assertFalse(revertedState.isOverrideActive)
    assertEquals(NORMAL_LUMINANCE_THRESHOLD, revertedState.luminanceThreshold, 0.001f)

    val revertedDark = resolveAdaptiveElementAppearance(0.30f, revertedState)
    assertEquals(AdaptiveOffWhiteNormal, revertedDark.foregroundColor)
    assertEquals(1.5f, revertedDark.haloRadiusDp, 0.01f)
    assertEquals(0.33f, revertedDark.haloColor.alpha, 0.02f)

    val revertedMidLight = resolveAdaptiveElementAppearance(0.60f, revertedState)
    assertEquals(AdaptiveCharcoal, revertedMidLight.foregroundColor)
    assertEquals(1.5f, revertedMidLight.haloRadiusDp, 0.01f)
    assertEquals(0.33f, revertedMidLight.haloColor.alpha, 0.02f)
  }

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
  fun `clock styles omit legacy and removed styles and weather defaults to fahrenheit`() {
    assertTrue(LauncherPreferences().useFahrenheit)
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
  fun `button icon color drives dark or light pill luminance cleanly`() {
    val blackOnLightPill = resolveDualActionButtonIconColor(
      dynamicWallpaperColor = false,
      customColorArgb = null,
      iconColorArgb = 0xFF000000L,
      wallpaperTint = VeilIceCyan,
      adaptiveContrast = AdaptiveContrastState(),
      backgroundLuminance = 0.78f,
    )
    assertTrue(blackOnLightPill.luminance() < 0.45f)

    val blackRescuedOnDarkPill = resolveDualActionButtonIconColor(
      dynamicWallpaperColor = false,
      customColorArgb = null,
      iconColorArgb = 0xFF000000L,
      wallpaperTint = VeilIceCyan,
      adaptiveContrast = AdaptiveContrastState(),
      backgroundLuminance = 0.14f,
    )
    assertTrue(blackRescuedOnDarkPill.luminance() > 0.55f)

    val whiteIcon = resolveDualActionButtonIconColor(
      dynamicWallpaperColor = false,
      customColorArgb = null,
      iconColorArgb = 0xFFFFFFFFL,
      wallpaperTint = VeilIceCyan,
      adaptiveContrast = AdaptiveContrastState(),
      backgroundLuminance = 0.14f,
    )
    assertFalse(whiteIcon.luminance() < 0.45f)

    val dimShiftedIcon = resolveDualActionButtonIconColor(
      dynamicWallpaperColor = false,
      customColorArgb = null,
      iconColorArgb = 0xFF000000L,
      wallpaperTint = VeilIceCyan,
      adaptiveContrast = AdaptiveContrastState(
        brightnessFraction = 0.05f,
        isLowBrightness = true,
        isDimOrBedtime = false,
        dimLiftFactor = 1.0f,
      ),
      backgroundLuminance = 0.50f,
    )
    assertTrue(dimShiftedIcon.luminance() > 0.6f)
  }

  @Test
  fun `scheduled dark theme alone does not lock launcher into bedtime override`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    uiModeManager.nightMode = UiModeManager.MODE_NIGHT_AUTO

    val nightConfig = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_YES
    }
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer", -1)

    val state = readAdaptiveContrastState(context, nightConfig)
    assertFalse(state.isLowBrightness)
    assertFalse(state.isDimOrBedtime)
    assertFalse(state.isOverrideActive)
    assertEquals(NORMAL_LUMINANCE_THRESHOLD, state.luminanceThreshold, 0.001f)
  }

  @Test
  fun `explicit black and saturated blue shift via HSL lightness in bedtime and revert cleanly`() {
    val normalState = AdaptiveContrastState(
      brightnessFraction = 0.6f,
      isLowBrightness = false,
      isDimOrBedtime = false,
      dimLiftFactor = 0f,
    )
    val normalBlack = resolveAdaptiveElementAppearance(
      backgroundLuminance = 0.30f,
      adaptive = normalState,
      explicitColor = Color.Black,
    )
    assertEquals(Color.Black, normalBlack.foregroundColor)
    assertEquals(Color.White.copy(alpha = 0.33f), normalBlack.haloColor)
    assertEquals(1.5f, normalBlack.haloRadiusDp, 0.01f)

    val bedtimeState = AdaptiveContrastState(
      brightnessFraction = 0.6f,
      isLowBrightness = false,
      isDimOrBedtime = true,
      dimLiftFactor = 1.0f,
    )
    val bedtimeShifted = resolveAdaptiveElementAppearance(
      backgroundLuminance = 0.30f,
      adaptive = bedtimeState,
      explicitColor = Color.Black,
    )
    val neutralHsl = FloatArray(3)
    ColorUtils.colorToHSL(bedtimeShifted.foregroundColor.toArgb(), neutralHsl)
    assertTrue(neutralHsl[2] in 0.78f..0.90f)
    assertEquals(0.85f, bedtimeShifted.haloColor.alpha, 0.02f)
    assertEquals(1.4f, bedtimeShifted.haloRadiusDp, 0.01f)

    // Saturated dark blue preserves Hue (~210-245 deg) and lifts Lightness to pastel 78%..90%
    val darkBlue = Color(0xFF0D2B6B)
    val shiftedBlue = resolveAdaptiveColor(
      baseColor = darkBlue,
      backgroundLuminance = 0.25f,
      adaptive = bedtimeState,
    )
    val blueHsl = FloatArray(3)
    ColorUtils.colorToHSL(shiftedBlue.toArgb(), blueHsl)
    assertTrue(blueHsl[0] in 200f..250f)
    assertTrue(blueHsl[2] in 0.78f..0.90f)

    // Bright daytime on light wallpaper deepens light foreground colors into 20%..30% Lightness
    val lightBgDeepened = resolveAdaptiveColor(
      baseColor = Color(0xFFEBF5FF),
      backgroundLuminance = 0.85f,
      adaptive = normalState,
    )
    val deepHsl = FloatArray(3)
    ColorUtils.colorToHSL(lightBgDeepened.toArgb(), deepHsl)
    assertTrue(deepHsl[2] in 0.20f..0.30f)

    // Disabled adaptiveNightContrastEnabled preserves user color even at dim brightness
    val disabledNightContrast = bedtimeState.copy(adaptiveNightContrastEnabled = false)
    assertFalse(disabledNightContrast.isOverrideActive)
    assertEquals(
      darkBlue,
      resolveAdaptiveColor(baseColor = darkBlue, backgroundLuminance = 0.30f, adaptive = disabledNightContrast),
    )

    val revertedBlack = resolveAdaptiveElementAppearance(
      backgroundLuminance = 0.30f,
      adaptive = normalState,
      explicitColor = Color.Black,
    )
    assertEquals(Color.Black, revertedBlack.foregroundColor)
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
  fun `notification listener access check matches enabled component names cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val component = VeilNotificationListener.componentName(context)

    Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "")
    assertFalse(VeilNotificationListener.hasNotificationAccess(context))

    Settings.Secure.putString(
      context.contentResolver,
      "enabled_notification_listeners",
      "com.other.app/com.other.Listener:${component.flattenToString()}",
    )
    assertTrue(VeilNotificationListener.hasNotificationAccess(context))

    Settings.Secure.putString(
      context.contentResolver,
      "enabled_notification_listeners",
      component.flattenToShortString(),
    )
    assertTrue(VeilNotificationListener.hasNotificationAccess(context))
  }

  @Test
  fun `notification listener filters ongoing media and self notifications while counting real app alerts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val user = Process.myUserHandle()

    fun makeSbn(
      pkg: String,
      id: Int,
      title: String? = null,
      text: String? = null,
      flags: Int = 0,
      template: String? = null,
      category: String? = null,
      mediaSessionToken: MediaSession.Token? = null,
      postTime: Long = 1000L + id,
    ): StatusBarNotification {
      val extras = Bundle().apply {
        if (title != null) putCharSequence(Notification.EXTRA_TITLE, title)
        if (text != null) putCharSequence(Notification.EXTRA_TEXT, text)
        if (template != null) putString(Notification.EXTRA_TEMPLATE, template)
        if (mediaSessionToken != null) putParcelable(Notification.EXTRA_MEDIA_SESSION, mediaSessionToken)
      }
      @Suppress("DEPRECATION")
      val notif = Notification.Builder(context)
        .setContentTitle(title ?: "")
        .setContentText(text ?: "")
        .setExtras(extras)
        .apply { if (category != null) setCategory(category) }
        .build()
      notif.flags = notif.flags or flags
      return StatusBarNotification(pkg, pkg, id, null, 10000, 0, 0, notif, user, postTime)
    }

    val selfSbn = makeSbn(context.packageName, 1, title = "Veil Edge", text = "Active")
    assertFalse(VeilNotificationListener.isNotificationEligible(context, selfSbn))

    val ongoingSbn = makeSbn(
      "com.example.vpn",
      2,
      title = "VPN Connected",
      flags = Notification.FLAG_ONGOING_EVENT,
    )
    assertFalse(VeilNotificationListener.isNotificationEligible(context, ongoingSbn))

    val mediaStyleSbn = makeSbn(
      "com.spotify.music",
      3,
      title = "Track",
      text = "Artist",
      template = Notification.MediaStyle::class.java.name,
    )
    assertFalse(VeilNotificationListener.isNotificationEligible(context, mediaStyleSbn))

    val summarySbn = makeSbn(
      "com.whatsapp",
      4,
      title = "2 messages",
      flags = Notification.FLAG_GROUP_SUMMARY,
    )
    assertFalse(VeilNotificationListener.isNotificationEligible(context, summarySbn))

    val msg1 = makeSbn("com.whatsapp", 10, title = "Alex", text = "Hey there!", postTime = 5000L)
    val msg2 = makeSbn("com.whatsapp", 11, title = "Alex", text = "On my way", postTime = 7000L)
    val mail = makeSbn("com.google.android.gm", 12, title = "Receipt", text = "Order confirmed", postTime = 6000L)

    val entries = listOfNotNull(
      VeilNotificationListener.toEntry(context, selfSbn),
      VeilNotificationListener.toEntry(context, ongoingSbn),
      VeilNotificationListener.toEntry(context, mediaStyleSbn),
      VeilNotificationListener.toEntry(context, summarySbn),
      VeilNotificationListener.toEntry(context, msg1),
      VeilNotificationListener.toEntry(context, msg2),
      VeilNotificationListener.toEntry(context, mail),
    )

    val snapshot = VeilNotificationListener.buildSnapshot(entries, isConnected = true)
    assertTrue(snapshot.isConnected)
    assertEquals(2, snapshot.unreadCountsByPackage["com.whatsapp"])
    assertEquals(1, snapshot.unreadCountsByPackage["com.google.android.gm"])
    assertEquals(setOf("com.whatsapp|0", "com.google.android.gm|0"), snapshot.unreadBadgeKeys)
    assertEquals("Alex: On my way", snapshot.latestPreviewByBadgeKey["com.whatsapp|0"]?.message)
    assertEquals("Receipt: Order confirmed", snapshot.latestPreviewByBadgeKey["com.google.android.gm|0"]?.message)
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
    // Playing/buffering Spotify or Audible qualifies even without notification check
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

    // Paused Spotify/Audible qualifies ONLY while an active notification exists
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

    // Stopped sessions and non-Spotify/Audible players never qualify on Home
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
  fun `night display extra dim bedtime flags and low float threshold trigger and revert adaptive contrast`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 180)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", -1f)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 1)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    val nightLightState = readAdaptiveContrastState(context, config)
    assertTrue(nightLightState.isDimOrBedtime)
    assertTrue(nightLightState.isOverrideActive)

    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 1)
    val extraDimState = readAdaptiveContrastState(context, config)
    assertTrue(extraDimState.isDimOrBedtime)
    assertTrue(extraDimState.isOverrideActive)

    // Clear Bedtime signals -> reverts to normal 0.48 threshold
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    val cleared = readAdaptiveContrastState(context, config)
    assertFalse(cleared.isDimOrBedtime)
    assertFalse(cleared.isOverrideActive)

    // Perceptual slider boundary: 0.007f (~12% slider < 15%) triggers; 0.01f (~16% slider >= 15%) reverts
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 30)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.007f)
    val boundaryLow = readAdaptiveContrastState(context, config)
    assertTrue(boundaryLow.isLowBrightness)
    assertTrue(boundaryLow.isOverrideActive)
    assertTrue(boundaryLow.brightnessPercent < 15)

    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 42)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.01f)
    val boundaryNormal = readAdaptiveContrastState(context, config)
    assertFalse(boundaryNormal.isLowBrightness)
    assertFalse(boundaryNormal.isOverrideActive)
    assertTrue(boundaryNormal.brightnessPercent >= 15)
    assertFalse(boundaryNormal.isOverrideActive)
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
  fun `master theme preferences persist surface style synced accent hue adaptive contrast and widget mode`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    repo.setSurfaceStyle(SurfaceStyleId.CLEAR)
    repo.setMasterAccentColorArgb(0xFF1E88E5L)
    repo.setAdaptiveNightContrastEnabled(false)
    repo.setWidgetAppearanceMode(WidgetAppearanceMode.FOLLOW_THEME)

    val loaded = repo.preferencesFlow.first()
    assertEquals(SurfaceStyleId.CLEAR, loaded.surfaceStyle)
    assertEquals(0xFF1E88E5L, loaded.masterAccentColorArgb)
    assertEquals(0xFF1E88E5L, loaded.globalFolderColorArgb)
    assertEquals(0xFF1E88E5L, loaded.appIconColorArgb)
    assertEquals(0xFF1E88E5L, loaded.labelFontColorArgb)
    assertFalse(loaded.adaptiveNightContrastEnabled)
    assertEquals(WidgetAppearanceMode.FOLLOW_THEME, loaded.widgetAppearanceMode)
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
  fun `pixel oled screen_brightness_float takes priority over stale int brightness and reverts user base colors at 100 percent`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "bedtime_mode", 0)
    Settings.Global.putInt(context.contentResolver, "bedtime_mode", 0)

    // Simulate Pixel OLED low perceptual brightness (< 15% slider, linear ~0.005f)
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 12)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.005f)
    val dimState = readAdaptiveContrastState(context, config)
    assertTrue(dimState.isLowBrightness)
    assertTrue(dimState.isOverrideActive)
    assertTrue(dimState.brightnessPercent < 15)

    val userNavy = Color(0xFF0D2B6B)
    val shiftedDim = resolveAdaptiveElementAppearance(
      backgroundLuminance = 0.12f,
      adaptive = dimState,
      explicitColor = userNavy,
    ).foregroundColor
    val shiftedDimHsl = FloatArray(3)
    ColorUtils.colorToHSL(shiftedDim.toArgb(), shiftedDimHsl)
    assertTrue(shiftedDimHsl[2] in 0.78f..0.90f)

    // Simulate Pixel OLED returning to 100% (1.0f) while legacy integer SCREEN_BRIGHTNESS lags low
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 12)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 1.0f)
    val fullOledState = readAdaptiveContrastState(context, config)
    assertFalse(fullOledState.isLowBrightness)
    assertFalse(fullOledState.isOverrideActive)
    assertEquals(1.0f, fullOledState.brightnessFraction, 0.001f)

    // Must reliably revert to exact user-selected base colors on both dark and bright wallpapers
    assertEquals(
      userNavy,
      resolveAdaptiveElementAppearance(0.12f, fullOledState, explicitColor = userNavy).foregroundColor,
    )
    assertEquals(
      Color.White,
      resolveAdaptiveElementAppearance(0.85f, fullOledState, explicitColor = Color.White).foregroundColor,
    )
  }

  @Test
  fun `unified adaptive night contrast resolves exact light dark and bedtime scrim rules and reverts cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    // Normal brightness (>= 15%) and Bedtime/Night OFF
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.70f)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "bedtime_mode", 0)
    Settings.Global.putInt(context.contentResolver, "bedtime_mode", 0)

    val lightDayState = readAdaptiveContrastState(context, config, wallpaperLuminance = 0.72f)
    val lightDayUi = resolveUnifiedAdaptiveContrast(lightDayState)
    assertEquals(AdaptiveDayCharcoal, lightDayUi.foregroundColor)
    assertEquals(Color.Transparent, lightDayUi.containerScrimColor)
    assertFalse(lightDayUi.isNightOverrideActive)

    val darkDayState = readAdaptiveContrastState(context, config, wallpaperLuminance = 0.25f)
    val darkDayUi = resolveUnifiedAdaptiveContrast(darkDayState)
    assertEquals(AdaptiveNightSoftWhite, darkDayUi.foregroundColor)
    assertEquals(Color.Transparent, darkDayUi.containerScrimColor)
    assertFalse(darkDayUi.isNightOverrideActive)

    // Bedtime daltonizer enabled alone (even with default daltonizer value) activates crisp white + tight dark shadow with transparent backdrop
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 1)
    val bedtimeState = readAdaptiveContrastState(context, config, wallpaperLuminance = 0.72f)
    assertTrue(bedtimeState.isDimOrBedtime)
    assertTrue(bedtimeState.isOverrideActive)
    val bedtimeUi = resolveUnifiedAdaptiveContrast(bedtimeState)
    assertEquals(Color.White, bedtimeUi.foregroundColor)
    assertEquals(Color.Transparent, bedtimeUi.containerScrimColor)
    assertEquals(0.85f, bedtimeUi.textShadowColor.alpha, 0.02f)
    assertEquals(1.4f, bedtimeUi.textShadowBlurDp, 0.01f)
    assertTrue(bedtimeUi.isNightOverrideActive)

    // Reverts cleanly when Bedtime turns off and brightness >= 15%
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    val reverted = readAdaptiveContrastState(context, config, wallpaperLuminance = 0.72f)
    val revertedUi = resolveUnifiedAdaptiveContrast(reverted)
    assertEquals(AdaptiveDayCharcoal, revertedUi.foregroundColor)
    assertFalse(revertedUi.isNightOverrideActive)
  }

  @Test
  fun `veil accessibility service enabled check matches enabled accessibility service setting`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val component = VeilAccessibilityService.componentName(context)

    Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
    Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
    assertFalse(VeilAccessibilityService.isEnabled(context))

    Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      "com.other.pkg/.OtherService:${component.flattenToShortString()}",
    )
    assertTrue(VeilAccessibilityService.isEnabled(context))

    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      component.flattenToString(),
    )
    assertTrue(VeilAccessibilityService.isEnabled(context))
  }

  @Test
  fun `perceptual gamma brightness conversion matches pixel oled display slider curve and only triggers below 15 percent`() {
    val atZero = convertLinearToGammaSliderFraction(0f)
    val atLow008 = convertLinearToGammaSliderFraction(0.008f)
    val atPixel16Pct = convertLinearToGammaSliderFraction(0.01f)
    val atPixel35Pct = convertLinearToGammaSliderFraction(0.02f)
    val atPixel52Pct = convertLinearToGammaSliderFraction(0.03f)
    val atMidLinear = convertLinearToGammaSliderFraction(0.15f)
    val atMax = convertLinearToGammaSliderFraction(1.0f)

    assertEquals(0f, atZero, 0.001f)
    assertTrue((atLow008 * 100f) < 15f)
    assertEquals(16, (atPixel16Pct * 100f).toInt() + if ((atPixel16Pct * 100f) % 1f >= 0.5f) 1 else 0)
    assertEquals(35, (atPixel35Pct * 100f).toInt() + if ((atPixel35Pct * 100f) % 1f >= 0.5f) 1 else 0)
    assertEquals(52, (atPixel52Pct * 100f).toInt() + if ((atPixel52Pct * 100f) % 1f >= 0.5f) 1 else 0)
    assertTrue((atMidLinear * 100f) in 68f..74f)
    assertEquals(1f, atMax, 0.001f)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "bedtime_mode", 0)
    Settings.Global.putInt(context.contentResolver, "bedtime_mode", 0)

    // 0.03f linear is 52% Display slider -> must NOT trigger low-brightness mode
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.03f)
    val fiftyTwoPctState = readAdaptiveContrastState(context, config)
    assertFalse(fiftyTwoPctState.isLowBrightness)
    assertFalse(fiftyTwoPctState.isOverrideActive)
    assertEquals(52, fiftyTwoPctState.brightnessPercent)

    // 0.02f linear is 35% Display slider -> must NOT trigger low-brightness mode
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.02f)
    val thirtyFivePctState = readAdaptiveContrastState(context, config)
    assertFalse(thirtyFivePctState.isLowBrightness)
    assertEquals(35, thirtyFivePctState.brightnessPercent)

    // 0.01f linear is 16% Display slider -> must NOT trigger low-brightness mode
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.01f)
    val sixteenPctState = readAdaptiveContrastState(context, config)
    assertFalse(sixteenPctState.isLowBrightness)
    assertEquals(16, sixteenPctState.brightnessPercent)

    // 0.008f linear is < 15% Display slider -> triggers low-brightness mode
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.008f)
    val lowSliderState = readAdaptiveContrastState(context, config)
    assertTrue(lowSliderState.isLowBrightness)
    assertTrue(lowSliderState.isOverrideActive)
    assertTrue(lowSliderState.brightnessPercent < 15)
  }

  @Test
  fun `custom adaptive brightness threshold slider clamps 5 to 50 percent and bedtime overrides regardless of threshold`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    repo.setAdaptiveContrastBrightnessThresholdPercent(2)
    assertEquals(5, repo.preferencesFlow.first().adaptiveContrastBrightnessThresholdPercent)

    repo.setAdaptiveContrastBrightnessThresholdPercent(80)
    assertEquals(50, repo.preferencesFlow.first().adaptiveContrastBrightnessThresholdPercent)

    repo.setAdaptiveContrastBrightnessThresholdPercent(40)
    assertEquals(40, repo.preferencesFlow.first().adaptiveContrastBrightnessThresholdPercent)

    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "bedtime_mode", 0)
    Settings.Global.putInt(context.contentResolver, "bedtime_mode", 0)

    // 0.02f linear = 35% slider -> triggers when threshold is 40%
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.02f)
    val belowFortyState = readAdaptiveContrastState(context, config, brightnessThresholdPercent = 40)
    assertEquals(35, belowFortyState.brightnessPercent)
    assertTrue(belowFortyState.isLowBrightness)
    assertTrue(belowFortyState.isOverrideActive)

    // 0.03f linear = 52% slider -> stays normal when threshold is 40%
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.03f)
    val aboveFortyState = readAdaptiveContrastState(context, config, brightnessThresholdPercent = 40)
    assertEquals(52, aboveFortyState.brightnessPercent)
    assertFalse(aboveFortyState.isLowBrightness)
    assertFalse(aboveFortyState.isOverrideActive)

    // 0.01f linear = 16% slider does NOT trigger low brightness at 5% threshold,
    // yet Extra Dim still forces override active regardless of threshold.
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.01f)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 1)
    val extraDimAtHighBright = readAdaptiveContrastState(context, config, brightnessThresholdPercent = 5)
    assertFalse(extraDimAtHighBright.isLowBrightness)
    assertTrue(extraDimAtHighBright.isDimOrBedtime)
    assertTrue(extraDimAtHighBright.isOverrideActive)

    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
  }

  @Test
  fun `surface palette keeps dark frosted obsidian container shade even during adaptive night contrast`() {
    val normalPalette = resolveSurfacePalette(
      surfaceStyle = SurfaceStyleId.DARK_TRANSLUCENT,
      isLightWallpaper = false,
      adaptive = AdaptiveContrastState(),
    )
    assertEquals(VeilPopupBase, normalPalette.containerBase)
    assertFalse(normalPalette.isLightSurface)

    val overridePalette = resolveSurfacePalette(
      surfaceStyle = SurfaceStyleId.DARK_TRANSLUCENT,
      isLightWallpaper = false,
      adaptive = AdaptiveContrastState(isLowBrightness = true, adaptiveNightContrastEnabled = true),
    )
    assertEquals(VeilPopupBase, overridePalette.containerBase)
    assertFalse(overridePalette.isLightSurface)

    val unifiedObsidian = resolveUnifiedObsidianSurfacePalette(opacity = 0.42f)
    assertEquals(VeilPopupBase, unifiedObsidian.containerBase)
    assertEquals(VeilPopupBase.copy(alpha = 0.42f), unifiedObsidian.cardColor)
    assertFalse(unifiedObsidian.isLightSurface)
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

    // 400dp wide, 80dp..880dp tall => cellWidth=80dp, cellHeight=50dp
    // Folder width=72dp, height=72dp centered in col 2 (center x = 200 -> left = 164), row 7 (y = 80 + 375 - 36 = 419)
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

    // Mid-way between cells should NOT be aligned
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

    // Widget snaps top-left to col 1 (80dp), row 4 (80 + 4 * 50 = 280dp)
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
  fun `custom 9 folder icons are present in FolderIconKey and resolve to distinct vectors`() {
    val newKeys = listOf(
      FolderIconKey.UTILITIES_WRENCH_SLIDER,
      FolderIconKey.HEALTH_ECG,
      FolderIconKey.ENTERTAINMENT_HEADPHONES,
      FolderIconKey.SOCIAL_CHAT_BUBBLES,
      FolderIconKey.SOCIAL_DUAL_USERS,
      FolderIconKey.FINANCE_BANK_CARD,
      FolderIconKey.FINANCE_CARDS_GROWTH,
      FolderIconKey.WORK_BRIEFCASE_OUTLINE,
      FolderIconKey.WORK_DOCUMENT_FOLDER,
    )
    assertEquals(9, newKeys.size)
    assertTrue(FolderIconKey.allKeys.containsAll(newKeys))
    val vectors = newKeys.map { folderIconForKey(it) }
    assertEquals(9, vectors.map { it.name }.toSet().size)
  }

  @Test
  fun `work profile header toggle displays only when work profile exists and folder is Work or contains work apps`() {
    val myHandle = android.os.Process.myUserHandle()
    val personalApp = AppItem(
      componentKey = "com.example.personal/.Main|0",
      packageName = "com.example.personal",
      className = "com.example.personal.Main",
      label = "Notes",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val workApp = AppItem(
      componentKey = "com.example.work/.Main|10",
      packageName = "com.example.work",
      className = "com.example.work.Main",
      label = "Slack",
      userHandle = myHandle,
      userSerialNumber = 10L,
      isWorkProfile = true,
      iconBitmap = null,
    )

    assertFalse(shouldShowWorkProfileToggle("Work", listOf(workApp), hasManagedWorkProfile = false))
    assertTrue(shouldShowWorkProfileToggle("Work", listOf(personalApp), hasManagedWorkProfile = true))
    assertTrue(shouldShowWorkProfileToggle("work", emptyList(), hasManagedWorkProfile = true))
    assertTrue(shouldShowWorkProfileToggle("Office", listOf(personalApp, workApp), hasManagedWorkProfile = true))
    assertFalse(shouldShowWorkProfileToggle("Games", listOf(personalApp), hasManagedWorkProfile = true))
  }

  @Test
  fun `radial folder arc places Button Settings far-left, clamps near screen edges, and respects deadzone and outside cancellation`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )
    val folders = listOf("f1", "f2", "f3", "f4", "f5").map { id ->
      HomeFolderUi(
        folder = AppFolder(id = id, name = id.uppercase()),
        apps = emptyList(),
        isExpanded = false,
      )
    }

    // Centered origin (206dp, 760dp) on 412x892 screen at 1f density
    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertEquals(entries.size, centerLayout.slots.size)
    assertEquals(RADIAL_BUTTON_SETTINGS_ID, centerLayout.slots.first().entryId)
    assertTrue(centerLayout.slots.first().centerPx.x < centerLayout.slots.last().centerPx.x)

    // Center deadzone returns null
    assertNull(hitTestRadialSlot(centerLayout, Offset(206f, 750f)))
    // Downward outside arc returns null
    assertNull(hitTestRadialSlot(centerLayout, Offset(206f, 845f)))
    // Sliding toward far-left targets ButtonSettings
    val leftSlot = hitTestRadialSlot(centerLayout, centerLayout.slots.first().centerPx)
    assertEquals(RadialArcTarget.ButtonSettings, resolveRadialTarget(leftSlot, folders))
    // Sliding toward top folder targets that folder
    val midSlot = hitTestRadialSlot(centerLayout, centerLayout.slots[3].centerPx)
    assertEquals(RadialArcTarget.Folder("f3"), resolveRadialTarget(midSlot, folders))

    // Right-edge origin clamps all slots inside horizontal screen margins
    val rightLayout = computeRadialArcLayout(
      originPx = Offset(360f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertTrue(rightLayout.slots.all { it.centerPx.x in 30f..382f })
  }

  @Test
  fun `hideDesktopFolders preference persists and round-trips through backup json`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    assertFalse(repo.preferencesFlow.first().hideDesktopFolders)
    repo.setHideDesktopFolders(true)
    assertTrue(repo.preferencesFlow.first().hideDesktopFolders)

    val backupJson = repo.exportBackupJson()
    repo.setHideDesktopFolders(false)
    assertFalse(repo.preferencesFlow.first().hideDesktopFolders)

    assertTrue(repo.importBackupJson(backupJson))
    assertTrue(repo.preferencesFlow.first().hideDesktopFolders)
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
  fun `global folder color preference persists independently from app icon tint`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    repo.setMasterAccentColorArgb(0xFF1E88E5L)
    repo.setGlobalFolderColorArgb(0xFF8E24AAL)

    val loaded = repo.preferencesFlow.first()
    assertEquals(0xFF8E24AAL, loaded.globalFolderColorArgb)
    assertEquals(0xFF1E88E5L, loaded.appIconColorArgb)
  }

  @Test
  fun `unified surface opacity follows slider directly across full range in normal and night modes`() {
    val normal = AdaptiveContrastState(isLowBrightness = false, isDimOrBedtime = false)
    val night = AdaptiveContrastState(isLowBrightness = true, adaptiveNightContrastEnabled = true)

    assertEquals(0.0f, resolveUnifiedSurfaceOpacity(0.0f, normal), 0.001f)
    assertEquals(0.08f, resolveUnifiedSurfaceOpacity(0.08f, normal), 0.001f)
    assertEquals(0.62f, resolveUnifiedSurfaceOpacity(0.62f, normal), 0.001f)

    assertEquals(0.0f, resolveUnifiedSurfaceOpacity(0.0f, night), 0.001f)
    assertEquals(0.10f, resolveUnifiedSurfaceOpacity(0.10f, night), 0.001f)
    assertEquals(0.45f, resolveUnifiedSurfaceOpacity(0.45f, night), 0.001f)

    val nightZeroPalette = resolveUnifiedObsidianSurfacePalette(
      opacity = resolveUnifiedSurfaceOpacity(0.0f, night),
    )
    assertEquals(0.0f, nightZeroPalette.cardColor.alpha, 0.001f)

    val nightHalfPalette = resolveUnifiedObsidianSurfacePalette(
      opacity = resolveUnifiedSurfaceOpacity(0.55f, night),
    )
    assertEquals(VeilPopupBase, nightHalfPalette.containerBase)
    assertEquals(0.55f, nightHalfPalette.cardColor.alpha, 0.001f)
  }

  @Test
  fun `notification preview dynamically pushes down overlapping icons below and restores on dismiss`() {
    val folder = HomeNotificationLayoutCandidate(
      itemId = "folder_msg",
      restingLeftDp = 0f,
      restingTopDp = 200f,
      baseWidthDp = 160f,
      baseHeightDp = 48f,
      expandedLeftDp = 0f,
      expandedRightDp = 220f,
      expandedHeightDp = 112f,
      isShowingPreview = true,
    )
    val belowInSameCol = HomeNotificationLayoutCandidate(
      itemId = "fav_phone",
      restingLeftDp = 0f,
      restingTopDp = 256f,
      baseWidthDp = 150f,
      baseHeightDp = 48f,
      expandedLeftDp = 0f,
      expandedRightDp = 150f,
      expandedHeightDp = 48f,
      isShowingPreview = false,
    )
    val thirdRowCascaded = HomeNotificationLayoutCandidate(
      itemId = "fav_cam",
      restingLeftDp = 0f,
      restingTopDp = 312f,
      baseWidthDp = 150f,
      baseHeightDp = 48f,
      expandedLeftDp = 0f,
      expandedRightDp = 150f,
      expandedHeightDp = 48f,
      isShowingPreview = false,
    )
    val otherColumn = HomeNotificationLayoutCandidate(
      itemId = "fav_notes",
      restingLeftDp = 230f,
      restingTopDp = 256f,
      baseWidthDp = 120f,
      baseHeightDp = 48f,
      expandedLeftDp = 230f,
      expandedRightDp = 350f,
      expandedHeightDp = 48f,
      isShowingPreview = false,
    )

    val offsets = computeNotificationPreviewPushOffsets(
      candidates = listOf(folder, belowInSameCol, thirdRowCascaded, otherColumn),
      minVerticalGapDp = 6f,
    )
    // folder bottom = 200 + 112 = 312 -> fav_phone moves from 256 to 318 (+62dp)
    assertEquals(62f, offsets["fav_phone"] ?: 0f, 0.01f)
    // fav_phone effective bottom = 318 + 48 = 366 -> fav_cam moves from 312 to 372 (+60dp)
    assertEquals(60f, offsets["fav_cam"] ?: 0f, 0.01f)
    // separate horizontal column stays completely unmoved
    assertFalse(offsets.containsKey("fav_notes"))

    // Dismissing preview clears all offsets back to resting positions
    val cleared = computeNotificationPreviewPushOffsets(
      candidates = listOf(
        folder.copy(expandedHeightDp = 48f, isShowingPreview = false),
        belowInSameCol,
        thirdRowCascaded,
        otherColumn,
      ),
    )
    assertTrue(cleared.isEmpty())
  }

  @Test
  fun `locked defaults force tile popup layout active home media player and synced edge bar opacity`() = runBlocking<Unit> {
    assertEquals(FolderPopupLayout.TILE, FolderPopupDefaults.DEFAULT_LAYOUT)
    assertEquals(FolderPopupLayout.TILE, LauncherPreferences().folderPopupLayout)
    assertTrue(LauncherPreferences().showMusicPlayerOnHome)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.setFolderPopupLayout(FolderPopupLayout.LIST)
    repo.setShowMusicPlayerOnHome(false)
    repo.setFolderPopupOpacity(0.37f)

    val loaded = repo.preferencesFlow.first()
    assertEquals(FolderPopupLayout.TILE, loaded.folderPopupLayout)
    assertTrue(loaded.showMusicPlayerOnHome)
    assertEquals(0.37f, loaded.folderPopupOpacity, 0.001f)
    assertEquals(0.37f, loaded.edgePanelHandleOpacity, 0.001f)
  }

  @Test
  fun `clock pre-add staging applies on confirm and restores snapshot on cancel`() = runBlocking<Unit> {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val repo = LauncherPreferencesRepository(application)
    repo.setClockSettings(clockStyleId = ClockStyleId.STACKED_SOFT, showAlarm = true, showBattery = true)
    repo.setUseFahrenheit(true)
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
      viewModel.setUseFahrenheit(false)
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
      viewModel.setUseFahrenheit(false)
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
  fun `edge panel overlay theme disables force dark and uses dark frosted obsidian palette`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val themedContext = ContextThemeWrapper(context, R.style.Theme_MyApplication)
    val typedArray = themedContext.obtainStyledAttributes(intArrayOf(android.R.attr.forceDarkAllowed))
    try {
      assertFalse(typedArray.getBoolean(0, true))
    } finally {
      typedArray.recycle()
    }

    val nightContrast = AdaptiveContrastState(
      isLowBrightness = true,
      adaptiveNightContrastEnabled = true,
      wallpaperLuminance = 0.92f,
    )
    val resolvedOpacity = resolveUnifiedSurfaceOpacity(0.72f, nightContrast)
    val palette = resolveUnifiedObsidianSurfacePalette(resolvedOpacity)
    assertEquals(VeilPopupBase, palette.containerBase)
    assertEquals(VeilPopupBase.copy(alpha = 0.72f), palette.cardColor)
    assertFalse(palette.isLightSurface)
  }

  @Test
  fun `notification preview displays on side with most screen space and pushes icons below without cutoff`() {
    // Right-aligned folder at right edge -> expands leftward (alignEnd = true)
    val rightFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 290f,
      anchorWidthDp = 110f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = true,
    )
    assertTrue(rightFolder.alignEnd)
    assertEquals(260f, rightFolder.maxPreviewWidthDp, 0.01f)

    // Left-aligned folder dragged near right edge -> also flips preview to left side (more room)
    val draggedRightFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 340f,
      anchorWidthDp = 50f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = false,
    )
    assertTrue(draggedRightFolder.alignEnd)
    assertEquals(260f, draggedRightFolder.maxPreviewWidthDp, 0.01f)

    // Right-aligned folder dragged to left edge -> displays preview on right side (390dp vs 110dp)
    val draggedLeftFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 10f,
      anchorWidthDp = 100f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = true,
    )
    assertFalse(draggedLeftFolder.alignEnd)
    assertEquals(260f, draggedLeftFolder.maxPreviewWidthDp, 0.01f)

    // Near midpoint (228dp left vs 220dp right) -> caps width to available 228dp so nothing clips
    val midpointFolder = resolveNotificationPreviewSide(
      anchorLeftDp = 180f,
      anchorWidthDp = 48f,
      canvasMaxWidthDp = 400f,
      preferAlignEndOnTie = false,
    )
    assertTrue(midpointFolder.alignEnd)
    assertEquals(228f, midpointFolder.maxPreviewWidthDp, 0.01f)

    // Right-aligned folder preview extending leftward pushes down icon under its left-extended span
    val pushOffsets = computeNotificationPreviewPushOffsets(
      candidates = listOf(
        HomeNotificationLayoutCandidate(
          itemId = "folder_right",
          restingLeftDp = 290f,
          restingTopDp = 200f,
          baseWidthDp = 110f,
          baseHeightDp = 48f,
          expandedLeftDp = 140f,
          expandedRightDp = 400f,
          expandedHeightDp = 110f,
          isShowingPreview = true,
        ),
        HomeNotificationLayoutCandidate(
          itemId = "app_under_preview",
          restingLeftDp = 160f,
          restingTopDp = 250f,
          baseWidthDp = 100f,
          baseHeightDp = 48f,
          expandedLeftDp = 160f,
          expandedRightDp = 260f,
          expandedHeightDp = 48f,
          isShowingPreview = false,
        ),
        HomeNotificationLayoutCandidate(
          itemId = "app_far_left",
          restingLeftDp = 0f,
          restingTopDp = 250f,
          baseWidthDp = 120f,
          baseHeightDp = 48f,
          expandedLeftDp = 0f,
          expandedRightDp = 120f,
          expandedHeightDp = 48f,
          isShowingPreview = false,
        ),
      ),
      minVerticalGapDp = 6f,
    )
    assertEquals(66f, pushOffsets["app_under_preview"] ?: 0f, 0.01f)
    assertFalse(pushOffsets.containsKey("app_far_left"))
  }

  @Test
  fun `drawer search evaluator computes live math and unit conversions while ignoring plain app queries`() {
    val mul = evaluateDrawerQuery("48 * 1.07") as? DrawerInstantResult.MathResult
    assertNotNull(mul)
    assertEquals("51.36", mul?.formattedAnswer)
    assertEquals("51.36", mul?.copyText)

    val parens = evaluateDrawerQuery("(120 + 35) / 2") as? DrawerInstantResult.MathResult
    assertNotNull(parens)
    assertEquals("77.5", parens?.formattedAnswer)

    val percentOf = evaluateDrawerQuery("15% of 84") as? DrawerInstantResult.MathResult
    assertNotNull(percentOf)
    assertEquals("12.6", percentOf?.formattedAnswer)

    val temp = evaluateDrawerQuery("180C to F") as? DrawerInstantResult.UnitConversionResult
    assertNotNull(temp)
    assertEquals("356 °F", temp?.formattedAnswer)
    assertEquals("356 °F", temp?.copyText)

    val milesToKm = evaluateDrawerQuery("5 miles to km") as? DrawerInstantResult.UnitConversionResult
    assertNotNull(milesToKm)
    assertEquals("8.0467 km", milesToKm?.formattedAnswer)

    val ozToLbs = evaluateDrawerQuery("72 oz to lbs") as? DrawerInstantResult.UnitConversionResult
    assertNotNull(ozToLbs)
    assertEquals("4.5 lbs", ozToLbs?.formattedAnswer)

    assertNull(evaluateDrawerQuery("2048"))
    assertNull(evaluateDrawerQuery("1Password"))
    assertNull(evaluateDrawerQuery("Settings"))
    assertNull(evaluateDrawerQuery("48 *"))
    assertNull(evaluateDrawerQuery(""))
  }

  @Test
  fun `drawer contact matcher ranks exact and prefix name matches and skips contacts without numbers`() {
    val contacts = listOf(
      DeviceContact(
        contactId = 1L,
        lookupKey = "k1",
        displayName = "Alex Mercer",
        phoneNumbers = listOf("555-0101"),
        normalizedNumbers = setOf("5550101"),
      ),
      DeviceContact(
        contactId = 2L,
        lookupKey = "k2",
        displayName = "Sam Carter",
        phoneNumbers = listOf("555-0199"),
        normalizedNumbers = setOf("5550199"),
        isStarred = true,
      ),
      DeviceContact(
        contactId = 3L,
        lookupKey = "k3",
        displayName = "Sam",
        phoneNumbers = listOf("555-0142"),
        normalizedNumbers = setOf("5550142"),
      ),
      DeviceContact(
        contactId = 4L,
        lookupKey = "k4",
        displayName = "Sam Without Phone",
        phoneNumbers = emptyList(),
      ),
      DeviceContact(
        contactId = 5L,
        lookupKey = "k5",
        displayName = "Jordan Samuels",
        phoneNumbers = listOf("555-0177"),
        normalizedNumbers = setOf("5550177"),
      ),
    )

    assertTrue(matchDrawerContacts("s", contacts).isEmpty())

    val samMatches = matchDrawerContacts("sam", contacts)
    assertEquals(listOf(3L, 2L, 5L), samMatches.map { it.contactId })

    val digitMatches = matchDrawerContacts("0199", contacts)
    assertEquals(listOf(2L), digitMatches.map { it.contactId })
  }

  @Test
  fun `health edge pill preferences persist edge side offset metrics goals and backup round trip`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    repo.setHealthEdgePillEnabled(false)
    repo.setHealthEdgePillPosition(HealthEdgeSide.LEFT, 0.64f)
    repo.setHealthEdgePillMetrics(
      listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
    )
    repo.setHealthStepGoal(12_500)
    repo.setHealthCalorieGoal(750)

    val loaded = repo.preferencesFlow.first()
    assertFalse(loaded.healthEdgePillEnabled)
    assertEquals(HealthEdgeSide.LEFT, loaded.healthEdgePillSide)
    assertEquals(0.64f, loaded.healthEdgePillOffsetYFraction, 0.001f)
    assertEquals(
      listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
      loaded.healthEdgePillMetrics,
    )
    assertEquals(12_500, loaded.healthStepGoal)
    assertEquals(750, loaded.healthCalorieGoal)

    val backupJson = repo.exportBackupJson()
    // Reset to defaults before importing backup
    repo.setHealthEdgePillEnabled(true)
    repo.setHealthEdgePillPosition(HealthEdgeSide.RIGHT, 0.22f)
    repo.setHealthEdgePillMetrics(HealthEdgePillDefaults.DEFAULT_METRICS)
    repo.setHealthStepGoal(10_000)
    repo.setHealthCalorieGoal(500)

    repo.importBackupJson(backupJson)
    val restored = repo.preferencesFlow.first()
    assertFalse(restored.healthEdgePillEnabled)
    assertEquals(HealthEdgeSide.LEFT, restored.healthEdgePillSide)
    assertEquals(0.64f, restored.healthEdgePillOffsetYFraction, 0.001f)
    assertEquals(
      listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
      restored.healthEdgePillMetrics,
    )
    assertEquals(12_500, restored.healthStepGoal)
    assertEquals(750, restored.healthCalorieGoal)
  }

  @Test
  fun `health pill metric builder formats steps heart rate sleep calories distance and empty fallbacks`() {
    val snapshot = HealthMetricsSnapshot(
      availability = HealthConnectAvailability.AVAILABLE,
      hasAnyReadPermission = true,
      stepsToday = 7_500L,
      latestHeartRateBpm = 68L,
      sleepDurationMinutes = 455L,
      activeCaloriesKcal = 600.0,
      distanceKm = 5.0,
    )

    val metricDisplay = buildHealthPillDisplayMetrics(
      selectedMetricKeys = listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.HEART_RATE.key,
        HealthMetricType.SLEEP.key,
        HealthMetricType.ACTIVE_CALORIES.key,
        HealthMetricType.DISTANCE.key,
      ),
      snapshot = snapshot,
      stepGoal = 10_000,
      calorieGoal = 500,
      useImperialDistance = false,
      unitStepsLabel = "steps",
      unitBpmLabel = "bpm",
      unitSleepLabel = "sleep",
      unitKcalLabel = "kcal",
      unitKmLabel = "km",
      unitMiLabel = "mi",
    )

    assertEquals(5, metricDisplay.size)
    assertEquals(HealthMetricType.STEPS, metricDisplay[0].type)
    assertEquals(0.75f, metricDisplay[0].progressFraction, 0.001f)
    assertEquals("steps", metricDisplay[0].secondaryText)

    assertEquals(HealthMetricType.HEART_RATE, metricDisplay[1].type)
    assertEquals("68", metricDisplay[1].primaryText)
    assertEquals("bpm", metricDisplay[1].secondaryText)

    assertEquals(HealthMetricType.SLEEP, metricDisplay[2].type)
    assertEquals("7h", metricDisplay[2].primaryText)
    assertEquals("35m", metricDisplay[2].secondaryText)

    assertEquals(HealthMetricType.ACTIVE_CALORIES, metricDisplay[3].type)
    assertEquals("600", metricDisplay[3].primaryText)
    assertEquals(1.0f, metricDisplay[3].progressFraction, 0.001f)

    assertEquals(HealthMetricType.DISTANCE, metricDisplay[4].type)
    assertEquals("5.0", metricDisplay[4].primaryText)
    assertEquals("km", metricDisplay[4].secondaryText)

    val imperialAndEmpty = buildHealthPillDisplayMetrics(
      selectedMetricKeys = emptyList(),
      snapshot = HealthMetricsSnapshot(distanceKm = 10.0),
      stepGoal = 10_000,
      calorieGoal = 500,
      useImperialDistance = true,
      unitStepsLabel = "steps",
      unitBpmLabel = "bpm",
      unitSleepLabel = "sleep",
      unitKcalLabel = "kcal",
      unitKmLabel = "km",
      unitMiLabel = "mi",
    )
    assertEquals(3, imperialAndEmpty.size)
    assertEquals("--", imperialAndEmpty[0].primaryText)
    assertEquals(0f, imperialAndEmpty[0].progressFraction, 0.001f)
    assertEquals("--", imperialAndEmpty[1].primaryText)
    assertEquals("--", imperialAndEmpty[2].primaryText)
    assertEquals("sleep", imperialAndEmpty[2].secondaryText)

    val imperialDist = buildHealthPillDisplayMetrics(
      selectedMetricKeys = listOf(HealthMetricType.DISTANCE.key),
      snapshot = HealthMetricsSnapshot(distanceKm = 10.0),
      stepGoal = 10_000,
      calorieGoal = 500,
      useImperialDistance = true,
      unitStepsLabel = "steps",
      unitBpmLabel = "bpm",
      unitSleepLabel = "sleep",
      unitKcalLabel = "kcal",
      unitKmLabel = "km",
      unitMiLabel = "mi",
    )
    assertEquals("6.2", imperialDist.first().primaryText)
    assertEquals("mi", imperialDist.first().secondaryText)
  }

  @Test
  fun `google places api key saves trims clears and stays excluded from backup export`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    repo.setGooglePlacesApiKey("  AIzaSyTestPlacesKey123  ")
    val saved = repo.preferencesFlow.first()
    assertEquals("AIzaSyTestPlacesKey123", saved.googlePlacesApiKey)

    val backupJson = repo.exportBackupJson()
    assertFalse(backupJson.contains("AIzaSyTestPlacesKey123"))

    repo.setGooglePlacesApiKey("   ")
    val cleared = repo.preferencesFlow.first()
    assertEquals("", cleared.googlePlacesApiKey)
  }

  @Test
  fun `places autocomplete gating skips blank keys short queries and math or unit expressions`() {
    val validKey = "AIzaSyTestPlacesKey123"
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("coffee", ""))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("coffee", "   "))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("co", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("  ca  ", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("48 * 1.07", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("(120 + 35) / 2", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("180C to F", validKey))
    assertFalse(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("48 *", validKey))

    assertTrue(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("coffee", validKey))
    assertTrue(PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete("1600 Amphitheatre", validKey))
  }

  @Test
  fun `places autocomplete sends required headers and parses up to five structured predictions`() = runBlocking {
    var capturedUrl = ""
    var capturedMethod = ""
    var capturedApiKey = ""
    var capturedFieldMask = ""
    var capturedContentType = ""
    var capturedBody = ""

    val sampleResponseJson = """
      {
        "suggestions": [
          {
            "placePrediction": {
              "placeId": "pid-1",
              "text": { "text": "Blue Bottle Coffee, Ferry Building, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Blue Bottle Coffee" },
                "secondaryText": { "text": "Ferry Building, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-2",
              "text": { "text": "Sightglass Coffee, 7th Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Sightglass Coffee" },
                "secondaryText": { "text": "7th Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-3",
              "text": { "text": "Philz Coffee, Berry Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Philz Coffee" },
                "secondaryText": { "text": "Berry Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-4",
              "text": { "text": "Ritual Coffee Roasters, Valencia Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Ritual Coffee Roasters" },
                "secondaryText": { "text": "Valencia Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-5",
              "text": { "text": "Four Barrel Coffee, Valencia Street, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Four Barrel Coffee" },
                "secondaryText": { "text": "Valencia Street, San Francisco, CA" }
              }
            }
          },
          {
            "placePrediction": {
              "placeId": "pid-6",
              "text": { "text": "Extra Sixth Place, San Francisco, CA" },
              "structuredFormat": {
                "mainText": { "text": "Extra Sixth Place" },
                "secondaryText": { "text": "San Francisco, CA" }
              }
            }
          }
        ]
      }
    """.trimIndent()

    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        capturedUrl = req.url.toString()
        capturedMethod = req.method
        capturedApiKey = req.header("X-Goog-Api-Key").orEmpty()
        capturedFieldMask = req.header("X-Goog-FieldMask").orEmpty()
        capturedContentType = req.header("Content-Type").orEmpty()
        val buffer = Buffer()
        req.body?.writeTo(buffer)
        capturedBody = buffer.readUtf8()
        Response.Builder()
          .request(req)
          .protocol(Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .body(sampleResponseJson.toResponseBody("application/json".toMediaType()))
          .build()
      }
      .build()

    val repo = PlacesAutocompleteRepository(
      context = null,
      endpointUrl = PlacesAutocompleteRepository.PLACES_AUTOCOMPLETE_URL,
      httpClient = mockClient,
    )
    val predictions = repo.fetchAutocomplete(query = "coffee", apiKey = "AIzaSyLiveKey999")

    assertEquals(PlacesAutocompleteRepository.PLACES_AUTOCOMPLETE_URL, capturedUrl)
    assertEquals("POST", capturedMethod)
    assertEquals("AIzaSyLiveKey999", capturedApiKey)
    assertEquals(PlacesAutocompleteRepository.FIELD_MASK, capturedFieldMask)
    assertTrue(capturedContentType.startsWith("application/json"))

    val bodyJson = JSONObject(capturedBody)
    assertEquals("coffee", bodyJson.getString("input"))
    assertFalse(bodyJson.getBoolean("includeQueryPredictions"))

    assertEquals(5, predictions.size)
    assertEquals("pid-1", predictions[0].placeId)
    assertEquals("Blue Bottle Coffee", predictions[0].mainText)
    assertEquals("Ferry Building, San Francisco, CA", predictions[0].secondaryText)
    assertEquals("Blue Bottle Coffee, Ferry Building, San Francisco, CA", predictions[0].fullText)
    assertEquals("pid-5", predictions[4].placeId)

    val biasedBody = JSONObject(
      PlacesAutocompleteRepository.buildRequestBodyJson(
        query = "coffee",
        latitude = 37.7749,
        longitude = -122.4194,
      ),
    )
    val circle = biasedBody.getJSONObject("locationBias").getJSONObject("circle")
    assertEquals(37.7749, circle.getJSONObject("center").getDouble("latitude"), 0.0001)
    assertEquals(-122.4194, circle.getJSONObject("center").getDouble("longitude"), 0.0001)
    assertEquals(25000.0, circle.getDouble("radius"), 0.0001)
  }

  @Test
  fun `places location bias preference defaults true persists toggle and restores from backup`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    assertTrue(repo.preferencesFlow.first().placesUseLocationBias)

    repo.setPlacesUseLocationBias(false)
    assertFalse(repo.preferencesFlow.first().placesUseLocationBias)

    val backupJson = repo.exportBackupJson()
    repo.setPlacesUseLocationBias(true)
    assertTrue(repo.preferencesFlow.first().placesUseLocationBias)

    repo.importBackupJson(backupJson)
    assertFalse(repo.preferencesFlow.first().placesUseLocationBias)
  }

  @Test
  fun `places autocomplete injects 25km locationBias only when permitted and toggle enabled`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val locationManager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val shadowLm = Shadows.shadowOf(locationManager)
    val recentLoc = Location(LocationManager.GPS_PROVIDER).apply {
      latitude = 40.7128
      longitude = -74.0060
      time = System.currentTimeMillis()
    }
    shadowLm.setLastKnownLocation(LocationManager.GPS_PROVIDER, recentLoc)

    var lastRequestBody = ""
    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        val buffer = Buffer()
        req.body?.writeTo(buffer)
        lastRequestBody = buffer.readUtf8()
        Response.Builder()
          .request(req)
          .protocol(Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .body("""{"suggestions":[]}""".toResponseBody("application/json".toMediaType()))
          .build()
      }
      .build()

    val repo = PlacesAutocompleteRepository(
      context = app,
      endpointUrl = PlacesAutocompleteRepository.PLACES_AUTOCOMPLETE_URL,
      httpClient = mockClient,
    )

    // Denied permission -> omit locationBias
    Shadows.shadowOf(app).denyPermissions(
      Manifest.permission.ACCESS_FINE_LOCATION,
      Manifest.permission.ACCESS_COARSE_LOCATION,
    )
    assertFalse(repo.hasLocationPermission())
    repo.fetchAutocomplete(query = "coffee near me", apiKey = "AIzaSyLiveKey999", useLocationBias = true)
    assertFalse(JSONObject(lastRequestBody).has("locationBias"))

    // Granted permission + toggle enabled -> include 25km locationBias circle
    Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
    assertTrue(repo.hasLocationPermission())
    repo.fetchAutocomplete(query = "coffee near me", apiKey = "AIzaSyLiveKey999", useLocationBias = true)
    val biasedJson = JSONObject(lastRequestBody)
    assertTrue(biasedJson.has("locationBias"))
    val circle = biasedJson.getJSONObject("locationBias").getJSONObject("circle")
    assertEquals(40.7128, circle.getJSONObject("center").getDouble("latitude"), 0.0001)
    assertEquals(-74.0060, circle.getJSONObject("center").getDouble("longitude"), 0.0001)
    assertEquals(25000.0, circle.getDouble("radius"), 0.0001)

    // Granted permission + toggle disabled -> omit locationBias
    repo.fetchAutocomplete(query = "coffee near me", apiKey = "AIzaSyLiveKey999", useLocationBias = false)
    assertFalse(JSONObject(lastRequestBody).has("locationBias"))
  }

  @Test
  fun `places navigation intents target google maps driving navigation with geo fallback`() {
    val destination = "Blue Bottle Coffee, Ferry Building, San Francisco, CA"
    val (primary, fallback) = buildPlaceNavigationIntents(destination)

    assertEquals(Intent.ACTION_VIEW, primary.action)
    assertEquals("com.google.android.apps.maps", primary.`package`)
    assertEquals("google.navigation", primary.data?.scheme)
    assertTrue(primary.data.toString().startsWith("google.navigation:q="))
    assertTrue(primary.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)

    assertEquals(Intent.ACTION_VIEW, fallback.action)
    assertNull(fallback.`package`)
    assertEquals("geo", fallback.data?.scheme)
    assertTrue(fallback.data.toString().startsWith("geo:0,0?q="))
    assertTrue(fallback.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
  }

  @Test
  fun `flip forecast compact and convex flip glass clock styles exist without light dark duplicates`() {
    assertEquals(8, ClockStyleId.allIds.size)
    assertEquals(8, ClockStyleId.allIds.distinct().size)
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.FLIP_FORECAST_CARD))
    assertEquals(ClockStyleId.FLIP_FORECAST_CARD, ClockStyleId.resolveActiveStyleId(ClockStyleId.COMPACT_FLIP_GLASS_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.CONVEX_FLIP_GLASS_CARD))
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
          SeasonalAtmospherePreset.CLOUDY_OVERCAST -> 3
          SeasonalAtmospherePreset.RAIN -> 63
          SeasonalAtmospherePreset.THUNDERSTORM -> 95
          SeasonalAtmospherePreset.SNOW -> 73
          else -> 0
        },
        isDay = preset != SeasonalAtmospherePreset.CLEAR_NIGHT,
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
      SeasonalAtmospherePreset.RAIN,
      SeasonalAtmospherePreset.THUNDERSTORM,
      SeasonalAtmospherePreset.SNOW,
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
  fun `folder placement toggles absorb to radial fan, move to desktop, and round-trip through backup json`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    val desktopOnly = AppFolder(
      id = "desk_only",
      name = "DeskOnly",
      iconKey = FolderIconKey.TOOLS,
      appKeys = listOf("com.app.one"),
      offsetXdp = 48f,
      offsetYdp = 300f,
      showOnDesktop = true,
      showInRadialFan = false,
    )
    val fanOnly = AppFolder(
      id = "fan_only",
      name = "FanOnly",
      iconKey = FolderIconKey.WORK,
      appKeys = listOf("com.app.two"),
      showOnDesktop = false,
      showInRadialFan = true,
    )
    repo.upsertFolder(desktopOnly)
    repo.upsertFolder(fanOnly)

    val initial = repo.preferencesFlow.first().folders
    val initialDesk = initial.first { it.id == "desk_only" }
    val initialFan = initial.first { it.id == "fan_only" }
    assertTrue(initialDesk.showOnDesktop)
    assertFalse(initialDesk.showInRadialFan)
    assertFalse(initialFan.showOnDesktop)
    assertTrue(initialFan.showInRadialFan)

    // Drag-to-absorb removes desktop visibility and enables radial fan
    repo.absorbFolderIntoRadialFan("desk_only")
    val afterAbsorb = repo.preferencesFlow.first().folders.first { it.id == "desk_only" }
    assertFalse(afterAbsorb.showOnDesktop)
    assertTrue(afterAbsorb.showInRadialFan)
    assertEquals(48f, afterAbsorb.offsetXdp)

    // Move to Desktop removes from radial fan and restores desktop placement
    repo.moveFolderToDesktop("fan_only")
    val afterMove = repo.preferencesFlow.first().folders.first { it.id == "fan_only" }
    assertTrue(afterMove.showOnDesktop)
    assertFalse(afterMove.showInRadialFan)

    // Backup round-trip preserves placement flags
    val backupJson = repo.exportBackupJson()
    repo.deleteFolder("desk_only")
    repo.deleteFolder("fan_only")
    assertTrue(repo.importBackupJson(backupJson))

    val restored = repo.preferencesFlow.first().folders
    val restoredDesk = restored.first { it.id == "desk_only" }
    val restoredFan = restored.first { it.id == "fan_only" }
    assertFalse(restoredDesk.showOnDesktop)
    assertTrue(restoredDesk.showInRadialFan)
    assertTrue(restoredFan.showOnDesktop)
    assertFalse(restoredFan.showInRadialFan)
  }

  @Test
  fun `wallpaper shuffle resolver advances multi-photo pools and built-in landscapes daily and on next`() {
    assertEquals(5, BuiltInLandscapeCatalog.items.size)

    val day1Ms = 1_780_000_000_000L
    val day2Ms = day1Ms + 86_400_000L

    val photoHub = WallpaperHubState(
      sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
      photoPoolPaths = listOf("/p1.jpg", "/p2.jpg", "/p3.jpg"),
      photoPoolNames = listOf("Photo 1", "Photo 2", "Photo 3"),
      activePhotoIndex = 0,
      lastShuffleEpochDay = WallpaperShuffleResolver.localEpochDay(day1Ms),
    )
    assertTrue(photoHub.isMultiPhotoShuffling)
    assertEquals(photoHub, WallpaperShuffleResolver.rotateIfNewDay(photoHub, nowMs = day1Ms))

    val photoDay2 = WallpaperShuffleResolver.rotateIfNewDay(photoHub, nowMs = day2Ms)
    assertEquals(1, photoDay2.activePhotoIndex)
    assertEquals("/p2.jpg", photoDay2.activePhotoPath())

    val photoNext = WallpaperShuffleResolver.advanceNext(photoDay2, nowMs = day2Ms)
    assertEquals(2, photoNext.activePhotoIndex)
    val photoWrap = WallpaperShuffleResolver.advanceNext(photoNext, nowMs = day2Ms)
    assertEquals(0, photoWrap.activePhotoIndex)

    val landscapeHub = WallpaperHubState(
      sourceKind = WallpaperSourceKind.BUILT_IN_LANDSCAPES,
      activeLandscapeIndex = 4,
      lastShuffleEpochDay = WallpaperShuffleResolver.localEpochDay(day1Ms),
    )
    val landscapeDay2 = WallpaperShuffleResolver.rotateIfNewDay(landscapeHub, nowMs = day2Ms)
    assertEquals(0, landscapeDay2.activeLandscapeIndex)
    assertEquals("Alpine Lake", landscapeDay2.activeLandscape().title)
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
        DynamicPreviewWeatherMode.RAIN,
        DynamicPreviewWeatherMode.STORM,
        DynamicPreviewWeatherMode.NIGHT,
        DynamicPreviewWeatherMode.AUTO,
      ),
      seen,
    )

    val noonCal = Calendar.getInstance().apply {
      set(2026, Calendar.JUNE, 15, 13, 0, 0)
    }
    val nightCal = Calendar.getInstance().apply {
      set(2026, Calendar.JUNE, 15, 22, 30, 0)
    }
    val weatherWithSun = WeatherState.Loaded(
      temperatureC = 21.0,
      weatherCode = 0,
      summary = "Clear sky",
      isDay = false, // stale flag overridden by explicit sunrise/sunset
      sunriseTimeIso = "2026-06-15T06:00",
      sunsetTimeIso = "2026-06-15T20:15",
    )
    assertTrue(SeasonalDynamicWeatherMapper.isDayFromWeatherOrClock(weatherWithSun, noonCal.timeInMillis))
    assertFalse(SeasonalDynamicWeatherMapper.isDayFromWeatherOrClock(weatherWithSun, nightCal.timeInMillis))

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
    val customHub = WallpaperHubState(
      sourceKind = WallpaperSourceKind.BUILT_IN_LANDSCAPES,
      activeLandscapeIndex = 2,
      makeDynamicEnabled = true,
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
  fun `active bedtime notification detection and radial fan folder icon contrast resolve white in bedtime mode`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val user = Process.myUserHandle()

    fun makeBedtimeSbn(
      pkg: String,
      id: Int,
      title: String,
      text: String,
      flags: Int = Notification.FLAG_ONGOING_EVENT,
      actionTitles: List<String> = emptyList(),
    ): StatusBarNotification {
      val extras = Bundle().apply {
        putCharSequence(Notification.EXTRA_TITLE, title)
        putCharSequence(Notification.EXTRA_TEXT, text)
      }
      @Suppress("DEPRECATION")
      val builder = Notification.Builder(context)
        .setContentTitle(title)
        .setContentText(text)
        .setExtras(extras)
      actionTitles.forEach { actionTitle ->
        @Suppress("DEPRECATION")
        builder.addAction(0, actionTitle, null)
      }
      val notif = builder.build()
      notif.flags = notif.flags or flags
      return StatusBarNotification(pkg, pkg, id, null, 10000, 0, 0, notif, user, 1000L + id)
    }

    // Active Digital Wellbeing Bedtime Mode notification in pull-down shade
    val wellbeingActive = makeBedtimeSbn(
      pkg = "com.google.android.apps.wellbeing",
      id = 1,
      title = "Bedtime mode is on",
      text = "Grayscale, Do Not Disturb",
      flags = Notification.FLAG_ONGOING_EVENT,
      actionTitles = listOf("Turn off", "Pause"),
    )
    assertTrue(VeilNotificationListener.isActiveBedtimeModeNotification(context, wellbeingActive))

    // Active Android System Modes notification
    val systemModesActive = makeBedtimeSbn(
      pkg = "android",
      id = 2,
      title = "Bedtime",
      text = "On until 7:00 AM",
      flags = Notification.FLAG_ONGOING_EVENT,
    )
    assertTrue(VeilNotificationListener.isActiveBedtimeModeNotification(context, systemModesActive))

    // Paused or upcoming reminder should NOT trigger active Bedtime state
    val pausedNotice = makeBedtimeSbn(
      pkg = "com.google.android.apps.wellbeing",
      id = 3,
      title = "Bedtime mode paused",
      text = "Resumes at 11:00 PM",
      flags = Notification.FLAG_ONGOING_EVENT,
      actionTitles = listOf("Resume", "Turn off"),
    )
    assertFalse(VeilNotificationListener.isActiveBedtimeModeNotification(context, pausedNotice))

    val upcomingReminder = makeBedtimeSbn(
      pkg = "com.google.android.apps.wellbeing",
      id = 4,
      title = "Bedtime mode",
      text = "Starts at 10:30 PM",
      flags = 0,
      actionTitles = listOf("Turn on now"),
    )
    assertFalse(VeilNotificationListener.isActiveBedtimeModeNotification(context, upcomingReminder))

    // Unrelated messaging app mentioning bedtime must NOT trigger
    val chatMention = makeBedtimeSbn(
      pkg = "com.whatsapp",
      id = 5,
      title = "Alex",
      text = "Bedtime mode is on for me too",
      flags = Notification.FLAG_ONGOING_EVENT,
    )
    assertFalse(VeilNotificationListener.isActiveBedtimeModeNotification(context, chatMention))

    // Snapshot preserves bedtime notification status
    val snapshot = VeilNotificationListener.buildSnapshot(
      entries = emptyList(),
      isConnected = true,
      isBedtimeNotificationActive = true,
    )
    assertTrue(snapshot.isBedtimeNotificationActive)

    // 5-way radial fan folder icons: dark charcoal on light wallpaper during daytime,
    // switching to crisp white with dark shadow + pack tinting when Bedtime/Night override is active.
    val normalDayLightStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = false,
        isDimOrBedtime = false,
        adaptiveNightContrastEnabled = true,
      ),
    )
    assertEquals(Color(0xFF10151E), normalDayLightStyle.untargetedIconTint)
    assertFalse(normalDayLightStyle.shouldTintUntargetedPackBitmap)

    val bedtimeLightWallpaperStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = false,
        isDimOrBedtime = true,
        adaptiveNightContrastEnabled = true,
      ),
    )
    assertEquals(Color.White, bedtimeLightWallpaperStyle.untargetedIconTint)
    assertTrue(bedtimeLightWallpaperStyle.untargetedShadowTint.luminance() < 0.05f)
    assertTrue(bedtimeLightWallpaperStyle.shouldTintUntargetedPackBitmap)
  }

  @Test
  fun `drawer search decimal period input strips extra space added after period while preserving normal spacing`() {
    // Immediate IME ". " commit after a digit -> "1." with cursor at 2
    val afterImmediateDot = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1", TextRange(1)),
      incoming = TextFieldValue("1. ", TextRange(3)),
    )
    assertEquals("1.", afterImmediateDot.text)
    assertEquals(TextRange(2), afterImmediateDot.selection)

    // Deferred IME auto-space before next digit ("1." -> "1. 5") -> "1.5" with cursor at 3
    val afterDeferredDigit = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1.", TextRange(2)),
      incoming = TextFieldValue("1. 5", TextRange(4)),
    )
    assertEquals("1.5", afterDeferredDigit.text)
    assertEquals(TextRange(3), afterDeferredDigit.selection)

    // Two-step IME auto-space ("1." -> "1. ") -> "1." with cursor at 2
    val afterSeparateSpace = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1.", TextRange(2)),
      incoming = TextFieldValue("1. ", TextRange(3)),
    )
    assertEquals("1.", afterSeparateSpace.text)
    assertEquals(TextRange(2), afterSeparateSpace.selection)

    // Leading decimal ("" -> ". " -> ".5") and after operator ("4 + " -> "4 + . " -> "4 + .25")
    val leadingDot = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("", TextRange(0)),
      incoming = TextFieldValue(". ", TextRange(2)),
    )
    assertEquals(".", leadingDot.text)
    assertEquals(TextRange(1), leadingDot.selection)

    val leadingDigit = normalizeDrawerDecimalPeriodInput(
      previous = leadingDot,
      incoming = TextFieldValue(". 5", TextRange(3)),
    )
    assertEquals(".5", leadingDigit.text)
    assertEquals(TextRange(2), leadingDigit.selection)

    val afterOperator = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("4 + ", TextRange(4)),
      incoming = TextFieldValue("4 + . ", TextRange(6)),
    )
    assertEquals("4 + .", afterOperator.text)
    assertEquals(TextRange(5), afterOperator.selection)

    // Middle-of-expression insertion ("12" -> "1. 2") -> "1.2" with cursor at 2
    val middleInsert = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("12", TextRange(1)),
      incoming = TextFieldValue("1. 2", TextRange(3)),
    )
    assertEquals("1.2", middleInsert.text)
    assertEquals(TextRange(2), middleInsert.selection)

    // Normal spaces after completed decimal or letter-period abbreviations remain untouched
    val spaceAfterNumber = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("1.5", TextRange(3)),
      incoming = TextFieldValue("1.5 ", TextRange(4)),
    )
    assertEquals("1.5 ", spaceAfterNumber.text)

    val spaceAfterAbbrev = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("St.", TextRange(3)),
      incoming = TextFieldValue("St. ", TextRange(4)),
    )
    assertEquals("St. ", spaceAfterAbbrev.text)

    val pastedAddress = normalizeDrawerDecimalPeriodInput(
      previous = TextFieldValue("", TextRange(0)),
      incoming = TextFieldValue("St. Louis, MO", TextRange(13)),
    )
    assertEquals("St. Louis, MO", pastedAddress.text)
  }

  @Test
  fun `bedtime spotify enabled toggle persists, survives backup, gates icon visibility, and formats Throwable messages`() = runBlocking<Unit> {
    // 1) Default preference & visibility gating truth table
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

    // 2) Persisted DataStore preference + backup round-trip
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

    // 3) ViewModel toggles persistence and clears session dismissal when re-enabled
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

    // 4) Throwable diagnostic formatting preserves exact exception class & message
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
  fun `settings bedtimeSpotifyEnabled switch reflects state and toggles preference`() {
    var uiState by mutableStateOf(
      LauncherUiState(
        isSettingsOpen = true,
        settingsTargetGroupId = SettingsGroupId.ICONS_THEME,
        preferences = LauncherPreferences(bedtimeSpotifyEnabled = true),
      ),
    )
    val recordedValues = mutableListOf<Boolean>()

    composeTestRule.setContent {
      MyApplicationTheme(
        adaptiveContrastOverride = AdaptiveContrastState(isDimOrBedtime = true),
      ) {
        SettingsBottomSheet(
          state = uiState,
          onDismiss = {},
          onSetShowFolderLabels = {},
          onSetMenuIconScale = {},
          onSetIconStyle = { _, _ -> },
          onSetUseMonochromeIcons = {},
          onSetDynamicWallpaperAccent = {},
          onSetBedtimeSpotifyEnabled = { enabled ->
            recordedValues += enabled
            uiState = uiState.copy(
              preferences = uiState.preferences.copy(bedtimeSpotifyEnabled = enabled),
            )
          },
          onSetShowNotificationDots = {},
          onSetNotificationPreviewPrivacy = {},
          onSetShowSystemBars = {},
          onSetAutoOpenDrawerKeyboard = {},
          onSetPrimaryButtonApp = {},
          onSetSecondaryButtonApp = {},
          onSetButtonSwipeLeftApp = {},
          onSetButtonSwipeDownApp = {},
          onSetButtonSwipeRightApp = {},
          onSetDualButtonIconKey = {},
          onExportBackup = {},
          onImportBackup = {},
        )
      }
    }

    composeTestRule.waitForIdle()

    val switchMatcher = hasParent(hasTestTag("setting_bedtime_spotify_enabled")) and isToggleable()
    composeTestRule.onNodeWithTag("setting_bedtime_spotify_enabled").performScrollTo()
    composeTestRule.onNode(switchMatcher).assertIsOn()

    composeTestRule.onNodeWithTag("setting_bedtime_spotify_enabled").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf(false), recordedValues)
    assertFalse(uiState.preferences.bedtimeSpotifyEnabled)
    composeTestRule.onNode(switchMatcher).assertIsOff()

    composeTestRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Bedtime Spotify")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_bedtime_spotify_enabled").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf(false, true), recordedValues)
    assertTrue(uiState.preferences.bedtimeSpotifyEnabled)
    composeTestRule.onNode(switchMatcher).assertIsOn()
  }

  @Test
  fun `home screen bedtime spotify icon visibility tracks bedtimeSpotifyEnabled, bedtime status, and session dismissal`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val widgetHost = LauncherWidgetHost(context)
    var uiState by mutableStateOf(
      LauncherUiState(
        preferences = LauncherPreferences(
          bedtimeSpotifyEnabled = true,
          dynamicWeatherWallpaperEnabled = false,
          homeWallpaperSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
        ),
        adaptiveContrastStatus = AdaptiveNightContrastStatus(isBedtimeOrNightActive = true),
        isBedtimeSpotifyDismissedForSession = false,
      ),
    )

    composeTestRule.setContent {
      MyApplicationTheme(
        adaptiveContrastOverride = AdaptiveContrastState(
          isDimOrBedtime = uiState.adaptiveContrastStatus.isBedtimeOrNightActive,
        ),
      ) {
        HomeScreen(
          state = uiState,
          widgetHost = widgetHost,
          onLaunchApp = {},
          onToggleFolder = {},
          onCollapseAllFolders = {},
          onOpenDrawer = {},
          onSwipeDown = {},
          onOpenSettings = {},
          onOpenClockSettings = {},
          onOpenAddWidgetAtPosition = { _, _ -> },
          onOpenAddAppAtPosition = { _, _ -> },
          onOpenAddFolderAtPosition = { _, _ -> },
          onOpenWallpaperAndStyle = {},
          onTapDualButton = {},
          onSwipeUpButton = {},
          onSwipeLeftButton = {},
          onSwipeDownButton = {},
          onSwipeRightButton = {},
          onSetActionButtonHorizontalBias = {},
          onRequestWeatherPermission = {},
          onOpenWeatherApp = {},
          onOpenMusicApp = {},
          onMediaRewind15 = {},
          onMediaPlayPause = {},
          onMediaFastForward15 = {},
          onMediaSeekTo = {},
          onSetMusicPlayerPosition = { _, _ -> },
          onEnterWidgetEditMode = {},
          onExitWidgetEditMode = {},
          onCommitBuiltInHeaderTransform = { _, _, _, _ -> },
          onSetBuiltInStackable = {},
          onRequestAddBuiltInStackPage = {},
          onRemoveDisplayedBuiltInHeaderPage = {},
          onUpdateHeaderWidgetLayout = { _, _, _, _, _ -> },
          onSetHeaderWidgetStackable = { _, _ -> },
          onRequestAddHeaderStackPage = {},
          onRemoveHeaderStackPage = { _, _ -> },
          onMergeHeaderWidgets = { _, _ -> },
          onRemoveDisplayedHeaderWidget = { _, _ -> },
          onUpdateFolderWidgetLayout = { _, _, _, _, _ -> },
          onSetFolderWidgetStackable = { _, _ -> },
          onRequestAddFolderStackPage = {},
          onRemoveFolderStackPage = { _, _ -> },
          onClearFolderWidget = {},
          onDismissAlert = {},
          onClearFolderAlerts = {},
          onSetFavoriteAppPosition = { _, _, _ -> },
          onRemoveFavoriteApp = {},
          onRenameApp = {},
          onChangeAppIcon = {},
          onSetFolderPosition = { _, _, _ -> },
          onStartReorderFolderApps = {},
          onStopReorderFolderApps = {},
          onCommitFolderOrder = { _, _ -> },
          onOpenAppInfo = {},
          onUninstallApp = {},
          onRequestEditFolder = {},
          onRequestEditFolderApps = {},
          onRequestAddFolderWidget = {},
          onRequestReplaceFolderWidget = {},
          onRemoveAppFromFolder = { _, _ -> },
          onDeleteFolder = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertIsDisplayed()

    // Disabling bedtimeSpotifyEnabled hides the Home icon even while Bedtime Mode is active.
    uiState = uiState.copy(
      preferences = uiState.preferences.copy(bedtimeSpotifyEnabled = false),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertDoesNotExist()

    // Re-enabling bedtimeSpotifyEnabled restores the Home icon.
    uiState = uiState.copy(
      preferences = uiState.preferences.copy(bedtimeSpotifyEnabled = true),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertIsDisplayed()

    // Exiting Bedtime Mode hides the Home icon even when bedtimeSpotifyEnabled is true.
    uiState = uiState.copy(
      adaptiveContrastStatus = AdaptiveNightContrastStatus(isBedtimeOrNightActive = false),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertDoesNotExist()

    // Dismissing for the current session hides the Home icon when Bedtime Mode is active.
    uiState = uiState.copy(
      adaptiveContrastStatus = AdaptiveNightContrastStatus(isBedtimeOrNightActive = true),
      isBedtimeSpotifyDismissedForSession = true,
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertDoesNotExist()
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
  fun `radial fan expanded radius branches further out and stays clamped near left, right, and bottom edges`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )

    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    // Expanded radius >= 170dp (at 1f density) and generous chord distance between slots
    assertTrue(centerLayout.radiusPx >= 170f)
    val minAdjacentChordPx = centerLayout.slots.zipWithNext { a, b ->
      (b.centerPx - a.centerPx).getDistance()
    }.minOrNull() ?: 0f
    assertTrue(minAdjacentChordPx >= 52f)

    // Left-edge, right-edge, and bottom-edge origins never clip any slot off-screen
    val leftEdgeLayout = computeRadialArcLayout(
      originPx = Offset(48f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertTrue(leftEdgeLayout.slots.all { it.centerPx.x in 38f..374f && it.centerPx.y in 40f..852f })

    val rightEdgeLayout = computeRadialArcLayout(
      originPx = Offset(364f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertTrue(rightEdgeLayout.slots.all { it.centerPx.x in 38f..374f && it.centerPx.y in 40f..852f })

    val bottomEdgeLayout = computeRadialArcLayout(
      originPx = Offset(206f, 848f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertTrue(bottomEdgeLayout.slots.all { it.centerPx.x in 38f..374f && it.centerPx.y in 40f..852f })
  }

  @Test
  fun `radial fan folder icon style binds to global color and preserves contrast on blurred dark backdrop`() {
    val customSkyColor = Color(0xFF4FC3F7)
    val blurredLightWallpaperStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = false,
        isDimOrBedtime = false,
        adaptiveNightContrastEnabled = true,
      ),
      globalFolderColor = customSkyColor,
      hasBlurredDarkBackdrop = true,
    )
    // Against the blurred dark backdrop even on light wallpaper, icon stays bright & tinted to global color
    assertEquals(customSkyColor, blurredLightWallpaperStyle.untargetedIconTint)
    assertTrue(blurredLightWallpaperStyle.untargetedIconTint.luminance() > 0.35f)
    assertTrue(blurredLightWallpaperStyle.untargetedShadowTint.luminance() < 0.05f)

    // Without a custom global color on a blurred dark backdrop, defaults to crisp White instead of dark charcoal
    val defaultBlurredStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(),
      globalFolderColor = null,
      hasBlurredDarkBackdrop = true,
    )
    assertEquals(Color(0xFFF3F6FC), defaultBlurredStyle.untargetedIconTint)

    // Adaptive Night Contrast overrides to crisp high-contrast White in dim/bedtime conditions
    val nightOverrideStyle = resolveRadialFolderIconStyle(
      isLightWallpaper = true,
      adaptiveContrast = AdaptiveContrastState(
        isLowBrightness = true,
        isDimOrBedtime = true,
        adaptiveNightContrastEnabled = true,
      ),
      globalFolderColor = Color(0xFF1565C0),
      hasBlurredDarkBackdrop = true,
    )
    assertEquals(Color.White, nightOverrideStyle.untargetedIconTint)
  }

  @Test
  fun `filled color folder icons cover all requested categories with distinct multi-color vectors`() {
    val requestedKeys = listOf(
      FolderIconKey.ENTERTAINMENT_HEADPHONES,
      FolderIconKey.SOCIAL_CHAT_BUBBLES,
      FolderIconKey.SHOPPING,
      FolderIconKey.HEALTH_ECG,
      FolderIconKey.WORK,
      FolderIconKey.HOME,
      FolderIconKey.TOOLS,
      FolderIconKey.STAR,
      FolderIconKey.CALENDAR,
      FolderIconKey.FINANCE,
      FolderIconKey.TRAVEL,
      FolderIconKey.CAMERA,
      FolderIconKey.CLOUD,
    )
    assertTrue(FolderIconKey.allKeys.contains(FolderIconKey.CALENDAR))
    val filledVectors = requestedKeys.map { filledFolderIconForKey(it) }
    assertEquals(requestedKeys.size, filledVectors.map { it.name }.toSet().size)
    // Outline folder icon for Calendar also resolves cleanly
    assertEquals("Outlined.CalendarMonth", folderIconForKey(FolderIconKey.CALENDAR).name)
  }

  @Test
  fun `filled color icon style preference persists and round-trips through backup json`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    assertFalse(repo.preferencesFlow.first().useFilledColorIcons)
    repo.setFilledColorIconStyle()
    val filledPrefs = repo.preferencesFlow.first()
    assertTrue(filledPrefs.useFilledColorIcons)
    assertFalse(filledPrefs.useMonochromeIcons)
    assertNull(filledPrefs.iconPackPackage)

    val backupJson = repo.exportBackupJson()
    repo.setIconStyle(useMonochrome = true, iconPackPackage = null)
    assertFalse(repo.preferencesFlow.first().useFilledColorIcons)

    assertTrue(repo.importBackupJson(backupJson))
    val restoredPrefs = repo.preferencesFlow.first()
    assertTrue(restoredPrefs.useFilledColorIcons)
    assertFalse(restoredPrefs.useMonochromeIcons)
  }

  @Test
  fun `radial fan deduplicates notifications surfaced by active quick-reply contact bubbles`() {
    val userHandle = Process.myUserHandle()
    val whatsappApp = AppItem(
      componentKey = "com.whatsapp/.Main|0",
      packageName = "com.whatsapp",
      className = "com.whatsapp.Main",
      label = "WhatsApp",
      userHandle = userHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val slackApp = AppItem(
      componentKey = "com.slack/.Main|0",
      packageName = "com.slack",
      className = "com.slack.Main",
      label = "Slack",
      userHandle = userHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val mailApp = AppItem(
      componentKey = "com.mail/.Main|0",
      packageName = "com.mail",
      className = "com.mail.Main",
      label = "Mail",
      userHandle = userHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )

    val socialFolder = HomeFolderUi(
      folder = AppFolder(id = "social", name = "Social", iconKey = FolderIconKey.SOCIAL_CHAT_BUBBLES),
      apps = listOf(whatsappApp, slackApp),
      isExpanded = false,
    )
    val workFolder = HomeFolderUi(
      folder = AppFolder(id = "work", name = "Work", iconKey = FolderIconKey.WORK),
      apps = listOf(mailApp),
      isExpanded = false,
    )

    val activeBubble = ContactBubbleThread(
      threadId = "bubble_alice",
      contactKey = "alice",
      senderName = "Alice",
      initials = "AL",
      messageText = "See you soon!",
      timestampMs = 1_000L,
      unreadCount = 1,
      latestSbnKey = "0|com.whatsapp|1|null|100",
      sbnKeys = listOf("0|com.whatsapp|1|null|100", "0|com.slack|2|null|100"),
      packageName = "com.whatsapp",
      conversationIds = setOf("conv_shared_thread"),
    )

    val entries = listOf(
      // Excluded by exact sbnKey + package match
      ActiveNotificationEntry(
        sbnKey = "0|com.whatsapp|1|null|100",
        packageName = "com.whatsapp",
        userSerial = 0L,
        badgeKey = whatsappApp.badgeKey(),
        title = "Alice",
        text = "See you soon!",
        previewText = "Alice: See you soon!",
        timestampMs = 1_000L,
        conversationId = "wa_alice",
      ),
      // Excluded by package match (different key from same bubbled package)
      ActiveNotificationEntry(
        sbnKey = "0|com.whatsapp|9|null|100",
        packageName = "com.whatsapp",
        userSerial = 0L,
        badgeKey = whatsappApp.badgeKey(),
        title = "Bob",
        text = "Ping",
        previewText = "Bob: Ping",
        timestampMs = 1_100L,
      ),
      // Excluded by sbnKey in bubble.sbnKeys
      ActiveNotificationEntry(
        sbnKey = "0|com.slack|2|null|100",
        packageName = "com.slack",
        userSerial = 0L,
        badgeKey = slackApp.badgeKey(),
        title = "Alice",
        text = "Thread update",
        previewText = "Alice: Thread update",
        timestampMs = 1_200L,
      ),
      // Excluded by conversationId (case-insensitive)
      ActiveNotificationEntry(
        sbnKey = "0|com.slack|3|null|100",
        packageName = "com.slack",
        userSerial = 0L,
        badgeKey = slackApp.badgeKey(),
        title = "Design Sync",
        text = "Merged PR",
        previewText = "Design Sync: Merged PR",
        timestampMs = 1_300L,
        conversationId = "CONV_SHARED_THREAD",
      ),
      // Retained non-duplicate notification
      ActiveNotificationEntry(
        sbnKey = "0|com.mail|4|null|100",
        packageName = "com.mail",
        userSerial = 0L,
        badgeKey = mailApp.badgeKey(),
        title = "Flight Confirmation",
        text = "Boarding at 8:15 PM",
        previewText = "Flight Confirmation: Boarding at 8:15 PM",
        timestampMs = 1_400L,
        conversationId = "mail_flight_1",
      ),
    )

    val filtered = filterRadialFanNotifications(
      entries = entries,
      activeContactBubbles = listOf(activeBubble),
    )
    assertEquals(1, filtered.size)
    assertEquals("0|com.mail|4|null|100", filtered.first().sbnKey)

    val byFolder = buildRadialFanNotificationsByFolderId(
      folders = listOf(socialFolder, workFolder),
      filteredEntries = filtered,
    )
    // Social folder had only deduplicated bubble notifications -> omitted (dot/badge count 0)
    assertFalse(byFolder.containsKey("social"))
    assertEquals(1, byFolder["work"]?.size)
    assertEquals("Flight Confirmation", byFolder["work"]?.first()?.title)
  }

  @Test
  fun `radial fan clear all clears fan state only without canceling system notifications`() {
    val seeded = listOf(
      ActiveNotificationEntry(
        sbnKey = "0|com.mail|10|null|100",
        packageName = "com.mail",
        userSerial = 0L,
        badgeKey = "com.mail|0",
        title = "Inbox",
        text = "Quarterly summary",
        previewText = "Inbox: Quarterly summary",
        timestampMs = 5_000L,
      ),
      ActiveNotificationEntry(
        sbnKey = "0|com.calendar|11|null|100",
        packageName = "com.calendar",
        userSerial = 0L,
        badgeKey = "com.calendar|0",
        title = "Standup",
        text = "Starts in 10 minutes",
        previewText = "Standup: Starts in 10 minutes",
        timestampMs = 6_000L,
      ),
    )
    try {
      VeilNotificationListener.seedEntriesForTesting(seeded, isConnected = true)
      val app = ApplicationProvider.getApplicationContext<Application>()
      val viewModel = LauncherViewModel(app)

      // Activating Clear All from the fan's gear icon must NOT cancel Android system shade entries.
      viewModel.clearRadialFanNotifications()

      val systemShadeEntries = VeilNotificationListener.snapshotFlow.value.notifications
      assertEquals(2, systemShadeEntries.size)
      assertEquals(setOf("0|com.mail|10|null|100", "0|com.calendar|11|null|100"), systemShadeEntries.map { it.sbnKey }.toSet())

      // Verify fan-only dismissed timestamp filtering hides cleared entries, while newer timestamps reappear.
      val dismissedMap = seeded.associate { it.sbnKey to it.timestampMs }
      assertTrue(
        filterRadialFanNotifications(
          entries = seeded,
          activeContactBubbles = emptyList(),
          dismissedTimestampsByKey = dismissedMap,
        ).isEmpty(),
      )
      val refreshedEntry = seeded.first().copy(timestampMs = 7_500L, text = "Follow-up reply")
      val afterNewMessage = filterRadialFanNotifications(
        entries = listOf(refreshedEntry, seeded[1]),
        activeContactBubbles = emptyList(),
        dismissedTimestampsByKey = dismissedMap,
      )
      assertEquals(1, afterNewMessage.size)
      assertEquals(refreshedEntry.sbnKey, afterNewMessage.first().sbnKey)
    } finally {
      VeilNotificationListener.seedEntriesForTesting(emptyList(), isConnected = false)
    }
  }

  @Test
  fun `radial fan rim notification dots align with screen-edge-adjusted arc vectors and hide empty folders`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )
    val unreadCounts = mapOf(
      "f1" to 2,
      "f2" to 0, // Must stay hidden
      "f3" to 1,
      "f5" to 4,
    )
    val rimRadiusPx = 29f

    val origins = listOf(
      Offset(206f, 760f), // Centered
      Offset(48f, 760f),  // Clamped near left edge
      Offset(364f, 760f), // Clamped near right edge
    )

    origins.forEach { origin ->
      val layout = computeRadialArcLayout(
        originPx = origin,
        screenWidthPx = 412f,
        screenHeightPx = 892f,
        density = 1f,
        entryIds = entries,
      )
      val dots = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = unreadCounts,
        rimRadiusPx = rimRadiusPx,
      )

      // Only folders with non-zero counts receive rim dots; settings gear and zero-count folders are excluded.
      assertEquals(listOf("f1", "f3", "f5"), dots.map { it.folderId })

      dots.forEach { dot ->
        val slot = layout.slots.first { it.entryId == "folder_${dot.folderId}" }
        val expectedAngleDeg = Math.toDegrees(
          atan2((slot.centerPx.y - layout.originPx.y).toDouble(), (slot.centerPx.x - layout.originPx.x).toDouble()),
        ).toFloat()
        assertTrue(
          "Expected rim dot angle $expectedAngleDeg for ${dot.folderId} at origin $origin, got ${dot.angleDeg}",
          abs(dot.angleDeg - expectedAngleDeg) < 0.1f,
        )
        assertEquals(rimRadiusPx, dot.rimOffsetPx.getDistance(), 0.05f)
      }
    }

    // All rim dots vanish when every folder has zero non-duplicate notifications
    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = 412f,
      screenHeightPx = 892f,
      density = 1f,
      entryIds = entries,
    )
    assertTrue(
      computeRadialRimNotificationDots(
        layout = centerLayout,
        unreadCountByFolderId = mapOf("f1" to 0, "f2" to 0),
        rimRadiusPx = rimRadiusPx,
      ).isEmpty(),
    )
  }

  @Test
  fun `radial fan notification stack and clear all bounds stay onscreen near edges and thumb-scroll locks cleanly`() {
    val entries = listOf(
      RADIAL_BUTTON_SETTINGS_ID,
      "folder_f1",
      "folder_f2",
      "folder_f3",
      "folder_f4",
      "folder_f5",
    )
    val screenW = 412f
    val screenH = 892f

    // Left-edge, right-edge, and top-edge button placements never clip stack or Clear All pill off-screen.
    listOf(
      Offset(48f, 760f),
      Offset(364f, 760f),
      Offset(48f, 120f),
      Offset(364f, 120f),
    ).forEach { origin ->
      val layout = computeRadialArcLayout(
        originPx = origin,
        screenWidthPx = screenW,
        screenHeightPx = screenH,
        density = 1f,
        entryIds = entries,
      )
      layout.slots.forEach { slot ->
        val stackBounds = computeRadialNotificationStackBounds(
          layout = layout,
          activeSlot = slot,
          visibleRowCount = 3,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
          density = 1f,
        )
        assertTrue("Stack left clipped for $origin: $stackBounds", stackBounds.left >= 12f)
        assertTrue("Stack right clipped for $origin: $stackBounds", stackBounds.right <= screenW - 12f)
        assertTrue("Stack top clipped for $origin: $stackBounds", stackBounds.top >= 12f)
        assertTrue("Stack bottom clipped for $origin: $stackBounds", stackBounds.bottom <= screenH - 12f)

        val pillBounds = computeRadialClearAllPillBounds(
          slotCenterPx = slot.centerPx,
          screenWidthPx = screenW,
          screenHeightPx = screenH,
          density = 1f,
        )
        assertTrue("Clear All left clipped for $origin: $pillBounds", pillBounds.left >= 12f)
        assertTrue("Clear All right clipped for $origin: $pillBounds", pillBounds.right <= screenW - 12f)
        assertTrue("Clear All top clipped for $origin: $pillBounds", pillBounds.top >= 12f)
        assertTrue("Clear All bottom clipped for $origin: $pillBounds", pillBounds.bottom <= screenH - 12f)
      }
    }

    // Thumb-scroll stack lock prevents horizontal drift to adjacent folders and scrolls through indices.
    val centerLayout = computeRadialArcLayout(
      originPx = Offset(206f, 760f),
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      density = 1f,
      entryIds = entries,
    )
    val folder2Slot = centerLayout.slots.first { it.entryId == "folder_f2" }
    val counts = mapOf("f2" to 3)

    // 1. Spotlight folder_f2
    var gesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = centerLayout,
      pointerPx = folder2Slot.centerPx,
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertEquals("folder_f2", gesture.activeSlotId)
    assertFalse(gesture.isStackScrollLocked)

    // 2. Slide slightly upward -> locks into stack-scroll mode at index 0
    val lockPoint = folder2Slot.centerPx + Offset(0f, -34f)
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = centerLayout,
      pointerPx = lockPoint,
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertTrue(gesture.isStackScrollLocked)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertEquals(0, gesture.highlightedNotificationIndex)

    // 3. Slide further upward WITH strong horizontal drift -> stays locked on folder_f2 & advances highlight
    gesture = stepRadialFanGesture(
      current = gesture,
      layout = centerLayout,
      pointerPx = lockPoint + Offset(90f, -40f),
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertTrue(gesture.isStackScrollLocked)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertEquals(1, gesture.highlightedNotificationIndex)

    gesture = stepRadialFanGesture(
      current = gesture,
      layout = centerLayout,
      pointerPx = lockPoint + Offset(-90f, -80f),
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertTrue(gesture.isStackScrollLocked)
    assertEquals("folder_f2", gesture.activeSlotId)
    assertEquals(2, gesture.highlightedNotificationIndex)

    // 4. Spotlight Settings gear & slide upward onto Clear All -> arms Clear All
    val gearSlot = centerLayout.slots.first { it.entryId == RADIAL_BUTTON_SETTINGS_ID }
    var gearGesture = stepRadialFanGesture(
      current = RadialFanGestureState(),
      layout = centerLayout,
      pointerPx = gearSlot.centerPx,
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertEquals(RADIAL_BUTTON_SETTINGS_ID, gearGesture.activeSlotId)
    assertFalse(gearGesture.isClearAllArmed)

    gearGesture = stepRadialFanGesture(
      current = gearGesture,
      layout = centerLayout,
      pointerPx = gearSlot.centerPx + Offset(0f, -36f),
      density = 1f,
      folderNotificationCounts = counts,
    )
    assertEquals(RADIAL_BUTTON_SETTINGS_ID, gearGesture.activeSlotId)
    assertTrue(gearGesture.isClearAllArmed)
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
            // Call 1 (initial check) & Call 2 (retry 1): empty; Call 3 (retry 2): device appears.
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
  fun `drawer search for bedtime returns Bedtime mode, Schedule, and Grayscale with filters above search bar and consistent state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val bedtimeResults = matchDrawerSystemSettings("bedtime")
    assertEquals(
      listOf("Bedtime mode", "Grayscale", "Schedule"),
      bedtimeResults.map { it.title }.sorted(),
    )
    assertEquals(
      mapOf(
        "Bedtime mode" to "Digital Wellbeing & parental controls",
        "Schedule" to "Bedtime mode",
        "Grayscale" to "Bedtime mode",
      ),
      bedtimeResults.associate { it.title to it.subtitle },
    )
    bedtimeResults.forEach { setting ->
      val candidates = buildSystemSettingIntentCandidates(context, setting)
      assertTrue(candidates.isNotEmpty())
      assertTrue(candidates.any { it.action == Settings.ACTION_SETTINGS })
    }

    val expectedSubSettings = listOf(
      "do not disturb" to ("Do Not Disturb" to "Sound & vibration"),
      "night light" to ("Night Light" to "Display"),
      "adaptive brightness" to ("Adaptive Brightness" to "Display"),
      "dark theme" to ("Dark Theme" to "Display"),
      "battery saver" to ("Battery Saver" to "Battery"),
      "app battery usage" to ("App Battery Usage" to "Apps"),
      "default apps" to ("Default Apps" to "Apps"),
      "notification history" to ("Notification History" to "Notifications"),
      "bluetooth" to ("Bluetooth / Connected Devices" to "Connected devices"),
      "wifi" to ("Wi-Fi / Internet" to "Network & internet"),
      "vpn" to ("VPN" to "Network & internet"),
      "location" to ("Location" to "Location"),
      "developer" to ("Developer Options" to "System"),
    )
    expectedSubSettings.forEach { (query, expected) ->
      val matches = matchDrawerSystemSettings(query)
      assertTrue(
        "Expected '${expected.first}' (${expected.second}) for query '$query', got ${matches.map { it.title to it.subtitle }}",
        matches.any { it.title == expected.first && it.subtitle == expected.second },
      )
    }

    val myHandle = Process.myUserHandle()
    val personalApp = AppItem(
      componentKey = "com.example.personal/.Main|0",
      packageName = "com.example.personal",
      className = "com.example.personal.Main",
      label = "Notes",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val workApp = AppItem(
      componentKey = "com.example.work/.Main|10",
      packageName = "com.example.work",
      className = "com.example.work.Main",
      label = "WorkMail",
      userHandle = myHandle,
      userSerialNumber = 10L,
      isWorkProfile = true,
      iconBitmap = null,
    )

    var searchQuery by mutableStateOf("")
    var profileFilter by mutableStateOf(DrawerProfileFilter.ALL)

    composeTestRule.setContent {
      MyApplicationTheme {
        AllAppsDrawer(
          isOpen = true,
          appsLoadState = AppsLoadState.Ready(listOf(personalApp, workApp)),
          searchQuery = searchQuery,
          profileFilter = profileFilter,
          hasWorkProfile = true,
          favoriteKeys = emptySet(),
          showNotificationDots = false,
          unreadAppKeys = emptySet(),
          menuIconScale = 1f,
          useMonochromeIcons = false,
          appPackIcons = emptyMap(),
          folders = emptyList(),
          onSearchQueryChange = { searchQuery = it },
          onProfileFilterChange = { profileFilter = it },
          onLaunchApp = {},
          onToggleFavorite = {},
          onDismissAlert = {},
          onRenameApp = {},
          onChangeAppIcon = {},
          onAddAppToFolder = { _, _ -> },
          onOpenAppInfo = {},
          onUninstallApp = {},
          onClose = {},
        )
      }
    }

    composeTestRule.waitForIdle()

    // Filter pill row is above the full-width frosted search bar
    val filterRowBounds = composeTestRule.onNodeWithTag("drawer_profile_filter_row").getBoundsInRoot()
    val searchBarBounds = composeTestRule.onNodeWithTag("drawer_search_bar").getBoundsInRoot()
    assertTrue(
      "Expected filter row (${filterRowBounds.bottom}) to be above search bar (${searchBarBounds.top})",
      filterRowBounds.bottom <= searchBarBounds.top,
    )
    composeTestRule.onNodeWithTag("drawer_voice_search_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_container_surface").assertIsDisplayed()

    // Switch filter to Work and verify only work app shows
    composeTestRule.onNodeWithTag("drawer_filter_work").performClick()
    composeTestRule.waitForIdle()
    assertEquals(DrawerProfileFilter.WORK, profileFilter)
    composeTestRule.onNodeWithTag("drawer_app_com.example.work").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_app_com.example.personal").assertDoesNotExist()

    // Search "bedtime" -> quick-results card sits directly below search bar with all 3 bedtime settings
    composeTestRule.onNodeWithTag("drawer_search_input").performTextInput("bedtime")
    composeTestRule.waitForIdle()
    assertEquals("bedtime", searchQuery)
    assertEquals(DrawerProfileFilter.WORK, profileFilter)

    val settingsSectionNode = composeTestRule.onNodeWithTag("drawer_settings_section")
    settingsSectionNode.assertIsDisplayed()
    val settingsBounds = settingsSectionNode.getBoundsInRoot()
    assertTrue(
      "Expected settings quick-results card (${settingsBounds.top}) below search bar (${searchBarBounds.bottom})",
      settingsBounds.top >= searchBarBounds.bottom,
    )
    composeTestRule.onNodeWithTag("drawer_setting_row_bedtime_mode").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_setting_row_bedtime_schedule").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_setting_row_bedtime_grayscale").assertIsDisplayed()
    composeTestRule.onNodeWithText("Digital Wellbeing & parental controls").assertIsDisplayed()

    // Clear search -> Work filter remains active and WorkMail reappears
    composeTestRule.onNodeWithTag("drawer_search_clear").performClick()
    composeTestRule.waitForIdle()
    assertEquals("", searchQuery)
    assertEquals(DrawerProfileFilter.WORK, profileFilter)
    composeTestRule.onNodeWithTag("drawer_app_com.example.work").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_app_com.example.personal").assertDoesNotExist()
  }

  @Test
  fun `selecting notification in 5-way fan cancels package notifications on listener and clears rim dot`() {
    val canceledKeys = mutableListOf<String>()

    val myHandle = Process.myUserHandle()
    val groundNewsApp = AppItem(
      componentKey = "com.groundnews.app/.Main|0",
      packageName = "com.groundnews.app",
      className = "com.groundnews.app.Main",
      label = "Ground News",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val roborockApp = AppItem(
      componentKey = "com.roborock.smart/.Main|0",
      packageName = "com.roborock.smart",
      className = "com.roborock.smart.Main",
      label = "Roborock",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val newsFolderUi = HomeFolderUi(
      folder = AppFolder(
        id = "news_folder",
        name = "News",
        appKeys = listOf(groundNewsApp.componentKey),
        iconKey = FolderIconKey.NEWS,
      ),
      apps = listOf(groundNewsApp),
      isExpanded = false,
    )
    val homeFolderUi = HomeFolderUi(
      folder = AppFolder(
        id = "home_folder",
        name = "Home",
        appKeys = listOf(roborockApp.componentKey),
        iconKey = FolderIconKey.HOME,
      ),
      apps = listOf(roborockApp),
      isExpanded = false,
    )
    val foldersUi = listOf(newsFolderUi, homeFolderUi)

    val groundNewsEntry1 = ActiveNotificationEntry(
      sbnKey = "0|com.groundnews.app|101|null|1000",
      packageName = "com.groundnews.app",
      userSerial = 0L,
      badgeKey = "com.groundnews.app|0",
      title = "Breaking Blindspot",
      text = "Top headline coverage",
      previewText = "Breaking Blindspot: Top headline coverage",
      timestampMs = 10_000L,
      groupKey = "0|com.groundnews.app|g:news_group",
    )
    val groundNewsEntry2 = ActiveNotificationEntry(
      sbnKey = "0|com.groundnews.app|102|null|1000",
      packageName = "com.groundnews.app",
      userSerial = 0L,
      badgeKey = "com.groundnews.app|0",
      title = "Daily Briefing",
      text = "Morning digest ready",
      previewText = "Daily Briefing: Morning digest ready",
      timestampMs = 11_000L,
      groupKey = "0|com.groundnews.app|g:news_group",
    )
    val roborockEntry = ActiveNotificationEntry(
      sbnKey = "0|com.roborock.smart|201|null|1000",
      packageName = "com.roborock.smart",
      userSerial = 0L,
      badgeKey = "com.roborock.smart|0",
      title = "Roborock",
      text = "Cleaning finished",
      previewText = "Roborock: Cleaning finished",
      timestampMs = 12_000L,
      groupKey = "0|com.roborock.smart|g:vacuum",
    )

    try {
      VeilNotificationListener.cancelOnServiceHookForTesting = { keys ->
        canceledKeys.addAll(keys)
      }
      VeilNotificationListener.seedEntriesForTesting(
        entries = listOf(groundNewsEntry1, groundNewsEntry2, roborockEntry),
        isConnected = true,
      )

      val app = ApplicationProvider.getApplicationContext<Application>()
      val viewModel = LauncherViewModel(app)

      val layout = computeRadialArcLayout(
        originPx = Offset(206f, 760f),
        screenWidthPx = 412f,
        screenHeightPx = 892f,
        density = 1f,
        entryIds = listOf(RADIAL_BUTTON_SETTINGS_ID, "folder_news_folder", "folder_home_folder"),
      )

      // Before selection: both folders have rim dots
      val initialByFolder = buildRadialFanNotificationsByFolderId(
        folders = foldersUi,
        filteredEntries = VeilNotificationListener.snapshotFlow.value.notifications,
      )
      val initialDots = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = initialByFolder.mapValues { it.value.size },
        rimRadiusPx = 29f,
      )
      assertEquals(listOf("news_folder", "home_folder"), initialDots.map { it.folderId })

      // Select one Ground News notification from the 5-way fan
      val selectedGroundNews = initialByFolder.getValue("news_folder").first()
      viewModel.openRadialFanNotification(selectedGroundNews)

      // Listener cancel method must be called for ALL notifications of com.groundnews.app (and not Roborock)
      assertTrue(
        "Expected both Ground News notification keys to be canceled, got $canceledKeys",
        canceledKeys.containsAll(listOf(groundNewsEntry1.sbnKey, groundNewsEntry2.sbnKey)),
      )
      assertFalse(
        "Roborock notification must not be canceled when selecting Ground News",
        canceledKeys.contains(roborockEntry.sbnKey),
      )

      // Snapshot immediately drops all Ground News entries while preserving Roborock
      val remainingAfterGroundNews = VeilNotificationListener.snapshotFlow.value.notifications
      assertEquals(listOf(roborockEntry.sbnKey), remainingAfterGroundNews.map { it.sbnKey })

      val afterGroundNewsByFolder = buildRadialFanNotificationsByFolderId(
        folders = foldersUi,
        filteredEntries = remainingAfterGroundNews,
      )
      val dotsAfterGroundNews = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = afterGroundNewsByFolder.mapValues { it.value.size },
        rimRadiusPx = 29f,
      )
      assertEquals(listOf("home_folder"), dotsAfterGroundNews.map { it.folderId })

      // Now select Roborock notification -> cancels Roborock and removes the final rim dot
      val selectedRoborock = afterGroundNewsByFolder.getValue("home_folder").first()
      viewModel.openRadialFanNotification(selectedRoborock)
      assertTrue(canceledKeys.contains(roborockEntry.sbnKey))
      assertTrue(VeilNotificationListener.snapshotFlow.value.notifications.isEmpty())

      val finalDots = computeRadialRimNotificationDots(
        layout = layout,
        unreadCountByFolderId = buildRadialFanNotificationsByFolderId(
          folders = foldersUi,
          filteredEntries = VeilNotificationListener.snapshotFlow.value.notifications,
        ).mapValues { it.value.size },
        rimRadiusPx = 29f,
      )
      assertTrue("Expected all rim dots to disappear once all notifications are dismissed", finalDots.isEmpty())
    } finally {
      VeilNotificationListener.cancelOnServiceHookForTesting = null
      VeilNotificationListener.seedEntriesForTesting(emptyList(), isConnected = false)
    }
  }

  @Test
  fun `glass dome 5-way button adapts to wallpaper brightness and hides rim orange bead when notifications dismissed`() {
    val brightPalette = resolveGlassDomeOpticalPalette(
      backgroundLuminance = 0.82f,
      wallpaperTint = Color(0xFF9AC5F4),
      adaptiveContrast = AdaptiveContrastState(),
    )
    val darkPalette = resolveGlassDomeOpticalPalette(
      backgroundLuminance = 0.14f,
      wallpaperTint = Color(0xFF3A5A8C),
      adaptiveContrast = AdaptiveContrastState(),
    )
    assertTrue("Expected daylight palette for bright wallpaper", brightPalette.isBrightBackdrop)
    assertFalse("Expected dark refraction palette for dark wallpaper", darkPalette.isBrightBackdrop)
    assertTrue(brightPalette.rimHighlightColor.alpha > darkPalette.rimHighlightColor.alpha)

    // Verify convex optical dome patch extraction works from a synthetic wallpaper bitmap
    val syntheticWallpaper = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
      eraseColor(android.graphics.Color.rgb(40, 110, 190))
    }
    val sampler = WallpaperLuminanceSampler(testBitmap = syntheticWallpaper, fallbackLuminance = 0.25f)
    val refracted = sampler.extractRefractedDomePatch(
      boundsInScreen = Rect(160f, 720f, 224f, 784f),
      screenSize = IntSize(412, 892),
      outputSizePx = 64,
    )
    assertNotNull("Expected refracted wallpaper patch for convex glass dome", refracted)

    val activeDot = RadialRimNotificationDot(
      folderId = "news_folder",
      angleDeg = -90f,
      directionUnit = Offset(0f, -1f),
      rimOffsetPx = Offset(0f, -29f),
      unreadCount = 2,
    )
    var rimDots by mutableStateOf(listOf(activeDot))

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          LocalWallpaperLuminanceSampler provides sampler,
          LocalScreenBoundsSize provides IntSize(412, 892),
        ) {
          DualActionButton(
            primaryApp = null,
            swipeUpApp = null,
            swipeLeftApp = null,
            swipeDownApp = null,
            swipeRightApp = null,
            iconKey = DualButtonIconKey.SPARK,
            rimNotificationDots = rimDots,
            onTapLaunch = {},
            onSwipeUpLaunch = {},
            onSwipeLeftLaunch = {},
            onSwipeDownLaunch = {},
            onSwipeRightLaunch = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dual_action_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dual_action_glass_dome").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dual_action_button_rim_dots").assertIsDisplayed()

    // Dismissing all non-duplicate notifications for the app clears the rim orange glass bead
    rimDots = emptyList()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dual_action_button_rim_dots").assertDoesNotExist()
  }

  @Test
  fun `veil theme built-in presets include all 6 modes with widgetsInheritTheme enabled by default`() {
    val builtIns = VeilThemePresets.allBuiltIn
    assertEquals(6, builtIns.size)
    assertEquals(
      listOf(
        VeilThemePresetIds.FROSTED,
        VeilThemePresetIds.CLEAR,
        VeilThemePresetIds.TINTED,
        VeilThemePresetIds.LIQUID,
        VeilThemePresetIds.SMOKED,
        VeilThemePresetIds.AMBIENT,
      ),
      builtIns.map { it.id },
    )
    assertEquals(VeilThemePresetIds.FROSTED, VeilThemePresets.defaultTheme.id)
    assertEquals(VeilGlassMode.AMBIENT, VeilThemePresets.Ambient.glassMode)

    builtIns.forEach { preset ->
      assertTrue("Built-in preset ${preset.id} must set isBuiltIn=true", preset.isBuiltIn)
      assertTrue(
        "Built-in preset ${preset.id} must have widgetsInheritTheme=true by default",
        preset.widgetsInheritTheme,
      )
      VeilSurfaceTier.entries.forEach { tier ->
        val spec = preset.surfaceTiers[tier]
        assertNotNull("Preset ${preset.id} missing surface tier $tier", spec)
        assertTrue(spec!!.opacity in 0f..1f)
        assertTrue(spec.blurRadiusDp >= 0f)
      }
    }

    // Ambient wallpaper sync adapts dynamically to bright vs dark wallpapers
    val ambientBright = VeilThemePresets.applyLiveWallpaperSync(
      base = VeilThemePresets.Ambient,
      wallpaperLuminance = 0.85f,
      wallpaperAccentArgb = 0xFF44AAFFL,
    )
    val ambientDark = VeilThemePresets.applyLiveWallpaperSync(
      base = VeilThemePresets.Ambient,
      wallpaperLuminance = 0.12f,
      wallpaperAccentArgb = 0xFF44AAFFL,
    )
    assertTrue(
      "Ambient bright wallpaper surface should be brighter than dark wallpaper surface",
      Color(ambientBright.surfaceBaseArgb.toInt()).luminance() >
        Color(ambientDark.surfaceBaseArgb.toInt()).luminance(),
    )
  }

  @Test
  fun `resolveEffectiveSurfaceSpec merges component overrides and applies Adaptive Night Contrast boost`() {
    val baseTheme = VeilThemePresets.Frosted.copy(
      componentOverrides = mapOf(
        VeilComponentKeys.FOLDERS to VeilComponentOverride(
          opacity = 0.25f,
          blurRadiusDp = 12f,
          borderHighlightAlpha = 0.55f,
          inheritMasterTheme = false,
        ),
        VeilComponentKeys.CLOCK_WIDGETS to VeilComponentOverride(
          opacity = 0.30f,
          inheritMasterTheme = true,
        ),
      ),
    )

    // Baseline elevated tier without overrides (neutral wallpaper luminance)
    val baseline = resolveEffectiveSurfaceSpec(
      theme = baseTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.ALL_APPS,
      wallpaperLuminance = 0.30f,
      isAdaptiveNightActive = false,
    )
    assertEquals(VeilThemePresets.Frosted.surfaceTiers.getValue(VeilSurfaceTier.ELEVATED).opacity, baseline.opacity, 0.001f)

    // Explicit component override (inheritMasterTheme = false) replaces opacity, blur, and border highlight
    val folderSpec = resolveEffectiveSurfaceSpec(
      theme = baseTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.FOLDERS,
      wallpaperLuminance = 0.30f,
      isAdaptiveNightActive = false,
    )
    assertEquals(0.25f, folderSpec.opacity, 0.001f)
    assertEquals(12f, folderSpec.blurRadiusDp, 0.001f)
    assertEquals(0.55f, folderSpec.borderHighlightAlpha, 0.001f)

    // Field-level override even when inheritMasterTheme = true still merges non-null fields
    val clockSpec = resolveEffectiveSurfaceSpec(
      theme = baseTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.CLOCK_WIDGETS,
      wallpaperLuminance = 0.30f,
      isAdaptiveNightActive = false,
    )
    assertEquals(0.30f, clockSpec.opacity, 0.001f)
    assertEquals(
      VeilThemePresets.Frosted.surfaceTiers.getValue(VeilSurfaceTier.ELEVATED).blurRadiusDp,
      clockSpec.blurRadiusDp,
      0.001f,
    )

    // Adaptive Night Contrast boosts opacity and rim highlight safely for legibility
    val folderNightSpec = resolveEffectiveSurfaceSpec(
      theme = baseTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.FOLDERS,
      wallpaperLuminance = 0.25f,
      isAdaptiveNightActive = true,
    )
    assertTrue(
      "Expected Adaptive Night Contrast to boost opacity (${folderNightSpec.opacity} > ${folderSpec.opacity})",
      folderNightSpec.opacity > folderSpec.opacity,
    )
    assertTrue(
      "Expected Adaptive Night Contrast to boost border highlight (${folderNightSpec.borderHighlightAlpha} > ${folderSpec.borderHighlightAlpha})",
      folderNightSpec.borderHighlightAlpha > folderSpec.borderHighlightAlpha,
    )

    // Legacy transparency mapping preserves existing opacity settings without deleting fields
    val legacyMapped = mapLegacyTransparencyToComponentOverrides(
      LauncherPreferences(
        folderPopupOpacity = 0.33f,
        clockGlassOpacity = 0.44f,
        activeThemeOverrides = mapOf(
          VeilComponentKeys.FOLDERS to VeilComponentOverride(opacity = 0.50f, inheritMasterTheme = false),
        ),
      ),
    )
    assertEquals(0.50f, legacyMapped[VeilComponentKeys.FOLDERS]?.opacity ?: -1f, 0.001f)
    assertEquals(0.44f, legacyMapped[VeilComponentKeys.CLOCK_WIDGETS]?.opacity ?: -1f, 0.001f)

    // Verify LocalVeilTheme resolves cleanly in Compose
    var observedThemeId = ""
    val resolvedTheme = resolveActiveVeilTheme(
      preferences = LauncherPreferences(activeThemeId = VeilThemePresetIds.LIQUID),
      wallpaperLuminance = 0.20f,
      wallpaperAccentArgb = 0xFF7FD8FFL,
    )
    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides resolvedTheme) {
        observedThemeId = LocalVeilTheme.current.id
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(VeilThemePresetIds.LIQUID, observedThemeId)
  }

  @Test
  fun `veil theme active id custom themes and component overrides persist in DataStore and backup JSON`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    val customTheme = VeilThemePresets.Liquid.copy(
      id = "custom_aurora_veil",
      name = "Aurora Veil",
      description = "Personal aurora glass theme",
      isBuiltIn = false,
      polarity = VeilThemePolarity.DARK,
      primaryAccentArgb = 0xFF56F0C8L,
      widgetsInheritTheme = true,
    )
    val folderOverride = VeilComponentOverride(
      opacity = 0.38f,
      blurRadiusDp = 19f,
      borderHighlightAlpha = 0.61f,
      inheritMasterTheme = false,
    )
    val healthOverride = VeilComponentOverride(
      opacity = 0.20f,
      inheritMasterTheme = false,
    )

    try {
      repo.saveCustomTheme(customTheme)
      repo.selectVeilTheme(customTheme.id)
      repo.setComponentOverride(VeilComponentKeys.FOLDERS, folderOverride)
      repo.setComponentOverride(VeilComponentKeys.HEALTH_BAR, healthOverride)

      val persisted = repo.preferencesFlow.first()
      assertEquals(customTheme.id, persisted.activeThemeId)
      assertTrue(persisted.customThemes.any { it.id == customTheme.id && it.name == "Aurora Veil" })
      assertEquals(folderOverride, persisted.activeThemeOverrides[VeilComponentKeys.FOLDERS])
      assertEquals(healthOverride, persisted.activeThemeOverrides[VeilComponentKeys.HEALTH_BAR])

      // Export full backup JSON, reset theme to defaults & delete custom theme, then re-import JSON
      val exportedJson = repo.exportBackupJson()
      assertTrue(exportedJson.contains("custom_aurora_veil"))

      repo.restoreDefaultTheme()
      repo.deleteCustomTheme(customTheme.id)
      val afterReset = repo.preferencesFlow.first()
      assertEquals(VeilThemePresetIds.FROSTED, afterReset.activeThemeId)
      assertTrue(afterReset.customThemes.none { it.id == customTheme.id })
      assertTrue(afterReset.activeThemeOverrides.isEmpty())

      val importedOk = repo.importBackupJson(exportedJson)
      assertTrue("Backup JSON import should succeed", importedOk)

      val restored = repo.preferencesFlow.first()
      assertEquals(customTheme.id, restored.activeThemeId)
      val restoredCustom = restored.customThemes.firstOrNull { it.id == customTheme.id }
      assertNotNull("Custom theme should survive JSON backup round-trip", restoredCustom)
      assertEquals("Aurora Veil", restoredCustom!!.name)
      assertEquals(0xFF56F0C8L, restoredCustom.primaryAccentArgb)
      assertEquals(VeilGlassMode.LIQUID, restoredCustom.glassMode)
      assertEquals(
        customTheme.surfaceTiers.getValue(VeilSurfaceTier.OVERLAY),
        restoredCustom.surfaceTiers[VeilSurfaceTier.OVERLAY],
      )
      assertEquals(folderOverride, restored.activeThemeOverrides[VeilComponentKeys.FOLDERS])
      assertEquals(healthOverride, restored.activeThemeOverrides[VeilComponentKeys.HEALTH_BAR])
    } finally {
      repo.restoreDefaultTheme()
      repo.deleteCustomTheme(customTheme.id)
    }
  }

  @Test
  fun `veilSurface visuals support all 6 glass modes cap blur safely and enforce readable scrims`() {
    assertEquals(14f, resolveSafeBlurRadiusDp(VeilSurfaceTier.SUBTLE, 40f), 0.001f)
    assertEquals(22f, resolveSafeBlurRadiusDp(VeilSurfaceTier.ELEVATED, 40f), 0.001f)
    assertEquals(28f, resolveSafeBlurRadiusDp(VeilSurfaceTier.OVERLAY, 40f), 0.001f)

    VeilThemePresets.allBuiltIn.forEach { preset ->
      val visuals = resolveVeilSurfaceVisuals(
        theme = preset,
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = 0.5f,
        isAdaptiveNightActive = false,
      )
      assertTrue(
        "Expected positive base alpha for ${preset.glassMode}",
        visuals.baseColor.alpha > 0f,
      )
      assertTrue(
        "Expected dual-tone border highlight alpha > 0 for ${preset.glassMode}",
        visuals.borderHighlightColor.alpha > 0f,
      )
      assertTrue(
        "Expected dual-tone border shadow alpha > 0 for ${preset.glassMode}",
        visuals.borderShadowColor.alpha > 0f,
      )
      assertTrue(
        "Expected safe blur radius capped for ELEVATED tier on ${preset.glassMode}",
        visuals.safeBlurRadiusDp <= 22f,
      )
    }

    // Extreme bright wallpaper on Clear preset enforces a readable contrast scrim
    val clearBrightScrim = resolveVeilSurfaceVisuals(
      theme = VeilThemePresets.Clear,
      tier = VeilSurfaceTier.ELEVATED,
      wallpaperLuminance = 0.94f,
      isAdaptiveNightActive = false,
    )
    assertTrue(
      "Expected protective contrast scrim on extreme bright wallpaper for Clear glass",
      clearBrightScrim.scrimColor.alpha >= 0.20f,
    )

    // Adaptive Night Contrast forces dark OLED-friendly scrim
    val clearNightScrim = resolveVeilSurfaceVisuals(
      theme = VeilThemePresets.Clear,
      tier = VeilSurfaceTier.SUBTLE,
      wallpaperLuminance = 0.40f,
      isAdaptiveNightActive = true,
    )
    assertTrue(
      "Expected protective dark scrim when Adaptive Night Contrast is active",
      clearNightScrim.scrimColor.alpha >= 0.20f,
    )
  }

  @Test
  fun `veil controls render cleanly across frosted smoked and clear presets and invoke callbacks`() {
    var activeTheme by mutableStateOf(VeilThemePresets.Frosted)
    var pillClickCount = 0
    var switchChecked by mutableStateOf(false)
    var sliderValue by mutableStateOf(0.35f)
    var showDialog by mutableStateOf(true)

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        androidx.compose.foundation.layout.Column {
          VeilCard(
            modifier = androidx.compose.ui.Modifier.testTag("veil_test_card"),
          ) {
            androidx.compose.material3.Text("Card Content")
          }
          VeilPillButton(
            onClick = { pillClickCount++ },
            modifier = androidx.compose.ui.Modifier.testTag("veil_test_pill"),
          ) {
            androidx.compose.material3.Text("Apply Theme")
          }
          VeilSwitch(
            checked = switchChecked,
            onCheckedChange = { switchChecked = it },
            modifier = androidx.compose.ui.Modifier.testTag("veil_test_switch"),
          )
          VeilSlider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            modifier = androidx.compose.ui.Modifier.testTag("veil_test_slider"),
          )
          if (showDialog) {
            VeilDialog(
              onDismissRequest = { showDialog = false },
              modifier = androidx.compose.ui.Modifier.testTag("veil_test_dialog"),
            ) {
              androidx.compose.material3.Text("Dialog Preview")
            }
          }
        }
      }
    }

    listOf(
      VeilThemePresets.Frosted,
      VeilThemePresets.Smoked,
      VeilThemePresets.Clear,
    ).forEach { preset ->
      activeTheme = preset
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("veil_test_card").assertIsDisplayed()
      composeTestRule.onNodeWithTag("veil_test_pill").assertIsDisplayed()
      composeTestRule.onNodeWithTag("veil_test_switch").assertIsDisplayed()
      composeTestRule.onNodeWithTag("veil_test_slider").assertIsDisplayed()
      composeTestRule.onNodeWithTag("veil_test_dialog").assertIsDisplayed()
    }

    showDialog = false
    composeTestRule.waitForIdle()

    // Verify VeilPillButton click callback
    composeTestRule.onNodeWithTag("veil_test_pill").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, pillClickCount)

    // Verify VeilSwitch checked callback and toggleable semantics
    composeTestRule.onNodeWithTag("veil_test_switch").assertIsOff()
    composeTestRule.onNodeWithTag("veil_test_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(switchChecked)
    composeTestRule.onNodeWithTag("veil_test_switch").assertIsOn()

    // Verify VeilSlider progress callback via SetProgress semantics action
    composeTestRule.onNodeWithTag("veil_test_slider")
      .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
        setProgress(0.75f)
      }
    composeTestRule.waitForIdle()
    assertEquals(0.75f, sliderValue, 0.01f)
  }

  @Test
  fun `switching activeThemeId updates resolved surface specs for all_apps folders and clock_widgets while preserving overrides`() {
    val frostedPrefs = LauncherPreferences(activeThemeId = VeilThemePresetIds.FROSTED)
    val smokedPrefs = LauncherPreferences(activeThemeId = VeilThemePresetIds.SMOKED)
    val clearPrefs = LauncherPreferences(activeThemeId = VeilThemePresetIds.CLEAR)

    val frostedTheme = resolveActiveVeilTheme(frostedPrefs, wallpaperLuminance = 0.28f)
    val smokedTheme = resolveActiveVeilTheme(smokedPrefs, wallpaperLuminance = 0.28f)
    val clearTheme = resolveActiveVeilTheme(clearPrefs, wallpaperLuminance = 0.28f)

    listOf(
      VeilComponentKeys.ALL_APPS,
      VeilComponentKeys.FOLDERS,
      VeilComponentKeys.CLOCK_WIDGETS,
    ).forEach { componentKey ->
      val frostedSpec = resolveEffectiveSurfaceSpec(
        theme = frostedTheme,
        tier = VeilSurfaceTier.ELEVATED,
        componentKey = componentKey,
        wallpaperLuminance = 0.28f,
      )
      val smokedSpec = resolveEffectiveSurfaceSpec(
        theme = smokedTheme,
        tier = VeilSurfaceTier.ELEVATED,
        componentKey = componentKey,
        wallpaperLuminance = 0.28f,
      )
      val clearSpec = resolveEffectiveSurfaceSpec(
        theme = clearTheme,
        tier = VeilSurfaceTier.ELEVATED,
        componentKey = componentKey,
        wallpaperLuminance = 0.28f,
      )

      assertTrue(
        "Smoked preset should be denser than Frosted for $componentKey",
        smokedSpec.opacity > frostedSpec.opacity,
      )
      assertTrue(
        "Clear preset should be more transparent than Frosted for $componentKey",
        clearSpec.opacity < frostedSpec.opacity,
      )
      assertTrue(
        "Clear preset should expose lower blur than Frosted for $componentKey",
        clearSpec.blurRadiusDp < frostedSpec.blurRadiusDp,
      )
      assertTrue(
        "Clear preset should keep higher rim highlight than Smoked for $componentKey",
        clearSpec.borderHighlightAlpha > smokedSpec.borderHighlightAlpha,
      )
    }

    // Now configure both explicit component override and legacy per-surface opacity overrides
    val overrideMap = mapOf(
      VeilComponentKeys.ALL_APPS to VeilComponentOverride(
        opacity = 0.87f,
        blurRadiusDp = 16f,
        inheritMasterTheme = false,
      ),
    )
    val frostedOverridden = resolveActiveVeilTheme(
      preferences = LauncherPreferences(
        activeThemeId = VeilThemePresetIds.FROSTED,
        folderPopupOpacity = 0.31f,
        clockGlassOpacity = 0.91f,
        activeThemeOverrides = overrideMap,
      ),
      wallpaperLuminance = 0.28f,
    )
    val clearOverridden = resolveActiveVeilTheme(
      preferences = LauncherPreferences(
        activeThemeId = VeilThemePresetIds.CLEAR,
        folderPopupOpacity = 0.31f,
        clockGlassOpacity = 0.91f,
        activeThemeOverrides = overrideMap,
      ),
      wallpaperLuminance = 0.28f,
    )

    val allAppsFrosted = resolveEffectiveSurfaceSpec(
      theme = frostedOverridden,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.ALL_APPS,
      wallpaperLuminance = 0.28f,
    )
    val allAppsClear = resolveEffectiveSurfaceSpec(
      theme = clearOverridden,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.ALL_APPS,
      wallpaperLuminance = 0.28f,
    )
    assertEquals(0.87f, allAppsFrosted.opacity, 0.005f)
    assertEquals(0.87f, allAppsClear.opacity, 0.005f)
    assertEquals(16f, allAppsClear.blurRadiusDp, 0.01f)
    assertTrue(
      "Non-overridden fields like borderHighlightAlpha still track preset switch",
      allAppsClear.borderHighlightAlpha > allAppsFrosted.borderHighlightAlpha,
    )

    val foldersOverridden = resolveEffectiveSurfaceSpec(
      theme = clearOverridden,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.FOLDERS,
      wallpaperLuminance = 0.28f,
    )
    val clockOverridden = resolveEffectiveSurfaceSpec(
      theme = clearOverridden,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.CLOCK_WIDGETS,
      wallpaperLuminance = 0.28f,
    )
    assertEquals(0.31f, foldersOverridden.opacity, 0.005f)
    assertEquals(0.91f, clockOverridden.opacity, 0.005f)

    // Un-overridden edge drawer continues to inherit the Clear preset
    val edgeClear = resolveEffectiveSurfaceSpec(
      theme = clearOverridden,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val edgeFrosted = resolveEffectiveSurfaceSpec(
      theme = frostedOverridden,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    assertTrue(edgeClear.opacity < edgeFrosted.opacity)
  }

  @Test
  fun `flip clock weather widgets render across theme presets and respect widgetsInheritTheme fallback`() {
    var activeTheme by mutableStateOf(VeilThemePresets.Frosted)
    val loadedWeather = WeatherState.Loaded(
      temperatureC = 21.5,
      summary = "Partly Cloudy",
      weatherCode = 2,
      isDay = true,
      windSpeedKmh = 12.0,
      windDirectionDegrees = 180,
      humidityPercent = 45,
      precipitationProbabilityPercent = 15,
      uvIndex = 4.0,
      dailyForecasts = listOf(
        com.example.model.DailyWeatherForecast(
          weatherCode = 2,
          temperatureMaxC = 23.0,
          temperatureMinC = 14.0,
          precipitationProbabilityPercent = 15,
          uvIndexMax = 4.0,
        ),
        com.example.model.DailyWeatherForecast(
          weatherCode = 1,
          temperatureMaxC = 24.0,
          temperatureMinC = 15.0,
          precipitationProbabilityPercent = 10,
          uvIndexMax = 5.0,
        ),
        com.example.model.DailyWeatherForecast(
          weatherCode = 3,
          temperatureMaxC = 19.0,
          temperatureMinC = 12.0,
          precipitationProbabilityPercent = 35,
          uvIndexMax = 2.0,
        ),
        com.example.model.DailyWeatherForecast(
          weatherCode = 61,
          temperatureMaxC = 17.0,
          temperatureMinC = 11.0,
          precipitationProbabilityPercent = 70,
          uvIndexMax = 1.0,
        ),
        com.example.model.DailyWeatherForecast(
          weatherCode = 0,
          temperatureMaxC = 22.0,
          temperatureMinC = 13.0,
          precipitationProbabilityPercent = 5,
          uvIndexMax = 5.0,
        ),
      ),
      cityName = "San Francisco",
    )

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        androidx.compose.foundation.layout.Column {
          FlipForecastClockWidget(
            timeText = "10:42",
            weatherState = loadedWeather,
            useFahrenheit = false,
            primaryFont = androidx.compose.ui.text.font.FontFamily.SansSerif,
            secondaryFont = androidx.compose.ui.text.font.FontFamily.SansSerif,
            scale = 0.55f,
            showBattery = true,
            batteryPercent = 82,
            onClockClick = {},
            onRequestWeatherPermission = {},
            onOpenWeatherApp = {},
          )
          FlipFourDayForecastWidget(
            weatherState = loadedWeather,
            useFahrenheit = false,
            secondaryFont = androidx.compose.ui.text.font.FontFamily.SansSerif,
            scale = 0.55f,
            onOpenWeatherApp = {},
          )
          ConvexFlipGlassClockWidget(
            timeText = "10:42",
            weatherState = loadedWeather,
            useFahrenheit = false,
            primaryFont = androidx.compose.ui.text.font.FontFamily.SansSerif,
            secondaryFont = androidx.compose.ui.text.font.FontFamily.SansSerif,
            scale = 0.55f,
            showBattery = true,
            batteryPercent = 82,
            onClockClick = {},
            onRequestWeatherPermission = {},
            onOpenWeatherApp = {},
          )
        }
      }
    }

    listOf(
      VeilThemePresets.Frosted,
      VeilThemePresets.Smoked,
      VeilThemePresets.Clear,
      VeilThemePresets.Ambient,
      VeilThemePresets.Frosted.copy(widgetsInheritTheme = false),
    ).forEach { theme ->
      activeTheme = theme
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("flip_forecast_clock_widget").assertIsDisplayed()
      composeTestRule.onNodeWithTag("flip_forecast_daily_row").assertIsDisplayed()
      composeTestRule.onNodeWithTag("convex_flip_glass_clock_widget").assertIsDisplayed()
    }
  }

  @Test
  fun `phase 4 settings sheet, folder editor dialog, and screenshot permission dialog render cleanly under LocalVeilTheme`() {
    var activeTheme by mutableStateOf(VeilThemePresets.Frosted)
    var mode by mutableStateOf(0)
    val uiState = LauncherUiState(
      isSettingsOpen = true,
      settingsTargetGroupId = SettingsGroupId.ICONS_THEME,
      preferences = LauncherPreferences(),
    )

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        MyApplicationTheme {
          when (mode) {
            0 -> SettingsBottomSheet(
              state = uiState,
              onDismiss = {},
              onSetShowFolderLabels = {},
              onSetMenuIconScale = {},
              onSetIconStyle = { _, _ -> },
              onSetUseMonochromeIcons = {},
              onSetDynamicWallpaperAccent = {},
              onSetShowNotificationDots = {},
              onSetNotificationPreviewPrivacy = {},
              onSetShowSystemBars = {},
              onSetAutoOpenDrawerKeyboard = {},
              onSetPrimaryButtonApp = {},
              onSetSecondaryButtonApp = {},
              onSetButtonSwipeLeftApp = {},
              onSetButtonSwipeDownApp = {},
              onSetButtonSwipeRightApp = {},
              onExportBackup = {},
              onImportBackup = {},
            )
            1 -> FolderEditorDialog(
              existing = AppFolder(
                id = "social_edit",
                name = "Social",
                iconKey = FolderIconKey.CHAT,
              ),
              allApps = emptyList(),
              installedIconPacks = emptyList(),
              defaultIconPackPackage = null,
              useMonochromeIcons = true,
              appPackIcons = emptyMap(),
              loadPackDrawableNames = { emptyList() },
              loadPackDrawableBitmap = { _, _ -> null },
              systemWidgetProviders = { emptyList() },
              onBindSystemWidget = { _, _ -> },
              onDismiss = {},
              onSave = {},
            )
            else -> AccessibilityLockPermissionDialog(
              titleResId = R.string.accessibility_screenshot_dialog_title,
              bodyResId = R.string.accessibility_screenshot_dialog_body,
              onOpenAccessibilitySettings = {},
              onDismiss = {},
            )
          }
        }
      }
    }

    listOf(
      VeilThemePresets.Frosted,
      VeilThemePresets.Smoked,
      VeilThemePresets.Clear,
    ).forEach { preset ->
      activeTheme = preset
      mode = 0
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("settings_bottom_sheet").assertIsDisplayed()

      mode = 1
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("folder_editor_dialog").assertIsDisplayed()

      mode = 2
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("accessibility_lock_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("accessibility_lock_open_settings").assertIsDisplayed()
    }
  }

  @Test
  fun `phase 4 obsolete 5-way button icon setting is removed from settings while legacy backups remain compatible`() = runBlocking {
    val uiState = LauncherUiState(
      isSettingsOpen = true,
      settingsTargetGroupId = SettingsGroupId.ACTION_BUTTON,
      preferences = LauncherPreferences(dualButtonIconKey = DualButtonIconKey.BOLT),
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        SettingsBottomSheet(
          state = uiState,
          onDismiss = {},
          onSetShowFolderLabels = {},
          onSetMenuIconScale = {},
          onSetIconStyle = { _, _ -> },
          onSetUseMonochromeIcons = {},
          onSetDynamicWallpaperAccent = {},
          onSetShowNotificationDots = {},
          onSetNotificationPreviewPrivacy = {},
          onSetShowSystemBars = {},
          onSetAutoOpenDrawerKeyboard = {},
          onSetPrimaryButtonApp = {},
          onSetSecondaryButtonApp = {},
          onSetButtonSwipeLeftApp = {},
          onSetButtonSwipeDownApp = {},
          onSetButtonSwipeRightApp = {},
          onExportBackup = {},
          onImportBackup = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_dual_button_icon_picker").assertDoesNotExist()
    composeTestRule.onNodeWithText("Button Icon").assertDoesNotExist()

    // Searching for the obsolete "Button Icon" setting should also not expose any icon picker.
    composeTestRule.onNodeWithTag("settings_search_input").performTextInput("Button Icon")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_dual_button_icon_picker").assertDoesNotExist()

    // Legacy backup JSON with dualButtonIconKey must still import cleanly without error.
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = LauncherPreferencesRepository(context)
    val legacyJson = """{"version":1,"dualButtonIconKey":"bolt","showFolderLabels":false}"""
    assertTrue(repository.importBackupJson(legacyJson))
    val restored = repository.preferencesFlow.first()
    assertEquals(DualButtonIconKey.BOLT, restored.dualButtonIconKey)
    assertFalse(restored.showFolderLabels)
  }

  @Test
  fun `phase 4 fan folder drag handle reordering replaces arrows and persists updated order`() = runBlocking {
    // 1) Pure target index & list reordering math
    assertEquals(
      2,
      computeDragReorderTargetIndex(
        fromIndex = 0,
        dragOffsetY = 170f,
        itemHeightsPx = listOf(72f, 72f, 72f),
        spacingPx = 8f,
      ),
    )
    assertEquals(
      listOf("f2", "f3", "f1"),
      reorderListMovingIndex(listOf("f1", "f2", "f3"), fromIndex = 0, toIndex = 2),
    )

    // 2) Settings UI exposes drag handles (no up/down arrows) and commits reordered IDs on drag drop
    val folders = listOf(
      AppFolder(id = "f1", name = "Work", iconKey = FolderIconKey.WORK, appKeys = emptyList()),
      AppFolder(id = "f2", name = "Social", iconKey = FolderIconKey.CHAT, appKeys = emptyList()),
      AppFolder(id = "f3", name = "Media", iconKey = FolderIconKey.MEDIA, appKeys = emptyList()),
    )
    var committedOrder by mutableStateOf<List<String>?>(null)
    val uiState = LauncherUiState(
      isSettingsOpen = true,
      settingsTargetGroupId = SettingsGroupId.ACTION_BUTTON,
      homeFolders = folders.map { HomeFolderUi(folder = it, apps = emptyList(), isExpanded = false) },
      preferences = LauncherPreferences(folders = folders),
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        SettingsBottomSheet(
          state = uiState,
          onDismiss = {},
          onSetShowFolderLabels = {},
          onSetMenuIconScale = {},
          onSetIconStyle = { _, _ -> },
          onSetUseMonochromeIcons = {},
          onSetDynamicWallpaperAccent = {},
          onSetShowNotificationDots = {},
          onSetNotificationPreviewPrivacy = {},
          onSetShowSystemBars = {},
          onSetAutoOpenDrawerKeyboard = {},
          onSetPrimaryButtonApp = {},
          onSetSecondaryButtonApp = {},
          onSetButtonSwipeLeftApp = {},
          onSetButtonSwipeDownApp = {},
          onSetButtonSwipeRightApp = {},
          onReorderFanFolders = { committedOrder = it },
          onExportBackup = {},
          onImportBackup = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_fan_folder_move_up_f1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setting_fan_folder_move_down_f1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setting_fan_folder_drag_handle_f1", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()

    composeTestRule.onNodeWithTag("setting_fan_folder_drag_handle_f1", useUnmergedTree = true).performTouchInput {
      down(center)
      moveBy(Offset(0f, 360f))
      up()
    }
    composeTestRule.waitForIdle()

    assertNotNull(committedOrder)
    assertEquals("f1", committedOrder?.last())
    assertEquals(setOf("f1", "f2", "f3"), committedOrder?.toSet())

    // 3) Repository persists updated fan folder order
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = LauncherPreferencesRepository(context)
    val backupJson = """{"version":1,"folders":[
      {"id":"f1","name":"Work","iconKey":"work","appKeys":[]},
      {"id":"f2","name":"Social","iconKey":"chat","appKeys":[]},
      {"id":"f3","name":"Media","iconKey":"media","appKeys":[]}
    ]}"""
    assertTrue(repository.importBackupJson(backupJson))
    repository.reorderFolders(listOf("f3", "f1", "f2"))
    val persistedIds = repository.preferencesFlow.first().folders.map { it.id }
    assertEquals(listOf("f3", "f1", "f2"), persistedIds)
  }

  @Test
  fun `phase 4 in-folder app icon drag-and-drop commits and persists updated app order`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val widgetHost = LauncherWidgetHost(context)
    val myHandle = android.os.Process.myUserHandle()
    val appA = AppItem(
      componentKey = "com.alpha/com.alpha.Main|0",
      packageName = "com.alpha",
      className = "com.alpha.Main",
      label = "Alpha",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val appB = AppItem(
      componentKey = "com.beta/com.beta.Main|0",
      packageName = "com.beta",
      className = "com.beta.Main",
      label = "Beta",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val appC = AppItem(
      componentKey = "com.gamma/com.gamma.Main|0",
      packageName = "com.gamma",
      className = "com.gamma.Main",
      label = "Gamma",
      userHandle = myHandle,
      userSerialNumber = 0L,
      isWorkProfile = false,
      iconBitmap = null,
    )
    val folder = AppFolder(
      id = "folder_drag_test",
      name = "Tools",
      iconKey = FolderIconKey.TOOLS,
      appKeys = listOf(appA.componentKey, appB.componentKey, appC.componentKey),
    )
    var committedFolderId: String? = null
    var committedKeys: List<String>? = null

    val uiState = LauncherUiState(
      appsLoadState = AppsLoadState.Ready(listOf(appA, appB, appC)),
      homeFolders = listOf(
        HomeFolderUi(
          folder = folder,
          apps = listOf(appA, appB, appC),
          isExpanded = true,
        ),
      ),
      reorderingFolderId = folder.id,
      preferences = LauncherPreferences(
        folders = listOf(folder),
        folderPopupLayout = FolderPopupLayout.TILE,
        dynamicWeatherWallpaperEnabled = false,
        homeWallpaperSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
      ),
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        HomeScreen(
          state = uiState,
          widgetHost = widgetHost,
          onLaunchApp = {},
          onToggleFolder = {},
          onCollapseAllFolders = {},
          onOpenDrawer = {},
          onSwipeDown = {},
          onOpenSettings = {},
          onOpenClockSettings = {},
          onOpenAddWidgetAtPosition = { _, _ -> },
          onOpenAddAppAtPosition = { _, _ -> },
          onOpenAddFolderAtPosition = { _, _ -> },
          onOpenWallpaperAndStyle = {},
          onTapDualButton = {},
          onSwipeUpButton = {},
          onSwipeLeftButton = {},
          onSwipeDownButton = {},
          onSwipeRightButton = {},
          onSetActionButtonHorizontalBias = {},
          onRequestWeatherPermission = {},
          onOpenWeatherApp = {},
          onOpenMusicApp = {},
          onMediaRewind15 = {},
          onMediaPlayPause = {},
          onMediaFastForward15 = {},
          onMediaSeekTo = {},
          onSetMusicPlayerPosition = { _, _ -> },
          onEnterWidgetEditMode = {},
          onExitWidgetEditMode = {},
          onCommitBuiltInHeaderTransform = { _, _, _, _ -> },
          onSetBuiltInStackable = {},
          onRequestAddBuiltInStackPage = {},
          onRemoveDisplayedBuiltInHeaderPage = {},
          onUpdateHeaderWidgetLayout = { _, _, _, _, _ -> },
          onSetHeaderWidgetStackable = { _, _ -> },
          onRequestAddHeaderStackPage = {},
          onRemoveHeaderStackPage = { _, _ -> },
          onMergeHeaderWidgets = { _, _ -> },
          onRemoveDisplayedHeaderWidget = { _, _ -> },
          onUpdateFolderWidgetLayout = { _, _, _, _, _ -> },
          onSetFolderWidgetStackable = { _, _ -> },
          onRequestAddFolderStackPage = {},
          onRemoveFolderStackPage = { _, _ -> },
          onClearFolderWidget = {},
          onDismissAlert = {},
          onClearFolderAlerts = {},
          onSetFavoriteAppPosition = { _, _, _ -> },
          onRemoveFavoriteApp = {},
          onRenameApp = {},
          onChangeAppIcon = {},
          onSetFolderPosition = { _, _, _ -> },
          onStartReorderFolderApps = {},
          onStopReorderFolderApps = {},
          onCommitFolderOrder = { folderId, orderedKeys ->
            committedFolderId = folderId
            committedKeys = orderedKeys
          },
          onOpenAppInfo = {},
          onUninstallApp = {},
          onRequestEditFolder = {},
          onRequestEditFolderApps = {},
          onRequestAddFolderWidget = {},
          onRequestReplaceFolderWidget = {},
          onRemoveAppFromFolder = { _, _ -> },
          onDeleteFolder = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    val alphaBounds = composeTestRule.onNodeWithTag("folder_app_com.alpha").getBoundsInRoot()
    val betaBounds = composeTestRule.onNodeWithTag("folder_app_com.beta").getBoundsInRoot()
    val deltaX = with(composeTestRule.density) { (betaBounds.left - alphaBounds.left).toPx() } + 16f

    composeTestRule.onNodeWithTag("folder_app_com.alpha").performTouchInput {
      down(center)
      moveBy(Offset(deltaX * 0.5f, 0f))
      moveBy(Offset(deltaX * 0.6f, 0f))
      up()
    }
    composeTestRule.waitForIdle()

    assertEquals(folder.id, committedFolderId)
    assertNotNull(committedKeys)
    assertEquals(appB.componentKey, committedKeys?.first())
    assertEquals(appA.componentKey, committedKeys?.get(1))

    // Repository persists updated in-folder app order
    val repository = LauncherPreferencesRepository(context)
    val backupJson = """{"version":1,"folders":[
      {"id":"folder_drag_test","name":"Tools","iconKey":"grid","appKeys":[
        "${appA.componentKey}","${appB.componentKey}","${appC.componentKey}"
      ]}
    ]}"""
    assertTrue(repository.importBackupJson(backupJson))
    val expectedPersistedOrder = listOf(appB.componentKey, appC.componentKey, appA.componentKey)
    repository.reorderFolderApps(folder.id, expectedPersistedOrder)
    val persistedFolder = repository.preferencesFlow.first().folders.first { it.id == folder.id }
    assertEquals(expectedPersistedOrder, persistedFolder.appKeys)
  }

  @Test
  fun `phase 5 wallpaper styles and themes hub switches cleanly between all 3 tabs`() {
    val activeTheme = VeilThemePresets.Frosted

    composeTestRule.setContent {
      androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        MyApplicationTheme {
          WallpaperStyleDialog(
            visible = true,
            homeSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
            lockSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
            hubState = WallpaperHubState(),
            weatherState = WeatherState.Loading,
            useFahrenheit = true,
            pendingDraft = null,
            isVeilLiveWallpaperActive = false,
            isBusy = false,
            onPickPhotoUris = {},
            onPickVideoUri = {},
            onSelectBuiltInLandscapes = {},
            onApplyBuiltInLandscapeStatic = {},
            onAdvanceShuffleNext = {},
            onToggleMakeDynamic = {},
            dynamicWeatherEffectsEnabled = true,
            onToggleDynamicWeatherEffects = {},
            onCyclePreviewWeather = {},
            onSetDynamicWallpaper = {},
            onRequestWeatherPermission = {},
            onOpenSeasonalStudio = {},
            onToggleDraftFitMode = {},
            onApplyDraft = {},
            onDiscardDraft = {},
            onClearSlot = {},
            onActivateSystemLiveWallpaper = {},
            onOpenSystemWallpaperChooser = {},
            onDismiss = {},
            activeTheme = activeTheme,
            activeThemeId = activeTheme.id,
            customThemes = emptyList(),
            activeThemeOverrides = emptyMap(),
            adaptiveNightContrastEnabled = true,
            adaptiveContrastStatus = AdaptiveNightContrastStatus(),
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    // Header renamed to Wallpaper, Styles & Themes + Tab 1 (Themes) active by default
    composeTestRule.onNodeWithText("Wallpaper, Styles & Themes").assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_hub_themes_tab_content", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_hub_live_preview_card", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_preset_card_frosted", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_preset_card_ambient", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

    // Switch to Tab 2 (Customize)
    composeTestRule.onNodeWithTag("theme_hub_tab_customize").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_hub_customize_tab_content", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_customize_master_card", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_component_overrides_header", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    // Component overrides collapsed by default
    composeTestRule.onNodeWithTag("theme_override_row_folders", useUnmergedTree = true).assertDoesNotExist()

    // Switch to Tab 3 (Wallpaper & Contrast)
    composeTestRule.onNodeWithTag("theme_hub_tab_wallpaper_contrast").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_hub_wallpaper_contrast_tab_content", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("wallpaper_preview_card_home", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("wallpaper_make_dynamic_btn", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_switch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_card", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_switch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `phase 5 saving applying and deleting a custom theme updates state and persists properly`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.restoreDefaultTheme()

    var prefs by mutableStateOf(repo.preferencesFlow.first())
    var lastSavedId: String? = null

    try {
      composeTestRule.setContent {
        val resolved = resolveActiveVeilTheme(prefs)
        androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides resolved) {
          MyApplicationTheme {
            WallpaperStyleDialog(
              visible = true,
              homeSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              lockSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              hubState = WallpaperHubState(),
              weatherState = WeatherState.Loading,
              useFahrenheit = true,
              pendingDraft = null,
              isVeilLiveWallpaperActive = false,
              isBusy = false,
              onPickPhotoUris = {},
              onPickVideoUri = {},
              onSelectBuiltInLandscapes = {},
              onApplyBuiltInLandscapeStatic = {},
              onAdvanceShuffleNext = {},
              onToggleMakeDynamic = {},
              onCyclePreviewWeather = {},
              onSetDynamicWallpaper = {},
              onRequestWeatherPermission = {},
              onOpenSeasonalStudio = {},
              onToggleDraftFitMode = {},
              onApplyDraft = {},
              onDiscardDraft = {},
              onClearSlot = {},
              onActivateSystemLiveWallpaper = {},
              onOpenSystemWallpaperChooser = {},
              onDismiss = {},
              activeTheme = resolved,
              activeThemeId = prefs.activeThemeId,
              customThemes = prefs.customThemes,
              activeThemeOverrides = prefs.activeThemeOverrides,
              activeThemeMasterEdits = prefs.activeThemeMasterEdits,
              onSelectVeilTheme = { id ->
                runBlocking {
                  repo.selectVeilTheme(id)
                  prefs = repo.preferencesFlow.first()
                }
              },
              onSaveCustomTheme = { theme ->
                lastSavedId = theme.id
                runBlocking {
                  repo.saveCustomTheme(theme)
                  repo.selectVeilTheme(theme.id)
                  prefs = repo.preferencesFlow.first()
                }
              },
              onDeleteCustomTheme = { id ->
                runBlocking {
                  repo.deleteCustomTheme(id)
                  prefs = repo.preferencesFlow.first()
                }
              },
            )
          }
        }
      }

      composeTestRule.waitForIdle()

      // Save current configuration as a custom theme via VeilDialog
      composeTestRule.onNodeWithTag("theme_save_custom_btn").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_save_custom_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_save_name_input").performTextInput("Midnight Aurora")
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_save_confirm_btn").performClick()
      composeTestRule.waitForIdle()

      val savedId = lastSavedId
      assertNotNull("Expected custom theme ID to be created", savedId)
      assertEquals(savedId, prefs.activeThemeId)
      assertTrue(prefs.customThemes.any { it.id == savedId && it.name == "Midnight Aurora" })

      // Switch to Smoked Obsidian preset, then apply the saved custom theme from Saved Custom Themes
      composeTestRule.onNodeWithTag("theme_preset_card_smoked").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(VeilThemePresetIds.SMOKED, repo.preferencesFlow.first().activeThemeId)

      composeTestRule.onNodeWithTag("theme_custom_apply_$savedId").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(savedId, repo.preferencesFlow.first().activeThemeId)

      // Delete the saved custom theme via VeilDialog confirmation
      composeTestRule.onNodeWithTag("theme_custom_delete_$savedId").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_delete_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_delete_confirm_btn").performClick()
      composeTestRule.waitForIdle()

      val afterDelete = repo.preferencesFlow.first()
      assertTrue(afterDelete.customThemes.none { it.id == savedId })
      assertEquals(VeilThemePresetIds.FROSTED, afterDelete.activeThemeId)
    } finally {
      lastSavedId?.let { repo.deleteCustomTheme(it) }
      repo.restoreDefaultTheme()
    }
  }

  @Test
  fun `phase 5 restoring default theme resets activeThemeId to frosted and clears overrides`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)

    try {
      repo.selectVeilTheme(VeilThemePresetIds.LIQUID)
      repo.updateActiveThemeMasterEdits(
        VeilMasterThemeEdits(
          polarity = VeilThemePolarity.DARK,
          surfaceOpacity = 0.70f,
          widgetsInheritTheme = false,
        ),
      )
      repo.setComponentOverride(
        VeilComponentKeys.FOLDERS,
        VeilComponentOverride(opacity = 0.55f, blurRadiusDp = 18f, inheritMasterTheme = false),
      )
      var prefs by mutableStateOf(repo.preferencesFlow.first())
      assertEquals(VeilThemePresetIds.LIQUID, prefs.activeThemeId)
      assertTrue(prefs.activeThemeOverrides.containsKey(VeilComponentKeys.FOLDERS))
      assertNotNull(prefs.activeThemeMasterEdits)

      composeTestRule.setContent {
        val resolved = resolveActiveVeilTheme(prefs)
        androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides resolved) {
          MyApplicationTheme {
            WallpaperStyleDialog(
              visible = true,
              homeSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              lockSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              hubState = WallpaperHubState(),
              weatherState = WeatherState.Loading,
              useFahrenheit = true,
              pendingDraft = null,
              isVeilLiveWallpaperActive = false,
              isBusy = false,
              onPickPhotoUris = {},
              onPickVideoUri = {},
              onSelectBuiltInLandscapes = {},
              onApplyBuiltInLandscapeStatic = {},
              onAdvanceShuffleNext = {},
              onToggleMakeDynamic = {},
              onCyclePreviewWeather = {},
              onSetDynamicWallpaper = {},
              onRequestWeatherPermission = {},
              onOpenSeasonalStudio = {},
              onToggleDraftFitMode = {},
              onApplyDraft = {},
              onDiscardDraft = {},
              onClearSlot = {},
              onActivateSystemLiveWallpaper = {},
              onOpenSystemWallpaperChooser = {},
              onDismiss = {},
              activeTheme = resolved,
              activeThemeId = prefs.activeThemeId,
              customThemes = prefs.customThemes,
              activeThemeOverrides = prefs.activeThemeOverrides,
              activeThemeMasterEdits = prefs.activeThemeMasterEdits,
              onRestoreDefaultTheme = {
                runBlocking {
                  repo.restoreDefaultTheme()
                  prefs = repo.preferencesFlow.first()
                }
              },
            )
          }
        }
      }

      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_restore_default_btn").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_restore_confirm_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_restore_confirm_btn").performClick()
      composeTestRule.waitForIdle()

      val restored = repo.preferencesFlow.first()
      assertEquals(VeilThemePresetIds.FROSTED, restored.activeThemeId)
      assertTrue("Expected component overrides cleared", restored.activeThemeOverrides.isEmpty())
      assertEquals(null, restored.activeThemeMasterEdits)
    } finally {
      repo.restoreDefaultTheme()
    }
  }

  @Test
  fun `phase 5 toggling inherit master theme off exposes and applies component override`() {
    runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.restoreDefaultTheme()

    var prefs by mutableStateOf(repo.preferencesFlow.first())

    try {
      composeTestRule.setContent {
        val resolved = resolveActiveVeilTheme(prefs)
        androidx.compose.runtime.CompositionLocalProvider(LocalVeilTheme provides resolved) {
          MyApplicationTheme {
            WallpaperStyleDialog(
              visible = true,
              initialTab = WallpaperThemeHubTab.CUSTOMIZE,
              homeSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              lockSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              hubState = WallpaperHubState(),
              weatherState = WeatherState.Loading,
              useFahrenheit = true,
              pendingDraft = null,
              isVeilLiveWallpaperActive = false,
              isBusy = false,
              onPickPhotoUris = {},
              onPickVideoUri = {},
              onSelectBuiltInLandscapes = {},
              onApplyBuiltInLandscapeStatic = {},
              onAdvanceShuffleNext = {},
              onToggleMakeDynamic = {},
              onCyclePreviewWeather = {},
              onSetDynamicWallpaper = {},
              onRequestWeatherPermission = {},
              onOpenSeasonalStudio = {},
              onToggleDraftFitMode = {},
              onApplyDraft = {},
              onDiscardDraft = {},
              onClearSlot = {},
              onActivateSystemLiveWallpaper = {},
              onOpenSystemWallpaperChooser = {},
              onDismiss = {},
              activeTheme = resolved,
              activeThemeId = prefs.activeThemeId,
              customThemes = prefs.customThemes,
              activeThemeOverrides = prefs.activeThemeOverrides,
              activeThemeMasterEdits = prefs.activeThemeMasterEdits,
              onSetComponentOverride = { key, override ->
                runBlocking {
                  repo.setComponentOverride(key, override)
                  prefs = repo.preferencesFlow.first()
                }
              },
            )
          }
        }
      }

      composeTestRule.waitForIdle()
      // Expand Component Overrides section
      composeTestRule.onNodeWithTag("theme_component_overrides_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()

      // Verify folders row inherits master theme initially and override sliders are hidden
      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders")
        .performScrollTo()
        .assertIsOn()
      composeTestRule.onNodeWithTag("theme_override_opacity_slider_folders", useUnmergedTree = true).assertDoesNotExist()

      // Toggle Inherit Master Theme OFF for folders
      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders").assertIsOff()
      composeTestRule.onNodeWithTag("theme_override_opacity_slider_folders", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_override_blur_slider_folders", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_override_reset_btn_folders", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

      // Adjust override opacity slider and confirm persisted + resolved override
      composeTestRule.onNodeWithTag("theme_override_opacity_slider_folders", useUnmergedTree = true)
        .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          setProgress(0.74f)
        }
      composeTestRule.waitForIdle()

      val updatedPrefs = repo.preferencesFlow.first()
      val folderOverride = updatedPrefs.activeThemeOverrides[VeilComponentKeys.FOLDERS]
      assertNotNull(folderOverride)
      assertFalse(folderOverride!!.inheritMasterTheme)
      assertEquals(0.74f, folderOverride.opacity ?: -1f, 0.02f)

      val effectiveFoldersSpec = resolveEffectiveSurfaceSpec(
        theme = resolveActiveVeilTheme(updatedPrefs),
        tier = VeilSurfaceTier.ELEVATED,
        componentKey = VeilComponentKeys.FOLDERS,
        wallpaperLuminance = 0.30f,
        isAdaptiveNightActive = false,
      )
      assertEquals(0.74f, effectiveFoldersSpec.opacity, 0.02f)

      // Tap Reset to clear the override and re-inherit master theme
      composeTestRule.onNodeWithTag("theme_override_reset_btn_folders").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(null, repo.preferencesFlow.first().activeThemeOverrides[VeilComponentKeys.FOLDERS])
      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders").performScrollTo().assertIsOn()
    } finally {
      repo.restoreDefaultTheme()
    }
    }
  }
}



