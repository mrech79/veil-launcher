package com.example.ui

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import android.view.KeyEvent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.IconPackRepository
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherBadgeObserver
import com.example.data.LauncherPreferencesRepository
import com.example.data.LauncherWidgetHost
import com.example.data.MediaPlaybackRepository
import com.example.data.MediaUpdateReceiver
import com.example.data.NativeSessionSnapshot
import com.example.data.SystemWidgetProviderUi
import com.example.data.WeatherRepository
import com.example.model.ActiveMedia
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.CustomAppIconOverride
import com.example.model.DrawerProfileFilter
import com.example.model.FolderNotificationItem
import com.example.model.HomeFolderUi
import com.example.model.IconPackInfo
import com.example.model.LauncherPreferences
import com.example.model.LauncherUiState
import com.example.model.MusicPlaybackState
import com.example.model.PendingWallpaperDraft
import com.example.model.SeasonalWallpaperConfig
import com.example.model.StackedWidgetPage
import com.example.model.WallpaperFitMode
import com.example.model.WallpaperTarget
import com.example.model.WeatherState
import com.example.model.WidgetSlotConfig
import com.example.ui.components.BUILTIN_HEADER_WIDGET_KEY
import com.example.wallpaper.WallpaperMediaManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val drawerSearchQuery: String = "",
    val drawerProfileFilter: DrawerProfileFilter = DrawerProfileFilter.ALL,
    val isSettingsOpen: Boolean = false,
    val isClockSettingsOpen: Boolean = false,
    val isWallpaperStyleOpen: Boolean = false,
    val isSeasonalStudioOpen: Boolean = false,
    val pendingWallpaperDraft: PendingWallpaperDraft? = null,
    val isVeilLiveWallpaperActive: Boolean = false,
    val isWallpaperBusy: Boolean = false,
    val isEdgePanelOpen: Boolean = false,
    val editingWidgetKey: String? = null,
    val reorderingFolderId: String? = null,
    val isReorderingFolders: Boolean = false,
    val isReorderingFavorites: Boolean = false,
    val shadeStage: Int = 0,
    val statusMessage: String? = null,
)

