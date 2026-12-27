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
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

private const val WELLBEING_PACKAGE = "com.google.android.apps.wellbeing"
private const val ACTION_WELLBEING_BEDTIME = "com.google.android.apps.wellbeing.action.BEDTIME_SETTINGS"
private const val WELLBEING_BEDTIME_ACTIVITY = "com.google.android.apps.wellbeing.bedtime.ui.BedtimeSettingsActivity"
private const val ACTION_DIGITAL_WELLBEING_SETTINGS = "android.settings.DIGITAL_WELLBEING_SETTINGS"
private const val ACTION_ZEN_MODE_PRIORITY_SETTINGS = "android.settings.ZEN_MODE_PRIORITY_SETTINGS"
private const val ACTION_ZEN_MODE_SETTINGS = "android.settings.ZEN_MODE_SETTINGS"
private const val ACTION_NIGHT_DISPLAY_SETTINGS = "android.settings.NIGHT_DISPLAY_SETTINGS"
private const val ACTION_ADAPTIVE_BRIGHTNESS_SETTINGS = "android.settings.ADAPTIVE_BRIGHTNESS_SETTINGS"
private const val ACTION_DARK_THEME_SETTINGS = "android.settings.DARK_THEME_SETTINGS"
private const val ACTION_NOTIFICATION_HISTORY = "android.settings.NOTIFICATION_HISTORY"
private const val ACTION_COLOR_DALTONIZER_SETTINGS = "android.settings.COLOR_DALTONIZER_SETTINGS"
private const val ACTION_CONNECTED_DEVICES_SETTINGS = "android.settings.CONNECTED_DEVICES_SETTINGS"

internal data class SystemSettingSearchItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: List<String>,
    val actionResolver: () -> String,
    val fallbackAction: String = Settings.ACTION_SETTINGS,
    val intentCandidatesResolver: ((Context) -> List<Intent>)? = null,
)

