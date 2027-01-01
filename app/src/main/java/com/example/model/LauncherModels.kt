package com.example.model

import android.app.PendingIntent
import android.net.Uri
import android.os.UserHandle
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.data.model.ObsidianCalendarViewMode
import com.example.data.model.ObsidianFontMode
import com.example.data.model.ObsidianGlobalStyle
import com.example.data.model.ObsidianModuleType
import com.example.data.model.ObsidianSurfaceMode
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilThemePresetIds
import com.example.ui.theme.VeilThemeSpec
import com.squareup.moshi.JsonClass

@Immutable
data class AppItem(
    val componentKey: String,
    val packageName: String,
    val className: String,
    val label: String,
    val originalLabel: String = label,
    val userHandle: UserHandle,
    val userSerialNumber: Long,
    val isWorkProfile: Boolean,
    val iconBitmap: ImageBitmap?,
) {
    fun badgeKey(): String = "$packageName|$userSerialNumber"
}

/**
 * Built-in Veil Orb shortcut actions that can be assigned to any directional or tap slot
 * alongside regular installed applications.
 */
object VeilOrbSpecialActions {
    const val QUICK_SEARCH_KEY = "veil_action://quick_search"
    const val QUICK_SEARCH_PACKAGE = "com.example.veil.action.quick_search"
    const val QUICK_SEARCH_CLASS = "QuickSearchAction"

    const val OPEN_ORB_NOTIFICATION_BOX_KEY = "veil_action://open_orb_notification_box"
    const val OPEN_ORB_NOTIFICATION_BOX_PACKAGE = "com.example.veil.action.open_orb_notification_box"
    const val OPEN_ORB_NOTIFICATION_BOX_CLASS = "OpenOrbNotificationBoxAction"

    fun isQuickSearchKey(key: String?): Boolean = key == QUICK_SEARCH_KEY

    fun isOpenOrbNotificationBoxKey(key: String?): Boolean = key == OPEN_ORB_NOTIFICATION_BOX_KEY

    fun isOrbNotificationShortcutAssigned(preferences: LauncherPreferences): Boolean =
        listOf(
            preferences.primaryButtonAppKey,
            preferences.doubleTapButtonAppKey,
            preferences.secondaryButtonAppKey,
            preferences.buttonSwipeLeftAppKey,
            preferences.buttonSwipeDownAppKey,
            preferences.buttonSwipeRightAppKey,
        ).any { isOpenOrbNotificationBoxKey(it) }

    fun quickSearchAppItem(label: String): AppItem = AppItem(
        componentKey = QUICK_SEARCH_KEY,
        packageName = QUICK_SEARCH_PACKAGE,
        className = QUICK_SEARCH_CLASS,
        label = label,
        originalLabel = label,
        userHandle = android.os.Process.myUserHandle(),
        userSerialNumber = 0L,
        isWorkProfile = false,
        iconBitmap = null,
    )

    fun openOrbNotificationBoxAppItem(label: String): AppItem = AppItem(
        componentKey = OPEN_ORB_NOTIFICATION_BOX_KEY,
        packageName = OPEN_ORB_NOTIFICATION_BOX_PACKAGE,
        className = OPEN_ORB_NOTIFICATION_BOX_CLASS,
        label = label,
        originalLabel = label,
        userHandle = android.os.Process.myUserHandle(),
        userSerialNumber = 0L,
        isWorkProfile = false,
        iconBitmap = null,
    )
}

@Immutable
@JsonClass(generateAdapter = true)
data class UnreadPreview(
    val badgeKey: String,
    val appLabel: String = "",
    val message: String = "",
    val timestampMs: Long = 0L,
)

@Immutable
@JsonClass(generateAdapter = true)
data class HomePage(
    val id: String,
    val title: String,
    val isDefault: Boolean = false,
)

object HomePageDefaults {
    const val DEFAULT_PAGE_ID = "home_0"
    const val DEFAULT_PAGE_TITLE = "Home"
    const val MIN_PAGES = 1
    const val MAX_PAGES = 5

    fun defaultPage(): HomePage = HomePage(
        id = DEFAULT_PAGE_ID,
        title = DEFAULT_PAGE_TITLE,
        isDefault = true,
    )

    fun normalizePageId(rawPageId: String?): String =
        rawPageId?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_PAGE_ID

    fun normalizePages(rawPages: List<HomePage>?): List<HomePage> {
        if (rawPages.isNullOrEmpty()) return listOf(defaultPage())
        val seenIds = mutableSetOf<String>()
        val cleaned = rawPages.mapNotNull { page ->
            val id = page.id.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (!seenIds.add(id)) return@mapNotNull null
            val title = page.title.trim().ifEmpty {
                if (id == DEFAULT_PAGE_ID) DEFAULT_PAGE_TITLE else "Page ${seenIds.size}"
            }
            page.copy(id = id, title = title)
        }.take(MAX_PAGES)
        if (cleaned.isEmpty()) return listOf(defaultPage())
        val defaultIndex = cleaned.indexOfFirst { it.isDefault }
            .takeIf { it >= 0 }
            ?: cleaned.indexOfFirst { it.id == DEFAULT_PAGE_ID }.takeIf { it >= 0 }
            ?: 0
        return cleaned.mapIndexed { index, page ->
            page.copy(isDefault = index == defaultIndex)
        }
    }

    fun resolvedPageId(rawPageId: String?, validPages: List<HomePage>): String {
        val normalized = normalizePageId(rawPageId)
        return if (validPages.any { it.id == normalized }) {
            normalized
        } else {
            validPages.firstOrNull { it.isDefault }?.id
                ?: validPages.firstOrNull()?.id
                ?: DEFAULT_PAGE_ID
        }
    }

    fun nextPageId(existingPages: List<HomePage>): String {
        val existingIds = existingPages.map { it.id }.toSet()
        var index = 1
        while ("home_$index" in existingIds) {
            index++
        }
        return "home_$index"
    }

    fun nextPageTitle(existingPages: List<HomePage>): String {
        val existingTitles = existingPages.map { it.title }.toSet()
        var index = existingPages.size + 1
        while ("Page $index" in existingTitles) {
            index++
        }
        return "Page $index"
    }
}

@Immutable
data class RemovedHomePageResult(
    val removed: Boolean = false,
    val removedAppWidgetIds: List<Int> = emptyList(),
    val removedFolderIds: Set<String> = emptySet(),
    val removedHeaderWidgetIds: Set<String> = emptySet(),
)

@Immutable
@JsonClass(generateAdapter = true)
data class StackedWidgetPage(
    val id: String,
    val type: String, // TYPE_BUILTIN or TYPE_APPWIDGET
    val pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
    val builtInId: String? = null,
    val appWidgetId: Int = -1,
    val label: String = "",
    val minHeightDp: Int = 96,
    val clockStyleId: String? = null,
    val backgroundMode: String? = null,
    val glassOpacity: Float? = null,
    val primaryFontFamily: String? = null,
    val secondaryFontFamily: String? = null,
    val textAlignment: String? = null,
    val fontScale: Float? = null,
    val clockTimeColorMode: String? = null,
    val clockOverlapLayout: String? = null,
    val weatherFocusForecastMode: String? = null,
    val weatherFocusShowUvPrecip: Boolean? = null,
    val weatherFocusShowFooter: Boolean? = null,
    val analogClockStyle: String? = null,
    val analogClockColorMode: String? = null,
    val analogClockShowSecondHand: Boolean? = null,
    val analogForecastStyle: String? = null,
    val obsidianEnabledModules: List<String>? = null,
    val obsidianCalendarViewMode: String? = null,
) {
    /**
     * Migrates legacy redundant weather widgets (`current_three_day_weather` and
     * `weather_four_day_forecast`) into unified **Weather Focus** with the matching
     * forecast mode and footer/background defaults preserved.
     */
    fun migrateLegacyWeatherWidget(): StackedWidgetPage = when (builtInId) {
        BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> copy(
            builtInId = BuiltInWidgetId.COMPACT_WEATHER_HERO,
            backgroundMode = backgroundMode ?: WeatherWidgetBackgroundMode.TRANSPARENT,
            weatherFocusForecastMode = WeatherFocusForecastMode.THREE_DAY,
            weatherFocusShowUvPrecip = weatherFocusShowUvPrecip ?: false,
            weatherFocusShowFooter = weatherFocusShowFooter ?: false,
        )
        BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> copy(
            builtInId = BuiltInWidgetId.COMPACT_WEATHER_HERO,
            weatherFocusForecastMode = WeatherFocusForecastMode.FOUR_DAY,
            weatherFocusShowUvPrecip = weatherFocusShowUvPrecip ?: false,
            weatherFocusShowFooter = weatherFocusShowFooter ?: false,
        )
        BuiltInWidgetId.COMPACT_WEATHER_HERO -> copy(
            weatherFocusForecastMode = weatherFocusForecastMode?.let { WeatherFocusForecastMode.normalize(it) },
        )
        else -> this
    }
}

