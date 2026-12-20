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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SystemWidgetProviderUi
import com.example.model.BuiltInWidgetId
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilIceCyan
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier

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
    onSelectBuiltIn: (builtInId: String, label: String) -> Unit,
    onSelectSystemProvider: (SystemWidgetProviderUi) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var veilGroupExpanded by remember { mutableStateOf(true) }
    val expandedSystemGroups = remember { mutableStateMapOf<String, Boolean>() }

    val builtInItems = listOf(
        Triple(
            BuiltInWidgetId.CLOCK_WEATHER,
            stringResource(R.string.widget_builtin_clock_weather),
            stringResource(R.string.widget_builtin_clock_weather_desc),
        ),
        Triple(
            BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST,
            stringResource(R.string.widget_builtin_weather_four_day),
            stringResource(R.string.widget_builtin_weather_four_day_desc),
        ),
        Triple(
            BuiltInWidgetId.FOUR_DAY_FORECAST,
            stringResource(R.string.widget_builtin_four_day_forecast),
            stringResource(R.string.widget_builtin_four_day_forecast_desc),
        ),
        Triple(
            BuiltInWidgetId.CLOCK,
            stringResource(R.string.widget_builtin_clock),
            stringResource(R.string.widget_builtin_clock_desc),
        ),
        Triple(
            BuiltInWidgetId.WEATHER,
            stringResource(R.string.widget_builtin_weather),
            stringResource(R.string.widget_builtin_weather_desc),
        ),
        Triple(
            BuiltInWidgetId.BATTERY_DATE,
            stringResource(R.string.widget_builtin_battery_date),
            stringResource(R.string.widget_builtin_battery_date_desc),
        ),
    )

    val filteredBuiltIn = remember(builtInItems, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) {
            builtInItems
        } else {
            builtInItems.filter {
                it.second.lowercase().contains(q) ||
                    it.third.lowercase().contains(q) ||
                    "veil".contains(q)
            }
        }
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
    val isSearching = search.isNotBlank()

    VeilDialog(
        onDismissRequest = onDismiss,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .heightIn(max = 680.dp)
            .testTag("widget_picker_dialog"),
    ) {
                Text(
                    text = stringResource(R.string.picker_widget_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = VeilSilver,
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

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (filteredBuiltIn.isNotEmpty()) {
                        val isVeilExpanded = isSearching || veilGroupExpanded
                        item(key = "group_veil_builtin") {
                            val groupShape = RoundedCornerShape(16.dp)
                            VeilCard(
                                tier = VeilSurfaceTier.ELEVATED,
                                shape = groupShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isVeilExpanded) {
                                            Modifier.border(1.dp, VeilIceCyan.copy(alpha = 0.45f), groupShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("widget_app_group_veil"),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { veilGroupExpanded = !veilGroupExpanded }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(VeilIceCyan.copy(alpha = 0.16f))
                                                .border(
                                                    0.75.dp,
                                                    VeilIceCyan.copy(alpha = 0.35f),
                                                    RoundedCornerShape(10.dp),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Widgets,
                                                contentDescription = null,
                                                tint = VeilIceCyan,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.picker_widget_builtin_section),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = VeilSilver,
                                            )
                                            Text(
                                                text = widgetCountLabel(filteredBuiltIn.size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VeilMutedSilver,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isVeilExpanded) {
                                                Icons.Rounded.KeyboardArrowDown
                                            } else {
                                                Icons.Rounded.KeyboardArrowRight
                                            },
                                            contentDescription = if (isVeilExpanded) {
                                                stringResource(
                                                    R.string.cd_collapse_widget_group,
                                                    stringResource(R.string.picker_widget_builtin_section),
                                                )
                                            } else {
                                                stringResource(
                                                    R.string.cd_expand_widget_group,
                                                    stringResource(R.string.picker_widget_builtin_section),
                                                )
                                            },
                                            tint = if (isVeilExpanded) VeilIceCyan else VeilMutedSilver,
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = isVeilExpanded,
                                        enter = expandVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                            fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                                        exit = shrinkVertically(animationSpec = veilTheme.motion.fluid.toAnimationSpec()) +
                                            fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            HorizontalDivider(color = VeilHairline)
                                            filteredBuiltIn.forEach { (id, title, desc) ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = Color.White.copy(alpha = 0.05f),
                                                    border = BorderStroke(0.75.dp, VeilHairline),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { onSelectBuiltIn(id, title) }
                                                        .testTag("widget_pick_builtin_$id"),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(RoundedCornerShape(9.dp))
                                                                .background(VeilIceCyan.copy(alpha = 0.14f)),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(
                                                                imageVector = builtInWidgetIcon(id),
                                                                contentDescription = null,
                                                                tint = VeilIceCyan,
                                                                modifier = Modifier.size(18.dp),
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = title,
                                                                style = MaterialTheme.typography.bodyLarge,
                                                                color = VeilSilver,
                                                            )
                                                            Text(
                                                                text = desc,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = VeilMutedSilver,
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

                    item(key = "section_system") {
                        Text(
                            text = stringResource(R.string.picker_widget_system_section).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = VeilIceCyan,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }

                    if (groupedSystemApps.isEmpty()) {
                        item(key = "empty_system") {
                            Text(
                                text = stringResource(R.string.picker_widget_no_system),
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeilMutedSilver,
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
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isExpanded) {
                                            Modifier.border(1.dp, VeilIceCyan.copy(alpha = 0.45f), groupShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .testTag("widget_app_group_${group.packageName}"),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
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
                                                .background(Color.White.copy(alpha = 0.08f))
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
                                                    tint = VeilSilver,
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
                                                    color = VeilSilver,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (group.isWorkProfile) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = VeilIceCyan.copy(alpha = 0.16f),
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.picker_widget_work_badge),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = VeilIceCyan,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = widgetCountLabel(group.providers.size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VeilMutedSilver,
                                            )
                                        }

                                        Icon(
                                            imageVector = if (isExpanded) {
                                                Icons.Rounded.KeyboardArrowDown
                                            } else {
                                                Icons.Rounded.KeyboardArrowRight
                                            },
                                            contentDescription = if (isExpanded) {
                                                stringResource(R.string.cd_collapse_widget_group, group.appName)
                                            } else {
                                                stringResource(R.string.cd_expand_widget_group, group.appName)
                                            },
                                            tint = if (isExpanded) VeilIceCyan else VeilMutedSilver,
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
                                            HorizontalDivider(color = VeilHairline)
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

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = if (allowClear) Arrangement.SpaceBetween else Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (allowClear) {
                        VeilPillButton(
                            onClick = onClear,
                            tier = VeilSurfaceTier.SUBTLE,
                        ) {
                            Text(stringResource(R.string.picker_clear), color = VeilMutedSilver)
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilSilver)
                    }
                }
    }
}

@Composable
private fun SystemWidgetOptionCard(
    provider: SystemWidgetProviderUi,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(0.75.dp, VeilHairlineStrong),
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
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = VeilSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VeilIceCyan.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = provider.sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = VeilIceCyan,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            if (!provider.description.isNullOrBlank()) {
                Text(
                    text = provider.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = VeilMutedSilver,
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
                        .background(Color.White.copy(alpha = 0.04f))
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

private fun builtInWidgetIcon(id: String): ImageVector = when (id) {
    BuiltInWidgetId.CLOCK -> Icons.Outlined.AccessTime
    BuiltInWidgetId.WEATHER,
    BuiltInWidgetId.FOUR_DAY_FORECAST,
    BuiltInWidgetId.WEATHER_FOUR_DAY_FORECAST -> Icons.Outlined.WbSunny
    BuiltInWidgetId.BATTERY_DATE -> Icons.Outlined.BatteryStd
    else -> Icons.Outlined.Widgets
}
