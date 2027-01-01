package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Application
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.telephony.SmsManager
import android.text.format.DateFormat
import android.view.Display
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ContactsRepository
import com.example.data.HealthConnectRepository
import com.example.data.IconPackRepository
import com.example.data.model.ObsidianCalendarViewMode
import com.example.data.model.ObsidianModuleType
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherBadgeObserver
import com.example.data.LauncherPreferencesRepository
import com.example.data.LauncherWidgetHost
import com.example.data.MediaPlaybackRepository
import com.example.data.NativeSessionSnapshot
import com.example.data.PlacesAutocompleteRepository
import com.example.data.SystemWidgetProviderUi
import com.example.data.WeatherRepository
import com.example.model.AdaptiveNightContrastStatus
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.BuiltInWidgetId
import com.example.model.ContactBubbleFilterMode
import com.example.model.ContactBubbleThread
import com.example.model.CustomAppIconOverride
import com.example.model.DeviceContact
import com.example.model.DrawerProfileFilter
import com.example.model.FolderNotificationItem
import com.example.model.FolderQuickSlot
import com.example.model.HealthEdgePillDefaults
import com.example.model.HealthMetricsSnapshot
import com.example.model.HealthMetricType
import com.example.model.HomeFolderUi
import com.example.model.HomePageDefaults
import com.example.model.IconPackInfo
import com.example.model.LauncherPreferences
import com.example.model.LauncherUiState
import com.example.model.MusicPlaybackState
import com.example.model.PendingClockWidgetInsert
import com.example.model.PendingWallpaperDraft
import com.example.model.PlacePredictionItem
import com.example.model.RadialFanNotificationItem
import com.example.model.StackedWidgetPage
import com.example.model.TwilightScheduleResolver
import com.example.model.VeilOrbSpecialActions
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperHubState
import com.example.model.WallpaperKind
import com.example.model.WallpaperShuffleResolver
import com.example.model.WidgetSettingsTarget
import com.example.model.WallpaperSlotSpec
import com.example.model.WallpaperSourceKind
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.model.WidgetSlotConfig
import com.example.service.ActiveNotificationEntry
import com.example.service.NotificationListenerSnapshot
import com.example.service.ReplyableMessagingNotification
import com.example.service.SolarShuffleScheduler
import com.example.service.VeilNotificationListener
import com.example.service.WakeUpAlarmScheduler
import com.example.ui.components.BUILTIN_HEADER_WIDGET_KEY
import com.example.ui.theme.ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD
import com.example.ui.theme.AdaptiveContrastState
import com.example.ui.theme.MAX_ADAPTIVE_BRIGHTNESS_THRESHOLD_PERCENT
import com.example.ui.theme.MIN_ADAPTIVE_BRIGHTNESS_THRESHOLD_PERCENT
import com.example.ui.theme.SETTINGS_SCREEN_BRIGHTNESS_FLOAT
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilThemeSpec
import com.example.ui.theme.WallpaperLuminanceSampler
import com.example.ui.theme.readAdaptiveContrastState
import com.example.wallpaper.WallpaperBrightnessScorer
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class ClockSnapshot(
    val timeText: String,
    val dateText: String,
    val weekdayShortText: String,
    val weekdayFullText: String,
    val shortDateText: String,
    val ordinalDateText: String,
)

private data class BatterySnapshot(
    val percent: Int,
    val isCharging: Boolean,
)

private data class InteractionState(
    val expandedFolderIds: Set<String> = emptySet(),
    val isDrawerOpen: Boolean = false,
    val isQuickSearchOpen: Boolean = false,
    val drawerSearchQuery: String = "",
    val drawerProfileFilter: DrawerProfileFilter = DrawerProfileFilter.ALL,
    val isSettingsOpen: Boolean = false,
    val settingsTargetGroupId: String? = null,
    val isClockSettingsOpen: Boolean = false,
    val editingWidgetSettingsTarget: WidgetSettingsTarget? = null,
    val editingClockWidgetSlotId: String? = null,
    val pendingClockWidgetInsert: PendingClockWidgetInsert? = null,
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
    val isNotificationAccessPromptDismissed: Boolean = false,
    val isMediaPlayerAutoOpened: Boolean = false,
    val isMiniPlayerDismissed: Boolean = false,
    val dismissedMediaSignature: String? = null,
    val dismissedMediaGraceUntilElapsedMs: Long = 0L,
    val expandedContactBubbleId: String? = null,
    val adHocContactBubble: ContactBubbleThread? = null,
    val adHocContactPhoneNumber: String? = null,
    val bubbleReplyAttachments: Map<String, Uri> = emptyMap(),
    val isBedtimeSpotifyDismissedForSession: Boolean = false,
    val isBedtimeSpotifySettingsOpen: Boolean = false,
    val dismissedRadialFanNotificationTimestamps: Map<String, Long> = emptyMap(),
    val isOrbNotificationBoxOpen: Boolean = false,
    val statusMessage: String? = null,
)

private data class QuickReplyDataBundle(
    val hasContactsPermission: Boolean,
    val deviceContacts: List<DeviceContact>,
    val replyableMessages: List<ReplyableMessagingNotification>,
)

private data class ContactBubblePrefsSlice(
    val quickReplyBubblesEnabled: Boolean,
    val quickReplyAllowedFilter: String,
    val quickReplySelectedContactKeys: Set<String>,
    val pinnedContactKeys: Set<String>,
)

private data class ContactBubblesBundle(
    val hasContactsPermission: Boolean,
    val deviceContacts: List<DeviceContact>,
    val contactBubbles: List<ContactBubbleThread>,
    val pinnedContactThreadsByKey: Map<String, ContactBubbleThread>,
)

private data class AppCatalogPrefsSlice(
    val favoriteAppKeys: List<String>,
    val edgePanelAppKeys: List<String>,
    val primaryButtonAppKey: String?,
    val doubleTapButtonAppKey: String?,
    val secondaryButtonAppKey: String?,
    val buttonSwipeLeftAppKey: String?,
    val buttonSwipeDownAppKey: String?,
    val buttonSwipeRightAppKey: String?,
)

private data class AppCatalogSlice(
    val labeledApps: List<AppItem>,
    val appByKey: Map<String, AppItem>,
    val favoriteApps: List<AppItem>,
    val edgePanelApps: List<AppItem>,
    val primaryApp: AppItem?,
    val doubleTapApp: AppItem?,
    val secondaryApp: AppItem?,
    val swipeLeftApp: AppItem?,
    val swipeDownApp: AppItem?,
    val swipeRightApp: AppItem?,
    val hasWorkProfile: Boolean,
)

private data class InteractionNotificationSlice(
    val expandedFolderIds: Set<String>,
    val dismissedRadialFanNotificationTimestamps: Map<String, Long>,
    val adHocContactBubble: ContactBubbleThread?,
    val expandedContactBubbleId: String?,
)

private data class FolderNotificationSlice(
    val activeUnread: Set<String>,
    val unreadCountsByBadgeKey: Map<String, Int>,
    val unreadMessages: Map<String, String>,
    val homeFolders: List<HomeFolderUi>,
    val activeAlerts: List<FolderNotificationItem>,
    val hasContactsPermission: Boolean,
    val deviceContacts: List<DeviceContact>,
    val pinnedContactThreadsByKey: Map<String, ContactBubbleThread>,
    val effectiveContactBubbles: List<ContactBubbleThread>,
    val activeExpandedBubbleId: String?,
    val radialFanNotificationsByFolderId: Map<String, List<RadialFanNotificationItem>>,
    val orbNotifications: List<RadialFanNotificationItem>,
    val isOrbNotificationsActive: Boolean,
    val hasAnyActiveNotification: Boolean,
)

