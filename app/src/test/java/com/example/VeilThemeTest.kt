package com.example

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.model.FolderIconKey
import com.example.model.FolderPopupDefaults
import com.example.model.FolderPopupLayout
import com.example.model.LauncherPreferences
import com.example.model.SurfaceStyleId
import com.example.model.WidgetAppearanceMode
import com.example.ui.components.filledFolderIconForKey
import com.example.ui.components.folderIconForKey
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilGlassMode
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilPopupBase
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemePresetIds
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.mapLegacyTransparencyToComponentOverrides
import com.example.ui.theme.resolveActiveVeilTheme
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import com.example.ui.theme.resolveSafeBlurRadiusDp
import com.example.ui.theme.resolveSurfacePalette
import com.example.ui.theme.resolveUnifiedObsidianSurfacePalette
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import com.example.ui.theme.resolveVeilSurfaceVisuals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VeilThemeTest {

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
  fun `locked defaults force tile popup layout active home media player and synced edge bar opacity`() = runBlocking<Unit> {
    assertEquals(FolderPopupLayout.TILE, FolderPopupDefaults.DEFAULT_LAYOUT)
    assertEquals(FolderPopupLayout.TILE, LauncherPreferences().folderPopupLayout)
    assertTrue(LauncherPreferences().showMusicPlayerOnHome)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LauncherPreferencesRepository(context)
    assertTrue(
      repo.importBackupJson(
        """{"folderPopupLayout":"list","showMusicPlayerOnHome":false,"edgePanelHandleOpacity":0.9}""",
      ),
    )
    repo.setFolderPopupOpacity(0.37f)

    val loaded = repo.preferencesFlow.first()
    assertEquals(FolderPopupLayout.TILE, loaded.folderPopupLayout)
    assertTrue(loaded.showMusicPlayerOnHome)
    assertEquals(0.37f, loaded.folderPopupOpacity, 0.001f)
    assertEquals(0.37f, loaded.edgePanelHandleOpacity, 0.001f)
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

    val baseline = resolveEffectiveSurfaceSpec(
      theme = baseTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.ALL_APPS,
      wallpaperLuminance = 0.30f,
      isAdaptiveNightActive = false,
    )
    assertEquals(VeilThemePresets.Frosted.surfaceTiers.getValue(VeilSurfaceTier.ELEVATED).opacity, baseline.opacity, 0.001f)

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
  fun `edge bar and edge bar pop out inherit global theme tokens master edits adaptive night contrast and overrides`() {
    val runtimeDefaultPrefs = LauncherPreferences(
      activeThemeId = VeilThemePresetIds.FROSTED,
      edgePanelHandleOpacity = FolderPopupDefaults.DEFAULT_OPACITY,
    )
    val legacyMapped = mapLegacyTransparencyToComponentOverrides(runtimeDefaultPrefs)
    assertNull(
      "Runtime default edgePanelHandleOpacity (0.75f) must not inject an isolated EDGE_DRAWER override",
      legacyMapped[VeilComponentKeys.EDGE_DRAWER],
    )

    val frostedTheme = resolveActiveVeilTheme(
      preferences = runtimeDefaultPrefs.copy(activeThemeId = VeilThemePresetIds.FROSTED),
      wallpaperLuminance = 0.28f,
    )
    val clearTheme = resolveActiveVeilTheme(
      preferences = runtimeDefaultPrefs.copy(activeThemeId = VeilThemePresetIds.CLEAR),
      wallpaperLuminance = 0.28f,
    )
    val smokedTheme = resolveActiveVeilTheme(
      preferences = runtimeDefaultPrefs.copy(activeThemeId = VeilThemePresetIds.SMOKED),
      wallpaperLuminance = 0.28f,
    )

    val handleFrosted = resolveVeilSurfaceVisuals(
      theme = frostedTheme,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val handleClear = resolveVeilSurfaceVisuals(
      theme = clearTheme,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val handleSmoked = resolveVeilSurfaceVisuals(
      theme = smokedTheme,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    assertTrue(handleClear.spec.opacity < handleFrosted.spec.opacity)
    assertTrue(handleSmoked.spec.opacity > handleFrosted.spec.opacity)

    val popOutFrosted = resolveVeilSurfaceVisuals(
      theme = frostedTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val popOutClear = resolveVeilSurfaceVisuals(
      theme = clearTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val popOutSmoked = resolveVeilSurfaceVisuals(
      theme = smokedTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    assertTrue(popOutClear.spec.opacity < popOutFrosted.spec.opacity)
    assertTrue(popOutSmoked.spec.opacity > popOutFrosted.spec.opacity)
    assertTrue(popOutClear.safeBlurRadiusDp < popOutFrosted.safeBlurRadiusDp)

    val masterEditedTheme = resolveActiveVeilTheme(
      preferences = runtimeDefaultPrefs.copy(
        activeThemeId = VeilThemePresetIds.FROSTED,
        activeThemeMasterEdits = VeilMasterThemeEdits(
          primaryAccentArgb = 0xFF00E5FFL,
          polarity = VeilThemePolarity.LIGHT,
          surfaceOpacity = 0.62f,
          blurIntensityDp = 20f,
          cornerRoundingDp = 30f,
        ),
      ),
      wallpaperLuminance = 0.28f,
    )
    assertEquals(0xFF00E5FFL, masterEditedTheme.primaryAccentArgb)
    assertEquals(30f, masterEditedTheme.shape.largeCornerDp, 0.01f)
    val editedPopOut = resolveVeilSurfaceVisuals(
      theme = masterEditedTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val editedHandle = resolveVeilSurfaceVisuals(
      theme = masterEditedTheme,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    assertTrue(editedPopOut.spec.opacity > popOutFrosted.spec.opacity)
    assertEquals(20f, editedPopOut.spec.blurRadiusDp, 0.01f)
    assertTrue(editedHandle.spec.opacity > handleFrosted.spec.opacity)

    val nightHandle = resolveVeilSurfaceVisuals(
      theme = clearTheme,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.85f,
      isAdaptiveNightActive = true,
    )
    val nightPopOut = resolveVeilSurfaceVisuals(
      theme = clearTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.85f,
      isAdaptiveNightActive = true,
    )
    assertTrue(nightHandle.spec.opacity > handleClear.spec.opacity)
    assertTrue(nightPopOut.spec.opacity > popOutClear.spec.opacity)
    assertTrue(nightPopOut.spec.borderHighlightAlpha > popOutClear.spec.borderHighlightAlpha)
    assertTrue(nightPopOut.effectiveContentColor.luminance() > 0.7f)

    val explicitOverrideTheme = resolveActiveVeilTheme(
      preferences = runtimeDefaultPrefs.copy(
        activeThemeId = VeilThemePresetIds.CLEAR,
        activeThemeOverrides = mapOf(
          VeilComponentKeys.EDGE_DRAWER to VeilComponentOverride(
            opacity = 0.82f,
            blurRadiusDp = 18f,
            inheritMasterTheme = false,
          ),
        ),
      ),
      wallpaperLuminance = 0.28f,
    )
    val overriddenHandle = resolveVeilSurfaceVisuals(
      theme = explicitOverrideTheme,
      tier = VeilSurfaceTier.SUBTLE,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    val overriddenPopOut = resolveVeilSurfaceVisuals(
      theme = explicitOverrideTheme,
      tier = VeilSurfaceTier.ELEVATED,
      componentKey = VeilComponentKeys.EDGE_DRAWER,
      wallpaperLuminance = 0.28f,
    )
    assertEquals(0.82f, overriddenHandle.spec.opacity, 0.005f)
    assertEquals(0.82f, overriddenPopOut.spec.opacity, 0.005f)
    assertEquals(18f, overriddenPopOut.spec.blurRadiusDp, 0.01f)
  }
}
