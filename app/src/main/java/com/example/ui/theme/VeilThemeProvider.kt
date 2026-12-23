package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.model.FolderPopupDefaults
import com.example.model.LauncherPreferences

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
        // Bright daylight wallpaper: slightly reinforce backing and dark edge contrast
        // while respecting an explicit 0% clear glass global opacity.
        val brightFactor = ((luma - 0.65f) / 0.35f).coerceIn(0f, 1f)
        if (overridden.opacity > 0.01f) {
            effectiveOpacity += boost * 0.60f * brightFactor
        }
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
        opacity = effectiveOpacity.coerceIn(0f, 1f),
        blurRadiusDp = overridden.blurRadiusDp.coerceIn(0f, 48f),
        tintStrength = effectiveTint.coerceIn(0f, 1f),
        borderWidthDp = overridden.borderWidthDp.coerceIn(0f, 4f),
        borderHighlightAlpha = effectiveBorderHighlight.coerceIn(0f, 1f),
        borderShadowAlpha = effectiveBorderShadow.coerceIn(0f, 1f),
        shadowAlpha = effectiveShadow.coerceIn(0f, 1f),
    )
}

/**
 * Applies a single unified global surface opacity (0f..1f) uniformly across all
 * [VeilSurfaceTier] tiers so every glass surface (Edge Bar, Edge Panel, Folders, All Apps,
 * Radial Fan, Health Pill, Quick Reply, Glass Widgets, and Sheets/Dialogs) responds together
 * while preserving subtle depth separation between SUBTLE, ELEVATED, and OVERLAY tiers.
 */
fun applyGlobalSurfaceOpacity(
    base: VeilThemeSpec,
    globalOpacity: Float,
): VeilThemeSpec {
    val target = globalOpacity.coerceIn(
        FolderPopupDefaults.MIN_OPACITY,
        FolderPopupDefaults.MAX_OPACITY,
    )
    val unifiedTiers = base.surfaceTiers.mapValues { (tier, spec) ->
        val tierOpacity = when (tier) {
            VeilSurfaceTier.SUBTLE -> (target * (0.72f + 0.28f * target)).coerceIn(0f, 1f)
            VeilSurfaceTier.ELEVATED -> target
            VeilSurfaceTier.OVERLAY -> (target + (1f - target) * 0.18f * target).coerceIn(0f, 1f)
        }
        val blurRadius = if (tierOpacity <= 0.02f) 0f else spec.blurRadiusDp
        val borderHighlight = (spec.borderHighlightAlpha * (0.35f + 0.65f * target)).coerceIn(0f, 1f)
        spec.copy(
            opacity = tierOpacity,
            blurRadiusDp = blurRadius,
            borderHighlightAlpha = borderHighlight,
        )
    }
    return base.copy(
        surfaceTiers = unifiedTiers,
        componentOverrides = emptyMap(),
    )
}

/**
 * Layers optional [VeilMasterThemeEdits] cleanly onto a resolved [VeilThemeSpec] without mutating
 * built-in preset definitions.
 */
fun applyMasterThemeEdits(
    base: VeilThemeSpec,
    edits: VeilMasterThemeEdits?,
): VeilThemeSpec {
    if (edits == null || !edits.hasAnyEdit) return base

    var spec = base

    edits.polarity?.let { polarity ->
        val accentColor = Color(spec.primaryAccentArgb.toInt()).copy(alpha = 1f)
        spec = when (polarity) {
            VeilThemePolarity.LIGHT -> spec.copy(
                polarity = VeilThemePolarity.LIGHT,
                surfaceBaseArgb = lerp(Color(0xFFEBF2FA), accentColor, 0.12f).toArgb().toLong() and 0xFFFFFFFFL,
                onSurfaceArgb = 0xFF111926L,
                onSurfaceMutedArgb = 0xFF425066L,
            )
            VeilThemePolarity.DARK -> spec.copy(
                polarity = VeilThemePolarity.DARK,
                surfaceBaseArgb = lerp(Color(0xFF0E1420), accentColor, 0.08f).toArgb().toLong() and 0xFFFFFFFFL,
                onSurfaceArgb = 0xFFF4F7FCL,
                onSurfaceMutedArgb = 0xFFB2C0D4L,
            )
            VeilThemePolarity.AUTO -> spec.copy(polarity = VeilThemePolarity.AUTO)
        }
    }

    edits.hapticsEnabled?.let { haptics ->
        spec = spec.copy(motion = spec.motion.copy(hapticsEnabled = haptics))
    }

    return spec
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
    )
    val customized = applyMasterThemeEdits(
        base = synced,
        edits = preferences.activeThemeMasterEdits,
    )
    return applyGlobalSurfaceOpacity(
        base = customized,
        globalOpacity = preferences.folderPopupOpacity,
    )
}
