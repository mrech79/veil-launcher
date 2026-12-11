package com.example

import android.content.Context
import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.model.ClockStyleId
import com.example.model.LauncherPreferences
import com.example.ui.components.resolveClockPalette
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.readAdaptiveContrastState
import com.example.ui.theme.resolveAdaptiveContrastColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Veil", appName)
  }

  @Test
  fun `adaptive contrast preserves color at 10 percent and shifts to white below 10 percent`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }

    // 10% perceived brightness on HLG scale (0.10 -> (0.10 / 0.5)^2 / 12 = 0.003333 -> use 0.004f >= 10%)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.004f)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "accessibility_display_daltonizer_enabled", 0)

    val aboveTenState = readAdaptiveContrastState(context, config)
    assertFalse(aboveTenState.isDimOrBedtime)
    assertEquals(0f, aboveTenState.dimLiftFactor, 0.001f)
    assertEquals(Color.Black, resolveAdaptiveContrastColor(Color.Black, aboveTenState))

    // Under 10% perceived brightness (0.002f -> ~7.7%)
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.002f)
    val belowTenState = readAdaptiveContrastState(context, config)
    assertEquals(1.0f, belowTenState.dimLiftFactor, 0.001f)
    assertEquals(Color.White, resolveAdaptiveContrastColor(Color.Black, belowTenState))
  }

  @Test
  fun `adaptive contrast shifts to brightest white for night light and extra dim`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val config = Configuration(context.resources.configuration).apply {
      uiMode = Configuration.UI_MODE_NIGHT_NO
    }
    Settings.System.putFloat(context.contentResolver, "screen_brightness_float", 0.5f)
    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 1)

    val nightLightState = readAdaptiveContrastState(context, config)
    assertTrue(nightLightState.isDimOrBedtime)
    assertEquals(1.0f, nightLightState.dimLiftFactor, 0.001f)
    assertEquals(Color.White, resolveAdaptiveContrastColor(Color(0xFF202020), nightLightState))

    Settings.Secure.putInt(context.contentResolver, "night_display_activated", 0)
    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", 1)
    val extraDimState = readAdaptiveContrastState(context, config)
    assertTrue(extraDimState.isDimOrBedtime)
    assertEquals(1.0f, extraDimState.dimLiftFactor, 0.001f)
    assertEquals(Color.White, resolveAdaptiveContrastColor(Color(0xFF101010), extraDimState))
  }

  @Test
  fun `clock palette flips contrast for light card colors and supports dark translucent`() {
    val normalContrast = AdaptiveContrastState()
    val redPalette = resolveClockPalette(
      clockDarkTranslucent = false,
      clockWidgetColorArgb = null,
      labelFontColorArgb = null,
      adaptiveContrast = normalContrast,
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
    )
    assertEquals(Color(0x9207111C), translucentPalette.cardBackground)
    assertEquals(Color(0x9607111C), translucentPalette.openTextForeground)
  }

  @Test
  fun `clock styles omit legacy styles and weather defaults to fahrenheit`() {
    assertTrue(LauncherPreferences().useFahrenheit)
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.LEGACY_GHOST_BLOCK))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.LEGACY_EDITORIAL_CARD))
    assertFalse(ClockStyleId.allIds.contains(ClockStyleId.LEGACY_SPLIT_CAPSULE))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.ANALOG_FORECAST_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.DIGITAL_FORECAST_CARD))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.BOLD_NUMERIC_DAY))
    assertTrue(ClockStyleId.allIds.contains(ClockStyleId.CHRONO_MONO))
  }
}