@Immutable
@JsonClass(generateAdapter = true)
data class WidgetSlotConfig(
    val id: String,
    val type: String, // TYPE_BUILTIN or TYPE_APPWIDGET
    val pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
    val builtInId: String? = null,
    val appWidgetId: Int = -1,
    val label: String = "",
    val minHeightDp: Int = 96,
    val clockStyleId: String? = null,
    val backgroundMode: String? = null,
    val glassOpacity: Float? = null,
    val primaryFontFamily: String? = null,
    val secondaryFontFamily: String? = null,
    val textAlignment: String? = null,
    val fontScale: Float? = null,
    val clockTimeColorMode: String? = null,
    val clockOverlapLayout: String? = null,
    val weatherFocusForecastMode: String? = null,
    val weatherFocusShowUvPrecip: Boolean? = null,
    val weatherFocusShowFooter: Boolean? = null,
    val analogClockStyle: String? = null,
    val analogClockColorMode: String? = null,
    val analogClockShowSecondHand: Boolean? = null,
    val analogForecastStyle: String? = null,
    val obsidianEnabledModules: List<String>? = null,
    val obsidianCalendarViewMode: String? = null,
    val stackedItems: List<StackedWidgetPage> = emptyList(),
    val isStackable: Boolean = false,
    val widthFraction: Float = 1.0f,
    val customHeightDp: Int? = null,
    val offsetXdp: Float = 0f,
    val offsetYdp: Float = 0f,
) {
    companion object {
        const val TYPE_BUILTIN = "builtin"
        const val TYPE_APPWIDGET = "appwidget"
        const val MAX_HEADER_STACK_SIZE = 4
        const val MAX_FOLDER_STACK_SIZE = 3
        const val DEFAULT_MIN_WIDTH_FRACTION = 0.36f
        const val COMPACT_WIDGET_MIN_WIDTH_FRACTION = 0.28f
        const val COMPACT_WEATHER_FOCUS_MIN_WIDTH_FRACTION = 0.28f
        const val COMPACT_WEATHER_FOCUS_DEFAULT_WIDTH_FRACTION = 0.48f
        const val STACKED_OVERLAP_VERTICAL_MIN_WIDTH_FRACTION = 0.28f
        const val STACKED_OVERLAP_VERTICAL_DEFAULT_WIDTH_FRACTION = 0.44f
        const val STACKED_OVERLAP_HORIZONTAL_MIN_WIDTH_FRACTION = 0.36f
        const val STACKED_OVERLAP_HORIZONTAL_DEFAULT_WIDTH_FRACTION = 0.62f
        const val ANALOG_CLOCK_MIN_WIDTH_FRACTION = 0.28f
        const val ANALOG_CLOCK_DEFAULT_WIDTH_FRACTION = 0.48f
        const val COMPACT_HERO_MIN_WIDTH_FRACTION = 0.36f
        const val COMPACT_HERO_DEFAULT_WIDTH_FRACTION = 0.72f
    }

    fun isCompactWeatherFocusOff(): Boolean {
        val pages = resolvedPages()
        return pages.isNotEmpty() && pages.all { page ->
            page.type == TYPE_BUILTIN &&
                page.builtInId == BuiltInWidgetId.COMPACT_WEATHER_HERO &&
                WeatherFocusForecastMode.normalize(
                    page.weatherFocusForecastMode ?: weatherFocusForecastMode,
                ) == WeatherFocusForecastMode.OFF
        }
    }

    fun isStackedOverlapVertical(
        fallbackClockStyleId: String? = null,
        fallbackOverlapLayout: String? = null,
    ): Boolean {
        val pages = resolvedPages()
        return pages.isNotEmpty() && pages.all { page ->
            val effectiveBuiltInId = page.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER
            val isClockPage = page.type == TYPE_BUILTIN &&
                (effectiveBuiltInId == BuiltInWidgetId.CLOCK || effectiveBuiltInId == BuiltInWidgetId.CLOCK_WEATHER)
            val resolvedStyle = ClockStyleId.resolveActiveStyleId(
                page.clockStyleId ?: clockStyleId ?: fallbackClockStyleId,
            )
            val resolvedLayout = ClockOverlapLayout.normalize(
                page.clockOverlapLayout ?: clockOverlapLayout ?: fallbackOverlapLayout,
            )
            isClockPage &&
                resolvedStyle == ClockStyleId.STACKED_OVERLAP &&
                resolvedLayout == ClockOverlapLayout.VERTICAL
        }
    }

    fun isStackedOverlapHorizontal(
        fallbackClockStyleId: String? = null,
        fallbackOverlapLayout: String? = null,
    ): Boolean {
        val pages = resolvedPages()
        return pages.isNotEmpty() && pages.all { page ->
            val effectiveBuiltInId = page.builtInId ?: BuiltInWidgetId.CLOCK_WEATHER
            val isClockPage = page.type == TYPE_BUILTIN &&
                (effectiveBuiltInId == BuiltInWidgetId.CLOCK || effectiveBuiltInId == BuiltInWidgetId.CLOCK_WEATHER)
            val resolvedStyle = ClockStyleId.resolveActiveStyleId(
                page.clockStyleId ?: clockStyleId ?: fallbackClockStyleId,
            )
            val resolvedLayout = ClockOverlapLayout.normalize(
                page.clockOverlapLayout ?: clockOverlapLayout ?: fallbackOverlapLayout,
            )
            isClockPage &&
                resolvedStyle == ClockStyleId.STACKED_OVERLAP &&
                resolvedLayout == ClockOverlapLayout.HORIZONTAL
        }
    }

    fun isAnalogClockSlot(): Boolean {
        val pages = resolvedPages()
        return pages.isNotEmpty() && pages.all { page ->
            page.type == TYPE_BUILTIN && page.builtInId == BuiltInWidgetId.ANALOG_CLOCK
        }
    }

    fun isObsidianSlot(): Boolean {
        val pages = resolvedPages()
        return pages.isNotEmpty() && pages.any { page ->
            page.type == TYPE_BUILTIN && page.builtInId == BuiltInWidgetId.OBSIDIAN
        }
    }

    fun maxHeightDp(): Int = if (isObsidianSlot()) ObsidianWidgetDefaults.MAX_HEIGHT_DP else 380

    fun isCompactDayOrTimeFocus(): Boolean {
        val pages = resolvedPages()
        return pages.isNotEmpty() && pages.all { page ->
            page.type == TYPE_BUILTIN && (
                page.builtInId == BuiltInWidgetId.COMPACT_DAY_HERO ||
                    page.builtInId == BuiltInWidgetId.COMPACT_TIME_HERO
                )
        }
    }

    fun minWidthFraction(
        fallbackClockStyleId: String? = null,
        fallbackOverlapLayout: String? = null,
    ): Float = when {
        isCompactWeatherFocusOff() -> COMPACT_WEATHER_FOCUS_MIN_WIDTH_FRACTION
        isStackedOverlapVertical(fallbackClockStyleId, fallbackOverlapLayout) -> STACKED_OVERLAP_VERTICAL_MIN_WIDTH_FRACTION
        isAnalogClockSlot() -> ANALOG_CLOCK_MIN_WIDTH_FRACTION
        isStackedOverlapHorizontal(fallbackClockStyleId, fallbackOverlapLayout) -> STACKED_OVERLAP_HORIZONTAL_MIN_WIDTH_FRACTION
        isCompactDayOrTimeFocus() -> COMPACT_HERO_MIN_WIDTH_FRACTION
        else -> DEFAULT_MIN_WIDTH_FRACTION
    }

    fun defaultWidthFraction(
        fallbackClockStyleId: String? = null,
        fallbackOverlapLayout: String? = null,
    ): Float = when {
        isCompactWeatherFocusOff() -> COMPACT_WEATHER_FOCUS_DEFAULT_WIDTH_FRACTION
        isStackedOverlapVertical(fallbackClockStyleId, fallbackOverlapLayout) -> STACKED_OVERLAP_VERTICAL_DEFAULT_WIDTH_FRACTION
        isAnalogClockSlot() -> ANALOG_CLOCK_DEFAULT_WIDTH_FRACTION
        isStackedOverlapHorizontal(fallbackClockStyleId, fallbackOverlapLayout) -> STACKED_OVERLAP_HORIZONTAL_DEFAULT_WIDTH_FRACTION
        isCompactDayOrTimeFocus() -> COMPACT_HERO_DEFAULT_WIDTH_FRACTION
        else -> 1.0f
    }

    fun toRootPage(): StackedWidgetPage = StackedWidgetPage(
        id = id,
        type = type,
        pageId = pageId,
        builtInId = builtInId,
        appWidgetId = appWidgetId,
        label = label,
        minHeightDp = minHeightDp,
        clockStyleId = clockStyleId,
        backgroundMode = backgroundMode,
        glassOpacity = glassOpacity,
        primaryFontFamily = primaryFontFamily,
        secondaryFontFamily = secondaryFontFamily,
        textAlignment = textAlignment,
        fontScale = fontScale,
        clockTimeColorMode = clockTimeColorMode,
        clockOverlapLayout = clockOverlapLayout,
        weatherFocusForecastMode = weatherFocusForecastMode,
        weatherFocusShowUvPrecip = weatherFocusShowUvPrecip,
        weatherFocusShowFooter = weatherFocusShowFooter,
        analogClockStyle = analogClockStyle,
        analogClockColorMode = analogClockColorMode,
        analogClockShowSecondHand = analogClockShowSecondHand,
        analogForecastStyle = analogForecastStyle,
        obsidianEnabledModules = obsidianEnabledModules,
        obsidianCalendarViewMode = obsidianCalendarViewMode,
    )

    fun resolvedPages(): List<StackedWidgetPage> {
        return if (stackedItems.isNotEmpty()) stackedItems else listOf(toRootPage())
    }

    fun effectiveHeightDp(): Int {
        val base = customHeightDp ?: resolvedPages().maxOfOrNull { page ->
            if (page.type == TYPE_BUILTIN) {
                when (page.builtInId) {
                    BuiltInWidgetId.CLOCK,
                    BuiltInWidgetId.CLOCK_WEATHER,
                    -> {
                        val resolvedStyle = ClockStyleId.resolveActiveStyleId(page.clockStyleId ?: clockStyleId)
                        if (resolvedStyle == ClockStyleId.STACKED_OVERLAP) {
                            val resolvedLayout = ClockOverlapLayout.normalize(page.clockOverlapLayout ?: clockOverlapLayout)
                            val target = if (resolvedLayout == ClockOverlapLayout.HORIZONTAL) 108 else 128
                            maxOf(page.minHeightDp, target)
                        } else {
                            page.minHeightDp
                        }
                    }
                    BuiltInWidgetId.FOUR_DAY_FORECAST -> maxOf(page.minHeightDp, 118)
                    BuiltInWidgetId.VERTICAL_THREE_DAY_FORECAST -> maxOf(page.minHeightDp, 120)
                    BuiltInWidgetId.CURRENT_THREE_DAY_WEATHER -> maxOf(page.minHeightDp, 128)
                    BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> maxOf(page.minHeightDp, 224)
                    BuiltInWidgetId.COMPACT_WEATHER_HERO -> {
                        val mode = WeatherFocusForecastMode.normalize(
                            page.weatherFocusForecastMode ?: weatherFocusForecastMode,
                        )
                        val showFooter = page.weatherFocusShowFooter ?: weatherFocusShowFooter ?: true
                        val showUvPrecip = page.weatherFocusShowUvPrecip ?: weatherFocusShowUvPrecip ?: false
                        val uvBonus = if (showUvPrecip) 18 else 0
                        val target = when (mode) {
                            WeatherFocusForecastMode.THREE_DAY -> if (showFooter) 156 else 124
                            WeatherFocusForecastMode.FOUR_DAY -> if (showFooter) 244 else 212
                            else -> if (showFooter) 138 else 106
                        } + uvBonus
                        maxOf(page.minHeightDp, target)
                    }
                    BuiltInWidgetId.COMPACT_DAY_HERO -> maxOf(page.minHeightDp, 132)
                    BuiltInWidgetId.COMPACT_TIME_HERO -> maxOf(page.minHeightDp, 134)
                    BuiltInWidgetId.ANALOG_CLOCK -> maxOf(page.minHeightDp, 168)
                    BuiltInWidgetId.OBSIDIAN -> {
                        val modules = ObsidianWidgetDefaults.normalizeModules(
                            page.obsidianEnabledModules ?: obsidianEnabledModules,
                        )
                        val estimated = ObsidianWidgetDefaults.estimateHeightDp(modules)
                        maxOf(page.minHeightDp, estimated)
                    }
                    else -> page.minHeightDp
                }
            } else {
                page.minHeightDp
            }
        } ?: minHeightDp
        return base.coerceIn(64, maxHeightDp())
    }

    fun withAddedPage(page: StackedWidgetPage, maxSize: Int): WidgetSlotConfig {
        val current = resolvedPages()
        if (current.size >= maxSize) return this
        val nextPages = current + page.copy(pageId = pageId)
        return copy(
            stackedItems = nextPages,
            isStackable = true,
        )
    }

    fun withRemovedPage(pageId: String): WidgetSlotConfig? {
        val current = resolvedPages()
        val remaining = current.filterNot { it.id == pageId }
        if (remaining.isEmpty()) return null
        val head = remaining.first()
        return copy(
            type = head.type,
            builtInId = head.builtInId,
            appWidgetId = head.appWidgetId,
            label = head.label,
            minHeightDp = head.minHeightDp,
            clockStyleId = head.clockStyleId,
            backgroundMode = head.backgroundMode,
            glassOpacity = head.glassOpacity,
            primaryFontFamily = head.primaryFontFamily,
            secondaryFontFamily = head.secondaryFontFamily,
            textAlignment = head.textAlignment,
            fontScale = head.fontScale,
            clockTimeColorMode = head.clockTimeColorMode,
            clockOverlapLayout = head.clockOverlapLayout,
            weatherFocusForecastMode = head.weatherFocusForecastMode,
            weatherFocusShowUvPrecip = head.weatherFocusShowUvPrecip,
            weatherFocusShowFooter = head.weatherFocusShowFooter,
            analogClockStyle = head.analogClockStyle,
            analogClockColorMode = head.analogClockColorMode,
            analogClockShowSecondHand = head.analogClockShowSecondHand,
            analogForecastStyle = head.analogForecastStyle,
            obsidianEnabledModules = head.obsidianEnabledModules,
            obsidianCalendarViewMode = head.obsidianCalendarViewMode,
            stackedItems = remaining,
            isStackable = isStackable && remaining.size > 1 || isStackable,
        )
    }

    /**
     * Migrates legacy redundant weather widgets (`current_three_day_weather` and
     * `weather_four_day_forecast`) into unified **Weather Focus** with the matching
     * forecast mode and footer/background defaults preserved.
     */
    fun migrateLegacyWeatherWidget(): WidgetSlotConfig {
        val migratedRootPage = toRootPage().migrateLegacyWeatherWidget()
        val migratedStack = stackedItems.map { it.migrateLegacyWeatherWidget() }
        val head = migratedStack.firstOrNull() ?: migratedRootPage
        return if (
            migratedRootPage == toRootPage() &&
            migratedStack == stackedItems
        ) {
            this
        } else {
            copy(
                builtInId = head.builtInId,
                backgroundMode = head.backgroundMode,
                weatherFocusForecastMode = head.weatherFocusForecastMode,
                weatherFocusShowUvPrecip = head.weatherFocusShowUvPrecip,
                weatherFocusShowFooter = head.weatherFocusShowFooter,
                stackedItems = migratedStack,
            )
        }
    }
}

