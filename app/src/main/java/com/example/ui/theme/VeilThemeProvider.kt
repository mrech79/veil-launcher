package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import com.example.model.ClockWidgetDefaults
import com.example.model.EdgePanelDefaults
import com.example.model.FolderPopupDefaults
import com.example.model.LauncherPreferences
import kotlin.math.abs

/**
 * Root CompositionLocal exposing the resolved active [VeilThemeSpec].
 */
val LocalVeilTheme = compositionLocalOf<VeilThemeSpec> { VeilThemePresets.defaultTheme }

/**
 * Pure resolver computing the effective [VeilSurfaceSpec] for a given surface tier and optional
 * component key, layering:
 * 1. Base tier tokens from [theme.surfaceTiers]
 * 2. Optional [VeilComponentOverride] from [theme.componentOverrides] when
 *    `inheritMasterTheme == false` or any override field is non-null
 * 3. Safe Adaptive Night Contrast / wallpaper-luminance legibility boosts
 */
fun resolveEffectiveSurfaceSpec(
    theme: VeilThemeSpec,
    tier: VeilSurfaceTier,
    componentKey: String? = null,
    wallpaperLuminance: Float = 0.25f,
    isAdaptiveNightActive: Boolean = false,
): VeilSurfaceSpec {
    val base = theme.surfaceTiers[tier]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(tier)

    val override = componentKey?.let { theme.componentOverrides[it] }
    val overridden = if (override != null && (!override.inheritMasterTheme || override.hasAnyOverride)) {
        base.copy(
            opacity = override.opacity?.coerceIn(0f, 1f) ?: base.opacity,
            blurRadiusDp = override.blurRadiusDp?.coerceIn(0f, 48f) ?: base.blurRadiusDp,
            borderHighlightAlpha = override.borderHighlightAlpha?.coerceIn(0f, 1f)
                ?: base.borderHighlightAlpha,
        )
    } else {
        base
    }

    val luma = wallpaperLuminance.coerceIn(0f, 1f)
    val boost = theme.adaptiveLuminanceBoost.coerceIn(0f, 0.50f)

    var effectiveOpacity = overridden.opacity
    var effectiveBorderHighlight = overridden.borderHighlightAlpha
    var effectiveBorderShadow = overridden.borderShadowAlpha
    var effectiveShadow = overridden.shadowAlpha
    var effectiveTint = overridden.tintStrength

    if (isAdaptiveNightActive) {
        // Low-brightness / Bedtime Adaptive Night Contrast: raise glass backing & rim separation
        // so foreground text and icons never wash out on dim OLED panels.
        val nightOpacityLift = maxOf(0.08f, boost * 0.85f)
        val nightBorderLift = maxOf(0.06f, boost * 0.55f)
        effectiveOpacity += nightOpacityLift
        effectiveBorderHighlight += nightBorderLift
        effectiveShadow += 0.06f
    } else if (luma >= 0.65f) {
        // Bright daylight wallpaper: slightly reinforce backing and dark edge contrast.
        val brightFactor = ((luma - 0.65f) / 0.35f).coerceIn(0f, 1f)
        effectiveOpacity += boost * 0.60f * brightFactor
        effectiveBorderShadow += 0.10f * brightFactor
        effectiveBorderHighlight += 0.06f * brightFactor
    } else if (luma <= 0.12f) {
        // Very dark backdrop: softly lift specular rim so edges remain tactile.
        val darkFactor = ((0.12f - luma) / 0.12f).coerceIn(0f, 1f)
        effectiveBorderHighlight += boost * 0.35f * darkFactor
    }

    if (theme.glassMode == VeilGlassMode.AMBIENT) {
        val lumaTintDelta = (luma - 0.5f) * 0.08f
        effectiveTint += lumaTintDelta
    }

    return overridden.copy(
        opacity = effectiveOpacity.coerceIn(0f, 0.96f),
        blurRadiusDp = overridden.blurRadiusDp.coerceIn(0f, 48f),
        tintStrength = effectiveTint.coerceIn(0f, 1f),
        borderWidthDp = overridden.borderWidthDp.coerceIn(0f, 4f),
        borderHighlightAlpha = effectiveBorderHighlight.coerceIn(0f, 1f),
        borderShadowAlpha = effectiveBorderShadow.coerceIn(0f, 1f),
        shadowAlpha = effectiveShadow.coerceIn(0f, 1f),
    )
}

/**
 * Maps legacy per-component transparency fields from [LauncherPreferences] cleanly into
 * [VeilComponentOverride] entries without deleting or mutating existing preference fields.
 * Explicit entries in [LauncherPreferences.activeThemeOverrides] always take precedence.
 */
fun mapLegacyTransparencyToComponentOverrides(
    preferences: LauncherPreferences,
): Map<String, VeilComponentOverride> {
    val merged = LinkedHashMap<String, VeilComponentOverride>()

    if (abs(preferences.folderPopupOpacity - FolderPopupDefaults.DEFAULT_OPACITY) > 0.005f) {
        merged[VeilComponentKeys.FOLDERS] = VeilComponentOverride(
            opacity = preferences.folderPopupOpacity.coerceIn(
                FolderPopupDefaults.MIN_OPACITY,
                FolderPopupDefaults.MAX_OPACITY,
            ),
            inheritMasterTheme = false,
        )
    }
    if (abs(preferences.clockGlassOpacity - ClockWidgetDefaults.DEFAULT_GLASS_OPACITY) > 0.005f) {
        merged[VeilComponentKeys.CLOCK_WIDGETS] = VeilComponentOverride(
            opacity = preferences.clockGlassOpacity.coerceIn(
                ClockWidgetDefaults.MIN_GLASS_OPACITY,
                ClockWidgetDefaults.MAX_GLASS_OPACITY,
            ),
            inheritMasterTheme = false,
        )
    }
    if (abs(preferences.edgePanelHandleOpacity - EdgePanelDefaults.DEFAULT_HANDLE_OPACITY) > 0.005f) {
        merged[VeilComponentKeys.EDGE_DRAWER] = VeilComponentOverride(
            opacity = preferences.edgePanelHandleOpacity.coerceIn(0f, 1f),
            inheritMasterTheme = false,
        )
    }

    preferences.activeThemeOverrides.forEach { (key, override) ->
        merged[key] = override
    }
    return merged
}

/**
 * Resolves the active [VeilThemeSpec] for root [LocalVeilTheme] provisioning from persisted
 * preferences and live wallpaper/adaptive state.
 */
fun resolveActiveVeilTheme(
    preferences: LauncherPreferences,
    wallpaperLuminance: Float = 0.25f,
    wallpaperAccentArgb: Long? = null,
): VeilThemeSpec {
    val base = VeilThemePresets.findById(
        themeId = preferences.activeThemeId,
        customThemes = preferences.customThemes,
    )
    val synced = VeilThemePresets.applyLiveWallpaperSync(
        base = base,
        wallpaperLuminance = wallpaperLuminance,
        wallpaperAccentArgb = wallpaperAccentArgb,
        masterAccentArgb = if (!preferences.dynamicWallpaperAccent) {
            preferences.masterAccentColorArgb
        } else {
            null
        },
    )
    val mergedOverrides = LinkedHashMap<String, VeilComponentOverride>().apply {
        putAll(base.componentOverrides)
        putAll(mapLegacyTransparencyToComponentOverrides(preferences))
    }
    return synced.copy(componentOverrides = mergedOverrides)
}