class LauncherViewModel(
    application: Application,
) : AndroidViewModel(application) {

    companion object {
        private const val STATUS_BAR_ICON_BLACKLIST =
            "clock,wifi,mobile,battery,bluetooth,alarm_clock,volume,cast,hotspot,location,zen,nfc,rotate,vpn,data_saver,headset,ethernet"
        private const val WEATHER_REFRESH_INTERVAL_MS = 30L * 60L * 1000L
        private const val HEALTH_OPEN_REFRESH_INTERVAL_MS = 60_000L
        private const val HEALTH_MIN_REFRESH_COOLDOWN_MS = 5_000L
        private val KNOWN_WEATHER_PACKAGES = listOf(
            "com.google.android.apps.weather",
            "com.sec.android.daemonapp",
            "com.miui.weather2",
            "com.coloros.weather2",
            "net.oneplus.weather",
            "com.asus.weathertime",
            "com.htc.Weather",
            "com.sonyericsson.androidapp.weather",
            "org.breezyweather",
            "com.accuweather.android",
            "com.weather.Weather",
        )
    }

    @Volatile
    private var hasLoadedPreferences = false

    @Volatile
    private var lastWeatherFetchElapsedMs = 0L
    private var weatherRefreshJob: Job? = null

    @Volatile
    private var lastHealthFetchElapsedMs = 0L
    private var healthRefreshJob: Job? = null
    private val isLauncherForegroundFlow = MutableStateFlow(true)

    private val appContext = application.applicationContext
    private val appsRepository = InstalledAppsRepository(appContext)
    private val contactsRepository = ContactsRepository(appContext)
    private val healthConnectRepository = HealthConnectRepository(appContext)
    private val placesAutocompleteRepository = PlacesAutocompleteRepository(appContext)
    private val prefsRepository = LauncherPreferencesRepository(appContext)
    private val weatherRepository = WeatherRepository(appContext)
    private val mediaPlaybackRepository = MediaPlaybackRepository(appContext)
    private val iconPackRepository = IconPackRepository(appContext)
    private val badgeObserver = LauncherBadgeObserver(appContext)
    val widgetHost = LauncherWidgetHost(appContext)

    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val sharedPreferencesFlow: SharedFlow<LauncherPreferences> =
        prefsRepository.preferencesFlow.shareIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            replay = 1,
        )

    private val weatherStateFlow = MutableStateFlow<WeatherState>(
        if (!weatherRepository.hasLocationPermission()) {
            WeatherState.NeedsPermission
        } else {
            WeatherState.Loading
        },
    )
    private val nextAlarmFlow = MutableStateFlow<String?>(null)
    private val hasNotificationAccessFlow = MutableStateFlow(false)
    private val isDefaultHomeAppFlow = MutableStateFlow(false)
    private val hasContactsPermissionFlow = MutableStateFlow(
        contactsRepository.hasContactsPermission(),
    )
    private val hasLocationPermissionFlow = MutableStateFlow(
        placesAutocompleteRepository.hasLocationPermission(),
    )
    private val deviceContactsFlow = MutableStateFlow<List<DeviceContact>>(emptyList())
    private val healthMetricsFlow = MutableStateFlow(HealthMetricsSnapshot())
    private val placePredictionsFlow = MutableStateFlow<List<PlacePredictionItem>>(emptyList())
    private val interactionStateFlow = MutableStateFlow(InteractionState())
    private val installedIconPacksFlow = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private var lastSystemShadeExpandMs: Long = 0L

    private val quickReplyDataFlow: Flow<QuickReplyDataBundle> = combine(
        hasContactsPermissionFlow,
        deviceContactsFlow,
        VeilNotificationListener.replyableMessagesFlow,
    ) { hasPerm, contacts, replyables ->
        QuickReplyDataBundle(
            hasContactsPermission = hasPerm,
            deviceContacts = contacts,
            replyableMessages = replyables,
        )
    }.distinctUntilChanged()

    private val contactBubblesBundleFlow: Flow<ContactBubblesBundle> = combine(
        quickReplyDataFlow,
        sharedPreferencesFlow
            .map { prefs ->
                ContactBubblePrefsSlice(
                    quickReplyBubblesEnabled = prefs.quickReplyBubblesEnabled,
                    quickReplyAllowedFilter = prefs.quickReplyAllowedFilter,
                    quickReplySelectedContactKeys = prefs.quickReplySelectedContactKeys.toSet(),
                    pinnedContactKeys = prefs.folders
                        .asSequence()
                        .flatMap { it.quickSlots.asSequence() }
                        .filter { it.isContact }
                        .mapNotNull { it.contactLookupKey?.takeIf { key -> key.isNotBlank() } }
                        .toSet(),
                )
            }
            .distinctUntilChanged(),
    ) { quickReplyData, bubblePrefs ->
        val contactBubbles = if (
            bubblePrefs.quickReplyBubblesEnabled &&
            quickReplyData.hasContactsPermission &&
            quickReplyData.replyableMessages.isNotEmpty() &&
            quickReplyData.deviceContacts.isNotEmpty()
        ) {
            val grouped = linkedMapOf<String, MutableList<Pair<DeviceContact, ReplyableMessagingNotification>>>()
            quickReplyData.replyableMessages.forEach { msg ->
                val matched = ContactsRepository.matchAllowedContact(
                    contacts = quickReplyData.deviceContacts,
                    filterMode = bubblePrefs.quickReplyAllowedFilter,
                    selectedKeys = bubblePrefs.quickReplySelectedContactKeys,
                    senderName = msg.senderName,
                    conversationTitle = msg.conversationTitle,
                    senderPhoneHints = msg.senderPhoneHints,
                    senderUriHints = msg.senderUriHints,
                )
                if (matched != null) {
                    val bucket = grouped.getOrPut(matched.lookupKey) { mutableListOf() }
                    bucket.add(matched to msg)
                }
            }
            grouped.map { (contactKey, pairs) ->
                buildContactBubbleThread(contactKey = contactKey, pairs = pairs)
            }.sortedByDescending { it.timestampMs }
        } else {
            emptyList()
        }

        val pinnedContactThreadsByKey = if (
            bubblePrefs.pinnedContactKeys.isNotEmpty() &&
            quickReplyData.hasContactsPermission &&
            quickReplyData.replyableMessages.isNotEmpty() &&
            quickReplyData.deviceContacts.isNotEmpty()
        ) {
            val groupedPinned = linkedMapOf<String, MutableList<Pair<DeviceContact, ReplyableMessagingNotification>>>()
            quickReplyData.replyableMessages.forEach { msg ->
                val matched = ContactsRepository.matchAllowedContact(
                    contacts = quickReplyData.deviceContacts,
                    filterMode = ContactBubbleFilterMode.SELECTED,
                    selectedKeys = bubblePrefs.pinnedContactKeys,
                    senderName = msg.senderName,
                    conversationTitle = msg.conversationTitle,
                    senderPhoneHints = msg.senderPhoneHints,
                    senderUriHints = msg.senderUriHints,
                )
                if (matched != null) {
                    groupedPinned.getOrPut(matched.lookupKey) { mutableListOf() }.add(matched to msg)
                }
            }
            groupedPinned.mapValues { (contactKey, pairs) ->
                buildContactBubbleThread(contactKey = contactKey, pairs = pairs)
            }
        } else {
            emptyMap()
        }

        ContactBubblesBundle(
            hasContactsPermission = quickReplyData.hasContactsPermission,
            deviceContacts = quickReplyData.deviceContacts,
            contactBubbles = contactBubbles,
            pinnedContactThreadsByKey = pinnedContactThreadsByKey,
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private val installedAppsFlow = appsRepository.observeInstalledApps()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val labeledAppsFlow: StateFlow<List<AppItem>> = combine(
        installedAppsFlow,
        sharedPreferencesFlow
            .map { it.customAppLabels }
            .distinctUntilChanged(),
    ) { rawApps, customAppLabels ->
        // Apply user-defined custom app labels cleanly while keeping originalLabel intact
        rawApps.map { app ->
            val customName = customAppLabels[app.componentKey]?.trim()?.takeIf { it.isNotEmpty() }
            if (customName != null) {
                app.copy(label = customName, originalLabel = app.label)
            } else {
                app.copy(originalLabel = app.label)
            }
        }.sortedWith(
            compareBy<AppItem> { it.label.lowercase() }.thenBy { it.isWorkProfile },
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val nativeSessionFlow: StateFlow<NativeSessionSnapshot> = mediaPlaybackRepository.observeNativeSession()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, NativeSessionSnapshot())

    private val appPackIconsFlow: StateFlow<Map<String, ImageBitmap>> = combine(
        installedAppsFlow,
        sharedPreferencesFlow.map { it.iconPackPackage }.distinctUntilChanged(),
        sharedPreferencesFlow.map { it.customAppIcons }.distinctUntilChanged(),
    ) { apps, packPkg, customAppIcons ->
        val base = if (packPkg.isNullOrBlank() || apps.isEmpty()) {
            emptyMap()
        } else {
            iconPackRepository.loadPackIconsForApps(packPkg, apps)
        }
        if (customAppIcons.isEmpty()) {
            base
        } else {
            val merged = base.toMutableMap()
            customAppIcons.forEach { (componentKey, override) ->
                val bmp = iconPackRepository.loadBitmapForDrawable(
                    packPackage = override.packPackage,
                    drawableName = override.drawableName,
                )
                if (bmp != null) {
                    merged[componentKey] = bmp
                }
            }
            merged
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    private val folderPackIconsFlow: StateFlow<Map<String, ImageBitmap>> =
        sharedPreferencesFlow
            .map { prefs ->
                prefs.folders.mapNotNull { folder ->
                    val pkg = folder.iconPackPackage
                    val drawable = folder.iconPackDrawable
                    if (!pkg.isNullOrBlank() && !drawable.isNullOrBlank()) {
                        Triple(folder.id, pkg, drawable)
                    } else {
                        null
                    }
                }
            }
            .distinctUntilChanged()
            .map { entries ->
                entries.mapNotNull { (folderId, pkg, drawable) ->
                    iconPackRepository.loadBitmapForDrawable(pkg, drawable)?.let { folderId to it }
                }.toMap()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    private val clockFlow: Flow<ClockSnapshot> = channelFlow {
        ScreenInteractiveMonitor.ensureInitialized(appContext)
        ScreenInteractiveMonitor.isInteractive.collectLatest { interactive ->
            if (!interactive) return@collectLatest
            while (true) {
                send(currentClockSnapshot())
                nextAlarmFlow.value = readNextAlarmFormatted()
                val millisUntilNextMinute = 60_000L - (System.currentTimeMillis() % 60_000L)
                delay(millisUntilNextMinute.coerceAtLeast(1_000L))
            }
        }
    }.distinctUntilChanged()

    private val batteryFlow: Flow<BatterySnapshot> = callbackFlow {
        fun parseBattery(intent: Intent?): BatterySnapshot {
            if (intent == null) return BatterySnapshot(100, false)
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 100
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return BatterySnapshot(percent.coerceIn(0, 100), charging)
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(parseBattery(intent))
            }
        }
        val sticky = appContext.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        trySend(parseBattery(sticky))

        awaitClose {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }.distinctUntilChanged()

    val wallpaperLuminanceSampler = WallpaperLuminanceSampler(appContext)
    private val adaptiveWallpaperLuminanceFlow = MutableStateFlow(
        wallpaperLuminanceSampler.sampleTopCenterLuminance(),
    )
    private val adaptiveSystemTickFlow = MutableStateFlow(0)
    private val activeHomePageIdFlow = MutableStateFlow(HomePageDefaults.DEFAULT_PAGE_ID)

    fun setActiveHomePageId(pageId: String) {
        activeHomePageIdFlow.value = HomePageDefaults.resolvedPageId(
            pageId,
            uiState.value.preferences.pages,
        )
    }

    private fun resolveTargetHomePageId(targetPageId: String): String {
        return HomePageDefaults.resolvedPageId(
            targetPageId,
            uiState.value.preferences.pages,
        )
    }

    private val adaptiveSystemContrastFlow: Flow<AdaptiveContrastState> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val resolver = appContext.contentResolver
        var emitJob: Job? = null
        fun emitSnapshotAsync() {
            emitJob?.cancel()
            emitJob = launch(Dispatchers.IO) {
                val state = readAdaptiveContrastState(
                    context = appContext,
                    config = appContext.resources.configuration,
                    adaptiveNightContrastEnabled = true,
                    wallpaperLuminance = adaptiveWallpaperLuminanceFlow.value,
                )
                trySend(state)
            }
        }

        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                emitSnapshotAsync()
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                emitSnapshotAsync()
            }
        }
        listOfNotNull(
            runCatching { Settings.System.getUriFor(SETTINGS_SCREEN_BRIGHTNESS_FLOAT) }.getOrNull(),
            runCatching { Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS) }.getOrNull(),
            runCatching { Settings.System.getUriFor("screen_auto_brightness_adj") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("accessibility_display_daltonizer_enabled") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("accessibility_display_daltonizer") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("night_display_activated") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("reduce_bright_colors_activated") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("bedtime_mode") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("bedtime_mode_enabled") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("wind_down_activated") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("grayscale_mode") }.getOrNull(),
            runCatching { Settings.Secure.getUriFor("bedtime_grayscale_enabled") }.getOrNull(),
            runCatching { Settings.Global.getUriFor("bedtime_mode") }.getOrNull(),
            runCatching { Settings.Global.getUriFor("bedtime_mode_enabled") }.getOrNull(),
        ).forEach { uri ->
            runCatching { resolver.registerContentObserver(uri, false, observer) }
        }

        val displayManager = runCatching {
            appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        }.getOrNull()
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) emitSnapshotAsync()
            }
        }
        runCatching { displayManager?.registerDisplayListener(displayListener, handler) }

        val systemBroadcastReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_WALLPAPER_CHANGED) {
                    refreshAdaptiveWallpaperLuminance()
                }
                emitSnapshotAsync()
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            ContextCompat.registerReceiver(
                appContext,
                systemBroadcastReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_CONFIGURATION_CHANGED)
                    addAction(Intent.ACTION_WALLPAPER_CHANGED)
                },
                ContextCompat.RECEIVER_EXPORTED,
            )
        }

        val wallpaperManager = runCatching { WallpaperManager.getInstance(appContext) }.getOrNull()
        val colorsListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
            val l = WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    refreshAdaptiveWallpaperLuminance()
                    emitSnapshotAsync()
                }
            }
            val registered = runCatching {
                wallpaperManager.addOnColorsChangedListener(l, handler)
            }.isSuccess
            if (registered) l else null
        } else {
            null
        }

        val tickJob = launch {
            combine(adaptiveSystemTickFlow, adaptiveWallpaperLuminanceFlow) { _, _ -> Unit }
                .collect { emitSnapshotAsync() }
        }

        emitSnapshotAsync()

        awaitClose {
            emitJob?.cancel()
            tickJob.cancel()
            runCatching { resolver.unregisterContentObserver(observer) }
            runCatching { displayManager?.unregisterDisplayListener(displayListener) }
            runCatching { appContext.unregisterReceiver(systemBroadcastReceiver) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null && colorsListener != null) {
                runCatching { wallpaperManager.removeOnColorsChangedListener(colorsListener) }
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private val alarmChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModelScope.launch(Dispatchers.IO) {
                nextAlarmFlow.value = readNextAlarmFormatted()
            }
        }
    }

    private val appCatalogSliceFlow: SharedFlow<AppCatalogSlice> = combine(
        labeledAppsFlow,
        sharedPreferencesFlow
            .map { prefs ->
                AppCatalogPrefsSlice(
                    favoriteAppKeys = prefs.favoriteAppKeys,
                    edgePanelAppKeys = prefs.edgePanelAppKeys,
                    primaryButtonAppKey = prefs.primaryButtonAppKey,
                    doubleTapButtonAppKey = prefs.doubleTapButtonAppKey,
                    secondaryButtonAppKey = prefs.secondaryButtonAppKey,
                    buttonSwipeLeftAppKey = prefs.buttonSwipeLeftAppKey,
                    buttonSwipeDownAppKey = prefs.buttonSwipeDownAppKey,
                    buttonSwipeRightAppKey = prefs.buttonSwipeRightAppKey,
                )
            }
            .distinctUntilChanged(),
    ) { labeledApps, prefsSlice ->
        val appByKey = labeledApps.associateBy { it.componentKey }
        AppCatalogSlice(
            labeledApps = labeledApps,
            appByKey = appByKey,
            favoriteApps = prefsSlice.favoriteAppKeys.mapNotNull { appByKey[it] },
            edgePanelApps = prefsSlice.edgePanelAppKeys.take(16).mapNotNull { appByKey[it] },
            primaryApp = resolveOrbActionItem(prefsSlice.primaryButtonAppKey, appByKey),
            doubleTapApp = resolveOrbActionItem(prefsSlice.doubleTapButtonAppKey, appByKey),
            secondaryApp = resolveOrbActionItem(prefsSlice.secondaryButtonAppKey, appByKey),
            swipeLeftApp = resolveOrbActionItem(prefsSlice.buttonSwipeLeftAppKey, appByKey),
            swipeDownApp = resolveOrbActionItem(prefsSlice.buttonSwipeDownAppKey, appByKey),
            swipeRightApp = resolveOrbActionItem(prefsSlice.buttonSwipeRightAppKey, appByKey),
            hasWorkProfile = labeledApps.any { it.isWorkProfile } || appsRepository.hasMultipleProfiles(),
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            replay = 1,
        )

    private val interactionNotificationSliceFlow: Flow<InteractionNotificationSlice> = interactionStateFlow
        .map { ui ->
            InteractionNotificationSlice(
                expandedFolderIds = ui.expandedFolderIds,
                dismissedRadialFanNotificationTimestamps = ui.dismissedRadialFanNotificationTimestamps,
                adHocContactBubble = ui.adHocContactBubble,
                expandedContactBubbleId = ui.expandedContactBubbleId,
            )
        }
        .distinctUntilChanged()

    private val folderNotificationSliceFlow: SharedFlow<FolderNotificationSlice> = combine(
        appCatalogSliceFlow,
        sharedPreferencesFlow,
        VeilNotificationListener.snapshotFlow,
        contactBubblesBundleFlow,
        interactionNotificationSliceFlow,
    ) { appCatalogSlice, prefs, notificationSnapshot, contactBubblesBundle, interactionSlice ->
        val labeledApps = appCatalogSlice.labeledApps
        val appByKey = appCatalogSlice.appByKey
        val favoriteApps = appCatalogSlice.favoriteApps

        val activeUnread = if (prefs.notificationsEnabled) {
            notificationSnapshot.unreadBadgeKeys
        } else {
            emptySet()
        }
        val unreadCountsByBadgeKey = if (prefs.notificationsEnabled) {
            notificationSnapshot.unreadCountsByBadgeKey
        } else {
            emptyMap()
        }
        val unreadMessages = if (prefs.notificationsEnabled) {
            buildMap {
                activeUnread.forEach { badgeKey ->
                    val previewMsg = notificationSnapshot.latestPreviewByBadgeKey[badgeKey]
                        ?.message
                        ?.trim()
                        .orEmpty()
                    if (previewMsg.isNotEmpty()) {
                        put(badgeKey, previewMsg)
                    }
                }
            }
        } else {
            emptyMap()
        }

        val homeFolders = prefs.folders.map { folder ->
            val folderApps = folder.appKeys.mapNotNull { appByKey[it] }
            val unreadFolderApps = folderApps.filter { it.badgeKey() in activeUnread }
            val folderUnreadKeys = unreadFolderApps.map { it.badgeKey() }.toSet()
            val folderUnreadCounts = unreadFolderApps.associate { app ->
                val bKey = app.badgeKey()
                bKey to (unreadCountsByBadgeKey[bKey] ?: 1)
            }
            val notifications = unreadFolderApps.map { app ->
                val bKey = app.badgeKey()
                FolderNotificationItem(
                    app = app,
                    message = unreadMessages[bKey].orEmpty(),
                    count = unreadCountsByBadgeKey[bKey] ?: 1,
                )
            }
            HomeFolderUi(
                folder = folder,
                apps = folderApps,
                isExpanded = folder.id in interactionSlice.expandedFolderIds,
                hasUnread = folderUnreadKeys.isNotEmpty(),
                unreadBadgeKeys = folderUnreadKeys,
                unreadCountsByBadgeKey = folderUnreadCounts,
                unreadNotifications = notifications,
            )
        }
        val activeAlerts = if (prefs.notificationsEnabled) {
            val seen = mutableSetOf<String>()
            buildList {
                homeFolders.forEach { folderUi ->
                    folderUi.unreadNotifications.forEach { item ->
                        if (seen.add(item.app.badgeKey())) add(item)
                    }
                }
                favoriteApps.forEach { app ->
                    val bKey = app.badgeKey()
                    if (bKey in activeUnread && seen.add(bKey)) {
                        add(
                            FolderNotificationItem(
                                app = app,
                                message = unreadMessages[bKey].orEmpty(),
                                count = unreadCountsByBadgeKey[bKey] ?: 1,
                            ),
                        )
                    }
                }
                labeledApps.forEach { app ->
                    val bKey = app.badgeKey()
                    if (bKey in activeUnread && seen.add(bKey)) {
                        add(
                            FolderNotificationItem(
                                app = app,
                                message = unreadMessages[bKey].orEmpty(),
                                count = unreadCountsByBadgeKey[bKey] ?: 1,
                            ),
                        )
                    }
                }
            }
        } else {
            emptyList()
        }

        val contactBubbles = contactBubblesBundle.contactBubbles
        val pinnedContactThreadsByKey = contactBubblesBundle.pinnedContactThreadsByKey
        val effectiveContactBubbles = if (interactionSlice.adHocContactBubble != null) {
            val adHoc = pinnedContactThreadsByKey[interactionSlice.adHocContactBubble.contactKey]
                ?: interactionSlice.adHocContactBubble
            if (contactBubbles.any { it.threadId == adHoc.threadId }) {
                contactBubbles
            } else {
                listOf(adHoc) + contactBubbles
            }
        } else {
            contactBubbles
        }
        val activeExpandedBubbleId = interactionSlice.expandedContactBubbleId?.takeIf { expandedId ->
            effectiveContactBubbles.any { it.threadId == expandedId }
        }

        val filteredRadialEntries = if (prefs.notificationsEnabled) {
            filterRadialFanNotifications(
                entries = notificationSnapshot.notifications,
                activeContactBubbles = contactBubbles,
                dismissedTimestampsByKey = interactionSlice.dismissedRadialFanNotificationTimestamps,
            )
        } else {
            emptyList()
        }
        val radialFanNotificationsByFolderId = buildRadialFanNotificationsByFolderId(
            folders = homeFolders,
            filteredEntries = filteredRadialEntries,
        )

        val isOrbNotificationsActive =
            prefs.notificationsEnabled && prefs.orbNotificationsOnSingleTap
        val orbNotifications = if (isOrbNotificationsActive) {
            buildOrbNotifications(
                entries = notificationSnapshot.notifications,
                dismissedTimestampsByKey = interactionSlice.dismissedRadialFanNotificationTimestamps,
                labeledApps = labeledApps,
            )
        } else {
            emptyList()
        }

        val hasAnyActiveNotification =
            isOrbNotificationsActive && (
                orbNotifications.isNotEmpty() ||
                    effectiveContactBubbles.any { it.hasActiveNotification() }
                )

        FolderNotificationSlice(
            activeUnread = activeUnread,
            unreadCountsByBadgeKey = unreadCountsByBadgeKey,
            unreadMessages = unreadMessages,
            homeFolders = homeFolders,
            activeAlerts = activeAlerts,
            hasContactsPermission = contactBubblesBundle.hasContactsPermission,
            deviceContacts = contactBubblesBundle.deviceContacts,
            pinnedContactThreadsByKey = pinnedContactThreadsByKey,
            effectiveContactBubbles = effectiveContactBubbles,
            activeExpandedBubbleId = activeExpandedBubbleId,
            radialFanNotificationsByFolderId = radialFanNotificationsByFolderId,
            orbNotifications = orbNotifications,
            isOrbNotificationsActive = isOrbNotificationsActive,
            hasAnyActiveNotification = hasAnyActiveNotification,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .shareIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            replay = 1,
        )

    val uiState: StateFlow<LauncherUiState> = combine(
        clockFlow,
        batteryFlow,
        weatherStateFlow,
        appCatalogSliceFlow,
        folderNotificationSliceFlow,
        sharedPreferencesFlow,
        interactionStateFlow,
        nativeSessionFlow,
        installedIconPacksFlow,
        appPackIconsFlow,
        folderPackIconsFlow,
        nextAlarmFlow,
        VeilNotificationListener.snapshotFlow,
        hasNotificationAccessFlow,
        adaptiveSystemContrastFlow,
        healthMetricsFlow,
        placePredictionsFlow,
        hasLocationPermissionFlow,
        isDefaultHomeAppFlow,
    ) { values ->
        val clock = values[0] as ClockSnapshot
        val battery = values[1] as BatterySnapshot
        val weather = values[2] as WeatherState
        val appCatalogSlice = values[3] as AppCatalogSlice
        val folderNotificationSlice = values[4] as FolderNotificationSlice
        val prefs = values[5] as LauncherPreferences
        val ui = values[6] as InteractionState
        val nativeSession = values[7] as NativeSessionSnapshot
        @Suppress("UNCHECKED_CAST")
        val installedPacks = values[8] as List<IconPackInfo>
        @Suppress("UNCHECKED_CAST")
        val appPackIcons = values[9] as Map<String, ImageBitmap>
        @Suppress("UNCHECKED_CAST")
        val folderPackIcons = values[10] as Map<String, ImageBitmap>
        val nextAlarmText = values[11] as String?
        val notificationSnapshot = values[12] as NotificationListenerSnapshot
        val hasNotificationAccess = values[13] as Boolean
        val rawAdaptive = values[14] as AdaptiveContrastState
        val healthMetrics = values[15] as HealthMetricsSnapshot
        @Suppress("UNCHECKED_CAST")
        val placePredictions = values[16] as List<PlacePredictionItem>
        val hasLocationPermission = values[17] as Boolean
        val isDefaultHomeApp = values[18] as Boolean
        val sliderPercent = rawAdaptive.brightnessPercent
        val thresholdPercent = 16
        val isPerceptualLowBrightness = sliderPercent < thresholdPercent
        val isBedtimeOrDimActive = rawAdaptive.isDimOrBedtime || notificationSnapshot.isBedtimeNotificationActive
        val adaptiveOverrideActive = isPerceptualLowBrightness || isBedtimeOrDimActive
        val adaptiveStatus = AdaptiveNightContrastStatus(
            brightnessFraction = rawAdaptive.brightnessFraction,
            brightnessPercent = sliderPercent,
            thresholdPercent = thresholdPercent,
            isLowBrightness = isPerceptualLowBrightness,
            isBedtimeOrNightActive = isBedtimeOrDimActive,
            wallpaperLuminance = rawAdaptive.wallpaperLuminance,
            isLightWallpaperRegion = rawAdaptive.wallpaperLuminance > ADAPTIVE_LIGHT_WALLPAPER_THRESHOLD,
            isNightOverrideActive = adaptiveOverrideActive,
            adaptiveNightContrastEnabled = true,
        )

        val rawMusicPlayback = if (
            nativeSession.hasBoundController &&
            MediaPlaybackRepository.isQualifyingHomeMediaSession(
                packageName = nativeSession.packageName,
                playbackStateCode = nativeSession.playbackStateCode,
                activeMediaNotificationPackages = notificationSnapshot.activeMediaNotificationPackages,
                hasValidAudioPlayback = nativeSession.hasValidAudioPlayback,
            )
        ) {
            nativeSession.toMusicPlaybackState()
        } else {
            MusicPlaybackState()
        }
        val musicPlayback = if (ui.isMediaPlayerAutoOpened && !ui.isMiniPlayerDismissed) {
            rawMusicPlayback
        } else {
            MusicPlaybackState()
        }

        val labeledApps = appCatalogSlice.labeledApps
        val activeMediaPkg = musicPlayback.activePackageName?.takeIf { it.isNotBlank() }
        val activeMediaApp = if (activeMediaPkg != null) {
            labeledApps.firstOrNull { it.packageName == activeMediaPkg && !it.isWorkProfile }
                ?: labeledApps.firstOrNull { it.packageName == activeMediaPkg }
        } else {
            null
        }
        val musicApp = activeMediaApp ?: prefs.musicAppKey?.let { appCatalogSlice.appByKey[it] }

        LauncherUiState(
            timeText = clock.timeText,
            dateText = clock.dateText,
            weekdayShortText = clock.weekdayShortText,
            weekdayFullText = clock.weekdayFullText,
            shortDateText = clock.shortDateText,
            ordinalDateText = clock.ordinalDateText,
            nextAlarmText = nextAlarmText,
            batteryPercent = battery.percent,
            isCharging = battery.isCharging,
            weatherState = weather,
            musicPlayback = musicPlayback,
            musicApp = musicApp,
            appsLoadState = if (labeledApps.isEmpty()) AppsLoadState.Loading else AppsLoadState.Ready(labeledApps),
            preferences = prefs,
            pages = prefs.pages,
            favoriteApps = appCatalogSlice.favoriteApps,
            edgePanelApps = appCatalogSlice.edgePanelApps,
            homeFolders = folderNotificationSlice.homeFolders,
            radialFanNotificationsByFolderId = folderNotificationSlice.radialFanNotificationsByFolderId,
            orbNotifications = folderNotificationSlice.orbNotifications,
            isOrbNotificationBoxOpen = ui.isOrbNotificationBoxOpen && folderNotificationSlice.isOrbNotificationsActive,
            activeAlerts = folderNotificationSlice.activeAlerts,
            unreadBadgeKeys = folderNotificationSlice.activeUnread,
            unreadCountsByBadgeKey = folderNotificationSlice.unreadCountsByBadgeKey,
            unreadMessagesByBadgeKey = folderNotificationSlice.unreadMessages,
            hasAnyActiveNotification = folderNotificationSlice.hasAnyActiveNotification,
            hasNotificationListenerAccess = hasNotificationAccess,
            isNotificationAccessPromptDismissed = ui.isNotificationAccessPromptDismissed,
            isDefaultHomeApp = isDefaultHomeApp,
            primaryButtonApp = appCatalogSlice.primaryApp,
            doubleTapButtonApp = appCatalogSlice.doubleTapApp,
            secondaryButtonApp = appCatalogSlice.secondaryApp,
            swipeLeftButtonApp = appCatalogSlice.swipeLeftApp,
            swipeDownButtonApp = appCatalogSlice.swipeDownApp,
            swipeRightButtonApp = appCatalogSlice.swipeRightApp,
            hasWorkProfile = appCatalogSlice.hasWorkProfile,
            installedIconPacks = installedPacks,
            appPackIcons = appPackIcons,
            folderPackIcons = folderPackIcons,
            adaptiveContrastStatus = adaptiveStatus,
            isDrawerOpen = ui.isDrawerOpen,
            isQuickSearchOpen = ui.isQuickSearchOpen,
            drawerSearchQuery = ui.drawerSearchQuery,
            drawerProfileFilter = ui.drawerProfileFilter,
            isSettingsOpen = ui.isSettingsOpen,
            settingsTargetGroupId = ui.settingsTargetGroupId,
            isClockSettingsOpen = ui.isClockSettingsOpen || ui.editingWidgetSettingsTarget != null,
            editingWidgetSettingsTarget = ui.editingWidgetSettingsTarget,
            editingClockWidgetSlotId = ui.editingClockWidgetSlotId,
            isPendingClockWidgetInsert = ui.pendingClockWidgetInsert != null,
            isWallpaperStyleOpen = ui.isWallpaperStyleOpen,
            pendingWallpaperDraft = ui.pendingWallpaperDraft,
            isVeilLiveWallpaperActive = ui.isVeilLiveWallpaperActive,
            isWallpaperBusy = ui.isWallpaperBusy,
            isEdgePanelOpen = ui.isEdgePanelOpen,
            editingWidgetKey = ui.editingWidgetKey,
            reorderingFolderId = ui.reorderingFolderId,
            actionButtonMoveRequestTick = ui.actionButtonMoveRequestTick,
            spotifyOrbMoveRequestTick = ui.spotifyOrbMoveRequestTick,
            shadeStage = ui.shadeStage,
            hasContactsPermission = folderNotificationSlice.hasContactsPermission,
            deviceContacts = folderNotificationSlice.deviceContacts,
            contactBubbles = folderNotificationSlice.effectiveContactBubbles,
            pinnedContactThreadsByKey = folderNotificationSlice.pinnedContactThreadsByKey,
            expandedContactBubbleId = folderNotificationSlice.activeExpandedBubbleId,
            bubbleReplyAttachments = ui.bubbleReplyAttachments,
            healthMetrics = healthMetrics,
            placePredictions = placePredictions,
            hasLocationPermission = hasLocationPermission,
            bedtimeSpotifySlots = com.example.model.BedtimeSpotifyDefaults.toFixedSlots(prefs.spotifySleepPlaylists),
            isBedtimeSpotifyDismissedForSession = ui.isBedtimeSpotifyDismissedForSession,
            isBedtimeSpotifySettingsOpen = ui.isBedtimeSpotifySettingsOpen,
            statusMessage = ui.statusMessage,
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = currentClockSnapshot().let { snap ->
            LauncherUiState(
                timeText = snap.timeText,
                dateText = snap.dateText,
                weekdayShortText = snap.weekdayShortText,
                weekdayFullText = snap.weekdayFullText,
                shortDateText = snap.shortDateText,
                ordinalDateText = snap.ordinalDateText,
                nextAlarmText = null,
                isDefaultHomeApp = false,
            )
        },
    )

    init {
        ScreenInteractiveMonitor.ensureInitialized(appContext)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                appContext.registerReceiver(
                    alarmChangeReceiver,
                    IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED),
                )
            }
            nextAlarmFlow.value = readNextAlarmFormatted()
            isDefaultHomeAppFlow.value = badgeObserver.isDefaultLauncher()
            hasNotificationAccessFlow.value = VeilNotificationListener.hasNotificationAccess(appContext)
            VeilNotificationListener.ensureBoundAndSynced(appContext)
            prefsRepository.migrateLegacyMultiPageStateIfNeeded()
            migrateAndCleanupWallpaperStorage()
        }
        viewModelScope.launch {
            VeilNotificationListener.listenerConnectionTick.collect {
                val granted = withContext(Dispatchers.IO) {
                    VeilNotificationListener.hasNotificationAccess(appContext)
                }
                hasNotificationAccessFlow.value = granted
            }
        }
        viewModelScope.launch {
            installedAppsFlow.collect { apps ->
                if (apps.isNotEmpty()) {
                    prefsRepository.seedDefaultsIfNeeded(apps)
                }
                installedIconPacksFlow.value = iconPackRepository.getInstalledIconPacks()
            }
        }
        viewModelScope.launch {
            installedIconPacksFlow.value = iconPackRepository.getInstalledIconPacks()
        }
        viewModelScope.launch {
            combine(
                sharedPreferencesFlow.map { it.showSystemBars }.distinctUntilChanged(),
                interactionStateFlow.map { it.shadeStage > 0 }.distinctUntilChanged(),
            ) { showBars, shadeOpen ->
                hasLoadedPreferences = true
                showBars || shadeOpen
            }.distinctUntilChanged().collect { shouldShowStatusBar ->
                applySystemWideStatusBarPolicy(showStatusBar = shouldShowStatusBar)
            }
        }
        viewModelScope.launch {
            sharedPreferencesFlow
                .map { it.homeWallpaperSpec.updatedAtMs }
                .distinctUntilChanged()
                .collect {
                    refreshAdaptiveWallpaperLuminance()
                }
        }
        viewModelScope.launch {
            sharedPreferencesFlow
                .map { Triple(it.gameModeEnabled, it.gameModeExtraPackages, it.gameModeZenRuleId) }
                .distinctUntilChanged()
                .collect { (enabled, extraPackages, zenRuleId) ->
                    com.example.service.GameModeManager.updateSettings(
                        context = appContext,
                        enabled = enabled,
                        extraPackages = extraPackages,
                        zenRuleId = zenRuleId,
                    )
                }
        }
        viewModelScope.launch {
            var wasBedtimeActive = false
            combine(
                adaptiveSystemContrastFlow.map { it.isDimOrBedtime },
                VeilNotificationListener.snapshotFlow.map { it.isBedtimeNotificationActive },
            ) { rawDimOrBedtime, notifBedtime ->
                rawDimOrBedtime || notifBedtime
            }.distinctUntilChanged().collect { isBedtimeActive ->
                val nextDismissed = resolveBedtimeSpotifyDismissedFlag(
                    wasBedtimeActive = wasBedtimeActive,
                    isBedtimeActive = isBedtimeActive,
                    currentlyDismissed = interactionStateFlow.value.isBedtimeSpotifyDismissedForSession,
                )
                wasBedtimeActive = isBedtimeActive
                if (interactionStateFlow.value.isBedtimeSpotifyDismissedForSession != nextDismissed) {
                    interactionStateFlow.update {
                        it.copy(isBedtimeSpotifyDismissedForSession = nextDismissed)
                    }
                }
            }
        }
        viewModelScope.launch {
            var wasStrictlyPlaying = false
            combine(
                nativeSessionFlow,
                VeilNotificationListener.snapshotFlow
                    .map { it.activeMediaNotificationPackages }
                    .distinctUntilChanged(),
            ) { nativeSession, activeMediaNotificationPackages ->
                val isQualifying = nativeSession.hasBoundController &&
                    MediaPlaybackRepository.isQualifyingHomeMediaSession(
                        packageName = nativeSession.packageName,
                        playbackStateCode = nativeSession.playbackStateCode,
                        activeMediaNotificationPackages = activeMediaNotificationPackages,
                        hasValidAudioPlayback = nativeSession.hasValidAudioPlayback,
                    )
                val isAutoOpenPlaying = nativeSession.hasBoundController &&
                    MediaPlaybackRepository.isAutoOpenPlayingSession(
                        packageName = nativeSession.packageName,
                        playbackStateCode = nativeSession.playbackStateCode,
                        hasValidAudioPlayback = nativeSession.hasValidAudioPlayback,
                    )
                val currentSig = if (isQualifying) {
                    buildMediaSessionSignature(
                        packageName = nativeSession.packageName,
                        title = nativeSession.title,
                        artist = nativeSession.artist,
                    )
                } else {
                    null
                }
                Triple(isQualifying, isAutoOpenPlaying, currentSig)
            }.distinctUntilChanged().collect { (isQualifying, isAutoOpenPlaying, currentSig) ->
                val nowElapsed = SystemClock.elapsedRealtime()
                interactionStateFlow.update { ui ->
                    val resolution = resolveMiniPlayerAutoRestore(
                        isCurrentlyAutoOpened = ui.isMediaPlayerAutoOpened,
                        isCurrentlyDismissed = ui.isMiniPlayerDismissed,
                        dismissedSignature = ui.dismissedMediaSignature,
                        dismissedGraceUntilElapsedMs = ui.dismissedMediaGraceUntilElapsedMs,
                        wasStrictlyPlaying = wasStrictlyPlaying,
                        isQualifyingSession = isQualifying,
                        isStrictlyPlaying = isAutoOpenPlaying,
                        currentSignature = currentSig,
                        nowElapsedMs = nowElapsed,
                    )
                    if (resolution.isMediaPlayerAutoOpened != ui.isMediaPlayerAutoOpened ||
                        resolution.isMiniPlayerDismissed != ui.isMiniPlayerDismissed ||
                        (resolution.clearDismissedState &&
                            (ui.dismissedMediaSignature != null || ui.dismissedMediaGraceUntilElapsedMs != 0L))
                    ) {
                        ui.copy(
                            isMediaPlayerAutoOpened = resolution.isMediaPlayerAutoOpened,
                            isMiniPlayerDismissed = resolution.isMiniPlayerDismissed,
                            dismissedMediaSignature = if (resolution.clearDismissedState) null else ui.dismissedMediaSignature,
                            dismissedMediaGraceUntilElapsedMs = if (resolution.clearDismissedState) 0L else ui.dismissedMediaGraceUntilElapsedMs,
                        )
                    } else {
                        ui
                    }
                }
                wasStrictlyPlaying = isAutoOpenPlaying
            }
        }
        viewModelScope.launch {
            WeatherRepository.cachedWeatherFlow.collect { cachedRecord ->
                if (cachedRecord == null || !weatherRepository.hasLocationPermission()) return@collect
                val loaded = cachedRecord.toWeatherState()
                val ageMs = (System.currentTimeMillis() - cachedRecord.fetchedAtWallMs).coerceAtLeast(0L)
                val isFreshThisBoot = !WeatherRepository.isRecordStaleOrFromPreviousBoot(
                    record = cachedRecord,
                    maxAgeMs = WEATHER_REFRESH_INTERVAL_MS,
                    currentBootCount = WeatherRepository.readCurrentBootCount(appContext),
                )
                if (isFreshThisBoot) {
                    lastWeatherFetchElapsedMs = (SystemClock.elapsedRealtime() - ageMs).coerceAtLeast(1L)
                }
                if (weatherStateFlow.value != loaded) {
                    weatherStateFlow.value = loaded
                    syncDynamicWallpaperWithWeather(loaded)
                }
            }
        }
        refreshAdaptiveContrast()
        checkSolarWindowShuffle()
        viewModelScope.launch(Dispatchers.IO) {
            if (weatherRepository.hasLocationPermission()) {
                val cached = weatherRepository.readCachedWeather()
                if (cached != null && weatherStateFlow.value !is WeatherState.Loaded) {
                    weatherStateFlow.value = cached.toWeatherState()
                }
                if (weatherRepository.isCachedWeatherStaleOrFromPreviousBoot(WEATHER_REFRESH_INTERVAL_MS)) {
                    refreshWeather(silentIfLoaded = cached != null)
                } else if (cached != null) {
                    val ageMs = (System.currentTimeMillis() - cached.fetchedAtWallMs).coerceAtLeast(0L)
                    lastWeatherFetchElapsedMs = (SystemClock.elapsedRealtime() - ageMs).coerceAtLeast(1L)
                    syncDynamicWallpaperWithWeather(cached.toWeatherState())
                }
            }
        }
        if (contactsRepository.hasContactsPermission()) {
            refreshContacts()
        }
        refreshHealthMetrics()
        viewModelScope.launch {
            combine(
                interactionStateFlow.map { (it.isDrawerOpen || it.isQuickSearchOpen) to it.drawerSearchQuery }.distinctUntilChanged(),
                sharedPreferencesFlow.map { it.googlePlacesApiKey to it.placesUseLocationBias }.distinctUntilChanged(),
                hasLocationPermissionFlow,
            ) { (isOpen, query), (apiKey, useLocationBias), hasLocationPerm ->
                listOf(isOpen, query, apiKey, useLocationBias && hasLocationPerm)
            }.distinctUntilChanged().collectLatest { params ->
                val isOpen = params[0] as Boolean
                val query = params[1] as String
                val apiKey = params[2] as String
                val useLocationBias = params[3] as Boolean
                if (!isOpen || !PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete(query, apiKey)) {
                    placePredictionsFlow.value = emptyList()
                    return@collectLatest
                }
                delay(500L)
                placePredictionsFlow.value = placesAutocompleteRepository.fetchAutocomplete(
                    query = query,
                    apiKey = apiKey,
                    useLocationBias = useLocationBias,
                )
            }
        }
        viewModelScope.launch {
            combine(
                isLauncherForegroundFlow,
                ScreenInteractiveMonitor.isInteractive,
            ) { isForeground, isInteractive ->
                isForeground && isInteractive
            }.distinctUntilChanged().collectLatest { shouldRefresh ->
                if (!shouldRefresh) return@collectLatest
                while (true) {
                    delay(WEATHER_REFRESH_INTERVAL_MS)
                    if (weatherRepository.hasLocationPermission()) {
                        refreshWeather(silentIfLoaded = true)
                    }
                }
            }
        }
    }

    fun onLauncherForegroundChanged(isForeground: Boolean) {
        isLauncherForegroundFlow.value = isForeground
    }

    fun onTrimMemory(level: Int) {
        @Suppress("DEPRECATION")
        val shouldTrim = level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (shouldTrim) {
            WallpaperMediaManager.onTrimMemory(level)
            iconPackRepository.trimMemory()
            appsRepository.trimMemory()
            contactsRepository.trimMemory()
            mediaPlaybackRepository.trimMemory()
            if (level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
            ) {
                wallpaperLuminanceSampler.trimMemory()
            }
        }
    }

    fun refreshAdaptiveContrast() {
        viewModelScope.launch(Dispatchers.IO) {
            VeilNotificationListener.refreshActiveNotifications()
        }
        adaptiveSystemTickFlow.update { it + 1 }
        refreshAdaptiveWallpaperLuminance()
    }

    private fun refreshAdaptiveWallpaperLuminance() {
        viewModelScope.launch {
            val luma = wallpaperLuminanceSampler.refreshAndSampleTopCenterLuminance()
            adaptiveWallpaperLuminanceFlow.value = luma
            adaptiveSystemTickFlow.update { it + 1 }
        }
    }

    override fun onCleared() {
        runCatching { appContext.unregisterReceiver(alarmChangeReceiver) }
        wallpaperLuminanceSampler.release()
        WallpaperMediaManager.clearAllWallpaperCaches()
        iconPackRepository.trimMemory()
        appsRepository.trimMemory()
        contactsRepository.trimMemory()
        mediaPlaybackRepository.trimMemory()
        super.onCleared()
    }

    fun refreshNotificationListenerStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val granted = VeilNotificationListener.hasNotificationAccess(appContext)
            hasNotificationAccessFlow.value = granted
            if (granted) {
                VeilNotificationListener.ensureBoundAndSynced(appContext)
                interactionStateFlow.update {
                    if (it.isNotificationAccessPromptDismissed) {
                        it.copy(isNotificationAccessPromptDismissed = false)
                    } else {
                        it
                    }
                }
            }
            mediaPlaybackRepository.refreshSessions()
        }
    }

    fun dismissNotificationAccessPrompt() {
        interactionStateFlow.update {
            it.copy(isNotificationAccessPromptDismissed = true)
        }
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            appContext.startActivity(intent)
        }.onFailure {
            runCatching {
                appContext.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun refreshNextAlarm() {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = uiState.value.preferences
            if (prefs.wakeUpAlarmEnabled && !WakeUpAlarmScheduler.canScheduleExactAlarms(appContext)) {
                prefsRepository.setWakeUpAlarmEnabled(false)
            }
            nextAlarmFlow.value = readNextAlarmFormatted()
        }
    }

    private fun readNextAlarmFormatted(): String? {
        val nextAlarm = runCatching { alarmManager.nextAlarmClock }.getOrNull() ?: return null
        val triggerMs = nextAlarm.triggerTime
        if (triggerMs <= 0L) return null
        val is24Hour = DateFormat.is24HourFormat(appContext)
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(triggerMs))
    }

    private fun currentClockSnapshot(): ClockSnapshot {
        val now = Date()
        val locale = Locale.getDefault()
        val is24Hour = DateFormat.is24HourFormat(appContext)
        val timePattern = if (is24Hour) "HH:mm" else "h:mm"
        val timeText = SimpleDateFormat(timePattern, locale).format(now)
        val dateText = SimpleDateFormat("EEE, MMM d", locale).format(now).uppercase(locale)
        val weekdayShortText = SimpleDateFormat("EEE", locale).format(now)
        val weekdayFullText = SimpleDateFormat("EEEE", locale).format(now)
        val shortDateText = SimpleDateFormat("MMM d", locale).format(now)
        val cal = java.util.Calendar.getInstance().apply { time = now }
        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val suffix = if (day in 11..13) {
            "th"
        } else {
            when (day % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        val monthFull = SimpleDateFormat("MMMM", locale).format(now)
        val ordinalDateText = "$monthFull $day$suffix"
        return ClockSnapshot(
            timeText = timeText,
            dateText = dateText,
            weekdayShortText = weekdayShortText,
            weekdayFullText = weekdayFullText,
            shortDateText = shortDateText,
            ordinalDateText = ordinalDateText,
        )
    }

    fun loadSystemWidgetProviders(): List<SystemWidgetProviderUi> = widgetHost.loadInstalledProviders()

    fun refreshWeather(silentIfLoaded: Boolean = false) {
        if (!weatherRepository.hasLocationPermission()) {
            weatherStateFlow.value = WeatherState.NeedsPermission
            return
        }
        if (weatherRefreshJob?.isActive == true) {
            return
        }
        weatherRefreshJob = viewModelScope.launch {
            val hadLoaded = weatherStateFlow.value is WeatherState.Loaded
            if (!silentIfLoaded || !hadLoaded) {
                weatherStateFlow.value = WeatherState.Loading
            }
            val fetched = weatherRepository.fetchCurrentWeather()
            if (fetched is WeatherState.Loaded) {
                lastWeatherFetchElapsedMs = SystemClock.elapsedRealtime()
                weatherStateFlow.value = fetched
                syncDynamicWallpaperWithWeather(fetched)
            } else if (!hadLoaded) {
                weatherStateFlow.value = fetched
            }
        }
    }

    private suspend fun syncDynamicWallpaperWithWeather(loaded: WeatherState.Loaded) {
        val currentPrefs = sharedPreferencesFlow.first()
        val currentHome = currentPrefs.homeWallpaperSpec
        val currentLock = currentPrefs.lockWallpaperSpec
        val scoredHub = WallpaperBrightnessScorer.ensureCachedScores(currentPrefs.wallpaperHubState)
        val nextHub = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
            state = scoredHub,
            weatherState = loaded,
        )
        val activeMediaChanged =
            nextHub.activePhotoIndex != currentPrefs.wallpaperHubState.activePhotoIndex ||
                nextHub.activeVideoIndex != currentPrefs.wallpaperHubState.activeVideoIndex ||
                nextHub.activeVideoPath != currentPrefs.wallpaperHubState.activeVideoPath
        if (activeMediaChanged) {
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = nextHub,
                weatherState = loaded,
                currentHome = currentHome,
                currentLock = currentLock,
                prefsRepository = prefsRepository,
            )
        } else if (nextHub != currentPrefs.wallpaperHubState) {
            prefsRepository.setWallpaperSpecs(
                homeSpec = currentHome,
                lockSpec = currentLock,
                hubState = nextHub,
            )
        }
        SolarShuffleScheduler.syncSchedule(
            context = appContext,
            hubState = nextHub,
            weatherState = loaded,
        )
    }

    fun refreshWeatherIfStale() {
        if (!weatherRepository.hasLocationPermission()) return
        if (weatherRefreshJob?.isActive == true) return
        val elapsedSinceFetch = SystemClock.elapsedRealtime() - lastWeatherFetchElapsedMs
        val isStaleInMemory = lastWeatherFetchElapsedMs == 0L || elapsedSinceFetch >= WEATHER_REFRESH_INTERVAL_MS
        val isStaleInCache = weatherRepository.isCachedWeatherStaleOrFromPreviousBoot(WEATHER_REFRESH_INTERVAL_MS)
        if (isStaleInMemory || isStaleInCache) {
            refreshWeather(silentIfLoaded = true)
        }
    }

    fun openWeatherApp() {
        val categoryOpened = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_WEATHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (categoryOpened) return

        val apps = installedAppsFlow.value
        val personalFirst = apps.sortedBy { it.isWorkProfile }
        val knownMatch = KNOWN_WEATHER_PACKAGES.firstNotNullOfOrNull { pkg ->
            personalFirst.firstOrNull { it.packageName == pkg }
        }
        val weatherApp = knownMatch
            ?: personalFirst.firstOrNull {
                val lowerLabel = it.label.trim().lowercase(Locale.ROOT)
                lowerLabel == "weather" || lowerLabel == "pixel weather"
            }
            ?: personalFirst.firstOrNull {
                it.label.contains("weather", ignoreCase = true)
            }
            ?: personalFirst.firstOrNull {
                it.packageName.contains("weather", ignoreCase = true)
            }

        if (weatherApp != null && appsRepository.launchApp(weatherApp)) {
            return
        }

        val webOpened = runCatching {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=weather"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!webOpened) {
            interactionStateFlow.update {
                it.copy(statusMessage = appContext.getString(R.string.error_open_weather_app))
            }
        }
    }

    fun refreshLocationPermission() {
        val granted = placesAutocompleteRepository.hasLocationPermission()
        hasLocationPermissionFlow.value = granted
        if (granted && weatherStateFlow.value is WeatherState.NeedsPermission) {
            refreshWeather()
        } else if (!granted && weatherStateFlow.value !is WeatherState.NeedsPermission) {
            weatherStateFlow.value = WeatherState.NeedsPermission
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        val effectiveGranted = placesAutocompleteRepository.hasLocationPermission() || granted
        hasLocationPermissionFlow.value = effectiveGranted
        if (effectiveGranted) {
            refreshWeather()
        } else {
            weatherStateFlow.value = WeatherState.NeedsPermission
        }
    }

    fun launchApp(app: AppItem) {
        val launched = appsRepository.launchApp(app)
        if (!launched) {
            interactionStateFlow.update {
                it.copy(statusMessage = appContext.getString(R.string.error_launch_app, app.label))
            }
        } else {
            interactionStateFlow.update {
                it.copy(
                    isDrawerOpen = false,
                    isQuickSearchOpen = false,
                )
            }
        }
    }

    fun openMusicApp() {
        val current = uiState.value
        val targetApp = current.musicApp
        if (targetApp != null) {
            launchApp(targetApp)
            return
        }
        val activePkg = current.musicPlayback.activePackageName?.takeIf { it.isNotBlank() } ?: return
        val launchIntent = runCatching {
            appContext.packageManager.getLaunchIntentForPackage(activePkg)
        }.getOrNull() ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(launchIntent) }
    }

    fun mediaPlayPause() = togglePlayPause()

    fun mediaRewind15() {
        val targetPkg = uiState.value.musicPlayback.activePackageName
        mediaPlaybackRepository.rewind15s(targetPkg)
    }

    fun mediaFastForward15() {
        val targetPkg = uiState.value.musicPlayback.activePackageName
        mediaPlaybackRepository.fastForward15s(targetPkg)
    }

    fun mediaSeekTo(positionMs: Long) {
        val targetPkg = uiState.value.musicPlayback.activePackageName
        mediaPlaybackRepository.seekTo(targetPkg, positionMs)
    }

    fun togglePlayPause() {
        val targetPkg = uiState.value.musicPlayback.activePackageName
        mediaPlaybackRepository.togglePlayPause(targetPkg)
    }

    fun dismissHomeMediaCard() {
        val snap = nativeSessionFlow.value
        val currentPlayback = uiState.value.musicPlayback
        val pkg = snap.packageName?.takeIf { it.isNotBlank() }
            ?: currentPlayback.activePackageName?.takeIf { it.isNotBlank() }
            ?: return
        val title = snap.title ?: currentPlayback.mediaTitle
        val artist = snap.artist ?: currentPlayback.mediaArtist
        val sig = buildMediaSessionSignature(pkg, title, artist)
        interactionStateFlow.update {
            it.copy(
                isMediaPlayerAutoOpened = false,
                isMiniPlayerDismissed = true,
                dismissedMediaSignature = sig,
                dismissedMediaGraceUntilElapsedMs = 0L,
            )
        }
    }

    fun stopAndCloseHomeMediaCard() {
        val snap = nativeSessionFlow.value
        val currentPlayback = uiState.value.musicPlayback
        val pkg = snap.packageName?.takeIf { it.isNotBlank() }
            ?: currentPlayback.activePackageName?.takeIf { it.isNotBlank() }
        val title = snap.title ?: currentPlayback.mediaTitle
        val artist = snap.artist ?: currentPlayback.mediaArtist
        val sig = buildMediaSessionSignature(pkg, title, artist)
        interactionStateFlow.update {
            it.copy(
                isMediaPlayerAutoOpened = false,
                isMiniPlayerDismissed = true,
                dismissedMediaSignature = sig,
                dismissedMediaGraceUntilElapsedMs = SystemClock.elapsedRealtime() + 1_500L,
            )
        }
        mediaPlaybackRepository.stopAndCloseSession(pkg)
    }

    fun onLauncherResumed() {
        viewModelScope.launch(Dispatchers.IO) {
            isDefaultHomeAppFlow.value = badgeObserver.isDefaultLauncher()
        }
        mediaPlaybackRepository.refreshSessions()
        val snap = nativeSessionFlow.value
        val isAutoOpenPlaying = snap.hasBoundController &&
            MediaPlaybackRepository.isAutoOpenPlayingSession(
                packageName = snap.packageName,
                playbackStateCode = snap.playbackStateCode,
                hasValidAudioPlayback = snap.hasValidAudioPlayback,
            )
        val currentSig = if (isAutoOpenPlaying) {
            buildMediaSessionSignature(
                packageName = snap.packageName,
                title = snap.title,
                artist = snap.artist,
            )
        } else {
            null
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        interactionStateFlow.update { ui ->
            val shouldOpen = shouldRestoreMiniPlayerOnResume(
                isCurrentlyAutoOpened = ui.isMediaPlayerAutoOpened,
                isCurrentlyDismissed = ui.isMiniPlayerDismissed,
                dismissedSignature = ui.dismissedMediaSignature,
                dismissedGraceUntilElapsedMs = ui.dismissedMediaGraceUntilElapsedMs,
                isStrictlyPlaying = isAutoOpenPlaying,
                currentSignature = currentSig,
                nowElapsedMs = nowElapsed,
            )
            if (shouldOpen) {
                ui.copy(
                    isMediaPlayerAutoOpened = true,
                    isMiniPlayerDismissed = false,
                    dismissedMediaSignature = null,
                    dismissedMediaGraceUntilElapsedMs = 0L,
                )
            } else {
                ui
            }
        }
        refreshHealthMetricsIfStale()
    }

    private fun resolveOrbActionItem(
        key: String?,
        appByKey: Map<String, AppItem>,
    ): AppItem? {
        if (key.isNullOrBlank()) return null
        if (VeilOrbSpecialActions.isQuickSearchKey(key)) {
            return VeilOrbSpecialActions.quickSearchAppItem(
                label = appContext.getString(R.string.orb_action_quick_search),
            )
        }
        return appByKey[key]
    }

    private fun launchButtonAppOrOpenSettings(app: AppItem?) {
        if (app == null) {
            interactionStateFlow.update {
                it.copy(
                    isSettingsOpen = true,
                    settingsTargetGroupId = com.example.ui.screens.SettingsGroupId.ACTION_BUTTON,
                    isQuickSearchOpen = false,
                    statusMessage = appContext.getString(R.string.dual_button_unassigned_hint),
                )
            }
        } else if (VeilOrbSpecialActions.isQuickSearchKey(app.componentKey)) {
            openQuickSearchOverlay()
        } else {
            launchApp(app)
        }
    }

    fun launchPrimaryOrOpenSettings() {
        val currentState = uiState.value
        val shouldToggleClose = currentState.isOrbNotificationBoxOpen
        val shouldOpenNotifications =
            currentState.preferences.notificationsEnabled &&
                currentState.preferences.orbNotificationsOnSingleTap &&
                currentState.hasAnyActiveNotification
        if (shouldToggleClose || shouldOpenNotifications) {
            openOrbNotificationBox()
        } else {
            launchButtonAppOrOpenSettings(currentState.primaryButtonApp)
        }
    }

    fun launchDoubleTapOrOpenSettings() = launchButtonAppOrOpenSettings(uiState.value.doubleTapButtonApp)

    fun launchSecondaryOrOpenSettings() = launchButtonAppOrOpenSettings(uiState.value.secondaryButtonApp)

    fun launchButtonSwipeLeftOrOpenSettings() = launchButtonAppOrOpenSettings(uiState.value.swipeLeftButtonApp)

    fun launchButtonSwipeDownOrOpenSettings() = launchButtonAppOrOpenSettings(uiState.value.swipeDownButtonApp)

    fun launchButtonSwipeRightOrOpenSettings() = launchButtonAppOrOpenSettings(uiState.value.swipeRightButtonApp)

    fun openAppInfo(app: AppItem) {
        appsRepository.openAppInfo(app)
    }

    fun uninstallApp(app: AppItem) {
        val launched = appsRepository.uninstallApp(app)
        if (!launched) {
            interactionStateFlow.update {
                it.copy(statusMessage = appContext.getString(R.string.error_uninstall_app, app.label))
            }
        }
    }

    fun onHomeSwipeDown() {
        val currentStage = interactionStateFlow.value.shadeStage
        val now = System.currentTimeMillis()
        val isSecondQuickSwipe = (now - lastSystemShadeExpandMs) in 120L..4_500L

        if (currentStage == 1) {
            if (tryExpandSystemStatusBar(expandSettings = true)) {
                lastSystemShadeExpandMs = now
                interactionStateFlow.update { it.copy(shadeStage = 0) }
            } else {
                interactionStateFlow.update { it.copy(shadeStage = 2) }
            }
            return
        }

        if (currentStage == 2) {
            tryExpandSystemStatusBar(expandSettings = true)
            return
        }

        val expandSettings = isSecondQuickSwipe
        if (tryExpandSystemStatusBar(expandSettings = expandSettings)) {
            lastSystemShadeExpandMs = if (expandSettings) 0L else now
            interactionStateFlow.update { it.copy(isEdgePanelOpen = false) }
        } else {
            interactionStateFlow.update {
                it.copy(shadeStage = 1, isEdgePanelOpen = false, editingWidgetKey = null)
            }
        }
    }

    fun openQuickSettingsPanel() {
        if (tryExpandSystemStatusBar(expandSettings = true)) {
            interactionStateFlow.update {
                it.copy(isEdgePanelOpen = false, editingWidgetKey = null)
            }
        } else {
            interactionStateFlow.update {
                it.copy(shadeStage = 2, isEdgePanelOpen = false, editingWidgetKey = null)
            }
        }
    }

    fun collapseShadeStep() {
        interactionStateFlow.update {
            when (it.shadeStage) {
                2 -> it.copy(shadeStage = 1)
                else -> it.copy(shadeStage = 0)
            }
        }
    }

    fun closeShade() {
        interactionStateFlow.update { it.copy(shadeStage = 0) }
    }

    @SuppressLint("WrongConstant")
    private fun tryExpandSystemStatusBar(expandSettings: Boolean): Boolean {
        return runCatching {
            val service = appContext.getSystemService("statusbar") ?: return@runCatching false
            val clazz = Class.forName("android.app.StatusBarManager")
            val methodName = if (expandSettings) "expandSettingsPanel" else "expandNotificationsPanel"
            val method = runCatching { clazz.getMethod(methodName) }.getOrNull()
                ?: if (expandSettings) {
                    runCatching { clazz.getMethod("expandSettingsPanel", String::class.java) }.getOrNull()
                } else {
                    null
                }
                ?: return@runCatching false
            if (method.parameterCount == 1) {
                method.invoke(service, null as String?)
            } else {
                method.invoke(service)
            }
            true
        }.getOrDefault(false)
    }

    fun toggleFolder(folderId: String) {
        interactionStateFlow.update { state ->
            val updated = if (folderId in state.expandedFolderIds) {
                emptySet()
            } else {
                setOf(folderId)
            }
            state.copy(
                expandedFolderIds = updated,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                reorderingFolderId = null,
            )
        }
    }

    fun reorderFolders(orderedFolderIds: List<String>) {
        viewModelScope.launch {
            prefsRepository.reorderFolders(orderedFolderIds)
        }
    }

    fun startReorderFolderApps(folderId: String) {
        interactionStateFlow.update {
            it.copy(
                expandedFolderIds = setOf(folderId),
                reorderingFolderId = folderId,
                editingWidgetKey = null,
            )
        }
    }

    fun stopReorderFolderApps() {
        interactionStateFlow.update { it.copy(reorderingFolderId = null) }
    }

    fun reorderFolderApps(folderId: String, orderedAppKeys: List<String>) {
        viewModelScope.launch {
            prefsRepository.reorderFolderApps(folderId, orderedAppKeys)
        }
    }

    fun openDrawer() {
        placePredictionsFlow.value = emptyList()
        interactionStateFlow.update {
            it.copy(
                isDrawerOpen = true,
                isQuickSearchOpen = false,
                drawerSearchQuery = "",
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isWallpaperStyleOpen = false,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                reorderingFolderId = null,
                shadeStage = 0,
            )
        }
    }

    fun closeDrawer() {
        interactionStateFlow.update {
            it.copy(isDrawerOpen = false)
        }
    }

    fun clearDrawerSearchAfterClose() {
        val current = interactionStateFlow.value
        if (!current.isDrawerOpen && !current.isQuickSearchOpen) {
            placePredictionsFlow.value = emptyList()
            if (current.drawerSearchQuery.isNotEmpty()) {
                interactionStateFlow.update {
                    if (!it.isDrawerOpen && !it.isQuickSearchOpen) {
                        it.copy(drawerSearchQuery = "")
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun openQuickSearchOverlay() {
        placePredictionsFlow.value = emptyList()
        interactionStateFlow.update {
            it.copy(
                isQuickSearchOpen = true,
                isDrawerOpen = false,
                drawerSearchQuery = "",
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isWallpaperStyleOpen = false,
                isEdgePanelOpen = false,
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
                shadeStage = 0,
            )
        }
    }

    fun closeQuickSearchOverlay() {
        interactionStateFlow.update {
            it.copy(isQuickSearchOpen = false)
        }
    }

    fun openEdgePanel() {
        interactionStateFlow.update {
            it.copy(
                isEdgePanelOpen = true,
                isDrawerOpen = false,
                isQuickSearchOpen = false,
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isWallpaperStyleOpen = false,
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
                shadeStage = 0,
            )
        }
    }

    fun closeEdgePanel() {
        interactionStateFlow.update { it.copy(isEdgePanelOpen = false) }
    }

    fun goToHomeScreen() {
        interactionStateFlow.update {
            it.copy(
                isDrawerOpen = false,
                isQuickSearchOpen = false,
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isWallpaperStyleOpen = false,
                pendingWallpaperDraft = null,
                isEdgePanelOpen = false,
                isBedtimeSpotifySettingsOpen = false,
                expandedContactBubbleId = null,
                adHocContactBubble = null,
                isOrbNotificationBoxOpen = false,
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
                shadeStage = 0,
            )
        }
    }

    fun collapseAllFolders() {
        interactionStateFlow.update {
            it.copy(
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
            )
        }
    }

    fun enterWidgetEditMode(widgetKey: String) {
        interactionStateFlow.update {
            it.copy(editingWidgetKey = widgetKey)
        }
    }

    fun exitWidgetEditMode() {
        interactionStateFlow.update {
            it.copy(editingWidgetKey = null)
        }
    }

    fun updateDrawerSearchQuery(query: String) {
        if (!PlacesAutocompleteRepository.shouldQueryPlacesAutocomplete(
                query = query,
                apiKey = uiState.value.preferences.googlePlacesApiKey,
            )
        ) {
            placePredictionsFlow.value = emptyList()
        }
        interactionStateFlow.update { it.copy(drawerSearchQuery = query) }
    }

    fun updateDrawerProfileFilter(filter: DrawerProfileFilter) {
        interactionStateFlow.update { it.copy(drawerProfileFilter = filter) }
    }

    fun openSettings(targetGroupId: String? = null) {
        interactionStateFlow.update {
            it.copy(
                isSettingsOpen = true,
                settingsTargetGroupId = targetGroupId,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isWallpaperStyleOpen = false,
                isDrawerOpen = false,
                isQuickSearchOpen = false,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                reorderingFolderId = null,
            )
        }
    }

    fun closeSettings() {
        interactionStateFlow.update {
            it.copy(
                isSettingsOpen = false,
            )
        }
    }

    fun clearSettingsTransientStateAfterClose() {
        interactionStateFlow.update {
            if (!it.isSettingsOpen && it.settingsTargetGroupId != null) {
                it.copy(settingsTargetGroupId = null)
            } else {
                it
            }
        }
    }

    fun openWidgetSettings(target: WidgetSettingsTarget) {
        interactionStateFlow.update {
            it.copy(
                editingWidgetSettingsTarget = target,
                isClockSettingsOpen = true,
                editingClockWidgetSlotId = (target as? WidgetSettingsTarget.HeaderWidget)?.slotId,
                pendingClockWidgetInsert = null,
                editingWidgetKey = null,
            )
        }
    }

    fun closeWidgetSettings() {
        interactionStateFlow.update {
            it.copy(
                editingWidgetSettingsTarget = null,
                isClockSettingsOpen = false,
                editingClockWidgetSlotId = null,
                pendingClockWidgetInsert = null,
            )
        }
    }

    fun openClockSettings(slotId: String? = null) {
        val target = if (slotId != null) {
            WidgetSettingsTarget.HeaderWidget(slotId = slotId)
        } else {
            WidgetSettingsTarget.BuiltInHeader
        }
        openWidgetSettings(target)
    }

    fun openClockSettingsForNewWidget(
        builtInId: String,
        label: String,
        offsetXdp: Float = 0f,
        offsetYdp: Float = 0f,
        targetPageId: String = activeHomePageIdFlow.value,
    ) {
        val currentPrefs = uiState.value.preferences
        val resolvedPageId = resolveTargetHomePageId(targetPageId)
        val pending = PendingClockWidgetInsert(
            builtInId = builtInId,
            label = label,
            pageId = resolvedPageId,
            offsetXdp = offsetXdp,
            offsetYdp = offsetYdp,
            snapshotClockStyleId = currentPrefs.clockStyleId,
            snapshotShowClockAlarm = currentPrefs.showClockAlarm,
            snapshotShowClockBattery = currentPrefs.showClockBattery,
            snapshotShowBuiltInWeather = currentPrefs.showBuiltInWeather,
            snapshotPrimaryFontFamily = currentPrefs.clockPrimaryFontFamily,
            snapshotSecondaryFontFamily = currentPrefs.clockSecondaryFontFamily,
            snapshotTextAlignment = currentPrefs.clockTextAlignment,
            snapshotGlassOpacity = currentPrefs.clockGlassOpacity,
        )
        interactionStateFlow.update {
            it.copy(
                isClockSettingsOpen = true,
                editingClockWidgetSlotId = null,
                pendingClockWidgetInsert = pending,
                editingWidgetKey = null,
            )
        }
    }

    fun confirmPendingClockWidgetInsert() {
        val pending = interactionStateFlow.value.pendingClockWidgetInsert ?: run {
            closeClockSettings()
            return
        }
        val selectedStyle = uiState.value.preferences.clockStyleId
        interactionStateFlow.update {
            it.copy(
                isClockSettingsOpen = false,
                editingClockWidgetSlotId = null,
                pendingClockWidgetInsert = null,
            )
        }
        addHeaderBuiltInWidget(
            builtInId = pending.builtInId,
            label = pending.label,
            offsetXdp = pending.offsetXdp,
            offsetYdp = pending.offsetYdp,
            clockStyleId = selectedStyle,
            targetPageId = pending.pageId,
        )
    }

    fun cancelPendingClockWidgetInsert() {
        val pending = interactionStateFlow.value.pendingClockWidgetInsert
        interactionStateFlow.update {
            it.copy(
                isClockSettingsOpen = false,
                editingClockWidgetSlotId = null,
                pendingClockWidgetInsert = null,
            )
        }
        if (pending != null) {
            viewModelScope.launch {
                prefsRepository.setClockSettings(
                    clockStyleId = pending.snapshotClockStyleId,
                    showAlarm = pending.snapshotShowClockAlarm,
                    showBattery = pending.snapshotShowClockBattery,
                )
                prefsRepository.setShowBuiltInWeather(pending.snapshotShowBuiltInWeather)
                prefsRepository.setClockFontFamilies(
                    primaryFont = pending.snapshotPrimaryFontFamily,
                    secondaryFont = pending.snapshotSecondaryFontFamily,
                )
                prefsRepository.setClockTextAlignment(pending.snapshotTextAlignment)
                prefsRepository.setClockGlassOpacity(pending.snapshotGlassOpacity)
            }
        }
    }

    fun closeClockSettings() {
        if (interactionStateFlow.value.pendingClockWidgetInsert != null) {
            cancelPendingClockWidgetInsert()
        } else {
            interactionStateFlow.update {
                it.copy(
                    isClockSettingsOpen = false,
                    editingClockWidgetSlotId = null,
                    pendingClockWidgetInsert = null,
                )
            }
        }
    }

    fun openWallpaperStyle() {
        refreshLiveWallpaperStatus()
        checkSolarWindowShuffle()
        viewModelScope.launch(Dispatchers.IO) {
            migrateAndCleanupWallpaperStorage()
        }
        interactionStateFlow.update {
            it.copy(
                isWallpaperStyleOpen = true,
                isSettingsOpen = false,
                isDrawerOpen = false,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                shadeStage = 0,
            )
        }
        if (weatherRepository.hasLocationPermission() && weatherStateFlow.value !is WeatherState.Loaded) {
            refreshWeather(silentIfLoaded = true)
        }
    }

    fun setGlobalFontFamily(fontFamily: String) {
        viewModelScope.launch {
            prefsRepository.setGlobalFontFamily(fontFamily)
        }
    }

    fun setGlobalFontScale(fontScale: Float) {
        viewModelScope.launch {
            prefsRepository.setGlobalFontScale(fontScale)
        }
    }

    fun setUseAmbientWidgetText(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setUseAmbientWidgetText(enabled)
        }
    }

    fun setAmbientWidgetTextOpacity(opacity: Float) {
        viewModelScope.launch {
            prefsRepository.setAmbientWidgetTextOpacity(opacity)
        }
    }

    fun setUseAmbientOrbSmoke(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setUseAmbientOrbSmoke(enabled)
        }
    }

    fun closeWallpaperStyle() {
        interactionStateFlow.update {
            it.copy(
                isWallpaperStyleOpen = false,
                pendingWallpaperDraft = null,
                isWallpaperBusy = false,
            )
        }
    }

    fun refreshLiveWallpaperStatus() {
        checkSolarWindowShuffle()
        viewModelScope.launch {
            val active = withContext(Dispatchers.Default) {
                WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
            }
            interactionStateFlow.update { it.copy(isVeilLiveWallpaperActive = active) }
        }
    }

    private fun checkSolarWindowShuffle() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val scoredHub = WallpaperBrightnessScorer.ensureCachedScores(prefs.wallpaperHubState)
            val rotated = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
                state = scoredHub,
                weatherState = weather,
            )
            val activeMediaChanged =
                rotated.activePhotoIndex != prefs.wallpaperHubState.activePhotoIndex ||
                    rotated.activeVideoIndex != prefs.wallpaperHubState.activeVideoIndex ||
                    rotated.activeVideoPath != prefs.wallpaperHubState.activeVideoPath
            if (activeMediaChanged) {
                WallpaperMediaManager.syncTrackingSlotsWithHub(
                    context = appContext,
                    hubState = rotated,
                    weatherState = weather,
                    currentHome = prefs.homeWallpaperSpec,
                    currentLock = prefs.lockWallpaperSpec,
                    prefsRepository = prefsRepository,
                )
            } else if (rotated != prefs.wallpaperHubState) {
                prefsRepository.setWallpaperHubState(rotated)
            }
            SolarShuffleScheduler.syncSchedule(
                context = appContext,
                hubState = rotated,
                weatherState = weather,
            )
        }
    }

    fun setDayNightSplitPercent(dayPercent: Int) {
        val clamped = WallpaperShuffleResolver.clampDaySplitPercent(dayPercent)
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val currentHub = prefs.wallpaperHubState
            if (currentHub.dayNightSplitPercent == clamped) return@launch
            prefsRepository.setWallpaperHubState(
                currentHub.copy(dayNightSplitPercent = clamped),
            )
        }
    }

    fun setTwilightOffsetMinutes(offsetMinutes: Int) {
        val safeOffset = com.example.model.TwilightScheduleResolver.sanitizeOffsetMinutes(offsetMinutes)
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val currentHub = prefs.wallpaperHubState
            if (currentHub.twilightOffsetMinutes == safeOffset) return@launch
            prefsRepository.setWallpaperHubState(
                currentHub.copy(twilightOffsetMinutes = safeOffset),
            )
        }
    }

    fun setPhotoShuffleTarget(target: WallpaperTarget) {
        setShuffleTargetForSource(
            sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
            target = target,
        )
    }

    fun setVideoShuffleTarget(target: WallpaperTarget) {
        setShuffleTargetForSource(
            sourceKind = WallpaperSourceKind.VIDEO,
            target = target,
        )
    }

    private fun setShuffleTargetForSource(
        sourceKind: String,
        target: WallpaperTarget,
    ) {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState.withSunTimesFromWeather(weather)
            val isPhoto = sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS
            val hasMedia = if (isPhoto) {
                currentHub.photoPoolPaths.isNotEmpty()
            } else {
                WallpaperMediaManager.resolveValidVideoPath(currentHub) != null
            }
            val updatedHub = if (isPhoto) {
                currentHub.copy(
                    photoShuffleTarget = target.name,
                    sourceKind = if (hasMedia) WallpaperSourceKind.UPLOADED_PHOTOS else currentHub.sourceKind,
                ).let { hub ->
                    if (hasMedia) hub.clearingConflictingModeFor(WallpaperSourceKind.UPLOADED_PHOTOS, target) else hub
                }
            } else {
                currentHub.copy(
                    videoShuffleTarget = target.name,
                    sourceKind = if (hasMedia) WallpaperSourceKind.VIDEO else currentHub.sourceKind,
                ).let { hub ->
                    if (hasMedia) hub.clearingConflictingModeFor(WallpaperSourceKind.VIDEO, target) else hub
                }
            }
            if (!hasMedia) {
                if (updatedHub != currentHub) {
                    prefsRepository.setWallpaperHubState(updatedHub)
                }
                return@launch
            }

            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = sourceKind,
                target = target,
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            if (!isPhoto) {
                val homeLive = withContext(Dispatchers.Default) {
                    WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
                }
                interactionStateFlow.update { it.copy(isVeilLiveWallpaperActive = homeLive) }
            }
        }
    }

    fun pickDirectMediaForSlot(
        target: WallpaperTarget,
        uri: Uri,
        onNeedLiveWallpaperActivation: () -> Unit = {},
    ) {
        if (target == WallpaperTarget.BOTH) return
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val prefs = sharedPreferencesFlow.first()
            val result = runCatching {
                WallpaperMediaManager.importDirectMediaForTarget(
                    context = appContext,
                    uri = uri,
                    target = target,
                    currentHome = prefs.homeWallpaperSpec,
                    currentLock = prefs.lockWallpaperSpec,
                    prefsRepository = prefsRepository,
                )
            }.getOrNull()
            if (result != null) {
                val updatedHub = prefsRepository.preferencesFlow.first().wallpaperHubState
                SolarShuffleScheduler.syncSchedule(appContext, updatedHub)
            }
            val active = withContext(Dispatchers.Default) {
                WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
            }
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    isVeilLiveWallpaperActive = active,
                    statusMessage = if (result != null) {
                        appContext.getString(R.string.wallpaper_status_applied)
                    } else {
                        appContext.getString(R.string.wallpaper_status_import_error)
                    },
                )
            }
            if (result?.needsLiveWallpaperActivation == true) {
                onNeedLiveWallpaperActivation()
            }
        }
    }

    fun pickPhotosForWallpaper(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val baseHub = prefs.wallpaperHubState.withSunTimesFromWeather(weather)
            val target = baseHub.resolvedPhotoShuffleTarget()
            val imported = WallpaperMediaManager.importMultiPhotoPool(appContext, uris)
            if (imported.paths.isEmpty()) {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        statusMessage = appContext.getString(R.string.wallpaper_status_import_error),
                    )
                }
                return@launch
            }
            val (initialIdx, windowInfo) = WallpaperShuffleResolver.pickInitialIndexForCurrentWindow(
                paths = imported.paths,
                brightnessScores = imported.brightnessScores,
                weatherState = weather,
                cachedSunriseMinutes = baseHub.cachedSunriseMinutes,
                cachedSunsetMinutes = baseHub.cachedSunsetMinutes,
                daySplitPercent = baseHub.dayNightSplitPercent,
            )
            val updatedHub = baseHub.copy(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                photoPoolPaths = imported.paths,
                photoPoolNames = imported.names,
                photoBrightnessScores = imported.brightnessScores,
                activePhotoIndex = initialIdx,
                isPhotoPinned = imported.paths.size <= 1,
                lastSolarWindowKey = windowInfo.windowKey,
            ).clearingConflictingModeFor(
                activeSourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                activeTarget = target,
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                target = target,
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    statusMessage = appContext.getString(R.string.wallpaper_status_applied),
                )
            }
        }
    }

    fun appendPhotosToCollection(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = WallpaperBrightnessScorer
                .ensureCachedScores(prefs.wallpaperHubState)
                .withSunTimesFromWeather(weather)
            val imported = WallpaperMediaManager.importMultiPhotoPool(appContext, uris)
            if (imported.paths.isEmpty()) {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        statusMessage = appContext.getString(R.string.wallpaper_status_import_error),
                    )
                }
                return@launch
            }
            val wasEmpty = currentHub.photoPoolPaths.isEmpty()
            val mergedPaths = currentHub.photoPoolPaths + imported.paths
            val existingNames = currentHub.photoPoolPaths.mapIndexed { idx, path ->
                currentHub.photoPoolNames.getOrNull(idx) ?: path.substringAfterLast('/')
            }
            val mergedNames = existingNames + imported.names
            val mergedScores = currentHub.photoBrightnessScores + imported.brightnessScores
            val windowInfo = TwilightScheduleResolver.resolveSolarWindowForState(
                weatherState = weather,
                cachedSunriseMinutes = currentHub.cachedSunriseMinutes,
                cachedSunsetMinutes = currentHub.cachedSunsetMinutes,
            )
            val nextSource = if (wasEmpty && currentHub.sourceKind == WallpaperSourceKind.SYSTEM) {
                WallpaperSourceKind.UPLOADED_PHOTOS
            } else {
                currentHub.sourceKind
            }
            val nextPinned = when {
                mergedPaths.size <= 1 -> true
                currentHub.photoPoolPaths.size <= 1 -> false
                else -> currentHub.isPhotoPinned
            }
            val nextActiveIndex = if (wasEmpty && mergedPaths.size > 1) {
                WallpaperShuffleResolver.pickInitialIndexForCurrentWindow(
                    paths = mergedPaths,
                    brightnessScores = mergedScores,
                    weatherState = weather,
                    cachedSunriseMinutes = currentHub.cachedSunriseMinutes,
                    cachedSunsetMinutes = currentHub.cachedSunsetMinutes,
                    daySplitPercent = currentHub.dayNightSplitPercent,
                ).first
            } else if (wasEmpty) {
                0
            } else {
                currentHub.activePhotoIndex.coerceIn(0, mergedPaths.lastIndex)
            }
            val updatedHub = currentHub.copy(
                sourceKind = nextSource,
                photoPoolPaths = mergedPaths,
                photoPoolNames = mergedNames,
                photoBrightnessScores = mergedScores,
                activePhotoIndex = nextActiveIndex,
                isPhotoPinned = nextPinned,
                lastSolarWindowKey = currentHub.lastSolarWindowKey ?: windowInfo.windowKey,
            )
            if (updatedHub.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS) {
                val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                    sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                    target = updatedHub.resolvedPhotoShuffleTarget(),
                    homeSpec = prefs.homeWallpaperSpec,
                    lockSpec = prefs.lockWallpaperSpec,
                    overrideDirect = false,
                )
                WallpaperMediaManager.syncTrackingSlotsWithHub(
                    context = appContext,
                    hubState = updatedHub,
                    weatherState = weather,
                    currentHome = homeForSync,
                    currentLock = lockForSync,
                    prefsRepository = prefsRepository,
                )
            } else {
                prefsRepository.setWallpaperHubState(updatedHub)
            }
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    statusMessage = appContext.getString(R.string.wallpaper_status_items_added, imported.paths.size),
                )
            }
        }
    }

    fun removePhotoFromCollection(index: Int) {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState
            if (index !in currentHub.photoPoolPaths.indices) return@launch
            val removedPath = currentHub.photoPoolPaths[index]
            val remainingPaths = currentHub.photoPoolPaths.filterIndexed { i, _ -> i != index }
            val existingNames = currentHub.photoPoolPaths.mapIndexed { i, path ->
                currentHub.photoPoolNames.getOrNull(i) ?: path.substringAfterLast('/')
            }
            val remainingNames = existingNames.filterIndexed { i, _ -> i != index }
            val remainingScores = currentHub.photoBrightnessScores - removedPath

            if (remainingPaths.isEmpty()) {
                val clearedHub = currentHub.copy(
                    sourceKind = if (currentHub.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS) {
                        WallpaperSourceKind.SYSTEM
                    } else {
                        currentHub.sourceKind
                    },
                    photoPoolPaths = emptyList(),
                    photoPoolNames = emptyList(),
                    photoBrightnessScores = emptyMap(),
                    activePhotoIndex = 0,
                    isPhotoPinned = false,
                )
                applyEmptyCollectionFallback(
                    prefs = prefs,
                    emptiedSourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                    removedPaths = setOf(removedPath),
                    updatedHub = clearedHub,
                )
                SolarShuffleScheduler.syncSchedule(appContext, clearedHub, weather)
                return@launch
            }

            val nextIndex = when {
                index < currentHub.activePhotoIndex -> (currentHub.activePhotoIndex - 1).coerceAtLeast(0)
                else -> currentHub.activePhotoIndex.coerceIn(0, remainingPaths.lastIndex)
            }
            val updatedHub = currentHub.copy(
                photoPoolPaths = remainingPaths,
                photoPoolNames = remainingNames,
                photoBrightnessScores = remainingScores,
                activePhotoIndex = nextIndex,
                isPhotoPinned = if (remainingPaths.size <= 1) true else currentHub.isPhotoPinned,
            )
            if (updatedHub.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS) {
                WallpaperMediaManager.syncTrackingSlotsWithHub(
                    context = appContext,
                    hubState = updatedHub,
                    weatherState = weather,
                    currentHome = prefs.homeWallpaperSpec,
                    currentLock = prefs.lockWallpaperSpec,
                    prefsRepository = prefsRepository,
                )
            } else {
                prefsRepository.setWallpaperHubState(updatedHub)
                withContext(Dispatchers.IO) {
                    WallpaperMediaManager.cleanupOrphanedFilesForState(
                        context = appContext,
                        home = prefs.homeWallpaperSpec,
                        lock = prefs.lockWallpaperSpec,
                        hubState = updatedHub,
                    )
                }
            }
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
        }
    }

    fun selectPhotoFromCollection(index: Int) {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState.withSunTimesFromWeather(weather)
            if (index !in currentHub.photoPoolPaths.indices) return@launch
            val updatedHub = currentHub.copy(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                activePhotoIndex = index,
                isPhotoPinned = true,
            ).clearingConflictingModeFor(
                activeSourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                activeTarget = currentHub.resolvedPhotoShuffleTarget(),
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                target = updatedHub.resolvedPhotoShuffleTarget(),
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
        }
    }

    fun shufflePhotoCollection() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = WallpaperBrightnessScorer.ensureCachedScores(prefs.wallpaperHubState)
            if (currentHub.photoPoolPaths.isEmpty()) return@launch
            val nextHub = WallpaperShuffleResolver.shufflePhotos(
                state = currentHub,
                weatherState = weather,
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                target = nextHub.resolvedPhotoShuffleTarget(),
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = nextHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, nextHub, weather)
        }
    }

    fun selectSavedPhotos() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = WallpaperBrightnessScorer
                .ensureCachedScores(prefs.wallpaperHubState)
                .withSunTimesFromWeather(weather)
            if (currentHub.photoPoolPaths.isEmpty()) return@launch
            val safeIdx = currentHub.activePhotoIndex.coerceIn(0, currentHub.photoPoolPaths.lastIndex)
            val switchedHub = currentHub.copy(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                activePhotoIndex = safeIdx,
            )
            val updatedHub = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
                state = switchedHub,
                weatherState = weather,
            ).clearingConflictingModeFor(
                activeSourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                activeTarget = switchedHub.resolvedPhotoShuffleTarget(),
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                target = updatedHub.resolvedPhotoShuffleTarget(),
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
        }
    }

    fun clearSavedUploadedPhotos() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState
            val removedPaths = currentHub.photoPoolPaths.toSet()
            val nextSource = if (currentHub.sourceKind == WallpaperSourceKind.UPLOADED_PHOTOS) {
                WallpaperSourceKind.SYSTEM
            } else {
                currentHub.sourceKind
            }
            val updatedHub = currentHub.copy(
                sourceKind = nextSource,
                photoPoolPaths = emptyList(),
                photoPoolNames = emptyList(),
                photoBrightnessScores = emptyMap(),
                activePhotoIndex = 0,
                isPhotoPinned = false,
            )
            applyEmptyCollectionFallback(
                prefs = prefs,
                emptiedSourceKind = WallpaperSourceKind.UPLOADED_PHOTOS,
                removedPaths = removedPaths,
                updatedHub = updatedHub,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            interactionStateFlow.update {
                it.copy(statusMessage = appContext.getString(R.string.wallpaper_status_photos_cleared))
            }
        }
    }

    fun pickVideoForWallpaper(uri: Uri) {
        pickVideosForWallpaper(listOf(uri))
    }

    fun pickVideosForWallpaper(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val baseHub = prefs.wallpaperHubState.withSunTimesFromWeather(weather)
            val target = baseHub.resolvedVideoShuffleTarget()
            val imported = WallpaperMediaManager.importMultiVideoPool(appContext, uris)
            if (imported.paths.isEmpty()) {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        statusMessage = appContext.getString(R.string.wallpaper_status_import_error),
                    )
                }
                return@launch
            }
            val (initialIdx, windowInfo) = WallpaperShuffleResolver.pickInitialIndexForCurrentWindow(
                paths = imported.paths,
                brightnessScores = imported.brightnessScores,
                weatherState = weather,
                cachedSunriseMinutes = baseHub.cachedSunriseMinutes,
                cachedSunsetMinutes = baseHub.cachedSunsetMinutes,
                daySplitPercent = baseHub.dayNightSplitPercent,
            )
            val updatedHub = baseHub.copy(
                sourceKind = WallpaperSourceKind.VIDEO,
                activeVideoPath = imported.paths[initialIdx],
                activeVideoName = imported.names.getOrNull(initialIdx),
                videoPoolPaths = imported.paths,
                videoPoolNames = imported.names,
                videoBrightnessScores = imported.brightnessScores,
                activeVideoIndex = initialIdx,
                isVideoPinned = imported.paths.size <= 1,
                lastSolarWindowKey = windowInfo.windowKey,
            ).clearingConflictingModeFor(
                activeSourceKind = WallpaperSourceKind.VIDEO,
                activeTarget = target,
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.VIDEO,
                target = target,
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            val homeLive = withContext(Dispatchers.Default) {
                WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
            }
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    isVeilLiveWallpaperActive = homeLive,
                    statusMessage = appContext.getString(R.string.wallpaper_status_applied),
                )
            }
        }
    }

    fun appendVideosToCollection(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = WallpaperBrightnessScorer
                .ensureCachedScores(prefs.wallpaperHubState)
                .withSunTimesFromWeather(weather)
            val imported = WallpaperMediaManager.importMultiVideoPool(appContext, uris)
            if (imported.paths.isEmpty()) {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        statusMessage = appContext.getString(R.string.wallpaper_status_import_error),
                    )
                }
                return@launch
            }
            val existingPaths = currentHub.effectiveVideoPaths()
            val existingNames = currentHub.effectiveVideoNames()
            val wasEmpty = existingPaths.isEmpty()
            val mergedPaths = existingPaths + imported.paths
            val mergedNames = existingNames + imported.names
            val mergedScores = currentHub.videoBrightnessScores + imported.brightnessScores
            val windowInfo = TwilightScheduleResolver.resolveSolarWindowForState(
                weatherState = weather,
                cachedSunriseMinutes = currentHub.cachedSunriseMinutes,
                cachedSunsetMinutes = currentHub.cachedSunsetMinutes,
            )
            val safeIdx = if (wasEmpty && mergedPaths.size > 1) {
                WallpaperShuffleResolver.pickInitialIndexForCurrentWindow(
                    paths = mergedPaths,
                    brightnessScores = mergedScores,
                    weatherState = weather,
                    cachedSunriseMinutes = currentHub.cachedSunriseMinutes,
                    cachedSunsetMinutes = currentHub.cachedSunsetMinutes,
                    daySplitPercent = currentHub.dayNightSplitPercent,
                ).first
            } else if (wasEmpty) {
                0
            } else {
                currentHub.activeVideoIndex.coerceIn(0, mergedPaths.lastIndex)
            }
            val nextSource = if (wasEmpty && currentHub.sourceKind == WallpaperSourceKind.SYSTEM) {
                WallpaperSourceKind.VIDEO
            } else {
                currentHub.sourceKind
            }
            val nextPinned = when {
                mergedPaths.size <= 1 -> true
                existingPaths.size <= 1 -> false
                else -> currentHub.isVideoPinned
            }
            val updatedHub = currentHub.copy(
                sourceKind = nextSource,
                videoPoolPaths = mergedPaths,
                videoPoolNames = mergedNames,
                videoBrightnessScores = mergedScores,
                activeVideoIndex = safeIdx,
                activeVideoPath = mergedPaths[safeIdx],
                activeVideoName = mergedNames.getOrNull(safeIdx),
                isVideoPinned = nextPinned,
                lastSolarWindowKey = currentHub.lastSolarWindowKey ?: windowInfo.windowKey,
            )
            if (updatedHub.sourceKind == WallpaperSourceKind.VIDEO) {
                val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                    sourceKind = WallpaperSourceKind.VIDEO,
                    target = updatedHub.resolvedVideoShuffleTarget(),
                    homeSpec = prefs.homeWallpaperSpec,
                    lockSpec = prefs.lockWallpaperSpec,
                    overrideDirect = false,
                )
                WallpaperMediaManager.syncTrackingSlotsWithHub(
                    context = appContext,
                    hubState = updatedHub,
                    weatherState = weather,
                    currentHome = homeForSync,
                    currentLock = lockForSync,
                    prefsRepository = prefsRepository,
                )
            } else {
                prefsRepository.setWallpaperHubState(updatedHub)
            }
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    statusMessage = appContext.getString(R.string.wallpaper_status_items_added, imported.paths.size),
                )
            }
        }
    }

    fun removeVideoFromCollection(index: Int) {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState
            val existingPaths = currentHub.effectiveVideoPaths()
            val existingNames = currentHub.effectiveVideoNames()
            if (index !in existingPaths.indices) return@launch
            val removedPath = existingPaths[index]
            val remainingPaths = existingPaths.filterIndexed { i, _ -> i != index }
            val remainingNames = existingNames.filterIndexed { i, _ -> i != index }
            val remainingScores = currentHub.videoBrightnessScores - removedPath

            if (remainingPaths.isEmpty()) {
                val clearedHub = currentHub.copy(
                    sourceKind = if (currentHub.sourceKind == WallpaperSourceKind.VIDEO) {
                        WallpaperSourceKind.SYSTEM
                    } else {
                        currentHub.sourceKind
                    },
                    videoPoolPaths = emptyList(),
                    videoPoolNames = emptyList(),
                    videoBrightnessScores = emptyMap(),
                    activeVideoIndex = 0,
                    activeVideoPath = null,
                    activeVideoName = null,
                    isVideoPinned = false,
                )
                applyEmptyCollectionFallback(
                    prefs = prefs,
                    emptiedSourceKind = WallpaperSourceKind.VIDEO,
                    removedPaths = setOf(removedPath),
                    updatedHub = clearedHub,
                )
                SolarShuffleScheduler.syncSchedule(appContext, clearedHub, weather)
                return@launch
            }

            val nextIndex = when {
                index < currentHub.activeVideoIndex -> (currentHub.activeVideoIndex - 1).coerceAtLeast(0)
                else -> currentHub.activeVideoIndex.coerceIn(0, remainingPaths.lastIndex)
            }
            val updatedHub = currentHub.copy(
                videoPoolPaths = remainingPaths,
                videoPoolNames = remainingNames,
                videoBrightnessScores = remainingScores,
                activeVideoIndex = nextIndex,
                activeVideoPath = remainingPaths[nextIndex],
                activeVideoName = remainingNames.getOrNull(nextIndex),
                isVideoPinned = if (remainingPaths.size <= 1) true else currentHub.isVideoPinned,
            )
            if (updatedHub.sourceKind == WallpaperSourceKind.VIDEO) {
                WallpaperMediaManager.syncTrackingSlotsWithHub(
                    context = appContext,
                    hubState = updatedHub,
                    weatherState = weather,
                    currentHome = prefs.homeWallpaperSpec,
                    currentLock = prefs.lockWallpaperSpec,
                    prefsRepository = prefsRepository,
                )
            } else {
                prefsRepository.setWallpaperHubState(updatedHub)
                withContext(Dispatchers.IO) {
                    WallpaperMediaManager.cleanupOrphanedFilesForState(
                        context = appContext,
                        home = prefs.homeWallpaperSpec,
                        lock = prefs.lockWallpaperSpec,
                        hubState = updatedHub,
                    )
                }
            }
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
        }
    }

    fun selectVideoFromCollection(index: Int) {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState.withSunTimesFromWeather(weather)
            val existingPaths = currentHub.effectiveVideoPaths()
            val existingNames = currentHub.effectiveVideoNames()
            if (index !in existingPaths.indices) return@launch
            val validPath = WallpaperMediaManager.resolveValidVideoPath(
                hubState = currentHub,
                preferredPath = existingPaths[index],
            ) ?: return@launch
            val validIdx = existingPaths.indexOf(validPath).takeIf { it >= 0 } ?: index
            val updatedHub = currentHub.copy(
                sourceKind = WallpaperSourceKind.VIDEO,
                videoPoolPaths = existingPaths,
                videoPoolNames = existingNames,
                activeVideoIndex = validIdx,
                activeVideoPath = validPath,
                activeVideoName = existingNames.getOrNull(validIdx),
                isVideoPinned = true,
            ).clearingConflictingModeFor(
                activeSourceKind = WallpaperSourceKind.VIDEO,
                activeTarget = currentHub.resolvedVideoShuffleTarget(),
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.VIDEO,
                target = updatedHub.resolvedVideoShuffleTarget(),
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
        }
    }

    fun shuffleVideoCollection() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = WallpaperBrightnessScorer.ensureCachedScores(prefs.wallpaperHubState)
            if (currentHub.effectiveVideoPaths().isEmpty()) return@launch
            val nextHub = WallpaperShuffleResolver.shuffleVideos(
                state = currentHub,
                weatherState = weather,
            )
            val validPath = WallpaperMediaManager.resolveValidVideoPath(nextHub) ?: return@launch
            val safeHub = if (nextHub.activeVideoPath != validPath) {
                val matchedIdx = nextHub.effectiveVideoPaths().indexOf(validPath)
                nextHub.copy(
                    activeVideoPath = validPath,
                    activeVideoIndex = if (matchedIdx >= 0) matchedIdx else nextHub.activeVideoIndex,
                    activeVideoName = if (matchedIdx >= 0) {
                        nextHub.effectiveVideoNames().getOrNull(matchedIdx)
                    } else {
                        nextHub.activeVideoName
                    },
                )
            } else {
                nextHub
            }
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.VIDEO,
                target = safeHub.resolvedVideoShuffleTarget(),
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = safeHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, safeHub, weather)
        }
    }

    fun selectSavedVideos() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = WallpaperBrightnessScorer
                .ensureCachedScores(prefs.wallpaperHubState)
                .withSunTimesFromWeather(weather)
            val existingPaths = currentHub.effectiveVideoPaths()
            val existingNames = currentHub.effectiveVideoNames()
            if (existingPaths.isEmpty()) return@launch
            val safeIdx = currentHub.activeVideoIndex.coerceIn(0, existingPaths.lastIndex)
            val switchedHub = currentHub.copy(
                sourceKind = WallpaperSourceKind.VIDEO,
                videoPoolPaths = existingPaths,
                videoPoolNames = existingNames,
                activeVideoIndex = safeIdx,
                activeVideoPath = existingPaths[safeIdx],
                activeVideoName = existingNames.getOrNull(safeIdx),
            )
            val rotatedHub = WallpaperShuffleResolver.rotateIfSolarWindowChanged(
                state = switchedHub,
                weatherState = weather,
            )
            val validPath = WallpaperMediaManager.resolveValidVideoPath(rotatedHub) ?: return@launch
            val matchedIdx = rotatedHub.effectiveVideoPaths().indexOf(validPath)
            val updatedHub = rotatedHub.copy(
                activeVideoPath = validPath,
                activeVideoIndex = if (matchedIdx >= 0) matchedIdx else rotatedHub.activeVideoIndex,
                activeVideoName = if (matchedIdx >= 0) {
                    rotatedHub.effectiveVideoNames().getOrNull(matchedIdx)
                } else {
                    rotatedHub.activeVideoName
                },
            ).clearingConflictingModeFor(
                activeSourceKind = WallpaperSourceKind.VIDEO,
                activeTarget = rotatedHub.resolvedVideoShuffleTarget(),
            )
            val (homeForSync, lockForSync) = applyTargetTrackingForSource(
                sourceKind = WallpaperSourceKind.VIDEO,
                target = updatedHub.resolvedVideoShuffleTarget(),
                homeSpec = prefs.homeWallpaperSpec,
                lockSpec = prefs.lockWallpaperSpec,
                overrideDirect = true,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weather,
                currentHome = homeForSync,
                currentLock = lockForSync,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
        }
    }

    fun clearSavedUploadedVideos() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val currentHub = prefs.wallpaperHubState
            val removedPaths = currentHub.effectiveVideoPaths().toSet()
            val nextSource = if (currentHub.sourceKind == WallpaperSourceKind.VIDEO) {
                WallpaperSourceKind.SYSTEM
            } else {
                currentHub.sourceKind
            }
            val updatedHub = currentHub.copy(
                sourceKind = nextSource,
                videoPoolPaths = emptyList(),
                videoPoolNames = emptyList(),
                videoBrightnessScores = emptyMap(),
                activeVideoIndex = 0,
                activeVideoPath = null,
                activeVideoName = null,
                isVideoPinned = false,
            )
            applyEmptyCollectionFallback(
                prefs = prefs,
                emptiedSourceKind = WallpaperSourceKind.VIDEO,
                removedPaths = removedPaths,
                updatedHub = updatedHub,
            )
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub, weather)
            interactionStateFlow.update {
                it.copy(statusMessage = appContext.getString(R.string.wallpaper_status_videos_cleared))
            }
        }
    }

    private fun WallpaperSlotSpec.matchesSourceKind(sourceKind: String): Boolean = when (sourceKind) {
        WallpaperSourceKind.UPLOADED_PHOTOS -> kind == WallpaperKind.PHOTO
        WallpaperSourceKind.VIDEO -> kind == WallpaperKind.VIDEO
        else -> false
    }

    private fun WallpaperSlotSpec.isDirectOverride(): Boolean =
        !tracksHubSource && (kind == WallpaperKind.PHOTO || kind == WallpaperKind.VIDEO)

    private fun applyTargetTrackingForSource(
        sourceKind: String,
        target: WallpaperTarget,
        homeSpec: WallpaperSlotSpec,
        lockSpec: WallpaperSlotSpec,
        overrideDirect: Boolean = true,
    ): Pair<WallpaperSlotSpec, WallpaperSlotSpec> {
        fun enableIfAllowed(spec: WallpaperSlotSpec): WallpaperSlotSpec =
            if (!overrideDirect && spec.isDirectOverride()) spec else spec.copy(tracksHubSource = true)

        return when (target) {
            WallpaperTarget.HOME -> {
                val nextHome = enableIfAllowed(homeSpec)
                val nextLock = if (lockSpec.tracksHubSource && lockSpec.matchesSourceKind(sourceKind)) {
                    lockSpec.copy(tracksHubSource = false)
                } else {
                    lockSpec
                }
                nextHome to nextLock
            }
            WallpaperTarget.LOCK -> {
                val nextHome = if (homeSpec.tracksHubSource && homeSpec.matchesSourceKind(sourceKind)) {
                    homeSpec.copy(tracksHubSource = false)
                } else {
                    homeSpec
                }
                val nextLock = enableIfAllowed(lockSpec)
                nextHome to nextLock
            }
            WallpaperTarget.BOTH -> {
                enableIfAllowed(homeSpec) to enableIfAllowed(lockSpec)
            }
        }
    }

    private suspend fun applyEmptyCollectionFallback(
        prefs: LauncherPreferences,
        emptiedSourceKind: String,
        removedPaths: Set<String>,
        updatedHub: WallpaperHubState,
    ) {
        val wasActiveCollection = prefs.wallpaperHubState.sourceKind == emptiedSourceKind
        fun slotUsesEmptiedCollection(spec: WallpaperSlotSpec): Boolean {
            if (spec.mediaPath != null && spec.mediaPath in removedPaths) return true
            if (!wasActiveCollection || !spec.tracksHubSource) return false
            return spec.matchesSourceKind(emptiedSourceKind)
        }

        val fallbackSpec = WallpaperMediaManager.buildDarkGradientFallbackSpec()
        val resetHome = slotUsesEmptiedCollection(prefs.homeWallpaperSpec)
        val resetLock = slotUsesEmptiedCollection(prefs.lockWallpaperSpec)
        val nextHome = if (resetHome) fallbackSpec else prefs.homeWallpaperSpec
        val nextLock = if (resetLock) fallbackSpec else prefs.lockWallpaperSpec

        prefsRepository.setWallpaperSpecs(
            homeSpec = nextHome,
            lockSpec = nextLock,
            hubState = updatedHub,
            notifyService = true,
        )
        if (resetHome && !WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)) {
            WallpaperMediaManager.applyDarkGradientFallbackToSystem(context = appContext)
        }
        withContext(Dispatchers.IO) {
            WallpaperMediaManager.cleanupOrphanedFilesForState(
                context = appContext,
                home = nextHome,
                lock = nextLock,
                hubState = updatedHub,
            )
        }
    }

    fun advanceWallpaperShuffleNext() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val weather = weatherStateFlow.value
            val scoredHub = WallpaperBrightnessScorer.ensureCachedScores(prefs.wallpaperHubState)
            val nextHub = WallpaperShuffleResolver.advanceNext(
                state = scoredHub,
                weatherState = weather,
            )
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = nextHub,
                weatherState = weather,
                currentHome = prefs.homeWallpaperSpec,
                currentLock = prefs.lockWallpaperSpec,
                prefsRepository = prefsRepository,
            )
            SolarShuffleScheduler.syncSchedule(appContext, nextHub, weather)
        }
    }

    fun cyclePreviewWeatherMode() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val nextMode = com.example.model.DynamicPreviewWeatherMode.next(
                prefs.wallpaperHubState.previewWeatherMode,
            )
            val updatedHub = prefs.wallpaperHubState.copy(previewWeatherMode = nextMode)
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weatherStateFlow.value,
                currentHome = prefs.homeWallpaperSpec,
                currentLock = prefs.lockWallpaperSpec,
                prefsRepository = prefsRepository,
            )
        }
    }

    fun cyclePreviewLightMode() {
        viewModelScope.launch {
            val prefs = sharedPreferencesFlow.first()
            val nextMode = com.example.model.DynamicPreviewLightMode.next(
                prefs.wallpaperHubState.previewLightMode,
            )
            val updatedHub = prefs.wallpaperHubState.copy(previewLightMode = nextMode)
            WallpaperMediaManager.syncTrackingSlotsWithHub(
                context = appContext,
                hubState = updatedHub,
                weatherState = weatherStateFlow.value,
                currentHome = prefs.homeWallpaperSpec,
                currentLock = prefs.lockWallpaperSpec,
                prefsRepository = prefsRepository,
            )
        }
    }

    fun togglePendingWallpaperFitMode() {
        interactionStateFlow.update { state ->
            val draft = state.pendingWallpaperDraft ?: return@update state
            val nextFit = if (draft.fitMode == WallpaperFitMode.COVER) {
                WallpaperFitMode.CONTAIN
            } else {
                WallpaperFitMode.COVER
            }
            state.copy(
                pendingWallpaperDraft = draft.copy(
                    fitMode = nextFit,
                ),
            )
        }
    }

    private suspend fun migrateAndCleanupWallpaperStorage() {
        runCatching {
            prefsRepository.migrateRemovedBundledWallpaperUrisIfNeeded()
            val latestPrefs = prefsRepository.preferencesFlow.first()
            val draftKeep = setOfNotNull(interactionStateFlow.value.pendingWallpaperDraft?.mediaPath)
            WallpaperMediaManager.cleanupOrphanedFilesOnIo(
                context = appContext,
                home = latestPrefs.homeWallpaperSpec,
                lock = latestPrefs.lockWallpaperSpec,
                hubState = latestPrefs.wallpaperHubState,
                extraKeepPaths = draftKeep,
            )
        }
    }

    fun discardPendingWallpaperDraft() {
        val discardedPath = interactionStateFlow.value.pendingWallpaperDraft?.mediaPath
        interactionStateFlow.update { it.copy(pendingWallpaperDraft = null) }
        if (!discardedPath.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val latestPrefs = prefsRepository.preferencesFlow.first()
                    val activeDraftKeep = setOfNotNull(interactionStateFlow.value.pendingWallpaperDraft?.mediaPath)
                    WallpaperMediaManager.deleteLocalFileIfUnreferencedOnIo(
                        context = appContext,
                        rawPath = discardedPath,
                        home = latestPrefs.homeWallpaperSpec,
                        lock = latestPrefs.lockWallpaperSpec,
                        hubState = latestPrefs.wallpaperHubState,
                        extraKeepPaths = activeDraftKeep,
                    )
                }
            }
        }
    }

    fun applyPendingWallpaper(
        target: WallpaperTarget,
        onNeedLiveWallpaperActivation: () -> Unit,
    ) {
        val draft = interactionStateFlow.value.pendingWallpaperDraft ?: return
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val result = runCatching {
                WallpaperMediaManager.applyWallpaperDraft(
                    context = appContext,
                    draft = draft,
                    target = target,
                    fitMode = draft.fitMode,
                    currentHome = prefs.homeWallpaperSpec,
                    currentLock = prefs.lockWallpaperSpec,
                    prefsRepository = prefsRepository,
                )
            }.getOrNull()

            val active = withContext(Dispatchers.Default) {
                WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
            }
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    pendingWallpaperDraft = null,
                    isVeilLiveWallpaperActive = active,
                    statusMessage = if (result != null) {
                        appContext.getString(R.string.wallpaper_status_applied)
                    } else {
                        appContext.getString(R.string.wallpaper_status_import_error)
                    },
                )
            }
            if (result?.needsLiveWallpaperActivation == true) {
                onNeedLiveWallpaperActivation()
            }
        }
    }

    fun clearWallpaperSlot(target: WallpaperTarget) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            WallpaperMediaManager.clearWallpaperSlot(
                context = appContext,
                target = target,
                currentHome = prefs.homeWallpaperSpec,
                currentLock = prefs.lockWallpaperSpec,
                prefsRepository = prefsRepository,
            )
            val updatedHub = prefsRepository.preferencesFlow.first().wallpaperHubState
            SolarShuffleScheduler.syncSchedule(appContext, updatedHub)
            val active = withContext(Dispatchers.Default) {
                WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
            }
            interactionStateFlow.update {
                it.copy(
                    isWallpaperBusy = false,
                    isVeilLiveWallpaperActive = active,
                    statusMessage = appContext.getString(R.string.wallpaper_status_cleared),
                )
            }
        }
    }

    fun showStatusMessage(message: String) {
        interactionStateFlow.update { it.copy(statusMessage = message) }
    }

    fun clearStatusMessage() {
        interactionStateFlow.update { it.copy(statusMessage = null) }
    }

    fun setShowBuiltInWeather(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowBuiltInWeather(show) }
    }

    fun setClockSettings(
        clockStyleId: String,
        showAlarm: Boolean,
        showBattery: Boolean,
    ) {
        viewModelScope.launch {
            val targetSlotId = interactionStateFlow.value.editingClockWidgetSlotId
            if (targetSlotId != null) {
                prefsRepository.setHeaderWidgetClockStyle(targetSlotId, clockStyleId)
                val currentPrefs = uiState.value.preferences
                prefsRepository.setClockSettings(
                    clockStyleId = currentPrefs.clockStyleId,
                    showAlarm = showAlarm,
                    showBattery = showBattery,
                )
            } else {
                prefsRepository.setClockSettings(
                    clockStyleId = clockStyleId,
                    showAlarm = showAlarm,
                    showBattery = showBattery,
                )
            }
        }
    }

    fun setClockFontFamilies(
        primaryFont: String,
        secondaryFont: String,
    ) {
        viewModelScope.launch {
            prefsRepository.setClockFontFamilies(
                primaryFont = primaryFont,
                secondaryFont = secondaryFont,
            )
        }
    }

    fun setClockTextAlignment(alignment: String) {
        viewModelScope.launch { prefsRepository.setClockTextAlignment(alignment) }
    }

    fun setClockDarkTranslucent(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setClockDarkTranslucent(enabled) }
    }

    fun setClockWidgetColorArgb(argb: Long?) {
        viewModelScope.launch { prefsRepository.setClockWidgetColorArgb(argb) }
    }

    fun setWidgetAppearanceMode(mode: String) {
        viewModelScope.launch { prefsRepository.setWidgetAppearanceMode(mode) }
    }

    fun setClockGlassOpacity(opacity: Float) {
        viewModelScope.launch { prefsRepository.setClockGlassOpacity(opacity) }
    }

    fun setWeatherFourDayBackgroundMode(mode: String) {
        viewModelScope.launch { prefsRepository.setWeatherFourDayBackgroundMode(mode) }
    }

    fun setShowWeatherCityName(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowWeatherCityName(show) }
    }

    fun setShowWeatherTopScrim(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowWeatherTopScrim(show) }
    }

    fun setObsidianAccentColorArgb(argb: Long) {
        viewModelScope.launch { prefsRepository.setObsidianAccentColorArgb(argb) }
    }

    fun setObsidianSurfaceMode(mode: String) {
        viewModelScope.launch { prefsRepository.setObsidianSurfaceMode(mode) }
    }

    fun setObsidianCustomDarknessAlpha(alpha: Float) {
        viewModelScope.launch { prefsRepository.setObsidianCustomDarknessAlpha(alpha) }
    }

    fun setObsidianFontMode(mode: String) {
        viewModelScope.launch { prefsRepository.setObsidianFontMode(mode) }
    }

    fun setClockTimeColorMode(mode: String) {
        viewModelScope.launch { prefsRepository.setClockTimeColorMode(mode) }
    }

    fun setClockOverlapLayout(layout: String) {
        viewModelScope.launch { prefsRepository.setClockOverlapLayout(layout) }
    }

    fun updateEditingWidgetStyle(
        target: WidgetSettingsTarget,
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
        obsidianEnabledModules: List<String>? = null,
        analogForecastStyle: String? = null,
    ) {
        viewModelScope.launch {
            when (target) {
                WidgetSettingsTarget.BuiltInHeader -> {
                    val prefs = uiState.value.preferences
                    if (clockStyleId != null) {
                        prefsRepository.setClockSettings(
                            clockStyleId = clockStyleId,
                            showAlarm = true,
                            showBattery = true,
                        )
                    }
                    if (backgroundMode != null) {
                        prefsRepository.setBuiltInHeaderBackgroundMode(backgroundMode)
                    }
                    if (glassOpacity != null) {
                        prefsRepository.setClockGlassOpacity(glassOpacity)
                    }
                    if (primaryFontFamily != null || secondaryFontFamily != null) {
                        prefsRepository.setClockFontFamilies(
                            primaryFont = primaryFontFamily ?: prefs.clockPrimaryFontFamily,
                            secondaryFont = secondaryFontFamily ?: prefs.clockSecondaryFontFamily,
                        )
                    }
                    if (textAlignment != null) {
                        prefsRepository.setClockTextAlignment(textAlignment)
                    }
                    if (fontScale != null) {
                        prefsRepository.setHeaderFontScale(fontScale)
                    }
                    if (clockTimeColorMode != null) {
                        prefsRepository.setClockTimeColorMode(clockTimeColorMode)
                    }
                    if (clockOverlapLayout != null) {
                        prefsRepository.setClockOverlapLayout(clockOverlapLayout)
                    }
                    if (analogForecastStyle != null) {
                        prefsRepository.setAnalogForecastStyle(analogForecastStyle)
                    }
                }

                is WidgetSettingsTarget.BuiltInHeaderStackPage -> {
                    prefsRepository.updateBuiltInHeaderStackPageStyle(
                        pageId = target.pageId,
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
                    )
                }

                is WidgetSettingsTarget.HeaderWidget -> {
                    prefsRepository.updateHeaderWidgetStyle(
                        slotId = target.slotId,
                        pageId = target.pageId,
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
                    )
                }

                is WidgetSettingsTarget.FolderWidget -> {
                    prefsRepository.updateFolderWidgetStyle(
                        folderId = target.folderId,
                        pageId = target.pageId,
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
                    )
                }
            }
        }
    }

    fun updateHeaderObsidianModules(
        widgetId: String,
        pageId: String?,
        modules: List<ObsidianModuleType>,
    ) {
        if (modules.isEmpty()) return
        viewModelScope.launch {
            prefsRepository.updateHeaderWidgetStyle(
                slotId = widgetId,
                pageId = pageId,
                obsidianEnabledModules = modules.map { it.name },
            )
        }
    }

    fun updateBuiltInHeaderStackObsidianModules(
        pageId: String,
        modules: List<ObsidianModuleType>,
    ) {
        if (modules.isEmpty()) return
        viewModelScope.launch {
            prefsRepository.updateBuiltInHeaderStackPageStyle(
                pageId = pageId,
                obsidianEnabledModules = modules.map { it.name },
            )
        }
    }

    fun updateFolderObsidianModules(
        folderId: String,
        pageId: String?,
        modules: List<ObsidianModuleType>,
    ) {
        if (modules.isEmpty()) return
        viewModelScope.launch {
            prefsRepository.updateFolderWidgetStyle(
                folderId = folderId,
                pageId = pageId,
                obsidianEnabledModules = modules.map { it.name },
            )
        }
    }

    fun updateHeaderObsidianCalendarViewMode(
        widgetId: String,
        pageId: String?,
        viewMode: ObsidianCalendarViewMode,
    ) {
        viewModelScope.launch {
            prefsRepository.updateHeaderWidgetStyle(
                slotId = widgetId,
                pageId = pageId,
                obsidianCalendarViewMode = viewMode.name,
            )
        }
    }

    fun updateBuiltInHeaderStackObsidianCalendarViewMode(
        pageId: String,
        viewMode: ObsidianCalendarViewMode,
    ) {
        viewModelScope.launch {
            prefsRepository.updateBuiltInHeaderStackPageStyle(
                pageId = pageId,
                obsidianCalendarViewMode = viewMode.name,
            )
        }
    }

    fun updateFolderObsidianCalendarViewMode(
        folderId: String,
        pageId: String?,
        viewMode: ObsidianCalendarViewMode,
    ) {
        viewModelScope.launch {
            prefsRepository.updateFolderWidgetStyle(
                folderId = folderId,
                pageId = pageId,
                obsidianCalendarViewMode = viewMode.name,
            )
        }
    }

    fun addPage(title: String? = null) {
        viewModelScope.launch {
            if (uiState.value.preferences.pages.size >= HomePageDefaults.MAX_PAGES) return@launch
            prefsRepository.addPage(title)
        }
    }

    fun removePage(pageId: String) {
        viewModelScope.launch {
            val result = prefsRepository.removePage(pageId)
            if (!result.removed) return@launch
            result.removedAppWidgetIds.forEach { appWidgetId ->
                widgetHost.deleteAppWidgetId(appWidgetId)
            }
            if (activeHomePageIdFlow.value == pageId) {
                val remainingPages = uiState.value.preferences.pages.filterNot { it.id == pageId }
                activeHomePageIdFlow.value = HomePageDefaults.resolvedPageId(null, remainingPages)
            }
            interactionStateFlow.update { state ->
                val nextEditingKey = state.editingWidgetKey?.takeUnless { key ->
                    (key.startsWith("header_") && key.removePrefix("header_") in result.removedHeaderWidgetIds) ||
                        (key.startsWith("folder_") && key.removePrefix("folder_") in result.removedFolderIds)
                }
                state.copy(
                    expandedFolderIds = state.expandedFolderIds - result.removedFolderIds,
                    editingWidgetKey = nextEditingKey,
                )
            }
        }
    }

    fun setDefaultPage(pageId: String) {
        viewModelScope.launch {
            prefsRepository.setDefaultPage(pageId)
        }
    }

    fun reorderPages(from: Int, to: Int) {
        viewModelScope.launch {
            prefsRepository.reorderPages(from, to)
        }
    }

    fun setBuiltInHeaderStackable(stackable: Boolean) {
        viewModelScope.launch { prefsRepository.setBuiltInHeaderStackable(stackable) }
    }

    fun addPageToBuiltInHeader(slot: WidgetSlotConfig) {
        viewModelScope.launch {
            val existingPages = uiState.value.preferences.builtInHeaderStackedPages
            if (existingPages.size + 1 >= WidgetSlotConfig.MAX_HEADER_STACK_SIZE) {
                if (slot.type == WidgetSlotConfig.TYPE_APPWIDGET && slot.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(slot.appWidgetId)
                }
                showStatusMessage(appContext.getString(R.string.widget_stack_full, WidgetSlotConfig.MAX_HEADER_STACK_SIZE))
                return@launch
            }
            prefsRepository.appendPageToBuiltInHeader(slot.toRootPage())
        }
    }

    fun removePageFromBuiltInHeader(page: StackedWidgetPage) {
        viewModelScope.launch {
            if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                widgetHost.deleteAppWidgetId(page.appWidgetId)
            }
            prefsRepository.removePageFromBuiltInHeader(page.id)
        }
    }

    fun removeDisplayedBuiltInHeaderPage(currentExtraPage: StackedWidgetPage?) {
        if (currentExtraPage != null) {
            removePageFromBuiltInHeader(currentExtraPage)
        } else {
            viewModelScope.launch {
                prefsRepository.setShowBuiltInClock(false)
                prefsRepository.setShowBuiltInWeather(false)
                interactionStateFlow.update {
                    if (it.editingWidgetKey == BUILTIN_HEADER_WIDGET_KEY) it.copy(editingWidgetKey = null) else it
                }
            }
        }
    }

    fun setBuiltInHeaderTransform(
        topOffsetDp: Float,
        offsetXDp: Float,
        fontScale: Float,
        widthFraction: Float,
    ) {
        viewModelScope.launch {
            prefsRepository.setBuiltInHeaderTransform(
                topOffsetDp = topOffsetDp,
                offsetXDp = offsetXDp,
                fontScale = fontScale,
                widthFraction = widthFraction,
            )
        }
    }

    fun setMusicPlayerPosition(xDp: Float, yDp: Float) {
        viewModelScope.launch { prefsRepository.setMusicPlayerPosition(xDp, yDp) }
    }

    fun addHeaderBuiltInWidget(
        builtInId: String,
        label: String,
        offsetXdp: Float = 0f,
        offsetYdp: Float = 0f,
        clockStyleId: String? = null,
        targetPageId: String = activeHomePageIdFlow.value,
    ) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val resolvedPageId = resolveTargetHomePageId(targetPageId)
            val pageWidgetCount = prefs.headerWidgets.count {
                HomePageDefaults.resolvedPageId(it.pageId, prefs.pages) == resolvedPageId
            }
            val defaultY = if (offsetYdp > 0f) {
                offsetYdp
            } else {
                220f + pageWidgetCount * 116f
            }
            val resolvedStyleId = clockStyleId ?: if (
                builtInId == BuiltInWidgetId.CLOCK_WEATHER ||
                builtInId == BuiltInWidgetId.CLOCK
            ) {
                prefs.clockStyleId
            } else {
                null
            }
            val isAnalogClock = builtInId == BuiltInWidgetId.ANALOG_CLOCK
            val isObsidian = builtInId == BuiltInWidgetId.OBSIDIAN
            val baseSlot = WidgetSlotConfig(
                id = "w_${UUID.randomUUID()}",
                type = WidgetSlotConfig.TYPE_BUILTIN,
                pageId = resolvedPageId,
                builtInId = builtInId,
                label = label,
                minHeightDp = when {
                    isAnalogClock -> 168
                    isObsidian -> 136
                    else -> 96
                },
                clockStyleId = resolvedStyleId,
                analogClockStyle = if (isAnalogClock) com.example.model.AnalogClockStyleId.MINIMAL_DOTS else null,
                analogClockColorMode = if (isAnalogClock) com.example.model.AnalogClockColorMode.AUTO else null,
                analogClockShowSecondHand = if (isAnalogClock) false else null,
                obsidianEnabledModules = if (isObsidian) com.example.model.ObsidianWidgetDefaults.defaultModuleNames else null,
                offsetXdp = offsetXdp,
                offsetYdp = defaultY,
            )
            val defaultWidthFraction = baseSlot.defaultWidthFraction(
                fallbackClockStyleId = prefs.clockStyleId,
                fallbackOverlapLayout = prefs.clockOverlapLayout,
            )
            prefsRepository.addHeaderWidget(
                widget = baseSlot.copy(widthFraction = defaultWidthFraction),
                targetPageId = resolvedPageId,
            )
        }
    }

    fun addHeaderAppWidget(
        appWidgetId: Int,
        label: String,
        minHeightDp: Int,
        offsetXdp: Float = 0f,
        offsetYdp: Float = 0f,
        targetPageId: String = activeHomePageIdFlow.value,
    ) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val resolvedPageId = resolveTargetHomePageId(targetPageId)
            val pageWidgetCount = prefs.headerWidgets.count {
                HomePageDefaults.resolvedPageId(it.pageId, prefs.pages) == resolvedPageId
            }
            val defaultY = if (offsetYdp > 0f) {
                offsetYdp
            } else {
                220f + pageWidgetCount * 116f
            }
            prefsRepository.addHeaderWidget(
                widget = WidgetSlotConfig(
                    id = "w_${UUID.randomUUID()}",
                    type = WidgetSlotConfig.TYPE_APPWIDGET,
                    pageId = resolvedPageId,
                    appWidgetId = appWidgetId,
                    label = label,
                    minHeightDp = minHeightDp,
                    offsetXdp = offsetXdp,
                    offsetYdp = defaultY,
                ),
                targetPageId = resolvedPageId,
            )
        }
    }

    fun removeHeaderWidget(widget: WidgetSlotConfig) {
        viewModelScope.launch {
            widget.resolvedPages().forEach { page ->
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
            }
            prefsRepository.removeHeaderWidget(widget.id)
            interactionStateFlow.update {
                if (it.editingWidgetKey == "header_${widget.id}") it.copy(editingWidgetKey = null) else it
            }
        }
    }

    fun removeDisplayedHeaderWidget(widget: WidgetSlotConfig, displayedPage: StackedWidgetPage?) {
        val pages = widget.resolvedPages()
        if (pages.size > 1 && displayedPage != null) {
            removePageFromHeaderWidget(widget.id, displayedPage)
        } else {
            removeHeaderWidget(widget)
        }
    }

    fun updateHeaderWidgetLayout(
        widgetId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) {
        viewModelScope.launch {
            prefsRepository.updateHeaderWidgetLayout(
                widgetId = widgetId,
                widthFraction = widthFraction,
                customHeightDp = customHeightDp,
                offsetXdp = offsetXdp,
                offsetYdp = offsetYdp,
            )
        }
    }

    fun moveWidgetToPage(
        widgetId: String,
        targetPageId: String,
        newX: Float,
        newY: Float,
        widthFraction: Float? = null,
        customHeightDp: Int? = null,
    ) {
        viewModelScope.launch {
            prefsRepository.moveWidgetToPage(
                widgetId = widgetId,
                targetPageId = targetPageId,
                offsetXdp = newX,
                offsetYdp = newY,
                widthFraction = widthFraction,
                customHeightDp = customHeightDp,
            )
        }
    }

    fun setHeaderWidgetStackable(widgetId: String, stackable: Boolean) {
        viewModelScope.launch {
            prefsRepository.setHeaderWidgetStackable(widgetId, stackable)
        }
    }

    fun addPageToHeaderWidget(widgetId: String, slot: WidgetSlotConfig) {
        viewModelScope.launch {
            val current = uiState.value.preferences.headerWidgets.firstOrNull { it.id == widgetId }
            if (current != null && current.resolvedPages().size >= WidgetSlotConfig.MAX_HEADER_STACK_SIZE) {
                if (slot.type == WidgetSlotConfig.TYPE_APPWIDGET && slot.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(slot.appWidgetId)
                }
                showStatusMessage(appContext.getString(R.string.widget_stack_full, WidgetSlotConfig.MAX_HEADER_STACK_SIZE))
                return@launch
            }
            prefsRepository.appendPageToHeaderWidget(widgetId, slot.toRootPage())
        }
    }

    fun removePageFromHeaderWidget(widgetId: String, page: StackedWidgetPage) {
        viewModelScope.launch {
            if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                widgetHost.deleteAppWidgetId(page.appWidgetId)
            }
            prefsRepository.removePageFromHeaderWidget(widgetId, page.id)
        }
    }

    fun mergeHeaderWidgets(targetWidgetId: String, sourceWidgetId: String) {
        viewModelScope.launch {
            val headerWidgets = uiState.value.preferences.headerWidgets
            val target = headerWidgets.firstOrNull { it.id == targetWidgetId } ?: return@launch
            val source = headerWidgets.firstOrNull { it.id == sourceWidgetId } ?: return@launch
            val capacity = WidgetSlotConfig.MAX_HEADER_STACK_SIZE - target.resolvedPages().size
            if (capacity <= 0) {
                showStatusMessage(appContext.getString(R.string.widget_stack_full, WidgetSlotConfig.MAX_HEADER_STACK_SIZE))
                return@launch
            }
            val droppedPages = source.resolvedPages().drop(capacity)
            droppedPages.forEach { page ->
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
            }
            prefsRepository.mergeHeaderWidgets(targetWidgetId, sourceWidgetId)
            interactionStateFlow.update {
                it.copy(editingWidgetKey = "header_$targetWidgetId")
            }
        }
    }

    /**
     * Checks if a built-in widget ID or Android widget provider ComponentName is already present on Home
     * (in headerWidgets or builtInHeaderStackedPages).
     */
    fun hasWidgetConflictOnHome(
        builtInId: String? = null,
        providerComponent: ComponentName? = null,
    ): Boolean {
        // Permit multiple built-in clock/weather/forecast widgets on Home simultaneously.
        if (builtInId != null) return false
        if (providerComponent == null) return false
        val prefs = uiState.value.preferences
        val allHomePages = buildList {
            addAll(prefs.builtInHeaderStackedPages)
            prefs.headerWidgets.forEach { addAll(it.resolvedPages()) }
        }
        return allHomePages.any { page ->
            page.type == WidgetSlotConfig.TYPE_APPWIDGET &&
                page.appWidgetId > 0 &&
                widgetHost.getAppWidgetInfo(page.appWidgetId)?.provider == providerComponent
        }
    }

    /**
     * Removes any matching built-in widget or provider widget from the home screen header/stacks.
     */
    fun clearHomeWidgetConflicts(
        builtInId: String? = null,
        providerComponent: ComponentName? = null,
    ) {
        viewModelScope.launch {
            clearHomeWidgetConflictsInternal(builtInId, providerComponent)
        }
    }

    private suspend fun clearHomeWidgetConflictsInternal(
        builtInId: String? = null,
        providerComponent: ComponentName? = null,
    ) {
        val prefs = uiState.value.preferences

        // Remove matching pages from built-in header stack
        prefs.builtInHeaderStackedPages.forEach { page ->
            val matches = when {
                builtInId != null && page.type == WidgetSlotConfig.TYPE_BUILTIN -> page.builtInId == builtInId
                providerComponent != null && page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0 ->
                    widgetHost.getAppWidgetInfo(page.appWidgetId)?.provider == providerComponent
                else -> false
            }
            if (matches) {
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
                prefsRepository.removePageFromBuiltInHeader(page.id)
            }
        }

        // Remove matching pages/slots from headerWidgets
        prefs.headerWidgets.forEach { slot ->
            slot.resolvedPages().forEach { page ->
                val matches = when {
                    builtInId != null && page.type == WidgetSlotConfig.TYPE_BUILTIN -> page.builtInId == builtInId
                    providerComponent != null && page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0 ->
                        widgetHost.getAppWidgetInfo(page.appWidgetId)?.provider == providerComponent
                    else -> false
                }
                if (matches) {
                    if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                        widgetHost.deleteAppWidgetId(page.appWidgetId)
                    }
                    prefsRepository.removePageFromHeaderWidget(slot.id, page.id)
                }
            }
        }
    }

    /**
     * Removes any matching built-in widget or provider widget from the home screen header/stacks,
     * then sets the widget as the folder's top widget (replacing any previous top widget on that folder).
     */
    fun replaceHomeConflictsAndSetFolderWidget(
        folderId: String,
        newWidget: WidgetSlotConfig,
        builtInId: String? = newWidget.builtInId,
        providerComponent: ComponentName? = null,
    ) {
        viewModelScope.launch {
            clearHomeWidgetConflictsInternal(builtInId, providerComponent)

            // Replace folder's top widget cleanly
            val previous = uiState.value.preferences.folders.firstOrNull { it.id == folderId }?.topWidget
            previous?.resolvedPages()?.forEach { page ->
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET &&
                    page.appWidgetId > 0 && page.appWidgetId != newWidget.appWidgetId
                ) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
            }
            prefsRepository.updateFolderTopWidget(folderId, newWidget)
        }
    }

    fun setFolderTopWidget(folderId: String, newWidget: WidgetSlotConfig?) {
        viewModelScope.launch {
            val previous = uiState.value.preferences.folders.firstOrNull { it.id == folderId }?.topWidget
            val keepIds = newWidget?.resolvedPages()?.map { it.appWidgetId }?.toSet().orEmpty()
            previous?.resolvedPages()?.forEach { page ->
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET &&
                    page.appWidgetId > 0 && page.appWidgetId !in keepIds
                ) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
            }
            prefsRepository.updateFolderTopWidget(folderId, newWidget)
            if (newWidget == null) {
                interactionStateFlow.update {
                    if (it.editingWidgetKey == "folder_$folderId") it.copy(editingWidgetKey = null) else it
                }
            }
        }
    }

    fun updateFolderWidgetLayout(
        folderId: String,
        widthFraction: Float,
        customHeightDp: Int?,
        offsetXdp: Float,
        offsetYdp: Float,
    ) {
        viewModelScope.launch {
            prefsRepository.updateFolderWidgetLayout(
                folderId = folderId,
                widthFraction = widthFraction,
                customHeightDp = customHeightDp,
                offsetXdp = offsetXdp,
                offsetYdp = offsetYdp,
            )
        }
    }

    fun setFolderWidgetStackable(folderId: String, stackable: Boolean) {
        viewModelScope.launch {
            prefsRepository.setFolderWidgetStackable(folderId, stackable)
        }
    }

    fun addPageToFolderWidget(folderId: String, slot: WidgetSlotConfig) {
        viewModelScope.launch {
            val folder = uiState.value.preferences.folders.firstOrNull { it.id == folderId }
            val current = folder?.topWidget
            if (current == null) {
                prefsRepository.updateFolderTopWidget(folderId, slot.copy(isStackable = true))
                return@launch
            }
            if (current.resolvedPages().size >= WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                if (slot.type == WidgetSlotConfig.TYPE_APPWIDGET && slot.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(slot.appWidgetId)
                }
                showStatusMessage(appContext.getString(R.string.widget_stack_full, WidgetSlotConfig.MAX_FOLDER_STACK_SIZE))
                return@launch
            }
            prefsRepository.appendPageToFolderWidget(folderId, slot.toRootPage())
        }
    }

    fun removePageFromFolderWidget(folderId: String, page: StackedWidgetPage) {
        viewModelScope.launch {
            if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                widgetHost.deleteAppWidgetId(page.appWidgetId)
            }
            prefsRepository.removePageFromFolderWidget(folderId, page.id)
        }
    }

    fun setShowFolderLabels(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowFolderLabels(show) }
    }

    fun setHideDesktopFolders(hide: Boolean) {
        viewModelScope.launch { prefsRepository.setHideDesktopFolders(hide) }
    }

    fun setFolderPopupShowLabels(show: Boolean) {
        viewModelScope.launch { prefsRepository.setFolderPopupShowLabels(show) }
    }

    fun setDrawerShowAppNames(show: Boolean) {
        viewModelScope.launch { prefsRepository.setDrawerShowAppNames(show) }
    }

    fun setFolderPopupOpacity(opacity: Float) {
        viewModelScope.launch { prefsRepository.setFolderPopupOpacity(opacity) }
    }

    fun setGlobalFolderColorArgb(argb: Long?) {
        viewModelScope.launch { prefsRepository.setGlobalFolderColorArgb(argb) }
    }

    fun renameApp(componentKey: String, customLabel: String?) {
        viewModelScope.launch { prefsRepository.renameApp(componentKey, customLabel) }
    }

    fun setCustomAppIcon(componentKey: String, packPackage: String?, drawableName: String?) {
        viewModelScope.launch {
            val override = if (!packPackage.isNullOrBlank() && !drawableName.isNullOrBlank()) {
                CustomAppIconOverride(packPackage = packPackage, drawableName = drawableName)
            } else {
                null
            }
            prefsRepository.setCustomAppIcon(componentKey, override)
        }
    }

    fun setMenuIconScale(scale: Float) {
        viewModelScope.launch { prefsRepository.setMenuIconScale(scale) }
    }

    fun setIconStyle(useMonochrome: Boolean, iconPackPackage: String?) {
        viewModelScope.launch { prefsRepository.setIconStyle(useMonochrome, iconPackPackage) }
    }

    fun setFilledColorIconStyle() {
        viewModelScope.launch { prefsRepository.setFilledColorIconStyle() }
    }

    fun setVeilGlassIconStyle() {
        viewModelScope.launch { prefsRepository.setVeilGlassIconStyle() }
    }

    suspend fun loadPackDrawableNames(packPackage: String): List<String> =
        iconPackRepository.loadPackDrawableNames(packPackage)

    suspend fun loadPackDrawableBitmap(packPackage: String, drawableName: String): ImageBitmap? =
        iconPackRepository.loadBitmapForDrawable(packPackage, drawableName)

    fun setShowSystemBars(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowSystemBars(show) }
        applySystemWideStatusBarPolicy(
            showStatusBar = show || interactionStateFlow.value.shadeStage > 0,
        )
    }

    fun syncSystemWideStatusBarPolicy() {
        if (!hasLoadedPreferences) return
        val snapshot = uiState.value
        applySystemWideStatusBarPolicy(
            showStatusBar = snapshot.preferences.showSystemBars || snapshot.shadeStage > 0,
        )
    }

    private fun applySystemWideStatusBarPolicy(showStatusBar: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val hideSystemWide = !showStatusBar
            val targetBlacklist = if (hideSystemWide) STATUS_BAR_ICON_BLACKLIST else ""
            val targetPolicy = if (hideSystemWide) "immersive.status=*" else ""
            try {
                val currentBlacklist = Settings.Secure.getString(appContext.contentResolver, "icon_blacklist").orEmpty()
                if (currentBlacklist != targetBlacklist) {
                    Settings.Secure.putString(
                        appContext.contentResolver,
                        "icon_blacklist",
                        targetBlacklist,
                    )
                }
                runCatching {
                    val currentPolicy = Settings.Global.getString(appContext.contentResolver, "policy_control").orEmpty()
                    if (currentPolicy != targetPolicy) {
                        Settings.Global.putString(
                            appContext.contentResolver,
                            "policy_control",
                            targetPolicy,
                        )
                    }
                }
            } catch (_: SecurityException) {
                // WRITE_SECURE_SETTINGS not granted; in-app WindowInsetsControllerCompat still applies.
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setNotificationsEnabled(enabled)
        }
    }

    fun setAppBubbleNotificationBoxEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setAppBubbleNotificationBoxEnabled(enabled)
        }
    }

    fun setNotificationPreviewPrivacy(mode: String) {
        viewModelScope.launch { prefsRepository.setNotificationPreviewPrivacy(mode) }
    }

    fun setDynamicWeatherWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setDynamicWeatherWallpaperEnabled(enabled)
            if (enabled && weatherRepository.hasLocationPermission() && weatherStateFlow.value !is WeatherState.Loaded) {
                refreshWeather(silentIfLoaded = true)
            }
        }
    }

    fun setAutoOpenDrawerKeyboard(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAutoOpenDrawerKeyboard(enabled) }
    }

    fun clearAlertsForFolder(folderId: String) {
        val folderBadgeKeys = uiState.value.homeFolders
            .firstOrNull { it.folder.id == folderId }
            ?.apps
            ?.map { it.badgeKey() }
            ?.toSet()
            .orEmpty()
        if (folderBadgeKeys.isNotEmpty()) {
            VeilNotificationListener.dismissBatch(folderBadgeKeys)
        }
    }

    fun dismissAppAlert(badgeKey: String) {
        VeilNotificationListener.dismissForBadgeKey(badgeKey)
    }

    fun clearAllAlerts() {
        VeilNotificationListener.dismissAll()
    }

    /**
     * Clears active notifications from the Veil Orb radial fan hub with default two-way
     * synchronization so alerts are also removed from Android's system pull-down shade.
     */
    fun clearRadialFanNotifications() {
        val snapshotEntries = VeilNotificationListener.snapshotFlow.value.notifications
        val visibleItems = uiState.value.radialFanNotificationsByFolderId.values.flatten()
        VeilNotificationListener.dismissAll()
        interactionStateFlow.update { current ->
            val nextDismissed = current.dismissedRadialFanNotificationTimestamps.toMutableMap()
            snapshotEntries.forEach { entry ->
                val prev = nextDismissed[entry.sbnKey] ?: Long.MIN_VALUE
                nextDismissed[entry.sbnKey] = maxOf(prev, entry.timestampMs)
            }
            visibleItems.forEach { item ->
                val prev = nextDismissed[item.sbnKey] ?: Long.MIN_VALUE
                nextDismissed[item.sbnKey] = maxOf(prev, item.timestampMs)
            }
            current.copy(dismissedRadialFanNotificationTimestamps = nextDismissed)
        }
    }

    /**
     * Clears a targeted list of radial notification items (from swiping a row, per-app clear,
     * or the box Clear Notification(s) action) without affecting unrelated apps, and immediately
     * cancels each cleared notification key from Android's system pull-down shade as well.
     */
    fun clearRadialFanAlertItems(items: List<RadialFanNotificationItem>) {
        if (items.isEmpty()) return
        val targetKeys = items.map { it.sbnKey }.filter { it.isNotBlank() }.distinct()
        if (targetKeys.isNotEmpty()) {
            VeilNotificationListener.dismissKeysInVeilHub(
                sbnKeys = targetKeys,
                clearSystemShade = true,
            )
        }
        interactionStateFlow.update { current ->
            val nextDismissed = current.dismissedRadialFanNotificationTimestamps.toMutableMap()
            items.forEach { item ->
                val prev = nextDismissed[item.sbnKey] ?: Long.MIN_VALUE
                nextDismissed[item.sbnKey] = maxOf(prev, item.timestampMs)
            }
            current.copy(dismissedRadialFanNotificationTimestamps = nextDismissed)
        }
    }

    fun openRadialFanNotification(item: RadialFanNotificationItem) {
        val opened = VeilNotificationListener.openNotificationPendingIntent(
            context = appContext,
            sbnKey = item.sbnKey,
            fallbackPackageName = item.packageName,
            fallbackContentIntent = item.contentIntent,
        )
        if (!opened) {
            launchApp(item.app)
        }

        val matchingSnapshotEntries = VeilNotificationListener.snapshotFlow.value.notifications
            .filter { entry ->
                entry.sbnKey == item.sbnKey ||
                    entry.badgeKey == item.badgeKey ||
                    (entry.packageName == item.packageName && entry.userSerial == item.app.userSerialNumber) ||
                    (!item.groupKey.isNullOrBlank() &&
                        entry.groupKey == item.groupKey &&
                        entry.packageName == item.packageName)
            }
        val matchingVisibleItems = uiState.value.radialFanNotificationsByFolderId.values
            .flatten()
            .filter { candidate ->
                candidate.sbnKey == item.sbnKey ||
                    candidate.badgeKey == item.badgeKey ||
                    (candidate.packageName == item.packageName && candidate.app.userSerialNumber == item.app.userSerialNumber) ||
                    (!item.groupKey.isNullOrBlank() &&
                        candidate.groupKey == item.groupKey &&
                        candidate.packageName == item.packageName)
            }

        val clearedKeys = VeilNotificationListener.clearPackageAlertsInVeilHub(
            packageName = item.packageName,
            userSerial = item.app.userSerialNumber,
            groupKey = item.groupKey,
            fallbackSbnKey = item.sbnKey,
            clearSystemShade = true,
        )

        val maxObservedTs = maxOf(
            item.timestampMs,
            matchingSnapshotEntries.maxOfOrNull { it.timestampMs } ?: item.timestampMs,
            matchingVisibleItems.maxOfOrNull { it.timestampMs } ?: item.timestampMs,
        )
        interactionStateFlow.update { current ->
            val nextDismissed = current.dismissedRadialFanNotificationTimestamps.toMutableMap()
            val prevItem = nextDismissed[item.sbnKey] ?: Long.MIN_VALUE
            nextDismissed[item.sbnKey] = maxOf(prevItem, maxObservedTs)
            matchingSnapshotEntries.forEach { entry ->
                val prev = nextDismissed[entry.sbnKey] ?: Long.MIN_VALUE
                nextDismissed[entry.sbnKey] = maxOf(prev, entry.timestampMs)
            }
            matchingVisibleItems.forEach { visible ->
                val prev = nextDismissed[visible.sbnKey] ?: Long.MIN_VALUE
                nextDismissed[visible.sbnKey] = maxOf(prev, visible.timestampMs)
            }
            clearedKeys.forEach { key ->
                val prev = nextDismissed[key] ?: Long.MIN_VALUE
                nextDismissed[key] = maxOf(prev, maxObservedTs)
            }
            current.copy(dismissedRadialFanNotificationTimestamps = nextDismissed)
        }
    }

    fun openOrbNotificationBox() {
        val currentState = uiState.value
        val shouldToggleClose = interactionStateFlow.value.isOrbNotificationBoxOpen
        if (shouldToggleClose) {
            closeOrbNotificationBox()
            return
        }
        if (!currentState.preferences.notificationsEnabled ||
            !currentState.preferences.orbNotificationsOnSingleTap
        ) {
            return
        }
        VeilNotificationListener.ensureBoundAndSynced(appContext)
        interactionStateFlow.update {
            it.copy(
                isOrbNotificationBoxOpen = true,
                isDrawerOpen = false,
                isQuickSearchOpen = false,
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                editingWidgetSettingsTarget = null,
                editingClockWidgetSlotId = null,
                isWallpaperStyleOpen = false,
                isEdgePanelOpen = false,
                isBedtimeSpotifySettingsOpen = false,
                expandedContactBubbleId = null,
                adHocContactBubble = null,
                adHocContactPhoneNumber = null,
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
                shadeStage = 0,
            )
        }
    }

    fun closeOrbNotificationBox() {
        interactionStateFlow.update { current ->
            if (current.isOrbNotificationBoxOpen) {
                current.copy(isOrbNotificationBoxOpen = false)
            } else {
                current
            }
        }
    }

    fun dismissOrbNotificationItems(items: List<RadialFanNotificationItem>) {
        clearRadialFanAlertItems(items)
    }

    fun dismissAllOrbNotifications() {
        closeOrbNotificationBox()
        clearRadialFanNotifications()
    }

    /**
     * Opens a notification tapped inside the Orb Notification Box and closes the box.
     * Contact notifications are routed directly to Veil's Contact Bubble Message Box
     * in the notification orange glassy mystic-smoke style.
     */
    fun openOrbNotification(
        item: RadialFanNotificationItem,
        groupedItems: List<RadialFanNotificationItem> = listOf(item),
    ) {
        val currentState = uiState.value
        val targetKeys = buildSet {
            add(item.sbnKey)
            groupedItems.forEach { add(it.sbnKey) }
        }.filter { it.isNotBlank() }.toSet()

        // 1) Check existing active contact threads first
        val existingBubble = currentState.contactBubbles.firstOrNull { thread ->
            item.sbnKey == thread.latestSbnKey || item.sbnKey in thread.sbnKeys
        } ?: currentState.pinnedContactThreadsByKey.values.firstOrNull { thread ->
            item.sbnKey == thread.latestSbnKey || item.sbnKey in thread.sbnKeys
        } ?: currentState.contactBubbles.firstOrNull { thread ->
            thread.latestSbnKey in targetKeys || thread.sbnKeys.any { it in targetKeys }
        }
        if (existingBubble != null && existingBubble.hasActiveNotification()) {
            val matchedPhone = currentState.deviceContacts
                .firstOrNull { it.lookupKey == existingBubble.contactKey }
                ?.phoneNumbers
                ?.firstOrNull()
            interactionStateFlow.update {
                it.copy(
                    isOrbNotificationBoxOpen = false,
                    adHocContactBubble = existingBubble,
                    adHocContactPhoneNumber = matchedPhone,
                    expandedContactBubbleId = existingBubble.threadId,
                )
            }
            return
        }

        // 2) Match replyable messaging notifications against all device contacts (even if not favorites/bubbles-enabled)
        if (hasContactsPermissionFlow.value && deviceContactsFlow.value.isNotEmpty()) {
            val replyables = VeilNotificationListener.replyableMessagesFlow.value
            val normalizedConvId = item.conversationId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val candidateMsg = replyables.firstOrNull { it.sbnKey == item.sbnKey }
                ?: if (normalizedConvId != null) {
                    replyables.firstOrNull { msg ->
                        msg.packageName == item.packageName &&
                            msg.conversationId?.trim()?.lowercase() == normalizedConvId
                    }
                } else {
                    null
                }
            if (candidateMsg != null) {
                val matchedContact = ContactsRepository.matchAllowedContact(
                    contacts = deviceContactsFlow.value,
                    filterMode = ContactBubbleFilterMode.ALL,
                    selectedKeys = emptySet(),
                    senderName = candidateMsg.senderName,
                    conversationTitle = candidateMsg.conversationTitle,
                    senderPhoneHints = candidateMsg.senderPhoneHints,
                    senderUriHints = candidateMsg.senderUriHints,
                )
                if (matchedContact != null) {
                    val contactPairs = replyables.mapNotNull { msg ->
                        val msgContact = ContactsRepository.matchAllowedContact(
                            contacts = listOf(matchedContact),
                            filterMode = ContactBubbleFilterMode.ALL,
                            selectedKeys = emptySet(),
                            senderName = msg.senderName,
                            conversationTitle = msg.conversationTitle,
                            senderPhoneHints = msg.senderPhoneHints,
                            senderUriHints = msg.senderUriHints,
                        )
                        if (msgContact != null) msgContact to msg else null
                    }.ifEmpty { listOf(matchedContact to candidateMsg) }
                    val contactBubble = buildContactBubbleThread(
                        contactKey = matchedContact.lookupKey,
                        pairs = contactPairs,
                    )
                    interactionStateFlow.update {
                        it.copy(
                            isOrbNotificationBoxOpen = false,
                            adHocContactBubble = contactBubble,
                            adHocContactPhoneNumber = matchedContact.phoneNumbers.firstOrNull(),
                            expandedContactBubbleId = contactBubble.threadId,
                        )
                    }
                    return
                }
            }
        }

        // 3) Regular non-contact app notification: close box and launch notification intent / app
        closeOrbNotificationBox()
        openRadialFanNotification(item)
    }

    fun toggleFavorite(componentKey: String) {
        viewModelScope.launch { prefsRepository.toggleFavorite(componentKey) }
    }

    fun addFavoriteApp(componentKey: String, xDp: Float? = null, yDp: Float? = null) {
        viewModelScope.launch { prefsRepository.addFavoriteApp(componentKey, xDp, yDp) }
    }

    fun removeFavoriteApp(componentKey: String) {
        viewModelScope.launch { prefsRepository.removeFavoriteApp(componentKey) }
    }

    fun setFavoriteAppPosition(componentKey: String, xDp: Float, yDp: Float) {
        viewModelScope.launch { prefsRepository.setFavoriteAppPosition(componentKey, xDp, yDp) }
    }

    fun setFolderPosition(folderId: String, xDp: Float, yDp: Float) {
        viewModelScope.launch { prefsRepository.setFolderPosition(folderId, xDp, yDp) }
    }

    fun absorbFolderIntoRadialFan(folderId: String) {
        viewModelScope.launch {
            prefsRepository.absorbFolderIntoRadialFan(folderId)
            interactionStateFlow.update {
                it.copy(expandedFolderIds = it.expandedFolderIds - folderId)
            }
        }
    }

    fun moveFolderToDesktop(folderId: String) {
        viewModelScope.launch {
            prefsRepository.moveFolderToDesktop(folderId)
        }
    }

    fun saveFolder(folder: AppFolder) {
        viewModelScope.launch {
            val previous = uiState.value.preferences.folders.firstOrNull { it.id == folder.id }?.topWidget
            val keepIds = folder.topWidget?.resolvedPages()?.map { it.appWidgetId }?.toSet().orEmpty()
            previous?.resolvedPages()?.forEach { page ->
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET &&
                    page.appWidgetId > 0 && page.appWidgetId !in keepIds
                ) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
            }
            prefsRepository.upsertFolder(folder)
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            val existingWidget = uiState.value.preferences.folders.firstOrNull { it.id == folderId }?.topWidget
            existingWidget?.resolvedPages()?.forEach { page ->
                if (page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0) {
                    widgetHost.deleteAppWidgetId(page.appWidgetId)
                }
            }
            prefsRepository.deleteFolder(folderId)
            interactionStateFlow.update {
                it.copy(
                    expandedFolderIds = it.expandedFolderIds - folderId,
                    editingWidgetKey = if (it.editingWidgetKey == "folder_$folderId") null else it.editingWidgetKey,
                )
            }
        }
    }

    fun addAppToFolder(folderId: String, componentKey: String) {
        viewModelScope.launch { prefsRepository.addAppToFolder(folderId, componentKey) }
    }

    fun removeAppFromFolder(folderId: String, componentKey: String) {
        viewModelScope.launch { prefsRepository.removeAppFromFolder(folderId, componentKey) }
    }

    fun setPrimaryButtonApp(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setPrimaryButtonApp(componentKey) }
    }

    fun setDoubleTapButtonApp(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setDoubleTapButtonApp(componentKey) }
    }

    fun setSecondaryButtonApp(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setSecondaryButtonApp(componentKey) }
    }

    fun setButtonSwipeLeftApp(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setButtonSwipeLeftApp(componentKey) }
    }

    fun setButtonSwipeDownApp(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setButtonSwipeDownApp(componentKey) }
    }

    fun setButtonSwipeRightApp(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setButtonSwipeRightApp(componentKey) }
    }

    fun setActionButtonPosition(horizontalBias: Float, verticalBias: Float) {
        viewModelScope.launch {
            prefsRepository.setActionButtonPosition(horizontalBias, verticalBias)
        }
    }

    fun setActionButtonHapticEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setActionButtonHapticEnabled(enabled)
        }
    }

    fun setOrbNotificationsOnSingleTap(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setOrbNotificationsOnSingleTap(enabled)
        }
    }

    fun setMiniSearchOrbEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setMiniSearchOrbEnabled(enabled)
        }
    }

    fun setMiniSearchOrbPosition(horizontalBias: Float, verticalBias: Float) {
        viewModelScope.launch {
            prefsRepository.setMiniSearchOrbPosition(horizontalBias, verticalBias)
        }
    }

    fun setRadialTierSlideDistanceDp(distanceDp: Float) {
        viewModelScope.launch {
            prefsRepository.setRadialTierSlideDistanceDp(distanceDp)
        }
    }

    fun setRadialFanClearSystemShade(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setRadialFanClearSystemShade(enabled)
        }
    }

    fun requestMoveActionButton() {
        interactionStateFlow.update {
            it.copy(
                isSettingsOpen = false,
                settingsTargetGroupId = null,
                actionButtonMoveRequestTick = it.actionButtonMoveRequestTick + 1,
            )
        }
    }

    fun requestMoveBedtimeSpotifyOrb() {
        interactionStateFlow.update {
            it.copy(
                isSettingsOpen = false,
                isBedtimeSpotifySettingsOpen = false,
                settingsTargetGroupId = null,
                spotifyOrbMoveRequestTick = it.spotifyOrbMoveRequestTick + 1,
            )
        }
    }

    fun setEdgePanelEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setEdgePanelEnabled(enabled)
            if (!enabled) {
                interactionStateFlow.update { it.copy(isEdgePanelOpen = false) }
            }
        }
    }

    fun setEdgePanelHandleWidthDp(widthDp: Float) {
        viewModelScope.launch { prefsRepository.setEdgePanelHandleWidthDp(widthDp) }
    }

    fun setEdgePanelHandleHeightFraction(fraction: Float) {
        viewModelScope.launch { prefsRepository.setEdgePanelHandleHeightFraction(fraction) }
    }

    fun setEdgePanelHandleOffsetYFraction(fraction: Float) {
        viewModelScope.launch { prefsRepository.setEdgePanelHandleOffsetYFraction(fraction) }
    }

    fun setEdgePanelApps(keys: List<String>) {
        viewModelScope.launch { prefsRepository.setEdgePanelAppKeys(keys) }
    }

    fun setHomeDoubleTapAction(action: String) {
        viewModelScope.launch { prefsRepository.setHomeDoubleTapAction(action) }
    }

    fun setBackTapEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setBackTapEnabled(enabled)
            if (enabled) {
                com.example.service.VeilNotificationListener.ensureBoundAndSynced(appContext)
            }
        }
    }

    fun setBackTapTolerance(toleranceKey: String) {
        viewModelScope.launch { prefsRepository.setBackTapTolerance(toleranceKey) }
    }

    fun setBackTapDoubleProfile(profile: com.example.model.BackTapCalibrationProfile?) {
        viewModelScope.launch { prefsRepository.setBackTapDoubleProfile(profile) }
    }

    fun setBackTapTripleProfile(profile: com.example.model.BackTapCalibrationProfile?) {
        viewModelScope.launch { prefsRepository.setBackTapTripleProfile(profile) }
    }

    fun setBackTapDoubleAction(action: String) {
        viewModelScope.launch { prefsRepository.setBackTapDoubleAction(action) }
    }

    fun setBackTapDoubleAppPackage(packageName: String?) {
        viewModelScope.launch { prefsRepository.setBackTapDoubleAppPackage(packageName) }
    }

    fun setBackTapTripleAction(action: String) {
        viewModelScope.launch { prefsRepository.setBackTapTripleAction(action) }
    }

    fun setBackTapTripleAppPackage(packageName: String?) {
        viewModelScope.launch { prefsRepository.setBackTapTripleAppPackage(packageName) }
    }

    fun setBackTapHapticEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setBackTapHapticEnabled(enabled) }
    }

    fun handleBackTapUiAction(action: String, onRequestScreenshotAccessibility: () -> Unit) {
        if (action == com.example.model.BackTapAction.TAKE_SCREENSHOT) {
            onRequestScreenshotAccessibility()
        }
    }

    fun setMediaZenEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setMediaZenEnabled(enabled)
            if (enabled && com.example.service.MediaZenModeManager.isNotificationPolicyAccessGranted(appContext)) {
                ensureMediaZenRuleRegistered()
                com.example.service.VeilNotificationListener.ensureBoundAndSynced(appContext)
            }
        }
    }

    fun setMediaZenTriggerOnBluetooth(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setMediaZenTriggerOnBluetooth(enabled)
            if (uiState.value.preferences.mediaZenEnabled) {
                com.example.service.VeilNotificationListener.ensureBoundAndSynced(appContext)
            }
        }
    }

    fun toggleMediaZenPackage(packageName: String) {
        viewModelScope.launch {
            val current = uiState.value.preferences.mediaZenPackages
            val updated = if (packageName in current) current - packageName else current + packageName
            prefsRepository.setMediaZenPackages(updated)
            if (uiState.value.preferences.mediaZenEnabled) {
                com.example.service.VeilNotificationListener.ensureBoundAndSynced(appContext)
            }
        }
    }

    fun toggleMediaZenExcludedBluetoothDevice(address: String, displayName: String) {
        val normalized = com.example.service.MediaZenModeManager.normalizeMacAddress(address) ?: return
        viewModelScope.launch {
            val current = uiState.value.preferences.mediaZenExcludedBluetoothDevices
            val updated = if (normalized in current) {
                current - normalized
            } else {
                current + (normalized to displayName.trim().ifEmpty { normalized })
            }
            prefsRepository.setMediaZenExcludedBluetoothDevices(updated)
            if (uiState.value.preferences.mediaZenEnabled) {
                com.example.service.VeilNotificationListener.ensureBoundAndSynced(appContext)
            }
        }
    }

    fun ensureMediaZenRuleRegistered() {
        if (!com.example.service.MediaZenModeManager.isNotificationPolicyAccessGranted(appContext)) return
        val preferredId = uiState.value.preferences.mediaZenRuleId
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val manager = com.example.service.MediaZenModeManager(appContext, prefsRepository, viewModelScope)
            manager.ensureRuleExists(preferredRuleId = preferredId)
        }
    }

    fun setGameModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setGameModeEnabled(enabled)
            if (enabled) {
                if (com.example.service.GameModeManager.isNotificationPolicyAccessGranted(appContext)) {
                    ensureGameModeRuleRegistered()
                }
            } else {
                com.example.service.GameModeManager.forceDeactivate(appContext)
            }
        }
    }

    fun setGameModeExtraPackages(packages: Set<String>) {
        viewModelScope.launch {
            prefsRepository.setGameModeExtraPackages(packages)
        }
    }

    fun ensureGameModeRuleRegistered() {
        if (!com.example.service.GameModeManager.isNotificationPolicyAccessGranted(appContext)) return
        val preferredId = uiState.value.preferences.gameModeZenRuleId
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.service.GameModeManager.ensureRuleExists(appContext, preferredRuleId = preferredId)
        }
    }

    fun removeEdgePanelApp(componentKey: String) {
        viewModelScope.launch { prefsRepository.removeEdgePanelAppKey(componentKey) }
    }

    fun reorderEdgePanelApps(orderedKeys: List<String>) {
        viewModelScope.launch { prefsRepository.reorderEdgePanelAppKeys(orderedKeys) }
    }

    fun clearEdgePanelApps() {
        viewModelScope.launch { prefsRepository.clearEdgePanelAppKeys() }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val json = prefsRepository.exportBackupJson()
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: return@runCatching false
                    true
                }.getOrDefault(false)
            }
            showStatusMessage(
                appContext.getString(
                    if (saved) R.string.status_backup_exported else R.string.status_backup_error,
                ),
            )
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = appContext.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: return@runCatching false
                    prefsRepository.importBackupJson(raw)
                }.getOrDefault(false)
            }
            showStatusMessage(
                appContext.getString(
                    if (restored) R.string.status_backup_restored else R.string.status_backup_error,
                ),
            )
        }
    }

    fun selectVeilTheme(themeId: String) {
        viewModelScope.launch { prefsRepository.selectVeilTheme(themeId) }
    }

    fun updateActiveThemeMasterEdits(edits: VeilMasterThemeEdits?) {
        viewModelScope.launch { prefsRepository.updateActiveThemeMasterEdits(edits) }
    }

    fun saveCustomTheme(theme: VeilThemeSpec) {
        viewModelScope.launch {
            prefsRepository.saveCustomTheme(theme)
            prefsRepository.selectVeilTheme(theme.id)
        }
    }

    fun deleteCustomTheme(themeId: String) {
        viewModelScope.launch { prefsRepository.deleteCustomTheme(themeId) }
    }

    fun restoreDefaultTheme() {
        viewModelScope.launch { prefsRepository.restoreDefaultTheme() }
    }

    fun refreshContactsPermission() {
        val granted = contactsRepository.hasContactsPermission()
        hasContactsPermissionFlow.value = granted
        if (granted) {
            refreshContacts()
        } else {
            deviceContactsFlow.value = emptyList()
        }
    }

    fun refreshContacts() {
        if (!contactsRepository.hasContactsPermission()) {
            hasContactsPermissionFlow.value = false
            deviceContactsFlow.value = emptyList()
            return
        }
        hasContactsPermissionFlow.value = true
        viewModelScope.launch {
            deviceContactsFlow.value = contactsRepository.loadDeviceContacts()
        }
    }

    fun onContactsPermissionResult(granted: Boolean, enableBubblesAfterGrant: Boolean = true) {
        hasContactsPermissionFlow.value = granted
        if (granted) {
            refreshContacts()
            if (enableBubblesAfterGrant) {
                viewModelScope.launch { prefsRepository.setQuickReplyBubblesEnabled(true) }
            }
        } else {
            if (enableBubblesAfterGrant) {
                viewModelScope.launch { prefsRepository.setQuickReplyBubblesEnabled(false) }
            }
            showStatusMessage(appContext.getString(R.string.quick_reply_contacts_permission_denied))
        }
    }

    fun setQuickReplyBubblesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setQuickReplyBubblesEnabled(enabled)
            if (enabled) {
                refreshContactsPermission()
            } else {
                interactionStateFlow.update { it.copy(expandedContactBubbleId = null) }
            }
        }
    }

    fun setQuickReplyAllowedFilter(filterMode: String) {
        viewModelScope.launch {
            prefsRepository.setQuickReplyAllowedFilter(filterMode)
        }
    }

    fun setQuickReplySelectedContactKeys(keys: List<String>) {
        viewModelScope.launch {
            prefsRepository.setQuickReplySelectedContactKeys(keys)
        }
    }

    fun setQuickReplyAnchorPosition(xFraction: Float, yFraction: Float) {
        viewModelScope.launch {
            prefsRepository.setQuickReplyAnchorPosition(xFraction, yFraction)
        }
    }

    fun refreshHealthMetrics(silentIfLoaded: Boolean = false) {
        if (healthRefreshJob?.isActive == true) return
        healthRefreshJob = viewModelScope.launch(Dispatchers.IO) {
            val availability = healthConnectRepository.getAvailability()
            val shouldShowLoading = !(silentIfLoaded && lastHealthFetchElapsedMs > 0L)
            if (shouldShowLoading) {
                healthMetricsFlow.update { current ->
                    current.copy(
                        availability = availability,
                        isLoading = true,
                    )
                }
            }
            val snapshot = runCatching {
                healthConnectRepository.readTodayMetrics()
            }.getOrElse { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                HealthMetricsSnapshot(
                    availability = availability,
                    lastUpdatedMs = System.currentTimeMillis(),
                )
            }
            lastHealthFetchElapsedMs = SystemClock.elapsedRealtime()
            healthMetricsFlow.value = snapshot
        }
    }

    fun refreshHealthMetricsIfStale(minAgeMs: Long = HEALTH_MIN_REFRESH_COOLDOWN_MS) {
        if (!uiState.value.preferences.healthEdgePillEnabled) return
        if (healthRefreshJob?.isActive == true) return
        val elapsedSinceFetch = SystemClock.elapsedRealtime() - lastHealthFetchElapsedMs
        if (lastHealthFetchElapsedMs > 0L && elapsedSinceFetch < minAgeMs) return
        refreshHealthMetrics(silentIfLoaded = true)
    }

    fun onHealthPermissionsResult(grantedPermissions: Set<String>) {
        if (grantedPermissions.isNotEmpty()) {
            refreshHealthMetrics()
        } else {
            healthMetricsFlow.update {
                it.copy(
                    availability = healthConnectRepository.getAvailability(),
                    grantedPermissions = emptySet(),
                    hasAnyReadPermission = false,
                )
            }
        }
    }

    fun createHealthConnectInstallOrOpenIntent(): Intent {
        return healthConnectRepository.createInstallOrOpenIntent()
    }

    fun setHealthEdgePillEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setHealthEdgePillEnabled(enabled)
            if (enabled) {
                refreshHealthMetrics()
            }
        }
    }

    fun setHealthEdgePillPosition(side: String, offsetYFraction: Float) {
        viewModelScope.launch {
            prefsRepository.setHealthEdgePillPosition(side, offsetYFraction)
        }
    }

    fun toggleHealthMetric(metricKey: String) {
        if (metricKey !in HealthMetricType.allKeys) return
        val current = uiState.value.preferences.healthEdgePillMetrics
        val updated = if (metricKey in current) {
            if (current.size <= 1) current else current - metricKey
        } else {
            HealthMetricType.allKeys.filter { it in current || it == metricKey }
        }
        viewModelScope.launch {
            prefsRepository.setHealthEdgePillMetrics(updated)
        }
    }

    fun setHealthStepGoal(goal: Int) {
        val stepped = ((goal + 250) / 500 * 500).coerceIn(
            HealthEdgePillDefaults.MIN_STEP_GOAL,
            HealthEdgePillDefaults.MAX_STEP_GOAL,
        )
        viewModelScope.launch {
            prefsRepository.setHealthStepGoal(stepped)
        }
    }

    fun setHealthCalorieGoal(goal: Int) {
        val stepped = ((goal + 25) / 50 * 50).coerceIn(
            HealthEdgePillDefaults.MIN_CALORIE_GOAL,
            HealthEdgePillDefaults.MAX_CALORIE_GOAL,
        )
        viewModelScope.launch {
            prefsRepository.setHealthCalorieGoal(stepped)
        }
    }

    fun toggleExpandContactBubble(threadId: String) {
        interactionStateFlow.update { current ->
            current.copy(
                expandedContactBubbleId = if (current.expandedContactBubbleId == threadId) null else threadId,
            )
        }
    }

    fun collapseContactBubble() {
        interactionStateFlow.update { current ->
            if (current.expandedContactBubbleId != null || current.adHocContactBubble != null) {
                current.copy(
                    expandedContactBubbleId = null,
                    adHocContactBubble = null,
                    adHocContactPhoneNumber = null,
                )
            } else {
                current
            }
        }
    }

    fun openPinnedContactQuickReply(slot: FolderQuickSlot) {
        if (!slot.isContact) return
        val contactKey = slot.contactLookupKey?.takeIf { it.isNotBlank() }
            ?: slot.contactId?.toString()
            ?: slot.id
        val currentState = uiState.value
        val deviceContact = currentState.deviceContacts.firstOrNull {
            (!slot.contactLookupKey.isNullOrBlank() && it.lookupKey == slot.contactLookupKey) ||
                (slot.contactId != null && it.contactId == slot.contactId)
        }
        val liveThread = currentState.pinnedContactThreadsByKey[contactKey]
            ?: currentState.contactBubbles.firstOrNull { it.contactKey == contactKey }
        val displayName = deviceContact?.displayName?.ifBlank { slot.contactDisplayName.orEmpty() }
            ?: slot.contactDisplayName.orEmpty()
        val initials = slot.contactInitials?.takeIf { it.isNotBlank() }
            ?: ContactsRepository.computeInitials(displayName)
        val bubble = liveThread ?: ContactBubbleThread(
            threadId = contactKey,
            contactKey = contactKey,
            senderName = displayName,
            initials = initials,
            photoBitmap = deviceContact?.photoBitmap,
            messageText = "",
            timestampMs = System.currentTimeMillis(),
            unreadCount = 0,
            latestSbnKey = "",
            sbnKeys = emptyList(),
            packageName = "",
            hasMarkAsReadAction = false,
            hasReplyAction = false,
            replyChannelName = VeilNotificationListener.resolveDefaultMessagingChannelName(appContext),
        )
        interactionStateFlow.update { current ->
            current.copy(
                adHocContactBubble = bubble,
                adHocContactPhoneNumber = deviceContact?.phoneNumbers?.firstOrNull()
                    ?: slot.contactPhoneNumber,
                expandedContactBubbleId = bubble.threadId,
            )
        }
    }

    fun swipeRightContactBubble(bubble: ContactBubbleThread) {
        if (bubble.sbnKeys.isNotEmpty()) {
            VeilNotificationListener.markAsReadAndDismiss(appContext, bubble.sbnKeys)
        }
        interactionStateFlow.update { current ->
            val updatedAttachments = current.bubbleReplyAttachments.toMutableMap().apply { remove(bubble.threadId) }
            current.copy(
                expandedContactBubbleId = if (current.expandedContactBubbleId == bubble.threadId) {
                    null
                } else {
                    current.expandedContactBubbleId
                },
                adHocContactBubble = if (current.adHocContactBubble?.threadId == bubble.threadId) {
                    null
                } else {
                    current.adHocContactBubble
                },
                bubbleReplyAttachments = updatedAttachments,
            )
        }
    }

    fun swipeLeftContactBubble(bubble: ContactBubbleThread) {
        if (bubble.sbnKeys.isNotEmpty()) {
            VeilNotificationListener.dismissMessagingWithoutRead(bubble.sbnKeys)
        }
        interactionStateFlow.update { current ->
            val updatedAttachments = current.bubbleReplyAttachments.toMutableMap().apply { remove(bubble.threadId) }
            current.copy(
                expandedContactBubbleId = if (current.expandedContactBubbleId == bubble.threadId) {
                    null
                } else {
                    current.expandedContactBubbleId
                },
                adHocContactBubble = if (current.adHocContactBubble?.threadId == bubble.threadId) {
                    null
                } else {
                    current.adHocContactBubble
                },
                bubbleReplyAttachments = updatedAttachments,
            )
        }
    }

    fun selectContactBubbleAttachment(threadId: String, attachmentUri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                attachmentUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        interactionStateFlow.update { current ->
            val updatedAttachments = current.bubbleReplyAttachments.toMutableMap().apply {
                put(threadId, attachmentUri)
            }
            current.copy(bubbleReplyAttachments = updatedAttachments)
        }
    }

    fun clearContactBubbleAttachment(threadId: String) {
        interactionStateFlow.update { current ->
            if (!current.bubbleReplyAttachments.containsKey(threadId)) return@update current
            val updatedAttachments = current.bubbleReplyAttachments.toMutableMap().apply {
                remove(threadId)
            }
            current.copy(bubbleReplyAttachments = updatedAttachments)
        }
    }

    fun hasValidRemoteInput(bubble: ContactBubbleThread): Boolean {
        return (bubble.latestSbnKey.isNotBlank() || bubble.sbnKeys.isNotEmpty()) &&
            VeilNotificationListener.hasValidDirectReply(
                primarySbnKey = bubble.latestSbnKey,
                fallbackSbnKeys = bubble.sbnKeys,
            )
    }

    fun hasPendingAttachment(threadId: String): Boolean {
        return interactionStateFlow.value.bubbleReplyAttachments[threadId] != null
    }

    fun sendContactBubbleReply(bubble: ContactBubbleThread, rawMessage: String) {
        val trimmed = rawMessage.trim()
        val selectedAttachmentUri = interactionStateFlow.value.bubbleReplyAttachments[bubble.threadId]
        if (trimmed.isEmpty() && selectedAttachmentUri == null) return

        val hasValidRemoteInput = hasValidRemoteInput(bubble)
        if (hasValidRemoteInput) {
            if (selectedAttachmentUri != null) {
                val resolvedMimeType = appContext.contentResolver.getType(selectedAttachmentUri)
                    ?.takeIf { it.isNotBlank() }
                    ?: "*/*"
                val sentInline = VeilNotificationListener.sendDirectAttachmentReply(
                    context = appContext,
                    primarySbnKey = bubble.latestSbnKey,
                    sbnKeysToClear = bubble.sbnKeys,
                    attachmentUri = selectedAttachmentUri,
                    mimeType = resolvedMimeType,
                    replyText = trimmed,
                )
                if (sentInline) {
                    clearAndCloseContactBubble(bubble.threadId)
                    return
                }
                launchAttachmentShareHandoff(
                    bubble = bubble,
                    attachmentUri = selectedAttachmentUri,
                    draftText = trimmed,
                )
                return
            }

            // Existing silent RemoteInput reply logic (including RCS) kept unchanged
            val sent = VeilNotificationListener.sendDirectReply(
                context = appContext,
                primarySbnKey = bubble.latestSbnKey,
                sbnKeysToClear = bubble.sbnKeys,
                replyText = trimmed,
            )
            if (sent) {
                clearAndCloseContactBubble(bubble.threadId)
            } else {
                runCatching {
                    Toast.makeText(
                        appContext,
                        appContext.getString(R.string.quick_reply_send_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            return
        }

        // "Start a message" mode with an attachment URI: hand off to messaging app via ACTION_SEND
        if (selectedAttachmentUri != null) {
            launchAttachmentShareHandoff(
                bubble = bubble,
                attachmentUri = selectedAttachmentUri,
                draftText = trimmed,
            )
            return
        }

        // "Start a message" mode with text only: send silently in background via SmsManager
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.SEND_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.quick_reply_sms_permission_denied),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return
        }

        val phoneNumber = resolvePhoneNumberForBubble(bubble)
        if (phoneNumber.isNullOrBlank()) {
            runCatching {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.quick_reply_no_phone_number),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            return
        }

        val sentSms = runCatching {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(SmsManager::class.java)
                    ?: @Suppress("DEPRECATION") SmsManager.getDefault()
            } else {
                @Suppress("DEPRECATION") SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(trimmed)
            if (parts != null && parts.size > 1) {
                smsManager.sendMultipartTextMessage(
                    phoneNumber,
                    null,
                    parts,
                    null,
                    null,
                )
            } else {
                smsManager.sendTextMessage(
                    phoneNumber,
                    null,
                    trimmed,
                    null,
                    null,
                )
            }
            true
        }.getOrDefault(false)

        if (sentSms) {
            runCatching {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.quick_reply_sent),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            clearAndCloseContactBubble(bubble.threadId)
        } else {
            runCatching {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.quick_reply_send_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun handleContactBubbleAttachment(threadId: String, attachmentUri: Uri) {
        selectContactBubbleAttachment(threadId, attachmentUri)
    }

    private fun clearAndCloseContactBubble(threadId: String) {
        interactionStateFlow.update { current ->
            val updatedAttachments = current.bubbleReplyAttachments.toMutableMap().apply { remove(threadId) }
            current.copy(
                expandedContactBubbleId = null,
                adHocContactBubble = null,
                adHocContactPhoneNumber = null,
                bubbleReplyAttachments = updatedAttachments,
            )
        }
    }

    private fun resolvePhoneNumberForBubble(bubble: ContactBubbleThread): String? {
        val interaction = interactionStateFlow.value
        val adHocPhone = interaction.adHocContactPhoneNumber?.takeIf {
            it.isNotBlank() &&
                (interaction.adHocContactBubble == null || interaction.adHocContactBubble.threadId == bubble.threadId)
        }
        if (!adHocPhone.isNullOrBlank()) return adHocPhone

        val contacts = uiState.value.deviceContacts
        val matchedContact = contacts.firstOrNull { contact ->
            contact.lookupKey == bubble.contactKey || contact.contactId.toString() == bubble.contactKey
        } ?: contacts.firstOrNull { contact ->
            contact.displayName.equals(bubble.senderName, ignoreCase = true)
        }
        val contactPhone = matchedContact?.phoneNumbers?.firstOrNull { it.isNotBlank() }
        if (!contactPhone.isNullOrBlank()) return contactPhone

        val candidate = bubble.senderName.trim()
        val digitCount = candidate.count { it.isDigit() }
        val hasLetters = candidate.any { it.isLetter() }
        if (digitCount >= 3 && !hasLetters) return candidate
        return null
    }

    private fun launchAttachmentShareHandoff(
        bubble: ContactBubbleThread,
        attachmentUri: Uri,
        draftText: String,
    ) {
        val resolvedMimeType = appContext.contentResolver.getType(attachmentUri)
            ?.takeIf { it.isNotBlank() }
            ?: "*/*"
        val phone = resolvePhoneNumberForBubble(bubble)
        val targetPackage = bubble.packageName.takeIf { it.isNotBlank() }
            ?: runCatching { Telephony.Sms.getDefaultSmsPackage(appContext) }.getOrNull()
                ?.takeIf { it.isNotBlank() }

        val clip = ClipData.newUri(appContext.contentResolver, "attachment", attachmentUri)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = resolvedMimeType
            putExtra(Intent.EXTRA_STREAM, attachmentUri)
            if (draftText.isNotEmpty()) {
                putExtra(Intent.EXTRA_TEXT, draftText)
                putExtra("sms_body", draftText)
            }
            if (!phone.isNullOrBlank()) {
                putExtra("address", phone)
            }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val pm = appContext.packageManager
        val directPackageIntent = targetPackage?.let { pkg ->
            Intent(shareIntent).setPackage(pkg)
        }?.takeIf { pm.resolveActivity(it, 0) != null }

        val launched = if (directPackageIntent != null) {
            runCatching {
                appContext.startActivity(directPackageIntent)
                true
            }.getOrDefault(false)
        } else {
            val chooser = Intent.createChooser(
                shareIntent,
                appContext.getString(R.string.quick_reply_attach_share_title, bubble.senderName),
            ).apply {
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                appContext.startActivity(chooser)
                true
            }.getOrDefault(false)
        }

        if (launched) {
            clearAndCloseContactBubble(bubble.threadId)
        } else {
            showStatusMessage(appContext.getString(R.string.quick_reply_attach_failed))
        }
    }

    fun openContactBubbleConversation(bubble: ContactBubbleThread) {
        if (bubble.latestSbnKey.isNotBlank()) {
            VeilNotificationListener.openConversationThread(
                context = appContext,
                primarySbnKey = bubble.latestSbnKey,
                fallbackPackageName = bubble.packageName,
            )
        } else {
            val phone = interactionStateFlow.value.adHocContactPhoneNumber
                ?: uiState.value.deviceContacts
                    .firstOrNull { it.lookupKey == bubble.contactKey }
                    ?.phoneNumbers
                    ?.firstOrNull()
            val smsUri = Uri.parse("smsto:${Uri.encode(phone.orEmpty())}")
            val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(intent) }
        }
        collapseContactBubble()
    }

    fun setGooglePlacesApiKey(apiKey: String) {
        viewModelScope.launch {
            prefsRepository.setGooglePlacesApiKey(apiKey)
        }
    }

    fun setPlacesUseLocationBias(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setPlacesUseLocationBias(enabled)
        }
    }

    fun dismissBedtimeSpotifyForSession() {
        interactionStateFlow.update { it.copy(isBedtimeSpotifyDismissedForSession = true) }
    }

    fun openBedtimeSpotifySettings() {
        interactionStateFlow.update { it.copy(isBedtimeSpotifySettingsOpen = true) }
    }

    fun closeBedtimeSpotifySettings() {
        interactionStateFlow.update { it.copy(isBedtimeSpotifySettingsOpen = false) }
    }

    fun resolveDefaultSpotifySleepPlaylist(
        prefs: LauncherPreferences = uiState.value.preferences,
    ): com.example.model.SpotifySleepPlaylist? {
        val playlists = prefs.spotifySleepPlaylists
        if (playlists.isEmpty()) return null
        val defaultId = prefs.defaultSpotifySleepPlaylistId
        return playlists.firstOrNull { it.id == defaultId } ?: playlists.firstOrNull()
    }

    fun addSpotifySleepPlaylist(
        name: String,
        rawUrlOrUri: String,
        setAsDefault: Boolean = false,
        onComplete: (com.example.model.SpotifySleepPlaylist?) -> Unit = {},
    ) {
        viewModelScope.launch {
            val saved = prefsRepository.addSpotifySleepPlaylist(
                name = name,
                rawUrlOrUri = rawUrlOrUri,
                setAsDefault = setAsDefault,
            )
            onComplete(saved)
        }
    }

    fun removeSpotifySleepPlaylist(playlistId: String) {
        viewModelScope.launch {
            prefsRepository.removeSpotifySleepPlaylist(playlistId)
        }
    }

    fun setDefaultSpotifySleepPlaylist(playlistId: String?) {
        viewModelScope.launch {
            prefsRepository.setDefaultSpotifySleepPlaylist(playlistId)
        }
    }

    fun setBedtimeSpotifyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setBedtimeSpotifyEnabled(enabled)
            if (enabled) {
                interactionStateFlow.update {
                    if (it.isBedtimeSpotifyDismissedForSession) {
                        it.copy(isBedtimeSpotifyDismissedForSession = false)
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun setBedtimeSpotifyPlaylistSlot(
        slotIndex: Int,
        name: String,
        rawUrlOrUri: String,
        setAsDefault: Boolean = false,
        onComplete: (com.example.model.SpotifySleepPlaylist?) -> Unit = {},
    ) {
        viewModelScope.launch {
            val saved = prefsRepository.setBedtimeSpotifyPlaylistSlot(
                slotIndex = slotIndex,
                name = name,
                rawUrlOrUri = rawUrlOrUri,
                setAsDefault = setAsDefault,
            )
            onComplete(saved)
        }
    }

    fun clearBedtimeSpotifyPlaylistSlot(slotIndex: Int) {
        viewModelScope.launch {
            prefsRepository.clearBedtimeSpotifyPlaylistSlot(slotIndex)
        }
    }

    fun swapBedtimeSpotifyPlaylistSlots(fromSlotIndex: Int, toSlotIndex: Int) {
        viewModelScope.launch {
            prefsRepository.swapBedtimeSpotifyPlaylistSlots(fromSlotIndex, toSlotIndex)
        }
    }

    fun setBedtimeSpotifyManualOverrideEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setBedtimeSpotifyManualOverrideEnabled(enabled)
            if (enabled) {
                interactionStateFlow.update {
                    if (it.isBedtimeSpotifyDismissedForSession) {
                        it.copy(isBedtimeSpotifyDismissedForSession = false)
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun setBedtimeSpotifyOrbPosition(horizontalBias: Float, verticalBias: Float) {
        viewModelScope.launch {
            prefsRepository.setBedtimeSpotifyOrbPosition(horizontalBias, verticalBias)
        }
    }

    fun resetBedtimeSpotifyOrbPosition() {
        viewModelScope.launch {
            prefsRepository.setBedtimeSpotifyOrbPosition(null, null)
        }
    }

    fun setWakeUpAlarmEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            if (enabled) {
                val scheduled = WakeUpAlarmScheduler.schedule(
                    context = appContext,
                    hour = prefs.wakeUpAlarmHour,
                    minute = prefs.wakeUpAlarmMinute,
                )
                prefsRepository.setWakeUpAlarmEnabled(scheduled)
            } else {
                WakeUpAlarmScheduler.cancel(appContext)
                prefsRepository.setWakeUpAlarmEnabled(false)
            }
            nextAlarmFlow.value = readNextAlarmFormatted()
        }
    }
}

internal fun resolveBedtimeSpotifyDismissedFlag(
    wasBedtimeActive: Boolean,
    isBedtimeActive: Boolean,
    currentlyDismissed: Boolean,
): Boolean {
    if (!isBedtimeActive) return false
    if (!wasBedtimeActive && isBedtimeActive) return false
    return currentlyDismissed
}

internal fun buildMediaSessionSignature(
    packageName: String?,
    title: String?,
    artist: String?,
): String? {
    val pkg = packageName?.takeIf { it.isNotBlank() } ?: return null
    return "$pkg|${title.orEmpty()}|${artist.orEmpty()}"
}

internal data class MiniPlayerAutoRestoreResult(
    val isMediaPlayerAutoOpened: Boolean,
    val isMiniPlayerDismissed: Boolean,
    val clearDismissedState: Boolean,
)

internal fun resolveMiniPlayerAutoRestore(
    isCurrentlyAutoOpened: Boolean,
    isCurrentlyDismissed: Boolean,
    dismissedSignature: String?,
    dismissedGraceUntilElapsedMs: Long,
    wasStrictlyPlaying: Boolean,
    isQualifyingSession: Boolean,
    isStrictlyPlaying: Boolean,
    currentSignature: String?,
    nowElapsedMs: Long,
): MiniPlayerAutoRestoreResult {
    // If no qualifying media session exists anymore, close cleanly and clear stale dismiss state.
    if (!isQualifyingSession || currentSignature == null) {
        return MiniPlayerAutoRestoreResult(
            isMediaPlayerAutoOpened = false,
            isMiniPlayerDismissed = false,
            clearDismissedState = dismissedSignature != null || dismissedGraceUntilElapsedMs != 0L,
        )
    }

    val inGraceWindow = nowElapsedMs < dismissedGraceUntilElapsedMs

    // If the player is already open and not dismissed, keep it open while the qualifying
    // session stays active (including when paused by the user while a media notification exists).
    if (isCurrentlyAutoOpened && !isCurrentlyDismissed) {
        return MiniPlayerAutoRestoreResult(
            isMediaPlayerAutoOpened = true,
            isMiniPlayerDismissed = false,
            clearDismissedState = dismissedSignature != null || dismissedGraceUntilElapsedMs != 0L,
        )
    }

    // Strict auto-open gate: when closed or dismissed, ONLY open on a transition to
    // PlaybackState.STATE_PLAYING with valid audio/media playback (or track/source change while playing).
    if (!isStrictlyPlaying) {
        return MiniPlayerAutoRestoreResult(
            isMediaPlayerAutoOpened = false,
            isMiniPlayerDismissed = isCurrentlyDismissed,
            clearDismissedState = false,
        )
    }

    val isSameDismissedSession = isCurrentlyDismissed &&
        dismissedSignature != null &&
        currentSignature == dismissedSignature
    val playbackStarted = !wasStrictlyPlaying && (!isCurrentlyDismissed || !inGraceWindow || !isSameDismissedSession)
    val trackOrSourceChanged = dismissedSignature != null && currentSignature != dismissedSignature

    return if (playbackStarted || trackOrSourceChanged) {
        MiniPlayerAutoRestoreResult(
            isMediaPlayerAutoOpened = true,
            isMiniPlayerDismissed = false,
            clearDismissedState = true,
        )
    } else {
        MiniPlayerAutoRestoreResult(
            isMediaPlayerAutoOpened = false,
            isMiniPlayerDismissed = isCurrentlyDismissed,
            clearDismissedState = false,
        )
    }
}

internal fun shouldRestoreMiniPlayerOnResume(
    isCurrentlyAutoOpened: Boolean,
    isCurrentlyDismissed: Boolean,
    dismissedSignature: String?,
    dismissedGraceUntilElapsedMs: Long,
    isStrictlyPlaying: Boolean,
    currentSignature: String?,
    nowElapsedMs: Long,
): Boolean {
    if (!isStrictlyPlaying || currentSignature == null) return false
    if (isCurrentlyAutoOpened && !isCurrentlyDismissed) return false
    if (!isCurrentlyDismissed) return true
    val inGraceWindow = nowElapsedMs < dismissedGraceUntilElapsedMs
    val isSameDismissedSession = dismissedSignature == null || currentSignature == dismissedSignature
    return !inGraceWindow || !isSameDismissedSession
}

fun filterRadialFanNotifications(
    entries: List<ActiveNotificationEntry>,
    activeContactBubbles: List<ContactBubbleThread>,
    dismissedTimestampsByKey: Map<String, Long> = emptyMap(),
): List<ActiveNotificationEntry> {
    if (entries.isEmpty()) return emptyList()

    val bubbleKeys = activeContactBubbles.flatMapTo(mutableSetOf()) { bubble ->
        buildList {
            if (bubble.latestSbnKey.isNotBlank()) add(bubble.latestSbnKey)
            bubble.sbnKeys.filterTo(this) { it.isNotBlank() }
        }
    }
    val bubblePackages = activeContactBubbles.mapNotNullTo(mutableSetOf()) { bubble ->
        bubble.packageName.trim().takeIf { it.isNotEmpty() }
    }
    val bubbleConversationIds = activeContactBubbles.flatMapTo(mutableSetOf()) { bubble ->
        bubble.conversationIds.mapNotNull { it.trim().lowercase().takeIf(String::isNotEmpty) }
    }

    return entries.filter { entry ->
        val dismissedTs = dismissedTimestampsByKey[entry.sbnKey]
        if (dismissedTs != null && entry.timestampMs <= dismissedTs) {
            return@filter false
        }
        if (entry.sbnKey in bubbleKeys) {
            return@filter false
        }
        val normalizedPkg = entry.packageName.trim()
        if (normalizedPkg.isNotEmpty() && normalizedPkg in bubblePackages) {
            return@filter false
        }
        val normalizedConvId = entry.conversationId?.trim()?.lowercase()
        if (!normalizedConvId.isNullOrEmpty() && normalizedConvId in bubbleConversationIds) {
            return@filter false
        }
        true
    }
}

fun buildRadialFanNotificationsByFolderId(
    folders: List<HomeFolderUi>,
    filteredEntries: List<ActiveNotificationEntry>,
): Map<String, List<RadialFanNotificationItem>> {
    if (folders.isEmpty() || filteredEntries.isEmpty()) return emptyMap()
    val entriesByBadgeKey = filteredEntries.groupBy { it.badgeKey }
    return buildMap {
        folders.forEach { folderUi ->
            val appByBadgeKey = folderUi.apps.associateBy { it.badgeKey() }
            val folderItems = folderUi.apps
                .map { it.badgeKey() }
                .distinct()
                .flatMap { bKey ->
                    val app = appByBadgeKey[bKey] ?: return@flatMap emptyList()
                    entriesByBadgeKey[bKey].orEmpty().map { entry ->
                        RadialFanNotificationItem(
                            sbnKey = entry.sbnKey,
                            packageName = entry.packageName,
                            badgeKey = entry.badgeKey,
                            app = app,
                            title = entry.title.ifBlank { app.label },
                            message = entry.text.ifBlank { entry.previewText },
                            timestampMs = entry.timestampMs,
                            conversationId = entry.conversationId,
                            contentIntent = entry.contentIntent,
                            groupKey = entry.groupKey,
                        )
                    }
                }
                .sortedByDescending { it.timestampMs }
            if (folderItems.isNotEmpty()) {
                put(folderUi.folder.id, folderItems)
            }
        }
    }
}

private fun buildContactBubbleThread(
    contactKey: String,
    pairs: List<Pair<DeviceContact, ReplyableMessagingNotification>>,
): ContactBubbleThread {
    val ordered = pairs.sortedByDescending { it.second.timestampMs }
    val latestPair = ordered.first()
    val contact = latestPair.first
    val latestMsg = latestPair.second
    val displayName = contact.displayName.ifBlank { latestMsg.senderName }
    val totalUnread = ordered.sumOf { it.second.messageCount }.coerceAtLeast(ordered.size)
    return ContactBubbleThread(
        threadId = contactKey,
        contactKey = contactKey,
        senderName = displayName,
        initials = ContactsRepository.computeInitials(displayName),
        photoBitmap = contact.photoBitmap ?: ordered.firstNotNullOfOrNull { it.second.avatarBitmap },
        messageText = latestMsg.messageText,
        timestampMs = latestMsg.timestampMs,
        unreadCount = totalUnread,
        latestSbnKey = latestMsg.sbnKey,
        sbnKeys = ordered.map { it.second.sbnKey }.distinct(),
        packageName = latestMsg.packageName,
        hasMarkAsReadAction = ordered.any { it.second.markAsReadAction != null },
        conversationIds = ordered.mapNotNull { (_, msg) ->
            msg.conversationId?.trim()?.takeIf { it.isNotEmpty() }
                ?: msg.conversationTitle.trim().takeIf { it.isNotEmpty() }
        }.toSet(),
        hasReplyAction = true,
        replyChannelName = latestMsg.replyChannelName,
    )
}

fun buildOrbNotifications(
    entries: List<ActiveNotificationEntry>,
    dismissedTimestampsByKey: Map<String, Long>,
    labeledApps: List<AppItem>,
): List<RadialFanNotificationItem> {
    if (entries.isEmpty()) return emptyList()
    val appByBadgeKey = labeledApps.associateBy { it.badgeKey() }
    val appByPackage = labeledApps.groupBy { it.packageName }
    return entries.mapNotNull { entry ->
        val dismissedTs = dismissedTimestampsByKey[entry.sbnKey]
        if (dismissedTs != null && entry.timestampMs <= dismissedTs) {
            return@mapNotNull null
        }
        val app = appByBadgeKey[entry.badgeKey]
            ?: appByPackage[entry.packageName]?.firstOrNull()
            ?: AppItem(
                componentKey = entry.badgeKey,
                packageName = entry.packageName,
                className = "",
                label = entry.title.ifBlank { entry.packageName.substringAfterLast('.') },
                userHandle = android.os.Process.myUserHandle(),
                userSerialNumber = entry.userSerial,
                isWorkProfile = false,
                iconBitmap = null,
            )
        RadialFanNotificationItem(
            sbnKey = entry.sbnKey,
            packageName = entry.packageName,
            badgeKey = entry.badgeKey,
            app = app,
            title = entry.title.ifBlank { app.label },
            message = entry.text.ifBlank { entry.previewText },
            timestampMs = entry.timestampMs,
            conversationId = entry.conversationId,
            contentIntent = entry.contentIntent,
            groupKey = entry.groupKey,
        )
    }.sortedByDescending { it.timestampMs }
}
