package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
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
import com.example.model.BackTapCalibrationProfile
import com.example.model.BackTapTolerance
import com.example.service.VeilAccessibilityService
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch

@Composable
fun BackTapSettingsContent(
    enabled: Boolean,
    tolerance: BackTapTolerance,
    doubleProfile: BackTapCalibrationProfile?,
    tripleProfile: BackTapCalibrationProfile?,
    doubleAction: String,
    doubleAppPackage: String?,
    tripleAction: String,
    tripleAppPackage: String?,
    hapticEnabled: Boolean,
    hasNotificationListenerAccess: Boolean,
    allApps: List<AppItem>,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    onSetEnabled: (Boolean) -> Unit,
    onSetTolerance: (BackTapTolerance) -> Unit,
    onRegisterDoubleTap: () -> Unit,
    onResetDoubleTapProfile: () -> Unit,
    onRegisterTripleTap: () -> Unit,
    onResetTripleTapProfile: () -> Unit,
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
        onCheckedChange = onSetHapticEnabled,
        testTag = "setting_back_tap_haptic",
    )

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))

    // 6) Guided Tap Calibration (Register Double Tap & Register Triple Tap)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_back_tap_calibration_title),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.settings_back_tap_calibration_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(10.dp))

        BackTapCalibrationProfileCard(
            title = stringResource(R.string.settings_back_tap_double_profile_title),
            registerButtonLabel = stringResource(R.string.settings_back_tap_register_double_cta),
            profile = doubleProfile,
            accentColor = accentColor,
            registerTestTag = "setting_back_tap_register_double_button",
            resetTestTag = "setting_back_tap_reset_double_button",
            statusTestTag = "setting_back_tap_double_status",
            onRegister = onRegisterDoubleTap,
            onReset = onResetDoubleTapProfile,
        )

        Spacer(modifier = Modifier.height(10.dp))

        BackTapCalibrationProfileCard(
            title = stringResource(R.string.settings_back_tap_triple_profile_title),
            registerButtonLabel = stringResource(R.string.settings_back_tap_register_triple_cta),
            profile = tripleProfile,
            accentColor = accentColor,
            registerTestTag = "setting_back_tap_register_triple_button",
            resetTestTag = "setting_back_tap_reset_triple_button",
            statusTestTag = "setting_back_tap_triple_status",
            onRegister = onRegisterTripleTap,
            onReset = onResetTripleTapProfile,
        )
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 12.dp))

    // 7) Tolerance Segmented Selector (Strict / Balanced / Relaxed)
    BackTapToleranceSelector(
        selectedTolerance = tolerance,
        accentColor = accentColor,
        onSelectTolerance = onSetTolerance,
    )

    // 7.5) Easily removable 6-event live diagnostic readout (gated by ENABLE_BACK_TAP_DEBUG)
    BackTapDebugSection()

    Spacer(modifier = Modifier.height(12.dp))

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

@Composable
private fun BackTapCalibrationProfileCard(
    title: String,
    registerButtonLabel: String,
    profile: BackTapCalibrationProfile?,
    accentColor: Color,
    registerTestTag: String,
    resetTestTag: String,
    statusTestTag: String,
    onRegister: () -> Unit,
    onReset: () -> Unit,
) {
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val calibrated = profile != null
    val calibratedBadgeColor = Color(0xFF4ADE80)

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = RoundedCornerShape(16.dp),
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val cardContentColor = LocalContentColor.current
        val cardMutedColor = cardContentColor.copy(alpha = 0.72f)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cardContentColor,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (profile != null) {
                        stringResource(
                            R.string.settings_back_tap_profile_metrics,
                            profile.avgPeakMps2,
                            profile.avgIntervalMs.toInt(),
                        )
                    } else {
                        stringResource(R.string.settings_back_tap_profile_default_hint)
                    },
                    style = if (profile != null) {
                        MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = cardMutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (calibrated) {
                    calibratedBadgeColor.copy(alpha = 0.16f)
                } else {
                    cardContentColor.copy(alpha = 0.08f)
                },
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (calibrated) {
                        calibratedBadgeColor.copy(alpha = 0.45f)
                    } else {
                        cardContentColor.copy(alpha = 0.16f)
                    },
                ),
            ) {
                Text(
                    text = stringResource(
                        if (calibrated) {
                            R.string.settings_back_tap_status_calibrated
                        } else {
                            R.string.settings_back_tap_status_default
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (calibrated) calibratedBadgeColor else cardMutedColor,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag(statusTestTag),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = onRegister,
                selected = true,
                tier = VeilSurfaceTier.SUBTLE,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(registerTestTag),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = registerButtonLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (calibrated) {
                VeilPillButton(
                    onClick = onReset,
                    selected = false,
                    tier = VeilSurfaceTier.SUBTLE,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(resetTestTag),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            tint = cardMutedColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_back_tap_reset_default),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = cardMutedColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackTapToleranceSelector(
    selectedTolerance: BackTapTolerance,
    accentColor: Color,
    onSelectTolerance: (BackTapTolerance) -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val veilTheme = LocalVeilTheme.current
    val containerShape = RoundedCornerShape(14.dp)
    val segmentShape = RoundedCornerShape(10.dp)

    val options = listOf(
        BackTapTolerance.STRICT to stringResource(R.string.settings_back_tap_tolerance_strict),
        BackTapTolerance.BALANCED to stringResource(R.string.settings_back_tap_tolerance_balanced),
        BackTapTolerance.RELAXED to stringResource(R.string.settings_back_tap_tolerance_relaxed),
    )

    val description = stringResource(
        when (selectedTolerance) {
            BackTapTolerance.STRICT -> R.string.settings_back_tap_tolerance_strict_desc
            BackTapTolerance.BALANCED -> R.string.settings_back_tap_tolerance_balanced_desc
            BackTapTolerance.RELAXED -> R.string.settings_back_tap_tolerance_relaxed_desc
        },
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_back_tap_tolerance_title),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
            modifier = Modifier.testTag("setting_back_tap_tolerance_desc"),
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(containerShape)
                .background(contentColor.copy(alpha = 0.08f))
                .border(0.75.dp, contentColor.copy(alpha = 0.14f), containerShape)
                .padding(4.dp)
                .testTag("setting_back_tap_tolerance_selector"),
        ) {
            options.forEach { (option, label) ->
                val isSelected = selectedTolerance == option
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent,
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "tolerance_bg_${option.key}",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) accentColor.copy(alpha = 0.55f) else Color.Transparent,
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "tolerance_border_${option.key}",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) accentColor else mutedColor,
                    animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                    label = "tolerance_text_${option.key}",
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(segmentShape)
                        .background(bgColor)
                        .border(1.dp, borderColor, segmentShape)
                        .semantics { selected = isSelected }
                        .clickable(
                            role = Role.RadioButton,
                            onClick = { onSelectTolerance(option) },
                        )
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("setting_back_tap_tolerance_${option.key}"),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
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
private fun BackTapSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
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