private data class IndexedSystemSetting(
    val item: SystemSettingSearchItem,
    val titleLower: String,
    val titleCompact: String,
    val titleWords: List<String>,
    val subtitleLower: String,
    val subtitleWords: List<String>,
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

private fun buildWellbeingBedtimeIntents(context: Context): List<Intent> = buildList {
    add(Intent(ACTION_WELLBEING_BEDTIME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    add(
        Intent()
            .setClassName(WELLBEING_PACKAGE, WELLBEING_BEDTIME_ACTIVITY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    add(Intent(ACTION_DIGITAL_WELLBEING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    context.packageManager.getLaunchIntentForPackage(WELLBEING_PACKAGE)?.let { launchIntent ->
        add(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    add(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    add(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private val SYSTEM_SETTINGS_CATALOG: List<SystemSettingSearchItem> = listOf(
    SystemSettingSearchItem(
        id = "bedtime_mode",
        title = "Bedtime mode",
        subtitle = "Digital Wellbeing & parental controls",
        icon = Icons.Rounded.Bedtime,
        keywords = listOf(
            "bedtime",
            "bedtime mode",
            "digital wellbeing",
            "parental controls",
            "wind down",
            "sleep",
            "sleep mode",
        ),
        actionResolver = { ACTION_WELLBEING_BEDTIME },
        fallbackAction = ACTION_DIGITAL_WELLBEING_SETTINGS,
        intentCandidatesResolver = ::buildWellbeingBedtimeIntents,
    ),
    SystemSettingSearchItem(
        id = "bedtime_schedule",
        title = "Schedule",
        subtitle = "Bedtime mode",
        icon = Icons.Rounded.Schedule,
        keywords = listOf(
            "schedule",
            "bedtime",
            "bedtime schedule",
            "wind down schedule",
            "sleep schedule",
        ),
        actionResolver = { ACTION_WELLBEING_BEDTIME },
        fallbackAction = ACTION_DIGITAL_WELLBEING_SETTINGS,
        intentCandidatesResolver = ::buildWellbeingBedtimeIntents,
    ),
    SystemSettingSearchItem(
        id = "bedtime_grayscale",
        title = "Grayscale",
        subtitle = "Bedtime mode",
        icon = Icons.Rounded.Contrast,
        keywords = listOf(
            "grayscale",
            "greyscale",
            "bedtime",
            "bedtime grayscale",
            "black and white",
            "monochrome",
            "wind down",
            "color correction",
        ),
        actionResolver = { ACTION_WELLBEING_BEDTIME },
        fallbackAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
        intentCandidatesResolver = { context ->
            buildList {
                add(Intent(ACTION_WELLBEING_BEDTIME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                add(
                    Intent()
                        .setClassName(WELLBEING_PACKAGE, WELLBEING_BEDTIME_ACTIVITY)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                add(Intent(ACTION_DIGITAL_WELLBEING_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                add(Intent(ACTION_COLOR_DALTONIZER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                add(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                add(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                add(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        },
    ),
    SystemSettingSearchItem(
        id = "do_not_disturb",
        title = "Do Not Disturb",
        subtitle = "Sound & vibration",
        icon = Icons.Rounded.DoNotDisturbOn,
        keywords = listOf(
            "do not disturb",
            "dnd",
            "silent",
            "mute",
            "focus",
            "quiet mode",
            "interruptions",
        ),
        actionResolver = { ACTION_ZEN_MODE_PRIORITY_SETTINGS },
        fallbackAction = Settings.ACTION_SOUND_SETTINGS,
        intentCandidatesResolver = {
            listOf(
                Intent(ACTION_ZEN_MODE_PRIORITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(ACTION_ZEN_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    ),
    SystemSettingSearchItem(
        id = "night_light",
        title = "Night Light",
        subtitle = "Display",
        icon = Icons.Rounded.NightlightRound,
        keywords = listOf(
            "night light",
            "blue light",
            "eye comfort",
            "amber",
            "warm screen",
            "night display",
        ),
        actionResolver = { ACTION_NIGHT_DISPLAY_SETTINGS },
        fallbackAction = Settings.ACTION_DISPLAY_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "adaptive_brightness",
        title = "Adaptive Brightness",
        subtitle = "Display",
        icon = Icons.Rounded.BrightnessAuto,
        keywords = listOf(
            "adaptive brightness",
            "auto brightness",
            "brightness",
            "screen brightness",
            "dim",
        ),
        actionResolver = { ACTION_ADAPTIVE_BRIGHTNESS_SETTINGS },
        fallbackAction = Settings.ACTION_DISPLAY_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "dark_theme",
        title = "Dark Theme",
        subtitle = "Display",
        icon = Icons.Rounded.DarkMode,
        keywords = listOf(
            "dark theme",
            "dark mode",
            "night mode",
            "light theme",
            "appearance",
        ),
        actionResolver = { ACTION_DARK_THEME_SETTINGS },
        fallbackAction = Settings.ACTION_DISPLAY_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "battery_saver",
        title = "Battery Saver",
        subtitle = "Battery",
        icon = Icons.Rounded.BatterySaver,
        keywords = listOf(
            "battery saver",
            "power saving",
            "low power",
            "extreme battery saver",
            "battery",
        ),
        actionResolver = { Settings.ACTION_BATTERY_SAVER_SETTINGS },
        fallbackAction = Intent.ACTION_POWER_USAGE_SUMMARY,
    ),
    SystemSettingSearchItem(
        id = "app_battery_usage",
        title = "App Battery Usage",
        subtitle = "Apps",
        icon = Icons.Rounded.BatteryChargingFull,
        keywords = listOf(
            "app battery usage",
            "battery usage",
            "background restriction",
            "unrestricted battery",
            "battery optimization",
            "drain",
        ),
        actionResolver = { Intent.ACTION_POWER_USAGE_SUMMARY },
        fallbackAction = Settings.ACTION_APPLICATION_SETTINGS,
        intentCandidatesResolver = {
            listOf(
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_APPLICATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    ),
    SystemSettingSearchItem(
        id = "default_apps",
        title = "Default Apps",
        subtitle = "Apps",
        icon = Icons.Rounded.AppShortcut,
        keywords = listOf(
            "default apps",
            "default",
            "launcher",
            "home app",
            "browser",
            "dialer",
            "assistant",
            "sms",
        ),
        actionResolver = { Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS },
        fallbackAction = Settings.ACTION_APPLICATION_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "notification_history",
        title = "Notification History",
        subtitle = "Notifications",
        icon = Icons.Rounded.History,
        keywords = listOf(
            "notification history",
            "notifications",
            "snoozed",
            "recent alerts",
            "dismissed notifications",
        ),
        actionResolver = { ACTION_NOTIFICATION_HISTORY },
        fallbackAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS
        } else {
            Settings.ACTION_SETTINGS
        },
    ),
    SystemSettingSearchItem(
        id = "bluetooth",
        title = "Bluetooth / Connected Devices",
        subtitle = "Connected devices",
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
            "nfc",
            "cast",
        ),
        actionResolver = { Settings.ACTION_BLUETOOTH_SETTINGS },
        fallbackAction = ACTION_CONNECTED_DEVICES_SETTINGS,
    ),
    SystemSettingSearchItem(
        id = "wifi",
        title = "Wi-Fi / Internet",
        subtitle = "Network & internet",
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
        fallbackAction = Settings.ACTION_WIRELESS_SETTINGS,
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
        subtitle = "Network & internet",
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
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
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
        subtitle = "Location",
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
        subtitle = "System",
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
        subtitleLower = subtitleLower,
        subtitleWords = subtitleLower.split(WHITESPACE_REGEX).filter { it.isNotEmpty() },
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
                (compact.isNotEmpty() && indexed.keywordsCompact.any { it.contains(compact) }) ||
                indexed.subtitleLower.contains(lower) -> 3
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

internal fun buildSystemSettingIntentCandidates(
    context: Context,
    item: SystemSettingSearchItem,
): List<Intent> {
    item.intentCandidatesResolver?.let { resolver ->
        val custom = resolver(context)
        if (custom.isNotEmpty()) return custom
    }
    val primaryAction = item.actionResolver()
    return buildList {
        add(Intent(primaryAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        if (item.fallbackAction != primaryAction) {
            add(Intent(item.fallbackAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        if (Settings.ACTION_SETTINGS != primaryAction && Settings.ACTION_SETTINGS != item.fallbackAction) {
            add(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

internal fun launchSystemSettingIntent(
    context: Context,
    item: SystemSettingSearchItem,
): Boolean {
    val candidates = buildSystemSettingIntentCandidates(context, item)
    for (intent in candidates) {
        val launched = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return true
    }
    return false
}
