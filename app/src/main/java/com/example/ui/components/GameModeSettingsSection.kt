package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AppItem
import com.example.service.GameModeManager
import com.example.ui.screens.PickerSearchField
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilBatteryLowAmber
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSuccessSoft
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch

@Composable
fun GameModeSettingsContent(
    enabled: Boolean,
    extraPackages: Set<String>,
    allApps: List<AppItem>,
    hasDndAccess: Boolean,
    onDndAccessChanged: (Boolean) -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onEnsureRuleRegistered: () -> Unit,
    onOpenExtraGamesPicker: () -> Unit,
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

    val isGameModeActive by GameModeManager.isGameModeActive.collectAsStateWithLifecycle()
    val isCoolingDown by GameModeManager.isCoolingDown.collectAsStateWithLifecycle()
    val activeGamePackage by GameModeManager.activeGamePackage.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, context, enabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = GameModeManager.isNotificationPolicyAccessGranted(context)
                onDndAccessChanged(granted)
                if (granted && enabled) {
                    onEnsureRuleRegistered()
                }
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
                .testTag("setting_game_mode_dnd_banner"),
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
                    text = stringResource(R.string.settings_game_mode_dnd_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = cardContentColor,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            VeilPillButton(
                onClick = { GameModeManager.openNotificationPolicyAccessSettings(context) },
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setting_game_mode_grant_dnd_button"),
            ) {
                Text(
                    text = stringResource(R.string.settings_game_mode_grant_dnd_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    // 1) Master Game Mode toggle
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                val next = !enabled
                onSetEnabled(next)
                if (next && GameModeManager.isNotificationPolicyAccessGranted(context)) {
                    onDndAccessChanged(true)
                    onEnsureRuleRegistered()
                }
            }
            .padding(vertical = 6.dp)
            .testTag("setting_game_mode_enabled"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_game_mode_enabled_title),
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.settings_game_mode_enabled_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = mutedColor,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        VeilSwitch(
            checked = enabled,
            onCheckedChange = { shouldEnable ->
                onSetEnabled(shouldEnable)
                if (shouldEnable && GameModeManager.isNotificationPolicyAccessGranted(context)) {
                    onDndAccessChanged(true)
                    onEnsureRuleRegistered()
                }
            },
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
        )
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))

    // 2) Live status indicator row (tap while Active/Cooling down to force deactivate)
    val canForceDeactivate = isGameModeActive || isCoolingDown
    val activeAppName = remember(activeGamePackage, allApps, context) {
        val pkg = activeGamePackage ?: return@remember ""
        allApps.firstOrNull { it.packageName == pkg }?.label
            ?: runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrNull()
            ?: pkg
    }
    val statusDotColor = when {
        isCoolingDown -> VeilBatteryLowAmber
        isGameModeActive -> VeilSuccessSoft
        else -> mutedColor.copy(alpha = 0.55f)
    }
    val statusText = when {
        isCoolingDown -> stringResource(R.string.settings_game_mode_status_cooling_down)
        isGameModeActive -> stringResource(R.string.settings_game_mode_status_active, activeAppName)
        else -> stringResource(R.string.settings_game_mode_status_idle)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (canForceDeactivate) {
                    Modifier.clickable { GameModeManager.forceDeactivate(context) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("setting_game_mode_status_row"),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(statusDotColor),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (canForceDeactivate) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_game_mode_status_tap_deactivate),
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
            )
        }
    }

    HorizontalDivider(color = hairlineColor, modifier = Modifier.padding(vertical = 8.dp))

    // 3) Extra Games picker trigger
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.56f),
    ) {
        VeilPillButton(
            onClick = onOpenExtraGamesPicker,
            selected = extraPackages.isNotEmpty(),
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setting_game_mode_extra_games_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Gamepad,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.settings_game_mode_extra_games_cta),
                style = MaterialTheme.typography.labelLarge,
            )
            if (extraPackages.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.settings_game_mode_extra_games_count,
                        extraPackages.size,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_game_mode_extra_games_desc),
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
fun ExtraGamesPickerDialog(
    allApps: List<AppItem>,
    initialSelectedPackages: Set<String>,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current

    var search by remember { mutableStateOf("") }
    var selectedPackages by remember(initialSelectedPackages) {
        mutableStateOf(initialSelectedPackages)
    }

    val uniqueApps = remember(allApps) {
        allApps
            .groupBy { it.packageName }
            .values
            .map { entries -> entries.firstOrNull { !it.isWorkProfile } ?: entries.first() }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    val autoDetectedPackages = remember(uniqueApps, context) {
        uniqueApps
            .asSequence()
            .filter { GameModeManager.isSystemGamePackage(context, it.packageName) }
            .map { it.packageName }
            .toSet()
    }

    val filteredApps = remember(uniqueApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) {
            uniqueApps
        } else {
            uniqueApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .testTag("extra_games_picker_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)

        Text(
            text = stringResource(R.string.picker_extra_games_title),
            style = MaterialTheme.typography.headlineMedium,
            color = contentColor,
        )
        Spacer(modifier = Modifier.height(12.dp))
        PickerSearchField(value = search, onValueChange = { search = it })
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                val isChecked = app.packageName in selectedPackages
                val isAutoDetected = app.packageName in autoDetectedPackages
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            selectedPackages = if (isChecked) {
                                selectedPackages - app.packageName
                            } else {
                                selectedPackages + app.packageName
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("extra_games_item_${app.packageName}"),
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = accentColor,
                            uncheckedColor = mutedColor,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    MonochromeAppIcon(
                        app = app,
                        size = 28.dp,
                        packBitmap = appPackIcons[app.componentKey],
                        monochrome = useMonochromeIcons,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isChecked) accentColor else contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isAutoDetected) {
                            Text(
                                text = stringResource(R.string.picker_extra_games_auto_detected),
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("extra_games_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.picker_extra_games_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = mutedColor,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            VeilPillButton(
                onClick = { onSave(selectedPackages) },
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("extra_games_save_button"),
            ) {
                Text(
                    text = stringResource(R.string.picker_extra_games_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
