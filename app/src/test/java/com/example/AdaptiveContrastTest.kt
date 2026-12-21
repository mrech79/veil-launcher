package com.example

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.ui.theme.AdaptiveCharcoal
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.AdaptiveDayCharcoal
import com.example.ui.theme.AdaptiveNightSoftWhite
import com.example.ui.theme.AdaptiveOffWhiteNormal
import com.example.ui.theme.NORMAL_LUMINANCE_THRESHOLD
import com.example.ui.theme.OVERRIDE_LUMINANCE_THRESHOLD
import com.example.ui.theme.WallpaperLuminanceSampler
import com.example.ui.theme.convertLinearToGammaSliderFraction
import com.example.ui.theme.readAdaptiveContrastState
import com.example.ui.components.BatteryLevelTier
import com.example.ui.components.resolveAdaptiveBatteryFillColor
import com.example.ui.components.resolveBatteryLevelTier
import com.example.ui.components.resolveVerticalBatteryFillFraction
import com.example.ui.theme.VeilLuminousSkyBlue
import com.example.ui.theme.resolveAdaptiveAccentColor
import com.example.ui.theme.resolveAdaptiveAccentDropShadowColor
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveAdaptiveContrastColor
import com.example.ui.theme.resolveAdaptiveElementAppearance
import com.example.ui.theme.resolveUnifiedAdaptiveContrast
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdaptiveContrastTest {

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
  fun `adaptive contrast state detects low brightness, gamma curve, custom thresholds, bedtime flags, and reverts cleanly`() = runBlocking<Unit> {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    val dayConfig = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    fun resetSystemSignals() {
      Settings.System.putFloat(context.contentResolver, "screen_brightness_float", -1f)
      Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
      Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
      Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
      Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
      Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer", -1)
      Settings.Secure.putInt(context.contentResolver, "bedtime_mode", 0)
      Settings.Global.putInt(context.contentResolver, "bedtime_mode", 0)
    }

    // 1) Perceptual Pixel OLED gamma brightness conversion curve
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

    // 2) Legacy integer brightness normal (>= 38) vs low (< 38)
    resetSystemSignals()
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 60)
    val normalIntState = readAdaptiveContrastState(context, dayConfig)
    assertFalse(normalIntState.isLowBrightness)
    assertFalse(normalIntState.isOverrideActive)
    assertEquals(NORMAL_LUMINANCE_THRESHOLD, normalIntState.luminanceThreshold, 0.001f)

    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 25)
    val lowIntState = readAdaptiveContrastState(context, dayConfig)
    assertTrue(lowIntState.isLowBrightness)
    assertTrue(lowIntState.isOverrideActive)
    assertEquals(OVERRIDE_LUMINANCE_THRESHOLD, lowIntState.luminanceThreshold, 0.001f)

    // 3) Pixel OLED screen_brightness_float priority over stale integer brightness & slider boundaries
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 12)
    listOf(0.005f, 0.007f, 0.008f).forEach { lowLinear ->
      Settings.System.putFloat(context.contentResolver, "screen_brightness_float", lowLinear)
      val lowFloatState = readAdaptiveContrastState(context, dayConfig)
      assertTrue(lowFloatState.isLowBrightness)
      assertTrue(lowFloatState.isOverrideActive)
      assertTrue(lowFloatState.brightnessPercent < 15)
    }

    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.01f)
    val sixteenPctState = readAdaptiveContrastState(context, dayConfig)
    assertFalse(sixteenPctState.isLowBrightness)
    assertFalse(sixteenPctState.isOverrideActive)
    assertEquals(16, sixteenPctState.brightnessPercent)

    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.02f)
    val thirtyFivePctState = readAdaptiveContrastState(context, dayConfig)
    assertFalse(thirtyFivePctState.isLowBrightness)
    assertEquals(35, thirtyFivePctState.brightnessPercent)

    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.03f)
    val fiftyTwoPctState = readAdaptiveContrastState(context, dayConfig)
    assertFalse(fiftyTwoPctState.isLowBrightness)
    assertFalse(fiftyTwoPctState.isOverrideActive)
    assertEquals(52, fiftyTwoPctState.brightnessPercent)

    // Returning to 100% (1.0f) overrides stale legacy integer SCREEN_BRIGHTNESS = 12
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 1.0f)
    val fullOledState = readAdaptiveContrastState(context, dayConfig)
    assertFalse(fullOledState.isLowBrightness)
    assertFalse(fullOledState.isOverrideActive)
    assertEquals(1.0f, fullOledState.brightnessFraction, 0.001f)

    // 4) Custom brightness threshold drives low-brightness cutoff
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.02f) // 35% slider
    val belowFortyState = readAdaptiveContrastState(context, dayConfig, brightnessThresholdPercent = 40)
    assertEquals(35, belowFortyState.brightnessPercent)
    assertTrue(belowFortyState.isLowBrightness)
    assertTrue(belowFortyState.isOverrideActive)

    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.03f) // 52% slider
    val aboveFortyState = readAdaptiveContrastState(context, dayConfig, brightnessThresholdPercent = 40)
    assertEquals(52, aboveFortyState.brightnessPercent)
    assertFalse(aboveFortyState.isLowBrightness)
    assertFalse(aboveFortyState.isOverrideActive)

    // 5) Bedtime / Grayscale / Night Display / Extra Dim flags override regardless of brightness or threshold
    resetSystemSignals()
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 200)

    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 1)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer", 0)
    val grayscaleState = readAdaptiveContrastState(context, dayConfig)
    assertTrue(grayscaleState.isDimOrBedtime)
    assertTrue(grayscaleState.isOverrideActive)
    assertEquals(OVERRIDE_LUMINANCE_THRESHOLD, grayscaleState.luminanceThreshold, 0.001f)

    // Daltonizer enabled alone (with default daltonizer value -1) still activates Bedtime override
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer", -1)
    val daltonizerOnlyState = readAdaptiveContrastState(context, dayConfig)
    assertTrue(daltonizerOnlyState.isDimOrBedtime)
    assertTrue(daltonizerOnlyState.isOverrideActive)

    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 1)
    val nightLightState = readAdaptiveContrastState(context, dayConfig)
    assertTrue(nightLightState.isDimOrBedtime)
    assertTrue(nightLightState.isOverrideActive)

    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.01f) // 16% slider > 5%
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 1)
    val extraDimState = readAdaptiveContrastState(context, dayConfig, brightnessThresholdPercent = 5)
    assertFalse(extraDimState.isLowBrightness)
    assertTrue(extraDimState.isDimOrBedtime)
    assertTrue(extraDimState.isOverrideActive)

    // 6) Scheduled dark theme alone does NOT lock launcher into Bedtime override
    resetSystemSignals()
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    uiModeManager.nightMode = UiModeManager.MODE_NIGHT_AUTO
    val nightConfig = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_YES
    }
    val scheduledDarkState = readAdaptiveContrastState(context, nightConfig)
    assertFalse(scheduledDarkState.isLowBrightness)
    assertFalse(scheduledDarkState.isDimOrBedtime)
    assertFalse(scheduledDarkState.isOverrideActive)
    assertEquals(NORMAL_LUMINANCE_THRESHOLD, scheduledDarkState.luminanceThreshold, 0.001f)

    // 7) Clearing all Bedtime flags at normal brightness reverts cleanly to normal threshold
    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 60)
    val revertedState = readAdaptiveContrastState(context, dayConfig)
    assertFalse(revertedState.isLowBrightness)
    assertFalse(revertedState.isDimOrBedtime)
    assertFalse(revertedState.isOverrideActive)
    assertEquals(NORMAL_LUMINANCE_THRESHOLD, revertedState.luminanceThreshold, 0.001f)
  }

  @Test
  fun `adaptive contrast resolves foreground colors, HSL shifts, halos, unified scrims, and clean reverts`() {
    val normalState = AdaptiveContrastState(
      brightnessFraction = 0.6f,
      isLowBrightness = false,
      isDimOrBedtime = false,
      dimLiftFactor = 0f,
    )
    val lowBrightState = AdaptiveContrastState(
      brightnessFraction = 0.08f,
      isLowBrightness = true,
      isDimOrBedtime = false,
      dimLiftFactor = 1.0f,
    )
    val bedtimeState = AdaptiveContrastState(
      brightnessFraction = 0.6f,
      isLowBrightness = false,
      isDimOrBedtime = true,
      dimLiftFactor = 1.0f,
    )

    // 1) Normal threshold (0.48) splits dark off-white vs light charcoal with 1.5dp ~33% halo
    val darkNormal = resolveAdaptiveElementAppearance(0.47f, normalState)
    assertEquals(AdaptiveOffWhiteNormal, darkNormal.foregroundColor)
    assertEquals(1.5f, darkNormal.haloRadiusDp, 0.01f)
    assertEquals(0.33f, darkNormal.haloColor.alpha, 0.02f)

    val midLightNormal = resolveAdaptiveElementAppearance(0.55f, normalState)
    assertEquals(AdaptiveCharcoal, midLightNormal.foregroundColor)
    assertEquals(1.5f, midLightNormal.haloRadiusDp, 0.01f)
    assertEquals(0.33f, midLightNormal.haloColor.alpha, 0.02f)

    // 2) Low-brightness & Bedtime override force crisp white + tight 1.4dp 85% halo across mid/bright regions
    listOf(0.65f, 0.85f).forEach { luma ->
      val appearance = resolveAdaptiveElementAppearance(luma, lowBrightState)
      assertEquals(Color.White, appearance.foregroundColor)
      assertEquals(1.4f, appearance.haloRadiusDp, 0.01f)
      assertEquals(0.85f, appearance.haloColor.alpha, 0.02f)
    }
    assertEquals(Color.White, resolveAdaptiveElementAppearance(0.60f, bedtimeState).foregroundColor)

    // 3) Explicit user colors (Black, dark navy) shift via HSL lightness in dim/bedtime and revert cleanly
    val normalBlack = resolveAdaptiveElementAppearance(0.30f, normalState, explicitColor = Color.Black)
    assertEquals(Color.Black, normalBlack.foregroundColor)
    assertEquals(Color.White.copy(alpha = 0.33f), normalBlack.haloColor)
    assertEquals(1.5f, normalBlack.haloRadiusDp, 0.01f)

    val bedtimeBlack = resolveAdaptiveElementAppearance(0.30f, bedtimeState, explicitColor = Color.Black)
    val neutralHsl = FloatArray(3)
    ColorUtils.colorToHSL(bedtimeBlack.foregroundColor.toArgb(), neutralHsl)
    assertTrue(neutralHsl[2] in 0.78f..0.90f)
    assertEquals(0.85f, bedtimeBlack.haloColor.alpha, 0.02f)
    assertEquals(1.4f, bedtimeBlack.haloRadiusDp, 0.01f)

    val shiftedNeutral = resolveAdaptiveContrastColor(Color(0xFF202020), bedtimeState)
    val shiftedNeutralHsl = FloatArray(3)
    ColorUtils.colorToHSL(shiftedNeutral.toArgb(), shiftedNeutralHsl)
    assertTrue(shiftedNeutralHsl[2] in 0.78f..0.90f)

    // Saturated dark blue preserves Hue (~200-250 deg) and lifts Lightness to pastel 78%..90%
    val userNavy = Color(0xFF0D2B6B)
    val shiftedDimNavy = resolveAdaptiveElementAppearance(0.12f, lowBrightState, explicitColor = userNavy).foregroundColor
    val shiftedDimHsl = FloatArray(3)
    ColorUtils.colorToHSL(shiftedDimNavy.toArgb(), shiftedDimHsl)
    assertTrue(shiftedDimHsl[2] in 0.78f..0.90f)

    val shiftedBlue = resolveAdaptiveColor(baseColor = userNavy, backgroundLuminance = 0.25f, adaptive = bedtimeState)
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

    // Disabled adaptiveNightContrastEnabled preserves user color even at dim/bedtime
    val disabledNightContrast = bedtimeState.copy(adaptiveNightContrastEnabled = false)
    assertFalse(disabledNightContrast.isOverrideActive)
    assertEquals(
      userNavy,
      resolveAdaptiveColor(baseColor = userNavy, backgroundLuminance = 0.30f, adaptive = disabledNightContrast),
    )

    // Reverting to normal restores exact explicit user colors & default appearances
    assertEquals(Color.Black, resolveAdaptiveElementAppearance(0.30f, normalState, explicitColor = Color.Black).foregroundColor)
    assertEquals(userNavy, resolveAdaptiveElementAppearance(0.12f, normalState, explicitColor = userNavy).foregroundColor)
    assertEquals(Color.White, resolveAdaptiveElementAppearance(0.85f, normalState, explicitColor = Color.White).foregroundColor)
    assertEquals(AdaptiveOffWhiteNormal, resolveAdaptiveElementAppearance(0.30f, normalState).foregroundColor)
    assertEquals(AdaptiveCharcoal, resolveAdaptiveElementAppearance(0.60f, normalState).foregroundColor)

    // 4) Unified adaptive contrast resolves light/dark/bedtime scrim and shadow rules cleanly
    val lightDayUi = resolveUnifiedAdaptiveContrast(normalState.copy(wallpaperLuminance = 0.72f))
    assertEquals(AdaptiveDayCharcoal, lightDayUi.foregroundColor)
    assertEquals(Color.Transparent, lightDayUi.containerScrimColor)
    assertFalse(lightDayUi.isNightOverrideActive)

    val darkDayUi = resolveUnifiedAdaptiveContrast(normalState.copy(wallpaperLuminance = 0.25f))
    assertEquals(AdaptiveNightSoftWhite, darkDayUi.foregroundColor)
    assertEquals(Color.Transparent, darkDayUi.containerScrimColor)
    assertFalse(darkDayUi.isNightOverrideActive)

    val bedtimeUi = resolveUnifiedAdaptiveContrast(bedtimeState.copy(wallpaperLuminance = 0.72f))
    assertEquals(Color.White, bedtimeUi.foregroundColor)
    assertEquals(Color.Transparent, bedtimeUi.containerScrimColor)
    assertEquals(0.85f, bedtimeUi.textShadowColor.alpha, 0.02f)
    assertEquals(1.4f, bedtimeUi.textShadowBlurDp, 0.01f)
    assertTrue(bedtimeUi.isNightOverrideActive)

    val revertedUi = resolveUnifiedAdaptiveContrast(normalState.copy(wallpaperLuminance = 0.72f))
    assertEquals(AdaptiveDayCharcoal, revertedUi.foregroundColor)
    assertFalse(revertedUi.isNightOverrideActive)
  }

  @Test
  fun `global adaptive accent and vertical battery fill rules respond to luminance, brightness, and battery percentage`() {
    val normalDay = AdaptiveContrastState(brightnessFraction = 0.8f, wallpaperLuminance = 0.20f)
    val bedtime = AdaptiveContrastState(isDimOrBedtime = true, dimLiftFactor = 1f, wallpaperLuminance = 0.80f)

    // Dark wallpaper lifts luminous sky blue luminance upward
    val darkAccent = resolveAdaptiveAccentColor(VeilLuminousSkyBlue, backgroundLuminance = 0.10f, adaptive = normalDay)
    val brightAccent = resolveAdaptiveAccentColor(VeilLuminousSkyBlue, backgroundLuminance = 0.88f, adaptive = normalDay)
    val bedtimeAccent = resolveAdaptiveAccentColor(VeilLuminousSkyBlue, backgroundLuminance = 0.88f, adaptive = bedtime)

    val darkHsl = FloatArray(3)
    val brightHsl = FloatArray(3)
    val bedtimeHsl = FloatArray(3)
    ColorUtils.colorToHSL(darkAccent.toArgb(), darkHsl)
    ColorUtils.colorToHSL(brightAccent.toArgb(), brightHsl)
    ColorUtils.colorToHSL(bedtimeAccent.toArgb(), bedtimeHsl)

    assertTrue("Dark wallpaper accent should lift lightness above bright wallpaper accent", darkHsl[2] > brightHsl[2])
    assertTrue("Bedtime accent should stay luminous in 0.68..0.82 lightness range", bedtimeHsl[2] in 0.68f..0.82f)
    assertTrue("Bright wallpaper accent should remain crisp sky blue hue", brightHsl[0] in 185f..215f)

    // Subtle dark drop shadow stays present on warm/sunset and bright backgrounds
    val sunsetShadow = resolveAdaptiveAccentDropShadowColor(backgroundLuminance = 0.58f, isNightOverrideActive = false)
    assertEquals(0f, sunsetShadow.red, 0.001f)
    assertTrue("Sunset/bright drop shadow should have visible dark alpha", sunsetShadow.alpha >= 0.60f)

    // Vertical battery fill fraction maps 0..100 cleanly
    assertEquals(0f, resolveVerticalBatteryFillFraction(-5), 0.0001f)
    assertEquals(0.45f, resolveVerticalBatteryFillFraction(45), 0.0001f)
    assertEquals(1f, resolveVerticalBatteryFillFraction(120), 0.0001f)

    // Battery tier & color rules: >20% adaptive blue, 11..20% amber, <=10% red
    assertEquals(BatteryLevelTier.NORMAL, resolveBatteryLevelTier(21))
    assertEquals(BatteryLevelTier.LOW, resolveBatteryLevelTier(20))
    assertEquals(BatteryLevelTier.LOW, resolveBatteryLevelTier(11))
    assertEquals(BatteryLevelTier.CRITICAL, resolveBatteryLevelTier(10))
    assertEquals(BatteryLevelTier.CRITICAL, resolveBatteryLevelTier(0))

    val normalFill = resolveAdaptiveBatteryFillColor(65, darkAccent, backgroundLuminance = 0.15f, adaptive = normalDay)
    assertEquals(darkAccent, normalFill)

    val lowFill = resolveAdaptiveBatteryFillColor(18, darkAccent, backgroundLuminance = 0.15f, adaptive = normalDay)
    val lowHsl = FloatArray(3)
    ColorUtils.colorToHSL(lowFill.toArgb(), lowHsl)
    assertTrue("Low battery (11-20%) should be amber/orange hue (20..50 deg)", lowHsl[0] in 20f..50f)

    val criticalFill = resolveAdaptiveBatteryFillColor(8, darkAccent, backgroundLuminance = 0.15f, adaptive = normalDay)
    val critHsl = FloatArray(3)
    ColorUtils.colorToHSL(criticalFill.toArgb(), critHsl)
    assertTrue("Critical battery (<=10%) should be red hue (<15 or >345 deg)", critHsl[0] < 15f || critHsl[0] > 345f)
  }
}
