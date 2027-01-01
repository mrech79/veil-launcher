package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.model.HomePageDefaults
import com.example.ui.theme.ObsidianTokens

/**
 * Modular sections that can be enabled inside a Neumorphic Obsidian widget instance.
 */
enum class ObsidianModuleType {
    CALENDAR,
    WEATHER,
    CLOCK,
}

/**
 * Display span for the Obsidian calendar module.
 */
enum class ObsidianCalendarViewMode {
    WEEK,
    MONTH,
}

/**
 * Surface darkness mode for Neumorphic Obsidian widget cards.
 */
enum class ObsidianSurfaceMode {
    CUSTOM_DARKNESS,
    FOLLOW_THEME_AMBIENT,
}

/**
 * Typography mode for Neumorphic Obsidian widgets.
 * - [THEME]: Follows the global Veil font family and 4-step weight slider.
 * - [EXTRA_LIGHT]: Uses [ObsidianTokens.DisplayWeight].
 */
enum class ObsidianFontMode {
    THEME,
    EXTRA_LIGHT,
}

/**
 * Global visual styling shared across the Neumorphic Obsidian widget family.
 */
@Immutable
data class ObsidianGlobalStyle(
    val accentColor: Color = ObsidianTokens.AccentCyan,
    val surfaceMode: ObsidianSurfaceMode = ObsidianSurfaceMode.CUSTOM_DARKNESS,
    val customDarknessAlpha: Float = 1.0f,
    val fontMode: ObsidianFontMode = ObsidianFontMode.THEME,
)

/**
 * Per-instance configuration for a placed Neumorphic Obsidian widget.
 */
@Immutable
data class ObsidianWidgetInstanceConfig(
    val id: String,
    val pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
    val enabledModules: List<ObsidianModuleType> = ObsidianModuleType.entries,
    val scaleFactor: Float = 1.0f,
    val calendarViewMode: ObsidianCalendarViewMode = ObsidianCalendarViewMode.WEEK,
)
