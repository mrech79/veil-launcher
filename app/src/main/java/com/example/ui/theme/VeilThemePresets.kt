package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

object VeilThemePresetIds {
    const val FROSTED = "frosted"
    const val CLEAR = "clear"
    const val TINTED = "tinted"
    const val LIQUID = "liquid"
    const val SMOKED = "smoked"
    const val AMBIENT = "ambient"

    val allBuiltInIds: Set<String> = setOf(
        FROSTED,
        CLEAR,
        TINTED,
        LIQUID,
        SMOKED,
        AMBIENT,
    )
}

/**
 * Six built-in Master Theme presets for Veil Launcher, calibrated for both light and dark
 * wallpaper legibility and optical glass depth.
 */
object VeilThemePresets {

    val Frosted: VeilThemeSpec = VeilThemeSpec(
        id = VeilThemePresetIds.FROSTED,
        name = "Frosted Glass",
        description = "Balanced translucent blur with crisp specular borders and soft ambient depth.",
        isBuiltIn = true,
        polarity = VeilThemePolarity.AUTO,
        primaryAccentArgb = 0xFF7FD8FFL,
        secondaryAccentArgb = 0xFFAEC8E8L,
        surfaceBaseArgb = 0xFF131A26L,
        onSurfaceArgb = 0xFFF3F6FBL,
        onSurfaceMutedArgb = 0xFFB8C4D8L,
        notificationBeadArgb = 0xFFFF8A3DL,
        glassMode = VeilGlassMode.FROSTED,
        specularStrength = 0.62f,
        noiseGrainAlpha = 0.035f,
        adaptiveLuminanceBoost = 0.16f,
        surfaceTiers = mapOf(
            VeilSurfaceTier.SUBTLE to VeilSurfaceSpec(
                opacity = 0.24f,
                blurRadiusDp = 14f,
                tintStrength = 0.12f,
                borderWidthDp = 0.85f,
                borderHighlightAlpha = 0.30f,
                borderShadowAlpha = 0.16f,
                shadowAlpha = 0.18f,
            ),
            VeilSurfaceTier.ELEVATED to VeilSurfaceSpec(
                opacity = 0.42f,
                blurRadiusDp = 22f,
                tintStrength = 0.16f,
                borderWidthDp = 1.0f,
                borderHighlightAlpha = 0.38f,
                borderShadowAlpha = 0.22f,
                shadowAlpha = 0.28f,
            ),
            VeilSurfaceTier.OVERLAY to VeilSurfaceSpec(
                opacity = 0.62f,
                blurRadiusDp = 28f,
                tintStrength = 0.18f,
                borderWidthDp = 1.1f,
                borderHighlightAlpha = 0.44f,
                borderShadowAlpha = 0.28f,
                shadowAlpha = 0.36f,
            ),
        ),
        shape = VeilShapeSpec(
            smallCornerDp = 12f,
            mediumCornerDp = 18f,
            largeCornerDp = 26f,
            pillCornerDp = 999f,
            domeCurvature = 0.62f,
        ),
        motion = VeilMotionSpec(
            snappy = VeilSpringSpec(dampingRatio = 0.78f, stiffness = 620f),
            fluid = VeilSpringSpec(dampingRatio = 0.84f, stiffness = 360f),
            settle = VeilSpringSpec(dampingRatio = 0.90f, stiffness = 240f),
            pressScale = 0.96f,
            hapticsEnabled = true,
        ),
        widgetsInheritTheme = true,
    )

