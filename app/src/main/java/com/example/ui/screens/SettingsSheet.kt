package com.example.ui.screens

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.SystemWidgetProviderUi
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.DualButtonIconKey
import com.example.model.FolderIconKey
import com.example.model.FolderIconPalette
import com.example.model.IconPackInfo
import com.example.model.LauncherUiState
import com.example.model.ListAlignment
import com.example.model.StackedWidgetPage
import com.example.model.WidgetSlotConfig
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.WidgetPickerDialog
import com.example.ui.components.dualButtonVectorForKey
import com.example.ui.components.folderIconForKey
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import java.util.UUID
import kotlin.math.roundToInt

private sealed interface SettingsSubDialog {
    data object PickFavorites : SettingsSubDialog
    data object PickPrimaryButton : SettingsSubDialog
    data object PickSecondaryButton : SettingsSubDialog
    data object PickSwipeLeftButton : SettingsSubDialog
    data object PickSwipeDownButton : SettingsSubDialog
    data object PickSwipeRightButton : SettingsSubDialog
    data object PickMusicApp : SettingsSubDialog
    data object PickIconStyle : SettingsSubDialog
    data object PickHeaderWidget : SettingsSubDialog
    data class AddHeaderStackPage(val widgetId: String) : SettingsSubDialog
    data class PickFolderWidget(val folderId: String) : SettingsSubDialog
    data class AddFolderStackPage(val folderId: String) : SettingsSubDialog
    data class EditFolder(val existing: AppFolder?) : SettingsSubDialog
}

