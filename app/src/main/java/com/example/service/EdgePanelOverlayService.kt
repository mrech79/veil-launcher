package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.os.IBinder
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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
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
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.resolveUnifiedSurfaceOpacity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    private lateinit var prefsRepository: LauncherPreferencesRepository
    private lateinit var appsRepository: InstalledAppsRepository
    private lateinit var iconPackRepository: IconPackRepository

    private var rootContainer: OverlayRootContainer? = null
    private var containerLayoutChangeListener: View.OnLayoutChangeListener? = null
    private var currentLayoutParams: WindowManager.LayoutParams? = null
    private val isExpandedFlow = MutableStateFlow(false)
    private val configChangeTickFlow = MutableStateFlow(0)
    private val latestPreferencesFlow = MutableStateFlow(LauncherPreferences())

    private lateinit var renderStateFlow: StateFlow<OverlayRenderState>

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefsRepository = LauncherPreferencesRepository(applicationContext)
        appsRepository = InstalledAppsRepository(applicationContext)
        iconPackRepository = IconPackRepository(applicationContext)

        ensureForegroundStarted()

        val installedAppsFlow = appsRepository.observeInstalledApps()
            .stateIn(serviceScope, SharingStarted.Eagerly, emptyList())

        val appPackIconsFlow = combine(
            installedAppsFlow,
            prefsRepository.preferencesFlow.map { it.iconPackPackage }.distinctUntilChanged(),
            prefsRepository.preferencesFlow.map { it.customAppIcons }.distinctUntilChanged(),
        ) { apps, packPkg, customIcons ->
            if (apps.isEmpty()) {
                emptyMap()
            } else {
                val base = if (packPkg.isNullOrBlank()) {
                    emptyMap()
                } else {
                    iconPackRepository.loadPackIconsForApps(packPkg, apps)
                }
                if (customIcons.isEmpty()) {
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
            }
        }.stateIn(serviceScope, SharingStarted.Eagerly, emptyMap())

        renderStateFlow = combine(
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
            val unreadKeys = if (prefs.showNotificationDots) {
                notifSnapshot.unreadBadgeKeys
            } else {
                emptySet()
            }
            OverlayRenderState(
                preferences = prefs,
                edgePanelApps = edgeApps,
                appPackIcons = packIcons,
                unreadBadgeKeys = unreadKeys,
            )
        }.stateIn(serviceScope, SharingStarted.Eagerly, OverlayRenderState())

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        if (Settings.canDrawOverlays(this)) {
            attachOverlayWindow()
        } else {
            stopSelf()
            return
        }

        serviceScope.launch {
            combine(
                prefsRepository.preferencesFlow,
                isExpandedFlow,
                configChangeTickFlow,
            ) { prefs, expanded, _ ->
                prefs to expanded
            }.collect { (prefs, expanded) ->
                latestPreferencesFlow.value = prefs
                if (!prefs.edgePanelEnabled || !Settings.canDrawOverlays(this@EdgePanelOverlayService)) {
                    stopSelf()
                    return@collect
                }
                updateOverlayWindowLayout(prefs, expanded)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundStarted()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (rootContainer == null) {
            attachOverlayWindow()
        } else {
            updateOverlayWindowLayout(latestPreferencesFlow.value, isExpandedFlow.value)
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configChangeTickFlow.value = configChangeTickFlow.value + 1
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        detachOverlayWindow()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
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
                val expanded by isExpandedFlow.collectAsState()
                val prefs = renderState.preferences

                MyApplicationTheme(
                    dynamicWallpaperAccent = prefs.dynamicWallpaperAccent,
                    surfaceStyle = prefs.surfaceStyle,
                    masterAccentColorArgb = prefs.masterAccentColorArgb,
                    adaptiveNightContrastEnabled = prefs.adaptiveNightContrastEnabled,
                    adaptiveContrastBrightnessThresholdPercent = prefs.adaptiveContrastBrightnessThresholdPercent,
                ) {
                    val accentColor = LocalVeilAccent.current
                    val adaptiveContrast = LocalAdaptiveContrast.current
                    val density = LocalDensity.current
                    val swipeLeftThresholdPx = with(density) { 16.dp.toPx() }
                    val handleCd = stringResource(R.string.edge_panel_handle_cd)

                    if (!expanded) {
                        var localTouchTick by remember { mutableIntStateOf(0) }
                        var isIdleFaded by remember { mutableStateOf(false) }

                        LaunchedEffect(prefs.edgePanelAutoHideIdle, expanded, localTouchTick) {
                            isIdleFaded = false
                            if (prefs.edgePanelAutoHideIdle && !expanded) {
                                delay(3_000L)
                                isIdleFaded = true
                            }
                        }

                        val clampedOpacity = resolveUnifiedSurfaceOpacity(
                            prefs.folderPopupOpacity,
                            adaptiveContrast,
                        )
                        val targetAlpha = if (prefs.edgePanelAutoHideIdle && isIdleFaded) {
                            val idleFloor = 0.05f
                            idleFloor.coerceAtMost(clampedOpacity.coerceAtLeast(idleFloor))
                        } else {
                            clampedOpacity
                        }
                        val animatedAlpha by animateFloatAsState(
                            targetValue = targetAlpha,
                            animationSpec = tween(durationMillis = 320),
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
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ) + fadeIn(animationSpec = tween(160)),
                                exit = slideOutHorizontally(
                                    targetOffsetX = { it },
                                    animationSpec = tween(160),
                                ) + fadeOut(animationSpec = tween(140)),
                            ) {
                                EdgePanelCard(
                                    isActive = true,
                                    apps = renderState.edgePanelApps,
                                    useMonochromeIcons = prefs.useMonochromeIcons,
                                    appIconColorArgb = prefs.appIconColorArgb,
                                    panelOpacity = prefs.folderPopupOpacity,
                                    appPackIcons = renderState.appPackIcons,
                                    showNotificationDots = prefs.showNotificationDots,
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
            containerLayoutChangeListener = layoutListener
            currentLayoutParams = initialParams
            syncSystemGestureExclusion(container, expanded = false)
        } else {
            container.removeOnLayoutChangeListener(layoutListener)
            stopSelf()
        }
    }

    private fun detachOverlayWindow() {
        val container = rootContainer ?: return
        containerLayoutChangeListener?.let { container.removeOnLayoutChangeListener(it) }
        containerLayoutChangeListener = null
        rootContainer = null
        currentLayoutParams = null
        runCatching {
            if (container.isAttachedToWindow) {
                windowManager.removeView(container)
            }
        }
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

    private fun updateOverlayWindowLayout(prefs: LauncherPreferences, expanded: Boolean) {
        val container = rootContainer ?: return
        val nextParams = if (expanded) {
            buildExpandedLayoutParams()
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
        val widthDp = (prefs.edgePanelHandleWidthDp.coerceIn(
            EdgePanelDefaults.MIN_HANDLE_WIDTH_DP,
            EdgePanelDefaults.MAX_HANDLE_WIDTH_DP,
        ) + 16f).coerceAtLeast(28f)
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
        val handleHeightPx = (usableHeightPx * heightFraction).roundToInt().coerceAtLeast(dpToPx(48f))
        val maxTopRelativePx = (usableHeightPx - handleHeightPx).coerceAtLeast(0)
        val topRelativePx = ((usableHeightPx * offsetYFraction) - (handleHeightPx / 2f))
            .roundToInt()
            .coerceIn(0, maxTopRelativePx)

        return WindowManager.LayoutParams(
            handleWidthPx,
            handleHeightPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.TOP
            x = 0
            y = topInsetPx + topRelativePx
        }
    }

    private fun buildExpandedLayoutParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
        }
    }

    private fun computeVerticalBounds(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
            val totalHeight = metrics.bounds.height()
            val usableHeight = (totalHeight - insets.top - insets.bottom).coerceAtLeast(dpToPx(240f))
            return insets.top to usableHeight
        }
        val heightPx = resources.displayMetrics.heightPixels.coerceAtLeast(dpToPx(240f))
        return 0 to heightPx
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
