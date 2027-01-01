package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HomePage
import com.example.model.HomePageDefaults
import com.example.model.LauncherPreferences
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilCard
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveVeilSurfaceVisuals

private data class HomePageItemCounts(
    val widgetCount: Int,
    val folderCount: Int,
    val appCount: Int,
)

private fun computeHomePageItemCounts(
    pageId: String,
    pages: List<HomePage>,
    preferences: LauncherPreferences,
): HomePageItemCounts {
    val widgetCount =
        preferences.headerWidgets.count {
            HomePageDefaults.resolvedPageId(it.pageId, pages) == pageId
        } + preferences.builtInHeaderStackedPages.count {
            HomePageDefaults.resolvedPageId(it.pageId, pages) == pageId
        } + preferences.folders.count { folder ->
            val top = folder.topWidget ?: return@count false
            HomePageDefaults.resolvedPageId(top.pageId, pages) == pageId
        }
    val folderCount = preferences.folders.count { folder ->
        folder.showOnDesktop && HomePageDefaults.resolvedPageId(folder.pageId, pages) == pageId
    }
    val appCount = preferences.favoriteAppPositions.values.count { pos ->
        HomePageDefaults.resolvedPageId(pos.pageId, pages) == pageId
    }
    return HomePageItemCounts(
        widgetCount = widgetCount,
        folderCount = folderCount,
        appCount = appCount,
    )
}

