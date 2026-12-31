package com.example.ui.screens

import android.content.ComponentName
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ContactsRepository
import com.example.data.SystemWidgetProviderUi
import com.example.model.AnalogClockColorMode
import com.example.model.AnalogClockStyleId
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.BuiltInWidgetId
import com.example.model.DeviceContact
import com.example.model.FolderIconKey
import com.example.model.FolderQuickSlot
import com.example.model.IconPackInfo
import com.example.model.ObsidianWidgetDefaults
import com.example.model.UnifiedVeilColorScale
import com.example.model.WeatherWidgetBackgroundMode
import com.example.model.WidgetSlotConfig
import com.example.model.normalizeQuickSlots
import com.example.ui.components.ContactAvatarCircle
import com.example.ui.components.FolderVectorGlyph
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.components.SingleContactPickerDialog
import com.example.ui.components.WidgetPickerDialog
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveContrastColor
import com.example.ui.theme.veilFocusGuard
import java.util.UUID

@Composable
fun FolderEditorDialog(
    existing: AppFolder?,
    allApps: List<AppItem>,
    otherFolderAppKeys: Set<String> = emptySet(),
    installedIconPacks: List<IconPackInfo>,
    defaultIconPackPackage: String?,
    globalFolderColorArgb: Long? = null,
    useMonochromeIcons: Boolean,
    useFilledColorIcons: Boolean = false,
    appPackIcons: Map<String, ImageBitmap>,
    deviceContacts: List<DeviceContact> = emptyList(),
    hasContactsPermission: Boolean = false,
    onRequestContactsPermission: () -> Unit = {},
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
    var iconPackPackage by remember { mutableStateOf(existing?.iconPackPackage) }
    var iconPackDrawable by remember { mutableStateOf(existing?.iconPackDrawable) }
    var topWidget by remember { mutableStateOf(existing?.topWidget) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var pendingDraftReplace by remember { mutableStateOf<PendingFolderWidgetReplace?>(null) }
    var showPackIconPicker by remember { mutableStateOf(false) }
    var selectedPackBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val quickSlots = remember(existing?.id) {
        mutableStateListOf<FolderQuickSlot>().apply {
            existing?.quickSlots?.normalizeQuickSlots()?.let { addAll(it) }
        }
    }
    var selectedQuickSlotIndex by remember { mutableStateOf<Int?>(null) }
    var slotActionTargetIndex by remember { mutableStateOf<Int?>(null) }
    var showQuickSlotTypeChooser by remember { mutableStateOf(false) }
    var showQuickSlotAppPicker by remember { mutableStateOf(false) }
    var showQuickSlotContactPicker by remember { mutableStateOf(false) }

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

    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val activeAccent = LocalVeilAccent.current
    val veilTheme = LocalVeilTheme.current
    val previewTint = resolveAdaptiveContrastColor(
        UnifiedVeilColorScale.colorFromArgb(globalFolderColorArgb) ?: activeAccent,
        adaptiveContrast,
    )

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 760.dp)
            .testTag("folder_editor_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val hairlineColor = contentColor.copy(alpha = 0.14f)
        val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
        val containerTintColor = contentColor.copy(alpha = 0.08f)

        Text(
            text = if (existing == null) {
                stringResource(R.string.picker_folder_title_create)
            } else {
                stringResource(R.string.picker_folder_title_edit)
            },
            style = MaterialTheme.typography.headlineMedium,
            color = contentColor,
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
                        focusedBorderColor = activeAccent,
                        unfocusedBorderColor = hairlineStrongColor,
                        focusedLabelColor = activeAccent,
                        unfocusedLabelColor = mutedColor,
                        focusedTextColor = contentColor,
                        unfocusedTextColor = contentColor,
                        cursorColor = activeAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .veilFocusGuard(scrollKey = name)
                        .testTag("folder_name_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "editor_icon") {
                Text(
                    text = stringResource(R.string.picker_folder_category_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedColor,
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
                                    if (selected) previewTint.copy(alpha = 0.22f) else containerTintColor,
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
                            FolderVectorGlyph(
                                iconKey = key,
                                useFilledColor = useFilledColorIcons,
                                tint = if (selected) previewTint else contentColor,
                                contentDescription = key,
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
                        color = containerTintColor,
                        border = BorderStroke(
                            1.dp,
                            if (iconPackDrawable != null) activeAccent else hairlineColor,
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
                                    tint = activeAccent,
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
                                color = if (iconPackDrawable != null) activeAccent else contentColor,
                                softWrap = true,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = mutedColor,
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
                                tint = mutedColor,
                                modifier = Modifier.size(18.dp),
                            )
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
                        color = mutedColor,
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
                            color = activeAccent,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                val editorPages = topWidget?.resolvedPages().orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = containerTintColor,
                    border = BorderStroke(1.dp, hairlineColor),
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
                                tint = if (topWidget != null) activeAccent else mutedColor,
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
                                color = if (topWidget != null) contentColor else mutedColor,
                                softWrap = true,
                                maxLines = 2,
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
                                        tint = if (topWidget?.isStackable == true || editorPages.size > 1) activeAccent else mutedColor,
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
                                            tint = activeAccent,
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
                                        tint = mutedColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = mutedColor,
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
                                        color = containerTintColor,
                                        border = BorderStroke(0.75.dp, hairlineStrongColor),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        ) {
                                            Text(
                                                text = page.label.ifBlank { page.builtInId ?: "Widget" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = contentColor,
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
                                                    tint = mutedColor,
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
                    color = activeAccent,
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
                        color = mutedColor,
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
                            color = contentColor,
                            softWrap = true,
                            maxLines = 2,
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
                                checkedColor = activeAccent,
                                checkmarkColor = Color(0xFF06131A),
                                uncheckedColor = mutedColor,
                            ),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Compact "Quick-Drag Slots (Max 4)" section at the bottom of the Folder Editor
        val appsByComponentKey = remember(allApps) { allApps.associateBy { it.componentKey } }
        val contactsByLookupKey = remember(deviceContacts) { deviceContacts.associateBy { it.lookupKey } }

        VeilCard(
            tier = VeilSurfaceTier.SUBTLE,
            shape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp),
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("folder_quick_slots_section"),
        ) {
            val cardContentColor = LocalContentColor.current
            val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
            val cardHairlineColor = cardContentColor.copy(alpha = 0.14f)
            val cardContainerTint = cardContentColor.copy(alpha = 0.08f)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.folder_quick_slots_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = activeAccent,
                )
                Text(
                    text = "${quickSlots.size}/${FolderQuickSlot.MAX_SLOTS}",
                    style = MaterialTheme.typography.labelSmall,
                    color = cardMutedColor,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (slotIdx in 0 until FolderQuickSlot.MAX_SLOTS) {
                    val slot = quickSlots.getOrNull(slotIdx)
                    val isSelectedSlot = slot != null && selectedQuickSlotIndex == slotIdx
                    val emptyCd = stringResource(R.string.folder_quick_slot_add_cd, slotIdx + 1)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelectedSlot) {
                            activeAccent.copy(alpha = 0.16f)
                        } else {
                            cardContainerTint
                        },
                        border = BorderStroke(
                            width = if (isSelectedSlot) 1.25.dp else 0.75.dp,
                            color = if (isSelectedSlot) activeAccent else cardHairlineColor,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (slot == null) {
                                    slotActionTargetIndex = null
                                    selectedQuickSlotIndex = null
                                    showQuickSlotTypeChooser = true
                                } else {
                                    selectedQuickSlotIndex = if (isSelectedSlot) null else slotIdx
                                }
                            }
                            .semantics {
                                if (slot == null) contentDescription = emptyCd
                            }
                            .testTag("folder_quick_slot_$slotIdx"),
                    ) {
                        if (slot == null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = cardMutedColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = stringResource(R.string.folder_quick_slot_empty_label, slotIdx + 1),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cardMutedColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            val resolvedApp = slot.appComponentKey?.let { appsByComponentKey[it] }
                            val resolvedContact = slot.contactLookupKey?.let { contactsByLookupKey[it] }
                            val slotLabel = when {
                                slot.isApp -> resolvedApp?.label ?: slot.appLabel.orEmpty()
                                slot.isContact -> resolvedContact?.displayName ?: slot.contactDisplayName.orEmpty()
                                else -> ""
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                            ) {
                                if (slot.isApp && resolvedApp != null) {
                                    MonochromeAppIcon(
                                        app = resolvedApp,
                                        size = 24.dp,
                                        packBitmap = appPackIcons[resolvedApp.componentKey],
                                        monochrome = useMonochromeIcons,
                                    )
                                } else if (slot.isContact) {
                                    val displayName = resolvedContact?.displayName
                                        ?: slot.contactDisplayName.orEmpty()
                                    val initials = slot.contactInitials?.takeIf { it.isNotBlank() }
                                        ?: ContactsRepository.computeInitials(displayName)
                                    ContactAvatarCircle(
                                        name = displayName,
                                        initials = initials,
                                        photoBitmap = resolvedContact?.photoBitmap,
                                        size = 24.dp,
                                        ringColor = activeAccent.copy(alpha = 0.72f),
                                        fallbackContainerColor = activeAccent.copy(alpha = 0.22f),
                                        fallbackTextColor = cardContentColor,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Apps,
                                        contentDescription = null,
                                        tint = cardContentColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = slotLabel.ifBlank { stringResource(R.string.folder_quick_slot_empty_label, slotIdx + 1) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cardContentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            val activeIndex = selectedQuickSlotIndex?.takeIf { it in quickSlots.indices }
            AnimatedVisibility(
                visible = activeIndex != null,
                enter = fadeIn(veilTheme.motion.snappy.toAnimationSpec()) +
                    expandVertically(veilTheme.motion.snappy.toAnimationSpec()),
                exit = fadeOut(veilTheme.motion.snappy.toAnimationSpec()) +
                    shrinkVertically(veilTheme.motion.snappy.toAnimationSpec()),
            ) {
                val idx = activeIndex ?: return@AnimatedVisibility
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("folder_quick_slot_actions"),
                ) {
                    IconButton(
                        enabled = idx > 0,
                        onClick = {
                            if (idx > 0) {
                                val moved = quickSlots.removeAt(idx)
                                quickSlots.add(idx - 1, moved)
                                selectedQuickSlotIndex = idx - 1
                            }
                        },
                        modifier = Modifier.testTag("folder_quick_slot_move_left"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = stringResource(R.string.folder_quick_slot_move_left_cd),
                            tint = if (idx > 0) cardContentColor else cardMutedColor.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        enabled = idx < quickSlots.lastIndex,
                        onClick = {
                            if (idx < quickSlots.lastIndex) {
                                val moved = quickSlots.removeAt(idx)
                                quickSlots.add(idx + 1, moved)
                                selectedQuickSlotIndex = idx + 1
                            }
                        },
                        modifier = Modifier.testTag("folder_quick_slot_move_right"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = stringResource(R.string.folder_quick_slot_move_right_cd),
                            tint = if (idx < quickSlots.lastIndex) cardContentColor else cardMutedColor.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            slotActionTargetIndex = idx
                            showQuickSlotTypeChooser = true
                        },
                        modifier = Modifier.testTag("folder_quick_slot_replace"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(R.string.folder_quick_slot_replace_cd),
                            tint = activeAccent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (idx in quickSlots.indices) {
                                quickSlots.removeAt(idx)
                                selectedQuickSlotIndex = null
                            }
                        },
                        modifier = Modifier.testTag("folder_quick_slot_remove"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.folder_quick_slot_remove_cd),
                            tint = cardMutedColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        AppFolder(
                            id = existing?.id ?: "",
                            name = name.trim(),
                            iconKey = iconKey,
                            iconColorArgb = null,
                            followGlobalColor = true,
                            iconPackPackage = iconPackPackage,
                            iconPackDrawable = iconPackDrawable,
                            topWidget = topWidget,
                            appKeys = selectedKeys.toList(),
                            quickSlots = quickSlots.toList().normalizeQuickSlots(),
                            offsetXdp = existing?.offsetXdp,
                            offsetYdp = existing?.offsetYdp,
                            showOnDesktop = existing?.showOnDesktop ?: true,
                            showInRadialFan = existing?.showInRadialFan ?: true,
                        ),
                    )
                },
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                wallpaperLuminance = wallpaperLuminance,
                isAdaptiveNightActive = isNightActive,
                modifier = Modifier.testTag("folder_editor_save_button"),
            ) {
                Text(
                    text = stringResource(R.string.picker_save),
                    color = activeAccent,
                )
            }
        }
    }

    fun assignQuickSlot(newSlot: FolderQuickSlot) {
        val duplicateIdx = quickSlots.indexOfFirst { it.id == newSlot.id }
        val replaceIdx = slotActionTargetIndex?.takeIf { it in quickSlots.indices }
        if (replaceIdx != null) {
            if (duplicateIdx >= 0 && duplicateIdx != replaceIdx) {
                quickSlots.removeAt(duplicateIdx)
                val adjustedIdx = if (duplicateIdx < replaceIdx) replaceIdx - 1 else replaceIdx
                quickSlots[adjustedIdx.coerceIn(0, quickSlots.lastIndex)] = newSlot
            } else {
                quickSlots[replaceIdx] = newSlot
            }
            selectedQuickSlotIndex = null
        } else if (duplicateIdx >= 0) {
            quickSlots[duplicateIdx] = newSlot
        } else if (quickSlots.size < FolderQuickSlot.MAX_SLOTS) {
            quickSlots.add(newSlot)
        }
        slotActionTargetIndex = null
    }

    if (showQuickSlotTypeChooser) {
        VeilDialog(
            onDismissRequest = {
                showQuickSlotTypeChooser = false
                slotActionTargetIndex = null
            },
            wallpaperLuminance = wallpaperLuminance,
            isAdaptiveNightActive = isNightActive,
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .testTag("folder_quick_slot_type_chooser"),
        ) {
            val dialogContentColor = LocalContentColor.current
            val dialogMutedColor = dialogContentColor.copy(alpha = 0.72f)
            val dialogHairlineColor = dialogContentColor.copy(alpha = 0.14f)
            val dialogContainerTint = dialogContentColor.copy(alpha = 0.08f)

            Text(
                text = stringResource(R.string.folder_quick_slot_choose_title),
                style = MaterialTheme.typography.headlineSmall,
                color = dialogContentColor,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = dialogContainerTint,
                border = BorderStroke(1.dp, dialogHairlineColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        showQuickSlotTypeChooser = false
                        showQuickSlotAppPicker = true
                    }
                    .testTag("quick_slot_pick_app"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_app),
                            style = MaterialTheme.typography.titleSmall,
                            color = dialogContentColor,
                        )
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_app_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = dialogMutedColor,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = dialogMutedColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = dialogContainerTint,
                border = BorderStroke(1.dp, dialogHairlineColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        showQuickSlotTypeChooser = false
                        showQuickSlotContactPicker = true
                    }
                    .testTag("quick_slot_pick_contact"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_contact),
                            style = MaterialTheme.typography.titleSmall,
                            color = dialogContentColor,
                        )
                        Text(
                            text = stringResource(R.string.folder_quick_slot_pick_contact_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = dialogMutedColor,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = dialogMutedColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showQuickSlotAppPicker) {
        val folderKeySet = selectedKeys.toSet()
        QuickSlotAppPickerDialog(
            allApps = allApps,
            folderAppKeys = folderKeySet,
            appPackIcons = appPackIcons,
            useMonochromeIcons = useMonochromeIcons,
            onDismiss = {
                showQuickSlotAppPicker = false
                slotActionTargetIndex = null
            },
            onSelectApp = { app ->
                assignQuickSlot(FolderQuickSlot.forApp(app))
                showQuickSlotAppPicker = false
            },
        )
    }

    if (showQuickSlotContactPicker) {
        SingleContactPickerDialog(
            title = stringResource(R.string.folder_quick_slot_contact_picker_title),
            contacts = deviceContacts,
            hasContactsPermission = hasContactsPermission,
            onRequestContactsPermission = onRequestContactsPermission,
            onDismiss = {
                showQuickSlotContactPicker = false
                slotActionTargetIndex = null
            },
            onSelect = { contact ->
                val initials = ContactsRepository.computeInitials(contact.displayName)
                assignQuickSlot(FolderQuickSlot.forContact(contact, initials))
                showQuickSlotContactPicker = false
            },
        )
    }

    if (showWidgetPicker) {
        val providers = remember { systemWidgetProviders() }
        val isStackFull = (topWidget?.resolvedPages()?.size ?: 0) >= WidgetSlotConfig.MAX_FOLDER_STACK_SIZE
        WidgetPickerDialog(
            systemProviders = providers,
            allowClear = topWidget != null,
            onSelectBuiltIn = { builtInId, label, clockStyleId ->
                showWidgetPicker = false
                if (hasWidgetConflictOnHome(builtInId, null) || isStackFull) {
                    pendingDraftReplace = PendingFolderWidgetReplace(
                        folderId = existing?.id.orEmpty(),
                        builtInId = builtInId,
                        builtInLabel = label,
                        clockStyleId = clockStyleId,
                    )
                } else {
                    val isAnalogClock = builtInId == BuiltInWidgetId.ANALOG_CLOCK
                    val isObsidian = builtInId == BuiltInWidgetId.OBSIDIAN
                    val newSlot = WidgetSlotConfig(
                        id = "fw_${UUID.randomUUID()}",
                        type = WidgetSlotConfig.TYPE_BUILTIN,
                        builtInId = builtInId,
                        label = label,
                        minHeightDp = when {
                            isAnalogClock -> 168
                            isObsidian -> 136
                            else -> 96
                        },
                        clockStyleId = clockStyleId,
                        backgroundMode = if (isAnalogClock) WeatherWidgetBackgroundMode.TRANSPARENT else null,
                        analogClockStyle = if (isAnalogClock) AnalogClockStyleId.MINIMAL_DOTS else null,
                        analogClockColorMode = if (isAnalogClock) AnalogClockColorMode.AUTO else null,
                        analogClockShowSecondHand = if (isAnalogClock) false else null,
                        obsidianEnabledModules = if (isObsidian) ObsidianWidgetDefaults.defaultModuleNames else null,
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
                    val isAnalogClock = draftReplace.builtInId == BuiltInWidgetId.ANALOG_CLOCK
                    val isObsidian = draftReplace.builtInId == BuiltInWidgetId.OBSIDIAN
                    topWidget = WidgetSlotConfig(
                        id = "fw_${UUID.randomUUID()}",
                        type = WidgetSlotConfig.TYPE_BUILTIN,
                        builtInId = draftReplace.builtInId,
                        label = draftReplace.builtInLabel.orEmpty(),
                        minHeightDp = when {
                            isAnalogClock -> 168
                            isObsidian -> 136
                            else -> 96
                        },
                        clockStyleId = draftReplace.clockStyleId,
                        backgroundMode = if (isAnalogClock) WeatherWidgetBackgroundMode.TRANSPARENT else null,
                        analogClockStyle = if (isAnalogClock) AnalogClockStyleId.MINIMAL_DOTS else null,
                        analogClockColorMode = if (isAnalogClock) AnalogClockColorMode.AUTO else null,
                        analogClockShowSecondHand = if (isAnalogClock) false else null,
                        obsidianEnabledModules = if (isObsidian) ObsidianWidgetDefaults.defaultModuleNames else null,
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
private fun QuickSlotAppPickerDialog(
    allApps: List<AppItem>,
    folderAppKeys: Set<String>,
    appPackIcons: Map<String, ImageBitmap>,
    useMonochromeIcons: Boolean,
    onDismiss: () -> Unit,
    onSelectApp: (AppItem) -> Unit,
) {
    val activeAccent = LocalVeilAccent.current
    var query by remember { mutableStateOf("") }
    val sortedGroups = remember(allApps, folderAppKeys, query) {
        val trimmed = query.trim()
        val matches = if (trimmed.isBlank()) {
            allApps
        } else {
            allApps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
        val inFolder = matches
            .filter { it.componentKey in folderAppKeys }
            .sortedBy { it.label.lowercase() }
        val others = matches
            .filter { it.componentKey !in folderAppKeys }
            .sortedBy { it.label.lowercase() }
        inFolder to others
    }
    val (inFolderApps, otherApps) = sortedGroups

    val adaptiveContrast = LocalAdaptiveContrast.current
    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .heightIn(max = 600.dp)
            .testTag("folder_quick_slot_app_picker_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val hairlineColor = contentColor.copy(alpha = 0.14f)

        Text(
            text = stringResource(R.string.folder_quick_slot_app_picker_title),
            style = MaterialTheme.typography.headlineSmall,
            color = contentColor,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.drawer_search_placeholder),
                    color = mutedColor,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = mutedColor,
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = activeAccent,
                unfocusedBorderColor = hairlineColor,
                focusedTextColor = contentColor,
                unfocusedTextColor = contentColor,
                cursorColor = activeAccent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .veilFocusGuard(scrollKey = query)
                .testTag("folder_quick_slot_app_search"),
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(max = 400.dp),
        ) {
            if (inFolderApps.isNotEmpty()) {
                item(key = "header_in_folder") {
                    Text(
                        text = stringResource(R.string.folder_quick_slot_section_in_folder),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccent,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    )
                }
                items(items = inFolderApps, key = { "folder_${it.componentKey}" }) { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectApp(app) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("quick_slot_app_row_${app.packageName}"),
                    ) {
                        MonochromeAppIcon(
                            app = app,
                            size = 34.dp,
                            tint = activeAccent,
                            showGlassBackdrop = true,
                            packBitmap = appPackIcons[app.componentKey],
                            monochrome = useMonochromeIcons,
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor,
                            softWrap = true,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (otherApps.isNotEmpty()) {
                item(key = "header_all_apps") {
                    Text(
                        text = stringResource(R.string.folder_quick_slot_section_all_apps),
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedColor,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }
                items(items = otherApps, key = { "all_${it.componentKey}" }) { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectApp(app) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("quick_slot_app_row_${app.packageName}"),
                    ) {
                        MonochromeAppIcon(
                            app = app,
                            size = 34.dp,
                            tint = activeAccent,
                            showGlassBackdrop = true,
                            packBitmap = appPackIcons[app.componentKey],
                            monochrome = useMonochromeIcons,
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor,
                            softWrap = true,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (inFolderApps.isEmpty() && otherApps.isEmpty()) {
                item(key = "empty_apps") {
                    Text(
                        text = stringResource(R.string.drawer_empty_results),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
        }
    }
}