    val Clear: VeilThemeSpec = VeilThemeSpec(
        id = VeilThemePresetIds.CLEAR,
        name = "Clear Glass",
        description = "High transparency with optical rim highlights and luminous light caustics.",
        isBuiltIn = true,
        polarity = VeilThemePolarity.AUTO,
        primaryAccentArgb = 0xFFB8E8FFL,
        secondaryAccentArgb = 0xFFD6E6F8L,
        surfaceBaseArgb = 0xFF182232L,
        onSurfaceArgb = 0xFFFAFCFFL,
        onSurfaceMutedArgb = 0xFFC8D6E8L,
        notificationBeadArgb = 0xFFFF9147L,
        glassMode = VeilGlassMode.CLEAR,
        specularStrength = 0.84f,
        noiseGrainAlpha = 0.015f,
        adaptiveLuminanceBoost = 0.22f,
        surfaceTiers = mapOf(
            VeilSurfaceTier.SUBTLE to VeilSurfaceSpec(
                opacity = 0.12f,
                blurRadiusDp = 8f,
                tintStrength = 0.06f,
                borderWidthDp = 1.0f,
                borderHighlightAlpha = 0.48f,
                borderShadowAlpha = 0.20f,
                shadowAlpha = 0.16f,
            ),
            VeilSurfaceTier.ELEVATED to VeilSurfaceSpec(
                opacity = 0.22f,
                blurRadiusDp = 14f,
                tintStrength = 0.08f,
                borderWidthDp = 1.15f,
                borderHighlightAlpha = 0.56f,
                borderShadowAlpha = 0.24f,
                shadowAlpha = 0.24f,
            ),
            VeilSurfaceTier.OVERLAY to VeilSurfaceSpec(
                opacity = 0.40f,
                blurRadiusDp = 20f,
                tintStrength = 0.10f,
                borderWidthDp = 1.25f,
                borderHighlightAlpha = 0.62f,
                borderShadowAlpha = 0.30f,
                shadowAlpha = 0.32f,
            ),
        ),
        shape = VeilShapeSpec(
            smallCornerDp = 14f,
            mediumCornerDp = 20f,
            largeCornerDp = 28f,
            pillCornerDp = 999f,
            domeCurvature = 0.72f,
        ),
        motion = VeilMotionSpec(
            snappy = VeilSpringSpec(dampingRatio = 0.80f, stiffness = 660f),
            fluid = VeilSpringSpec(dampingRatio = 0.85f, stiffness = 390f),
            settle = VeilSpringSpec(dampingRatio = 0.92f, stiffness = 260f),
            pressScale = 0.965f,
            hapticsEnabled = true,
        ),
        widgetsInheritTheme = true,
    )

    val Tinted: VeilThemeSpec = VeilThemeSpec(
        id = VeilThemePresetIds.TINTED,
        name = "Tinted Glass",
        description = "Subtle color-washed glass driven by your active accent hue.",
        isBuiltIn = true,
        polarity = VeilThemePolarity.AUTO,
        primaryAccentArgb = 0xFF63D2FFL,
        secondaryAccentArgb = 0xFF9AC2F5L,
        surfaceBaseArgb = 0xFF142136L,
        onSurfaceArgb = 0xFFF2F7FFL,
        onSurfaceMutedArgb = 0xFFB5CBE6L,
        notificationBeadArgb = 0xFFFF8838L,
        glassMode = VeilGlassMode.TINTED,
        specularStrength = 0.66f,
        noiseGrainAlpha = 0.03f,
        adaptiveLuminanceBoost = 0.18f,
        surfaceTiers = mapOf(
            VeilSurfaceTier.SUBTLE to VeilSurfaceSpec(
                opacity = 0.28f,
                blurRadiusDp = 16f,
                tintStrength = 0.32f,
                borderWidthDp = 0.95f,
                borderHighlightAlpha = 0.36f,
                borderShadowAlpha = 0.18f,
                shadowAlpha = 0.20f,
            ),
            VeilSurfaceTier.ELEVATED to VeilSurfaceSpec(
                opacity = 0.46f,
                blurRadiusDp = 24f,
                tintStrength = 0.38f,
                borderWidthDp = 1.05f,
                borderHighlightAlpha = 0.44f,
                borderShadowAlpha = 0.24f,
                shadowAlpha = 0.28f,
            ),
            VeilSurfaceTier.OVERLAY to VeilSurfaceSpec(
                opacity = 0.66f,
                blurRadiusDp = 30f,
                tintStrength = 0.42f,
                borderWidthDp = 1.15f,
                borderHighlightAlpha = 0.50f,
                borderShadowAlpha = 0.28f,
                shadowAlpha = 0.36f,
            ),
        ),
        shape = VeilShapeSpec(
            smallCornerDp = 12f,
            mediumCornerDp = 18f,
            largeCornerDp = 26f,
            pillCornerDp = 999f,
            domeCurvature = 0.64f,
        ),
        motion = VeilMotionSpec(
            snappy = VeilSpringSpec(dampingRatio = 0.78f, stiffness = 600f),
            fluid = VeilSpringSpec(dampingRatio = 0.84f, stiffness = 350f),
            settle = VeilSpringSpec(dampingRatio = 0.90f, stiffness = 240f),
            pressScale = 0.96f,
            hapticsEnabled = true,
        ),
        widgetsInheritTheme = true,
    )