object BuiltInWidgetId {
    const val CLOCK = "clock"
    const val WEATHER = "weather"
    const val CLOCK_WEATHER = "clock_weather"
    const val FOUR_DAY_FORECAST = "four_day_forecast"
    const val VERTICAL_THREE_DAY_FORECAST = "vertical_three_day_forecast"
    // Legacy / consolidated IDs retained for seamless migration into COMPACT_WEATHER_HERO
    const val CURRENT_THREE_DAY_WEATHER = "current_three_day_weather"
    const val WEATHER_FOUR_DAY_FORECAST = "weather_four_day_forecast"
    const val COMPACT_WEATHER_HERO = "compact_weather_hero"
    const val COMPACT_DAY_HERO = "compact_day_hero"
    const val COMPACT_TIME_HERO = "compact_time_hero"
    const val ANALOG_CLOCK = "analog_clock"
    const val BATTERY_DATE = "battery_date"
    const val OBSIDIAN = "obsidian"

    val allIds = listOf(
        OBSIDIAN,
        CLOCK_WEATHER,
        FOUR_DAY_FORECAST,
        VERTICAL_THREE_DAY_FORECAST,
        COMPACT_WEATHER_HERO,
        COMPACT_DAY_HERO,
        COMPACT_TIME_HERO,
        ANALOG_CLOCK,
        CLOCK,
        WEATHER,
        BATTERY_DATE,
    )
}

object ObsidianWidgetDefaults {
    const val DEFAULT_ACCENT_COLOR_ARGB: Long = 0xFF5EA8B8L
    const val DEFAULT_CUSTOM_DARKNESS_ALPHA: Float = 1.0f
    const val MAX_HEIGHT_DP: Int = 560

    val defaultModuleNames: List<String> = ObsidianModuleType.entries.map { it.name }

    fun normalizeSurfaceMode(raw: String?): ObsidianSurfaceMode =
        ObsidianSurfaceMode.entries.firstOrNull { it.name == raw }
            ?: ObsidianSurfaceMode.CUSTOM_DARKNESS

    fun normalizeFontMode(raw: String?): ObsidianFontMode =
        ObsidianFontMode.entries.firstOrNull { it.name == raw }
            ?: ObsidianFontMode.THEME

    fun normalizeModules(raw: List<String>?): List<ObsidianModuleType> {
        if (raw.isNullOrEmpty()) return ObsidianModuleType.entries
        val valid = raw
            .mapNotNull { name -> ObsidianModuleType.entries.firstOrNull { it.name == name } }
            .distinct()
        return valid.ifEmpty { ObsidianModuleType.entries }
    }

    fun normalizeModuleNames(raw: List<String>?): List<String> =
        normalizeModules(raw).map { it.name }

    fun normalizeCalendarViewMode(raw: String?): ObsidianCalendarViewMode =
        ObsidianCalendarViewMode.entries.firstOrNull { it.name == raw }
            ?: ObsidianCalendarViewMode.WEEK

    fun estimateHeightDp(modules: List<ObsidianModuleType>): Int {
        val unique = modules.distinct().ifEmpty { ObsidianModuleType.entries }
        val moduleSum = unique.sumOf { module ->
            when (module) {
                ObsidianModuleType.CLOCK -> 96
                ObsidianModuleType.WEATHER -> 148
                ObsidianModuleType.CALENDAR -> 132
            }
        }
        val gaps = (unique.size - 1).coerceAtLeast(0) * 28
        return (moduleSum + gaps + 32).coerceIn(136, MAX_HEIGHT_DP)
    }
}

object AnalogClockStyleId {
    const val MINIMAL_DOTS = "minimal_dots"
    const val OUTLINE_TICKS = "outline_ticks"
    const val TAPERED_CLASSIC = "tapered_classic"
    const val SLIM_MINIMAL = "slim_minimal"

    val allIds = listOf(
        MINIMAL_DOTS,
        OUTLINE_TICKS,
        TAPERED_CLASSIC,
        SLIM_MINIMAL,
    )

    fun normalize(rawId: String?): String = when (rawId) {
        OUTLINE_TICKS -> OUTLINE_TICKS
        TAPERED_CLASSIC -> TAPERED_CLASSIC
        SLIM_MINIMAL -> SLIM_MINIMAL
        else -> MINIMAL_DOTS
    }
}

object AnalogClockColorMode {
    const val AUTO = "auto"
    const val DYNAMIC = "dynamic"

    val allModes = listOf(AUTO, DYNAMIC)

    fun normalize(rawMode: String?): String = when (rawMode) {
        DYNAMIC -> DYNAMIC
        else -> AUTO
    }
}

object AnalogForecastStyleId {
    const val MINIMALIST_BATON = "MINIMALIST_BATON"
    const val NEUMORPHIC_RECESSED = "NEUMORPHIC_RECESSED"
    const val AMBIENT_RING_GAUGE = "AMBIENT_RING_GAUGE"
    const val DOT_MATRIX_MICRO_TICKS = "DOT_MATRIX_MICRO_TICKS"

    val allIds = listOf(
        MINIMALIST_BATON,
        NEUMORPHIC_RECESSED,
        AMBIENT_RING_GAUGE,
        DOT_MATRIX_MICRO_TICKS,
    )

    fun normalize(rawId: String?): String = when (rawId) {
        NEUMORPHIC_RECESSED -> NEUMORPHIC_RECESSED
        AMBIENT_RING_GAUGE -> AMBIENT_RING_GAUGE
        DOT_MATRIX_MICRO_TICKS -> DOT_MATRIX_MICRO_TICKS
        else -> MINIMALIST_BATON
    }
}

object WeatherFocusForecastMode {
    const val OFF = "off"
    const val THREE_DAY = "three_day"
    const val FOUR_DAY = "four_day"

    val allModes = listOf(OFF, THREE_DAY, FOUR_DAY)

    fun normalize(rawMode: String?): String = when (rawMode) {
        THREE_DAY -> THREE_DAY
        FOUR_DAY -> FOUR_DAY
        else -> OFF
    }
}

object ClockStyleId {
    const val ANALOG_FORECAST_CARD = "analog_forecast_card"
    const val FLIP_FORECAST_CARD = "flip_forecast_card"
    const val CONVEX_FLIP_GLASS_CARD = "convex_flip_glass_card"
    const val STACKED_OVERLAP = "stacked_overlap"
    const val HANDWRITTEN = "handwritten"
    const val MINIMAL = "minimal"

    // Legacy / removed IDs retained for seamless migration
    const val COMPACT_FLIP_GLASS_CARD = "compact_flip_glass_card"
    const val LEGACY_EDITORIAL_CARD = "editorial_card"
    const val LEGACY_SPLIT_CAPSULE = "split_capsule"
    const val DIGITAL_FORECAST_CARD = "digital_forecast_card"
    const val BOLD_NUMERIC_DAY = "bold_numeric_day"
    const val CHRONO_MONO = "chrono_mono"
    const val STACKED_THIN = "stacked_thin"

    val allIds = listOf(
        ANALOG_FORECAST_CARD,
        FLIP_FORECAST_CARD,
        CONVEX_FLIP_GLASS_CARD,
        STACKED_OVERLAP,
        HANDWRITTEN,
        MINIMAL,
    )

    fun isRemovedOrUnknownStyleId(rawId: String?): Boolean =
        rawId != null && rawId != COMPACT_FLIP_GLASS_CARD && rawId !in allIds

    fun resolveActiveStyleId(rawId: String?): String = when {
        rawId == COMPACT_FLIP_GLASS_CARD -> FLIP_FORECAST_CARD
        rawId != null && rawId in allIds -> rawId
        else -> STACKED_OVERLAP
    }

    fun normalizeOptionalStyleId(rawId: String?): String? = when (rawId) {
        null -> null
        COMPACT_FLIP_GLASS_CARD -> FLIP_FORECAST_CARD
        else -> rawId.takeIf { it in allIds }
    }
}

object ClockTimeColorMode {
    const val DEFAULT = "default"
    const val DYNAMIC = "dynamic"

    val allModes = listOf(DEFAULT, DYNAMIC)

    fun normalize(rawMode: String?): String = when (rawMode) {
        DYNAMIC -> DYNAMIC
        else -> DEFAULT
    }
}

object ClockOverlapLayout {
    const val HORIZONTAL = "horizontal"
    const val VERTICAL = "vertical"

    val allModes = listOf(HORIZONTAL, VERTICAL)

    fun normalize(rawLayout: String?): String = when (rawLayout) {
        HORIZONTAL -> HORIZONTAL
        VERTICAL -> VERTICAL
        else -> VERTICAL
    }
}

object ClockWidgetDefaults {
    const val DEFAULT_CARD_COLOR_ARGB: Long = 0xFFC62828L
    const val DEFAULT_GLASS_OPACITY: Float = 0.45f
    const val MIN_GLASS_OPACITY: Float = 0.0f
    const val MAX_GLASS_OPACITY: Float = 1.0f
    const val DEFAULT_FONT_SCALE: Float = 1.0f
    const val MIN_FONT_SCALE: Float = 0.75f
    const val MAX_FONT_SCALE: Float = 1.35f
}

object ListAlignment {
    const val LEFT = "left"
    const val RIGHT = "right"
}

object SurfaceStyleId {
    const val AUTO_GLASS = "auto_glass"
    const val DARK_TRANSLUCENT = "dark_translucent"
    const val LIGHT_TRANSLUCENT = "light_translucent"
    const val CLEAR = "clear"

    val allModes = listOf(AUTO_GLASS, DARK_TRANSLUCENT, LIGHT_TRANSLUCENT, CLEAR)
}

object WidgetAppearanceMode {
    const val FOLLOW_THEME = "follow_theme"
    const val TRANSLUCENT_GLASS = "translucent_glass"
    const val CUSTOM_TINT = "custom_tint"

    val allModes = listOf(FOLLOW_THEME, TRANSLUCENT_GLASS, CUSTOM_TINT)
}

object WeatherWidgetBackgroundMode {
    const val GLASS = "glass"
    const val TRANSPARENT = "transparent"

    val allModes = listOf(GLASS, TRANSPARENT)
}

