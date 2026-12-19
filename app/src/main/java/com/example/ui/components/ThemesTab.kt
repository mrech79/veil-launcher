package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.VeilThemeSpec
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import com.example.ui.theme.veilSurface
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Tab 1: Themes — Live Mini Preview Card, 6 built-in presets grid, Saved Custom Themes list,
 * Save as Custom Theme dialog, and Restore Default action.
 */
@Composable
fun VeilThemesGalleryTab(
    activeTheme: VeilThemeSpec,
    activeThemeId: String,
    customThemes: List<VeilThemeSpec>,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onSelectTheme: (String) -> Unit,
    onSaveCustomTheme: (VeilThemeSpec) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onRestoreDefaultTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var pendingDeleteTheme by remember { mutableStateOf<VeilThemeSpec?>(null) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val onSurface = Color(activeTheme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val onSurfaceMuted = Color(activeTheme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)
    val primaryAccent = Color(activeTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp)
            .testTag("theme_hub_themes_tab_content"),
    ) {
        // 1. Live Mini Preview Card styled directly with the active VeilThemeSpec
        LiveThemeMiniPreviewCard(
            themeSpec = activeTheme,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
        )

        // 2. Action Row: Save as Custom Theme + Restore Default
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = { showSaveDialog = true },
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("theme_save_custom_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Save,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.theme_hub_save_custom_btn),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            VeilPillButton(
                onClick = { showRestoreDialog = true },
                tier = VeilSurfaceTier.SUBTLE,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_restore_default_btn"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.theme_hub_restore_default_btn),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3. Built-in Presets Grid (all 6 presets in 2-column visual cards)
        Text(
            text = stringResource(R.string.theme_hub_builtin_section),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = onSurface,
            modifier = Modifier.padding(top = 2.dp),
        )

        val builtInRows = remember { VeilThemePresets.allBuiltIn.chunked(2) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            builtInRows.forEach { rowPresets ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rowPresets.forEach { preset ->
                        BuiltInPresetTile(
                            preset = preset,
                            isActive = preset.id == activeThemeId,
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isAdaptiveNightActive,
                            onSelect = { onSelectTheme(preset.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowPresets.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 4. Saved Custom Themes Section
        Text(
            text = stringResource(R.string.theme_hub_custom_section),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = onSurface,
            modifier = Modifier
                .padding(top = 4.dp)
                .testTag("theme_hub_custom_themes_section"),
        )

        if (customThemes.isEmpty()) {
            VeilCard(
                tier = VeilSurfaceTier.SUBTLE,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_hub_custom_empty_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.theme_hub_custom_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceMuted,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                customThemes.forEach { custom ->
                    SavedCustomThemeRow(
                        themeSpec = custom,
                        isActive = custom.id == activeThemeId,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                        onApply = { onSelectTheme(custom.id) },
                        onRequestDelete = { pendingDeleteTheme = custom },
                    )
                }
            }
        }
    }

    // Save as Custom Theme VeilDialog
    if (showSaveDialog) {
        SaveCustomThemeVeilDialog(
            activeTheme = activeTheme,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            onConfirmSave = { customName ->
                val newTheme = activeTheme.copy(
                    id = "custom_${UUID.randomUUID()}",
                    name = customName.trim().ifEmpty { "Custom Glass" },
                    description = "${activeTheme.glassMode.name.lowercase().replaceFirstChar { it.uppercase() }} custom theme",
                    isBuiltIn = false,
                )
                onSaveCustomTheme(newTheme)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    // Delete Custom Theme confirmation VeilDialog
    pendingDeleteTheme?.let { toDelete ->
        VeilDialog(
            onDismissRequest = { pendingDeleteTheme = null },
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag("theme_delete_confirm_dialog"),
        ) {
            Text(
                text = stringResource(R.string.theme_hub_delete_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.theme_hub_delete_dialog_body, toDelete.name),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.80f),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VeilPillButton(
                    onClick = { pendingDeleteTheme = null },
                    tier = VeilSurfaceTier.SUBTLE,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.picker_cancel))
                }
                VeilPillButton(
                    onClick = {
                        onDeleteCustomTheme(toDelete.id)
                        pendingDeleteTheme = null
                    },
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_delete_confirm_btn"),
                ) {
                    Text(stringResource(R.string.theme_hub_delete_confirm))
                }
            }
        }
    }

    // Restore Default confirmation VeilDialog
    if (showRestoreDialog) {
        VeilDialog(
            onDismissRequest = { showRestoreDialog = false },
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag("theme_restore_confirm_dialog"),
        ) {
            Text(
                text = stringResource(R.string.theme_hub_restore_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.theme_hub_restore_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.80f),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VeilPillButton(
                    onClick = { showRestoreDialog = false },
                    tier = VeilSurfaceTier.SUBTLE,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.picker_cancel))
                }
                VeilPillButton(
                    onClick = {
                        onRestoreDefaultTheme()
                        showRestoreDialog = false
                    },
                    selected = true,
                    tier = VeilSurfaceTier.ELEVATED,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_restore_confirm_btn"),
                ) {
                    Text(stringResource(R.string.theme_hub_restore_confirm))
                }
            }
        }
    }
}

@Composable
private fun LiveThemeMiniPreviewCard(
    themeSpec: VeilThemeSpec,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
) {
    var previewToggleChecked by remember { mutableStateOf(true) }
    val primaryAccent = Color(themeSpec.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val secondaryAccent = Color(themeSpec.secondaryAccentArgb.toInt()).copy(alpha = 1f)
    val beadColor = Color(themeSpec.notificationBeadArgb.toInt()).copy(alpha = 1f)
    val elevatedSpec = resolveEffectiveSurfaceSpec(
        theme = themeSpec,
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
    )

    CompositionLocalProvider(LocalVeilTheme provides themeSpec) {
        val backdropBrush = remember(primaryAccent, secondaryAccent, themeSpec.polarity) {
            if (themeSpec.polarity == VeilThemePolarity.LIGHT) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF93B8D8),
                        Color(0xFFC5D7EA),
                        primaryAccent.copy(alpha = 0.42f),
                    ),
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A1424),
                        Color(0xFF15273E),
                        primaryAccent.copy(alpha = 0.28f),
                    ),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(themeSpec.shape.largeCornerDp.coerceIn(12f, 34f).dp))
                .background(backdropBrush)
                .padding(10.dp)
                .testTag("theme_hub_live_preview_card"),
        ) {
            VeilCard(
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val contentColor = LocalContentColor.current
                val mutedColor = contentColor.copy(alpha = 0.72f)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.theme_hub_live_preview_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.5.sp,
                            ),
                            color = primaryAccent,
                        )
                        Text(
                            text = themeSpec.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("theme_hub_preview_name"),
                        )
                    }

                    // Accent swatch pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .veilSurface(
                                tier = VeilSurfaceTier.SUBTLE,
                                shape = CircleShape,
                                wallpaperLuminance = wallpaperLuminance,
                                isAdaptiveNightActive = isAdaptiveNightActive,
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("theme_hub_preview_accent_swatch"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(primaryAccent)
                                .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(secondaryAccent),
                        )
                        Text(
                            text = stringResource(R.string.theme_hub_preview_accent),
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Sample Folder Pill + Mini Notification Chip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .veilSurface(
                                tier = VeilSurfaceTier.SUBTLE,
                                componentKey = VeilComponentKeys.FOLDERS,
                                shape = CircleShape,
                                wallpaperLuminance = wallpaperLuminance,
                                isAdaptiveNightActive = isAdaptiveNightActive,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("theme_hub_preview_folder_pill"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.theme_hub_preview_folder),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .veilSurface(
                                tier = VeilSurfaceTier.SUBTLE,
                                componentKey = VeilComponentKeys.NOTIFICATIONS,
                                shape = CircleShape,
                                wallpaperLuminance = wallpaperLuminance,
                                isAdaptiveNightActive = isAdaptiveNightActive,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("theme_hub_preview_notification_chip"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(beadColor),
                        )
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.theme_hub_preview_notification),
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Mini toggle + live optical readout
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.theme_hub_preview_toggle),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = contentColor,
                        )
                        Text(
                            text = "${(elevatedSpec.opacity * 100f).roundToInt()}% opacity · ${elevatedSpec.blurRadiusDp.roundToInt()}dp blur · ${themeSpec.polarity.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    VeilSwitch(
                        checked = previewToggleChecked,
                        onCheckedChange = { previewToggleChecked = it },
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                        modifier = Modifier.testTag("theme_hub_preview_switch"),
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltInPresetTile(
    preset: VeilThemeSpec,
    isActive: Boolean,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presetAccent = Color(preset.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val presetSecondary = Color(preset.secondaryAccentArgb.toInt()).copy(alpha = 1f)

    CompositionLocalProvider(LocalVeilTheme provides preset) {
        val cardShape = RoundedCornerShape(preset.shape.mediumCornerDp.coerceIn(12f, 24f).dp)
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            shape = cardShape,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(12.dp),
            onClick = onSelect,
            modifier = modifier
                .heightIn(min = 126.dp)
                .then(
                    if (isActive) {
                        Modifier.border(1.75.dp, presetAccent, cardShape)
                    } else {
                        Modifier
                    },
                )
                .testTag("theme_preset_card_${preset.id}"),
        ) {
            val contentColor = LocalContentColor.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(presetAccent)
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(presetSecondary.copy(alpha = 0.85f)),
                    )
                }

                if (isActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(presetAccent.copy(alpha = 0.22f))
                            .border(1.dp, presetAccent.copy(alpha = 0.75f), CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("theme_preset_active_badge_${preset.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = presetAccent,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = stringResource(R.string.theme_hub_active_badge),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = presetAccent,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = preset.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = contentColor.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SavedCustomThemeRow(
    themeSpec: VeilThemeSpec,
    isActive: Boolean,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onApply: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val accent = Color(themeSpec.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val secondary = Color(themeSpec.secondaryAccentArgb.toInt()).copy(alpha = 1f)
    val deleteCd = stringResource(R.string.theme_hub_cd_delete_custom, themeSpec.name)

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isActive) {
                    Modifier.border(
                        1.5.dp,
                        accent,
                        RoundedCornerShape(LocalVeilTheme.current.shape.mediumCornerDp.dp),
                    )
                } else {
                    Modifier
                },
            )
            .testTag("theme_custom_card_${themeSpec.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(accent, secondary)),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = if (accent.luminance() > 0.55f) Color(0xFF0A121C) else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = themeSpec.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${themeSpec.glassMode.name.lowercase().replaceFirstChar { it.uppercase() }} · ${themeSpec.polarity.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.75f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("theme_custom_active_badge_${themeSpec.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.theme_hub_active_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }
            } else {
                VeilPillButton(
                    onClick = onApply,
                    selected = true,
                    tier = VeilSurfaceTier.SUBTLE,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("theme_custom_apply_${themeSpec.id}"),
                ) {
                    Text(
                        text = stringResource(R.string.action_apply),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.testTag("theme_custom_delete_${themeSpec.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = deleteCd,
                    tint = LocalContentColor.current.copy(alpha = 0.76f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SaveCustomThemeVeilDialog(
    activeTheme: VeilThemeSpec,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onConfirmSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val primaryAccent = Color(activeTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    var nameText by remember { mutableStateOf("") }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isAdaptiveNightActive,
        modifier = Modifier.testTag("theme_save_custom_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        Text(
            text = stringResource(R.string.theme_hub_save_dialog_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.theme_hub_save_dialog_desc),
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.78f),
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = nameText,
            onValueChange = { if (it.length <= 36) nameText = it },
            singleLine = true,
            label = { Text(stringResource(R.string.theme_hub_save_dialog_placeholder)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = primaryAccent,
                unfocusedBorderColor = contentColor.copy(alpha = 0.35f),
                focusedLabelColor = primaryAccent,
                unfocusedLabelColor = contentColor.copy(alpha = 0.70f),
                focusedTextColor = contentColor,
                unfocusedTextColor = contentColor,
                cursorColor = primaryAccent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_save_name_input"),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = onDismiss,
                tier = VeilSurfaceTier.SUBTLE,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.picker_cancel))
            }
            VeilPillButton(
                onClick = { onConfirmSave(nameText) },
                enabled = nameText.isNotBlank(),
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                modifier = Modifier
                    .weight(1f)
                    .testTag("theme_save_confirm_btn"),
            ) {
                Text(stringResource(R.string.picker_save))
            }
        }
    }
}