    val Liquid: VeilThemeSpec = VeilThemeSpec(
        id = VeilThemePresetIds.LIQUID,
        name = "Liquid Glass",
        description = "High specular sheen, sculpted organic curvature, and fluid spring motion.",
        isBuiltIn = true,
        polarity = VeilThemePolarity.AUTO,
        primaryAccentArgb = 0xFF8CE2FFL,
        secondaryAccentArgb = 0xFFC4DAFFL,
        surfaceBaseArgb = 0xFF152030L,
        onSurfaceArgb = 0xFFF7FAFFL,
        onSurfaceMutedArgb = 0xFFC0D0E4L,
        notificationBeadArgb = 0xFFFF8F42L,
        glassMode = VeilGlassMode.LIQUID,
        specularStrength = 0.92f,
        noiseGrainAlpha = 0.02f,
        adaptiveLuminanceBoost = 0.20f,
        surfaceTiers = mapOf(
            VeilSurfaceTier.SUBTLE to VeilSurfaceSpec(
                opacity = 0.18f,
                blurRadiusDp = 18f,
                tintStrength = 0.14f,
                borderWidthDp = 1.15f,
                borderHighlightAlpha = 0.58f,
                borderShadowAlpha = 0.22f,
                shadowAlpha = 0.20f,
            ),
            VeilSurfaceTier.ELEVATED to VeilSurfaceSpec(
                opacity = 0.32f,
                blurRadiusDp = 26f,
                tintStrength = 0.18f,
                borderWidthDp = 1.25f,
                borderHighlightAlpha = 0.66f,
                borderShadowAlpha = 0.26f,
                shadowAlpha = 0.28f,
            ),
            VeilSurfaceTier.OVERLAY to VeilSurfaceSpec(
                opacity = 0.52f,
                blurRadiusDp = 34f,
                tintStrength = 0.20f,
                borderWidthDp = 1.35f,
                borderHighlightAlpha = 0.72f,
                borderShadowAlpha = 0.30f,
                shadowAlpha = 0.36f,
            ),
        ),
        shape = VeilShapeSpec(
            smallCornerDp = 16f,
            mediumCornerDp = 24f,
            largeCornerDp = 32f,
            pillCornerDp = 999f,
            domeCurvature = 0.82f,
        ),
        motion = VeilMotionSpec(
            snappy = VeilSpringSpec(dampingRatio = 0.70f, stiffness = 540f),
            fluid = VeilSpringSpec(dampingRatio = 0.74f, stiffness = 290f),
            settle = VeilSpringSpec(dampingRatio = 0.82f, stiffness = 200f),
            pressScale = 0.945f,
            hapticsEnabled = true,
        ),
        widgetsInheritTheme = true,
    )

