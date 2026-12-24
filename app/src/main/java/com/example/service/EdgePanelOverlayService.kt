package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.data.IconPackRepository
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppItem
import com.example.model.EdgePanelDefaults
import com.example.model.LauncherPreferences
import com.example.ui.components.EdgePanelCard
import com.example.ui.components.EdgePanelTriggerPillBox
import com.example.ui.components.MiniGlassSmokeOrb
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.LocalWallpaperTint
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveActiveVeilTheme
import com.example.ui.theme.resolveVeilSurfaceVisuals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class OverlayRenderState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val edgePanelApps: List<AppItem> = emptyList(),
    val appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    val unreadBadgeKeys: Set<String> = emptySet(),
    val isBedtimeNotificationActive: Boolean = false,
)

class EdgePanelOverlayService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    companion object {
        private const val CHANNEL_ID = "veil_edge_panel_overlay"
        private const val NOTIFICATION_ID = 4107
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private var powerManager: PowerManager? = null
    private lateinit var prefsRepository: LauncherPreferencesRepository
    private lateinit var appsRepository: InstalledAppsRepository
    private lateinit var iconPackRepository: IconPackRepository

    private var rootContainer: OverlayRootContainer? = null
    private var rootComposeView: ComposeView? = null
    private var containerLayoutChangeListener: View.OnLayoutChangeListener? = null
    private var currentLayoutParams: WindowManager.LayoutParams? = null
    private var miniSearchOrbContainer: FrameLayout? = null
    private var miniSearchOrbComposeView: ComposeView? = null
    private var miniSearchOrbLayoutParams: WindowManager.LayoutParams? = null
    private var hasLoadedPreferences: Boolean = false
    private var interactiveWorkJob: Job? = null
    private var isScreenReceiverRegistered: Boolean = false
    @Volatile private var isScreenInteractive: Boolean = true

    private var cachedInstalledApps: List<AppItem> = emptyList()
    private var cachedPackIconsKey: Triple<String?, Map<String, *>, List<String>>? = null
    private var cachedPackIcons: Map<String, ImageBitmap> = emptyMap()