object ClockFontFamilyId {
    const val PRESET = "preset"
    const val GOOGLE_SANS = "google_sans"
    const val INTER = "inter"
    const val OUTFIT = "outfit"
    const val PLUS_JAKARTA = "plus_jakarta"
    const val JETBRAINS_MONO = "jetbrains_mono"
    const val RUBIK = "rubik"
    const val DM_SANS = "dm_sans"

    val allIds = listOf(PRESET, GOOGLE_SANS, INTER, OUTFIT, PLUS_JAKARTA, JETBRAINS_MONO, RUBIK, DM_SANS)
}

object ClockTextAlignment {
    const val LEFT = "left"
    const val CENTER = "center"
    const val RIGHT = "right"

    val allModes = listOf(LEFT, CENTER, RIGHT)
}

object FolderIconColorOverride {
    const val DEFAULT = "default"
    const val WHITE = "white"
    const val BLACK = "black"

    val allModes = listOf(DEFAULT, WHITE, BLACK)
}

@Immutable
@JsonClass(generateAdapter = true)
data class HomeItemPosition(
    val xDp: Float = 0f,
    val yDp: Float = 0f,
    val pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
)

object DualButtonIconKey {
    const val AUTO = "auto"
    const val BOLT = "bolt"
    const val DOT = "dot"
    const val APPS = "apps"
    const val COMPASS = "compass"
    const val SPARK = "spark"
    const val SEARCH = "search"
    const val PHONE = "phone"
    const val CAMERA = "camera"
    const val TERMINAL = "terminal"

    val allKeys = listOf(AUTO, BOLT, DOT, APPS, COMPASS, SPARK, SEARCH, PHONE, CAMERA, TERMINAL)
}

object RadialFanDefaults {
    const val MIN_TIER_SLIDE_DISTANCE_DP = 20f
    const val MAX_TIER_SLIDE_DISTANCE_DP = 56f
    const val DEFAULT_TIER_SLIDE_DISTANCE_DP = 34f
}

object EdgePanelDefaults {
    const val MAX_APPS = 16
    const val MIN_HANDLE_WIDTH_DP = 4f
    const val MAX_HANDLE_WIDTH_DP = 20f
    const val DEFAULT_HANDLE_WIDTH_DP = 8f
    const val MIN_HANDLE_HEIGHT_FRACTION = 0.12f
    const val MAX_HANDLE_HEIGHT_FRACTION = 0.65f
    const val DEFAULT_HANDLE_HEIGHT_FRACTION = 0.28f
    const val MIN_HANDLE_OFFSET_Y_FRACTION = 0.15f
    const val MAX_HANDLE_OFFSET_Y_FRACTION = 0.85f
    const val DEFAULT_HANDLE_OFFSET_Y_FRACTION = 0.5f
    const val DEFAULT_HANDLE_OPACITY = 0.45f
}

object FolderPopupLayout {
    const val LIST = "list"
    const val TILE = "tile"

    val allModes = listOf(LIST, TILE)
}

object FolderPopupDefaults {
    const val DEFAULT_LAYOUT = FolderPopupLayout.TILE
    const val DEFAULT_TILE_COLUMNS = 4
    const val DEFAULT_SHOW_LABELS = true
    const val DEFAULT_OPACITY = 0.75f
    const val MIN_OPACITY = 0.0f
    const val MAX_OPACITY = 1.0f
}

@Immutable
@JsonClass(generateAdapter = true)
data class FolderQuickSlot(
    val id: String,
    val type: String, // TYPE_APP or TYPE_CONTACT
    val appComponentKey: String? = null,
    val appPackageName: String? = null,
    val appLabel: String? = null,
    val contactLookupKey: String? = null,
    val contactId: Long? = null,
    val contactDisplayName: String? = null,
    val contactPhoneNumber: String? = null,
    val contactInitials: String? = null,
    val contactPhotoUri: String? = null,
) {
    companion object {
        const val TYPE_APP = "app"
        const val TYPE_CONTACT = "contact"
        const val MAX_SLOTS = 4

        fun forApp(app: AppItem): FolderQuickSlot = FolderQuickSlot(
            id = "app_${app.componentKey}",
            type = TYPE_APP,
            appComponentKey = app.componentKey,
            appPackageName = app.packageName,
            appLabel = app.label,
        )

        fun forContact(contact: DeviceContact, initials: String): FolderQuickSlot = FolderQuickSlot(
            id = "contact_${contact.lookupKey.ifBlank { contact.contactId.toString() }}",
            type = TYPE_CONTACT,
            contactLookupKey = contact.lookupKey,
            contactId = contact.contactId,
            contactDisplayName = contact.displayName,
            contactPhoneNumber = contact.phoneNumbers.firstOrNull(),
            contactInitials = initials,
            contactPhotoUri = contact.photoUri,
        )
    }

    val isApp: Boolean
        get() = type == TYPE_APP && !appComponentKey.isNullOrBlank()

    val isContact: Boolean
        get() = type == TYPE_CONTACT && (!contactLookupKey.isNullOrBlank() || contactId != null)

    val isValid: Boolean
        get() = id.isNotBlank() && (isApp || isContact)
}

fun List<FolderQuickSlot>.normalizeQuickSlots(): List<FolderQuickSlot> =
    filter { it.isValid }
        .distinctBy { it.id }
        .take(FolderQuickSlot.MAX_SLOTS)

@Immutable
@JsonClass(generateAdapter = true)
data class AppFolder(
    val id: String,
    val name: String,
    val pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
    val iconKey: String = FolderIconKey.DEFAULT,
    val iconColorArgb: Long? = null,
    val followGlobalColor: Boolean = true,
    val iconPackPackage: String? = null,
    val iconPackDrawable: String? = null,
    val topWidget: WidgetSlotConfig? = null,
    val appKeys: List<String> = emptyList(),
    val quickSlots: List<FolderQuickSlot> = emptyList(),
    val offsetXdp: Float? = null,
    val offsetYdp: Float? = null,
    val showOnDesktop: Boolean = true,
    val showInRadialFan: Boolean = true,
)

object FolderIconKey {
    const val DEFAULT = "folder"
    const val MUSIC = "music"
    const val MEDIA = "media"
    const val HOME = "home"
    const val SOCIAL = "social"
    const val SHOPPING = "shopping"
    const val WELLNESS = "wellness"
    const val FINANCE = "finance"
    const val TOOLS = "tools"
    const val WORK = "work"
    const val GAMES = "games"
    const val CAMERA = "camera"
    const val NEWS = "news"
    const val TRAVEL = "travel"
    const val FOOD = "food"
    const val FITNESS = "fitness"
    const val READING = "reading"
    const val CHAT = "chat"
    const val MAIL = "mail"
    const val CLOUD = "cloud"
    const val HEART = "heart"
    const val STAR = "star"
    const val SECURITY = "security"
    const val CODE = "code"
    const val UTILITIES_WRENCH_SLIDER = "utilities_wrench_slider"
    const val HEALTH_ECG = "health_ecg"
    const val ENTERTAINMENT_HEADPHONES = "entertainment_headphones"
    const val SOCIAL_CHAT_BUBBLES = "social_chat_bubbles"
    const val SOCIAL_DUAL_USERS = "social_dual_users"
    const val FINANCE_BANK_CARD = "finance_bank_card"
    const val FINANCE_CARDS_GROWTH = "finance_cards_growth"
    const val WORK_BRIEFCASE_OUTLINE = "work_briefcase_outline"
    const val WORK_DOCUMENT_FOLDER = "work_document_folder"
    const val CALENDAR = "calendar"

    val allKeys = listOf(
        UTILITIES_WRENCH_SLIDER,
        HEALTH_ECG,
        ENTERTAINMENT_HEADPHONES,
        SOCIAL_CHAT_BUBBLES,
        SOCIAL_DUAL_USERS,
        FINANCE_BANK_CARD,
        FINANCE_CARDS_GROWTH,
        WORK_BRIEFCASE_OUTLINE,
        WORK_DOCUMENT_FOLDER,
        CALENDAR,
        MUSIC,
        HOME,
        SOCIAL,
        SHOPPING,
        WELLNESS,
        FINANCE,
        TOOLS,
        WORK,
        MEDIA,
        GAMES,
        CAMERA,
        NEWS,
        TRAVEL,
        FOOD,
        FITNESS,
        READING,
        CHAT,
        MAIL,
        CLOUD,
        HEART,
        STAR,
        SECURITY,
        CODE,
        DEFAULT,
    )
}

object UnifiedVeilColorScale {
    // Smooth full-spectrum scale spanning pure White (0f) through vivid hues down to pure Black (1f)
    val stops: List<Color> = listOf(
        Color(0xFFFFFFFF), // Pure White (0f)
        Color(0xFF9CE7FF), // Ice Cyan
        Color(0xFF76A9FF), // Sky Blue
        Color(0xFFB388FF), // Lavender
        Color(0xFFFF80B5), // Rose Pink
        Color(0xFFFF6B6B), // Coral Red
        Color(0xFFFFB84D), // Warm Amber
        Color(0xFFFFEC6E), // Soft Yellow
        Color(0xFF7BE8A6), // Mint Green
        Color(0xFF2B313C), // Deep Slate
        Color(0xFF000000), // Pure Black (1f)
    )

    fun sampleColor(fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        if (stops.size <= 1) return stops.firstOrNull() ?: Color.White
        val scaled = t * (stops.size - 1)
        val index = scaled.toInt().coerceIn(0, stops.lastIndex - 1)
        val localT = (scaled - index).coerceIn(0f, 1f)
        return lerp(stops[index], stops[index + 1], localT)
    }

    fun sampleArgb(fraction: Float): Long =
        sampleColor(fraction).toArgb().toLong() and 0xFFFFFFFFL

    fun fractionForArgb(argb: Long?): Float? {
        val target = argb?.let { Color(it.toInt()) } ?: return null
        var bestT = 0f
        var bestDistSq = Float.MAX_VALUE
        val steps = 400
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val c = sampleColor(t)
            val dr = c.red - target.red
            val dg = c.green - target.green
            val db = c.blue - target.blue
            val distSq = dr * dr + dg * dg + db * db
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestT = t
            }
        }
        return bestT
    }

    fun colorFromArgb(argb: Long?): Color? =
        argb?.let { Color(it.toInt()) }

    fun formatHexRgb(color: Color): String {
        val rgb = color.toArgb() and 0xFFFFFF
        return "#%06X".format(rgb)
    }

    fun parseHexColorArgb(input: String): Long? {
        val cleaned = input.trim().removePrefix("#").uppercase()
        if (cleaned.length != 6) return null
        if (!cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
        val rgb = cleaned.toLongOrNull(16) ?: return null
        return 0xFF000000L or rgb
    }

    private val anchorNames: List<Pair<Color, String>> = listOf(
        Color(0xFFFFFFFF) to "Pure White",
        Color(0xFF9CE7FF) to "Ice Cyan",
        Color(0xFF76A9FF) to "Sky Blue",
        Color(0xFFB388FF) to "Lavender",
        Color(0xFFFF80B5) to "Rose Pink",
        Color(0xFFFF6B6B) to "Coral Red",
        Color(0xFFFFB84D) to "Warm Amber",
        Color(0xFFFFEC6E) to "Soft Yellow",
        Color(0xFF7BE8A6) to "Mint Green",
        Color(0xFF2B313C) to "Deep Slate",
        Color(0xFF000000) to "Pure Black",
    )

    fun describeColorName(color: Color): String {
        var nearestName: String? = null
        var nearestDistSq = Float.MAX_VALUE
        for ((anchor, name) in anchorNames) {
            val dr = color.red - anchor.red
            val dg = color.green - anchor.green
            val db = color.blue - anchor.blue
            val d2 = dr * dr + dg * dg + db * db
            if (d2 < nearestDistSq) {
                nearestDistSq = d2
                nearestName = name
            }
        }
        if (nearestName != null && nearestDistSq < 0.012f) {
            return nearestName
        }

        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val value = hsv[2]

        if (value <= 0.06f) return "Pure Black"
        if (sat <= 0.10f) {
            return when {
                value >= 0.94f -> "Off White"
                value >= 0.72f -> "Silver Gray"
                value >= 0.42f -> "Slate Gray"
                value >= 0.18f -> "Charcoal"
                else -> "Obsidian"
            }
        }
        if (sat <= 0.28f && value < 0.35f) {
            return if (hue in 110f..195f) "Dark Sage" else "Deep Slate"
        }

        val baseHue = when {
            hue < 15f || hue >= 345f -> "Red"
            hue < 38f -> "Amber"
            hue < 62f -> "Yellow"
            hue < 100f -> "Lime"
            hue < 155f -> "Green"
            hue < 195f -> "Cyan"
            hue < 245f -> "Blue"
            hue < 285f -> "Violet"
            hue < 325f -> "Magenta"
            else -> "Rose"
        }

        return when {
            value < 0.35f -> "Dark $baseHue"
            value < 0.55f && sat < 0.55f -> "Muted $baseHue"
            sat < 0.38f && value > 0.78f -> "Soft $baseHue"
            baseHue == "Green" && sat in 0.35f..0.65f && value > 0.65f -> "Mint Green"
            baseHue == "Cyan" && value > 0.78f -> "Ice Cyan"
            baseHue == "Red" && value > 0.80f -> "Coral Red"
            else -> baseHue
        }
    }
}

