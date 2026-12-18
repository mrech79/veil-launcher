package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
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
 * Layers optional [VeilMasterThemeEdits] cleanly onto a resolved [VeilThemeSpec] without mutating
 * built-in preset definitions.
 */
fun applyMasterThemeEdits(
    base: VeilThemeSpec,
    edits: VeilMasterThemeEdits?,
): VeilThemeSpec {
    if (edits == null || !edits.hasAnyEdit) return base

    var spec = base

    edits.primaryAccentArgb?.let { accentArgb ->
        val accentColor = Color(accentArgb.toInt()).copy(alpha = 1f)
        val secondaryArgb = lerp(accentColor, Color.White, 0.35f).toArgb().toLong() and 0xFFFFFFFFL
        val updatedSurfaceBase = if (spec.glassMode == VeilGlassMode.TINTED) {
            lerp(Color(spec.surfaceBaseArgb.toInt()), accentColor, 0.22f).toArgb().toLong() and 0xFFFFFFFFL
        } else {
            spec.surfaceBaseArgb
        }
        spec = spec.copy(
            primaryAccentArgb = accentArgb,
            secondaryAccentArgb = secondaryArgb,
            surfaceBaseArgb = updatedSurfaceBase,
        )
    }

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

    edits.surfaceOpacity?.let { targetElevatedOpacity ->
        val clampedTarget = targetElevatedOpacity.coerceIn(0.10f, 0.90f)
        val currentElevated = spec.surfaceTiers[VeilSurfaceTier.ELEVATED]?.opacity ?: 0.42f
        val delta = clampedTarget - currentElevated
        val adjustedTiers = spec.surfaceTiers.mapValues { (tier, tierSpec) ->
            val nextOpacity = when (tier) {
                VeilSurfaceTier.SUBTLE -> (tierSpec.opacity + delta * 0.85f).coerceIn(0.06f, 0.84f)
                VeilSurfaceTier.ELEVATED -> clampedTarget
                VeilSurfaceTier.OVERLAY -> (tierSpec.opacity + delta * 0.90f).coerceIn(0.18f, 0.95f)
            }
            tierSpec.copy(opacity = nextOpacity)
        }
        spec = spec.copy(surfaceTiers = adjustedTiers)
    }

    edits.blurIntensityDp?.let { targetOverlayBlur ->
        val clampedOverlay = targetOverlayBlur.coerceIn(0f, 28f)
        val adjustedTiers = spec.surfaceTiers.mapValues { (tier, tierSpec) ->
            val nextBlur = when (tier) {
                VeilSurfaceTier.SUBTLE -> (clampedOverlay * 0.50f).coerceIn(0f, 14f)
                VeilSurfaceTier.ELEVATED -> (clampedOverlay * 0.78f).coerceIn(0f, 22f)
                VeilSurfaceTier.OVERLAY -> clampedOverlay
            }
            tierSpec.copy(blurRadiusDp = nextBlur)
        }
        spec = spec.copy(surfaceTiers = adjustedTiers)
    }

    edits.cornerRoundingDp?.let { targetMediumCorner ->
        val clampedMedium = targetMediumCorner.coerceIn(4f, 32f)
        spec = spec.copy(
            shape = spec.shape.copy(
                smallCornerDp = (clampedMedium * 0.66f).coerceIn(2f, 22f),
                mediumCornerDp = clampedMedium,
                largeCornerDp = (clampedMedium * 1.42f).coerceIn(8f, 40f),
            ),
        )
    }

    edits.widgetsInheritTheme?.let { inherit ->
        spec = spec.copy(widgetsInheritTheme = inherit)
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
        masterAccentArgb = if (!preferences.dynamicWallpaperAccent) {
            preferences.masterAccentColorArgb
        } else {
            null
        },
    )
    val customized = applyMasterThemeEdits(
        base = synced,
        edits = preferences.activeThemeMasterEdits,
    )
    val mergedOverrides = LinkedHashMap<String, VeilComponentOverride>().apply {
        putAll(base.componentOverrides)
        putAll(mapLegacyTransparencyToComponentOverrides(preferences))
    }
    return customized.copy(componentOverrides = mergedOverrides)
}