class LauncherViewModel(
    application: Application,
) : AndroidViewModel(application) {

    companion object {
        private const val STATUS_BAR_ICON_BLACKLIST =
            "clock,wifi,mobile,battery,bluetooth,alarm_clock,volume,cast,hotspot,location,zen,nfc,rotate,vpn,data_saver,headset,ethernet"
        private const val WEATHER_REFRESH_INTERVAL_MS = 30L * 60L * 1000L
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

    private val appContext = application.applicationContext
    private val appsRepository = InstalledAppsRepository(appContext)
    private val prefsRepository = LauncherPreferencesRepository(appContext)
    private val weatherRepository = WeatherRepository(appContext)
    private val mediaPlaybackRepository = MediaPlaybackRepository(appContext)
    private val iconPackRepository = IconPackRepository(appContext)
    private val badgeObserver = LauncherBadgeObserver(appContext)
    val widgetHost = LauncherWidgetHost(appContext)

    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val weatherStateFlow = MutableStateFlow<WeatherState>(
        if (weatherRepository.hasLocationPermission()) WeatherState.Loading else WeatherState.NeedsPermission,
    )
    private val nextAlarmFlow = MutableStateFlow(readNextAlarmFormatted())
    private val interactionStateFlow = MutableStateFlow(InteractionState())
    private val installedIconPacksFlow = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private var lastSystemShadeExpandMs: Long = 0L

    private val installedAppsFlow = appsRepository.observeInstalledApps()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val nativeSessionFlow: StateFlow<NativeSessionSnapshot> = mediaPlaybackRepository.observeNativeSession()
        .stateIn(viewModelScope, SharingStarted.Eagerly, NativeSessionSnapshot())

    private val appPackIconsFlow: StateFlow<Map<String, ImageBitmap>> = combine(
        installedAppsFlow,
        prefsRepository.preferencesFlow.map { it.iconPackPackage }.distinctUntilChanged(),
        prefsRepository.preferencesFlow.map { it.customAppIcons }.distinctUntilChanged(),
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
        prefsRepository.preferencesFlow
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

    private val clockFlow: Flow<ClockSnapshot> = flow {
        while (true) {
            emit(currentClockSnapshot())
            nextAlarmFlow.value = readNextAlarmFormatted()
            val millisUntilNextMinute = 60_000L - (System.currentTimeMillis() % 60_000L)
            delay(millisUntilNextMinute.coerceAtLeast(1_000L))
        }
    }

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
    }

    private val alarmChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            nextAlarmFlow.value = readNextAlarmFormatted()
        }
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        clockFlow,
        batteryFlow,
        weatherStateFlow,
        installedAppsFlow,
        prefsRepository.preferencesFlow,
        interactionStateFlow,
        nativeSessionFlow,
        installedIconPacksFlow,
        appPackIconsFlow,
        folderPackIconsFlow,
        nextAlarmFlow,
    ) { values ->
        val clock = values[0] as ClockSnapshot
        val battery = values[1] as BatterySnapshot
        val weather = values[2] as WeatherState
        @Suppress("UNCHECKED_CAST")
        val rawApps = values[3] as List<AppItem>
        val prefs = values[4] as LauncherPreferences
        val ui = values[5] as InteractionState
        val nativeSession = values[6] as NativeSessionSnapshot
        @Suppress("UNCHECKED_CAST")
        val installedPacks = values[7] as List<IconPackInfo>
        @Suppress("UNCHECKED_CAST")
        val appPackIcons = values[8] as Map<String, ImageBitmap>
        @Suppress("UNCHECKED_CAST")
        val folderPackIcons = values[9] as Map<String, ImageBitmap>
        val nextAlarmText = values[10] as String?

        val storedMedia = prefs.activeMedia
        val nowMs = System.currentTimeMillis()
        val isStoredExternalExpired = storedMedia != null &&
            storedMedia.isExternalSource &&
            !storedMedia.isPlaying &&
            (nowMs - storedMedia.updatedAt) >= LauncherPreferencesRepository.PAUSED_EXTERNAL_MEDIA_TIMEOUT_MS

        val musicPlayback = when {
            nativeSession.hasBoundController && !nativeSession.packageName.isNullOrBlank() && nativeSession.isPlaying -> {
                val preservedUpdatedAt = storedMedia
                    ?.takeIf { !it.isExternalSource && it.packageName == nativeSession.packageName && it.isPlaying }
                    ?.updatedAt ?: nowMs
                MusicPlaybackState(
                    isPlaying = true,
                    hasActiveSession = true,
                    activePackageName = nativeSession.packageName,
                    mediaTitle = nativeSession.title,
                    mediaArtist = nativeSession.artist,
                    isExternalSource = false,
                    updatedAt = preservedUpdatedAt,
                )
            }
            storedMedia != null && !isStoredExternalExpired && (storedMedia.isExternalSource || nativeSession.hasBoundController) -> {
                MusicPlaybackState(
                    isPlaying = storedMedia.isPlaying,
                    hasActiveSession = true,
                    activePackageName = storedMedia.packageName,
                    mediaTitle = storedMedia.title,
                    mediaArtist = storedMedia.artist,
                    isExternalSource = storedMedia.isExternalSource,
                    updatedAt = storedMedia.updatedAt,
                )
            }
            nativeSession.hasBoundController && !nativeSession.packageName.isNullOrBlank() -> {
                MusicPlaybackState(
                    isPlaying = nativeSession.isPlaying,
                    hasActiveSession = true,
                    activePackageName = nativeSession.packageName,
                    mediaTitle = nativeSession.title,
                    mediaArtist = nativeSession.artist,
                    isExternalSource = false,
                    updatedAt = nowMs,
                )
            }
            nativeSession.isAudioFallbackPlaying -> {
                MusicPlaybackState(
                    isPlaying = true,
                    hasActiveSession = true,
                    activePackageName = nativeSession.audioFallbackPackageName,
                    mediaTitle = null,
                    mediaArtist = null,
                    isExternalSource = false,
                    updatedAt = 0L,
                )
            }
            else -> MusicPlaybackState()
        }

        // Apply user-defined custom app labels cleanly while keeping originalLabel intact
        val labeledApps = rawApps.map { app ->
            val customName = prefs.customAppLabels[app.componentKey]?.trim()?.takeIf { it.isNotEmpty() }
            if (customName != null) {
                app.copy(label = customName, originalLabel = app.label)
            } else {
                app.copy(originalLabel = app.label)
            }
        }.sortedWith(
            compareBy<AppItem> { it.label.lowercase() }.thenBy { it.isWorkProfile },
        )

        val appByKey = labeledApps.associateBy { it.componentKey }
        val activeUnread = if (prefs.showNotificationDots) {
            prefs.unreadAppKeys
        } else {
            emptySet()
        }

        val unreadMessages = if (prefs.showNotificationDots) {
            buildMap {
                activeUnread.forEach { badgeKey ->
                    val broadcastMsg = prefs.unreadPreviews[badgeKey]?.message?.trim().orEmpty()
                    if (broadcastMsg.isNotEmpty()) {
                        put(badgeKey, broadcastMsg)
                    }
                }
            }
        } else {
            emptyMap()
        }

        val favoriteApps = prefs.favoriteAppKeys.mapNotNull { appByKey[it] }
        val edgePanelApps = prefs.edgePanelAppKeys.take(16).mapNotNull { appByKey[it] }
        val homeFolders = prefs.folders.map { folder ->
            val folderApps = folder.appKeys.mapNotNull { appByKey[it] }
            val unreadFolderApps = folderApps.filter { it.badgeKey() in activeUnread }
            val folderUnreadKeys = unreadFolderApps.map { it.badgeKey() }.toSet()
            val notifications = unreadFolderApps.map { app ->
                FolderNotificationItem(
                    app = app,
                    message = unreadMessages[app.badgeKey()].orEmpty(),
                )
            }
            HomeFolderUi(
                folder = folder,
                apps = folderApps,
                isExpanded = folder.id in ui.expandedFolderIds,
                hasUnread = folderUnreadKeys.isNotEmpty(),
                unreadBadgeKeys = folderUnreadKeys,
                unreadNotifications = notifications,
            )
        }
        val activeAlerts = if (prefs.showNotificationDots) {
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
                            ),
                        )
                    }
                }
            }
        } else {
            emptyList()
        }
        val primaryApp = prefs.primaryButtonAppKey?.let { appByKey[it] }
        val secondaryApp = prefs.secondaryButtonAppKey?.let { appByKey[it] }
        val swipeLeftApp = prefs.buttonSwipeLeftAppKey?.let { appByKey[it] }
        val swipeDownApp = prefs.buttonSwipeDownAppKey?.let { appByKey[it] }
        val swipeRightApp = prefs.buttonSwipeRightAppKey?.let { appByKey[it] }
        val activeMediaPkg = musicPlayback.activePackageName?.takeIf { it.isNotBlank() }
        val activeMediaApp = if (activeMediaPkg != null) {
            labeledApps.firstOrNull { it.packageName == activeMediaPkg && !it.isWorkProfile }
                ?: labeledApps.firstOrNull { it.packageName == activeMediaPkg }
        } else {
            null
        }
        val musicApp = activeMediaApp ?: prefs.musicAppKey?.let { appByKey[it] }
        val hasWorkProfile = labeledApps.any { it.isWorkProfile } || appsRepository.hasMultipleProfiles()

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
            favoriteApps = favoriteApps,
            edgePanelApps = edgePanelApps,
            homeFolders = homeFolders,
            activeAlerts = activeAlerts,
            unreadBadgeKeys = activeUnread,
            unreadMessagesByBadgeKey = unreadMessages,
            isDefaultHomeApp = badgeObserver.isDefaultLauncher(),
            primaryButtonApp = primaryApp,
            secondaryButtonApp = secondaryApp,
            swipeLeftButtonApp = swipeLeftApp,
            swipeDownButtonApp = swipeDownApp,
            swipeRightButtonApp = swipeRightApp,
            hasWorkProfile = hasWorkProfile,
            installedIconPacks = installedPacks,
            appPackIcons = appPackIcons,
            folderPackIcons = folderPackIcons,
            isDrawerOpen = ui.isDrawerOpen,
            drawerSearchQuery = ui.drawerSearchQuery,
            drawerProfileFilter = ui.drawerProfileFilter,
            isSettingsOpen = ui.isSettingsOpen,
            isClockSettingsOpen = ui.isClockSettingsOpen,
            isWallpaperStyleOpen = ui.isWallpaperStyleOpen,
            isSeasonalStudioOpen = ui.isSeasonalStudioOpen,
            pendingWallpaperDraft = ui.pendingWallpaperDraft,
            isVeilLiveWallpaperActive = ui.isVeilLiveWallpaperActive,
            isWallpaperBusy = ui.isWallpaperBusy,
            isEdgePanelOpen = ui.isEdgePanelOpen,
            editingWidgetKey = ui.editingWidgetKey,
            reorderingFolderId = ui.reorderingFolderId,
            isReorderingFolders = ui.isReorderingFolders,
            isReorderingFavorites = ui.isReorderingFavorites,
            shadeStage = ui.shadeStage,
            statusMessage = ui.statusMessage,
        )
    }.stateIn(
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
                nextAlarmText = nextAlarmFlow.value,
                isDefaultHomeApp = badgeObserver.isDefaultLauncher(),
            )
        },
    )

    init {
        runCatching {
            appContext.registerReceiver(
                alarmChangeReceiver,
                IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED),
            )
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
                prefsRepository.preferencesFlow.map { it.showSystemBars }.distinctUntilChanged(),
                interactionStateFlow.map { it.shadeStage > 0 }.distinctUntilChanged(),
            ) { showBars, shadeOpen ->
                hasLoadedPreferences = true
                showBars || shadeOpen
            }.distinctUntilChanged().collect { shouldShowStatusBar ->
                applySystemWideStatusBarPolicy(showStatusBar = shouldShowStatusBar)
            }
        }
        viewModelScope.launch {
            nativeSessionFlow.collect { native ->
                val currentStored = prefsRepository.getActiveMedia()
                val now = System.currentTimeMillis()
                if (native.hasBoundController && !native.packageName.isNullOrBlank()) {
                    if (native.isPlaying) {
                        val unchanged = currentStored != null &&
                            !currentStored.isExternalSource &&
                            currentStored.isPlaying &&
                            currentStored.packageName == native.packageName &&
                            currentStored.title == native.title &&
                            currentStored.artist == native.artist
                        if (!unchanged) {
                            prefsRepository.setActiveMedia(
                                ActiveMedia(
                                    packageName = native.packageName,
                                    title = native.title,
                                    artist = native.artist,
                                    isPlaying = true,
                                    isExternalSource = false,
                                    updatedAt = now,
                                ),
                            )
                        }
                    } else {
                        val isExternalPlaying = currentStored?.isExternalSource == true && currentStored.isPlaying
                        if (!isExternalPlaying && (currentStored == null || !currentStored.isExternalSource)) {
                            val unchanged = currentStored != null &&
                                !currentStored.isExternalSource &&
                                !currentStored.isPlaying &&
                                currentStored.packageName == native.packageName &&
                                currentStored.title == native.title &&
                                currentStored.artist == native.artist
                            if (!unchanged) {
                                prefsRepository.setActiveMedia(
                                    ActiveMedia(
                                        packageName = native.packageName,
                                        title = native.title,
                                        artist = native.artist,
                                        isPlaying = false,
                                        isExternalSource = false,
                                        updatedAt = now,
                                    ),
                                )
                            }
                        }
                    }
                } else if (currentStored != null) {
                    if (currentStored.isExternalSource) {
                        if (!currentStored.isPlaying &&
                            (now - currentStored.updatedAt) >= LauncherPreferencesRepository.PAUSED_EXTERNAL_MEDIA_TIMEOUT_MS
                        ) {
                            prefsRepository.setActiveMedia(null)
                            MediaUpdateReceiver.clearExternalState()
                        }
                    } else {
                        prefsRepository.setActiveMedia(null)
                    }
                }
            }
        }
        viewModelScope.launch {
            prefsRepository.activeMediaFlow.collectLatest { media ->
                if (media != null && media.isExternalSource && !media.isPlaying) {
                    val elapsed = (System.currentTimeMillis() - media.updatedAt).coerceAtLeast(0L)
                    val remaining = (LauncherPreferencesRepository.PAUSED_EXTERNAL_MEDIA_TIMEOUT_MS - elapsed)
                        .coerceAtLeast(0L)
                    if (remaining > 0L) {
                        delay(remaining)
                    }
                    val latest = prefsRepository.getActiveMedia()
                    if (latest != null &&
                        latest.isExternalSource &&
                        !latest.isPlaying &&
                        (System.currentTimeMillis() - latest.updatedAt) >= LauncherPreferencesRepository.PAUSED_EXTERNAL_MEDIA_TIMEOUT_MS
                    ) {
                        prefsRepository.setActiveMedia(null)
                        MediaUpdateReceiver.clearExternalState()
                    }
                }
            }
        }
        if (weatherRepository.hasLocationPermission()) {
            refreshWeather()
        }
        viewModelScope.launch {
            while (true) {
                delay(WEATHER_REFRESH_INTERVAL_MS)
                if (weatherRepository.hasLocationPermission()) {
                    refreshWeather(silentIfLoaded = true)
                }
            }
        }
    }

    override fun onCleared() {
        runCatching { appContext.unregisterReceiver(alarmChangeReceiver) }
        super.onCleared()
    }

    fun refreshBadgeDetection() = Unit

    fun refreshNextAlarm() {
        nextAlarmFlow.value = readNextAlarmFormatted()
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
        viewModelScope.launch {
            if (!weatherRepository.hasLocationPermission()) {
                weatherStateFlow.value = WeatherState.NeedsPermission
                return@launch
            }
            val hadLoaded = weatherStateFlow.value is WeatherState.Loaded
            if (!silentIfLoaded || !hadLoaded) {
                weatherStateFlow.value = WeatherState.Loading
            }
            val fetched = weatherRepository.fetchCurrentWeather()
            lastWeatherFetchElapsedMs = SystemClock.elapsedRealtime()
            if (fetched is WeatherState.Loaded || !hadLoaded) {
                weatherStateFlow.value = fetched
            }
        }
    }

    fun refreshWeatherIfStale() {
        if (!weatherRepository.hasLocationPermission()) return
        val elapsedSinceFetch = SystemClock.elapsedRealtime() - lastWeatherFetchElapsedMs
        if (lastWeatherFetchElapsedMs == 0L || elapsedSinceFetch >= WEATHER_REFRESH_INTERVAL_MS) {
            refreshWeather(silentIfLoaded = true)
        }
    }

    fun openWeatherApp() {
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

        val categoryOpened = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_WEATHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (categoryOpened) return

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

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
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
            val badgeKey = app.badgeKey()
            viewModelScope.launch { prefsRepository.clearAppUnread(badgeKey) }
            interactionStateFlow.update {
                it.copy(isDrawerOpen = false, drawerSearchQuery = "")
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

    fun mediaNext() = skipNext()

    fun mediaPrevious() = skipPrevious()

    fun togglePlayPause() {
        val activeMedia = uiState.value.preferences.activeMedia
        val targetPkg = activeMedia?.packageName ?: uiState.value.musicPlayback.activePackageName
        val controller = mediaPlaybackRepository.findActiveMediaController(targetPkg)
        if (controller != null) {
            val pbState = controller.playbackState?.state
            val currentlyPlaying = pbState == PlaybackState.STATE_PLAYING ||
                pbState == PlaybackState.STATE_BUFFERING
            if (currentlyPlaying) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            dispatchMediaKeyEventFallback(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            viewModelScope.launch {
                val updated = prefsRepository.toggleActiveMediaPlayPause()
                if (updated != null && updated.isExternalSource) {
                    MediaUpdateReceiver.syncOptimisticPlayState(updated.packageName, updated.isPlaying)
                }
            }
        }
    }

    fun skipNext() {
        val activeMedia = uiState.value.preferences.activeMedia
        val targetPkg = activeMedia?.packageName ?: uiState.value.musicPlayback.activePackageName
        val controller = mediaPlaybackRepository.findActiveMediaController(targetPkg)
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKeyEventFallback(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun skipPrevious() {
        val activeMedia = uiState.value.preferences.activeMedia
        val targetPkg = activeMedia?.packageName ?: uiState.value.musicPlayback.activePackageName
        val controller = mediaPlaybackRepository.findActiveMediaController(targetPkg)
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKeyEventFallback(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    private fun dispatchMediaKeyEventFallback(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    private fun launchButtonAppOrOpenSettings(app: AppItem?) {
        if (app != null) {
            launchApp(app)
        } else {
            interactionStateFlow.update {
                it.copy(
                    isSettingsOpen = true,
                    statusMessage = appContext.getString(R.string.dual_button_unassigned_hint),
                )
            }
        }
    }

    fun launchPrimaryOrOpenSettings() = launchButtonAppOrOpenSettings(uiState.value.primaryButtonApp)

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
                isReorderingFolders = false,
                isReorderingFavorites = false,
            )
        }
    }

    fun startReorderFavorites() {
        interactionStateFlow.update {
            it.copy(
                expandedFolderIds = emptySet(),
                reorderingFolderId = null,
                isReorderingFolders = false,
                isReorderingFavorites = true,
                editingWidgetKey = null,
            )
        }
    }

    fun stopReorderFavorites() {
        interactionStateFlow.update { it.copy(isReorderingFavorites = false) }
    }

    fun reorderFavorites(orderedAppKeys: List<String>) {
        viewModelScope.launch {
            prefsRepository.reorderFavorites(orderedAppKeys)
        }
    }

    fun startReorderFolders() {
        interactionStateFlow.update {
            it.copy(
                expandedFolderIds = emptySet(),
                reorderingFolderId = null,
                isReorderingFolders = true,
                isReorderingFavorites = false,
                editingWidgetKey = null,
            )
        }
    }

    fun stopReorderFolders() {
        interactionStateFlow.update { it.copy(isReorderingFolders = false) }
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
                isReorderingFolders = false,
                isReorderingFavorites = false,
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
        interactionStateFlow.update {
            it.copy(
                isDrawerOpen = true,
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                isWallpaperStyleOpen = false,
                isSeasonalStudioOpen = false,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                reorderingFolderId = null,
                isReorderingFolders = false,
                isReorderingFavorites = false,
                shadeStage = 0,
            )
        }
    }

    fun closeDrawer() {
        interactionStateFlow.update {
            it.copy(isDrawerOpen = false, drawerSearchQuery = "")
        }
    }

    fun openEdgePanel() {
        interactionStateFlow.update {
            it.copy(
                isEdgePanelOpen = true,
                isDrawerOpen = false,
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                isWallpaperStyleOpen = false,
                isSeasonalStudioOpen = false,
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
                isReorderingFolders = false,
                isReorderingFavorites = false,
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
                drawerSearchQuery = "",
                isSettingsOpen = false,
                isClockSettingsOpen = false,
                isWallpaperStyleOpen = false,
                isSeasonalStudioOpen = false,
                isEdgePanelOpen = false,
                expandedFolderIds = emptySet(),
                editingWidgetKey = null,
                reorderingFolderId = null,
                isReorderingFolders = false,
                isReorderingFavorites = false,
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
            it.copy(
                editingWidgetKey = widgetKey,
                isReorderingFolders = false,
                isReorderingFavorites = false,
            )
        }
    }

    fun enterHomeLayoutEditMode() {
        val prefs = uiState.value.preferences
        val targetWidgetKey = when {
            prefs.showBuiltInClock || prefs.showBuiltInWeather || prefs.builtInHeaderStackedPages.isNotEmpty() ->
                BUILTIN_HEADER_WIDGET_KEY
            prefs.headerWidgets.isNotEmpty() -> "header_${prefs.headerWidgets.first().id}"
            else -> null
        }
        interactionStateFlow.update {
            it.copy(
                isSettingsOpen = false,
                isDrawerOpen = false,
                isClockSettingsOpen = false,
                isWallpaperStyleOpen = false,
                isSeasonalStudioOpen = false,
                isEdgePanelOpen = false,
                expandedFolderIds = emptySet(),
                editingWidgetKey = targetWidgetKey,
                isReorderingFolders = false,
                isReorderingFavorites = false,
                shadeStage = 0,
            )
        }
    }

    fun exitWidgetEditMode() {
        interactionStateFlow.update {
            it.copy(editingWidgetKey = null)
        }
    }

    fun updateDrawerSearchQuery(query: String) {
        interactionStateFlow.update { it.copy(drawerSearchQuery = query) }
    }

    fun updateDrawerProfileFilter(filter: DrawerProfileFilter) {
        interactionStateFlow.update { it.copy(drawerProfileFilter = filter) }
    }

    fun openSettings() {
        interactionStateFlow.update {
            it.copy(
                isSettingsOpen = true,
                isClockSettingsOpen = false,
                isWallpaperStyleOpen = false,
                isSeasonalStudioOpen = false,
                isDrawerOpen = false,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                reorderingFolderId = null,
                isReorderingFolders = false,
                isReorderingFavorites = false,
            )
        }
    }

    fun closeSettings() {
        interactionStateFlow.update { it.copy(isSettingsOpen = false) }
    }

    fun openClockSettings() {
        interactionStateFlow.update {
            it.copy(isClockSettingsOpen = true, editingWidgetKey = null)
        }
    }

    fun closeClockSettings() {
        interactionStateFlow.update { it.copy(isClockSettingsOpen = false) }
    }

    fun openWallpaperStyle() {
        refreshLiveWallpaperStatus()
        interactionStateFlow.update {
            it.copy(
                isWallpaperStyleOpen = true,
                isSeasonalStudioOpen = false,
                isSettingsOpen = false,
                isDrawerOpen = false,
                isClockSettingsOpen = false,
                isEdgePanelOpen = false,
                editingWidgetKey = null,
                shadeStage = 0,
            )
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

    fun openSeasonalStudio() {
        interactionStateFlow.update {
            it.copy(
                isSeasonalStudioOpen = true,
                isWallpaperStyleOpen = false,
                pendingWallpaperDraft = null,
            )
        }
    }

    fun closeSeasonalStudio() {
        interactionStateFlow.update {
            it.copy(
                isSeasonalStudioOpen = false,
                isWallpaperStyleOpen = true,
            )
        }
    }

    fun refreshLiveWallpaperStatus() {
        viewModelScope.launch {
            val active = withContext(Dispatchers.Default) {
                WallpaperMediaManager.isVeilLiveWallpaperActive(appContext)
            }
            interactionStateFlow.update { it.copy(isVeilLiveWallpaperActive = active) }
        }
    }

    fun pickPhotoForWallpaper(uri: Uri) {
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val draft = WallpaperMediaManager.importPhotoDraft(appContext, uri)
            if (draft != null) {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        pendingWallpaperDraft = draft,
                    )
                }
            } else {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        statusMessage = appContext.getString(R.string.wallpaper_status_import_error),
                    )
                }
            }
        }
    }

    fun pickVideoForWallpaper(uri: Uri) {
        viewModelScope.launch {
            interactionStateFlow.update { it.copy(isWallpaperBusy = true) }
            val draft = WallpaperMediaManager.importVideoDraft(appContext, uri)
            if (draft != null) {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        pendingWallpaperDraft = draft,
                    )
                }
            } else {
                interactionStateFlow.update {
                    it.copy(
                        isWallpaperBusy = false,
                        statusMessage = appContext.getString(R.string.wallpaper_status_import_error),
                    )
                }
            }
        }
    }

    fun onStudioVideoWallpaperReady(draft: PendingWallpaperDraft) {
        interactionStateFlow.update {
            it.copy(
                isSeasonalStudioOpen = false,
                isWallpaperStyleOpen = true,
                pendingWallpaperDraft = draft,
                isWallpaperBusy = false,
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
                    seasonalConfig = draft.seasonalConfig?.copy(fitMode = nextFit),
                ),
            )
        }
    }

    fun discardPendingWallpaperDraft() {
        interactionStateFlow.update { it.copy(pendingWallpaperDraft = null) }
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

    fun setShowBuiltInClock(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowBuiltInClock(show) }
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
            prefsRepository.setClockSettings(
                clockStyleId = clockStyleId,
                showAlarm = showAlarm,
                showBattery = showBattery,
            )
        }
    }

    fun setClockFontScales(
        primaryScale: Float,
        secondaryScale: Float,
    ) {
        viewModelScope.launch {
            prefsRepository.setClockFontScales(
                primaryScale = primaryScale,
                secondaryScale = secondaryScale,
            )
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

    fun setHeaderTopOffsetDp(offsetDp: Float) {
        viewModelScope.launch { prefsRepository.setHeaderTopOffsetDp(offsetDp) }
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

    fun setFolderSectionOffsetDp(offsetDp: Float) {
        viewModelScope.launch { prefsRepository.setFolderSectionOffsetDp(offsetDp) }
    }

    fun setShowMusicPlayerOnHome(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowMusicPlayerOnHome(show) }
    }

    fun setMusicPlayerPosition(xDp: Float, yDp: Float) {
        viewModelScope.launch { prefsRepository.setMusicPlayerPosition(xDp, yDp) }
    }

    fun setMusicAppKey(componentKey: String?) {
        viewModelScope.launch { prefsRepository.setMusicAppKey(componentKey) }
    }

    fun addHeaderBuiltInWidget(
        builtInId: String,
        label: String,
        offsetXdp: Float = 0f,
        offsetYdp: Float = 0f,
    ) {
        viewModelScope.launch {
            val defaultY = if (offsetYdp > 0f) {
                offsetYdp
            } else {
                220f + uiState.value.preferences.headerWidgets.size * 116f
            }
            prefsRepository.addHeaderWidget(
                WidgetSlotConfig(
                    id = "w_${UUID.randomUUID()}",
                    type = WidgetSlotConfig.TYPE_BUILTIN,
                    builtInId = builtInId,
                    label = label,
                    offsetXdp = offsetXdp,
                    offsetYdp = defaultY,
                ),
            )
        }
    }

    fun addHeaderAppWidget(
        appWidgetId: Int,
        label: String,
        minHeightDp: Int,
        offsetXdp: Float = 0f,
        offsetYdp: Float = 0f,
    ) {
        viewModelScope.launch {
            val defaultY = if (offsetYdp > 0f) {
                offsetYdp
            } else {
                220f + uiState.value.preferences.headerWidgets.size * 116f
            }
            prefsRepository.addHeaderWidget(
                WidgetSlotConfig(
                    id = "w_${UUID.randomUUID()}",
                    type = WidgetSlotConfig.TYPE_APPWIDGET,
                    appWidgetId = appWidgetId,
                    label = label,
                    minHeightDp = minHeightDp,
                    offsetXdp = offsetXdp,
                    offsetYdp = defaultY,
                ),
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
        val prefs = uiState.value.preferences
        val allHomePages = buildList {
            addAll(prefs.builtInHeaderStackedPages)
            prefs.headerWidgets.forEach { addAll(it.resolvedPages()) }
        }
        return allHomePages.any { page ->
            when {
                builtInId != null && page.type == WidgetSlotConfig.TYPE_BUILTIN ->
                    page.builtInId == builtInId
                providerComponent != null && page.type == WidgetSlotConfig.TYPE_APPWIDGET && page.appWidgetId > 0 ->
                    widgetHost.getAppWidgetInfo(page.appWidgetId)?.provider == providerComponent
                else -> false
            }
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

    fun setShowAppLabels(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowAppLabels(show) }
    }

    fun setShowFolderLabels(show: Boolean) {
        viewModelScope.launch { prefsRepository.setShowFolderLabels(show) }
    }

    fun setFolderPopupLayout(layout: String) {
        viewModelScope.launch { prefsRepository.setFolderPopupLayout(layout) }
    }

    fun setFolderPopupTileColumns(columns: Int) {
        viewModelScope.launch { prefsRepository.setFolderPopupTileColumns(columns) }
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

    fun setListAlignment(alignment: String) {
        viewModelScope.launch { prefsRepository.setListAlignment(alignment) }
    }

    fun setFolderIconColorOverride(mode: String) {
        viewModelScope.launch { prefsRepository.setFolderIconColorOverride(mode) }
    }

    fun setGlobalFolderColorArgb(argb: Long?) {
        viewModelScope.launch { prefsRepository.setGlobalFolderColorArgb(argb) }
    }

    fun setAppIconColorArgb(argb: Long?) {
        viewModelScope.launch { prefsRepository.setAppIconColorArgb(argb) }
    }

    fun setLabelFontColorArgb(argb: Long?) {
        viewModelScope.launch { prefsRepository.setLabelFontColorArgb(argb) }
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

    fun moveFavorite(componentKey: String, delta: Int) {
        viewModelScope.launch { prefsRepository.moveFavorite(componentKey, delta) }
    }

    fun moveFolderApp(folderId: String, componentKey: String, delta: Int) {
        viewModelScope.launch { prefsRepository.moveFolderApp(folderId, componentKey, delta) }
    }

    fun setMenuIconScale(scale: Float) {
        viewModelScope.launch { prefsRepository.setMenuIconScale(scale) }
    }

    fun setIconStyle(useMonochrome: Boolean, iconPackPackage: String?) {
        viewModelScope.launch { prefsRepository.setIconStyle(useMonochrome, iconPackPackage) }
    }

    fun setUseMonochromeIcons(useMonochrome: Boolean) {
        viewModelScope.launch { prefsRepository.setUseMonochromeIcons(useMonochrome) }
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

    fun setHeaderFontScale(scale: Float) {
        viewModelScope.launch { prefsRepository.setHeaderFontScale(scale) }
    }

    fun setUseFahrenheit(useFahrenheit: Boolean) {
        viewModelScope.launch { prefsRepository.setUseFahrenheit(useFahrenheit) }
    }

    fun setShowNotificationDots(show: Boolean) {
        viewModelScope.launch {
            prefsRepository.setShowNotificationDots(show)
        }
    }

    fun setNotificationPreviewPrivacy(mode: String) {
        viewModelScope.launch { prefsRepository.setNotificationPreviewPrivacy(mode) }
    }

    fun setDynamicWallpaperAccent(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setDynamicWallpaperAccent(enabled) }
    }

    fun setAutoOpenDrawerKeyboard(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAutoOpenDrawerKeyboard(enabled) }
    }

    fun clearAlertsForFolder(folderId: String) {
        viewModelScope.launch {
            val folderBadgeKeys = uiState.value.homeFolders
                .firstOrNull { it.folder.id == folderId }
                ?.apps
                ?.map { it.badgeKey() }
                ?.toSet()
                .orEmpty()
            if (folderBadgeKeys.isNotEmpty()) {
                prefsRepository.clearAppsUnreadBatch(folderBadgeKeys)
            }
        }
    }

    fun dismissAppAlert(badgeKey: String) {
        viewModelScope.launch {
            prefsRepository.clearAppUnread(badgeKey)
        }
    }

    fun clearAllAlerts() {
        viewModelScope.launch {
            prefsRepository.clearAllUnread()
        }
    }

    fun setFavoriteApps(keys: List<String>) {
        viewModelScope.launch { prefsRepository.setFavorites(keys) }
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

    fun setDualButtonIconKey(iconKey: String) {
        viewModelScope.launch { prefsRepository.setDualButtonIconKey(iconKey) }
    }

    fun setActionButtonHorizontalBias(bias: Float) {
        viewModelScope.launch { prefsRepository.setActionButtonHorizontalBias(bias) }
    }

    fun setActionButtonDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setActionButtonDynamicColor(enabled) }
    }

    fun setActionButtonColorArgb(argb: Long?) {
        viewModelScope.launch {
            prefsRepository.setActionButtonColorArgb(argb)
            prefsRepository.setActionButtonDynamicColor(false)
        }
    }

    fun setActionButtonIconColorArgb(argb: Long?) {
        viewModelScope.launch { prefsRepository.setActionButtonIconColorArgb(argb) }
    }

    fun setEdgePanelEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setEdgePanelEnabled(enabled)
            if (!enabled) {
                interactionStateFlow.update { it.copy(isEdgePanelOpen = false) }
            }
        }
    }

    fun setEdgePanelAutoHideIdle(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setEdgePanelAutoHideIdle(enabled) }
    }

    fun setEdgePanelShowOverApps(showOverApps: Boolean) {
        viewModelScope.launch { prefsRepository.setEdgePanelShowOverApps(showOverApps) }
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

    fun setEdgePanelHandleOpacity(opacity: Float) {
        viewModelScope.launch { prefsRepository.setEdgePanelHandleOpacity(opacity) }
    }

    fun setEdgePanelApps(keys: List<String>) {
        viewModelScope.launch { prefsRepository.setEdgePanelAppKeys(keys) }
    }

    fun addEdgePanelApp(componentKey: String) {
        viewModelScope.launch { prefsRepository.addEdgePanelAppKey(componentKey) }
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
}
