package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AdaptiveNightContrastStatus
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilComponentOverride
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilMasterThemeEdits
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSlider
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.VeilSwitch
import com.example.ui.theme.VeilThemePolarity
import com.example.ui.theme.VeilThemePresets
import com.example.ui.theme.VeilThemeSpec
import com.example.ui.theme.resolveEffectiveSurfaceSpec
import com.example.ui.theme.veilSurface
import java.util.UUID
import kotlin.math.roundToInt

enum class WallpaperThemeHubTab {
    THEMES,
    CUSTOMIZE,
    WALLPAPER_CONTRAST,
}

private data class AccentSwatchOption(
    val label: String,
    val argb: Long,
)

private val MasterAccentSwatches = listOf(
    AccentSwatchOption("Ice Cyan", 0xFF7FD8FFL),
    AccentSwatchOption("Aurora Mint", 0xFF56F0C8L),
    AccentSwatchOption("Solar Amber", 0xFFF4B961L),
    AccentSwatchOption("Coral Rose", 0xFFFF7B9CL),
    AccentSwatchOption("Lavender Mist", 0xFFB89CFFL),
    AccentSwatchOption("Sky Cobalt", 0xFF5FA8FFL),
    AccentSwatchOption("Emerald Glass", 0xFF52E094L),
    AccentSwatchOption("Silver Pearl", 0xFFE6EEF8L),
)

private data class ComponentOverrideRowMeta(
    val key: String,
    val titleResId: Int,
    val tier: VeilSurfaceTier,
)

private val ComponentOverrideRows = listOf(
    ComponentOverrideRowMeta(VeilComponentKeys.FOLDERS, R.string.theme_component_folders, VeilSurfaceTier.ELEVATED),
    ComponentOverrideRowMeta(VeilComponentKeys.EDGE_DRAWER, R.string.theme_component_edge_drawer, VeilSurfaceTier.SUBTLE),
    ComponentOverrideRowMeta(VeilComponentKeys.HEALTH_BAR, R.string.theme_component_health_bar, VeilSurfaceTier.SUBTLE),
    ComponentOverrideRowMeta(VeilComponentKeys.ALL_APPS, R.string.theme_component_all_apps, VeilSurfaceTier.ELEVATED),
    ComponentOverrideRowMeta(VeilComponentKeys.CLOCK_WIDGETS, R.string.theme_component_clock_widgets, VeilSurfaceTier.ELEVATED),
    ComponentOverrideRowMeta(VeilComponentKeys.RADIAL_FAN, R.string.theme_component_radial_fan, VeilSurfaceTier.OVERLAY),
    ComponentOverrideRowMeta(VeilComponentKeys.NOTIFICATIONS, R.string.theme_component_notifications, VeilSurfaceTier.OVERLAY),
)

/**
 * Top segmented pill tab bar animated with `theme.motion.snappy` for switching between
 * Themes, Customize, and Wallpaper & Contrast.
 */
@Composable
fun VeilHubSegmentedTabBar(
    selectedTab: WallpaperThemeHubTab,
    onSelectTab: (WallpaperThemeHubTab) -> Unit,
    modifier: Modifier = Modifier,
    wallpaperLuminance: Float = 0.25f,
    isAdaptiveNightActive: Boolean = false,
) {
    val theme = LocalVeilTheme.current
    val haptic = LocalHapticFeedback.current
    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val onSurface = Color(theme.onSurfaceArgb.toInt()).copy(alpha = 1f)
    val onSurfaceMuted = Color(theme.onSurfaceMutedArgb.toInt()).copy(alpha = 1f)

    val tabs = remember {
        listOf(
            Triple(WallpaperThemeHubTab.THEMES, R.string.theme_hub_tab_themes, "theme_hub_tab_themes"),
            Triple(WallpaperThemeHubTab.CUSTOMIZE, R.string.theme_hub_tab_customize, "theme_hub_tab_customize"),
            Triple(
                WallpaperThemeHubTab.WALLPAPER_CONTRAST,
                R.string.theme_hub_tab_wallpaper_contrast,
                "theme_hub_tab_wallpaper_contrast",
            ),
        )
    }
    val selectedIndex = tabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .veilSurface(
                tier = VeilSurfaceTier.SUBTLE,
                shape = CircleShape,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
            )
            .padding(4.dp)
            .testTag("theme_hub_segmented_tab_bar"),
    ) {
        val segmentWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = theme.motion.snappy.toAnimationSpec(),
            label = "theme_hub_tab_indicator",
        )

        // Sliding pill selection indicator
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(primaryAccent.copy(alpha = 0.24f), CircleShape)
                .border(1.dp, primaryAccent.copy(alpha = 0.72f), CircleShape),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (tab, labelRes, tag) ->
                val isSelected = tab == selectedTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics { selected = isSelected }
                        .clickable(role = Role.Tab) {
                            if (theme.motion.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectTab(tab)
                        }
                        .padding(horizontal = 6.dp)
                        .testTag(tag),
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) onSurface else onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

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

