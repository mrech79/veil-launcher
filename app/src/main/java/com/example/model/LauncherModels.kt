package com.example.model

import android.os.UserHandle
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
data class StackedWidgetPage(
    val id: String,
    val type: String, // TYPE_BUILTIN or TYPE_APPWIDGET
    val builtInId: String? = null,
    val appWidgetId: Int = -1,
    val label: String = "",
    val minHeightDp: Int = 96,
)

@Immutable
@JsonClass(generateAdapter = true)
data class WidgetSlotConfig(
    val id: String,
    val type: String, // TYPE_BUILTIN or TYPE_APPWIDGET
    val builtInId: String? = null,
    val appWidgetId: Int = -1,
    val label: String = "",
    val minHeightDp: Int = 96,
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
    }

    fun toRootPage(): StackedWidgetPage = StackedWidgetPage(
        id = id,
        type = type,
        builtInId = builtInId,
        appWidgetId = appWidgetId,
        label = label,
        minHeightDp = minHeightDp,
    )

    fun resolvedPages(): List<StackedWidgetPage> {
        return if (stackedItems.isNotEmpty()) stackedItems else listOf(toRootPage())
    }

    fun effectiveHeightDp(): Int {
        val base = customHeightDp ?: resolvedPages().maxOfOrNull { it.minHeightDp } ?: minHeightDp
        return base.coerceIn(64, 380)
    }

    fun withAddedPage(page: StackedWidgetPage, maxSize: Int): WidgetSlotConfig {
        val current = resolvedPages()
        if (current.size >= maxSize) return this
        val nextPages = current + page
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
            stackedItems = remaining,
            isStackable = isStackable && remaining.size > 1 || isStackable,
        )
    }
}

object BuiltInWidgetId {
    const val CLOCK = "clock"
    const val WEATHER = "weather"
    const val CLOCK_WEATHER = "clock_weather"
    const val BATTERY_DATE = "battery_date"

    val allIds = listOf(CLOCK_WEATHER, CLOCK, WEATHER, BATTERY_DATE)
}

object ClockStyleId {
    const val STACKED_THIN = "stacked_thin"
    const val STACKED_SOFT = "stacked_soft"
    const val CURSIVE = "cursive"
    const val BOLD_BLOCK = "bold_block"
    const val GHOST_BLOCK = "ghost_block"
    const val HANDWRITTEN = "handwritten"
    const val MINIMAL = "minimal"

    val allIds = listOf(
        STACKED_THIN,
        STACKED_SOFT,
        CURSIVE,
        BOLD_BLOCK,
        GHOST_BLOCK,
        HANDWRITTEN,
        MINIMAL,
    )
}

object ListAlignment {
    const val LEFT = "left"
    const val RIGHT = "right"
}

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