object FolderIconPalette {
    const val BLACK_ARGB: Long = 0xFF000000

    val presets: List<Long> = listOf(
        0xFF82B1FF,
        0xFFF3F6FA,
        0xFF9CE7FF,
        0xFF80E2B5,
        0xFFFFD180,
        0xFFFF8A80,
        0xFFC5B3FF,
        0xFFFF9EBB,
        BLACK_ARGB,
    )

    fun colorFromArgb(argb: Long?, fallback: Color): Color =
        argb?.let { Color(it.toInt()) } ?: fallback
}

@Immutable
data class MusicPlaybackState(
    val isPlaying: Boolean = false,
    val hasActiveSession: Boolean = false,
    val activePackageName: String? = null,
    val mediaTitle: String? = null,
    val mediaArtist: String? = null,
    val artwork: ImageBitmap? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val positionUpdateElapsedMs: Long = 0L,
    val updatedAt: Long = 0L,
)

object NotificationPreviewPrivacy {
    const val FULL = "full"
    const val APP_NAME_ONLY = "app_name_only"
    const val DOT_ONLY = "dot_only"

    val allModes = listOf(FULL, APP_NAME_ONLY, DOT_ONLY)
}

@Immutable
data class IconPackInfo(
    val packageName: String,
    val label: String,
)

@Immutable
@JsonClass(generateAdapter = true)
data class CustomAppIconOverride(
    val packPackage: String,
    val drawableName: String,
)

object HomeDoubleTapAction {
    const val LOCK_SCREEN = "lock_screen"
    const val APP_DRAWER = "app_drawer"
    const val QUICK_SETTINGS = "quick_settings"
    const val NONE = "none"

    val allModes = listOf(LOCK_SCREEN, APP_DRAWER, QUICK_SETTINGS, NONE)
}

object BackTapAction {
    const val NONE = "none"
    const val TOGGLE_FLASHLIGHT = "toggle_flashlight"
    const val TAKE_SCREENSHOT = "take_screenshot"
    const val OPEN_APP = "open_app"
    const val PLAY_PAUSE_MEDIA = "play_pause_media"
    const val SKIP_MEDIA_FORWARD = "skip_media_forward"

    val allModes = listOf(
        NONE,
        TOGGLE_FLASHLIGHT,
        TAKE_SCREENSHOT,
        OPEN_APP,
        PLAY_PAUSE_MEDIA,
        SKIP_MEDIA_FORWARD,
    )
}

