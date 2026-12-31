package com.example.ui.components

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SystemWidgetProviderUi
import com.example.data.model.ObsidianGlobalStyle
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.veilFocusGuard

private data class AppWidgetGroup(
    val groupKey: String,
    val appName: String,
    val packageName: String,
    val isWorkProfile: Boolean,
    val providers: List<SystemWidgetProviderUi>,
)

@Composable
fun WidgetPickerDialog(
    systemProviders: List<SystemWidgetProviderUi>,
    allowClear: Boolean,
    previewData: VeilWidgetPreviewData = VeilWidgetPreviewData(),
    obsidianGlobalStyle: ObsidianGlobalStyle = ObsidianGlobalStyle(),
    onSelectBuiltIn: (builtInId: String, label: String, clockStyleId: String?) -> Unit,
    onSelectSystemProvider: (SystemWidgetProviderUi) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var showVeilGallery by remember { mutableStateOf(false) }
    val expandedSystemGroups = remember { mutableStateMapOf<String, Boolean>() }

    if (showVeilGallery) {
        VeilWidgetsGalleryDialog(
            previewData = previewData,
            obsidianGlobalStyle = obsidianGlobalStyle,
            onSelectWidget = { builtInId, label, clockStyleId ->
                showVeilGallery = false
                onSelectBuiltIn(builtInId, label, clockStyleId)
            },
            onBack = { showVeilGallery = false },
            onDismiss = onDismiss,
        )
        return
    }

    val veilSearchKeywords = remember {
        listOf(
            "veil",
            "clock",
            "weather",
            "forecast",
            "4-day",
            "3-day",
            "vertical",
            "battery",
            "date",
            "analog",
            "flip",
            "convex",
            "stacked",
            "overlap",
            "silver",
            "cursive",
            "bold",
            "brush",
            "minimal",
            "obsidian",
            "calendar",
            "neumorphic",
        )
    }

    val showVeilEntryCard = remember(search) {
        val q = search.trim().lowercase()
        q.isEmpty() || veilSearchKeywords.any { it.contains(q) || q.contains(it) }
    }

    val groupedSystemApps = remember(systemProviders, search) {
        val q = search.trim().lowercase()
        systemProviders
            .groupBy { "${it.packageName}|${it.userHandle.hashCode()}" }
            .map { (key, list) ->
                val head = list.first()
                val matching = if (q.isEmpty()) {
                    list
                } else {
                    val appMatches = head.appName.lowercase().contains(q)
                    if (appMatches) {
                        list
                    } else {
                        list.filter {
                            it.label.lowercase().contains(q) ||
                                (it.description?.lowercase()?.contains(q) == true)
                        }
                    }
                }
                AppWidgetGroup(
                    groupKey = key,
                    appName = head.appName,
                    packageName = head.packageName,
                    isWorkProfile = head.isWorkProfile,
                    providers = matching,
                )
            }
            .filter { it.providers.isNotEmpty() }
            .sortedWith(compareBy({ it.appName.lowercase() }, { it.isWorkProfile }))
    }

    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val wallpaperLuminance = adaptiveContrast.wallpaperLuminance
    val isNightActive = adaptiveContrast.isOverrideActive
    val isSearching = search.isNotBlank()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val consumeVerticalOverscroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = Offset(x = 0f, y = available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity = Velocity(x = 0f, y = available.y)
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = wallpaperLuminance,
        isAdaptiveNightActive = isNightActive,
        contentPadding = PaddingValues(20.dp),
        enableImeNestedScroll = false,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .heightIn(max = 680.dp)
            .testTag("widget_picker_dialog"),
    ) {
        val contentColor = LocalContentColor.current
        val mutedColor = contentColor.copy(alpha = 0.72f)
        val hairlineStrongColor = contentColor.copy(alpha = 0.26f)

        Text(
            text = stringResource(R.string.picker_widget_title),
            style = MaterialTheme.typography.headlineMedium,
            color = contentColor,
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(stringResource(R.string.picker_widget_search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = mutedColor,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = hairlineStrongColor,
                focusedTextColor = contentColor,
                unfocusedTextColor = contentColor,
                focusedPlaceholderColor = mutedColor,
                unfocusedPlaceholderColor = mutedColor,
                cursorColor = accentColor,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .veilFocusGuard(scrollKey = search)
                .testTag("widget_picker_search_input"),
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(max = 440.dp)
                .nestedScroll(consumeVerticalOverscroll),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showVeilEntryCard) {
                item(key = "veil_widgets_gallery_entry") {
                    val cardShape = RoundedCornerShape(16.dp)
                    VeilCard(
                        tier = VeilSurfaceTier.ELEVATED,
                        shape = cardShape,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accentColor.copy(alpha = 0.45f), cardShape)
                            .clip(cardShape)
                            .clickable {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                showVeilGallery = true
                            }
                            .testTag("widget_open_veil_gallery_card"),
                    ) {
                        val cardContentColor = LocalContentColor.current
                        val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(accentColor.copy(alpha = 0.16f))
                                    .border(
                                        0.75.dp,
                                        accentColor.copy(alpha = 0.35f),
                                        RoundedCornerShape(11.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Widgets,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.picker_widget_veil_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cardContentColor,
                                )
                                Text(
                                    text = stringResource(R.string.picker_widget_veil_card_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cardMutedColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.picker_widget_veil_card_title),
                                tint = accentColor,
                            )
                        }
                    }
                }
            }

            item(key = "section_system") {
                Text(
                    text = stringResource(R.string.picker_widget_system_section).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
            }

            if (groupedSystemApps.isEmpty()) {
                item(key = "empty_system") {
                    Text(
                        text = stringResource(R.string.picker_widget_no_system),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(
                    items = groupedSystemApps,
                    key = { "app_group_${it.groupKey}" },
                ) { group ->
                    val isExpanded = isSearching || (expandedSystemGroups[group.groupKey] == true)
                    val head = group.providers.first()

                    val groupShape = RoundedCornerShape(16.dp)
                    VeilCard(
                        tier = VeilSurfaceTier.ELEVATED,
                        shape = groupShape,
                        wallpaperLuminance = wallpaperLuminance,
                        isAdaptiveNightActive = isNightActive,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isExpanded) {
                                    Modifier.border(1.dp, accentColor.copy(alpha = 0.45f), groupShape)
                                } else {
                                    Modifier
                                },
                            )
                            .testTag("widget_app_group_${group.packageName}"),
                    ) {
                        val cardContentColor = LocalContentColor.current
                        val cardMutedColor = cardContentColor.copy(alpha = 0.72f)
                        val cardHairlineColor = cardContentColor.copy(alpha = 0.14f)
                        val cardContainerTint = cardContentColor.copy(alpha = 0.08f)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable {
                                        val currently = expandedSystemGroups[group.groupKey] == true
                                        expandedSystemGroups[group.groupKey] = !currently
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cardContainerTint)
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val iconBmp = head.appIconBitmap ?: head.previewBitmap
                                    if (iconBmp != null) {
                                        Image(
                                            bitmap = iconBmp,
                                            contentDescription = group.appName,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Widgets,
                                            contentDescription = null,
                                            tint = cardContentColor,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = group.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cardContentColor,
                                            softWrap = true,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (group.isWorkProfile) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = accentColor.copy(alpha = 0.16f),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.picker_widget_work_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accentColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = widgetCountLabel(group.providers.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cardMutedColor,
                                    )
                                }

                                Icon(
                                    imageVector = if (isExpanded) {
                                        Icons.Rounded.KeyboardArrowDown
                                    } else {
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight
                                    },
                                    contentDescription = if (isExpanded) {
                                        stringResource(R.string.cd_collapse_widget_group, group.appName)
                                    } else {
                                        stringResource(R.string.cd_expand_widget_group, group.appName)
                                    },
                                    tint = if (isExpanded) accentColor else cardMutedColor,
                                )
                            }

                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                    fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                                exit = shrinkVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                    fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    HorizontalDivider(color = cardHairlineColor)
                                    group.providers.forEach { provider ->
                                        SystemWidgetOptionCard(
                                            provider = provider,
                                            onClick = { onSelectSystemProvider(provider) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (allowClear) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier.fillMaxWidth(),
            ) {
                VeilPillButton(
                    onClick = onClear,
                    tier = VeilSurfaceTier.SUBTLE,
                    wallpaperLuminance = wallpaperLuminance,
                    isAdaptiveNightActive = isNightActive,
                    modifier = Modifier.testTag("widget_picker_clear_btn"),
                ) {
                    Text(stringResource(R.string.picker_clear), color = mutedColor)
                }
            }
        }
    }
}

@Composable
private fun SystemWidgetOptionCard(
    provider: SystemWidgetProviderUi,
    onClick: () -> Unit,
) {
    val contentColor = LocalContentColor.current
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val hairlineStrongColor = contentColor.copy(alpha = 0.26f)
    val containerTintColor = contentColor.copy(alpha = 0.08f)
    val accentColor = LocalVeilAccent.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerTintColor,
        border = BorderStroke(0.75.dp, hairlineStrongColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("widget_option_${provider.provider.className}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = provider.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor,
                    softWrap = true,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = provider.sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            if (!provider.description.isNullOrBlank()) {
                Text(
                    text = provider.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (provider.previewBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 128.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(contentColor.copy(alpha = 0.06f))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = provider.previewBitmap,
                        contentDescription = provider.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 112.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun widgetCountLabel(count: Int): String = if (count == 1) {
    stringResource(R.string.picker_widget_count_single)
} else {
    stringResource(R.string.picker_widget_count_plural, count)
}
