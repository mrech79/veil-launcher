package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.service.BluetoothDeviceEntry
import com.example.service.MediaZenModeManager
import com.example.service.VeilNotificationListener
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaZenSettingsContent(
    enabled: Boolean,
    triggerOnBluetooth: Boolean,
    selectedPackages: Set<String>,
    excludedBluetoothDevices: Map<String, String>,
    onSetEnabled: (Boolean) -> Unit,
    onSetTriggerOnBluetooth: (Boolean) -> Unit,
    onTogglePackage: (String) -> Unit,
    onToggleExcludedBluetoothDevice: (String, String) -> Unit,
    onEnsureRuleRegistered: () -> Unit,
    hasDndAccess: Boolean,
    onDndAccessChanged: (Boolean) -> Unit,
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

    var pendingEnableAfterGrant by remember { mutableStateOf(false) }
    var hasBluetoothPermission by remember(context) {
        mutableStateOf(MediaZenModeManager.hasBluetoothConnectPermission(context))
    }
    var isBluetoothEnabled by remember(context) {
        mutableStateOf(MediaZenModeManager.isBluetoothAdapterEnabled(context))
    }
    var pairedBluetoothDevices by remember(context) {
        mutableStateOf(MediaZenModeManager.getPairedBluetoothDevices(context))
    }

    val refreshBluetoothState: () -> Unit = remember(context) {
        {
            val granted = MediaZenModeManager.hasBluetoothConnectPermission(context)
            hasBluetoothPermission = granted
            isBluetoothEnabled = MediaZenModeManager.isBluetoothAdapterEnabled(context)
            pairedBluetoothDevices = if (granted) {
                MediaZenModeManager.getPairedBluetoothDevices(context)
            } else {
                emptyList()
            }
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasBluetoothPermission = granted
        refreshBluetoothState()
        if (granted && enabled) {
            VeilNotificationListener.ensureBoundAndSynced(context)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = MediaZenModeManager.isNotificationPolicyAccessGranted(context)
                onDndAccessChanged(granted)
                if (granted) {
                    if (pendingEnableAfterGrant) {
                        pendingEnableAfterGrant = false
                        onSetEnabled(true)
                        onEnsureRuleRegistered()
                    } else if (enabled) {
                        onEnsureRuleRegistered()
                    }
                }
                refreshBluetoothState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!hasDndAccess) {
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            shape = RoundedCornerShape(14.dp),
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .testTag("setting_media_zen_dnd_banner"),
        ) {
            val cardContentColor = LocalContentColor.current
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(R.string.settings_media_zen_dnd_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = cardContentColor,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            VeilPillButton(
                onClick = {
                    MediaZenModeManager.openNotificationPolicyAccessSettings(context)
                },
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_media_zen_grant_dnd_button"),
            ) {
                Text(
                    text = stringResource(R.string.settings_media_zen_grant_dnd_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    // 1) Master Toggle: Auto-Silence on Media
    MediaZenSwitchRow(
        title = stringResource(R.string.settings_media_zen_enabled_title),
        subtitle = stringResource(R.string.settings_media_zen_enabled_desc),
        checked = enabled,
        enabled = true,
        onCheckedChange = { shouldEnable ->
            if (shouldEnable) {
                val granted = MediaZenModeManager.isNotificationPolicyAccessGranted(context)
                onDndAccessChanged(granted)
                if (!granted) {
                    pendingEnableAfterGrant = true
                    MediaZenModeManager.openNotificationPolicyAccessSettings(context)
                } else {
                    pendingEnableAfterGrant = false
                    onSetEnabled(true)
                    onEnsureRuleRegistered()
                }
            } else {
                pendingEnableAfterGrant = false
                onSetEnabled(false)
            }
        },
        testTag = "setting_media_zen_enabled",
    )

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))

    // 2) Sub-toggle: OR Bluetooth audio connected
    MediaZenSwitchRow(
        title = stringResource(R.string.settings_media_zen_bluetooth_title),
        subtitle = stringResource(R.string.settings_media_zen_bluetooth_desc),
        checked = triggerOnBluetooth,
        enabled = enabled,
        onCheckedChange = { shouldTrigger ->
            onSetTriggerOnBluetooth(shouldTrigger)
            if (shouldTrigger) refreshBluetoothState()
        },
        testTag = "setting_media_zen_bluetooth",
    )

    if (triggerOnBluetooth) {
        Spacer(modifier = Modifier.height(6.dp))
        ExcludedBluetoothDevicesSection(
            enabled = enabled,
            hasBluetoothPermission = hasBluetoothPermission,
            isBluetoothEnabled = isBluetoothEnabled,
            pairedDevices = pairedBluetoothDevices,
            excludedDevices = excludedBluetoothDevices,
            onRequestPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                }
            },
            onToggleExcludedDevice = onToggleExcludedBluetoothDevice,
        )
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))

    // 3) App filter chips: Spotify and Audible
    val appOptions = remember {
        listOf(
            Triple(
                MediaZenModeManager.SPOTIFY_PACKAGE,
                R.string.settings_media_zen_app_spotify,
                "setting_media_zen_pkg_spotify",
            ),
            Triple(
                MediaZenModeManager.AUDIBLE_PACKAGE,
                R.string.settings_media_zen_app_audible,
                "setting_media_zen_pkg_audible",
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.56f),
    ) {
        Text(
            text = stringResource(R.string.settings_media_zen_apps_title),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
        Text(
            text = stringResource(R.string.settings_media_zen_apps_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedColor,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            appOptions.forEach { (pkg, labelRes, tag) ->
                val isSelected = pkg in selectedPackages
                FilterChip(
                    selected = isSelected,
                    enabled = enabled,
                    onClick = { onTogglePackage(pkg) },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = mutedColor,
                        iconColor = mutedColor,
                        selectedContainerColor = accentColor.copy(alpha = 0.20f),
                        selectedLabelColor = accentColor,
                        selectedLeadingIconColor = accentColor,
                        disabledContainerColor = Color.Transparent,
                        disabledLabelColor = mutedColor.copy(alpha = 0.6f),
                        disabledSelectedContainerColor = accentColor.copy(alpha = 0.12f),
                        disabledLeadingIconColor = accentColor.copy(alpha = 0.6f),
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = enabled,
                        selected = isSelected,
                        borderColor = hairlineColor,
                        selectedBorderColor = accentColor.copy(alpha = 0.55f),
                        disabledBorderColor = hairlineColor.copy(alpha = 0.5f),
                        disabledSelectedBorderColor = accentColor.copy(alpha = 0.30f),
                    ),
                    modifier = Modifier.testTag(tag),
                )
            }
        }
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 10.dp))

    // 4) Action button: Open Android Modes exception settings
    Column(modifier = Modifier.fillMaxWidth()) {
        VeilPillButton(
            onClick = {
                val granted = MediaZenModeManager.isNotificationPolicyAccessGranted(context)
                onDndAccessChanged(granted)
                if (granted) {
                    onEnsureRuleRegistered()
                }
                MediaZenModeManager.openModeSettings(context)
            },
            selected = hasDndAccess,
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setting_media_zen_open_modes_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.settings_media_zen_open_modes_cta),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_media_zen_open_modes_desc),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun MediaZenSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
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
            .alpha(if (enabled) 1f else 0.56f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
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
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
}

@Composable
private fun ExcludedBluetoothDevicesSection(
    enabled: Boolean,
    hasBluetoothPermission: Boolean,
    isBluetoothEnabled: Boolean,
    pairedDevices: List<BluetoothDeviceEntry>,
    excludedDevices: Map<String, String>,
    onRequestPermission: () -> Unit,
    onToggleExcludedDevice: (String, String) -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current

    val pairedAddresses = remember(pairedDevices) { pairedDevices.map { it.address }.toSet() }
    val savedUnpairedEntries = remember(excludedDevices, pairedAddresses) {
        excludedDevices.entries
            .filter { (address, _) -> address !in pairedAddresses }
            .map { (address, name) -> BluetoothDeviceEntry(address = address, name = name) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
    val allDevices = remember(pairedDevices, savedUnpairedEntries) {
        pairedDevices + savedUnpairedEntries
    }

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        shape = RoundedCornerShape(14.dp),
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.56f)
            .testTag("setting_media_zen_excluded_bt_section"),
    ) {
        val cardContentColor = LocalContentColor.current
        val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.Bluetooth,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.settings_media_zen_excluded_bt_title),
                style = MaterialTheme.typography.bodyMedium,
                color = cardContentColor,
                modifier = Modifier.weight(1f),
            )
            if (excludedDevices.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.settings_media_zen_excluded_bt_count,
                        excludedDevices.size,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.settings_media_zen_excluded_bt_desc),
            style = MaterialTheme.typography.bodySmall,
            color = cardMutedColor,
        )

        if (!hasBluetoothPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_media_zen_bt_permission_needed),
                style = MaterialTheme.typography.bodySmall,
                color = cardContentColor,
            )
            Spacer(modifier = Modifier.height(6.dp))
            VeilPillButton(
                onClick = onRequestPermission,
                selected = true,
                enabled = enabled,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_media_zen_bt_permission_button"),
            ) {
                Text(
                    text = stringResource(R.string.settings_media_zen_bt_permission_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (allDevices.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            allDevices.forEach { device ->
                val isExcluded = device.address in excludedDevices
                val isSavedUnpaired = device.address !in pairedAddresses
                val sanitizedTag = remember(device.address) {
                    device.address.lowercase().replace(":", "_")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) {
                            onToggleExcludedDevice(device.address, device.name)
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("setting_media_zen_exclude_bt_$sanitizedTag"),
                ) {
                    Checkbox(
                        checked = isExcluded,
                        onCheckedChange = null,
                        enabled = enabled,
                        colors = CheckboxDefaults.colors(
                            checkedColor = accentColor,
                            uncheckedColor = cardMutedColor,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                            disabledCheckedColor = accentColor.copy(alpha = 0.5f),
                            disabledUncheckedColor = cardMutedColor.copy(alpha = 0.4f),
                        ),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cardContentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val detail = if (isSavedUnpaired) {
                            "${device.address} · ${stringResource(R.string.settings_media_zen_bt_unpaired_suffix)}"
                        } else {
                            device.address
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSavedUnpaired) mutedColor else cardMutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else if (hasBluetoothPermission) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (isBluetoothEnabled) {
                        R.string.settings_media_zen_bt_empty
                    } else {
                        R.string.settings_media_zen_bt_off_hint
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.72f),
            )
        }
    }
}