@Composable
fun ManagePagesDialog(
    preferences: LauncherPreferences,
    onAddPage: () -> Unit,
    onRemovePage: (String) -> Unit,
    onSetDefaultPage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val pages = remember(preferences.pages) {
        HomePageDefaults.normalizePages(preferences.pages)
    }
    val veilTheme = LocalVeilTheme.current
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val haptics = LocalHapticFeedback.current
    val overlayVisuals = remember(
        veilTheme,
        adaptiveContrast.wallpaperLuminance,
        adaptiveContrast.isOverrideActive,
    ) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        )
    }
    val primaryInk = overlayVisuals.effectiveContentColor
    val mutedInk = primaryInk.copy(alpha = 0.72f)
    val hairlineColor = primaryInk.copy(alpha = 0.14f)

    val canAddMore = pages.size < HomePageDefaults.MAX_PAGES
    val canDeleteAny = pages.size > HomePageDefaults.MIN_PAGES
    var pendingDeleteTarget by remember { mutableStateOf<Pair<HomePage, Int>?>(null) }

    val counterText = if (canAddMore) {
        stringResource(R.string.manage_pages_counter, pages.size, HomePageDefaults.MAX_PAGES)
    } else {
        stringResource(R.string.manage_pages_counter_max, pages.size, HomePageDefaults.MAX_PAGES)
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manage_pages_dialog"),
        ) {
            Text(
                text = stringResource(R.string.manage_pages_title),
                style = MaterialTheme.typography.titleLarge,
                color = primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = if (canAddMore) {
                    primaryInk.copy(alpha = 0.10f)
                } else {
                    accentColor.copy(alpha = 0.18f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (canAddMore) hairlineColor else accentColor.copy(alpha = 0.45f),
                ),
                modifier = Modifier.testTag("manage_pages_counter"),
            ) {
                Text(
                    text = counterText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (canAddMore) mutedInk else accentColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.manage_pages_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedInk,
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = hairlineColor)
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            pages.forEach { page ->
                val counts = remember(
                    page.id,
                    pages,
                    preferences.headerWidgets,
                    preferences.builtInHeaderStackedPages,
                    preferences.folders,
                    preferences.favoriteAppPositions,
                ) {
                    computeHomePageItemCounts(
                        pageId = page.id,
                        pages = pages,
                        preferences = preferences,
                    )
                }
                val summaryText = buildPageSummaryText(counts)
                val rowShape = RoundedCornerShape(
                    veilTheme.shape.smallCornerDp.coerceIn(10f, 20f).dp,
                )
                VeilCard(
                    tier = VeilSurfaceTier.SUBTLE,
                    shape = rowShape,
                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manage_page_row_${page.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = page.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = primaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (page.isDefault) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accentColor.copy(alpha = 0.20f),
                                        border = BorderStroke(
                                            width = 0.75.dp,
                                            color = accentColor.copy(alpha = 0.50f),
                                        ),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.manage_pages_default_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = summaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(
                            onClick = {
                                if (!page.isDefault) {
                                    if (veilTheme.motion.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSetDefaultPage(page.id)
                                }
                            },
                            modifier = Modifier.testTag("manage_page_default_${page.id}"),
                        ) {
                            Icon(
                                imageVector = if (page.isDefault) Icons.Rounded.Home else Icons.Outlined.Home,
                                contentDescription = stringResource(
                                    R.string.manage_pages_set_default_cd,
                                    page.title,
                                ),
                                tint = if (page.isDefault) accentColor else mutedInk,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        if (canDeleteAny) {
                            IconButton(
                                onClick = {
                                    if (counts.widgetCount > 0) {
                                        pendingDeleteTarget = page to counts.widgetCount
                                    } else {
                                        if (veilTheme.motion.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onRemovePage(page.id)
                                    }
                                },
                                modifier = Modifier.testTag("manage_page_delete_${page.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(
                                        R.string.manage_pages_delete_cd,
                                        page.title,
                                    ),
                                    tint = VeilErrorSoft,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = hairlineColor)
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            VeilPillButton(
                onClick = {
                    if (veilTheme.motion.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onAddPage()
                },
                enabled = canAddMore,
                tier = VeilSurfaceTier.SUBTLE,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("manage_pages_add_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (canAddMore) {
                        stringResource(R.string.manage_pages_add)
                    } else {
                        stringResource(
                            R.string.manage_pages_counter_max,
                            pages.size,
                            HomePageDefaults.MAX_PAGES,
                        )
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("manage_pages_done_button"),
            ) {
                Text(
                    text = stringResource(R.string.manage_pages_close),
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                )
            }
        }
    }

    pendingDeleteTarget?.let { (pageToDelete, widgetCount) ->
        val widgetLabel = if (widgetCount == 1) {
            stringResource(R.string.manage_pages_widgets_one)
        } else {
            stringResource(R.string.manage_pages_widgets_many, widgetCount)
        }
        VeilDialog(
            onDismissRequest = { pendingDeleteTarget = null },
            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            contentPadding = PaddingValues(22.dp),
        ) {
            Text(
                text = stringResource(R.string.manage_pages_delete_confirm_title, pageToDelete.title),
                style = MaterialTheme.typography.titleMedium,
                color = primaryInk,
                modifier = Modifier.testTag("manage_pages_delete_confirm_dialog"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.manage_pages_delete_confirm_body_widgets,
                    widgetLabel,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = mutedInk,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = { pendingDeleteTarget = null },
                    modifier = Modifier.testTag("manage_pages_delete_cancel_button"),
                ) {
                    Text(
                        text = stringResource(android.R.string.cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedInk,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        pendingDeleteTarget = null
                        if (veilTheme.motion.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onRemovePage(pageToDelete.id)
                    },
                    modifier = Modifier.testTag("manage_pages_delete_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.manage_pages_delete_confirm_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = VeilErrorSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun buildPageSummaryText(counts: HomePageItemCounts): String {
    val parts = buildList {
        if (counts.widgetCount == 1) {
            add(stringResource(R.string.manage_pages_widgets_one))
        } else if (counts.widgetCount > 1) {
            add(stringResource(R.string.manage_pages_widgets_many, counts.widgetCount))
        }
        if (counts.folderCount == 1) {
            add(stringResource(R.string.manage_pages_folders_one))
        } else if (counts.folderCount > 1) {
            add(stringResource(R.string.manage_pages_folders_many, counts.folderCount))
        }
        if (counts.appCount == 1) {
            add(stringResource(R.string.manage_pages_apps_one))
        } else if (counts.appCount > 1) {
            add(stringResource(R.string.manage_pages_apps_many, counts.appCount))
        }
    }
    return if (parts.isEmpty()) {
        stringResource(R.string.manage_pages_empty_summary)
    } else {
        parts.joinToString(separator = " · ")
    }
}
