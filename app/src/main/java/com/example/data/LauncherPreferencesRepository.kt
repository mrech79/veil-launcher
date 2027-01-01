package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.model.AnalogForecastStyleId
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.ClockFontFamilyId
import com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT
import com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_MAX
import com.example.ui.theme.AMBIENT_WIDGET_TEXT_OPACITY_MIN
import com.example.ui.theme.GLOBAL_FONT_SCALE_DEFAULT
import com.example.ui.theme.GLOBAL_FONT_SCALE_MAX
import com.example.ui.theme.GLOBAL_FONT_SCALE_MIN
import com.example.ui.theme.GlobalFontFamilyId
import com.example.model.ClockOverlapLayout
import com.example.model.ClockStyleId
import com.example.model.ClockTextAlignment
import com.example.model.ClockTimeColorMode
import com.example.model.ClockWidgetDefaults
import com.example.model.ContactBubbleFilterMode
import com.example.model.CustomAppIconOverride
import com.example.model.DualButtonIconKey
import com.example.model.EdgePanelDefaults
import com.example.model.FolderIconColorOverride
import com.example.model.FolderIconKey
import com.example.model.FolderPopupDefaults
import com.example.model.FolderPopupLayout
import com.example.model.normalizeQuickSlots
import com.example.model.HomeItemPosition
import com.example.model.HomePage
import com.example.model.HomePageDefaults
import com.example.model.LauncherBackupSnapshot
import com.example.model.LauncherPreferences
import com.example.model.RemovedHomePageResult
import com.example.model.GameModeDefaults
import com.example.model.ListAlignment
import com.example.model.MediaZenDefaults
import com.example.model.NotificationPreviewPrivacy
import com.example.model.ObsidianWidgetDefaults
import com.example.model.RadialFanDefaults
import com.example.model.SpotifySleepPlaylist
import com.example.model.StackedWidgetPage
import com.example.model.SurfaceStyleId
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperTarget
import com.example.model.isRemovedBundledWallpaperUri
import com.example.model.WeatherFocusForecastMode
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetAppearanceMode
import com.example.model.WidgetSlotConfig
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilThemePresetIds
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.VeilThemeSpec
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.roundToInt

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "veil_launcher_prefs",
)