data class PendingFolderWidgetReplace(
    val folderId: String,
    val builtInId: String? = null,
    val builtInLabel: String? = null,
    val provider: SystemWidgetProviderUi? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    state: LauncherUiState,
    systemWidgetProviders: () -> List<SystemWidgetProviderUi>,
    onDismiss: () -> Unit,
    onSetShowBuiltInClock: (Boolean) -> Unit,
    onOpenClockSettings: () -> Unit,
    onSetFolderSectionOffsetDp: (Float) -> Unit,
    onSetShowMusicPlayerOnHome: (Boolean) -> Unit,
    onSetMusicAppKey: (String?) -> Unit,
    onAddHeaderBuiltInWidget: (builtInId: String, label: String) -> Unit,
    onBindSystemWidget: (SystemWidgetProviderUi, (WidgetSlotConfig) -> Unit) -> Unit,
    onAddHeaderAppWidget: (WidgetSlotConfig) -> Unit,
    onRemoveHeaderWidget: (WidgetSlotConfig) -> Unit,
    onSetHeaderWidgetStackable: (widgetId: String, stackable: Boolean) -> Unit,
    onAddPageToHeaderWidget: (widgetId: String, WidgetSlotConfig) -> Unit,
    onRemovePageFromHeaderWidget: (widgetId: String, StackedWidgetPage) -> Unit,
    hasWidgetConflictOnHome: (builtInId: String?, providerComponent: ComponentName?) -> Boolean,
    onClearHomeWidgetConflicts: (builtInId: String?, providerComponent: ComponentName?) -> Unit,
    onReplaceFolderWidget: (folderId: String, newWidget: WidgetSlotConfig, builtInId: String?, providerComponent: ComponentName?) -> Unit,
    onSetFolderTopWidget: (folderId: String, WidgetSlotConfig?) -> Unit,
    onSetFolderWidgetStackable: (folderId: String, stackable: Boolean) -> Unit,
    onAddPageToFolderWidget: (folderId: String, WidgetSlotConfig) -> Unit,
    onRemovePageFromFolderWidget: (folderId: String, StackedWidgetPage) -> Unit,
    onSetShowFolderLabels: (Boolean) -> Unit,
    onSetListAlignment: (String) -> Unit,
    onSetMenuIconScale: (Float) -> Unit,
    onSetIconStyle: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit,
    loadPackDrawableNames: suspend (String) -> List<String>,
    loadPackDrawableBitmap: suspend (String, String) -> ImageBitmap?,
    onSetShowNotificationDots: (Boolean) -> Unit,
    onClearAllAlerts: () -> Unit,
    onSetShowSystemBars: (Boolean) -> Unit,
    onSetFavorites: (List<String>) -> Unit,
    onSaveFolder: (AppFolder) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onSetPrimaryButtonApp: (String?) -> Unit,
    onSetSecondaryButtonApp: (String?) -> Unit,
    onSetButtonSwipeLeftApp: (String?) -> Unit,
    onSetButtonSwipeDownApp: (String?) -> Unit,
    onSetButtonSwipeRightApp: (String?) -> Unit,
    onSetDualButtonIconKey: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    if (!state.isSettingsOpen) return

    BackHandler {
        onDismiss()
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val swipeUpThresholdPx = with(density) { 48.dp.toPx() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subDialog by remember { mutableStateOf<SettingsSubDialog?>(null) }
    var pendingFolderReplace by remember { mutableStateOf<PendingFolderWidgetReplace?>(null) }

    val allApps = remember(state.appsLoadState) {
        when (state.appsLoadState) {
            is AppsLoadState.Ready -> state.appsLoadState.apps
            AppsLoadState.Loading -> emptyList()
        }
    }

    val swipeUpAtBottomConnection = remember(swipeUpThresholdPx) {
        var pushedUp = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && consumed.y == 0f) {
                    pushedUp += -available.y
                    if (pushedUp >= swipeUpThresholdPx) {
                        pushedUp = 0f
                        onDismiss()
                    }
                } else {
                    pushedUp = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y < -850f && consumed.y == 0f) {
                    pushedUp = 0f
                    onDismiss()
                } else {
                    pushedUp = 0f
                }
                return Velocity.Zero
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VeilDarkGlassDeep,
        contentColor = VeilSilver,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("settings_bottom_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(swipeUpAtBottomConnection)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.cd_settings_icon),
                    tint = VeilIceCyan,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.picker_done),
                        tint = VeilMutedSilver,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            SettingsSectionHeader(stringResource(R.string.settings_section_header_widgets))

            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_clock),
                subtitle = stringResource(R.string.settings_show_clock_desc),
                checked = state.preferences.showBuiltInClock,
                onCheckedChange = onSetShowBuiltInClock,
                testTag = "setting_show_clock",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_clock_style),
                subtitle = stringResource(R.string.settings_clock_style_desc),
                onClick = onOpenClockSettings,
                testTag = "setting_clock_style",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_add_header_widget),
                subtitle = if (state.preferences.headerWidgets.isEmpty()) {
                    stringResource(R.string.settings_add_header_widget_desc)
                } else {
                    stringResource(
                        R.string.settings_header_widgets_count,
                        state.preferences.headerWidgets.size,
                    )
                },
                onClick = { subDialog = SettingsSubDialog.PickHeaderWidget },
                testTag = "setting_add_header_widget",
            )

            if (state.preferences.headerWidgets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.preferences.headerWidgets.forEach { widget ->
                        val pages = widget.resolvedPages()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VeilCardGlass,
                            border = BorderStroke(1.dp, VeilHairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Widgets,
                                        contentDescription = null,
                                        tint = VeilIceCyan,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = widget.label.ifBlank {
                                            widget.builtInId ?: stringResource(R.string.picker_widget_title)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeilSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onSetHeaderWidgetStackable(widget.id, !widget.isStackable) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Layers,
                                            contentDescription = stringResource(R.string.widget_stack_toggle),
                                            tint = if (widget.isStackable || pages.size > 1) VeilIceCyan else VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (pages.size < WidgetSlotConfig.MAX_HEADER_STACK_SIZE) {
                                        IconButton(
                                            onClick = { subDialog = SettingsSubDialog.AddHeaderStackPage(widget.id) },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = stringResource(R.string.widget_stack_add),
                                                tint = VeilIceCyan,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveHeaderWidget(widget) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_remove_widget),
                                            tint = VeilErrorSoft,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (widget.isStackable || pages.size > 1) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.widget_stack_count,
                                                pages.size,
                                                WidgetSlotConfig.MAX_HEADER_STACK_SIZE,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeilIceCyan,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        items(pages, key = { it.id }) { page ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.White.copy(alpha = 0.06f),
                                                border = BorderStroke(0.75.dp, VeilHairlineStrong),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                ) {
                                                    Text(
                                                        text = page.label.ifBlank { page.builtInId ?: "Widget" },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VeilSilver,
                                                        maxLines = 1,
                                                    )
                                                    if (pages.size > 1) {
                                                        IconButton(
                                                            onClick = { onRemovePageFromHeaderWidget(widget.id, page) },
                                                            modifier = Modifier.size(20.dp),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Close,
                                                                contentDescription = stringResource(R.string.widget_stack_remove_page),
                                                                tint = VeilMutedSilver,
                                                                modifier = Modifier.size(13.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))
            SettingsSectionHeader(stringResource(R.string.settings_section_music))

            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_music_player),
                subtitle = stringResource(R.string.settings_show_music_player_desc),
                checked = state.preferences.showMusicPlayerOnHome,
                onCheckedChange = onSetShowMusicPlayerOnHome,
                testTag = "setting_show_music_player",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_music_app),
                subtitle = state.musicApp?.label ?: stringResource(R.string.settings_music_app_auto),
                leadingApp = state.musicApp,
                packBitmap = state.musicApp?.let { state.appPackIcons[it.componentKey] },
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                onClick = { subDialog = SettingsSubDialog.PickMusicApp },
                testTag = "setting_music_app",
            )

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))
            SettingsSectionHeader(stringResource(R.string.settings_section_display))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_menu_icon_size),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_menu_icon_size_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "${(state.preferences.menuIconScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = VeilIceCyan,
                )
            }
            Slider(
                value = state.preferences.menuIconScale,
                onValueChange = onSetMenuIconScale,
                valueRange = 0.80f..2.20f,
                colors = SliderDefaults.colors(
                    thumbColor = VeilIceCyan,
                    activeTrackColor = VeilIceCyan,
                    inactiveTrackColor = VeilHairlineStrong,
                ),
                modifier = Modifier.testTag("setting_menu_icon_size_slider"),
            )

            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_folder_labels),
                subtitle = stringResource(R.string.settings_show_folder_labels_desc),
                checked = state.preferences.showFolderLabels,
                onCheckedChange = onSetShowFolderLabels,
                testTag = "setting_show_folder_labels",
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_list_alignment),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_list_alignment_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val isLeft = state.preferences.listAlignment != ListAlignment.RIGHT
                    FilterChip(
                        selected = isLeft,
                        onClick = { onSetListAlignment(ListAlignment.LEFT) },
                        label = { Text(stringResource(R.string.alignment_left)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Transparent,
                            labelColor = VeilMutedSilver,
                            selectedContainerColor = VeilIceCyan.copy(alpha = 0.20f),
                            selectedLabelColor = VeilIceCyan,
                        ),
                        modifier = Modifier.testTag("setting_alignment_left"),
                    )
                    FilterChip(
                        selected = !isLeft,
                        onClick = { onSetListAlignment(ListAlignment.RIGHT) },
                        label = { Text(stringResource(R.string.alignment_right)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Transparent,
                            labelColor = VeilMutedSilver,
                            selectedContainerColor = VeilIceCyan.copy(alpha = 0.20f),
                            selectedLabelColor = VeilIceCyan,
                        ),
                        modifier = Modifier.testTag("setting_alignment_right"),
                    )
                }
            }

            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_notification_dots),
                subtitle = stringResource(R.string.settings_show_notification_dots_desc),
                checked = state.preferences.showNotificationDots,
                onCheckedChange = onSetShowNotificationDots,
                testTag = "setting_show_notification_dots",
            )
            if (state.preferences.showNotificationDots) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VeilCardGlass,
                    border = BorderStroke(0.75.dp, VeilHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = if (state.isDefaultHomeApp) {
                                stringResource(R.string.settings_alerts_status_default_home)
                            } else {
                                stringResource(R.string.settings_alerts_status_need_default_home)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isDefaultHomeApp) VeilIceCyan else VeilSilver,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_alerts_automation_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = VeilMutedSilver,
                        )
                        if (state.activeAlerts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FilterChip(
                                selected = false,
                                onClick = onClearAllAlerts,
                                label = { Text(stringResource(R.string.settings_alerts_clear_all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.06f),
                                    labelColor = VeilIceCyan,
                                ),
                                modifier = Modifier.testTag("setting_clear_all_alerts"),
                            )
                        }
                    }
                }
            }

            val iconStyleSummary = when {
                state.preferences.iconPackPackage != null -> {
                    val packLabel = state.installedIconPacks
                        .firstOrNull { it.packageName == state.preferences.iconPackPackage }
                        ?.label ?: state.preferences.iconPackPackage
                    stringResource(R.string.settings_icon_style_pack_prefix, packLabel)
                }
                state.preferences.useMonochromeIcons -> stringResource(R.string.settings_icon_style_monochrome)
                else -> stringResource(R.string.settings_icon_style_original)
            }
            SettingsActionRow(
                title = stringResource(R.string.settings_icon_style),
                subtitle = iconStyleSummary,
                onClick = { subDialog = SettingsSubDialog.PickIconStyle },
                testTag = "setting_icon_style",
            )

            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_system_bars),
                subtitle = stringResource(R.string.settings_show_system_bars_desc),
                checked = state.preferences.showSystemBars,
                onCheckedChange = onSetShowSystemBars,
                testTag = "setting_show_system_bars",
            )

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))
            SettingsSectionHeader(stringResource(R.string.settings_section_favorites))

            SettingsActionRow(
                title = stringResource(R.string.settings_pick_favorites),
                subtitle = stringResource(R.string.settings_favorites_count, state.favoriteApps.size),
                onClick = { subDialog = SettingsSubDialog.PickFavorites },
                testTag = "setting_pick_favorites",
            )

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SettingsSectionHeader(stringResource(R.string.settings_section_folders))
                TextButton(
                    onClick = { subDialog = SettingsSubDialog.EditFolder(null) },
                    modifier = Modifier.testTag("setting_create_folder_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = VeilIceCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.settings_create_folder),
                        color = VeilIceCyan,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.settings_folder_section_position),
                    style = MaterialTheme.typography.bodyLarge,
                    color = VeilSilver,
                )
                Text(
                    text = "${state.preferences.folderSectionOffsetDp.roundToInt()} dp",
                    style = MaterialTheme.typography.labelMedium,
                    color = VeilIceCyan,
                )
            }
            Slider(
                value = state.preferences.folderSectionOffsetDp,
                onValueChange = onSetFolderSectionOffsetDp,
                valueRange = 0f..240f,
                colors = SliderDefaults.colors(
                    thumbColor = VeilIceCyan,
                    activeTrackColor = VeilIceCyan,
                    inactiveTrackColor = VeilHairlineStrong,
                ),
                modifier = Modifier.testTag("setting_folder_section_position_slider"),
            )
            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.preferences.folders.forEach { folder ->
                    val folderTint = FolderIconPalette.colorFromArgb(folder.iconColorArgb, VeilIceCyan)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VeilCardGlass,
                        border = BorderStroke(1.dp, VeilHairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val folderPackBmp = state.folderPackIcons[folder.id]
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(folderTint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (folderPackBmp != null) {
                                        Image(
                                            bitmap = folderPackBmp,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = folderIconForKey(folder.iconKey),
                                            contentDescription = null,
                                            tint = folderTint,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = VeilSilver,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_folder_apps_count, folder.appKeys.size),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeilMutedSilver,
                                    )
                                }
                                IconButton(
                                    onClick = { subDialog = SettingsSubDialog.EditFolder(folder) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.cd_edit_folder),
                                        tint = VeilMutedSilver,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteFolder(folder.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_folder),
                                        tint = VeilErrorSoft,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = VeilHairline,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )

                            val topWidget = folder.topWidget
                            val folderPages = topWidget?.resolvedPages().orEmpty()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        subDialog = SettingsSubDialog.PickFolderWidget(folder.id)
                                    }
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                                    .testTag("folder_top_widget_${folder.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Widgets,
                                    contentDescription = null,
                                    tint = if (topWidget != null) VeilIceCyan else VeilMutedSilver,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        topWidget == null -> stringResource(R.string.settings_folder_add_widget)
                                        folderPages.size > 1 || topWidget.isStackable -> stringResource(
                                            R.string.settings_folder_widget_stack_count,
                                            folderPages.size,
                                        )
                                        else -> stringResource(
                                            R.string.settings_folder_widget_prefix,
                                            topWidget.label.ifBlank {
                                                topWidget.builtInId ?: ""
                                            },
                                        )
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (topWidget != null) VeilIceCyan else VeilMutedSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (topWidget != null) {
                                    IconButton(
                                        onClick = {
                                            onSetFolderWidgetStackable(folder.id, !topWidget.isStackable)
                                        },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Layers,
                                            contentDescription = stringResource(R.string.widget_stack_toggle),
                                            tint = if (topWidget.isStackable || folderPages.size > 1) VeilIceCyan else VeilMutedSilver,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (folderPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                                        IconButton(
                                            onClick = {
                                                subDialog = SettingsSubDialog.AddFolderStackPage(folder.id)
                                            },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = stringResource(
                                                    R.string.settings_folder_add_stack_widget,
                                                    folderPages.size,
                                                ),
                                                tint = VeilIceCyan,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onSetFolderTopWidget(folder.id, null) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_remove_widget),
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = VeilMutedSilver,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (topWidget != null && (topWidget.isStackable || folderPages.size > 1)) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(folderPages, key = { it.id }) { page ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White.copy(alpha = 0.06f),
                                            border = BorderStroke(0.75.dp, VeilHairlineStrong),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            ) {
                                                Text(
                                                    text = page.label.ifBlank { page.builtInId ?: "Widget" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VeilSilver,
                                                    maxLines = 1,
                                                )
                                                IconButton(
                                                    onClick = { onRemovePageFromFolderWidget(folder.id, page) },
                                                    modifier = Modifier.size(20.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = stringResource(R.string.widget_stack_remove_page),
                                                        tint = VeilMutedSilver,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))
            SettingsSectionHeader(stringResource(R.string.settings_section_dual_button))

            Text(
                text = stringResource(R.string.settings_button_icon_label),
                style = MaterialTheme.typography.bodyMedium,
                color = VeilMutedSilver,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("setting_dual_button_icon_picker"),
            ) {
                items(DualButtonIconKey.allKeys) { key ->
                    val selected = state.preferences.dualButtonIconKey == key
                    val vector = dualButtonVectorForKey(key)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) VeilIceCyan.copy(alpha = 0.22f) else VeilCardGlass,
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) VeilIceCyan else VeilHairline,
                                shape = CircleShape,
                            )
                            .clickable { onSetDualButtonIconKey(key) }
                            .testTag("setting_dual_button_icon_$key"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (vector != null) {
                            Icon(
                                imageVector = vector,
                                contentDescription = key,
                                tint = if (selected) VeilIceCyan else VeilSilver,
                                modifier = Modifier.size(21.dp),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.settings_button_icon_auto),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) VeilIceCyan else VeilSilver,
                            )
                        }
                    }
                }
            }

            SettingsActionRow(
                title = stringResource(R.string.settings_button_tap_app),
                subtitle = state.primaryButtonApp?.label
                    ?: stringResource(R.string.settings_button_not_assigned),
                leadingApp = state.primaryButtonApp,
                packBitmap = state.primaryButtonApp?.let { state.appPackIcons[it.componentKey] },
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                onClick = { subDialog = SettingsSubDialog.PickPrimaryButton },
                testTag = "setting_primary_button_app",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_button_swipe_app),
                subtitle = state.secondaryButtonApp?.label
                    ?: stringResource(R.string.settings_button_not_assigned),
                leadingApp = state.secondaryButtonApp,
                packBitmap = state.secondaryButtonApp?.let { state.appPackIcons[it.componentKey] },
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                onClick = { subDialog = SettingsSubDialog.PickSecondaryButton },
                testTag = "setting_secondary_button_app",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_button_swipe_left_app),
                subtitle = state.swipeLeftButtonApp?.label
                    ?: stringResource(R.string.settings_button_not_assigned),
                leadingApp = state.swipeLeftButtonApp,
                packBitmap = state.swipeLeftButtonApp?.let { state.appPackIcons[it.componentKey] },
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                onClick = { subDialog = SettingsSubDialog.PickSwipeLeftButton },
                testTag = "setting_swipe_left_button_app",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_button_swipe_down_app),
                subtitle = state.swipeDownButtonApp?.label
                    ?: stringResource(R.string.settings_button_not_assigned),
                leadingApp = state.swipeDownButtonApp,
                packBitmap = state.swipeDownButtonApp?.let { state.appPackIcons[it.componentKey] },
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                onClick = { subDialog = SettingsSubDialog.PickSwipeDownButton },
                testTag = "setting_swipe_down_button_app",
            )

            SettingsActionRow(
                title = stringResource(R.string.settings_button_swipe_right_app),
                subtitle = state.swipeRightButtonApp?.label
                    ?: stringResource(R.string.settings_button_not_assigned),
                leadingApp = state.swipeRightButtonApp,
                packBitmap = state.swipeRightButtonApp?.let { state.appPackIcons[it.componentKey] },
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                onClick = { subDialog = SettingsSubDialog.PickSwipeRightButton },
                testTag = "setting_swipe_right_button_app",
            )

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 14.dp))
            SettingsSectionHeader(stringResource(R.string.settings_section_launcher))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val homeIntent = Intent(Settings.ACTION_HOME_SETTINGS)
                        runCatching { context.startActivity(homeIntent) }
                            .onFailure {
                                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            }
                    }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("setting_default_home"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = null,
                    tint = VeilIceCyan,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_default_home),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_default_home_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onExportBackup)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("setting_export_backup"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Backup,
                    contentDescription = null,
                    tint = VeilIceCyan,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_backup_export),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_backup_export_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onImportBackup)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("setting_import_backup"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = null,
                    tint = VeilIceCyan,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_backup_import),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_backup_import_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
            }

            HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 10.dp))

            val accentColor = LocalVeilAccent.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val pkg = context.packageName
                        val marketIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=$pkg"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching {
                            context.startActivity(marketIntent)
                        }.onFailure {
                            val webIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=$pkg"),
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(webIntent) }
                        }
                    }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("setting_app_version"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.settings_version_title,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VeilSilver,
                    )
                    Text(
                        text = stringResource(R.string.settings_version_store_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = VeilMutedSilver,
                )
            }
        }
    }

    when (val current = subDialog) {
        SettingsSubDialog.PickFavorites -> {
            MultiAppPickerDialog(
                title = stringResource(R.string.picker_favorites_title),
                allApps = allApps,
                initialSelected = state.preferences.favoriteAppKeys,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSave = { selected ->
                    onSetFavorites(selected)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickPrimaryButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_tap_app_title),
                allApps = allApps,
                selectedKey = state.preferences.primaryButtonAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetPrimaryButtonApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSecondaryButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_app_title),
                allApps = allApps,
                selectedKey = state.preferences.secondaryButtonAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetSecondaryButtonApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSwipeLeftButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_left_app_title),
                allApps = allApps,
                selectedKey = state.preferences.buttonSwipeLeftAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeLeftApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSwipeDownButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_down_app_title),
                allApps = allApps,
                selectedKey = state.preferences.buttonSwipeDownAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeDownApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickSwipeRightButton -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_swipe_right_app_title),
                allApps = allApps,
                selectedKey = state.preferences.buttonSwipeRightAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetButtonSwipeRightApp(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickMusicApp -> {
            SingleAppPickerDialog(
                title = stringResource(R.string.picker_music_app_title),
                allApps = allApps,
                selectedKey = state.preferences.musicAppKey,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                onDismiss = { subDialog = null },
                onSelect = { key ->
                    onSetMusicAppKey(key)
                    subDialog = null
                },
            )
        }
        SettingsSubDialog.PickIconStyle -> {
            IconStylePickerDialog(
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                selectedPackPackage = state.preferences.iconPackPackage,
                installedPacks = state.installedIconPacks,
                onSelect = { monochrome, packPkg ->
                    onSetIconStyle(monochrome, packPkg)
                    subDialog = null
                },
                onDismiss = { subDialog = null },
            )
        }
        SettingsSubDialog.PickHeaderWidget -> {
            val providers = remember { systemWidgetProviders() }
            WidgetPickerDialog(
                systemProviders = providers,
                allowClear = false,
                onSelectBuiltIn = { builtInId, label ->
                    onAddHeaderBuiltInWidget(builtInId, label)
                    subDialog = null
                },
                onSelectSystemProvider = { provider ->
                    subDialog = null
                    onBindSystemWidget(provider) { slot ->
                        onAddHeaderAppWidget(slot)
                    }
                },
                onClear = { subDialog = null },
                onDismiss = { subDialog = null },
            )
        }
        is SettingsSubDialog.AddHeaderStackPage -> {
            val providers = remember { systemWidgetProviders() }
            WidgetPickerDialog(
                systemProviders = providers,
                allowClear = false,
                onSelectBuiltIn = { builtInId, label ->
                    onAddPageToHeaderWidget(
                        current.widgetId,
                        WidgetSlotConfig(
                            id = "ws_${UUID.randomUUID()}",
                            type = WidgetSlotConfig.TYPE_BUILTIN,
                            builtInId = builtInId,
                            label = label,
                        ),
                    )
                    subDialog = null
                },
                onSelectSystemProvider = { provider ->
                    val targetWidgetId = current.widgetId
                    subDialog = null
                    onBindSystemWidget(provider) { slot ->
                        onAddPageToHeaderWidget(targetWidgetId, slot)
                    }
                },
                onClear = { subDialog = null },
                onDismiss = { subDialog = null },
            )
        }
        is SettingsSubDialog.PickFolderWidget -> {
            val providers = remember { systemWidgetProviders() }
            val existingFolder = state.preferences.folders.firstOrNull { it.id == current.folderId }
            WidgetPickerDialog(
                systemProviders = providers,
                allowClear = existingFolder?.topWidget != null,
                onSelectBuiltIn = { builtInId, label ->
                    subDialog = null
                    if (hasWidgetConflictOnHome(builtInId, null)) {
                        pendingFolderReplace = PendingFolderWidgetReplace(
                            folderId = current.folderId,
                            builtInId = builtInId,
                            builtInLabel = label,
                        )
                    } else {
                        onSetFolderTopWidget(
                            current.folderId,
                            WidgetSlotConfig(
                                id = "fw_${UUID.randomUUID()}",
                                type = WidgetSlotConfig.TYPE_BUILTIN,
                                builtInId = builtInId,
                                label = label,
                            ),
                        )
                    }
                },
                onSelectSystemProvider = { provider ->
                    val folderId = current.folderId
                    subDialog = null
                    if (hasWidgetConflictOnHome(null, provider.provider)) {
                        pendingFolderReplace = PendingFolderWidgetReplace(
                            folderId = folderId,
                            provider = provider,
                        )
                    } else {
                        onBindSystemWidget(provider) { slot ->
                            onSetFolderTopWidget(folderId, slot)
                        }
                    }
                },
                onClear = {
                    onSetFolderTopWidget(current.folderId, null)
                    subDialog = null
                },
                onDismiss = { subDialog = null },
            )
        }
        is SettingsSubDialog.AddFolderStackPage -> {
            val providers = remember { systemWidgetProviders() }
            val existingFolder = state.preferences.folders.firstOrNull { it.id == current.folderId }
            val isStackFull = (existingFolder?.topWidget?.resolvedPages()?.size ?: 0) >= WidgetSlotConfig.MAX_FOLDER_STACK_SIZE
            WidgetPickerDialog(
                systemProviders = providers,
                allowClear = false,
                onSelectBuiltIn = { builtInId, label ->
                    subDialog = null
                    if (hasWidgetConflictOnHome(builtInId, null) || isStackFull) {
                        pendingFolderReplace = PendingFolderWidgetReplace(
                            folderId = current.folderId,
                            builtInId = builtInId,
                            builtInLabel = label,
                        )
                    } else {
                        onAddPageToFolderWidget(
                            current.folderId,
                            WidgetSlotConfig(
                                id = "fws_${UUID.randomUUID()}",
                                type = WidgetSlotConfig.TYPE_BUILTIN,
                                builtInId = builtInId,
                                label = label,
                            ),
                        )
                    }
                },
                onSelectSystemProvider = { provider ->
                    val folderId = current.folderId
                    subDialog = null
                    if (hasWidgetConflictOnHome(null, provider.provider) || isStackFull) {
                        pendingFolderReplace = PendingFolderWidgetReplace(
                            folderId = folderId,
                            provider = provider,
                        )
                    } else {
                        onBindSystemWidget(provider) { slot ->
                            onAddPageToFolderWidget(folderId, slot)
                        }
                    }
                },
                onClear = { subDialog = null },
                onDismiss = { subDialog = null },
            )
        }
        is SettingsSubDialog.EditFolder -> {
            val otherFolderAppKeys = remember(state.preferences.folders, current.existing?.id) {
                state.preferences.folders
                    .asSequence()
                    .filter { it.id != current.existing?.id }
                    .flatMap { it.appKeys.asSequence() }
                    .toSet()
            }
            FolderEditorDialog(
                existing = current.existing,
                allApps = allApps,
                otherFolderAppKeys = otherFolderAppKeys,
                installedIconPacks = state.installedIconPacks,
                defaultIconPackPackage = state.preferences.iconPackPackage,
                useMonochromeIcons = state.preferences.useMonochromeIcons,
                appPackIcons = state.appPackIcons,
                loadPackDrawableNames = loadPackDrawableNames,
                loadPackDrawableBitmap = loadPackDrawableBitmap,
                systemWidgetProviders = systemWidgetProviders,
                hasWidgetConflictOnHome = hasWidgetConflictOnHome,
                onClearHomeWidgetConflicts = onClearHomeWidgetConflicts,
                onBindSystemWidget = onBindSystemWidget,
                onDismiss = { subDialog = null },
                onSave = { folder ->
                    onSaveFolder(folder)
                    subDialog = null
                },
            )
        }
        null -> Unit
    }

    val pendingReplace = pendingFolderReplace
    if (pendingReplace != null) {
        ReplaceFolderWidgetDialog(
            onConfirmReplace = {
                pendingFolderReplace = null
                if (pendingReplace.builtInId != null) {
                    onReplaceFolderWidget(
                        pendingReplace.folderId,
                        WidgetSlotConfig(
                            id = "fw_${UUID.randomUUID()}",
                            type = WidgetSlotConfig.TYPE_BUILTIN,
                            builtInId = pendingReplace.builtInId,
                            label = pendingReplace.builtInLabel.orEmpty(),
                        ),
                        pendingReplace.builtInId,
                        null,
                    )
                } else if (pendingReplace.provider != null) {
                    onBindSystemWidget(pendingReplace.provider) { slot ->
                        onReplaceFolderWidget(
                            pendingReplace.folderId,
                            slot,
                            null,
                            pendingReplace.provider.provider,
                        )
                    }
                }
            },
            onDismiss = { pendingFolderReplace = null },
        )
    }
}