    val Smoked: VeilThemeSpec = VeilThemeSpec(
        id = VeilThemePresetIds.SMOKED,
        name = "Smoked Obsidian",
        description = "Deep charcoal translucent glass with refined rim glints tuned for OLED and night use.",
        isBuiltIn = true,
        polarity = VeilThemePolarity.DARK,
        primaryAccentArgb = 0xFFE2B878L,
        secondaryAccentArgb = 0xFF9FB0C8L,
        surfaceBaseArgb = 0xFF0A0D13L,
        onSurfaceArgb = 0xFFF4F5F8L,
        onSurfaceMutedArgb = 0xFFA7B0C0L,
        notificationBeadArgb = 0xFFFF8636L,
        glassMode = VeilGlassMode.SMOKED,
        specularStrength = 0.54f,
        noiseGrainAlpha = 0.04f,
        adaptiveLuminanceBoost = 0.12f,
        surfaceTiers = mapOf(
            VeilSurfaceTier.SUBTLE to VeilSurfaceSpec(
                opacity = 0.42f,
                blurRadiusDp = 16f,
                tintStrength = 0.10f,
                borderWidthDp = 0.85f,
                borderHighlightAlpha = 0.24f,
                borderShadowAlpha = 0.38f,
                shadowAlpha = 0.34f,
            ),
            VeilSurfaceTier.ELEVATED to VeilSurfaceSpec(
                opacity = 0.64f,
                blurRadiusDp = 24f,
                tintStrength = 0.12f,
                borderWidthDp = 1.0f,
                borderHighlightAlpha = 0.30f,
                borderShadowAlpha = 0.44f,
                shadowAlpha = 0.44f,
            ),
            VeilSurfaceTier.OVERLAY to VeilSurfaceSpec(
                opacity = 0.80f,
                blurRadiusDp = 30f,
                tintStrength = 0.14f,
                borderWidthDp = 1.1f,
                borderHighlightAlpha = 0.36f,
                borderShadowAlpha = 0.50f,
                shadowAlpha = 0.54f,
            ),
        ),
        shape = VeilShapeSpec(
            smallCornerDp = 10f,
            mediumCornerDp = 16f,
            largeCornerDp = 24f,
            pillCornerDp = 999f,
            domeCurvature = 0.58f,
        ),
        motion = VeilMotionSpec(
            snappy = VeilSpringSpec(dampingRatio = 0.84f, stiffness = 650f),
            fluid = VeilSpringSpec(dampingRatio = 0.88f, stiffness = 380f),
            settle = VeilSpringSpec(dampingRatio = 0.94f, stiffness = 270f),
            pressScale = 0.965f,
            hapticsEnabled = true,
        ),
        widgetsInheritTheme = true,
    )

    val Ambient: VeilThemeSpec = VeilThemeSpec(
        id = VeilThemePresetIds.AMBIENT,
        name = "Ambient Wallpaper Sync",
        description = "Dynamically harmonizes glass warmth, opacity, and rim tone with your live wallpaper.",
        isBuiltIn = true,
        polarity = VeilThemePolarity.AUTO,
        primaryAccentArgb = 0xFF7FD8FFL,
        secondaryAccentArgb = 0xFFB8D4F0L,
        surfaceBaseArgb = 0xFF16202EL,
        onSurfaceArgb = 0xFFF4F7FCL,
        onSurfaceMutedArgb = 0xFFBCC8DBL,
        notificationBeadArgb = 0xFFFF8C3FL,
        glassMode = VeilGlassMode.AMBIENT,
        specularStrength = 0.72f,
        noiseGrainAlpha = 0.03f,
        adaptiveLuminanceBoost = 0.24f,
        surfaceTiers = mapOf(
            VeilSurfaceTier.SUBTLE to VeilSurfaceSpec(
                opacity = 0.24f,
                blurRadiusDp = 16f,
                tintStrength = 0.28f,
                borderWidthDp = 0.95f,
                borderHighlightAlpha = 0.38f,
                borderShadowAlpha = 0.20f,
                shadowAlpha = 0.20f,
            ),
            VeilSurfaceTier.ELEVATED to VeilSurfaceSpec(
                opacity = 0.40f,
                blurRadiusDp = 24f,
                tintStrength = 0.32f,
                borderWidthDp = 1.05f,
                borderHighlightAlpha = 0.46f,
                borderShadowAlpha = 0.24f,
                shadowAlpha = 0.28f,
            ),
            VeilSurfaceTier.OVERLAY to VeilSurfaceSpec(
                opacity = 0.60f,
                blurRadiusDp = 30f,
                tintStrength = 0.34f,
                borderWidthDp = 1.15f,
                borderHighlightAlpha = 0.52f,
                borderShadowAlpha = 0.28f,
                shadowAlpha = 0.36f,
            ),
        ),
        shape = VeilShapeSpec(
            smallCornerDp = 14f,
            mediumCornerDp = 20f,
            largeCornerDp = 28f,
            pillCornerDp = 999f,
            domeCurvature = 0.68f,
        ),
        motion = VeilMotionSpec(
            snappy = VeilSpringSpec(dampingRatio = 0.76f, stiffness = 580f),
            fluid = VeilSpringSpec(dampingRatio = 0.80f, stiffness = 330f),
            settle = VeilSpringSpec(dampingRatio = 0.88f, stiffness = 230f),
            pressScale = 0.955f,
            hapticsEnabled = true,
        ),
        widgetsInheritTheme = true,
    )