    private val isScreenInteractiveFlow = MutableStateFlow(true)
    private val isExpandedFlow = MutableStateFlow(false)
    private val configChangeTickFlow = MutableStateFlow(0)
    private val expandedBlurDpFlow = MutableStateFlow(0f)
    private val latestPreferencesFlow = MutableStateFlow(LauncherPreferences())
    private val renderStateFlow = MutableStateFlow(OverlayRenderState())

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    pauseForScreenOff()
                }
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    if (powerManager?.isInteractive != false) {
                        resumeForInteractiveScreen()
                    } else {
                        pauseForScreenOff()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        prefsRepository = LauncherPreferencesRepository(applicationContext)
        appsRepository = InstalledAppsRepository(applicationContext)
        iconPackRepository = IconPackRepository(applicationContext)

        ensureForegroundStarted()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        isScreenInteractive = powerManager?.isInteractive != false
        isScreenInteractiveFlow.value = isScreenInteractive

        registerScreenStateReceiver()

        if (isScreenInteractive) {
            resumeForInteractiveScreen()
        } else {
            pauseForScreenOff()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundStarted()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        registerScreenStateReceiver()
        if (powerManager?.isInteractive != false) {
            resumeForInteractiveScreen()
        } else {
            pauseForScreenOff()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configChangeTickFlow.value = configChangeTickFlow.value + 1
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterScreenStateReceiver()
        stopInteractiveWork()
        detachOverlayWindow()
        detachMiniSearchOrbWindow()
        transitionLifecycleToPaused()
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerScreenStateReceiver() {
        if (isScreenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            isScreenReceiverRegistered = true
        }
    }

    private fun unregisterScreenStateReceiver() {
        if (!isScreenReceiverRegistered) return
        runCatching { unregisterReceiver(screenStateReceiver) }
        isScreenReceiverRegistered = false
    }

    private fun pauseForScreenOff() {
        isScreenInteractive = false
        isScreenInteractiveFlow.value = false
        if (isExpandedFlow.value) {
            isExpandedFlow.value = false
            rootContainer?.let { syncSystemGestureExclusion(it, expanded = false) }
        }
        stopInteractiveWork()
        rootContainer?.visibility = View.GONE
        miniSearchOrbContainer?.visibility = View.GONE
        transitionLifecycleToPaused()
    }

    private fun resumeForInteractiveScreen() {
        if (powerManager?.isInteractive == false) {
            pauseForScreenOff()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        isScreenInteractive = true
        isScreenInteractiveFlow.value = true
        transitionLifecycleToResumed()
        startInteractiveWork()
        if (hasLoadedPreferences) {
            syncOverlayWindows(
                prefs = latestPreferencesFlow.value,
                expanded = isExpandedFlow.value,
                blurRadiusDp = expandedBlurDpFlow.value,
            )
        }
    }

    private fun transitionLifecycleToPaused() {
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    private fun transitionLifecycleToResumed() {
        if (lifecycleRegistry.currentState == Lifecycle.State.DESTROYED) return
        if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    private fun startInteractiveWork() {
        if (!isScreenInteractive) return
        if (interactiveWorkJob?.isActive == true) return

        interactiveWorkJob = serviceScope.launch {
            val installedAppsFlow = appsRepository.observeInstalledApps()
                .stateIn(this, SharingStarted.WhileSubscribed(0L), cachedInstalledApps)

            launch {
                installedAppsFlow.collect { apps ->
                    if (apps.isNotEmpty() || cachedInstalledApps.isEmpty()) {
                        cachedInstalledApps = apps
                    }
                }
            }

            val appPackIconsFlow = combine(
                installedAppsFlow,
                prefsRepository.preferencesFlow.map { it.iconPackPackage }.distinctUntilChanged(),
                prefsRepository.preferencesFlow.map { it.customAppIcons }.distinctUntilChanged(),
            ) { apps, packPkg, customIcons ->
                if (apps.isEmpty()) {
                    cachedPackIcons
                } else {
                    val packKey = Triple(packPkg, customIcons, apps.map { it.componentKey })
                    if (packKey == cachedPackIconsKey) {
                        cachedPackIcons
                    } else {
                        val base = if (packPkg.isNullOrBlank()) {
                            emptyMap()
                        } else {
                            iconPackRepository.loadPackIconsForApps(packPkg, apps)
                        }
                        val resolved = if (customIcons.isEmpty()) {
                            base
                        } else {
                            val merged = base.toMutableMap()
                            customIcons.forEach { (componentKey, override) ->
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
                        cachedPackIconsKey = packKey
                        cachedPackIcons = resolved
                        resolved
                    }
                }
            }

            launch {
                combine(
                    prefsRepository.preferencesFlow,
                    installedAppsFlow,
                    appPackIconsFlow,
                    VeilNotificationListener.snapshotFlow,
                ) { prefs, rawApps, packIcons, notifSnapshot ->
                    val relabeled = rawApps.map { app ->
                        val customLabel = prefs.customAppLabels[app.componentKey]
                        if (customLabel.isNullOrBlank()) app else app.copy(label = customLabel)
                    }
                    val appByKey = relabeled.associateBy { it.componentKey }
                    val edgeApps = prefs.edgePanelAppKeys
                        .take(EdgePanelDefaults.MAX_APPS)
                        .mapNotNull { key -> appByKey[key] }
                    val unreadKeys = if (prefs.notificationsEnabled) {
                        notifSnapshot.unreadBadgeKeys
                    } else {
                        emptySet()
                    }
                    OverlayRenderState(
                        preferences = prefs,
                        edgePanelApps = edgeApps,
                        appPackIcons = packIcons,
                        unreadBadgeKeys = unreadKeys,
                        isBedtimeNotificationActive = notifSnapshot.isBedtimeNotificationActive,
                    )
                }.collect { state ->
                    renderStateFlow.value = state
                }
            }

            launch {
                combine(
                    prefsRepository.preferencesFlow,
                    isExpandedFlow,
                    configChangeTickFlow,
                    expandedBlurDpFlow,
                ) { prefs, expanded, _, blurDp ->
                    Triple(prefs, expanded, blurDp)
                }.collect { (prefs, expanded, blurDp) ->
                    hasLoadedPreferences = true
                    latestPreferencesFlow.value = prefs
                    syncOverlayWindows(prefs, expanded, blurDp)
                }
            }
        }
    }

    private fun stopInteractiveWork() {
        interactiveWorkJob?.cancel()
        interactiveWorkJob = null
    }

    private fun ensureForegroundStarted() {
        createNotificationChannelIfNeeded()
        val notification = buildForegroundNotification()
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (_: Exception) {
            // Best-effort foreground promotion if platform restricts start state
        }
    }

    private fun createNotificationChannelIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.edge_panel_service_channel_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            setSound(null, null)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildForegroundNotification(): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.edge_panel_service_notification_title))
            .setContentText(getString(R.string.edge_panel_service_notification_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun attachOverlayWindow() {
        if (rootContainer != null) return
        val initialParams = buildCollapsedLayoutParams(latestPreferencesFlow.value)
        val themedContext = ContextThemeWrapper(this, R.style.Theme_MyApplication)
        val container = OverlayRootContainer(themedContext).apply {
            visibility = if (isScreenInteractive) View.VISIBLE else View.GONE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isForceDarkAllowed = false
            }
            setViewTreeLifecycleOwner(this@EdgePanelOverlayService)
            setViewTreeViewModelStoreOwner(this@EdgePanelOverlayService)
            setViewTreeSavedStateRegistryOwner(this@EdgePanelOverlayService)
        }

        val composeView = ComposeView(themedContext).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isForceDarkAllowed = false
            }
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val interactive by isScreenInteractiveFlow.collectAsState()
                val renderState by renderStateFlow.collectAsState()
                val expanded by isExpandedFlow.collectAsState()
                val prefs = renderState.preferences
                var wallpaperRefreshTick by remember { mutableIntStateOf(0) }

                LaunchedEffect(prefs.homeWallpaperSpec.updatedAtMs) {
                    if (prefs.homeWallpaperSpec.updatedAtMs > 0L) {
                        wallpaperRefreshTick++
                    }
                }

                MyApplicationTheme(
                    surfaceStyle = prefs.surfaceStyle,
                    adaptiveNightContrastEnabled = prefs.adaptiveNightContrastEnabled,
                    adaptiveContrastBrightnessThresholdPercent = prefs.adaptiveContrastBrightnessThresholdPercent,
                    globalFontFamily = prefs.globalFontFamily,
                    globalFontScale = prefs.globalFontScale,
                    externalRefreshSignal = wallpaperRefreshTick,
                ) {
                    val baseAdaptive = LocalAdaptiveContrast.current
                    val effectiveAdaptive = remember(
                        baseAdaptive,
                        renderState.isBedtimeNotificationActive,
                        prefs.adaptiveNightContrastEnabled,
                    ) {
                        if (renderState.isBedtimeNotificationActive && !baseAdaptive.isDimOrBedtime) {
                            baseAdaptive.copy(
                                isDimOrBedtime = true,
                                dimLiftFactor = if (prefs.adaptiveNightContrastEnabled) 1.0f else 0f,
                                adaptiveNightContrastEnabled = prefs.adaptiveNightContrastEnabled,
                            )
                        } else {
                            baseAdaptive
                        }
                    }
                    val wallpaperTint = LocalWallpaperTint.current
                    val resolvedVeilTheme = remember(
                        prefs.activeThemeId,
                        prefs.customThemes,
                        prefs.activeThemeMasterEdits,
                        prefs.folderPopupOpacity,
                        prefs.clockGlassOpacity,
                        effectiveAdaptive.wallpaperLuminance,
                        wallpaperTint,
                    ) {
                        resolveActiveVeilTheme(
                            preferences = prefs,
                            wallpaperLuminance = effectiveAdaptive.wallpaperLuminance,
                            wallpaperAccentArgb = wallpaperTint.toArgb().toLong() and 0xFFFFFFFFL,
                        )
                    }
                    val handleVisuals = remember(resolvedVeilTheme, effectiveAdaptive) {
                        resolveVeilSurfaceVisuals(
                            theme = resolvedVeilTheme,
                            tier = VeilSurfaceTier.SUBTLE,
                            componentKey = VeilComponentKeys.EDGE_DRAWER,
                            wallpaperLuminance = effectiveAdaptive.wallpaperLuminance,
                            isAdaptiveNightActive = effectiveAdaptive.isOverrideActive,
                        )
                    }
                    val expandedPopOutVisuals = remember(resolvedVeilTheme, effectiveAdaptive) {
                        resolveVeilSurfaceVisuals(
                            theme = resolvedVeilTheme,
                            tier = VeilSurfaceTier.ELEVATED,
                            componentKey = VeilComponentKeys.EDGE_DRAWER,
                            wallpaperLuminance = effectiveAdaptive.wallpaperLuminance,
                            isAdaptiveNightActive = effectiveAdaptive.isOverrideActive,
                        )
                    }

                    LaunchedEffect(expandedPopOutVisuals.safeBlurRadiusDp) {
                        expandedBlurDpFlow.value = expandedPopOutVisuals.safeBlurRadiusDp
                    }

                    CompositionLocalProvider(
                        LocalAdaptiveContrast provides effectiveAdaptive,
                        LocalVeilTheme provides resolvedVeilTheme,
                    ) {
                        val accentColor = Color(resolvedVeilTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)
                        val density = LocalDensity.current
                        val swipeLeftThresholdPx = with(density) { 16.dp.toPx() }
                        val handleCd = stringResource(R.string.edge_panel_handle_cd)

                        if (!expanded) {
                            var localTouchTick by remember { mutableIntStateOf(0) }
                            var isIdleFaded by remember { mutableStateOf(false) }

                            LaunchedEffect(interactive, prefs.edgePanelAutoHideIdle, expanded, localTouchTick) {
                                isIdleFaded = false
                                if (interactive && prefs.edgePanelAutoHideIdle && !expanded) {
                                    delay(3_000L)
                                    isIdleFaded = true
                                }
                            }

                            val baseHandleOpacity = handleVisuals.spec.opacity.coerceAtLeast(0.05f)
                            val targetAlpha = if (prefs.edgePanelAutoHideIdle && isIdleFaded) {
                                (0.05f / baseHandleOpacity).coerceIn(0.06f, 1f)
                            } else {
                                1f
                            }
                            val animatedAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = resolvedVeilTheme.motion.settle.toAnimationSpec(),
                                label = "overlay_edge_handle_alpha",
                            )
                            val clampedWidthDp = prefs.edgePanelHandleWidthDp.coerceIn(
                                EdgePanelDefaults.MIN_HANDLE_WIDTH_DP,
                                EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
                            )

                            EdgePanelTriggerPillBox(
                                handleWidthDp = clampedWidthDp,
                                animatedAlpha = animatedAlpha,
                                accentColor = accentColor,
                                handleContentDescription = handleCd,
                                swipeLeftThresholdPx = swipeLeftThresholdPx,
                                onTouchDown = { localTouchTick++ },
                                onOpenEdgePanel = { expandToPanel() },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            var panelVisible by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                panelVisible = true
                            }
                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            ) {
                                AnimatedVisibility(
                                    visible = panelVisible,
                                    enter = slideInHorizontally(
                                        initialOffsetX = { it },
                                        animationSpec = resolvedVeilTheme.motion.fluid.toAnimationSpec(),
                                    ) + fadeIn(animationSpec = resolvedVeilTheme.motion.snappy.toAnimationSpec()),
                                    exit = slideOutHorizontally(
                                        targetOffsetX = { it },
                                        animationSpec = resolvedVeilTheme.motion.snappy.toAnimationSpec(),
                                    ) + fadeOut(animationSpec = resolvedVeilTheme.motion.snappy.toAnimationSpec()),
                                ) {
                                    EdgePanelCard(
                                        isActive = true,
                                        apps = renderState.edgePanelApps,
                                        useMonochromeIcons = prefs.useMonochromeIcons,
                                        appIconColorArgb = prefs.appIconColorArgb,
                                        appPackIcons = renderState.appPackIcons,
                                        showNotificationDots = prefs.notificationsEnabled,
                                        unreadBadgeKeys = renderState.unreadBadgeKeys,
                                        useInlineClearConfirm = true,
                                        onDismiss = { collapseToHandle() },
                                        onLaunchApp = { app ->
                                            collapseToHandle()
                                            appsRepository.launchApp(app)
                                        },
                                        onRequestAddApps = {
                                            collapseToHandle()
                                            openAppPickerInMainActivity()
                                        },
                                        onRemoveApp = { componentKey ->
                                            serviceScope.launch {
                                                prefsRepository.removeEdgePanelAppKey(componentKey)
                                            }
                                        },
                                        onReorderApps = { orderedKeys ->
                                            serviceScope.launch {
                                                prefsRepository.reorderEdgePanelAppKeys(orderedKeys)
                                            }
                                        },
                                        onClearAllApps = {
                                            serviceScope.launch {
                                                prefsRepository.clearEdgePanelAppKeys()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val layoutListener = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            syncSystemGestureExclusion(view, isExpandedFlow.value)
        }
        container.addOnLayoutChangeListener(layoutListener)

        val added = runCatching {
            windowManager.addView(container, initialParams)
            true
        }.getOrDefault(false)

        if (added) {
            rootContainer = container
            rootComposeView = composeView
            containerLayoutChangeListener = layoutListener
            currentLayoutParams = initialParams
            syncSystemGestureExclusion(container, expanded = false)
        } else {
            composeView.disposeComposition()
            container.removeAllViews()
            container.removeOnLayoutChangeListener(layoutListener)
        }
    }

    private fun detachOverlayWindow() {
        val container = rootContainer ?: return
        val composeView = rootComposeView
        containerLayoutChangeListener?.let { container.removeOnLayoutChangeListener(it) }
        containerLayoutChangeListener = null
        rootContainer = null
        rootComposeView = null
        currentLayoutParams = null
        composeView?.disposeComposition()
        container.removeAllViews()
        runCatching {
            if (container.isAttachedToWindow) {
                windowManager.removeView(container)
            }
        }
    }

    private fun syncOverlayWindows(
        prefs: LauncherPreferences,
        expanded: Boolean,
        blurRadiusDp: Float,
    ) {
        val canDraw = Settings.canDrawOverlays(this)
        val wantEdgePanel = prefs.edgePanelEnabled && canDraw
        val wantMiniOrb = prefs.miniSearchOrbEnabled && canDraw
        if (!wantEdgePanel && !wantMiniOrb) {
            detachOverlayWindow()
            detachMiniSearchOrbWindow()
            stopSelf()
            return
        }

        if (wantEdgePanel) {
            if (rootContainer == null && isScreenInteractive) {
                attachOverlayWindow()
            }
            if (isScreenInteractive) {
                rootContainer?.visibility = View.VISIBLE
                updateOverlayWindowLayout(prefs, expanded, blurRadiusDp)
            }
        } else {
            isExpandedFlow.value = false
            detachOverlayWindow()
        }

        if (wantMiniOrb) {
            if (miniSearchOrbContainer == null && isScreenInteractive) {
                attachMiniSearchOrbWindow(prefs)
            }
            if (isScreenInteractive) {
                miniSearchOrbContainer?.visibility = View.VISIBLE
                updateMiniSearchOrbWindowLayout(prefs)
            }
        } else {
            detachMiniSearchOrbWindow()
        }
    }

    private fun attachMiniSearchOrbWindow(prefs: LauncherPreferences) {
        if (miniSearchOrbContainer != null) return
        val initialParams = buildMiniSearchOrbLayoutParams(prefs)
        val themedContext = ContextThemeWrapper(this, R.style.Theme_MyApplication)
        val container = FrameLayout(themedContext).apply {
            visibility = if (isScreenInteractive) View.VISIBLE else View.GONE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isForceDarkAllowed = false
            }
            setViewTreeLifecycleOwner(this@EdgePanelOverlayService)
            setViewTreeViewModelStoreOwner(this@EdgePanelOverlayService)
            setViewTreeSavedStateRegistryOwner(this@EdgePanelOverlayService)
        }

        val composeView = ComposeView(themedContext).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isForceDarkAllowed = false
            }
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val renderState by renderStateFlow.collectAsState()
                val currentPrefs = renderState.preferences
                var wallpaperRefreshTick by remember { mutableIntStateOf(0) }

                LaunchedEffect(currentPrefs.homeWallpaperSpec.updatedAtMs) {
                    if (currentPrefs.homeWallpaperSpec.updatedAtMs > 0L) {
                        wallpaperRefreshTick++
                    }
                }

                MyApplicationTheme(
                    surfaceStyle = currentPrefs.surfaceStyle,
                    adaptiveNightContrastEnabled = currentPrefs.adaptiveNightContrastEnabled,
                    adaptiveContrastBrightnessThresholdPercent = currentPrefs.adaptiveContrastBrightnessThresholdPercent,
                    globalFontFamily = currentPrefs.globalFontFamily,
                    globalFontScale = currentPrefs.globalFontScale,
                    externalRefreshSignal = wallpaperRefreshTick,
                ) {
                    val baseAdaptive = LocalAdaptiveContrast.current
                    val effectiveAdaptive = remember(
                        baseAdaptive,
                        renderState.isBedtimeNotificationActive,
                        currentPrefs.adaptiveNightContrastEnabled,
                    ) {
                        if (renderState.isBedtimeNotificationActive && !baseAdaptive.isDimOrBedtime) {
                            baseAdaptive.copy(
                                isDimOrBedtime = true,
                                dimLiftFactor = if (currentPrefs.adaptiveNightContrastEnabled) 1.0f else 0f,
                                adaptiveNightContrastEnabled = currentPrefs.adaptiveNightContrastEnabled,
                            )
                        } else {
                            baseAdaptive
                        }
                    }

                    CompositionLocalProvider(LocalAdaptiveContrast provides effectiveAdaptive) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            MiniGlassSmokeOrb(
                                contentDescription = stringResource(R.string.cd_mini_search_orb),
                                onClick = { openQuickSearchInMainActivity() },
                            )
                        }
                    }
                }
            }
        }

        container.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val added = runCatching {
            windowManager.addView(container, initialParams)
            true
        }.getOrDefault(false)

        if (added) {
            miniSearchOrbContainer = container
            miniSearchOrbComposeView = composeView
            miniSearchOrbLayoutParams = initialParams
        } else {
            composeView.disposeComposition()
            container.removeAllViews()
        }
    }

    private fun detachMiniSearchOrbWindow() {
        val container = miniSearchOrbContainer ?: return
        val composeView = miniSearchOrbComposeView
        miniSearchOrbContainer = null
        miniSearchOrbComposeView = null
        miniSearchOrbLayoutParams = null
        composeView?.disposeComposition()
        container.removeAllViews()
        runCatching {
            if (container.isAttachedToWindow) {
                windowManager.removeView(container)
            }
        }
    }

    private fun updateMiniSearchOrbWindowLayout(prefs: LauncherPreferences) {
        val container = miniSearchOrbContainer ?: return
        val nextParams = buildMiniSearchOrbLayoutParams(prefs)
        val prev = miniSearchOrbLayoutParams
        val unchanged = prev != null &&
            prev.x == nextParams.x &&
            prev.y == nextParams.y &&
            prev.width == nextParams.width &&
            prev.height == nextParams.height
        if (unchanged) return
        miniSearchOrbLayoutParams = nextParams
        runCatching {
            if (container.isAttachedToWindow) {
                windowManager.updateViewLayout(container, nextParams)
            }
        }
    }

    private fun openQuickSearchInMainActivity() {
        val searchIntent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_QUICK_SEARCH
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        runCatching { startActivity(searchIntent) }
    }

    private fun expandToPanel() {
        if (isExpandedFlow.value) return
        isExpandedFlow.value = true
        rootContainer?.let { syncSystemGestureExclusion(it, expanded = true) }
        updateOverlayWindowLayout(latestPreferencesFlow.value, expanded = true)
        rootContainer?.requestFocus()
    }

    private fun collapseToHandle() {
        if (!isExpandedFlow.value) return
        isExpandedFlow.value = false
        updateOverlayWindowLayout(latestPreferencesFlow.value, expanded = false)
        rootContainer?.let { syncSystemGestureExclusion(it, expanded = false) }
    }

    private fun openAppPickerInMainActivity() {
        val pickerIntent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_EDGE_PANEL_PICKER
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        runCatching { startActivity(pickerIntent) }
    }

    private fun updateOverlayWindowLayout(
        prefs: LauncherPreferences,
        expanded: Boolean,
        blurRadiusDp: Float = expandedBlurDpFlow.value,
    ) {
        val container = rootContainer ?: return
        val nextParams = if (expanded) {
            buildExpandedLayoutParams(blurRadiusDp)
        } else {
            buildCollapsedLayoutParams(prefs)
        }
        currentLayoutParams = nextParams
        syncSystemGestureExclusion(container, expanded)
        runCatching {
            if (container.isAttachedToWindow) {
                windowManager.updateViewLayout(container, nextParams)
            }
        }
    }

    private fun syncSystemGestureExclusion(view: View, expanded: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        view.systemGestureExclusionRects = if (expanded || view.width <= 0 || view.height <= 0) {
            emptyList()
        } else {
            listOf(AndroidRect(0, 0, view.width, view.height))
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun buildCollapsedLayoutParams(prefs: LauncherPreferences): WindowManager.LayoutParams {
        val widthDp = prefs.edgePanelHandleWidthDp.coerceIn(
            EdgePanelDefaults.MIN_HANDLE_WIDTH_DP,
            EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
        )
        val heightFraction = prefs.edgePanelHandleHeightFraction.coerceIn(
            EdgePanelDefaults.MIN_HANDLE_HEIGHT_FRACTION,
            EdgePanelDefaults.MAX_HANDLE_HEIGHT_FRACTION,
        )
        val offsetYFraction = prefs.edgePanelHandleOffsetYFraction.coerceIn(
            EdgePanelDefaults.MIN_HANDLE_OFFSET_Y_FRACTION,
            EdgePanelDefaults.MAX_HANDLE_OFFSET_Y_FRACTION,
        )

        val (topInsetPx, usableHeightPx) = computeVerticalBounds()
        val handleWidthPx = dpToPx(widthDp)
        val handleHeightPx = (usableHeightPx * heightFraction).roundToInt().coerceAtLeast(1)
        val maxTopRelativePx = (usableHeightPx - handleHeightPx).coerceAtLeast(0)
        val topRelativePx = ((usableHeightPx * offsetYFraction) - (handleHeightPx / 2f))
            .roundToInt()
            .coerceIn(0, maxTopRelativePx)

        return WindowManager.LayoutParams(
            handleWidthPx,
            handleHeightPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.TOP
            x = 0
            y = topInsetPx + topRelativePx
        }
    }

    private fun buildExpandedLayoutParams(blurRadiusDp: Float): WindowManager.LayoutParams {
        val enableBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            blurRadiusDp > 0.5f &&
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
        val flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            if (enableBlur) WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = if (enableBlur) dpToPx(blurRadiusDp) else 0
            }
        }
    }

    private fun buildMiniSearchOrbLayoutParams(prefs: LauncherPreferences): WindowManager.LayoutParams {
        val miniWindowPx = dpToPx(56f)
        val mainOrbPx = dpToPx(60f)
        val gapPx = dpToPx(8f)
        val (leftInsetPx, topInsetPx, rightInsetPx, bottomInsetPx, totalWidthPx, totalHeightPx) = computeScreenInsetsAndSize()

        val padLeftPx = maxOf(leftInsetPx, dpToPx(24f))
        val padRightPx = maxOf(rightInsetPx, dpToPx(24f))
        val padTopPx = maxOf(topInsetPx + dpToPx(8f), dpToPx(20f))
        val padBottomPx = bottomInsetPx + dpToPx(22f)

        val minXPx = padLeftPx
        val maxXPx = (totalWidthPx - padRightPx - mainOrbPx).coerceAtLeast(minXPx)
        val minYPx = padTopPx
        val maxYPx = (totalHeightPx - padBottomPx - mainOrbPx).coerceAtLeast(minYPx)

        val hBias = prefs.actionButtonHorizontalBias.coerceIn(0f, 1f)
        val vBias = prefs.actionButtonVerticalBias.coerceIn(0f, 1f)
        val mainOrbXPx = minXPx + ((maxXPx - minXPx) * hBias).roundToInt()
        val mainOrbYPx = minYPx + ((maxYPx - minYPx) * vBias).roundToInt()

        val rawMiniX = if (hBias >= 0.5f) {
            mainOrbXPx - miniWindowPx - gapPx
        } else {
            mainOrbXPx + mainOrbPx + gapPx
        }
        val rawMiniY = mainOrbYPx + ((mainOrbPx - miniWindowPx) / 2)

        val clampedX = rawMiniX.coerceIn(leftInsetPx, (totalWidthPx - rightInsetPx - miniWindowPx).coerceAtLeast(leftInsetPx))
        val clampedY = rawMiniY.coerceIn(topInsetPx, (totalHeightPx - bottomInsetPx - miniWindowPx).coerceAtLeast(topInsetPx))

        return WindowManager.LayoutParams(
            miniWindowPx,
            miniWindowPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = clampedX
            y = clampedY
        }
    }

    private data class OverlayBounds(
        val leftInsetPx: Int,
        val topInsetPx: Int,
        val rightInsetPx: Int,
        val bottomInsetPx: Int,
        val totalWidthPx: Int,
        val totalHeightPx: Int,
    )

    private fun computeScreenInsetsAndSize(): OverlayBounds {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
            return OverlayBounds(
                leftInsetPx = insets.left,
                topInsetPx = insets.top,
                rightInsetPx = insets.right,
                bottomInsetPx = insets.bottom,
                totalWidthPx = metrics.bounds.width().coerceAtLeast(dpToPx(240f)),
                totalHeightPx = metrics.bounds.height().coerceAtLeast(dpToPx(240f)),
            )
        }
        return OverlayBounds(
            leftInsetPx = 0,
            topInsetPx = 0,
            rightInsetPx = 0,
            bottomInsetPx = 0,
            totalWidthPx = resources.displayMetrics.widthPixels.coerceAtLeast(dpToPx(240f)),
            totalHeightPx = resources.displayMetrics.heightPixels.coerceAtLeast(dpToPx(240f)),
        )
    }

    private fun computeVerticalBounds(): Pair<Int, Int> {
        val bounds = computeScreenInsetsAndSize()
        val usableHeight = (bounds.totalHeightPx - bounds.topInsetPx - bounds.bottomInsetPx).coerceAtLeast(dpToPx(240f))
        return bounds.topInsetPx to usableHeight
    }

    private fun dpToPx(dp: Float): Int =
        (dp * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)

    private inner class OverlayRootContainer(context: Context) : FrameLayout(context) {
        init {
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (isExpandedFlow.value && event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    collapseToHandle()
                }
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (isExpandedFlow.value && event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                collapseToHandle()
                return true
            }
            return super.onTouchEvent(event)
        }
    }
}