enum class BackTapTolerance(
    val key: String,
    val peakFloorFactor: Float,
    val minPeakFloorClampMps2: Float,
    val minIntervalFactor: Float,
    val minIntervalFloorMs: Float,
    val maxIntervalFactor: Float,
    val maxIntervalBonusMs: Float,
    val maxIntervalCapMs: Float,
    val defaultMinIntervalMs: Long,
    val defaultMaxIntervalMs: Long,
    val maxPulseWidthMs: Long,
    val minQuietValleyMs: Long,
    val minJerkMps3: Float,
    val gyroCeilingRadPerSec: Float,
    val motionEnergyCeilingMps2: Float,
    val motionDutyCeiling: Float,
    val motionLockoutMs: Long,
    val refractoryCooldownMs: Long,
    val minZRatio: Float,
) {
    STRICT(
        key = "strict",
        peakFloorFactor = 0.65f,
        minPeakFloorClampMps2 = 1.15f,
        minIntervalFactor = 0.58f,
        minIntervalFloorMs = 105f,
        maxIntervalFactor = 1.55f,
        maxIntervalBonusMs = 150f,
        maxIntervalCapMs = 650f,
        defaultMinIntervalMs = 105L,
        defaultMaxIntervalMs = 480L,
        maxPulseWidthMs = 175L,
        minQuietValleyMs = 15L,
        minJerkMps3 = 35f,
        gyroCeilingRadPerSec = 2.2f,
        motionEnergyCeilingMps2 = 1.15f,
        motionDutyCeiling = 0.55f,
        motionLockoutMs = 700L,
        refractoryCooldownMs = 1000L,
        minZRatio = 0.30f,
    ),
    BALANCED(
        key = "balanced",
        peakFloorFactor = 0.55f,
        minPeakFloorClampMps2 = 0.95f,
        minIntervalFactor = 0.50f,
        minIntervalFloorMs = 95f,
        maxIntervalFactor = 1.75f,
        maxIntervalBonusMs = 210f,
        maxIntervalCapMs = 750f,
        defaultMinIntervalMs = 95L,
        defaultMaxIntervalMs = 560L,
        maxPulseWidthMs = 205L,
        minQuietValleyMs = 10L,
        minJerkMps3 = 25f,
        gyroCeilingRadPerSec = 2.8f,
        motionEnergyCeilingMps2 = 1.65f,
        motionDutyCeiling = 0.65f,
        motionLockoutMs = 450L,
        refractoryCooldownMs = 750L,
        minZRatio = 0.20f,
    ),
    RELAXED(
        key = "relaxed",
        peakFloorFactor = 0.45f,
        minPeakFloorClampMps2 = 0.80f,
        minIntervalFactor = 0.45f,
        minIntervalFloorMs = 90f,
        maxIntervalFactor = 2.00f,
        maxIntervalBonusMs = 260f,
        maxIntervalCapMs = 850f,
        defaultMinIntervalMs = 90L,
        defaultMaxIntervalMs = 650L,
        maxPulseWidthMs = 235L,
        minQuietValleyMs = 5L,
        minJerkMps3 = 15f,
        gyroCeilingRadPerSec = 3.4f,
        motionEnergyCeilingMps2 = 2.40f,
        motionDutyCeiling = 0.78f,
        motionLockoutMs = 250L,
        refractoryCooldownMs = 500L,
        minZRatio = 0.10f,
    );

    companion object {
        val allKeys: List<String> = entries.map { it.key }

        fun fromKey(key: String?): BackTapTolerance =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

@Immutable
@JsonClass(generateAdapter = true)
data class BackTapCalibrationProfile(
    val tapCount: Int,
    val tapPeaksMps2: List<Float>,
    val avgPeakMps2: Float,
    val minPeakMps2: Float,
    val avgIntervalMs: Float,
    val avgPulseWidthMs: Float,
    val avgQuietGapMs: Float,
    val avgJerkMps3: Float,
    val calibratedAtMs: Long = 0L,
) {
    fun isValidFor(expectedTapCount: Int): Boolean {
        return tapCount == expectedTapCount &&
            tapPeaksMps2.size == expectedTapCount &&
            tapPeaksMps2.all { it.isFinite() && it > 0.25f && it <= 100f } &&
            avgPeakMps2.isFinite() && avgPeakMps2 > 0.25f &&
            minPeakMps2.isFinite() && minPeakMps2 > 0.25f &&
            avgIntervalMs.isFinite() && avgIntervalMs in 60f..1000f &&
            avgPulseWidthMs.isFinite() && avgPulseWidthMs in 4f..350f &&
            avgQuietGapMs.isFinite() && avgQuietGapMs in 0f..900f &&
            avgJerkMps3.isFinite() && avgJerkMps3 >= 0f
    }
}

object BackTapDefaults {
    const val DEFAULT_ENABLED = false
    const val DEFAULT_TOLERANCE = "balanced"
    const val DEFAULT_HAPTIC_ENABLED = true
    const val DEFAULT_DOUBLE_ACTION = BackTapAction.TOGGLE_FLASHLIGHT
    const val DEFAULT_TRIPLE_ACTION = BackTapAction.NONE

    // Safe built-in fallback baseline when a gesture has not been calibrated yet
    const val DEFAULT_PEAK_BASELINE_MPS2 = 3.6f
    const val DEFAULT_INTERVAL_MS = 260f
    const val DEFAULT_PULSE_WIDTH_MS = 85f
    const val DEFAULT_QUIET_GAP_MS = 28f
    const val DEFAULT_JERK_MPS3 = 115f
}

object ContactBubbleFilterMode {
    const val FAVORITES = "favorites"
    const val ALL = "all"
    const val SELECTED = "selected"

    val allModes = listOf(FAVORITES, ALL, SELECTED)
}

object QuickReplyBubbleDefaults {
    const val DEFAULT_ANCHOR_X_FRACTION = 1.0f
    const val DEFAULT_ANCHOR_Y_FRACTION = 0.57f
}

enum class BedtimeSpotifySwipeSlot(
    val index: Int,
    val key: String,
) {
    TAP(0, "tap"),
    DOUBLE_TAP(1, "double_tap"),
    SWIPE_UP(2, "swipe_up"),
    SWIPE_LEFT(3, "swipe_left"),
    SWIPE_DOWN(4, "swipe_down"),
    SWIPE_RIGHT(5, "swipe_right");

    companion object {
        val orderedSlots: List<BedtimeSpotifySwipeSlot> = entries.sortedBy { it.index }

        fun fromIndex(index: Int): BedtimeSpotifySwipeSlot? =
            entries.firstOrNull { it.index == index }

        fun fromKey(key: String): BedtimeSpotifySwipeSlot? =
            entries.firstOrNull { it.key == key }
    }
}

object BedtimeSpotifyDefaults {
    const val SPOTIFY_PACKAGE_NAME = "com.spotify.music"
    const val CLIENT_ID = "00986aa9b63b4ca5bdda53331c065bbc"
    const val REDIRECT_URI = "veillauncher://callback"
    const val SLOT_COUNT = 6
    const val MAX_PLAYLISTS = SLOT_COUNT

    private val openSpotifyShareRegex = Regex(
        pattern = "open\\.spotify\\.com/(?:intl-[a-z]{2}/)?(track|album|artist|playlist|show|episode)/([A-Za-z0-9]+)",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    /**
     * Normalizes a Spotify share URL or URI:
     * - Trims whitespace and returns existing `spotify:` URIs unchanged.
     * - Converts `open.spotify.com/(intl-xx/)?(track|album|artist|playlist|show|episode)/<id>`
     *   links (stripping `?si=`, `&utm_source=`, `&sci=` query params) into `spotify:<type>:<id>`.
     * - Otherwise falls back to `trimmed.substringBefore("?")` so shortlinks (e.g. `spotify.link`) keep working.
     */
    fun normalizeSpotifyUri(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("spotify:", ignoreCase = true)) {
            return trimmed
        }
        openSpotifyShareRegex.find(trimmed)?.let { match ->
            val type = match.groupValues[1].lowercase()
            val id = match.groupValues[2]
            return "spotify:$type:$id"
        }
        return trimmed.substringBefore("?")
    }

    /**
     * Migrates legacy (unslotted) playlist lists into slots 0..3 (leaving 4..5 empty) and
     * preserves explicitly assigned unique slot indices in 0 until SLOT_COUNT.
     */
    fun normalizePlaylistSlots(rawPlaylists: List<SpotifySleepPlaylist>): List<SpotifySleepPlaylist> {
        if (rawPlaylists.isEmpty()) return emptyList()

        val occupied = arrayOfNulls<SpotifySleepPlaylist>(SLOT_COUNT)
        val unslotted = mutableListOf<SpotifySleepPlaylist>()
        val seenIds = mutableSetOf<String>()

        for (item in rawPlaylists) {
            val cleanName = item.name.trim()
            val normalizedUri = normalizeSpotifyUri(item.spotifyUri).takeIf { it.isNotEmpty() } ?: continue
            if (cleanName.isEmpty() || !seenIds.add(item.id)) continue
            val sanitized = item.copy(
                name = cleanName,
                spotifyUri = normalizedUri,
            )
            val rawSlot = sanitized.slotIndex
            if (rawSlot != null && rawSlot in 0 until SLOT_COUNT && occupied[rawSlot] == null) {
                occupied[rawSlot] = sanitized.copy(slotIndex = rawSlot)
            } else {
                unslotted.add(sanitized.copy(slotIndex = null))
            }
        }

        var nextFree = 0
        for (item in unslotted) {
            while (nextFree < SLOT_COUNT && occupied[nextFree] != null) {
                nextFree++
            }
            if (nextFree >= SLOT_COUNT) break
            occupied[nextFree] = item.copy(slotIndex = nextFree)
            nextFree++
        }

        return occupied.filterNotNull()
    }

    /**
     * Expands saved playlists into a fixed 6-element list aligned with [BedtimeSpotifySwipeSlot].
     */
    fun toFixedSlots(rawPlaylists: List<SpotifySleepPlaylist>): List<SpotifySleepPlaylist?> {
        val slots = MutableList<SpotifySleepPlaylist?>(SLOT_COUNT) { null }
        normalizePlaylistSlots(rawPlaylists).forEach { playlist ->
            val idx = playlist.slotIndex ?: return@forEach
            if (idx in 0 until SLOT_COUNT) {
                slots[idx] = playlist
            }
        }
        return slots
    }
}

@Immutable
@JsonClass(generateAdapter = true)
data class SpotifySleepPlaylist(
    val id: String,
    val name: String,
    val spotifyUri: String,
    val slotIndex: Int? = null,
)

object HealthEdgeSide {
    const val LEFT = "LEFT"
    const val RIGHT = "RIGHT"

    val allSides = listOf(LEFT, RIGHT)
}

enum class HealthMetricType(val key: String) {
    STEPS("steps"),
    HEART_RATE("heart_rate"),
    SLEEP("sleep"),
    ACTIVE_CALORIES("active_calories"),
    DISTANCE("distance");

    companion object {
        val allKeys: List<String> = entries.map { it.key }
        fun fromKey(key: String): HealthMetricType? = entries.firstOrNull { it.key == key }
    }
}

object HealthEdgePillDefaults {
    const val DEFAULT_ENABLED = true
    const val DEFAULT_SIDE = HealthEdgeSide.RIGHT
    const val DEFAULT_OFFSET_Y_FRACTION = 0.22f
    const val MIN_OFFSET_Y_FRACTION = 0.05f
    const val MAX_OFFSET_Y_FRACTION = 0.88f
    const val DEFAULT_STEP_GOAL = 10_000
    const val MIN_STEP_GOAL = 1_000
    const val MAX_STEP_GOAL = 30_000
    const val DEFAULT_CALORIE_GOAL = 500
    const val MIN_CALORIE_GOAL = 100
    const val MAX_CALORIE_GOAL = 3_000
    val DEFAULT_METRICS: List<String> = listOf(
        HealthMetricType.STEPS.key,
        HealthMetricType.HEART_RATE.key,
        HealthMetricType.SLEEP.key,
    )
}

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

@Immutable
data class HealthMetricsSnapshot(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val grantedPermissions: Set<String> = emptySet(),
    val hasAnyReadPermission: Boolean = false,
    val stepsToday: Long? = null,
    val latestHeartRateBpm: Long? = null,
    val sleepDurationMinutes: Long? = null,
    val activeCaloriesKcal: Double? = null,
    val distanceKm: Double? = null,
    val isLoading: Boolean = false,
    val lastUpdatedMs: Long = 0L,
)

@Immutable
data class PlacePredictionItem(
    val placeId: String,
    val fullText: String,
    val mainText: String,
    val secondaryText: String,
)

@Immutable
data class DeviceContact(
    val contactId: Long,
    val lookupKey: String,
    val displayName: String,
    val phoneNumbers: List<String> = emptyList(),
    val normalizedNumbers: Set<String> = emptySet(),
    val isStarred: Boolean = false,
    val photoUri: String? = null,
    val photoBitmap: ImageBitmap? = null,
)

@Immutable
data class ContactBubbleThread(
    val threadId: String,
    val contactKey: String,
    val senderName: String,
    val initials: String,
    val photoBitmap: ImageBitmap? = null,
    val messageText: String,
    val timestampMs: Long,
    val unreadCount: Int,
    val latestSbnKey: String,
    val sbnKeys: List<String>,
    val packageName: String,
    val hasMarkAsReadAction: Boolean = false,
    val conversationIds: Set<String> = emptySet(),
    val hasReplyAction: Boolean = latestSbnKey.isNotBlank() || sbnKeys.any { it.isNotBlank() },
    val replyChannelName: String? = null,
) {
    fun hasActiveNotification(): Boolean =
        unreadCount > 0 || sbnKeys.isNotEmpty() || latestSbnKey.isNotBlank() || hasReplyAction
}

@Immutable
data class LauncherPreferences(
    val pages: List<HomePage> = listOf(HomePageDefaults.defaultPage()),
    val favoriteAppKeys: List<String> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val headerWidgets: List<WidgetSlotConfig> = emptyList(),
    val builtInHeaderStackedPages: List<StackedWidgetPage> = emptyList(),
    val builtInHeaderStackable: Boolean = true,
    val showBuiltInClock: Boolean = true,
    val showBuiltInWeather: Boolean = true,
    val clockStyleId: String = ClockStyleId.STACKED_OVERLAP,
    val clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    val clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    val analogForecastStyle: String = AnalogForecastStyleId.MINIMALIST_BATON,
    val showClockAlarm: Boolean = true,
    val showClockBattery: Boolean = true,
    val headerTopOffsetDp: Float = 0f,
    val builtInHeaderOffsetXDp: Float = 0f,
    val builtInHeaderWidthFraction: Float = 1.0f,
    val folderSectionOffsetDp: Float = 12f,
    val showMusicPlayerOnHome: Boolean = true,
    val musicPlayerOffsetXdp: Float? = null,
    val musicPlayerOffsetYdp: Float? = null,
    val musicAppKey: String? = null,
    val showFolderLabels: Boolean = true,
    val hideDesktopFolders: Boolean = false,
    val folderPopupLayout: String = FolderPopupDefaults.DEFAULT_LAYOUT,
    val folderPopupShowLabels: Boolean = FolderPopupDefaults.DEFAULT_SHOW_LABELS,
    val drawerShowAppNames: Boolean = true,
    val folderPopupOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    val globalFolderColorArgb: Long? = null,
    val appIconColorArgb: Long? = null,
    val labelFontColorArgb: Long? = null,
    val favoriteAppPositions: Map<String, HomeItemPosition> = emptyMap(),
    val customAppLabels: Map<String, String> = emptyMap(),
    val customAppIcons: Map<String, CustomAppIconOverride> = emptyMap(),
    val menuIconScale: Float = 1.0f,
    val useMonochromeIcons: Boolean = true,
    val useFilledColorIcons: Boolean = false,
    val useVeilGlassIcons: Boolean = false,
    val iconPackPackage: String? = null,
    val showSystemBars: Boolean = false,
    val headerFontScale: Float = 1.0f,
    val primaryButtonAppKey: String? = null,
    val doubleTapButtonAppKey: String? = null,
    val secondaryButtonAppKey: String? = null,
    val buttonSwipeLeftAppKey: String? = null,
    val buttonSwipeDownAppKey: String? = null,
    val buttonSwipeRightAppKey: String? = null,
    val dualButtonIconKey: String = DualButtonIconKey.AUTO,
    val actionButtonHorizontalBias: Float = 1.0f,
    val actionButtonVerticalBias: Float = 1.0f,
    val actionButtonHapticEnabled: Boolean = true,
    val miniSearchOrbEnabled: Boolean = true,
    val miniSearchOrbHorizontalBias: Float? = null,
    val miniSearchOrbVerticalBias: Float? = null,
    val radialTierSlideDistanceDp: Float = RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
    val radialFanClearSystemShade: Boolean = true,
    val actionButtonDynamicColor: Boolean = false,
    val actionButtonColorArgb: Long? = null,
    val actionButtonIconColorArgb: Long? = null,
    val globalFontFamily: String = "Google Sans",
    val globalFontScale: Float = 1.0f,
    val clockPrimaryFontScale: Float = 1.0f,
    val clockSecondaryFontScale: Float = 1.0f,
    val clockPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    val clockSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    val clockTextAlignment: String = ClockTextAlignment.LEFT,
    val clockDarkTranslucent: Boolean = false,
    val clockWidgetColorArgb: Long? = null,
    val widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    val clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    val builtInHeaderBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    val weatherFourDayBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    val showWeatherCityName: Boolean = false,
    val showWeatherTopScrim: Boolean = true,
    val useFahrenheit: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val appBubbleNotificationBoxEnabled: Boolean = true,
    val notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    val dynamicWeatherWallpaperEnabled: Boolean = true,
    val surfaceStyle: String = SurfaceStyleId.AUTO_GLASS,
    val adaptiveNightContrastEnabled: Boolean = true,
    val adaptiveContrastBrightnessThresholdPercent: Int = 16,
    val autoOpenDrawerKeyboard: Boolean = false,
    val edgePanelEnabled: Boolean = false,
    val edgePanelAppKeys: List<String> = emptyList(),
    val edgePanelHandleWidthDp: Float = EdgePanelDefaults.DEFAULT_HANDLE_WIDTH_DP,
    val edgePanelHandleHeightFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_HEIGHT_FRACTION,
    val edgePanelHandleOffsetYFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_OFFSET_Y_FRACTION,
    val edgePanelHandleOpacity: Float = EdgePanelDefaults.DEFAULT_HANDLE_OPACITY,
    val edgePanelAutoHideIdle: Boolean = false,
    val homeWallpaperSpec: WallpaperSlotSpec = WallpaperSlotSpec(),
    val lockWallpaperSpec: WallpaperSlotSpec = WallpaperSlotSpec(),
    val wallpaperHubState: WallpaperHubState = WallpaperHubState(),
    val photoShuffleTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val videoShuffleTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val homeDirectOverrideUri: String? = null,
    val lockDirectOverrideUri: String? = null,
    val homeDoubleTapAction: String = HomeDoubleTapAction.LOCK_SCREEN,
    val backTapEnabled: Boolean = BackTapDefaults.DEFAULT_ENABLED,
    val backTapTolerance: String = BackTapDefaults.DEFAULT_TOLERANCE,
    val backTapDoubleProfile: BackTapCalibrationProfile? = null,
    val backTapTripleProfile: BackTapCalibrationProfile? = null,
    val backTapDoubleAction: String = BackTapDefaults.DEFAULT_DOUBLE_ACTION,
    val backTapDoubleAppPackage: String? = null,
    val backTapTripleAction: String = BackTapDefaults.DEFAULT_TRIPLE_ACTION,
    val backTapTripleAppPackage: String? = null,
    val backTapHapticEnabled: Boolean = BackTapDefaults.DEFAULT_HAPTIC_ENABLED,
    val quickReplyBubblesEnabled: Boolean = false,
    val quickReplyAllowedFilter: String = ContactBubbleFilterMode.FAVORITES,
    val quickReplySelectedContactKeys: List<String> = emptyList(),
    val quickReplyAnchorXFraction: Float? = null,
    val quickReplyAnchorYFraction: Float? = null,
    val healthEdgePillEnabled: Boolean = HealthEdgePillDefaults.DEFAULT_ENABLED,
    val healthEdgePillSide: String = HealthEdgePillDefaults.DEFAULT_SIDE,
    val healthEdgePillOffsetYFraction: Float = HealthEdgePillDefaults.DEFAULT_OFFSET_Y_FRACTION,
    val healthEdgePillMetrics: List<String> = HealthEdgePillDefaults.DEFAULT_METRICS,
    val healthStepGoal: Int = HealthEdgePillDefaults.DEFAULT_STEP_GOAL,
    val healthCalorieGoal: Int = HealthEdgePillDefaults.DEFAULT_CALORIE_GOAL,
    val googlePlacesApiKey: String = "",
    val placesUseLocationBias: Boolean = true,
    val spotifySleepPlaylists: List<SpotifySleepPlaylist> = emptyList(),
    val defaultSpotifySleepPlaylistId: String? = null,
    val bedtimeSpotifyEnabled: Boolean = true,
    val isBedtimeSpotifyManualOverrideEnabled: Boolean = false,
    val bedtimeSpotifyOrbHorizontalBias: Float? = null,
    val bedtimeSpotifyOrbVerticalBias: Float? = null,
    val wakeUpAlarmEnabled: Boolean = false,
    val wakeUpAlarmHour: Int = 7,
    val wakeUpAlarmMinute: Int = 0,
    val activeThemeId: String = VeilThemePresetIds.FROSTED,
    val customThemes: List<VeilThemeSpec> = emptyList(),
    val activeThemeMasterEdits: VeilMasterThemeEdits? = null,
    val mediaZenEnabled: Boolean = MediaZenDefaults.DEFAULT_ENABLED,
    val mediaZenTriggerOnBluetooth: Boolean = MediaZenDefaults.DEFAULT_TRIGGER_ON_BLUETOOTH,
    val mediaZenPackages: Set<String> = MediaZenDefaults.DEFAULT_PACKAGES,
    val mediaZenExcludedBluetoothDevices: Map<String, String> = MediaZenDefaults.DEFAULT_EXCLUDED_BT_DEVICES,
    val mediaZenRuleId: String? = null,
    val gameModeEnabled: Boolean = GameModeDefaults.DEFAULT_ENABLED,
    val gameModeExtraPackages: Set<String> = GameModeDefaults.DEFAULT_EXTRA_PACKAGES,
    val gameModeZenRuleId: String? = null,
    val obsidianAccentColorArgb: Long = ObsidianWidgetDefaults.DEFAULT_ACCENT_COLOR_ARGB,
    val obsidianSurfaceMode: String = ObsidianSurfaceMode.CUSTOM_DARKNESS.name,
    val obsidianCustomDarknessAlpha: Float = ObsidianWidgetDefaults.DEFAULT_CUSTOM_DARKNESS_ALPHA,
    val obsidianFontMode: String = ObsidianFontMode.THEME.name,
    val useAmbientWidgetText: Boolean = false,
    val ambientWidgetTextOpacity: Float = 0.85f,
    val useAmbientOrbSmoke: Boolean = false,
) {
    fun toObsidianGlobalStyle(): ObsidianGlobalStyle = ObsidianGlobalStyle(
        accentColor = Color(obsidianAccentColorArgb.toInt()).copy(alpha = 1f),
        surfaceMode = ObsidianWidgetDefaults.normalizeSurfaceMode(obsidianSurfaceMode),
        customDarknessAlpha = obsidianCustomDarknessAlpha.coerceIn(0f, 1f),
        fontMode = ObsidianWidgetDefaults.normalizeFontMode(obsidianFontMode),
    )
}

object GameModeDefaults {
    const val DEFAULT_ENABLED: Boolean = true
    val DEFAULT_EXTRA_PACKAGES: Set<String> = emptySet()
    const val RULE_NAME: String = "Veil Game Mode"
    const val EXIT_COOLDOWN_MS: Long = 75_000L
}

object MediaZenDefaults {
    const val DEFAULT_ENABLED: Boolean = false
    const val DEFAULT_TRIGGER_ON_BLUETOOTH: Boolean = true
    val DEFAULT_PACKAGES: Set<String> = setOf("com.spotify.music", "com.audible.application")
    val DEFAULT_EXCLUDED_BT_DEVICES: Map<String, String> = emptyMap()
}

@JsonClass(generateAdapter = true)
data class LauncherBackupSnapshot(
    val schemaVersion: Int = 19,
    val pages: List<HomePage> = listOf(HomePageDefaults.defaultPage()),
    val favoriteAppKeys: List<String> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val headerWidgets: List<WidgetSlotConfig> = emptyList(),
    val builtInHeaderStackedPages: List<StackedWidgetPage> = emptyList(),
    val builtInHeaderStackable: Boolean = true,
    val showBuiltInClock: Boolean = true,
    val showBuiltInWeather: Boolean = true,
    val clockStyleId: String = ClockStyleId.STACKED_OVERLAP,
    val clockTimeColorMode: String = ClockTimeColorMode.DEFAULT,
    val clockOverlapLayout: String = ClockOverlapLayout.VERTICAL,
    val analogForecastStyle: String = AnalogForecastStyleId.MINIMALIST_BATON,
    val showClockAlarm: Boolean = true,
    val showClockBattery: Boolean = true,
    val headerTopOffsetDp: Float = 0f,
    val builtInHeaderOffsetXDp: Float = 0f,
    val builtInHeaderWidthFraction: Float = 1.0f,
    val folderSectionOffsetDp: Float = 12f,
    val showMusicPlayerOnHome: Boolean = true,
    val musicPlayerOffsetXdp: Float? = null,
    val musicPlayerOffsetYdp: Float? = null,
    val musicAppKey: String? = null,
    val showAppLabels: Boolean = true,
    val showFolderLabels: Boolean = true,
    val hideDesktopFolders: Boolean = false,
    val folderPopupLayout: String = FolderPopupDefaults.DEFAULT_LAYOUT,
    val folderPopupTileColumns: Int = FolderPopupDefaults.DEFAULT_TILE_COLUMNS,
    val folderPopupShowLabels: Boolean = FolderPopupDefaults.DEFAULT_SHOW_LABELS,
    val drawerShowAppNames: Boolean = true,
    val folderPopupOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    val listAlignment: String = ListAlignment.LEFT,
    val folderIconColorOverride: String = FolderIconColorOverride.DEFAULT,
    val globalFolderColorArgb: Long? = null,
    val appIconColorArgb: Long? = null,
    val labelFontColorArgb: Long? = null,
    val favoriteAppPositions: Map<String, HomeItemPosition> = emptyMap(),
    val customAppLabels: Map<String, String> = emptyMap(),
    val customAppIcons: Map<String, CustomAppIconOverride> = emptyMap(),
    val menuIconScale: Float = 1.0f,
    val useMonochromeIcons: Boolean = true,
    val useFilledColorIcons: Boolean = false,
    val useVeilGlassIcons: Boolean = false,
    val iconPackPackage: String? = null,
    val showSystemBars: Boolean = false,
    val headerFontScale: Float = 1.0f,
    val primaryButtonAppKey: String? = null,
    val doubleTapButtonAppKey: String? = null,
    val secondaryButtonAppKey: String? = null,
    val buttonSwipeLeftAppKey: String? = null,
    val buttonSwipeDownAppKey: String? = null,
    val buttonSwipeRightAppKey: String? = null,
    val dualButtonIconKey: String = DualButtonIconKey.AUTO,
    val actionButtonHorizontalBias: Float = 1.0f,
    val actionButtonVerticalBias: Float = 1.0f,
    val actionButtonHapticEnabled: Boolean = true,
    val miniSearchOrbEnabled: Boolean = true,
    val miniSearchOrbHorizontalBias: Float? = null,
    val miniSearchOrbVerticalBias: Float? = null,
    val radialTierSlideDistanceDp: Float = RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP,
    val radialFanClearSystemShade: Boolean = true,
    val actionButtonDynamicColor: Boolean = false,
    val actionButtonColorArgb: Long? = null,
    val actionButtonIconColorArgb: Long? = null,
    val globalFontFamily: String = "Google Sans",
    val globalFontScale: Float = 1.0f,
    val clockPrimaryFontScale: Float = 1.0f,
    val clockSecondaryFontScale: Float = 1.0f,
    val clockPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    val clockSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    val clockTextAlignment: String = ClockTextAlignment.LEFT,
    val clockDarkTranslucent: Boolean = false,
    val clockWidgetColorArgb: Long? = null,
    val widgetAppearanceMode: String = WidgetAppearanceMode.FOLLOW_THEME,
    val clockGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
    val builtInHeaderBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    val weatherFourDayBackgroundMode: String = WeatherWidgetBackgroundMode.GLASS,
    val showWeatherCityName: Boolean = false,
    val showWeatherTopScrim: Boolean = true,
    val useFahrenheit: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val appBubbleNotificationBoxEnabled: Boolean = true,
    val notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    val dynamicWeatherWallpaperEnabled: Boolean = true,
    val surfaceStyle: String = SurfaceStyleId.AUTO_GLASS,
    val adaptiveNightContrastEnabled: Boolean = true,
    val adaptiveContrastBrightnessThresholdPercent: Int = 16,
    val autoOpenDrawerKeyboard: Boolean = false,
    val edgePanelEnabled: Boolean = false,
    val edgePanelAppKeys: List<String> = emptyList(),
    val edgePanelHandleWidthDp: Float = EdgePanelDefaults.DEFAULT_HANDLE_WIDTH_DP,
    val edgePanelHandleHeightFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_HEIGHT_FRACTION,
    val edgePanelHandleOffsetYFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_OFFSET_Y_FRACTION,
    val edgePanelHandleOpacity: Float = EdgePanelDefaults.DEFAULT_HANDLE_OPACITY,
    val edgePanelAutoHideIdle: Boolean = false,
    val edgePanelShowOverApps: Boolean = true,
    val homeWallpaperSpec: WallpaperSlotSpec = WallpaperSlotSpec(),
    val lockWallpaperSpec: WallpaperSlotSpec = WallpaperSlotSpec(),
    val wallpaperHubState: WallpaperHubState = WallpaperHubState(),
    val homeDoubleTapAction: String = HomeDoubleTapAction.LOCK_SCREEN,
    val backTapEnabled: Boolean = BackTapDefaults.DEFAULT_ENABLED,
    val backTapTolerance: String = BackTapDefaults.DEFAULT_TOLERANCE,
    val backTapDoubleProfile: BackTapCalibrationProfile? = null,
    val backTapTripleProfile: BackTapCalibrationProfile? = null,
    val backTapDoubleAction: String = BackTapDefaults.DEFAULT_DOUBLE_ACTION,
    val backTapDoubleAppPackage: String? = null,
    val backTapTripleAction: String = BackTapDefaults.DEFAULT_TRIPLE_ACTION,
    val backTapTripleAppPackage: String? = null,
    val backTapHapticEnabled: Boolean = BackTapDefaults.DEFAULT_HAPTIC_ENABLED,
    val quickReplyBubblesEnabled: Boolean = false,
    val quickReplyAllowedFilter: String = ContactBubbleFilterMode.FAVORITES,
    val quickReplySelectedContactKeys: List<String> = emptyList(),
    val quickReplyAnchorXFraction: Float? = null,
    val quickReplyAnchorYFraction: Float? = null,
    val healthEdgePillEnabled: Boolean = HealthEdgePillDefaults.DEFAULT_ENABLED,
    val healthEdgePillSide: String = HealthEdgePillDefaults.DEFAULT_SIDE,
    val healthEdgePillOffsetYFraction: Float = HealthEdgePillDefaults.DEFAULT_OFFSET_Y_FRACTION,
    val healthEdgePillMetrics: List<String> = HealthEdgePillDefaults.DEFAULT_METRICS,
    val healthStepGoal: Int = HealthEdgePillDefaults.DEFAULT_STEP_GOAL,
    val healthCalorieGoal: Int = HealthEdgePillDefaults.DEFAULT_CALORIE_GOAL,
    val placesUseLocationBias: Boolean = true,
    val spotifySleepPlaylists: List<SpotifySleepPlaylist> = emptyList(),
    val defaultSpotifySleepPlaylistId: String? = null,
    val bedtimeSpotifyEnabled: Boolean = true,
    val isBedtimeSpotifyManualOverrideEnabled: Boolean = false,
    val bedtimeSpotifyOrbHorizontalBias: Float? = null,
    val bedtimeSpotifyOrbVerticalBias: Float? = null,
    val wakeUpAlarmEnabled: Boolean = false,
    val wakeUpAlarmHour: Int = 7,
    val wakeUpAlarmMinute: Int = 0,
    val activeThemeId: String = VeilThemePresetIds.FROSTED,
    val customThemes: List<VeilThemeSpec> = emptyList(),
    val activeThemeMasterEdits: VeilMasterThemeEdits? = null,
    val obsidianAccentColorArgb: Long = ObsidianWidgetDefaults.DEFAULT_ACCENT_COLOR_ARGB,
    val obsidianSurfaceMode: String = ObsidianSurfaceMode.CUSTOM_DARKNESS.name,
    val obsidianCustomDarknessAlpha: Float = ObsidianWidgetDefaults.DEFAULT_CUSTOM_DARKNESS_ALPHA,
    val obsidianFontMode: String = ObsidianFontMode.THEME.name,
    val useAmbientWidgetText: Boolean = false,
    val ambientWidgetTextOpacity: Float = 0.85f,
    val useAmbientOrbSmoke: Boolean = false,
)

@Immutable
data class DailyWeatherForecast(
    val weatherCode: Int,
    val temperatureMaxC: Double,
    val temperatureMinC: Double? = null,
    val precipitationProbabilityPercent: Int? = null,
    val uvIndexMax: Double? = null,
)

@Immutable
sealed interface WeatherState {
    data object NeedsPermission : WeatherState
    data object Loading : WeatherState
    @Immutable
    data class Loaded(
        val temperatureC: Double,
        val weatherCode: Int,
        val summary: String,
        val isDay: Boolean,
        val dailyForecasts: List<DailyWeatherForecast> = emptyList(),
        val windSpeedKmh: Double? = null,
        val windDirectionDegrees: Int? = null,
        val humidityPercent: Int? = null,
        val precipitationProbabilityPercent: Int? = null,
        val uvIndex: Double? = null,
        val cityName: String? = null,
        val countryCode: String? = null,
        val sunriseTimeIso: String? = null,
        val sunsetTimeIso: String? = null,
    ) : WeatherState
    data object Unavailable : WeatherState
}

enum class DrawerProfileFilter {
    ALL,
    PERSONAL,
    WORK,
}

sealed interface AppsLoadState {
    data object Loading : AppsLoadState
    data class Ready(val apps: List<AppItem>) : AppsLoadState
}

@Immutable
data class FolderNotificationItem(
    val app: AppItem,
    val message: String,
    val count: Int = 1,
)

@Immutable
data class RadialFanNotificationItem(
    val sbnKey: String,
    val packageName: String,
    val badgeKey: String,
    val app: AppItem,
    val title: String,
    val message: String,
    val timestampMs: Long,
    val conversationId: String? = null,
    val contentIntent: PendingIntent? = null,
    val groupKey: String? = null,
)

@Immutable
data class HomeFolderUi(
    val folder: AppFolder,
    val apps: List<AppItem>,
    val isExpanded: Boolean,
    val hasUnread: Boolean = false,
    val unreadBadgeKeys: Set<String> = emptySet(),
    val unreadCountsByBadgeKey: Map<String, Int> = emptyMap(),
    val unreadNotifications: List<FolderNotificationItem> = emptyList(),
)

@Immutable
data class AdaptiveNightContrastStatus(
    val brightnessFraction: Float = 1f,
    val brightnessPercent: Int = 100,
    val isLowBrightness: Boolean = false,
    val isBedtimeOrNightActive: Boolean = false,
    val wallpaperLuminance: Float = 0.25f,
    val isLightWallpaperRegion: Boolean = false,
    val isNightOverrideActive: Boolean = false,
    val adaptiveNightContrastEnabled: Boolean = true,
    val thresholdPercent: Int = 15,
)

@Immutable
data class PendingClockWidgetInsert(
    val builtInId: String,
    val label: String,
    val pageId: String = HomePageDefaults.DEFAULT_PAGE_ID,
    val offsetXdp: Float = 0f,
    val offsetYdp: Float = 0f,
    val snapshotClockStyleId: String = ClockStyleId.STACKED_OVERLAP,
    val snapshotShowClockAlarm: Boolean = true,
    val snapshotShowClockBattery: Boolean = true,
    val snapshotShowBuiltInWeather: Boolean = true,
    val snapshotPrimaryFontFamily: String = ClockFontFamilyId.PRESET,
    val snapshotSecondaryFontFamily: String = ClockFontFamilyId.PRESET,
    val snapshotTextAlignment: String = ClockTextAlignment.LEFT,
    val snapshotGlassOpacity: Float = ClockWidgetDefaults.DEFAULT_GLASS_OPACITY,
)

@Immutable
sealed interface WidgetSettingsTarget {
    data object BuiltInHeader : WidgetSettingsTarget
    data class BuiltInHeaderStackPage(val pageId: String) : WidgetSettingsTarget
    data class HeaderWidget(val slotId: String, val pageId: String? = null) : WidgetSettingsTarget
    data class FolderWidget(val folderId: String, val pageId: String? = null) : WidgetSettingsTarget
}

@Immutable
data class LauncherUiState(
    val timeText: String = "",
    val dateText: String = "",
    val weekdayShortText: String = "",
    val weekdayFullText: String = "",
    val shortDateText: String = "",
    val ordinalDateText: String = "",
    val nextAlarmText: String? = null,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val weatherState: WeatherState = WeatherState.NeedsPermission,
    val musicPlayback: MusicPlaybackState = MusicPlaybackState(),
    val musicApp: AppItem? = null,
    val appsLoadState: AppsLoadState = AppsLoadState.Loading,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val pages: List<HomePage> = listOf(HomePageDefaults.defaultPage()),
    val favoriteApps: List<AppItem> = emptyList(),
    val edgePanelApps: List<AppItem> = emptyList(),
    val homeFolders: List<HomeFolderUi> = emptyList(),
    val radialFanNotificationsByFolderId: Map<String, List<RadialFanNotificationItem>> = emptyMap(),
    val orbNotifications: List<RadialFanNotificationItem> = emptyList(),
    val isOrbNotificationBoxOpen: Boolean = false,
    val activeAlerts: List<FolderNotificationItem> = emptyList(),
    val unreadBadgeKeys: Set<String> = emptySet(),
    val unreadCountsByBadgeKey: Map<String, Int> = emptyMap(),
    val unreadMessagesByBadgeKey: Map<String, String> = emptyMap(),
    val hasAnyActiveNotification: Boolean = false,
    val hasNotificationListenerAccess: Boolean = false,
    val isNotificationAccessPromptDismissed: Boolean = false,
    val isDefaultHomeApp: Boolean = false,
    val primaryButtonApp: AppItem? = null,
    val doubleTapButtonApp: AppItem? = null,
    val secondaryButtonApp: AppItem? = null,
    val swipeLeftButtonApp: AppItem? = null,
    val swipeDownButtonApp: AppItem? = null,
    val swipeRightButtonApp: AppItem? = null,
    val hasWorkProfile: Boolean = false,
    val installedIconPacks: List<IconPackInfo> = emptyList(),
    val appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    val folderPackIcons: Map<String, ImageBitmap> = emptyMap(),
    val adaptiveContrastStatus: AdaptiveNightContrastStatus = AdaptiveNightContrastStatus(),
    val isDrawerOpen: Boolean = false,
    val isQuickSearchOpen: Boolean = false,
    val drawerSearchQuery: String = "",
    val drawerProfileFilter: DrawerProfileFilter = DrawerProfileFilter.ALL,
    val isSettingsOpen: Boolean = false,
    val settingsTargetGroupId: String? = null,
    val isClockSettingsOpen: Boolean = false,
    val editingWidgetSettingsTarget: WidgetSettingsTarget? = null,
    val editingClockWidgetSlotId: String? = null,
    val isPendingClockWidgetInsert: Boolean = false,
    val isWallpaperStyleOpen: Boolean = false,
    val pendingWallpaperDraft: PendingWallpaperDraft? = null,
    val isVeilLiveWallpaperActive: Boolean = false,
    val isWallpaperBusy: Boolean = false,
    val isEdgePanelOpen: Boolean = false,
    val editingWidgetKey: String? = null,
    val reorderingFolderId: String? = null,
    val actionButtonMoveRequestTick: Int = 0,
    val spotifyOrbMoveRequestTick: Int = 0,
    val shadeStage: Int = 0,
    val hasContactsPermission: Boolean = false,
    val deviceContacts: List<DeviceContact> = emptyList(),
    val contactBubbles: List<ContactBubbleThread> = emptyList(),
    val pinnedContactThreadsByKey: Map<String, ContactBubbleThread> = emptyMap(),
    val expandedContactBubbleId: String? = null,
    val bubbleReplyAttachments: Map<String, Uri> = emptyMap(),
    val healthMetrics: HealthMetricsSnapshot = HealthMetricsSnapshot(),
    val placePredictions: List<PlacePredictionItem> = emptyList(),
    val hasLocationPermission: Boolean = false,
    val bedtimeSpotifySlots: List<SpotifySleepPlaylist?> = List(BedtimeSpotifyDefaults.SLOT_COUNT) { null },
    val isBedtimeSpotifyDismissedForSession: Boolean = false,
    val isBedtimeSpotifySettingsOpen: Boolean = false,
    val statusMessage: String? = null,
)