    val allBuiltIn: List<VeilThemeSpec> = listOf(
        Frosted,
        Clear,
        Tinted,
        Liquid,
        Smoked,
        Ambient,
    )

    val defaultTheme: VeilThemeSpec = Frosted

    fun isBuiltInId(themeId: String): Boolean = themeId in VeilThemePresetIds.allBuiltInIds

    fun findById(
        themeId: String,
        customThemes: List<VeilThemeSpec> = emptyList(),
    ): VeilThemeSpec {
        allBuiltIn.firstOrNull { it.id == themeId }?.let { return it }
        customThemes.firstOrNull { it.id == themeId }?.let { return it }
        return defaultTheme
    }

    /**
     * Adapts an [VeilGlassMode.AMBIENT] (or accent-driven [VeilGlassMode.TINTED]) theme spec
     * to live wallpaper luminance and palette tint without mutating the underlying preset.
     */
    fun applyLiveWallpaperSync(
        base: VeilThemeSpec,
        wallpaperLuminance: Float,
        wallpaperAccentArgb: Long?,
        masterAccentArgb: Long? = null,
    ): VeilThemeSpec {
        val luma = wallpaperLuminance.coerceIn(0f, 1f)
        val accentSourceArgb = masterAccentArgb ?: wallpaperAccentArgb ?: base.primaryAccentArgb
        val accentColor = Color(accentSourceArgb.toInt())

        if (base.glassMode == VeilGlassMode.TINTED && masterAccentArgb != null) {
            val tintedSurface = lerp(Color(base.surfaceBaseArgb.toInt()), accentColor, 0.22f)
            return base.copy(
                primaryAccentArgb = masterAccentArgb,
                surfaceBaseArgb = tintedSurface.toArgb().toLong() and 0xFFFFFFFFL,
            )
        }

        if (base.glassMode != VeilGlassMode.AMBIENT) {
            return if (masterAccentArgb != null && base.isBuiltIn) {
                base.copy(primaryAccentArgb = masterAccentArgb)
            } else {
                base
            }
        }

        val isBrightWallpaper = luma >= 0.56f
        val baseDark = Color(0xFF101824)
        val baseLight = Color(0xFFEFF4FA)
        val dynamicSurface = if (isBrightWallpaper) {
            lerp(baseLight, accentColor, 0.18f)
        } else {
            lerp(baseDark, accentColor, 0.24f)
        }
        val onSurface = if (isBrightWallpaper) 0xFF111824L else 0xFFF5F8FDL
        val onSurfaceMuted = if (isBrightWallpaper) 0xFF3E4B5EL else 0xFFC0CCE0L

        val opacityShift = if (isBrightWallpaper) 0.08f else -0.02f
        val borderHighlightShift = if (isBrightWallpaper) 0.12f else 0.04f
        val adjustedTiers = base.surfaceTiers.mapValues { (_, spec) ->
            spec.copy(
                opacity = (spec.opacity + opacityShift).coerceIn(0.10f, 0.92f),
                borderHighlightAlpha = (spec.borderHighlightAlpha + borderHighlightShift).coerceIn(0.12f, 0.95f),
            )
        }

        return base.copy(
            primaryAccentArgb = accentSourceArgb,
            secondaryAccentArgb = lerp(accentColor, Color.White, 0.35f).toArgb().toLong() and 0xFFFFFFFFL,
            surfaceBaseArgb = dynamicSurface.toArgb().toLong() and 0xFFFFFFFFL,
            onSurfaceArgb = onSurface,
            onSurfaceMutedArgb = onSurfaceMuted,
            surfaceTiers = adjustedTiers,
        )
    }
}
