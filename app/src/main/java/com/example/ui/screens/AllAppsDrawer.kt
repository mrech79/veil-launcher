package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ContactsRepository
import com.example.model.AppFolder
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.DeviceContact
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
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilErrorSoft
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveSmartDesktopTextShadow
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilSurface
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
    hasContactsPermission: Boolean = false,
    deviceContacts: List<DeviceContact> = emptyList(),
    placePredictions: List<com.example.model.PlacePredictionItem> = emptyList(),
    onRequestContactsPermission: () -> Unit = {},
    onDialContact: ((DeviceContact, String) -> Unit)? = null,
    onMessageContact: ((DeviceContact, String) -> Unit)? = null,
    onNavigateToPlace: ((com.example.model.PlacePredictionItem) -> Unit)? = null,
    onSearchQueryChange: (String) -> Unit,
    onProfileFilterChange: (DrawerProfileFilter) -> Unit,
    onVoiceSearchClick: (() -> Unit)? = null,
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

    val veilTheme = LocalVeilTheme.current
    AnimatedVisibility(
        visible = isOpen,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = veilTheme.motion.fluid.toAnimationSpec(),
        ) + fadeIn(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
        ) + fadeOut(animationSpec = veilTheme.motion.snappy.toAnimationSpec()),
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
        val drawerVisuals = remember(veilTheme, adaptiveContrast) {
            resolveVeilSurfaceVisuals(
                theme = veilTheme,
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
        }
        val clampedOpacity = drawerVisuals.spec.opacity
        val drawerLuma = remember(drawerVisuals, adaptiveContrast) {
            val bgLuma = adaptiveContrast.wallpaperLuminance.coerceIn(0f, 1f)
            val baseLuma = bgLuma + (drawerVisuals.baseColor.luminance() - bgLuma) * drawerVisuals.baseColor.alpha
            if (drawerVisuals.scrimColor.alpha > 0.001f) {
                baseLuma + (drawerVisuals.scrimColor.luminance() - baseLuma) * drawerVisuals.scrimColor.alpha
            } else {
                baseLuma
            }.coerceIn(0f, 1f)
        }
        val isLightSurface = !adaptiveContrast.isOverrideActive &&
            drawerVisuals.effectiveContentColor.luminance() < 0.45f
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
        val textShadow = remember(clampedOpacity, effectiveLabelColor) {
            if (clampedOpacity < 0.72f) resolveSmartDesktopTextShadow(effectiveLabelColor) else null
        }
        val context = LocalContext.current
        val accentColor = LocalVeilAccent.current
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

        val isSearching = searchQuery.trim().isNotEmpty()
        val instantAnswer = remember(searchQuery) {
            evaluateDrawerQuery(searchQuery)
        }
        val matchedSettings = remember(searchQuery, instantAnswer) {
            if (instantAnswer == null) {
                matchDrawerSystemSettings(searchQuery)
            } else {
                emptyList()
            }
        }
        val visiblePlacePredictions = remember(placePredictions, instantAnswer, searchQuery) {
            if (instantAnswer == null && searchQuery.trim().length >= 3) {
                placePredictions.take(5)
            } else {
                emptyList()
            }
        }
        val matchedContacts = remember(searchQuery, deviceContacts, hasContactsPermission, instantAnswer) {
            if (hasContactsPermission && instantAnswer == null) {
                matchDrawerContacts(searchQuery, deviceContacts)
            } else {
                emptyList()
            }
        }
        var copiedAnswerText by remember { mutableStateOf<String?>(null) }
        var dismissedContactsPrompt by remember { mutableStateOf(false) }

        LaunchedEffect(isOpen) {
            if (!isOpen) {
                dismissedContactsPrompt = false
                copiedAnswerText = null
            }
        }
        LaunchedEffect(searchQuery) {
            if (searchQuery.isEmpty()) {
                copiedAnswerText = null
            }
        }
        LaunchedEffect(copiedAnswerText) {
            if (copiedAnswerText != null) {
                delay(1600L)
                copiedAnswerText = null
            }
        }

        val showContactsPermissionCard = !hasContactsPermission &&
            !dismissedContactsPrompt &&
            instantAnswer == null &&
            searchQuery.trim().length >= 2 &&
            searchQuery.any { it.isLetter() }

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

        val drawerTopCorner = veilTheme.shape.largeCornerDp.coerceAtLeast(18f).dp
        val drawerSheetShape = RoundedCornerShape(topStart = drawerTopCorner, topEnd = drawerTopCorner)
        val quickResultsCardColor = drawerVisuals.baseColor
        val quickResultsBorderColor = drawerVisuals.borderHighlightColor

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isLightSurface) 0.08f else 0.16f))
                .windowInsetsPadding(
                    WindowInsets.statusBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .padding(top = 6.dp)
                .testTag("all_apps_drawer"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .veilSurface(
                        tier = VeilSurfaceTier.ELEVATED,
                        componentKey = VeilComponentKeys.ALL_APPS,
                        shape = drawerSheetShape,
                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .testTag("drawer_container_surface"),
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
                        Spacer(modifier = Modifier.height(12.dp))

                        // 1. Header row: All / Personal / Work filter pills above the search bar + close button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_header_controls"),
                        ) {
                            if (hasWorkProfile) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState())
                                        .testTag("drawer_profile_filter_row"),
                                ) {
                                    DrawerFilterChip(
                                        label = stringResource(R.string.drawer_filter_all),
                                        selected = profileFilter == DrawerProfileFilter.ALL,
                                        isLightSurface = isLightSurface,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        onClick = { onProfileFilterChange(DrawerProfileFilter.ALL) },
                                        testTag = "drawer_filter_all",
                                    )
                                    DrawerFilterChip(
                                        label = stringResource(R.string.drawer_filter_personal),
                                        selected = profileFilter == DrawerProfileFilter.PERSONAL,
                                        isLightSurface = isLightSurface,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        onClick = { onProfileFilterChange(DrawerProfileFilter.PERSONAL) },
                                        testTag = "drawer_filter_personal",
                                    )
                                    DrawerFilterChip(
                                        label = stringResource(R.string.drawer_filter_work),
                                        selected = profileFilter == DrawerProfileFilter.WORK,
                                        isLightSurface = isLightSurface,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        onClick = { onProfileFilterChange(DrawerProfileFilter.WORK) },
                                        testTag = "drawer_filter_work",
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 48.dp)
                                            .width(38.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(mutedInkColor.copy(alpha = 0.34f)),
                                    )
                                }
                            }

                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .size(48.dp)
                                    .veilSurface(
                                        tier = VeilSurfaceTier.SUBTLE,
                                        componentKey = VeilComponentKeys.ALL_APPS,
                                        shape = CircleShape,
                                        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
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

                        Spacer(modifier = Modifier.height(10.dp))

                        // 2. Full-width frosted glass search bar directly below filter pills
                        val voiceSearchUnavailableMsg = stringResource(R.string.drawer_voice_search_unavailable)
                        val voicePrompt = stringResource(R.string.drawer_voice_search_prompt)
                        val searchBarShape = RoundedCornerShape(28.dp)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .veilSurface(
                                    tier = VeilSurfaceTier.ELEVATED,
                                    componentKey = VeilComponentKeys.ALL_APPS,
                                    shape = searchBarShape,
                                    wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                    isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                                )
                                .testTag("drawer_search_bar"),
                            shape = searchBarShape,
                            color = Color.Transparent,
                            border = null,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(start = 18.dp, end = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = mutedInkColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                var searchFieldValue by remember {
                                    mutableStateOf(
                                        TextFieldValue(
                                            text = searchQuery,
                                            selection = TextRange(searchQuery.length),
                                        ),
                                    )
                                }
                                if (searchFieldValue.text != searchQuery) {
                                    searchFieldValue = TextFieldValue(
                                        text = searchQuery,
                                        selection = TextRange(searchQuery.length),
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.drawer_search_placeholder),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = mutedInkColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val settingUnavailableOnImeMsg = stringResource(R.string.drawer_setting_unavailable)
                                    BasicTextField(
                                        value = searchFieldValue,
                                        onValueChange = { incoming ->
                                            val normalized = normalizeDrawerDecimalPeriodInput(
                                                previous = searchFieldValue,
                                                incoming = incoming,
                                            )
                                            searchFieldValue = normalized
                                            if (normalized.text != searchQuery) {
                                                onSearchQueryChange(normalized.text)
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = primaryInkColor),
                                        cursorBrush = SolidColor(accentColor),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.None,
                                            autoCorrectEnabled = false,
                                            keyboardType = KeyboardType.Text,
                                            imeAction = ImeAction.Search,
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                if (instantAnswer == null) {
                                                    val topApp = filteredApps.firstOrNull()
                                                    if (topApp != null) {
                                                        keyboardController?.hide()
                                                        onLaunchApp(topApp)
                                                    } else {
                                                        matchedSettings.firstOrNull()?.let { setting ->
                                                            keyboardController?.hide()
                                                            if (!launchSystemSettingIntent(context, setting)) {
                                                                Toast.makeText(
                                                                    context,
                                                                    settingUnavailableOnImeMsg,
                                                                    Toast.LENGTH_SHORT,
                                                                ).show()
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester)
                                            .testTag("drawer_search_input"),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            searchFieldValue = TextFieldValue("")
                                            onSearchQueryChange("")
                                        },
                                        modifier = Modifier.testTag("drawer_search_clear"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_search_clear),
                                            tint = mutedInkColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (onVoiceSearchClick != null) {
                                            onVoiceSearchClick()
                                        } else {
                                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(
                                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                                )
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            val launched = runCatching {
                                                context.startActivity(speechIntent)
                                                true
                                            }.getOrDefault(false)
                                            if (!launched) {
                                                Toast.makeText(
                                                    context,
                                                    voiceSearchUnavailableMsg,
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("drawer_voice_search_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = stringResource(R.string.cd_drawer_voice_search),
                                        tint = mutedInkColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val obsidianCardColor = quickResultsCardColor
                        val obsidianBorderColor = drawerVisuals.borderHighlightColor.copy(
                            alpha = maxOf(drawerVisuals.borderHighlightColor.alpha, 0.28f),
                        )
                        val actionUnavailableMsg = stringResource(R.string.drawer_contact_action_unavailable)
                        val settingUnavailableMsg = stringResource(R.string.drawer_setting_unavailable)
                        val placesUnavailableMsg = stringResource(R.string.drawer_places_navigation_unavailable)
                        val handlePlaceClick: (com.example.model.PlacePredictionItem) -> Unit = { place ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (onNavigateToPlace != null) {
                                onNavigateToPlace(place)
                            } else if (!launchPlaceNavigationIntent(context, place.fullText)) {
                                Toast.makeText(context, placesUnavailableMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                        val handleSettingClick: (SystemSettingSearchItem) -> Unit = { setting ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!launchSystemSettingIntent(context, setting)) {
                                Toast.makeText(context, settingUnavailableMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                        val handleDialContact: (DeviceContact, String) -> Unit = { contact, number ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (onDialContact != null) {
                                onDialContact(contact, number)
                            } else {
                                val dialIntent = Intent(
                                    Intent.ACTION_DIAL,
                                    Uri.fromParts("tel", number, null),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching {
                                    context.startActivity(dialIntent)
                                }.onFailure {
                                    Toast.makeText(context, actionUnavailableMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        val handleMessageContact: (DeviceContact, String) -> Unit = { contact, number ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (onMessageContact != null) {
                                onMessageContact(contact, number)
                            } else {
                                val smsIntent = Intent(
                                    Intent.ACTION_SENDTO,
                                    Uri.parse("smsto:${Uri.encode(number)}"),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching {
                                    context.startActivity(smsIntent)
                                }.onFailure {
                                    Toast.makeText(context, actionUnavailableMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        val handleCopyInstantAnswer: () -> Unit = {
                            instantAnswer?.let { answer ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText(
                                        answer.expressionLabel,
                                        answer.copyText,
                                    ),
                                )
                                copiedAnswerText = answer.copyText
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }

                        val hasContactsResults = isSearching && (matchedContacts.isNotEmpty() || showContactsPermissionCard)
                        val hasAnyResults = filteredApps.isNotEmpty() ||
                            (isSearching && (instantAnswer != null || matchedSettings.isNotEmpty() || hasContactsResults || visiblePlacePredictions.isNotEmpty()))
                        val effectiveTopPadding = if (isSearching) 6.dp else topSectionOffsetDp.dp

                        if (!hasAnyResults) {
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
                                    modifier = Modifier.testTag("drawer_empty_results"),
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
                                contentPadding = PaddingValues(top = effectiveTopPadding, bottom = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(if (safeTileColumns == 4) 8.dp else 12.dp),
                                verticalArrangement = Arrangement.spacedBy(if (showAppNames) 10.dp else 8.dp),
                            ) {
                                if (isSearching && instantAnswer != null) {
                                    item(
                                        key = "header_instant_answer",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_section_instant_answer),
                                            icon = Icons.Rounded.Calculate,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = textShadow,
                                            testTag = "drawer_section_header_instant_answer",
                                        )
                                    }
                                    item(
                                        key = "card_instant_answer",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        DrawerInstantAnswerCard(
                                            result = instantAnswer,
                                            isCopied = copiedAnswerText == instantAnswer.copyText,
                                            cardColor = obsidianCardColor,
                                            borderColor = obsidianBorderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onCopy = handleCopyInstantAnswer,
                                        )
                                    }
                                }

                                if (isSearching && matchedSettings.isNotEmpty()) {
                                    item(
                                        key = "header_settings",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_section_system_settings),
                                            icon = Icons.Rounded.Settings,
                                            count = matchedSettings.size,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = textShadow,
                                            testTag = "drawer_section_header_settings",
                                        )
                                    }
                                    item(
                                        key = "card_settings",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        DrawerSystemSettingsSection(
                                            settings = matchedSettings,
                                            cardColor = quickResultsCardColor,
                                            borderColor = quickResultsBorderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onSettingClick = handleSettingClick,
                                        )
                                    }
                                }

                                if (filteredApps.isNotEmpty()) {
                                    if (isSearching) {
                                        item(
                                            key = "header_apps",
                                            span = { GridItemSpan(maxLineSpan) },
                                        ) {
                                            DrawerSearchSectionHeader(
                                                title = stringResource(R.string.drawer_section_apps),
                                                icon = Icons.Rounded.Apps,
                                                count = filteredApps.size,
                                                mutedInkColor = mutedInkColor,
                                                accentColor = accentColor,
                                                textShadow = textShadow,
                                                testTag = "drawer_section_header_apps",
                                            )
                                        }
                                    }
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

                            if (hasContactsResults) {
                                item(
                                    key = "header_contacts",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    DrawerSearchSectionHeader(
                                        title = stringResource(R.string.drawer_contacts_section_label),
                                        icon = Icons.Rounded.Contacts,
                                        count = matchedContacts.size.takeIf { it > 0 },
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        textShadow = textShadow,
                                        testTag = "drawer_section_header_contacts",
                                    )
                                }
                                item(
                                    key = "card_contacts",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    if (matchedContacts.isNotEmpty()) {
                                        DrawerContactsSection(
                                            contacts = matchedContacts,
                                            showHeader = false,
                                            cardColor = obsidianCardColor,
                                            borderColor = obsidianBorderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onDialContact = handleDialContact,
                                            onMessageContact = handleMessageContact,
                                        )
                                    } else {
                                        DrawerContactsPermissionCard(
                                            cardColor = obsidianCardColor,
                                            borderColor = obsidianBorderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onAllow = onRequestContactsPermission,
                                            onDismiss = { dismissedContactsPrompt = true },
                                        )
                                    }
                                }
                            }

                            if (isSearching && visiblePlacePredictions.isNotEmpty()) {
                                item(
                                    key = "header_places",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    DrawerSearchSectionHeader(
                                        title = stringResource(R.string.drawer_places_section_label),
                                        icon = Icons.Rounded.Place,
                                        count = visiblePlacePredictions.size,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        textShadow = textShadow,
                                        testTag = "drawer_section_header_places",
                                    )
                                }
                                item(
                                    key = "drawer_places_section",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    DrawerPlacesSection(
                                        predictions = visiblePlacePredictions,
                                        showHeader = false,
                                        cardColor = obsidianCardColor,
                                        borderColor = obsidianBorderColor,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        onPlaceClick = handlePlaceClick,
                                    )
                                }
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
                            contentPadding = PaddingValues(top = effectiveTopPadding, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (isSearching && instantAnswer != null) {
                                item(key = "header_instant_answer") {
                                    DrawerSearchSectionHeader(
                                        title = stringResource(R.string.drawer_section_instant_answer),
                                        icon = Icons.Rounded.Calculate,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        textShadow = textShadow,
                                        testTag = "drawer_section_header_instant_answer",
                                    )
                                }
                                item(key = "card_instant_answer") {
                                    DrawerInstantAnswerCard(
                                        result = instantAnswer,
                                        isCopied = copiedAnswerText == instantAnswer.copyText,
                                        cardColor = obsidianCardColor,
                                        borderColor = obsidianBorderColor,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        onCopy = handleCopyInstantAnswer,
                                    )
                                }
                            }

                            if (isSearching && matchedSettings.isNotEmpty()) {
                                item(key = "header_settings") {
                                    DrawerSearchSectionHeader(
                                        title = stringResource(R.string.drawer_section_system_settings),
                                        icon = Icons.Rounded.Settings,
                                        count = matchedSettings.size,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        textShadow = textShadow,
                                        testTag = "drawer_section_header_settings",
                                    )
                                }
                                item(key = "card_settings") {
                                    DrawerSystemSettingsSection(
                                        settings = matchedSettings,
                                        cardColor = quickResultsCardColor,
                                        borderColor = quickResultsBorderColor,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        onSettingClick = handleSettingClick,
                                    )
                                }
                            }

                            if (filteredApps.isNotEmpty()) {
                                if (isSearching) {
                                    item(key = "header_apps") {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_section_apps),
                                            icon = Icons.Rounded.Apps,
                                            count = filteredApps.size,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = textShadow,
                                            testTag = "drawer_section_header_apps",
                                        )
                                    }
                                }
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

                            if (hasContactsResults) {
                                item(key = "header_contacts") {
                                    DrawerSearchSectionHeader(
                                        title = stringResource(R.string.drawer_contacts_section_label),
                                        icon = Icons.Rounded.Contacts,
                                        count = matchedContacts.size.takeIf { it > 0 },
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        textShadow = textShadow,
                                        testTag = "drawer_section_header_contacts",
                                    )
                                }
                                item(key = "card_contacts") {
                                    if (matchedContacts.isNotEmpty()) {
                                        DrawerContactsSection(
                                            contacts = matchedContacts,
                                            showHeader = false,
                                            cardColor = obsidianCardColor,
                                            borderColor = obsidianBorderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onDialContact = handleDialContact,
                                            onMessageContact = handleMessageContact,
                                        )
                                    } else {
                                        DrawerContactsPermissionCard(
                                            cardColor = obsidianCardColor,
                                            borderColor = obsidianBorderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onAllow = onRequestContactsPermission,
                                            onDismiss = { dismissedContactsPrompt = true },
                                        )
                                    }
                                }
                            }

                            if (isSearching && visiblePlacePredictions.isNotEmpty()) {
                                item(key = "header_places") {
                                    DrawerSearchSectionHeader(
                                        title = stringResource(R.string.drawer_places_section_label),
                                        icon = Icons.Rounded.Place,
                                        count = visiblePlacePredictions.size,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        textShadow = textShadow,
                                        testTag = "drawer_section_header_places",
                                    )
                                }
                                item(key = "drawer_places_section") {
                                    DrawerPlacesSection(
                                        predictions = visiblePlacePredictions,
                                        showHeader = false,
                                        cardColor = obsidianCardColor,
                                        borderColor = obsidianBorderColor,
                                        primaryInkColor = primaryInkColor,
                                        mutedInkColor = mutedInkColor,
                                        accentColor = accentColor,
                                        onPlaceClick = handlePlaceClick,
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

@Composable
private fun DrawerFilterChip(
    label: String,
    selected: Boolean,
    isLightSurface: Boolean,
    primaryInkColor: Color,
    mutedInkColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val accentColor = LocalVeilAccent.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    VeilPillButton(
        onClick = onClick,
        selected = selected,
        tier = VeilSurfaceTier.SUBTLE,
        componentKey = VeilComponentKeys.ALL_APPS,
        wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
        isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
            .semantics { this.selected = selected }
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) {
                if (isLightSurface) primaryInkColor else accentColor
            } else {
                mutedInkColor
            },
        )
    }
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
    val veilTheme = LocalVeilTheme.current
    val menuVisuals = remember(veilTheme) {
        resolveVeilSurfaceVisuals(
            theme = veilTheme,
            tier = VeilSurfaceTier.OVERLAY,
            componentKey = VeilComponentKeys.ALL_APPS,
        )
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp),
        containerColor = menuVisuals.baseColor,
        border = BorderStroke(1.dp, menuVisuals.borderHighlightColor),
        modifier = Modifier.widthIn(min = 250.dp, max = 310.dp),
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
                    softWrap = true,
                    maxLines = 2,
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
                    softWrap = true,
                    maxLines = 2,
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
                    softWrap = true,
                    maxLines = 2,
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
                        softWrap = true,
                        maxLines = 2,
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
                            softWrap = true,
                            maxLines = 2,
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
                    softWrap = true,
                    maxLines = 2,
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
                    softWrap = true,
                    maxLines = 2,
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

@Composable
private fun DrawerInstantAnswerCard(
    result: DrawerInstantResult,
    isCopied: Boolean,
    cardColor: Color,
    borderColor: Color,
    primaryInkColor: Color,
    mutedInkColor: Color,
    accentColor: Color,
    onCopy: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    val leadingIcon = when (result) {
        is DrawerInstantResult.MathResult -> Icons.Rounded.Calculate
        is DrawerInstantResult.UnitConversionResult -> Icons.Rounded.SwapHoriz
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .veilSurface(
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                shape = cardShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .clickable(onClick = onCopy)
            .testTag("drawer_instant_result_card"),
        shape = cardShape,
        color = Color.Transparent,
        border = if (isCopied) BorderStroke(1.2.dp, accentColor.copy(alpha = 0.72f)) else null,
        shadowElevation = 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.18f))
                    .border(1.dp, accentColor.copy(alpha = 0.38f), CircleShape),
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${result.categoryLabel} · ${result.expressionLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedInkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = result.formattedAnswer,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = primaryInkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("drawer_instant_result_value"),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCopied) accentColor.copy(alpha = 0.22f) else primaryInkColor.copy(alpha = 0.08f),
                border = BorderStroke(
                    1.dp,
                    if (isCopied) accentColor.copy(alpha = 0.55f) else borderColor.copy(alpha = 0.65f),
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = if (isCopied) accentColor else mutedInkColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (isCopied) R.string.drawer_math_copied else R.string.drawer_math_tap_to_copy,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isCopied) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isCopied) accentColor else mutedInkColor,
                        modifier = Modifier.testTag(
                            if (isCopied) "drawer_instant_result_copied" else "drawer_instant_result_copy_hint",
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSearchSectionHeader(
    title: String,
    icon: ImageVector,
    mutedInkColor: Color,
    accentColor: Color,
    textShadow: Shadow? = null,
    count: Int? = null,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor.copy(alpha = 0.85f),
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                shadow = textShadow,
            ),
            color = mutedInkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    shadow = textShadow,
                ),
                color = mutedInkColor.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun DrawerSystemSettingsSection(
    settings: List<SystemSettingSearchItem>,
    cardColor: Color,
    borderColor: Color,
    primaryInkColor: Color,
    mutedInkColor: Color,
    accentColor: Color,
    onSettingClick: (SystemSettingSearchItem) -> Unit,
) {
    if (settings.isEmpty()) return

    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .veilSurface(
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                shape = cardShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .testTag("drawer_settings_section"),
        shape = cardShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            settings.forEachIndexed { index, setting ->
                if (index > 0) {
                    HorizontalDivider(
                        color = borderColor.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                val openSettingCd = stringResource(R.string.cd_drawer_open_setting, setting.title)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { onSettingClick(setting) }
                        .semantics { contentDescription = openSettingCd }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("drawer_setting_row_${setting.id}"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f))
                            .border(1.dp, accentColor.copy(alpha = 0.38f), CircleShape),
                    ) {
                        Icon(
                            imageVector = setting.icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = setting.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = primaryInkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = setting.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedInkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = mutedInkColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerContactsSection(
    contacts: List<DeviceContact>,
    showHeader: Boolean = true,
    cardColor: Color,
    borderColor: Color,
    primaryInkColor: Color,
    mutedInkColor: Color,
    accentColor: Color,
    onDialContact: (DeviceContact, String) -> Unit,
    onMessageContact: (DeviceContact, String) -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .veilSurface(
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                shape = cardShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .testTag("drawer_contacts_section"),
        shape = cardShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (showHeader) 8.dp else 4.dp),
        ) {
            if (showHeader) {
                Text(
                    text = stringResource(R.string.drawer_contacts_section_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = mutedInkColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                )
            }

            contacts.forEachIndexed { index, contact ->
                val primaryNumber = contact.phoneNumbers.firstOrNull { it.isNotBlank() }.orEmpty()
                if (primaryNumber.isNotEmpty()) {
                    if (index > 0) {
                        HorizontalDivider(
                            color = borderColor.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("drawer_contact_row_${contact.contactId}"),
                    ) {
                        val photo = contact.photoBitmap
                        if (photo != null) {
                            Image(
                                bitmap = photo,
                                contentDescription = contact.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.20f))
                                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                            ) {
                                Text(
                                    text = ContactsRepository.computeInitials(contact.displayName),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentColor,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contact.displayName,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = primaryInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = primaryNumber,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(
                            onClick = { onDialContact(contact, primaryNumber) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("drawer_contact_call_${contact.contactId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = stringResource(R.string.cd_drawer_contact_call, contact.displayName),
                                tint = accentColor,
                                modifier = Modifier.size(21.dp),
                            )
                        }

                        IconButton(
                            onClick = { onMessageContact(contact, primaryNumber) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("drawer_contact_message_${contact.contactId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = stringResource(R.string.cd_drawer_contact_message, contact.displayName),
                                tint = primaryInkColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerContactsPermissionCard(
    cardColor: Color,
    borderColor: Color,
    primaryInkColor: Color,
    mutedInkColor: Color,
    accentColor: Color,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .veilSurface(
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                shape = cardShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .testTag("drawer_contacts_permission_card"),
        shape = cardShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Contacts,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.drawer_contacts_permission_title),
                style = MaterialTheme.typography.bodyMedium,
                color = primaryInkColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAllow)
                    .testTag("drawer_contacts_permission_allow"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.drawer_contacts_permission_action),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor,
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("drawer_contacts_permission_dismiss"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_drawer_contacts_permission_dismiss),
                    tint = mutedInkColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

internal fun buildPlaceNavigationIntents(fullText: String): Pair<Intent, Intent> {
    val trimmed = fullText.trim()
    val primary = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("google.navigation:q=${Uri.encode(trimmed)}"),
    ).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val fallback = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("geo:0,0?q=${Uri.encode(trimmed)}"),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return primary to fallback
}

internal fun launchPlaceNavigationIntent(context: Context, fullText: String): Boolean {
    val (primary, fallback) = buildPlaceNavigationIntents(fullText)
    return runCatching {
        context.startActivity(primary)
        true
    }.getOrElse {
        runCatching {
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}

@Composable
private fun DrawerPlacesSection(
    predictions: List<com.example.model.PlacePredictionItem>,
    showHeader: Boolean = true,
    cardColor: Color,
    borderColor: Color,
    primaryInkColor: Color,
    mutedInkColor: Color,
    accentColor: Color,
    onPlaceClick: (com.example.model.PlacePredictionItem) -> Unit,
) {
    val visible = predictions.take(5)
    if (visible.isEmpty()) return

    val veilTheme = LocalVeilTheme.current
    val adaptiveContrast = LocalAdaptiveContrast.current
    val cardShape = RoundedCornerShape(veilTheme.shape.mediumCornerDp.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .veilSurface(
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                shape = cardShape,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
            .testTag("drawer_places_section"),
        shape = cardShape,
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (showHeader) 8.dp else 4.dp),
        ) {
            if (showHeader) {
                Text(
                    text = stringResource(R.string.drawer_places_section_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = mutedInkColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                )
            }

            visible.forEachIndexed { index, place ->
                if (index > 0) {
                    HorizontalDivider(
                        color = borderColor.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
                val navContentDescription = stringResource(R.string.cd_drawer_place_navigate, place.fullText)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { onPlaceClick(place) }
                        .semantics { contentDescription = navContentDescription }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("drawer_place_row_$index"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f))
                            .border(1.dp, accentColor.copy(alpha = 0.38f), CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = place.mainText,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = primaryInkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (place.secondaryText.isNotBlank()) {
                            Text(
                                text = place.secondaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = mutedInkColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

internal fun normalizeDrawerDecimalPeriodInput(
    previous: TextFieldValue,
    incoming: TextFieldValue,
): TextFieldValue {
    val prevText = previous.text
    val nextText = incoming.text
    if (nextText == prevText || nextText.length <= prevText.length) {
        return incoming
    }

    var prefixLen = 0
    val minLen = minOf(prevText.length, nextText.length)
    while (prefixLen < minLen && prevText[prefixLen] == nextText[prefixLen]) {
        prefixLen++
    }

    var suffixLen = 0
    val maxSuffix = minLen - prefixLen
    while (
        suffixLen < maxSuffix &&
        prevText[prevText.length - 1 - suffixLen] == nextText[nextText.length - 1 - suffixLen]
    ) {
        suffixLen++
    }

    val inserted = nextText.substring(prefixLen, nextText.length - suffixLen)
    val cursorAtEditEnd = incoming.selection.collapsed &&
        incoming.selection.end == prefixLen + inserted.length

    val spaceToRemoveIndex: Int? = when {
        // IME inserted ". " in a single edit (auto-space after period / double-space period)
        inserted == ". " && cursorAtEditEnd -> prefixLen + 1

        // Period precedes the insertion point in a decimal context and IME inserted a leading space
        prefixLen >= 1 &&
            prevText[prefixLen - 1] == '.' &&
            inserted.startsWith(' ') &&
            cursorAtEditEnd &&
            isDecimalPeriodContext(prevText, dotIndex = prefixLen - 1) -> prefixLen

        else -> null
    }

    if (spaceToRemoveIndex == null || nextText.getOrNull(spaceToRemoveIndex) != ' ') {
        return incoming
    }

    val adjustedText = nextText.removeRange(spaceToRemoveIndex, spaceToRemoveIndex + 1)
    fun shiftIndex(index: Int): Int = if (index > spaceToRemoveIndex) index - 1 else index

    val adjustedSelection = TextRange(
        start = shiftIndex(incoming.selection.start).coerceIn(0, adjustedText.length),
        end = shiftIndex(incoming.selection.end).coerceIn(0, adjustedText.length),
    )
    val adjustedComposition = incoming.composition?.let { comp ->
        val start = shiftIndex(comp.start).coerceIn(0, adjustedText.length)
        val end = shiftIndex(comp.end).coerceIn(0, adjustedText.length)
        if (start < end) TextRange(start, end) else null
    }

    return incoming.copy(
        text = adjustedText,
        selection = adjustedSelection,
        composition = adjustedComposition,
    )
}

private fun isDecimalPeriodContext(text: String, dotIndex: Int): Boolean {
    if (dotIndex == 0) return true
    val before = text[dotIndex - 1]
    return before.isDigit() ||
        before.isWhitespace() ||
        before in charArrayOf('+', '-', '*', '/', '×', '÷', '−', '^', '(', '%', '=')
}