/**
 * Tab 2: Customize — Master theme controls (Accent swatch picker, Polarity pills, Surface Opacity,
 * Blur Intensity, Corner Rounding, Flip-Clock Widgets Inherit Theme, Motion Feel / Haptics)
 * plus a collapsible Component Overrides section collapsed by default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VeilCustomizeTab(
    activeTheme: VeilThemeSpec,
    masterEdits: VeilMasterThemeEdits?,
    componentOverrides: Map<String, VeilComponentOverride>,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onUpdateMasterEdits: (VeilMasterThemeEdits?) -> Unit,
    onSetComponentOverride: (String, VeilComponentOverride?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentEdits = masterEdits ?: VeilMasterThemeEdits()
    val elevatedTier = activeTheme.surfaceTiers[VeilSurfaceTier.ELEVATED]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(VeilSurfaceTier.ELEVATED)
    val overlayTier = activeTheme.surfaceTiers[VeilSurfaceTier.OVERLAY]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(VeilSurfaceTier.OVERLAY)

    val currentOpacity = (masterEdits?.surfaceOpacity ?: elevatedTier.opacity).coerceIn(0.10f, 0.90f)
    val currentBlurDp = (masterEdits?.blurIntensityDp ?: overlayTier.blurRadiusDp).coerceIn(0f, 28f)
    val currentCornerDp = (masterEdits?.cornerRoundingDp ?: activeTheme.shape.mediumCornerDp).coerceIn(4f, 32f)
    val currentPolarity = masterEdits?.polarity ?: activeTheme.polarity
    val currentWidgetsInherit = masterEdits?.widgetsInheritTheme ?: activeTheme.widgetsInheritTheme
    val currentHapticsEnabled = masterEdits?.hapticsEnabled ?: activeTheme.motion.hapticsEnabled
    val primaryAccent = Color(activeTheme.primaryAccentArgb.toInt()).copy(alpha = 1f)

    // Collapsed by default so the screen stays uncluttered
    var overridesExpanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (overridesExpanded) 180f else 0f,
        animationSpec = activeTheme.motion.snappy.toAnimationSpec(),
        label = "component_overrides_chevron",
    )
    val activeOverrideCount = remember(componentOverrides) {
        ComponentOverrideRows.count { meta ->
            val ov = componentOverrides[meta.key]
            ov != null && (!ov.inheritMasterTheme || ov.hasAnyOverride)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp)
            .testTag("theme_hub_customize_tab_content"),
    ) {
        // Master Properties Card
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_customize_master_card"),
        ) {
            val contentColor = LocalContentColor.current
            val mutedColor = contentColor.copy(alpha = 0.72f)

            Text(
                text = stringResource(R.string.theme_customize_master_section),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 1. Primary Accent Color Swatch Picker
            Text(
                text = stringResource(R.string.theme_customize_accent_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val isPresetDefaultAccent = masterEdits?.primaryAccentArgb == null
                VeilPillButton(
                    onClick = {
                        onUpdateMasterEdits(currentEdits.copy(primaryAccentArgb = null).takeIf { it.hasAnyEdit })
                    },
                    selected = isPresetDefaultAccent,
                    tier = VeilSurfaceTier.SUBTLE,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("theme_accent_swatch_preset"),
                ) {
                    Text(
                        text = stringResource(R.string.theme_customize_accent_preset),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }

                MasterAccentSwatches.forEachIndexed { idx, swatch ->
                    val isSelected = masterEdits?.primaryAccentArgb == swatch.argb
                    val swatchColor = Color(swatch.argb.toInt()).copy(alpha = 1f)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatchColor, CircleShape)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                                shape = CircleShape,
                            )
                            .semantics {
                                contentDescription = swatch.label
                                selected = isSelected
                            }
                            .clickable(role = Role.RadioButton) {
                                onUpdateMasterEdits(currentEdits.copy(primaryAccentArgb = swatch.argb))
                            }
                            .testTag("theme_accent_swatch_$idx"),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (swatchColor.luminance() > 0.55f) Color(0xFF09111B) else Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(14.dp))

            // 2. Polarity Segmented Pills (Auto, Light, Dark)
            Text(
                text = stringResource(R.string.theme_customize_polarity_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val polarities = listOf(
                    Triple(VeilThemePolarity.AUTO, R.string.theme_customize_polarity_auto, "theme_polarity_auto"),
                    Triple(VeilThemePolarity.LIGHT, R.string.theme_customize_polarity_light, "theme_polarity_light"),
                    Triple(VeilThemePolarity.DARK, R.string.theme_customize_polarity_dark, "theme_polarity_dark"),
                )
                polarities.forEach { (polarity, labelRes, tag) ->
                    VeilPillButton(
                        onClick = {
                            onUpdateMasterEdits(currentEdits.copy(polarity = polarity))
                        },
                        selected = currentPolarity == polarity,
                        tier = VeilSurfaceTier.SUBTLE,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isAdaptiveNightActive,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag),
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))

            // 3. Surface Opacity VeilSlider
            LabeledVeilSlider(
                title = stringResource(R.string.theme_customize_opacity_title),
                valueLabel = "${(currentOpacity * 100f).roundToInt()}%",
                value = currentOpacity,
                valueRange = 0.10f..0.90f,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next ->
                    onUpdateMasterEdits(currentEdits.copy(surfaceOpacity = next))
                },
                sliderTestTag = "theme_master_opacity_slider",
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 4. Blur Intensity VeilSlider
            LabeledVeilSlider(
                title = stringResource(R.string.theme_customize_blur_title),
                valueLabel = "${currentBlurDp.roundToInt()} dp",
                value = currentBlurDp,
                valueRange = 0f..28f,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next ->
                    onUpdateMasterEdits(currentEdits.copy(blurIntensityDp = next))
                },
                sliderTestTag = "theme_master_blur_slider",
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 5. Corner Rounding VeilSlider
            LabeledVeilSlider(
                title = stringResource(R.string.theme_customize_corners_title),
                valueLabel = "${currentCornerDp.roundToInt()} dp",
                value = currentCornerDp,
                valueRange = 4f..32f,
                accentColor = primaryAccent,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                onValueChange = { next ->
                    onUpdateMasterEdits(currentEdits.copy(cornerRoundingDp = next))
                },
                sliderTestTag = "theme_master_corners_slider",
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(10.dp))

            // 6. Flip-Clock Widgets Inherit Theme VeilSwitch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_customize_widgets_inherit_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_customize_widgets_inherit_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                VeilSwitch(
                    checked = currentWidgetsInherit,
                    onCheckedChange = { checked ->
                        onUpdateMasterEdits(currentEdits.copy(widgetsInheritTheme = checked))
                    },
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("theme_widgets_inherit_switch"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 7. Motion Feel / Haptics VeilSwitch
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_customize_haptics_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_customize_haptics_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                    )
                }
                VeilSwitch(
                    checked = currentHapticsEnabled,
                    onCheckedChange = { checked ->
                        onUpdateMasterEdits(currentEdits.copy(hapticsEnabled = checked))
                    },
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    modifier = Modifier.testTag("theme_haptics_switch"),
                )
            }
        }

        // Expandable Component Overrides Section (Collapsed by Default)
        VeilCard(
            tier = VeilSurfaceTier.ELEVATED,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_component_overrides_card"),
        ) {
            val contentColor = LocalContentColor.current
            val mutedColor = contentColor.copy(alpha = 0.72f)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { overridesExpanded = !overridesExpanded }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("theme_component_overrides_header"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_customize_overrides_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = contentColor,
                    )
                    Text(
                        text = stringResource(R.string.theme_customize_overrides_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (activeOverrideCount > 0) {
                    Text(
                        text = stringResource(R.string.theme_customize_overrides_count, activeOverrideCount),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = primaryAccent,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = mutedColor,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = overridesExpanded,
                enter = expandVertically(activeTheme.motion.fluid.toAnimationSpec()) + fadeIn(),
                exit = shrinkVertically(activeTheme.motion.fluid.toAnimationSpec()) + fadeOut(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    ComponentOverrideRows.forEachIndexed { index, meta ->
                        if (index > 0) {
                            HorizontalDivider(color = contentColor.copy(alpha = 0.12f))
                        }
                        ComponentOverrideRowItem(
                            meta = meta,
                            activeTheme = activeTheme,
                            override = componentOverrides[meta.key],
                            accentColor = primaryAccent,
                            wallpaperLuminance = wallpaperLuminance,
                            isAdaptiveNightActive = isAdaptiveNightActive,
                            onSetOverride = { next -> onSetComponentOverride(meta.key, next) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComponentOverrideRowItem(
    meta: ComponentOverrideRowMeta,
    activeTheme: VeilThemeSpec,
    override: VeilComponentOverride?,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onSetOverride: (VeilComponentOverride?) -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val baseTierSpec = activeTheme.surfaceTiers[meta.tier]
        ?: VeilThemePresets.defaultTheme.surfaceTiers.getValue(meta.tier)
    val isInheriting = override == null || (override.inheritMasterTheme && !override.hasAnyOverride)
    val overrideOpacity = (override?.opacity ?: baseTierSpec.opacity).coerceIn(0.08f, 0.95f)
    val overrideBlur = (override?.blurRadiusDp ?: baseTierSpec.blurRadiusDp).coerceIn(0f, 28f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_override_row_${meta.key}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(meta.titleResId),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                )
                Text(
                    text = stringResource(R.string.theme_customize_inherit_master),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                )
            }
            VeilSwitch(
                checked = isInheriting,
                onCheckedChange = { inherit ->
                    if (inherit) {
                        onSetOverride(null)
                    } else {
                        onSetOverride(
                            VeilComponentOverride(
                                opacity = baseTierSpec.opacity.coerceIn(0.08f, 0.95f),
                                blurRadiusDp = baseTierSpec.blurRadiusDp.coerceIn(0f, 28f),
                                inheritMasterTheme = false,
                            ),
                        )
                    }
                },
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isAdaptiveNightActive,
                modifier = Modifier.testTag("theme_override_inherit_switch_${meta.key}"),
            )
        }

        AnimatedVisibility(
            visible = !isInheriting,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                LabeledVeilSlider(
                    title = stringResource(R.string.theme_customize_override_opacity),
                    valueLabel = "${(overrideOpacity * 100f).roundToInt()}%",
                    value = overrideOpacity,
                    valueRange = 0.08f..0.95f,
                    accentColor = accentColor,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    onValueChange = { nextOpacity ->
                        onSetOverride(
                            (override ?: VeilComponentOverride(inheritMasterTheme = false)).copy(
                                opacity = nextOpacity,
                                blurRadiusDp = overrideBlur,
                                inheritMasterTheme = false,
                            ),
                        )
                    },
                    sliderTestTag = "theme_override_opacity_slider_${meta.key}",
                )

                LabeledVeilSlider(
                    title = stringResource(R.string.theme_customize_override_blur),
                    valueLabel = "${overrideBlur.roundToInt()} dp",
                    value = overrideBlur,
                    valueRange = 0f..28f,
                    accentColor = accentColor,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isAdaptiveNightActive,
                    onValueChange = { nextBlur ->
                        onSetOverride(
                            (override ?: VeilComponentOverride(inheritMasterTheme = false)).copy(
                                opacity = overrideOpacity,
                                blurRadiusDp = nextBlur,
                                inheritMasterTheme = false,
                            ),
                        )
                    },
                    sliderTestTag = "theme_override_blur_slider_${meta.key}",
                )

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    VeilPillButton(
                        onClick = { onSetOverride(null) },
                        tier = VeilSurfaceTier.SUBTLE,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("theme_override_reset_btn_${meta.key}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.theme_customize_override_reset),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledVeilSlider(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    wallpaperLuminance: Float,
    isAdaptiveNightActive: Boolean,
    onValueChange: (Float) -> Unit,
    sliderTestTag: String,
) {
    val contentColor = LocalContentColor.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
            )
        }
        VeilSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isAdaptiveNightActive,
            modifier = Modifier.testTag(sliderTestTag),
        )
    }
}

/**
 * Adaptive Night Contrast card built with VeilCard / VeilSwitch / VeilSlider primitives
 * for Tab 3 (Wallpaper & Contrast).
 */
