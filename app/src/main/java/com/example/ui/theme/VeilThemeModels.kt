package com.example.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass

/**
 * Optical glass rendering mode for Veil Launcher's Master Theme System.
 */
enum class VeilGlassMode {
    FROSTED,
    CLEAR,
    TINTED,
    LIQUID,
    SMOKED,
    AMBIENT,
}

/**
 * Theme polarity governing light/dark surface and typography defaults.
 */
enum class VeilThemePolarity {
    AUTO,
    LIGHT,
    DARK,
}

/**
 * Elevation / prominence tiers shared across Veil Launcher surfaces:
 * - [SUBTLE]: Health pill, edge handle, compact badges
 * - [ELEVATED]: Folders, All Apps drawer, Flip-Clock weather widgets, quick-reply bubbles, media player
 * - [OVERLAY]: Radial fan, notification stack, settings sheets, dialogs
 */
enum class VeilSurfaceTier {
    SUBTLE,
    ELEVATED,
    OVERLAY,
}

/**
 * Canonical component keys for per-surface [VeilComponentOverride] entries.
 */
object VeilComponentKeys {
    const val FOLDERS = "folders"
    const val EDGE_DRAWER = "edge_drawer"
    const val HEALTH_BAR = "health_bar"
    const val ALL_APPS = "all_apps"
    const val CLOCK_WIDGETS = "clock_widgets"
    const val RADIAL_FAN = "radial_fan"
    const val NOTIFICATIONS = "notifications"

    val allKeys: Set<String> = setOf(
        FOLDERS,
        EDGE_DRAWER,
        HEALTH_BAR,
        ALL_APPS,
        CLOCK_WIDGETS,
        RADIAL_FAN,
        NOTIFICATIONS,
    )
}

/**
 * Surface optical parameters for a single [VeilSurfaceTier].
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilSurfaceSpec(
    val opacity: Float,
    val blurRadiusDp: Float,
    val tintStrength: Float,
    val borderWidthDp: Float,
    val borderHighlightAlpha: Float,
    val borderShadowAlpha: Float,
    val shadowAlpha: Float,
)

/**
 * Serializable spring physics descriptor convertible to Compose [SpringSpec].
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilSpringSpec(
    val dampingRatio: Float,
    val stiffness: Float,
) {
    fun <T> toAnimationSpec(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = dampingRatio.coerceIn(0.2f, 1.5f),
        stiffness = stiffness.coerceIn(50f, 3000f),
        visibilityThreshold = visibilityThreshold,
    )
}

/**
 * Shared motion tokens governing interactive feedback across the launcher.
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilMotionSpec(
    val snappy: VeilSpringSpec = VeilSpringSpec(dampingRatio = 0.78f, stiffness = 620f),
    val fluid: VeilSpringSpec = VeilSpringSpec(dampingRatio = 0.84f, stiffness = 360f),
    val settle: VeilSpringSpec = VeilSpringSpec(dampingRatio = 0.90f, stiffness = 240f),
    val pressScale: Float = 0.96f,
    val hapticsEnabled: Boolean = true,
)

/**
 * Shared corner radius and convex dome geometry tokens.
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilShapeSpec(
    val smallCornerDp: Float = 12f,
    val mediumCornerDp: Float = 18f,
    val largeCornerDp: Float = 26f,
    val pillCornerDp: Float = 999f,
    val domeCurvature: Float = 0.62f,
)

/**
 * Optional per-component override layered over the active [VeilThemeSpec].
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilComponentOverride(
    val opacity: Float? = null,
    val blurRadiusDp: Float? = null,
    val borderHighlightAlpha: Float? = null,
    val inheritMasterTheme: Boolean = true,
) {
    val hasAnyOverride: Boolean
        get() = opacity != null || blurRadiusDp != null || borderHighlightAlpha != null
}

/**
 * Optional live master-level customization layered atop the selected [VeilThemeSpec].
 * Cleared automatically when switching presets or restoring default theme.
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilMasterThemeEdits(
    val primaryAccentArgb: Long? = null,
    val polarity: VeilThemePolarity? = null,
    val surfaceOpacity: Float? = null,
    val blurIntensityDp: Float? = null,
    val cornerRoundingDp: Float? = null,
    val widgetsInheritTheme: Boolean? = null,
    val hapticsEnabled: Boolean? = null,
) {
    val hasAnyEdit: Boolean
        get() = primaryAccentArgb != null ||
            polarity != null ||
            surfaceOpacity != null ||
            blurIntensityDp != null ||
            cornerRoundingDp != null ||
            widgetsInheritTheme != null ||
            hapticsEnabled != null
}

/**
 * Complete, serializable Master Theme specification for Veil Launcher.
 */
@Immutable
@JsonClass(generateAdapter = true)
data class VeilThemeSpec(
    val id: String,
    val name: String,
    val description: String,
    val isBuiltIn: Boolean = false,
    val polarity: VeilThemePolarity = VeilThemePolarity.AUTO,
    val primaryAccentArgb: Long,
    val secondaryAccentArgb: Long,
    val surfaceBaseArgb: Long,
    val onSurfaceArgb: Long,
    val onSurfaceMutedArgb: Long,
    val notificationBeadArgb: Long,
    val glassMode: VeilGlassMode,
    val specularStrength: Float,
    val noiseGrainAlpha: Float,
    val adaptiveLuminanceBoost: Float,
    val surfaceTiers: Map<VeilSurfaceTier, VeilSurfaceSpec>,
    val shape: VeilShapeSpec = VeilShapeSpec(),
    val motion: VeilMotionSpec = VeilMotionSpec(),
    val widgetsInheritTheme: Boolean = true,
    val componentOverrides: Map<String, VeilComponentOverride> = emptyMap(),
)
