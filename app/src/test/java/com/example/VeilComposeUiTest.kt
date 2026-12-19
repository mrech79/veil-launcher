package com.example

import android.content.Context
import android.graphics.Bitmap
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.data.LauncherWidgetHost
import com.example.model.AdaptiveNightContrastStatus
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.ContactBubbleThread
import com.example.model.DailyWeatherForecast
import com.example.model.DrawerProfileFilter
import com.example.model.DualButtonIconKey
import com.example.model.FolderIconKey
import com.example.model.FolderPopupLayout
import com.example.model.HomeFolderUi
import com.example.model.LauncherPreferences
import com.example.model.LauncherUiState
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WeatherState
import com.example.ui.components.ConvexFlipGlassClockWidget
import com.example.ui.components.DualActionButton
import com.example.ui.components.FlipForecastClockWidget
import com.example.ui.components.FlipFourDayForecastWidget
import com.example.ui.components.QuickReplyContactBubblesOverlay
import com.example.ui.components.RadialRimNotificationDot
import com.example.ui.components.WallpaperStyleDialog
import com.example.ui.components.WallpaperThemeHubTab
import com.example.ui.components.resolveGlassDomeOpticalPalette
import com.example.ui.screens.AllAppsDrawer
import com.example.ui.screens.FolderEditorDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.SettingsGroupId
import com.example.ui.screens.buildSystemSettingIntentCandidates
import com.example.ui.screens.computeDragReorderTargetIndex
import com.example.ui.screens.matchDrawerSystemSettings
import com.example.ui.screens.reorderListMovingIndex
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.LocalScreenBoundsSize
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperLuminanceSampler
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemePresetIds
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.WallpaperLuminanceSampler
import com.example.ui.theme.resolveActiveVeilTheme
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VeilComposeUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `LocalVeilTheme resolves active theme in Compose`() {
    var observedThemeId = ""
    val resolvedTheme = resolveActiveVeilTheme(
      preferences = LauncherPreferences(activeThemeId = VeilThemePresetIds.LIQUID),
      wallpaperLuminance = 0.20f,
      wallpaperAccentArgb = 0xFF7FD8FFL,
    )
    composeTestRule.setContent {
      CompositionLocalProvider(LocalVeilTheme provides resolvedTheme) {
        observedThemeId = LocalVeilTheme.current.id
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(VeilThemePresetIds.LIQUID, observedThemeId)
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

    uiState = uiState.copy(
      preferences = uiState.preferences.copy(bedtimeSpotifyEnabled = false),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertDoesNotExist()

    uiState = uiState.copy(
      preferences = uiState.preferences.copy(bedtimeSpotifyEnabled = true),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertIsDisplayed()

    uiState = uiState.copy(
      adaptiveContrastStatus = AdaptiveNightContrastStatus(isBedtimeOrNightActive = false),
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertDoesNotExist()

    uiState = uiState.copy(
      adaptiveContrastStatus = AdaptiveNightContrastStatus(isBedtimeOrNightActive = true),
      isBedtimeSpotifyDismissedForSession = true,
    )
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bedtime_spotify_button").assertDoesNotExist()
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

    val filterRowBounds = composeTestRule.onNodeWithTag("drawer_profile_filter_row").getBoundsInRoot()
    val searchBarBounds = composeTestRule.onNodeWithTag("drawer_search_bar").getBoundsInRoot()
    assertTrue(
      "Expected filter row (${filterRowBounds.bottom}) to be above search bar (${searchBarBounds.top})",
      filterRowBounds.bottom <= searchBarBounds.top,
    )
    composeTestRule.onNodeWithTag("drawer_voice_search_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_container_surface").assertIsDisplayed()

    composeTestRule.onNodeWithTag("drawer_filter_work").performClick()
    composeTestRule.waitForIdle()
    assertEquals(DrawerProfileFilter.WORK, profileFilter)
    composeTestRule.onNodeWithTag("drawer_app_com.example.work").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_app_com.example.personal").assertDoesNotExist()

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

    composeTestRule.onNodeWithTag("drawer_search_clear").performClick()
    composeTestRule.waitForIdle()
    assertEquals("", searchQuery)
    assertEquals(DrawerProfileFilter.WORK, profileFilter)
    composeTestRule.onNodeWithTag("drawer_app_com.example.work").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_app_com.example.personal").assertDoesNotExist()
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
        CompositionLocalProvider(
          LocalWallpaperLuminanceSampler provides sampler,
          LocalScreenBoundsSize provides IntSize(412, 892),
        ) {
          DualActionButton(
            primaryApp = null,
            swipeUpApp = null,
            swipeLeftApp = null,
            swipeDownApp = null,
            swipeRightApp = null,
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

    rimDots = emptyList()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dual_action_button_rim_dots").assertDoesNotExist()
  }

  @Test
  fun `veil controls render cleanly across frosted smoked and clear presets and invoke callbacks`() {
    var activeTheme by mutableStateOf(VeilThemePresets.Frosted)
    var pillClickCount = 0
    var switchChecked by mutableStateOf(false)
    var sliderValue by mutableStateOf(0.35f)
    var showDialog by mutableStateOf(true)

    composeTestRule.setContent {
      CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        Column {
          VeilCard(
            modifier = Modifier.testTag("veil_test_card"),
          ) {
            Text("Card Content")
          }
          VeilPillButton(
            onClick = { pillClickCount++ },
            modifier = Modifier.testTag("veil_test_pill"),
          ) {
            Text("Apply Theme")
          }
          VeilSwitch(
            checked = switchChecked,
            onCheckedChange = { switchChecked = it },
            modifier = Modifier.testTag("veil_test_switch"),
          )
          VeilSlider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            modifier = Modifier.testTag("veil_test_slider"),
          )
          if (showDialog) {
            VeilDialog(
              onDismissRequest = { showDialog = false },
              modifier = Modifier.testTag("veil_test_dialog"),
            ) {
              Text("Dialog Preview")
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

    composeTestRule.onNodeWithTag("veil_test_pill").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, pillClickCount)

    composeTestRule.onNodeWithTag("veil_test_switch").assertIsOff()
    composeTestRule.onNodeWithTag("veil_test_switch").performClick()
    composeTestRule.waitForIdle()
    assertTrue(switchChecked)
    composeTestRule.onNodeWithTag("veil_test_switch").assertIsOn()

    composeTestRule.onNodeWithTag("veil_test_slider")
      .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
        setProgress(0.75f)
      }
    composeTestRule.waitForIdle()
    assertEquals(0.75f, sliderValue, 0.01f)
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
        DailyWeatherForecast(
          weatherCode = 2,
          temperatureMaxC = 23.0,
          temperatureMinC = 14.0,
          precipitationProbabilityPercent = 15,
          uvIndexMax = 4.0,
        ),
        DailyWeatherForecast(
          weatherCode = 1,
          temperatureMaxC = 24.0,
          temperatureMinC = 15.0,
          precipitationProbabilityPercent = 10,
          uvIndexMax = 5.0,
        ),
        DailyWeatherForecast(
          weatherCode = 3,
          temperatureMaxC = 19.0,
          temperatureMinC = 12.0,
          precipitationProbabilityPercent = 35,
          uvIndexMax = 2.0,
        ),
        DailyWeatherForecast(
          weatherCode = 61,
          temperatureMaxC = 17.0,
          temperatureMinC = 11.0,
          precipitationProbabilityPercent = 70,
          uvIndexMax = 1.0,
        ),
        DailyWeatherForecast(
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
      CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        Column {
          FlipForecastClockWidget(
            timeText = "10:42",
            weatherState = loadedWeather,
            useFahrenheit = false,
            primaryFont = FontFamily.SansSerif,
            secondaryFont = FontFamily.SansSerif,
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
            secondaryFont = FontFamily.SansSerif,
            scale = 0.55f,
            onOpenWeatherApp = {},
          )
          ConvexFlipGlassClockWidget(
            timeText = "10:42",
            weatherState = loadedWeather,
            useFahrenheit = false,
            primaryFont = FontFamily.SansSerif,
            secondaryFont = FontFamily.SansSerif,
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
      CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
        MyApplicationTheme {
          when (mode) {
            0 -> SettingsBottomSheet(
              state = uiState,
              onDismiss = {},
              onSetShowFolderLabels = {},
              onSetMenuIconScale = {},
              onSetIconStyle = { _, _ -> },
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
  fun `phase 4 obsolete 5-way button icon setting is removed from settings while legacy backups remain compatible`() = runBlocking<Unit> {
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

    composeTestRule.onNodeWithTag("settings_search_input").performTextInput("Button Icon")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_dual_button_icon_picker").assertDoesNotExist()

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repository = LauncherPreferencesRepository(context)
    val legacyJson = """{"version":1,"dualButtonIconKey":"bolt","showFolderLabels":false}"""
    assertTrue(repository.importBackupJson(legacyJson))
    val restored = repository.preferencesFlow.first()
    assertEquals(DualButtonIconKey.BOLT, restored.dualButtonIconKey)
    assertFalse(restored.showFolderLabels)
  }

  @Test
  fun `phase 4 fan folder drag handle reordering replaces arrows and persists updated order`() = runBlocking<Unit> {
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
  fun `phase 4 in-folder app icon drag-and-drop commits and persists updated app order`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val widgetHost = LauncherWidgetHost(context)
    val myHandle = Process.myUserHandle()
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
      CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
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
            dynamicWeatherEffectsEnabled = true,
            onToggleDynamicWeatherEffects = {},
            onCyclePreviewWeather = {},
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
    composeTestRule.onNodeWithText("Wallpaper, Styles & Themes").assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_hub_themes_tab_content", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_hub_live_preview_card", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_preset_card_frosted", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_preset_card_ambient", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("theme_hub_tab_customize").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_hub_customize_tab_content", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_customize_master_card", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_component_overrides_header", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_override_row_folders", useUnmergedTree = true).assertDoesNotExist()

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.onNodeWithTag("theme_hub_tab_wallpaper_contrast").performClick()
      composeTestRule.mainClock.advanceTimeBy(400L)
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_hub_wallpaper_contrast_tab_content", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_preview_card_home", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_make_dynamic_btn", useUnmergedTree = true).assertDoesNotExist()
      composeTestRule.onNodeWithTag("wallpaper_set_dynamic_btn", useUnmergedTree = true).assertDoesNotExist()
      composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_card", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_switch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_preview_weather_btn", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_card", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_switch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun `phase 5 saving applying and deleting a custom theme updates state and persists properly`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.restoreDefaultTheme()

    var prefs by mutableStateOf(repo.preferencesFlow.first())
    var lastSavedId: String? = null

    try {
      composeTestRule.setContent {
        val resolved = resolveActiveVeilTheme(prefs)
        CompositionLocalProvider(LocalVeilTheme provides resolved) {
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
              onCyclePreviewWeather = {},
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

      composeTestRule.onNodeWithTag("theme_preset_card_smoked").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(VeilThemePresetIds.SMOKED, repo.preferencesFlow.first().activeThemeId)

      composeTestRule.onNodeWithTag("theme_custom_apply_$savedId").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(savedId, repo.preferencesFlow.first().activeThemeId)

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
  fun `phase 5 restoring default theme resets activeThemeId to frosted and clears overrides`() = runBlocking<Unit> {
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
        CompositionLocalProvider(LocalVeilTheme provides resolved) {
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
              onCyclePreviewWeather = {},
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
  fun `phase 5 toggling inherit master theme off exposes and applies component override`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.restoreDefaultTheme()

    var prefs by mutableStateOf(repo.preferencesFlow.first())

    try {
      composeTestRule.setContent {
        val resolved = resolveActiveVeilTheme(prefs)
        CompositionLocalProvider(LocalVeilTheme provides resolved) {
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
              onCyclePreviewWeather = {},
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
      composeTestRule.onNodeWithTag("theme_component_overrides_header").performScrollTo().performClick()
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders")
        .performScrollTo()
        .assertIsOn()
      composeTestRule.onNodeWithTag("theme_override_opacity_slider_folders", useUnmergedTree = true).assertDoesNotExist()

      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders").assertIsOff()
      composeTestRule.onNodeWithTag("theme_override_opacity_slider_folders", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_override_blur_slider_folders", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("theme_override_reset_btn_folders", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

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

      composeTestRule.onNodeWithTag("theme_override_reset_btn_folders").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      assertEquals(null, repo.preferencesFlow.first().activeThemeOverrides[VeilComponentKeys.FOLDERS])
      composeTestRule.onNodeWithTag("theme_override_inherit_switch_folders").performScrollTo().assertIsOn()
    } finally {
      repo.restoreDefaultTheme()
    }
  }

  @Test
  fun `dynamic weather effects toggle is removed from icons and theme settings and search routes to theme page`() {
    val uiState = LauncherUiState(
      isSettingsOpen = true,
      settingsTargetGroupId = SettingsGroupId.ICONS_THEME,
      preferences = LauncherPreferences(dynamicWeatherWallpaperEnabled = true),
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        SettingsBottomSheet(
          state = uiState,
          onDismiss = {},
          onSetShowFolderLabels = {},
          onSetMenuIconScale = {},
          onSetIconStyle = { _, _ -> },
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
    composeTestRule.onNodeWithTag("setting_dynamic_weather_effects").assertDoesNotExist()
    composeTestRule.onNodeWithText("Dynamic Weather & Time Effects").assertDoesNotExist()

    composeTestRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Dynamic Weather")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_dynamic_weather_effects").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setting_wallpaper_styles_themes").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `theme settings page owns unified dynamic weather effects toggle, status, and preview controls`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.setDynamicWeatherWallpaperEnabled(true)

    var dynamicWeatherEnabled by mutableStateOf(repo.preferencesFlow.first().dynamicWeatherWallpaperEnabled)
    val activeTheme = VeilThemePresets.Frosted
    val loadedWeather = WeatherState.Loaded(
      temperatureC = 19.0,
      weatherCode = 61,
      summary = "Light Rain",
      isDay = true,
    )

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.setContent {
        CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
          MyApplicationTheme {
            WallpaperStyleDialog(
              visible = true,
              initialTab = WallpaperThemeHubTab.WALLPAPER_CONTRAST,
              homeSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              lockSpec = WallpaperSlotSpec(kind = WallpaperKind.SYSTEM),
              hubState = WallpaperHubState(),
              weatherState = loadedWeather,
              useFahrenheit = true,
              pendingDraft = null,
              isVeilLiveWallpaperActive = false,
              isBusy = false,
              onPickPhotoUris = {},
              onPickVideoUri = {},
              onSelectBuiltInLandscapes = {},
              onApplyBuiltInLandscapeStatic = {},
              onAdvanceShuffleNext = {},
              dynamicWeatherEffectsEnabled = dynamicWeatherEnabled,
              onToggleDynamicWeatherEffects = { next ->
                runBlocking {
                  repo.setDynamicWeatherWallpaperEnabled(next)
                  dynamicWeatherEnabled = repo.preferencesFlow.first().dynamicWeatherWallpaperEnabled
                }
              },
              onCyclePreviewWeather = {},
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
            )
          }
        }
      }

      composeTestRule.mainClock.advanceTimeBy(400L)
      composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_card", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_switch", useUnmergedTree = true)
        .assertIsOn()
      composeTestRule.onNodeWithTag("wallpaper_dynamic_status_line", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_preview_weather_btn", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()

      composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_switch", useUnmergedTree = true)
        .performScrollTo()
        .performClick()
      composeTestRule.mainClock.advanceTimeBy(600L)

      assertFalse(dynamicWeatherEnabled)
      assertFalse(repo.preferencesFlow.first().dynamicWeatherWallpaperEnabled)
      composeTestRule.onNodeWithTag("wallpaper_dynamic_weather_effects_switch", useUnmergedTree = true)
        .assertIsOff()
      composeTestRule.onNodeWithTag("wallpaper_dynamic_panel", useUnmergedTree = true)
        .assertDoesNotExist()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
      repo.setDynamicWeatherWallpaperEnabled(true)
    }
  }

  @Test
  fun `adaptive night contrast is removed from icons and theme settings and search routes to wallpaper hub`() {
    val uiState = LauncherUiState(
      isSettingsOpen = true,
      settingsTargetGroupId = SettingsGroupId.ICONS_THEME,
      preferences = LauncherPreferences(
        adaptiveNightContrastEnabled = true,
        adaptiveContrastBrightnessThresholdPercent = 20,
      ),
      adaptiveContrastStatus = AdaptiveNightContrastStatus(
        brightnessPercent = 12,
        thresholdPercent = 20,
        isBedtimeOrNightActive = true,
        wallpaperLuminance = 0.25f,
        isLightWallpaperRegion = false,
        adaptiveNightContrastEnabled = true,
        isNightOverrideActive = true,
      ),
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        SettingsBottomSheet(
          state = uiState,
          onDismiss = {},
          onSetShowFolderLabels = {},
          onSetMenuIconScale = {},
          onSetIconStyle = { _, _ -> },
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
    composeTestRule.onNodeWithTag("setting_adaptive_night_contrast").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setting_adaptive_brightness_threshold_slider").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setting_adaptive_night_contrast_status").assertDoesNotExist()
    composeTestRule.onNodeWithText("Adaptive Night Contrast").assertDoesNotExist()
    composeTestRule.onNodeWithText("Brightness activation threshold").assertDoesNotExist()

    composeTestRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("Adaptive Night Contrast")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setting_adaptive_night_contrast").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setting_wallpaper_styles_themes").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `wallpaper and contrast tab owns unified adaptive night contrast toggle, threshold slider, and status pill`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    repo.setAdaptiveNightContrastEnabled(true)
    repo.setAdaptiveContrastBrightnessThresholdPercent(20)

    var enabled by mutableStateOf(repo.preferencesFlow.first().adaptiveNightContrastEnabled)
    var threshold by mutableStateOf(repo.preferencesFlow.first().adaptiveContrastBrightnessThresholdPercent)
    val activeTheme = VeilThemePresets.Frosted

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.setContent {
        CompositionLocalProvider(LocalVeilTheme provides activeTheme) {
          MyApplicationTheme {
            WallpaperStyleDialog(
              visible = true,
              initialTab = WallpaperThemeHubTab.WALLPAPER_CONTRAST,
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
              dynamicWeatherEffectsEnabled = true,
              onToggleDynamicWeatherEffects = {},
              onCyclePreviewWeather = {},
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
              adaptiveNightContrastEnabled = enabled,
              adaptiveContrastStatus = AdaptiveNightContrastStatus(
                brightnessPercent = 12,
                thresholdPercent = threshold,
                isBedtimeOrNightActive = true,
                wallpaperLuminance = 0.25f,
                isLightWallpaperRegion = false,
                adaptiveNightContrastEnabled = enabled,
                isNightOverrideActive = enabled,
              ),
              onSetAdaptiveNightContrastEnabled = { next ->
                runBlocking {
                  repo.setAdaptiveNightContrastEnabled(next)
                  enabled = repo.preferencesFlow.first().adaptiveNightContrastEnabled
                }
              },
              onSetAdaptiveContrastBrightnessThresholdPercent = { next ->
                runBlocking {
                  repo.setAdaptiveContrastBrightnessThresholdPercent(next)
                  threshold = repo.preferencesFlow.first().adaptiveContrastBrightnessThresholdPercent
                }
              },
            )
          }
        }
      }

      composeTestRule.mainClock.advanceTimeBy(400L)
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_card", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_switch", useUnmergedTree = true)
        .assertIsOn()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_threshold_slider", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_status", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()

      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_switch", useUnmergedTree = true)
        .performScrollTo()
        .performClick()
      composeTestRule.mainClock.advanceTimeBy(600L)

      assertFalse(enabled)
      assertFalse(repo.preferencesFlow.first().adaptiveNightContrastEnabled)
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_night_switch", useUnmergedTree = true)
        .assertIsOff()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_threshold_slider", useUnmergedTree = true)
        .assertDoesNotExist()
      composeTestRule.onNodeWithTag("wallpaper_hub_adaptive_status", useUnmergedTree = true)
        .performScrollTo()
        .assertIsDisplayed()
    } finally {
      composeTestRule.mainClock.autoAdvance = true
      repo.setAdaptiveNightContrastEnabled(true)
      repo.setAdaptiveContrastBrightnessThresholdPercent(15)
    }
  }

  @Test
  fun `quick reply popup expands attachment mic and send touch targets and blocks edge fallthrough`() {
    val bubble = ContactBubbleThread(
      threadId = "thread_maya",
      contactKey = "maya",
      senderName = "Maya Lin",
      initials = "ML",
      messageText = "Are we still on for coffee?",
      timestampMs = System.currentTimeMillis(),
      unreadCount = 2,
      latestSbnKey = "sbn_maya_1",
      sbnKeys = listOf("sbn_maya_1"),
      packageName = "com.google.android.apps.messaging",
    )

    var draftText by mutableStateOf("")
    var attachmentClickedCount = 0
    var micClickedCount = 0
    var sentReplies = mutableListOf<String>()
    var openConversationCount = 0
    var minTargetPx = 0f

    composeTestRule.setContent {
      minTargetPx = with(LocalDensity.current) { 48.dp.toPx() }
      MyApplicationTheme {
        QuickReplyContactBubblesOverlay(
          bubbles = listOf(bubble),
          expandedBubbleId = bubble.threadId,
          draftsByThreadId = mapOf(bubble.threadId to draftText),
          anchorXFraction = 1f,
          anchorYFraction = 0.5f,
          surfaceOpacity = 0.9f,
          onTapBubble = {},
          onCollapseBubble = {},
          onSwipeLeftBubble = {},
          onSwipeRightBubble = {},
          onPersistAnchorPosition = { _, _ -> },
          onDraftChange = { _, updated -> draftText = updated },
          onLaunchAttachmentPicker = { attachmentClickedCount++ },
          onLaunchVoiceInput = { micClickedCount++ },
          onSendReply = { _, msg -> sentReplies.add(msg) },
          onOpenConversation = { openConversationCount++ },
          onOverlayBoundsChanged = {},
        )
      }
    }

    composeTestRule.waitForIdle()

    val attachNode = composeTestRule.onNodeWithTag("quick_reply_attach_${bubble.threadId}", useUnmergedTree = true)
    val inputNode = composeTestRule.onNodeWithTag("quick_reply_input_container_${bubble.threadId}", useUnmergedTree = true)
    val micNode = composeTestRule.onNodeWithTag("quick_reply_mic_${bubble.threadId}", useUnmergedTree = true)
    val sendNode = composeTestRule.onNodeWithTag("quick_reply_send_${bubble.threadId}", useUnmergedTree = true)
    val inputBarNode = composeTestRule.onNodeWithTag("quick_reply_input_bar_${bubble.threadId}", useUnmergedTree = true)

    attachNode.assertIsDisplayed()
    inputNode.assertIsDisplayed()
    micNode.assertIsDisplayed()
    sendNode.assertIsDisplayed()

    val attachBounds = attachNode.getBoundsInRoot()
    val inputBounds = inputNode.getBoundsInRoot()
    val micBounds = micNode.getBoundsInRoot()
    val sendBounds = sendNode.getBoundsInRoot()

    // Enforce >= 48dp x 48dp touch targets for Attach, Mic, and Send
    with(composeTestRule.density) {
      assertTrue("Attach width should be >= 48dp", (attachBounds.right - attachBounds.left).toPx() >= minTargetPx - 0.5f)
      assertTrue("Attach height should be >= 48dp", (attachBounds.bottom - attachBounds.top).toPx() >= minTargetPx - 0.5f)
      assertTrue("Mic width should be >= 48dp", (micBounds.right - micBounds.left).toPx() >= minTargetPx - 0.5f)
      assertTrue("Mic height should be >= 48dp", (micBounds.bottom - micBounds.top).toPx() >= minTargetPx - 0.5f)
      assertTrue("Send width should be >= 48dp", (sendBounds.right - sendBounds.left).toPx() >= minTargetPx - 0.5f)
      assertTrue("Send height should be >= 48dp", (sendBounds.bottom - sendBounds.top).toPx() >= minTargetPx - 0.5f)
    }

    // Standard chat row layout: Attach -> Input -> Mic -> Send
    assertTrue("Attach must be left of text input", attachBounds.right <= inputBounds.left + 1.dp)
    assertTrue("Mic must be right of text input", micBounds.left >= inputBounds.right - 1.dp)
    assertTrue("Send must be right of mic", sendBounds.left >= micBounds.right - 1.dp)
    assertTrue("Text input should remain wide enough to type in", (inputBounds.right - inputBounds.left) >= 100.dp)

    // Tapping empty Send button and near the edges of Send / input bar must NEVER fall through
    sendNode.performTouchInput {
      click(Offset(width - 1f, height - 1f))
      click(Offset(1f, 1f))
    }
    inputBarNode.performTouchInput {
      click(Offset(width - 1f, height - 1f))
      click(Offset(width - 1f, 1f))
    }
    composeTestRule.waitForIdle()
    assertEquals(0, openConversationCount)
    assertTrue(sentReplies.isEmpty())

    // Attachment & Mic buttons invoke their respective callbacks without opening the messaging app
    attachNode.performClick()
    micNode.performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, attachmentClickedCount)
    assertEquals(1, micClickedCount)
    assertEquals(0, openConversationCount)

    // Entering draft text and tapping near the edge of Send triggers send without opening app
    composeTestRule.onNodeWithTag("quick_reply_input_${bubble.threadId}", useUnmergedTree = true)
      .performTextInput("On my way!")
    composeTestRule.waitForIdle()
    sendNode.performTouchInput {
      click(Offset(width - 2f, height - 2f))
    }
    composeTestRule.waitForIdle()
    assertEquals(listOf("On my way!"), sentReplies)
    assertEquals(0, openConversationCount)

    // Tapping the message body above the input bar still opens the conversation
    composeTestRule.onNodeWithText("Are we still on for coffee?", useUnmergedTree = true)
      .performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, openConversationCount)
  }
}