class LauncherPreferencesRepository(
    private val context: Context,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 19
        private const val LEGACY_OPEN_ORB_NOTIFICATION_BOX_KEY = "veil_action://open_orb_notification_box"
    }

    private val moshi: Moshi by lazy { Moshi.Builder().build() }
    private val stringListAdapter by lazy {
        moshi.adapter<List<String>>(
            Types.newParameterizedType(List::class.java, String::class.java),
        )
    }
    private val stringMapAdapter by lazy {
        moshi.adapter<Map<String, String>>(
            Types.newParameterizedType(Map::class.java, String::class.java, String::class.java),
        )
    }
    private val customAppIconMapAdapter by lazy {
        moshi.adapter<Map<String, CustomAppIconOverride>>(
            Types.newParameterizedType(Map::class.java, String::class.java, CustomAppIconOverride::class.java),
        )
    }
    private val folderListAdapter by lazy {
        moshi.adapter<List<AppFolder>>(
            Types.newParameterizedType(List::class.java, AppFolder::class.java),
        )
    }
    private val widgetListAdapter by lazy {
        moshi.adapter<List<WidgetSlotConfig>>(
            Types.newParameterizedType(List::class.java, WidgetSlotConfig::class.java),
        )
    }
    private val stackedPageListAdapter by lazy {
        moshi.adapter<List<StackedWidgetPage>>(
            Types.newParameterizedType(List::class.java, StackedWidgetPage::class.java),
        )
    }
    private val homePositionMapAdapter by lazy {
        moshi.adapter<Map<String, HomeItemPosition>>(
            Types.newParameterizedType(Map::class.java, String::class.java, HomeItemPosition::class.java),
        )
    }
    private val homePageListAdapter by lazy {
        moshi.adapter<List<HomePage>>(
            Types.newParameterizedType(List::class.java, HomePage::class.java),
        )
    }
    private val wallpaperSlotAdapter by lazy { moshi.adapter(WallpaperSlotSpec::class.java) }
    private val wallpaperHubStateAdapter by lazy { moshi.adapter(WallpaperHubState::class.java) }
    private val spotifySleepPlaylistListAdapter by lazy {
        moshi.adapter<List<SpotifySleepPlaylist>>(
            Types.newParameterizedType(List::class.java, SpotifySleepPlaylist::class.java),
        )
    }
    private val veilThemeListAdapter by lazy {
        moshi.adapter<List<VeilThemeSpec>>(
            Types.newParameterizedType(List::class.java, VeilThemeSpec::class.java),
        )
    }
    private val veilMasterThemeEditsAdapter by lazy { moshi.adapter(VeilMasterThemeEdits::class.java) }
    private val backTapCalibrationProfileAdapter by lazy {
        moshi.adapter(com.example.model.BackTapCalibrationProfile::class.java)
    }
    private val backupAdapter by lazy { moshi.adapter(LauncherBackupSnapshot::class.java).indent("  ") }

    private object Keys {
        val SCHEMA_VERSION = intPreferencesKey("schema_version")
        val HOME_PAGES_JSON = stringPreferencesKey("home_pages_json")
        val FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val FOLDERS_JSON = stringPreferencesKey("folders_json")
        val HEADER_WIDGETS_JSON = stringPreferencesKey("header_widgets_json")
        val BUILTIN_HEADER_STACK_JSON = stringPreferencesKey("builtin_header_stack_json")
        val BUILTIN_HEADER_STACKABLE = booleanPreferencesKey("builtin_header_stackable")
        val SHOW_BUILTIN_CLOCK = booleanPreferencesKey("show_builtin_clock")
        val SHOW_BUILTIN_WEATHER = booleanPreferencesKey("show_builtin_weather")
        val CLOCK_STYLE_ID = stringPreferencesKey("clock_style_id")
        val CLOCK_TIME_COLOR_MODE = stringPreferencesKey("clock_time_color_mode")
        val CLOCK_OVERLAP_LAYOUT = stringPreferencesKey("clock_overlap_layout")
        val ANALOG_FORECAST_STYLE = stringPreferencesKey("analog_forecast_style")
        val SHOW_CLOCK_ALARM = booleanPreferencesKey("show_clock_alarm")
        val SHOW_CLOCK_BATTERY = booleanPreferencesKey("show_clock_battery")
        val HEADER_TOP_OFFSET_DP = floatPreferencesKey("header_top_offset_dp")
        val BUILTIN_HEADER_OFFSET_X_DP = floatPreferencesKey("builtin_header_offset_x_dp")
        val BUILTIN_HEADER_WIDTH_FRACTION = floatPreferencesKey("builtin_header_width_fraction")
        val FOLDER_SECTION_OFFSET_DP = floatPreferencesKey("folder_section_offset_dp")
        val MUSIC_PLAYER_OFFSET_X_DP = floatPreferencesKey("music_player_offset_x_dp")
        val MUSIC_PLAYER_OFFSET_Y_DP = floatPreferencesKey("music_player_offset_y_dp")
        val MUSIC_APP_KEY = stringPreferencesKey("music_app_key")
        val SHOW_FOLDER_LABELS = booleanPreferencesKey("show_folder_labels")
        val FOLDER_POPUP_SHOW_LABELS = booleanPreferencesKey("folder_popup_show_labels")
        val HIDE_DESKTOP_FOLDERS = booleanPreferencesKey("hide_desktop_folders")
        val DRAWER_SHOW_APP_NAMES = booleanPreferencesKey("drawer_show_app_names")
        val FOLDER_POPUP_OPACITY = floatPreferencesKey("folder_popup_opacity")
        val FOLDER_ICON_COLOR_OVERRIDE = stringPreferencesKey("folder_icon_color_override")
        val GLOBAL_FOLDER_COLOR_ARGB = longPreferencesKey("global_folder_color_argb")
        val APP_ICON_COLOR_ARGB = longPreferencesKey("app_icon_color_argb")
        val LABEL_FONT_COLOR_ARGB = longPreferencesKey("label_font_color_argb")
        val FAVORITE_POSITIONS_JSON = stringPreferencesKey("favorite_positions_json")
        val CUSTOM_APP_LABELS_JSON = stringPreferencesKey("custom_app_labels_json")
        val CUSTOM_APP_ICONS_JSON = stringPreferencesKey("custom_app_icons_json")
        val MENU_ICON_SCALE = floatPreferencesKey("menu_icon_scale")
        val USE_MONOCHROME_ICONS = booleanPreferencesKey("use_monochrome_icons")
        val USE_FILLED_COLOR_ICONS = booleanPreferencesKey("use_filled_color_icons")
        val USE_VEIL_GLASS_ICONS = booleanPreferencesKey("use_veil_glass_icons")
        val ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val SHOW_SYSTEM_BARS = booleanPreferencesKey("show_system_bars")
        val HEADER_FONT_SCALE = floatPreferencesKey("header_font_scale")
        val PRIMARY_BUTTON_KEY = stringPreferencesKey("primary_button_key")
        val DOUBLE_TAP_BUTTON_KEY = stringPreferencesKey("double_tap_button_key")
        val SECONDARY_BUTTON_KEY = stringPreferencesKey("secondary_button_key")
        val BUTTON_SWIPE_LEFT_KEY = stringPreferencesKey("button_swipe_left_key")
        val BUTTON_SWIPE_DOWN_KEY = stringPreferencesKey("button_swipe_down_key")
        val BUTTON_SWIPE_RIGHT_KEY = stringPreferencesKey("button_swipe_right_key")
        val DUAL_BUTTON_ICON_KEY = stringPreferencesKey("dual_button_icon_key")
        val ACTION_BUTTON_HORIZONTAL_BIAS = floatPreferencesKey("action_button_horizontal_bias")
        val ACTION_BUTTON_VERTICAL_BIAS = floatPreferencesKey("action_button_vertical_bias")
        val ACTION_BUTTON_HAPTIC_ENABLED = booleanPreferencesKey("action_button_haptic_enabled")
        val ORB_NOTIFICATIONS_ON_SINGLE_TAP = booleanPreferencesKey("orb_notifications_on_single_tap")
        val MINI_SEARCH_ORB_ENABLED = booleanPreferencesKey("mini_search_orb_enabled")
        val MINI_SEARCH_ORB_HORIZONTAL_BIAS = floatPreferencesKey("mini_search_orb_horizontal_bias")
        val MINI_SEARCH_ORB_VERTICAL_BIAS = floatPreferencesKey("mini_search_orb_vertical_bias")
        val RADIAL_TIER_SLIDE_DISTANCE_DP = floatPreferencesKey("radial_tier_slide_distance_dp")
        val RADIAL_FAN_CLEAR_SYSTEM_SHADE = booleanPreferencesKey("radial_fan_clear_system_shade")
        val ACTION_BUTTON_DYNAMIC_COLOR = booleanPreferencesKey("action_button_dynamic_color")
        val ACTION_BUTTON_COLOR_ARGB = longPreferencesKey("action_button_color_argb")
        val ACTION_BUTTON_ICON_COLOR_ARGB = longPreferencesKey("action_button_icon_color_argb")
        val GLOBAL_FONT_FAMILY = stringPreferencesKey("global_font_family")
        val GLOBAL_FONT_SCALE = floatPreferencesKey("global_font_scale")
        val CLOCK_PRIMARY_FONT_SCALE = floatPreferencesKey("clock_primary_font_scale")
        val CLOCK_SECONDARY_FONT_SCALE = floatPreferencesKey("clock_secondary_font_scale")
        val CLOCK_PRIMARY_FONT_FAMILY = stringPreferencesKey("clock_primary_font_family")
        val CLOCK_SECONDARY_FONT_FAMILY = stringPreferencesKey("clock_secondary_font_family")
        val CLOCK_TEXT_ALIGNMENT = stringPreferencesKey("clock_text_alignment")
        val CLOCK_DARK_TRANSLUCENT = booleanPreferencesKey("clock_dark_translucent")
        val CLOCK_WIDGET_COLOR_ARGB = longPreferencesKey("clock_widget_color_argb")
        val WIDGET_APPEARANCE_MODE = stringPreferencesKey("widget_appearance_mode")
        val CLOCK_GLASS_OPACITY = floatPreferencesKey("clock_glass_opacity")
        val BUILTIN_HEADER_BACKGROUND_MODE = stringPreferencesKey("builtin_header_background_mode")
        val WEATHER_FOUR_DAY_BACKGROUND_MODE = stringPreferencesKey("weather_four_day_background_mode")
        val SHOW_WEATHER_CITY_NAME = booleanPreferencesKey("show_weather_city_name")
        val SHOW_WEATHER_TOP_SCRIM = booleanPreferencesKey("show_weather_top_scrim")
        val USE_AMBIENT_WIDGET_TEXT = booleanPreferencesKey("use_ambient_widget_text")
        val AMBIENT_WIDGET_TEXT_OPACITY = floatPreferencesKey("ambient_widget_text_opacity")
        val USE_AMBIENT_ORB_SMOKE = booleanPreferencesKey("use_ambient_orb_smoke")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val APP_BUBBLE_NOTIFICATION_BOX_ENABLED = booleanPreferencesKey("app_bubble_notification_box_enabled")
        val NOTIFICATION_PREVIEW_PRIVACY = stringPreferencesKey("notification_preview_privacy")
        val DYNAMIC_WEATHER_WALLPAPER_ENABLED = booleanPreferencesKey("dynamic_weather_wallpaper_enabled")
        val SURFACE_STYLE = stringPreferencesKey("surface_style")
        val ADAPTIVE_NIGHT_CONTRAST_ENABLED = booleanPreferencesKey("adaptive_night_contrast_enabled")
        val ADAPTIVE_CONTRAST_THRESHOLD_PERCENT = intPreferencesKey("adaptive_contrast_threshold_percent")
        val AUTO_OPEN_DRAWER_KEYBOARD = booleanPreferencesKey("auto_open_drawer_keyboard")
        val EDGE_PANEL_ENABLED = booleanPreferencesKey("edge_panel_enabled")
        val EDGE_PANEL_APP_KEYS_JSON = stringPreferencesKey("edge_panel_app_keys_json")
        val EDGE_PANEL_HANDLE_WIDTH_DP = floatPreferencesKey("edge_panel_handle_width_dp")
        val EDGE_PANEL_HANDLE_HEIGHT_FRACTION = floatPreferencesKey("edge_panel_handle_height_fraction")
        val EDGE_PANEL_HANDLE_OFFSET_Y_FRACTION = floatPreferencesKey("edge_panel_handle_offset_y_fraction")
        val EDGE_PANEL_AUTO_HIDE_IDLE = booleanPreferencesKey("edge_panel_auto_hide_idle")
        val HOME_WALLPAPER_SPEC_JSON = stringPreferencesKey("home_wallpaper_spec_json")
        val LOCK_WALLPAPER_SPEC_JSON = stringPreferencesKey("lock_wallpaper_spec_json")
        val WALLPAPER_HUB_STATE_JSON = stringPreferencesKey("wallpaper_hub_state_json")
        val PHOTO_SHUFFLE_TARGET = stringPreferencesKey("photo_shuffle_target")
        val VIDEO_SHUFFLE_TARGET = stringPreferencesKey("video_shuffle_target")
        val HOME_DIRECT_OVERRIDE_URI = stringPreferencesKey("home_direct_override_uri")
        val LOCK_DIRECT_OVERRIDE_URI = stringPreferencesKey("lock_direct_override_uri")
        val HOME_DOUBLE_TAP_ACTION = stringPreferencesKey("home_double_tap_action")
        val BACK_TAP_ENABLED = booleanPreferencesKey("back_tap_enabled")
        val BACK_TAP_TOLERANCE = stringPreferencesKey("back_tap_tolerance")
        val BACK_TAP_DOUBLE_PROFILE_JSON = stringPreferencesKey("back_tap_double_profile_json")
        val BACK_TAP_TRIPLE_PROFILE_JSON = stringPreferencesKey("back_tap_triple_profile_json")
        val BACK_TAP_DOUBLE_ACTION = stringPreferencesKey("back_tap_double_action")
        val BACK_TAP_DOUBLE_APP_PACKAGE = stringPreferencesKey("back_tap_double_app_package")
        val BACK_TAP_TRIPLE_ACTION = stringPreferencesKey("back_tap_triple_action")
        val BACK_TAP_TRIPLE_APP_PACKAGE = stringPreferencesKey("back_tap_triple_app_package")
        val BACK_TAP_HAPTIC_ENABLED = booleanPreferencesKey("back_tap_haptic_enabled")
        val QUICK_REPLY_BUBBLES_ENABLED = booleanPreferencesKey("quick_reply_bubbles_enabled")
        val QUICK_REPLY_ALLOWED_FILTER = stringPreferencesKey("quick_reply_allowed_filter")
        val QUICK_REPLY_SELECTED_CONTACT_KEYS_JSON = stringPreferencesKey("quick_reply_selected_contact_keys_json")
        val QUICK_REPLY_ANCHOR_X_FRACTION = floatPreferencesKey("quick_reply_anchor_x_fraction")
        val QUICK_REPLY_ANCHOR_Y_FRACTION = floatPreferencesKey("quick_reply_anchor_y_fraction")
        val HEALTH_EDGE_PILL_ENABLED = booleanPreferencesKey("health_edge_pill_enabled")
        val HEALTH_EDGE_PILL_SIDE = stringPreferencesKey("health_edge_pill_side")
        val HEALTH_EDGE_PILL_OFFSET_Y_FRACTION = floatPreferencesKey("health_edge_pill_offset_y_fraction")
        val HEALTH_EDGE_PILL_METRICS_JSON = stringPreferencesKey("health_edge_pill_metrics_json")
        val HEALTH_STEP_GOAL = intPreferencesKey("health_step_goal")
        val HEALTH_CALORIE_GOAL = intPreferencesKey("health_calorie_goal")
        val GOOGLE_PLACES_API_KEY = stringPreferencesKey("google_places_api_key")
        val PLACES_USE_LOCATION_BIAS = booleanPreferencesKey("places_use_location_bias")
        val SPOTIFY_SLEEP_PLAYLISTS_JSON = stringPreferencesKey("spotify_sleep_playlists_json")
        val DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID = stringPreferencesKey("default_spotify_sleep_playlist_id")
        val BEDTIME_SPOTIFY_ENABLED = booleanPreferencesKey("bedtime_spotify_enabled")
        val BEDTIME_SPOTIFY_MANUAL_OVERRIDE_ENABLED = booleanPreferencesKey("bedtime_spotify_manual_override_enabled")
        val BEDTIME_SPOTIFY_ORB_HORIZONTAL_BIAS = floatPreferencesKey("bedtime_spotify_orb_horizontal_bias")
        val BEDTIME_SPOTIFY_ORB_VERTICAL_BIAS = floatPreferencesKey("bedtime_spotify_orb_vertical_bias")
        val WAKE_UP_ALARM_ENABLED = booleanPreferencesKey("wake_up_alarm_enabled")
        val WAKE_UP_ALARM_HOUR = intPreferencesKey("wake_up_alarm_hour")
        val WAKE_UP_ALARM_MINUTE = intPreferencesKey("wake_up_alarm_minute")
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val CUSTOM_THEMES_JSON = stringPreferencesKey("custom_themes_json")
        val ACTIVE_THEME_MASTER_EDITS_JSON = stringPreferencesKey("active_theme_master_edits_json")
        val MEDIA_ZEN_ENABLED = booleanPreferencesKey("media_zen_enabled")
        val MEDIA_ZEN_TRIGGER_ON_BLUETOOTH = booleanPreferencesKey("media_zen_trigger_on_bluetooth")
        val MEDIA_ZEN_PACKAGES = stringSetPreferencesKey("media_zen_packages")
        val MEDIA_ZEN_EXCLUDED_BT_DEVICES_JSON = stringPreferencesKey("media_zen_excluded_bt_devices_json")
        val MEDIA_ZEN_RULE_ID = stringPreferencesKey("media_zen_rule_id")
        val GAME_MODE_ENABLED = booleanPreferencesKey("game_mode_enabled")
        val GAME_MODE_EXTRA_PACKAGES = stringSetPreferencesKey("game_mode_extra_packages")
        val GAME_MODE_ZEN_RULE_ID = stringPreferencesKey("game_mode_zen_rule_id")
        val OBSIDIAN_ACCENT_COLOR_ARGB = longPreferencesKey("obsidian_accent_color_argb")
        val OBSIDIAN_SURFACE_MODE = stringPreferencesKey("obsidian_surface_mode")
        val OBSIDIAN_CUSTOM_DARKNESS_ALPHA = floatPreferencesKey("obsidian_custom_darkness_alpha")
        val OBSIDIAN_FONT_MODE = stringPreferencesKey("obsidian_font_mode")
        val INITIALIZED_DEFAULTS = booleanPreferencesKey("initialized_defaults")
    }

    val preferencesFlow: Flow<LauncherPreferences> = context.launcherDataStore.data.map { prefs ->
        val pages = HomePageDefaults.normalizePages(
            prefs[Keys.HOME_PAGES_JSON]?.let { json ->
                runCatching { homePageListAdapter.fromJson(json) }.getOrNull()
            },
        )

        val favorites = prefs[Keys.FAVORITES_JSON]?.let { json ->
            runCatching { stringListAdapter.fromJson(json) }.getOrNull()
        }.orEmpty()

        val folders = prefs[Keys.FOLDERS_JSON]?.let { json ->
            runCatching { folderListAdapter.fromJson(json) }.getOrNull()
        }.orEmpty().map { folder ->
            normalizeFolder(folder, pages)
        }

        val headerWidgets = prefs[Keys.HEADER_WIDGETS_JSON]?.let { json ->
            runCatching { widgetListAdapter.fromJson(json) }.getOrNull()
        }.orEmpty().mapNotNull { rawSlot ->
            normalizeWidgetSlot(rawSlot, pages)
        }

        val builtInStack = prefs[Keys.BUILTIN_HEADER_STACK_JSON]?.let { json ->
            runCatching { stackedPageListAdapter.fromJson(json) }.getOrNull()
        }.orEmpty().mapNotNull { rawPage ->
            normalizeStackedPage(rawPage, pages)
        }

        val customAppLabels = prefs[Keys.CUSTOM_APP_LABELS_JSON]?.let { json ->
            runCatching { stringMapAdapter.fromJson(json) }.getOrNull()
        }.orEmpty()

        val customAppIcons = prefs[Keys.CUSTOM_APP_ICONS_JSON]?.let { json ->
            runCatching { customAppIconMapAdapter.fromJson(json) }.getOrNull()
        }.orEmpty()

        val edgePanelAppKeys = prefs[Keys.EDGE_PANEL_APP_KEYS_JSON]?.let { json ->
            runCatching { stringListAdapter.fromJson(json) }.getOrNull()
        }.orEmpty().distinct().take(EdgePanelDefaults.MAX_APPS)

        val favoritePositions = normalizeFavoritePositions(
            prefs[Keys.FAVORITE_POSITIONS_JSON]?.let { json ->
                runCatching { homePositionMapAdapter.fromJson(json) }.getOrNull()
            }.orEmpty(),
            pages,
        )

        val rawClockStyle = prefs[Keys.CLOCK_STYLE_ID]
        val clockStyle = ClockStyleId.resolveActiveStyleId(rawClockStyle)
        val clockTimeColorMode = ClockTimeColorMode.normalize(prefs[Keys.CLOCK_TIME_COLOR_MODE])
        val clockOverlapLayout = ClockOverlapLayout.normalize(prefs[Keys.CLOCK_OVERLAP_LAYOUT])
        val analogForecastStyle = AnalogForecastStyleId.normalize(prefs[Keys.ANALOG_FORECAST_STYLE])
        val rawClockDarkTranslucent = prefs[Keys.CLOCK_DARK_TRANSLUCENT] ?: false
        val storedWidgetAppearanceMode = prefs[Keys.WIDGET_APPEARANCE_MODE]
            ?.takeIf { it in WidgetAppearanceMode.allModes }
        val widgetAppearanceMode = storedWidgetAppearanceMode ?: when {
            rawClockDarkTranslucent -> WidgetAppearanceMode.TRANSLUCENT_GLASS
            prefs[Keys.CLOCK_WIDGET_COLOR_ARGB] != null -> WidgetAppearanceMode.CUSTOM_TINT
            else -> WidgetAppearanceMode.FOLLOW_THEME
        }
        val clockDarkTranslucent = if (storedWidgetAppearanceMode != null) {
            storedWidgetAppearanceMode == WidgetAppearanceMode.TRANSLUCENT_GLASS
        } else {
            rawClockDarkTranslucent
        }

        val globalFontFamily = prefs[Keys.GLOBAL_FONT_FAMILY]
            ?.takeIf { it in GlobalFontFamilyId.allNames }
            ?: GlobalFontFamilyId.GOOGLE_SANS

        val globalFontScale = (prefs[Keys.GLOBAL_FONT_SCALE] ?: GLOBAL_FONT_SCALE_DEFAULT)
            .coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)

        val unifiedSurfaceOpacity = (prefs[Keys.FOLDER_POPUP_OPACITY] ?: FolderPopupDefaults.DEFAULT_OPACITY)
            .coerceIn(FolderPopupDefaults.MIN_OPACITY, FolderPopupDefaults.MAX_OPACITY)

        val clockPrimaryFontFamily = prefs[Keys.CLOCK_PRIMARY_FONT_FAMILY]
            ?.takeIf { it in ClockFontFamilyId.allIds }
            ?: ClockFontFamilyId.PRESET

        val clockSecondaryFontFamily = prefs[Keys.CLOCK_SECONDARY_FONT_FAMILY]
            ?.takeIf { it in ClockFontFamilyId.allIds }
            ?: ClockFontFamilyId.PRESET

        val clockTextAlignment = prefs[Keys.CLOCK_TEXT_ALIGNMENT]
            ?.takeIf { it in ClockTextAlignment.allModes }
            ?: ClockTextAlignment.LEFT

        val folderIconColorOverride = prefs[Keys.FOLDER_ICON_COLOR_OVERRIDE]
            ?.takeIf { it in FolderIconColorOverride.allModes }
            ?: FolderIconColorOverride.DEFAULT

        val migratedGlobalFolderColor = prefs[Keys.GLOBAL_FOLDER_COLOR_ARGB]
            ?: when (folderIconColorOverride) {
                FolderIconColorOverride.WHITE -> 0xFFFFFFFFL
                FolderIconColorOverride.BLACK -> 0xFF000000L
                else -> null
            }

        val dynamicWeatherWallpaperEnabled = prefs[Keys.DYNAMIC_WEATHER_WALLPAPER_ENABLED] ?: true
        val surfaceStyle = prefs[Keys.SURFACE_STYLE]
            ?.takeIf { it in SurfaceStyleId.allModes }
            ?: SurfaceStyleId.AUTO_GLASS
        val adaptiveNightContrastEnabled = true
        val adaptiveContrastBrightnessThresholdPercent = 16

        val privacyMode = prefs[Keys.NOTIFICATION_PREVIEW_PRIVACY]
            ?.takeIf { it in NotificationPreviewPrivacy.allModes }
            ?: NotificationPreviewPrivacy.FULL

        LauncherPreferences(
            pages = pages,
            favoriteAppKeys = favorites,
            folders = folders,
            headerWidgets = headerWidgets,
            builtInHeaderStackedPages = builtInStack,
            builtInHeaderStackable = prefs[Keys.BUILTIN_HEADER_STACKABLE] ?: true,
            showBuiltInClock = prefs[Keys.SHOW_BUILTIN_CLOCK] ?: true,
            showBuiltInWeather = prefs[Keys.SHOW_BUILTIN_WEATHER] ?: true,
            clockStyleId = clockStyle,
            clockTimeColorMode = clockTimeColorMode,
            clockOverlapLayout = clockOverlapLayout,
            analogForecastStyle = analogForecastStyle,
            showClockAlarm = prefs[Keys.SHOW_CLOCK_ALARM] ?: true,
            showClockBattery = prefs[Keys.SHOW_CLOCK_BATTERY] ?: true,
            headerTopOffsetDp = (prefs[Keys.HEADER_TOP_OFFSET_DP] ?: 0f).coerceIn(-160f, 960f),
            builtInHeaderOffsetXDp = (prefs[Keys.BUILTIN_HEADER_OFFSET_X_DP] ?: 0f).coerceIn(-400f, 520f),
            builtInHeaderWidthFraction = (prefs[Keys.BUILTIN_HEADER_WIDTH_FRACTION] ?: 1.0f).coerceIn(0.45f, 1.0f),
            folderSectionOffsetDp = (prefs[Keys.FOLDER_SECTION_OFFSET_DP] ?: 12f).coerceIn(0f, 240f),
            showMusicPlayerOnHome = true,
            musicPlayerOffsetXdp = prefs[Keys.MUSIC_PLAYER_OFFSET_X_DP],
            musicPlayerOffsetYdp = prefs[Keys.MUSIC_PLAYER_OFFSET_Y_DP],
            musicAppKey = prefs[Keys.MUSIC_APP_KEY]?.takeIf { it.isNotBlank() },
            showFolderLabels = prefs[Keys.SHOW_FOLDER_LABELS] ?: true,
            hideDesktopFolders = prefs[Keys.HIDE_DESKTOP_FOLDERS] ?: false,
            folderPopupLayout = FolderPopupLayout.TILE,
            folderPopupShowLabels = prefs[Keys.FOLDER_POPUP_SHOW_LABELS] ?: FolderPopupDefaults.DEFAULT_SHOW_LABELS,
            drawerShowAppNames = prefs[Keys.DRAWER_SHOW_APP_NAMES] ?: true,
            folderPopupOpacity = unifiedSurfaceOpacity,
            globalFolderColorArgb = migratedGlobalFolderColor,
            appIconColorArgb = prefs[Keys.APP_ICON_COLOR_ARGB],
            labelFontColorArgb = prefs[Keys.LABEL_FONT_COLOR_ARGB],
            favoriteAppPositions = favoritePositions,
            customAppLabels = customAppLabels,
            customAppIcons = customAppIcons,
            menuIconScale = (prefs[Keys.MENU_ICON_SCALE] ?: 1.0f).coerceIn(0.80f, 2.20f),
            useMonochromeIcons = prefs[Keys.USE_MONOCHROME_ICONS] ?: true,
            useFilledColorIcons = prefs[Keys.USE_FILLED_COLOR_ICONS] ?: false,
            useVeilGlassIcons = prefs[Keys.USE_VEIL_GLASS_ICONS] ?: false,
            iconPackPackage = prefs[Keys.ICON_PACK_PACKAGE]?.takeIf { it.isNotBlank() },
            showSystemBars = prefs[Keys.SHOW_SYSTEM_BARS] ?: false,
            headerFontScale = (prefs[Keys.HEADER_FONT_SCALE] ?: ClockWidgetDefaults.DEFAULT_FONT_SCALE)
                .coerceIn(ClockWidgetDefaults.MIN_FONT_SCALE, ClockWidgetDefaults.MAX_FONT_SCALE),
            primaryButtonAppKey = sanitizeOrbActionKey(prefs[Keys.PRIMARY_BUTTON_KEY]),
            doubleTapButtonAppKey = sanitizeOrbActionKey(prefs[Keys.DOUBLE_TAP_BUTTON_KEY]),
            secondaryButtonAppKey = sanitizeOrbActionKey(prefs[Keys.SECONDARY_BUTTON_KEY]),
            buttonSwipeLeftAppKey = sanitizeOrbActionKey(prefs[Keys.BUTTON_SWIPE_LEFT_KEY]),
            buttonSwipeDownAppKey = sanitizeOrbActionKey(prefs[Keys.BUTTON_SWIPE_DOWN_KEY]),
            buttonSwipeRightAppKey = sanitizeOrbActionKey(prefs[Keys.BUTTON_SWIPE_RIGHT_KEY]),
            dualButtonIconKey = prefs[Keys.DUAL_BUTTON_ICON_KEY] ?: DualButtonIconKey.AUTO,
            actionButtonHorizontalBias = (prefs[Keys.ACTION_BUTTON_HORIZONTAL_BIAS] ?: 1.0f).coerceIn(0f, 1f),
            actionButtonVerticalBias = (prefs[Keys.ACTION_BUTTON_VERTICAL_BIAS] ?: 1.0f).coerceIn(0f, 1f),
            actionButtonHapticEnabled = prefs[Keys.ACTION_BUTTON_HAPTIC_ENABLED] ?: true,
            orbNotificationsOnSingleTap = prefs[Keys.ORB_NOTIFICATIONS_ON_SINGLE_TAP] ?: true,
            miniSearchOrbEnabled = prefs[Keys.MINI_SEARCH_ORB_ENABLED] ?: true,
            miniSearchOrbHorizontalBias = prefs[Keys.MINI_SEARCH_ORB_HORIZONTAL_BIAS]?.coerceIn(0f, 1f),
            miniSearchOrbVerticalBias = prefs[Keys.MINI_SEARCH_ORB_VERTICAL_BIAS]?.coerceIn(0f, 1f),
            radialTierSlideDistanceDp = (
                prefs[Keys.RADIAL_TIER_SLIDE_DISTANCE_DP] ?: RadialFanDefaults.DEFAULT_TIER_SLIDE_DISTANCE_DP
                ).coerceIn(
                RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP,
                RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP,
            ),
            radialFanClearSystemShade = true,
            actionButtonDynamicColor = prefs[Keys.ACTION_BUTTON_DYNAMIC_COLOR] ?: false,
            actionButtonColorArgb = prefs[Keys.ACTION_BUTTON_COLOR_ARGB],
            actionButtonIconColorArgb = prefs[Keys.ACTION_BUTTON_ICON_COLOR_ARGB],
            globalFontFamily = globalFontFamily,
            globalFontScale = globalFontScale,
            clockPrimaryFontScale = (prefs[Keys.CLOCK_PRIMARY_FONT_SCALE] ?: 1.0f).coerceIn(0.65f, 1.65f),
            clockSecondaryFontScale = (prefs[Keys.CLOCK_SECONDARY_FONT_SCALE] ?: 1.0f).coerceIn(0.65f, 1.65f),
            clockPrimaryFontFamily = clockPrimaryFontFamily,
            clockSecondaryFontFamily = clockSecondaryFontFamily,
            clockTextAlignment = clockTextAlignment,
            clockDarkTranslucent = clockDarkTranslucent,
            clockWidgetColorArgb = prefs[Keys.CLOCK_WIDGET_COLOR_ARGB],
            widgetAppearanceMode = widgetAppearanceMode,
            clockGlassOpacity = unifiedSurfaceOpacity,
            builtInHeaderBackgroundMode = prefs[Keys.BUILTIN_HEADER_BACKGROUND_MODE]
                ?.takeIf { it in WeatherWidgetBackgroundMode.allModes }
                ?: WeatherWidgetBackgroundMode.GLASS,
            weatherFourDayBackgroundMode = prefs[Keys.WEATHER_FOUR_DAY_BACKGROUND_MODE]
                ?.takeIf { it in WeatherWidgetBackgroundMode.allModes }
                ?: WeatherWidgetBackgroundMode.GLASS,
            showWeatherCityName = prefs[Keys.SHOW_WEATHER_CITY_NAME] ?: false,
            showWeatherTopScrim = prefs[Keys.SHOW_WEATHER_TOP_SCRIM] ?: true,
            useAmbientWidgetText = prefs[Keys.USE_AMBIENT_WIDGET_TEXT] ?: false,
            ambientWidgetTextOpacity = (
                prefs[Keys.AMBIENT_WIDGET_TEXT_OPACITY] ?: AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT
                ).coerceIn(AMBIENT_WIDGET_TEXT_OPACITY_MIN, AMBIENT_WIDGET_TEXT_OPACITY_MAX),
            useAmbientOrbSmoke = prefs[Keys.USE_AMBIENT_ORB_SMOKE] ?: false,
            useFahrenheit = true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            appBubbleNotificationBoxEnabled = prefs[Keys.APP_BUBBLE_NOTIFICATION_BOX_ENABLED] ?: true,
            notificationPreviewPrivacy = privacyMode,
            dynamicWeatherWallpaperEnabled = dynamicWeatherWallpaperEnabled,
            surfaceStyle = surfaceStyle,
            adaptiveNightContrastEnabled = adaptiveNightContrastEnabled,
            adaptiveContrastBrightnessThresholdPercent = adaptiveContrastBrightnessThresholdPercent,
            autoOpenDrawerKeyboard = prefs[Keys.AUTO_OPEN_DRAWER_KEYBOARD] ?: false,
            edgePanelEnabled = prefs[Keys.EDGE_PANEL_ENABLED] ?: false,
            edgePanelAppKeys = edgePanelAppKeys,
            edgePanelHandleWidthDp = (
                prefs[Keys.EDGE_PANEL_HANDLE_WIDTH_DP] ?: EdgePanelDefaults.DEFAULT_HANDLE_WIDTH_DP
                ).coerceIn(EdgePanelDefaults.MIN_HANDLE_WIDTH_DP, EdgePanelDefaults.MAX_HANDLE_WIDTH_DP),
            edgePanelHandleHeightFraction = (
                prefs[Keys.EDGE_PANEL_HANDLE_HEIGHT_FRACTION] ?: EdgePanelDefaults.DEFAULT_HANDLE_HEIGHT_FRACTION
                ).coerceIn(EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION, EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION),
            edgePanelHandleOffsetYFraction = (
                prefs[Keys.EDGE_PANEL_HANDLE_OFFSET_Y_FRACTION] ?: EdgePanelDefaults.DEFAULT_HANDLE_OFFSET_Y_FRACTION
                ).coerceIn(EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION, EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION),
            edgePanelHandleOpacity = unifiedSurfaceOpacity,
            edgePanelAutoHideIdle = prefs[Keys.EDGE_PANEL_AUTO_HIDE_IDLE] ?: false,
            homeWallpaperSpec = (
                prefs[Keys.HOME_WALLPAPER_SPEC_JSON]?.let { json ->
                    runCatching { wallpaperSlotAdapter.fromJson(json) }.getOrNull()
                } ?: WallpaperSlotSpec()
                ).sanitizedForBundledRemoval(),
            lockWallpaperSpec = (
                prefs[Keys.LOCK_WALLPAPER_SPEC_JSON]?.let { json ->
                    runCatching { wallpaperSlotAdapter.fromJson(json) }.getOrNull()
                } ?: WallpaperSlotSpec()
                ).sanitizedForBundledRemoval(),
            wallpaperHubState = run {
                val parsedHub = prefs[Keys.WALLPAPER_HUB_STATE_JSON]?.let { json ->
                    runCatching { wallpaperHubStateAdapter.fromJson(json) }.getOrNull()?.sanitized()
                } ?: WallpaperHubState()
                val photoTarget = prefs[Keys.PHOTO_SHUFFLE_TARGET]
                    ?.let { WallpaperTarget.fromStored(it) }
                    ?: parsedHub.resolvedPhotoShuffleTarget()
                val videoTarget = prefs[Keys.VIDEO_SHUFFLE_TARGET]
                    ?.let { WallpaperTarget.fromStored(it) }
                    ?: parsedHub.resolvedVideoShuffleTarget()
                parsedHub.copy(
                    photoShuffleTarget = photoTarget.name,
                    videoShuffleTarget = videoTarget.name,
                )
            },
            photoShuffleTarget = prefs[Keys.PHOTO_SHUFFLE_TARGET]
                ?.let { WallpaperTarget.fromStored(it) }
                ?: prefs[Keys.WALLPAPER_HUB_STATE_JSON]?.let { json ->
                    runCatching { wallpaperHubStateAdapter.fromJson(json) }.getOrNull()?.resolvedPhotoShuffleTarget()
                }
                ?: WallpaperTarget.BOTH,
            videoShuffleTarget = prefs[Keys.VIDEO_SHUFFLE_TARGET]
                ?.let { WallpaperTarget.fromStored(it) }
                ?: prefs[Keys.WALLPAPER_HUB_STATE_JSON]?.let { json ->
                    runCatching { wallpaperHubStateAdapter.fromJson(json) }.getOrNull()?.resolvedVideoShuffleTarget()
                }
                ?: WallpaperTarget.BOTH,
            homeDirectOverrideUri = prefs[Keys.HOME_DIRECT_OVERRIDE_URI]
                ?.takeIf { it.isNotBlank() && !isRemovedBundledWallpaperUri(it) },
            lockDirectOverrideUri = prefs[Keys.LOCK_DIRECT_OVERRIDE_URI]
                ?.takeIf { it.isNotBlank() && !isRemovedBundledWallpaperUri(it) },
            homeDoubleTapAction = prefs[Keys.HOME_DOUBLE_TAP_ACTION]
                ?.takeIf { it in com.example.model.HomeDoubleTapAction.allModes }
                ?: com.example.model.HomeDoubleTapAction.LOCK_SCREEN,
            backTapEnabled = prefs[Keys.BACK_TAP_ENABLED]
                ?: com.example.model.BackTapDefaults.DEFAULT_ENABLED,
            backTapTolerance = prefs[Keys.BACK_TAP_TOLERANCE]
                ?.takeIf { it in com.example.model.BackTapTolerance.allKeys }
                ?: com.example.model.BackTapDefaults.DEFAULT_TOLERANCE,
            backTapDoubleProfile = prefs[Keys.BACK_TAP_DOUBLE_PROFILE_JSON]?.let { json ->
                runCatching { backTapCalibrationProfileAdapter.fromJson(json) }.getOrNull()
                    ?.takeIf { it.isValidFor(2) }
            },
            backTapTripleProfile = prefs[Keys.BACK_TAP_TRIPLE_PROFILE_JSON]?.let { json ->
                runCatching { backTapCalibrationProfileAdapter.fromJson(json) }.getOrNull()
                    ?.takeIf { it.isValidFor(3) }
            },
            backTapDoubleAction = prefs[Keys.BACK_TAP_DOUBLE_ACTION]
                ?.takeIf { it in com.example.model.BackTapAction.allModes }
                ?: com.example.model.BackTapDefaults.DEFAULT_DOUBLE_ACTION,
            backTapDoubleAppPackage = prefs[Keys.BACK_TAP_DOUBLE_APP_PACKAGE]?.takeIf { it.isNotBlank() },
            backTapTripleAction = prefs[Keys.BACK_TAP_TRIPLE_ACTION]
                ?.takeIf { it in com.example.model.BackTapAction.allModes }
                ?: com.example.model.BackTapDefaults.DEFAULT_TRIPLE_ACTION,
            backTapTripleAppPackage = prefs[Keys.BACK_TAP_TRIPLE_APP_PACKAGE]?.takeIf { it.isNotBlank() },
            backTapHapticEnabled = prefs[Keys.BACK_TAP_HAPTIC_ENABLED]
                ?: com.example.model.BackTapDefaults.DEFAULT_HAPTIC_ENABLED,
            quickReplyBubblesEnabled = prefs[Keys.QUICK_REPLY_BUBBLES_ENABLED] ?: false,
            quickReplyAllowedFilter = prefs[Keys.QUICK_REPLY_ALLOWED_FILTER]
                ?.takeIf { it in ContactBubbleFilterMode.allModes }
                ?: ContactBubbleFilterMode.FAVORITES,
            quickReplySelectedContactKeys = prefs[Keys.QUICK_REPLY_SELECTED_CONTACT_KEYS_JSON]?.let { json ->
                runCatching { stringListAdapter.fromJson(json) }.getOrNull()
            }.orEmpty().distinct(),
            quickReplyAnchorXFraction = prefs[Keys.QUICK_REPLY_ANCHOR_X_FRACTION]?.coerceIn(0f, 1f),
            quickReplyAnchorYFraction = prefs[Keys.QUICK_REPLY_ANCHOR_Y_FRACTION]?.coerceIn(0f, 1f),
            healthEdgePillEnabled = prefs[Keys.HEALTH_EDGE_PILL_ENABLED]
                ?: com.example.model.HealthEdgePillDefaults.DEFAULT_ENABLED,
            healthEdgePillSide = prefs[Keys.HEALTH_EDGE_PILL_SIDE]
                ?.takeIf { it in com.example.model.HealthEdgeSide.allSides }
                ?: com.example.model.HealthEdgePillDefaults.DEFAULT_SIDE,
            healthEdgePillOffsetYFraction = (
                prefs[Keys.HEALTH_EDGE_PILL_OFFSET_Y_FRACTION]
                    ?: com.example.model.HealthEdgePillDefaults.DEFAULT_OFFSET_Y_FRACTION
                ).coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_OFFSET_Y_FRACTION,
                com.example.model.HealthEdgePillDefaults.MAX_OFFSET_Y_FRACTION,
            ),
            healthEdgePillMetrics = prefs[Keys.HEALTH_EDGE_PILL_METRICS_JSON]?.let { json ->
                runCatching { stringListAdapter.fromJson(json) }.getOrNull()
                    ?.filter { it in com.example.model.HealthMetricType.allKeys }
                    ?.distinct()
            } ?: com.example.model.HealthEdgePillDefaults.DEFAULT_METRICS,
            healthStepGoal = (
                prefs[Keys.HEALTH_STEP_GOAL] ?: com.example.model.HealthEdgePillDefaults.DEFAULT_STEP_GOAL
                ).coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_STEP_GOAL,
                com.example.model.HealthEdgePillDefaults.MAX_STEP_GOAL,
            ),
            healthCalorieGoal = (
                prefs[Keys.HEALTH_CALORIE_GOAL] ?: com.example.model.HealthEdgePillDefaults.DEFAULT_CALORIE_GOAL
                ).coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_CALORIE_GOAL,
                com.example.model.HealthEdgePillDefaults.MAX_CALORIE_GOAL,
            ),
            googlePlacesApiKey = prefs[Keys.GOOGLE_PLACES_API_KEY]?.trim().orEmpty(),
            placesUseLocationBias = prefs[Keys.PLACES_USE_LOCATION_BIAS] ?: true,
            spotifySleepPlaylists = com.example.model.BedtimeSpotifyDefaults.normalizePlaylistSlots(
                prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON]?.let { json ->
                    runCatching { spotifySleepPlaylistListAdapter.fromJson(json) }.getOrNull()
                }.orEmpty(),
            ),
            defaultSpotifySleepPlaylistId = prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID]
                ?.takeIf { it.isNotBlank() },
            bedtimeSpotifyEnabled = prefs[Keys.BEDTIME_SPOTIFY_ENABLED] ?: true,
            isBedtimeSpotifyManualOverrideEnabled = prefs[Keys.BEDTIME_SPOTIFY_MANUAL_OVERRIDE_ENABLED] ?: false,
            bedtimeSpotifyOrbHorizontalBias = prefs[Keys.BEDTIME_SPOTIFY_ORB_HORIZONTAL_BIAS]?.coerceIn(0f, 1f),
            bedtimeSpotifyOrbVerticalBias = prefs[Keys.BEDTIME_SPOTIFY_ORB_VERTICAL_BIAS]?.coerceIn(0f, 1f),
            wakeUpAlarmEnabled = prefs[Keys.WAKE_UP_ALARM_ENABLED] ?: false,
            wakeUpAlarmHour = (prefs[Keys.WAKE_UP_ALARM_HOUR] ?: 7).coerceIn(0, 23),
            wakeUpAlarmMinute = (prefs[Keys.WAKE_UP_ALARM_MINUTE] ?: 0).coerceIn(0, 59),
            activeThemeId = run {
                val parsedCustom = prefs[Keys.CUSTOM_THEMES_JSON]?.let { json ->
                    runCatching { veilThemeListAdapter.fromJson(json) }.getOrNull()
                }.orEmpty()
                val rawId = prefs[Keys.ACTIVE_THEME_ID]?.trim().orEmpty()
                when {
                    rawId.isNotEmpty() && (VeilThemePresets.isBuiltInId(rawId) || parsedCustom.any { it.id == rawId }) -> rawId
                    else -> VeilThemePresetIds.FROSTED
                }
            },
            customThemes = prefs[Keys.CUSTOM_THEMES_JSON]?.let { json ->
                runCatching { veilThemeListAdapter.fromJson(json) }.getOrNull()
            }.orEmpty().map { it.copy(isBuiltIn = false) }.distinctBy { it.id },
            activeThemeMasterEdits = prefs[Keys.ACTIVE_THEME_MASTER_EDITS_JSON]?.let { json ->
                runCatching { veilMasterThemeEditsAdapter.fromJson(json) }.getOrNull()
            }?.takeIf { it.hasAnyEdit },
            mediaZenEnabled = prefs[Keys.MEDIA_ZEN_ENABLED] ?: MediaZenDefaults.DEFAULT_ENABLED,
            mediaZenTriggerOnBluetooth = prefs[Keys.MEDIA_ZEN_TRIGGER_ON_BLUETOOTH]
                ?: MediaZenDefaults.DEFAULT_TRIGGER_ON_BLUETOOTH,
            mediaZenPackages = prefs[Keys.MEDIA_ZEN_PACKAGES] ?: MediaZenDefaults.DEFAULT_PACKAGES,
            mediaZenExcludedBluetoothDevices = prefs[Keys.MEDIA_ZEN_EXCLUDED_BT_DEVICES_JSON]?.let { json ->
                runCatching { stringMapAdapter.fromJson(json) }.getOrNull()
            }?.entries
                ?.mapNotNull { (mac, name) ->
                    val normalizedMac = mac.trim().uppercase(java.util.Locale.US)
                    if (normalizedMac.isEmpty()) null
                    else normalizedMac to name.trim().ifEmpty { normalizedMac }
                }
                ?.toMap()
                ?: MediaZenDefaults.DEFAULT_EXCLUDED_BT_DEVICES,
            mediaZenRuleId = prefs[Keys.MEDIA_ZEN_RULE_ID]?.takeIf { it.isNotBlank() },
            gameModeEnabled = prefs[Keys.GAME_MODE_ENABLED] ?: GameModeDefaults.DEFAULT_ENABLED,
            gameModeExtraPackages = prefs[Keys.GAME_MODE_EXTRA_PACKAGES]
                ?.mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                ?.toSet()
                ?: GameModeDefaults.DEFAULT_EXTRA_PACKAGES,
            gameModeZenRuleId = prefs[Keys.GAME_MODE_ZEN_RULE_ID]?.takeIf { it.isNotBlank() },
            obsidianAccentColorArgb = prefs[Keys.OBSIDIAN_ACCENT_COLOR_ARGB]
                ?: ObsidianWidgetDefaults.DEFAULT_ACCENT_COLOR_ARGB,
            obsidianSurfaceMode = ObsidianWidgetDefaults.normalizeSurfaceMode(prefs[Keys.OBSIDIAN_SURFACE_MODE]).name,
            obsidianCustomDarknessAlpha = (
                prefs[Keys.OBSIDIAN_CUSTOM_DARKNESS_ALPHA] ?: ObsidianWidgetDefaults.DEFAULT_CUSTOM_DARKNESS_ALPHA
                ).coerceIn(0f, 1f),
            obsidianFontMode = ObsidianWidgetDefaults.normalizeFontMode(prefs[Keys.OBSIDIAN_FONT_MODE]).name,
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    suspend fun seedDefaultsIfNeeded(installedApps: List<AppItem>) {
        if (installedApps.isEmpty()) return
        context.launcherDataStore.edit { prefs ->
            // Always preserve existing user favorites, folders, widgets, and settings across app updates.
            val hasExistingUserState = prefs[Keys.INITIALIZED_DEFAULTS] == true ||
                prefs.contains(Keys.FAVORITES_JSON) ||
                prefs.contains(Keys.FOLDERS_JSON) ||
                prefs.contains(Keys.HEADER_WIDGETS_JSON)
            if (hasExistingUserState) {
                migrateLegacyFlatLayoutInPlace(prefs)
                if ((prefs[Keys.SCHEMA_VERSION] ?: 1) < CURRENT_SCHEMA_VERSION) {
                    prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
                    prefs[Keys.INITIALIZED_DEFAULTS] = true
                }
                return@edit
            }

            fun findByKeywords(vararg keywords: String, workOnly: Boolean = false): List<String> {
                return installedApps.filter { app ->
                    if (workOnly && !app.isWorkProfile) return@filter false
                    val hay = "${app.label.lowercase()} ${app.packageName.lowercase()}"
                    keywords.any { hay.contains(it) }
                }.map { it.componentKey }
            }

            val defaultFavorites = buildList {
                val dialer = findByKeywords("phone", "dialer").firstOrNull()
                val messages = findByKeywords("messages", "messaging", "sms").firstOrNull()
                val browser = findByKeywords("chrome", "browser", "firefox").firstOrNull()
                val camera = findByKeywords("camera").firstOrNull()
                listOfNotNull(dialer, messages, browser, camera).forEach { key ->
                    if (key !in this) add(key)
                }
                if (size < 4) {
                    installedApps.filter { !it.isWorkProfile }.forEach { app ->
                        if (size < 4 && app.componentKey !in this) add(app.componentKey)
                    }
                }
            }

            val mediaApps = findByKeywords(
                "youtube", "music", "spotify", "photos", "gallery", "video", "media", "camera", "podcast",
            ).take(6)

            val homeApps = findByKeywords(
                "settings", "clock", "alarm", "weather", "home", "maps", "calendar",
            ).take(6)

            val financeApps = findByKeywords(
                "wallet", "pay", "bank", "finance", "calculator", "sheets",
            ).take(6)

            val workApps = installedApps.filter { it.isWorkProfile }.map { it.componentKey }
                .ifEmpty {
                    findByKeywords("gmail", "mail", "docs", "drive", "notes", "keep", "meet").take(6)
                }

            val starterFolders = listOf(
                AppFolder(
                    id = "folder_media",
                    name = "Media",
                    iconKey = FolderIconKey.MEDIA,
                    appKeys = mediaApps,
                ),
                AppFolder(
                    id = "folder_home",
                    name = "Home",
                    iconKey = FolderIconKey.HOME,
                    appKeys = homeApps,
                ),
                AppFolder(
                    id = "folder_finance",
                    name = "Finance",
                    iconKey = FolderIconKey.FINANCE,
                    appKeys = financeApps,
                ),
                AppFolder(
                    id = "folder_work",
                    name = "Work",
                    iconKey = FolderIconKey.WORK,
                    appKeys = workApps,
                ),
            )

            val primaryKey = findByKeywords("phone", "dialer").firstOrNull()
                ?: installedApps.firstOrNull()?.componentKey
            val secondaryKey = findByKeywords("camera").firstOrNull()
                ?: findByKeywords("chrome", "browser").firstOrNull()
                ?: installedApps.drop(1).firstOrNull()?.componentKey

            prefs[Keys.HOME_PAGES_JSON] = homePageListAdapter.toJson(listOf(HomePageDefaults.defaultPage()))
            prefs[Keys.FAVORITES_JSON] = stringListAdapter.toJson(defaultFavorites)
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(starterFolders)
            if (primaryKey != null) prefs[Keys.PRIMARY_BUTTON_KEY] = primaryKey
            if (secondaryKey != null) prefs[Keys.SECONDARY_BUTTON_KEY] = secondaryKey
            prefs[Keys.SHOW_BUILTIN_CLOCK] = true
            prefs[Keys.SHOW_BUILTIN_WEATHER] = true
            prefs[Keys.CLOCK_STYLE_ID] = ClockStyleId.STACKED_OVERLAP
            prefs[Keys.CLOCK_TIME_COLOR_MODE] = ClockTimeColorMode.DEFAULT
            prefs[Keys.SHOW_CLOCK_ALARM] = true
            prefs[Keys.SHOW_CLOCK_BATTERY] = true
            prefs[Keys.BUILTIN_HEADER_STACKABLE] = true
            prefs[Keys.HEADER_TOP_OFFSET_DP] = 0f
            prefs[Keys.FOLDER_SECTION_OFFSET_DP] = 12f
            prefs[Keys.SHOW_FOLDER_LABELS] = true
            prefs[Keys.MENU_ICON_SCALE] = 1.0f
            prefs[Keys.USE_MONOCHROME_ICONS] = true
            prefs[Keys.USE_FILLED_COLOR_ICONS] = false
            prefs[Keys.USE_VEIL_GLASS_ICONS] = false
            prefs[Keys.SHOW_SYSTEM_BARS] = false
            prefs[Keys.HEADER_FONT_SCALE] = 1.0f
            prefs[Keys.GLOBAL_FONT_FAMILY] = GlobalFontFamilyId.GOOGLE_SANS
            prefs[Keys.GLOBAL_FONT_SCALE] = GLOBAL_FONT_SCALE_DEFAULT
            prefs[Keys.USE_AMBIENT_WIDGET_TEXT] = false
            prefs[Keys.AMBIENT_WIDGET_TEXT_OPACITY] = AMBIENT_WIDGET_TEXT_OPACITY_DEFAULT
            prefs[Keys.USE_AMBIENT_ORB_SMOKE] = false
            prefs[Keys.SURFACE_STYLE] = SurfaceStyleId.AUTO_GLASS
            prefs[Keys.ADAPTIVE_NIGHT_CONTRAST_ENABLED] = true
            prefs[Keys.ADAPTIVE_CONTRAST_THRESHOLD_PERCENT] = 16
            prefs[Keys.BEDTIME_SPOTIFY_ENABLED] = true
            prefs[Keys.BEDTIME_SPOTIFY_MANUAL_OVERRIDE_ENABLED] = false
            prefs[Keys.WAKE_UP_ALARM_ENABLED] = false
            prefs[Keys.WAKE_UP_ALARM_HOUR] = 7
            prefs[Keys.WAKE_UP_ALARM_MINUTE] = 0
            prefs[Keys.WIDGET_APPEARANCE_MODE] = WidgetAppearanceMode.FOLLOW_THEME
            prefs[Keys.FOLDER_POPUP_OPACITY] = FolderPopupDefaults.DEFAULT_OPACITY
            prefs[Keys.CLOCK_GLASS_OPACITY] = FolderPopupDefaults.DEFAULT_OPACITY
            prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            prefs[Keys.INITIALIZED_DEFAULTS] = true
        }
    }

    suspend fun exportBackupJson(): String {
        val current = preferencesFlow.first()
        val snapshot = LauncherBackupSnapshot(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            pages = current.pages,
            favoriteAppKeys = current.favoriteAppKeys,
            folders = current.folders,
            headerWidgets = current.headerWidgets,
            builtInHeaderStackedPages = current.builtInHeaderStackedPages,
            builtInHeaderStackable = current.builtInHeaderStackable,
            showBuiltInClock = current.showBuiltInClock,
            showBuiltInWeather = current.showBuiltInWeather,
            clockStyleId = current.clockStyleId,
            clockTimeColorMode = current.clockTimeColorMode,
            clockOverlapLayout = current.clockOverlapLayout,
            analogForecastStyle = current.analogForecastStyle,
            showClockAlarm = current.showClockAlarm,
            showClockBattery = current.showClockBattery,
            headerTopOffsetDp = current.headerTopOffsetDp,
            builtInHeaderOffsetXDp = current.builtInHeaderOffsetXDp,
            builtInHeaderWidthFraction = current.builtInHeaderWidthFraction,
            folderSectionOffsetDp = current.folderSectionOffsetDp,
            showMusicPlayerOnHome = true,
            musicPlayerOffsetXdp = current.musicPlayerOffsetXdp,
            musicPlayerOffsetYdp = current.musicPlayerOffsetYdp,
            musicAppKey = current.musicAppKey,
            showAppLabels = true,
            showFolderLabels = current.showFolderLabels,
            hideDesktopFolders = current.hideDesktopFolders,
            folderPopupLayout = FolderPopupLayout.TILE,
            folderPopupTileColumns = FolderPopupDefaults.DEFAULT_TILE_COLUMNS,
            folderPopupShowLabels = current.folderPopupShowLabels,
            drawerShowAppNames = current.drawerShowAppNames,
            folderPopupOpacity = current.folderPopupOpacity,
            listAlignment = ListAlignment.LEFT,
            folderIconColorOverride = FolderIconColorOverride.DEFAULT,
            globalFolderColorArgb = current.globalFolderColorArgb,
            appIconColorArgb = current.appIconColorArgb,
            labelFontColorArgb = current.labelFontColorArgb,
            favoriteAppPositions = current.favoriteAppPositions,
            customAppLabels = current.customAppLabels,
            customAppIcons = current.customAppIcons,
            menuIconScale = current.menuIconScale,
            useMonochromeIcons = current.useMonochromeIcons,
            useFilledColorIcons = current.useFilledColorIcons,
            useVeilGlassIcons = current.useVeilGlassIcons,
            iconPackPackage = current.iconPackPackage,
            showSystemBars = current.showSystemBars,
            headerFontScale = current.headerFontScale,
            primaryButtonAppKey = current.primaryButtonAppKey,
            doubleTapButtonAppKey = current.doubleTapButtonAppKey,
            secondaryButtonAppKey = current.secondaryButtonAppKey,
            buttonSwipeLeftAppKey = current.buttonSwipeLeftAppKey,
            buttonSwipeDownAppKey = current.buttonSwipeDownAppKey,
            buttonSwipeRightAppKey = current.buttonSwipeRightAppKey,
            dualButtonIconKey = current.dualButtonIconKey,
            actionButtonHorizontalBias = current.actionButtonHorizontalBias,
            actionButtonVerticalBias = current.actionButtonVerticalBias,
            actionButtonHapticEnabled = current.actionButtonHapticEnabled,
            orbNotificationsOnSingleTap = current.orbNotificationsOnSingleTap,
            miniSearchOrbEnabled = current.miniSearchOrbEnabled,
            miniSearchOrbHorizontalBias = current.miniSearchOrbHorizontalBias,
            miniSearchOrbVerticalBias = current.miniSearchOrbVerticalBias,
            radialTierSlideDistanceDp = current.radialTierSlideDistanceDp,
            radialFanClearSystemShade = true,
            actionButtonDynamicColor = current.actionButtonDynamicColor,
            actionButtonColorArgb = current.actionButtonColorArgb,
            actionButtonIconColorArgb = current.actionButtonIconColorArgb,
            globalFontFamily = current.globalFontFamily,
            globalFontScale = current.globalFontScale,
            clockPrimaryFontScale = current.clockPrimaryFontScale,
            clockSecondaryFontScale = current.clockSecondaryFontScale,
            clockPrimaryFontFamily = current.clockPrimaryFontFamily,
            clockSecondaryFontFamily = current.clockSecondaryFontFamily,
            clockTextAlignment = current.clockTextAlignment,
            clockDarkTranslucent = current.clockDarkTranslucent,
            clockWidgetColorArgb = current.clockWidgetColorArgb,
            widgetAppearanceMode = current.widgetAppearanceMode,
            clockGlassOpacity = current.clockGlassOpacity,
            builtInHeaderBackgroundMode = current.builtInHeaderBackgroundMode,
            weatherFourDayBackgroundMode = current.weatherFourDayBackgroundMode,
            showWeatherCityName = current.showWeatherCityName,
            showWeatherTopScrim = current.showWeatherTopScrim,
            useAmbientWidgetText = current.useAmbientWidgetText,
            ambientWidgetTextOpacity = current.ambientWidgetTextOpacity,
            useAmbientOrbSmoke = current.useAmbientOrbSmoke,
            useFahrenheit = current.useFahrenheit,
            notificationsEnabled = current.notificationsEnabled,
            appBubbleNotificationBoxEnabled = current.appBubbleNotificationBoxEnabled,
            notificationPreviewPrivacy = current.notificationPreviewPrivacy,
            dynamicWeatherWallpaperEnabled = current.dynamicWeatherWallpaperEnabled,
            surfaceStyle = current.surfaceStyle,
            adaptiveNightContrastEnabled = current.adaptiveNightContrastEnabled,
            adaptiveContrastBrightnessThresholdPercent = current.adaptiveContrastBrightnessThresholdPercent,
            autoOpenDrawerKeyboard = current.autoOpenDrawerKeyboard,
            edgePanelEnabled = current.edgePanelEnabled,
            edgePanelAppKeys = current.edgePanelAppKeys,
            edgePanelHandleWidthDp = current.edgePanelHandleWidthDp,
            edgePanelHandleHeightFraction = current.edgePanelHandleHeightFraction,
            edgePanelHandleOffsetYFraction = current.edgePanelHandleOffsetYFraction,
            edgePanelHandleOpacity = current.edgePanelHandleOpacity,
            edgePanelAutoHideIdle = current.edgePanelAutoHideIdle,
            edgePanelShowOverApps = true,
            homeWallpaperSpec = current.homeWallpaperSpec,
            lockWallpaperSpec = current.lockWallpaperSpec,
            wallpaperHubState = current.wallpaperHubState,
            homeDoubleTapAction = current.homeDoubleTapAction,
            backTapEnabled = current.backTapEnabled,
            backTapTolerance = current.backTapTolerance,
            backTapDoubleProfile = current.backTapDoubleProfile,
            backTapTripleProfile = current.backTapTripleProfile,
            backTapDoubleAction = current.backTapDoubleAction,
            backTapDoubleAppPackage = current.backTapDoubleAppPackage,
            backTapTripleAction = current.backTapTripleAction,
            backTapTripleAppPackage = current.backTapTripleAppPackage,
            backTapHapticEnabled = current.backTapHapticEnabled,
            quickReplyBubblesEnabled = current.quickReplyBubblesEnabled,
            quickReplyAllowedFilter = current.quickReplyAllowedFilter,
            quickReplySelectedContactKeys = current.quickReplySelectedContactKeys,
            quickReplyAnchorXFraction = current.quickReplyAnchorXFraction,
            quickReplyAnchorYFraction = current.quickReplyAnchorYFraction,
            healthEdgePillEnabled = current.healthEdgePillEnabled,
            healthEdgePillSide = current.healthEdgePillSide,
            healthEdgePillOffsetYFraction = current.healthEdgePillOffsetYFraction,
            healthEdgePillMetrics = current.healthEdgePillMetrics,
            healthStepGoal = current.healthStepGoal,
            healthCalorieGoal = current.healthCalorieGoal,
            placesUseLocationBias = current.placesUseLocationBias,
            spotifySleepPlaylists = current.spotifySleepPlaylists,
            defaultSpotifySleepPlaylistId = current.defaultSpotifySleepPlaylistId,
            bedtimeSpotifyEnabled = current.bedtimeSpotifyEnabled,
            isBedtimeSpotifyManualOverrideEnabled = current.isBedtimeSpotifyManualOverrideEnabled,
            bedtimeSpotifyOrbHorizontalBias = current.bedtimeSpotifyOrbHorizontalBias,
            bedtimeSpotifyOrbVerticalBias = current.bedtimeSpotifyOrbVerticalBias,
            wakeUpAlarmEnabled = current.wakeUpAlarmEnabled,
            wakeUpAlarmHour = current.wakeUpAlarmHour,
            wakeUpAlarmMinute = current.wakeUpAlarmMinute,
            activeThemeId = current.activeThemeId,
            customThemes = current.customThemes,
            activeThemeMasterEdits = current.activeThemeMasterEdits,
            obsidianAccentColorArgb = current.obsidianAccentColorArgb,
            obsidianSurfaceMode = current.obsidianSurfaceMode,
            obsidianCustomDarknessAlpha = current.obsidianCustomDarknessAlpha,
            obsidianFontMode = current.obsidianFontMode,
        )
        return backupAdapter.toJson(snapshot)
    }

    suspend fun importBackupJson(rawJson: String): Boolean {
        val parsed = runCatching { backupAdapter.fromJson(rawJson) }.getOrNull() ?: return false
        context.launcherDataStore.edit { prefs ->
            val normalizedPages = HomePageDefaults.normalizePages(parsed.pages)
            prefs[Keys.HOME_PAGES_JSON] = homePageListAdapter.toJson(normalizedPages)
            prefs[Keys.FAVORITES_JSON] = stringListAdapter.toJson(parsed.favoriteAppKeys.distinct())
            val normalizedImportedFolders = parsed.folders.map { folder ->
                normalizeFolder(folder, normalizedPages)
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(normalizedImportedFolders)
            val normalizedHeaderWidgets = parsed.headerWidgets.mapNotNull { rawSlot ->
                normalizeWidgetSlot(rawSlot, normalizedPages)
            }
            val normalizedBuiltInStack = parsed.builtInHeaderStackedPages.mapNotNull { rawPage ->
                normalizeStackedPage(rawPage, normalizedPages)
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(normalizedHeaderWidgets)
            prefs[Keys.BUILTIN_HEADER_STACK_JSON] = stackedPageListAdapter.toJson(normalizedBuiltInStack)
            prefs[Keys.BUILTIN_HEADER_STACKABLE] = parsed.builtInHeaderStackable
            prefs[Keys.SHOW_BUILTIN_CLOCK] = parsed.showBuiltInClock
            prefs[Keys.SHOW_BUILTIN_WEATHER] = parsed.showBuiltInWeather
            prefs[Keys.CLOCK_STYLE_ID] = ClockStyleId.resolveActiveStyleId(parsed.clockStyleId)
            prefs[Keys.CLOCK_TIME_COLOR_MODE] = ClockTimeColorMode.normalize(parsed.clockTimeColorMode)
            prefs[Keys.CLOCK_OVERLAP_LAYOUT] = ClockOverlapLayout.normalize(parsed.clockOverlapLayout)
            prefs[Keys.ANALOG_FORECAST_STYLE] = AnalogForecastStyleId.normalize(parsed.analogForecastStyle)
            prefs[Keys.SHOW_CLOCK_ALARM] = parsed.showClockAlarm
            prefs[Keys.SHOW_CLOCK_BATTERY] = parsed.showClockBattery
            prefs[Keys.HEADER_TOP_OFFSET_DP] = parsed.headerTopOffsetDp.coerceIn(-160f, 960f)
            prefs[Keys.BUILTIN_HEADER_OFFSET_X_DP] = parsed.builtInHeaderOffsetXDp.coerceIn(-400f, 520f)
            prefs[Keys.BUILTIN_HEADER_WIDTH_FRACTION] = parsed.builtInHeaderWidthFraction.coerceIn(0.45f, 1.0f)
            prefs[Keys.FOLDER_SECTION_OFFSET_DP] = parsed.folderSectionOffsetDp.coerceIn(0f, 240f)
            if (parsed.musicPlayerOffsetXdp == null) prefs.remove(Keys.MUSIC_PLAYER_OFFSET_X_DP)
            else prefs[Keys.MUSIC_PLAYER_OFFSET_X_DP] = parsed.musicPlayerOffsetXdp
            if (parsed.musicPlayerOffsetYdp == null) prefs.remove(Keys.MUSIC_PLAYER_OFFSET_Y_DP)
            else prefs[Keys.MUSIC_PLAYER_OFFSET_Y_DP] = parsed.musicPlayerOffsetYdp
            if (parsed.musicAppKey.isNullOrBlank()) prefs.remove(Keys.MUSIC_APP_KEY)
            else prefs[Keys.MUSIC_APP_KEY] = parsed.musicAppKey
            prefs[Keys.SHOW_FOLDER_LABELS] = parsed.showFolderLabels
            prefs[Keys.HIDE_DESKTOP_FOLDERS] = parsed.hideDesktopFolders
            prefs[Keys.FOLDER_POPUP_SHOW_LABELS] = parsed.folderPopupShowLabels
            prefs[Keys.DRAWER_SHOW_APP_NAMES] = parsed.drawerShowAppNames
            prefs[Keys.FOLDER_POPUP_OPACITY] = parsed.folderPopupOpacity
                .coerceIn(FolderPopupDefaults.MIN_OPACITY, FolderPopupDefaults.MAX_OPACITY)
            prefs[Keys.FOLDER_ICON_COLOR_OVERRIDE] = parsed.folderIconColorOverride
                .takeIf { it in FolderIconColorOverride.allModes }
                ?: FolderIconColorOverride.DEFAULT
            if (parsed.globalFolderColorArgb == null) prefs.remove(Keys.GLOBAL_FOLDER_COLOR_ARGB)
            else prefs[Keys.GLOBAL_FOLDER_COLOR_ARGB] = parsed.globalFolderColorArgb
            if (parsed.appIconColorArgb == null) prefs.remove(Keys.APP_ICON_COLOR_ARGB)
            else prefs[Keys.APP_ICON_COLOR_ARGB] = parsed.appIconColorArgb
            if (parsed.labelFontColorArgb == null) prefs.remove(Keys.LABEL_FONT_COLOR_ARGB)
            else prefs[Keys.LABEL_FONT_COLOR_ARGB] = parsed.labelFontColorArgb
            val normalizedFavoritePositions = normalizeFavoritePositions(parsed.favoriteAppPositions, normalizedPages)
            prefs[Keys.FAVORITE_POSITIONS_JSON] = homePositionMapAdapter.toJson(normalizedFavoritePositions)
            prefs[Keys.CUSTOM_APP_LABELS_JSON] = stringMapAdapter.toJson(parsed.customAppLabels)
            prefs[Keys.CUSTOM_APP_ICONS_JSON] = customAppIconMapAdapter.toJson(parsed.customAppIcons)
            prefs[Keys.MENU_ICON_SCALE] = parsed.menuIconScale.coerceIn(0.80f, 2.20f)
            prefs[Keys.USE_MONOCHROME_ICONS] = parsed.useMonochromeIcons
            prefs[Keys.USE_FILLED_COLOR_ICONS] = parsed.useFilledColorIcons
            prefs[Keys.USE_VEIL_GLASS_ICONS] = parsed.useVeilGlassIcons
            if (parsed.iconPackPackage.isNullOrBlank()) prefs.remove(Keys.ICON_PACK_PACKAGE)
            else prefs[Keys.ICON_PACK_PACKAGE] = parsed.iconPackPackage
            prefs[Keys.SHOW_SYSTEM_BARS] = parsed.showSystemBars
            prefs[Keys.HEADER_FONT_SCALE] = parsed.headerFontScale.coerceIn(
                ClockWidgetDefaults.MIN_FONT_SCALE,
                ClockWidgetDefaults.MAX_FONT_SCALE,
            )
            val importedPrimaryKey = sanitizeOrbActionKey(parsed.primaryButtonAppKey)
            if (importedPrimaryKey == null) prefs.remove(Keys.PRIMARY_BUTTON_KEY)
            else prefs[Keys.PRIMARY_BUTTON_KEY] = importedPrimaryKey
            val importedDoubleTapKey = sanitizeOrbActionKey(parsed.doubleTapButtonAppKey)
            if (importedDoubleTapKey == null) prefs.remove(Keys.DOUBLE_TAP_BUTTON_KEY)
            else prefs[Keys.DOUBLE_TAP_BUTTON_KEY] = importedDoubleTapKey
            val importedSecondaryKey = sanitizeOrbActionKey(parsed.secondaryButtonAppKey)
            if (importedSecondaryKey == null) prefs.remove(Keys.SECONDARY_BUTTON_KEY)
            else prefs[Keys.SECONDARY_BUTTON_KEY] = importedSecondaryKey
            val importedSwipeLeftKey = sanitizeOrbActionKey(parsed.buttonSwipeLeftAppKey)
            if (importedSwipeLeftKey == null) prefs.remove(Keys.BUTTON_SWIPE_LEFT_KEY)
            else prefs[Keys.BUTTON_SWIPE_LEFT_KEY] = importedSwipeLeftKey
            val importedSwipeDownKey = sanitizeOrbActionKey(parsed.buttonSwipeDownAppKey)
            if (importedSwipeDownKey == null) prefs.remove(Keys.BUTTON_SWIPE_DOWN_KEY)
            else prefs[Keys.BUTTON_SWIPE_DOWN_KEY] = importedSwipeDownKey
            val importedSwipeRightKey = sanitizeOrbActionKey(parsed.buttonSwipeRightAppKey)
            if (importedSwipeRightKey == null) prefs.remove(Keys.BUTTON_SWIPE_RIGHT_KEY)
            else prefs[Keys.BUTTON_SWIPE_RIGHT_KEY] = importedSwipeRightKey
            prefs[Keys.DUAL_BUTTON_ICON_KEY] = parsed.dualButtonIconKey
            prefs[Keys.ACTION_BUTTON_HORIZONTAL_BIAS] = parsed.actionButtonHorizontalBias.coerceIn(0f, 1f)
            prefs[Keys.ACTION_BUTTON_VERTICAL_BIAS] = parsed.actionButtonVerticalBias.coerceIn(0f, 1f)
            prefs[Keys.ACTION_BUTTON_HAPTIC_ENABLED] = parsed.actionButtonHapticEnabled
            prefs[Keys.ORB_NOTIFICATIONS_ON_SINGLE_TAP] = parsed.orbNotificationsOnSingleTap
            prefs[Keys.MINI_SEARCH_ORB_ENABLED] = parsed.miniSearchOrbEnabled
            if (parsed.miniSearchOrbHorizontalBias == null) prefs.remove(Keys.MINI_SEARCH_ORB_HORIZONTAL_BIAS)
            else prefs[Keys.MINI_SEARCH_ORB_HORIZONTAL_BIAS] = parsed.miniSearchOrbHorizontalBias.coerceIn(0f, 1f)
            if (parsed.miniSearchOrbVerticalBias == null) prefs.remove(Keys.MINI_SEARCH_ORB_VERTICAL_BIAS)
            else prefs[Keys.MINI_SEARCH_ORB_VERTICAL_BIAS] = parsed.miniSearchOrbVerticalBias.coerceIn(0f, 1f)
            prefs[Keys.RADIAL_TIER_SLIDE_DISTANCE_DP] = parsed.radialTierSlideDistanceDp.coerceIn(
                RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP,
                RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP,
            )
            prefs[Keys.RADIAL_FAN_CLEAR_SYSTEM_SHADE] = true
            prefs[Keys.ACTION_BUTTON_DYNAMIC_COLOR] = parsed.actionButtonDynamicColor
            if (parsed.actionButtonColorArgb == null) prefs.remove(Keys.ACTION_BUTTON_COLOR_ARGB)
            else prefs[Keys.ACTION_BUTTON_COLOR_ARGB] = parsed.actionButtonColorArgb
            if (parsed.actionButtonIconColorArgb == null) prefs.remove(Keys.ACTION_BUTTON_ICON_COLOR_ARGB)
            else prefs[Keys.ACTION_BUTTON_ICON_COLOR_ARGB] = parsed.actionButtonIconColorArgb
            prefs[Keys.GLOBAL_FONT_FAMILY] = parsed.globalFontFamily
                .takeIf { it in GlobalFontFamilyId.allNames } ?: GlobalFontFamilyId.GOOGLE_SANS
            prefs[Keys.GLOBAL_FONT_SCALE] = parsed.globalFontScale
                .coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
            prefs[Keys.CLOCK_PRIMARY_FONT_SCALE] = parsed.clockPrimaryFontScale.coerceIn(0.65f, 1.65f)
            prefs[Keys.CLOCK_SECONDARY_FONT_SCALE] = parsed.clockSecondaryFontScale.coerceIn(0.65f, 1.65f)
            prefs[Keys.CLOCK_PRIMARY_FONT_FAMILY] = parsed.clockPrimaryFontFamily
                .takeIf { it in ClockFontFamilyId.allIds } ?: ClockFontFamilyId.PRESET
            prefs[Keys.CLOCK_SECONDARY_FONT_FAMILY] = parsed.clockSecondaryFontFamily
                .takeIf { it in ClockFontFamilyId.allIds } ?: ClockFontFamilyId.PRESET
            prefs[Keys.CLOCK_TEXT_ALIGNMENT] = parsed.clockTextAlignment
                .takeIf { it in ClockTextAlignment.allModes } ?: ClockTextAlignment.LEFT
            val importedWidgetMode = parsed.widgetAppearanceMode
                .takeIf { it in WidgetAppearanceMode.allModes }
                ?: when {
                    parsed.clockDarkTranslucent -> WidgetAppearanceMode.TRANSLUCENT_GLASS
                    parsed.clockWidgetColorArgb != null -> WidgetAppearanceMode.CUSTOM_TINT
                    else -> WidgetAppearanceMode.FOLLOW_THEME
                }
            prefs[Keys.WIDGET_APPEARANCE_MODE] = importedWidgetMode
            prefs[Keys.CLOCK_DARK_TRANSLUCENT] = importedWidgetMode == WidgetAppearanceMode.TRANSLUCENT_GLASS
            if (parsed.clockWidgetColorArgb == null) prefs.remove(Keys.CLOCK_WIDGET_COLOR_ARGB)
            else prefs[Keys.CLOCK_WIDGET_COLOR_ARGB] = parsed.clockWidgetColorArgb
            prefs[Keys.CLOCK_GLASS_OPACITY] = parsed.folderPopupOpacity
                .coerceIn(FolderPopupDefaults.MIN_OPACITY, FolderPopupDefaults.MAX_OPACITY)
            prefs[Keys.BUILTIN_HEADER_BACKGROUND_MODE] = parsed.builtInHeaderBackgroundMode
                .takeIf { it in WeatherWidgetBackgroundMode.allModes }
                ?: WeatherWidgetBackgroundMode.GLASS
            prefs[Keys.WEATHER_FOUR_DAY_BACKGROUND_MODE] = parsed.weatherFourDayBackgroundMode
                .takeIf { it in WeatherWidgetBackgroundMode.allModes }
                ?: WeatherWidgetBackgroundMode.GLASS
            prefs[Keys.SHOW_WEATHER_CITY_NAME] = parsed.showWeatherCityName
            prefs[Keys.SHOW_WEATHER_TOP_SCRIM] = parsed.showWeatherTopScrim
            prefs[Keys.USE_AMBIENT_WIDGET_TEXT] = parsed.useAmbientWidgetText
            prefs[Keys.AMBIENT_WIDGET_TEXT_OPACITY] = parsed.ambientWidgetTextOpacity
                .coerceIn(AMBIENT_WIDGET_TEXT_OPACITY_MIN, AMBIENT_WIDGET_TEXT_OPACITY_MAX)
            prefs[Keys.USE_AMBIENT_ORB_SMOKE] = parsed.useAmbientOrbSmoke
            prefs[Keys.OBSIDIAN_ACCENT_COLOR_ARGB] = parsed.obsidianAccentColorArgb
            prefs[Keys.OBSIDIAN_SURFACE_MODE] = ObsidianWidgetDefaults.normalizeSurfaceMode(parsed.obsidianSurfaceMode).name
            prefs[Keys.OBSIDIAN_CUSTOM_DARKNESS_ALPHA] = parsed.obsidianCustomDarknessAlpha.coerceIn(0f, 1f)
            prefs[Keys.OBSIDIAN_FONT_MODE] = ObsidianWidgetDefaults.normalizeFontMode(parsed.obsidianFontMode).name
            prefs[Keys.NOTIFICATIONS_ENABLED] = parsed.notificationsEnabled
            prefs[Keys.APP_BUBBLE_NOTIFICATION_BOX_ENABLED] = parsed.appBubbleNotificationBoxEnabled
            prefs[Keys.NOTIFICATION_PREVIEW_PRIVACY] = parsed.notificationPreviewPrivacy
                .takeIf { it in NotificationPreviewPrivacy.allModes }
                ?: NotificationPreviewPrivacy.FULL
            prefs[Keys.DYNAMIC_WEATHER_WALLPAPER_ENABLED] = parsed.dynamicWeatherWallpaperEnabled
            prefs[Keys.SURFACE_STYLE] = parsed.surfaceStyle
                .takeIf { it in SurfaceStyleId.allModes }
                ?: SurfaceStyleId.AUTO_GLASS
            prefs[Keys.ADAPTIVE_NIGHT_CONTRAST_ENABLED] = true
            prefs[Keys.ADAPTIVE_CONTRAST_THRESHOLD_PERCENT] = 16
            prefs[Keys.AUTO_OPEN_DRAWER_KEYBOARD] = parsed.autoOpenDrawerKeyboard
            prefs[Keys.EDGE_PANEL_ENABLED] = parsed.edgePanelEnabled
            prefs[Keys.EDGE_PANEL_APP_KEYS_JSON] = stringListAdapter.toJson(
                parsed.edgePanelAppKeys.distinct().take(EdgePanelDefaults.MAX_APPS),
            )
            prefs[Keys.EDGE_PANEL_HANDLE_WIDTH_DP] = parsed.edgePanelHandleWidthDp.coerceIn(
                EdgePanelDefaults.MIN_HANDLE_WIDTH_DP,
                EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
            )
            prefs[Keys.EDGE_PANEL_HANDLE_HEIGHT_FRACTION] = parsed.edgePanelHandleHeightFraction.coerceIn(
                EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION,
                EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION,
            )
            prefs[Keys.EDGE_PANEL_HANDLE_OFFSET_Y_FRACTION] = parsed.edgePanelHandleOffsetYFraction.coerceIn(
                EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION,
                EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION,
            )
            prefs[Keys.EDGE_PANEL_AUTO_HIDE_IDLE] = parsed.edgePanelAutoHideIdle
            val sanitizedHub = parsed.wallpaperHubState.sanitized()
            prefs[Keys.HOME_WALLPAPER_SPEC_JSON] = wallpaperSlotAdapter.toJson(parsed.homeWallpaperSpec)
            prefs[Keys.LOCK_WALLPAPER_SPEC_JSON] = wallpaperSlotAdapter.toJson(parsed.lockWallpaperSpec)
            prefs[Keys.WALLPAPER_HUB_STATE_JSON] = wallpaperHubStateAdapter.toJson(sanitizedHub)
            prefs[Keys.PHOTO_SHUFFLE_TARGET] = sanitizedHub.resolvedPhotoShuffleTarget().name
            prefs[Keys.VIDEO_SHUFFLE_TARGET] = sanitizedHub.resolvedVideoShuffleTarget().name
            val importedHomeOverride = parsed.homeWallpaperSpec.directOverrideUriOrNull()
            val importedLockOverride = parsed.lockWallpaperSpec.directOverrideUriOrNull()
            if (importedHomeOverride != null) {
                prefs[Keys.HOME_DIRECT_OVERRIDE_URI] = importedHomeOverride
            } else {
                prefs.remove(Keys.HOME_DIRECT_OVERRIDE_URI)
            }
            if (importedLockOverride != null) {
                prefs[Keys.LOCK_DIRECT_OVERRIDE_URI] = importedLockOverride
            } else {
                prefs.remove(Keys.LOCK_DIRECT_OVERRIDE_URI)
            }
            prefs[Keys.HOME_DOUBLE_TAP_ACTION] = parsed.homeDoubleTapAction
                .takeIf { it in com.example.model.HomeDoubleTapAction.allModes }
                ?: com.example.model.HomeDoubleTapAction.LOCK_SCREEN
            prefs[Keys.BACK_TAP_ENABLED] = parsed.backTapEnabled
            prefs[Keys.BACK_TAP_TOLERANCE] = parsed.backTapTolerance
                .takeIf { it in com.example.model.BackTapTolerance.allKeys }
                ?: com.example.model.BackTapDefaults.DEFAULT_TOLERANCE
            val importedDoubleProfile = parsed.backTapDoubleProfile?.takeIf { it.isValidFor(2) }
            if (importedDoubleProfile == null) {
                prefs.remove(Keys.BACK_TAP_DOUBLE_PROFILE_JSON)
            } else {
                prefs[Keys.BACK_TAP_DOUBLE_PROFILE_JSON] = backTapCalibrationProfileAdapter.toJson(importedDoubleProfile)
            }
            val importedTripleProfile = parsed.backTapTripleProfile?.takeIf { it.isValidFor(3) }
            if (importedTripleProfile == null) {
                prefs.remove(Keys.BACK_TAP_TRIPLE_PROFILE_JSON)
            } else {
                prefs[Keys.BACK_TAP_TRIPLE_PROFILE_JSON] = backTapCalibrationProfileAdapter.toJson(importedTripleProfile)
            }
            prefs[Keys.BACK_TAP_DOUBLE_ACTION] = parsed.backTapDoubleAction
                .takeIf { it in com.example.model.BackTapAction.allModes }
                ?: com.example.model.BackTapDefaults.DEFAULT_DOUBLE_ACTION
            if (parsed.backTapDoubleAppPackage.isNullOrBlank()) {
                prefs.remove(Keys.BACK_TAP_DOUBLE_APP_PACKAGE)
            } else {
                prefs[Keys.BACK_TAP_DOUBLE_APP_PACKAGE] = parsed.backTapDoubleAppPackage.trim()
            }
            prefs[Keys.BACK_TAP_TRIPLE_ACTION] = parsed.backTapTripleAction
                .takeIf { it in com.example.model.BackTapAction.allModes }
                ?: com.example.model.BackTapDefaults.DEFAULT_TRIPLE_ACTION
            if (parsed.backTapTripleAppPackage.isNullOrBlank()) {
                prefs.remove(Keys.BACK_TAP_TRIPLE_APP_PACKAGE)
            } else {
                prefs[Keys.BACK_TAP_TRIPLE_APP_PACKAGE] = parsed.backTapTripleAppPackage.trim()
            }
            prefs[Keys.BACK_TAP_HAPTIC_ENABLED] = parsed.backTapHapticEnabled
            prefs[Keys.QUICK_REPLY_BUBBLES_ENABLED] = parsed.quickReplyBubblesEnabled
            prefs[Keys.QUICK_REPLY_ALLOWED_FILTER] = parsed.quickReplyAllowedFilter
                .takeIf { it in ContactBubbleFilterMode.allModes }
                ?: ContactBubbleFilterMode.FAVORITES
            prefs[Keys.QUICK_REPLY_SELECTED_CONTACT_KEYS_JSON] = stringListAdapter.toJson(
                parsed.quickReplySelectedContactKeys.distinct(),
            )
            if (parsed.quickReplyAnchorXFraction == null) prefs.remove(Keys.QUICK_REPLY_ANCHOR_X_FRACTION)
            else prefs[Keys.QUICK_REPLY_ANCHOR_X_FRACTION] = parsed.quickReplyAnchorXFraction.coerceIn(0f, 1f)
            if (parsed.quickReplyAnchorYFraction == null) prefs.remove(Keys.QUICK_REPLY_ANCHOR_Y_FRACTION)
            else prefs[Keys.QUICK_REPLY_ANCHOR_Y_FRACTION] = parsed.quickReplyAnchorYFraction.coerceIn(0f, 1f)
            prefs[Keys.HEALTH_EDGE_PILL_ENABLED] = parsed.healthEdgePillEnabled
            prefs[Keys.HEALTH_EDGE_PILL_SIDE] = parsed.healthEdgePillSide
                .takeIf { it in com.example.model.HealthEdgeSide.allSides }
                ?: com.example.model.HealthEdgePillDefaults.DEFAULT_SIDE
            prefs[Keys.HEALTH_EDGE_PILL_OFFSET_Y_FRACTION] = parsed.healthEdgePillOffsetYFraction.coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_OFFSET_Y_FRACTION,
                com.example.model.HealthEdgePillDefaults.MAX_OFFSET_Y_FRACTION,
            )
            prefs[Keys.HEALTH_EDGE_PILL_METRICS_JSON] = stringListAdapter.toJson(
                parsed.healthEdgePillMetrics
                    .filter { it in com.example.model.HealthMetricType.allKeys }
                    .distinct()
                    .ifEmpty { com.example.model.HealthEdgePillDefaults.DEFAULT_METRICS },
            )
            prefs[Keys.HEALTH_STEP_GOAL] = parsed.healthStepGoal.coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_STEP_GOAL,
                com.example.model.HealthEdgePillDefaults.MAX_STEP_GOAL,
            )
            prefs[Keys.HEALTH_CALORIE_GOAL] = parsed.healthCalorieGoal.coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_CALORIE_GOAL,
                com.example.model.HealthEdgePillDefaults.MAX_CALORIE_GOAL,
            )
            prefs[Keys.PLACES_USE_LOCATION_BIAS] = parsed.placesUseLocationBias
            val sanitizedPlaylists = com.example.model.BedtimeSpotifyDefaults.normalizePlaylistSlots(
                parsed.spotifySleepPlaylists,
            )
            prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON] = spotifySleepPlaylistListAdapter.toJson(sanitizedPlaylists)
            val validDefaultId = parsed.defaultSpotifySleepPlaylistId
                ?.takeIf { defId -> sanitizedPlaylists.any { it.id == defId } }
                ?: sanitizedPlaylists.firstOrNull()?.id
            if (validDefaultId == null) {
                prefs.remove(Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID)
            } else {
                prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID] = validDefaultId
            }
            prefs[Keys.BEDTIME_SPOTIFY_ENABLED] = parsed.bedtimeSpotifyEnabled
            prefs[Keys.BEDTIME_SPOTIFY_MANUAL_OVERRIDE_ENABLED] = parsed.isBedtimeSpotifyManualOverrideEnabled
            if (parsed.bedtimeSpotifyOrbHorizontalBias == null) prefs.remove(Keys.BEDTIME_SPOTIFY_ORB_HORIZONTAL_BIAS)
            else prefs[Keys.BEDTIME_SPOTIFY_ORB_HORIZONTAL_BIAS] = parsed.bedtimeSpotifyOrbHorizontalBias.coerceIn(0f, 1f)
            if (parsed.bedtimeSpotifyOrbVerticalBias == null) prefs.remove(Keys.BEDTIME_SPOTIFY_ORB_VERTICAL_BIAS)
            else prefs[Keys.BEDTIME_SPOTIFY_ORB_VERTICAL_BIAS] = parsed.bedtimeSpotifyOrbVerticalBias.coerceIn(0f, 1f)
            prefs[Keys.WAKE_UP_ALARM_ENABLED] = parsed.wakeUpAlarmEnabled
            prefs[Keys.WAKE_UP_ALARM_HOUR] = parsed.wakeUpAlarmHour.coerceIn(0, 23)
            prefs[Keys.WAKE_UP_ALARM_MINUTE] = parsed.wakeUpAlarmMinute.coerceIn(0, 59)
            val sanitizedCustomThemes = parsed.customThemes
                .filter { it.id.isNotBlank() && !VeilThemePresets.isBuiltInId(it.id) }
                .map { it.copy(isBuiltIn = false) }
                .distinctBy { it.id }
            prefs[Keys.CUSTOM_THEMES_JSON] = veilThemeListAdapter.toJson(sanitizedCustomThemes)
            val validThemeId = parsed.activeThemeId.trim().takeIf { id ->
                id.isNotEmpty() && (VeilThemePresets.isBuiltInId(id) || sanitizedCustomThemes.any { it.id == id })
            } ?: VeilThemePresetIds.FROSTED
            prefs[Keys.ACTIVE_THEME_ID] = validThemeId
            val parsedMasterEdits = parsed.activeThemeMasterEdits?.takeIf { it.hasAnyEdit }
            if (parsedMasterEdits == null) {
                prefs.remove(Keys.ACTIVE_THEME_MASTER_EDITS_JSON)
            } else {
                prefs[Keys.ACTIVE_THEME_MASTER_EDITS_JSON] = veilMasterThemeEditsAdapter.toJson(parsedMasterEdits)
            }
            prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            prefs[Keys.INITIALIZED_DEFAULTS] = true
        }
        WallpaperConfigStore.write(
            context = context,
            home = parsed.homeWallpaperSpec,
            lock = parsed.lockWallpaperSpec,
            hubState = parsed.wallpaperHubState.sanitized(),
            notifyService = true,
        )
        return true
    }

    suspend fun setShowBuiltInClock(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_BUILTIN_CLOCK] = show }
    }

    suspend fun setShowBuiltInWeather(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_BUILTIN_WEATHER] = show }
    }

    suspend fun setClockSettings(
        clockStyleId: String,
        showAlarm: Boolean,
        showBattery: Boolean,
    ) {
        context.launcherDataStore.edit {
            it[Keys.CLOCK_STYLE_ID] = ClockStyleId.resolveActiveStyleId(clockStyleId)
            it[Keys.SHOW_CLOCK_ALARM] = showAlarm
            it[Keys.SHOW_CLOCK_BATTERY] = showBattery
        }
    }

    suspend fun setClockTimeColorMode(mode: String) {
        val safe = ClockTimeColorMode.normalize(mode)
        context.launcherDataStore.edit {
            it[Keys.CLOCK_TIME_COLOR_MODE] = safe
        }
    }

    suspend fun setClockOverlapLayout(layout: String) {
        val safe = ClockOverlapLayout.normalize(layout)
        context.launcherDataStore.edit {
            it[Keys.CLOCK_OVERLAP_LAYOUT] = safe
        }
    }

    suspend fun setAnalogForecastStyle(styleId: String) {
        val safe = AnalogForecastStyleId.normalize(styleId)
        context.launcherDataStore.edit {
            it[Keys.ANALOG_FORECAST_STYLE] = safe
        }
    }

    suspend fun setGlobalFontFamily(fontFamily: String) {
        val safe = fontFamily.takeIf { it in GlobalFontFamilyId.allNames }
            ?: GlobalFontFamilyId.GOOGLE_SANS
        context.launcherDataStore.edit {
            it[Keys.GLOBAL_FONT_FAMILY] = safe
        }
    }

    suspend fun setGlobalFontScale(fontScale: Float) {
        val clamped = fontScale.coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
        val snapped = ((clamped * 20f).roundToInt() / 20f)
            .coerceIn(GLOBAL_FONT_SCALE_MIN, GLOBAL_FONT_SCALE_MAX)
        context.launcherDataStore.edit {
            it[Keys.GLOBAL_FONT_SCALE] = snapped
        }
    }

    suspend fun setClockFontFamilies(
        primaryFont: String,
        secondaryFont: String,
    ) {
        context.launcherDataStore.edit {
            it[Keys.CLOCK_PRIMARY_FONT_FAMILY] = primaryFont.takeIf { f -> f in ClockFontFamilyId.allIds }
                ?: ClockFontFamilyId.PRESET
            it[Keys.CLOCK_SECONDARY_FONT_FAMILY] = secondaryFont.takeIf { f -> f in ClockFontFamilyId.allIds }
                ?: ClockFontFamilyId.PRESET
        }
    }

    suspend fun setClockTextAlignment(alignment: String) {
        val safe = alignment.takeIf { it in ClockTextAlignment.allModes } ?: ClockTextAlignment.LEFT
        context.launcherDataStore.edit { it[Keys.CLOCK_TEXT_ALIGNMENT] = safe }
    }

    suspend fun setClockDarkTranslucent(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.CLOCK_DARK_TRANSLUCENT] = enabled
            it[Keys.WIDGET_APPEARANCE_MODE] = if (enabled) {
                WidgetAppearanceMode.TRANSLUCENT_GLASS
            } else if (it[Keys.CLOCK_WIDGET_COLOR_ARGB] != null) {
                WidgetAppearanceMode.CUSTOM_TINT
            } else {
                WidgetAppearanceMode.FOLLOW_THEME
            }
        }
    }

    suspend fun setClockWidgetColorArgb(argb: Long?) {
        context.launcherDataStore.edit {
            if (argb == null) {
                it.remove(Keys.CLOCK_WIDGET_COLOR_ARGB)
            } else {
                it[Keys.CLOCK_WIDGET_COLOR_ARGB] = argb
                it[Keys.WIDGET_APPEARANCE_MODE] = WidgetAppearanceMode.CUSTOM_TINT
                it[Keys.CLOCK_DARK_TRANSLUCENT] = false
            }
        }
    }

    suspend fun setWidgetAppearanceMode(mode: String) {
        val safe = mode.takeIf { it in WidgetAppearanceMode.allModes }
            ?: WidgetAppearanceMode.FOLLOW_THEME
        context.launcherDataStore.edit {
            it[Keys.WIDGET_APPEARANCE_MODE] = safe
            it[Keys.CLOCK_DARK_TRANSLUCENT] = (safe == WidgetAppearanceMode.TRANSLUCENT_GLASS)
        }
    }

    suspend fun setClockGlassOpacity(opacity: Float) {
        setFolderPopupOpacity(opacity)
    }

    suspend fun setBuiltInHeaderBackgroundMode(mode: String) {
        val safe = mode.takeIf { it in WeatherWidgetBackgroundMode.allModes }
            ?: WeatherWidgetBackgroundMode.GLASS
        context.launcherDataStore.edit {
            it[Keys.BUILTIN_HEADER_BACKGROUND_MODE] = safe
        }
    }

    suspend fun setWeatherFourDayBackgroundMode(mode: String) {
        val safe = mode.takeIf { it in WeatherWidgetBackgroundMode.allModes }
            ?: WeatherWidgetBackgroundMode.GLASS
        context.launcherDataStore.edit {
            it[Keys.WEATHER_FOUR_DAY_BACKGROUND_MODE] = safe
        }
    }

    suspend fun setShowWeatherCityName(show: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.SHOW_WEATHER_CITY_NAME] = show
        }
    }

    suspend fun setShowWeatherTopScrim(show: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.SHOW_WEATHER_TOP_SCRIM] = show
        }
    }

    suspend fun setUseAmbientWidgetText(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.USE_AMBIENT_WIDGET_TEXT] = enabled
        }
    }

    suspend fun setAmbientWidgetTextOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(AMBIENT_WIDGET_TEXT_OPACITY_MIN, AMBIENT_WIDGET_TEXT_OPACITY_MAX)
        context.launcherDataStore.edit {
            it[Keys.AMBIENT_WIDGET_TEXT_OPACITY] = clamped
        }
    }

    suspend fun setUseAmbientOrbSmoke(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.USE_AMBIENT_ORB_SMOKE] = enabled
        }
    }

    suspend fun setObsidianAccentColorArgb(argb: Long) {
        context.launcherDataStore.edit {
            it[Keys.OBSIDIAN_ACCENT_COLOR_ARGB] = argb or 0xFF000000L
        }
    }

    suspend fun setObsidianSurfaceMode(mode: String) {
        val normalized = ObsidianWidgetDefaults.normalizeSurfaceMode(mode).name
        context.launcherDataStore.edit {
            it[Keys.OBSIDIAN_SURFACE_MODE] = normalized
        }
    }

    suspend fun setObsidianCustomDarknessAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0f, 1f)
        context.launcherDataStore.edit {
            it[Keys.OBSIDIAN_CUSTOM_DARKNESS_ALPHA] = clamped
        }
    }

    suspend fun setObsidianFontMode(mode: String) {
        val normalized = ObsidianWidgetDefaults.normalizeFontMode(mode).name
        context.launcherDataStore.edit {
            it[Keys.OBSIDIAN_FONT_MODE] = normalized
        }
    }

    suspend fun setHeaderFontScale(fontScale: Float) {
        val clamped = fontScale.coerceIn(
            ClockWidgetDefaults.MIN_FONT_SCALE,
            ClockWidgetDefaults.MAX_FONT_SCALE,
        )
        val snapped = ((clamped * 20f).roundToInt() / 20f).coerceIn(
            ClockWidgetDefaults.MIN_FONT_SCALE,
            ClockWidgetDefaults.MAX_FONT_SCALE,
        )
        context.launcherDataStore.edit {
            it[Keys.HEADER_FONT_SCALE] = snapped
        }
    }

    private fun applyStylePatch(
        page: StackedWidgetPage,
        clockStyleId: String? = null,
        backgroundMode: String? = null,
        glassOpacity: Float? = null,
        primaryFontFamily: String? = null,
        secondaryFontFamily: String? = null,
        textAlignment: String? = null,
        fontScale: Float? = null,
        clockTimeColorMode: String? = null,
        clockOverlapLayout: String? = null,
        weatherFocusForecastMode: String? = null,
        weatherFocusShowUvPrecip: Boolean? = null,
        weatherFocusShowFooter: Boolean? = null,
        analogClockStyle: String? = null,
        analogClockColorMode: String? = null,
        analogClockShowSecondHand: Boolean? = null,
        analogForecastStyle: String? = null,
        obsidianEnabledModules: List<String>? = null,
        obsidianCalendarViewMode: String? = null,
    ): StackedWidgetPage {
        val safeStyle = clockStyleId?.let { ClockStyleId.resolveActiveStyleId(it) }
        val safeBg = backgroundMode?.takeIf { it in WeatherWidgetBackgroundMode.allModes }
        val safeOpacity = glassOpacity?.let {
            val clamped = it.coerceIn(ClockWidgetDefaults.MIN_GLASS_OPACITY, ClockWidgetDefaults.MAX_GLASS_OPACITY)
            ((clamped * 20f).roundToInt() / 20f).coerceIn(
                ClockWidgetDefaults.MIN_GLASS_OPACITY,
                ClockWidgetDefaults.MAX_GLASS_OPACITY,
            )
        }
        val safePrimary = primaryFontFamily?.takeIf { it in ClockFontFamilyId.allIds }
        val safeSecondary = secondaryFontFamily?.takeIf { it in ClockFontFamilyId.allIds }
        val safeAlign = textAlignment?.takeIf { it in ClockTextAlignment.allModes }
        val safeFontScale = fontScale?.let {
            val clamped = it.coerceIn(ClockWidgetDefaults.MIN_FONT_SCALE, ClockWidgetDefaults.MAX_FONT_SCALE)
            ((clamped * 20f).roundToInt() / 20f).coerceIn(
                ClockWidgetDefaults.MIN_FONT_SCALE,
                ClockWidgetDefaults.MAX_FONT_SCALE,
            )
        }
        val safeColorMode = clockTimeColorMode?.let { ClockTimeColorMode.normalize(it) }
        val safeOverlapLayout = clockOverlapLayout?.let { ClockOverlapLayout.normalize(it) }
        val safeForecastMode = weatherFocusForecastMode?.let { WeatherFocusForecastMode.normalize(it) }
        val safeAnalogStyle = analogClockStyle?.let { AnalogClockStyleId.normalize(it) }
        val safeAnalogColorMode = analogClockColorMode?.let { AnalogClockColorMode.normalize(it) }
        val safeAnalogForecastStyle = analogForecastStyle?.let { AnalogForecastStyleId.normalize(it) }
        return page.migrateLegacyWeatherWidget().copy(
            clockStyleId = safeStyle ?: page.clockStyleId,
            backgroundMode = safeBg ?: page.backgroundMode,
            glassOpacity = safeOpacity ?: page.glassOpacity,
            primaryFontFamily = safePrimary ?: page.primaryFontFamily,
            secondaryFontFamily = safeSecondary ?: page.secondaryFontFamily,
            textAlignment = safeAlign ?: page.textAlignment,
            fontScale = safeFontScale ?: page.fontScale,
            clockTimeColorMode = safeColorMode ?: page.clockTimeColorMode,
            clockOverlapLayout = safeOverlapLayout ?: page.clockOverlapLayout,
            weatherFocusForecastMode = safeForecastMode ?: page.weatherFocusForecastMode,
            weatherFocusShowUvPrecip = weatherFocusShowUvPrecip ?: page.weatherFocusShowUvPrecip,
            weatherFocusShowFooter = weatherFocusShowFooter ?: page.weatherFocusShowFooter,
            analogClockStyle = safeAnalogStyle ?: page.analogClockStyle,
            analogClockColorMode = safeAnalogColorMode ?: page.analogClockColorMode,
            analogClockShowSecondHand = analogClockShowSecondHand ?: page.analogClockShowSecondHand,
            analogForecastStyle = safeAnalogForecastStyle ?: page.analogForecastStyle,
            obsidianEnabledModules = obsidianEnabledModules?.let {
                ObsidianWidgetDefaults.normalizeModuleNames(it)
            } ?: page.obsidianEnabledModules,
            obsidianCalendarViewMode = obsidianCalendarViewMode?.let {
                ObsidianWidgetDefaults.normalizeCalendarViewMode(it).name
            } ?: page.obsidianCalendarViewMode,
        )
    }

    private fun applyStylePatchToSlot(
        slot: WidgetSlotConfig,
        pageId: String?,
        clockStyleId: String? = null,
        backgroundMode: String? = null,
        glassOpacity: Float? = null,
        primaryFontFamily: String? = null,
        secondaryFontFamily: String? = null,
        textAlignment: String? = null,
        fontScale: Float? = null,
        clockTimeColorMode: String? = null,
        clockOverlapLayout: String? = null,
        weatherFocusForecastMode: String? = null,
        weatherFocusShowUvPrecip: Boolean? = null,
        weatherFocusShowFooter: Boolean? = null,
        analogClockStyle: String? = null,
        analogClockColorMode: String? = null,
        analogClockShowSecondHand: Boolean? = null,
        analogForecastStyle: String? = null,
        obsidianEnabledModules: List<String>? = null,
        obsidianCalendarViewMode: String? = null,
    ): WidgetSlotConfig {
        val migratedSlot = slot.migrateLegacyWeatherWidget()
        val pages = migratedSlot.resolvedPages()
        val targetIndex = if (pageId != null) {
            pages.indexOfFirst { it.id == pageId }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
        val updatedPages = pages.mapIndexed { idx, p ->
            if (idx == targetIndex) {
                applyStylePatch(
                    page = p,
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
            } else {
                p
            }
        }
        val head = updatedPages.first()
        val obsidianModuleSetChanged = obsidianEnabledModules != null &&
            ObsidianWidgetDefaults.normalizeModuleNames(obsidianEnabledModules).toSet() !=
            ObsidianWidgetDefaults.normalizeModuleNames(migratedSlot.obsidianEnabledModules).toSet()
        val updatedSlot = migratedSlot.copy(
            builtInId = head.builtInId,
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
            customHeightDp = if (
                weatherFocusForecastMode != null ||
                weatherFocusShowFooter != null ||
                weatherFocusShowUvPrecip != null ||
                obsidianModuleSetChanged
            ) {
                null
            } else {
                migratedSlot.customHeightDp
            },
            stackedItems = if (migratedSlot.stackedItems.isNotEmpty()) updatedPages else emptyList(),
        )
        val previousDefaultWidth = migratedSlot.defaultWidthFraction()
        val nextDefaultWidth = updatedSlot.defaultWidthFraction()
        val adjustedWidthFraction = when {
            weatherFocusForecastMode != null -> when {
                updatedSlot.isCompactWeatherFocusOff() -> {
                    if (updatedSlot.widthFraction >= 0.90f) {
                        WidgetSlotConfig.COMPACT_WEATHER_FOCUS_DEFAULT_WIDTH_FRACTION
                    } else {
                        updatedSlot.widthFraction.coerceIn(updatedSlot.minWidthFraction(), 1.0f)
                    }
                }
                updatedSlot.widthFraction <= 0.55f -> 1.0f
                else -> updatedSlot.widthFraction.coerceIn(updatedSlot.minWidthFraction(), 1.0f)
            }
            clockOverlapLayout != null || clockStyleId != null -> {
                if (kotlin.math.abs(nextDefaultWidth - previousDefaultWidth) > 0.01f) {
                    nextDefaultWidth
                } else {
                    updatedSlot.widthFraction.coerceIn(updatedSlot.minWidthFraction(), 1.0f)
                }
            }
            else -> updatedSlot.widthFraction.coerceIn(updatedSlot.minWidthFraction(), 1.0f)
        }
        return updatedSlot.copy(widthFraction = adjustedWidthFraction)
    }

    suspend fun updateHeaderWidgetStyle(
        slotId: String,
        pageId: String? = null,
        clockStyleId: String? = null,
        backgroundMode: String? = null,
        glassOpacity: Float? = null,
        primaryFontFamily: String? = null,
        secondaryFontFamily: String? = null,
        textAlignment: String? = null,
        fontScale: Float? = null,
        clockTimeColorMode: String? = null,
        clockOverlapLayout: String? = null,
        weatherFocusForecastMode: String? = null,
        weatherFocusShowUvPrecip: Boolean? = null,
        weatherFocusShowFooter: Boolean? = null,
        analogClockStyle: String? = null,
        analogClockColorMode: String? = null,
        analogClockShowSecondHand: Boolean? = null,
        analogForecastStyle: String? = null,
        obsidianEnabledModules: List<String>? = null,
        obsidianCalendarViewMode: String? = null,
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { slot ->
                if (slot.id == slotId) {
                    applyStylePatchToSlot(
                        slot = slot,
                        pageId = pageId,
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
                } else {
                    slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun updateBuiltInHeaderStackPageStyle(
        pageId: String,
        clockStyleId: String? = null,
        backgroundMode: String? = null,
        glassOpacity: Float? = null,
        primaryFontFamily: String? = null,
        secondaryFontFamily: String? = null,
        textAlignment: String? = null,
        fontScale: Float? = null,
        clockTimeColorMode: String? = null,
        clockOverlapLayout: String? = null,
        weatherFocusForecastMode: String? = null,
        weatherFocusShowUvPrecip: Boolean? = null,
        weatherFocusShowFooter: Boolean? = null,
        analogClockStyle: String? = null,
        analogClockColorMode: String? = null,
        analogClockShowSecondHand: Boolean? = null,
        analogForecastStyle: String? = null,
        obsidianEnabledModules: List<String>? = null,
        obsidianCalendarViewMode: String? = null,
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.BUILTIN_HEADER_STACK_JSON]?.let {
                runCatching { stackedPageListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { page ->
                if (page.id == pageId) {
                    applyStylePatch(
                        page = page,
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
                } else {
                    page
                }
            }
            prefs[Keys.BUILTIN_HEADER_STACK_JSON] = stackedPageListAdapter.toJson(current)
        }
    }

    suspend fun updateFolderWidgetStyle(
        folderId: String,
        pageId: String? = null,
        clockStyleId: String? = null,
        backgroundMode: String? = null,
        glassOpacity: Float? = null,
        primaryFontFamily: String? = null,
        secondaryFontFamily: String? = null,
        textAlignment: String? = null,
        fontScale: Float? = null,
        clockTimeColorMode: String? = null,
        clockOverlapLayout: String? = null,
        weatherFocusForecastMode: String? = null,
        weatherFocusShowUvPrecip: Boolean? = null,
        weatherFocusShowFooter: Boolean? = null,
        analogClockStyle: String? = null,
        analogClockColorMode: String? = null,
        analogClockShowSecondHand: Boolean? = null,
        analogForecastStyle: String? = null,
        obsidianEnabledModules: List<String>? = null,
        obsidianCalendarViewMode: String? = null,
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                val top = folder.topWidget
                if (folder.id == folderId && top != null) {
                    folder.copy(
                        topWidget = applyStylePatchToSlot(
                            slot = top,
                            pageId = pageId,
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
                        ),
                    )
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun setGlobalFolderColorArgb(argb: Long?) {
        context.launcherDataStore.edit {
            if (argb == null) it.remove(Keys.GLOBAL_FOLDER_COLOR_ARGB)
            else it[Keys.GLOBAL_FOLDER_COLOR_ARGB] = argb
        }
    }

    suspend fun setBuiltInHeaderStackable(stackable: Boolean) {
        context.launcherDataStore.edit { it[Keys.BUILTIN_HEADER_STACKABLE] = stackable }
    }

    suspend fun appendPageToBuiltInHeader(page: StackedWidgetPage) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.BUILTIN_HEADER_STACK_JSON]?.let {
                runCatching { stackedPageListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty()
            // Page 0 is the built-in clock/weather header; extra pages capped so total <= MAX_HEADER_STACK_SIZE
            if (current.size + 1 >= WidgetSlotConfig.MAX_HEADER_STACK_SIZE) return@edit
            val updated = current + page
            prefs[Keys.BUILTIN_HEADER_STACK_JSON] = stackedPageListAdapter.toJson(updated)
            prefs[Keys.BUILTIN_HEADER_STACKABLE] = true
        }
    }

    suspend fun removePageFromBuiltInHeader(pageId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.BUILTIN_HEADER_STACK_JSON]?.let {
                runCatching { stackedPageListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty()
            val remaining = current.filterNot { it.id == pageId }
            prefs[Keys.BUILTIN_HEADER_STACK_JSON] = stackedPageListAdapter.toJson(remaining)
        }
    }

    suspend fun setBuiltInHeaderTransform(
        topOffsetDp: Float,
        offsetXDp: Float,
        fontScale: Float,
        widthFraction: Float,
    ) {
        context.launcherDataStore.edit {
            it[Keys.HEADER_TOP_OFFSET_DP] = topOffsetDp.coerceIn(-160f, 960f)
            it[Keys.BUILTIN_HEADER_OFFSET_X_DP] = offsetXDp.coerceIn(-400f, 520f)
            it[Keys.HEADER_FONT_SCALE] = fontScale.coerceIn(
                ClockWidgetDefaults.MIN_FONT_SCALE,
                ClockWidgetDefaults.MAX_FONT_SCALE,
            )
            it[Keys.BUILTIN_HEADER_WIDTH_FRACTION] = widthFraction.coerceIn(
                WidgetSlotConfig.COMPACT_WIDGET_MIN_WIDTH_FRACTION,
                1.0f,
            )
        }
    }

    suspend fun setMusicPlayerPosition(xDp: Float, yDp: Float) {
        context.launcherDataStore.edit {
            it[Keys.MUSIC_PLAYER_OFFSET_X_DP] = xDp.coerceIn(-400f, 1200f)
            it[Keys.MUSIC_PLAYER_OFFSET_Y_DP] = yDp.coerceIn(-160f, 1600f)
        }
    }

    suspend fun addHeaderWidget(
        widget: WidgetSlotConfig,
        targetPageId: String = widget.pageId,
    ) {
        context.launcherDataStore.edit { prefs ->
            val validPages = readNormalizedPages(prefs)
            val resolvedPageId = HomePageDefaults.resolvedPageId(targetPageId, validPages)
            val alignedWidget = widget.copy(
                pageId = resolvedPageId,
                stackedItems = widget.stackedItems.map { it.copy(pageId = resolvedPageId) },
            )
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().toMutableList()
            current.add(alignedWidget)
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun setHeaderWidgetClockStyle(widgetId: String, clockStyleId: String) {
        val safeStyle = ClockStyleId.resolveActiveStyleId(clockStyleId)
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { slot ->
                if (slot.id == widgetId) {
                    val updatedStack = if (slot.stackedItems.isNotEmpty()) {
                        slot.stackedItems.mapIndexed { idx, p ->
                            if (idx == 0 && p.type == WidgetSlotConfig.TYPE_BUILTIN) {
                                p.copy(clockStyleId = safeStyle)
                            } else {
                                p
                            }
                        }
                    } else {
                        slot.stackedItems
                    }
                    slot.copy(clockStyleId = safeStyle, stackedItems = updatedStack)
                } else {
                    slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun removeHeaderWidget(widgetId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().filterNot { it.id == widgetId }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun updateHeaderWidgetLayout(
        widgetId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { slot ->
                if (slot.id == widgetId) {
                    slot.copy(
                        widthFraction = widthFraction.coerceIn(slot.minWidthFraction(), 1.0f),
                        customHeightDp = customHeightDp?.coerceIn(64, slot.maxHeightDp()),
                        offsetXdp = offsetXdp.coerceIn(-400f, 520f),
                        offsetYdp = offsetYdp.coerceIn(-200f, 1100f),
                    )
                } else {
                    slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun moveWidgetToPage(
        widgetId: String,
        targetPageId: String,
        offsetXdp: Float,
        offsetYdp: Float,
        widthFraction: Float? = null,
        customHeightDp: Int? = null,
    ) {
        context.launcherDataStore.edit { prefs ->
            val validPages = readNormalizedPages(prefs)
            val resolvedPageId = HomePageDefaults.resolvedPageId(targetPageId, validPages)
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { slot ->
                if (slot.id == widgetId) {
                    slot.copy(
                        pageId = resolvedPageId,
                        stackedItems = slot.stackedItems.map { it.copy(pageId = resolvedPageId) },
                        widthFraction = (widthFraction ?: slot.widthFraction)
                            .coerceIn(slot.minWidthFraction(), 1.0f),
                        customHeightDp = (customHeightDp ?: slot.customHeightDp)
                            ?.coerceIn(64, slot.maxHeightDp()),
                        offsetXdp = offsetXdp.coerceIn(-400f, 520f),
                        offsetYdp = offsetYdp.coerceIn(-200f, 1100f),
                    )
                } else {
                    slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun setHeaderWidgetStackable(widgetId: String, stackable: Boolean) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { slot ->
                if (slot.id == widgetId) {
                    slot.copy(
                        isStackable = stackable,
                        stackedItems = if (stackable && slot.stackedItems.isEmpty()) {
                            slot.resolvedPages()
                        } else {
                            slot.stackedItems
                        },
                    )
                } else {
                    slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun appendPageToHeaderWidget(widgetId: String, page: StackedWidgetPage) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { slot ->
                if (slot.id == widgetId) {
                    slot.withAddedPage(page, WidgetSlotConfig.MAX_HEADER_STACK_SIZE)
                } else {
                    slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun removePageFromHeaderWidget(widgetId: String, pageId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().mapNotNull { slot ->
                if (slot.id == widgetId) slot.withRemovedPage(pageId) else slot
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(current)
        }
    }

    suspend fun mergeHeaderWidgets(targetWidgetId: String, sourceWidgetId: String) {
        if (targetWidgetId == sourceWidgetId) return
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HEADER_WIDGETS_JSON]?.let {
                runCatching { widgetListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty()
            val target = current.firstOrNull { it.id == targetWidgetId } ?: return@edit
            val source = current.firstOrNull { it.id == sourceWidgetId } ?: return@edit
            val combined = (target.resolvedPages() + source.resolvedPages())
                .take(WidgetSlotConfig.MAX_HEADER_STACK_SIZE)
                .map { it.copy(pageId = target.pageId) }
            if (combined.size <= target.resolvedPages().size) return@edit
            val updatedTarget = target.copy(
                stackedItems = combined,
                isStackable = true,
            )
            val next = current.mapNotNull { slot ->
                when (slot.id) {
                    targetWidgetId -> updatedTarget
                    sourceWidgetId -> null
                    else -> slot
                }
            }
            prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(next)
        }
    }

    suspend fun setShowFolderLabels(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_FOLDER_LABELS] = show }
    }

    suspend fun setHideDesktopFolders(hide: Boolean) {
        context.launcherDataStore.edit { it[Keys.HIDE_DESKTOP_FOLDERS] = hide }
    }

    suspend fun setFolderPopupShowLabels(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.FOLDER_POPUP_SHOW_LABELS] = show }
    }

    suspend fun setDrawerShowAppNames(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.DRAWER_SHOW_APP_NAMES] = show }
    }

    suspend fun setFolderPopupOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(
            FolderPopupDefaults.MIN_OPACITY,
            FolderPopupDefaults.MAX_OPACITY,
        )
        val snapped = ((clamped * 20f).roundToInt() / 20f).coerceIn(
            FolderPopupDefaults.MIN_OPACITY,
            FolderPopupDefaults.MAX_OPACITY,
        )
        context.launcherDataStore.edit {
            it[Keys.FOLDER_POPUP_OPACITY] = snapped
            it[Keys.CLOCK_GLASS_OPACITY] = snapped
        }
    }

    suspend fun renameApp(componentKey: String, customLabel: String?) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_APP_LABELS_JSON]?.let { json ->
                runCatching { stringMapAdapter.fromJson(json) }.getOrNull()
            }.orEmpty().toMutableMap()
            val trimmed = customLabel?.trim().orEmpty()
            if (trimmed.isEmpty()) {
                current.remove(componentKey)
            } else {
                current[componentKey] = trimmed
            }
            prefs[Keys.CUSTOM_APP_LABELS_JSON] = stringMapAdapter.toJson(current)
        }
    }

    suspend fun setCustomAppIcon(componentKey: String, override: CustomAppIconOverride?) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_APP_ICONS_JSON]?.let { json ->
                runCatching { customAppIconMapAdapter.fromJson(json) }.getOrNull()
            }.orEmpty().toMutableMap()
            if (override == null || override.packPackage.isBlank() || override.drawableName.isBlank()) {
                current.remove(componentKey)
            } else {
                current[componentKey] = override
            }
            prefs[Keys.CUSTOM_APP_ICONS_JSON] = customAppIconMapAdapter.toJson(current)
        }
    }

    suspend fun setMenuIconScale(scale: Float) {
        context.launcherDataStore.edit { it[Keys.MENU_ICON_SCALE] = scale.coerceIn(0.80f, 2.20f) }
    }

    suspend fun setIconStyle(useMonochrome: Boolean, iconPackPackage: String?) {
        context.launcherDataStore.edit {
            it[Keys.USE_MONOCHROME_ICONS] = useMonochrome
            it[Keys.USE_FILLED_COLOR_ICONS] = false
            it[Keys.USE_VEIL_GLASS_ICONS] = false
            if (iconPackPackage.isNullOrBlank()) it.remove(Keys.ICON_PACK_PACKAGE)
            else it[Keys.ICON_PACK_PACKAGE] = iconPackPackage
        }
    }

    suspend fun setFilledColorIconStyle() {
        context.launcherDataStore.edit {
            it[Keys.USE_FILLED_COLOR_ICONS] = true
            it[Keys.USE_VEIL_GLASS_ICONS] = false
            it[Keys.USE_MONOCHROME_ICONS] = false
            it.remove(Keys.ICON_PACK_PACKAGE)
        }
    }

    suspend fun setVeilGlassIconStyle() {
        context.launcherDataStore.edit {
            it[Keys.USE_VEIL_GLASS_ICONS] = true
            it[Keys.USE_FILLED_COLOR_ICONS] = false
            it[Keys.USE_MONOCHROME_ICONS] = false
            it.remove(Keys.ICON_PACK_PACKAGE)
        }
    }

    suspend fun setShowSystemBars(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_SYSTEM_BARS] = show }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setAppBubbleNotificationBoxEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.APP_BUBBLE_NOTIFICATION_BOX_ENABLED] = enabled }
    }

    suspend fun setNotificationPreviewPrivacy(mode: String) {
        val safe = mode.takeIf { it in NotificationPreviewPrivacy.allModes }
            ?: NotificationPreviewPrivacy.FULL
        context.launcherDataStore.edit { it[Keys.NOTIFICATION_PREVIEW_PRIVACY] = safe }
    }

    suspend fun setDynamicWeatherWallpaperEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.DYNAMIC_WEATHER_WALLPAPER_ENABLED] = enabled }
    }

    suspend fun setSurfaceStyle(style: String) {
        val safe = style.takeIf { it in SurfaceStyleId.allModes } ?: SurfaceStyleId.AUTO_GLASS
        context.launcherDataStore.edit { it[Keys.SURFACE_STYLE] = safe }
    }

    suspend fun setAutoOpenDrawerKeyboard(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.AUTO_OPEN_DRAWER_KEYBOARD] = enabled }
    }

    suspend fun toggleFavorite(key: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().toMutableList()
            if (key in current) current.remove(key) else current.add(key)
            prefs[Keys.FAVORITES_JSON] = stringListAdapter.toJson(current)
        }
    }

    suspend fun addFavoriteApp(key: String, xDp: Float? = null, yDp: Float? = null) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().toMutableList()
            if (key !in current) {
                current.add(key)
                prefs[Keys.FAVORITES_JSON] = stringListAdapter.toJson(current)
            }
            if (xDp != null && yDp != null) {
                val positions = prefs[Keys.FAVORITE_POSITIONS_JSON]?.let {
                    runCatching { homePositionMapAdapter.fromJson(it) }.getOrNull()
                }.orEmpty().toMutableMap()
                positions[key] = HomeItemPosition(xDp = xDp, yDp = yDp)
                prefs[Keys.FAVORITE_POSITIONS_JSON] = homePositionMapAdapter.toJson(positions)
            }
        }
    }

    suspend fun removeFavoriteApp(key: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().filterNot { it == key }
            prefs[Keys.FAVORITES_JSON] = stringListAdapter.toJson(current)
            val positions = prefs[Keys.FAVORITE_POSITIONS_JSON]?.let {
                runCatching { homePositionMapAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().toMutableMap()
            if (positions.remove(key) != null) {
                prefs[Keys.FAVORITE_POSITIONS_JSON] = homePositionMapAdapter.toJson(positions)
            }
        }
    }

    suspend fun setFavoriteAppPosition(key: String, xDp: Float, yDp: Float) {
        context.launcherDataStore.edit { prefs ->
            val positions = prefs[Keys.FAVORITE_POSITIONS_JSON]?.let {
                runCatching { homePositionMapAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().toMutableMap()
            positions[key] = HomeItemPosition(
                xDp = xDp.coerceIn(0f, 900f),
                yDp = yDp.coerceIn(-160f, 1200f),
                pageId = HomePageDefaults.normalizePageId(positions[key]?.pageId),
            )
            prefs[Keys.FAVORITE_POSITIONS_JSON] = homePositionMapAdapter.toJson(positions)
        }
    }

    suspend fun setFolderPosition(folderId: String, xDp: Float, yDp: Float) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                if (folder.id == folderId) {
                    folder.copy(
                        offsetXdp = xDp.coerceIn(0f, 900f),
                        offsetYdp = yDp.coerceIn(-160f, 1200f),
                    )
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun upsertFolder(folder: AppFolder) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().toMutableList()
            val normalizedId = folder.id.ifBlank { "folder_${UUID.randomUUID()}" }
            val existingIndex = current.indexOfFirst { it.id == normalizedId }
            val existing = current.getOrNull(existingIndex)
            val validPages = readNormalizedPages(prefs)
            val resolvedFolderPageId = HomePageDefaults.resolvedPageId(folder.pageId, validPages)
            val alignedTopWidget = folder.topWidget?.let { slot ->
                slot.copy(
                    pageId = resolvedFolderPageId,
                    stackedItems = slot.stackedItems.map { it.copy(pageId = resolvedFolderPageId) },
                )
            }
            val updatedFolder = folder.copy(
                id = normalizedId,
                pageId = resolvedFolderPageId,
                appKeys = folder.appKeys.distinct(),
                quickSlots = folder.quickSlots.normalizeQuickSlots(),
                topWidget = alignedTopWidget,
                offsetXdp = folder.offsetXdp ?: existing?.offsetXdp,
                offsetYdp = folder.offsetYdp ?: existing?.offsetYdp,
            )
            if (existingIndex >= 0) {
                current[existingIndex] = updatedFolder
            } else {
                current.add(updatedFolder)
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun absorbFolderIntoRadialFan(folderId: String) {
        setFolderPlacement(
            folderId = folderId,
            showOnDesktop = false,
            showInRadialFan = true,
        )
    }

    suspend fun moveFolderToDesktop(folderId: String) {
        setFolderPlacement(
            folderId = folderId,
            showOnDesktop = true,
            showInRadialFan = false,
        )
    }

    suspend fun setFolderPlacement(
        folderId: String,
        showOnDesktop: Boolean,
        showInRadialFan: Boolean,
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                if (folder.id == folderId) {
                    folder.copy(
                        showOnDesktop = showOnDesktop,
                        showInRadialFan = showInRadialFan,
                    )
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun updateFolderTopWidget(folderId: String, widget: WidgetSlotConfig?) {
        context.launcherDataStore.edit { prefs ->
            val validPages = readNormalizedPages(prefs)
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                if (folder.id == folderId) {
                    val resolvedFolderPageId = HomePageDefaults.resolvedPageId(folder.pageId, validPages)
                    val alignedWidget = widget?.let { slot ->
                        slot.copy(
                            pageId = resolvedFolderPageId,
                            stackedItems = slot.stackedItems.map { it.copy(pageId = resolvedFolderPageId) },
                        )
                    }
                    folder.copy(topWidget = alignedWidget)
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun updateFolderWidgetLayout(
        folderId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                val w = folder.topWidget
                if (folder.id == folderId && w != null) {
                    folder.copy(
                        topWidget = w.copy(
                            widthFraction = widthFraction.coerceIn(w.minWidthFraction(), 1.0f),
                            customHeightDp = customHeightDp?.coerceIn(64, 340),
                            offsetXdp = offsetXdp.coerceIn(-80f, 120f),
                            offsetYdp = offsetYdp.coerceIn(-40f, 80f),
                        ),
                    )
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun setFolderWidgetStackable(folderId: String, stackable: Boolean) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                val w = folder.topWidget
                if (folder.id == folderId && w != null) {
                    folder.copy(
                        topWidget = w.copy(
                            isStackable = stackable,
                            stackedItems = if (stackable && w.stackedItems.isEmpty()) w.resolvedPages() else w.stackedItems,
                        ),
                    )
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun appendPageToFolderWidget(folderId: String, page: StackedWidgetPage) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                val w = folder.topWidget
                if (folder.id == folderId && w != null) {
                    folder.copy(topWidget = w.withAddedPage(page, WidgetSlotConfig.MAX_FOLDER_STACK_SIZE))
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun removePageFromFolderWidget(folderId: String, pageId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                val w = folder.topWidget
                if (folder.id == folderId && w != null) {
                    folder.copy(topWidget = w.withRemovedPage(pageId))
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun deleteFolder(folderId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().filterNot { it.id == folderId }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun addAppToFolder(folderId: String, appKey: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                if (folder.id == folderId && appKey !in folder.appKeys) {
                    folder.copy(appKeys = folder.appKeys + appKey)
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun removeAppFromFolder(folderId: String, appKey: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                if (folder.id == folderId) {
                    folder.copy(appKeys = folder.appKeys.filterNot { it == appKey })
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun reorderFolderApps(folderId: String, orderedAppKeys: List<String>) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().map { folder ->
                if (folder.id == folderId) {
                    val validDistinct = orderedAppKeys.distinct()
                    val remaining = folder.appKeys.filterNot { it in validDistinct }
                    folder.copy(appKeys = validDistinct + remaining)
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(current)
        }
    }

    suspend fun setPrimaryButtonApp(key: String?) {
        val sanitized = sanitizeOrbActionKey(key)
        context.launcherDataStore.edit {
            if (sanitized == null) it.remove(Keys.PRIMARY_BUTTON_KEY)
            else it[Keys.PRIMARY_BUTTON_KEY] = sanitized
        }
    }

    suspend fun setDoubleTapButtonApp(key: String?) {
        val sanitized = sanitizeOrbActionKey(key)
        context.launcherDataStore.edit {
            if (sanitized == null) it.remove(Keys.DOUBLE_TAP_BUTTON_KEY)
            else it[Keys.DOUBLE_TAP_BUTTON_KEY] = sanitized
        }
    }

    suspend fun setSecondaryButtonApp(key: String?) {
        val sanitized = sanitizeOrbActionKey(key)
        context.launcherDataStore.edit {
            if (sanitized == null) it.remove(Keys.SECONDARY_BUTTON_KEY)
            else it[Keys.SECONDARY_BUTTON_KEY] = sanitized
        }
    }

    suspend fun setButtonSwipeLeftApp(key: String?) {
        val sanitized = sanitizeOrbActionKey(key)
        context.launcherDataStore.edit {
            if (sanitized == null) it.remove(Keys.BUTTON_SWIPE_LEFT_KEY)
            else it[Keys.BUTTON_SWIPE_LEFT_KEY] = sanitized
        }
    }

    suspend fun setButtonSwipeDownApp(key: String?) {
        val sanitized = sanitizeOrbActionKey(key)
        context.launcherDataStore.edit {
            if (sanitized == null) it.remove(Keys.BUTTON_SWIPE_DOWN_KEY)
            else it[Keys.BUTTON_SWIPE_DOWN_KEY] = sanitized
        }
    }

    suspend fun setButtonSwipeRightApp(key: String?) {
        val sanitized = sanitizeOrbActionKey(key)
        context.launcherDataStore.edit {
            if (sanitized == null) it.remove(Keys.BUTTON_SWIPE_RIGHT_KEY)
            else it[Keys.BUTTON_SWIPE_RIGHT_KEY] = sanitized
        }
    }

    suspend fun setActionButtonPosition(horizontalBias: Float, verticalBias: Float) {
        context.launcherDataStore.edit {
            it[Keys.ACTION_BUTTON_HORIZONTAL_BIAS] = horizontalBias.coerceIn(0f, 1f)
            it[Keys.ACTION_BUTTON_VERTICAL_BIAS] = verticalBias.coerceIn(0f, 1f)
        }
    }

    suspend fun setActionButtonHapticEnabled(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.ACTION_BUTTON_HAPTIC_ENABLED] = enabled
        }
    }

    suspend fun setOrbNotificationsOnSingleTap(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.ORB_NOTIFICATIONS_ON_SINGLE_TAP] = enabled
        }
    }

    private fun sanitizeOrbActionKey(raw: String?): String? =
        raw?.trim()?.takeIf {
            it.isNotEmpty() && !it.equals(LEGACY_OPEN_ORB_NOTIFICATION_BOX_KEY, ignoreCase = true)
        }

    private fun scrubLegacyOrbActionKeysInPlace(prefs: MutablePreferences) {
        listOf(
            Keys.PRIMARY_BUTTON_KEY,
            Keys.DOUBLE_TAP_BUTTON_KEY,
            Keys.SECONDARY_BUTTON_KEY,
            Keys.BUTTON_SWIPE_LEFT_KEY,
            Keys.BUTTON_SWIPE_DOWN_KEY,
            Keys.BUTTON_SWIPE_RIGHT_KEY,
        ).forEach { prefKey ->
            val current = prefs[prefKey] ?: return@forEach
            val sanitized = sanitizeOrbActionKey(current)
            if (sanitized == null) {
                prefs.remove(prefKey)
            } else if (sanitized != current) {
                prefs[prefKey] = sanitized
            }
        }
    }

    suspend fun setMiniSearchOrbEnabled(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.MINI_SEARCH_ORB_ENABLED] = enabled
        }
    }

    suspend fun setMiniSearchOrbPosition(horizontalBias: Float, verticalBias: Float) {
        context.launcherDataStore.edit {
            it[Keys.MINI_SEARCH_ORB_HORIZONTAL_BIAS] = horizontalBias.coerceIn(0f, 1f)
            it[Keys.MINI_SEARCH_ORB_VERTICAL_BIAS] = verticalBias.coerceIn(0f, 1f)
        }
    }

    suspend fun setRadialTierSlideDistanceDp(distanceDp: Float) {
        val clamped = distanceDp.coerceIn(
            RadialFanDefaults.MIN_TIER_SLIDE_DISTANCE_DP,
            RadialFanDefaults.MAX_TIER_SLIDE_DISTANCE_DP,
        )
        context.launcherDataStore.edit {
            it[Keys.RADIAL_TIER_SLIDE_DISTANCE_DP] = clamped
        }
    }

    suspend fun setRadialFanClearSystemShade(enabled: Boolean) {
        context.launcherDataStore.edit {
            it[Keys.RADIAL_FAN_CLEAR_SYSTEM_SHADE] = enabled
        }
    }

    suspend fun reorderFolders(orderedFolderIds: List<String>) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.FOLDERS_JSON]?.let {
                runCatching { folderListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty()
            if (current.size <= 1) return@edit
            val byId = current.associateBy { it.id }
            val reordered = buildList {
                orderedFolderIds.distinct().forEach { id ->
                    byId[id]?.let { add(it) }
                }
                current.forEach { folder ->
                    if (folder.id !in orderedFolderIds) add(folder)
                }
            }
            prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(reordered)
        }
    }

    suspend fun setEdgePanelEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.EDGE_PANEL_ENABLED] = enabled }
    }

    suspend fun setEdgePanelHandleWidthDp(widthDp: Float) {
        context.launcherDataStore.edit {
            it[Keys.EDGE_PANEL_HANDLE_WIDTH_DP] = widthDp.coerceIn(
                EdgePanelDefaults.MIN_HANDLE_WIDTH_DP,
                EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
            )
        }
    }

    suspend fun setEdgePanelHandleHeightFraction(fraction: Float) {
        context.launcherDataStore.edit {
            it[Keys.EDGE_PANEL_HANDLE_HEIGHT_FRACTION] = fraction.coerceIn(
                EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION,
                EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION,
            )
        }
    }

    suspend fun setEdgePanelHandleOffsetYFraction(fraction: Float) {
        context.launcherDataStore.edit {
            it[Keys.EDGE_PANEL_HANDLE_OFFSET_Y_FRACTION] = fraction.coerceIn(
                EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION,
                EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION,
            )
        }
    }

    suspend fun setEdgePanelAppKeys(keys: List<String>) {
        context.launcherDataStore.edit {
            it[Keys.EDGE_PANEL_APP_KEYS_JSON] = stringListAdapter.toJson(
                keys.distinct().take(EdgePanelDefaults.MAX_APPS),
            )
        }
    }

    suspend fun removeEdgePanelAppKey(key: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.EDGE_PANEL_APP_KEYS_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty().filterNot { it == key }
            prefs[Keys.EDGE_PANEL_APP_KEYS_JSON] = stringListAdapter.toJson(current)
        }
    }

    suspend fun reorderEdgePanelAppKeys(orderedKeys: List<String>) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.EDGE_PANEL_APP_KEYS_JSON]?.let {
                runCatching { stringListAdapter.fromJson(it) }.getOrNull()
            }.orEmpty()
            if (current.size <= 1) return@edit
            val validDistinct = orderedKeys.distinct().filter { it in current }
            val remaining = current.filterNot { it in validDistinct }
            prefs[Keys.EDGE_PANEL_APP_KEYS_JSON] = stringListAdapter.toJson(
                (validDistinct + remaining).take(EdgePanelDefaults.MAX_APPS),
            )
        }
    }

    suspend fun clearEdgePanelAppKeys() {
        context.launcherDataStore.edit {
            it[Keys.EDGE_PANEL_APP_KEYS_JSON] = stringListAdapter.toJson(emptyList())
        }
    }

    suspend fun setWallpaperSpecs(
        homeSpec: WallpaperSlotSpec? = null,
        lockSpec: WallpaperSlotSpec? = null,
        hubState: WallpaperHubState? = null,
        notifyService: Boolean = true,
    ) {
        var resolvedHome = WallpaperSlotSpec()
        var resolvedLock = WallpaperSlotSpec()
        var resolvedHub = WallpaperHubState()
        context.launcherDataStore.edit { prefs ->
            val currentHome = prefs[Keys.HOME_WALLPAPER_SPEC_JSON]?.let { json ->
                runCatching { wallpaperSlotAdapter.fromJson(json) }.getOrNull()
            } ?: WallpaperSlotSpec()
            val currentLock = prefs[Keys.LOCK_WALLPAPER_SPEC_JSON]?.let { json ->
                runCatching { wallpaperSlotAdapter.fromJson(json) }.getOrNull()
            } ?: WallpaperSlotSpec()
            val currentHub = prefs[Keys.WALLPAPER_HUB_STATE_JSON]?.let { json ->
                runCatching { wallpaperHubStateAdapter.fromJson(json) }.getOrNull()?.sanitized()
            } ?: WallpaperHubState()

            resolvedHome = (homeSpec ?: currentHome).sanitizedForBundledRemoval()
            resolvedLock = (lockSpec ?: currentLock).sanitizedForBundledRemoval()
            resolvedHub = (hubState ?: currentHub).sanitized()
            prefs[Keys.HOME_WALLPAPER_SPEC_JSON] = wallpaperSlotAdapter.toJson(resolvedHome)
            prefs[Keys.LOCK_WALLPAPER_SPEC_JSON] = wallpaperSlotAdapter.toJson(resolvedLock)
            prefs[Keys.WALLPAPER_HUB_STATE_JSON] = wallpaperHubStateAdapter.toJson(resolvedHub)
            prefs[Keys.PHOTO_SHUFFLE_TARGET] = resolvedHub.resolvedPhotoShuffleTarget().name
            prefs[Keys.VIDEO_SHUFFLE_TARGET] = resolvedHub.resolvedVideoShuffleTarget().name
            val homeOverride = resolvedHome.directOverrideUriOrNull()
            val lockOverride = resolvedLock.directOverrideUriOrNull()
            if (homeOverride != null) {
                prefs[Keys.HOME_DIRECT_OVERRIDE_URI] = homeOverride
            } else {
                prefs.remove(Keys.HOME_DIRECT_OVERRIDE_URI)
            }
            if (lockOverride != null) {
                prefs[Keys.LOCK_DIRECT_OVERRIDE_URI] = lockOverride
            } else {
                prefs.remove(Keys.LOCK_DIRECT_OVERRIDE_URI)
            }
        }
        WallpaperConfigStore.write(
            context = context,
            home = resolvedHome,
            lock = resolvedLock,
            hubState = resolvedHub,
            notifyService = notifyService,
        )
    }

    suspend fun setWallpaperHubState(hubState: WallpaperHubState) {
        setWallpaperSpecs(hubState = hubState, notifyService = true)
    }

    suspend fun setPhotoShuffleTarget(target: WallpaperTarget) {
        val currentHub = preferencesFlow.first().wallpaperHubState
        setWallpaperSpecs(
            hubState = currentHub.copy(photoShuffleTarget = target.name),
            notifyService = true,
        )
    }

    suspend fun setVideoShuffleTarget(target: WallpaperTarget) {
        val currentHub = preferencesFlow.first().wallpaperHubState
        setWallpaperSpecs(
            hubState = currentHub.copy(videoShuffleTarget = target.name),
            notifyService = true,
        )
    }

    suspend fun setDirectOverrideUri(target: WallpaperTarget, uri: String?) {
        val normalized = uri?.takeIf { it.isNotBlank() }
        context.launcherDataStore.edit { prefs ->
            when (target) {
                WallpaperTarget.HOME -> if (normalized != null) {
                    prefs[Keys.HOME_DIRECT_OVERRIDE_URI] = normalized
                } else {
                    prefs.remove(Keys.HOME_DIRECT_OVERRIDE_URI)
                }
                WallpaperTarget.LOCK -> if (normalized != null) {
                    prefs[Keys.LOCK_DIRECT_OVERRIDE_URI] = normalized
                } else {
                    prefs.remove(Keys.LOCK_DIRECT_OVERRIDE_URI)
                }
                WallpaperTarget.BOTH -> {
                    if (normalized != null) {
                        prefs[Keys.HOME_DIRECT_OVERRIDE_URI] = normalized
                        prefs[Keys.LOCK_DIRECT_OVERRIDE_URI] = normalized
                    } else {
                        prefs.remove(Keys.HOME_DIRECT_OVERRIDE_URI)
                        prefs.remove(Keys.LOCK_DIRECT_OVERRIDE_URI)
                    }
                }
            }
        }
    }

    /**
     * Migrates any persisted wallpaper preferences referencing removed bundled APK URIs
     * (`android.resource://`, `asset://`, `file:///android_asset/`) and syncs the cleaned
     * config to [WallpaperConfigStore]. Returns true if any entry was migrated.
     */
    suspend fun migrateRemovedBundledWallpaperUrisIfNeeded(): Boolean {
        var didMigrate = false
        var migratedHome = WallpaperSlotSpec()
        var migratedLock = WallpaperSlotSpec()
        var migratedHub = WallpaperHubState()
        context.launcherDataStore.edit { prefs ->
            val rawHome = prefs[Keys.HOME_WALLPAPER_SPEC_JSON]?.let { json ->
                runCatching { wallpaperSlotAdapter.fromJson(json) }.getOrNull()
            } ?: WallpaperSlotSpec()
            val rawLock = prefs[Keys.LOCK_WALLPAPER_SPEC_JSON]?.let { json ->
                runCatching { wallpaperSlotAdapter.fromJson(json) }.getOrNull()
            } ?: WallpaperSlotSpec()
            val rawHub = prefs[Keys.WALLPAPER_HUB_STATE_JSON]?.let { json ->
                runCatching { wallpaperHubStateAdapter.fromJson(json) }.getOrNull()
            } ?: WallpaperHubState()
            val rawHomeOverride = prefs[Keys.HOME_DIRECT_OVERRIDE_URI]
            val rawLockOverride = prefs[Keys.LOCK_DIRECT_OVERRIDE_URI]

            migratedHome = rawHome.sanitizedForBundledRemoval()
            migratedLock = rawLock.sanitizedForBundledRemoval()
            migratedHub = rawHub.sanitized()
            val homeOverrideInvalid = isRemovedBundledWallpaperUri(rawHomeOverride)
            val lockOverrideInvalid = isRemovedBundledWallpaperUri(rawLockOverride)

            if (migratedHome != rawHome ||
                migratedLock != rawLock ||
                migratedHub != rawHub ||
                homeOverrideInvalid ||
                lockOverrideInvalid
            ) {
                didMigrate = true
                prefs[Keys.HOME_WALLPAPER_SPEC_JSON] = wallpaperSlotAdapter.toJson(migratedHome)
                prefs[Keys.LOCK_WALLPAPER_SPEC_JSON] = wallpaperSlotAdapter.toJson(migratedLock)
                prefs[Keys.WALLPAPER_HUB_STATE_JSON] = wallpaperHubStateAdapter.toJson(migratedHub)
                if (homeOverrideInvalid) prefs.remove(Keys.HOME_DIRECT_OVERRIDE_URI)
                if (lockOverrideInvalid) prefs.remove(Keys.LOCK_DIRECT_OVERRIDE_URI)
            }
        }
        if (didMigrate) {
            WallpaperConfigStore.write(
                context = context,
                home = migratedHome,
                lock = migratedLock,
                hubState = migratedHub,
                notifyService = true,
            )
        }
        return didMigrate
    }

    private fun WallpaperSlotSpec.directOverrideUriOrNull(): String? =
        if (!tracksHubSource && (kind == WallpaperKind.PHOTO || kind == WallpaperKind.VIDEO)) {
            mediaPath?.takeIf {
                it.isNotBlank() &&
                    !it.startsWith("content://", ignoreCase = true) &&
                    !isRemovedBundledWallpaperUri(it)
            }
        } else {
            null
        }

    suspend fun setHomeDoubleTapAction(action: String) {
        val normalized = action.takeIf { it in com.example.model.HomeDoubleTapAction.allModes }
            ?: com.example.model.HomeDoubleTapAction.LOCK_SCREEN
        context.launcherDataStore.edit { it[Keys.HOME_DOUBLE_TAP_ACTION] = normalized }
    }

    suspend fun setBackTapEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.BACK_TAP_ENABLED] = enabled }
    }

    suspend fun setBackTapTolerance(toleranceKey: String) {
        val normalized = com.example.model.BackTapTolerance.fromKey(toleranceKey).key
        context.launcherDataStore.edit { it[Keys.BACK_TAP_TOLERANCE] = normalized }
    }

    suspend fun setBackTapDoubleProfile(profile: com.example.model.BackTapCalibrationProfile?) {
        val valid = profile?.takeIf { it.isValidFor(2) }
        context.launcherDataStore.edit { prefs ->
            if (valid == null) {
                prefs.remove(Keys.BACK_TAP_DOUBLE_PROFILE_JSON)
            } else {
                prefs[Keys.BACK_TAP_DOUBLE_PROFILE_JSON] = backTapCalibrationProfileAdapter.toJson(valid)
            }
        }
    }

    suspend fun setBackTapTripleProfile(profile: com.example.model.BackTapCalibrationProfile?) {
        val valid = profile?.takeIf { it.isValidFor(3) }
        context.launcherDataStore.edit { prefs ->
            if (valid == null) {
                prefs.remove(Keys.BACK_TAP_TRIPLE_PROFILE_JSON)
            } else {
                prefs[Keys.BACK_TAP_TRIPLE_PROFILE_JSON] = backTapCalibrationProfileAdapter.toJson(valid)
            }
        }
    }

    suspend fun setBackTapDoubleAction(action: String) {
        val normalized = action.takeIf { it in com.example.model.BackTapAction.allModes }
            ?: com.example.model.BackTapDefaults.DEFAULT_DOUBLE_ACTION
        context.launcherDataStore.edit { it[Keys.BACK_TAP_DOUBLE_ACTION] = normalized }
    }

    suspend fun setBackTapDoubleAppPackage(packageName: String?) {
        val cleaned = packageName?.trim()?.takeIf { it.isNotEmpty() }
        context.launcherDataStore.edit { prefs ->
            if (cleaned == null) {
                prefs.remove(Keys.BACK_TAP_DOUBLE_APP_PACKAGE)
            } else {
                prefs[Keys.BACK_TAP_DOUBLE_APP_PACKAGE] = cleaned
            }
        }
    }

    suspend fun setBackTapTripleAction(action: String) {
        val normalized = action.takeIf { it in com.example.model.BackTapAction.allModes }
            ?: com.example.model.BackTapDefaults.DEFAULT_TRIPLE_ACTION
        context.launcherDataStore.edit { it[Keys.BACK_TAP_TRIPLE_ACTION] = normalized }
    }

    suspend fun setBackTapTripleAppPackage(packageName: String?) {
        val cleaned = packageName?.trim()?.takeIf { it.isNotEmpty() }
        context.launcherDataStore.edit { prefs ->
            if (cleaned == null) {
                prefs.remove(Keys.BACK_TAP_TRIPLE_APP_PACKAGE)
            } else {
                prefs[Keys.BACK_TAP_TRIPLE_APP_PACKAGE] = cleaned
            }
        }
    }

    suspend fun setBackTapHapticEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.BACK_TAP_HAPTIC_ENABLED] = enabled }
    }

    suspend fun setQuickReplyBubblesEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.QUICK_REPLY_BUBBLES_ENABLED] = enabled }
    }

    suspend fun setQuickReplyAllowedFilter(filterMode: String) {
        val normalized = filterMode.takeIf { it in ContactBubbleFilterMode.allModes }
            ?: ContactBubbleFilterMode.FAVORITES
        context.launcherDataStore.edit { it[Keys.QUICK_REPLY_ALLOWED_FILTER] = normalized }
    }

    suspend fun setQuickReplySelectedContactKeys(keys: List<String>) {
        context.launcherDataStore.edit {
            it[Keys.QUICK_REPLY_SELECTED_CONTACT_KEYS_JSON] = stringListAdapter.toJson(keys.distinct())
        }
    }

    suspend fun setQuickReplyAnchorPosition(xFraction: Float, yFraction: Float) {
        context.launcherDataStore.edit {
            it[Keys.QUICK_REPLY_ANCHOR_X_FRACTION] = xFraction.coerceIn(0f, 1f)
            it[Keys.QUICK_REPLY_ANCHOR_Y_FRACTION] = yFraction.coerceIn(0f, 1f)
        }
    }

    suspend fun setHealthEdgePillEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.HEALTH_EDGE_PILL_ENABLED] = enabled }
    }

    suspend fun setHealthEdgePillPosition(side: String, offsetYFraction: Float) {
        val normalizedSide = side.takeIf { it in com.example.model.HealthEdgeSide.allSides }
            ?: com.example.model.HealthEdgePillDefaults.DEFAULT_SIDE
        val clampedY = offsetYFraction.coerceIn(
            com.example.model.HealthEdgePillDefaults.MIN_OFFSET_Y_FRACTION,
            com.example.model.HealthEdgePillDefaults.MAX_OFFSET_Y_FRACTION,
        )
        context.launcherDataStore.edit {
            it[Keys.HEALTH_EDGE_PILL_SIDE] = normalizedSide
            it[Keys.HEALTH_EDGE_PILL_OFFSET_Y_FRACTION] = clampedY
        }
    }

    suspend fun setHealthEdgePillMetrics(metrics: List<String>) {
        val valid = metrics
            .filter { it in com.example.model.HealthMetricType.allKeys }
            .distinct()
        context.launcherDataStore.edit {
            it[Keys.HEALTH_EDGE_PILL_METRICS_JSON] = stringListAdapter.toJson(valid)
        }
    }

    suspend fun setHealthStepGoal(goal: Int) {
        context.launcherDataStore.edit {
            it[Keys.HEALTH_STEP_GOAL] = goal.coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_STEP_GOAL,
                com.example.model.HealthEdgePillDefaults.MAX_STEP_GOAL,
            )
        }
    }

    suspend fun setHealthCalorieGoal(goal: Int) {
        context.launcherDataStore.edit {
            it[Keys.HEALTH_CALORIE_GOAL] = goal.coerceIn(
                com.example.model.HealthEdgePillDefaults.MIN_CALORIE_GOAL,
                com.example.model.HealthEdgePillDefaults.MAX_CALORIE_GOAL,
            )
        }
    }

    suspend fun setGooglePlacesApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        context.launcherDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.GOOGLE_PLACES_API_KEY)
            } else {
                prefs[Keys.GOOGLE_PLACES_API_KEY] = cleaned
            }
        }
    }

    suspend fun setPlacesUseLocationBias(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.PLACES_USE_LOCATION_BIAS] = enabled
        }
    }

    private fun readNormalizedSpotifyPlaylists(prefs: Preferences): MutableList<SpotifySleepPlaylist> {
        val raw = prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON]?.let { json ->
            runCatching { spotifySleepPlaylistListAdapter.fromJson(json) }.getOrNull()
        }.orEmpty()
        return com.example.model.BedtimeSpotifyDefaults.normalizePlaylistSlots(raw).toMutableList()
    }

    suspend fun addSpotifySleepPlaylist(
        name: String,
        rawUrlOrUri: String,
        setAsDefault: Boolean = false,
    ): SpotifySleepPlaylist? {
        val cleanName = name.trim()
        val normalizedUri = com.example.model.BedtimeSpotifyDefaults.normalizeSpotifyUri(rawUrlOrUri)
            .takeIf { it.isNotEmpty() }
            ?: return null
        if (cleanName.isEmpty()) return null

        var addedOrUpdated: SpotifySleepPlaylist? = null
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedSpotifyPlaylists(prefs)

            val existingIdx = current.indexOfFirst {
                it.spotifyUri.equals(normalizedUri, ignoreCase = true)
            }
            val saved: SpotifySleepPlaylist = if (existingIdx >= 0) {
                val updated = current[existingIdx].copy(
                    name = cleanName,
                    spotifyUri = normalizedUri,
                )
                current[existingIdx] = updated
                updated
            } else {
                val usedSlots = current.mapNotNull { it.slotIndex }.toSet()
                val freeSlot = (0 until com.example.model.BedtimeSpotifyDefaults.SLOT_COUNT)
                    .firstOrNull { it !in usedSlots }
                    ?: return@edit
                val created = SpotifySleepPlaylist(
                    id = "sp_${UUID.randomUUID()}",
                    name = cleanName,
                    spotifyUri = normalizedUri,
                    slotIndex = freeSlot,
                )
                current.add(created)
                created
            }
            addedOrUpdated = saved
            val normalized = com.example.model.BedtimeSpotifyDefaults.normalizePlaylistSlots(current)
            prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON] = spotifySleepPlaylistListAdapter.toJson(normalized)
            val currentDefaultId = prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID]
            val hasValidDefault = currentDefaultId != null && normalized.any { it.id == currentDefaultId }
            if (setAsDefault || !hasValidDefault) {
                prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID] = saved.id
            }
        }
        return addedOrUpdated
    }

    suspend fun setBedtimeSpotifyPlaylistSlot(
        slotIndex: Int,
        name: String,
        rawUrlOrUri: String,
        setAsDefault: Boolean = false,
    ): SpotifySleepPlaylist? {
        if (slotIndex !in 0 until com.example.model.BedtimeSpotifyDefaults.SLOT_COUNT) return null
        val cleanName = name.trim()
        val normalizedUri = com.example.model.BedtimeSpotifyDefaults.normalizeSpotifyUri(rawUrlOrUri)
            .takeIf { it.isNotEmpty() }
            ?: return null
        if (cleanName.isEmpty()) return null

        var savedPlaylist: SpotifySleepPlaylist? = null
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedSpotifyPlaylists(prefs)
            val existingIdx = current.indexOfFirst { it.slotIndex == slotIndex }
            val updatedItem = if (existingIdx >= 0) {
                current[existingIdx].copy(
                    name = cleanName,
                    spotifyUri = normalizedUri,
                    slotIndex = slotIndex,
                ).also { current[existingIdx] = it }
            } else {
                SpotifySleepPlaylist(
                    id = "sp_${UUID.randomUUID()}",
                    name = cleanName,
                    spotifyUri = normalizedUri,
                    slotIndex = slotIndex,
                ).also { current.add(it) }
            }
            savedPlaylist = updatedItem
            val normalized = com.example.model.BedtimeSpotifyDefaults.normalizePlaylistSlots(current)
            prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON] = spotifySleepPlaylistListAdapter.toJson(normalized)
            val currentDefaultId = prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID]
            val hasValidDefault = currentDefaultId != null && normalized.any { it.id == currentDefaultId }
            if (setAsDefault || !hasValidDefault) {
                prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID] = updatedItem.id
            }
        }
        return savedPlaylist
    }

    suspend fun clearBedtimeSpotifyPlaylistSlot(slotIndex: Int) {
        if (slotIndex !in 0 until com.example.model.BedtimeSpotifyDefaults.SLOT_COUNT) return
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedSpotifyPlaylists(prefs)
            val remaining = current.filterNot { it.slotIndex == slotIndex }
            prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON] = spotifySleepPlaylistListAdapter.toJson(remaining)
            val currentDefault = prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID]
            if (remaining.none { it.id == currentDefault }) {
                val nextDefault = remaining.firstOrNull()?.id
                if (nextDefault == null) {
                    prefs.remove(Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID)
                } else {
                    prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID] = nextDefault
                }
            }
        }
    }

    suspend fun swapBedtimeSpotifyPlaylistSlots(
        fromSlotIndex: Int,
        toSlotIndex: Int,
    ) {
        val validRange = 0 until com.example.model.BedtimeSpotifyDefaults.SLOT_COUNT
        if (fromSlotIndex !in validRange || toSlotIndex !in validRange || fromSlotIndex == toSlotIndex) {
            return
        }
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedSpotifyPlaylists(prefs)
            val fromIdx = current.indexOfFirst { it.slotIndex == fromSlotIndex }
            val toIdx = current.indexOfFirst { it.slotIndex == toSlotIndex }
            if (fromIdx < 0 && toIdx < 0) return@edit
            if (fromIdx >= 0 && toIdx >= 0) {
                val fromItem = current[fromIdx]
                val toItem = current[toIdx]
                current[fromIdx] = fromItem.copy(slotIndex = toSlotIndex)
                current[toIdx] = toItem.copy(slotIndex = fromSlotIndex)
            } else if (fromIdx >= 0) {
                current[fromIdx] = current[fromIdx].copy(slotIndex = toSlotIndex)
            } else {
                current[toIdx] = current[toIdx].copy(slotIndex = fromSlotIndex)
            }
            val normalized = com.example.model.BedtimeSpotifyDefaults.normalizePlaylistSlots(current)
            prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON] = spotifySleepPlaylistListAdapter.toJson(normalized)
        }
    }

    suspend fun removeSpotifySleepPlaylist(playlistId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedSpotifyPlaylists(prefs)
            val remaining = current.filterNot { it.id == playlistId }
            prefs[Keys.SPOTIFY_SLEEP_PLAYLISTS_JSON] = spotifySleepPlaylistListAdapter.toJson(remaining)
            val currentDefault = prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID]
            if (currentDefault == playlistId || remaining.none { it.id == currentDefault }) {
                val nextDefault = remaining.firstOrNull()?.id
                if (nextDefault == null) {
                    prefs.remove(Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID)
                } else {
                    prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID] = nextDefault
                }
            }
        }
    }

    suspend fun setDefaultSpotifySleepPlaylist(playlistId: String?) {
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedSpotifyPlaylists(prefs)
            val validId = playlistId?.takeIf { target -> current.any { it.id == target } }
            if (validId == null) {
                prefs.remove(Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID)
            } else {
                prefs[Keys.DEFAULT_SPOTIFY_SLEEP_PLAYLIST_ID] = validId
            }
        }
    }

    suspend fun setBedtimeSpotifyEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.BEDTIME_SPOTIFY_ENABLED] = enabled }
    }

    suspend fun setBedtimeSpotifyManualOverrideEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.BEDTIME_SPOTIFY_MANUAL_OVERRIDE_ENABLED] = enabled }
    }

    suspend fun setBedtimeSpotifyOrbPosition(horizontalBias: Float?, verticalBias: Float?) {
        context.launcherDataStore.edit {
            if (horizontalBias == null || verticalBias == null) {
                it.remove(Keys.BEDTIME_SPOTIFY_ORB_HORIZONTAL_BIAS)
                it.remove(Keys.BEDTIME_SPOTIFY_ORB_VERTICAL_BIAS)
            } else {
                it[Keys.BEDTIME_SPOTIFY_ORB_HORIZONTAL_BIAS] = horizontalBias.coerceIn(0f, 1f)
                it[Keys.BEDTIME_SPOTIFY_ORB_VERTICAL_BIAS] = verticalBias.coerceIn(0f, 1f)
            }
        }
    }

    suspend fun setWakeUpAlarmEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.WAKE_UP_ALARM_ENABLED] = enabled }
    }

    suspend fun selectVeilTheme(themeId: String) {
        val cleanId = themeId.trim()
        if (cleanId.isEmpty()) return
        context.launcherDataStore.edit { prefs ->
            val customThemes = prefs[Keys.CUSTOM_THEMES_JSON]?.let { json ->
                runCatching { veilThemeListAdapter.fromJson(json) }.getOrNull()
            }.orEmpty()
            val resolvedId = if (VeilThemePresets.isBuiltInId(cleanId) || customThemes.any { it.id == cleanId }) {
                cleanId
            } else {
                VeilThemePresetIds.FROSTED
            }
            prefs[Keys.ACTIVE_THEME_ID] = resolvedId
            prefs.remove(Keys.ACTIVE_THEME_MASTER_EDITS_JSON)
            val preset = VeilThemePresets.findById(resolvedId, customThemes)
            val presetOpacity = preset.surfaceTiers[com.example.ui.theme.VeilSurfaceTier.ELEVATED]?.opacity
                ?: FolderPopupDefaults.DEFAULT_OPACITY
            val snappedPresetOpacity = ((presetOpacity.coerceIn(0f, 1f) * 20f).roundToInt() / 20f)
                .coerceIn(FolderPopupDefaults.MIN_OPACITY, FolderPopupDefaults.MAX_OPACITY)
            prefs[Keys.FOLDER_POPUP_OPACITY] = snappedPresetOpacity
            prefs[Keys.CLOCK_GLASS_OPACITY] = snappedPresetOpacity
        }
    }

    suspend fun updateActiveThemeMasterEdits(edits: VeilMasterThemeEdits?) {
        context.launcherDataStore.edit { prefs ->
            val clean = edits?.takeIf { it.hasAnyEdit }
            if (clean == null) {
                prefs.remove(Keys.ACTIVE_THEME_MASTER_EDITS_JSON)
            } else {
                prefs[Keys.ACTIVE_THEME_MASTER_EDITS_JSON] = veilMasterThemeEditsAdapter.toJson(clean)
            }
        }
    }

    suspend fun saveCustomTheme(theme: VeilThemeSpec) {
        val cleanId = theme.id.trim().ifEmpty { "custom_${UUID.randomUUID()}" }
        if (VeilThemePresets.isBuiltInId(cleanId)) return
        val sanitized = theme.copy(
            id = cleanId,
            name = theme.name.trim().ifEmpty { "Custom Theme" },
            isBuiltIn = false,
        )
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_THEMES_JSON]?.let { json ->
                runCatching { veilThemeListAdapter.fromJson(json) }.getOrNull()
            }.orEmpty().toMutableList()
            val existingIdx = current.indexOfFirst { it.id == cleanId }
            if (existingIdx >= 0) {
                current[existingIdx] = sanitized
            } else {
                current.add(sanitized)
            }
            prefs[Keys.CUSTOM_THEMES_JSON] = veilThemeListAdapter.toJson(current)
        }
    }

    suspend fun deleteCustomTheme(themeId: String) {
        val cleanId = themeId.trim()
        if (cleanId.isEmpty() || VeilThemePresets.isBuiltInId(cleanId)) return
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_THEMES_JSON]?.let { json ->
                runCatching { veilThemeListAdapter.fromJson(json) }.getOrNull()
            }.orEmpty()
            val remaining = current.filterNot { it.id == cleanId }
            prefs[Keys.CUSTOM_THEMES_JSON] = veilThemeListAdapter.toJson(remaining)
            if (prefs[Keys.ACTIVE_THEME_ID] == cleanId) {
                prefs[Keys.ACTIVE_THEME_ID] = VeilThemePresetIds.FROSTED
                prefs.remove(Keys.ACTIVE_THEME_MASTER_EDITS_JSON)
            }
        }
    }

    suspend fun restoreDefaultTheme() {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_THEME_ID] = VeilThemePresetIds.FROSTED
            prefs.remove(Keys.ACTIVE_THEME_MASTER_EDITS_JSON)
            val defaultOpacity = VeilThemePresets.defaultTheme.surfaceTiers[com.example.ui.theme.VeilSurfaceTier.ELEVATED]?.opacity
                ?: FolderPopupDefaults.DEFAULT_OPACITY
            val snapped = ((defaultOpacity.coerceIn(0f, 1f) * 20f).roundToInt() / 20f)
                .coerceIn(FolderPopupDefaults.MIN_OPACITY, FolderPopupDefaults.MAX_OPACITY)
            prefs[Keys.FOLDER_POPUP_OPACITY] = snapped
            prefs[Keys.CLOCK_GLASS_OPACITY] = snapped
        }
    }

    suspend fun setMediaZenEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.MEDIA_ZEN_ENABLED] = enabled }
    }

    suspend fun setMediaZenTriggerOnBluetooth(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.MEDIA_ZEN_TRIGGER_ON_BLUETOOTH] = enabled }
    }

    suspend fun setMediaZenPackages(packages: Set<String>) {
        val cleaned = packages.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        context.launcherDataStore.edit { it[Keys.MEDIA_ZEN_PACKAGES] = cleaned }
    }

    suspend fun setMediaZenExcludedBluetoothDevices(devices: Map<String, String>) {
        val cleaned = linkedMapOf<String, String>()
        devices.forEach { (mac, name) ->
            val normalizedMac = mac.trim().uppercase(java.util.Locale.US)
            if (normalizedMac.isNotEmpty()) {
                cleaned[normalizedMac] = name.trim().ifEmpty { normalizedMac }
            }
        }
        context.launcherDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.MEDIA_ZEN_EXCLUDED_BT_DEVICES_JSON)
            } else {
                prefs[Keys.MEDIA_ZEN_EXCLUDED_BT_DEVICES_JSON] = stringMapAdapter.toJson(cleaned)
            }
        }
    }

    suspend fun setMediaZenRuleId(ruleId: String?) {
        val cleaned = ruleId?.trim()?.takeIf { it.isNotEmpty() }
        context.launcherDataStore.edit { prefs ->
            if (cleaned == null) {
                prefs.remove(Keys.MEDIA_ZEN_RULE_ID)
            } else {
                prefs[Keys.MEDIA_ZEN_RULE_ID] = cleaned
            }
        }
    }

    suspend fun setGameModeEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.GAME_MODE_ENABLED] = enabled }
    }

    suspend fun setGameModeExtraPackages(packages: Set<String>) {
        val cleaned = packages.mapNotNull { it.trim().takeIf(String::isNotEmpty) }.toSet()
        context.launcherDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.GAME_MODE_EXTRA_PACKAGES)
            } else {
                prefs[Keys.GAME_MODE_EXTRA_PACKAGES] = cleaned
            }
        }
    }

    suspend fun setGameModeZenRuleId(ruleId: String?) {
        val cleaned = ruleId?.trim()?.takeIf { it.isNotEmpty() }
        context.launcherDataStore.edit { prefs ->
            if (cleaned == null) {
                prefs.remove(Keys.GAME_MODE_ZEN_RULE_ID)
            } else {
                prefs[Keys.GAME_MODE_ZEN_RULE_ID] = cleaned
            }
        }
    }

    private fun normalizeStackedPage(
        rawPage: StackedWidgetPage,
        validPages: List<HomePage>,
    ): StackedWidgetPage? {
        val page = rawPage.migrateLegacyWeatherWidget()
        if (ClockStyleId.isRemovedOrUnknownStyleId(page.clockStyleId)) {
            return null
        }
        return page.copy(
            pageId = HomePageDefaults.resolvedPageId(page.pageId, validPages),
            clockStyleId = ClockStyleId.normalizeOptionalStyleId(page.clockStyleId),
            clockTimeColorMode = page.clockTimeColorMode?.let { ClockTimeColorMode.normalize(it) },
            clockOverlapLayout = page.clockOverlapLayout?.let { ClockOverlapLayout.normalize(it) },
            weatherFocusForecastMode = page.weatherFocusForecastMode?.let { WeatherFocusForecastMode.normalize(it) },
            analogClockStyle = page.analogClockStyle?.let { AnalogClockStyleId.normalize(it) },
            analogClockColorMode = page.analogClockColorMode?.let { AnalogClockColorMode.normalize(it) },
            analogForecastStyle = page.analogForecastStyle?.let { AnalogForecastStyleId.normalize(it) },
        )
    }

    private fun normalizeWidgetSlot(
        rawSlot: WidgetSlotConfig,
        validPages: List<HomePage>,
    ): WidgetSlotConfig? {
        val slot = rawSlot.migrateLegacyWeatherWidget()
        val resolvedSlotPageId = HomePageDefaults.resolvedPageId(slot.pageId, validPages)
        val normalizedStack = slot.stackedItems.mapNotNull { rawPage ->
            normalizeStackedPage(rawPage, validPages)?.copy(pageId = resolvedSlotPageId)
        }
        if (ClockStyleId.isRemovedOrUnknownStyleId(slot.clockStyleId)) {
            val replacement = normalizedStack.firstOrNull() ?: return null
            return slot.copy(
                pageId = resolvedSlotPageId,
                type = replacement.type,
                builtInId = replacement.builtInId,
                appWidgetId = replacement.appWidgetId,
                label = replacement.label,
                minHeightDp = replacement.minHeightDp,
                clockStyleId = replacement.clockStyleId,
                backgroundMode = replacement.backgroundMode,
                glassOpacity = replacement.glassOpacity,
                primaryFontFamily = replacement.primaryFontFamily,
                secondaryFontFamily = replacement.secondaryFontFamily,
                textAlignment = replacement.textAlignment,
                fontScale = replacement.fontScale,
                clockTimeColorMode = replacement.clockTimeColorMode,
                clockOverlapLayout = replacement.clockOverlapLayout,
                weatherFocusForecastMode = replacement.weatherFocusForecastMode,
                weatherFocusShowUvPrecip = replacement.weatherFocusShowUvPrecip,
                weatherFocusShowFooter = replacement.weatherFocusShowFooter,
                analogClockStyle = replacement.analogClockStyle,
                analogClockColorMode = replacement.analogClockColorMode,
                analogClockShowSecondHand = replacement.analogClockShowSecondHand,
                analogForecastStyle = replacement.analogForecastStyle,
                obsidianEnabledModules = replacement.obsidianEnabledModules,
                obsidianCalendarViewMode = replacement.obsidianCalendarViewMode,
                stackedItems = normalizedStack,
            )
        }
        return slot.copy(
            pageId = resolvedSlotPageId,
            clockStyleId = ClockStyleId.normalizeOptionalStyleId(slot.clockStyleId),
            clockTimeColorMode = slot.clockTimeColorMode?.let { ClockTimeColorMode.normalize(it) },
            clockOverlapLayout = slot.clockOverlapLayout?.let { ClockOverlapLayout.normalize(it) },
            weatherFocusForecastMode = slot.weatherFocusForecastMode?.let { WeatherFocusForecastMode.normalize(it) },
            analogClockStyle = slot.analogClockStyle?.let { AnalogClockStyleId.normalize(it) },
            analogClockColorMode = slot.analogClockColorMode?.let { AnalogClockColorMode.normalize(it) },
            analogForecastStyle = slot.analogForecastStyle?.let { AnalogForecastStyleId.normalize(it) },
            stackedItems = normalizedStack,
        )
    }

    private fun normalizeFolder(
        folder: AppFolder,
        validPages: List<HomePage>,
    ): AppFolder {
        val resolvedFolderPageId = HomePageDefaults.resolvedPageId(folder.pageId, validPages)
        val normalizedQuick = folder.quickSlots.normalizeQuickSlots()
        val migratedTopWidget = folder.topWidget?.let { normalizeWidgetSlot(it, validPages) }
        return if (
            resolvedFolderPageId == folder.pageId &&
            normalizedQuick == folder.quickSlots &&
            migratedTopWidget == folder.topWidget
        ) {
            folder
        } else {
            folder.copy(
                pageId = resolvedFolderPageId,
                quickSlots = normalizedQuick,
                topWidget = migratedTopWidget,
            )
        }
    }

    private fun normalizeFavoritePositions(
        positions: Map<String, HomeItemPosition>,
        validPages: List<HomePage>,
    ): Map<String, HomeItemPosition> {
        if (positions.isEmpty()) return emptyMap()
        return positions.mapValues { (_, position) ->
            val resolvedPageId = HomePageDefaults.resolvedPageId(position.pageId, validPages)
            if (resolvedPageId == position.pageId) position else position.copy(pageId = resolvedPageId)
        }
    }

    private fun readNormalizedPages(prefs: Preferences): List<HomePage> =
        HomePageDefaults.normalizePages(
            prefs[Keys.HOME_PAGES_JSON]?.let { json ->
                runCatching { homePageListAdapter.fromJson(json) }.getOrNull()
            },
        )

    private fun migrateLegacyFlatLayoutInPlace(prefs: MutablePreferences) {
        val rawPages = prefs[Keys.HOME_PAGES_JSON]?.let { json ->
            runCatching { homePageListAdapter.fromJson(json) }.getOrNull()
        }
        val normalizedPages = HomePageDefaults.normalizePages(rawPages)
        val serializedPages = homePageListAdapter.toJson(normalizedPages)
        if (prefs[Keys.HOME_PAGES_JSON] != serializedPages) {
            prefs[Keys.HOME_PAGES_JSON] = serializedPages
        }

        prefs[Keys.FOLDERS_JSON]?.let { rawJson ->
            runCatching { folderListAdapter.fromJson(rawJson) }.getOrNull()?.let { parsed ->
                val normalized = parsed.map { normalizeFolder(it, normalizedPages) }
                val encoded = folderListAdapter.toJson(normalized)
                if (encoded != rawJson) prefs[Keys.FOLDERS_JSON] = encoded
            }
        }

        prefs[Keys.HEADER_WIDGETS_JSON]?.let { rawJson ->
            runCatching { widgetListAdapter.fromJson(rawJson) }.getOrNull()?.let { parsed ->
                val normalized = parsed.mapNotNull { normalizeWidgetSlot(it, normalizedPages) }
                val encoded = widgetListAdapter.toJson(normalized)
                if (encoded != rawJson) prefs[Keys.HEADER_WIDGETS_JSON] = encoded
            }
        }

        prefs[Keys.BUILTIN_HEADER_STACK_JSON]?.let { rawJson ->
            runCatching { stackedPageListAdapter.fromJson(rawJson) }.getOrNull()?.let { parsed ->
                val normalized = parsed.mapNotNull { normalizeStackedPage(it, normalizedPages) }
                val encoded = stackedPageListAdapter.toJson(normalized)
                if (encoded != rawJson) prefs[Keys.BUILTIN_HEADER_STACK_JSON] = encoded
            }
        }

        prefs[Keys.FAVORITE_POSITIONS_JSON]?.let { rawJson ->
            runCatching { homePositionMapAdapter.fromJson(rawJson) }.getOrNull()?.let { parsed ->
                val normalized = normalizeFavoritePositions(parsed, normalizedPages)
                val encoded = homePositionMapAdapter.toJson(normalized)
                if (encoded != rawJson) prefs[Keys.FAVORITE_POSITIONS_JSON] = encoded
            }
        }

        scrubLegacyOrbActionKeysInPlace(prefs)
    }

    suspend fun migrateLegacyMultiPageStateIfNeeded(): Boolean {
        var migrated = false
        context.launcherDataStore.edit { prefs ->
            val needsSchemaBump = (prefs[Keys.SCHEMA_VERSION] ?: 1) < CURRENT_SCHEMA_VERSION
            val missingPages = !prefs.contains(Keys.HOME_PAGES_JSON)
            if (!needsSchemaBump && !missingPages) return@edit
            migrateLegacyFlatLayoutInPlace(prefs)
            if (needsSchemaBump) {
                prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            }
            migrated = true
        }
        return migrated
    }

    suspend fun addPage(title: String? = null): HomePage? {
        var createdPage: HomePage? = null
        context.launcherDataStore.edit { prefs ->
            val current = readNormalizedPages(prefs)
            if (current.size >= HomePageDefaults.MAX_PAGES) return@edit
            val newId = HomePageDefaults.nextPageId(current)
            val newTitle = title?.trim()?.takeIf { it.isNotEmpty() }
                ?: HomePageDefaults.nextPageTitle(current)
            val nextPage = HomePage(
                id = newId,
                title = newTitle,
                isDefault = false,
            )
            prefs[Keys.HOME_PAGES_JSON] = homePageListAdapter.toJson(current + nextPage)
            createdPage = nextPage
        }
        return createdPage
    }

    suspend fun removePage(pageId: String): RemovedHomePageResult {
        var result = RemovedHomePageResult()
        context.launcherDataStore.edit { prefs ->
            val currentPages = readNormalizedPages(prefs)
            if (currentPages.size <= HomePageDefaults.MIN_PAGES) return@edit
            if (currentPages.none { it.id == pageId }) return@edit

            val remainingPages = HomePageDefaults.normalizePages(
                currentPages.filterNot { it.id == pageId },
            )
            val removedAppWidgetIds = mutableListOf<Int>()
            val removedFolderIds = mutableSetOf<String>()
            val removedHeaderWidgetIds = mutableSetOf<String>()

            prefs[Keys.HEADER_WIDGETS_JSON]?.let { rawJson ->
                val currentWidgets = runCatching { widgetListAdapter.fromJson(rawJson) }.getOrNull().orEmpty()
                val nextWidgets = currentWidgets.mapNotNull { slot ->
                    val normalizedSlot = normalizeWidgetSlot(slot, currentPages) ?: return@mapNotNull null
                    if (normalizedSlot.pageId == pageId) {
                        removedHeaderWidgetIds.add(normalizedSlot.id)
                        normalizedSlot.resolvedPages().forEach { page ->
                            if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                                removedAppWidgetIds.add(page.appWidgetId)
                            }
                        }
                        null
                    } else {
                        normalizedSlot
                    }
                }
                prefs[Keys.HEADER_WIDGETS_JSON] = widgetListAdapter.toJson(nextWidgets)
            }

            prefs[Keys.BUILTIN_HEADER_STACK_JSON]?.let { rawJson ->
                val currentStack = runCatching { stackedPageListAdapter.fromJson(rawJson) }.getOrNull().orEmpty()
                val nextStack = currentStack.mapNotNull { rawPage ->
                    val page = normalizeStackedPage(rawPage, currentPages) ?: return@mapNotNull null
                    if (page.pageId == pageId) {
                        if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                            removedAppWidgetIds.add(page.appWidgetId)
                        }
                        null
                    } else {
                        page
                    }
                }
                prefs[Keys.BUILTIN_HEADER_STACK_JSON] = stackedPageListAdapter.toJson(nextStack)
            }

            prefs[Keys.FOLDERS_JSON]?.let { rawJson ->
                val currentFolders = runCatching { folderListAdapter.fromJson(rawJson) }.getOrNull().orEmpty()
                val nextFolders = currentFolders.mapNotNull { rawFolder ->
                    val folder = normalizeFolder(rawFolder, currentPages)
                    if (folder.pageId == pageId) {
                        removedFolderIds.add(folder.id)
                        folder.topWidget?.resolvedPages()?.forEach { page ->
                            if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                                removedAppWidgetIds.add(page.appWidgetId)
                            }
                        }
                        null
                    } else {
                        val topWidget = folder.topWidget
                        if (topWidget == null) {
                            folder
                        } else if (topWidget.pageId == pageId) {
                            topWidget.resolvedPages().forEach { page ->
                                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                                    removedAppWidgetIds.add(page.appWidgetId)
                                }
                            }
                            folder.copy(topWidget = null)
                        } else {
                            folder
                        }
                    }
                }
                prefs[Keys.FOLDERS_JSON] = folderListAdapter.toJson(nextFolders)
            }

            prefs[Keys.FAVORITE_POSITIONS_JSON]?.let { rawJson ->
                val currentPositions = runCatching { homePositionMapAdapter.fromJson(rawJson) }.getOrNull().orEmpty()
                val nextPositions = normalizeFavoritePositions(currentPositions, currentPages)
                    .filterValues { it.pageId != pageId }
                prefs[Keys.FAVORITE_POSITIONS_JSON] = homePositionMapAdapter.toJson(nextPositions)
            }

            prefs[Keys.HOME_PAGES_JSON] = homePageListAdapter.toJson(remainingPages)
            result = RemovedHomePageResult(
                removed = true,
                removedAppWidgetIds = removedAppWidgetIds.distinct(),
                removedFolderIds = removedFolderIds,
                removedHeaderWidgetIds = removedHeaderWidgetIds,
            )
        }
        return result
    }

    suspend fun setDefaultPage(pageId: String) {
        context.launcherDataStore.edit { prefs ->
            val currentPages = readNormalizedPages(prefs)
            if (currentPages.none { it.id == pageId }) return@edit
            val updatedPages = currentPages.map { page ->
                page.copy(isDefault = page.id == pageId)
            }
            prefs[Keys.HOME_PAGES_JSON] = homePageListAdapter.toJson(updatedPages)
        }
    }

    suspend fun reorderPages(from: Int, to: Int) {
        context.launcherDataStore.edit { prefs ->
            val currentPages = readNormalizedPages(prefs)
            if (currentPages.size <= 1) return@edit
            if (from !in currentPages.indices || to !in currentPages.indices || from == to) return@edit
            val mutable = currentPages.toMutableList()
            val moved = mutable.removeAt(from)
            mutable.add(to, moved)
            prefs[Keys.HOME_PAGES_JSON] = homePageListAdapter.toJson(mutable)
        }
    }
}
