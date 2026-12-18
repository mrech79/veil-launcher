package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

internal data class SystemSettingSearchItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: List<String>,
    val actionResolver: () -> String,
    val fallbackAction: String = Settings.ACTION_SETTINGS,
)

private data class IndexedSystemSetting(
    val item: SystemSettingSearchItem,
    val titleLower: String,
    val titleCompact: String,
    val titleWords: List<String>,
    val keywordsLower: List<String>,
    val keywordsCompact: List<String>,
    val searchableBlob: String,
)

private val WHITESPACE_REGEX = Regex("\\s+")

private fun compactToken(text: String): String =
    buildString(text.length) {
        for (ch in text) {
            if (ch.isLetterOrDigit()) append(ch)
        }
    }

private val SYSTEM_SETTINGS_CATALOG: List<SystemSettingSearchItem> = listOf(
    SystemSettingSearchItem(
        id = "wifi",
        title = "Wi-Fi",
        subtitle = "Wireless networks & saved connections",
        icon = Icons.Rounded.Wifi,
        keywords = listOf(
            "wifi",
            "wi-fi",
            "wlan",
            "wireless",
            "internet",
            "ssid",
            "connection",
        ),
        actionResolver = { Settings.ACTION_WIFI_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "bluetooth",
        title = "Bluetooth",
        subtitle = "Connected devices, headphones & pairing",
        icon = Icons.Rounded.Bluetooth,
        keywords = listOf(
            "bluetooth",
            "bt",
            "pair",
            "pairing",
            "headphones",
            "earbuds",
            "speaker",
            "connected devices",
            "wireless audio",
        ),
        actionResolver = { Settings.ACTION_BLUETOOTH_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "network",
        title = "Network & Internet",
        subtitle = "Mobile data, SIMs, airplane mode & hotspot",
        icon = Icons.Rounded.SignalCellularAlt,
        keywords = listOf(
            "network",
            "internet",
            "mobile data",
            "cellular",
            "sim",
            "5g",
            "lte",
            "airplane mode",
            "flight mode",
            "hotspot",
            "tethering",
            "roaming",
            "data usage",
        ),
        actionResolver = { Settings.ACTION_WIRELESS_SETTINGS },
        fallbackAction = Settings.ACTION_WIFI_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "vpn",
        title = "VPN",
        subtitle = "Virtual private network profiles",
        icon = Icons.Rounded.VpnKey,
        keywords = listOf(
            "vpn",
            "virtual private network",
            "tunnel",
            "proxy",
            "private dns",
        ),
        actionResolver = { Settings.ACTION_VPN_SETTINGS },
        fallbackAction = Settings.ACTION_WIRELESS_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "display",
        title = "Display",
        subtitle = "Brightness, dark mode, screen timeout & text size",
        icon = Icons.Rounded.Brightness6,
        keywords = listOf(
            "display",
            "screen",
            "brightness",
            "dark mode",
            "dark theme",
            "light mode",
            "night light",
            "eye comfort",
            "adaptive brightness",
            "sleep",
            "screen timeout",
            "auto rotate",
            "rotation",
            "refresh rate",
            "font size",
            "display size",
            "resolution",
            "wallpaper",
        ),
        actionResolver = { Settings.ACTION_DISPLAY_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "sound",
        title = "Sound & Vibration",
        subtitle = "Volume, ringtones, haptics & Do Not Disturb",
        icon = Icons.Rounded.VolumeUp,
        keywords = listOf(
            "sound",
            "audio",
            "volume",
            "ringtone",
            "vibrate",
            "vibration",
            "haptics",
            "do not disturb",
            "dnd",
            "silent",
            "mute",
            "media volume",
            "alarm volume",
        ),
        actionResolver = { Settings.ACTION_SOUND_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "battery",
        title = "Battery",
        subtitle = "Battery usage, Battery Saver & charging",
        icon = Icons.Rounded.BatteryChargingFull,
        keywords = listOf(
            "battery",
            "power",
            "charge",
            "charging",
            "battery saver",
            "low power",
            "power usage",
            "drain",
            "battery percentage",
        ),
        actionResolver = { Intent.ACTION_POWER_USAGE_SUMMARY },
        fallbackAction = Settings.ACTION_BATTERY_SAVER_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "notifications",
        title = "Notifications",
        subtitle = "App alerts, bubbles, history & Do Not Disturb",
        icon = Icons.Rounded.Notifications,
        keywords = listOf(
            "notifications",
            "notification",
            "alerts",
            "badges",
            "dots",
            "bubbles",
            "snooze",
            "notification history",
            "lock screen notifications",
            "dnd",
        ),
        actionResolver = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS
            } else {
                Settings.ACTION_SETTINGS
            }
        },
    ),
    SystemSettingSearchItem(
        id = "apps",
        title = "Apps",
        subtitle = "Installed apps, permissions & app storage",
        icon = Icons.Rounded.Apps,
        keywords = listOf(
            "apps",
            "applications",
            "app info",
            "manage apps",
            "permissions",
            "uninstall",
            "clear cache",
            "force stop",
            "screen time",
        ),
        actionResolver = { Settings.ACTION_APPLICATION_SETTINGS },
        fallbackAction = Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "default_apps",
        title = "Default Apps",
        subtitle = "Home launcher, browser, phone & SMS defaults",
        icon = Icons.Rounded.AppShortcut,
        keywords = listOf(
            "default apps",
            "default",
            "launcher",
            "home app",
            "browser",
            "dialer",
            "assistant",
        ),
        actionResolver = { Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS },
        fallbackAction = Settings.ACTION_APPLICATION_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "storage",
        title = "Storage",
        subtitle = "Available space, cache & device files",
        icon = Icons.Rounded.Storage,
        keywords = listOf(
            "storage",
            "space",
            "memory",
            "disk",
            "cache",
            "free up space",
            "files",
            "internal storage",
        ),
        actionResolver = { Settings.ACTION_INTERNAL_STORAGE_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "security",
        title = "Security",
        subtitle = "Screen lock, biometrics, PIN & Find My Device",
        icon = Icons.Rounded.Security,
        keywords = listOf(
            "security",
            "screen lock",
            "lock screen",
            "pin",
            "password",
            "pattern",
            "fingerprint",
            "biometric",
            "face unlock",
            "encryption",
            "find my device",
        ),
        actionResolver = { Settings.ACTION_SECURITY_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "privacy",
        title = "Privacy",
        subtitle = "Permission manager, camera/mic access & controls",
        icon = Icons.Rounded.PrivacyTip,
        keywords = listOf(
            "privacy",
            "permissions",
            "permission manager",
            "camera access",
            "microphone access",
            "clipboard",
            "ads",
        ),
        actionResolver = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.ACTION_PRIVACY_SETTINGS
            } else {
                Settings.ACTION_SECURITY_SETTINGS
            }
        },
        fallbackAction = Settings.ACTION_SECURITY_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "location",
        title = "Location",
        subtitle = "GPS, location accuracy & app access",
        icon = Icons.Rounded.LocationOn,
        keywords = listOf(
            "location",
            "gps",
            "geolocate",
            "location accuracy",
            "location services",
        ),
        actionResolver = { Settings.ACTION_LOCATION_SOURCE_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "accessibility",
        title = "Accessibility",
        subtitle = "TalkBack, magnification, captions & extra dim",
        icon = Icons.Rounded.AccessibilityNew,
        keywords = listOf(
            "accessibility",
            "a11y",
            "talkback",
            "screen reader",
            "captions",
            "subtitles",
            "magnification",
            "extra dim",
            "color correction",
            "high contrast",
            "switch access",
        ),
        actionResolver = { Settings.ACTION_ACCESSIBILITY_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "system_settings",
        title = "System & Settings",
        subtitle = "Open Android main device settings",
        icon = Icons.Rounded.Settings,
        keywords = listOf(
            "system",
            "settings",
            "phone settings",
            "android settings",
            "preferences",
            "config",
        ),
        actionResolver = { Settings.ACTION_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "about_phone",
        title = "About Phone",
        subtitle = "Android version, model, build & system status",
        icon = Icons.Rounded.Info,
        keywords = listOf(
            "about",
            "about phone",
            "system",
            "android version",
            "os version",
            "model",
            "serial",
            "imei",
            "build number",
            "system update",
        ),
        actionResolver = { Settings.ACTION_DEVICE_INFO_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "date_time",
        title = "Date & Time",
        subtitle = "Time zone, 24-hour format & automatic time",
        icon = Icons.Rounded.Schedule,
        keywords = listOf(
            "date",
            "time",
            "timezone",
            "time zone",
            "24 hour",
            "automatic time",
            "clock settings",
        ),
        actionResolver = { Settings.ACTION_DATE_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "languages",
        title = "Languages & Region",
        subtitle = "System language, locale & regional preferences",
        icon = Icons.Rounded.Language,
        keywords = listOf(
            "language",
            "languages",
            "locale",
            "region",
            "translate",
            "keyboard language",
        ),
        actionResolver = { Settings.ACTION_LOCALE_SETTINGS },
    ),
    SystemSettingSearchItem(
        id = "developer",
        title = "Developer Options",
        subtitle = "USB debugging, animation scale & developer tools",
        icon = Icons.Rounded.Code,
        keywords = listOf(
            "developer",
            "developer options",
            "dev options",
            "adb",
            "usb debugging",
            "debugging",
            "animation scale",
            "oem unlocking",
            "mock location",
        ),
        actionResolver = { Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS },
    ),
)

private val INDEXED_SYSTEM_SETTINGS: List<IndexedSystemSetting> = SYSTEM_SETTINGS_CATALOG.map { entry ->
    val titleLower = entry.title.lowercase(Locale.US)
    val subtitleLower = entry.subtitle.lowercase(Locale.US)
    val keywordsLower = entry.keywords.map { it.lowercase(Locale.US) }
    IndexedSystemSetting(
        item = entry,
        titleLower = titleLower,
        titleCompact = compactToken(titleLower),
        titleWords = titleLower.split(WHITESPACE_REGEX).filter { it.isNotEmpty() },
        keywordsLower = keywordsLower,
        keywordsCompact = keywordsLower.map { compactToken(it) },
        searchableBlob = buildString {
            append(titleLower)
            append(' ')
            append(subtitleLower)
            for (kw in keywordsLower) {
                append(' ')
                append(kw)
            }
        },
    )
}

internal fun matchDrawerSystemSettings(
    query: String,
    maxResults: Int = 5,
): List<SystemSettingSearchItem> {
    val trimmed = query.trim()
    if (trimmed.length < 2) return emptyList()

    val lower = trimmed.lowercase(Locale.US)
    val compact = compactToken(lower)
    val tokens = lower.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }

    return INDEXED_SYSTEM_SETTINGS.mapNotNull { indexed ->
        val tier = when {
            indexed.titleLower == lower ||
                (compact.isNotEmpty() && indexed.titleCompact == compact) -> 0
            indexed.titleLower.startsWith(lower) ||
                (compact.isNotEmpty() && indexed.titleCompact.startsWith(compact)) ||
                indexed.keywordsLower.any { it == lower } ||
                (compact.isNotEmpty() && indexed.keywordsCompact.any { it == compact }) -> 1
            indexed.titleWords.any { it.startsWith(lower) } ||
                indexed.keywordsLower.any { it.startsWith(lower) } ||
                (compact.isNotEmpty() && indexed.keywordsCompact.any { it.startsWith(compact) }) -> 2
            indexed.titleLower.contains(lower) ||
                (compact.isNotEmpty() && indexed.titleCompact.contains(compact)) ||
                indexed.keywordsLower.any { it.contains(lower) } ||
                (compact.isNotEmpty() && indexed.keywordsCompact.any { it.contains(compact) }) -> 3
            tokens.size > 1 && tokens.all { token -> indexed.searchableBlob.contains(token) } -> 4
            else -> return@mapNotNull null
        }
        tier to indexed
    }
        .sortedWith(
            compareBy<Pair<Int, IndexedSystemSetting>>(
                { it.first },
                { it.second.titleLower },
            ),
        )
        .take(maxResults)
        .map { it.second.item }
}

internal fun launchSystemSettingIntent(
    context: Context,
    item: SystemSettingSearchItem,
): Boolean {
    val primaryAction = item.actionResolver()
    val candidates = buildList {
        add(primaryAction)
        if (item.fallbackAction != primaryAction) add(item.fallbackAction)
        if (Settings.ACTION_SETTINGS != primaryAction && Settings.ACTION_SETTINGS != item.fallbackAction) {
            add(Settings.ACTION_SETTINGS)
        }
    }
    for (action in candidates) {
        val launched = runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (launched) return true
    }
    return false
}