@Immutable
@JsonClass(generateAdapter = true)
data class AppFolder(
    val id: String,
    val name: String,
    val iconKey: String = FolderIconKey.DEFAULT,
    val iconColorArgb: Long? = null,
    val iconPackPackage: String? = null,
    val iconPackDrawable: String? = null,
    val topWidget: WidgetSlotConfig? = null,
    val appKeys: List<String> = emptyList(),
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

    val allKeys = listOf(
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

object FolderIconPalette {
    val presets: List<Long> = listOf(
        0xFF82B1FF, // Sky Blue (like minimal line icons)
        0xFFF3F6FA, // Silver
        0xFF9CE7FF, // Ice Cyan
        0xFF80E2B5, // Mint
        0xFFFFD180, // Amber
        0xFFFF8A80, // Coral
        0xFFC5B3FF, // Lavender
        0xFFFF9EBB, // Rose
    )

    fun colorFromArgb(argb: Long?, fallback: Color): Color =
        argb?.let { Color(it.toInt()) } ?: fallback
}

@Immutable
@JsonClass(generateAdapter = true)
data class ActiveMedia(
    val packageName: String,
    val title: String? = null,
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val isExternalSource: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
data class MusicPlaybackState(
    val isPlaying: Boolean = false,
    val hasActiveSession: Boolean = false,
    val activePackageName: String? = null,
    val mediaTitle: String? = null,
    val mediaArtist: String? = null,
    val isExternalSource: Boolean = false,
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

@Immutable
data class LauncherPreferences(
    val favoriteAppKeys: List<String> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val headerWidgets: List<WidgetSlotConfig> = emptyList(),
    val builtInHeaderStackedPages: List<StackedWidgetPage> = emptyList(),
    val builtInHeaderStackable: Boolean = true,
    val showBuiltInClock: Boolean = true,
    val showBuiltInWeather: Boolean = true,
    val clockStyleId: String = ClockStyleId.STACKED_THIN,
    val showClockAlarm: Boolean = true,
    val showClockBattery: Boolean = true,
    val headerTopOffsetDp: Float = 0f,
    val builtInHeaderOffsetXDp: Float = 0f,
    val builtInHeaderWidthFraction: Float = 1.0f,
    val folderSectionOffsetDp: Float = 12f,
    val showMusicPlayerOnHome: Boolean = true,
    val musicAppKey: String? = null,
    val showAppLabels: Boolean = true,
    val showFolderLabels: Boolean = true,
    val listAlignment: String = ListAlignment.LEFT,
    val customAppLabels: Map<String, String> = emptyMap(),
    val customAppIcons: Map<String, CustomAppIconOverride> = emptyMap(),
    val menuIconScale: Float = 1.0f,
    val useMonochromeIcons: Boolean = true,
    val iconPackPackage: String? = null,
    val showSystemBars: Boolean = false,
    val headerFontScale: Float = 1.0f,
    val primaryButtonAppKey: String? = null,
    val secondaryButtonAppKey: String? = null,
    val buttonSwipeLeftAppKey: String? = null,
    val buttonSwipeDownAppKey: String? = null,
    val buttonSwipeRightAppKey: String? = null,
    val dualButtonIconKey: String = DualButtonIconKey.AUTO,
    val actionButtonHorizontalBias: Float = 1.0f,
    val clockPrimaryFontScale: Float = 1.0f,
    val clockSecondaryFontScale: Float = 1.0f,
    val useFahrenheit: Boolean = true,
    val showNotificationDots: Boolean = true,
    val notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    val dynamicWallpaperAccent: Boolean = true,
    val autoOpenDrawerKeyboard: Boolean = false,
    val unreadAppKeys: Set<String> = emptySet(),
    val unreadPreviews: Map<String, UnreadPreview> = emptyMap(),
    val activeMedia: ActiveMedia? = null,
    val edgePanelEnabled: Boolean = false,
    val edgePanelAppKeys: List<String> = emptyList(),
    val edgePanelHandleWidthDp: Float = EdgePanelDefaults.DEFAULT_HANDLE_WIDTH_DP,
    val edgePanelHandleHeightFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_HEIGHT_FRACTION,
    val edgePanelHandleOffsetYFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_OFFSET_Y_FRACTION,
    val edgePanelHandleOpacity: Float = EdgePanelDefaults.DEFAULT_HANDLE_OPACITY,
    val edgePanelAutoHideIdle: Boolean = false,
    val edgePanelShowOverApps: Boolean = false,
    val hasInitializedDefaults: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class LauncherBackupSnapshot(
    val schemaVersion: Int = 9,
    val favoriteAppKeys: List<String> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val headerWidgets: List<WidgetSlotConfig> = emptyList(),
    val builtInHeaderStackedPages: List<StackedWidgetPage> = emptyList(),
    val builtInHeaderStackable: Boolean = true,
    val showBuiltInClock: Boolean = true,
    val showBuiltInWeather: Boolean = true,
    val clockStyleId: String = ClockStyleId.STACKED_THIN,
    val showClockAlarm: Boolean = true,
    val showClockBattery: Boolean = true,
    val headerTopOffsetDp: Float = 0f,
    val builtInHeaderOffsetXDp: Float = 0f,
    val builtInHeaderWidthFraction: Float = 1.0f,
    val folderSectionOffsetDp: Float = 12f,
    val showMusicPlayerOnHome: Boolean = true,
    val musicAppKey: String? = null,
    val showAppLabels: Boolean = true,
    val showFolderLabels: Boolean = true,
    val listAlignment: String = ListAlignment.LEFT,
    val customAppLabels: Map<String, String> = emptyMap(),
    val customAppIcons: Map<String, CustomAppIconOverride> = emptyMap(),
    val menuIconScale: Float = 1.0f,
    val useMonochromeIcons: Boolean = true,
    val iconPackPackage: String? = null,
    val showSystemBars: Boolean = false,
    val headerFontScale: Float = 1.0f,
    val primaryButtonAppKey: String? = null,
    val secondaryButtonAppKey: String? = null,
    val buttonSwipeLeftAppKey: String? = null,
    val buttonSwipeDownAppKey: String? = null,
    val buttonSwipeRightAppKey: String? = null,
    val dualButtonIconKey: String = DualButtonIconKey.AUTO,
    val actionButtonHorizontalBias: Float = 1.0f,
    val clockPrimaryFontScale: Float = 1.0f,
    val clockSecondaryFontScale: Float = 1.0f,
    val useFahrenheit: Boolean = true,
    val showNotificationDots: Boolean = true,
    val notificationPreviewPrivacy: String = NotificationPreviewPrivacy.FULL,
    val dynamicWallpaperAccent: Boolean = true,
    val autoOpenDrawerKeyboard: Boolean = false,
    val edgePanelEnabled: Boolean = false,
    val edgePanelAppKeys: List<String> = emptyList(),
    val edgePanelHandleWidthDp: Float = EdgePanelDefaults.DEFAULT_HANDLE_WIDTH_DP,
    val edgePanelHandleHeightFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_HEIGHT_FRACTION,
    val edgePanelHandleOffsetYFraction: Float = EdgePanelDefaults.DEFAULT_HANDLE_OFFSET_Y_FRACTION,
    val edgePanelHandleOpacity: Float = EdgePanelDefaults.DEFAULT_HANDLE_OPACITY,
    val edgePanelAutoHideIdle: Boolean = false,
    val edgePanelShowOverApps: Boolean = false,
)

sealed interface WeatherState {
    data object NeedsPermission : WeatherState
    data object Loading : WeatherState
    data class Loaded(
        val temperatureC: Double,
        val weatherCode: Int,
        val summary: String,
        val isDay: Boolean,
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
)

@Immutable
data class HomeFolderUi(
    val folder: AppFolder,
    val apps: List<AppItem>,
    val isExpanded: Boolean,
    val hasUnread: Boolean = false,
    val unreadBadgeKeys: Set<String> = emptySet(),
    val unreadNotifications: List<FolderNotificationItem> = emptyList(),
)

@Immutable
data class LauncherUiState(
    val timeText: String = "",
    val dateText: String = "",
    val weekdayShortText: String = "",
    val shortDateText: String = "",
    val nextAlarmText: String? = null,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val weatherState: WeatherState = WeatherState.NeedsPermission,
    val musicPlayback: MusicPlaybackState = MusicPlaybackState(),
    val musicApp: AppItem? = null,
    val appsLoadState: AppsLoadState = AppsLoadState.Loading,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val favoriteApps: List<AppItem> = emptyList(),
    val edgePanelApps: List<AppItem> = emptyList(),
    val homeFolders: List<HomeFolderUi> = emptyList(),
    val activeAlerts: List<FolderNotificationItem> = emptyList(),
    val unreadBadgeKeys: Set<String> = emptySet(),
    val unreadMessagesByBadgeKey: Map<String, String> = emptyMap(),
    val isDefaultHomeApp: Boolean = false,
    val primaryButtonApp: AppItem? = null,
    val secondaryButtonApp: AppItem? = null,
    val swipeLeftButtonApp: AppItem? = null,
    val swipeDownButtonApp: AppItem? = null,
    val swipeRightButtonApp: AppItem? = null,
    val hasWorkProfile: Boolean = false,
    val installedIconPacks: List<IconPackInfo> = emptyList(),
    val appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    val folderPackIcons: Map<String, ImageBitmap> = emptyMap(),
    val isDrawerOpen: Boolean = false,
    val drawerSearchQuery: String = "",
    val drawerProfileFilter: DrawerProfileFilter = DrawerProfileFilter.ALL,
    val isSettingsOpen: Boolean = false,
    val isClockSettingsOpen: Boolean = false,
    val isEdgePanelOpen: Boolean = false,
    val editingWidgetKey: String? = null,
    val reorderingFolderId: String? = null,
    val isReorderingFolders: Boolean = false,
    val isReorderingFavorites: Boolean = false,
    val shadeStage: Int = 0,
    val statusMessage: String? = null,
)
