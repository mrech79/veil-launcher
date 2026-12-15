package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.DrawerProfileFilter
import com.example.model.FolderPopupDefaults
import com.example.model.FolderPopupLayout
import com.example.model.UnifiedVeilColorScale
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalIsLightWallpaper
import com.example.ui.theme.LocalMasterAccentColor
import com.example.ui.theme.LocalSurfaceStyle
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPopupBase
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSurfacePalette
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
    popupLayout: String = FolderPopupDefaults.DEFAULT_LAYOUT,
    showAppNames: Boolean = true,
    popupOpacity: Float = FolderPopupDefaults.DEFAULT_OPACITY,
    sectionTopOffsetDp: Float = 12f,
    appIconColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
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

    val pixelCloseEasing = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }
    AnimatedVisibility(
        visible = isOpen,
        enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
        exit = scaleOut(
            targetScale = 0.90f,
            transformOrigin = TransformOrigin(0.5f, 0.55f),
            animationSpec = tween(durationMillis = 220, easing = pixelCloseEasing),
        ) + fadeOut(
            animationSpec = tween(durationMillis = 190, easing = pixelCloseEasing),
        ),
        modifier = modifier,
    ) {
        val listState = rememberLazyListState()
        val gridState = rememberLazyGridState()
        val isTileLayout = popupLayout == FolderPopupLayout.TILE
        val safeTileColumns = 4
        val adaptiveContrast = LocalAdaptiveContrast.current
        val surfaceStyle = LocalSurfaceStyle.current
        val isLightWallpaper = LocalIsLightWallpaper.current
        val masterAccentColor = LocalMasterAccentColor.current
        val clampedOpacity = popupOpacity.coerceIn(
            FolderPopupDefaults.MIN_OPACITY,
            FolderPopupDefaults.MAX_OPACITY,
        )
        val drawerSurface = remember(surfaceStyle, isLightWallpaper, adaptiveContrast, clampedOpacity) {
            resolveSurfacePalette(
                surfaceStyle = surfaceStyle,
                isLightWallpaper = isLightWallpaper,
                adaptive = adaptiveContrast,
                opacityOverride = clampedOpacity,
            )
        }
        val drawerLuma = drawerSurface.effectiveLuminance
        val isLightSurface = drawerSurface.isLightSurface
        val primaryInkColor = remember(drawerLuma, isLightSurface, adaptiveContrast) {
            if (adaptiveContrast.isOverrideActive) {
                Color.White
            } else {
                resolveAdaptiveColor(
                    baseColor = if (isLightSurface) Color(0xFF0F172A) else VeilSilver,
                    backgroundLuminance = drawerLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val mutedInkColor = remember(drawerLuma, isLightSurface, adaptiveContrast) {
            if (adaptiveContrast.isOverrideActive) {
                Color(0xFFF8FAFC).copy(alpha = 0.88f)
            } else {
                resolveAdaptiveColor(
                    baseColor = if (isLightSurface) Color(0xFF475569) else VeilMutedSilver,
                    backgroundLuminance = drawerLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val customAppIconTint = remember(appIconColorArgb, masterAccentColor, adaptiveContrast, drawerLuma, isLightSurface) {
            (UnifiedVeilColorScale.colorFromArgb(appIconColorArgb) ?: masterAccentColor)?.let { base ->
                resolveAdaptiveColor(
                    baseColor = base,
                    backgroundLuminance = drawerLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val effectiveLabelColor = remember(labelFontColorArgb, masterAccentColor, adaptiveContrast, drawerLuma, isLightSurface) {
            if (adaptiveContrast.isOverrideActive && labelFontColorArgb == null) {
                Color.White
            } else {
                resolveAdaptiveColor(
                    baseColor = UnifiedVeilColorScale.colorFromArgb(labelFontColorArgb)
                        ?: masterAccentColor
                        ?: if (isLightSurface) Color(0xFF0F172A) else VeilSilver,
                    backgroundLuminance = drawerLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val density = LocalDensity.current
        val topSectionOffsetDp = sectionTopOffsetDp.coerceIn(0f, 240f)
        val textShadow = remember(clampedOpacity, adaptiveContrast.isOverrideActive, density) {
            when {
                adaptiveContrast.isOverrideActive -> Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, with(density) { 0.8.dp.toPx() }),
                    blurRadius = with(density) { 1.4.dp.toPx() },
                )
                clampedOpacity < 0.72f -> Shadow(
                    color = Color.Black.copy(alpha = 0.68f),
                    offset = Offset(0f, with(density) { 0.8.dp.toPx() }),
                    blurRadius = with(density) { 1.5.dp.toPx() },
                )
                else -> null
            }
        }
        val haptics = LocalHapticFeedback.current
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
        val drawerNestedScroll = remember(isTileLayout, listState, gridState, swipeUpThresholdPx) {
            var pulledDown = 0f
            var pushedUp = 0f
            var closedOnDrag = false
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    val atTop = if (isTileLayout) {
                        gridState.firstVisibleItemIndex == 0 &&
                            gridState.firstVisibleItemScrollOffset == 0
                    } else {
                        listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset == 0
                    }
                    val atBottom = if (isTileLayout) {
                        !gridState.canScrollForward
                    } else {
                        !listState.canScrollForward
                    }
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
                .background(drawerSurface.cardColor)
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
                        val searchBarColor = when {
                            adaptiveContrast.isOverrideActive -> Color.White.copy(alpha = 0.22f)
                            isLightSurface -> drawerSurface.containerBase.copy(alpha = 0.86f)
                            else -> VeilCardGlass
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            color = searchBarColor,
                            border = BorderStroke(1.dp, drawerSurface.borderColor),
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
                                    tint = mutedInkColor,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.drawer_search_placeholder),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = mutedInkColor,
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = onSearchQueryChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = primaryInkColor),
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
                                            tint = mutedInkColor,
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
                                .background(
                                    when {
                                        adaptiveContrast.isOverrideActive -> Color.White.copy(alpha = 0.22f)
                                        isLightSurface -> drawerSurface.containerBase.copy(alpha = 0.86f)
                                        else -> VeilCardGlass
                                    },
                                )
                                .testTag("drawer_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_close_drawer),
                                tint = primaryInkColor,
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

                    Spacer(modifier = Modifier.height(4.dp))

                    if (filteredApps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.drawer_empty_results),
                                style = MaterialTheme.typography.bodyLarge.copy(shadow = textShadow),
                                color = mutedInkColor,
                            )
                        }
                    } else if (isTileLayout) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(safeTileColumns),
                            state = gridState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .nestedScroll(drawerNestedScroll)
                                .testTag("drawer_app_grid"),
                            contentPadding = PaddingValues(top = topSectionOffsetDp.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (safeTileColumns == 4) 8.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (showAppNames) 12.dp else 10.dp),
                        ) {
                            gridItems(
                                items = filteredApps,
                                key = { it.componentKey },
                            ) { app ->
                                DrawerAppTile(
                                    app = app,
                                    columns = safeTileColumns,
                                    showLabel = showAppNames,
                                    textShadow = textShadow,
                                    isFavorite = app.componentKey in favoriteKeys,
                                    hasUnread = showNotificationDots && app.badgeKey() in unreadAppKeys,
                                    useMonochromeIcons = useMonochromeIcons,
                                    appIconTint = customAppIconTint,
                                    defaultIconTint = primaryInkColor,
                                    labelColor = effectiveLabelColor,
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
                    } else {
                        // Clean vertical list with NO A-Z alphabet scrollbar
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .nestedScroll(drawerNestedScroll)
                                .testTag("drawer_app_list"),
                            contentPadding = PaddingValues(top = topSectionOffsetDp.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(
                                items = filteredApps,
                                key = { it.componentKey },
                            ) { app ->
                                DrawerAppRow(
                                    app = app,
                                    showLabel = showAppNames,
                                    isFavorite = app.componentKey in favoriteKeys,
                                    hasUnread = showNotificationDots && app.badgeKey() in unreadAppKeys,
                                    menuIconScale = menuIconScale,
                                    useMonochromeIcons = useMonochromeIcons,
                                    appIconTint = customAppIconTint,
                                    defaultIconTint = primaryInkColor,
                                    labelColor = effectiveLabelColor,
                                    packBitmap = appPackIcons[app.componentKey],
                                    folders = folders,
                                    textShadow = textShadow,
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
private fun DrawerAppTile(
    app: AppItem,
    columns: Int,
    showLabel: Boolean,
    textShadow: Shadow?,
    isFavorite: Boolean,
    hasUnread: Boolean,
    useMonochromeIcons: Boolean,
    appIconTint: Color?,
    defaultIconTint: Color = VeilSilver,
    labelColor: Color,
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
    val tileIconSize = if (columns == 4) 45.dp else 50.dp

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onLaunch,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    },
                )
                .padding(horizontal = 4.dp, vertical = if (showLabel) 6.dp else 4.dp)
                .testTag("drawer_app_${app.packageName}"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                MonochromeAppIcon(
                    app = app,
                    size = tileIconSize,
                    tint = appIconTint ?: defaultIconTint,
                    showGlassBackdrop = false,
                    packBitmap = packBitmap,
                    monochrome = useMonochromeIcons,
                    tintBitmap = appIconTint != null,
                )
                if (hasUnread) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .border(1.5.dp, Color(0xFF0A0D12), CircleShape)
                            .semantics { contentDescription = cdUnread }
                            .testTag("drawer_app_unread_dot_${app.packageName}"),
                    )
                }
            }
            if (showLabel) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        DrawerAppContextMenu(
            expanded = menuExpanded,
            app = app,
            isFavorite = isFavorite,
            hasUnread = hasUnread,
            folders = folders,
            accentColor = accentColor,
            onDismiss = { menuExpanded = false },
            onToggleFavorite = onToggleFavorite,
            onRenameApp = onRenameApp,
            onChangeAppIcon = onChangeAppIcon,
            onDismissUnread = onDismissUnread,
            onAddToFolder = onAddToFolder,
            onOpenAppInfo = onOpenAppInfo,
            onUninstallApp = onUninstallApp,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppRow(
    app: AppItem,
    showLabel: Boolean,
    isFavorite: Boolean,
    hasUnread: Boolean,
    menuIconScale: Float,
    useMonochromeIcons: Boolean,
    appIconTint: Color?,
    defaultIconTint: Color = VeilSilver,
    labelColor: Color,
    packBitmap: ImageBitmap?,
    folders: List<AppFolder>,
    textShadow: Shadow? = null,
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
                    tint = appIconTint ?: defaultIconTint,
                    showGlassBackdrop = false,
                    packBitmap = packBitmap,
                    monochrome = useMonochromeIcons,
                    tintBitmap = appIconTint != null,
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
            if (showLabel) {
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal,
                        shadow = textShadow,
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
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

        DrawerAppContextMenu(
            expanded = menuExpanded,
            app = app,
            isFavorite = isFavorite,
            hasUnread = hasUnread,
            folders = folders,
            accentColor = accentColor,
            onDismiss = { menuExpanded = false },
            onToggleFavorite = onToggleFavorite,
            onRenameApp = onRenameApp,
            onChangeAppIcon = onChangeAppIcon,
            onDismissUnread = onDismissUnread,
            onAddToFolder = onAddToFolder,
            onOpenAppInfo = onOpenAppInfo,
            onUninstallApp = onUninstallApp,
        )
    }
}

@Composable
private fun DrawerAppContextMenu(
    expanded: Boolean,
    app: AppItem,
    isFavorite: Boolean,
    hasUnread: Boolean,
    folders: List<AppFolder>,
    accentColor: Color,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRenameApp: () -> Unit,
    onChangeAppIcon: () -> Unit,
    onDismissUnread: () -> Unit,
    onAddToFolder: (String) -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstallApp: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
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
                onDismiss()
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
                onDismiss()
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
                onDismiss()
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
                    onDismiss()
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
                        onDismiss()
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
                onDismiss()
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
                onDismiss()
                onUninstallApp()
            },
        )
    }
}