@Composable
fun ReplaceFolderWidgetDialog(
    onConfirmReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF510141D),
        titleContentColor = VeilSilver,
        textContentColor = VeilMutedSilver,
        title = {
            Text(
                text = stringResource(R.string.widget_replace_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.widget_replace_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmReplace,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VeilIceCyan,
                    contentColor = Color(0xFF06131A),
                ),
            ) {
                Text(stringResource(R.string.widget_replace_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_cancel), color = VeilSilver)
            }
        },
    )
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = VeilIceCyan,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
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
                color = VeilSilver,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VeilMutedSilver,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF06131A),
                checkedTrackColor = VeilIceCyan,
                uncheckedThumbColor = VeilMutedSilver,
                uncheckedTrackColor = VeilCardGlass,
                uncheckedBorderColor = VeilHairlineStrong,
            ),
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    leadingApp: AppItem? = null,
    packBitmap: ImageBitmap? = null,
    useMonochromeIcons: Boolean = true,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
    ) {
        if (leadingApp != null) {
            MonochromeAppIcon(
                app = leadingApp,
                size = 30.dp,
                packBitmap = packBitmap,
                monochrome = useMonochromeIcons,
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = VeilSilver,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VeilMutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = VeilMutedSilver,
        )
    }
}

@Composable
fun MultiAppPickerDialog(
    title: String,
    allApps: List<AppItem>,
    initialSelected: List<String>,
    useMonochromeIcons: Boolean = true,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    showReorder: Boolean = true,
    enableFolderFilterToggle: Boolean = false,
    otherFolderAppKeys: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val selectedKeys = remember { mutableStateListOf<String>().apply { addAll(initialSelected) } }
    val initialSelectedSet = remember(initialSelected) { initialSelected.toSet() }
    val initiallyAssignedAnyFolder = remember(otherFolderAppKeys, initialSelectedSet) {
        otherFolderAppKeys + initialSelectedSet
    }
    var showUnassignedOnly by remember { mutableStateOf(true) }
    val appByKey = remember(allApps) { allApps.associateBy { it.componentKey } }
    var search by remember { mutableStateOf("") }
    val selectedSnapshot = selectedKeys.toSet()
    val filtered = remember(
        allApps,
        search,
        enableFolderFilterToggle,
        showUnassignedOnly,
        initiallyAssignedAnyFolder,
        initialSelectedSet,
        selectedSnapshot,
    ) {
        val q = search.trim().lowercase()
        allApps.filter { app ->
            val filterMatches = if (!enableFolderFilterToggle) {
                true
            } else if (showUnassignedOnly) {
                app.componentKey !in initiallyAssignedAnyFolder
            } else {
                app.componentKey in initialSelectedSet || app.componentKey in selectedSnapshot
            }
            val queryMatches = q.isEmpty() || app.label.lowercase().contains(q)
            filterMatches && queryMatches
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF210141D),
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (showReorder && selectedKeys.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_selected_order_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = VeilIceCyan,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VeilCardGlass,
                        border = BorderStroke(1.dp, VeilHairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 152.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            itemsIndexed(selectedKeys, key = { _, k -> "sel_$k" }) { idx, key ->
                                val app = appByKey[key]
                                if (app != null) {
                                    SelectedReorderRow(
                                        app = app,
                                        index = idx,
                                        total = selectedKeys.size,
                                        useMonochromeIcons = useMonochromeIcons,
                                        packBitmap = appPackIcons[key],
                                        onMoveUp = {
                                            if (idx > 0) {
                                                val item = selectedKeys.removeAt(idx)
                                                selectedKeys.add(idx - 1, item)
                                            }
                                        },
                                        onMoveDown = {
                                            if (idx < selectedKeys.lastIndex) {
                                                val item = selectedKeys.removeAt(idx)
                                                selectedKeys.add(idx + 1, item)
                                            }
                                        },
                                        onRemove = { selectedKeys.removeAt(idx) },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (enableFolderFilterToggle) {
                    FolderAppsFilterSwitch(
                        showUnassignedOnly = showUnassignedOnly,
                        onToggle = { showUnassignedOnly = it },
                        testTag = "add_apps_filter_switch",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                PickerSearchField(value = search, onValueChange = { search = it })
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item(key = "empty_filtered_apps") {
                            val emptyText = when {
                                search.isNotBlank() -> stringResource(R.string.drawer_empty_results)
                                enableFolderFilterToggle && showUnassignedOnly ->
                                    stringResource(R.string.picker_folder_apps_empty_unassigned)
                                enableFolderFilterToggle ->
                                    stringResource(R.string.picker_folder_apps_empty_in_folder)
                                else -> stringResource(R.string.drawer_empty_results)
                            }
                            Text(
                                text = emptyText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeilMutedSilver,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 12.dp),
                            )
                        }
                    } else {
                        items(filtered, key = { it.componentKey }) { app ->
                            val checked = app.componentKey in selectedKeys
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (checked) selectedKeys.remove(app.componentKey)
                                        else selectedKeys.add(app.componentKey)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                MonochromeAppIcon(
                                    app = app,
                                    size = 28.dp,
                                    packBitmap = appPackIcons[app.componentKey],
                                    monochrome = useMonochromeIcons,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        if (isNowChecked) {
                                            if (app.componentKey !in selectedKeys) selectedKeys.add(app.componentKey)
                                        } else {
                                            selectedKeys.remove(app.componentKey)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = VeilIceCyan,
                                        checkmarkColor = Color(0xFF06131A),
                                        uncheckedColor = VeilMutedSilver,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(selectedKeys.toList()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VeilIceCyan,
                            contentColor = Color(0xFF06131A),
                        ),
                    ) {
                        Text(stringResource(R.string.picker_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderAppsFilterSwitch(
    showUnassignedOnly: Boolean,
    onToggle: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VeilCardGlass,
        border = BorderStroke(1.dp, VeilHairline),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.picker_folder_filter_in_folder),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (!showUnassignedOnly) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (!showUnassignedOnly) VeilIceCyan else VeilMutedSilver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(false) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("${testTag}_left_label"),
                )
                Switch(
                    checked = showUnassignedOnly,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF06131A),
                        checkedTrackColor = VeilIceCyan,
                        uncheckedThumbColor = Color(0xFF06131A),
                        uncheckedTrackColor = VeilIceCyan.copy(alpha = 0.72f),
                        uncheckedBorderColor = VeilIceCyan,
                    ),
                    modifier = Modifier.testTag("${testTag}_switch"),
                )
                Text(
                    text = stringResource(R.string.picker_folder_filter_unassigned),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (showUnassignedOnly) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (showUnassignedOnly) VeilIceCyan else VeilMutedSilver,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(true) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("${testTag}_right_label"),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (showUnassignedOnly) {
                    stringResource(R.string.picker_folder_filter_desc_unassigned)
                } else {
                    stringResource(R.string.picker_folder_filter_desc_in_folder)
                },
                style = MaterialTheme.typography.bodySmall,
                color = VeilMutedSilver,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SelectedReorderRow(
    app: AppItem,
    index: Int,
    total: Int,
    useMonochromeIcons: Boolean,
    packBitmap: ImageBitmap?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        MonochromeAppIcon(
            app = app,
            size = 20.dp,
            packBitmap = packBitmap,
            monochrome = useMonochromeIcons,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyMedium,
            color = VeilSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onMoveUp,
            enabled = index > 0,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(R.string.cd_move_up),
                tint = if (index > 0) VeilIceCyan else VeilHairlineStrong,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = index < total - 1,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cd_move_down),
                tint = if (index < total - 1) VeilIceCyan else VeilHairlineStrong,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(26.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.picker_clear),
                tint = VeilMutedSilver,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun SingleAppPickerDialog(
    title: String,
    allApps: List<AppItem>,
    selectedKey: String?,
    useMonochromeIcons: Boolean = true,
    appPackIcons: Map<String, ImageBitmap> = emptyMap(),
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(allApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) allApps else allApps.filter { it.label.lowercase().contains(q) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF210141D),
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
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
                    items(filtered, key = { it.componentKey }) { app ->
                        val isSelected = app.componentKey == selectedKey
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) VeilIceCyan.copy(alpha = 0.14f) else Color.Transparent,
                                )
                                .clickable { onSelect(app.componentKey) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            MonochromeAppIcon(
                                app = app,
                                size = 28.dp,
                                packBitmap = appPackIcons[app.componentKey],
                                monochrome = useMonochromeIcons,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) VeilIceCyan else VeilSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = VeilIceCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { onSelect(null) },
                        border = BorderStroke(1.dp, VeilHairlineStrong),
                    ) {
                        Text(stringResource(R.string.picker_clear), color = VeilMutedSilver)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilSilver)
                    }
                }
            }
        }
    }
}

@Composable
fun FolderEditorDialog(
    existing: AppFolder?,
    allApps: List<AppItem>,
    otherFolderAppKeys: Set<String> = emptySet(),
    installedIconPacks: List<IconPackInfo>,
    defaultIconPackPackage: String?,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    loadPackDrawableNames: suspend (String) -> List<String>,
    loadPackDrawableBitmap: suspend (String, String) -> ImageBitmap?,
    systemWidgetProviders: () -> List<SystemWidgetProviderUi>,
    hasWidgetConflictOnHome: (builtInId: String?, providerComponent: ComponentName?) -> Boolean = { _, _ -> false },
    onClearHomeWidgetConflicts: (builtInId: String?, providerComponent: ComponentName?) -> Unit = { _, _ -> },
    onBindSystemWidget: (SystemWidgetProviderUi, (WidgetSlotConfig) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (AppFolder) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: FolderIconKey.DEFAULT) }
    var iconColorArgb by remember { mutableStateOf(existing?.iconColorArgb) }
    var iconPackPackage by remember { mutableStateOf(existing?.iconPackPackage) }
    var iconPackDrawable by remember { mutableStateOf(existing?.iconPackDrawable) }
    var topWidget by remember { mutableStateOf(existing?.topWidget) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var pendingDraftReplace by remember { mutableStateOf<PendingFolderWidgetReplace?>(null) }
    var showPackIconPicker by remember { mutableStateOf(false) }
    var selectedPackBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(iconPackPackage, iconPackDrawable) {
        val pkg = iconPackPackage
        val drawable = iconPackDrawable
        selectedPackBitmap = if (!pkg.isNullOrBlank() && !drawable.isNullOrBlank()) {
            loadPackDrawableBitmap(pkg, drawable)
        } else {
            null
        }
    }

    val selectedKeys = remember {
        mutableStateListOf<String>().apply {
            existing?.appKeys?.let { addAll(it) }
        }
    }
    val initialSelectedSet = remember(existing?.id) {
        existing?.appKeys?.toSet().orEmpty()
    }
    val initiallyAssignedAnyFolder = remember(otherFolderAppKeys, initialSelectedSet) {
        otherFolderAppKeys + initialSelectedSet
    }
    var showUnassignedOnly by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    val selectedSnapshot = selectedKeys.toSet()
    val filtered = remember(
        allApps,
        search,
        showUnassignedOnly,
        initiallyAssignedAnyFolder,
        initialSelectedSet,
        selectedSnapshot,
    ) {
        val q = search.trim().lowercase()
        allApps.filter { app ->
            val filterMatches = if (showUnassignedOnly) {
                app.componentKey !in initiallyAssignedAnyFolder
            } else {
                app.componentKey in initialSelectedSet || app.componentKey in selectedSnapshot
            }
            val queryMatches = q.isEmpty() || app.label.lowercase().contains(q)
            filterMatches && queryMatches
        }
    }

    val previewTint = FolderIconPalette.colorFromArgb(
        iconColorArgb,
        Color(FolderIconPalette.presets.first().toInt()),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 760.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF210141D),
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = if (existing == null) {
                        stringResource(R.string.picker_folder_title_create)
                    } else {
                        stringResource(R.string.picker_folder_title_edit)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Single scrollable body so Folder name through Top widget scroll up out of the way,
                // giving full space to the apps list.
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .testTag("folder_editor_scroll_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    item(key = "editor_name") {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.picker_folder_name_label)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VeilIceCyan,
                                unfocusedBorderColor = VeilHairlineStrong,
                                focusedLabelColor = VeilIceCyan,
                                unfocusedLabelColor = VeilMutedSilver,
                                focusedTextColor = VeilSilver,
                                unfocusedTextColor = VeilSilver,
                                cursorColor = VeilIceCyan,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("folder_name_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_icon") {
                        Text(
                            text = stringResource(R.string.picker_folder_category_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilMutedSilver,
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            items(FolderIconKey.allKeys) { key ->
                                val selected = key == iconKey && iconPackDrawable == null
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) previewTint.copy(alpha = 0.22f) else VeilCardGlass,
                                        )
                                        .border(
                                            width = if (selected) 1.dp else 0.dp,
                                            color = if (selected) previewTint else Color.Transparent,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            iconKey = key
                                            iconPackPackage = null
                                            iconPackDrawable = null
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = folderIconForKey(key),
                                        contentDescription = key,
                                        tint = if (selected) previewTint else VeilSilver,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VeilCardGlass,
                                border = BorderStroke(
                                    1.dp,
                                    if (iconPackDrawable != null) VeilIceCyan else VeilHairline,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showPackIconPicker = true }
                                    .testTag("folder_choose_pack_icon"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    if (selectedPackBitmap != null) {
                                        Image(
                                            bitmap = selectedPackBitmap!!,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Apps,
                                            contentDescription = null,
                                            tint = VeilIceCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (!iconPackDrawable.isNullOrBlank()) {
                                            stringResource(R.string.picker_folder_pack_icon_selected, iconPackDrawable!!)
                                        } else {
                                            stringResource(R.string.picker_folder_pack_icon)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (iconPackDrawable != null) VeilIceCyan else VeilSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = VeilMutedSilver,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            if (iconPackDrawable != null) {
                                IconButton(
                                    onClick = {
                                        iconPackPackage = null
                                        iconPackDrawable = null
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.picker_folder_pack_icon_clear),
                                        tint = VeilMutedSilver,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_color") {
                        Text(
                            text = stringResource(R.string.picker_folder_color_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilMutedSilver,
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            modifier = Modifier.testTag("folder_color_palette"),
                        ) {
                            items(FolderIconPalette.presets) { argb ->
                                val swatchColor = Color(argb.toInt())
                                val isSelected = (iconColorArgb ?: FolderIconPalette.presets.first()) == argb
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) Color.White else VeilHairlineStrong,
                                            shape = CircleShape,
                                        )
                                        .clickable { iconColorArgb = argb }
                                        .testTag("folder_color_swatch_${argb.toString(16)}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF0A0D12),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_widget") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_folder_top_widget_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = VeilMutedSilver,
                            )
                            val editorPages = topWidget?.resolvedPages().orEmpty()
                            if (topWidget != null) {
                                Text(
                                    text = stringResource(
                                        R.string.widget_stack_count,
                                        editorPages.size,
                                        WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VeilIceCyan,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        val editorPages = topWidget?.resolvedPages().orEmpty()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VeilCardGlass,
                            border = BorderStroke(1.dp, VeilHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (topWidget == null || editorPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                                        showWidgetPicker = true
                                    }
                                }
                                .testTag("folder_editor_top_widget"),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Widgets,
                                        contentDescription = null,
                                        tint = if (topWidget != null) VeilIceCyan else VeilMutedSilver,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = when {
                                            topWidget == null -> stringResource(R.string.settings_folder_widget_none)
                                            editorPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE -> stringResource(
                                                R.string.settings_folder_add_stack_widget,
                                                editorPages.size,
                                            )
                                            else -> stringResource(
                                                R.string.settings_folder_widget_stack_count,
                                                editorPages.size,
                                            )
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (topWidget != null) VeilSilver else VeilMutedSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (topWidget != null) {
                                        IconButton(
                                            onClick = {
                                                val w = topWidget!!
                                                topWidget = w.copy(isStackable = !w.isStackable)
                                            },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Layers,
                                                contentDescription = stringResource(R.string.widget_stack_toggle),
                                                tint = if (topWidget?.isStackable == true || editorPages.size > 1) VeilIceCyan else VeilMutedSilver,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        if (editorPages.size < WidgetSlotConfig.MAX_FOLDER_STACK_SIZE) {
                                            IconButton(
                                                onClick = { showWidgetPicker = true },
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = stringResource(R.string.widget_stack_add),
                                                    tint = VeilIceCyan,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { topWidget = null },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_remove_widget),
                                                tint = VeilMutedSilver,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (editorPages.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        items(editorPages, key = { it.id }) { page ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color.White.copy(alpha = 0.06f),
                                                border = BorderStroke(0.75.dp, VeilHairlineStrong),
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                ) {
                                                    Text(
                                                        text = page.label.ifBlank { page.builtInId ?: "Widget" },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VeilSilver,
                                                        maxLines = 1,
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            topWidget = topWidget?.withRemovedPage(page.id)
                                                        },
                                                        modifier = Modifier.size(20.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = stringResource(R.string.widget_stack_remove_page),
                                                            tint = VeilMutedSilver,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "editor_apps_controls") {
                        Text(
                            text = stringResource(R.string.picker_folder_apps_label, selectedKeys.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilIceCyan,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FolderAppsFilterSwitch(
                            showUnassignedOnly = showUnassignedOnly,
                            onToggle = { showUnassignedOnly = it },
                            testTag = "edit_folder_filter_switch",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PickerSearchField(value = search, onValueChange = { search = it })
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (filtered.isEmpty()) {
                        item(key = "editor_empty_apps") {
                            val emptyText = when {
                                search.isNotBlank() -> stringResource(R.string.drawer_empty_results)
                                showUnassignedOnly -> stringResource(R.string.picker_folder_apps_empty_unassigned)
                                else -> stringResource(R.string.picker_folder_apps_empty_in_folder)
                            }
                            Text(
                                text = emptyText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeilMutedSilver,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp, horizontal = 12.dp),
                            )
                        }
                    } else {
                        items(filtered, key = { it.componentKey }) { app ->
                            val checked = app.componentKey in selectedKeys
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (checked) selectedKeys.remove(app.componentKey)
                                        else selectedKeys.add(app.componentKey)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                MonochromeAppIcon(
                                    app = app,
                                    size = 26.dp,
                                    packBitmap = appPackIcons[app.componentKey],
                                    monochrome = useMonochromeIcons,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeilSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isNowChecked ->
                                        if (isNowChecked) {
                                            if (app.componentKey !in selectedKeys) selectedKeys.add(app.componentKey)
                                        } else {
                                            selectedKeys.remove(app.componentKey)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = VeilIceCyan,
                                        checkmarkColor = Color(0xFF06131A),
                                        uncheckedColor = VeilMutedSilver,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            onSave(
                                AppFolder(
                                    id = existing?.id ?: "",
                                    name = name.trim(),
                                    iconKey = iconKey,
                                    iconColorArgb = iconColorArgb,
                                    iconPackPackage = iconPackPackage,
                                    iconPackDrawable = iconPackDrawable,
                                    topWidget = topWidget,
                                    appKeys = selectedKeys.toList(),
                                ),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VeilIceCyan,
                            contentColor = Color(0xFF06131A),
                        ),
                    ) {
                        Text(stringResource(R.string.picker_save))
                    }
                }
            }
        }
    }

    if (showWidgetPicker) {
        val providers = remember { systemWidgetProviders() }
        val isStackFull = (topWidget?.resolvedPages()?.size ?: 0) >= WidgetSlotConfig.MAX_FOLDER_STACK_SIZE
        WidgetPickerDialog(
            systemProviders = providers,
            allowClear = topWidget != null,
            onSelectBuiltIn = { builtInId, label ->
                showWidgetPicker = false
                if (hasWidgetConflictOnHome(builtInId, null) || isStackFull) {
                    pendingDraftReplace = PendingFolderWidgetReplace(
                        folderId = existing?.id.orEmpty(),
                        builtInId = builtInId,
                        builtInLabel = label,
                    )
                } else {
                    val newSlot = WidgetSlotConfig(
                        id = "fw_${UUID.randomUUID()}",
                        type = WidgetSlotConfig.TYPE_BUILTIN,
                        builtInId = builtInId,
                        label = label,
                    )
                    topWidget = topWidget?.withAddedPage(
                        newSlot.toRootPage(),
                        WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                    ) ?: newSlot
                }
            },
            onSelectSystemProvider = { provider ->
                showWidgetPicker = false
                if (hasWidgetConflictOnHome(null, provider.provider) || isStackFull) {
                    pendingDraftReplace = PendingFolderWidgetReplace(
                        folderId = existing?.id.orEmpty(),
                        provider = provider,
                    )
                } else {
                    onBindSystemWidget(provider) { slot ->
                        topWidget = topWidget?.withAddedPage(
                            slot.toRootPage(),
                            WidgetSlotConfig.MAX_FOLDER_STACK_SIZE,
                        ) ?: slot
                    }
                }
            },
            onClear = {
                topWidget = null
                showWidgetPicker = false
            },
            onDismiss = { showWidgetPicker = false },
        )
    }

    val draftReplace = pendingDraftReplace
    if (draftReplace != null) {
        ReplaceFolderWidgetDialog(
            onConfirmReplace = {
                pendingDraftReplace = null
                if (draftReplace.builtInId != null) {
                    onClearHomeWidgetConflicts(draftReplace.builtInId, null)
                    topWidget = WidgetSlotConfig(
                        id = "fw_${UUID.randomUUID()}",
                        type = WidgetSlotConfig.TYPE_BUILTIN,
                        builtInId = draftReplace.builtInId,
                        label = draftReplace.builtInLabel.orEmpty(),
                    )
                } else if (draftReplace.provider != null) {
                    onClearHomeWidgetConflicts(null, draftReplace.provider.provider)
                    onBindSystemWidget(draftReplace.provider) { slot ->
                        topWidget = slot
                    }
                }
            },
            onDismiss = { pendingDraftReplace = null },
        )
    }

    if (showPackIconPicker) {
        IconPackDrawablePickerDialog(
            title = stringResource(R.string.picker_folder_pack_icon),
            installedPacks = installedIconPacks,
            initialPackPackage = iconPackPackage ?: defaultIconPackPackage,
            hasOverride = false,
            loadPackDrawableNames = loadPackDrawableNames,
            loadPackDrawableBitmap = loadPackDrawableBitmap,
            onSelect = { packPkg, drawableName ->
                iconPackPackage = packPkg
                iconPackDrawable = drawableName
                showPackIconPicker = false
            },
            onResetToDefault = null,
            onDismiss = { showPackIconPicker = false },
        )
    }
}

@Composable
private fun IconStylePickerDialog(
    useMonochromeIcons: Boolean,
    selectedPackPackage: String?,
    installedPacks: List<IconPackInfo>,
    onSelect: (useMonochrome: Boolean, iconPackPackage: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF210141D),
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.picker_icon_style_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(14.dp))

                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_monochrome),
                    selected = selectedPackPackage == null && useMonochromeIcons,
                    onClick = { onSelect(true, null) },
                )
                Spacer(modifier = Modifier.height(6.dp))
                IconStyleChoiceRow(
                    title = stringResource(R.string.settings_icon_style_original),
                    selected = selectedPackPackage == null && !useMonochromeIcons,
                    onClick = { onSelect(false, null) },
                )

                HorizontalDivider(color = VeilHairline, modifier = Modifier.padding(vertical = 12.dp))
                Text(
                    text = stringResource(R.string.picker_icon_pack_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = VeilIceCyan,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (installedPacks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_icon_pack_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(installedPacks, key = { it.packageName }) { pack ->
                            IconStyleChoiceRow(
                                title = pack.label,
                                selected = selectedPackPackage == pack.packageName,
                                onClick = { onSelect(useMonochromeIcons, pack.packageName) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_done), color = VeilIceCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun IconStyleChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) VeilIceCyan.copy(alpha = 0.14f) else VeilCardGlass)
            .border(
                width = 1.dp,
                color = if (selected) VeilIceCyan else VeilHairline,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Palette,
            contentDescription = null,
            tint = if (selected) VeilIceCyan else VeilMutedSilver,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) VeilIceCyan else VeilSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = VeilIceCyan,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun IconPackDrawablePickerDialog(
    title: String,
    installedPacks: List<IconPackInfo>,
    initialPackPackage: String?,
    hasOverride: Boolean = false,
    loadPackDrawableNames: suspend (String) -> List<String>,
    loadPackDrawableBitmap: suspend (String, String) -> ImageBitmap?,
    onSelect: (packPackage: String, drawableName: String) -> Unit,
    onResetToDefault: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var activePackPackage by remember(installedPacks, initialPackPackage) {
        mutableStateOf(
            installedPacks.firstOrNull { it.packageName == initialPackPackage }?.packageName
                ?: installedPacks.firstOrNull()?.packageName,
        )
    }
    var drawableNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(activePackPackage) {
        val pkg = activePackPackage
        drawableNames = if (!pkg.isNullOrBlank()) loadPackDrawableNames(pkg) else emptyList()
    }

    val filtered = remember(drawableNames, search) {
        val q = search.trim().lowercase()
        val list = if (q.isEmpty()) drawableNames else drawableNames.filter { it.lowercase().contains(q) }
        list.take(240)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF210141D),
            border = BorderStroke(1.dp, VeilHairlineStrong),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (installedPacks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_icon_pack_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VeilMutedSilver,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    if (installedPacks.size > 1) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(installedPacks, key = { it.packageName }) { pack ->
                                val selected = pack.packageName == activePackPackage
                                FilterChip(
                                    selected = selected,
                                    onClick = { activePackPackage = pack.packageName },
                                    label = { Text(pack.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color.Transparent,
                                        labelColor = VeilMutedSilver,
                                        selectedContainerColor = VeilIceCyan.copy(alpha = 0.20f),
                                        selectedLabelColor = VeilIceCyan,
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(stringResource(R.string.picker_pack_icon_search)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = VeilMutedSilver,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VeilIceCyan,
                            unfocusedBorderColor = VeilHairlineStrong,
                            focusedTextColor = VeilSilver,
                            unfocusedTextColor = VeilSilver,
                            focusedPlaceholderColor = VeilMutedSilver,
                            unfocusedPlaceholderColor = VeilMutedSilver,
                            cursorColor = VeilIceCyan,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (filtered.isEmpty()) {
                        Text(
                            text = stringResource(R.string.picker_pack_icon_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        val pkg = activePackPackage ?: ""
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 360.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            gridItems(filtered, key = { "${pkg}_$it" }) { drawableName ->
                                var iconBmp by remember(pkg, drawableName) { mutableStateOf<ImageBitmap?>(null) }
                                LaunchedEffect(pkg, drawableName) {
                                    iconBmp = loadPackDrawableBitmap(pkg, drawableName)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VeilCardGlass)
                                        .border(0.75.dp, VeilHairline, RoundedCornerShape(12.dp))
                                        .clickable { onSelect(pkg, drawableName) }
                                        .padding(8.dp)
                                        .testTag("pack_icon_choice_$drawableName"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val bmp = iconBmp
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = drawableName,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(34.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (hasOverride && onResetToDefault != null) {
                        TextButton(
                            onClick = onResetToDefault,
                            modifier = Modifier.testTag("pack_icon_reset_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_app_pack_icon_reset),
                                color = VeilIceCyan,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilSilver)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerSearchField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(stringResource(R.string.drawer_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = VeilMutedSilver,
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VeilIceCyan,
            unfocusedBorderColor = VeilHairlineStrong,
            focusedTextColor = VeilSilver,
            unfocusedTextColor = VeilSilver,
            focusedPlaceholderColor = VeilMutedSilver,
            unfocusedPlaceholderColor = VeilMutedSilver,
            cursorColor = VeilIceCyan,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
