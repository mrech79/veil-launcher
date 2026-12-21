package com.example.ui.components

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.AppItem
import com.example.model.BackTapAction
import com.example.model.BackTapDefaults
import com.example.service.BackTapDetector
import com.example.service.BackTapHaptics
import com.example.service.VeilAccessibilityService
import com.example.service.VeilNotificationListener
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private const val METER_MAX_MPS2 = 10f
private const val CALIBRATION_PING_DEBOUNCE_MS = 90L
private const val CALIBRATION_LIVE_Z_THROTTLE_MS = 33L

@Composable
fun BackTapSettingsContent(
    enabled: Boolean,
    threshold: Float,
    doubleAction: String,
    doubleAppPackage: String?,
    tripleAction: String,
    tripleAppPackage: String?,
    hapticEnabled: Boolean,
    hasNotificationListenerAccess: Boolean,
    isCalibrationVisible: Boolean,
    allApps: List<AppItem>,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    onSetEnabled: (Boolean) -> Unit,
    onSetThreshold: (Float) -> Unit,
    onSetDoubleAction: (String) -> Unit,
    onPickDoubleApp: () -> Unit,
    onSetTripleAction: (String) -> Unit,
    onPickTripleApp: () -> Unit,
    onSetHapticEnabled: (Boolean) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineColor = contentColor.copy(alpha = 0.14f)

    var hasAccessibilityAccess by remember {
        mutableStateOf(VeilAccessibilityService.isEnabled(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccessibilityAccess = VeilAccessibilityService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 1) Notification Access prerequisite note when not yet granted
    if (!hasNotificationListenerAccess) {
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            shape = RoundedCornerShape(14.dp),
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        ) {
            val cardContentColor = LocalContentColor.current
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(R.string.settings_back_tap_listener_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = cardContentColor,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            VeilPillButton(
                onClick = onOpenNotificationAccessSettings,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_back_tap_grant_listener_button"),
            ) {
                Text(
                    text = stringResource(R.string.settings_back_tap_listener_grant_cta),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    // 2) Master Toggle Switch
    BackTapSwitchRow(
        title = stringResource(R.string.settings_back_tap_enabled_title),
        subtitle = stringResource(R.string.settings_back_tap_enabled_desc),
        checked = enabled,
        accentColor = accentColor,
        onCheckedChange = onSetEnabled,
        testTag = "setting_back_tap_enabled",
    )

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))

    val actionOptions = listOf(
        BackTapAction.NONE to stringResource(R.string.settings_back_tap_action_none),
        BackTapAction.TOGGLE_FLASHLIGHT to stringResource(R.string.settings_back_tap_action_flashlight),
        BackTapAction.TAKE_SCREENSHOT to stringResource(R.string.settings_back_tap_action_screenshot),
        BackTapAction.OPEN_APP to stringResource(R.string.settings_back_tap_action_open_app),
        BackTapAction.PLAY_PAUSE_MEDIA to stringResource(R.string.settings_back_tap_action_play_pause),
        BackTapAction.SKIP_MEDIA_FORWARD to stringResource(R.string.settings_back_tap_action_skip_forward),
    )

    // 3) Configured Double-Tap Action Selector
    BackTapGestureActionBlock(
        title = stringResource(R.string.settings_back_tap_action_title),
        description = stringResource(R.string.settings_back_tap_action_desc),
        selectedAction = doubleAction,
        selectedAppPackage = doubleAppPackage,
        actionOptions = actionOptions,
        allApps = allApps,
        useMonochromeIcons = useMonochromeIcons,
        appPackIcons = appPackIcons,
        accentColor = accentColor,
        tagPrefix = "setting_back_tap_double_action",
        onSelectAction = onSetDoubleAction,
        onPickApp = onPickDoubleApp,
    )

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))

    // 4) Configured Triple-Tap Action Selector
    BackTapGestureActionBlock(
        title = stringResource(R.string.settings_back_tap_triple_action_title),
        description = stringResource(R.string.settings_back_tap_triple_action_desc),
        selectedAction = tripleAction,
        selectedAppPackage = tripleAppPackage,
        actionOptions = actionOptions,
        allApps = allApps,
        useMonochromeIcons = useMonochromeIcons,
        appPackIcons = appPackIcons,
        accentColor = accentColor,
        tagPrefix = "setting_back_tap_triple_action",
        onSelectAction = onSetTripleAction,
        onPickApp = onPickTripleApp,
    )

    // Optional Accessibility prerequisite banner when Take Screenshot is assigned
    val usesScreenshot = doubleAction == BackTapAction.TAKE_SCREENSHOT ||
        tripleAction == BackTapAction.TAKE_SCREENSHOT
    if (usesScreenshot && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !hasAccessibilityAccess) {
        Spacer(modifier = Modifier.height(10.dp))
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            shape = RoundedCornerShape(14.dp),
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setting_back_tap_accessibility_banner"),
        ) {
            val cardContentColor = LocalContentColor.current
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccessibilityNew,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(R.string.settings_back_tap_accessibility_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = cardContentColor,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            VeilPillButton(
                onClick = onOpenAccessibilitySettings,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_back_tap_grant_accessibility_button"),
            ) {
                Text(
                    text = stringResource(R.string.settings_back_tap_accessibility_grant_cta),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))

    // 5) Haptic Confirmation Toggle
    BackTapSwitchRow(
        title = stringResource(R.string.settings_back_tap_haptic_title),
        subtitle = stringResource(R.string.settings_back_tap_haptic_desc),
        checked = hapticEnabled,
        accentColor = accentColor,
        onCheckedChange = onSetHapticEnabled,
        testTag = "setting_back_tap_haptic",
    )

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))

    // 6) Shared Sensitivity Slider (1.5f Ultra-Light to 8.0f Firm)
    val feelLabel = stringResource(
        when {
            threshold <= 2.2f -> R.string.settings_back_tap_feel_ultra_light
            threshold <= 3.8f -> R.string.settings_back_tap_feel_balanced
            threshold <= 5.8f -> R.string.settings_back_tap_feel_moderate
            else -> R.string.settings_back_tap_feel_firm
        },
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.settings_back_tap_threshold_title),
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.35f)),
            ) {
                Text(
                    text = "${stringResource(R.string.settings_back_tap_threshold_value, threshold)} · $feelLabel",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = accentColor,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("setting_back_tap_threshold_value"),
                )
            }
        }

        VeilSlider(
            value = threshold,
            onValueChange = { raw ->
                val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(
                    BackTapDefaults.MIN_THRESHOLD,
                    BackTapDefaults.MAX_THRESHOLD,
                )
                onSetThreshold(snapped)
            },
            valueRange = BackTapDefaults.MIN_THRESHOLD..BackTapDefaults.MAX_THRESHOLD,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setting_back_tap_threshold_slider"),
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.settings_back_tap_scale_min),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
            )
            Text(
                text = stringResource(R.string.settings_back_tap_scale_max),
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 7) Live Calibration Test Area
    BackTapCalibrationTestArea(
        threshold = threshold,
        waitForTripleTap = tripleAction != BackTapAction.NONE,
        isActive = isCalibrationVisible,
        accentColor = accentColor,
    )

    Spacer(modifier = Modifier.height(10.dp))

    // 8) Helper note reminding user to disable Android's native Quick Tap
    VeilCard(
        tier = VeilSurfaceTier.SUBTLE,
        shape = RoundedCornerShape(12.dp),
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setting_back_tap_quick_tap_note"),
    ) {
        val noteMutedColor = LocalContentColor.current.copy(alpha = 0.72f)
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = noteMutedColor,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp),
            )
            Text(
                text = stringResource(R.string.settings_back_tap_quick_tap_note),
                style = MaterialTheme.typography.bodySmall,
                color = noteMutedColor,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackTapGestureActionBlock(
    title: String,
    description: String,
    selectedAction: String,
    selectedAppPackage: String?,
    actionOptions: List<Pair<String, String>>,
    allApps: List<AppItem>,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    accentColor: Color,
    tagPrefix: String,
    onSelectAction: (String) -> Unit,
    onPickApp: () -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            actionOptions.forEach { (actionId, label) ->
                val selected = selectedAction == actionId
                VeilPillButton(
                    onClick = {
                        onSelectAction(actionId)
                        if (actionId == BackTapAction.OPEN_APP && selectedAppPackage.isNullOrBlank()) {
                            onPickApp()
                        }
                    },
                    selected = selected,
                    tier = VeilSurfaceTier.SUBTLE,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("${tagPrefix}_$actionId"),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        if (selectedAction == BackTapAction.OPEN_APP) {
            Spacer(modifier = Modifier.height(8.dp))
            val resolvedApp = remember(allApps, selectedAppPackage) {
                if (selectedAppPackage.isNullOrBlank()) {
                    null
                } else {
                    allApps.firstOrNull { it.packageName == selectedAppPackage && !it.isWorkProfile }
                        ?: allApps.firstOrNull { it.packageName == selectedAppPackage }
                }
            }
            VeilCard(
                tier = VeilSurfaceTier.ELEVATED,
                shape = RoundedCornerShape(14.dp),
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_selected_app_card"),
            ) {
                val cardContentColor = LocalContentColor.current
                val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (resolvedApp != null) {
                        MonochromeAppIcon(
                            app = resolvedApp,
                            size = 28.dp,
                            packBitmap = appPackIcons[resolvedApp.componentKey],
                            monochrome = useMonochromeIcons,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Apps,
                            contentDescription = null,
                            tint = cardMutedColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedApp?.label
                                ?: selectedAppPackage?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.settings_back_tap_app_not_selected),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (resolvedApp != null || !selectedAppPackage.isNullOrBlank()) {
                                cardContentColor
                            } else {
                                cardMutedColor
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (resolvedApp != null) {
                            Text(
                                text = resolvedApp.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = cardMutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    VeilPillButton(
                        onClick = onPickApp,
                        selected = true,
                        tier = VeilSurfaceTier.SUBTLE,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("${tagPrefix}_pick_app_button"),
                    ) {
                        Text(
                            text = stringResource(
                                if (selectedAppPackage.isNullOrBlank()) {
                                    R.string.settings_back_tap_app_choose
                                } else {
                                    R.string.settings_back_tap_app_change
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackTapCalibrationTestArea(
    threshold: Float,
    waitForTripleTap: Boolean,
    isActive: Boolean,
    accentColor: Color,
) {
    val context = LocalContext.current
    var liveZ by remember { mutableFloatStateOf(0f) }
    var lastSpikeZ by remember { mutableFloatStateOf(0f) }
    var spikeFlashTick by remember { mutableIntStateOf(0) }
    var doubleTapFlashTick by remember { mutableIntStateOf(0) }
    var tripleTapFlashTick by remember { mutableIntStateOf(0) }
    var rejectionFlashTick by remember { mutableIntStateOf(0) }
    var isSpikeLit by remember { mutableStateOf(false) }
    var isDoubleTapLit by remember { mutableStateOf(false) }
    var isTripleTapLit by remember { mutableStateOf(false) }
    var lastRejectionReason by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val sampleThrottle = remember {
        object {
            var lastUiUpdateMs: Long = 0L
            var lastPublishedZ: Float = 0f
            var lastPingElapsedMs: Long = 0L
        }
    }

    val detector = remember(context) {
        BackTapDetector(
            context = context,
            initialThreshold = threshold,
            initialWaitForTripleTap = waitForTripleTap,
            onZSample = { absZ, exceeded, rejectionReason ->
                val now = SystemClock.elapsedRealtime()
                if (exceeded) {
                    sampleThrottle.lastUiUpdateMs = now
                    sampleThrottle.lastPublishedZ = absZ
                    val shouldPing = now - sampleThrottle.lastPingElapsedMs >= CALIBRATION_PING_DEBOUNCE_MS
                    if (shouldPing) {
                        sampleThrottle.lastPingElapsedMs = now
                        BackTapHaptics.triggerCalibrationPing(context)
                    }
                    mainHandler.post {
                        lastRejectionReason = null
                        liveZ = absZ
                        lastSpikeZ = absZ
                        if (shouldPing) {
                            spikeFlashTick += 1
                        }
                    }
                } else if (rejectionReason != null) {
                    sampleThrottle.lastUiUpdateMs = now
                    sampleThrottle.lastPublishedZ = absZ
                    mainHandler.post {
                        isSpikeLit = false
                        lastRejectionReason = rejectionReason
                        rejectionFlashTick += 1
                        liveZ = absZ
                    }
                } else if (now - sampleThrottle.lastUiUpdateMs >= CALIBRATION_LIVE_Z_THROTTLE_MS &&
                    absZ != sampleThrottle.lastPublishedZ &&
                    (absZ == 0f || abs(absZ - sampleThrottle.lastPublishedZ) >= 0.01f)
                ) {
                    sampleThrottle.lastUiUpdateMs = now
                    sampleThrottle.lastPublishedZ = absZ
                    mainHandler.post {
                        liveZ = absZ
                    }
                }
            },
            onDoubleTap = {
                BackTapHaptics.triggerActionPulse(context)
                lastRejectionReason = null
                isTripleTapLit = false
                doubleTapFlashTick += 1
            },
            onTripleTap = {
                BackTapHaptics.triggerActionPulse(context)
                lastRejectionReason = null
                isDoubleTapLit = false
                tripleTapFlashTick += 1
            },
        )
    }

    LaunchedEffect(threshold) {
        detector.tapThreshold = threshold
    }

    LaunchedEffect(waitForTripleTap) {
        detector.waitForTripleTap = waitForTripleTap
    }

    DisposableEffect(isActive, detector) {
        if (isActive) {
            VeilNotificationListener.setBackTapCalibrationActive(true)
            detector.start()
        } else {
            detector.stop()
            mainHandler.removeCallbacksAndMessages(null)
            lastRejectionReason = null
            VeilNotificationListener.setBackTapCalibrationActive(false)
        }
        onDispose {
            detector.stop()
            mainHandler.removeCallbacksAndMessages(null)
            lastRejectionReason = null
            VeilNotificationListener.setBackTapCalibrationActive(false)
        }
    }

    LaunchedEffect(spikeFlashTick) {
        if (spikeFlashTick > 0) {
            isSpikeLit = true
            delay(380L)
            isSpikeLit = false
        }
    }

    LaunchedEffect(rejectionFlashTick) {
        if (rejectionFlashTick > 0) {
            delay(900L)
            lastRejectionReason = null
        }
    }

    LaunchedEffect(doubleTapFlashTick) {
        if (doubleTapFlashTick > 0) {
            isDoubleTapLit = true
            delay(950L)
            isDoubleTapLit = false
        }
    }

    LaunchedEffect(tripleTapFlashTick) {
        if (tripleTapFlashTick > 0) {
            isTripleTapLit = true
            delay(950L)
            isTripleTapLit = false
        }
    }

    val veilTheme = LocalVeilTheme.current
    val gestureSuccessAccent = Color(0xFF4ADE80)
    val rejectionWarningAccent = Color(0xFFF59E0B)
    val isGestureSuccessLit = isTripleTapLit || isDoubleTapLit
    val isRejectionLit = lastRejectionReason != null && !isGestureSuccessLit && !isSpikeLit
    val activeHighlightColor = when {
        isGestureSuccessLit -> gestureSuccessAccent
        isSpikeLit -> accentColor
        isRejectionLit -> rejectionWarningAccent
        else -> Color.Transparent
    }
    val borderColor by animateColorAsState(
        targetValue = activeHighlightColor,
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "back_tap_test_border",
    )
    val animatedMeterFractionState = animateFloatAsState(
        targetValue = (liveZ / METER_MAX_MPS2).coerceIn(0f, 1f),
        animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        label = "back_tap_z_meter",
    )

    val adaptiveContrast = LocalAdaptiveContrast.current
    val sensorAvailable = detector.isSensorAvailable
    val meterCd = stringResource(R.string.cd_back_tap_test_meter)
    val testAreaShape = RoundedCornerShape(16.dp)

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = testAreaShape,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSpikeLit || isGestureSuccessLit || isRejectionLit) {
                    Modifier.border(1.5.dp, borderColor, testAreaShape)
                } else {
                    Modifier
                },
            )
            .testTag("setting_back_tap_test_area"),
    ) {
        val cardContentColor = LocalContentColor.current
        val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
        val isDarkInk = cardContentColor.luminance() < 0.5f
        val canvasTrackColor = cardContentColor.copy(alpha = if (isDarkInk) 0.14f else 0.10f)
        val canvasMarkerColor = cardContentColor.copy(alpha = 0.92f)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !sensorAvailable -> cardMutedColor.copy(alpha = 0.4f)
                                    isGestureSuccessLit -> gestureSuccessAccent
                                    isSpikeLit -> accentColor
                                    isRejectionLit -> rejectionWarningAccent
                                    else -> accentColor.copy(alpha = 0.45f)
                                },
                            ),
                    )
                    Text(
                        text = stringResource(R.string.settings_back_tap_test_area_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cardContentColor,
                    )
                }

                Text(
                    text = stringResource(
                        R.string.settings_back_tap_test_peak_readout,
                        if (isSpikeLit) lastSpikeZ else liveZ,
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = when {
                        isGestureSuccessLit -> gestureSuccessAccent
                        isSpikeLit -> accentColor
                        else -> cardMutedColor
                    },
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .semantics { contentDescription = meterCd },
            ) {
                val trackRadius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = canvasTrackColor,
                    cornerRadius = trackRadius,
                )

                val fillWidth = (size.width * animatedMeterFractionState.value).coerceAtLeast(0f)
                if (fillWidth > 0f) {
                    val fillBrush = Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.45f),
                            if (isGestureSuccessLit) gestureSuccessAccent else accentColor,
                        ),
                        startX = 0f,
                        endX = fillWidth.coerceAtLeast(1f),
                    )
                    drawRoundRect(
                        brush = fillBrush,
                        size = Size(fillWidth, size.height),
                        cornerRadius = trackRadius,
                    )
                }

                // Crisp threshold marker line at threshold / METER_MAX_MPS2
                val markerX = (size.width * (threshold / METER_MAX_MPS2).coerceIn(0f, 1f))
                    .coerceIn(2f, size.width - 2f)
                drawLine(
                    color = canvasMarkerColor,
                    start = Offset(markerX, 0f),
                    end = Offset(markerX, size.height),
                    strokeWidth = 2.5.dp.toPx(),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val statusText = when {
                !sensorAvailable -> stringResource(R.string.settings_back_tap_test_sensor_unavailable)
                isTripleTapLit -> stringResource(R.string.settings_back_tap_test_triple_tap_detected)
                isDoubleTapLit -> stringResource(R.string.settings_back_tap_test_double_tap_detected)
                isSpikeLit -> stringResource(R.string.settings_back_tap_test_spike_detected, lastSpikeZ)
                lastRejectionReason != null -> stringResource(
                    R.string.settings_back_tap_test_rejected,
                    lastRejectionReason.orEmpty(),
                )
                else -> stringResource(R.string.settings_back_tap_test_area_hint, threshold)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isGestureSuccessLit -> gestureSuccessAccent
                    isSpikeLit -> accentColor
                    isRejectionLit -> rejectionWarningAccent
                    else -> cardMutedColor
                },
                modifier = Modifier.testTag("setting_back_tap_test_status"),
            )
    }
}

@Composable
private fun BackTapSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val adaptiveContrast = LocalAdaptiveContrast.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .testTag(testTag),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
}