@Composable
fun AdaptiveNightContrastVeilCard(
    adaptiveNightContrastEnabled: Boolean,
    adaptiveContrastStatus: AdaptiveNightContrastStatus,
    onSetAdaptiveNightContrastEnabled: (Boolean) -> Unit,
    onSetAdaptiveContrastBrightnessThresholdPercent: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val primaryAccent = Color(theme.primaryAccentArgb.toInt()).copy(alpha = 1f)
    val wallpaperLuma = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isNightOverrideActive

    VeilCard(
        tier = VeilSurfaceTier.ELEVATED,
        wallpaperLuminance = wallpaperLuma,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wallpaper_hub_adaptive_night_card"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_adaptive_night_contrast_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.settings_adaptive_night_contrast_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                )
            }
            VeilSwitch(
                checked = adaptiveNightContrastEnabled,
                onCheckedChange = onSetAdaptiveNightContrastEnabled,
                wallpaperLuminance = wallpaperLuma,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier.testTag("wallpaper_hub_adaptive_night_switch"),
            )
        }

        AnimatedVisibility(
            visible = adaptiveNightContrastEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_adaptive_brightness_threshold_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = contentColor,
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_adaptive_brightness_threshold_desc,
                                adaptiveContrastStatus.thresholdPercent,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedColor,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${adaptiveContrastStatus.thresholdPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = primaryAccent,
                    )
                }

                VeilSlider(
                    value = adaptiveContrastStatus.thresholdPercent.toFloat().coerceIn(5f, 50f),
                    onValueChange = { onSetAdaptiveContrastBrightnessThresholdPercent(it.roundToInt()) },
                    valueRange = 5f..50f,
                    wallpaperLuminance = wallpaperLuma,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier.testTag("wallpaper_hub_adaptive_threshold_slider"),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val wallpaperLumaPercent = (adaptiveContrastStatus.wallpaperLuminance * 100f).roundToInt().coerceIn(0, 100)
        val brightnessLabel = stringResource(
            R.string.settings_adaptive_status_brightness,
            adaptiveContrastStatus.brightnessPercent,
        )
        val bedtimeLabel = stringResource(
            if (adaptiveContrastStatus.isBedtimeOrNightActive) {
                R.string.settings_adaptive_status_bedtime_active
            } else {
                R.string.settings_adaptive_status_bedtime_off
            },
        )
        val wallpaperLabel = stringResource(
            if (adaptiveContrastStatus.isLightWallpaperRegion) {
                R.string.settings_adaptive_status_wallpaper_light
            } else {
                R.string.settings_adaptive_status_wallpaper_dark
            },
            wallpaperLumaPercent,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .veilSurface(
                    tier = VeilSurfaceTier.SUBTLE,
                    shape = RoundedCornerShape(12.dp),
                    wallpaperLuminance = wallpaperLuma,
                    isAdaptiveNightActive = isNightActive,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("wallpaper_hub_adaptive_status"),
        ) {
            Text(
                text = "$brightnessLabel  ·  $bedtimeLabel  ·  $wallpaperLabel",
                style = MaterialTheme.typography.labelSmall,
                color = if (adaptiveContrastStatus.isNightOverrideActive) primaryAccent else mutedColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
