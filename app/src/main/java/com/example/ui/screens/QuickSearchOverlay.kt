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
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppItem
import com.example.model.AppsLoadState
import com.example.model.DeviceContact
import com.example.model.PlacePredictionItem
import com.example.model.UnifiedVeilColorScale
import com.example.ui.components.MonochromeAppIcon
import com.example.ui.theme.LocalAdaptiveContrast
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.LocalVeilMenuDismissController
import com.example.ui.theme.LocalVeilTheme
import com.example.ui.theme.UnreadFolderOrange
import com.example.ui.theme.VeilComponentKeys
import com.example.ui.theme.VeilDismissAllEffect
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier
import com.example.ui.theme.resolveAdaptiveColor
import com.example.ui.theme.resolveVeilSurfaceVisuals
import com.example.ui.theme.veilBottomHomeSwipeToDismiss
import com.example.ui.theme.veilSurface
import kotlinx.coroutines.delay

/**
 * Lightweight Quick Search overlay triggered from the Veil Orb.
 * Keeps the Home screen visible behind a subtle scrim while anchoring the All Apps
 * search bar and its live results list directly above the soft keyboard.
 */
@Composable
fun QuickSearchOverlay(
    isOpen: Boolean,
    appsLoadState: AppsLoadState,
    searchQuery: String,
    showNotificationDots: Boolean,
    unreadAppKeys: Set<String>,
    useMonochromeIcons: Boolean,
    appPackIcons: Map<String, ImageBitmap>,
    appIconColorArgb: Long? = null,
    labelFontColorArgb: Long? = null,
    hasContactsPermission: Boolean = false,
    deviceContacts: List<DeviceContact> = emptyList(),
    placePredictions: List<PlacePredictionItem> = emptyList(),
    onSearchQueryChange: (String) -> Unit,
    onVoiceSearchClick: (() -> Unit)? = null,
    onLaunchApp: (AppItem) -> Unit,
    onClose: () -> Unit,
    onExitAnimationComplete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissController = LocalVeilMenuDismissController.current
    var isDismissing by remember { mutableStateOf(false) }

    val visibilityState = remember { MutableTransitionState(false) }
    visibilityState.targetState = isOpen
    var wasTransitionVisible by remember { mutableStateOf(false) }
    val latestOnExitComplete by rememberUpdatedState(onExitAnimationComplete)

    LaunchedEffect(isOpen) {
        if (isOpen) {
            isDismissing = false
        }
    }

    val dismissOverlay: () -> Unit = {
        if (isOpen && !isDismissing) {
            isDismissing = true
            dismissController.markDismissInFlight()
            keyboardController?.hide()
            onClose()
        }
    }

    VeilDismissAllEffect(enabled = isOpen && !isDismissing, onDismiss = dismissOverlay)

    // Hold search query and place predictions steady while closing so results never collapse on frame 1.
    var heldSearchQuery by remember { mutableStateOf(searchQuery) }
    var heldPlacePredictions by remember { mutableStateOf(placePredictions) }
    if (isOpen) {
        heldSearchQuery = searchQuery
        heldPlacePredictions = placePredictions
    }
    val activeSearchQuery = if (isOpen) searchQuery else heldSearchQuery
    val activePlacePredictions = if (isOpen) placePredictions else heldPlacePredictions

    LaunchedEffect(visibilityState.currentState, visibilityState.targetState, visibilityState.isIdle) {
        if (visibilityState.currentState || visibilityState.targetState) {
            wasTransitionVisible = true
        } else if (visibilityState.isIdle && wasTransitionVisible) {
            wasTransitionVisible = false
            isDismissing = false
            heldSearchQuery = ""
            heldPlacePredictions = emptyList()
            latestOnExitComplete()
        }
    }

    BackHandler(enabled = isOpen && !isDismissing) {
        dismissOverlay()
    }

    val searchFocusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var keyboardWasVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            keyboardWasVisible = false
            delay(40L)
            runCatching {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
            // Secondary settle pulse ensures IME opens reliably on cold focus transitions
            delay(90L)
            runCatching {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
        } else {
            keyboardWasVisible = false
            keyboardController?.hide()
        }
    }

    // Dismiss cleanly when the user explicitly hides/collapses the soft keyboard
    LaunchedEffect(isOpen, imeBottomPx, windowInfo.isWindowFocused) {
        if (!isOpen) return@LaunchedEffect
        if (imeBottomPx > 0) {
            keyboardWasVisible = true
        } else if (keyboardWasVisible && windowInfo.isWindowFocused) {
            delay(80L)
            if (isOpen && !isDismissing && windowInfo.isWindowFocused) {
                keyboardWasVisible = false
                dismissOverlay()
            }
        }
    }

    val veilTheme = LocalVeilTheme.current
    AnimatedVisibility(
        visibleState = visibilityState,
        enter = fadeIn(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)),
        modifier = modifier,
    ) {
        val context = LocalContext.current
        val haptics = LocalHapticFeedback.current
        val accentColor = LocalVeilAccent.current
        val adaptiveContrast = LocalAdaptiveContrast.current

        val surfaceVisuals = remember(veilTheme, adaptiveContrast) {
            resolveVeilSurfaceVisuals(
                theme = veilTheme,
                tier = VeilSurfaceTier.ELEVATED,
                componentKey = VeilComponentKeys.ALL_APPS,
                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
            )
        }
        val surfaceLuma = remember(surfaceVisuals, adaptiveContrast) {
            val bgLuma = adaptiveContrast.wallpaperLuminance.coerceIn(0f, 1f)
            val baseLuma = bgLuma + (surfaceVisuals.baseColor.luminance() - bgLuma) * surfaceVisuals.baseColor.alpha
            if (surfaceVisuals.scrimColor.alpha > 0.001f) {
                baseLuma + (surfaceVisuals.scrimColor.luminance() - baseLuma) * surfaceVisuals.scrimColor.alpha
            } else {
                baseLuma
            }.coerceIn(0f, 1f)
        }
        val isLightSurface = !adaptiveContrast.isOverrideActive &&
            surfaceVisuals.effectiveContentColor.luminance() < 0.45f
        val primaryInkColor = remember(surfaceLuma, isLightSurface, adaptiveContrast) {
            if (adaptiveContrast.isOverrideActive) {
                Color.White
            } else {
                resolveAdaptiveColor(
                    baseColor = if (isLightSurface) Color(0xFF0F172A) else VeilSilver,
                    backgroundLuminance = surfaceLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val mutedInkColor = remember(surfaceLuma, isLightSurface, adaptiveContrast) {
            if (adaptiveContrast.isOverrideActive) {
                Color(0xFFF8FAFC).copy(alpha = 0.88f)
            } else {
                resolveAdaptiveColor(
                    baseColor = if (isLightSurface) Color(0xFF475569) else VeilMutedSilver,
                    backgroundLuminance = surfaceLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val customAppIconTint = remember(appIconColorArgb, adaptiveContrast, surfaceLuma, isLightSurface) {
            UnifiedVeilColorScale.colorFromArgb(appIconColorArgb)?.let { base ->
                resolveAdaptiveColor(
                    baseColor = base,
                    backgroundLuminance = surfaceLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val effectiveLabelColor = remember(labelFontColorArgb, adaptiveContrast, surfaceLuma, isLightSurface) {
            if (adaptiveContrast.isOverrideActive && labelFontColorArgb == null) {
                Color.White
            } else {
                resolveAdaptiveColor(
                    baseColor = UnifiedVeilColorScale.colorFromArgb(labelFontColorArgb)
                        ?: if (isLightSurface) Color(0xFF0F172A) else VeilSilver,
                    backgroundLuminance = surfaceLuma,
                    adaptive = adaptiveContrast,
                    allowLightSurfaceDeepening = isLightSurface,
                )
            }
        }
        val borderColor = surfaceVisuals.borderHighlightColor.copy(
            alpha = maxOf(surfaceVisuals.borderHighlightColor.alpha, 0.28f),
        )

        val allApps = remember(appsLoadState) {
            when (appsLoadState) {
                is AppsLoadState.Ready -> appsLoadState.apps
                AppsLoadState.Loading -> emptyList()
            }
        }
        val isSearching = activeSearchQuery.trim().isNotEmpty()
        val filteredApps by remember(allApps, activeSearchQuery) {
            derivedStateOf {
                val q = activeSearchQuery.trim().lowercase()
                if (q.isEmpty()) {
                    emptyList()
                } else {
                    allApps.filter { app ->
                        app.label.lowercase().contains(q) ||
                            app.packageName.lowercase().contains(q)
                    }.sortedWith(
                        compareByDescending<AppItem> { it.label.lowercase().startsWith(q) }
                            .thenBy { it.label.lowercase() },
                    )
                }
            }
        }
        val instantAnswer = remember(activeSearchQuery) { evaluateDrawerQuery(activeSearchQuery) }
        val matchedSettings = remember(activeSearchQuery, instantAnswer) {
            if (instantAnswer == null && isSearching) matchDrawerSystemSettings(activeSearchQuery) else emptyList()
        }
        val matchedContacts = remember(activeSearchQuery, deviceContacts, hasContactsPermission, instantAnswer) {
            if (hasContactsPermission && instantAnswer == null && isSearching) {
                matchDrawerContacts(activeSearchQuery, deviceContacts)
            } else {
                emptyList()
            }
        }
        val visiblePlacePredictions = remember(activePlacePredictions, instantAnswer, activeSearchQuery) {
            if (instantAnswer == null && activeSearchQuery.trim().length >= 3) {
                activePlacePredictions.take(4)
            } else {
                emptyList()
            }
        }

        var copiedAnswerText by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(activeSearchQuery) {
            if (activeSearchQuery.isEmpty()) copiedAnswerText = null
        }
        LaunchedEffect(copiedAnswerText) {
            if (copiedAnswerText != null) {
                delay(1600L)
                copiedAnswerText = null
            }
        }

        var searchFieldValue by remember {
            mutableStateOf(
                TextFieldValue(
                    text = activeSearchQuery,
                    selection = TextRange(activeSearchQuery.length),
                ),
            )
        }
        LaunchedEffect(activeSearchQuery) {
            if (searchFieldValue.text != activeSearchQuery) {
                searchFieldValue = TextFieldValue(
                    text = activeSearchQuery,
                    selection = TextRange(activeSearchQuery.length),
                )
            }
        }

        val hasAnyResults = filteredApps.isNotEmpty() ||
            instantAnswer != null ||
            matchedSettings.isNotEmpty() ||
            matchedContacts.isNotEmpty() ||
            visiblePlacePredictions.isNotEmpty()

        val dismissScrimCd = stringResource(R.string.cd_close_quick_search)
        val settingUnavailableMsg = stringResource(R.string.drawer_setting_unavailable)
        val actionUnavailableMsg = stringResource(R.string.drawer_contact_action_unavailable)
        val placesUnavailableMsg = stringResource(R.string.drawer_places_navigation_unavailable)
        val voicePrompt = stringResource(R.string.drawer_voice_search_prompt)
        val voiceUnavailableMsg = stringResource(R.string.drawer_voice_search_unavailable)

        val handleSettingClick: (SystemSettingSearchItem) -> Unit = { setting ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            keyboardController?.hide()
            if (launchSystemSettingIntent(context, setting)) {
                dismissOverlay()
            } else {
                Toast.makeText(context, settingUnavailableMsg, Toast.LENGTH_SHORT).show()
            }
        }
        val handlePlaceClick: (PlacePredictionItem) -> Unit = { place ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            keyboardController?.hide()
            if (launchPlaceNavigationIntent(context, place.fullText)) {
                dismissOverlay()
            } else {
                Toast.makeText(context, placesUnavailableMsg, Toast.LENGTH_SHORT).show()
            }
        }
        val handleDialContact: (DeviceContact, String) -> Unit = { _, number ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            keyboardController?.hide()
            val dialIntent = Intent(
                Intent.ACTION_DIAL,
                Uri.fromParts("tel", number, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(dialIntent)
                dismissOverlay()
            }.onFailure {
                Toast.makeText(context, actionUnavailableMsg, Toast.LENGTH_SHORT).show()
            }
        }
        val handleMessageContact: (DeviceContact, String) -> Unit = { _, number ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            keyboardController?.hide()
            val smsIntent = Intent(
                Intent.ACTION_SENDTO,
                Uri.parse("smsto:${Uri.encode(number)}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(smsIntent)
                dismissOverlay()
            }.onFailure {
                Toast.makeText(context, actionUnavailableMsg, Toast.LENGTH_SHORT).show()
            }
        }
        val handleCopyInstantAnswer: () -> Unit = {
            instantAnswer?.let { answer ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(
                    ClipData.newPlainText(answer.expressionLabel, answer.copyText),
                )
                copiedAnswerText = answer.copyText
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }

        // Transparent/lightweight scrim over the live Home screen — tapping outside dismisses cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f))
                .veilBottomHomeSwipeToDismiss(
                    enabled = isOpen && !isDismissing,
                    onSwipeUpDismiss = {
                        if (isOpen && !isDismissing) {
                            isDismissing = true
                            keyboardController?.hide()
                            dismissController.dismissAll()
                        }
                    },
                )
                .semantics { contentDescription = dismissScrimCd }
                .clickable(
                    enabled = isOpen && !isDismissing,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismissOverlay,
                )
                .testTag("quick_search_overlay"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .animateEnterExit(
                        enter = slideInVertically(
                            initialOffsetY = { it / 5 },
                            animationSpec = veilTheme.motion.snappy.toAnimationSpec(),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { it / 5 },
                            animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing),
                        ),
                    )
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top),
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                // Live results card anchored directly above the search bar & keyboard
                if (isSearching) {
                    val resultsShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 320.dp)
                            .veilSurface(
                                tier = VeilSurfaceTier.ELEVATED,
                                shape = resultsShape,
                                componentKey = VeilComponentKeys.ALL_APPS,
                                wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                                isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                            )
                            .border(
                                width = 0.85.dp,
                                color = borderColor,
                                shape = resultsShape,
                            )
                            .testTag("quick_search_results"),
                    ) {
                        if (!hasAnyResults) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.drawer_empty_results),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mutedInkColor,
                                    modifier = Modifier.testTag("quick_search_empty_results"),
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (instantAnswer != null) {
                                    item(key = "qs_header_instant") {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_section_instant_answer),
                                            icon = Icons.Rounded.Calculate,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = null,
                                            testTag = "quick_search_header_instant",
                                        )
                                    }
                                    item(key = "qs_card_instant") {
                                        DrawerInstantAnswerCard(
                                            result = instantAnswer,
                                            isCopied = copiedAnswerText == instantAnswer.copyText,
                                            borderColor = borderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onCopy = handleCopyInstantAnswer,
                                        )
                                    }
                                }

                                if (filteredApps.isNotEmpty()) {
                                    item(key = "qs_header_apps") {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_section_apps),
                                            icon = Icons.Rounded.Apps,
                                            count = filteredApps.size,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = null,
                                            testTag = "quick_search_header_apps",
                                        )
                                    }
                                    items(
                                        items = filteredApps.take(12),
                                        key = { "qs_app_${it.componentKey}" },
                                    ) { app ->
                                        val hasUnread = showNotificationDots && app.badgeKey() in unreadAppKeys
                                        QuickSearchAppRow(
                                            app = app,
                                            hasUnread = hasUnread,
                                            useMonochromeIcons = useMonochromeIcons,
                                            appIconTint = customAppIconTint,
                                            defaultIconTint = primaryInkColor,
                                            labelColor = effectiveLabelColor,
                                            packBitmap = appPackIcons[app.componentKey],
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                keyboardController?.hide()
                                                onLaunchApp(app)
                                            },
                                        )
                                    }
                                }

                                if (matchedSettings.isNotEmpty()) {
                                    item(key = "qs_header_settings") {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_section_system_settings),
                                            icon = Icons.Rounded.Settings,
                                            count = matchedSettings.size,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = null,
                                            testTag = "quick_search_header_settings",
                                        )
                                    }
                                    item(key = "qs_card_settings") {
                                        DrawerSystemSettingsSection(
                                            settings = matchedSettings,
                                            borderColor = borderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onSettingClick = handleSettingClick,
                                        )
                                    }
                                }

                                if (matchedContacts.isNotEmpty()) {
                                    item(key = "qs_header_contacts") {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_contacts_section_label),
                                            icon = Icons.Rounded.Contacts,
                                            count = matchedContacts.size,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = null,
                                            testTag = "quick_search_header_contacts",
                                        )
                                    }
                                    item(key = "qs_card_contacts") {
                                        DrawerContactsSection(
                                            contacts = matchedContacts,
                                            showHeader = false,
                                            borderColor = borderColor,
                                            primaryInkColor = primaryInkColor,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            onDialContact = handleDialContact,
                                            onMessageContact = handleMessageContact,
                                        )
                                    }
                                }

                                if (visiblePlacePredictions.isNotEmpty()) {
                                    item(key = "qs_header_places") {
                                        DrawerSearchSectionHeader(
                                            title = stringResource(R.string.drawer_places_section_label),
                                            icon = Icons.Rounded.Place,
                                            count = visiblePlacePredictions.size,
                                            mutedInkColor = mutedInkColor,
                                            accentColor = accentColor,
                                            textShadow = null,
                                            testTag = "quick_search_header_places",
                                        )
                                    }
                                    item(key = "qs_card_places") {
                                        DrawerPlacesSection(
                                            predictions = visiblePlacePredictions,
                                            showHeader = false,
                                            borderColor = borderColor,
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

                // All Apps search bar anchored cleanly above the keyboard
                val barShape = RoundedCornerShape(28.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .veilSurface(
                            tier = VeilSurfaceTier.ELEVATED,
                            shape = barShape,
                            componentKey = VeilComponentKeys.ALL_APPS,
                            wallpaperLuminance = adaptiveContrast.wallpaperLuminance,
                            isAdaptiveNightActive = adaptiveContrast.isOverrideActive,
                        )
                        .border(
                            width = 0.9.dp,
                            color = borderColor,
                            shape = barShape,
                        )
                        .padding(start = 16.dp, end = 6.dp)
                        .testTag("quick_search_bar"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (searchFieldValue.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.drawer_search_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = mutedInkColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchFieldValue,
                            onValueChange = { incoming ->
                                val normalized = normalizeDrawerDecimalPeriodInput(
                                    previous = searchFieldValue,
                                    incoming = incoming,
                                )
                                searchFieldValue = normalized
                                if (normalized.text != activeSearchQuery) {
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
                                                handleSettingClick(setting)
                                            }
                                        }
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .testTag("quick_search_input"),
                        )
                    }
                    if (activeSearchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                searchFieldValue = TextFieldValue("")
                                onSearchQueryChange("")
                            },
                            modifier = Modifier.testTag("quick_search_clear"),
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
                                    Toast.makeText(context, voiceUnavailableMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.testTag("quick_search_voice_button"),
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
        }
    }
}

@Composable
private fun QuickSearchAppRow(
    app: AppItem,
    hasUnread: Boolean,
    useMonochromeIcons: Boolean,
    appIconTint: Color?,
    defaultIconTint: Color,
    labelColor: Color,
    packBitmap: ImageBitmap?,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("quick_search_app_row_${app.componentKey}"),
    ) {
        Box {
            MonochromeAppIcon(
                app = app,
                size = 34.dp,
                tint = appIconTint ?: defaultIconTint,
                packBitmap = packBitmap,
                monochrome = useMonochromeIcons,
                tintBitmap = useMonochromeIcons || appIconTint != null,
            )
            if (hasUnread) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(UnreadFolderOrange),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
