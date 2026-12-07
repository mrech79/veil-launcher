package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.DrawerProfileFilter
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDarkGlassDeep
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import kotlinx.coroutines.delay

@Composable
fun AllAppsDrawer(
    isOpen: Boolean,
    appsLoadState: AppsLoadState,
    searchQuery: String,
    profileFilter: DrawerProfileFilter,
    hasWorkProfile: Boolean,
    favoriteKeys: Set<String>,
    showNotificationDots: Boolean,
    unreadAppKeys: Set<String>,
    menuIconScale: Float,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    folders: List<AppFolder>,
    autoOpenKeyboard: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onProfileFilterChange: (DrawerProfileFilter) -> Unit,
    onLaunchApp: (AppItem) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDismissAlert: (String) -> Unit,
    onRenameApp: (AppItem) -> Unit,
    onChangeAppIcon: (AppItem) -> Unit,
    onAddAppToFolder: (String, String) -> Unit,
    onOpenAppInfo: (AppItem) -> Unit,
    onUninstallApp: (AppItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = isOpen) {
        onClose()
    }

    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(isOpen, autoOpenKeyboard) {
        if (isOpen && autoOpenKeyboard) {
            delay(120L)
            runCatching {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
        } else if (!isOpen) {
            keyboardController?.hide()
        }
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
        modifier = modifier,
    ) {
        val listState = rememberLazyListState()
        val haptics = LocalHapticFeedback.current
        val density = LocalDensity.current
        val swipeUpThresholdPx = with(density) { 28.dp.toPx() }

        val allApps = remember(appsLoadState) {
            when (appsLoadState) {
                is AppsLoadState.Ready -> appsLoadState.apps
                AppsLoadState.Loading -> emptyList()
            }
        }

        val filteredApps by remember(allApps, searchQuery, profileFilter) {
            derivedStateOf {
                val query = searchQuery.trim().lowercase()
                allApps.filter { app ->
                    val profileMatches = when (profileFilter) {
                        DrawerProfileFilter.ALL -> true
                        DrawerProfileFilter.PERSONAL -> !app.isWorkProfile
                        DrawerProfileFilter.WORK -> app.isWorkProfile
                    }
                    val queryMatches = query.isEmpty() ||
                        app.label.lowercase().contains(query) ||
                        app.packageName.lowercase().contains(query)
                    profileMatches && queryMatches
                }
            }
        }

        // Allow pulling down at top OR swiping up at bottom/overscroll to return to Home screen
        val drawerNestedScroll = remember(listState, swipeUpThresholdPx) {
            var pulledDown = 0f
            var pushedUp = 0f
            var closedOnDrag = false
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    val atTop = listState.firstVisibleItemIndex == 0 &&
                        listState.firstVisibleItemScrollOffset == 0
                    val atBottom = !listState.canScrollForward
                    if (atTop && source == NestedScrollSource.UserInput && available.y > 0f && consumed.y == 0f) {
                        pulledDown += available.y
                        pushedUp = 0f
                        if (pulledDown > 120f) {
                            pulledDown = 0f
                            onClose()
                        }
                    } else if ((atBottom || consumed.y == 0f) && source == NestedScrollSource.UserInput && available.y < 0f && consumed.y == 0f) {
                        pushedUp += -available.y
                        pulledDown = 0f
                        if (pushedUp >= swipeUpThresholdPx && !closedOnDrag) {
                            closedOnDrag = true
                            pushedUp = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClose()
                        }
                    } else {
                        pulledDown = 0f
                        pushedUp = 0f
                        closedOnDrag = false
                    }
                    return Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (available.y < -420f && consumed.y == 0f && !closedOnDrag) {
                        pushedUp = 0f
                        onClose()
                    } else {
                        pushedUp = 0f
                        pulledDown = 0f
                        closedOnDrag = false
                    }
                    return Velocity.Zero
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VeilDarkGlassDeep)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("all_apps_drawer"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                ) {
                    Spacer(modifier = Modifier.height(10.dp))

                    // Top bar with search input + close button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            color = VeilCardGlass,
                            border = BorderStroke(1.dp, VeilHairlineStrong),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = VeilMutedSilver,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.drawer_search_placeholder),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = VeilMutedSilver,
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = onSearchQueryChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = VeilSilver),
                                        cursorBrush = SolidColor(LocalVeilAccent.current),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester)
                                            .testTag("drawer_search_input"),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_search_clear),
                                            tint = VeilMutedSilver,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(VeilCardGlass)
                                .testTag("drawer_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_close_drawer),
                                tint = VeilSilver,
                            )
                        }
                    }

                    if (hasWorkProfile) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            DrawerFilterChip(
                                label = stringResource(R.string.drawer_filter_all),
                                selected = profileFilter == DrawerProfileFilter.ALL,
                                onClick = { onProfileFilterChange(DrawerProfileFilter.ALL) },
                            )
                            DrawerFilterChip(
                                label = stringResource(R.string.drawer_filter_personal),
                                selected = profileFilter == DrawerProfileFilter.PERSONAL,
                                onClick = { onProfileFilterChange(DrawerProfileFilter.PERSONAL) },
                            )
                            DrawerFilterChip(
                                label = stringResource(R.string.drawer_filter_work),
                                selected = profileFilter == DrawerProfileFilter.WORK,
                                onClick = { onProfileFilterChange(DrawerProfileFilter.WORK) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (filteredApps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.drawer_empty_results),
                                style = MaterialTheme.typography.bodyLarge,
                                color = VeilMutedSilver,
                            )
                        }
                    } else {
                        // Clean vertical list with NO A-Z alphabet scrollbar
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .nestedScroll(drawerNestedScroll)
                                .testTag("drawer_app_list"),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(
                                items = filteredApps,
                                key = { it.componentKey },
                            ) { app ->
                                DrawerAppRow(
                                    app = app,
                                    isFavorite = app.componentKey in favoriteKeys,
                                    hasUnread = showNotificationDots && app.badgeKey() in unreadAppKeys,
                                    menuIconScale = menuIconScale,
                                    useMonochromeIcons = useMonochromeIcons,
                                    packBitmap = appPackIcons[app.componentKey],
                                    folders = folders,
                                    onLaunch = { onLaunchApp(app) },
                                    onToggleFavorite = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleFavorite(app.componentKey)
                                    },
                                    onDismissUnread = { onDismissAlert(app.badgeKey()) },
                                    onRenameApp = { onRenameApp(app) },
                                    onChangeAppIcon = { onChangeAppIcon(app) },
                                    onAddToFolder = { folderId ->
                                        onAddAppToFolder(folderId, app.componentKey)
                                    },
                                    onOpenAppInfo = { onOpenAppInfo(app) },
                                    onUninstallApp = { onUninstallApp(app) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = VeilMutedSilver,
            selectedContainerColor = accentColor.copy(alpha = 0.20f),
            selectedLabelColor = accentColor,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = VeilHairline,
            selectedBorderColor = accentColor.copy(alpha = 0.6f),
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppRow(
    app: AppItem,
    isFavorite: Boolean,
    hasUnread: Boolean,
    menuIconScale: Float,
    useMonochromeIcons: Boolean,
    packBitmap: ImageBitmap?,
    folders: List<AppFolder>,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismissUnread: () -> Unit,
    onRenameApp: () -> Unit,
    onChangeAppIcon: () -> Unit,
    onAddToFolder: (String) -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstallApp: () -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    var menuExpanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val cdUnread = stringResource(R.string.cd_unread_indicator)
    val iconSizeDp = (34f * menuIconScale).dp
    val minRowHeightDp = maxOf(52f, 34f * menuIconScale + 18f).dp

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minRowHeightDp)
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onLaunch,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    },
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("drawer_app_${app.packageName}"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                MonochromeAppIcon(
                    app = app,
                    size = iconSizeDp,
                    packBitmap = packBitmap,
                    monochrome = useMonochromeIcons,
                )
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .border(1.5.dp, Color(0xFF0A0D12), CircleShape)
                            .semantics { contentDescription = cdUnread }
                            .testTag("drawer_app_unread_dot_${app.packageName}"),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal,
                ),
                color = VeilSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (app.isWorkProfile) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.WorkOutline,
                    contentDescription = stringResource(R.string.cd_work_badge),
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (isFavorite) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            modifier = Modifier.background(Color(0xFF151A24)),
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isFavorite) {
                            stringResource(R.string.drawer_action_unfavorite)
                        } else {
                            stringResource(R.string.drawer_action_favorite)
                        },
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleFavorite()
                },
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_rename_app),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onRenameApp()
                },
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.action_change_app_icon),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = accentColor,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onChangeAppIcon()
                },
            )

            if (hasUnread) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.action_dismiss_notification),
                            color = VeilSilver,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = null,
                            tint = accentColor,
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDismissUnread()
                    },
                )
            }

            folders.forEach { folder ->
                if (app.componentKey !in folder.appKeys) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${stringResource(R.string.drawer_action_add_folder)}: ${folder.name}",
                                color = VeilSilver,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = VeilMutedSilver,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToFolder(folder.id)
                        },
                    )
                }
            }

            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.drawer_action_app_info),
                        color = VeilSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onOpenAppInfo()
                },
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.drawer_action_uninstall),
                        color = VeilErrorSoft,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = VeilErrorSoft,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onUninstallApp()
                },
            )
        }
    }
}
